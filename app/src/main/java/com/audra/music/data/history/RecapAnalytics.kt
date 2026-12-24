package com.audra.music.data.history

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.toArgb
import androidx.core.content.FileProvider
import com.audra.music.data.model.ArtworkSpec
import com.audra.music.data.model.AudioSource
import com.audra.music.data.model.Track
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.Month
import java.time.ZoneId
import java.util.Calendar
import java.util.Locale
import kotlin.math.roundToInt

enum class RecapPeriod(val label: String, val badgeText: String, val windowDays: Long?) {
    THIS_WEEK("This Week", "WEEKLY RECAP", 7L),
    THIS_MONTH("This Month", "MONTHLY RECAP", 30L),
    ALL_TIME("All Time", "ALL-TIME RECAP", null)
}

enum class RecapCardTheme(val label: String) {
    OBSIDIAN("Obsidian"),
    ARTWORK_GLOW("Art Glow"),
    MINIMAL_LIGHT("Light"),
    VINYL_GOLD("Vinyl Gold")
}

@Immutable
data class RecapSongStat(
    val track: Track,
    val playCount: Int,
    val minutesListened: Int
)

@Immutable
data class RecapArtistStat(
    val name: String,
    val playCount: Int,
    val minutesListened: Int,
    val artwork: ArtworkSpec,
    val topSongTitle: String
)

@Immutable
data class RecapAlbumStat(
    val title: String,
    val artist: String,
    val playCount: Int,
    val artwork: ArtworkSpec
)

@Immutable
data class RecapSourceMix(
    val localPct: Int,
    val streamingPct: Int,
    val downloadedPct: Int,
    val hiResPct: Int
)

@Immutable
data class RecapSummary(
    val period: RecapPeriod,
    val totalPlays: Int,
    val totalMinutes: Int,
    val uniqueSongs: Int,
    val uniqueArtists: Int,
    val uniqueAlbums: Int,
    val favoriteCount: Int,
    val streakDays: Int,
    val peakTimeLabel: String,
    val listenerPersona: String,
    val personaTagline: String,
    val topSongs: List<RecapSongStat>,
    val topArtists: List<RecapArtistStat>,
    val topAlbums: List<RecapAlbumStat>,
    val sourceMix: RecapSourceMix
) {
    val isEmpty: Boolean get() = totalPlays == 0

    val formattedTime: String
        get() {
            val hrs = totalMinutes / 60
            val mins = totalMinutes % 60
            return when {
                hrs >= 10 -> "${hrs}h ${mins}m"
                hrs > 0 -> "${hrs}h ${mins}m"
                else -> "$totalMinutes min"
            }
        }
}

@Immutable
data class RecapAvailability(
    val label: String,
    val initialPeriod: RecapPeriod
)

object RecapAnalytics {

    /**
     * Returns the scheduled Home Recap prompt when inside an active Recap window:
     * - 1 month before New Year (all of December): "Get your Audra Recap" (Year-End / All-Time)
     * - Monthly drop (1st–2nd or last day of the month): "Your Audra Recap" (Monthly)
     * - Weekly drop (every Sunday & Monday): "Your Audra Recap" (Weekly)
     * Returns null outside those windows so Home stays uncluttered.
     */
    fun activeRecapPrompt(today: LocalDate = LocalDate.now()): RecapAvailability? = when {
        today.month == Month.DECEMBER ->
            RecapAvailability("Get your Audra Recap", RecapPeriod.ALL_TIME)
        today.dayOfMonth <= 2 || today.dayOfMonth == today.lengthOfMonth() ->
            RecapAvailability("Your Audra Recap", RecapPeriod.THIS_MONTH)
        today.dayOfWeek == DayOfWeek.SUNDAY || today.dayOfWeek == DayOfWeek.MONDAY ->
            RecapAvailability("Your Audra Recap", RecapPeriod.THIS_WEEK)
        else -> null
    }

