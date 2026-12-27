package com.audra.music.data.prefs

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.audraDataStore by preferencesDataStore(name = "audra_prefs")

data class PersistedAudraState(
    val favoriteIds: Set<String> = emptySet(),
    val pinnedCollectionIds: Set<String> = emptySet(),
    val localOnlyMode: Boolean = false,
    val amoledPureBlack: Boolean = true,
    val dynamicArtworkTheme: Boolean = true,
    val showBitrateBadges: Boolean = true,
    val playerVisualStyle: String = "CLASSIC",
    val vinylDeckFinish: String = "SILVER_STUDIO",
    val navBarStyle: String = "FLOATING_GLASS",
    val miniPlayerStyle: String = "COLORED_GLASS",
    val progressBarStyle: String = "SMOOTH",
    val nowPlayingBgStyle: String = "AMBIENT_WASH",
    val showSourcePillInPlayer: Boolean = true,
    val showInlineLyricsInPlayer: Boolean = true,
    val appThemeSurface: String = "AMOLED",
    val appFontStyle: String = "SYSTEM",
    val keepScreenOnMode: String = "OFF",
    val wifiStreamingQuality: String = "LOSSLESS",
    val cellularStreamingQuality: String = "MEDIUM",
    val downloadNetworkPolicy: String = "WIFI_AND_DATA",
    val appAccentStyle: String = "DYNAMIC",
    val customAccentArgb: Long = 0xFFFF3B6BL,
    val artworkCornerStyle: String = "ROUNDED",
    val uiDensity: String = "COMFORTABLE",
    val playerLayoutMode: String = "CLASSIC",
    val tonearmStyle: String = "REALISTIC",
    val tonearmColor: String = "SILVER",
    val playbackTimeStyle: String = "ELAPSED_TOTAL",
    val playButtonStyle: String = "CIRCLE",
    val particleEffect: String = "NONE",
    val smoothAlbumTransitions: Boolean = true,
    val animatedPlayButton: Boolean = true,
    val rotatingCircularArt: Boolean = true,
    val hapticFeedbackEnabled: Boolean = true,
    val swipeGesturesEnabled: Boolean = true,
    val pageTransitionsEnabled: Boolean = true,
    val lyricsTextSize: String = "MEDIUM",
    val lyricsAlignment: String = "LEFT",
    val lyricsHighlightStyle: String = "BRIGHT",
    val lyricsAutoScroll: Boolean = true,
    val lyricsShowTimestamps: Boolean = true,
    val lrclibSyncedLyrics: Boolean = true,
    val nowPlayingAmbientGlow: Boolean = true,
    val vinylTonearmMotion: Boolean = true,
    val homeSectionOrderCsv: String = "",
    val homeHiddenSectionsCsv: String = "",
    val showHomeMoodPills: Boolean = true,
    val bitPerfectEnabled: Boolean = false,
    val eqEnabled: Boolean = true,
    val peakLimiterEnabled: Boolean = true,
    val loudnessNormalization: Boolean = true,
    val gaplessPlayback: Boolean = true,
    val crossfadeSeconds: Int = 0,
    val preampDb: Float = 0f,
    val activePreset: String = "Audiophile",
    val eqBandsDb: List<Float> = listOf(1.5f, 1.0f, 0.4f, 0.0f, -0.3f, 0.2f, 1.0f, 1.8f, 2.2f, 1.6f),
    val ytCookie: String? = null,
    val ytAccountName: String? = null,
    val ytAccountEmail: String? = null,
    val ytAccountAvatarUrl: String? = null,
    val lastFmEnabled: Boolean = false,
    val lastFmUsername: String? = null,
    val lastFmSessionKey: String? = null,
    val lastFmApiKey: String? = null,
    val lastFmApiSecret: String? = null,
    val listenBrainzEnabled: Boolean = false,
    val listenBrainzToken: String? = null,
    val listenBrainzUsername: String? = null,
    val discordRpcEnabled: Boolean = false,
    val discordToken: String? = null,
    val discordLeadWithSong: Boolean = true,
    val discordShowAudioQuality: Boolean = true,
    val discordShowTimestamps: Boolean = true,
    val spotifySpDc: String? = null,
    val spotifyAccessToken: String? = null,
    val spotifyRefreshToken: String? = null,
    val spotifyClientId: String? = null,
    val spotifyUserName: String? = null,
    val spotifyAvatarUrl: String? = null,
    val connectPairCode: String? = null,
    val connectLanHost: String? = null,
    val connectLanPort: Int = 47922,
    val connectDeviceId: String? = null,
    val cloudAccessToken: String? = null,
    val cloudRefreshToken: String? = null,
    val cloudExpiresAtMs: Long = 0L,
    val cloudUserId: String? = null,
    val cloudEmail: String? = null,
    val cloudDisplayName: String? = null,
    val cloudAvatarColor: String = "#1ED760",
    val cloudAvatarUrl: String? = null,
    val cloudFavoriteArtistsCsv: String = "",
    val extendedSettingsJson: String = "",
    val recentSearches: List<String> = emptyList()
)

class AudraPreferences(private val context: Context) {

