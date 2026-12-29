package com.echelon.console.presentation

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.echelon.console.domain.DurationMinutes
import com.echelon.console.domain.FitnessSettingsSuggestion
import com.echelon.console.domain.ProgramDetail
import com.echelon.console.domain.ProgramSegmentSummary
import com.echelon.console.domain.SpeedTenths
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
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 24.dp, vertical = 14.dp),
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
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            verticalAlignment = Alignment.Bottom,
        ) {
            Text(
                text = detail.title,
                color = PrimaryText,
                fontSize = 26.sp,
                fontWeight = FontWeight.Bold,
            )
            Text(
                text = detail.promise,
                color = MutedText,
                fontSize = 14.sp,
                modifier = Modifier.padding(bottom = 2.dp),
            )
        }
        if (fitnessSuggestion != null) {
            Text(
                text = "FITNESS ASSESSMENT: ${fitnessSuggestion.summaryLabel} — ${fitnessSuggestion.guidanceMessage}",
                color = Cyan,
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
            horizontalArrangement = Arrangement.spacedBy(12.dp),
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
                verticalArrangement = Arrangement.spacedBy(10.dp),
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
            value = "${detail.speedRange.min.asDecimal()} - ${detail.speedRange.max.asDecimal()}",
            modifier = Modifier.weight(1f),
        )
        DetailMetric(
            label = "INCLINE RANGE (%)",
            value = "${detail.inclineRange.min.asDecimal()} - ${detail.inclineRange.max.asDecimal()}",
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
        shape = RoundedCornerShape(4.dp),
        border = BorderStroke(1.dp, RuleColor),
        colors = CardDefaults.cardColors(containerColor = CarbonLow),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(
                text = label,
                color = MutedText,
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
            )
            Text(
                text = value,
                color = Cyan,
                fontFamily = FontFamily.Monospace,
                fontSize = if (label == "TOTAL DURATION") 30.sp else 24.sp,
                fontWeight = FontWeight.SemiBold,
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
        shape = RoundedCornerShape(4.dp),
        border = BorderStroke(1.dp, RuleColor),
        colors = CardDefaults.cardColors(containerColor = CarbonLow),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            Text(
                text = "INTENSITY PROFILE",
                modifier = Modifier
                    .fillMaxWidth()
                    .background(ConsoleCanvas)
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                color = MutedText,
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
            )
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
                    .background(ConsoleCanvas)
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(text = "0:00", color = MutedText, fontFamily = FontFamily.Monospace, fontSize = 13.sp)
                Text(
                    text = detail.defaultDuration.asHalfClock(),
                    color = MutedText,
                    fontFamily = FontFamily.Monospace,
                    fontSize = 13.sp,
                )
                Text(
                    text = detail.defaultDuration.asClock(),
                    color = MutedText,
                    fontFamily = FontFamily.Monospace,
                    fontSize = 13.sp,
                )
            }
        }
    }
}

@Composable
private fun IntensityProfileCanvas(detail: ProgramDetail) {
    Canvas(modifier = Modifier.fillMaxSize()) {
        val maxSpeed = max(1f, detail.speedRange.max.value.toFloat())
        val count = max(1, detail.profile.size)
        val slotWidth = size.width / count
        detail.profile.forEachIndexed { index, segment ->
            val heightRatio = (segment.speed.value / maxSpeed).coerceIn(0.08f, 1f)
            val barHeight = size.height * heightRatio
            val barWidth = (slotWidth * 0.7f).coerceAtLeast(8.dp.toPx())
            val x = index * slotWidth + (slotWidth - barWidth) / 2f
            drawRoundRect(
                color = if (heightRatio > 0.7f) Cyan else Cyan.copy(alpha = 0.62f),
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
        shape = RoundedCornerShape(4.dp),
        border = BorderStroke(1.dp, RuleColor),
        colors = CardDefaults.cardColors(containerColor = CarbonLow),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            Text(
                text = "SEGMENT BREAKDOWN",
                modifier = Modifier
                    .fillMaxWidth()
                    .background(ConsoleCanvas)
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                color = MutedText,
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(text = "PHASE", color = MutedText, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                Text(text = "TIME", color = MutedText, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                Text(text = "TARGET", color = MutedText, fontSize = 12.sp, fontWeight = FontWeight.Bold)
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
            .heightIn(min = 34.dp)
            .border(width = 1.dp, color = RuleColor)
            .padding(horizontal = 14.dp, vertical = 5.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = segment.name,
            modifier = Modifier.weight(1.4f),
            color = PrimaryText,
            fontSize = 15.sp,
        )
        Text(
            text = segment.duration.asClock(),
            modifier = Modifier.weight(0.6f),
            color = MutedText,
            fontFamily = FontFamily.Monospace,
            fontSize = 14.sp,
        )
        Text(
            text = "${segment.speed.asDecimal()} MPH / ${segment.incline.asDecimal()}%",
            modifier = Modifier.weight(1.2f),
            color = Cyan,
            fontFamily = FontFamily.Monospace,
            fontSize = 14.sp,
        )
    }
}

@Composable
private fun DetailActions(
    onMakeItYours: () -> Unit,
    onStartDefault: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(CarbonHigh, RoundedCornerShape(4.dp))
            .border(width = 1.dp, color = RuleColor, shape = RoundedCornerShape(4.dp))
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        ConsoleActionButton(
            label = "START WORKOUT",
            primary = true,
            onClick = onStartDefault,
        )
        ConsoleActionButton(
            label = "MAKE IT YOURS",
            primary = false,
            onClick = onMakeItYours,
        )
    }
}

@Composable
private fun ConsoleActionButton(
    label: String,
    primary: Boolean,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .background(
                color = if (primary) Cyan else Color.Transparent,
                shape = RoundedCornerShape(4.dp),
            )
            .border(width = 1.dp, color = if (primary) Cyan else RuleColor, shape = RoundedCornerShape(4.dp))
            .consoleClickable(onClick = onClick)
            .semantics {
                role = Role.Button
                contentDescription = label
            },
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            color = if (primary) ConsoleCanvas else PrimaryText,
            fontSize = 15.sp,
            fontWeight = FontWeight.Bold,
        )
    }
}

private fun DurationMinutes.asClock(): String = String.format(Locale.US, "%d:%02d", value, 0)

private fun DurationMinutes.asHalfClock(): String {
    val totalSeconds = value * 60 / 2
    return String.format(Locale.US, "%d:%02d", totalSeconds / 60, totalSeconds % 60)
}

private fun SpeedTenths.asDecimal(): String = String.format(Locale.US, "%.1f", value / 10f)

private fun com.echelon.console.domain.InclineTenths.asDecimal(): String =
    String.format(Locale.US, "%.1f", value / 10f)