    fun compute(
        period: RecapPeriod,
        historyEntries: List<HistoryEntry>,
        playEvents: List<PlayEvent>,
        favoriteTrackIds: Set<String>,
        allTracks: List<Track>
    ): RecapSummary {
        val nowMs = System.currentTimeMillis()
        val cutoffMs = period.windowDays?.let { nowMs - it * 24L * 60L * 60L * 1000L } ?: 0L
        val trackLookup = buildMap<String, Track> {
            allTracks.forEach { put(it.id, it) }
            historyEntries.forEach { put(it.track.id, it.track) }
        }

        // Count plays per track using playEvents when available, seamlessly merging legacy HistoryEntry counts
        val playsPerTrack = LinkedHashMap<String, Int>()
        val durationPerTrackSec = LinkedHashMap<String, Long>()
        val timestamps = mutableListOf<Long>()
        var localPlays = 0
        var streamPlays = 0
        var downloadedPlays = 0
        var hiResPlays = 0

        val scopedEvents = if (cutoffMs > 0L) playEvents.filter { it.timestampMs >= cutoffMs } else playEvents
        val eventTrackCounts = scopedEvents.groupingBy { it.trackId }.eachCount()

        scopedEvents.forEach { ev ->
            playsPerTrack[ev.trackId] = (playsPerTrack[ev.trackId] ?: 0) + 1
            val dur = ev.durationSec.takeIf { it in 15..3600 } ?: 200
            durationPerTrackSec[ev.trackId] = (durationPerTrackSec[ev.trackId] ?: 0L) + dur
            timestamps.add(ev.timestampMs)
            when (ev.source) {
                AudioSource.LOCAL -> localPlays++
                AudioSource.DOWNLOADED -> downloadedPlays++
                AudioSource.YOUTUBE_MUSIC -> streamPlays++
            }
            if (ev.isHiRes) hiResPlays++
        }

        // Merge HistoryEntry records (gives immediate full stats for songs played before play_events existed)
        historyEntries.forEach { entry ->
            if (cutoffMs > 0L && entry.lastPlayedMs < cutoffMs) return@forEach
            val alreadyCounted = eventTrackCounts[entry.track.id] ?: 0
            val extraPlays = if (period == RecapPeriod.ALL_TIME) {
                (entry.playCount - alreadyCounted).coerceAtLeast(0)
            } else if (alreadyCounted == 0) {
                entry.playCount.coerceAtLeast(1)
            } else 0

            if (extraPlays > 0) {
                playsPerTrack[entry.track.id] = (playsPerTrack[entry.track.id] ?: 0) + extraPlays
                val dur = entry.track.durationSec.takeIf { it in 15..3600 } ?: 200
                durationPerTrackSec[entry.track.id] = (durationPerTrackSec[entry.track.id] ?: 0L) + (dur.toLong() * extraPlays)
                timestamps.add(entry.lastPlayedMs)
                when (entry.track.source) {
                    AudioSource.LOCAL -> localPlays += extraPlays
                    AudioSource.DOWNLOADED -> downloadedPlays += extraPlays
                    AudioSource.YOUTUBE_MUSIC -> streamPlays += extraPlays
                }
                if (entry.track.isHiResAudio) hiResPlays += extraPlays
            }
        }

        val totalPlays = playsPerTrack.values.sum()
        val totalMinutes = ((durationPerTrackSec.values.sum() + 30L) / 60L).toInt().coerceAtLeast(if (totalPlays > 0) 1 else 0)

        val topSongs = playsPerTrack.entries
            .mapNotNull { (id, count) ->
                val track = trackLookup[id] ?: return@mapNotNull null
                val mins = ((durationPerTrackSec[id] ?: (count * 200L)) / 60L).toInt().coerceAtLeast(1)
                RecapSongStat(track = track, playCount = count, minutesListened = mins)
            }
            .sortedWith(compareByDescending<RecapSongStat> { it.playCount }.thenByDescending { it.minutesListened })

        // Aggregate artists (splitting primary artist cleanly)
        data class ArtistAcc(
            val displayName: String,
            var plays: Int,
            var sec: Long,
            val artwork: ArtworkSpec,
            var bestSongTitle: String,
            var bestSongPlays: Int
        )
        val artistAccMap = LinkedHashMap<String, ArtistAcc>()
        topSongs.forEach { stat ->
            val rawArtist = stat.track.artist.substringBefore(",").substringBefore(" feat.").substringBefore(" ft.").trim()
            if (rawArtist.isBlank() || rawArtist.equals("Unknown Artist", ignoreCase = true)) return@forEach
            val key = rawArtist.lowercase(Locale.US)
            val trackSec = durationPerTrackSec[stat.track.id] ?: (stat.playCount * 200L)
            val existing = artistAccMap[key]
            if (existing == null) {
                artistAccMap[key] = ArtistAcc(
                    displayName = rawArtist,
                    plays = stat.playCount,
                    sec = trackSec,
                    artwork = stat.track.artwork,
                    bestSongTitle = stat.track.title,
                    bestSongPlays = stat.playCount
                )
            } else {
                existing.plays += stat.playCount
                existing.sec += trackSec
                if (stat.playCount > existing.bestSongPlays) {
                    existing.bestSongPlays = stat.playCount
                    existing.bestSongTitle = stat.track.title
                }
            }
        }
        val topArtists = artistAccMap.values
            .sortedWith(compareByDescending<ArtistAcc> { it.plays }.thenByDescending { it.sec })
            .map {
                RecapArtistStat(
                    name = it.displayName,
                    playCount = it.plays,
                    minutesListened = (it.sec / 60L).toInt().coerceAtLeast(1),
                    artwork = it.artwork,
                    topSongTitle = it.bestSongTitle
                )
            }

        // Aggregate albums (excluding generic placeholder album labels)
        val genericAlbums = setOf("youtube music", "radio mix", "audra downloads", "unknown album", "")
        data class AlbumAcc(val title: String, val artist: String, var plays: Int, val artwork: ArtworkSpec)
        val albumAccMap = LinkedHashMap<String, AlbumAcc>()
        topSongs.forEach { stat ->
            val albumClean = stat.track.album.trim()
            if (albumClean.lowercase(Locale.US) in genericAlbums) return@forEach
            val key = albumClean.lowercase(Locale.US)
            val existing = albumAccMap[key]
            if (existing == null) {
                albumAccMap[key] = AlbumAcc(albumClean, stat.track.artist, stat.playCount, stat.track.artwork)
            } else {
                existing.plays += stat.playCount
            }
        }
        val topAlbums = albumAccMap.values
            .sortedByDescending { it.plays }
            .map { RecapAlbumStat(it.title, it.artist, it.plays, it.artwork) }

        // Peak listening time of day
        val buckets = IntArray(4) // 0=Morning(5-11), 1=Afternoon(12-17), 2=Evening(18-22), 3=Late Night(23-4)
        val cal = Calendar.getInstance()
        timestamps.forEach { ts ->
            cal.timeInMillis = ts
            val h = cal.get(Calendar.HOUR_OF_DAY)
            when (h) {
                in 5..11 -> buckets[0]++
                in 12..17 -> buckets[1]++
                in 18..22 -> buckets[2]++
                else -> buckets[3]++
            }
        }
        val peakBucket = buckets.indices.maxByOrNull { buckets[it] } ?: 2
        val peakTimeLabel = when (peakBucket) {
            0 -> "Morning Listener"
            1 -> "Afternoon Groover"
            2 -> "Evening Chiller"
            else -> "Late Night Owl"
        }

        // Consecutive active listening days streak
        val zone = ZoneId.systemDefault()
        val activeDays = timestamps.map { Instant.ofEpochMilli(it).atZone(zone).toLocalDate() }.toSortedSet(compareByDescending { it })
        var streak = 0
        if (activeDays.isNotEmpty()) {
            var cursor = LocalDate.now(zone)
            if (cursor !in activeDays && cursor.minusDays(1) in activeDays) {
                cursor = cursor.minusDays(1)
            }
            while (cursor in activeDays) {
                streak++
                cursor = cursor.minusDays(1)
            }
            if (streak == 0) streak = 1
        }

        // Source mix percentages
        val safeTotal = totalPlays.coerceAtLeast(1)
        val localPct = ((localPlays * 100f) / safeTotal).roundToInt().coerceIn(0, 100)
        val dlPct = ((downloadedPlays * 100f) / safeTotal).roundToInt().coerceIn(0, 100)
        val streamPct = (100 - localPct - dlPct).coerceIn(0, 100)
        val hiResPct = ((hiResPlays * 100f) / safeTotal).roundToInt().coerceIn(0, 100)

        // Fun listener persona
        val topArtistShare = if (totalPlays > 0 && topArtists.isNotEmpty()) {
            topArtists.first().playCount.toFloat() / totalPlays.toFloat()
        } else 0f
        val topSongPlays = topSongs.firstOrNull()?.playCount ?: 0
        val (persona, tagline) = when {
            hiResPct >= 45 -> "Hi-Res Purist" to "Lossless audio runs through your veins."
            peakBucket == 3 && totalPlays >= 5 -> "Midnight Audiophile" to "Your best tracks hit hardest after dark."
            topArtistShare >= 0.35f && topArtists.isNotEmpty() ->
                "Loyal Devotee" to "${topArtists.first().name} owns your queue."
            topSongPlays >= 8 -> "Repeat Champion" to "When a song hits, you run it back non-stop."
            artistAccMap.size >= 15 -> "Sound Explorer" to "Always chasing fresh artists & new vibes."
            localPct + dlPct >= 65 -> "Offline Voyager" to "Zero signal? Zero problem — your library travels everywhere."
            else -> "Daily Listener" to "Curating your own personal soundtrack every day."
        }

        return RecapSummary(
            period = period,
            totalPlays = totalPlays,
            totalMinutes = totalMinutes,
            uniqueSongs = topSongs.size,
            uniqueArtists = artistAccMap.size,
            uniqueAlbums = albumAccMap.size,
            favoriteCount = favoriteTrackIds.size,
            streakDays = streak,
            peakTimeLabel = peakTimeLabel,
            listenerPersona = persona,
            personaTagline = tagline,
            topSongs = topSongs.take(10),
            topArtists = topArtists.take(5),
            topAlbums = topAlbums.take(5),
            sourceMix = RecapSourceMix(
                localPct = localPct,
                streamingPct = streamPct,
                downloadedPct = dlPct,
                hiResPct = hiResPct
            )
        )
    }

