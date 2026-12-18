package com.echelon.console.presentation

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.echelon.console.domain.EquipmentConnection
import com.echelon.console.domain.EquipmentDistanceUnit
import com.echelon.console.domain.EquipmentReadState
import com.echelon.console.domain.EquipmentSpeedUnit
import com.echelon.console.domain.EquipmentTelemetry
import com.echelon.console.domain.SEGMENT_CHANGE_WARNING_SECONDS
import java.util.Locale

/**
 * Live workout v2 (`docs/LIVE_WORKOUT_V2.md`): full-screen, solid blocks, intensity plan first.
 * Read-only until device control (Gate 3B) is approved.
 */
@Composable
internal fun LiveWorkoutIntensityContent(
    workout: LiveWorkoutReadModel,
    equipmentState: EquipmentReadState,
    onAction: (LiveWorkoutAction) -> Unit,
    modifier: Modifier = Modifier,
) {
    val countdown = workout.isChangeCountdown()
    // Material's body style carries a 24sp line height; the dense console labels need their own.
    val textStyle = LocalTextStyle.current.copy(lineHeight = TextUnit.Unspecified)
    Surface(modifier = modifier.fillMaxSize(), color = ConsoleCanvas, contentColor = PrimaryText) {
        CompositionLocalProvider(LocalTextStyle provides textStyle) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .safeDrawingPadding()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                LiveHeader(workout, equipmentState, countdown, onAction)
                BoxWithConstraints(modifier = Modifier.weight(1f).fillMaxWidth()) {
                    val wide = maxWidth >= 1024.dp
                    Row(
                        modifier = Modifier.fillMaxSize(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        if (wide) {
                            LiveInclineLadder(
                                workout,
                                countdown,
                                equipmentState.telemetry,
                                onAction,
                                Modifier.width(200.dp).fillMaxHeight(),
                            )
                        }
                        Column(
                            modifier = Modifier.weight(1f).fillMaxHeight(),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            if (!wide) LiveCompactTargets(workout, onAction)
                            LiveIntensityPlan(workout, countdown, Modifier.weight(1f).fillMaxWidth())
                            LiveSegmentCard(workout, countdown, Modifier.fillMaxWidth().height(164.dp))
                            LiveStatsRow(workout, equipmentState.telemetry, Modifier.fillMaxWidth().height(76.dp))
                        }
                        if (wide) {
                            LiveSpeedLadder(
                                workout,
                                countdown,
                                equipmentState.telemetry,
                                onAction,
                                Modifier.width(200.dp).fillMaxHeight(),
                            )
                        }
                    }
                }
                LiveActionBar(workout, onAction)
            }
        }
    }
}

