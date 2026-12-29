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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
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
    val clock = rememberBarClock()
    Column(
        modifier = modifier
            .liveSurface()
            .padding(14.dp)
            .semantics { contentDescription = planDescription(workout) },
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = planTitle(workout, countdown, rated),
                fontSize = 14.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            Text(
                text = "${(workout.elapsedSeconds + workout.remainingSeconds) / 60} MIN TOTAL",
                color = MutedText,
                fontSize = 13.sp,
            )
        }
        Row(modifier = Modifier.weight(1f).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            if (rated) EffortAxis(Modifier.width(88.dp).fillMaxHeight())
            workout.plan.forEachIndexed { index, segment ->
                PlanColumn(
                    workout = workout,
                    index = index,
                    segment = segment,
                    rated = rated,
                    countdown = countdown,
                    clock = clock,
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
                    color = MutedText,
                    fontSize = 12.sp,
                    lineHeight = 14.sp,
                    letterSpacing = 1.sp,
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
    clock: State<Float>,
    modifier: Modifier,
) {
    val current = workout.currentSegment.index
    val isCurrent = index == current
    val isNext = index == workout.nextSegment?.index
    val wash = if (isCurrent && !workout.isPaused) LiveNowWash else Color.Transparent
    Column(modifier = modifier) {
        BoxWithConstraints(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(horizontal = 2.dp)
                .background(wash, RoundedCornerShape(4.dp)),
            contentAlignment = Alignment.BottomCenter,
        ) {
            val fraction = if (rated) (segment.effort?.level ?: 1) / EffortLevel.entries.size.toFloat() else 0.6f
            val barHeight = (maxHeight - PLAN_TAG_SPACE) * fraction
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                planTag(workout, isCurrent, isNext, countdown)?.let { (label, style) ->
                    Text(
                        text = label,
                        color = style.text,
                        fontSize = 12.sp,
                        lineHeight = 14.sp,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                        softWrap = false,
                        modifier = Modifier
                            .padding(bottom = 4.dp)
                            .liveSurface(style.fill, style.edge, RoundedCornerShape(4.dp))
                            .padding(horizontal = 7.dp, vertical = 2.dp),
                    )
                }
                BoxWithConstraints(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(barHeight)
                        .growBar(clock, index)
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
                isCurrent -> Sky
                isNext && countdown -> Amber
                else -> SecondaryText
            }
            Text(segment.name, color = nameColor, fontSize = 14.sp, lineHeight = 18.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(
                text = "${formatSpeed(segment.targetSpeed)} · ${compactIncline(segment.targetIncline.value)}",
                color = MutedText,
                fontSize = 12.sp,
                lineHeight = 16.sp,
                maxLines = 1,
                softWrap = false,
            )
        }
    }
}

private data class PlanTagStyle(val fill: Color, val edge: Color, val text: Color)

private fun planTag(
    workout: LiveWorkoutReadModel,
    isCurrent: Boolean,
    isNext: Boolean,
    countdown: Boolean,
): Pair<String, PlanTagStyle>? = when {
    isCurrent && workout.isPaused -> "PAUSED" to PlanTagStyle(CarbonHigh, ControlRule, SecondaryText)
    isCurrent -> "NOW" to PlanTagStyle(SelectedFill, ActionBorder, Sky)
    isNext && countdown ->
        "NEXT ${formatCountdown(workout.secondsUntilNextSegment ?: 0)}" to PlanTagStyle(AmberWell, AmberBorder, Amber)
    isNext && !workout.isPaused -> "NEXT" to PlanTagStyle(CarbonHigh, ControlRule, PrimaryText)
    else -> null
}

private fun barFill(workout: LiveWorkoutReadModel, index: Int, isNext: Boolean, countdown: Boolean): Color {
    val current = workout.currentSegment.index
    return if (workout.isPaused) {
        when {
            index < current -> LivePausedDoneFill
            index == current -> LiveDoneFill
            else -> LiveSecondaryFill
        }
    } else {
        when {
            index < current -> LiveDoneFill
            index == current -> Blue
            isNext && countdown -> Amber
            isNext -> LiveNextFill
            else -> LiveSecondaryFill
        }
    }
}

private fun planTitle(workout: LiveWorkoutReadModel, countdown: Boolean, rated: Boolean) = buildAnnotatedString {
    withStyle(SpanStyle(color = PrimaryText, fontWeight = FontWeight.Bold)) { append("INTENSITY PLAN") }
    val effort = workout.currentSegment.effort
    when {
        workout.isPaused -> withStyle(SpanStyle(color = MutedText)) { append("  ON HOLD") }
        !rated || effort == null -> Unit
        countdown -> {
            withStyle(SpanStyle(color = Sky, fontWeight = FontWeight.Bold)) { append("  ${effortText(effort)}") }
            workout.nextSegment?.effort?.let { next ->
                withStyle(SpanStyle(color = Amber, fontWeight = FontWeight.Bold)) {
                    append("  → NEXT ${next.level}/5 ${next.label}")
                }
            }
        }
        else -> {
            withStyle(SpanStyle(color = Sky, fontWeight = FontWeight.Bold)) { append("  ${effortText(effort)}") }
            withStyle(SpanStyle(color = MutedText)) { append("  ${effort.talkTest}") }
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

private val PLAN_LABEL_HEIGHT = 40.dp
private val PLAN_TAG_SPACE = 24.dp
internal val LiveNowWash = Color(0xFF1A2D40)
