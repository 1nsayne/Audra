package com.audra.music.data.prefs

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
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
    val bitPerfectEnabled: Boolean = false,
    val eqEnabled: Boolean = true,
    val peakLimiterEnabled: Boolean = true,
    val loudnessNormalization: Boolean = false,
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
            bitPerfectEnabled = prefs[Keys.BIT_PERFECT] ?: false,
            eqEnabled = prefs[Keys.EQ_ENABLED] ?: true,
            peakLimiterEnabled = prefs[Keys.PEAK_LIMITER] ?: true,
            loudnessNormalization = prefs[Keys.LOUDNESS_NORM] ?: false,
            gaplessPlayback = prefs[Keys.GAPLESS] ?: true,
            crossfadeSeconds = prefs[Keys.CROSSFADE_SEC] ?: 0,
            preampDb = prefs[Keys.PREAMP_DB] ?: 0f,
            activePreset = prefs[Keys.EQ_PRESET] ?: "Audiophile",
            eqBandsDb = parsedBands,
            ytCookie = prefs[Keys.YT_COOKIE]?.takeIf { it.isNotBlank() },
            ytAccountName = prefs[Keys.YT_ACCOUNT_NAME]?.takeIf { it.isNotBlank() },
            ytAccountEmail = prefs[Keys.YT_ACCOUNT_EMAIL]?.takeIf { it.isNotBlank() },
            ytAccountAvatarUrl = prefs[Keys.YT_ACCOUNT_AVATAR]?.takeIf { it.isNotBlank() },
            lastFmEnabled = prefs[Keys.LASTFM_ENABLED] ?: false,
            lastFmUsername = prefs[Keys.LASTFM_USER]?.takeIf { it.isNotBlank() },
            lastFmSessionKey = prefs[Keys.LASTFM_SESSION]?.takeIf { it.isNotBlank() },
            lastFmApiKey = prefs[Keys.LASTFM_API_KEY]?.takeIf { it.isNotBlank() },
            lastFmApiSecret = prefs[Keys.LASTFM_API_SECRET]?.takeIf { it.isNotBlank() },
            listenBrainzEnabled = prefs[Keys.LB_ENABLED] ?: false,
            listenBrainzToken = prefs[Keys.LB_TOKEN]?.takeIf { it.isNotBlank() },
            listenBrainzUsername = prefs[Keys.LB_USER]?.takeIf { it.isNotBlank() },
            discordRpcEnabled = prefs[Keys.DISCORD_ENABLED] ?: false,
            discordToken = prefs[Keys.DISCORD_TOKEN]?.takeIf { it.isNotBlank() },
            discordLeadWithSong = prefs[Keys.DISCORD_LEAD_SONG] ?: true,
            discordShowAudioQuality = prefs[Keys.DISCORD_SHOW_QUALITY] ?: true,
            discordShowTimestamps = prefs[Keys.DISCORD_SHOW_TIMESTAMPS] ?: true,
            spotifySpDc = prefs[Keys.SPOTIFY_SP_DC]?.takeIf { it.isNotBlank() },
            spotifyAccessToken = prefs[Keys.SPOTIFY_ACCESS_TOKEN]?.takeIf { it.isNotBlank() },
            spotifyRefreshToken = prefs[Keys.SPOTIFY_REFRESH_TOKEN]?.takeIf { it.isNotBlank() },
            spotifyClientId = prefs[Keys.SPOTIFY_CLIENT_ID]?.takeIf { it.isNotBlank() },
            spotifyUserName = prefs[Keys.SPOTIFY_USER_NAME]?.takeIf { it.isNotBlank() },
            spotifyAvatarUrl = prefs[Keys.SPOTIFY_AVATAR_URL]?.takeIf { it.isNotBlank() },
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

    suspend fun saveAppearance(localOnly: Boolean, amoled: Boolean, dynamicTheme: Boolean, showBadges: Boolean) {
        context.audraDataStore.edit {
            it[Keys.LOCAL_ONLY_MODE] = localOnly
            it[Keys.AMOLED_BLACK] = amoled
            it[Keys.DYNAMIC_THEME] = dynamicTheme
            it[Keys.SHOW_BADGES] = showBadges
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

    suspend fun saveYouTubeAccount(
        cookie: String,
        name: String,
        email: String,
        avatarUrl: String?
    ) {
        context.audraDataStore.edit {
            it[Keys.YT_COOKIE] = cookie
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
            if (sessionKey != null) it[Keys.LASTFM_SESSION] = sessionKey else it.remove(Keys.LASTFM_SESSION)
            if (apiKey != null) it[Keys.LASTFM_API_KEY] = apiKey else it.remove(Keys.LASTFM_API_KEY)
            if (apiSecret != null) it[Keys.LASTFM_API_SECRET] = apiSecret else it.remove(Keys.LASTFM_API_SECRET)
        }
    }

    suspend fun setLastFmEnabled(enabled: Boolean) {
        context.audraDataStore.edit { it[Keys.LASTFM_ENABLED] = enabled }
    }

    suspend fun saveListenBrainz(enabled: Boolean, token: String?, username: String?) {
        context.audraDataStore.edit {
            it[Keys.LB_ENABLED] = enabled
            if (token != null) it[Keys.LB_TOKEN] = token else it.remove(Keys.LB_TOKEN)
            if (username != null) it[Keys.LB_USER] = username else it.remove(Keys.LB_USER)
        }
    }

    suspend fun setListenBrainzEnabled(enabled: Boolean) {
        context.audraDataStore.edit { it[Keys.LB_ENABLED] = enabled }
    }

    suspend fun saveDiscordRpc(enabled: Boolean, token: String?) {
        context.audraDataStore.edit {
            it[Keys.DISCORD_ENABLED] = enabled
            if (token != null) it[Keys.DISCORD_TOKEN] = token else it.remove(Keys.DISCORD_TOKEN)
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
            if (!spDc.isNullOrBlank()) it[Keys.SPOTIFY_SP_DC] = spDc else it.remove(Keys.SPOTIFY_SP_DC)
            if (!accessToken.isNullOrBlank()) it[Keys.SPOTIFY_ACCESS_TOKEN] = accessToken else it.remove(Keys.SPOTIFY_ACCESS_TOKEN)
            if (!refreshToken.isNullOrBlank()) it[Keys.SPOTIFY_REFRESH_TOKEN] = refreshToken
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
}
