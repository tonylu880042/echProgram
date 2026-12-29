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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.echelon.console.domain.FitnessIntensityAdvisor
import com.echelon.console.domain.FitnessSettingsSuggestion
import com.echelon.console.domain.InclineTenths
import com.echelon.console.domain.PlanField
import com.echelon.console.domain.PlanFocus
import com.echelon.console.domain.PlanIntensity
import com.echelon.console.domain.PlanSettings
import com.echelon.console.domain.PlanValidationError
import com.echelon.console.domain.ProgramDetail
import com.echelon.console.domain.ProgramSegmentSummary
import com.echelon.console.domain.SpeedTenths
import java.util.Locale
import kotlin.math.max

private val PersonalizationError = Color(0xFFFF6B6B)

@Composable
fun ProgramPersonalizationScreen(
    state: ProgramSetupUiState.Personalizing,
    onAction: (ProgramSetupAction) -> Unit,
    onBack: () -> Unit,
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
                        PersonalizationHeading(
                            detail = state.detail,
                            settings = state.settings,
                            fitnessSuggestion = state.fitnessSuggestion,
                            onAction = onAction,
                            isWideLandscape = true,
                        )
                        Row(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalAlignment = Alignment.Top,
                        ) {
                            PersonalizationControls(
                                state = state,
                                onAction = onAction,
                                compactLandscape = true,
                                modifier = Modifier
                                    .weight(1.3f)
                                    .fillMaxHeight()
                                    .verticalScroll(rememberScrollState()),
                            )
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight(),
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                PersonalizationPreview(
                                    detail = state.detail,
                                    settings = state.settings,
                                    fitnessSuggestion = state.fitnessSuggestion,
                                    fillHeight = true,
                                    modifier = Modifier.weight(1f),
                                )
                                PersonalizationStartButton(
                                    onClick = { onAction(ProgramSetupAction.StartCustomized) },
                                )
                            }
                        }
                    }
                }
            } else {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    PersonalizationHeading(
                        detail = state.detail,
                        settings = state.settings,
                        fitnessSuggestion = state.fitnessSuggestion,
                        onAction = onAction,
                        isWideLandscape = false,
                    )
                    PersonalizationControls(
                        state = state,
                        onAction = onAction,
                        compactLandscape = false,
                    )
                    PersonalizationPreview(
                        detail = state.detail,
                        settings = state.settings,
                        fitnessSuggestion = state.fitnessSuggestion,
                    )
                    PersonalizationStartButton(onClick = { onAction(ProgramSetupAction.StartCustomized) })
                }
            }
        }
    }
}

@Composable
private fun PersonalizationHeading(
    detail: ProgramDetail,
    settings: PlanSettings,
    fitnessSuggestion: FitnessSettingsSuggestion?,
    onAction: (ProgramSetupAction) -> Unit,
    isWideLandscape: Boolean,
) {
    if (isWideLandscape) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Top,
        ) {
            HeadingCopy(detail = detail, fitnessSuggestion = fitnessSuggestion)
            AdaptToYouControl(
                settings = settings,
                fitnessSuggestion = fitnessSuggestion,
                onAction = onAction,
            )
        }
    } else {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            HeadingCopy(detail = detail, fitnessSuggestion = fitnessSuggestion)
            AdaptToYouControl(
                settings = settings,
                fitnessSuggestion = fitnessSuggestion,
                onAction = onAction,
            )
        }
    }
}

