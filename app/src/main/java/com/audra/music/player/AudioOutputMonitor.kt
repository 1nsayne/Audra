package com.audra.music.player

import android.content.Context
import android.media.AudioDeviceCallback
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.os.Build
import com.audra.music.data.model.DetectedAudioDevice
import com.audra.music.data.model.OutputDeviceKind
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

class AudioOutputMonitor(context: Context) {

    private val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager

    private val _devices = MutableStateFlow(scanOutputDevices())
    val devices: StateFlow<List<DetectedAudioDevice>> = _devices.asStateFlow()

    private val callback = object : AudioDeviceCallback() {
        override fun onAudioDevicesAdded(addedDevices: Array<out AudioDeviceInfo>?) {
            _devices.value = scanOutputDevices()
        }

        override fun onAudioDevicesRemoved(removedDevices: Array<out AudioDeviceInfo>?) {
            _devices.value = scanOutputDevices()
        }
    }

    init {
        audioManager.registerAudioDeviceCallback(callback, null)
    }

    fun release() {
        runCatching { audioManager.unregisterAudioDeviceCallback(callback) }
    }

    fun preferredDevice(list: List<DetectedAudioDevice> = _devices.value): DetectedAudioDevice {
        return list.firstOrNull { it.kind == OutputDeviceKind.USB_DAC }
            ?: list.firstOrNull { it.kind == OutputDeviceKind.WIRED_HEADSET }
            ?: list.firstOrNull { it.kind == OutputDeviceKind.BLUETOOTH }
            ?: list.firstOrNull()
            ?: fallbackSpeaker()
    }

    private fun scanOutputDevices(): List<DetectedAudioDevice> {
        val raw = runCatching {
            audioManager.getDevices(AudioManager.GET_DEVICES_OUTPUTS)
        }.getOrNull().orEmpty()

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

            val maxRate = info.sampleRates.maxOrNull() ?: when (kind) {
                OutputDeviceKind.USB_DAC -> 192000
                OutputDeviceKind.BLUETOOTH -> 96000
                else -> 48000
            }
            val rateLabel = if (maxRate >= 1000) {
                val khz = maxRate / 1000.0
                if (khz % 1.0 == 0.0) "${khz.toInt()} kHz" else "${"%.1f".format(khz)} kHz"
            } else "48 kHz"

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
                kind == OutputDeviceKind.USB_DAC -> "USB-C Audio DAC"
                kind == OutputDeviceKind.WIRED_HEADSET -> "Wired Headphones"
                else -> "Bluetooth Audio"
            }

            val detail = when (kind) {
                OutputDeviceKind.USB_DAC -> "USB Audio Direct Output"
                OutputDeviceKind.BLUETOOTH -> "Bluetooth A2DP / Hi-Res Wireless"
                OutputDeviceKind.WIRED_HEADSET -> "Direct Wired Analog Output"
                OutputDeviceKind.SPEAKER -> "Android AudioTrack Float32"
            }

            DetectedAudioDevice(
                id = info.id,
                name = displayName,
                detail = detail,
                maxSampleRateLabel = rateLabel,
                kind = kind,
                supportsBitPerfect = kind == OutputDeviceKind.USB_DAC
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

    private fun fallbackSpeaker() = DetectedAudioDevice(
        id = 0,
        name = "Phone Stereo Speakers",
        detail = "Android AudioTrack Float32",
        maxSampleRateLabel = "48 kHz",
        kind = OutputDeviceKind.SPEAKER,
        supportsBitPerfect = false
    )
}