@Composable
private fun LiveHeader(
    workout: LiveWorkoutReadModel,
    equipmentState: EquipmentReadState,
    countdown: Boolean,
    onAction: (LiveWorkoutAction) -> Unit,
) {
    val fitOsLiveControl = workout.deviceControlEnabled &&
        equipmentState.connection is EquipmentConnection.Ready
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(48.dp)
            .background(CarbonLow, LiveBlockShape)
            .padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = if (fitOsLiveControl) {
                "Tap speed or incline controls to adjust live."
            } else {
                workout.previewMode.disclosureMessage()
            },
            color = LiveDisabledText,
            fontSize = 11.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        Row(
            modifier = Modifier.padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .background(
                        if (workout.isPaused) MutedText else Cyan,
                        if (workout.isPaused) RoundedCornerShape(1.dp) else CircleShape,
                    ),
            )
            HeaderText(workout.programTitle, PrimaryText, FontWeight.Bold)
            HeaderText("·", LiveDisabledText)
            HeaderText("SEGMENT ${workout.currentSegment.index + 1} OF ${workout.plan.size}", MutedText)
            HeaderText("·", LiveDisabledText)
            if (workout.isPaused) {
                HeaderText("PAUSED", MutedText, FontWeight.Bold)
            } else {
                HeaderText(workout.currentSegment.displayLabel.uppercase(Locale.US), Cyan, FontWeight.Bold)
                if (countdown) {
                    HeaderText(
                        "→ ${workout.nextSegment?.displayLabel?.uppercase(Locale.US).orEmpty()}",
                        LiveWorkoutAmber,
                        FontWeight.Bold,
                    )
                }
            }
        }
        Row(
            modifier = Modifier.weight(1f),
            horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.End),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = equipmentConnectionTitle(equipmentState.connection),
                color = LiveDisabledText,
                fontSize = 11.sp,
                fontFamily = FontFamily.Monospace,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false),
            )
            Text(
                text = if (fitOsLiveControl) "FITOS CONTROL" else "PREVIEW ONLY",
                color = if (fitOsLiveControl) Cyan else LiveWorkoutAmber,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                fontFamily = FontFamily.Monospace,
                modifier = Modifier
                    .background(
                        if (fitOsLiveControl) LiveSecondaryFill else LiveAmberWell,
                        RoundedCornerShape(4.dp),
                    )
                    .padding(horizontal = 10.dp, vertical = 5.dp),
            )
            workout.isVoiceOn?.let { voiceOn -> LiveVoiceToggle(voiceOn, onAction) }
        }
    }
}

@Composable
internal fun LiveVoiceToggle(voiceOn: Boolean, onAction: (LiveWorkoutAction) -> Unit) {
    val description = if (voiceOn) "Voice coaching on" else "Voice coaching off"
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .heightIn(min = 48.dp)
            .consoleClickable(role = Role.Button) { onAction(LiveWorkoutAction.ToggleVoice) }
            .semantics { contentDescription = description }
            .padding(horizontal = 8.dp),
    ) {
        Text(
            text = if (voiceOn) "VOICE ON" else "VOICE OFF",
            color = if (voiceOn) Cyan else LiveDisabledText,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            fontFamily = FontFamily.Monospace,
        )
    }
}

@Composable
private fun HeaderText(text: String, color: Color, weight: FontWeight = FontWeight.Medium) {
    Text(
        text = text,
        color = color,
        fontSize = 14.sp,
        fontWeight = weight,
        fontFamily = FontFamily.Monospace,
        maxLines = 1,
    )
}

