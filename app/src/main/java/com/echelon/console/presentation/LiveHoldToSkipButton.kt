package com.echelon.console.presentation

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.onLongClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch

/** Skipping must be deliberate while running: it fires only after a continuous hold. */
internal const val SKIP_HOLD_MILLIS = 1_000

@Composable
internal fun LiveHoldToSkipButton(
    enabled: Boolean,
    onSkip: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val progress = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()
    val click = clickSound()
    val currentOnSkip by rememberUpdatedState {
        click()
        onSkip()
    }
    Box(
        modifier = modifier
            .fillMaxHeight()
            .clip(CardShape)
            .liveSurface(
                fill = if (enabled) CarbonHigh else CarbonLow,
                edge = if (enabled) ControlRule else RuleColor,
            )
            .semantics {
                role = Role.Button
                contentDescription = "Skip segment, hold for one second"
                if (enabled) {
                    onLongClick(label = "Skip segment") {
                        currentOnSkip()
                        true
                    }
                } else {
                    disabled()
                }
            }
            .pointerInput(enabled) {
                if (!enabled) return@pointerInput
                detectTapGestures(
                    onPress = {
                        val hold = scope.launch {
                            progress.snapTo(0f)
                            progress.animateTo(1f, tween(SKIP_HOLD_MILLIS, easing = LinearEasing))
                            currentOnSkip()
                        }
                        tryAwaitRelease()
                        hold.cancel()
                        scope.launch { progress.snapTo(0f) }
                    },
                )
            },
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .align(Alignment.CenterStart)
                .fillMaxHeight()
                .fillMaxWidth(progress.value)
                .background(LiveDoneFill),
        )
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = "Skip Segment",
                color = if (enabled) PrimaryText else LiveDisabledText,
                fontSize = 20.sp,
                lineHeight = 26.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
            )
            Text(
                text = if (enabled) "HOLD 1S" else "NOT AVAILABLE",
                color = if (enabled) SecondaryText else LiveDisabledText,
                fontSize = 13.sp,
            )
        }
    }
}
