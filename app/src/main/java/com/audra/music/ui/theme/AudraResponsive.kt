package com.audra.music.ui.theme

import android.content.res.Configuration
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.audra.music.data.model.UiDensity

enum class AudraWindowWidthClass {
    COMPACT_SMALL, // < 360dp (small phones / high display scaling)
    STANDARD,      // 360dp..599dp (standard modern Android phones)
    MEDIUM,        // 600dp..839dp (foldables, small tablets, landscape phones)
    EXPANDED       // >= 840dp (large tablets, desktop/DeX)
}

@Immutable
data class AudraLayoutMetrics(
    val screenWidthDp: Dp = 412.dp,
    val screenHeightDp: Dp = 915.dp,
    val widthClass: AudraWindowWidthClass = AudraWindowWidthClass.STANDARD,
    val isLandscape: Boolean = false,
    val isCompactWidth: Boolean = false,
    val isShortHeight: Boolean = false,
    val isTabletOrFoldable: Boolean = false,
    val useTwoPanePlayer: Boolean = false,
    val horizontalPadding: Dp = 18.dp,
    val contentMaxWidth: Dp = Dp.Unspecified,
    val bottomDockMaxWidth: Dp = Dp.Unspecified,
    val gridColumns: Int = 2,
    val wideColumnCardWidth: Dp = 314.dp,
    val shelfCardSize: Dp = 152.dp,
    val collectionHeroArtSize: Dp = 232.dp,
    val queueSheetHeight: Dp = 440.dp,
    val uiDensity: UiDensity = UiDensity.COMFORTABLE,
    val densityScale: Float = 1.0f
)

val LocalAudraLayout = compositionLocalOf { AudraLayoutMetrics() }

@Composable
fun rememberAudraLayoutMetrics(uiDensity: UiDensity = UiDensity.COMFORTABLE): AudraLayoutMetrics {
    val config = LocalConfiguration.current
    val widthDp = config.screenWidthDp.coerceAtLeast(280)
    val heightDp = config.screenHeightDp.coerceAtLeast(360)
    val isLandscape = config.orientation == Configuration.ORIENTATION_LANDSCAPE || widthDp > heightDp

    return remember(widthDp, heightDp, isLandscape, uiDensity) {
        val widthClass = when {
            widthDp < 360 -> AudraWindowWidthClass.COMPACT_SMALL
            widthDp < 600 -> AudraWindowWidthClass.STANDARD
            widthDp < 840 -> AudraWindowWidthClass.MEDIUM
            else -> AudraWindowWidthClass.EXPANDED
        }

        val isCompactWidth = widthClass == AudraWindowWidthClass.COMPACT_SMALL
        val isShortHeight = heightDp < 680
        val isTabletOrFoldable = widthClass == AudraWindowWidthClass.MEDIUM || widthClass == AudraWindowWidthClass.EXPANDED
        val useTwoPanePlayer = isLandscape && widthDp >= 540

        val horizontalPadding = when (widthClass) {
            AudraWindowWidthClass.COMPACT_SMALL -> 14.dp
            AudraWindowWidthClass.STANDARD -> 18.dp
            AudraWindowWidthClass.MEDIUM -> 24.dp
            AudraWindowWidthClass.EXPANDED -> 32.dp
        }

        val contentMaxWidth = when (widthClass) {
            AudraWindowWidthClass.EXPANDED -> 960.dp
            AudraWindowWidthClass.MEDIUM -> 780.dp
            else -> Dp.Unspecified
        }

        val bottomDockMaxWidth = when {
            isTabletOrFoldable -> 560.dp
            isLandscape -> 520.dp
            else -> Dp.Unspecified
        }

        val gridColumns = when (widthClass) {
            AudraWindowWidthClass.COMPACT_SMALL -> 2
            AudraWindowWidthClass.STANDARD -> 2
            AudraWindowWidthClass.MEDIUM -> 3
            AudraWindowWidthClass.EXPANDED -> 4
        }

        val effectiveContentWidth = if (contentMaxWidth != Dp.Unspecified) {
            minOf(widthDp.dp, contentMaxWidth)
        } else {
            widthDp.dp
        }

        // Always leave a clean peek of the next column on narrow phones without clipping off-screen
        val wideColumnCardWidth = (effectiveContentWidth - horizontalPadding * 2 - 32.dp)
            .coerceIn(244.dp, 356.dp)

        val densityScale = uiDensity.scale
        val shelfCardSize = when (widthClass) {
            AudraWindowWidthClass.COMPACT_SMALL -> (136f * (0.94f + (densityScale - 1f) * 0.45f)).dp
            AudraWindowWidthClass.STANDARD -> (152f * (1f + (densityScale - 1f) * 0.45f)).dp
            AudraWindowWidthClass.MEDIUM -> (168f * (1f + (densityScale - 1f) * 0.45f)).dp
            AudraWindowWidthClass.EXPANDED -> (182f * (1f + (densityScale - 1f) * 0.45f)).dp
        }

        val collectionHeroArtSize = (minOf(widthDp, heightDp).dp * 0.54f)
            .coerceIn(156.dp, 256.dp)

        val queueSheetHeight = (heightDp.dp * if (isLandscape) 0.68f else 0.56f)
            .coerceIn(220.dp, 540.dp)

        AudraLayoutMetrics(
            screenWidthDp = widthDp.dp,
            screenHeightDp = heightDp.dp,
            widthClass = widthClass,
            isLandscape = isLandscape,
            isCompactWidth = isCompactWidth,
            isShortHeight = isShortHeight,
            isTabletOrFoldable = isTabletOrFoldable,
            useTwoPanePlayer = useTwoPanePlayer,
            horizontalPadding = horizontalPadding,
            contentMaxWidth = contentMaxWidth,
            bottomDockMaxWidth = bottomDockMaxWidth,
            gridColumns = gridColumns,
            wideColumnCardWidth = wideColumnCardWidth,
            shelfCardSize = shelfCardSize,
            collectionHeroArtSize = collectionHeroArtSize,
            queueSheetHeight = queueSheetHeight,
            uiDensity = uiDensity,
            densityScale = densityScale
        )
    }
}