    private object Keys {
        val FAVORITE_IDS = stringSetPreferencesKey("favorite_ids")
        val PINNED_COLLECTION_IDS = stringSetPreferencesKey("pinned_collection_ids")
        val LOCAL_ONLY_MODE = booleanPreferencesKey("local_only_mode")
        val AMOLED_BLACK = booleanPreferencesKey("amoled_black")
        val DYNAMIC_THEME = booleanPreferencesKey("dynamic_theme")
        val SHOW_BADGES = booleanPreferencesKey("show_badges")
        val PLAYER_VISUAL_STYLE = stringPreferencesKey("player_visual_style")
        val VINYL_DECK_FINISH = stringPreferencesKey("vinyl_deck_finish")
        val NAV_BAR_STYLE = stringPreferencesKey("nav_bar_style")
        val MINI_PLAYER_STYLE = stringPreferencesKey("mini_player_style")
        val PROGRESS_BAR_STYLE = stringPreferencesKey("progress_bar_style")
        val NOW_PLAYING_BG_STYLE = stringPreferencesKey("now_playing_bg_style")
        val SHOW_SOURCE_PILL = booleanPreferencesKey("show_source_pill")
        val SHOW_INLINE_LYRICS = booleanPreferencesKey("show_inline_lyrics")
        val APP_THEME_SURFACE = stringPreferencesKey("app_theme_surface")
        val APP_FONT_STYLE = stringPreferencesKey("app_font_style")
        val KEEP_SCREEN_ON_MODE = stringPreferencesKey("keep_screen_on_mode")
        val WIFI_STREAM_QUALITY = stringPreferencesKey("wifi_stream_quality")
        val CELLULAR_STREAM_QUALITY = stringPreferencesKey("cellular_stream_quality")
        val DOWNLOAD_NETWORK_POLICY = stringPreferencesKey("download_network_policy")
        val APP_ACCENT_STYLE = stringPreferencesKey("app_accent_style")
        val CUSTOM_ACCENT_ARGB = longPreferencesKey("custom_accent_argb")
        val ARTWORK_CORNER_STYLE = stringPreferencesKey("artwork_corner_style")
        val UI_DENSITY = stringPreferencesKey("ui_density")
        val PLAYER_LAYOUT_MODE = stringPreferencesKey("player_layout_mode")
        val TONEARM_STYLE = stringPreferencesKey("tonearm_style")
        val TONEARM_COLOR = stringPreferencesKey("tonearm_color")
        val PLAYBACK_TIME_STYLE = stringPreferencesKey("playback_time_style")
        val PLAY_BUTTON_STYLE = stringPreferencesKey("play_button_style")
        val PARTICLE_EFFECT = stringPreferencesKey("particle_effect")
        val SMOOTH_ALBUM_TRANSITIONS = booleanPreferencesKey("smooth_album_transitions")
        val ANIMATED_PLAY_BUTTON = booleanPreferencesKey("animated_play_button")
        val ROTATING_CIRCULAR_ART = booleanPreferencesKey("rotating_circular_art")
        val HAPTIC_FEEDBACK = booleanPreferencesKey("haptic_feedback")
        val SWIPE_GESTURES = booleanPreferencesKey("swipe_gestures")
        val PAGE_TRANSITIONS = booleanPreferencesKey("page_transitions")
        val LYRICS_TEXT_SIZE = stringPreferencesKey("lyrics_text_size")
        val LYRICS_ALIGNMENT = stringPreferencesKey("lyrics_alignment")
        val LYRICS_HIGHLIGHT_STYLE = stringPreferencesKey("lyrics_highlight_style")
        val LYRICS_AUTO_SCROLL = booleanPreferencesKey("lyrics_auto_scroll")
        val LYRICS_SHOW_TIMESTAMPS = booleanPreferencesKey("lyrics_show_timestamps")
        val NOW_PLAYING_AMBIENT_GLOW = booleanPreferencesKey("now_playing_ambient_glow")
        val VINYL_TONEARM_MOTION = booleanPreferencesKey("vinyl_tonearm_motion")
        val HOME_SECTION_ORDER = stringPreferencesKey("home_section_order")
        val HOME_HIDDEN_SECTIONS = stringPreferencesKey("home_hidden_sections")
        val HOME_SHOW_MOOD_PILLS = booleanPreferencesKey("home_show_mood_pills")
        val BIT_PERFECT = booleanPreferencesKey("bit_perfect")
        val EQ_ENABLED = booleanPreferencesKey("eq_enabled")
        val PEAK_LIMITER = booleanPreferencesKey("peak_limiter")
        val LOUDNESS_NORM = booleanPreferencesKey("loudness_norm")
        val GAPLESS = booleanPreferencesKey("gapless")
        val CROSSFADE_SEC = intPreferencesKey("crossfade_sec")
        val PREAMP_DB = floatPreferencesKey("preamp_db")
        val EQ_PRESET = stringPreferencesKey("eq_preset")
        val EQ_BANDS_CSV = stringPreferencesKey("eq_bands_csv")
        val YT_COOKIE = stringPreferencesKey("yt_cookie")
        val YT_ACCOUNT_NAME = stringPreferencesKey("yt_account_name")
        val YT_ACCOUNT_EMAIL = stringPreferencesKey("yt_account_email")
        val YT_ACCOUNT_AVATAR = stringPreferencesKey("yt_account_avatar")
        val LASTFM_ENABLED = booleanPreferencesKey("lastfm_enabled")
        val LASTFM_USER = stringPreferencesKey("lastfm_user")
        val LASTFM_SESSION = stringPreferencesKey("lastfm_session")
        val LASTFM_API_KEY = stringPreferencesKey("lastfm_api_key")
        val LASTFM_API_SECRET = stringPreferencesKey("lastfm_api_secret")
        val LB_ENABLED = booleanPreferencesKey("lb_enabled")
        val LB_TOKEN = stringPreferencesKey("lb_token")
        val LB_USER = stringPreferencesKey("lb_user")
        val DISCORD_ENABLED = booleanPreferencesKey("discord_enabled")
        val DISCORD_TOKEN = stringPreferencesKey("discord_token")
        val DISCORD_LEAD_SONG = booleanPreferencesKey("discord_lead_song")
        val DISCORD_SHOW_QUALITY = booleanPreferencesKey("discord_show_quality")
        val DISCORD_SHOW_TIMESTAMPS = booleanPreferencesKey("discord_show_timestamps")
        val SPOTIFY_SP_DC = stringPreferencesKey("spotify_sp_dc")
        val SPOTIFY_ACCESS_TOKEN = stringPreferencesKey("spotify_access_token")
        val SPOTIFY_REFRESH_TOKEN = stringPreferencesKey("spotify_refresh_token")
        val SPOTIFY_CLIENT_ID = stringPreferencesKey("spotify_client_id")
        val SPOTIFY_USER_NAME = stringPreferencesKey("spotify_user_name")
        val SPOTIFY_AVATAR_URL = stringPreferencesKey("spotify_avatar_url")
        val CONNECT_PAIR_CODE = stringPreferencesKey("connect_pair_code")
        val CONNECT_LAN_HOST = stringPreferencesKey("connect_lan_host")
        val CONNECT_LAN_PORT = intPreferencesKey("connect_lan_port")
        val CONNECT_DEVICE_ID = stringPreferencesKey("connect_device_id")
        val CLOUD_ACCESS_TOKEN = stringPreferencesKey("cloud_access_token")
        val CLOUD_REFRESH_TOKEN = stringPreferencesKey("cloud_refresh_token")
        val CLOUD_EXPIRES_AT_MS = longPreferencesKey("cloud_expires_at_ms")
        val CLOUD_USER_ID = stringPreferencesKey("cloud_user_id")
        val CLOUD_EMAIL = stringPreferencesKey("cloud_email")
        val CLOUD_DISPLAY_NAME = stringPreferencesKey("cloud_display_name")
        val CLOUD_AVATAR_COLOR = stringPreferencesKey("cloud_avatar_color")
        val CLOUD_AVATAR_URL = stringPreferencesKey("cloud_avatar_url")
        val CLOUD_FAVORITE_ARTISTS = stringPreferencesKey("cloud_favorite_artists")
        val EXTENDED_SETTINGS_JSON = stringPreferencesKey("extended_settings_json")
        val LRCLIB_SYNCED_LYRICS = booleanPreferencesKey("lrclib_synced_lyrics")
        val RECENT_SEARCHES = stringPreferencesKey("recent_searches")
    }