@Composable
private fun HeadingCopy(
    detail: ProgramDetail,
    fitnessSuggestion: FitnessSettingsSuggestion?,
) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "MAKE IT YOURS",
                color = PrimaryText,
                fontSize = 22.sp,
                fontWeight = FontWeight.Bold,
            )
            Text(text = detail.title, color = Cyan, fontSize = 16.sp, fontWeight = FontWeight.Bold)
            Text(text = detail.promise, color = MutedText, fontSize = 15.sp)
        }
        if (fitnessSuggestion != null) {
            Text(
                text = "PREFILLED FROM ${fitnessSuggestion.summaryLabel} — ${fitnessSuggestion.guidanceMessage}",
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
private fun AdaptToYouControl(
    settings: PlanSettings,
    fitnessSuggestion: FitnessSettingsSuggestion?,
    onAction: (ProgramSetupAction) -> Unit,
) {
    val click = clickSound()
    val statusText = when {
        settings.adaptToYou && fitnessSuggestion != null ->
            "Auto-scaling to Fit Level ${fitnessSuggestion.profile.fitLevel}"
        settings.adaptToYou ->
            "No fitness test yet — using manual caps"
        else ->
            "Fixed targets (capped to your max limits)"
    }
    Column(
        modifier = Modifier
            .heightIn(min = 64.dp)
            .background(CarbonLow, RoundedCornerShape(4.dp))
            .border(width = 1.dp, color = RuleColor, shape = RoundedCornerShape(4.dp))
            .consoleClickable { onAction(ProgramSetupAction.SetAdaptToYou(!settings.adaptToYou)) }
            .semantics {
                role = Role.Switch
                contentDescription = "Adapt to You"
            }
            .padding(horizontal = 12.dp, vertical = 6.dp),
        verticalArrangement = Arrangement.Center,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = "ADAPT TO YOU",
                color = MutedText,
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
            )
            Switch(
                checked = settings.adaptToYou,
                onCheckedChange = { checked ->
                    click()
                    onAction(ProgramSetupAction.SetAdaptToYou(checked))
                },
                modifier = Modifier.clearAndSetSemantics { },
            )
            Text(
                text = if (settings.adaptToYou) "ON" else "OFF",
                color = if (settings.adaptToYou) Cyan else MutedText,
                fontFamily = FontFamily.Monospace,
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
            )
        }
        Text(
            text = statusText,
            color = if (settings.adaptToYou && fitnessSuggestion != null) Cyan else MutedText,
            fontSize = 12.sp,
        )
    }
}

@Composable
private fun PersonalizationControls(
    state: ProgramSetupUiState.Personalizing,
    onAction: (ProgramSetupAction) -> Unit,
    compactLandscape: Boolean,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(10.dp)) {
        DurationOptionsCard(
            detail = state.detail,
            settings = state.settings,
            onAction = onAction,
            error = state.fieldErrors.firstOrNull { it.field == PlanField.DURATION },
        )
        IntensityCard(settings = state.settings, onAction = onAction)
        if (compactLandscape) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                StepperCard(
                    label = "MAX SPEED (MPH)",
                    value = state.settings.maxSpeed.asDecimal(),
                    decrementDescription = "Decrease max speed",
                    incrementDescription = "Increase max speed",
                    onDecrement = {
                        onAction(ProgramSetupAction.SetMaxSpeed(SpeedTenths(state.settings.maxSpeed.value - 5)))
                    },
                    onIncrement = {
                        onAction(ProgramSetupAction.SetMaxSpeed(SpeedTenths(state.settings.maxSpeed.value + 5)))
                    },
                    error = state.fieldErrors.firstOrNull { it.field == PlanField.MAX_SPEED },
                    modifier = Modifier.weight(1f),
                )
                StepperCard(
                    label = "MAX INCLINE (%)",
                    value = state.settings.maxIncline.asDecimal(),
                    decrementDescription = "Decrease max incline",
                    incrementDescription = "Increase max incline",
                    onDecrement = {
                        onAction(ProgramSetupAction.SetMaxIncline(InclineTenths(state.settings.maxIncline.value - 10)))
                    },
                    onIncrement = {
                        onAction(ProgramSetupAction.SetMaxIncline(InclineTenths(state.settings.maxIncline.value + 10)))
                    },
                    error = state.fieldErrors.firstOrNull { it.field == PlanField.MAX_INCLINE },
                    modifier = Modifier.weight(1f),
                )
            }
        } else {
            StepperCard(
                label = "MAX SPEED (MPH)",
                value = state.settings.maxSpeed.asDecimal(),
                decrementDescription = "Decrease max speed",
                incrementDescription = "Increase max speed",
                onDecrement = {
                    onAction(ProgramSetupAction.SetMaxSpeed(SpeedTenths(state.settings.maxSpeed.value - 5)))
                },
                onIncrement = {
                    onAction(ProgramSetupAction.SetMaxSpeed(SpeedTenths(state.settings.maxSpeed.value + 5)))
                },
                error = state.fieldErrors.firstOrNull { it.field == PlanField.MAX_SPEED },
            )
            StepperCard(
                label = "MAX INCLINE (%)",
                value = state.settings.maxIncline.asDecimal(),
                decrementDescription = "Decrease max incline",
                incrementDescription = "Increase max incline",
                onDecrement = {
                    onAction(ProgramSetupAction.SetMaxIncline(InclineTenths(state.settings.maxIncline.value - 10)))
                },
                onIncrement = {
                    onAction(ProgramSetupAction.SetMaxIncline(InclineTenths(state.settings.maxIncline.value + 10)))
                },
                error = state.fieldErrors.firstOrNull { it.field == PlanField.MAX_INCLINE },
            )
        }
        FocusCard(
            settings = state.settings,
            onAction = onAction,
            horizontal = compactLandscape,
        )
    }
}

