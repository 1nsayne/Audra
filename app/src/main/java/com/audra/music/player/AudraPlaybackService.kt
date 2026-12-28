package com.audra.music.player

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.media.AudioDeviceInfo
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioMixerAttributes
import android.os.Build
import android.os.Bundle
import androidx.annotation.OptIn
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.Format
import androidx.media3.common.ForwardingSimpleBasePlayer
import androidx.media3.common.MediaItem
import androidx.media3.common.Metadata
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.container.MdtaMetadataEntry
import androidx.media3.extractor.metadata.id3.InternalFrame
import androidx.media3.extractor.metadata.id3.TextInformationFrame
import com.google.common.util.concurrent.Futures
import com.google.common.util.concurrent.ListenableFuture
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.okhttp.OkHttpDataSource
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.analytics.AnalyticsListener
import androidx.media3.exoplayer.audio.AudioSink
import androidx.media3.exoplayer.audio.DefaultAudioSink
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.session.CommandButton
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import androidx.media3.session.SessionCommand
import androidx.media3.session.SessionResult
import com.audra.music.MainActivity
import com.audra.music.R
import com.audra.music.data.model.AudioFormatInfo
import com.audra.music.data.model.QualityTier
import com.audra.music.data.model.RepeatMode
import com.audra.music.data.remote.AudraNewPipeDownloader
import okhttp3.ConnectionPool
import okhttp3.OkHttpClient
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch

@OptIn(UnstableApi::class)
class AudraPlaybackService : MediaSessionService() {

    companion object {
        private const val ACTION_TOGGLE_SHUFFLE = "com.audra.music.ACTION_TOGGLE_SHUFFLE"
        private const val ACTION_CYCLE_REPEAT = "com.audra.music.ACTION_CYCLE_REPEAT"
    }

    private var mediaSession: MediaSession? = null
    private lateinit var player: ExoPlayer
    private val dsp = AudraAudioDsp()
    private val loudnessProcessor = AudraLoudnessAudioProcessor()
    private val spectrumProcessor = AudraSpectrumAudioProcessor()
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var lastAudioInputFormat: Format? = null
    private var lastPreferredMixerDevice: AudioDeviceInfo? = null