    val stateFlow: Flow<PersistedAudraState> = context.audraDataStore.data.map { prefs ->
        val defaultBands = listOf(1.5f, 1.0f, 0.4f, 0.0f, -0.3f, 0.2f, 1.0f, 1.8f, 2.2f, 1.6f)
        val parsedBands = prefs[Keys.EQ_BANDS_CSV]
            ?.split(",")
            ?.mapNotNull { it.toFloatOrNull() }
            ?.takeIf { it.size == 10 }
            ?: defaultBands

        PersistedAudraState(
            favoriteIds = prefs[Keys.FAVORITE_IDS] ?: emptySet(),
            pinnedCollectionIds = prefs[Keys.PINNED_COLLECTION_IDS] ?: emptySet(),
            localOnlyMode = prefs[Keys.LOCAL_ONLY_MODE] ?: false,
            amoledPureBlack = prefs[Keys.AMOLED_BLACK] ?: true,
            dynamicArtworkTheme = prefs[Keys.DYNAMIC_THEME] ?: true,
            showBitrateBadges = prefs[Keys.SHOW_BADGES] ?: true,
            playerVisualStyle = prefs[Keys.PLAYER_VISUAL_STYLE] ?: "CLASSIC",
            vinylDeckFinish = prefs[Keys.VINYL_DECK_FINISH] ?: "SILVER_STUDIO",
            navBarStyle = prefs[Keys.NAV_BAR_STYLE] ?: "FLOATING_GLASS",
            miniPlayerStyle = prefs[Keys.MINI_PLAYER_STYLE] ?: "COLORED_GLASS",
            progressBarStyle = prefs[Keys.PROGRESS_BAR_STYLE] ?: "SMOOTH",
            nowPlayingBgStyle = prefs[Keys.NOW_PLAYING_BG_STYLE]
                ?: if (prefs[Keys.NOW_PLAYING_AMBIENT_GLOW] == false) "PURE_DARK" else "AMBIENT_WASH",
            showSourcePillInPlayer = prefs[Keys.SHOW_SOURCE_PILL] ?: true,
            showInlineLyricsInPlayer = prefs[Keys.SHOW_INLINE_LYRICS] ?: true,
            appThemeSurface = prefs[Keys.APP_THEME_SURFACE] ?: if (prefs[Keys.AMOLED_BLACK] == false) "DARK" else "AMOLED",
            appFontStyle = prefs[Keys.APP_FONT_STYLE] ?: "SYSTEM",
            keepScreenOnMode = prefs[Keys.KEEP_SCREEN_ON_MODE] ?: "OFF",
            wifiStreamingQuality = prefs[Keys.WIFI_STREAM_QUALITY] ?: "LOSSLESS",
            cellularStreamingQuality = prefs[Keys.CELLULAR_STREAM_QUALITY] ?: "MEDIUM",
            downloadNetworkPolicy = prefs[Keys.DOWNLOAD_NETWORK_POLICY] ?: "WIFI_AND_DATA",
            appAccentStyle = prefs[Keys.APP_ACCENT_STYLE] ?: if (prefs[Keys.DYNAMIC_THEME] == false) "ROSE" else "DYNAMIC",
            customAccentArgb = prefs[Keys.CUSTOM_ACCENT_ARGB] ?: 0xFFFF3B6BL,
            artworkCornerStyle = prefs[Keys.ARTWORK_CORNER_STYLE] ?: "ROUNDED",
            uiDensity = prefs[Keys.UI_DENSITY] ?: "COMFORTABLE",
            playerLayoutMode = prefs[Keys.PLAYER_LAYOUT_MODE] ?: "CLASSIC",
            tonearmStyle = prefs[Keys.TONEARM_STYLE] ?: "REALISTIC",
            tonearmColor = prefs[Keys.TONEARM_COLOR] ?: "SILVER",
            playbackTimeStyle = prefs[Keys.PLAYBACK_TIME_STYLE] ?: "ELAPSED_TOTAL",
            playButtonStyle = prefs[Keys.PLAY_BUTTON_STYLE] ?: "CIRCLE",
            particleEffect = prefs[Keys.PARTICLE_EFFECT] ?: "NONE",
            smoothAlbumTransitions = prefs[Keys.SMOOTH_ALBUM_TRANSITIONS] ?: true,
            animatedPlayButton = prefs[Keys.ANIMATED_PLAY_BUTTON] ?: true,
            rotatingCircularArt = prefs[Keys.ROTATING_CIRCULAR_ART] ?: true,
            hapticFeedbackEnabled = prefs[Keys.HAPTIC_FEEDBACK] ?: true,
            swipeGesturesEnabled = prefs[Keys.SWIPE_GESTURES] ?: true,
            pageTransitionsEnabled = prefs[Keys.PAGE_TRANSITIONS] ?: true,
            lyricsTextSize = prefs[Keys.LYRICS_TEXT_SIZE] ?: "MEDIUM",
            lyricsAlignment = prefs[Keys.LYRICS_ALIGNMENT] ?: "LEFT",
            lyricsHighlightStyle = prefs[Keys.LYRICS_HIGHLIGHT_STYLE] ?: "BRIGHT",
            lyricsAutoScroll = prefs[Keys.LYRICS_AUTO_SCROLL] ?: true,
            lyricsShowTimestamps = prefs[Keys.LYRICS_SHOW_TIMESTAMPS] ?: true,
            lrclibSyncedLyrics = prefs[Keys.LRCLIB_SYNCED_LYRICS] ?: true,
            nowPlayingAmbientGlow = prefs[Keys.NOW_PLAYING_AMBIENT_GLOW] ?: true,
            vinylTonearmMotion = prefs[Keys.VINYL_TONEARM_MOTION] ?: true,
            homeSectionOrderCsv = prefs[Keys.HOME_SECTION_ORDER] ?: "",
            homeHiddenSectionsCsv = prefs[Keys.HOME_HIDDEN_SECTIONS] ?: "",
            showHomeMoodPills = prefs[Keys.HOME_SHOW_MOOD_PILLS] ?: true,
            bitPerfectEnabled = prefs[Keys.BIT_PERFECT] ?: false,
            eqEnabled = prefs[Keys.EQ_ENABLED] ?: true,
            peakLimiterEnabled = prefs[Keys.PEAK_LIMITER] ?: true,
            loudnessNormalization = prefs[Keys.LOUDNESS_NORM] ?: true,
            gaplessPlayback = prefs[Keys.GAPLESS] ?: true,
            crossfadeSeconds = prefs[Keys.CROSSFADE_SEC] ?: 0,
            preampDb = prefs[Keys.PREAMP_DB] ?: 0f,
            activePreset = prefs[Keys.EQ_PRESET] ?: "Audiophile",
            eqBandsDb = parsedBands,
            ytCookie = AudraKeystoreCrypto.decrypt(prefs[Keys.YT_COOKIE]),
            ytAccountName = prefs[Keys.YT_ACCOUNT_NAME]?.takeIf { it.isNotBlank() },
            ytAccountEmail = prefs[Keys.YT_ACCOUNT_EMAIL]?.takeIf { it.isNotBlank() },
            ytAccountAvatarUrl = prefs[Keys.YT_ACCOUNT_AVATAR]?.takeIf { it.isNotBlank() },
            lastFmEnabled = prefs[Keys.LASTFM_ENABLED] ?: false,
            lastFmUsername = prefs[Keys.LASTFM_USER]?.takeIf { it.isNotBlank() },
            lastFmSessionKey = AudraKeystoreCrypto.decrypt(prefs[Keys.LASTFM_SESSION]),
            lastFmApiKey = AudraKeystoreCrypto.decrypt(prefs[Keys.LASTFM_API_KEY]),
            lastFmApiSecret = AudraKeystoreCrypto.decrypt(prefs[Keys.LASTFM_API_SECRET]),
            listenBrainzEnabled = prefs[Keys.LB_ENABLED] ?: false,
            listenBrainzToken = AudraKeystoreCrypto.decrypt(prefs[Keys.LB_TOKEN]),
            listenBrainzUsername = prefs[Keys.LB_USER]?.takeIf { it.isNotBlank() },
            discordRpcEnabled = prefs[Keys.DISCORD_ENABLED] ?: false,
            discordToken = AudraKeystoreCrypto.decrypt(prefs[Keys.DISCORD_TOKEN]),
            discordLeadWithSong = prefs[Keys.DISCORD_LEAD_SONG] ?: true,
            discordShowAudioQuality = prefs[Keys.DISCORD_SHOW_QUALITY] ?: true,
            discordShowTimestamps = prefs[Keys.DISCORD_SHOW_TIMESTAMPS] ?: true,
            spotifySpDc = AudraKeystoreCrypto.decrypt(prefs[Keys.SPOTIFY_SP_DC]),
            spotifyAccessToken = AudraKeystoreCrypto.decrypt(prefs[Keys.SPOTIFY_ACCESS_TOKEN]),
            spotifyRefreshToken = AudraKeystoreCrypto.decrypt(prefs[Keys.SPOTIFY_REFRESH_TOKEN]),
            spotifyClientId = prefs[Keys.SPOTIFY_CLIENT_ID]?.takeIf { it.isNotBlank() },
            spotifyUserName = prefs[Keys.SPOTIFY_USER_NAME]?.takeIf { it.isNotBlank() },
            spotifyAvatarUrl = prefs[Keys.SPOTIFY_AVATAR_URL]?.takeIf { it.isNotBlank() },
            connectPairCode = AudraKeystoreCrypto.decrypt(prefs[Keys.CONNECT_PAIR_CODE]),
            connectLanHost = prefs[Keys.CONNECT_LAN_HOST]?.takeIf { it.isNotBlank() },
            connectLanPort = prefs[Keys.CONNECT_LAN_PORT] ?: 47922,
            connectDeviceId = prefs[Keys.CONNECT_DEVICE_ID]?.takeIf { it.isNotBlank() },
            cloudAccessToken = AudraKeystoreCrypto.decrypt(prefs[Keys.CLOUD_ACCESS_TOKEN]),
            cloudRefreshToken = AudraKeystoreCrypto.decrypt(prefs[Keys.CLOUD_REFRESH_TOKEN]),
            cloudExpiresAtMs = prefs[Keys.CLOUD_EXPIRES_AT_MS] ?: 0L,
            cloudUserId = prefs[Keys.CLOUD_USER_ID]?.takeIf { it.isNotBlank() },
            cloudEmail = prefs[Keys.CLOUD_EMAIL]?.takeIf { it.isNotBlank() },
            cloudDisplayName = prefs[Keys.CLOUD_DISPLAY_NAME]?.takeIf { it.isNotBlank() },
            cloudAvatarColor = prefs[Keys.CLOUD_AVATAR_COLOR]?.takeIf { it.isNotBlank() } ?: "#1ED760",
            cloudAvatarUrl = prefs[Keys.CLOUD_AVATAR_URL]?.takeIf { it.isNotBlank() },
            cloudFavoriteArtistsCsv = prefs[Keys.CLOUD_FAVORITE_ARTISTS] ?: "",
            extendedSettingsJson = prefs[Keys.EXTENDED_SETTINGS_JSON] ?: "",
            recentSearches = prefs[Keys.RECENT_SEARCHES]
                ?.split("\n")
                ?.map { it.trim() }
                ?.filter { it.isNotBlank() }
                ?: emptyList()
        )
    }

