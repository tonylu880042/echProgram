package com.echelon.console.presentation

import com.echelon.console.application.usecase.GenerateFiveKReadySessionDraft
import com.echelon.console.application.usecase.GenerateSurpriseWorkoutDraft
import com.echelon.console.application.usecase.GenerateVerticalWorkoutDraft
import com.echelon.console.application.usecase.GetProgramDetail
import com.echelon.console.application.usecase.InMemoryWorkoutSessionCoordinator
import com.echelon.console.application.usecase.ProgramDetailCatalog
import com.echelon.console.application.usecase.StartCalorieTargetPreview
import com.echelon.console.application.usecase.StartFiveKReadySessionDraft
import com.echelon.console.application.usecase.StartSurpriseWorkoutDraft
import com.echelon.console.application.usecase.StartVerticalWorkoutDraft
import com.echelon.console.application.usecase.StartWorkout
import com.echelon.console.application.usecase.StartZone2WorkoutPreview
import com.echelon.console.application.usecase.WorkoutSessionStartFailure
import com.echelon.console.application.usecase.WorkoutSessionStarter
import com.echelon.console.application.usecase.WorkoutSessionStarterResult
import com.echelon.console.application.usecase.testStartedWorkoutResult
import com.echelon.console.data.StaticProgramCatalog
import com.echelon.console.domain.DeviceCapabilities
import com.echelon.console.domain.DurationLimits
import com.echelon.console.domain.DurationMinutes
import com.echelon.console.domain.InclineRange
import com.echelon.console.domain.InclineTenths
import com.echelon.console.domain.PlanFocus
import com.echelon.console.domain.PlanIntensity
import com.echelon.console.domain.PlanSettings
import com.echelon.console.domain.ProgramDetail
import com.echelon.console.domain.ProgramId
import com.echelon.console.domain.ProgramPreviewMode
import com.echelon.console.domain.ProgramSegmentSummary
import com.echelon.console.domain.SpeedRange
import com.echelon.console.domain.SpeedTenths
import com.echelon.console.domain.SurpriseWorkoutEffort
import com.echelon.console.domain.ValidatedWorkoutPlan
import com.echelon.console.domain.WorkoutPlan
import com.echelon.console.domain.WorkoutSessionState
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class ProgramSetupViewModelTest {
    private val detail = ProgramDetail(
        programId = ProgramId("FAT_BURN"),
        title = "FAT BURN",
        promise = "Sustained calorie-burning work without requiring hard running.",
        defaultSettings = PlanSettings(
            duration = DurationMinutes(45),
            intensity = PlanIntensity.MEDIUM,
            focus = PlanFocus.BALANCED,
            maxSpeed = SpeedTenths(85),
            maxIncline = InclineTenths(80),
            adaptToYou = false,
        ),
        supportedDurations = listOf(12, 30, 45, 50).map(::DurationMinutes),
        speedRange = SpeedRange(SpeedTenths(20), SpeedTenths(120)),
        inclineRange = InclineRange(InclineTenths(0), InclineTenths(120)),
        profile = listOf(
            ProgramSegmentSummary("Warm Up", DurationMinutes(5), SpeedTenths(35), InclineTenths(0)),
        ),
    )

    private val capabilities = DeviceCapabilities(
        duration = DurationLimits(
            min = DurationMinutes(10),
            max = DurationMinutes(60),
            step = DurationMinutes(5),
        ),
        speed = SpeedRange(SpeedTenths(20), SpeedTenths(120)),
        incline = InclineRange(InclineTenths(0), InclineTenths(120)),
    )

    @Test
    fun `initial state is library and opening program is observable as loading then ready`() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        Dispatchers.setMain(dispatcher)
        try {
            val viewModel = viewModel(dispatcher)

            assertEquals(ProgramSetupUiState.Library, viewModel.state.value)

            viewModel.onAction(ProgramSetupAction.OpenProgram(detail.programId))
            assertTrue(viewModel.state.value is ProgramSetupUiState.Loading)

            advanceUntilIdle()

            assertEquals(ProgramSetupUiState.Ready(detail), viewModel.state.value)
        } finally {
            Dispatchers.resetMain()
        }
    }

    @Test
    fun `missing detail becomes unavailable`() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        Dispatchers.setMain(dispatcher)
        try {
            val missingId = ProgramId("MISSING")
            val viewModel = viewModel(
                dispatcher = dispatcher,
                catalog = ProgramDetailCatalog { null },
            )

            viewModel.onAction(ProgramSetupAction.OpenProgram(missingId))
            advanceUntilIdle()

            assertEquals(ProgramSetupUiState.Unavailable(missingId), viewModel.state.value)
        } finally {
            Dispatchers.resetMain()
        }
    }

    @Test
    fun `missing capabilities become device unavailable and cannot start`() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        Dispatchers.setMain(dispatcher)
        try {
            val starter = RecordingStarter()
            val viewModel = viewModel(
                dispatcher = dispatcher,
                starter = starter,
                capabilities = null,
            )

            viewModel.onAction(ProgramSetupAction.OpenProgram(detail.programId))
            advanceUntilIdle()
            viewModel.onAction(ProgramSetupAction.StartDefault)
            advanceUntilIdle()

            assertEquals(ProgramSetupUiState.DeviceUnavailable, viewModel.state.value)
            assertNull(starter.received)
        } finally {
            Dispatchers.resetMain()
        }
    }

    @Test
    fun `make it yours enters personalization and back returns to ready then library`() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        Dispatchers.setMain(dispatcher)
        try {
            val viewModel = viewModel(dispatcher)
            viewModel.onAction(ProgramSetupAction.OpenProgram(detail.programId))
            advanceUntilIdle()

            viewModel.onAction(ProgramSetupAction.MakeItYours)
            assertEquals(
                ProgramSetupUiState.Personalizing(detail, detail.defaultSettings),
                viewModel.state.value,
            )

            viewModel.onAction(ProgramSetupAction.Back)
            assertEquals(ProgramSetupUiState.Ready(detail), viewModel.state.value)

            viewModel.onAction(ProgramSetupAction.Back)
            assertEquals(ProgramSetupUiState.Library, viewModel.state.value)
        } finally {
            Dispatchers.resetMain()
        }
    }

    @Test
    fun `personalization actions update typed settings without viewmodel validation`() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        Dispatchers.setMain(dispatcher)
        try {
            val viewModel = viewModel(dispatcher)
            viewModel.onAction(ProgramSetupAction.OpenProgram(detail.programId))
            advanceUntilIdle()
            viewModel.onAction(ProgramSetupAction.MakeItYours)

            viewModel.onAction(ProgramSetupAction.SetDuration(DurationMinutes(12)))
            viewModel.onAction(ProgramSetupAction.SetIntensity(PlanIntensity.HIGH))
            viewModel.onAction(ProgramSetupAction.SetMaxSpeed(SpeedTenths(121)))
            viewModel.onAction(ProgramSetupAction.SetMaxIncline(InclineTenths(-1)))
            viewModel.onAction(ProgramSetupAction.SetFocus(PlanFocus.MORE_SPEED))
            viewModel.onAction(ProgramSetupAction.SetAdaptToYou(true))

            val state = viewModel.state.value as ProgramSetupUiState.Personalizing
            assertEquals(
                PlanSettings(
                    duration = DurationMinutes(12),
                    intensity = PlanIntensity.HIGH,
                    focus = PlanFocus.MORE_SPEED,
                    maxSpeed = SpeedTenths(121),
                    maxIncline = InclineTenths(-1),
                    adaptToYou = true,
                ),
                state.settings,
            )
        } finally {
            Dispatchers.resetMain()
        }
    }

    @Test
    fun `start default forwards exact default plan and becomes started`() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        Dispatchers.setMain(dispatcher)
        try {
            val starter = RecordingStarter()
            val viewModel = viewModel(dispatcher = dispatcher, starter = starter)
            viewModel.onAction(ProgramSetupAction.OpenProgram(detail.programId))
            advanceUntilIdle()

            viewModel.onAction(ProgramSetupAction.StartDefault)
            advanceUntilIdle()

            val expected = detail.let {
                com.echelon.console.domain.WorkoutPlan(it.programId, it.defaultSettings)
            }
            assertEquals(expected, starter.received?.plan)
            assertEquals(ProgramSetupUiState.Started(starter.received!!), viewModel.state.value)
        } finally {
            Dispatchers.resetMain()
        }
    }

    @Test
    fun `surprise default start does not start the static profile before a draft is accepted`() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        Dispatchers.setMain(dispatcher)
        try {
            val catalog = StaticProgramCatalog()
            val coordinator = InMemoryWorkoutSessionCoordinator(catalog)
            val viewModel = ProgramSetupViewModel(
                getProgramDetail = GetProgramDetail(catalog),
                startWorkout = StartWorkout(coordinator, catalog),
                startSurpriseWorkoutDraft = StartSurpriseWorkoutDraft(coordinator),
                generateSurpriseWorkoutDraft = GenerateSurpriseWorkoutDraft(),
                startFiveKReadySessionDraft = StartFiveKReadySessionDraft(coordinator),
                generateFiveKReadySessionDraft = GenerateFiveKReadySessionDraft(),
                startVerticalWorkoutDraft = StartVerticalWorkoutDraft(coordinator),
                generateVerticalWorkoutDraft = GenerateVerticalWorkoutDraft(),
                startZone2WorkoutPreview = StartZone2WorkoutPreview(catalog, coordinator),
                startCalorieTargetPreview = StartCalorieTargetPreview(catalog, coordinator),
                capabilities = capabilities,
                dispatcher = dispatcher,
            )

            viewModel.onAction(ProgramSetupAction.OpenProgram(ProgramId("SURPRISE_ME")))
            advanceUntilIdle()
            viewModel.onAction(ProgramSetupAction.StartDefault)
            advanceUntilIdle()

            assertTrue(viewModel.state.value !is ProgramSetupUiState.Started)
            assertNull(coordinator.currentState())
        } finally {
            Dispatchers.resetMain()
        }
    }

    @Test
    fun `surprise configuration uses detail baseline duration and caps for generation`() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        Dispatchers.setMain(dispatcher)
        try {
            val customDetail = detail.copy(
                programId = ProgramId("SURPRISE_ME"),
                title = "SURPRISE ME",
                defaultSettings = detail.defaultSettings.copy(
                    duration = DurationMinutes(30),
                    maxSpeed = SpeedTenths(60),
                    maxIncline = InclineTenths(70),
                ),
                previewMode = ProgramPreviewMode.GENERATED_PREVIEW,
            )
            val catalog = ProgramDetailCatalog { programId ->
                customDetail.takeIf { programId == customDetail.programId }
            }
            val coordinator = InMemoryWorkoutSessionCoordinator(catalog)
            val viewModel = ProgramSetupViewModel(
                getProgramDetail = GetProgramDetail(catalog),
                startWorkout = StartWorkout(coordinator, catalog),
                startSurpriseWorkoutDraft = StartSurpriseWorkoutDraft(coordinator),
                generateSurpriseWorkoutDraft = GenerateSurpriseWorkoutDraft(),
                startFiveKReadySessionDraft = StartFiveKReadySessionDraft(coordinator),
                generateFiveKReadySessionDraft = GenerateFiveKReadySessionDraft(),
                startVerticalWorkoutDraft = StartVerticalWorkoutDraft(coordinator),
                generateVerticalWorkoutDraft = GenerateVerticalWorkoutDraft(),
                startZone2WorkoutPreview = StartZone2WorkoutPreview(catalog, coordinator),
                startCalorieTargetPreview = StartCalorieTargetPreview(catalog, coordinator),
                capabilities = capabilities,
                dispatcher = dispatcher,
            )

            viewModel.onAction(ProgramSetupAction.OpenProgram(customDetail.programId))
            advanceUntilIdle()
            viewModel.onAction(ProgramSetupAction.MakeItYours)

            val configuring = viewModel.state.value as ProgramSetupUiState.Configuring
            assertEquals(DurationMinutes(30), configuring.duration)
            assertEquals(SpeedTenths(60), configuring.userMaxSpeed)
            assertEquals(InclineTenths(70), configuring.userMaxIncline)

            viewModel.onAction(ProgramSetupAction.GenerateSurprisePreview)

            val preview = viewModel.state.value as ProgramSetupUiState.DraftPreview
            assertEquals(30, preview.draft.metadata.durationMinutes)
            assertEquals(SpeedTenths(60), preview.draft.effectiveSpeedCap)
            assertEquals(InclineTenths(70), preview.draft.effectiveInclineCap)
        } finally {
            Dispatchers.resetMain()
        }
    }

    @Test
    fun `unsupported surprise detail duration falls back with explicit copy`() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        Dispatchers.setMain(dispatcher)
        try {
            val customDetail = detail.copy(
                programId = ProgramId("SURPRISE_ME"),
                title = "SURPRISE ME",
                defaultSettings = detail.defaultSettings.copy(duration = DurationMinutes(1)),
                supportedDurations = listOf(DurationMinutes(1)),
                previewMode = ProgramPreviewMode.GENERATED_PREVIEW,
            )
            val catalog = ProgramDetailCatalog { programId ->
                customDetail.takeIf { programId == customDetail.programId }
            }
            val coordinator = InMemoryWorkoutSessionCoordinator(catalog)
            val viewModel = ProgramSetupViewModel(
                getProgramDetail = GetProgramDetail(catalog),
                startWorkout = StartWorkout(coordinator, catalog),
                startSurpriseWorkoutDraft = StartSurpriseWorkoutDraft(coordinator),
                generateSurpriseWorkoutDraft = GenerateSurpriseWorkoutDraft(),
                startFiveKReadySessionDraft = StartFiveKReadySessionDraft(coordinator),
                generateFiveKReadySessionDraft = GenerateFiveKReadySessionDraft(),
                startVerticalWorkoutDraft = StartVerticalWorkoutDraft(coordinator),
                generateVerticalWorkoutDraft = GenerateVerticalWorkoutDraft(),
                startZone2WorkoutPreview = StartZone2WorkoutPreview(catalog, coordinator),
                startCalorieTargetPreview = StartCalorieTargetPreview(catalog, coordinator),
                capabilities = capabilities,
                dispatcher = dispatcher,
            )

            viewModel.onAction(ProgramSetupAction.OpenProgram(customDetail.programId))
            advanceUntilIdle()
            viewModel.onAction(ProgramSetupAction.MakeItYours)

            val configuring = viewModel.state.value as ProgramSetupUiState.Configuring
            assertEquals(DurationMinutes(20), configuring.duration)
            assertEquals(
                "Default duration unavailable; using 20 minutes",
                configuring.errorMessage,
            )
        } finally {
            Dispatchers.resetMain()
        }
    }

    @Test
    fun `surprise configuring generates draft regenerates and accepts the exact profile`() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        Dispatchers.setMain(dispatcher)
        try {
            val catalog = StaticProgramCatalog()
            val coordinator = InMemoryWorkoutSessionCoordinator(catalog)
            val viewModel = surpriseViewModel(dispatcher, catalog, coordinator)

            viewModel.onAction(ProgramSetupAction.OpenProgram(ProgramId("SURPRISE_ME")))
            advanceUntilIdle()
            viewModel.onAction(ProgramSetupAction.MakeItYours)
            viewModel.onAction(ProgramSetupAction.SetSurpriseDuration(DurationMinutes(45)))
            viewModel.onAction(ProgramSetupAction.SetSurpriseEffort(SurpriseWorkoutEffort.HARD))
            viewModel.onAction(ProgramSetupAction.GenerateSurprisePreview)

            val firstPreview = viewModel.state.value as ProgramSetupUiState.DraftPreview
            assertEquals(45, firstPreview.draft.metadata.durationMinutes)
            assertEquals(SurpriseWorkoutEffort.HARD, firstPreview.draft.metadata.effort)
            assertEquals(0, firstPreview.draft.metadata.regenerationIndex)
            assertEquals("anonymous-baseline-r1", firstPreview.draft.metadata.userProfileRevision)
            assertNull(coordinator.currentState())

            viewModel.onAction(ProgramSetupAction.RegenerateSurprisePreview)
            val regenerated = viewModel.state.value as ProgramSetupUiState.DraftPreview
            assertEquals(1, regenerated.draft.metadata.regenerationIndex)
            assertNotEquals(firstPreview.draft.profile, regenerated.draft.profile)
            assertNull(coordinator.currentState())

            viewModel.onAction(ProgramSetupAction.AcceptSurprisePlan)

            val started = viewModel.state.value as ProgramSetupUiState.Started
            assertEquals(ProgramPreviewMode.GENERATED_PREVIEW, started.previewMode)
            val running = coordinator.currentState() as WorkoutSessionState.Running
            assertEquals(
                regenerated.draft.profile.map { it.name },
                running.timeline.segments.map { it.name },
            )
            assertEquals(
                regenerated.draft.profile.map { it.duration.value * 60 },
                running.timeline.segments.map { it.durationSeconds },
            )
            assertEquals(
                regenerated.draft.profile.map { it.speed.value },
                running.timeline.segments.map { it.targetSpeed.value },
            )
            assertEquals(
                regenerated.draft.profile.map { it.incline.value },
                running.timeline.segments.map { it.targetIncline.value },
            )
        } finally {
            Dispatchers.resetMain()
        }
    }

    @Test
    fun `surprise back preserves preview selection and regeneration index`() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        Dispatchers.setMain(dispatcher)
        try {
            val catalog = StaticProgramCatalog()
            val viewModel = surpriseViewModel(dispatcher, catalog)
            viewModel.onAction(ProgramSetupAction.OpenProgram(ProgramId("SURPRISE_ME")))
            advanceUntilIdle()
            viewModel.onAction(ProgramSetupAction.MakeItYours)
            viewModel.onAction(ProgramSetupAction.SetSurpriseDuration(DurationMinutes(30)))
            viewModel.onAction(ProgramSetupAction.SetSurpriseEffort(SurpriseWorkoutEffort.BURN))
            viewModel.onAction(ProgramSetupAction.GenerateSurprisePreview)
            viewModel.onAction(ProgramSetupAction.RegenerateSurprisePreview)

            viewModel.onAction(ProgramSetupAction.Back)
            val configuring = viewModel.state.value as ProgramSetupUiState.Configuring
            assertEquals(DurationMinutes(30), configuring.duration)
            assertEquals(SurpriseWorkoutEffort.BURN, configuring.effort)
            assertEquals(1, configuring.regenerationIndex)

            viewModel.onAction(ProgramSetupAction.Back)
            assertTrue(viewModel.state.value is ProgramSetupUiState.Ready)
        } finally {
            Dispatchers.resetMain()
        }
    }

    @Test
    fun `surprise generation rejects missing capabilities and unsafe machine caps`() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        Dispatchers.setMain(dispatcher)
        try {
            val missingCapabilitiesCatalog = StaticProgramCatalog()
            val missingCapabilitiesCoordinator = InMemoryWorkoutSessionCoordinator(missingCapabilitiesCatalog)
            val missingCapabilitiesViewModel = ProgramSetupViewModel(
                getProgramDetail = GetProgramDetail(missingCapabilitiesCatalog),
                startWorkout = StartWorkout(missingCapabilitiesCoordinator, missingCapabilitiesCatalog),
                startSurpriseWorkoutDraft = StartSurpriseWorkoutDraft(missingCapabilitiesCoordinator),
                generateSurpriseWorkoutDraft = GenerateSurpriseWorkoutDraft(),
                startFiveKReadySessionDraft = StartFiveKReadySessionDraft(missingCapabilitiesCoordinator),
                generateFiveKReadySessionDraft = GenerateFiveKReadySessionDraft(),
                startVerticalWorkoutDraft = StartVerticalWorkoutDraft(missingCapabilitiesCoordinator),
                generateVerticalWorkoutDraft = GenerateVerticalWorkoutDraft(),
                startZone2WorkoutPreview = StartZone2WorkoutPreview(
                    missingCapabilitiesCatalog,
                    missingCapabilitiesCoordinator,
                ),
                startCalorieTargetPreview = StartCalorieTargetPreview(
                    missingCapabilitiesCatalog,
                    missingCapabilitiesCoordinator,
                ),
                capabilities = null,
                dispatcher = dispatcher,
            )
            missingCapabilitiesViewModel.onAction(ProgramSetupAction.OpenProgram(ProgramId("SURPRISE_ME")))
            advanceUntilIdle()
            missingCapabilitiesViewModel.onAction(ProgramSetupAction.MakeItYours)
            assertEquals(ProgramSetupUiState.DeviceUnavailable, missingCapabilitiesViewModel.state.value)
            assertNull(missingCapabilitiesCoordinator.currentState())

            val unsafeCapabilities = capabilities.copy(
                speed = SpeedRange(SpeedTenths(20), SpeedTenths(20)),
            )
            val unsafeCatalog = StaticProgramCatalog()
            val unsafeCoordinator = InMemoryWorkoutSessionCoordinator(unsafeCatalog)
            val unsafeViewModel = ProgramSetupViewModel(
                getProgramDetail = GetProgramDetail(unsafeCatalog),
                startWorkout = StartWorkout(unsafeCoordinator, unsafeCatalog),
                startSurpriseWorkoutDraft = StartSurpriseWorkoutDraft(unsafeCoordinator),
                generateSurpriseWorkoutDraft = GenerateSurpriseWorkoutDraft(),
                startFiveKReadySessionDraft = StartFiveKReadySessionDraft(unsafeCoordinator),
                generateFiveKReadySessionDraft = GenerateFiveKReadySessionDraft(),
                startVerticalWorkoutDraft = StartVerticalWorkoutDraft(unsafeCoordinator),
                generateVerticalWorkoutDraft = GenerateVerticalWorkoutDraft(),
                startZone2WorkoutPreview = StartZone2WorkoutPreview(unsafeCatalog, unsafeCoordinator),
                startCalorieTargetPreview = StartCalorieTargetPreview(unsafeCatalog, unsafeCoordinator),
                capabilities = unsafeCapabilities,
                dispatcher = dispatcher,
            )
            unsafeViewModel.onAction(ProgramSetupAction.OpenProgram(ProgramId("SURPRISE_ME")))
            advanceUntilIdle()
            unsafeViewModel.onAction(ProgramSetupAction.StartDefault)
            val configuring = unsafeViewModel.state.value as ProgramSetupUiState.Configuring
            assertTrue(configuring.generationFailed)

            unsafeViewModel.onAction(ProgramSetupAction.GenerateSurprisePreview)
            assertTrue((unsafeViewModel.state.value as ProgramSetupUiState.Configuring).generationFailed)
            unsafeViewModel.onAction(ProgramSetupAction.ChangeSurpriseSettings)
            assertEquals(configuring.copy(generationFailed = false), unsafeViewModel.state.value)
            assertNull(unsafeCoordinator.currentState())
        } finally {
            Dispatchers.resetMain()
        }
    }

    @Test
    fun `surprise accept failure is safe when another workout is active`() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        Dispatchers.setMain(dispatcher)
        try {
            val catalog = StaticProgramCatalog()
            val coordinator = InMemoryWorkoutSessionCoordinator(catalog)
            val startResult = StartWorkout(coordinator, catalog)(
                WorkoutPlan(
                    ProgramId("FAT_BURN"),
                    requireNotNull(catalog.findProgramDetail(ProgramId("FAT_BURN"))).defaultSettings,
                ),
                capabilities,
            )
            assertTrue(startResult is com.echelon.console.application.usecase.StartWorkoutResult.Valid)

            val viewModel = surpriseViewModel(dispatcher, catalog, coordinator)
            viewModel.onAction(ProgramSetupAction.OpenProgram(ProgramId("SURPRISE_ME")))
            advanceUntilIdle()
            viewModel.onAction(ProgramSetupAction.StartDefault)
            viewModel.onAction(ProgramSetupAction.AcceptSurprisePlan)

            assertEquals(
                ProgramSetupUiState.Error("Unable to start this plan"),
                viewModel.state.value,
            )
            assertTrue(coordinator.currentState() is WorkoutSessionState.Running)
        } finally {
            Dispatchers.resetMain()
        }
    }

    @Test
    fun `back from started returns to library`() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        Dispatchers.setMain(dispatcher)
        try {
            val viewModel = viewModel(dispatcher = dispatcher)
            viewModel.onAction(ProgramSetupAction.OpenProgram(detail.programId))
            advanceUntilIdle()
            viewModel.onAction(ProgramSetupAction.StartDefault)
            advanceUntilIdle()

            assertTrue(viewModel.state.value is ProgramSetupUiState.Started)

            viewModel.onAction(ProgramSetupAction.Back)

            assertEquals(ProgramSetupUiState.Library, viewModel.state.value)
        } finally {
            Dispatchers.resetMain()
        }
    }

    @Test
    fun `valid customized plan forwards exact settings and becomes started`() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        Dispatchers.setMain(dispatcher)
        try {
            val starter = RecordingStarter()
            val viewModel = viewModel(dispatcher = dispatcher, starter = starter)
            viewModel.onAction(ProgramSetupAction.OpenProgram(detail.programId))
            advanceUntilIdle()
            viewModel.onAction(ProgramSetupAction.MakeItYours)
            val expectedSettings = PlanSettings(
                duration = DurationMinutes(50),
                intensity = PlanIntensity.HIGH,
                focus = PlanFocus.MORE_INCLINE,
                maxSpeed = SpeedTenths(90),
                maxIncline = InclineTenths(100),
                adaptToYou = true,
            )
            viewModel.onAction(ProgramSetupAction.SetDuration(expectedSettings.duration))
            viewModel.onAction(ProgramSetupAction.SetIntensity(expectedSettings.intensity))
            viewModel.onAction(ProgramSetupAction.SetFocus(expectedSettings.focus))
            viewModel.onAction(ProgramSetupAction.SetMaxSpeed(expectedSettings.maxSpeed))
            viewModel.onAction(ProgramSetupAction.SetMaxIncline(expectedSettings.maxIncline))
            viewModel.onAction(ProgramSetupAction.SetAdaptToYou(expectedSettings.adaptToYou))

            viewModel.onAction(ProgramSetupAction.StartCustomized)
            advanceUntilIdle()

            assertEquals(
                com.echelon.console.domain.WorkoutPlan(detail.programId, expectedSettings),
                starter.received?.plan,
            )
            assertTrue(viewModel.state.value is ProgramSetupUiState.Started)
        } finally {
            Dispatchers.resetMain()
        }
    }

    @Test
    fun `invalid customized plan stays personalizing with field errors and does not start`() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        Dispatchers.setMain(dispatcher)
        try {
            val starter = RecordingStarter()
            val viewModel = viewModel(dispatcher = dispatcher, starter = starter)
            viewModel.onAction(ProgramSetupAction.OpenProgram(detail.programId))
            advanceUntilIdle()
            viewModel.onAction(ProgramSetupAction.MakeItYours)
            viewModel.onAction(ProgramSetupAction.SetMaxSpeed(SpeedTenths(121)))

            viewModel.onAction(ProgramSetupAction.StartCustomized)
            advanceUntilIdle()

            val state = viewModel.state.value as ProgramSetupUiState.Personalizing
            assertTrue(state.fieldErrors.isNotEmpty())
            assertNull(starter.received)
        } finally {
            Dispatchers.resetMain()
        }
    }

    @Test
    fun `load cancellation is not converted to an error state`() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        Dispatchers.setMain(dispatcher)
        try {
            val viewModel = viewModel(
                dispatcher = dispatcher,
                catalog = ProgramDetailCatalog { throw CancellationException("cancelled") },
            )

            viewModel.onAction(ProgramSetupAction.OpenProgram(detail.programId))
            advanceUntilIdle()

            assertEquals(ProgramSetupUiState.Loading(detail.programId), viewModel.state.value)
        } finally {
            Dispatchers.resetMain()
        }
    }

    @Test
    fun `start cancellation is not converted to an error state`() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        Dispatchers.setMain(dispatcher)
        try {
            val viewModel = viewModel(
                dispatcher = dispatcher,
                starter = CancellationStarter(),
            )

            viewModel.onAction(ProgramSetupAction.OpenProgram(detail.programId))
            advanceUntilIdle()
            viewModel.onAction(ProgramSetupAction.StartDefault)
            advanceUntilIdle()

            assertEquals(ProgramSetupUiState.Ready(detail), viewModel.state.value)
        } finally {
            Dispatchers.resetMain()
        }
    }

    @Test
    fun `load and start failures become safe error states`() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        Dispatchers.setMain(dispatcher)
        try {
            val loadingFailure = viewModel(
                dispatcher = dispatcher,
                catalog = ProgramDetailCatalog { throw IllegalStateException("private stack") },
            )
            loadingFailure.onAction(ProgramSetupAction.OpenProgram(detail.programId))
            advanceUntilIdle()
            assertEquals(
                ProgramSetupUiState.Error("Unable to load program detail"),
                loadingFailure.state.value,
            )

            val startFailure = viewModel(
                dispatcher = dispatcher,
                starter = RecordingStarter(
                    WorkoutSessionStarterResult.Failed(
                        WorkoutSessionStartFailure.ActiveSessionExists,
                    ),
                ),
            )
            startFailure.onAction(ProgramSetupAction.OpenProgram(detail.programId))
            advanceUntilIdle()
            startFailure.onAction(ProgramSetupAction.StartDefault)
            advanceUntilIdle()
            assertEquals(
                ProgramSetupUiState.Error("Unable to start workout"),
                startFailure.state.value,
            )
        } finally {
            Dispatchers.resetMain()
        }
    }

    @Test
    fun `back from unavailable returns to library`() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        Dispatchers.setMain(dispatcher)
        try {
            val viewModel = viewModel(
                dispatcher = dispatcher,
                catalog = ProgramDetailCatalog { null },
            )
            viewModel.onAction(ProgramSetupAction.OpenProgram(ProgramId("MISSING")))
            advanceUntilIdle()

            viewModel.onAction(ProgramSetupAction.Back)

            assertEquals(ProgramSetupUiState.Library, viewModel.state.value)
        } finally {
            Dispatchers.resetMain()
        }
    }

    @Test
    fun `back from device unavailable returns to library`() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        Dispatchers.setMain(dispatcher)
        try {
            val viewModel = viewModel(dispatcher = dispatcher, capabilities = null)
            viewModel.onAction(ProgramSetupAction.OpenProgram(detail.programId))
            advanceUntilIdle()
            viewModel.onAction(ProgramSetupAction.StartDefault)

            viewModel.onAction(ProgramSetupAction.Back)

            assertEquals(ProgramSetupUiState.Library, viewModel.state.value)
        } finally {
            Dispatchers.resetMain()
        }
    }

    @Test
    fun `back from error returns to library`() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        Dispatchers.setMain(dispatcher)
        try {
            val viewModel = viewModel(
                dispatcher = dispatcher,
                catalog = ProgramDetailCatalog { throw IllegalStateException("private stack") },
            )
            viewModel.onAction(ProgramSetupAction.OpenProgram(detail.programId))
            advanceUntilIdle()

            viewModel.onAction(ProgramSetupAction.Back)

            assertEquals(ProgramSetupUiState.Library, viewModel.state.value)
        } finally {
            Dispatchers.resetMain()
        }
    }

    private fun viewModel(
        dispatcher: CoroutineDispatcher,
        catalog: ProgramDetailCatalog = ProgramDetailCatalog { detail },
        starter: WorkoutSessionStarter = RecordingStarter(),
        capabilities: DeviceCapabilities? = this.capabilities,
    ): ProgramSetupViewModel = ProgramSetupViewModel(
        getProgramDetail = GetProgramDetail(catalog),
        startWorkout = StartWorkout(starter, catalog),
        startSurpriseWorkoutDraft = StartSurpriseWorkoutDraft(InMemoryWorkoutSessionCoordinator(catalog)),
        generateSurpriseWorkoutDraft = GenerateSurpriseWorkoutDraft(),
        startFiveKReadySessionDraft = StartFiveKReadySessionDraft(InMemoryWorkoutSessionCoordinator(catalog)),
        generateFiveKReadySessionDraft = GenerateFiveKReadySessionDraft(),
        startVerticalWorkoutDraft = StartVerticalWorkoutDraft(InMemoryWorkoutSessionCoordinator(catalog)),
        generateVerticalWorkoutDraft = GenerateVerticalWorkoutDraft(),
        startZone2WorkoutPreview = StartZone2WorkoutPreview(catalog, InMemoryWorkoutSessionCoordinator(catalog)),
        startCalorieTargetPreview = StartCalorieTargetPreview(catalog, InMemoryWorkoutSessionCoordinator(catalog)),
        capabilities = capabilities,
        dispatcher = dispatcher,
    )

    private fun surpriseViewModel(
        dispatcher: CoroutineDispatcher,
        catalog: ProgramDetailCatalog,
        coordinator: InMemoryWorkoutSessionCoordinator = InMemoryWorkoutSessionCoordinator(catalog),
    ): ProgramSetupViewModel = ProgramSetupViewModel(
        getProgramDetail = GetProgramDetail(catalog),
        startWorkout = StartWorkout(coordinator, catalog),
        startSurpriseWorkoutDraft = StartSurpriseWorkoutDraft(coordinator),
        generateSurpriseWorkoutDraft = GenerateSurpriseWorkoutDraft(),
        startFiveKReadySessionDraft = StartFiveKReadySessionDraft(coordinator),
        generateFiveKReadySessionDraft = GenerateFiveKReadySessionDraft(),
        startVerticalWorkoutDraft = StartVerticalWorkoutDraft(coordinator),
        generateVerticalWorkoutDraft = GenerateVerticalWorkoutDraft(),
        startZone2WorkoutPreview = StartZone2WorkoutPreview(catalog, coordinator),
        startCalorieTargetPreview = StartCalorieTargetPreview(catalog, coordinator),
        capabilities = capabilities,
        dispatcher = dispatcher,
    )

    private class RecordingStarter(
        private val result: WorkoutSessionStarterResult = testStartedWorkoutResult(),
    ) : WorkoutSessionStarter {
        var received: ValidatedWorkoutPlan? = null

        override fun start(plan: ValidatedWorkoutPlan): WorkoutSessionStarterResult {
            received = plan
            return result
        }
    }

    private class CancellationStarter : WorkoutSessionStarter {
        override fun start(plan: ValidatedWorkoutPlan): WorkoutSessionStarterResult {
            throw CancellationException("cancelled")
        }
    }
}
