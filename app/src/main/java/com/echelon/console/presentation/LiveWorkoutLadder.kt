package com.echelon.console.presentation

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.height
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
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
        modifier = modifier
            .background(CarbonLow, LiveBlockShape)
            .padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Text(title, color = MutedText, fontSize = 13.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace)
        Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                format(target),
                color = PrimaryText,
                fontSize = 34.sp,
                fontWeight = FontWeight.Bold,
                fontFamily = FontFamily.Monospace,
            )
            Text(unit, color = MutedText, fontSize = 15.sp, modifier = Modifier.padding(bottom = 5.dp))
        }
        actual?.let {
            Text("ACTUAL $it", color = MutedText, fontSize = 12.sp, fontFamily = FontFamily.Monospace)
        }
        Column(
            modifier = Modifier.weight(1f).fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterVertically),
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
        Text(controlHint, color = if (interactive) MutedText else LiveDisabledText, fontSize = 12.sp, fontFamily = FontFamily.Monospace, maxLines = 1)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            StepButton(
                symbol = "−",
                description = if (interactive) "Decrease $lowercaseTitle" else "Decrease $lowercaseTitle, set on treadmill",
                sound = ConsoleSoundKind.STEP_DOWN,
                onClick = if (interactive) onDecrease else null,
                modifier = Modifier.weight(1f),
            )
            StepButton(
                symbol = "+",
                description = if (interactive) "Increase $lowercaseTitle" else "Increase $lowercaseTitle, set on treadmill",
                sound = ConsoleSoundKind.STEP_UP,
                onClick = if (interactive) onIncrease else null,
                modifier = Modifier.weight(1f),
            )
        }
    }
}

private data class LadderRowStyle(val tag: String, val fill: Color, val text: Color)

private fun ladderRowStyle(
    value: Int,
    target: Int,
    next: Int?,
    workout: LiveWorkoutReadModel,
    countdown: Boolean,
): LadderRowStyle = when {
    value == target && workout.isPaused -> LadderRowStyle("RESUME", LiveDoneFill, PrimaryText)
    value == target -> LadderRowStyle("NOW", Cyan, ConsoleCanvas)
    value == next && countdown -> LadderRowStyle(
        "NEXT · ${formatCountdown(workout.secondsUntilNextSegment ?: 0)}",
        LiveWorkoutAmber,
        ConsoleCanvas,
    )
    workout.isPaused -> LadderRowStyle("", CarbonHigh, LiveDisabledText)
    else -> LadderRowStyle("", CarbonHigh, PrimaryText)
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
            .background(style.fill, LiveBlockShape)
            .then(interactiveModifier)
            .padding(horizontal = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = style.tag,
            color = style.text,
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
            fontFamily = FontFamily.Monospace,
            maxLines = 1,
            modifier = Modifier.weight(1f),
        )
        Text(value, color = style.text, fontSize = 20.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace)
    }
}

@Composable
private fun StepButton(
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
            contentDescription = description
            disabled()
        }
    }
    Box(
        modifier = modifier
            .height(64.dp)
            .background(if (active) LiveSecondaryFill else CarbonHigh, LiveBlockShape)
            .then(interactionModifier),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            symbol,
            color = if (active) PrimaryText else LiveDisabledText,
            fontSize = 26.sp,
            fontWeight = FontWeight.Bold,
        )
    }
}

internal const val SPEED_STEP_TENTHS = 1
internal const val INCLINE_STEP_TENTHS = 10
