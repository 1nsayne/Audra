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
    ARTWORK_GLOW("Glow"),
    OBSIDIAN("Obsidian"),
    VINYL_GOLD("Gold"),
    MINIMAL_LIGHT("Light")
}

enum class RecapCardKind(val label: String) {
    TIME_LISTENED("Minutes"),
    TOP_SONG("#1 Song"),
    TOP_SONGS("Top 5 Songs"),
    TOP_ARTIST("#1 Artist"),
    TOP_ARTISTS("Top 5 Artists"),
    VIBE("Your Vibe"),
    SUMMARY("Recap Poster")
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
     * Returns the scheduled Home Recap prompt only inside an active Recap window:
     * - 1 week before New Year (Dec 25 – Dec 31): Yearly / Overall Recap ("Get your Audra Recap")
     * - Last 2 days of the month (e.g., 29–30 or 30–31): Monthly Recap ("Your Audra Recap")
     * - Every Friday: Weekly Recap ("Your Audra Recap")
     * Returns null on all other days so Home stays clean.
     */
    fun activeRecapPrompt(today: LocalDate = LocalDate.now()): RecapAvailability? = when {
        today.month == Month.DECEMBER && today.dayOfMonth >= 25 ->
            RecapAvailability("Get your Audra Recap", RecapPeriod.ALL_TIME)
        today.dayOfMonth >= today.lengthOfMonth() - 1 ->
            RecapAvailability("Your Audra Recap", RecapPeriod.THIS_MONTH)
        today.dayOfWeek == DayOfWeek.FRIDAY ->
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
     * Renders a crisp, colorful 1080×1920 (9:16 Story) Spotify-Wrapped-style PNG
     * matching the exact artistic slide the user is viewing.
     */
    suspend fun renderStoryCardBitmap(
        context: Context,
        summary: RecapSummary,
        cardKind: RecapCardKind,
        theme: RecapCardTheme,
        userName: String?
    ): Bitmap = withContext(Dispatchers.IO) {
        val w = 1080
        val h = 1920
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)

        val leadTrack = summary.topSongs.firstOrNull()?.track
        val topArtist = summary.topArtists.firstOrNull()
        val pad = 76f

        fun paintBold(colorInt: Int, size: Float, spacing: Float = 0f, align: Paint.Align = Paint.Align.LEFT) =
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = colorInt
                textSize = size
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
                letterSpacing = spacing
                textAlign = align
            }

