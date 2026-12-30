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
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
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
import kotlin.math.max

@Composable
fun ProgramPersonalizationScreen(
    state: ProgramSetupUiState.Personalizing,
    onAction: (ProgramSetupAction) -> Unit,
    onBack: () -> Unit,
) {
    ConsoleScaffold(
        onBack = onBack,
        title = "MAKE IT YOURS",
        subtitle = state.detail.title,
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .padding(start = 20.dp, top = 16.dp, end = 20.dp, bottom = 20.dp),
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
                        verticalArrangement = Arrangement.spacedBy(14.dp),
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
                            horizontalArrangement = Arrangement.spacedBy(14.dp),
                            verticalAlignment = Alignment.Top,
                        ) {
                            BoxWithConstraints(modifier = Modifier.weight(1.45f).fillMaxHeight()) {
                                PersonalizationControls(
                                    state = state,
                                    onAction = onAction,
                                    compactLandscape = true,
                                    // The limits row is shorter; the other three share the rest. Field
                                    // errors can still push it to scroll.
                                    cardModifier = Modifier.heightIn(
                                        min = (maxHeight - CARD_GAP * 3 - STEPPER_CARD_HEIGHT) / 3,
                                    ),
                                    modifier = Modifier.verticalScroll(rememberScrollState()),
                                )
                            }
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight(),
                                verticalArrangement = Arrangement.spacedBy(CARD_GAP),
                            ) {
                                PersonalizationPreview(
                                    detail = state.detail,
                                    settings = state.settings,
                                    fitnessSuggestion = state.fitnessSuggestion,
                                    fillHeight = true,
                                    modifier = Modifier.weight(1f),
                                )
                                SelectedConfiguration(
                                    settings = state.settings,
                                    modifier = Modifier.heightIn(min = this@BoxWithConstraints.maxHeight * 0.46f),
                                )
                                ConsoleButton(
                                    label = "Start Workout",
                                    onClick = { onAction(ProgramSetupAction.StartCustomized) },
                                    modifier = Modifier.fillMaxWidth().heightIn(min = 80.dp),
                                    style = ConsoleButtonStyle.PRIMARY,
                                    size = ConsoleButtonSize.LARGE,
                                    icon = ConsoleIcon.PLAY,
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
                    SelectedConfiguration(settings = state.settings)
                    ConsoleButton(
                        label = "Start Workout",
                        onClick = { onAction(ProgramSetupAction.StartCustomized) },
                        modifier = Modifier.fillMaxWidth(),
                        style = ConsoleButtonStyle.PRIMARY,
                        size = ConsoleButtonSize.LARGE,
                        icon = ConsoleIcon.PLAY,
                    )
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
            verticalAlignment = Alignment.CenterVertically,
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
        Text(text = detail.promise, color = PrimaryText, fontSize = 16.sp)
        if (fitnessSuggestion != null) {
            Text(
                text = "PREFILLED FROM ${fitnessSuggestion.summaryLabel} — ${fitnessSuggestion.guidanceMessage}",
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
private fun AdaptToYouControl(
    settings: PlanSettings,
    fitnessSuggestion: FitnessSettingsSuggestion?,
    onAction: (ProgramSetupAction) -> Unit,
) {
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
            .heightIn(min = 71.dp)
            .consoleClickable { onAction(ProgramSetupAction.SetAdaptToYou(!settings.adaptToYou)) }
            .background(CarbonLow, CardShape)
            .border(width = 1.dp, color = RuleColor, shape = CardShape)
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
            ConsoleLabel("ADAPT TO YOU")
            Switch(
                checked = settings.adaptToYou,
                // The whole box is the switch, so the track needs no touch target of its own.
                onCheckedChange = null,
                modifier = Modifier.clearAndSetSemantics { },
                colors = SwitchDefaults.colors(
                    checkedThumbColor = PrimaryText,
                    checkedTrackColor = Blue,
                    uncheckedThumbColor = MutedText,
                    uncheckedTrackColor = ControlRule,
                    uncheckedBorderColor = MutedText,
                ),
            )
            Text(
                text = if (settings.adaptToYou) "On" else "Off",
                color = if (settings.adaptToYou) Sky else SecondaryText,
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
            )
        }
        Text(
            text = statusText,
            color = if (settings.adaptToYou && fitnessSuggestion != null) Sky else MutedText,
            fontSize = 13.sp,
        )
    }
}

@Composable
private fun PersonalizationControls(
    state: ProgramSetupUiState.Personalizing,
    onAction: (ProgramSetupAction) -> Unit,
    compactLandscape: Boolean,
    modifier: Modifier = Modifier,
    cardModifier: Modifier = Modifier,
) {
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(CARD_GAP)) {
        DurationOptionsCard(
            detail = state.detail,
            settings = state.settings,
            onAction = onAction,
            error = state.fieldErrors.firstOrNull { it.field == PlanField.DURATION },
            modifier = cardModifier,
        )
        IntensityCard(settings = state.settings, onAction = onAction, modifier = cardModifier)
        if (compactLandscape) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(CARD_GAP),
            ) {
                StepperCard(
                    label = "MAX SPEED (MPH)",
                    value = state.settings.maxSpeed.oneDecimal(),
                    decrementDescription = "Decrease max speed",
                    incrementDescription = "Increase max speed",
                    onDecrement = {
                        onAction(ProgramSetupAction.SetMaxSpeed(SpeedTenths(state.settings.maxSpeed.value - 5)))
                    },
                    onIncrement = {
                        onAction(ProgramSetupAction.SetMaxSpeed(SpeedTenths(state.settings.maxSpeed.value + 5)))
                    },
                    error = state.fieldErrors.firstOrNull { it.field == PlanField.MAX_SPEED },
                    modifier = Modifier.weight(1f).heightIn(min = STEPPER_CARD_HEIGHT),
                )
                StepperCard(
                    label = "MAX INCLINE (%)",
                    value = state.settings.maxIncline.oneDecimal(),
                    decrementDescription = "Decrease max incline",
                    incrementDescription = "Increase max incline",
                    onDecrement = {
                        onAction(ProgramSetupAction.SetMaxIncline(InclineTenths(state.settings.maxIncline.value - 10)))
                    },
                    onIncrement = {
                        onAction(ProgramSetupAction.SetMaxIncline(InclineTenths(state.settings.maxIncline.value + 10)))
                    },
                    error = state.fieldErrors.firstOrNull { it.field == PlanField.MAX_INCLINE },
                    modifier = Modifier.weight(1f).heightIn(min = STEPPER_CARD_HEIGHT),
                )
            }
        } else {
            StepperCard(
                label = "MAX SPEED (MPH)",
                value = state.settings.maxSpeed.oneDecimal(),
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
                value = state.settings.maxIncline.oneDecimal(),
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
            modifier = cardModifier,
        )
    }
}

@Composable
private fun DurationOptionsCard(
    detail: ProgramDetail,
    settings: PlanSettings,
    onAction: (ProgramSetupAction) -> Unit,
    error: PlanValidationError?,
    modifier: Modifier = Modifier,
) {
    SettingCard(label = "DURATION (MIN)", error = error, modifier = modifier) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(9.dp),
        ) {
            detail.supportedDurations.forEach { duration ->
                ConsoleChoiceButton(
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
                color = PrimaryText,
                fontSize = 34.sp,
                fontWeight = FontWeight.Bold,
            )
            StepperButton(description = incrementDescription, symbol = "+", onClick = onIncrement)
        }
    }
}

