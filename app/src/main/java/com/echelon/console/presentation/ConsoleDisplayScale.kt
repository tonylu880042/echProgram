package com.echelon.console.presentation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density

private const val DESIGN_CONSOLE_WIDTH_DP = 1280f
private const val DESIGN_CONSOLE_HEIGHT_DP = 800f
private const val CONSOLE_FONT_SCALE_MULTIPLIER = 1.12f

/**
 * Scales oversized mdpi console displays (e.g. 1920x1200 @ 160dpi) so the 1280x800dp
 * layout fills the physical screen edge-to-edge with legible typography.
 */
internal fun consoleDisplayDensity(
    widthPx: Int,
    heightPx: Int,
    rawDensity: Float,
    rawFontScale: Float,
): Density {
    if (widthPx <= 0 || heightPx <= 0 || rawDensity <= 0f) {
        return Density(density = rawDensity.coerceAtLeast(1f), fontScale = rawFontScale.coerceAtLeast(1f))
    }
    val widthDp = widthPx / rawDensity
    val heightDp = heightPx / rawDensity
    val viewportScale = if (widthDp > DESIGN_CONSOLE_WIDTH_DP && heightDp > DESIGN_CONSOLE_HEIGHT_DP) {
        minOf(widthDp / DESIGN_CONSOLE_WIDTH_DP, heightDp / DESIGN_CONSOLE_HEIGHT_DP)
    } else {
        1f
    }
    val fontBoost = if (viewportScale > 1f) CONSOLE_FONT_SCALE_MULTIPLIER else 1f
    return Density(
        density = rawDensity * viewportScale,
        fontScale = rawFontScale * fontBoost,
    )
}

@Composable
fun ProvideConsoleDisplayScale(content: @Composable () -> Unit) {
    val metrics = LocalContext.current.resources.displayMetrics
    val current = LocalDensity.current
    val scaled = consoleDisplayDensity(
        widthPx = metrics.widthPixels,
        heightPx = metrics.heightPixels,
        rawDensity = current.density,
        rawFontScale = current.fontScale,
    )
    CompositionLocalProvider(LocalDensity provides scaled, content = content)
}
