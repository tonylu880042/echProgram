package com.echelon.console.presentation

import com.echelon.console.domain.CalorieTargetOption
import com.echelon.console.domain.CalorieTargetSelection
import com.echelon.console.domain.DurationMinutes
import com.echelon.console.domain.FitnessSettingsSuggestion
import com.echelon.console.domain.FiveKReadyBaselineSource
import com.echelon.console.domain.FiveKReadySessionDraft
import com.echelon.console.domain.HeartRateTargetBound
import com.echelon.console.domain.InclineTenths
import com.echelon.console.domain.PlanSettings
import com.echelon.console.domain.PlanValidationError
import com.echelon.console.domain.ProgramDetail
import com.echelon.console.domain.ProgramId
import com.echelon.console.domain.ProgramPreviewMode
import com.echelon.console.domain.SpeedTenths
import com.echelon.console.domain.SurpriseWorkoutDraft
import com.echelon.console.domain.SurpriseWorkoutEffort
import com.echelon.console.domain.ValidatedWorkoutPlan
import com.echelon.console.domain.VerticalTarget
import com.echelon.console.domain.VerticalWorkoutDraft

internal val SurpriseWorkoutDurationOptions = listOf(
    DurationMinutes(10),
    DurationMinutes(20),
    DurationMinutes(30),
    DurationMinutes(45),
)

internal val FiveKReadyDurationOptions = listOf(
    DurationMinutes(20),
    DurationMinutes(30),
    DurationMinutes(40),
    DurationMinutes(60),
)

internal val Zone2DurationOptions = listOf(
    DurationMinutes(20),
    DurationMinutes(30),
    DurationMinutes(45),
    DurationMinutes(60),
)

internal val CalorieTargetOptions = listOf(
    CalorieTargetOption.ONE_HUNDRED_KCAL,
    CalorieTargetOption.TWO_HUNDRED_KCAL,
    CalorieTargetOption.THREE_HUNDRED_KCAL,
    CalorieTargetOption.FIVE_HUNDRED_KCAL,
)

internal val VerticalTargetOptions = VerticalTarget.values().toList()

sealed interface ProgramSetupUiState {
    data object Library : ProgramSetupUiState

    data class Loading(val programId: ProgramId) : ProgramSetupUiState

    data class Ready(
        val detail: ProgramDetail,
        val fitnessSuggestion: FitnessSettingsSuggestion? = null,
    ) : ProgramSetupUiState

    data class Unavailable(val programId: ProgramId) : ProgramSetupUiState

    data object DeviceUnavailable : ProgramSetupUiState

    data class Personalizing(
        val detail: ProgramDetail,
        val settings: PlanSettings,
        val fieldErrors: List<PlanValidationError> = emptyList(),
        val fitnessSuggestion: FitnessSettingsSuggestion? = null,
    ) : ProgramSetupUiState

    data class Configuring(
        val detail: ProgramDetail,
        val duration: DurationMinutes,
        val effort: SurpriseWorkoutEffort,
        val regenerationIndex: Int,
        val userMaxSpeed: SpeedTenths,
        val machineMaxSpeed: SpeedTenths,
        val userMaxIncline: InclineTenths,
        val machineMaxIncline: InclineTenths,
        val errorMessage: String? = null,
        val generationFailed: Boolean = false,
    ) : ProgramSetupUiState

    data class DraftPreview(
        val detail: ProgramDetail,
        val draft: SurpriseWorkoutDraft,
        val userMaxSpeed: SpeedTenths,
        val machineMaxSpeed: SpeedTenths,
        val userMaxIncline: InclineTenths,
        val machineMaxIncline: InclineTenths,
        val generationFailed: Boolean = false,
    ) : ProgramSetupUiState

    data class FiveKReadyConfiguring(
        val detail: ProgramDetail,
        val duration: DurationMinutes,
        val baselinePaceText: String,
        val baselineSource: FiveKReadyBaselineSource = FiveKReadyBaselineSource.USER_ENTERED,
        val userMaxSpeed: SpeedTenths,
        val machineMaxSpeed: SpeedTenths,
        val userMaxIncline: InclineTenths,
        val machineMaxIncline: InclineTenths,
        val errorMessage: String? = null,
        val paceRejected: Boolean = false,
    ) : ProgramSetupUiState

    data class FiveKReadyDraftPreview(
        val detail: ProgramDetail,
        val draft: FiveKReadySessionDraft,
        val baselinePaceText: String,
        val baselineSource: FiveKReadyBaselineSource = FiveKReadyBaselineSource.USER_ENTERED,
        val userMaxSpeed: SpeedTenths,
        val machineMaxSpeed: SpeedTenths,
        val userMaxIncline: InclineTenths,
        val machineMaxIncline: InclineTenths,
        val errorMessage: String? = null,
    ) : ProgramSetupUiState

    data class VerticalConfiguring(
        val detail: ProgramDetail,
        val target: VerticalTarget,
        val userMaxSpeed: SpeedTenths,
        val machineMaxSpeed: SpeedTenths,
        val userMaxIncline: InclineTenths,
        val machineMaxIncline: InclineTenths,
        val errorMessage: String? = null,
    ) : ProgramSetupUiState

    data class VerticalDraftPreview(
        val detail: ProgramDetail,
        val draft: VerticalWorkoutDraft,
        val userMaxSpeed: SpeedTenths,
        val machineMaxSpeed: SpeedTenths,
        val userMaxIncline: InclineTenths,
        val machineMaxIncline: InclineTenths,
        val errorMessage: String? = null,
    ) : ProgramSetupUiState

    data class Zone2Configuring(
        val detail: ProgramDetail,
        val duration: DurationMinutes,
        val lowerBpmText: String,
        val upperBpmText: String,
        val userMaxSpeed: SpeedTenths,
        val machineMaxSpeed: SpeedTenths,
        val userMaxIncline: InclineTenths,
        val machineMaxIncline: InclineTenths,
        val errorMessage: String? = null,
        val invalidBounds: Set<HeartRateTargetBound> = emptySet(),
    ) : ProgramSetupUiState

    data class CalorieTargetConfiguring(
        val detail: ProgramDetail,
        val representativeProfileDuration: DurationMinutes,
        val selectedTarget: CalorieTargetSelection?,
        val userMaxSpeed: SpeedTenths,
        val machineMaxSpeed: SpeedTenths,
        val userMaxIncline: InclineTenths,
        val machineMaxIncline: InclineTenths,
        val errorMessage: String? = null,
    ) : ProgramSetupUiState

    data class Started(
        val plan: ValidatedWorkoutPlan,
        val previewMode: ProgramPreviewMode = ProgramPreviewMode.FIXED_PROFILE_PREVIEW,
    ) : ProgramSetupUiState

    data class Error(val message: String) : ProgramSetupUiState
}
