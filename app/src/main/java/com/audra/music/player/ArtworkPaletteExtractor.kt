package com.audra.music.player

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.compose.ui.graphics.Color
import androidx.core.graphics.ColorUtils
import androidx.palette.graphics.Palette
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.ByteArrayOutputStream
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit

data class ExtractedPalette(
    val primary: Color,
    val secondary: Color,
    val accent: Color
)

class ArtworkPaletteExtractor(private val context: Context) {

    companion object {
        private const val MAX_ARTWORK_BYTES = 2 * 1024 * 1024 // 2 MB hard cap
    }

    private val cache = ConcurrentHashMap<String, ExtractedPalette>()
    private val httpClient = OkHttpClient.Builder()
        .connectTimeout(8, TimeUnit.SECONDS)
        .readTimeout(8, TimeUnit.SECONDS)
        .build()

    suspend fun extract(imageUri: String?): ExtractedPalette? {
        if (imageUri.isNullOrBlank()) return null
        cache[imageUri]?.let { return it }

        return withContext(Dispatchers.IO) {
            runCatching {
                val bmp: Bitmap? = if (imageUri.startsWith("https://", ignoreCase = true)) {
                    val parsed = imageUri.toHttpUrlOrNull() ?: return@runCatching null
                    if (parsed.scheme != "https") return@runCatching null
                    val req = Request.Builder().url(parsed).build()
                    httpClient.newCall(req).execute().use { resp ->
                        if (!resp.isSuccessful) null
                        else {
                            val body = resp.body ?: return@use null
                            if (body.contentLength() > MAX_ARTWORK_BYTES) return@use null
                            val bytes = readBoundedBytes(body.byteStream(), MAX_ARTWORK_BYTES)
                                ?: return@use null
                            val opts = BitmapFactory.Options().apply { inSampleSize = 4 }
                            BitmapFactory.decodeByteArray(bytes, 0, bytes.size, opts)
                        }
                    }
                } else if (imageUri.startsWith("content://") || imageUri.startsWith("file://")) {
                    val uri = Uri.parse(imageUri)
                    val opts = BitmapFactory.Options().apply { inSampleSize = 4 }
                    context.contentResolver.openInputStream(uri)?.use { stream ->
                        BitmapFactory.decodeStream(stream, null, opts)
                    }
                } else {
                    null
                }

                if (bmp == null) return@withContext null

                val palette = Palette.from(bmp).clearFilters().generate()
                bmp.recycle()

                val vibrant = palette.vibrantSwatch?.rgb
                    ?: palette.lightVibrantSwatch?.rgb
                    ?: palette.dominantSwatch?.rgb
                    ?: return@withContext null
                val dark = palette.darkVibrantSwatch?.rgb
                    ?: palette.darkMutedSwatch?.rgb
                    ?: vibrant
                val light = palette.lightVibrantSwatch?.rgb
                    ?: palette.lightMutedSwatch?.rgb
                    ?: vibrant

                ExtractedPalette(
                    primary = ensureReadableOnDark(vibrant, minLightness = 0.54f),
                    secondary = Color(dark),
                    accent = ensureReadableOnDark(light, minLightness = 0.66f)
                ).also { cache[imageUri] = it }
            }.getOrNull()
        }
    }

    /** Prevents dark/monochrome album art from producing near-black accents on dark UI surfaces. */
    private fun ensureReadableOnDark(argb: Int, minLightness: Float): Color {
        val hsl = FloatArray(3)
        ColorUtils.colorToHSL(argb, hsl)
        if (hsl[2] < minLightness) {
            hsl[2] = minLightness
        }
        return Color(ColorUtils.HSLToColor(hsl))
    }

    private fun readBoundedBytes(input: java.io.InputStream, maxBytes: Int): ByteArray? {
        val out = ByteArrayOutputStream()
        val buf = ByteArray(16 * 1024)
        var total = 0
        while (true) {
            val n = input.read(buf)
            if (n == -1) break
            total += n
            if (total > maxBytes) return null
            out.write(buf, 0, n)
        }
        return out.toByteArray()
    }
}
