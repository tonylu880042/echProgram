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
internal fun LiveInclineLadder(workout: LiveWorkoutReadModel, countdown: Boolean, modifier: Modifier) {
    // Actual incline is a machine level; no percent until the conversion is approved.
    LiveTargetLadder(
        title = "INCLINE",
        unit = "%",
        target = workout.targetIncline.value,
        next = workout.nextPlanSegment()?.targetIncline?.value,
        values = workout.plan.map { it.targetIncline.value },
        actual = null,
        workout = workout,
        countdown = countdown,
        format = { formatIncline(InclineTenths(it)) },
        modifier = modifier,
    )
}

@Composable
internal fun LiveSpeedLadder(
    workout: LiveWorkoutReadModel,
    countdown: Boolean,
    telemetry: EquipmentTelemetry?,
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
        modifier = modifier,
    )
}

/** Display-only target ladder: device control waits for Gate 3B, so nothing here is clickable. */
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
    modifier: Modifier,
) {
    Column(
        modifier = modifier
            .background(CarbonLow, LiveBlockShape)
            .padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Text(title, color = MutedText, fontSize = 11.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace)
        Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                format(target),
                color = PrimaryText,
                fontSize = 34.sp,
                fontWeight = FontWeight.Bold,
                fontFamily = FontFamily.Monospace,
            )
            Text(unit, color = MutedText, fontSize = 13.sp, modifier = Modifier.padding(bottom = 5.dp))
        }
        actual?.let {
            Text("ACTUAL $it", color = MutedText, fontSize = 10.sp, fontFamily = FontFamily.Monospace)
        }
        Column(
            modifier = Modifier.weight(1f).fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterVertically),
        ) {
            ladderWindow(values, target, next).forEach { value ->
                LadderRow(
                    value = format(value),
                    style = ladderRowStyle(value, target, next, workout, countdown),
                    modifier = Modifier.weight(1f, fill = false).height(64.dp),
                )
            }
        }
        Text("SET ON TREADMILL", color = LiveDisabledText, fontSize = 10.sp, fontFamily = FontFamily.Monospace)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            StepButton("−", "Decrease ${title.lowercase(Locale.US)}, set on treadmill", Modifier.weight(1f))
            StepButton("+", "Increase ${title.lowercase(Locale.US)}, set on treadmill", Modifier.weight(1f))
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
private fun LadderRow(value: String, style: LadderRowStyle, modifier: Modifier) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .background(style.fill, LiveBlockShape)
            .padding(horizontal = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = style.tag,
            color = style.text,
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold,
            fontFamily = FontFamily.Monospace,
            maxLines = 1,
            modifier = Modifier.weight(1f),
        )
        Text(value, color = style.text, fontSize = 20.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace)
    }
}

@Composable
private fun StepButton(symbol: String, description: String, modifier: Modifier) {
    Box(
        modifier = modifier
            .height(64.dp)
            .background(CarbonHigh, LiveBlockShape)
            .semantics {
                role = Role.Button
                contentDescription = description
                disabled()
            },
        contentAlignment = Alignment.Center,
    ) {
        Text(symbol, color = LiveDisabledText, fontSize = 24.sp, fontWeight = FontWeight.Bold)
    }
}
