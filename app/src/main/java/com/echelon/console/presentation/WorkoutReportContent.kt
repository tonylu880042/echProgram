package com.echelon.console.presentation

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.echelon.console.domain.EffortLevel
import com.echelon.console.domain.ProgramPreviewMode
import com.echelon.console.domain.SegmentOutcome
import com.echelon.console.domain.SegmentReport
import com.echelon.console.domain.WorkoutReport
import java.util.Locale
import kotlin.math.roundToInt

internal const val REPORT_ESTIMATE_CAVEAT =
    "* Estimated from the on-screen targets, not measured by the treadmill."

private val TileShape = RoundedCornerShape(6.dp)
private val BarShape = RoundedCornerShape(topStart = 3.dp, topEnd = 3.dp)
private val ReportBarArea = 150.dp

/** Screen 7: the measured session time first, target-based estimates marked, then the segment record. */
@Composable
internal fun WorkoutReportContent(
    title: String,
    summary: LiveWorkoutSummary,
    onDone: () -> Unit,
) {
    val report = summary.report
    Column(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            ReportBody(title, summary, report)
        }
        // DONE stays pinned below the scroll area so it is reachable at any font scale.
        LiveWorkoutActionButton(
            label = "DONE",
            onClick = onDone,
            modifier = Modifier
                .padding(horizontal = 24.dp, vertical = 16.dp)
                .widthIn(min = 200.dp),
        )
    }
}

@Composable
private fun ReportBody(title: String, summary: LiveWorkoutSummary, report: WorkoutReport?) {
    Column {
        Text(text = title, color = Cyan, fontSize = 16.sp, fontWeight = FontWeight.Bold)
        Text(text = summary.programTitle, color = PrimaryText, fontSize = 30.sp, fontWeight = FontWeight.Bold)
        if (summary.previewMode != ProgramPreviewMode.FIXED_PROFILE_PREVIEW) {
            Text(text = summary.previewMode.disclosureMessage(), color = MutedText, fontSize = 13.sp)
        }
    }
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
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
        Text(text = REPORT_ESTIMATE_CAVEAT, color = MutedText, fontSize = 12.sp)
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            SegmentBars(report, Modifier.weight(1.1f))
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
            .weight(if (emphasis) 1.3f else 1f)
            .background(CarbonHigh, TileShape)
            .padding(horizontal = 16.dp, vertical = 12.dp),
    ) {
        Text(text = label, color = MutedText, fontSize = 11.sp, fontWeight = FontWeight.Bold)
        Text(
            text = value,
            color = if (emphasis) Cyan else PrimaryText,
            fontFamily = FontFamily.Monospace,
            fontSize = if (emphasis) 30.sp else 24.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
        )
        Text(text = detail.orEmpty(), color = MutedText, fontSize = 11.sp, fontWeight = FontWeight.Bold)
    }
}

/** Width follows planned time, height follows effort; only completed time is filled cyan. */
@Composable
private fun SegmentBars(report: WorkoutReport, modifier: Modifier) {
    Column(
        modifier = modifier
            .background(CarbonLow, TileShape)
            .padding(16.dp)
            .semantics { contentDescription = barsDescription(report) },
    ) {
        Text(text = "SEGMENTS", color = MutedText, fontSize = 11.sp, fontWeight = FontWeight.Bold)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 12.dp)
                .height(ReportBarArea),
            horizontalArrangement = Arrangement.spacedBy(3.dp),
            verticalAlignment = Alignment.Bottom,
        ) {
            report.segments.forEach { segment ->
                val level = segment.segment.effort?.level ?: EffortLevel.EASY.level
                val doneShare = segment.activeSeconds.toFloat() / segment.segment.durationSeconds
                Column(
                    modifier = Modifier
                        .weight(segment.segment.durationSeconds.toFloat())
                        .fillMaxHeight(level.toFloat() / EffortLevel.entries.size)
                        .background(LiveSecondaryFill, BarShape),
                    verticalArrangement = Arrangement.Bottom,
                ) {
                    if (doneShare > 0f) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .fillMaxHeight(doneShare.coerceIn(0f, 1f))
                                .background(Cyan),
                        )
                    }
                }
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            LegendSwatch(Cyan, "COMPLETED TIME")
            LegendSwatch(LiveSecondaryFill, "SKIPPED OR NOT RUN")
        }
    }
}

@Composable
private fun LegendSwatch(color: Color, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.padding(end = 6.dp).size(12.dp).background(color))
        Text(text = label, color = MutedText, fontSize = 10.sp)
    }
}

@Composable
private fun SegmentTable(report: WorkoutReport, modifier: Modifier) {
    Column(
        modifier = modifier
            .background(CarbonLow, TileShape)
            .padding(vertical = 8.dp),
    ) {
        TableRow("SEGMENT", "PLANNED", "RAN", "TARGET", "STATUS", header = true)
        report.segments.forEach { segment ->
            TableRow(
                name = segment.segment.name,
                planned = formatWorkoutClock(segment.segment.durationSeconds),
                done = formatWorkoutClock(segment.activeSeconds),
                target = "${formatSpeed(segment.segment.targetSpeed)} MPH · ${formatIncline(segment.segment.targetIncline)}%",
                status = outcomeLabel(segment.outcome),
                statusColor = if (segment.outcome == SegmentOutcome.COMPLETED) Cyan else MutedText,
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
    val size = if (header) 10.sp else 13.sp
    val color = if (header) MutedText else PrimaryText
    val family = if (header) FontFamily.Default else FontFamily.Monospace
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(name, Modifier.weight(1.3f), color, size, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(planned, Modifier.weight(0.8f), color, size, fontFamily = family)
        Text(done, Modifier.weight(0.8f), color, size, fontFamily = family)
        Text(target, Modifier.weight(1.6f), MutedText, size, fontFamily = family, maxLines = 1)
        Text(status, Modifier.weight(1.1f), if (header) MutedText else statusColor, size, fontWeight = FontWeight.Bold)
    }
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
