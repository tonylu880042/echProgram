package com.echelon.console.presentation

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.echelon.console.domain.EffortLevel
import com.echelon.console.domain.PostWorkoutFeeling
import com.echelon.console.domain.ProgramId
import com.echelon.console.domain.ProgramPreviewMode
import com.echelon.console.domain.SegmentOutcome
import com.echelon.console.domain.SegmentReport
import com.echelon.console.domain.WorkoutCoachingInsight
import com.echelon.console.domain.WorkoutReport
import java.util.Locale
import kotlin.math.roundToInt

internal const val REPORT_ESTIMATE_CAVEAT =
    "* Estimated from the on-screen targets, not measured by the treadmill."

private val BarShape = RoundedCornerShape(topStart = 3.dp, topEnd = 3.dp)
private val ReportBarArea = 124.dp

/** Screen 7: the measured session time first, target-based estimates marked, then the segment record. */
@Composable
internal fun WorkoutReportContent(
    summary: LiveWorkoutSummary,
    onDone: () -> Unit,
    onSelectFeeling: (PostWorkoutFeeling) -> Unit = {},
    onOpenNextProgram: ((ProgramId) -> Unit)? = null,
) {
    val report = summary.report
    Column(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(start = 20.dp, top = 16.dp, end = 20.dp, bottom = 14.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            ReportBody(summary, report, onSelectFeeling, onOpenNextProgram)
        }
        // DONE stays pinned below the scroll area so it is reachable at any font scale.
        ConsoleButton(
            label = "Done",
            onClick = onDone,
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 20.dp, top = 14.dp, end = 20.dp, bottom = 20.dp),
            style = ConsoleButtonStyle.PRIMARY,
            size = ConsoleButtonSize.LARGE,
        )
    }
}

@Composable
private fun ReportBody(
    summary: LiveWorkoutSummary,
    report: WorkoutReport?,
    onSelectFeeling: (PostWorkoutFeeling) -> Unit,
    onOpenNextProgram: ((ProgramId) -> Unit)?,
) {
    if (summary.previewMode != ProgramPreviewMode.FIXED_PROFILE_PREVIEW) {
        Text(text = summary.previewMode.disclosureMessage(), color = MutedText, fontSize = 14.sp)
    }
    Row(Modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        ReportTile(
            label = "ACTIVE TIME",
            value = formatWorkoutClock(summary.elapsedSeconds),
            detail = "OF ${formatWorkoutClock(summary.totalDurationSeconds)} PLANNED",
            emphasis = true,
        )
        if (report != null) {
            ReportTile(
                label = "SEGMENTS DONE",
                value = "${report.count(SegmentOutcome.COMPLETED)} OF ${report.segments.size}",
                detail = report.count(SegmentOutcome.SKIPPED).takeIf { it > 0 }?.let { "$it SKIPPED" },
                emphasis = true,
            )
            ReportTile("DISTANCE*", String.format(Locale.US, "%.2f MI", report.targetDistanceMiles))
            ReportTile("ELEVATION*", "${report.targetElevationFeet.roundToInt()} FT")
            ReportTile("AVG SPEED*", report.averageSpeed?.let { "${formatSpeed(it)} MPH" } ?: "--")
            ReportTile("AVG INCLINE*", report.averageIncline?.let { "${formatIncline(it)} %" } ?: "--")
        }
    }
    if (report != null) {
        Text(text = REPORT_ESTIMATE_CAVEAT, color = MutedText, fontSize = 14.sp)
        summary.coachingInsight?.let { insight ->
            CoachInsightCard(
                insight = insight,
                selectedFeeling = summary.selectedFeeling,
                onSelectFeeling = onSelectFeeling,
                onOpenNextProgram = onOpenNextProgram,
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            SegmentBars(report, Modifier.weight(0.9f))
            SegmentTable(report, Modifier.weight(1f))
        }
    }
    summary.verticalContext?.let { LiveVerticalContextPanel(it) }
    summary.zone2Context?.let { LiveZone2HeartRatePanel(it) }
    summary.calorieTargetContext?.let { LiveCalorieTargetPanel(it) }
    summary.runWalkSummary?.let { runWalk ->
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            ReportTile("PLANNED RUN", "${runWalk.runMinutes} MIN")
            ReportTile("PLANNED WALK", "${runWalk.walkMinutes} MIN")
        }
    }
}