    suspend fun saveFavorites(ids: Set<String>) {
        context.audraDataStore.edit { it[Keys.FAVORITE_IDS] = ids }
    }

    suspend fun savePinnedCollections(ids: Set<String>) {
        context.audraDataStore.edit { it[Keys.PINNED_COLLECTION_IDS] = ids }
    }

    suspend fun saveRecentSearches(queries: List<String>) {
        context.audraDataStore.edit {
            val serialized = queries.map { it.replace("\n", " ").trim() }
                .filter { it.isNotBlank() }
                .distinct()
                .take(10)
                .joinToString("\n")
            if (serialized.isNotBlank()) it[Keys.RECENT_SEARCHES] = serialized
            else it.remove(Keys.RECENT_SEARCHES)
        }
    }

    suspend fun saveAppearance(
        localOnly: Boolean,
        amoled: Boolean,
        dynamicTheme: Boolean,
        showBadges: Boolean,
        playerVisualStyle: String,
        vinylDeckFinish: String,
        navBarStyle: String,
        miniPlayerStyle: String,
        progressBarStyle: String,
        nowPlayingBgStyle: String,
        showSourcePillInPlayer: Boolean,
        showInlineLyricsInPlayer: Boolean,
        appThemeSurface: String,
        appFontStyle: String,
        keepScreenOnMode: String,
        wifiStreamingQuality: String,
        cellularStreamingQuality: String,
        downloadNetworkPolicy: String = "WIFI_AND_DATA",
        appAccentStyle: String,
        customAccentArgb: Long = 0xFFFF3B6BL,
        artworkCornerStyle: String,
        uiDensity: String = "COMFORTABLE",
        playerLayoutMode: String = "CLASSIC",
        tonearmStyle: String = "REALISTIC",
        tonearmColor: String = "SILVER",
        playbackTimeStyle: String = "ELAPSED_TOTAL",
        playButtonStyle: String = "CIRCLE",
        particleEffect: String = "NONE",
        smoothAlbumTransitions: Boolean = true,
        animatedPlayButton: Boolean = true,
        rotatingCircularArt: Boolean = true,
        hapticFeedbackEnabled: Boolean = true,
        swipeGesturesEnabled: Boolean = true,
        pageTransitionsEnabled: Boolean = true,
        lyricsTextSize: String = "MEDIUM",
        lyricsAlignment: String = "LEFT",
        lyricsHighlightStyle: String = "BRIGHT",
        lyricsAutoScroll: Boolean = true,
        lyricsShowTimestamps: Boolean = true,
        lrclibSyncedLyrics: Boolean = true,
        nowPlayingAmbientGlow: Boolean,
        vinylTonearmMotion: Boolean
    ) {
        context.audraDataStore.edit {
            it[Keys.LRCLIB_SYNCED_LYRICS] = lrclibSyncedLyrics
            it[Keys.LOCAL_ONLY_MODE] = localOnly
            it[Keys.AMOLED_BLACK] = amoled
            it[Keys.DYNAMIC_THEME] = dynamicTheme
            it[Keys.SHOW_BADGES] = showBadges
            it[Keys.PLAYER_VISUAL_STYLE] = playerVisualStyle
            it[Keys.VINYL_DECK_FINISH] = vinylDeckFinish
            it[Keys.NAV_BAR_STYLE] = navBarStyle
            it[Keys.MINI_PLAYER_STYLE] = miniPlayerStyle
            it[Keys.PROGRESS_BAR_STYLE] = progressBarStyle
            it[Keys.NOW_PLAYING_BG_STYLE] = nowPlayingBgStyle
            it[Keys.SHOW_SOURCE_PILL] = showSourcePillInPlayer
            it[Keys.SHOW_INLINE_LYRICS] = showInlineLyricsInPlayer
            it[Keys.APP_THEME_SURFACE] = appThemeSurface
            it[Keys.APP_FONT_STYLE] = appFontStyle
            it[Keys.KEEP_SCREEN_ON_MODE] = keepScreenOnMode
            it[Keys.WIFI_STREAM_QUALITY] = wifiStreamingQuality
            it[Keys.CELLULAR_STREAM_QUALITY] = cellularStreamingQuality
            it[Keys.DOWNLOAD_NETWORK_POLICY] = downloadNetworkPolicy
            it[Keys.APP_ACCENT_STYLE] = appAccentStyle
            it[Keys.CUSTOM_ACCENT_ARGB] = customAccentArgb
            it[Keys.ARTWORK_CORNER_STYLE] = artworkCornerStyle
            it[Keys.UI_DENSITY] = uiDensity
            it[Keys.PLAYER_LAYOUT_MODE] = playerLayoutMode
            it[Keys.TONEARM_STYLE] = tonearmStyle
            it[Keys.TONEARM_COLOR] = tonearmColor
            it[Keys.PLAYBACK_TIME_STYLE] = playbackTimeStyle
            it[Keys.PLAY_BUTTON_STYLE] = playButtonStyle
            it[Keys.PARTICLE_EFFECT] = particleEffect
            it[Keys.SMOOTH_ALBUM_TRANSITIONS] = smoothAlbumTransitions
            it[Keys.ANIMATED_PLAY_BUTTON] = animatedPlayButton
            it[Keys.ROTATING_CIRCULAR_ART] = rotatingCircularArt
            it[Keys.HAPTIC_FEEDBACK] = hapticFeedbackEnabled
            it[Keys.SWIPE_GESTURES] = swipeGesturesEnabled
            it[Keys.PAGE_TRANSITIONS] = pageTransitionsEnabled
            it[Keys.LYRICS_TEXT_SIZE] = lyricsTextSize
            it[Keys.LYRICS_ALIGNMENT] = lyricsAlignment
            it[Keys.LYRICS_HIGHLIGHT_STYLE] = lyricsHighlightStyle
            it[Keys.LYRICS_AUTO_SCROLL] = lyricsAutoScroll
            it[Keys.LYRICS_SHOW_TIMESTAMPS] = lyricsShowTimestamps
            it[Keys.NOW_PLAYING_AMBIENT_GLOW] = nowPlayingAmbientGlow
            it[Keys.VINYL_TONEARM_MOTION] = vinylTonearmMotion
        }
    }