@Composable
private fun DurationOptionsCard(
    detail: ProgramDetail,
    settings: PlanSettings,
    onAction: (ProgramSetupAction) -> Unit,
    error: PlanValidationError?,
) {
    SettingCard(label = "DURATION (MIN)", error = error) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            detail.supportedDurations.forEach { duration ->
                OptionButton(
                    label = "${duration.value} MIN",
                    selected = settings.duration == duration,
                    description = "Select duration ${duration.value} minutes",
                    modifier = Modifier.weight(1f),
                    onClick = { onAction(ProgramSetupAction.SetDuration(duration)) },
                )
            }
        }
    }
}

@Composable
private fun StepperCard(
    label: String,
    value: String,
    decrementDescription: String,
    incrementDescription: String,
    onDecrement: () -> Unit,
    onIncrement: () -> Unit,
    error: PlanValidationError?,
    modifier: Modifier = Modifier,
) {
    SettingCard(label = label, error = error, modifier = modifier) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            StepperButton(description = decrementDescription, symbol = "−", onClick = onDecrement)
            Text(
                text = value,
                color = Cyan,
                fontFamily = FontFamily.Monospace,
                fontSize = 26.sp,
                fontWeight = FontWeight.SemiBold,
            )
            StepperButton(description = incrementDescription, symbol = "+", onClick = onIncrement)
        }
    }
}

@Composable
private fun IntensityCard(
    settings: PlanSettings,
    onAction: (ProgramSetupAction) -> Unit,
) {
    SettingCard(label = "TARGET INTENSITY") {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            PlanIntensity.entries.forEach { intensity ->
                OptionButton(
                    label = intensity.label(),
                    selected = settings.intensity == intensity,
                    description = "Select intensity ${intensity.label()}",
                    modifier = Modifier.weight(1f),
                    onClick = { onAction(ProgramSetupAction.SetIntensity(intensity)) },
                )
            }
        }
    }
}

@Composable
private fun FocusCard(
    settings: PlanSettings,
    onAction: (ProgramSetupAction) -> Unit,
    horizontal: Boolean = false,
) {
    SettingCard(label = "FOCUS") {
        if (horizontal) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                PlanFocus.entries.forEach { focus ->
                    OptionButton(
                        label = focus.label(),
                        selected = settings.focus == focus,
                        description = "Select focus ${focus.label()}",
                        modifier = Modifier.weight(1f),
                        onClick = { onAction(ProgramSetupAction.SetFocus(focus)) },
                    )
                }
            }
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                PlanFocus.entries.forEach { focus ->
                    OptionButton(
                        label = focus.label(),
                        selected = settings.focus == focus,
                        description = "Select focus ${focus.label()}",
                        modifier = Modifier.fillMaxWidth(),
                        onClick = { onAction(ProgramSetupAction.SetFocus(focus)) },
                    )
                }
            }
        }
    }
}

