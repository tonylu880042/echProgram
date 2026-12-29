package com.echelon.console.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.echelon.console.application.usecase.GenerateFiveKReadySessionDraft
import com.echelon.console.application.usecase.GenerateSurpriseWorkoutDraft
import com.echelon.console.application.usecase.GenerateVerticalWorkoutDraft
import com.echelon.console.application.usecase.GetCurrentFitnessProfile
import com.echelon.console.application.usecase.GetProgramDetail
import com.echelon.console.application.usecase.ProgramDetailResult
import com.echelon.console.application.usecase.StartCalorieTargetPreview
import com.echelon.console.application.usecase.StartFiveKReadySessionDraft
import com.echelon.console.application.usecase.StartSurpriseWorkoutDraft
import com.echelon.console.application.usecase.StartVerticalWorkoutDraft
import com.echelon.console.application.usecase.StartWorkout
import com.echelon.console.application.usecase.StartWorkoutResult
import com.echelon.console.application.usecase.StartZone2WorkoutPreview
import com.echelon.console.domain.CalorieTargetOption
import com.echelon.console.domain.DeviceCapabilities
import com.echelon.console.domain.DurationMinutes
import com.echelon.console.domain.FitnessAssessmentProfile
import com.echelon.console.domain.FitnessIntensityAdvisor
import com.echelon.console.domain.FitnessSettingsSuggestion
import com.echelon.console.domain.PlanSettings
import com.echelon.console.domain.ProgramDetail
import com.echelon.console.domain.ProgramId
import com.echelon.console.domain.SurpriseWorkoutEffort
import com.echelon.console.domain.VerticalTarget
import com.echelon.console.domain.WorkoutPlan
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class ProgramSetupViewModel(
    private val getProgramDetail: GetProgramDetail,
    private val startWorkout: StartWorkout,
    private val startSurpriseWorkoutDraft: StartSurpriseWorkoutDraft,
    private val generateSurpriseWorkoutDraft: GenerateSurpriseWorkoutDraft,
    private val capabilities: DeviceCapabilities?,
    private val dispatcher: CoroutineDispatcher = Dispatchers.Main.immediate,
    private val startFiveKReadySessionDraft: StartFiveKReadySessionDraft,
    private val generateFiveKReadySessionDraft: GenerateFiveKReadySessionDraft,
    private val startVerticalWorkoutDraft: StartVerticalWorkoutDraft,
    private val generateVerticalWorkoutDraft: GenerateVerticalWorkoutDraft,
    private val startZone2WorkoutPreview: StartZone2WorkoutPreview,
    private val startCalorieTargetPreview: StartCalorieTargetPreview,
    private val getCurrentFitnessProfile: GetCurrentFitnessProfile = GetCurrentFitnessProfile { null },
    private val nowEpochMillis: () -> Long = System::currentTimeMillis,
) : ViewModel() {
    private val _state = MutableStateFlow<ProgramSetupUiState>(ProgramSetupUiState.Library)
    private val calorieTargetSetupFlow = CalorieTargetSetupFlow(
        startPreview = startCalorieTargetPreview,
        capabilities = capabilities,
    )
    private val zone2SetupFlow = Zone2SetupFlow(
        startPreview = startZone2WorkoutPreview,
        capabilities = capabilities,
    )
    private val verticalSetupFlow = VerticalSetupFlow(
        generateDraft = generateVerticalWorkoutDraft,
        startDraft = startVerticalWorkoutDraft,
        capabilities = capabilities,
    )
    private val fiveKReadySetupFlow = FiveKReadySetupFlow(
        generateDraft = generateFiveKReadySessionDraft,
        startDraft = startFiveKReadySessionDraft,
        capabilities = capabilities,
    )
    private val surpriseSetupFlow = SurpriseSetupFlow(
        generateDraft = generateSurpriseWorkoutDraft,
        startDraft = startSurpriseWorkoutDraft,
        capabilities = capabilities,
    )

    val state: StateFlow<ProgramSetupUiState> = _state.asStateFlow()

    fun onAction(action: ProgramSetupAction) {
        when (action) {
            is ProgramSetupAction.OpenProgram -> openProgram(action.programId)
            ProgramSetupAction.MakeItYours -> makeItYours()
            ProgramSetupAction.Back -> goBack()
            ProgramSetupAction.StartDefault -> startDefault()
            is ProgramSetupAction.SetDuration -> updateSettings { copy(duration = action.duration) }
            is ProgramSetupAction.SetIntensity -> updateSettings { copy(intensity = action.intensity) }
            is ProgramSetupAction.SetMaxSpeed -> updateSettings { copy(maxSpeed = action.maxSpeed) }
            is ProgramSetupAction.SetMaxIncline -> updateSettings { copy(maxIncline = action.maxIncline) }
            is ProgramSetupAction.SetFocus -> updateSettings { copy(focus = action.focus) }
            is ProgramSetupAction.SetAdaptToYou -> updateSettings { copy(adaptToYou = action.adaptToYou) }
            ProgramSetupAction.StartCustomized -> startCustomized()
            is ProgramSetupAction.SetSurpriseDuration -> setSurpriseDuration(action.duration)
            is ProgramSetupAction.SetSurpriseEffort -> setSurpriseEffort(action.effort)
            ProgramSetupAction.GenerateSurprisePreview -> generateSurprisePreview()
            ProgramSetupAction.RegenerateSurprisePreview -> regenerateSurprisePreview()
            ProgramSetupAction.ChangeSurpriseSettings -> changeSurpriseSettings()
            ProgramSetupAction.AcceptSurprisePlan -> acceptSurprisePlan()
            is ProgramSetupAction.SetFiveKReadyDuration -> setFiveKReadyDuration(action.duration)
            is ProgramSetupAction.SetFiveKReadyBaselinePace -> setFiveKReadyBaselinePace(action.text)
            ProgramSetupAction.GenerateFiveKReadyPreview -> generateFiveKReadyPreview()
            ProgramSetupAction.AcceptFiveKReadyPlan -> acceptFiveKReadyPlan()
            is ProgramSetupAction.SetVerticalTarget -> setVerticalTarget(action.target)
            ProgramSetupAction.GenerateVerticalPreview -> generateVerticalPreview()
            ProgramSetupAction.AcceptVerticalPlan -> acceptVerticalPlan()
            is ProgramSetupAction.SetZone2Duration -> setZone2Duration(action.duration)
            is ProgramSetupAction.SetZone2LowerBpm -> setZone2LowerBpm(action.text)
            is ProgramSetupAction.SetZone2UpperBpm -> setZone2UpperBpm(action.text)
            ProgramSetupAction.StartZone2Preview -> startZone2Preview()
            is ProgramSetupAction.SelectCalorieTarget -> selectCalorieTarget(action.target)
            ProgramSetupAction.StartCalorieTargetPreview -> startCalorieTargetPreview()
        }
    }

    private fun openProgram(programId: ProgramId) {
        _state.value = ProgramSetupUiState.Loading(programId)
        viewModelScope.launch(dispatcher) {
            try {
                _state.value = when (val result = getProgramDetail(programId)) {
                    is ProgramDetailResult.Ready -> ProgramSetupUiState.Ready(
                        detail = result.detail,
                        fitnessSuggestion = fitnessSuggestionFor(result.detail),
                    )
                    is ProgramDetailResult.NotFound -> ProgramSetupUiState.Unavailable(result.programId)
                }
            } catch (exception: CancellationException) {
                throw exception
            } catch (exception: Exception) {
                _state.value = ProgramSetupUiState.Error("Unable to load program detail")
            }
        }
    }

    private fun makeItYours() {
        val ready = _state.value as? ProgramSetupUiState.Ready ?: return
        if (isCalorieTarget(ready.detail)) {
            enterCalorieTargetConfiguring(ready.detail)
        } else if (isZone2(ready.detail)) {
            enterZone2Configuring(ready.detail)
        } else if (isVertical(ready.detail)) {
            enterVerticalConfiguring(ready.detail)
        } else if (isFiveKReady(ready.detail)) {
            enterFiveKReadyConfiguring(ready.detail)
        } else if (isSurprise(ready.detail)) {
            enterSurpriseConfiguring(ready.detail)
        } else {
            val suggestion = fitnessSuggestionFor(ready.detail)
            _state.value = ProgramSetupUiState.Personalizing(
                detail = ready.detail,
                settings = suggestion?.settings ?: ready.detail.defaultSettings,
                fitnessSuggestion = suggestion,
            )
        }
    }

    private fun goBack() {
        _state.value = when (val current = _state.value) {
            is ProgramSetupUiState.Personalizing -> ProgramSetupUiState.Ready(
                detail = current.detail,
                fitnessSuggestion = fitnessSuggestionFor(current.detail),
            )
            is ProgramSetupUiState.FiveKReadyConfiguring -> ProgramSetupUiState.Ready(
                detail = current.detail,
                fitnessSuggestion = fitnessSuggestionFor(current.detail),
            )
            is ProgramSetupUiState.Configuring -> ProgramSetupUiState.Ready(
                detail = current.detail,
                fitnessSuggestion = fitnessSuggestionFor(current.detail),
            )
            is ProgramSetupUiState.VerticalConfiguring -> ProgramSetupUiState.Ready(
                detail = current.detail,
                fitnessSuggestion = fitnessSuggestionFor(current.detail),
            )
            is ProgramSetupUiState.Zone2Configuring -> ProgramSetupUiState.Ready(
                detail = current.detail,
                fitnessSuggestion = fitnessSuggestionFor(current.detail),
            )
            is ProgramSetupUiState.CalorieTargetConfiguring -> ProgramSetupUiState.Ready(
                detail = current.detail,
                fitnessSuggestion = fitnessSuggestionFor(current.detail),
            )
            is ProgramSetupUiState.FiveKReadyDraftPreview -> ProgramSetupUiState.FiveKReadyConfiguring(
                detail = current.detail,
                duration = DurationMinutes(current.draft.metadata.durationMinutes),
                baselinePaceText = current.baselinePaceText,
                baselineSource = current.baselineSource,
                userMaxSpeed = current.userMaxSpeed,
                machineMaxSpeed = current.machineMaxSpeed,
                userMaxIncline = current.userMaxIncline,
                machineMaxIncline = current.machineMaxIncline,
            )
            is ProgramSetupUiState.DraftPreview -> ProgramSetupUiState.Configuring(
                detail = current.detail,
                duration = DurationMinutes(current.draft.metadata.durationMinutes),
                effort = current.draft.metadata.effort,
                regenerationIndex = current.draft.metadata.regenerationIndex,
                userMaxSpeed = current.userMaxSpeed,
                machineMaxSpeed = current.machineMaxSpeed,
                userMaxIncline = current.userMaxIncline,
                machineMaxIncline = current.machineMaxIncline,
            )
            is ProgramSetupUiState.VerticalDraftPreview -> ProgramSetupUiState.VerticalConfiguring(
                detail = current.detail,
                target = current.draft.metadata.target,
                userMaxSpeed = current.userMaxSpeed,
                machineMaxSpeed = current.machineMaxSpeed,
                userMaxIncline = current.userMaxIncline,
                machineMaxIncline = current.machineMaxIncline,
            )
            is ProgramSetupUiState.Ready -> ProgramSetupUiState.Library
            is ProgramSetupUiState.Unavailable,
            ProgramSetupUiState.DeviceUnavailable,
            is ProgramSetupUiState.Error,
            is ProgramSetupUiState.Started,
            -> ProgramSetupUiState.Library
            else -> return
        }
    }

    private fun updateSettings(update: PlanSettings.() -> PlanSettings) {
        val personalizing = _state.value as? ProgramSetupUiState.Personalizing ?: return
        _state.value = personalizing.copy(
            settings = personalizing.settings.update(),
            fieldErrors = emptyList(),
        )
    }

    private fun startDefault() {
        val ready = _state.value as? ProgramSetupUiState.Ready ?: return
        if (isCalorieTarget(ready.detail)) {
            enterCalorieTargetConfiguring(ready.detail)
        } else if (isZone2(ready.detail)) {
            enterZone2Configuring(ready.detail)
        } else if (isVertical(ready.detail)) {
            enterVerticalConfiguring(ready.detail)
        } else if (isFiveKReady(ready.detail)) {
            enterFiveKReadyConfiguring(ready.detail)
        } else if (isSurprise(ready.detail)) {
            enterSurpriseConfiguring(ready.detail)?.let(::generateSurprisePreview)
        } else {
            val suggestion = fitnessSuggestionFor(ready.detail)
            start(
                detail = ready.detail,
                settings = suggestion?.settings ?: ready.detail.defaultSettings,
                invalidState = null,
            )
        }
    }

    private fun startCustomized() {
        val personalizing = _state.value as? ProgramSetupUiState.Personalizing ?: return
        if (isSurprise(personalizing.detail)) {
            enterSurpriseConfiguring(personalizing.detail)
        } else {
            start(
                detail = personalizing.detail,
                settings = personalizing.settings,
                invalidState = personalizing,
            )
        }
    }

    private fun enterZone2Configuring(detail: ProgramDetail) {
        _state.value = zone2SetupFlow.enter(
            detail = detail,
            fitnessProfile = currentFitnessProfile(),
            nowEpochMillis = nowEpochMillis(),
        )
    }

    private fun setZone2Duration(duration: DurationMinutes) {
        val current = _state.value as? ProgramSetupUiState.Zone2Configuring ?: return
        _state.value = zone2SetupFlow.setDuration(current, duration)
    }

    private fun setZone2LowerBpm(text: String) {
        val current = _state.value as? ProgramSetupUiState.Zone2Configuring ?: return
        _state.value = zone2SetupFlow.setLowerBpm(current, text)
    }

    private fun setZone2UpperBpm(text: String) {
        val current = _state.value as? ProgramSetupUiState.Zone2Configuring ?: return
        _state.value = zone2SetupFlow.setUpperBpm(current, text)
    }

    private fun startZone2Preview() {
        val current = _state.value as? ProgramSetupUiState.Zone2Configuring ?: return
        _state.value = zone2SetupFlow.start(current)
    }

    private fun enterCalorieTargetConfiguring(detail: ProgramDetail) {
        _state.value = calorieTargetSetupFlow.enter(
            detail = detail,
            fitnessProfile = currentFitnessProfile(),
            nowEpochMillis = nowEpochMillis(),
        )
    }

    private fun selectCalorieTarget(target: CalorieTargetOption) {
        val current = _state.value as? ProgramSetupUiState.CalorieTargetConfiguring ?: return
        _state.value = calorieTargetSetupFlow.select(current, target)
    }

    private fun startCalorieTargetPreview() {
        val current = _state.value as? ProgramSetupUiState.CalorieTargetConfiguring ?: return
        _state.value = calorieTargetSetupFlow.start(current)
    }

    private fun enterFiveKReadyConfiguring(detail: ProgramDetail) {
        _state.value = fiveKReadySetupFlow.enter(
            detail = detail,
            fitnessProfile = currentFitnessProfile(),
            nowEpochMillis = nowEpochMillis(),
        )
    }

    private fun enterVerticalConfiguring(detail: ProgramDetail) {
        _state.value = verticalSetupFlow.enter(
            detail = detail,
            fitnessProfile = currentFitnessProfile(),
            nowEpochMillis = nowEpochMillis(),
        )
    }

    private fun setVerticalTarget(target: VerticalTarget) {
        val current = _state.value as? ProgramSetupUiState.VerticalConfiguring ?: return
        _state.value = verticalSetupFlow.setTarget(current, target)
    }

    private fun generateVerticalPreview() {
        val current = _state.value as? ProgramSetupUiState.VerticalConfiguring ?: return
        _state.value = verticalSetupFlow.generatePreview(current)
    }

    private fun acceptVerticalPlan() {
        val current = _state.value as? ProgramSetupUiState.VerticalDraftPreview ?: return
        _state.value = verticalSetupFlow.accept(current)
    }

    private fun setFiveKReadyDuration(duration: DurationMinutes) {
        val current = _state.value as? ProgramSetupUiState.FiveKReadyConfiguring ?: return
        _state.value = fiveKReadySetupFlow.setDuration(current, duration)
    }

    private fun setFiveKReadyBaselinePace(text: String) {
        val current = _state.value as? ProgramSetupUiState.FiveKReadyConfiguring ?: return
        _state.value = fiveKReadySetupFlow.setBaselinePace(current, text)
    }

    private fun generateFiveKReadyPreview() {
        val current = _state.value as? ProgramSetupUiState.FiveKReadyConfiguring ?: return
        _state.value = fiveKReadySetupFlow.generatePreview(current)
    }

    private fun acceptFiveKReadyPlan() {
        val current = _state.value as? ProgramSetupUiState.FiveKReadyDraftPreview ?: return
        _state.value = fiveKReadySetupFlow.accept(current)
    }

    private fun enterSurpriseConfiguring(detail: ProgramDetail): ProgramSetupUiState.Configuring? {
        val state = surpriseSetupFlow.enter(
            detail = detail,
            fitnessProfile = currentFitnessProfile(),
            nowEpochMillis = nowEpochMillis(),
        )
        _state.value = state
        return state as? ProgramSetupUiState.Configuring
    }

    private fun setSurpriseDuration(duration: DurationMinutes) {
        val current = _state.value as? ProgramSetupUiState.Configuring ?: return
        _state.value = surpriseSetupFlow.setDuration(current, duration)
    }

    private fun setSurpriseEffort(effort: SurpriseWorkoutEffort) {
        val current = _state.value as? ProgramSetupUiState.Configuring ?: return
        _state.value = surpriseSetupFlow.setEffort(current, effort)
    }

    private fun generateSurprisePreview() {
        val current = _state.value as? ProgramSetupUiState.Configuring ?: return
        _state.value = surpriseSetupFlow.generatePreview(current)
    }

    private fun generateSurprisePreview(configuring: ProgramSetupUiState.Configuring) {
        _state.value = surpriseSetupFlow.generatePreview(configuring)
    }

    private fun regenerateSurprisePreview() {
        val current = _state.value as? ProgramSetupUiState.DraftPreview ?: return
        _state.value = surpriseSetupFlow.regeneratePreview(current)
    }

    private fun changeSurpriseSettings() {
        when (val current = _state.value) {
            is ProgramSetupUiState.Configuring -> _state.value = current.copy(generationFailed = false)
            is ProgramSetupUiState.DraftPreview -> goBack()
            else -> Unit
        }
    }

    private fun acceptSurprisePlan() {
        val current = _state.value as? ProgramSetupUiState.DraftPreview ?: return
        _state.value = surpriseSetupFlow.accept(current)
    }

    private fun isSurprise(detail: ProgramDetail): Boolean =
        detail.programId.value == SURPRISE_PROGRAM_ID

    private fun isCalorieTarget(detail: ProgramDetail): Boolean =
        detail.programId.value == CALORIE_TARGET_PROGRAM_ID

    private fun isZone2(detail: ProgramDetail): Boolean =
        detail.programId.value == ZONE_2_PROGRAM_ID

    private fun isVertical(detail: ProgramDetail): Boolean =
        detail.programId.value == VERTICAL_PROGRAM_ID

    private fun isFiveKReady(detail: ProgramDetail): Boolean =
        detail.programId.value == FIVE_K_READY_PROGRAM_ID

    private fun start(
        detail: ProgramDetail,
        settings: PlanSettings,
        invalidState: ProgramSetupUiState.Personalizing?,
    ) {
        val deviceCapabilities = capabilities
        if (deviceCapabilities == null) {
            _state.value = ProgramSetupUiState.DeviceUnavailable
            return
        }

        val plan = WorkoutPlan(programId = detail.programId, settings = settings)
        viewModelScope.launch(dispatcher) {
            try {
                when (val result = startWorkout(plan, deviceCapabilities)) {
                    is StartWorkoutResult.Valid -> _state.value = ProgramSetupUiState.Started(
                        plan = result.plan,
                        previewMode = detail.previewMode,
                    )
                    is StartWorkoutResult.Invalid -> {
                        _state.value = invalidState?.copy(fieldErrors = result.errors)
                            ?: ProgramSetupUiState.Error("Unable to start workout")
                    }
                    is StartWorkoutResult.StarterFailure -> _state.value =
                        ProgramSetupUiState.Error("Unable to start workout")
                }
            } catch (exception: CancellationException) {
                throw exception
            } catch (exception: Exception) {
                _state.value = ProgramSetupUiState.Error("Unable to start workout")
            }
        }
    }

    private fun currentFitnessProfile(): FitnessAssessmentProfile? =
        runCatching { getCurrentFitnessProfile() }.getOrNull()

    private fun fitnessSuggestionFor(detail: ProgramDetail): FitnessSettingsSuggestion? {
        val deviceCapabilities = capabilities ?: return null
        val profile = currentFitnessProfile() ?: return null
        return FitnessIntensityAdvisor.suggestPlanSettings(
            detail = detail,
            profile = profile,
            capabilities = deviceCapabilities,
            nowEpochMillis = nowEpochMillis(),
        )
    }

    private companion object {
        const val SURPRISE_PROGRAM_ID = "SURPRISE_ME"
        const val FIVE_K_READY_PROGRAM_ID = "5K_READY"
        const val VERTICAL_PROGRAM_ID = "VERTICAL"
        const val ZONE_2_PROGRAM_ID = "ZONE_2"
        const val CALORIE_TARGET_PROGRAM_ID = "CALORIE_TARGET"
    }
}