    suspend fun saveExtendedSettingsJson(json: String) {
        context.audraDataStore.edit { it[Keys.EXTENDED_SETTINGS_JSON] = json }
    }

    suspend fun saveHomeLayout(
        sectionOrderCsv: String,
        hiddenSectionsCsv: String,
        showMoodPills: Boolean
    ) {
        context.audraDataStore.edit {
            it[Keys.HOME_SECTION_ORDER] = sectionOrderCsv
            it[Keys.HOME_HIDDEN_SECTIONS] = hiddenSectionsCsv
            it[Keys.HOME_SHOW_MOOD_PILLS] = showMoodPills
        }
    }

    suspend fun saveAudioEngine(
        bitPerfect: Boolean,
        eqEnabled: Boolean,
        peakLimiter: Boolean,
        loudnessNorm: Boolean,
        gapless: Boolean,
        crossfadeSec: Int,
        preampDb: Float,
        preset: String,
        bandsDb: List<Float>
    ) {
        context.audraDataStore.edit {
            it[Keys.BIT_PERFECT] = bitPerfect
            it[Keys.EQ_ENABLED] = eqEnabled
            it[Keys.PEAK_LIMITER] = peakLimiter
            it[Keys.LOUDNESS_NORM] = loudnessNorm
            it[Keys.GAPLESS] = gapless
            it[Keys.CROSSFADE_SEC] = crossfadeSec
            it[Keys.PREAMP_DB] = preampDb
            it[Keys.EQ_PRESET] = preset
            it[Keys.EQ_BANDS_CSV] = bandsDb.joinToString(",")
        }
    }

