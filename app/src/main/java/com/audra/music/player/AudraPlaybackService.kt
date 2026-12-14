package com.audra.music.player

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.annotation.OptIn
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.Format
import androidx.media3.common.ForwardingPlayer
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.okhttp.OkHttpDataSource
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.analytics.AnalyticsListener
import androidx.media3.exoplayer.audio.AudioSink
import androidx.media3.exoplayer.audio.DefaultAudioSink
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import com.audra.music.MainActivity
import com.audra.music.data.model.AudioFormatInfo
import com.audra.music.data.model.QualityTier
import com.audra.music.data.remote.AudraNewPipeDownloader
import okhttp3.ConnectionPool
import okhttp3.OkHttpClient
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

@OptIn(UnstableApi::class)
class AudraPlaybackService : MediaSessionService() {

    private var mediaSession: MediaSession? = null
    private lateinit var player: ExoPlayer
    private val dsp = AudraAudioDsp()
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    override fun onCreate() {
        super.onCreate()

        // Configure Float32 high-precision internal PCM audio sink
        val renderersFactory = object : DefaultRenderersFactory(this) {
            override fun buildAudioSink(
                context: Context,
                enableFloatOutput: Boolean,
                enableAudioTrackPlaybackParams: Boolean
            ): AudioSink {
                return DefaultAudioSink.Builder(context)
                    .setEnableFloatOutput(true)
                    .setEnableAudioTrackPlaybackParams(enableAudioTrackPlaybackParams)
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
                val info = format.toAudraAudioFormat()
                val detail = buildString {
                    append(info.compactSpec)
                    if (format.channelCount > 0) append(" • ${format.channelCount}ch")
                }
                AudraEngineBridge.setLiveFormat(info, detail)
            }
        })

        // Attach immediately if session id is already ready
        if (player.audioSessionId != C.AUDIO_SESSION_ID_UNSET && player.audioSessionId > 0) {
            dsp.attachToSession(player.audioSessionId, AudraEngineBridge.dspConfig.value)
            AudraEngineBridge.setDspAttached(dsp.isAttached)
        }

        serviceScope.launch {
            AudraEngineBridge.dspConfig.collectLatest { cfg ->
                if (player.audioSessionId != C.AUDIO_SESSION_ID_UNSET && player.audioSessionId > 0) {
                    dsp.attachToSession(player.audioSessionId, cfg)
                    AudraEngineBridge.setDspAttached(dsp.isAttached)
                }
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

        mediaSession = MediaSession.Builder(this, sessionPlayer)
            .setSessionActivity(sessionActivityIntent)
            .setCallback(object : MediaSession.Callback {
                override fun onConnect(
                    session: MediaSession,
                    controller: MediaSession.ControllerInfo
                ): MediaSession.ConnectionResult {
                    // Full control for Audra's own UI process
                    if (controller.packageName == packageName) {
                        return MediaSession.ConnectionResult.AcceptedResultBuilder(session).build()
                    }
                    // External controllers (SystemUI lockscreen, notification, Bluetooth, WearOS) get full transport controls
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
                        .setAvailablePlayerCommands(restrictedPlayerCommands)
                        .build()
                }
            })
            .build()
    }

    /**
     * Exposes Next & Previous transport commands to Android Lockscreen, Notification Shade,
     * and Bluetooth media controls even while ExoPlayer plays one resolved stream at a time,
     * forwarding skip requests directly to Audra's 2-tier Queue & Radio engine.
     */
    private class QueueForwardingPlayer(inner: ExoPlayer) : ForwardingPlayer(inner) {
        private val listenerMap = mutableMapOf<Player.Listener, Player.Listener>()

        private fun augmentCommands(base: Player.Commands): Player.Commands {
            return base.buildUpon()
                .addAll(
                    Player.COMMAND_SEEK_TO_NEXT,
                    Player.COMMAND_SEEK_TO_NEXT_MEDIA_ITEM,
                    Player.COMMAND_SEEK_TO_PREVIOUS,
                    Player.COMMAND_SEEK_TO_PREVIOUS_MEDIA_ITEM
                )
                .build()
        }

        override fun getAvailableCommands(): Player.Commands =
            augmentCommands(super.getAvailableCommands())

        override fun isCommandAvailable(command: Int): Boolean {
            return when (command) {
                Player.COMMAND_SEEK_TO_NEXT,
                Player.COMMAND_SEEK_TO_NEXT_MEDIA_ITEM,
                Player.COMMAND_SEEK_TO_PREVIOUS,
                Player.COMMAND_SEEK_TO_PREVIOUS_MEDIA_ITEM -> true
                else -> super.isCommandAvailable(command)
            }
        }

        override fun hasNextMediaItem(): Boolean = true

        override fun hasPreviousMediaItem(): Boolean = true

        override fun seekToNext() {
            AudraEngineBridge.requestSkipNext()
        }

        override fun seekToNextMediaItem() {
            AudraEngineBridge.requestSkipNext()
        }

        override fun seekToPrevious() {
            AudraEngineBridge.requestSkipPrevious()
        }

        override fun seekToPreviousMediaItem() {
            AudraEngineBridge.requestSkipPrevious()
        }

        override fun addListener(listener: Player.Listener) {
            val wrapped = object : Player.Listener by listener {
                override fun onAvailableCommandsChanged(availableCommands: Player.Commands) {
                    listener.onAvailableCommandsChanged(augmentCommands(availableCommands))
                }
            }
            listenerMap[listener] = wrapped
            super.addListener(wrapped)
        }

        override fun removeListener(listener: Player.Listener) {
            val wrapped = listenerMap.remove(listener) ?: listener
            super.removeListener(wrapped)
        }
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? {
        return mediaSession
    }

    override fun onTaskRemoved(rootIntent: Intent?) {
        val currentPlayer = mediaSession?.player
        if (currentPlayer == null || !currentPlayer.playWhenReady || currentPlayer.playbackState == Player.STATE_ENDED) {
            stopSelf()
        }
    }

    override fun onDestroy() {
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
}