@Composable
private fun LiveSegmentCard(workout: LiveWorkoutReadModel, countdown: Boolean, modifier: Modifier) {
    val segment = workout.plan.getOrNull(workout.currentSegment.index)
    val next = workout.nextPlanSegment()
    val segmentLeft = workout.secondsUntilNextSegment ?: workout.remainingSeconds
    val segmentElapsed = segment?.let { workout.elapsedSeconds - it.startSecond } ?: 0
    val segmentName = workout.currentSegment.displayLabel.uppercase(Locale.US)
    Row(
        modifier = modifier
            .background(if (countdown) LiveAmberWell else CarbonHigh, LiveBlockShape)
            .padding(horizontal = 20.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            when {
                countdown -> {
                    val nextName = workout.nextSegment?.displayLabel?.uppercase(Locale.US).orEmpty()
                    CardLabel(
                        "GET READY · $nextName IN",
                        LiveWorkoutAmber,
                        Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                    )
                    BigClock(formatCountdown(segmentLeft), LiveWorkoutAmber)
                    LiveProgressTrack(
                        fraction = segmentLeft / SEGMENT_CHANGE_WARNING_SECONDS.toFloat(),
                        fill = LiveWorkoutAmber,
                        track = LiveAmberTrack,
                    )
                }
                workout.isPaused -> {
                    CardLabel("PAUSED · BELT STOPPED", MutedText)
                    BigClock(formatWorkoutClock(segmentLeft), PrimaryText)
                    Text(
                        text = "TIME LEFT IN $segmentName",
                        color = MutedText,
                        fontSize = 11.sp,
                        fontFamily = FontFamily.Monospace,
                    )
                }
                else -> {
                    CardLabel("TIME LEFT IN $segmentName", MutedText)
                    BigClock(formatWorkoutClock(segmentLeft), PrimaryText)
                    val duration = segment?.durationSeconds ?: 1
                    LiveProgressTrack(
                        fraction = segmentElapsed / duration.toFloat(),
                        fill = LiveDoneFill,
                        track = LiveSecondaryFill,
                    )
                    Text(
                        text = "${formatWorkoutClock(segmentElapsed)} ELAPSED · " +
                            "${formatWorkoutClock(segmentLeft)} LEFT",
                        color = MutedText,
                        fontSize = 11.sp,
                        fontFamily = FontFamily.Monospace,
                    )
                }
            }
        }
        Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(6.dp)) {
            when {
                countdown && segment != null && next != null -> {
                    ChangeLine(
                        "SPEED ${formatSpeed(segment.targetSpeed)} → ${formatSpeed(next.targetSpeed)} MPH",
                        next.targetSpeed.value - segment.targetSpeed.value,
                    )
                    ChangeLine(
                        "INCLINE ${formatIncline(segment.targetIncline)} → ${formatIncline(next.targetIncline)} %",
                        next.targetIncline.value - segment.targetIncline.value,
                    )
                    workout.nextSegment?.effort?.let { effort ->
                        Text(effort.talkTest, color = PrimaryText, fontSize = 13.sp)
                    }
                }
                workout.isPaused -> {
                    CardLabel("WHEN YOU RESUME", MutedText)
                    Text(
                        text = "$segmentName ${formatSpeed(workout.targetSpeed)} MPH / " +
                            "${formatIncline(workout.targetIncline)} %",
                        color = PrimaryText,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.Monospace,
                    )
                }
                next != null && segment != null -> {
                    CardLabel("NEXT · ${workout.nextSegment?.displayLabel?.uppercase(Locale.US).orEmpty()}", MutedText)
                    Text(
                        text = "${formatSpeed(next.targetSpeed)} MPH ${arrow(next.targetSpeed.value - segment.targetSpeed.value)}" +
                            " / ${formatIncline(next.targetIncline)} % " +
                            arrow(next.targetIncline.value - segment.targetIncline.value),
                        color = PrimaryText,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.Monospace,
                    )
                    Text(
                        text = "IN ${formatWorkoutClock(segmentLeft)}",
                        color = MutedText,
                        fontSize = 12.sp,
                        fontFamily = FontFamily.Monospace,
                    )
                }
                else -> {
                    CardLabel("FINAL SEGMENT", MutedText)
                    Text(
                        text = "FINISH IN ${formatWorkoutClock(workout.remainingSeconds)}",
                        color = PrimaryText,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.Monospace,
                    )
                }
            }
        }
    }
}

@Composable
private fun CardLabel(text: String, color: Color, modifier: Modifier = Modifier) {
    Text(
        text = text,
        color = color,
        fontSize = 12.sp,
        fontWeight = FontWeight.Bold,
        fontFamily = FontFamily.Monospace,
        maxLines = 1,
        modifier = modifier,
    )
}

@Composable
private fun BigClock(text: String, color: Color) {
    Text(
        text = text,
        color = color,
        fontSize = 64.sp,
        lineHeight = 64.sp,
        fontWeight = FontWeight.Bold,
        fontFamily = FontFamily.Monospace,
        maxLines = 1,
    )
}

@Composable
private fun ChangeLine(text: String, delta: Int) {
    Text(
        text = "$text ${arrow(delta)}",
        color = PrimaryText,
        fontSize = 18.sp,
        fontWeight = FontWeight.Bold,
        fontFamily = FontFamily.Monospace,
    )
}