@Composable
private fun RowScope.ReportTile(
    label: String,
    value: String,
    detail: String? = null,
    emphasis: Boolean = false,
) {
    Column(
        modifier = Modifier
            .weight(1f)
            .fillMaxHeight()
            .liveSurface()
            .padding(horizontal = 14.dp, vertical = 12.dp),
    ) {
        ConsoleLabel(label)
        Text(
            text = value,
            color = if (emphasis) Sky else PrimaryText,
            fontSize = 28.sp,
            lineHeight = 36.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
        )
        detail?.let { LiveDetailLine(it) }
    }
}

/** Width follows planned time, height follows effort; only completed time is filled blue. */
@Composable
private fun SegmentBars(report: WorkoutReport, modifier: Modifier) {
    val clock = rememberBarClock()
    Column(
        modifier = modifier
            .liveSurface()
            .padding(16.dp)
            .semantics { contentDescription = barsDescription(report) },
    ) {
        ConsoleLabel("SEGMENTS")
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 12.dp)
                .height(ReportBarArea),
            horizontalArrangement = Arrangement.spacedBy(3.dp),
            verticalAlignment = Alignment.Bottom,
        ) {
            report.segments.forEachIndexed { index, segment ->
                val level = segment.segment.effort?.level ?: EffortLevel.EASY.level
                val doneShare = segment.activeSeconds.toFloat() / segment.segment.durationSeconds
                Column(
                    modifier = Modifier
                        .weight(segment.segment.durationSeconds.toFloat())
                        .fillMaxHeight(level.toFloat() / EffortLevel.entries.size)
                        .growBar(clock, index)
                        .background(ControlRule, BarShape),
                    verticalArrangement = Arrangement.Bottom,
                ) {
                    if (doneShare > 0f) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .fillMaxHeight(doneShare.coerceIn(0f, 1f))
                                .background(Blue),
                        )
                    }
                }
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            LegendSwatch(Blue, "COMPLETED TIME")
            LegendSwatch(ControlRule, "SKIPPED OR NOT RUN")
        }
    }
}

@Composable
private fun LegendSwatch(color: Color, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.padding(end = 6.dp).size(12.dp).background(color, RoundedCornerShape(3.dp)))
        ConsoleLabel(label)
    }
}

@Composable
private fun SegmentTable(report: WorkoutReport, modifier: Modifier) {
    Column(
        modifier = modifier
            .liveSurface()
            .padding(horizontal = 8.dp, vertical = 8.dp),
    ) {
        TableRow("SEGMENT", "PLANNED", "RAN", "TARGET", "STATUS", header = true)
        report.segments.forEach { segment ->
            HorizontalDivider(color = RuleColor)
            TableRow(
                name = segment.segment.name.toTitleCase(),
                planned = formatWorkoutClock(segment.segment.durationSeconds),
                done = if (segment.outcome == SegmentOutcome.SKIPPED && segment.activeSeconds == 0) {
                    "--"
                } else {
                    formatWorkoutClock(segment.activeSeconds)
                },
                target = "${formatSpeed(segment.segment.targetSpeed)} MPH · ${formatIncline(segment.segment.targetIncline)}%",
                status = outcomeLabel(segment.outcome),
                statusColor = when (segment.outcome) {
                    SegmentOutcome.COMPLETED -> Green
                    SegmentOutcome.SKIPPED, SegmentOutcome.ENDED_HERE -> Amber
                    SegmentOutcome.NOT_REACHED -> MutedText
                },
            )
        }
    }
}