    /** Transparently upgrades any legacy plaintext tokens in DataStore to Keystore AES-GCM ciphertext. */
    suspend fun migratePlaintextSecretsIfNeeded() {
        val secretKeys = listOf(
            Keys.YT_COOKIE,
            Keys.LASTFM_SESSION,
            Keys.LASTFM_API_KEY,
            Keys.LASTFM_API_SECRET,
            Keys.LB_TOKEN,
            Keys.DISCORD_TOKEN,
            Keys.SPOTIFY_SP_DC,
            Keys.SPOTIFY_ACCESS_TOKEN,
            Keys.SPOTIFY_REFRESH_TOKEN
        )
        context.audraDataStore.edit { prefs ->
            for (key in secretKeys) {
                val raw = prefs[key]
                if (!raw.isNullOrBlank() && !AudraKeystoreCrypto.isEncrypted(raw)) {
                    prefs[key] = AudraKeystoreCrypto.encrypt(raw)
                }
            }
        }
    }

    suspend fun saveYouTubeAccount(
        cookie: String,
        name: String,
        email: String,
        avatarUrl: String?
    ) {
        context.audraDataStore.edit {
            it[Keys.YT_COOKIE] = AudraKeystoreCrypto.encrypt(cookie)
            it[Keys.YT_ACCOUNT_NAME] = name
            it[Keys.YT_ACCOUNT_EMAIL] = email
            it[Keys.YT_ACCOUNT_AVATAR] = avatarUrl.orEmpty()
        }
    }