@Composable
private fun IntensityCard(
    settings: PlanSettings,
    onAction: (ProgramSetupAction) -> Unit,
    modifier: Modifier = Modifier,
) {
    SettingCard(label = "TARGET INTENSITY", modifier = modifier) {
        Row(horizontalArrangement = Arrangement.spacedBy(9.dp)) {
            PlanIntensity.entries.forEach { intensity ->
                ConsoleChoiceButton(
                    label = intensity.optionLabel(),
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
    modifier: Modifier = Modifier,
) {
    SettingCard(label = "FOCUS", modifier = modifier) {
        if (horizontal) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(9.dp),
            ) {
                PlanFocus.entries.forEach { focus ->
                    ConsoleChoiceButton(
                        label = focus.optionLabel(),
                        selected = settings.focus == focus,
                        description = "Select focus ${focus.label()}",
                        modifier = Modifier.weight(1f),
                        onClick = { onAction(ProgramSetupAction.SetFocus(focus)) },
                    )
                }
            }
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
                PlanFocus.entries.forEach { focus ->
                    ConsoleChoiceButton(
                        label = focus.optionLabel(),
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
    ConsoleSetupCard(label = label, modifier = modifier) {
        content()
        error?.let {
            Text(text = it.asMessage(), color = Red, fontSize = 14.sp)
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
            .size(width = 64.dp, height = 52.dp)
            .consoleClickable(onClick = onClick)
            .background(CarbonHigh, ControlShape)
            .border(width = 1.dp, color = ControlRule, shape = ControlShape)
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
        shape = CardShape,
        border = BorderStroke(1.dp, RuleColor),
        colors = CardDefaults.cardColors(containerColor = CarbonLow),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 16.dp, top = 16.dp, end = 16.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                ConsoleLabel("PROJECTED TRAJECTORY")
                Text(
                    text = "${SpeedTenths(speedMin).oneDecimal()}–${SpeedTenths(speedMax).oneDecimal()} MPH · " +
                        "${InclineTenths(inclineMin).oneDecimal()}–${InclineTenths(inclineMax).oneDecimal()}%",
                    color = Sky,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Medium,
                )
            }
            Box(
                modifier = if (fillHeight) {
                    Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .padding(16.dp)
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
        listOf(0.33f, 0.66f, 1f).forEach { fraction ->
            drawLine(
                color = RuleColor,
                start = Offset(0f, canvasHeight * fraction),
                end = Offset(canvasWidth, canvasHeight * fraction),
                strokeWidth = 1.dp.toPx(),
            )
        }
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
                color = Blue,
                start = start,
                end = end,
                strokeWidth = 3.dp.toPx(),
                cap = StrokeCap.Round,
            )
        }
    }
}

@Composable
private fun SelectedConfiguration(settings: PlanSettings, modifier: Modifier = Modifier) {
    ConsoleSetupCard(label = "SELECTED CONFIGURATION", modifier = modifier) {
        Column {
            ConsoleSetupReadoutRow("DURATION", "${settings.duration.value} MIN")
            ConsoleSetupReadoutRow("INTENSITY", settings.intensity.label())
            ConsoleSetupReadoutRow("MAX SPEED", "${settings.maxSpeed.oneDecimal()} MPH")
            ConsoleSetupReadoutRow("MAX INCLINE", "${settings.maxIncline.oneDecimal()}%")
            ConsoleSetupReadoutRow("FOCUS", settings.focus.label())
            ConsoleSetupReadoutRow("ADAPT TO YOU", if (settings.adaptToYou) "ON" else "OFF")
        }
    }
}

private val CARD_GAP = 13.dp
private val STEPPER_CARD_HEIGHT = 120.dp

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
        "Speed must be between ${limits.min.oneDecimal()} and ${limits.max.oneDecimal()} MPH."
    is PlanValidationError.MaxInclineOutOfRange ->
        "Incline must be between ${limits.min.oneDecimal()} and ${limits.max.oneDecimal()}%."
}