@Composable
private fun TableRow(
    name: String,
    planned: String,
    done: String,
    target: String,
    status: String,
    header: Boolean = false,
    statusColor: Color = MutedText,
) {
    val end = Modifier.wrapContentWidth(Alignment.End)
    Row(
        modifier = Modifier.fillMaxWidth().heightIn(min = 38.dp).padding(horizontal = 14.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (header) {
            ConsoleLabel(name, Modifier.weight(1.3f))
            ConsoleLabel(planned, Modifier.weight(0.9f).then(end))
            ConsoleLabel(done, Modifier.weight(0.8f).then(end))
            ConsoleLabel(target, Modifier.weight(1.5f).then(end))
            ConsoleLabel(status, Modifier.weight(1.2f).then(end))
        } else {
            TableCell(name, Modifier.weight(1.3f), PrimaryText, FontWeight.Medium)
            TableCell(planned, Modifier.weight(0.9f).then(end))
            TableCell(done, Modifier.weight(0.8f).then(end))
            TableCell(target, Modifier.weight(1.5f).then(end))
            TableCell(status, Modifier.weight(1.2f).then(end), statusColor, FontWeight.Medium, 13.sp)
        }
    }
}

@Composable
private fun TableCell(
    text: String,
    modifier: Modifier,
    color: Color = SecondaryText,
    weight: FontWeight = FontWeight.Normal,
    size: TextUnit = 15.sp,
) {
    Text(text, modifier, color, size, fontWeight = weight, maxLines = 1, overflow = TextOverflow.Ellipsis)
}

private fun outcomeLabel(outcome: SegmentOutcome): String = when (outcome) {
    SegmentOutcome.COMPLETED -> "COMPLETED"
    SegmentOutcome.SKIPPED -> "SKIPPED"
    SegmentOutcome.ENDED_HERE -> "ENDED HERE"
    SegmentOutcome.NOT_REACHED -> "NOT REACHED"
}

private fun barsDescription(report: WorkoutReport): String =
    report.segments.joinToString(prefix = "Segment results: ") { segment: SegmentReport ->
        "${segment.segment.name} ${outcomeLabel(segment.outcome).lowercase(Locale.US)}"
    }

@Composable
private fun CoachInsightCard(
    insight: WorkoutCoachingInsight,
    selectedFeeling: PostWorkoutFeeling?,
    onSelectFeeling: (PostWorkoutFeeling) -> Unit,
    onOpenNextProgram: ((ProgramId) -> Unit)?,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .liveSurface()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = insight.headline,
                color = Sky,
                fontSize = 18.sp,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 0.5.sp,
            )
            if (insight.suggestFitnessRetest) {
                Text(
                    text = "RETEST RECOMMENDED",
                    color = ConsoleCanvas,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier
                        .background(Sky, ControlShape)
                        .padding(horizontal = 8.dp, vertical = 3.dp),
                )
            }
        }
        Text(
            text = insight.recommendation,
            color = PrimaryText,
            fontSize = 16.sp,
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                ConsoleLabel("HOW DID THAT FEEL?")
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    PostWorkoutFeeling.entries.forEach { feeling ->
                        ConsoleChoiceButton(
                            label = feeling.optionLabel(),
                            selected = selectedFeeling == feeling,
                            description = "Feeling ${feeling.label}",
                            modifier = Modifier.weight(1f),
                            onClick = { onSelectFeeling(feeling) },
                        )
                    }
                }
            }
            Column(
                modifier = Modifier
                    .weight(1f)
                    .liveSurface(CarbonHigh, ControlRule, ControlShape)
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                ConsoleLabel("RECOMMENDED NEXT")
                Text(
                    text = insight.nextProgram.title,
                    color = Sky,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    text = insight.nextProgram.reason,
                    color = SecondaryText,
                    fontSize = 15.sp,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                if (onOpenNextProgram != null) {
                    ConsoleButton(
                        label = "Try ${insight.nextProgram.title.toTitleCase()}",
                        onClick = { onOpenNextProgram(insight.nextProgram.programId) },
                        modifier = Modifier.fillMaxWidth().heightIn(min = 50.dp),
                        style = ConsoleButtonStyle.PRIMARY,
                    )
                }
            }
        }
    }
}