@Composable
private fun LiveProgressTrack(fraction: Float, fill: Color, track: Color) {
    Row(
        modifier = Modifier
            .fillMaxWidth(0.7f)
            .height(8.dp)
            .background(track, RoundedCornerShape(2.dp)),
    ) {
        val clamped = fraction.coerceIn(0f, 1f)
        if (clamped > 0f) {
            Box(
                modifier = Modifier
                    .weight(clamped)
                    .fillMaxHeight()
                    .background(fill, RoundedCornerShape(2.dp)),
            )
        }
        if (clamped < 1f) Spacer(modifier = Modifier.weight(1f - clamped))
    }
}

@Composable
private fun LiveStatsRow(workout: LiveWorkoutReadModel, telemetry: EquipmentTelemetry?, modifier: Modifier) {
    Row(modifier = modifier, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        StatTile("ELAPSED", formatWorkoutClock(workout.elapsedSeconds), "")
        val distance = telemetry?.distance
        StatTile(
            "DISTANCE",
            distance?.let { String.format(Locale.US, "%.2f", it.displayValue) } ?: "--",
            distance?.let { if (it.unit == EquipmentDistanceUnit.MILES) "mi" else "km" }.orEmpty(),
        )
        val speed = telemetry?.speed?.takeIf { it.displayValue > 0.0 }
        StatTile(
            "PACE",
            speed?.let { formatWorkoutClock((3_600 / it.displayValue).toInt()) } ?: "--",
            speed?.let { if (it.unit == EquipmentSpeedUnit.MILES_PER_HOUR) "/mi" else "/km" }.orEmpty(),
        )
        StatTile(
            "CALORIES",
            telemetry?.calories?.let { String.format(Locale.US, "%.0f", it) } ?: "--",
            "",
        )
    }
}

@Composable
private fun RowScope.StatTile(label: String, value: String, unit: String) {
    Column(
        modifier = Modifier
            .weight(1f)
            .fillMaxHeight()
            .background(CarbonHigh, LiveBlockShape)
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(label, color = MutedText, fontSize = 10.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace)
        Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                value,
                color = PrimaryText,
                fontSize = 24.sp,
                fontWeight = FontWeight.Bold,
                fontFamily = FontFamily.Monospace,
            )
            if (unit.isNotEmpty()) {
                Text(unit, color = MutedText, fontSize = 12.sp, modifier = Modifier.padding(bottom = 3.dp))
            }
        }
    }
}

@Composable
private fun LiveActionBar(workout: LiveWorkoutReadModel, onAction: (LiveWorkoutAction) -> Unit) {
    val isPaused = workout.isPaused
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(96.dp)
            .testTag(LIVE_ACTION_BAR_TAG),
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        LiveHoldToSkipButton(
            enabled = workout.canSkipSegment,
            onSkip = { onAction(LiveWorkoutAction.SkipSegment) },
            modifier = Modifier.weight(0.22f),
        )
        LiveBlockButton(
            label = if (isPaused) "RESUME" else "PAUSE",
            description = if (isPaused) "Resume workout" else "Pause workout",
            fill = if (isPaused) Cyan else LiveSecondaryFill,
            textColor = if (isPaused) ConsoleCanvas else PrimaryText,
            onClick = { onAction(LiveWorkoutAction.PauseResume) },
            modifier = Modifier.weight(0.40f),
        )
        LiveBlockButton(
            label = "END",
            description = "End workout",
            fill = LiveEndFill,
            textColor = LiveWorkoutError,
            sound = ConsoleSoundKind.END,
            onClick = { onAction(LiveWorkoutAction.End) },
            modifier = Modifier.weight(0.38f),
        )
    }
}

@Composable
private fun LiveBlockButton(
    label: String,
    description: String,
    fill: Color,
    textColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    sound: ConsoleSoundKind = ConsoleSoundKind.TAP,
    fontSize: TextUnit = 20.sp,
) {
    Box(
        modifier = modifier
            .fillMaxHeight()
            .background(fill, LiveBlockShape)
            .consoleClickable(sound = sound, onClick = onClick)
            .semantics {
                role = Role.Button
                contentDescription = description
            },
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            color = textColor,
            fontSize = fontSize,
            fontWeight = FontWeight.Bold,
            fontFamily = FontFamily.Monospace,
        )
    }
}

