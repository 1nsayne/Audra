package com.audra.music.player

import android.Manifest
import android.annotation.SuppressLint
import android.bluetooth.BluetoothA2dp
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothCodecConfig
import android.bluetooth.BluetoothCodecStatus
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothProfile
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.media.AudioDeviceCallback
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.os.Build
import androidx.core.content.ContextCompat
import com.audra.music.data.model.DetectedAudioDevice
import com.audra.music.data.model.OutputDeviceKind
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Monitors active audio output sinks (USB-C DAC, Wired Headphones, Bluetooth A2DP/LE Audio,
 * Phone Speakers) and queries Android's [BluetoothA2dp] / [BluetoothCodecConfig] to report
 * real-time negotiated wireless codecs (**LHDCv5**, **LHDC**, **LDAC**, **aptX Lossless**,
 * **aptX Adaptive**, **aptX HD**, **LC3**, **AAC**, **SBC**), bit depth, and sample rate.
 */
class AudioOutputMonitor(context: Context) {

    companion object {
        private const val ACTION_CODEC_CONFIG_CHANGED =
            "android.bluetooth.a2dp.profile.action.CODEC_CONFIG_CHANGED"
    }

    private data class BluetoothCodecSnapshot(
        val deviceName: String?,
        val codecName: String,
        val sampleRateHz: Int,
        val bitDepth: Int,
        val isHiRes: Boolean,
        val isLowLatency: Boolean
    )

    private val appContext = context.applicationContext
    private val audioManager = appContext.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    private val bluetoothAdapter: BluetoothAdapter? = runCatching {
        (appContext.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager)?.adapter
    }.getOrNull()

    @Volatile private var a2dpProxy: BluetoothA2dp? = null
    @Volatile private var activeBtCodec: BluetoothCodecSnapshot? = null

    private val _devices = MutableStateFlow<List<DetectedAudioDevice>>(emptyList())
    val devices: StateFlow<List<DetectedAudioDevice>> = _devices.asStateFlow()

    private val audioCallback = object : AudioDeviceCallback() {
        override fun onAudioDevicesAdded(addedDevices: Array<out AudioDeviceInfo>?) {
            refreshBluetoothCodecAndScan()
        }

        override fun onAudioDevicesRemoved(removedDevices: Array<out AudioDeviceInfo>?) {
            refreshBluetoothCodecAndScan()
        }
    }

    private val a2dpProfileListener = object : BluetoothProfile.ServiceListener {
        override fun onServiceConnected(profile: Int, proxy: BluetoothProfile) {
            if (profile == BluetoothProfile.A2DP && proxy is BluetoothA2dp) {
                a2dpProxy = proxy
                refreshBluetoothCodecAndScan()
            }
        }

        override fun onServiceDisconnected(profile: Int) {
            if (profile == BluetoothProfile.A2DP) {
                a2dpProxy = null
                activeBtCodec = null
                _devices.value = scanOutputDevices()
            }
        }
    }

