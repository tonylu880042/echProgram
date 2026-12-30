package com.echelon.console.presentation

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.echelon.console.domain.EquipmentConnection
import com.echelon.console.domain.EquipmentReadState
import com.echelon.console.domain.ProgramPreviewMode
import java.util.Locale

/** 5K, Vertical, Zone 2 and Calorie Target: incline left, time and program details centre, speed right. */
@Composable
internal fun LiveWorkoutActiveContent(
    workout: LiveWorkoutReadModel,
    equipmentState: EquipmentReadState,
    onAction: (LiveWorkoutAction) -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(start = 20.dp, top = 12.dp, end = 20.dp, bottom = 20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        LiveWorkoutPreviewNotice(workout.previewMode, equipmentState)
        BoxWithConstraints(modifier = Modifier.weight(1f).fillMaxWidth().padding(bottom = 2.dp)) {
            if (maxWidth >= LIVE_WIDE_MIN) {
                val short = maxHeight < 500.dp
                val tileHeight = if (short) 76.dp else LIVE_STAT_HEIGHT
                Row(
                    modifier = Modifier.fillMaxSize(),
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    LiveInclineCard(workout, onAction, Modifier.width(LIVE_SIDE_WIDTH).fillMaxHeight())
                    Column(
                        modifier = Modifier.weight(1f).fillMaxHeight(),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        LiveTimeCard(workout, Modifier.weight(1f).fillMaxWidth())
                        if (workout.runWalkSummary == null) {
                            // The clock always keeps its row; long details scroll before they can push it out.
                            Column(
                                Modifier
                                    .heightIn(max = this@BoxWithConstraints.maxHeight - tileHeight - TIME_AND_STATUS_SPACE)
                                    .verticalScroll(rememberScrollState()),
                            ) { LiveProgramDetails(workout) }
                        }
                        EquipmentTelemetryPanel(equipmentState)
                        LiveSegmentTiles(workout, Modifier.fillMaxWidth().height(tileHeight))
                    }
                    LiveSpeedCard(workout, onAction, Modifier.width(LIVE_SIDE_WIDTH).fillMaxHeight())
                }
            } else {
                Column(
                    modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    LiveTimeCard(workout, Modifier.fillMaxWidth().height(200.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        LiveInclineCard(workout, onAction, Modifier.weight(1f).height(320.dp))
                        LiveSpeedCard(workout, onAction, Modifier.weight(1f).height(320.dp))
                    }
                    LiveProgramDetails(workout)
                    EquipmentTelemetryPanel(equipmentState)
                    LiveSegmentTiles(workout, Modifier.fillMaxWidth().height(LIVE_STAT_HEIGHT))
                }
            }
        }
        LiveActionBar(isPaused = workout.isPaused, endLabel = "End Workout", onAction = onAction)
    }
}

/** Late readings still come from a connected treadmill. */
internal fun EquipmentConnection.isConnected(): Boolean =
    this is EquipmentConnection.Ready || this is EquipmentConnection.Stale

internal fun equipmentConnectionTitle(connection: EquipmentConnection): String = when (connection) {
    EquipmentConnection.Connecting -> "CONNECTING TO TREADMILL"
    EquipmentConnection.Disconnected -> "EQUIPMENT NOT CONNECTED"
    EquipmentConnection.Ready -> "TREADMILL CONNECTED"
    is EquipmentConnection.EquipmentDisconnected -> "EQUIPMENT DISCONNECTED"
    is EquipmentConnection.ServiceUnavailable -> "EQUIPMENT UNAVAILABLE"
    is EquipmentConnection.UnsupportedApi -> "TREADMILL UPDATE REQUIRED"
    is EquipmentConnection.Stale -> "TREADMILL DATA DELAYED"
}

@Composable
private fun LiveWorkoutPreviewNotice(
    previewMode: ProgramPreviewMode,
    equipmentState: EquipmentReadState,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .liveSurface(AmberWell, AmberBorder, ControlShape)
            .padding(horizontal = 14.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        ConsoleCardLine("GUIDED WORKOUT", Amber, FontWeight.Medium)
        Text(
            text = previewMode.disclosureMessage(),
            color = SecondaryText,
            fontSize = 15.sp,
            lineHeight = 22.5.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        ConsoleCardLine(equipmentConnectionTitle(equipmentState.connection), SecondaryText)
    }
}

@Composable
private fun LiveProgramDetails(workout: LiveWorkoutReadModel) {
    workout.verticalContext?.let { LiveVerticalContextPanel(it) }
    workout.zone2Context?.let { LiveZone2HeartRatePanel(it) }
    workout.calorieTargetContext?.let { LiveCalorieTargetPanel(it) }
}

@Composable
private fun LiveInclineCard(workout: LiveWorkoutReadModel, onAction: (LiveWorkoutAction) -> Unit, modifier: Modifier) {
    LiveTargetCard(
        name = "incline",
        value = formatIncline(workout.targetIncline),
        unit = "%",
        workout = workout,
        planned = workout.runWalkSummary?.let { "PLANNED WALK" to it.walkMinutes },
        onStep = { direction -> onAction(LiveWorkoutAction.AdjustIncline(direction * INCLINE_STEP_TENTHS)) },
        modifier = modifier,
    )
}

@Composable
private fun LiveSpeedCard(workout: LiveWorkoutReadModel, onAction: (LiveWorkoutAction) -> Unit, modifier: Modifier) {
    LiveTargetCard(
        name = "speed",
        value = formatSpeed(workout.targetSpeed),
        unit = "MPH",
        workout = workout,
        planned = workout.runWalkSummary?.let { "PLANNED RUN" to it.runMinutes },
        onStep = { direction -> onAction(LiveWorkoutAction.AdjustSpeed(direction * SPEED_STEP_TENTHS)) },
        modifier = modifier,
    )
}

@Composable
private fun LiveTargetCard(
    name: String,
    value: String,
    unit: String,
    workout: LiveWorkoutReadModel,
    planned: Pair<String, Int>?,
    onStep: (direction: Int) -> Unit,
    modifier: Modifier,
) {
    val interactive = workout.deviceControlEnabled && !workout.isPaused
    Column(
        modifier = modifier.liveSurface().padding(12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(9.dp),
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            ConsoleLabel("TARGET ${name.uppercase(Locale.US)}")
            LiveValue(value, unit)
        }
        if (!workout.deviceControlEnabled) ConsoleLabel("SET ON TREADMILL")
        LiveStepButton(
            symbol = "+",
            description = "Increase $name",
            sound = ConsoleSoundKind.STEP_UP,
            onClick = if (interactive) ({ onStep(1) }) else null,
            modifier = Modifier.weight(1f).fillMaxWidth(),
        )
        LiveStepButton(
            symbol = "−",
            description = "Decrease $name",
            sound = ConsoleSoundKind.STEP_DOWN,
            onClick = if (interactive) ({ onStep(-1) }) else null,
            modifier = Modifier.weight(1f).fillMaxWidth(),
        )
        planned?.let { (label, minutes) ->
            Column(
                Modifier
                    .fillMaxWidth()
                    .liveSurface(CarbonHigh, ControlRule, ControlShape)
                    .padding(horizontal = 12.dp, vertical = 12.dp),
            ) {
                ConsoleLabel(label)
                Text("$minutes MIN", color = PrimaryText, fontSize = 21.sp, lineHeight = 26.sp, fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

/** The clock takes whatever height the program details leave. */
@Composable
private fun LiveTimeCard(workout: LiveWorkoutReadModel, modifier: Modifier) {
    val remaining = formatWorkoutClock(workout.remainingSeconds)
    val elapsed = formatWorkoutClock(workout.elapsedSeconds)
    BoxWithConstraints(modifier.liveSurface().padding(horizontal = 17.dp), contentAlignment = Alignment.Center) {
        val room = maxHeight
        val large = room >= 290.dp && maxWidth >= 640.dp
        if (workout.runWalkSummary != null) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                ConsoleLabel("TIME REMAINING")
                LiveClock(remaining, if (large) 148.sp else 72.sp)
                LiveElapsedBar(workout, "$elapsed ELAPSED")
            }
        } else {
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    ConsoleLabel("TIME REMAINING")
                    LiveClock(
                        remaining,
                        when {
                            room >= 180.dp -> 112.sp
                            room >= 130.dp -> 88.sp
                            else -> 46.sp
                        },
                    )
                }
                Column(horizontalAlignment = Alignment.End) {
                    ConsoleLabel("ELAPSED")
                    LiveClock(elapsed, 34.sp, Sky)
                }
            }
        }
    }
}

@Composable
private fun LiveClock(text: String, size: TextUnit, color: Color = PrimaryText) {
    Text(text = text, color = color, fontSize = size, lineHeight = size, fontWeight = FontWeight.Bold, maxLines = 1)
}

@Composable
private fun LiveElapsedBar(workout: LiveWorkoutReadModel, label: String) {
    val total = (workout.elapsedSeconds + workout.remainingSeconds).coerceAtLeast(1)
    val progress = animatedProgress(workout.elapsedSeconds / total.toFloat())
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(56.dp)
            .clip(ControlShape)
            .liveSurface(TrackFill, ControlRule, ControlShape)
            .drawBehind {
                val end = size.width * progress.value
                drawRect(BarFill, size = Size(end, size.height))
                drawRect(Blue, topLeft = Offset(end, 0f), size = Size(3.dp.toPx(), size.height))
            },
        contentAlignment = Alignment.Center,
    ) {
        ConsoleLabel(label, color = SecondaryText)
    }
}

@Composable
private fun LiveSegmentTiles(workout: LiveWorkoutReadModel, modifier: Modifier) {
    Row(modifier = modifier, horizontalArrangement = Arrangement.spacedBy(LIVE_STAT_GAP)) {
        LiveStatTile("CURRENT SEGMENT", workout.currentSegment.displayLabel.toTitleCase())
        LiveStatTile("NEXT SEGMENT", workout.nextSegment?.displayLabel?.toTitleCase() ?: "Finish")
        LiveStatTile("COUNTDOWN", workout.secondsUntilNextSegment?.let(::formatWorkoutClock) ?: "--")
    }
}

/** Shortest clock row, the treadmill status strip, and the three gaps between the centre cards. */
private val TIME_AND_STATUS_SPACE = 156.dp