        fun paintRegular(colorInt: Int, size: Float, align: Paint.Align = Paint.Align.LEFT) =
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = colorInt
                textSize = size
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
                textAlign = align
            }

        // Helper: stepped pixelated corner diamond mosaic (Spotify Wrapped 2024 signature!)
        fun drawSteppedPixelDiamondBg(centerFill: Int, palette: IntArray) {
            canvas.drawColor(centerFill)
            val cols = 15
            val cell = w / cols.toFloat()
            val rows = (h / cell).toInt() + 1
            val cx = cols / 2f
            val cy = rows / 2f
            val maxDist = cols * 0.64f
            val sqPaint = Paint(Paint.ANTI_ALIAS_FLAG)
            for (r in 0 until rows) {
                for (c in 0 until cols) {
                    val dx = kotlin.math.abs((c + 0.5f) - cx)
                    val dy = kotlin.math.abs((r + 0.5f) - cy) * 0.56f
                    val d = dx + dy
                    if (d > maxDist) {
                        val band = ((d - maxDist) / 0.85f).toInt().coerceIn(0, palette.lastIndex)
                        sqPaint.color = palette[band]
                        canvas.drawRect(c * cell, r * cell, (c + 1) * cell + 1f, (r + 1) * cell + 1f, sqPaint)
                    }
                }
            }
        }

        // Helper: 3D stepped kinetic diagonal ribbons (Slide 1 & Summary)
        fun drawSteppedKineticRibbons(topColors: IntArray, bottomColors: IntArray) {
            canvas.drawColor(0xFF050507.toInt())
            val p = Paint(Paint.ANTI_ALIAS_FLAG)
            for (i in 0 until 12) {
                val frac = i / 11f
                p.color = topColors[(frac * (topColors.size - 1)).roundToInt().coerceIn(0, topColors.lastIndex)]
                val path = android.graphics.Path().apply {
                    val yBase = 48f + i * 36f
                    moveTo(-40f, yBase)
                    lineTo(w * 0.54f - i * 16f, yBase + 260f)
                    lineTo(w + 40f, yBase - 30f)
                    lineTo(w + 40f, yBase + 38f)
                    lineTo(w * 0.54f - i * 16f, yBase + 328f)
                    lineTo(-40f, yBase + 68f)
                    close()
                }
                canvas.drawPath(path, p)
            }
            for (i in 0 until 12) {
                val frac = i / 11f
                p.color = bottomColors[(frac * (bottomColors.size - 1)).roundToInt().coerceIn(0, bottomColors.lastIndex)]
                val path = android.graphics.Path().apply {
                    val yBase = h - 420f + i * 36f
                    moveTo(-40f, yBase + 170f)
                    lineTo(w * 0.44f + i * 14f, yBase - 110f)
                    lineTo(w + 40f, yBase + 200f)
                    lineTo(w + 40f, yBase + 266f)
                    lineTo(w * 0.44f + i * 14f, yBase - 42f)
                    lineTo(-40f, yBase + 238f)
                    close()
                }
                canvas.drawPath(path, p)
            }
        }

        // Helper: sweeping iridescent curved rainbow ribbons (Slide 6 Vibe)
        fun drawSweepingRainbowRibbons() {
            canvas.drawColor(0xFF060608.toInt())
            val ribbonColors = intArrayOf(
                0xFFFF006E.toInt(),
                0xFFFF4D00.toInt(),
                0xFFFFD60A.toInt(),
                0xFF00F5D4.toInt(),
                0xFF3A86FF.toInt(),
                0xFF8338EC.toInt()
            )
            val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeCap = Paint.Cap.ROUND
            }
            for (i in 0 until 18) {
                val t = i / 17f
                stroke.color = ribbonColors[(t * (ribbonColors.size - 1)).roundToInt().coerceIn(0, ribbonColors.lastIndex)]
                stroke.alpha = (235 - i * 6).coerceIn(110, 240)
                stroke.strokeWidth = 68f - i * 1.8f
                val path = android.graphics.Path().apply {
                    moveTo(w * 0.92f - i * 24f, 160f + i * 14f)
                    cubicTo(
                        w * 0.05f + i * 12f, h * 0.28f + i * 22f,
                        w * 0.08f + i * 26f, h * 0.66f - i * 16f,
                        w * 0.88f - i * 18f, h * 0.90f - i * 10f
                    )
                }
                canvas.drawPath(path, stroke)
            }
            // Subtle dark vignette across center for razor-sharp text contrast
            val scrim = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = LinearGradient(
                    0f, h * 0.25f, 0f, h * 0.78f,
                    intArrayOf(0x00060608, 0xCC060608.toInt(), 0xCC060608.toInt(), 0x00060608),
                    floatArrayOf(0f, 0.28f, 0.72f, 1f),
                    Shader.TileMode.CLAMP
                )
            }
            canvas.drawRect(0f, h * 0.25f, w.toFloat(), h * 0.78f, scrim)
        }

        val darkFooter: Boolean = when (cardKind) {
            RecapCardKind.TOP_SONG, RecapCardKind.TOP_SONGS, RecapCardKind.TOP_ARTISTS -> true
            else -> false
        }

        when (cardKind) {
            RecapCardKind.TIME_LISTENED -> {
                drawSteppedKineticRibbons(
                    topColors = intArrayOf(0xFF4A004E.toInt(), 0xFFB5179E.toInt(), 0xFFFF006E.toInt(), 0xFFFF4D6D.toInt(), 0xFFFF8500.toInt()),
                    bottomColors = intArrayOf(0xFFFF8500.toInt(), 0xFFFF006E.toInt(), 0xFFB5179E.toInt(), 0xFF7209B7.toInt(), 0xFF240046.toInt())
                )
                val greeting = if (!userName.isNullOrBlank()) "Hi $userName" else "Your Audra Recap"
                canvas.drawText(greeting, w / 2f, 770f, paintBold(0xFFFF4D6D.toInt(), 42f, 0.04f, Paint.Align.CENTER))
                canvas.drawText("You listened for", w / 2f, 864f, paintBold(0xFFFFFFFF.toInt(), 64f, 0f, Paint.Align.CENTER))
                canvas.drawText(summary.formattedTime, w / 2f, 1004f, paintBold(0xFFFFD60A.toInt(), 118f, -0.02f, Paint.Align.CENTER))
                canvas.drawText(
                    "${summary.totalPlays} plays  ·  ${summary.uniqueSongs} songs  ·  ${summary.uniqueArtists} artists",
                    w / 2f, 1094f, paintRegular(0xFFD9DBE8.toInt(), 36f, Paint.Align.CENTER)
                )
                canvas.drawText(
                    "${summary.streakDays}-day streak  ·  ${summary.peakTimeLabel}",
                    w / 2f, 1152f, paintBold(0xFF00F5D4.toInt(), 34f, 0.02f, Paint.Align.CENTER)
                )
            }

            RecapCardKind.TOP_SONG -> {
                drawSteppedPixelDiamondBg(
                    centerFill = 0xFFFFE600.toInt(),
                    palette = intArrayOf(0xFF80ED99.toInt(), 0xFF00E5FF.toInt(), 0xFF2563EB.toInt(), 0xFF1D1B84.toInt(), 0xFF05050A.toInt())
                )
                val topSong = summary.topSongs.firstOrNull()
                val artBitmap = loadBitmapForUri(context, topSong?.track?.artwork?.imageUri)
                val artSize = 520f
                val left = (w - artSize) / 2f
                val artRect = RectF(left, 440f, left + artSize, 440f + artSize)
                if (artBitmap != null) {
                    drawRoundedBitmap(canvas, artBitmap, artRect, 24f)
                } else {
                    canvas.drawRoundRect(artRect, 24f, 24f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF111114.toInt() })
                }
                canvas.drawText("YOUR #1 SONG WAS", w / 2f, 1070f, paintBold(0xFF111114.toInt(), 32f, 0.12f, Paint.Align.CENTER))
                val titleP = paintBold(0xFF0B0B0E.toInt(), 72f, -0.02f, Paint.Align.CENTER)
                canvas.drawText(ellipsize(topSong?.track?.title ?: "No plays yet", titleP, w - pad * 2.2f), w / 2f, 1164f, titleP)
                val artistP = paintBold(0xFF23232A.toInt(), 42f, 0f, Paint.Align.CENTER)
                canvas.drawText(ellipsize(topSong?.track?.artist ?: "", artistP, w - pad * 2.2f), w / 2f, 1232f, artistP)
                canvas.drawText(
                    "Played ${topSong?.playCount ?: 0} times  ·  ${topSong?.minutesListened ?: 0} min",
                    w / 2f, 1320f, paintBold(0xFF1D4ED8.toInt(), 36f, 0f, Paint.Align.CENTER)
                )
            }

            RecapCardKind.TOP_SONGS -> {
                drawSteppedPixelDiamondBg(
                    centerFill = 0xFF0B132B.toInt(),
                    palette = intArrayOf(0xFF00E5FF.toInt(), 0xFF2563EB.toInt(), 0xFF80ED99.toInt(), 0xFF06070B.toInt())
                )
                // Slanted Canary Yellow Poster Sheet
                val sheetPath = android.graphics.Path().apply {
                    moveTo(0f, 270f)
                    lineTo(w.toFloat(), 190f)
                    lineTo(w.toFloat(), 1680f)
                    lineTo(0f, 1590f)
                    close()
                }
                canvas.drawPath(sheetPath, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFF9E600.toInt() })

                canvas.drawText("My Top Songs", pad, 444f, paintBold(0xFF0B0B0E.toInt(), 76f, -0.02f))

                var y = 556f
                summary.topSongs.take(5).forEachIndexed { idx, stat ->
                    canvas.drawText("${idx + 1}", pad, y + 64f, paintBold(0xFF0B0B0E.toInt(), 56f))
                    val artR = RectF(pad + 68f, y - 16f, pad + 188f, y + 104f)
                    val ab = loadBitmapForUri(context, stat.track.artwork.imageUri)
                    if (ab != null) drawRoundedBitmap(canvas, ab, artR, 14f)
                    else canvas.drawRoundRect(artR, 14f, 14f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF111114.toInt() })

                    val tx = pad + 216f
                    val mw = w - tx - pad - 96f
                    val tp = paintBold(0xFF0B0B0E.toInt(), 40f)
                    val ap = paintRegular(0xFF2E2E36.toInt(), 30f)
                    canvas.drawText(ellipsize(stat.track.title, tp, mw), tx, y + 36f, tp)
                    canvas.drawText(ellipsize(stat.track.artist, ap, mw), tx, y + 78f, ap)
                    val cnt = "${stat.playCount}×"
                    val cp = paintBold(0xFF0B0B0E.toInt(), 34f)
                    canvas.drawText(cnt, w - pad - cp.measureText(cnt), y + 54f, cp)
                    y += 186f
                }
            }

            RecapCardKind.TOP_ARTIST -> {
                drawSteppedPixelDiamondBg(
                    centerFill = 0xFFFF3300.toInt(),
                    palette = intArrayOf(0xFF80FF00.toInt(), 0xFF00D66C.toInt(), 0xFF007F5F.toInt(), 0xFF081C15.toInt(), 0xFF050507.toInt())
                )
                val artBitmap = loadBitmapForUri(context, topArtist?.artwork?.imageUri)
                val artSize = 520f
                val left = (w - artSize) / 2f
                val artRect = RectF(left, 440f, left + artSize, 440f + artSize)
                if (artBitmap != null) {
                    drawRoundedBitmap(canvas, artBitmap, artRect, 260f)
                } else {
                    canvas.drawOval(artRect, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF111114.toInt() })
                }
                canvas.drawText("YOUR #1 ARTIST WAS", w / 2f, 1072f, paintBold(0xFF0B0B0E.toInt(), 32f, 0.12f, Paint.Align.CENTER))
                val nameP = paintBold(0xFFFFFFFF.toInt(), 82f, -0.02f, Paint.Align.CENTER)
                canvas.drawText(ellipsize(topArtist?.name ?: "No plays yet", nameP, w - pad * 2.2f), w / 2f, 1172f, nameP)
                canvas.drawText(
                    "${topArtist?.playCount ?: 0} plays  ·  ${topArtist?.minutesListened ?: 0} minutes",
                    w / 2f, 1252f, paintBold(0xFF0B0B0E.toInt(), 38f, 0f, Paint.Align.CENTER)
                )
                val subP = paintBold(0xFFFFF3B0.toInt(), 34f, 0f, Paint.Align.CENTER)
                canvas.drawText(ellipsize("Top track: ${topArtist?.topSongTitle ?: "—"}", subP, w - pad * 2.2f), w / 2f, 1326f, subP)
            }

            RecapCardKind.TOP_ARTISTS -> {
                drawSteppedKineticRibbons(
                    topColors = intArrayOf(0xFFFF006E.toInt(), 0xFFFF2E63.toInt(), 0xFFFF6B00.toInt()),
                    bottomColors = intArrayOf(0xFFFF006E.toInt(), 0xFF7209B7.toInt(), 0xFF3A0CA3.toInt())
                )
                // Slanted Electric Cyan Poster Sheet
                val sheetPath = android.graphics.Path().apply {
                    moveTo(0f, 240f)
                    lineTo(w.toFloat(), 320f)
                    lineTo(w.toFloat(), 1610f)
                    lineTo(0f, 1700f)
                    close()
                }
                canvas.drawPath(sheetPath, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF2CC3FF.toInt() })

                canvas.drawText("My Top Artists", pad, 464f, paintBold(0xFF0B0B0E.toInt(), 76f, -0.02f))

                var y = 582f
                summary.topArtists.take(5).forEachIndexed { idx, artist ->
                    canvas.drawText("${idx + 1}", pad, y + 62f, paintBold(0xFF0B0B0E.toInt(), 56f))
                    val artR = RectF(pad + 68f, y - 16f, pad + 188f, y + 104f)
                    val ab = loadBitmapForUri(context, artist.artwork.imageUri)
                    if (ab != null) drawRoundedBitmap(canvas, ab, artR, 60f)
                    else canvas.drawOval(artR, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF0B0B0E.toInt() })

                    val tx = pad + 216f
                    val mw = w - tx - pad - 150f
                    val np = paintBold(0xFF0B0B0E.toInt(), 42f)
                    val sp = paintRegular(0xFF0A2E4D.toInt(), 28f)
                    canvas.drawText(ellipsize(artist.name, np, mw), tx, y + 36f, np)
                    canvas.drawText(ellipsize("Top: ${artist.topSongTitle}", sp, mw), tx, y + 78f, sp)
                    val cnt = "${artist.playCount} plays"
                    val cp = paintBold(0xFF0B0B0E.toInt(), 30f)
                    canvas.drawText(cnt, w - pad - cp.measureText(cnt), y + 54f, cp)
                    y += 186f
                }
            }

            RecapCardKind.VIBE -> {
                drawSweepingRainbowRibbons()
                canvas.drawText("YOUR LISTENING VIBE", w / 2f, 750f, paintBold(0xFFFFD60A.toInt(), 30f, 0.16f, Paint.Align.CENTER))
                val vp = paintBold(0xFFFFFFFF.toInt(), 84f, -0.02f, Paint.Align.CENTER)
                canvas.drawText(ellipsize(summary.listenerPersona, vp, w - pad * 1.6f), w / 2f, 862f, vp)
                val tp = paintRegular(0xFFE5E7F0.toInt(), 36f, Paint.Align.CENTER)
                canvas.drawText(ellipsize(summary.personaTagline, tp, w - pad * 1.8f), w / 2f, 938f, tp)

                val mix = summary.sourceMix
                canvas.drawText(
                    "Peak: ${summary.peakTimeLabel}  ·  ${mix.hiResPct}% Hi-Res",
                    w / 2f, 1054f, paintBold(0xFF00F5D4.toInt(), 36f, 0.02f, Paint.Align.CENTER)
                )
                canvas.drawText(
                    "Streaming ${mix.streamingPct}%   ·   Local ${mix.localPct}%   ·   Offline ${mix.downloadedPct}%",
                    w / 2f, 1120f, paintRegular(0xFFD0D4E4.toInt(), 32f, Paint.Align.CENTER)
                )
            }

            RecapCardKind.SUMMARY -> {
                canvas.drawColor(0xFF060608.toInt())
                // Iconic Spotify Wrapped final summary card: neon magenta + cyan diagonal folded ribbon behind #1 cover
                val p = Paint(Paint.ANTI_ALIAS_FLAG)
                val magentaBands = intArrayOf(0xFF560BAD.toInt(), 0xFFB5179E.toInt(), 0xFFFF006E.toInt(), 0xFFFF5E5B.toInt())
                for (i in 0 until 8) {
                    p.color = magentaBands[(i * magentaBands.size / 8).coerceIn(0, magentaBands.lastIndex)]
                    val ribbon = android.graphics.Path().apply {
                        val yOff = 200f + i * 28f
                        moveTo(-20f, yOff + 220f)
                        lineTo(w + 20f, yOff - 120f)
                        lineTo(w + 20f, yOff - 70f)
                        lineTo(-20f, yOff + 270f)
                        close()
                    }
                    canvas.drawPath(ribbon, p)
                }
                val cyanBands = intArrayOf(0xFF3A0CA3.toInt(), 0xFF4361EE.toInt(), 0xFF00BBF9.toInt(), 0xFF00F5D4.toInt())
                for (i in 0 until 6) {
                    p.color = cyanBands[(i * cyanBands.size / 6).coerceIn(0, cyanBands.lastIndex)]
                    val ribbon = android.graphics.Path().apply {
                        val yOff = h - 420f + i * 26f
                        moveTo(-20f, yOff - 40f)
                        lineTo(w + 20f, yOff + 190f)
                        lineTo(w + 20f, yOff + 236f)
                        lineTo(-20f, yOff + 6f)
                        close()
                    }
                    canvas.drawPath(ribbon, p)
                }

                // Centered #1 Artwork Cover
                val artSize = 420f
                val artLeft = (w - artSize) / 2f
                val artRect = RectF(artLeft, 210f, artLeft + artSize, 210f + artSize)
                val artBmp = loadBitmapForUri(context, leadTrack?.artwork?.imageUri)
                if (artBmp != null) drawRoundedBitmap(canvas, artBmp, artRect, 28f)
                else canvas.drawRoundRect(artRect, 28f, 28f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFFF006E.toInt() })

                // 2-Column Top Artists & Top Songs (Exact Spotify Wrapped Final Card!)
                val colGap = 48f
                val colW = (w - pad * 2 - colGap) / 2f
                val leftX = pad
                val rightX = pad + colW + colGap
                val listTop = 740f
                canvas.drawText("Top Artists", leftX, listTop, paintBold(0xFFFFD60A.toInt(), 32f, 0.04f))
                canvas.drawText("Top Songs", rightX, listTop, paintBold(0xFF00F5D4.toInt(), 32f, 0.04f))

                val rowP = paintBold(0xFFFFFFFF.toInt(), 34f)
                for (i in 0 until 5) {
                    val ry = listTop + 68f + i * 66f
                    summary.topArtists.getOrNull(i)?.let { a ->
                        canvas.drawText(ellipsize("${i + 1}  ${a.name}", rowP, colW), leftX, ry, rowP)
                    }
                    summary.topSongs.getOrNull(i)?.let { s ->
                        canvas.drawText(ellipsize("${i + 1}  ${s.track.title}", rowP, colW), rightX, ry, rowP)
                    }
                }

                // Bottom 2-Column Big Stat Summary
                val statTop = 1230f
                canvas.drawText("Time Listened", leftX, statTop, paintBold(0xFFFF4D6D.toInt(), 30f))
                canvas.drawText(summary.formattedTime, leftX, statTop + 88f, paintBold(0xFFFFFFFF.toInt(), 76f, -0.02f))
                canvas.drawText("${summary.totalPlays} plays · ${summary.uniqueSongs} songs", leftX, statTop + 144f, paintRegular(0xFFB5B8C6.toInt(), 28f))

                canvas.drawText("Top Vibe", rightX, statTop, paintBold(0xFF00F5D4.toInt(), 30f))
                val personaP = paintBold(0xFFFFFFFF.toInt(), 52f, -0.01f)
                canvas.drawText(ellipsize(summary.listenerPersona, personaP, colW), rightX, statTop + 84f, personaP)
                canvas.drawText(summary.peakTimeLabel, rightX, statTop + 144f, paintRegular(0xFFB5B8C6.toInt(), 28f))
            }
        }

        // Shared Top & Bottom Editorial Brand Stamp
        val stampPrimary = if (darkFooter) 0xFF0B0B0E.toInt() else 0xFFFFFFFF.toInt()
        val stampSub = if (darkFooter) 0x990B0B0E.toInt() else 0xAAFFFFFF.toInt()
        canvas.drawText("AUDRA RECAP", pad, 120f, paintBold(stampPrimary, 26f, 0.16f))
        canvas.drawText("AUDRA RECAP", pad, h - 92f, paintBold(stampPrimary, 30f, 0.14f))
        val site = "audra-player.vercel.app"
        val siteP = paintRegular(stampSub, 26f)
        canvas.drawText(site, w - pad - siteP.measureText(site), h - 92f, siteP)

        bmp
    }

    suspend fun shareStoryCard(
        context: Context,
        summary: RecapSummary,
        cardKind: RecapCardKind,
        theme: RecapCardTheme,
        userName: String?
    ): Boolean {
        val bmp = renderStoryCardBitmap(context, summary, cardKind, theme, userName)
        return withContext(Dispatchers.IO) {
            runCatching {
                val dir = File(context.cacheDir, "recap").apply { mkdirs() }
                val outFile = File(dir, "audra_recap_${cardKind.name.lowercase(Locale.US)}.png")
                FileOutputStream(outFile).use { fos ->
                    bmp.compress(Bitmap.CompressFormat.PNG, 100, fos)
                }
                val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", outFile)
                val shareText = buildString {
                    append("My Audra Recap")
                    when (cardKind) {
                        RecapCardKind.TOP_ARTIST -> summary.topArtists.firstOrNull()?.let { append(" · #1 Artist: ${it.name} (${it.playCount} plays)") }
                        RecapCardKind.TOP_SONG -> summary.topSongs.firstOrNull()?.let { append(" · #1 Song: ${it.track.title} by ${it.track.artist}") }
                        else -> append(" · ${summary.formattedTime} listened · ${summary.totalPlays} plays")
                    }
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

    suspend fun saveStoryCardToGallery(
        context: Context,
        summary: RecapSummary,
        cardKind: RecapCardKind,
        theme: RecapCardTheme,
        userName: String?
    ): Boolean {
        val bmp = renderStoryCardBitmap(context, summary, cardKind, theme, userName)
        return withContext(Dispatchers.IO) {
            runCatching {
                val filename = "Audra_Recap_${cardKind.name}_${System.currentTimeMillis()}.png"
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
