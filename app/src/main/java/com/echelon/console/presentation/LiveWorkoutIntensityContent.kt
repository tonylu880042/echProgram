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
import androidx.compose.foundation.layout.widthIn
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
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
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
    val textStyle = LocalTextStyle.current.copy(
        lineHeight = TextUnit.Unspecified,
        letterSpacing = 0.sp,
        fontFeatureSettings = "tnum",
    )
    Surface(modifier = modifier.fillMaxSize(), color = ConsoleCanvas, contentColor = PrimaryText) {
        CompositionLocalProvider(LocalTextStyle provides textStyle) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .safeDrawingPadding()
                    .padding(start = 20.dp, top = 16.dp, end = 20.dp, bottom = 20.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                LiveHeader(workout, equipmentState, countdown, onAction)
                BoxWithConstraints(modifier = Modifier.weight(1f).fillMaxWidth()) {
                    val wide = maxWidth >= LIVE_WIDE_MIN
                    Row(
                        modifier = Modifier.fillMaxSize(),
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        if (wide) {
                            LiveInclineLadder(
                                workout,
                                countdown,
                                equipmentState.telemetry,
                                onAction,
                                Modifier.width(LIVE_SIDE_WIDTH).fillMaxHeight(),
                            )
                        }
                        Column(
                            modifier = Modifier.weight(1f).fillMaxHeight(),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            if (!wide) LiveCompactTargets(workout, onAction)
                            LiveIntensityPlan(workout, countdown, Modifier.weight(1.2f).fillMaxWidth())
                            LiveSegmentCard(workout, countdown, Modifier.weight(1f).fillMaxWidth())
                            LiveStatsRow(workout, equipmentState.telemetry, Modifier.fillMaxWidth().height(if (this@BoxWithConstraints.maxHeight < 540.dp) 76.dp else 92.dp))
                        }
                        if (wide) {
                            LiveSpeedLadder(
                                workout,
                                countdown,
                                equipmentState.telemetry,
                                onAction,
                                Modifier.width(LIVE_SIDE_WIDTH).fillMaxHeight(),
                            )
                        }
                    }
                }
                LiveActionBar(isPaused = workout.isPaused, endLabel = "End", onAction = onAction) {
                    LiveHoldToSkipButton(
                        enabled = workout.canSkipSegment,
                        onSkip = { onAction(LiveWorkoutAction.SkipSegment) },
                        modifier = Modifier.weight(0.22f),
                    )
                }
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
        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.weight(1f)) {
            Text(
                text = if (fitOsLiveControl) {
                    "Tap speed or incline controls to adjust live."
                } else {
                    workout.previewMode.disclosureMessage()
                },
                color = MutedText,
                fontSize = 14.sp,
                lineHeight = 18.sp,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.widthIn(max = 280.dp),
            )
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(Modifier.size(10.dp).background(if (workout.isPaused) MutedText else Blue, CircleShape))
                HeaderText(workout.programTitle, PrimaryText)
                if (workout.isPaused) {
                    HeaderText("PAUSED", SecondaryText)
                } else {
                    HeaderText(workout.currentSegment.displayLabel.uppercase(Locale.US), Sky)
                    if (countdown) {
                        HeaderText("→ ${workout.nextSegment?.displayLabel?.uppercase(Locale.US).orEmpty()}", Amber)
                    }
                }
            }
            ConsoleLabel("SEGMENT ${workout.currentSegment.index + 1} OF ${workout.plan.size}")
        }
        Row(
            modifier = Modifier.weight(1f),
            horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.End),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = equipmentConnectionTitle(equipmentState.connection),
                color = MutedText,
                fontSize = 13.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false),
            )
            ConsoleLabel(
                text = if (fitOsLiveControl) "AUTO CONTROL" else "NOT CONNECTED",
                color = if (fitOsLiveControl) Sky else Amber,
                modifier = Modifier
                    .liveSurface(
                        fill = if (fitOsLiveControl) SelectedFill else AmberWell,
                        edge = if (fitOsLiveControl) ActionBorder else AmberBorder,
                        shape = ControlShape,
                    )
                    .padding(horizontal = 12.dp, vertical = 9.dp),
            )
            workout.isVoiceOn?.let { voiceOn -> LiveVoiceToggle(voiceOn, onAction) }
        }
    }
}

