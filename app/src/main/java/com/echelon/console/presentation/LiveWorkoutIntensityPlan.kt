package com.echelon.console.presentation

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.echelon.console.domain.EffortLevel
import com.echelon.console.domain.WorkoutTimelineSegment
import java.util.Locale

/** The dominant element: one solid bar per segment, width by duration, height by effort. */
@Composable
internal fun LiveIntensityPlan(workout: LiveWorkoutReadModel, countdown: Boolean, modifier: Modifier) {
    val rated = workout.plan.all { it.effort != null }
    Column(
        modifier = modifier
            .background(CarbonLow, LiveBlockShape)
            .padding(14.dp)
            .semantics { contentDescription = planDescription(workout) },
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = planTitle(workout, countdown, rated),
                fontSize = 14.sp,
                fontFamily = FontFamily.Monospace,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            Text(
                text = "${(workout.elapsedSeconds + workout.remainingSeconds) / 60} MIN TOTAL",
                color = MutedText,
                fontSize = 13.sp,
                fontFamily = FontFamily.Monospace,
            )
        }
        Row(modifier = Modifier.weight(1f).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            if (rated) EffortAxis(Modifier.width(72.dp).fillMaxHeight())
            workout.plan.forEachIndexed { index, segment ->
                PlanColumn(
                    workout = workout,
                    index = index,
                    segment = segment,
                    rated = rated,
                    countdown = countdown,
                    modifier = Modifier.weight(segment.durationSeconds.toFloat()).fillMaxHeight(),
                )
            }
        }
    }
}

/** Each label sits at the top edge of a bar of that effort level. */
@Composable
private fun EffortAxis(modifier: Modifier) {
    Column(modifier = modifier) {
        BoxWithConstraints(modifier = Modifier.weight(1f).fillMaxWidth()) {
            val usable = maxHeight - PLAN_TAG_SPACE
            EffortLevel.entries.forEach { level ->
                val top = PLAN_TAG_SPACE + usable * (1f - level.level / EffortLevel.entries.size.toFloat())
                Text(
                    text = level.label,
                    color = LiveDisabledText,
                    fontSize = 11.sp,
                    fontFamily = FontFamily.Monospace,
                    maxLines = 1,
                    softWrap = false,
                    modifier = Modifier.offset(y = top - 6.dp),
                )
            }
        }
        Spacer(modifier = Modifier.height(PLAN_LABEL_HEIGHT))
    }
}

@Composable
private fun PlanColumn(
    workout: LiveWorkoutReadModel,
    index: Int,
    segment: WorkoutTimelineSegment,
    rated: Boolean,
    countdown: Boolean,
    modifier: Modifier,
) {
    val current = workout.currentSegment.index
    val isCurrent = index == current
    val isNext = index == workout.nextSegment?.index
    val wash = if (isCurrent && !workout.isPaused) LiveCyanWash else Color.Transparent
    Column(modifier = modifier.background(wash, RoundedCornerShape(4.dp))) {
        BoxWithConstraints(modifier = Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.BottomCenter) {
            val fraction = if (rated) (segment.effort?.level ?: 1) / EffortLevel.entries.size.toFloat() else 0.6f
            val barHeight = (maxHeight - PLAN_TAG_SPACE) * fraction
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                planTag(workout, isCurrent, isNext, countdown)?.let { (label, fill) ->
                    Text(
                        text = label,
                        color = ConsoleCanvas,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.Monospace,
                        maxLines = 1,
                        softWrap = false,
                        modifier = Modifier
                            .padding(bottom = 4.dp)
                            .background(fill, RoundedCornerShape(2.dp))
                            .padding(horizontal = 4.dp, vertical = 1.dp),
                    )
                }
                BoxWithConstraints(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(barHeight)
                        .padding(horizontal = 2.dp)
                        .background(barFill(workout, index, isNext, countdown), RoundedCornerShape(4.dp))
                        .testTag(INTENSITY_PLAN_BAR_TAG),
                ) {
                    if (isCurrent) {
                        val progress = ((workout.elapsedSeconds - segment.startSecond).toFloat() /
                            segment.durationSeconds).coerceIn(0f, 1f)
                        Box(
                            modifier = Modifier
                                .offset(x = maxWidth * progress)
                                .width(2.dp)
                                .fillMaxHeight()
                                .background(PrimaryText),
                        )
                    }
                }
            }
        }
        Column(
            modifier = Modifier.height(PLAN_LABEL_HEIGHT).fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Bottom,
        ) {
            val nameColor = when {
                isCurrent -> Cyan
                isNext && countdown -> LiveWorkoutAmber
                else -> MutedText
            }
            Text(segment.name, color = nameColor, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(
                text = "${formatSpeed(segment.targetSpeed)} · ${compactIncline(segment.targetIncline.value)}",
                color = LiveDisabledText,
                fontSize = 11.sp,
                fontFamily = FontFamily.Monospace,
                maxLines = 1,
                softWrap = false,
            )
        }
    }
}