    private val btReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            refreshBluetoothCodecAndScan()
        }
    }

    init {
        _devices.value = scanOutputDevices()
        audioManager.registerAudioDeviceCallback(audioCallback, null)
        connectBluetoothA2dpProxyIfAllowed()
        registerBluetoothReceiver()
    }

    fun hasBluetoothConnectPermission(): Boolean {
        return Build.VERSION.SDK_INT < Build.VERSION_CODES.S ||
            ContextCompat.checkSelfPermission(
                appContext,
                Manifest.permission.BLUETOOTH_CONNECT
            ) == PackageManager.PERMISSION_GRANTED
    }

    /** Re-queries Bluetooth A2DP codec status & output devices (e.g. right after granting permission). */
    fun refresh() {
        connectBluetoothA2dpProxyIfAllowed()
        refreshBluetoothCodecAndScan()
    }

    fun release() {
        runCatching { audioManager.unregisterAudioDeviceCallback(audioCallback) }
        runCatching { appContext.unregisterReceiver(btReceiver) }
        runCatching {
            val proxy = a2dpProxy
            if (proxy != null) {
                bluetoothAdapter?.closeProfileProxy(BluetoothProfile.A2DP, proxy)
            }
            a2dpProxy = null
        }
    }

    fun preferredDevice(list: List<DetectedAudioDevice> = _devices.value): DetectedAudioDevice {
        return list.firstOrNull { it.kind == OutputDeviceKind.USB_DAC }
            ?: list.firstOrNull { it.kind == OutputDeviceKind.WIRED_HEADSET }
            ?: list.firstOrNull { it.kind == OutputDeviceKind.BLUETOOTH }
            ?: list.firstOrNull()
            ?: fallbackSpeaker()
    }

    private fun connectBluetoothA2dpProxyIfAllowed() {
        if (a2dpProxy != null) return
        if (!hasBluetoothConnectPermission()) return
        runCatching {
            bluetoothAdapter?.getProfileProxy(appContext, a2dpProfileListener, BluetoothProfile.A2DP)
        }
    }

    private fun registerBluetoothReceiver() {
        val filter = IntentFilter().apply {
            addAction(BluetoothA2dp.ACTION_CONNECTION_STATE_CHANGED)
            addAction(ACTION_CODEC_CONFIG_CHANGED)
        }
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                appContext.registerReceiver(btReceiver, filter, Context.RECEIVER_EXPORTED)
            } else {
                @Suppress("DEPRECATION")
                appContext.registerReceiver(btReceiver, filter)
            }
        }
    }

    private fun refreshBluetoothCodecAndScan() {
        activeBtCodec = queryActiveBluetoothCodec()
        _devices.value = scanOutputDevices()
    }

    @SuppressLint("MissingPermission")
    private fun queryActiveBluetoothCodec(): BluetoothCodecSnapshot? {
        if (!hasBluetoothConnectPermission()) return null
        val proxy = a2dpProxy ?: return null

        return runCatching {
            // Prefer the active A2DP device via reflection when available, else first connected device
            val activeDevice: BluetoothDevice? = runCatching {
                val m = proxy.javaClass.getMethod("getActiveDevice")
                m.invoke(proxy) as? BluetoothDevice
            }.getOrNull() ?: proxy.connectedDevices.firstOrNull()

            if (activeDevice == null) return@runCatching null

            // BluetoothA2dp.getCodecStatus(BluetoothDevice) is a system/hidden API on AOSP that is
            // accessible on most Android 8–16 devices for reading the active codec metadata.
            val codecStatus: BluetoothCodecStatus? = runCatching {
                val m = proxy.javaClass.getMethod("getCodecStatus", BluetoothDevice::class.java)
                m.invoke(proxy, activeDevice) as? BluetoothCodecStatus
            }.getOrNull()

            val config: BluetoothCodecConfig = codecStatus?.codecConfig ?: return@runCatching null
            parseCodecConfig(activeDevice.name, config)
        }.getOrNull()
    }

    @Suppress("DEPRECATION")
    private fun parseCodecConfig(
        deviceName: String?,
        config: BluetoothCodecConfig
    ): BluetoothCodecSnapshot {
        val rawToString = runCatching { config.toString() }.getOrDefault("")
        val reflectiveName = runCatching {
            val m = config.javaClass.getMethod("getCodecName")
            m.invoke(config) as? String
        }.getOrNull().orEmpty()
        val combinedUpper = "$reflectiveName $rawToString".uppercase()

        val codecType = runCatching { config.codecType }.getOrDefault(-1)

        val (codecName, isHiRes, baseLowLatency) = when {
            combinedUpper.contains("LHDCV5") ||
                combinedUpper.contains("LHDC_V5") ||
                combinedUpper.contains("LHDC 5") ||
                combinedUpper.contains("LHDC5") -> Triple("LHDCv5", true, false)

            combinedUpper.contains("LHDCV3") ||
                combinedUpper.contains("LHDC_V3") ||
                combinedUpper.contains("LHDCV4") ||
                combinedUpper.contains("LHDC_V4") ||
                combinedUpper.contains("LHDC") -> Triple("LHDC", true, false)

            combinedUpper.contains("LLAC") -> Triple("LLAC", true, true)

            combinedUpper.contains("APTX_LOSSLESS") ||
                combinedUpper.contains("APTX LOSSLESS") -> Triple("aptX Lossless", true, false)

            combinedUpper.contains("APTX_ADAPTIVE") ||
                combinedUpper.contains("APTX ADAPTIVE") -> Triple("aptX Adaptive", true, true)

            combinedUpper.contains("APTX_HD") ||
                combinedUpper.contains("APTX HD") ||
                codecType == BluetoothCodecConfig.SOURCE_CODEC_TYPE_APTX_HD -> Triple("aptX HD", true, false)

            combinedUpper.contains("LDAC") ||
                codecType == BluetoothCodecConfig.SOURCE_CODEC_TYPE_LDAC -> Triple("LDAC", true, false)

            combinedUpper.contains("SSC") ||
                combinedUpper.contains("SCALABLE") -> Triple("Samsung SSC", true, false)

            combinedUpper.contains("LC3") ||
                (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                    codecType == BluetoothCodecConfig.SOURCE_CODEC_TYPE_LC3) -> Triple("LC3", false, true)

            combinedUpper.contains("OPUS") ||
                (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                    codecType == BluetoothCodecConfig.SOURCE_CODEC_TYPE_OPUS) -> Triple("Opus", false, false)

            combinedUpper.contains("APTX") ||
                codecType == BluetoothCodecConfig.SOURCE_CODEC_TYPE_APTX -> Triple("aptX", false, false)

            combinedUpper.contains("AAC") ||
                codecType == BluetoothCodecConfig.SOURCE_CODEC_TYPE_AAC -> Triple("AAC", false, false)

            codecType == BluetoothCodecConfig.SOURCE_CODEC_TYPE_SBC ||
                combinedUpper.contains("SBC") -> Triple("SBC", false, false)

            else -> Triple("Bluetooth A2DP", false, false)
        }

        val sampleRateMask = runCatching { config.sampleRate }.getOrDefault(0)
        val sampleRateHz = when {
            (sampleRateMask and BluetoothCodecConfig.SAMPLE_RATE_192000) != 0 -> 192_000
            (sampleRateMask and BluetoothCodecConfig.SAMPLE_RATE_176400) != 0 -> 176_400
            (sampleRateMask and BluetoothCodecConfig.SAMPLE_RATE_96000) != 0 -> 96_000
            (sampleRateMask and BluetoothCodecConfig.SAMPLE_RATE_88200) != 0 -> 88_200
            (sampleRateMask and BluetoothCodecConfig.SAMPLE_RATE_48000) != 0 -> 48_000
            (sampleRateMask and BluetoothCodecConfig.SAMPLE_RATE_44100) != 0 -> 44_100
            else -> 48_000
        }

        val bitsMask = runCatching { config.bitsPerSample }.getOrDefault(0)
        val bitDepth = when {
            (bitsMask and BluetoothCodecConfig.BITS_PER_SAMPLE_32) != 0 -> 32
            (bitsMask and BluetoothCodecConfig.BITS_PER_SAMPLE_24) != 0 -> 24
            (bitsMask and BluetoothCodecConfig.BITS_PER_SAMPLE_16) != 0 -> 16
            else -> if (isHiRes) 24 else 16
        }

        val lowLatencyFlag = baseLowLatency ||
            combinedUpper.contains("LOW_LATENCY") ||
            combinedUpper.contains("LOW LATENCY") ||
            combinedUpper.contains("LL_MODE")

        return BluetoothCodecSnapshot(
            deviceName = deviceName,
            codecName = codecName,
            sampleRateHz = sampleRateHz,
            bitDepth = bitDepth,
            isHiRes = isHiRes || sampleRateHz > 48_000 || bitDepth >= 24,
            isLowLatency = lowLatencyFlag
        )
    }

    private fun scanOutputDevices(): List<DetectedAudioDevice> {
        val raw = runCatching {
            audioManager.getDevices(AudioManager.GET_DEVICES_OUTPUTS)
        }.getOrNull().orEmpty()

        val btSnapshot = activeBtCodec
        val btPermMissing = !hasBluetoothConnectPermission()

        val mapped = raw.mapNotNull { info ->
            val kind = when (info.type) {
                AudioDeviceInfo.TYPE_USB_DEVICE,
                AudioDeviceInfo.TYPE_USB_HEADSET,
                AudioDeviceInfo.TYPE_USB_ACCESSORY -> OutputDeviceKind.USB_DAC

                AudioDeviceInfo.TYPE_BLUETOOTH_A2DP,
                AudioDeviceInfo.TYPE_HEARING_AID -> OutputDeviceKind.BLUETOOTH

                AudioDeviceInfo.TYPE_WIRED_HEADPHONES,
                AudioDeviceInfo.TYPE_WIRED_HEADSET -> OutputDeviceKind.WIRED_HEADSET

                AudioDeviceInfo.TYPE_BUILTIN_SPEAKER -> OutputDeviceKind.SPEAKER

                else -> {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
                        (info.type == AudioDeviceInfo.TYPE_BLE_HEADSET || info.type == AudioDeviceInfo.TYPE_BLE_SPEAKER)
                    ) {
                        OutputDeviceKind.BLUETOOTH
                    } else null
                }
            } ?: return@mapNotNull null

            val isBleAudio = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
                (info.type == AudioDeviceInfo.TYPE_BLE_HEADSET || info.type == AudioDeviceInfo.TYPE_BLE_SPEAKER)

            val deviceMaxRate = info.sampleRates.maxOrNull() ?: when (kind) {
                OutputDeviceKind.USB_DAC -> 192_000
                OutputDeviceKind.BLUETOOTH -> btSnapshot?.sampleRateHz ?: 48_000
                else -> 48_000
            }

            val negotiatedRate = when {
                kind == OutputDeviceKind.BLUETOOTH && btSnapshot != null -> btSnapshot.sampleRateHz
                kind == OutputDeviceKind.BLUETOOTH && isBleAudio -> deviceMaxRate
                else -> deviceMaxRate
            }
            val negotiatedBits = when {
                kind == OutputDeviceKind.BLUETOOTH && btSnapshot != null -> btSnapshot.bitDepth
                kind == OutputDeviceKind.USB_DAC -> 24
                else -> 0
            }

            val rateLabel = formatSampleRate(negotiatedRate)

            val rawName = info.productName?.toString()?.trim().orEmpty()
            val isInternalRomToken = rawName.isNotBlank() &&
                !rawName.contains(' ') &&
                (rawName.contains("dontapply", ignoreCase = true) ||
                    rawName.contains("cevolume", ignoreCase = true) ||
                    rawName.startsWith("bt_", ignoreCase = true) ||
                    rawName.equals("unknown", ignoreCase = true))
            val displayName = when {
                kind == OutputDeviceKind.SPEAKER -> "Phone Stereo Speakers"
                rawName.isNotBlank() && !isInternalRomToken -> rawName
                kind == OutputDeviceKind.BLUETOOTH && !btSnapshot?.deviceName.isNullOrBlank() -> btSnapshot!!.deviceName!!
                kind == OutputDeviceKind.USB_DAC -> "USB-C Audio DAC"
                kind == OutputDeviceKind.WIRED_HEADSET -> "Wired Headphones"
                else -> "Bluetooth Audio"
            }

            val codecName: String? = when {
                kind == OutputDeviceKind.BLUETOOTH && isBleAudio && btSnapshot == null -> "LC3 (LE Audio)"
                kind == OutputDeviceKind.BLUETOOTH -> btSnapshot?.codecName
                else -> null
            }

            val isHiResBt = kind == OutputDeviceKind.BLUETOOTH &&
                (btSnapshot?.isHiRes == true || negotiatedRate > 48_000)

            val isLowLatencyBt = kind == OutputDeviceKind.BLUETOOTH &&
                (btSnapshot?.isLowLatency == true || isBleAudio)

            val detail = when (kind) {
                OutputDeviceKind.USB_DAC -> "USB Audio Direct Output"
                OutputDeviceKind.BLUETOOTH -> when {
                    codecName != null && negotiatedBits > 0 ->
                        "$codecName · ${negotiatedBits}-bit"
                    codecName != null -> codecName
                    btPermMissing -> "Bluetooth Audio · Grant BT permission for codec"
                    else -> "Bluetooth A2DP Wireless"
                }
                OutputDeviceKind.WIRED_HEADSET -> "Direct Wired Analog Output"
                OutputDeviceKind.SPEAKER -> "Android AudioTrack Float32"
            }

            DetectedAudioDevice(
                id = info.id,
                name = displayName,
                detail = detail,
                maxSampleRateLabel = rateLabel,
                kind = kind,
                supportsBitPerfect = kind == OutputDeviceKind.USB_DAC || isHiResBt,
                codecName = codecName,
                negotiatedSampleRateHz = negotiatedRate,
                negotiatedBitDepth = negotiatedBits,
                isHiResWireless = isHiResBt,
                isLowLatency = isLowLatencyBt,
                needsBluetoothPermission = kind == OutputDeviceKind.BLUETOOTH && btPermMissing && codecName == null
            )
        }
            .distinctBy { it.kind to it.name }
            .sortedBy {
                when (it.kind) {
                    OutputDeviceKind.USB_DAC -> 0
                    OutputDeviceKind.WIRED_HEADSET -> 1
                    OutputDeviceKind.BLUETOOTH -> 2
                    OutputDeviceKind.SPEAKER -> 3
                }
            }

        return mapped.ifEmpty { listOf(fallbackSpeaker()) }
    }

    private fun formatSampleRate(hz: Int): String {
        val safe = if (hz > 0) hz else 48_000
        val khz = safe / 1000.0
        return if (khz % 1.0 == 0.0) "${khz.toInt()} kHz" else "${"%.1f".format(khz)} kHz"
    }

    private fun fallbackSpeaker() = DetectedAudioDevice(
        id = 0,
        name = "Phone Stereo Speakers",
        detail = "Android AudioTrack Float32",
        maxSampleRateLabel = "48 kHz",
        kind = OutputDeviceKind.SPEAKER,
        supportsBitPerfect = false,
        negotiatedSampleRateHz = 48_000
    )
}
