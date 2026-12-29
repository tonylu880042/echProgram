package com.echelon.console.presentation

import com.echelon.console.application.usecase.GenerateFiveKReadySessionDraft
import com.echelon.console.application.usecase.GenerateSurpriseWorkoutDraft
import com.echelon.console.application.usecase.GenerateVerticalWorkoutDraft
import com.echelon.console.application.usecase.GetCurrentFitnessProfile
import com.echelon.console.application.usecase.GetProgramDetail
import com.echelon.console.application.usecase.InMemoryWorkoutSessionCoordinator
import com.echelon.console.application.usecase.StartCalorieTargetPreview
import com.echelon.console.application.usecase.StartFiveKReadySessionDraft
import com.echelon.console.application.usecase.StartSurpriseWorkoutDraft
import com.echelon.console.application.usecase.StartVerticalWorkoutDraft
import com.echelon.console.application.usecase.StartWorkout
import com.echelon.console.application.usecase.StartZone2WorkoutPreview
import com.echelon.console.data.StaticProgramCatalog
import com.echelon.console.domain.DeviceCapabilities
import com.echelon.console.domain.DurationLimits
import com.echelon.console.domain.DurationMinutes
import com.echelon.console.domain.FitnessAssessmentProfile
import com.echelon.console.domain.FitnessAssessmentProtocol
import com.echelon.console.domain.FiveKReadyBaselineSource
import com.echelon.console.domain.InclineRange
import com.echelon.console.domain.InclineTenths
import com.echelon.console.domain.PlanIntensity
import com.echelon.console.domain.ProgramId
import com.echelon.console.domain.SpeedRange
import com.echelon.console.domain.SpeedTenths
import com.echelon.console.domain.SurpriseWorkoutEffort
import com.echelon.console.domain.WorkoutSessionState
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class FitnessPersonalizedSetupTest {
    private val nowMillis = 1_750_000_000_000L
    private val recentAssessedAt = nowMillis - 5L * 24 * 60 * 60 * 1000
    private val catalog = StaticProgramCatalog()
    private val capabilities = DeviceCapabilities(
        duration = DurationLimits(DurationMinutes(10), DurationMinutes(90), DurationMinutes(5)),
        speed = SpeedRange(SpeedTenths(20), SpeedTenths(120)),
        incline = InclineRange(InclineTenths(0), InclineTenths(150)),
    )

    @Test
    fun `ebbeling assessment personalizes fat burn setup and scales running session safely`() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        val ebbelingProfile = FitnessAssessmentProfile(
            protocol = FitnessAssessmentProtocol.EBBELING,
            assessedAtMillis = recentAssessedAt,
            fitLevel = 2,
            vo2Max = 27f,
            hrMaxBpm = 175,
            thresholdPaceSecPerKm = 480,
            maxSafeInclineTenths = InclineTenths(60),
        )
        val coordinator = InMemoryWorkoutSessionCoordinator(
            catalog = catalog,
            fitnessResultSource = { ebbelingProfile },
            nowEpochMillis = { nowMillis },
        )
        val viewModel = buildViewModel(coordinator, dispatcher, ebbelingProfile)

        viewModel.onAction(ProgramSetupAction.OpenProgram(ProgramId("FAT_BURN")))
        advanceUntilIdle()
        val ready = viewModel.state.value as ProgramSetupUiState.Ready
        assertNotNull(ready.fitnessSuggestion)
        assertTrue(ready.fitnessSuggestion!!.summaryLabel.contains("EBBELING"))

        viewModel.onAction(ProgramSetupAction.MakeItYours)
        val personalizing = viewModel.state.value as ProgramSetupUiState.Personalizing
        assertEquals(PlanIntensity.LOW, personalizing.settings.intensity)
        assertEquals(InclineTenths(60), personalizing.settings.maxIncline)
        assertTrue(personalizing.settings.maxSpeed.value <= 45)

        viewModel.onAction(ProgramSetupAction.StartCustomized)
        advanceUntilIdle()
        assertTrue(viewModel.state.value is ProgramSetupUiState.Started)

        val running = coordinator.currentState() as WorkoutSessionState.Running
        assertTrue(
            "All compiled Fat Burn segments must stay within Ebbeling walk-safe speed and incline",
            running.timeline.segments.all {
                it.targetSpeed.value <= 45 && it.targetIncline.value <= 60
            },
        )
    }

    @Test
    fun `gerkin assessment prefills zone 2 hr range and 5k ready baseline pace`() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        val gerkinProfile = FitnessAssessmentProfile(
            protocol = FitnessAssessmentProtocol.GERKIN,
            assessedAtMillis = recentAssessedAt,
            fitLevel = 7,
            vo2Max = 47f,
            hrMaxBpm = 180,
            thresholdPaceSecPerKm = 360, // 6.21 mph -> 78% ≈ 4.8 mph
            maxSafeInclineTenths = InclineTenths(125),
        )
        val coordinator = InMemoryWorkoutSessionCoordinator(
            catalog = catalog,
            fitnessResultSource = { gerkinProfile },
            nowEpochMillis = { nowMillis },
        )
        val viewModel = buildViewModel(coordinator, dispatcher, gerkinProfile)

        viewModel.onAction(ProgramSetupAction.OpenProgram(ProgramId("ZONE_2")))
        advanceUntilIdle()
        viewModel.onAction(ProgramSetupAction.MakeItYours)
        val zone2 = viewModel.state.value as ProgramSetupUiState.Zone2Configuring
        assertEquals("108", zone2.lowerBpmText)
        assertEquals("126", zone2.upperBpmText)

        viewModel.onAction(ProgramSetupAction.Back)
        viewModel.onAction(ProgramSetupAction.Back)
        viewModel.onAction(ProgramSetupAction.OpenProgram(ProgramId("5K_READY")))
        advanceUntilIdle()
        viewModel.onAction(ProgramSetupAction.MakeItYours)
        val fiveK = viewModel.state.value as ProgramSetupUiState.FiveKReadyConfiguring
        assertTrue(fiveK.baselinePaceText.isNotBlank())
        assertEquals(FiveKReadyBaselineSource.TEST_FLOW, fiveK.baselineSource)

        viewModel.onAction(ProgramSetupAction.GenerateFiveKReadyPreview)
        val preview = viewModel.state.value as ProgramSetupUiState.FiveKReadyDraftPreview
        assertEquals(FiveKReadyBaselineSource.TEST_FLOW, preview.draft.metadata.baselineSource)
    }

    @Test
    fun `ebbeling assessment leaves 5k ready baseline blank and sets surprise me to easy`() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        val ebbelingProfile = FitnessAssessmentProfile(
            protocol = FitnessAssessmentProtocol.EBBELING,
            assessedAtMillis = recentAssessedAt,
            fitLevel = 1,
            vo2Max = 22f,
            hrMaxBpm = 165,
            thresholdPaceSecPerKm = 540,
            maxSafeInclineTenths = InclineTenths(50),
        )
        val coordinator = InMemoryWorkoutSessionCoordinator(
            catalog = catalog,
            fitnessResultSource = { ebbelingProfile },
            nowEpochMillis = { nowMillis },
        )
        val viewModel = buildViewModel(coordinator, dispatcher, ebbelingProfile)

        viewModel.onAction(ProgramSetupAction.OpenProgram(ProgramId("5K_READY")))
        advanceUntilIdle()
        viewModel.onAction(ProgramSetupAction.MakeItYours)
        val fiveK = viewModel.state.value as ProgramSetupUiState.FiveKReadyConfiguring
        assertEquals("", fiveK.baselinePaceText)

        viewModel.onAction(ProgramSetupAction.Back)
        viewModel.onAction(ProgramSetupAction.Back)
        viewModel.onAction(ProgramSetupAction.OpenProgram(ProgramId("SURPRISE_ME")))
        advanceUntilIdle()
        viewModel.onAction(ProgramSetupAction.MakeItYours)
        val surprise = viewModel.state.value as ProgramSetupUiState.Configuring
        assertEquals(SurpriseWorkoutEffort.EASY, surprise.effort)
        assertEquals(InclineTenths(50), surprise.userMaxIncline)
        assertTrue(surprise.userMaxSpeed.value <= 45)
    }

    private fun buildViewModel(
        coordinator: InMemoryWorkoutSessionCoordinator,
        dispatcher: kotlinx.coroutines.CoroutineDispatcher,
        profile: FitnessAssessmentProfile?,
    ): ProgramSetupViewModel = ProgramSetupViewModel(
        getProgramDetail = GetProgramDetail(catalog),
        startWorkout = StartWorkout(coordinator, catalog),
        startSurpriseWorkoutDraft = StartSurpriseWorkoutDraft(coordinator),
        generateSurpriseWorkoutDraft = GenerateSurpriseWorkoutDraft(),
        capabilities = capabilities,
        dispatcher = dispatcher,
        startFiveKReadySessionDraft = StartFiveKReadySessionDraft(coordinator),
        generateFiveKReadySessionDraft = GenerateFiveKReadySessionDraft(),
        startVerticalWorkoutDraft = StartVerticalWorkoutDraft(coordinator),
        generateVerticalWorkoutDraft = GenerateVerticalWorkoutDraft(),
        startZone2WorkoutPreview = StartZone2WorkoutPreview(catalog, coordinator),
        startCalorieTargetPreview = StartCalorieTargetPreview(catalog, coordinator),
        getCurrentFitnessProfile = GetCurrentFitnessProfile { profile },
        nowEpochMillis = { nowMillis },
    )
}
