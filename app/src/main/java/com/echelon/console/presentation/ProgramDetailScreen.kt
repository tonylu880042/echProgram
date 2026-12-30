package com.echelon.console.presentation

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.echelon.console.domain.DurationMinutes
import com.echelon.console.domain.FitnessSettingsSuggestion
import com.echelon.console.domain.ProgramDetail
import com.echelon.console.domain.ProgramSegmentSummary
import java.util.Locale
import kotlin.math.max

@Composable
fun ProgramDetailScreen(
    detail: ProgramDetail,
    onBack: () -> Unit,
    onMakeItYours: () -> Unit,
    onStartDefault: () -> Unit,
    fitnessSuggestion: FitnessSettingsSuggestion? = null,
) {
    ConsoleScaffold(
        onBack = onBack,
        title = detail.title,
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .padding(start = 20.dp, top = 14.dp, end = 20.dp, bottom = 20.dp),
        ) {
            val viewportHeight = maxHeight
            val isWideLandscape = maxWidth >= 920.dp && viewportHeight >= 560.dp
            if (isWideLandscape) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState()),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(viewportHeight),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        ProgramDetailHeading(detail = detail, fitnessSuggestion = fitnessSuggestion)
                        ProgramDetailBody(
                            detail = detail,
                            isWideLandscape = true,
                            onMakeItYours = onMakeItYours,
                            onStartDefault = onStartDefault,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            } else {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    ProgramDetailHeading(detail = detail, fitnessSuggestion = fitnessSuggestion)
                    ProgramDetailBody(
                        detail = detail,
                        isWideLandscape = false,
                        onMakeItYours = onMakeItYours,
                        onStartDefault = onStartDefault,
                    )
                }
            }
        }
    }
}

@Composable
private fun ProgramDetailHeading(
    detail: ProgramDetail,
    fitnessSuggestion: FitnessSettingsSuggestion?,
) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(text = detail.promise, color = PrimaryText, fontSize = 16.sp)
        if (fitnessSuggestion != null) {
            Text(
                text = "FITNESS ASSESSMENT: ${fitnessSuggestion.summaryLabel} — ${fitnessSuggestion.guidanceMessage}",
                color = Sky,
                fontSize = 14.sp,
                fontWeight = FontWeight.Medium,
            )
        } else {
            Text(
                text = "Tip: Complete a 6–10 min Fitness Assessment to auto-tailor speed and incline to your level.",
                color = MutedText,
                fontSize = 14.sp,
            )
        }
        ProgramPreviewNotice(previewMode = detail.previewMode)
    }
}

@Composable
private fun ProgramDetailBody(
    detail: ProgramDetail,
    isWideLandscape: Boolean,
    onMakeItYours: () -> Unit,
    onStartDefault: () -> Unit,
    modifier: Modifier = Modifier,
) {
    if (isWideLandscape) {
        Row(
            modifier = modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            verticalAlignment = Alignment.Top,
        ) {
            Column(
                modifier = Modifier
                    .weight(1.85f)
                    .fillMaxHeight(),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                DetailMetrics(detail = detail)
                IntensityProfile(
                    detail = detail,
                    modifier = Modifier.weight(1f),
                    fillHeight = true,
                )
            }
            Column(
                modifier = Modifier
                    .weight(1.15f)
                    .fillMaxHeight(),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                SegmentBreakdown(
                    segments = detail.profile,
                    modifier = Modifier.weight(1f),
                    scrollable = true,
                )
                DetailActions(
                    onMakeItYours = onMakeItYours,
                    onStartDefault = onStartDefault,
                )
            }
        }
    } else {
        Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(12.dp)) {
            DetailMetrics(detail = detail)
            IntensityProfile(detail = detail, modifier = Modifier.heightIn(min = 260.dp))
            SegmentBreakdown(detail.profile)
            DetailActions(
                onMakeItYours = onMakeItYours,
                onStartDefault = onStartDefault,
            )
        }
    }
}

@Composable
private fun DetailMetrics(detail: ProgramDetail) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        DetailMetric(
            label = "TOTAL DURATION",
            value = detail.defaultDuration.asClock(),
            modifier = Modifier.weight(1f),
        )
        DetailMetric(
            label = "SPEED RANGE (MPH)",
            value = "${detail.speedRange.min.oneDecimal()} – ${detail.speedRange.max.oneDecimal()}",
            modifier = Modifier.weight(1f),
        )
        DetailMetric(
            label = "INCLINE RANGE (%)",
            value = "${detail.inclineRange.min.oneDecimal()} – ${detail.inclineRange.max.oneDecimal()}",
            modifier = Modifier.weight(1f),
        )
    }
}

@Composable
private fun DetailMetric(
    label: String,
    value: String,
    modifier: Modifier,
) {
    Card(
        modifier = modifier.heightIn(min = 84.dp),
        shape = CardShape,
        border = BorderStroke(1.dp, RuleColor),
        colors = CardDefaults.cardColors(containerColor = CarbonLow),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            ConsoleLabel(label)
            Text(
                text = value,
                color = Sky,
                fontSize = 28.sp,
                fontWeight = FontWeight.Bold,
            )
        }
    }
}

