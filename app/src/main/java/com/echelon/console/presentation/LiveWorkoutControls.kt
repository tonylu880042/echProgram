package com.echelon.console.presentation

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.echelon.console.domain.InclineTenths
import com.echelon.console.domain.SpeedTenths
import java.util.Locale

/** Every live card: a flat fill with the thin edge the client design uses. */
internal fun Modifier.liveSurface(
    fill: Color = CarbonLow,
    edge: Color = RuleColor,
    shape: Shape = CardShape,
): Modifier = background(fill, shape).border(1.dp, edge, shape)

/** Target value first, unit second. */
@Composable
internal fun LiveValue(value: String, unit: String) {
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
            text = value,
            color = PrimaryText,
            fontSize = 52.sp,
            lineHeight = 64.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            modifier = Modifier.alignByBaseline(),
        )
        Text(unit, color = MutedText, fontSize = 15.sp, modifier = Modifier.alignByBaseline())
    }
}

@Composable
internal fun RowScope.LiveStatTile(label: String, value: String, unit: String = "") {
    Column(
        modifier = Modifier
            .weight(1f)
            .fillMaxHeight()
            .liveSurface()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        ConsoleLabel(label)
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                text = value,
                color = PrimaryText,
                fontSize = 28.sp,
                lineHeight = 32.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.alignByBaseline(),
            )
            if (unit.isNotEmpty()) {
                Text(unit, color = MutedText, fontSize = 14.sp, modifier = Modifier.alignByBaseline())
            }
        }
    }
}

/** A null [onClick] keeps the control visible but disabled. */
@Composable
internal fun LiveStepButton(
    symbol: String,
    description: String,
    sound: ConsoleSoundKind,
    onClick: (() -> Unit)?,
    modifier: Modifier,
) {
    val active = onClick != null
    val interactionModifier = if (onClick != null) {
        Modifier
            .consoleClickable(role = Role.Button, sound = sound, onClick = onClick)
            .semantics { contentDescription = description }
    } else {
        Modifier.semantics {
            role = Role.Button
            contentDescription = "$description, not available"
            disabled()
        }
    }
    Box(
        modifier = modifier
            .then(interactionModifier)
            .liveSurface(
                fill = if (active) CarbonHigh else DisabledFill,
                edge = if (active) ControlRule else DisabledRule,
                shape = ControlShape,
            ),
        contentAlignment = Alignment.Center,
    ) {
        Text(symbol, color = if (active) PrimaryText else DisabledText, fontSize = 34.sp, lineHeight = 38.sp)
    }
}

/** Title and rows of a typed program's details, also shown on its report. */
@Composable
internal fun LiveDetailsCard(title: String, content: @Composable () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .liveSurface()
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        ConsoleLabel(title, color = Sky)
        content()
    }
}

@Composable
internal fun LiveDetailLine(text: String, color: Color = MutedText, weight: FontWeight = FontWeight.Normal) {
    Text(text = text, color = color, fontSize = 13.sp, lineHeight = 18.sp, fontWeight = weight)
}

@Composable
internal fun LiveDetailPair(
    first: Pair<String, String>,
    second: Pair<String, String>,
    firstValueColor: Color = PrimaryText,
    secondValueColor: Color = PrimaryText,
) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(28.dp)) {
        LiveDetailRow(first, firstValueColor)
        LiveDetailRow(second, secondValueColor)
    }
}

@Composable
private fun RowScope.LiveDetailRow(detail: Pair<String, String>, valueColor: Color) {
    Row(modifier = Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        LiveDetailLine(detail.first)
        Text(
            text = detail.second,
            color = valueColor,
            fontSize = 13.sp,
            lineHeight = 18.sp,
            fontWeight = FontWeight.Medium,
            textAlign = TextAlign.End,
            modifier = Modifier.weight(1f),
        )
    }
}

@Composable
internal fun LiveVoiceToggle(voiceOn: Boolean, onAction: (LiveWorkoutAction) -> Unit) {
    val description = if (voiceOn) "Voice coaching on" else "Voice coaching off"
    val color = if (voiceOn) Sky else SecondaryText
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .heightIn(min = 48.dp)
            .consoleClickable(role = Role.Button) { onAction(LiveWorkoutAction.ToggleVoice) }
            .semantics { contentDescription = description },
    ) {
        Row(
            modifier = Modifier
                .liveSurface(
                    fill = if (voiceOn) SelectedFill else CarbonHigh,
                    edge = if (voiceOn) ActionBorder else ControlRule,
                    shape = ControlShape,
                )
                .padding(horizontal = 12.dp, vertical = 9.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            val icon = if (voiceOn) ConsoleIcon.VOICE_ON else ConsoleIcon.VOICE_OFF
            Icon(icon.image, contentDescription = null, Modifier.size(16.dp), tint = color)
            ConsoleLabel(if (voiceOn) "VOICE ON" else "VOICE OFF", color = color)
        }
    }
}

/** Pause and end stay in the same place on every live screen; [skip] adds the hold-to-skip block. */
@Composable
internal fun LiveActionBar(
    isPaused: Boolean,
    endLabel: String,
    onAction: (LiveWorkoutAction) -> Unit,
    skip: (@Composable RowScope.() -> Unit)? = null,
) {
    BoxWithConstraints(Modifier.fillMaxWidth().height(LIVE_ACTION_HEIGHT).testTag(LIVE_ACTION_BAR_TAG)) {
        val size = if (maxWidth >= LIVE_WIDE_MIN) ConsoleButtonSize.LIVE else ConsoleButtonSize.REGULAR
        Row(modifier = Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(13.dp)) {
            skip?.invoke(this)
            ConsoleButton(
                label = if (isPaused) "Resume" else "Pause",
                description = if (isPaused) "Resume workout" else "Pause workout",
                onClick = { onAction(LiveWorkoutAction.PauseResume) },
                modifier = Modifier.weight(0.39f).fillMaxHeight(),
                style = if (isPaused) ConsoleButtonStyle.PRIMARY else ConsoleButtonStyle.SECONDARY,
                size = size,
                icon = if (isPaused) ConsoleIcon.PLAY else ConsoleIcon.PAUSE,
            )
            ConsoleButton(
                label = endLabel,
                description = "End workout",
                onClick = { onAction(LiveWorkoutAction.End) },
                modifier = Modifier.weight(0.39f).fillMaxHeight(),
                style = ConsoleButtonStyle.DANGER,
                sound = ConsoleSoundKind.END,
                size = size,
                icon = ConsoleIcon.STOP,
            )
        }
    }
}

internal const val LIVE_ACTION_BAR_TAG = "LiveActionBar"
private val LIVE_ACTION_HEIGHT = ConsoleButtonSize.LIVE.minHeight
internal val LIVE_STAT_HEIGHT = 94.dp
internal val LIVE_STAT_GAP = 11.dp

/** Narrower windows stack the live columns instead of showing three. */
internal val LIVE_WIDE_MIN = 960.dp
internal val LIVE_SIDE_WIDTH = 230.dp

internal fun formatSpeed(speed: SpeedTenths): String =
    String.format(Locale.US, "%.1f", speed.value / 10.0)

internal fun formatIncline(incline: InclineTenths): String =
    String.format(Locale.US, "%.1f", incline.value / 10.0)
