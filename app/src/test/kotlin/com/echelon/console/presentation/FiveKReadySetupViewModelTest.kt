package com.echelon.console.presentation

import com.echelon.console.application.usecase.InMemoryWorkoutSessionCoordinator
import com.echelon.console.data.StaticProgramCatalog
import com.echelon.console.domain.DeviceCapabilities
import com.echelon.console.domain.DurationLimits
import com.echelon.console.domain.DurationMinutes
import com.echelon.console.domain.InclineRange
import com.echelon.console.domain.InclineTenths
import com.echelon.console.domain.ProgramId
import com.echelon.console.domain.ProgramPreviewMode
import com.echelon.console.domain.SpeedRange
import com.echelon.console.domain.SpeedTenths
import com.echelon.console.domain.WorkoutSessionState
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class FiveKReadySetupViewModelTest {
    private val capabilities = DeviceCapabilities(
        duration = DurationLimits(
            min = DurationMinutes(10),
            max = DurationMinutes(60),
            step = DurationMinutes(5),
        ),
        speed = SpeedRange(SpeedTenths(20), SpeedTenths(120)),
        incline = InclineRange(InclineTenths(0), InclineTenths(150)),
    )

    @Test
    fun `5K make it yours also enters configuring without starting`() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        Dispatchers.setMain(dispatcher)
        try {
            val catalog = StaticProgramCatalog()
            val coordinator = InMemoryWorkoutSessionCoordinator(catalog)
            val viewModel = viewModel(dispatcher, catalog, coordinator)
            viewModel.onAction(ProgramSetupAction.OpenProgram(ProgramId("5K_READY")))
            advanceUntilIdle()
            viewModel.onAction(ProgramSetupAction.MakeItYours)

            assertTrue(viewModel.state.value is ProgramSetupUiState.FiveKReadyConfiguring)
            assertNull(coordinator.currentState())
        } finally {
            Dispatchers.resetMain()
        }
    }

    @Test
    fun `5K default enters configuring without starting static profile and accepts exact generated draft`() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        Dispatchers.setMain(dispatcher)
        try {
            val catalog = StaticProgramCatalog()
            val coordinator = InMemoryWorkoutSessionCoordinator(catalog)
            val viewModel = viewModel(dispatcher, catalog, coordinator)

            viewModel.onAction(ProgramSetupAction.OpenProgram(ProgramId("5K_READY")))
            advanceUntilIdle()
            viewModel.onAction(ProgramSetupAction.StartDefault)

            val configuring = viewModel.state.value as ProgramSetupUiState.FiveKReadyConfiguring
            assertEquals(DurationMinutes(30), configuring.duration)
            assertEquals("", configuring.baselinePaceText)
            assertEquals(SpeedTenths(60), configuring.userMaxSpeed)
            assertEquals(SpeedTenths(120), configuring.machineMaxSpeed)
            assertNull(coordinator.currentState())

            viewModel.onAction(ProgramSetupAction.SetFiveKReadyDuration(DurationMinutes(20)))
            viewModel.onAction(ProgramSetupAction.SetFiveKReadyBaselinePace("4.0"))
            viewModel.onAction(ProgramSetupAction.GenerateFiveKReadyPreview)

            val preview = viewModel.state.value as ProgramSetupUiState.FiveKReadyDraftPreview
            assertEquals(20, preview.draft.metadata.durationMinutes)
            assertEquals(SpeedTenths(40), preview.draft.metadata.baselinePace.speed)
            assertEquals(
                com.echelon.console.domain.FiveKReadyBaselineSource.USER_ENTERED,
                preview.draft.metadata.baselineSource,
            )
            assertNull(coordinator.currentState())

            viewModel.onAction(ProgramSetupAction.Back)
            val preserved = viewModel.state.value as ProgramSetupUiState.FiveKReadyConfiguring
            assertEquals(DurationMinutes(20), preserved.duration)
            assertEquals("4.0", preserved.baselinePaceText)
            assertEquals(SpeedTenths(60), preserved.userMaxSpeed)
            assertEquals(SpeedTenths(120), preserved.machineMaxSpeed)

            viewModel.onAction(ProgramSetupAction.GenerateFiveKReadyPreview)
            val acceptedDraft = viewModel.state.value
                .let { it as ProgramSetupUiState.FiveKReadyDraftPreview }
                .draft
            viewModel.onAction(ProgramSetupAction.AcceptFiveKReadyPlan)

            val started = viewModel.state.value as ProgramSetupUiState.Started
            assertEquals(ProgramPreviewMode.BASELINE_PREVIEW, started.previewMode)
            val running = coordinator.currentState() as WorkoutSessionState.Running
            assertEquals(ProgramId("5K_READY"), running.timeline.programId)
            assertEquals(
                acceptedDraft.profile.map { it.name },
                running.timeline.segments.map { it.name },
            )
            assertEquals(
                acceptedDraft.profile.map { it.duration.value * 60 },
                running.timeline.segments.map { it.durationSeconds },
            )
            assertEquals(
                acceptedDraft.profile.map { it.speed.value },
                running.timeline.segments.map { it.targetSpeed.value },
            )
            assertEquals(
                acceptedDraft.profile.map { it.incline.value },
                running.timeline.segments.map { it.targetIncline.value },
            )
        } finally {
            Dispatchers.resetMain()
        }
    }

    @Test
    fun `5K missing or unsafe baseline stays configuring and never starts`() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        Dispatchers.setMain(dispatcher)
        try {
            val catalog = StaticProgramCatalog()
            val coordinator = InMemoryWorkoutSessionCoordinator(catalog)
            val viewModel = viewModel(dispatcher, catalog, coordinator)
            viewModel.onAction(ProgramSetupAction.OpenProgram(ProgramId("5K_READY")))
            advanceUntilIdle()
            viewModel.onAction(ProgramSetupAction.StartDefault)

            viewModel.onAction(ProgramSetupAction.GenerateFiveKReadyPreview)
            val missing = viewModel.state.value as ProgramSetupUiState.FiveKReadyConfiguring
            assertEquals("Enter your run pace in MPH, for example 4.0.", missing.errorMessage)
            assertTrue(missing.paceRejected)
            assertNull(coordinator.currentState())

            viewModel.onAction(ProgramSetupAction.SetFiveKReadyBaselinePace("2.8"))
            viewModel.onAction(ProgramSetupAction.GenerateFiveKReadyPreview)
            val unsafe = viewModel.state.value as ProgramSetupUiState.FiveKReadyConfiguring
            assertEquals("Enter a pace of 2.9 MPH or more, so the recovery walks can be slower.", unsafe.errorMessage)
            assertTrue(unsafe.paceRejected)
            assertNull(coordinator.currentState())

            viewModel.onAction(ProgramSetupAction.SetFiveKReadyBaselinePace("6.5"))
            assertFalse((viewModel.state.value as ProgramSetupUiState.FiveKReadyConfiguring).paceRejected)
            viewModel.onAction(ProgramSetupAction.GenerateFiveKReadyPreview)
            val fast = viewModel.state.value as ProgramSetupUiState.FiveKReadyConfiguring
            assertEquals("Enter a pace up to 6.0 MPH, the limit used for this workout.", fast.errorMessage)
        } finally {
            Dispatchers.resetMain()
        }
    }

    @Test
    fun `5K baseline accepts one decimal pace but rejects extra precision`() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        Dispatchers.setMain(dispatcher)
        try {
            val catalog = StaticProgramCatalog()
            val coordinator = InMemoryWorkoutSessionCoordinator(catalog)
            val viewModel = viewModel(dispatcher, catalog, coordinator)
            viewModel.onAction(ProgramSetupAction.OpenProgram(ProgramId("5K_READY")))
            advanceUntilIdle()
            viewModel.onAction(ProgramSetupAction.StartDefault)

            viewModel.onAction(ProgramSetupAction.SetFiveKReadyBaselinePace("4.04"))
            viewModel.onAction(ProgramSetupAction.GenerateFiveKReadyPreview)

            val state = viewModel.state.value as ProgramSetupUiState.FiveKReadyConfiguring
            assertEquals("Enter your run pace in MPH, for example 4.0.", state.errorMessage)
            assertNull(coordinator.currentState())
        } finally {
            Dispatchers.resetMain()
        }
    }

    @Test
    fun `5K unsupported machine speed reports capability failure without starting`() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        Dispatchers.setMain(dispatcher)
        try {
            val catalog = StaticProgramCatalog()
            val coordinator = InMemoryWorkoutSessionCoordinator(catalog)
            val viewModel = viewModel(
                dispatcher = dispatcher,
                catalog = catalog,
                coordinator = coordinator,
                capabilitiesOverride = capabilities.copy(
                    speed = SpeedRange(SpeedTenths(20), SpeedTenths(27)),
                ),
            )
            viewModel.onAction(ProgramSetupAction.OpenProgram(ProgramId("5K_READY")))
            advanceUntilIdle()
            viewModel.onAction(ProgramSetupAction.StartDefault)
            viewModel.onAction(ProgramSetupAction.SetFiveKReadyBaselinePace("4.0"))
            viewModel.onAction(ProgramSetupAction.GenerateFiveKReadyPreview)

            val state = viewModel.state.value as ProgramSetupUiState.FiveKReadyConfiguring
            assertEquals("THIS PLAN DOES NOT FIT YOUR SPEED AND INCLINE LIMITS", state.errorMessage)
            assertFalse("the pace is not what needs fixing", state.paceRejected)
            assertNull(coordinator.currentState())
        } finally {
            Dispatchers.resetMain()
        }
    }

    private fun viewModel(
        dispatcher: CoroutineDispatcher,
        catalog: StaticProgramCatalog,
        coordinator: InMemoryWorkoutSessionCoordinator,
        capabilitiesOverride: DeviceCapabilities = capabilities,
    ): ProgramSetupViewModel = createProgramSetupViewModel(
        catalog = catalog,
        coordinator = coordinator,
        capabilities = capabilitiesOverride,
        dispatcher = dispatcher,
    )
}