    override fun onCreate() {
        super.onCreate()

        val initialCfg = AudraEngineBridge.dspConfig.value
        loudnessProcessor.setEnabled(initialCfg.loudnessNormalization && !initialCfg.bitPerfectEnabled)
        AudraEngineBridge.onLateLoudnessDb = { db ->
            loudnessProcessor.onLateLoudnessDbHint(db)
        }

        // Configure Float32 high-precision internal PCM audio sink + loudness normalizer + real-time bit-transparent FFT tap
        val renderersFactory = object : DefaultRenderersFactory(this) {
            override fun buildAudioSink(
                context: Context,
                enableFloatOutput: Boolean,
                enableAudioTrackPlaybackParams: Boolean
            ): AudioSink {
                return DefaultAudioSink.Builder(context)
                    .setEnableFloatOutput(true)
                    .setEnableAudioTrackPlaybackParams(enableAudioTrackPlaybackParams)
                    .setAudioProcessors(arrayOf(loudnessProcessor, spectrumProcessor))
                    .build()
            }
        }.setExtensionRendererMode(DefaultRenderersFactory.EXTENSION_RENDERER_MODE_PREFER)

        val audioAttributes = AudioAttributes.Builder()
            .setUsage(C.USAGE_MEDIA)
            .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
            .build()

        val okHttpClient = OkHttpClient.Builder()
            .connectionPool(ConnectionPool(8, 5, TimeUnit.MINUTES))
            .connectTimeout(12, TimeUnit.SECONDS)
            .readTimeout(25, TimeUnit.SECONDS)
            .followRedirects(true)
            .followSslRedirects(true)
            .build()

        // Fast-start LoadControl (450ms initial playback threshold vs ExoPlayer's 2500ms default)
        // with a generous 60s forward RAM buffer for uninterrupted playback on unstable networks.
        val loadControl = DefaultLoadControl.Builder()
            .setBufferDurationsMs(
                15_000,
                60_000,
                450,
                1_000
            )
            .build()

        val httpFactory = OkHttpDataSource.Factory(okHttpClient)
            .setUserAgent(AudraNewPipeDownloader.DEFAULT_USER_AGENT)
        val dataSourceFactory = DefaultDataSource.Factory(this, httpFactory)

        player = ExoPlayer.Builder(this, renderersFactory)
            .setLoadControl(loadControl)
            .setMediaSourceFactory(DefaultMediaSourceFactory(dataSourceFactory))
            .setAudioAttributes(audioAttributes, true)
            .setHandleAudioBecomingNoisy(true)
            .setWakeMode(C.WAKE_MODE_LOCAL)
            .build()

        player.addAnalyticsListener(object : AnalyticsListener {
            override fun onAudioSessionIdChanged(
                eventTime: AnalyticsListener.EventTime,
                audioSessionId: Int
            ) {
                dsp.attachToSession(audioSessionId, AudraEngineBridge.dspConfig.value)
                AudraEngineBridge.setDspAttached(dsp.isAttached)
            }

            override fun onAudioInputFormatChanged(
                eventTime: AnalyticsListener.EventTime,
                format: Format,
                decoderReuseEvaluation: androidx.media3.exoplayer.DecoderReuseEvaluation?
            ) {
                lastAudioInputFormat = format
                val info = format.toAudraAudioFormat()
                val detail = buildString {
                    append(info.compactSpec)
                    if (format.channelCount > 0) append(" • ${format.channelCount}ch")
                }
                AudraEngineBridge.setLiveFormat(info, detail)
                extractReplayGainHint(format.metadata)?.let { (gainDb, isR128) ->
                    loudnessProcessor.onReplayGainHint(gainDb, isR128)
                }
                applyPreferredHiResMixer(format, AudraEngineBridge.dspConfig.value)
            }
        })

        player.addListener(object : Player.Listener {
            override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
                if (reason == Player.MEDIA_ITEM_TRANSITION_REASON_REPEAT) return
                val rawDb = mediaItem?.mediaMetadata?.extras?.getFloat(
                    AudraLoudnessAudioProcessor.EXTRA_LOUDNESS_DB,
                    Float.NaN
                )
                loudnessProcessor.onTrackChanged(rawDb?.takeIf { !it.isNaN() && it.isFinite() })
            }

            override fun onMetadata(metadata: Metadata) {
                extractReplayGainHint(metadata)?.let { (gainDb, isR128) ->
                    loudnessProcessor.onReplayGainHint(gainDb, isR128)
                }
            }
        })

        // Attach immediately if session id is already ready
        if (player.audioSessionId != C.AUDIO_SESSION_ID_UNSET && player.audioSessionId > 0) {
            dsp.attachToSession(player.audioSessionId, AudraEngineBridge.dspConfig.value)
            AudraEngineBridge.setDspAttached(dsp.isAttached)
        }

        serviceScope.launch {
            AudraEngineBridge.dspConfig.collectLatest { cfg ->
                loudnessProcessor.setEnabled(cfg.loudnessNormalization && !cfg.bitPerfectEnabled)
                runCatching { player.skipSilenceEnabled = cfg.skipSilence && !cfg.bitPerfectEnabled }
                if (player.audioSessionId != C.AUDIO_SESSION_ID_UNSET && player.audioSessionId > 0) {
                    dsp.attachToSession(player.audioSessionId, cfg)
                    AudraEngineBridge.setDspAttached(dsp.isAttached)
                }
                applyPreferredHiResMixer(lastAudioInputFormat, cfg)
            }
        }

