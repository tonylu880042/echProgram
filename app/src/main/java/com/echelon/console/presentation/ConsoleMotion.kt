package com.echelon.console.presentation

import android.provider.Settings
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.sin

/*
 * Timings from the client's motion pages (Zeplin "Actions and motion"). Compose already finishes
 * one-shot animations at once when Android's "Remove animations" is on; only loops check for it.
 */

internal val PopEasing = CubicBezierEasing(0.2f, 0.8f, 0.2f, 1f)

private const val BAR_MILLIS = 500
private const val BAR_STAGGER_MILLIS = 30
private const val BAR_MAX_DELAY_MILLIS = 600
internal const val BAR_CHART_MILLIS = BAR_MILLIS + BAR_MAX_DELAY_MILLIS

/** Height share, 0 to 1, of the bar at [index] once its chart has been open for [elapsedMillis]. */
internal fun barGrowth(elapsedMillis: Float, index: Int): Float {
    val delay = (index * BAR_STAGGER_MILLIS).coerceAtMost(BAR_MAX_DELAY_MILLIS)
    return PopEasing.transform(((elapsedMillis - delay) / BAR_MILLIS).coerceIn(0f, 1f))
}

/** Milliseconds since the chart opened; every bar of a chart reads the same clock. */
@Composable
internal fun rememberBarClock(): State<Float> {
    val clock = remember { Animatable(0f) }
    LaunchedEffect(clock) {
        clock.animateTo(BAR_CHART_MILLIS.toFloat(), tween(BAR_CHART_MILLIS, easing = LinearEasing))
    }
    return clock.asState()
}

internal fun Modifier.growBar(clock: State<Float>, index: Int): Modifier = graphicsLayer {
    scaleY = barGrowth(clock.value, index)
    transformOrigin = TransformOrigin(0.5f, 1f)
}

/** Fills from empty when a bar appears, then follows [value] in one-second steps. */
@Composable
internal fun animatedProgress(value: Float): State<Float> {
    val intro = remember { Animatable(0f) }
    LaunchedEffect(intro) { intro.animateTo(1f, tween(700, easing = PopEasing)) }
    val live = animateFloatAsState(value.coerceIn(0f, 1f), tween(1_000, easing = LinearEasing), label = "progress")
    return remember { derivedStateOf { live.value * intro.value } }
}

/** Shrinks to 97% while held. */
@Composable
internal fun Modifier.pressScale(source: InteractionSource): Modifier {
    val pressed by source.collectIsPressedAsState()
    val scale = animateFloatAsState(if (pressed) 0.97f else 1f, tween(120, easing = LinearOutSlowInEasing), label = "press")
    return graphicsLayer {
        scaleX = scale.value
        scaleY = scale.value
    }
}

/** Something live is running: fades to 35% and back every 1.6 s. */
@Composable
internal fun Modifier.livePulse(active: Boolean): Modifier {
    if (!active || removesAnimations()) return this
    val alpha = rememberInfiniteTransition(label = "live")
        .animateFloat(1f, 0.35f, infiniteRepeatable(tween(800), RepeatMode.Reverse), label = "pulse")
    return graphicsLayer { this.alpha = alpha.value }
}

/** Shakes once when an entry becomes [invalid]. */
@Composable
internal fun Modifier.shakeWhen(invalid: Boolean): Modifier {
    val shake = remember { Animatable(1f) }
    LaunchedEffect(invalid) {
        if (invalid) {
            shake.snapTo(0f)
            shake.animateTo(1f, tween(400, easing = LinearEasing))
        }
    }
    return graphicsLayer {
        translationX = sin(shake.value * 6 * PI).toFloat() * (1f - shake.value) * 8.dp.toPx()
    }
}

@Composable
private fun removesAnimations(): Boolean {
    val resolver = LocalContext.current.contentResolver
    return remember { Settings.Global.getFloat(resolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f }
}