@Composable
private fun HeaderText(text: String, color: Color) {
    Text(
        text = text,
        color = color,
        fontSize = 18.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = 1.sp,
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
    Column(
        modifier = modifier
            .liveSurface(if (countdown) AmberWell else CarbonLow, if (countdown) AmberBorder else RuleColor)
            .padding(horizontal = 18.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f)) {
                when {
                    countdown -> {
                        val nextName = workout.nextSegment?.displayLabel?.uppercase(Locale.US).orEmpty()
                        ConsoleLabel(
                            "GET READY · $nextName IN",
                            Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                            Amber,
                        )
                        BigClock(formatCountdown(segmentLeft), Amber)
                    }
                    else -> {
                        ConsoleLabel(if (workout.isPaused) "PAUSED · BELT STOPPED" else "TIME LEFT IN $segmentName")
                        BigClock(formatWorkoutClock(segmentLeft), PrimaryText)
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
                            Text(effort.talkTest, color = NoticeText, fontSize = 15.sp)
                        }
                    }
                    workout.isPaused -> {
                        ConsoleLabel("WHEN YOU RESUME")
                        Text(
                            text = "$segmentName ${formatSpeed(workout.targetSpeed)} MPH / " +
                                "${formatIncline(workout.targetIncline)} %",
                            color = PrimaryText,
                            fontSize = 18.sp,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                    next != null && segment != null -> {
                        ConsoleLabel("NEXT · ${workout.nextSegment?.displayLabel?.uppercase(Locale.US).orEmpty()}")
                        Text(
                            text = "${formatSpeed(next.targetSpeed)} MPH ${arrow(next.targetSpeed.value - segment.targetSpeed.value)}" +
                                " / ${formatIncline(next.targetIncline)} % " +
                                arrow(next.targetIncline.value - segment.targetIncline.value),
                            color = PrimaryText,
                            fontSize = 18.sp,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Text(
                            text = "IN ${formatWorkoutClock(segmentLeft)}",
                            color = MutedText,
                            fontSize = 14.sp,
                        )
                    }
                    else -> {
                        ConsoleLabel("FINAL SEGMENT")
                        Text(
                            text = "FINISH IN ${formatWorkoutClock(workout.remainingSeconds)}",
                            color = PrimaryText,
                            fontSize = 18.sp,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                }
            }
        }
        when {
            countdown -> LiveProgressTrack(segmentLeft / SEGMENT_CHANGE_WARNING_SECONDS.toFloat(), Amber)
            workout.isPaused -> ConsoleLabel("TIME LEFT IN $segmentName")
            else -> {
                LiveProgressTrack(segmentElapsed / (segment?.durationSeconds ?: 1).toFloat(), Blue)
                ConsoleLabel(
                    "${formatWorkoutClock(segmentElapsed)} ELAPSED · ${formatWorkoutClock(segmentLeft)} LEFT",
                )
            }
        }
    }
}

@Composable
private fun BigClock(text: String, color: Color) {
    Text(
        text = text,
        color = color,
        fontSize = 72.sp,
        lineHeight = 76.sp,
        fontWeight = FontWeight.Bold,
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
    )
}

@Composable
private fun LiveProgressTrack(fraction: Float, fill: Color) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(8.dp)
            .background(LiveSecondaryFill, RoundedCornerShape(4.dp)),
    ) {
        val clamped = fraction.coerceIn(0f, 1f)
        if (clamped > 0f) {
            Box(
                modifier = Modifier
                    .weight(clamped)
                    .fillMaxHeight()
                    .background(fill, RoundedCornerShape(4.dp)),
            )
        }
        if (clamped < 1f) Spacer(modifier = Modifier.weight(1f - clamped))
    }
}

@Composable
private fun LiveStatsRow(workout: LiveWorkoutReadModel, telemetry: EquipmentTelemetry?, modifier: Modifier) {
    Row(modifier = modifier, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        LiveStatTile("ELAPSED", formatWorkoutClock(workout.elapsedSeconds), "")
        val distance = telemetry?.distance
        LiveStatTile(
            "DISTANCE",
            distance?.let { String.format(Locale.US, "%.2f", it.displayValue) } ?: "--",
            distance?.let { if (it.unit == EquipmentDistanceUnit.MILES) "mi" else "km" }.orEmpty(),
        )
        val speed = telemetry?.speed?.takeIf { it.displayValue > 0.0 }
        LiveStatTile(
            "PACE",
            speed?.let { formatWorkoutClock((3_600 / it.displayValue).toInt()) } ?: "--",
            speed?.let { if (it.unit == EquipmentSpeedUnit.MILES_PER_HOUR) "/mi" else "/km" }.orEmpty(),
        )
        LiveStatTile(
            "CALORIES",
            telemetry?.calories?.let { String.format(Locale.US, "%.0f", it) } ?: "--",
            "",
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
            .liveSurface()
            .padding(horizontal = 10.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        if (interactive) {
            LiveStepButton("−", "Decrease $label", ConsoleSoundKind.STEP_DOWN, onDecrease, Modifier.size(48.dp))
        }
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.Center) {
            Text(label, color = MutedText, fontSize = 12.sp, fontWeight = FontWeight.Bold)
            Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(value, color = PrimaryText, fontSize = 22.sp, fontWeight = FontWeight.Bold)
                Text(unit, color = MutedText, fontSize = 14.sp, modifier = Modifier.padding(bottom = 2.dp))
            }
        }
        if (interactive) {
            LiveStepButton("+", "Increase $label", ConsoleSoundKind.STEP_UP, onIncrease, Modifier.size(48.dp))
        }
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

internal val LiveSecondaryFill = Color(0xFF2C323C)
internal val LiveDoneFill = ActionFill
internal val LiveNextFill = Color(0xFF3B424E)
internal val LiveDisabledText = Color(0xFF6B727D)
internal val LivePausedDoneFill = Color(0xFF1A2D40)
