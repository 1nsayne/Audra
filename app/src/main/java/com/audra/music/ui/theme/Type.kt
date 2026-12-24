package com.audra.music.ui.theme

import androidx.annotation.FontRes
import androidx.compose.material3.Typography
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.audra.music.R
import com.audra.music.data.model.AppFontStyle

@OptIn(ExperimentalTextApi::class)
private fun variableFontFamily(@FontRes resId: Int): FontFamily = FontFamily(
    Font(resId = resId, weight = FontWeight.Normal, variationSettings = FontVariation.Settings(FontVariation.weight(400))),
    Font(resId = resId, weight = FontWeight.Medium, variationSettings = FontVariation.Settings(FontVariation.weight(500))),
    Font(resId = resId, weight = FontWeight.SemiBold, variationSettings = FontVariation.Settings(FontVariation.weight(600))),
    Font(resId = resId, weight = FontWeight.Bold, variationSettings = FontVariation.Settings(FontVariation.weight(700))),
    Font(resId = resId, weight = FontWeight.ExtraBold, variationSettings = FontVariation.Settings(FontVariation.weight(800)))
)

private val YouTubeMusicFontFamily: FontFamily by lazy { variableFontFamily(R.font.font_yt_music) }
private val AppleMusicFontFamily: FontFamily by lazy { variableFontFamily(R.font.font_apple_music) }
private val SpotifyFontFamily: FontFamily by lazy { variableFontFamily(R.font.font_spotify) }

fun audraFontFamilyFor(style: AppFontStyle): FontFamily = when (style) {
    AppFontStyle.SYSTEM -> FontFamily.SansSerif
    AppFontStyle.YOUTUBE_MUSIC -> YouTubeMusicFontFamily
    AppFontStyle.APPLE_MUSIC -> AppleMusicFontFamily
    AppFontStyle.SPOTIFY -> SpotifyFontFamily
    AppFontStyle.EDITORIAL_SERIF -> FontFamily.Serif
    AppFontStyle.STUDIO_MONO -> FontFamily.Monospace
}

fun audraTypographyFor(style: AppFontStyle): Typography {
    val family = audraFontFamilyFor(style)
    val displayTightness = when (style) {
        AppFontStyle.SPOTIFY -> (-0.75).sp
        AppFontStyle.APPLE_MUSIC -> (-0.55).sp
        AppFontStyle.YOUTUBE_MUSIC -> (-0.5).sp
        AppFontStyle.EDITORIAL_SERIF -> (-0.2).sp
        AppFontStyle.STUDIO_MONO -> (-0.4).sp
        AppFontStyle.SYSTEM -> (-0.6).sp
    }
    return Typography(
        displaySmall = TextStyle(
            fontFamily = family,
            fontWeight = FontWeight.Bold,
            fontSize = 30.sp,
            lineHeight = 36.sp,
            letterSpacing = displayTightness
        ),
        headlineMedium = TextStyle(
            fontFamily = family,
            fontWeight = FontWeight.Bold,
            fontSize = 24.sp,
            lineHeight = 30.sp,
            letterSpacing = (-0.4).sp
        ),
        headlineSmall = TextStyle(
            fontFamily = family,
            fontWeight = FontWeight.SemiBold,
            fontSize = 20.sp,
            lineHeight = 26.sp,
            letterSpacing = (-0.25).sp
        ),
        titleLarge = TextStyle(
            fontFamily = family,
            fontWeight = FontWeight.SemiBold,
            fontSize = 18.sp,
            lineHeight = 24.sp,
            letterSpacing = (-0.2).sp
        ),
        titleMedium = TextStyle(
            fontFamily = family,
            fontWeight = FontWeight.SemiBold,
            fontSize = 15.sp,
            lineHeight = 21.sp,
            letterSpacing = (-0.1).sp
        ),
        titleSmall = TextStyle(
            fontFamily = family,
            fontWeight = FontWeight.Medium,
            fontSize = 13.sp,
            lineHeight = 18.sp
        ),
        bodyLarge = TextStyle(
            fontFamily = family,
            fontWeight = FontWeight.Normal,
            fontSize = 15.sp,
            lineHeight = 22.sp
        ),
        bodyMedium = TextStyle(
            fontFamily = family,
            fontWeight = FontWeight.Normal,
            fontSize = 13.sp,
            lineHeight = 18.sp
        ),
        bodySmall = TextStyle(
            fontFamily = family,
            fontWeight = FontWeight.Normal,
            fontSize = 12.sp,
            lineHeight = 16.sp
        ),
        labelLarge = TextStyle(
            fontFamily = family,
            fontWeight = FontWeight.SemiBold,
            fontSize = 13.sp,
            lineHeight = 18.sp,
            letterSpacing = 0.2.sp
        ),
        labelMedium = TextStyle(
            fontFamily = family,
            fontWeight = FontWeight.SemiBold,
            fontSize = 11.sp,
            lineHeight = 14.sp,
            letterSpacing = 0.4.sp
        ),
        labelSmall = TextStyle(
            fontFamily = family,
            fontWeight = FontWeight.Bold,
            fontSize = 10.sp,
            lineHeight = 12.sp,
            letterSpacing = 0.5.sp
        )
    )
}

val AudraTypography = audraTypographyFor(AppFontStyle.SYSTEM)