@Composable
private fun LiveCompactTargets(
    workout: LiveWorkoutReadModel,
    onAction: (LiveWorkoutAction) -> Unit,
) {
    val interactive = workout.deviceControlEnabled && !workout.isPaused
    Row(modifier = Modifier.fillMaxWidth().height(64.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        CompactTargetTile(
            label = "TARGET SPEED",
            value = formatSpeed(workout.targetSpeed),
            unit = "MPH",
            interactive = interactive,
            onDecrease = { onAction(LiveWorkoutAction.AdjustSpeed(-SPEED_STEP_TENTHS)) },
            onIncrease = { onAction(LiveWorkoutAction.AdjustSpeed(SPEED_STEP_TENTHS)) },
        )
        CompactTargetTile(
            label = "TARGET INCLINE",
            value = formatIncline(workout.targetIncline),
            unit = "%",
            interactive = interactive,
            onDecrease = { onAction(LiveWorkoutAction.AdjustIncline(-INCLINE_STEP_TENTHS)) },
            onIncrease = { onAction(LiveWorkoutAction.AdjustIncline(INCLINE_STEP_TENTHS)) },
        )
    }
}

@Composable
private fun RowScope.CompactTargetTile(
    label: String,
    value: String,
    unit: String,
    interactive: Boolean,
    onDecrease: () -> Unit,
    onIncrease: () -> Unit,
) {
    Row(
        modifier = Modifier
            .weight(1f)
            .fillMaxHeight()
            .background(CarbonHigh, LiveBlockShape)
            .padding(horizontal = 10.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        if (interactive) {
            CompactStepButton("−", "Decrease $label", ConsoleSoundKind.STEP_DOWN, onDecrease)
        }
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.Center) {
            Text(label, color = MutedText, fontSize = 10.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace)
            Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(value, color = PrimaryText, fontSize = 22.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace)
                Text(unit, color = MutedText, fontSize = 12.sp, modifier = Modifier.padding(bottom = 2.dp))
            }
        }
        if (interactive) {
            CompactStepButton("+", "Increase $label", ConsoleSoundKind.STEP_UP, onIncrease)
        }
    }
}

@Composable
private fun CompactStepButton(
    symbol: String,
    description: String,
    sound: ConsoleSoundKind,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .size(48.dp)
            .background(LiveSecondaryFill, LiveBlockShape)
            .consoleClickable(role = Role.Button, sound = sound, onClick = onClick)
            .semantics { contentDescription = description },
        contentAlignment = Alignment.Center,
    ) {
        Text(symbol, color = PrimaryText, fontSize = 22.sp, fontWeight = FontWeight.Bold)
    }
}

private fun arrow(delta: Int): String = when {
    delta > 0 -> "↑"
    delta < 0 -> "↓"
    else -> "="
}

internal fun formatCountdown(seconds: Int): String {
    val safe = seconds.coerceAtLeast(0)
    return String.format(Locale.US, "%d:%02d", safe / 60, safe % 60)
}

internal const val LIVE_ACTION_BAR_TAG = "LiveActionBar"

internal val LiveBlockShape = RoundedCornerShape(6.dp)
internal val LiveSecondaryFill = Color(0xFF1A2E39)
internal val LiveDoneFill = Color(0xFF1B5E8C)
internal val LiveNextFill = Color(0xFF24465C)
internal val LiveAmberWell = Color(0xFF3D3315)
internal val LiveAmberTrack = Color(0xFF2A2410)
internal val LiveEndFill = Color(0xFF5A1F22)
internal val LiveDisabledText = Color(0xFF6D7D88)
internal val LivePausedDoneFill = Color(0xFF16384F)
internal val LivePausedRestFill = Color(0xFF14222B)