@Composable
private fun SettingCard(
    label: String,
    error: PlanValidationError? = null,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(4.dp),
        border = BorderStroke(1.dp, RuleColor),
        colors = CardDefaults.cardColors(containerColor = CarbonLow),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(text = label, color = MutedText, fontSize = 14.sp, fontWeight = FontWeight.Bold)
            content()
            error?.let {
                Text(text = it.asMessage(), color = PersonalizationError, fontSize = 14.sp)
            }
        }
    }
}

@Composable
private fun StepperButton(
    description: String,
    symbol: String,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .size(48.dp)
            .background(CarbonHigh, RoundedCornerShape(4.dp))
            .border(width = 1.dp, color = RuleColor, shape = RoundedCornerShape(4.dp))
            .consoleClickable(onClick = onClick)
            .semantics {
                role = Role.Button
                contentDescription = description
            },
        contentAlignment = Alignment.Center,
    ) {
        Text(text = symbol, color = PrimaryText, fontSize = 24.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun OptionButton(
    label: String,
    selected: Boolean,
    description: String,
    modifier: Modifier,
    onClick: () -> Unit,
) {
    Box(
        modifier = modifier
            .heightIn(min = 48.dp)
            .background(if (selected) Cyan else CarbonHigh, RoundedCornerShape(4.dp))
            .border(width = 1.dp, color = if (selected) Cyan else RuleColor, shape = RoundedCornerShape(4.dp))
            .consoleClickable(onClick = onClick)
            .semantics {
                role = Role.Button
                contentDescription = description
            },
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            color = if (selected) ConsoleCanvas else PrimaryText,
            fontSize = 14.sp,
            fontWeight = FontWeight.Bold,
        )
    }
}

@Composable
private fun PersonalizationPreview(
    detail: ProgramDetail,
    settings: PlanSettings,
    fitnessSuggestion: FitnessSettingsSuggestion? = null,
    fillHeight: Boolean = false,
    modifier: Modifier = Modifier,
) {
    val projectedSegments = FitnessIntensityAdvisor.projectProfileSegments(
        segments = detail.profile,
        settings = settings,
        profile = fitnessSuggestion?.profile,
        nowEpochMillis = System.currentTimeMillis(),
    )
    val speedMin = projectedSegments.minOfOrNull { it.speed.value } ?: detail.speedRange.min.value
    val speedMax = projectedSegments.maxOfOrNull { it.speed.value } ?: detail.speedRange.max.value
    val inclineMin = projectedSegments.minOfOrNull { it.incline.value } ?: detail.inclineRange.min.value
    val inclineMax = projectedSegments.maxOfOrNull { it.incline.value } ?: detail.inclineRange.max.value

    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(4.dp),
        border = BorderStroke(1.dp, RuleColor),
        colors = CardDefaults.cardColors(containerColor = CarbonLow),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(ConsoleCanvas)
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "PROJECTED TRAJECTORY",
                    color = MutedText,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    text = "${SpeedTenths(speedMin).asDecimal()}–${SpeedTenths(speedMax).asDecimal()} MPH · " +
                        "${InclineTenths(inclineMin).asDecimal()}–${InclineTenths(inclineMax).asDecimal()}%",
                    color = Cyan,
                    fontFamily = FontFamily.Monospace,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                )
            }
            Box(
                modifier = if (fillHeight) {
                    Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .padding(12.dp)
                        .semantics { contentDescription = "Projected trajectory profile" }
                } else {
                    Modifier
                        .fillMaxWidth()
                        .height(220.dp)
                        .padding(16.dp)
                        .semantics { contentDescription = "Projected trajectory profile" }
                },
            ) {
                ProjectedTrajectoryCanvas(
                    baseline = detail.profile,
                    projected = projectedSegments,
                    scaleMaxSpeed = max(
                        1f,
                        maxOf(
                            detail.speedRange.max.value,
                            settings.maxSpeed.value,
                            speedMax,
                        ).toFloat(),
                    ),
                )
            }
            SelectedConfiguration(settings = settings)
        }
    }
}

