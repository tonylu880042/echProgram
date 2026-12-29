package com.echelon.console.presentation

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.echelon.console.domain.HeartRateTargetRangeResult
import com.echelon.console.domain.InclineTenths
import com.echelon.console.domain.EquipmentReadState
import com.echelon.console.domain.PlanFocus
import com.echelon.console.domain.PlanIntensity
import com.echelon.console.domain.ProgramPreviewMode
import com.echelon.console.domain.SpeedTenths
import com.echelon.console.domain.ValidatedWorkoutPlan
import java.util.Locale

@Composable
fun ProgramSetupRoute(
    viewModel: ProgramSetupViewModel,
    onShowLibrary: () -> Unit,
    equipmentState: EquipmentReadState = EquipmentReadState(),
    modifier: Modifier = Modifier,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    ProgramSetupScreen(
        state = state,
        onAction = viewModel::onAction,
        onShowLibrary = onShowLibrary,
        equipmentState = equipmentState,
        modifier = modifier,
    )
}

@Composable
fun ProgramSetupScreen(
    state: ProgramSetupUiState,
    onAction: (ProgramSetupAction) -> Unit,
    onShowLibrary: () -> Unit,
    equipmentState: EquipmentReadState = EquipmentReadState(),
    modifier: Modifier = Modifier,
) {
    var pendingStart by remember(state) { mutableStateOf<ProgramSetupAction?>(null) }
    val connected = equipmentState.connection.isConnected()
    Box(modifier = modifier.fillMaxSize()) {
        ProgramSetupContent(
            state = state,
            onAction = { if (!connected && it.startsWorkout(state)) pendingStart = it else onAction(it) },
            onShowLibrary = onShowLibrary,
            equipmentState = equipmentState,
        )
        ConsoleDialog(
            visible = pendingStart != null,
            tone = ConsoleAlertTone.WARNING,
            icon = ConsoleIcon.UNPLUGGED,
            eyebrow = "NOT CONNECTED",
            title = "The treadmill isn't connected",
            message = "You can still follow the plan on screen, but you will need to set speed and incline yourself.",
            dismissLabel = "Back",
            onDismiss = { pendingStart = null },
            confirmLabel = "Start Guided Workout",
            onConfirm = {
                pendingStart?.let(onAction)
                pendingStart = null
            },
        )
        ConsoleDialog(
            visible = (state is ProgramSetupUiState.Configuring && state.generationFailed) ||
                (state is ProgramSetupUiState.DraftPreview && state.generationFailed),
            tone = ConsoleAlertTone.WARNING,
            icon = ConsoleIcon.ALERT,
            eyebrow = "NO PREVIEW",
            title = "We couldn't create your plan",
            message = "Nothing was started. Try again, or change your duration or effort.",
            dismissLabel = "Change Settings",
            onDismiss = { onAction(ProgramSetupAction.ChangeSurpriseSettings) },
            confirmLabel = "Try Again",
            onConfirm = {
                onAction(
                    if (state is ProgramSetupUiState.DraftPreview) {
                        ProgramSetupAction.RegenerateSurprisePreview
                    } else {
                        ProgramSetupAction.GenerateSurprisePreview
                    },
                )
            },
        )
    }
}

