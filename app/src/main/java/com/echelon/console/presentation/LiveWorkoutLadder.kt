package com.echelon.console.presentation

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.echelon.console.domain.EquipmentTelemetry
import com.echelon.console.domain.InclineTenths
import com.echelon.console.domain.SpeedTenths
import java.util.Locale

@Composable
internal fun LiveInclineLadder(
    workout: LiveWorkoutReadModel,
    countdown: Boolean,
    telemetry: EquipmentTelemetry?,
    onAction: (LiveWorkoutAction) -> Unit,
    modifier: Modifier,
) {
    LiveTargetLadder(
        title = "INCLINE",
        unit = "%",
        target = workout.targetIncline.value,
        next = workout.nextPlanSegment()?.targetIncline?.value,
        values = workout.plan.map { it.targetIncline.value },
        actual = if (workout.deviceControlEnabled) telemetry?.incline?.let { "${it.value}.0" } else null,
        workout = workout,
        countdown = countdown,
        format = { formatIncline(InclineTenths(it)) },
        onSelectValue = { onAction(LiveWorkoutAction.SetTargetIncline(InclineTenths(it))) },
        onDecrease = { onAction(LiveWorkoutAction.AdjustIncline(-INCLINE_STEP_TENTHS)) },
        onIncrease = { onAction(LiveWorkoutAction.AdjustIncline(INCLINE_STEP_TENTHS)) },
        modifier = modifier,
    )
}

@Composable
internal fun LiveSpeedLadder(
    workout: LiveWorkoutReadModel,
    countdown: Boolean,
    telemetry: EquipmentTelemetry?,
    onAction: (LiveWorkoutAction) -> Unit,
    modifier: Modifier,
) {
    LiveTargetLadder(
        title = "SPEED",
        unit = "MPH",
        target = workout.targetSpeed.value,
        next = workout.nextPlanSegment()?.targetSpeed?.value,
        values = workout.plan.map { it.targetSpeed.value },
        actual = telemetry?.speed?.let { String.format(Locale.US, "%.1f", it.displayValue) },
        workout = workout,
        countdown = countdown,
        format = { formatSpeed(SpeedTenths(it)) },
        onSelectValue = { onAction(LiveWorkoutAction.SetTargetSpeed(SpeedTenths(it))) },
        onDecrease = { onAction(LiveWorkoutAction.AdjustSpeed(-SPEED_STEP_TENTHS)) },
        onIncrease = { onAction(LiveWorkoutAction.AdjustSpeed(SPEED_STEP_TENTHS)) },
        modifier = modifier,
    )
}

@Composable
private fun LiveTargetLadder(
    title: String,
    unit: String,
    target: Int,
    next: Int?,
    values: List<Int>,
    actual: String?,
    workout: LiveWorkoutReadModel,
    countdown: Boolean,
    format: (Int) -> String,
    onSelectValue: (Int) -> Unit,
    onDecrease: () -> Unit,
    onIncrease: () -> Unit,
    modifier: Modifier,
) {
    val interactive = workout.deviceControlEnabled && !workout.isPaused
    val lowercaseTitle = title.lowercase(Locale.US)
    Column(
        modifier = modifier.liveSurface().padding(10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            ConsoleLabel(title)
            LiveValue(format(target), unit)
            actual?.let { LiveDetailLine("ACTUAL $it") }
        }
        Column(
            modifier = Modifier.weight(1f).fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            ladderWindow(values, target, next).forEach { value ->
                val formatted = format(value)
                val rowSound = when {
                    value > target -> ConsoleSoundKind.STEP_UP
                    value < target -> ConsoleSoundKind.STEP_DOWN
                    else -> ConsoleSoundKind.TAP
                }
                LadderRow(
                    value = formatted,
                    style = ladderRowStyle(value, target, next, workout, countdown),
                    clickDescription = "Set $lowercaseTitle to $formatted $unit",
                    sound = rowSound,
                    onClick = if (interactive) ({ onSelectValue(value) }) else null,
                    modifier = Modifier.weight(1f, fill = false).height(64.dp),
                )
            }
        }
        val controlHint = when {
            !workout.deviceControlEnabled -> "SET ON TREADMILL"
            workout.isPaused -> "PAUSED"
            else -> "TAP LEVEL OR − / +"
        }
        ConsoleLabel(controlHint, color = if (interactive) MutedText else LiveDisabledText)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            LiveStepButton(
                symbol = "−",
                description = "Decrease $lowercaseTitle",
                sound = ConsoleSoundKind.STEP_DOWN,
                onClick = if (interactive) onDecrease else null,
                modifier = Modifier.weight(1f).height(64.dp),
            )
            LiveStepButton(
                symbol = "+",
                description = "Increase $lowercaseTitle",
                sound = ConsoleSoundKind.STEP_UP,
                onClick = if (interactive) onIncrease else null,
                modifier = Modifier.weight(1f).height(64.dp),
            )
        }
    }
}

private data class LadderRowStyle(val tag: String, val fill: Color, val edge: Color, val text: Color)

private fun ladderRowStyle(
    value: Int,
    target: Int,
    next: Int?,
    workout: LiveWorkoutReadModel,
    countdown: Boolean,
): LadderRowStyle = when {
    value == target ->
        LadderRowStyle(if (workout.isPaused) "RESUME" else "NOW", SelectedFill, ActionBorder, Sky)
    value == next && countdown -> LadderRowStyle(
        "NEXT · ${formatCountdown(workout.secondsUntilNextSegment ?: 0)}",
        AmberWell,
        AmberBorder,
        Amber,
    )
    workout.isPaused -> LadderRowStyle("", CarbonLow, RuleColor, LiveDisabledText)
    else -> LadderRowStyle("", CarbonHigh, ControlRule, PrimaryText)
}

@Composable
private fun LadderRow(
    value: String,
    style: LadderRowStyle,
    clickDescription: String,
    sound: ConsoleSoundKind,
    onClick: (() -> Unit)?,
    modifier: Modifier,
) {
    val interactiveModifier = if (onClick != null) {
        Modifier
            .consoleClickable(role = Role.Button, sound = sound, onClick = onClick)
            .semantics { contentDescription = clickDescription }
    } else {
        Modifier
    }
    Row(
        modifier = modifier
            .fillMaxWidth()
            .liveSurface(style.fill, style.edge, ControlShape)
            .then(interactiveModifier)
            .padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ConsoleLabel(style.tag, Modifier.weight(1f), style.text)
        Text(value, color = style.text, fontSize = 20.sp, fontWeight = FontWeight.SemiBold)
    }
}

internal const val SPEED_STEP_TENTHS = 1
internal const val INCLINE_STEP_TENTHS = 10
