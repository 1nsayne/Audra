package com.audra.music.player

import android.content.Context
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.compose.ui.graphics.Color
import androidx.palette.graphics.Palette
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.concurrent.ConcurrentHashMap

data class ExtractedPalette(
    val primary: Color,
    val secondary: Color,
    val accent: Color
)

class ArtworkPaletteExtractor(private val context: Context) {

    private val cache = ConcurrentHashMap<String, ExtractedPalette>()

    suspend fun extract(imageUri: String?): ExtractedPalette? {
        if (imageUri.isNullOrBlank()) return null
        cache[imageUri]?.let { return it }

        return withContext(Dispatchers.IO) {
            runCatching {
                val uri = Uri.parse(imageUri)
                val opts = BitmapFactory.Options().apply { inSampleSize = 4 }
                val bmp = context.contentResolver.openInputStream(uri)?.use { stream ->
                    BitmapFactory.decodeStream(stream, null, opts)
                } ?: return@withContext null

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
                    primary = Color(vibrant),
                    secondary = Color(dark),
                    accent = Color(light)
                ).also { cache[imageUri] = it }
            }.getOrNull()
        }
    }
}