        serviceScope.launch {
            AudraEngineBridge.activeOutputDevice.collectLatest {
                applyPreferredHiResMixer(lastAudioInputFormat, AudraEngineBridge.dspConfig.value)
            }
        }

        val sessionActivityIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        val sessionPlayer = QueueForwardingPlayer(player)
        val initialButtons = buildNotificationButtons(
            shuffleEnabled = AudraEngineBridge.shuffleEnabled.value,
            repeatMode = AudraEngineBridge.repeatMode.value
        )

        mediaSession = MediaSession.Builder(this, sessionPlayer)
            .setSessionActivity(sessionActivityIntent)
            .setMediaButtonPreferences(initialButtons)
            .setCallback(object : MediaSession.Callback {
                override fun onConnect(
                    session: MediaSession,
                    controller: MediaSession.ControllerInfo
                ): MediaSession.ConnectionResult {
                    val sessionCommands = MediaSession.ConnectionResult.DEFAULT_SESSION_COMMANDS
                        .buildUpon()
                        .add(SessionCommand(ACTION_TOGGLE_SHUFFLE, Bundle.EMPTY))
                        .add(SessionCommand(ACTION_CYCLE_REPEAT, Bundle.EMPTY))
                        .build()
                    val currentButtons = buildNotificationButtons(
                        shuffleEnabled = AudraEngineBridge.shuffleEnabled.value,
                        repeatMode = AudraEngineBridge.repeatMode.value
                    )

                    // Full control for Audra's own UI process
                    if (controller.packageName == packageName) {
                        return MediaSession.ConnectionResult.AcceptedResultBuilder(session)
                            .setAvailableSessionCommands(sessionCommands)
                            .setMediaButtonPreferences(currentButtons)
                            .build()
                    }
                    // External controllers (SystemUI lockscreen, notification, Bluetooth, WearOS) get full transport + Shuffle/Repeat controls
                    val restrictedPlayerCommands = MediaSession.ConnectionResult.DEFAULT_PLAYER_COMMANDS
                        .buildUpon()
                        .addAll(
                            Player.COMMAND_SEEK_TO_NEXT,
                            Player.COMMAND_SEEK_TO_NEXT_MEDIA_ITEM,
                            Player.COMMAND_SEEK_TO_PREVIOUS,
                            Player.COMMAND_SEEK_TO_PREVIOUS_MEDIA_ITEM
                        )
                        .remove(Player.COMMAND_SET_MEDIA_ITEM)
                        .remove(Player.COMMAND_CHANGE_MEDIA_ITEMS)
                        .remove(Player.COMMAND_SET_PLAYLIST_METADATA)
                        .build()
                    return MediaSession.ConnectionResult.AcceptedResultBuilder(session)
                        .setAvailableSessionCommands(sessionCommands)
                        .setAvailablePlayerCommands(restrictedPlayerCommands)
                        .setMediaButtonPreferences(currentButtons)
                        .build()
                }

                override fun onCustomCommand(
                    session: MediaSession,
                    controller: MediaSession.ControllerInfo,
                    customCommand: SessionCommand,
                    args: Bundle
                ): ListenableFuture<SessionResult> {
                    when (customCommand.customAction) {
                        ACTION_TOGGLE_SHUFFLE -> {
                            val handled = AudraEngineBridge.requestToggleShuffle()
                            if (!handled) {
                                AudraEngineBridge.updatePlaybackModes(
                                    shuffle = !AudraEngineBridge.shuffleEnabled.value,
                                    repeat = AudraEngineBridge.repeatMode.value
                                )
                            }
                            return Futures.immediateFuture(SessionResult(SessionResult.RESULT_SUCCESS))
                        }

                        ACTION_CYCLE_REPEAT -> {
                            val handled = AudraEngineBridge.requestCycleRepeat()
                            if (!handled) {
                                val nextRepeat = when (AudraEngineBridge.repeatMode.value) {
                                    RepeatMode.OFF -> RepeatMode.ALL
                                    RepeatMode.ALL -> RepeatMode.ONE
                                    RepeatMode.ONE -> RepeatMode.OFF
                                }
                                player.repeatMode = if (nextRepeat == RepeatMode.ONE) {
                                    Player.REPEAT_MODE_ONE
                                } else {
                                    Player.REPEAT_MODE_OFF
                                }
                                AudraEngineBridge.updatePlaybackModes(
                                    shuffle = AudraEngineBridge.shuffleEnabled.value,
                                    repeat = nextRepeat
                                )
                            }
                            return Futures.immediateFuture(SessionResult(SessionResult.RESULT_SUCCESS))
                        }
                    }
                    return super.onCustomCommand(session, controller, customCommand, args)
                }
            })
            .build()