    /**
     * Renders a crisp 1080×1620 PNG share card ready for Instagram Stories, Facebook, Messenger, or X.
     */
    suspend fun renderShareCardBitmap(
        context: Context,
        summary: RecapSummary,
        theme: RecapCardTheme,
        userName: String?
    ): Bitmap = withContext(Dispatchers.IO) {
        val w = 1080
        val h = 1620
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)

        val leadArtSpec = summary.topSongs.firstOrNull()?.track?.artwork
        val accentInt = leadArtSpec?.primaryColor?.toArgb() ?: 0xFFFF3B6B.toInt()
        val isLightCard = theme == RecapCardTheme.MINIMAL_LIGHT

        // 1. Background gradient
        val bgColors = when (theme) {
            RecapCardTheme.OBSIDIAN -> intArrayOf(0xFF14151B.toInt(), 0xFF0A0B0E.toInt(), 0xFF060608.toInt())
            RecapCardTheme.ARTWORK_GLOW -> intArrayOf(
                blendColors(0xFF121218.toInt(), accentInt, 0.42f),
                blendColors(0xFF0B0B10.toInt(), accentInt, 0.16f),
                0xFF07070A.toInt()
            )
            RecapCardTheme.MINIMAL_LIGHT -> intArrayOf(0xFFFAFAFC.toInt(), 0xFFF2F3F7.toInt(), 0xFFECEEF3.toInt())
            RecapCardTheme.VINYL_GOLD -> intArrayOf(0xFF1E1912.toInt(), 0xFF12100C.toInt(), 0xFF090806.toInt())
        }
        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(0f, 0f, w.toFloat(), h.toFloat(), bgColors, floatArrayOf(0f, 0.55f, 1f), Shader.TileMode.CLAMP)
        }
        canvas.drawRect(0f, 0f, w.toFloat(), h.toFloat(), bgPaint)

        val primaryText = if (isLightCard) 0xFF111114.toInt() else 0xFFFFFFFF.toInt()
        val secondaryText = if (isLightCard) 0xFF5A5B66.toInt() else 0xFFB0B2BE.toInt()
        val cardFill = when (theme) {
            RecapCardTheme.MINIMAL_LIGHT -> 0xFFFFFFFF.toInt()
            RecapCardTheme.VINYL_GOLD -> 0x1AFFF5DC
            else -> 0x16FFFFFF
        }
        val cardBorder = when (theme) {
            RecapCardTheme.MINIMAL_LIGHT -> 0x1A000000
            RecapCardTheme.VINYL_GOLD -> 0x33FBBF24
            else -> 0x24FFFFFF
        }
        val highlightColor = when (theme) {
            RecapCardTheme.VINYL_GOLD -> 0xFFFBBF24.toInt()
            RecapCardTheme.MINIMAL_LIGHT -> 0xFF111114.toInt()
            RecapCardTheme.ARTWORK_GLOW -> blendColors(0xFFFFFFFF.toInt(), accentInt, 0.45f)
            RecapCardTheme.OBSIDIAN -> 0xFF34D399.toInt()
        }

        val pad = 72f

        // 2. Top Brand Row
        val eyebrowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = highlightColor
            textSize = 26f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            letterSpacing = 0.14f
        }
        canvas.drawText("AUDRA · ${summary.period.badgeText}", pad, 108f, eyebrowPaint)

        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = primaryText
            textSize = 62f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val heading = if (!userName.isNullOrBlank()) "${userName}'s Recap" else "My Listening Recap"
        canvas.drawText(ellipsize(heading, titlePaint, w - pad * 2), pad, 182f, titlePaint)

        val subPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = secondaryText
            textSize = 30f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
        }
        canvas.drawText("${summary.listenerPersona}  ·  ${summary.peakTimeLabel}", pad, 232f, subPaint)

        // 3. Hero Cover + Big Metric Strip
        val heroRect = RectF(pad, 276f, w - pad, 560f)
        drawRoundedBox(canvas, heroRect, 36f, cardFill, cardBorder)

        val artSize = 216f
        val artRect = RectF(heroRect.left + 34f, heroRect.top + 34f, heroRect.left + 34f + artSize, heroRect.top + 34f + artSize)
        val artBitmap = loadBitmapForUri(context, leadArtSpec?.imageUri)
        if (artBitmap != null) {
            drawRoundedBitmap(canvas, artBitmap, artRect, 26f)
        } else {
            val phPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = accentInt }
            canvas.drawRoundRect(artRect, 26f, 26f, phPaint)
        }

        val statsX = artRect.right + 42f
        val bigNumPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = primaryText
            textSize = 64f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val statLblPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = secondaryText
            textSize = 25f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
        }
        canvas.drawText(summary.formattedTime, statsX, heroRect.top + 96f, bigNumPaint)
        canvas.drawText("Listened", statsX, heroRect.top + 132f, statLblPaint)

        val miniNumPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = primaryText
            textSize = 36f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        canvas.drawText("${summary.totalPlays} plays", statsX, heroRect.top + 206f, miniNumPaint)
        canvas.drawText("${summary.uniqueSongs} songs · ${summary.uniqueArtists} artists", statsX, heroRect.top + 246f, statLblPaint)

        // 4. Two-Column Top 5 Songs & Top 5 Artists
        val sectionTitlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = highlightColor
            textSize = 24f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            letterSpacing = 0.12f
        }
        val rankPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = secondaryText
            textSize = 30f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val rowPrimaryPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = primaryText
            textSize = 32f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val rowSubPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = secondaryText
            textSize = 25f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
        }

        // Top Songs Box
        val songsBox = RectF(pad, 598f, w - pad, 1084f)
        drawRoundedBox(canvas, songsBox, 32f, cardFill, cardBorder)
        canvas.drawText("TOP SONGS", songsBox.left + 36f, songsBox.top + 56f, sectionTitlePaint)
        var y = songsBox.top + 116f
        summary.topSongs.take(5).forEachIndexed { idx, stat ->
            canvas.drawText("${idx + 1}", songsBox.left + 36f, y, rankPaint)
            val textX = songsBox.left + 92f
            val maxW = songsBox.width() - 250f
            canvas.drawText(ellipsize(stat.track.title, rowPrimaryPaint, maxW), textX, y - 4f, rowPrimaryPaint)
            canvas.drawText(ellipsize(stat.track.artist, rowSubPaint, maxW), textX, y + 29f, rowSubPaint)
            val countStr = "${stat.playCount}×"
            val cw = rankPaint.measureText(countStr)
            canvas.drawText(countStr, songsBox.right - 36f - cw, y + 8f, rankPaint)
            y += 78f
        }

        // Top Artists Box
        val artistsBox = RectF(pad, 1118f, w - pad, 1480f)
        drawRoundedBox(canvas, artistsBox, 32f, cardFill, cardBorder)
        canvas.drawText("TOP ARTISTS", artistsBox.left + 36f, artistsBox.top + 54f, sectionTitlePaint)
        var ay = artistsBox.top + 110f
        summary.topArtists.take(5).forEachIndexed { idx, artist ->
            canvas.drawText("${idx + 1}", artistsBox.left + 36f, ay, rankPaint)
            val textX = artistsBox.left + 92f
            val maxW = artistsBox.width() - 290f
            canvas.drawText(ellipsize(artist.name, rowPrimaryPaint, maxW), textX, ay, rowPrimaryPaint)
            val meta = "${artist.playCount} plays"
            val mw = rowSubPaint.measureText(meta)
            canvas.drawText(meta, artistsBox.right - 36f - mw, ay, rowSubPaint)
            ay += 54f
        }

        // 5. Clean Footer Brand Signature
        val footerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = secondaryText
            textSize = 26f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        canvas.drawText("Audra Music Player", pad, 1554f, footerPaint)
        val siteText = "audra-player.vercel.app"
        val sw = rowSubPaint.measureText(siteText)
        canvas.drawText(siteText, w - pad - sw, 1554f, rowSubPaint)

        bmp
    }

    suspend fun shareRecapCard(
        context: Context,
        summary: RecapSummary,
        theme: RecapCardTheme,
        userName: String?
    ): Boolean {
        val bmp = renderShareCardBitmap(context, summary, theme, userName)
        return withContext(Dispatchers.IO) {
            runCatching {
                val dir = File(context.cacheDir, "recap").apply { mkdirs() }
                val outFile = File(dir, "audra_recap_${summary.period.name.lowercase(Locale.US)}.png")
                FileOutputStream(outFile).use { fos ->
                    bmp.compress(Bitmap.CompressFormat.PNG, 100, fos)
                }
                val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", outFile)
                val shareText = buildString {
                    append("My Audra ${summary.period.label} Recap: ")
                    append("${summary.formattedTime} listened · ${summary.totalPlays} plays")
                    summary.topArtists.firstOrNull()?.let { append(" · #1 Artist: ${it.name}") }
                    summary.topSongs.firstOrNull()?.let { append(" · #1 Song: ${it.track.title}") }
                }
                val intent = Intent(Intent.ACTION_SEND).apply {
                    type = "image/png"
                    putExtra(Intent.EXTRA_STREAM, uri)
                    putExtra(Intent.EXTRA_TEXT, shareText)
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
                val chooser = Intent.createChooser(intent, "Share Audra Recap").apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(chooser)
                true
            }.getOrDefault(false)
        }
    }

    suspend fun saveRecapCardToGallery(
        context: Context,
        summary: RecapSummary,
        theme: RecapCardTheme,
        userName: String?
    ): Boolean {
        val bmp = renderShareCardBitmap(context, summary, theme, userName)
        return withContext(Dispatchers.IO) {
            runCatching {
                val filename = "Audra_Recap_${summary.period.name}_${System.currentTimeMillis()}.png"
                val resolver = context.contentResolver
                val values = ContentValues().apply {
                    put(MediaStore.Images.Media.DISPLAY_NAME, filename)
                    put(MediaStore.Images.Media.MIME_TYPE, "image/png")
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                        put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/Audra")
                        put(MediaStore.Images.Media.IS_PENDING, 1)
                    }
                }
                val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values) ?: return@runCatching false
                resolver.openOutputStream(uri)?.use { out ->
                    bmp.compress(Bitmap.CompressFormat.PNG, 100, out)
                } ?: return@runCatching false
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    values.clear()
                    values.put(MediaStore.Images.Media.IS_PENDING, 0)
                    resolver.update(uri, values, null, null)
                }
                true
            }.getOrDefault(false)
        }
    }

    private fun drawRoundedBox(canvas: Canvas, rect: RectF, radius: Float, fillColor: Int, strokeColor: Int) {
        val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = fillColor
            style = Paint.Style.FILL
        }
        val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = strokeColor
            style = Paint.Style.STROKE
            strokeWidth = 2f
        }
        canvas.drawRoundRect(rect, radius, radius, fillPaint)
        canvas.drawRoundRect(rect, radius, radius, strokePaint)
    }

    private fun drawRoundedBitmap(canvas: Canvas, bitmap: Bitmap, dest: RectF, radius: Float) {
        val save = canvas.save()
        val path = android.graphics.Path().apply { addRoundRect(dest, radius, radius, android.graphics.Path.Direction.CW) }
        canvas.clipPath(path)
        val scale = maxOf(dest.width() / bitmap.width.toFloat(), dest.height() / bitmap.height.toFloat())
        val dw = bitmap.width * scale
        val dh = bitmap.height * scale
        val left = dest.left - (dw - dest.width()) / 2f
        val top = dest.top - (dh - dest.height()) / 2f
        canvas.drawBitmap(bitmap, null, RectF(left, top, left + dw, top + dh), Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG))
        canvas.restoreToCount(save)
    }

    private fun loadBitmapForUri(context: Context, uriStr: String?): Bitmap? {
        if (uriStr.isNullOrBlank()) return null
        return runCatching {
            when {
                uriStr.startsWith("http://") || uriStr.startsWith("https://") -> {
                    val conn = (URL(uriStr).openConnection() as HttpURLConnection).apply {
                        connectTimeout = 4000
                        readTimeout = 4000
                    }
                    conn.inputStream.use { BitmapFactory.decodeStream(it) }
                }
                uriStr.startsWith("content://") -> {
                    context.contentResolver.openInputStream(android.net.Uri.parse(uriStr))?.use {
                        BitmapFactory.decodeStream(it)
                    }
                }
                else -> {
                    val f = File(uriStr.removePrefix("file://"))
                    if (f.exists()) BitmapFactory.decodeFile(f.absolutePath) else null
                }
            }
        }.getOrNull()
    }

    private fun ellipsize(text: String, paint: Paint, maxWidth: Float): String {
        if (paint.measureText(text) <= maxWidth) return text
        var end = text.length
        while (end > 1 && paint.measureText(text.substring(0, end) + "…") > maxWidth) {
            end--
        }
        return text.substring(0, end.coerceAtLeast(1)) + "…"
    }

    private fun blendColors(base: Int, overlay: Int, ratio: Float): Int {
        val inv = 1f - ratio
        val r = (android.graphics.Color.red(base) * inv + android.graphics.Color.red(overlay) * ratio).roundToInt().coerceIn(0, 255)
        val g = (android.graphics.Color.green(base) * inv + android.graphics.Color.green(overlay) * ratio).roundToInt().coerceIn(0, 255)
        val b = (android.graphics.Color.blue(base) * inv + android.graphics.Color.blue(overlay) * ratio).roundToInt().coerceIn(0, 255)
        return android.graphics.Color.rgb(r, g, b)
    }
}