@Composable
private fun IntensityProfile(
    detail: ProgramDetail,
    modifier: Modifier = Modifier,
    fillHeight: Boolean = false,
) {
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = CardShape,
        border = BorderStroke(1.dp, RuleColor),
        colors = CardDefaults.cardColors(containerColor = CarbonLow),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            ConsoleLabel("INTENSITY PROFILE", Modifier.padding(start = 16.dp, top = 16.dp, end = 16.dp))
            Box(
                modifier = if (fillHeight) {
                    Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .padding(horizontal = 16.dp, vertical = 12.dp)
                        .semantics { contentDescription = "Intensity profile chart" }
                } else {
                    Modifier
                        .fillMaxWidth()
                        .height(252.dp)
                        .padding(horizontal = 16.dp, vertical = 12.dp)
                        .semantics { contentDescription = "Intensity profile chart" }
                },
            ) {
                IntensityProfileCanvas(detail = detail)
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(text = "0:00", color = MutedText, fontSize = 13.sp)
                Text(
                    text = detail.defaultDuration.asHalfClock(),
                    color = MutedText,
                    fontSize = 13.sp,
                )
                Text(
                    text = detail.defaultDuration.asClock(),
                    color = MutedText,
                    fontSize = 13.sp,
                )
            }
        }
    }
}

@Composable
private fun IntensityProfileCanvas(detail: ProgramDetail) {
    val clock = rememberBarClock()
    Canvas(modifier = Modifier.fillMaxSize()) {
        val maxSpeed = max(1f, detail.speedRange.max.value.toFloat())
        val count = max(1, detail.profile.size)
        val slotWidth = size.width / count
        detail.profile.forEachIndexed { index, segment ->
            val heightRatio = (segment.speed.value / maxSpeed).coerceIn(0.08f, 1f)
            val barHeight = size.height * heightRatio * barGrowth(clock.value, index)
            val barWidth = (slotWidth * 0.7f).coerceAtLeast(8.dp.toPx())
            val x = index * slotWidth + (slotWidth - barWidth) / 2f
            drawRoundRect(
                color = if (heightRatio > 0.7f) Blue else BarFill,
                topLeft = Offset(x, size.height - barHeight),
                size = Size(barWidth, barHeight),
                cornerRadius = androidx.compose.ui.geometry.CornerRadius(4.dp.toPx()),
                style = Fill,
            )
        }
    }
}

@Composable
private fun SegmentBreakdown(
    segments: List<ProgramSegmentSummary>,
    modifier: Modifier = Modifier,
    scrollable: Boolean = false,
) {
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = CardShape,
        border = BorderStroke(1.dp, RuleColor),
        colors = CardDefaults.cardColors(containerColor = CarbonLow),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            ConsoleLabel("SEGMENT BREAKDOWN", Modifier.padding(start = 24.dp, top = 14.dp, end = 24.dp))
            Row(modifier = Modifier.padding(start = 24.dp, top = 12.dp, end = 24.dp, bottom = 8.dp)) {
                ConsoleLabel("PHASE", Modifier.weight(PHASE_WEIGHT))
                ConsoleLabel("TIME", Modifier.weight(TIME_WEIGHT))
                ConsoleLabel("TARGET", Modifier.weight(TARGET_WEIGHT).wrapContentWidth(Alignment.End))
            }
            Column(
                modifier = if (scrollable) {
                    Modifier
                        .weight(1f)
                        .verticalScroll(rememberScrollState())
                } else {
                    Modifier.fillMaxWidth()
                },
            ) {
                segments.forEach { segment ->
                    HorizontalDivider(Modifier.padding(horizontal = 10.dp), color = RuleColor)
                    SegmentRow(segment)
                }
            }
        }
    }
}

@Composable
private fun SegmentRow(segment: ProgramSegmentSummary) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 36.dp)
            .padding(horizontal = 24.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = segment.name,
            modifier = Modifier.weight(PHASE_WEIGHT),
            color = PrimaryText,
            fontSize = 15.sp,
            fontWeight = FontWeight.Medium,
        )
        Text(
            text = segment.duration.asClock(),
            modifier = Modifier.weight(TIME_WEIGHT),
            color = SecondaryText,
            fontSize = 15.sp,
        )
        Text(
            text = targetText(segment.speed, segment.incline),
            modifier = Modifier.weight(TARGET_WEIGHT),
            color = Sky,
            fontSize = 15.sp,
            fontWeight = FontWeight.Medium,
            textAlign = TextAlign.End,
        )
    }
}

private const val PHASE_WEIGHT = 1.25f
private const val TIME_WEIGHT = 0.5f
private const val TARGET_WEIGHT = 1.1f

@Composable
private fun DetailActions(
    onMakeItYours: () -> Unit,
    onStartDefault: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        ConsoleButton(
            label = "Start Workout",
            onClick = onStartDefault,
            modifier = Modifier.fillMaxWidth().heightIn(min = 84.dp),
            style = ConsoleButtonStyle.PRIMARY,
            size = ConsoleButtonSize.LARGE,
            icon = ConsoleIcon.PLAY,
        )
        ConsoleButton(
            label = "Make It Yours",
            onClick = onMakeItYours,
            modifier = Modifier.fillMaxWidth(),
            size = ConsoleButtonSize.MEDIUM,
            icon = ConsoleIcon.TUNE,
        )
    }
}

private fun DurationMinutes.asClock(): String = String.format(Locale.US, "%d:%02d", value, 0)

private fun DurationMinutes.asHalfClock(): String {
    val totalSeconds = value * 60 / 2
    return String.format(Locale.US, "%d:%02d", totalSeconds / 60, totalSeconds % 60)
}