@Composable
private fun ProjectedTrajectoryCanvas(
    baseline: List<ProgramSegmentSummary>,
    projected: List<ProgramSegmentSummary>,
    scaleMaxSpeed: Float,
) {
    Canvas(
        modifier = Modifier
            .fillMaxSize()
            .semantics { contentDescription = "Projected trajectory canvas" },
    ) {
        val canvasWidth = size.width
        val canvasHeight = size.height
        fun toOffsets(segments: List<ProgramSegmentSummary>): List<Offset> = segments.mapIndexed { index, segment ->
            val x = if (segments.size <= 1) 0f else canvasWidth * index / (segments.lastIndex)
            val y = canvasHeight * (1f - (segment.speed.value / scaleMaxSpeed).coerceIn(0.08f, 1f))
            Offset(x, y)
        }

        val baselinePoints = toOffsets(baseline)
        baselinePoints.zipWithNext().forEach { (start, end) ->
            drawLine(
                color = MutedText.copy(alpha = 0.30f),
                start = start,
                end = end,
                strokeWidth = 2.dp.toPx(),
                cap = StrokeCap.Round,
            )
        }

        val projectedPoints = toOffsets(projected)
        projectedPoints.zipWithNext().forEach { (start, end) ->
            drawLine(
                color = Cyan,
                start = start,
                end = end,
                strokeWidth = 3.dp.toPx(),
                cap = StrokeCap.Round,
            )
        }
    }
}

@Composable
private fun SelectedConfiguration(settings: PlanSettings) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(ConsoleCanvas)
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        Text(text = "SELECTED CONFIGURATION", color = MutedText, fontSize = 13.sp, fontWeight = FontWeight.Bold)
        ConfigurationRow("DURATION", "${settings.duration.value} MIN")
        ConfigurationRow("INTENSITY", settings.intensity.label())
        ConfigurationRow("MAX SPEED", "${settings.maxSpeed.asDecimal()} MPH")
        ConfigurationRow("MAX INCLINE", "${settings.maxIncline.asDecimal()}%")
        ConfigurationRow("FOCUS", settings.focus.label())
        ConfigurationRow("ADAPT TO YOU", if (settings.adaptToYou) "ON" else "OFF")
    }
}

@Composable
private fun ConfigurationRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(text = label, color = MutedText, fontSize = 14.sp)
        Text(text = value, color = PrimaryText, fontFamily = FontFamily.Monospace, fontSize = 15.sp)
    }
}

@Composable
private fun PersonalizationStartButton(onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .background(Cyan, RoundedCornerShape(4.dp))
            .consoleClickable(onClick = onClick)
            .semantics {
                role = Role.Button
                contentDescription = "START WORKOUT"
            },
        contentAlignment = Alignment.Center,
    ) {
        Text(text = "START WORKOUT", color = ConsoleCanvas, fontSize = 15.sp, fontWeight = FontWeight.Bold)
    }
}

private fun PlanIntensity.label(): String = when (this) {
    PlanIntensity.LOW -> "LOW"
    PlanIntensity.MEDIUM -> "MEDIUM"
    PlanIntensity.HIGH -> "HIGH"
}

private fun PlanFocus.label(): String = when (this) {
    PlanFocus.MORE_INCLINE -> "MORE INCLINE"
    PlanFocus.BALANCED -> "BALANCED"
    PlanFocus.MORE_SPEED -> "MORE SPEED"
}

private fun PlanValidationError.asMessage(): String = when (this) {
    is PlanValidationError.DurationOutOfRange ->
        "Duration must be between ${limits.min.value} and ${limits.max.value} min."
    is PlanValidationError.DurationStepMismatch ->
        "Duration must use ${limits.step.value} min steps."
    is PlanValidationError.DurationNotSupported ->
        "Select one of: ${supportedDurations.joinToString { "${it.value} min" }}."
    is PlanValidationError.MaxSpeedOutOfRange ->
        "Speed must be between ${limits.min.asDecimal()} and ${limits.max.asDecimal()} MPH."
    is PlanValidationError.MaxInclineOutOfRange ->
        "Incline must be between ${limits.min.asDecimal()} and ${limits.max.asDecimal()}%."
}

private fun SpeedTenths.asDecimal(): String = String.format(Locale.US, "%.1f", value / 10f)

private fun InclineTenths.asDecimal(): String = String.format(Locale.US, "%.1f", value / 10f)