        serviceScope.launch {
            combine(
                AudraEngineBridge.shuffleEnabled,
                AudraEngineBridge.repeatMode
            ) { shuffle, repeat -> shuffle to repeat }.collectLatest { (shuffle, repeat) ->
                mediaSession?.setMediaButtonPreferences(
                    buildNotificationButtons(shuffleEnabled = shuffle, repeatMode = repeat)
                )
            }
        }
    }

    private fun buildNotificationButtons(
        shuffleEnabled: Boolean,
        repeatMode: RepeatMode
    ): List<CommandButton> {
        val shuffleIcon = if (shuffleEnabled) CommandButton.ICON_SHUFFLE_ON else CommandButton.ICON_SHUFFLE_OFF
        val shuffleDrawable = if (shuffleEnabled) R.drawable.ic_notif_shuffle_on else R.drawable.ic_notif_shuffle_off
        val shuffleButton = CommandButton.Builder(shuffleIcon)
            .setCustomIconResId(shuffleDrawable)
            .setDisplayName(if (shuffleEnabled) "Shuffle on" else "Shuffle")
            .setSessionCommand(SessionCommand(ACTION_TOGGLE_SHUFFLE, Bundle.EMPTY))
            .setSlots(CommandButton.SLOT_BACK_SECONDARY)
            .build()

        val repeatIcon = when (repeatMode) {
            RepeatMode.OFF -> CommandButton.ICON_REPEAT_OFF
            RepeatMode.ALL -> CommandButton.ICON_REPEAT_ALL
            RepeatMode.ONE -> CommandButton.ICON_REPEAT_ONE
        }
        val repeatDrawable = when (repeatMode) {
            RepeatMode.OFF -> R.drawable.ic_notif_repeat_off
            RepeatMode.ALL -> R.drawable.ic_notif_repeat_all
            RepeatMode.ONE -> R.drawable.ic_notif_repeat_one
        }
        val repeatName = when (repeatMode) {
            RepeatMode.OFF -> "Repeat off"
            RepeatMode.ALL -> "Repeat all"
            RepeatMode.ONE -> "Repeat one"
        }
        val repeatButton = CommandButton.Builder(repeatIcon)
            .setCustomIconResId(repeatDrawable)
            .setDisplayName(repeatName)
            .setSessionCommand(SessionCommand(ACTION_CYCLE_REPEAT, Bundle.EMPTY))
            .setSlots(CommandButton.SLOT_FORWARD_SECONDARY)
            .build()

        return listOf(shuffleButton, repeatButton)
    }

    /**
     * Uses Media3's official [ForwardingSimpleBasePlayer] so every [Player.Listener] event
     * (`onIsPlayingChanged`, `onPlayWhenReadyChanged`, `onPlaybackStateChanged`, metadata,
     * errors, etc.) propagates cleanly to [MediaSession] and [androidx.media3.session.MediaController],
     * while always exposing Next & Previous buttons on Lockscreen, Notification Shade, and Bluetooth
     * controls and forwarding skip commands to Audra's 2-tier Queue & Radio engine.
     */
    private class QueueForwardingPlayer(inner: ExoPlayer) : ForwardingSimpleBasePlayer(inner) {

        override fun getState(): State {
            val base = super.getState()
            val augmentedCommands = base.availableCommands
                .buildUpon()
                .addAll(
                    COMMAND_SEEK_TO_NEXT,
                    COMMAND_SEEK_TO_NEXT_MEDIA_ITEM,
                    COMMAND_SEEK_TO_PREVIOUS,
                    COMMAND_SEEK_TO_PREVIOUS_MEDIA_ITEM
                )
                .build()
            return base.buildUpon()
                .setAvailableCommands(augmentedCommands)
                .build()
        }

        override fun handleSeek(
            mediaItemIndex: Int,
            positionMs: Long,
            seekCommand: Int
        ): ListenableFuture<*> {
            return when (seekCommand) {
                COMMAND_SEEK_TO_NEXT,
                COMMAND_SEEK_TO_NEXT_MEDIA_ITEM -> {
                    AudraEngineBridge.requestSkipNext()
                    Futures.immediateVoidFuture()
                }
                COMMAND_SEEK_TO_PREVIOUS,
                COMMAND_SEEK_TO_PREVIOUS_MEDIA_ITEM -> {
                    AudraEngineBridge.requestSkipPrevious()
                    Futures.immediateVoidFuture()
                }
                else -> super.handleSeek(mediaItemIndex, positionMs, seekCommand)
            }
        }
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? {
        return mediaSession
    }

    override fun onTaskRemoved(rootIntent: Intent?) {
        val currentPlayer = mediaSession?.player
        val stopOnClose = AudraEngineBridge.dspConfig.value.stopMusicOnCloseFromRecents
        if (stopOnClose) {
            runCatching { currentPlayer?.pause() }
            stopSelf()
            return
        }
        if (currentPlayer == null || !currentPlayer.playWhenReady || currentPlayer.playbackState == Player.STATE_ENDED) {
            stopSelf()
        }
    }

    override fun onDestroy() {
        AudraEngineBridge.onLateLoudnessDb = null
        clearPreferredHiResMixer()
        serviceScope.cancel()
        dsp.release()
        AudraEngineBridge.setDspAttached(false)
        mediaSession?.run {
            player.release()
            release()
            mediaSession = null
        }
        super.onDestroy()
    }

    private fun Format.toAudraAudioFormat(): AudioFormatInfo {
        val mime = (sampleMimeType ?: containerMimeType ?: "audio/mpeg").lowercase()
        val codecName = when {
            mime.contains("flac") -> "FLAC"
            mime.contains("alac") -> "ALAC"
            mime.contains("opus") -> "OPUS"
            mime.contains("vorbis") -> "OGG"
            mime.contains("raw") -> "WAV"
            mime.contains("mp4a") || mime.contains("aac") -> "AAC"
            else -> "MP3"
        }

        val bitDepth = when (pcmEncoding) {
            C.ENCODING_PCM_8BIT -> 8
            C.ENCODING_PCM_16BIT -> 16
            C.ENCODING_PCM_24BIT, C.ENCODING_PCM_24BIT_BIG_ENDIAN -> 24
            C.ENCODING_PCM_32BIT, C.ENCODING_PCM_32BIT_BIG_ENDIAN, C.ENCODING_PCM_FLOAT -> 32
            else -> if (codecName in setOf("FLAC", "ALAC", "WAV")) 16 else null
        }

        val rate = if (sampleRate != Format.NO_VALUE && sampleRate > 0) sampleRate else 44100
        val kbps = when {
            bitrate != Format.NO_VALUE && bitrate > 0 -> bitrate / 1000
            averageBitrate != Format.NO_VALUE && averageBitrate > 0 -> averageBitrate / 1000
            else -> 0
        }

        val isLossless = codecName in setOf("FLAC", "ALAC", "WAV")
        val isHiRes = isLossless && (rate > 48000 || (bitDepth ?: 16) >= 24)
        val tier = when {
            isHiRes -> QualityTier.HI_RES_LOSSLESS
            isLossless -> QualityTier.LOSSLESS
            kbps >= 256 || codecName == "OPUS" -> QualityTier.HIGH_RES_STREAM
            else -> QualityTier.STANDARD
        }

        return AudioFormatInfo(
            codec = codecName,
            bitDepth = bitDepth,
            sampleRateHz = rate,
            bitrateKbps = kbps,
            qualityTier = tier,
            bitPerfectEligible = isLossless
        )
    }

    /**
     * Parses embedded ReplayGain or Opus R128 loudness tags from local `.flac`, `.mp3`, `.ogg`,
     * `.opus`, or `.m4a` container metadata. Returns `(gainDb, isR128)` with track gain prioritized
     * over album gain, or `null` when the file carries no loudness metadata.
     */
    @Suppress("DEPRECATION")
    private fun extractReplayGainHint(metadata: Metadata?): Pair<Float, Boolean>? {
        val rgMode = AudraEngineBridge.dspConfig.value.replayGainMode.uppercase()
        if (rgMode == "OFF") return null
        if (metadata == null || metadata.length() == 0) return null
        var trackRgDb: Float? = null
        var trackR128Db: Float? = null
        var albumRgDb: Float? = null
        var albumR128Db: Float? = null

        for (i in 0 until metadata.length()) {
            when (val entry = metadata.get(i)) {
                is androidx.media3.extractor.metadata.flac.VorbisComment -> {
                    when (entry.key.trim().uppercase()) {
                        "REPLAYGAIN_TRACK_GAIN" -> parseGainDbString(entry.value)?.let { trackRgDb = it }
                        "REPLAYGAIN_ALBUM_GAIN" -> parseGainDbString(entry.value)?.let { albumRgDb = it }
                        "R128_TRACK_GAIN" -> parseR128GainString(entry.value)?.let { trackR128Db = it }
                        "R128_ALBUM_GAIN" -> parseR128GainString(entry.value)?.let { albumR128Db = it }
                    }
                }
                is TextInformationFrame -> {
                    if (entry.id.equals("TXXX", ignoreCase = true)) {
                        val desc = entry.description?.trim()?.uppercase().orEmpty()
                        val rawVal = entry.values.firstOrNull().orEmpty()
                        when (desc) {
                            "REPLAYGAIN_TRACK_GAIN" -> parseGainDbString(rawVal)?.let { trackRgDb = it }
                            "REPLAYGAIN_ALBUM_GAIN" -> parseGainDbString(rawVal)?.let { albumRgDb = it }
                        }
                    }
                }
                is InternalFrame -> {
                    when (entry.description.trim().uppercase()) {
                        "REPLAYGAIN_TRACK_GAIN" -> parseGainDbString(entry.text)?.let { trackRgDb = it }
                        "REPLAYGAIN_ALBUM_GAIN" -> parseGainDbString(entry.text)?.let { albumRgDb = it }
                    }
                }
                is MdtaMetadataEntry -> {
                    if (entry.typeIndicator == MdtaMetadataEntry.TYPE_INDICATOR_STRING) {
                        val keyUpper = entry.key.trim().uppercase()
                        val rawVal = runCatching { entry.value.toString(Charsets.UTF_8) }.getOrNull().orEmpty()
                        when {
                            keyUpper.endsWith("REPLAYGAIN_TRACK_GAIN") ->
                                parseGainDbString(rawVal)?.let { trackRgDb = it }
                            keyUpper.endsWith("REPLAYGAIN_ALBUM_GAIN") ->
                                parseGainDbString(rawVal)?.let { albumRgDb = it }
                        }
                    }
                }
            }
        }

        return when (rgMode) {
            "ALBUM" -> when {
                albumRgDb != null -> albumRgDb!! to false
                albumR128Db != null -> albumR128Db!! to true
                trackRgDb != null -> trackRgDb!! to false
                trackR128Db != null -> trackR128Db!! to true
                else -> null
            }
            "SMART" -> {
                val preferAlbum = !AudraEngineBridge.shuffleEnabled.value
                if (preferAlbum && (albumRgDb != null || albumR128Db != null)) {
                    if (albumRgDb != null) albumRgDb!! to false else albumR128Db!! to true
                } else when {
                    trackRgDb != null -> trackRgDb!! to false
                    trackR128Db != null -> trackR128Db!! to true
                    albumRgDb != null -> albumRgDb!! to false
                    albumR128Db != null -> albumR128Db!! to true
                    else -> null
                }
            }
            else -> when { // TRACK
                trackRgDb != null -> trackRgDb!! to false
                trackR128Db != null -> trackR128Db!! to true
                albumRgDb != null -> albumRgDb!! to false
                albumR128Db != null -> albumR128Db!! to true
                else -> null
            }
        }
    }

    private fun parseGainDbString(raw: String): Float? {
        val cleaned = raw.trim()
            .replace("dB", "", ignoreCase = true)
            .replace(',', '.')
            .trim()
        return cleaned.toFloatOrNull()?.takeIf { it.isFinite() && it in -30f..30f }
    }

    private fun parseR128GainString(raw: String): Float? {
        val q78 = raw.trim().toIntOrNull() ?: return null
        val db = q78 / 256f
        return db.takeIf { it.isFinite() && it in -30f..30f }
    }

    /**
     * On Android 14+ (API 34+), requests native unresampled Hi-Res PCM or Bit-Perfect mixer
     * attributes on USB DAC / LHDCv5 / LDAC Bluetooth sinks so AudioFlinger avoids downsampling
     * 24-bit / 96–192 kHz tracks down to 48 kHz before output or Bluetooth encoding.
     */
    private fun applyPreferredHiResMixer(format: Format?, cfg: DspConfig) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            AudraEngineBridge.setLiveMixerSummary(null)
            return
        }
        val audioManager = getSystemService(Context.AUDIO_SERVICE) as? AudioManager ?: return
        val platformAttrs = android.media.AudioAttributes.Builder()
            .setUsage(android.media.AudioAttributes.USAGE_MEDIA)
            .setContentType(android.media.AudioAttributes.CONTENT_TYPE_MUSIC)
            .build()

        val desiredDevice = AudraEngineBridge.activeOutputDevice.value
        val outputDevices = runCatching {
            audioManager.getDevices(AudioManager.GET_DEVICES_OUTPUTS)
        }.getOrNull().orEmpty()

        val targetInfo = outputDevices.firstOrNull { desiredDevice != null && it.id == desiredDevice.id }
            ?: outputDevices.firstOrNull {
                it.type == AudioDeviceInfo.TYPE_USB_DEVICE ||
                    it.type == AudioDeviceInfo.TYPE_USB_HEADSET ||
                    it.type == AudioDeviceInfo.TYPE_BLUETOOTH_A2DP ||
                    it.type == AudioDeviceInfo.TYPE_BLE_HEADSET
            }

        if (targetInfo == null) {
            clearPreferredHiResMixer()
            return
        }

        val trackRate = format?.sampleRate?.takeIf { it > 0 } ?: 48_000
        val trackIsHiRes = trackRate > 48_000 ||
            format?.pcmEncoding in setOf(
                C.ENCODING_PCM_24BIT,
                C.ENCODING_PCM_24BIT_BIG_ENDIAN,
                C.ENCODING_PCM_32BIT,
                C.ENCODING_PCM_32BIT_BIG_ENDIAN,
                C.ENCODING_PCM_FLOAT
            )

        val eligibleSink = targetInfo.type == AudioDeviceInfo.TYPE_USB_DEVICE ||
            targetInfo.type == AudioDeviceInfo.TYPE_USB_HEADSET ||
            targetInfo.type == AudioDeviceInfo.TYPE_BLUETOOTH_A2DP ||
            targetInfo.type == AudioDeviceInfo.TYPE_BLE_HEADSET

        if (!eligibleSink || (!trackIsHiRes && !cfg.bitPerfectEnabled)) {
            clearPreferredHiResMixer()
            return
        }

        val supported = runCatching {
            audioManager.getSupportedMixerAttributes(targetInfo)
        }.getOrNull().orEmpty()

        // SAFETY: Never request MIXER_BEHAVIOR_BIT_PERFECT on Android 14+.
        // Android AudioFlinger completely bypasses software volume attenuation in
        // MIXER_BEHAVIOR_BIT_PERFECT, blasting 100% full-scale 0 dBFS into USB-C DACs/earphones
        // that lack hardware UAC2 volume knobs. Use MIXER_BEHAVIOR_DEFAULT at native sample rate
        // + Float32/24-bit precision instead so Hi-Res stays unresampled AND volume stays safe!
        val safeMixers = supported.filter {
            it.mixerBehavior != AudioMixerAttributes.MIXER_BEHAVIOR_BIT_PERFECT
        }

        if (safeMixers.isEmpty()) {
            runCatching { audioManager.clearPreferredMixerAttributes(platformAttrs, targetInfo) }
            clearPreferredHiResMixer()
            return
        }

        val best = safeMixers.maxByOrNull { attr ->
            val af = attr.format
            val rate = af.sampleRate
            val enc = af.encoding
            val rateScore = when {
                rate == trackRate -> 1_000_000
                rate in 48_001..trackRate -> 500_000 + rate
                rate > trackRate -> 250_000 - (rate - trackRate) / 10
                else -> rate
            }
            val encScore = when (enc) {
                AudioFormat.ENCODING_PCM_FLOAT -> 40_000
                AudioFormat.ENCODING_PCM_32BIT -> 35_000
                AudioFormat.ENCODING_PCM_24BIT_PACKED -> 30_000
                AudioFormat.ENCODING_PCM_16BIT -> 10_000
                else -> 0
            }
            rateScore + encScore
        } ?: return

        if (lastPreferredMixerDevice != null && lastPreferredMixerDevice?.id != targetInfo.id) {
            clearPreferredHiResMixer()
        }

        val applied = runCatching {
            audioManager.setPreferredMixerAttributes(platformAttrs, targetInfo, best)
        }.getOrDefault(false)

        if (applied) {
            lastPreferredMixerDevice = targetInfo
            val af = best.format
            val khz = af.sampleRate / 1000.0
            val rateStr = if (khz % 1.0 == 0.0) "${khz.toInt()} kHz" else "${"%.1f".format(khz)} kHz"
            val bitsStr = when (af.encoding) {
                AudioFormat.ENCODING_PCM_FLOAT, AudioFormat.ENCODING_PCM_32BIT -> "32-bit"
                AudioFormat.ENCODING_PCM_24BIT_PACKED -> "24-bit"
                else -> "16-bit"
            }
            val modeStr = if (cfg.bitPerfectEnabled) "Direct Hi-Res" else "Hi-Res Mixer"
            AudraEngineBridge.setLiveMixerSummary("$modeStr · $bitsStr / $rateStr")
        } else {
            AudraEngineBridge.setLiveMixerSummary(null)
        }
    }

    private fun clearPreferredHiResMixer() {
        val prev = lastPreferredMixerDevice ?: return
        lastPreferredMixerDevice = null
        AudraEngineBridge.setLiveMixerSummary(null)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            val audioManager = getSystemService(Context.AUDIO_SERVICE) as? AudioManager ?: return
            val platformAttrs = android.media.AudioAttributes.Builder()
                .setUsage(android.media.AudioAttributes.USAGE_MEDIA)
                .setContentType(android.media.AudioAttributes.CONTENT_TYPE_MUSIC)
                .build()
            runCatching { audioManager.clearPreferredMixerAttributes(platformAttrs, prev) }
        }
    }
}