private fun planTag(
    workout: LiveWorkoutReadModel,
    isCurrent: Boolean,
    isNext: Boolean,
    countdown: Boolean,
): Pair<String, Color>? = when {
    isCurrent && workout.isPaused -> "PAUSED" to MutedText
    isCurrent -> "NOW" to Cyan
    isNext && countdown -> "NEXT ${formatCountdown(workout.secondsUntilNextSegment ?: 0)}" to LiveWorkoutAmber
    isNext && !workout.isPaused -> "NEXT" to PrimaryText
    else -> null
}

private fun barFill(workout: LiveWorkoutReadModel, index: Int, isNext: Boolean, countdown: Boolean): Color {
    val current = workout.currentSegment.index
    return if (workout.isPaused) {
        when {
            index < current -> LivePausedDoneFill
            index == current -> LiveDoneFill
            else -> LivePausedRestFill
        }
    } else {
        when {
            index < current -> LiveDoneFill
            index == current -> Cyan
            isNext && countdown -> LiveWorkoutAmber
            isNext -> LiveNextFill
            else -> LiveSecondaryFill
        }
    }
}

private fun planTitle(workout: LiveWorkoutReadModel, countdown: Boolean, rated: Boolean) = buildAnnotatedString {
    withStyle(SpanStyle(color = PrimaryText, fontWeight = FontWeight.Bold)) { append("INTENSITY PLAN") }
    val effort = workout.currentSegment.effort
    when {
        workout.isPaused -> withStyle(SpanStyle(color = MutedText)) { append(" · ON HOLD") }
        !rated || effort == null -> Unit
        countdown -> {
            withStyle(SpanStyle(color = Cyan, fontWeight = FontWeight.Bold)) { append(" · ${effortText(effort)}") }
            workout.nextSegment?.effort?.let { next ->
                withStyle(SpanStyle(color = LiveWorkoutAmber, fontWeight = FontWeight.Bold)) {
                    append(" → NEXT ${next.level}/5 ${next.label}")
                }
            }
        }
        else -> {
            withStyle(SpanStyle(color = Cyan, fontWeight = FontWeight.Bold)) { append(" · ${effortText(effort)}") }
            withStyle(SpanStyle(color = MutedText)) { append(" — ${effort.talkTest}") }
        }
    }
}

private fun effortText(effort: EffortLevel): String = "EFFORT ${effort.level}/5 ${effort.label}"

internal fun planDescription(workout: LiveWorkoutReadModel): String {
    val segment = workout.plan.getOrNull(workout.currentSegment.index)
    val effort = workout.currentSegment.effort?.let { ", effort ${it.level} of 5" }.orEmpty()
    val left = workout.secondsUntilNextSegment ?: workout.remainingSeconds
    val speed = segment?.let { ", ${formatSpeed(it.targetSpeed)} miles per hour" }.orEmpty()
    val incline = segment?.let { ", ${formatIncline(it.targetIncline)} percent" }.orEmpty()
    return "Segment ${workout.currentSegment.index + 1} of ${workout.plan.size}, " +
        "${workout.currentSegment.displayLabel}$effort$speed$incline, " +
        "${left / 60} minutes ${left % 60} seconds left"
}

private fun compactIncline(tenths: Int): String =
    if (tenths % 10 == 0) "${tenths / 10}%" else String.format(Locale.US, "%.1f%%", tenths / 10.0)

internal const val INTENSITY_PLAN_BAR_TAG = "IntensityPlanBar"

private val PLAN_LABEL_HEIGHT = 36.dp
private val PLAN_TAG_SPACE = 22.dp
internal val LiveCyanWash = Color(0x2428A8FF)