/** Opening a setup page or sending an incomplete one is not a start. */
private fun ProgramSetupAction.startsWorkout(state: ProgramSetupUiState): Boolean = when (this) {
    ProgramSetupAction.StartDefault ->
        state is ProgramSetupUiState.Ready && when (state.detail.previewMode) {
            ProgramPreviewMode.FIXED_PROFILE_PREVIEW,
            ProgramPreviewMode.HISTORY_ADAPTIVE_PREVIEW,
            -> true

            ProgramPreviewMode.BASELINE_PREVIEW,
            ProgramPreviewMode.ELEVATION_TARGET_PREVIEW,
            ProgramPreviewMode.HEART_RATE_PREVIEW,
            ProgramPreviewMode.GENERATED_PREVIEW,
            ProgramPreviewMode.CALORIE_TARGET_PREVIEW,
            -> false
        }

    ProgramSetupAction.StartCustomized,
    ProgramSetupAction.AcceptSurprisePlan,
    ProgramSetupAction.AcceptFiveKReadyPlan,
    ProgramSetupAction.AcceptVerticalPlan,
    -> true

    ProgramSetupAction.StartZone2Preview ->
        state is ProgramSetupUiState.Zone2Configuring && state.targetRange() is HeartRateTargetRangeResult.Accepted

    ProgramSetupAction.StartCalorieTargetPreview ->
        state is ProgramSetupUiState.CalorieTargetConfiguring && state.selectedTarget != null

    else -> false
}

@Composable
private fun ProgramSetupContent(
    state: ProgramSetupUiState,
    onAction: (ProgramSetupAction) -> Unit,
    onShowLibrary: () -> Unit,
    equipmentState: EquipmentReadState,
    modifier: Modifier = Modifier,
) {
    when (state) {
        ProgramSetupUiState.Library -> ProgramSetupStatus(
            title = "PROGRAM LIBRARY",
            message = "Select a program to set up your workout.",
            onBack = null,
            actionLabel = "Back to Library",
            onAction = onShowLibrary,
            modifier = modifier,
        )

        is ProgramSetupUiState.Loading -> ProgramSetupStatus(
            title = "LOADING PROGRAM DETAIL",
            message = "Loading your program.",
            onBack = null,
            modifier = modifier,
        )

        is ProgramSetupUiState.Ready -> ProgramDetailScreen(
            detail = state.detail,
            onBack = { onAction(ProgramSetupAction.Back) },
            onMakeItYours = { onAction(ProgramSetupAction.MakeItYours) },
            onStartDefault = { onAction(ProgramSetupAction.StartDefault) },
            fitnessSuggestion = state.fitnessSuggestion,
        )

        is ProgramSetupUiState.Personalizing -> ProgramPersonalizationScreen(
            state = state,
            onAction = onAction,
            onBack = { onAction(ProgramSetupAction.Back) },
        )

        is ProgramSetupUiState.Configuring -> SurpriseWorkoutConfiguringScreen(
            state = state,
            onAction = onAction,
            onBack = { onAction(ProgramSetupAction.Back) },
        )

        is ProgramSetupUiState.DraftPreview -> SurpriseWorkoutDraftPreviewScreen(
            state = state,
            onAction = onAction,
            onBack = { onAction(ProgramSetupAction.Back) },
        )

        is ProgramSetupUiState.FiveKReadyConfiguring -> FiveKReadyConfiguringScreen(
            state = state,
            onAction = onAction,
            onBack = { onAction(ProgramSetupAction.Back) },
        )

        is ProgramSetupUiState.FiveKReadyDraftPreview -> FiveKReadyDraftPreviewScreen(
            state = state,
            onAction = onAction,
            onBack = { onAction(ProgramSetupAction.Back) },
        )

        is ProgramSetupUiState.VerticalConfiguring -> VerticalWorkoutConfiguringScreen(
            state = state,
            onAction = onAction,
            onBack = { onAction(ProgramSetupAction.Back) },
        )

        is ProgramSetupUiState.VerticalDraftPreview -> VerticalWorkoutDraftPreviewScreen(
            state = state,
            onAction = onAction,
            onBack = { onAction(ProgramSetupAction.Back) },
        )

        is ProgramSetupUiState.Zone2Configuring -> Zone2WorkoutSetupScreen(
            state = state,
            onAction = onAction,
            onBack = { onAction(ProgramSetupAction.Back) },
            equipmentState = equipmentState,
            modifier = modifier,
        )

        is ProgramSetupUiState.CalorieTargetConfiguring -> CalorieTargetWorkoutSetupScreen(
            state = state,
            onAction = onAction,
            onBack = { onAction(ProgramSetupAction.Back) },
            modifier = modifier,
        )

        is ProgramSetupUiState.Unavailable -> ProgramSetupStatus(
            title = "PROGRAM UNAVAILABLE",
            message = "Program ${state.programId.value} is not available on this console.",
            onBack = { onAction(ProgramSetupAction.Back) },
            modifier = modifier,
        )

        ProgramSetupUiState.DeviceUnavailable -> ProgramSetupStatus(
            title = "TREADMILL UNAVAILABLE",
            message = "Connect the treadmill before starting a workout.",
            onBack = { onAction(ProgramSetupAction.Back) },
            modifier = modifier,
        )

        is ProgramSetupUiState.Error -> ProgramSetupStatus(
            title = "WORKOUT SETUP ERROR",
            message = state.message,
            onBack = { onAction(ProgramSetupAction.Back) },
            modifier = modifier,
            error = true,
        )

        is ProgramSetupUiState.Started -> StartedWorkoutScreen(
            plan = state.plan,
            previewMode = state.previewMode,
            equipmentState = equipmentState,
            onBack = { onAction(ProgramSetupAction.Back) },
            modifier = modifier,
        )
    }
}