    suspend fun clearYouTubeAccount() {
        context.audraDataStore.edit {
            it.remove(Keys.YT_COOKIE)
            it.remove(Keys.YT_ACCOUNT_NAME)
            it.remove(Keys.YT_ACCOUNT_EMAIL)
            it.remove(Keys.YT_ACCOUNT_AVATAR)
        }
    }

    suspend fun saveLastFm(
        enabled: Boolean,
        username: String?,
        sessionKey: String?,
        apiKey: String?,
        apiSecret: String?
    ) {
        context.audraDataStore.edit {
            it[Keys.LASTFM_ENABLED] = enabled
            if (username != null) it[Keys.LASTFM_USER] = username else it.remove(Keys.LASTFM_USER)
            if (sessionKey != null) it[Keys.LASTFM_SESSION] = AudraKeystoreCrypto.encrypt(sessionKey) else it.remove(Keys.LASTFM_SESSION)
            if (apiKey != null) it[Keys.LASTFM_API_KEY] = AudraKeystoreCrypto.encrypt(apiKey) else it.remove(Keys.LASTFM_API_KEY)
            if (apiSecret != null) it[Keys.LASTFM_API_SECRET] = AudraKeystoreCrypto.encrypt(apiSecret) else it.remove(Keys.LASTFM_API_SECRET)
        }
    }

    suspend fun setLastFmEnabled(enabled: Boolean) {
        context.audraDataStore.edit { it[Keys.LASTFM_ENABLED] = enabled }
    }

    suspend fun saveListenBrainz(enabled: Boolean, token: String?, username: String?) {
        context.audraDataStore.edit {
            it[Keys.LB_ENABLED] = enabled
            if (token != null) it[Keys.LB_TOKEN] = AudraKeystoreCrypto.encrypt(token) else it.remove(Keys.LB_TOKEN)
            if (username != null) it[Keys.LB_USER] = username else it.remove(Keys.LB_USER)
        }
    }

    suspend fun setListenBrainzEnabled(enabled: Boolean) {
        context.audraDataStore.edit { it[Keys.LB_ENABLED] = enabled }
    }

    suspend fun saveDiscordRpc(enabled: Boolean, token: String?) {
        context.audraDataStore.edit {
            it[Keys.DISCORD_ENABLED] = enabled
            if (token != null) it[Keys.DISCORD_TOKEN] = AudraKeystoreCrypto.encrypt(token) else it.remove(Keys.DISCORD_TOKEN)
        }
    }

    suspend fun setDiscordRpcEnabled(enabled: Boolean) {
        context.audraDataStore.edit { it[Keys.DISCORD_ENABLED] = enabled }
    }

    suspend fun saveDiscordOptions(leadWithSong: Boolean, showQuality: Boolean, showTimestamps: Boolean) {
        context.audraDataStore.edit {
            it[Keys.DISCORD_LEAD_SONG] = leadWithSong
            it[Keys.DISCORD_SHOW_QUALITY] = showQuality
            it[Keys.DISCORD_SHOW_TIMESTAMPS] = showTimestamps
        }
    }

