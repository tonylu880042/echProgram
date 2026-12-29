package com.echelon.console.presentation

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

internal enum class ConsoleAlertTone(val fill: Color, val border: Color, val text: Color) {
    DANGER(RedFill, RedBorder, Red),
    WARNING(AmberWell, AmberBorder, Amber),
}

/**
 * A question that dims the screen until it is answered. Place it last in the screen's Box. It is
 * drawn in place, not in a window of its own, so it keeps the console's display scale.
 */
@Composable
internal fun BoxScope.ConsoleDialog(
    visible: Boolean,
    tone: ConsoleAlertTone,
    icon: ConsoleIcon,
    eyebrow: String,
    title: String,
    message: String,
    dismissLabel: String,
    onDismiss: () -> Unit,
    confirmLabel: String,
    onConfirm: () -> Unit,
    onBack: () -> Unit = onDismiss,
    confirmStyle: ConsoleButtonStyle = ConsoleButtonStyle.PRIMARY,
    confirmSound: ConsoleSoundKind = ConsoleSoundKind.TAP,
) {
    BackHandler(enabled = visible, onBack = onBack)
    AnimatedVisibility(
        visible = visible,
        modifier = Modifier.matchParentSize(),
        enter = fadeIn(tween(200)),
        exit = fadeOut(tween(160)),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Scrim)
                // Keeps taps away from the screen underneath.
                .pointerInput(Unit) { detectTapGestures {} }
                .safeDrawingPadding()
                .padding(20.dp),
            contentAlignment = Alignment.Center,
        ) {
            Column(
                modifier = Modifier
                    .animateEnterExit(
                        enter = scaleIn(tween(240, easing = PopEasing), initialScale = 0.92f),
                        exit = scaleOut(tween(160), targetScale = 0.96f),
                    )
                    .widthIn(max = 660.dp)
                    .fillMaxWidth()
                    .liveSurface(CarbonLow, ControlRule, RoundedCornerShape(20.dp))
                    .padding(28.dp)
                    .semantics { paneTitle = title },
                verticalArrangement = Arrangement.spacedBy(20.dp),
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(18.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier.size(72.dp).liveSurface(tone.fill, tone.border, RoundedCornerShape(16.dp)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(icon.image, contentDescription = null, Modifier.size(36.dp), tint = tone.text)
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        ConsoleLabel(eyebrow, color = tone.text)
                        Text(title, color = PrimaryText, fontSize = 28.sp, lineHeight = 34.sp, fontWeight = FontWeight.Bold)
                    }
                }
                Text(message, color = SecondaryText, fontSize = 18.sp, lineHeight = 26.sp)
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    val button = Modifier.weight(1f).heightIn(min = 64.dp)
                    ConsoleButton(dismissLabel, onDismiss, button, size = ConsoleButtonSize.MEDIUM)
                    ConsoleButton(
                        label = confirmLabel,
                        onClick = onConfirm,
                        modifier = button,
                        style = confirmStyle,
                        sound = confirmSound,
                        size = ConsoleButtonSize.MEDIUM,
                    )
                }
            }
        }
    }
}

/** A short notice under the header that needs no answer and leaves the controls reachable. */
@Composable
internal fun BoxScope.ConsoleTopMessage(visible: Boolean, icon: ConsoleIcon, title: String, message: String) {
    val drop = with(LocalDensity.current) { 24.dp.roundToPx() }
    AnimatedVisibility(
        visible = visible,
        modifier = Modifier.align(Alignment.TopCenter).safeDrawingPadding().padding(top = 76.dp),
        enter = slideInVertically(tween(320, easing = PopEasing)) { -drop } + fadeIn(tween(320)),
        exit = slideOutVertically(tween(200)) { -drop } + fadeOut(tween(200)),
    ) {
        Row(
            modifier = Modifier
                .liveSurface(AmberWell, AmberBorder)
                .padding(horizontal = 18.dp, vertical = 12.dp)
                .semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite },
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(icon.image, contentDescription = null, Modifier.size(26.dp), tint = Amber)
            Column {
                Text(title, color = PrimaryText, fontSize = 17.sp, lineHeight = 22.sp, fontWeight = FontWeight.SemiBold)
                Text(message, color = NoticeText, fontSize = 15.sp, lineHeight = 20.sp)
            }
        }
    }
}

/** Fills the space under a header when there is nothing to list, with the one action that helps. */
@Composable
internal fun ConsoleEmptyState(
    icon: ConsoleIcon,
    tint: Color,
    title: String,
    actionLabel: String,
    onAction: () -> Unit,
    modifier: Modifier = Modifier,
    message: String? = null,
    actionIcon: ConsoleIcon? = null,
) {
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterVertically),
    ) {
        Icon(icon.image, contentDescription = null, Modifier.size(56.dp), tint = tint)
        Text(title, color = PrimaryText, fontSize = 28.sp, lineHeight = 34.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
        message?.let { Text(it, color = SecondaryText, fontSize = 18.sp, lineHeight = 24.sp, textAlign = TextAlign.Center) }
        ConsoleButton(
            label = actionLabel,
            onClick = onAction,
            modifier = Modifier.padding(top = 8.dp).widthIn(min = 220.dp),
            style = ConsoleButtonStyle.PRIMARY,
            size = ConsoleButtonSize.MEDIUM,
            icon = actionIcon,
        )
    }
}

private val Scrim = Color(0xD6060709)