@Composable
private fun ProgramSetupStatus(
    title: String,
    message: String,
    onBack: (() -> Unit)?,
    modifier: Modifier,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
    error: Boolean = false,
) {
    ConsoleScaffold(
        onBack = onBack,
        modifier = modifier,
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.Start,
        ) {
            Text(
                text = title,
                color = if (error) Red else Sky,
                fontSize = 24.sp,
                fontWeight = FontWeight.Bold,
            )
            Text(text = message, color = MutedText, fontSize = 16.sp, modifier = Modifier.padding(top = 8.dp))
            if (actionLabel != null && onAction != null) {
                ConsoleButton(
                    label = actionLabel,
                    onClick = onAction,
                    modifier = Modifier.padding(top = 24.dp),
                )
            }
        }
    }
}

@Composable
private fun StartedWorkoutScreen(
    plan: ValidatedWorkoutPlan,
    previewMode: ProgramPreviewMode,
    equipmentState: EquipmentReadState,
    onBack: () -> Unit,
    modifier: Modifier,
) {
    val settings = plan.plan.settings
    ConsoleScaffold(
        onBack = onBack,
        title = "WORKOUT READY",
        modifier = modifier,
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Text(
                text = "Your plan is ready to start.",
                color = MutedText,
                fontSize = 16.sp,
            )
            ProgramPreviewNotice(previewMode = previewMode)
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = CardShape,
                border = BorderStroke(1.dp, RuleColor),
                colors = CardDefaults.cardColors(containerColor = CarbonLow),
                elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    ConsoleLabel("SELECTED PLAN")
                    StartedPlanRow("PROGRAM", plan.plan.programId.value)
                    StartedPlanRow("DURATION", "${settings.duration.value} MIN")
                    StartedPlanRow("INTENSITY", settings.intensity.label())
                    StartedPlanRow("FOCUS", settings.focus.label())
                    StartedPlanRow("MAX SPEED", "${settings.maxSpeed.asDecimal()} MPH")
                    StartedPlanRow("MAX INCLINE", "${settings.maxIncline.asDecimal()}%")
                    StartedPlanRow("ADAPT TO YOU", if (settings.adaptToYou) "ON" else "OFF")
                }
            }
            EquipmentTelemetryPanel(state = equipmentState)
        }
    }
}

@Composable
private fun StartedPlanRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(text = label, color = MutedText, fontSize = 12.sp)
        Text(text = value, color = PrimaryText, fontSize = 13.sp)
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

private fun SpeedTenths.asDecimal(): String = String.format(Locale.US, "%.1f", value / 10f)

private fun InclineTenths.asDecimal(): String = String.format(Locale.US, "%.1f", value / 10f)