    suspend fun saveSpotifyClientId(clientId: String) {
        context.audraDataStore.edit {
            it[Keys.SPOTIFY_CLIENT_ID] = clientId.trim()
        }
    }

    suspend fun saveSpotifyAccount(
        spDc: String?,
        accessToken: String?,
        userName: String?,
        avatarUrl: String?,
        refreshToken: String? = null
    ) {
        context.audraDataStore.edit {
            if (!spDc.isNullOrBlank()) it[Keys.SPOTIFY_SP_DC] = AudraKeystoreCrypto.encrypt(spDc) else it.remove(Keys.SPOTIFY_SP_DC)
            if (!accessToken.isNullOrBlank()) it[Keys.SPOTIFY_ACCESS_TOKEN] = AudraKeystoreCrypto.encrypt(accessToken) else it.remove(Keys.SPOTIFY_ACCESS_TOKEN)
            if (!refreshToken.isNullOrBlank()) it[Keys.SPOTIFY_REFRESH_TOKEN] = AudraKeystoreCrypto.encrypt(refreshToken)
            if (!userName.isNullOrBlank()) it[Keys.SPOTIFY_USER_NAME] = userName else it.remove(Keys.SPOTIFY_USER_NAME)
            if (!avatarUrl.isNullOrBlank()) it[Keys.SPOTIFY_AVATAR_URL] = avatarUrl else it.remove(Keys.SPOTIFY_AVATAR_URL)
        }
    }

    suspend fun clearSpotifyAccount() {
        context.audraDataStore.edit {
            it.remove(Keys.SPOTIFY_SP_DC)
            it.remove(Keys.SPOTIFY_ACCESS_TOKEN)
            it.remove(Keys.SPOTIFY_REFRESH_TOKEN)
            it.remove(Keys.SPOTIFY_USER_NAME)
            it.remove(Keys.SPOTIFY_AVATAR_URL)
        }
    }

    suspend fun saveConnectPairing(
        pairCode: String,
        lanHost: String?,
        lanPort: Int = 47922,
        deviceId: String? = null
    ) {
        context.audraDataStore.edit {
            it[Keys.CONNECT_PAIR_CODE] = AudraKeystoreCrypto.encrypt(pairCode.trim().uppercase())
            if (!lanHost.isNullOrBlank()) it[Keys.CONNECT_LAN_HOST] = lanHost.trim()
            it[Keys.CONNECT_LAN_PORT] = lanPort
            if (!deviceId.isNullOrBlank()) it[Keys.CONNECT_DEVICE_ID] = deviceId
        }
    }

    suspend fun saveConnectLanHint(lanHost: String, lanPort: Int = 47922) {
        context.audraDataStore.edit {
            it[Keys.CONNECT_LAN_HOST] = lanHost.trim()
            it[Keys.CONNECT_LAN_PORT] = lanPort
        }
    }

    suspend fun saveConnectDeviceId(deviceId: String) {
        context.audraDataStore.edit {
            it[Keys.CONNECT_DEVICE_ID] = deviceId
        }
    }

    suspend fun clearConnectPairing() {
        context.audraDataStore.edit {
            it.remove(Keys.CONNECT_PAIR_CODE)
            it.remove(Keys.CONNECT_LAN_HOST)
            it.remove(Keys.CONNECT_LAN_PORT)
        }
    }

    suspend fun saveCloudSession(
        accessToken: String,
        refreshToken: String,
        expiresAtMs: Long,
        userId: String,
        email: String,
        displayName: String,
        avatarColor: String,
        avatarUrl: String? = null,
        favoriteArtists: List<String>
    ) {
        context.audraDataStore.edit {
            it[Keys.CLOUD_ACCESS_TOKEN] = AudraKeystoreCrypto.encrypt(accessToken)
            it[Keys.CLOUD_REFRESH_TOKEN] = AudraKeystoreCrypto.encrypt(refreshToken)
            it[Keys.CLOUD_EXPIRES_AT_MS] = expiresAtMs
            it[Keys.CLOUD_USER_ID] = userId
            it[Keys.CLOUD_EMAIL] = email
            it[Keys.CLOUD_DISPLAY_NAME] = displayName
            it[Keys.CLOUD_AVATAR_COLOR] = avatarColor
            if (!avatarUrl.isNullOrBlank()) it[Keys.CLOUD_AVATAR_URL] = avatarUrl else it.remove(Keys.CLOUD_AVATAR_URL)
            it[Keys.CLOUD_FAVORITE_ARTISTS] = favoriteArtists.joinToString("\n")
        }
    }

    suspend fun clearCloudSession() {
        context.audraDataStore.edit {
            it.remove(Keys.CLOUD_ACCESS_TOKEN)
            it.remove(Keys.CLOUD_REFRESH_TOKEN)
            it.remove(Keys.CLOUD_EXPIRES_AT_MS)
            it.remove(Keys.CLOUD_USER_ID)
            it.remove(Keys.CLOUD_EMAIL)
            it.remove(Keys.CLOUD_DISPLAY_NAME)
            it.remove(Keys.CLOUD_AVATAR_COLOR)
            it.remove(Keys.CLOUD_AVATAR_URL)
            it.remove(Keys.CLOUD_FAVORITE_ARTISTS)
        }
    }
}
