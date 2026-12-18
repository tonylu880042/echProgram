package com.echelon.console.presentation

import com.echelon.console.application.usecase.AnnounceVoiceCues
import com.echelon.console.application.usecase.EquipmentController
import com.echelon.console.application.usecase.InMemoryWorkoutSessionCoordinator
import com.echelon.console.application.usecase.VoicePlayer
import com.echelon.console.application.usecase.GetProgramDetail
import com.echelon.console.application.usecase.ProgramDetailCatalog
import com.echelon.console.application.usecase.WorkoutSessionCommandFailure
import com.echelon.console.application.usecase.WorkoutSessionCommandResult
import com.echelon.console.application.usecase.WorkoutSessionController
import com.echelon.console.application.usecase.WorkoutSessionStarterResult
import com.echelon.console.domain.DeviceCapabilities
import com.echelon.console.domain.DurationLimits
import com.echelon.console.domain.DurationMinutes
import com.echelon.console.domain.EffortLevel
import com.echelon.console.domain.EquipmentConnection
import com.echelon.console.domain.EquipmentControlState
import com.echelon.console.domain.EquipmentDescriptor
import com.echelon.console.domain.EquipmentInclineLevel
import com.echelon.console.domain.EquipmentReadState
import com.echelon.console.domain.EquipmentSpeed
import com.echelon.console.domain.EquipmentSpeedUnit
import com.echelon.console.domain.EquipmentTelemetry
import com.echelon.console.domain.EquipmentType
import com.echelon.console.domain.InclineRange
import com.echelon.console.domain.InclineTenths
import com.echelon.console.domain.PlanFocus
import com.echelon.console.domain.PlanIntensity
import com.echelon.console.domain.PlanSettings
import com.echelon.console.domain.ProgramDetail
import com.echelon.console.domain.ProgramId
import com.echelon.console.domain.ProgramPreviewMode
import com.echelon.console.domain.ProgramSegmentSummary
import com.echelon.console.domain.SegmentOutcome
import com.echelon.console.domain.SpeedKmh
import com.echelon.console.domain.SpeedRange
import com.echelon.console.domain.SpeedTenths
import com.echelon.console.domain.ValidatedWorkoutPlan
import com.echelon.console.domain.ValidatedWorkoutPlanResult
import com.echelon.console.domain.WorkoutOutcome
import com.echelon.console.domain.WorkoutPlan
import com.echelon.console.domain.WorkoutSessionAction
import com.echelon.console.domain.WorkoutSessionError
import com.echelon.console.domain.WorkoutSessionResult
import com.echelon.console.domain.WorkoutSessionState
import com.echelon.console.domain.WorkoutSessionStateMachine
import com.echelon.console.domain.WorkoutSessionStateKind
import com.echelon.console.domain.WorkoutTimeline
import com.echelon.console.domain.WorkoutTimelineAnnotation
import com.echelon.console.domain.WorkoutTimelineSegment
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
class LiveWorkoutViewModelTest {
    @Test
    fun `voice coach speaks each session transition once`() = runTest {
        val coordinator = startedCoordinator()
        val ticks = ManualTickSource()
        val player = RecordingVoicePlayer()
        val viewModel = viewModel(coordinator, ticks, StandardTestDispatcher(testScheduler), voice = coach(player))
        advanceUntilIdle()
        viewModel.attachCurrentSession()

        ticks.emit(110)
        advanceUntilIdle()
        ticks.emit(10)
        advanceUntilIdle()
        viewModel.onAction(LiveWorkoutAction.PauseResume)
        ticks.emit(30)
        advanceUntilIdle()
        viewModel.onAction(LiveWorkoutAction.PauseResume)
        viewModel.onAction(LiveWorkoutAction.SkipSegment)
        viewModel.onAction(LiveWorkoutAction.End)

        assertEquals(
            listOf(
                "WORKOUT_START 0",
                "SEGMENT_PREVIEW 1",
                "SEGMENT_START 1",
                "PAUSED 1",
                "RESUMED 1",
                "SKIPPED 2",
                "ENDED 2",
            ),
            player.spoken,
        )
    }

    @Test
    fun `a session started after the last one ended is announced again`() = runTest {
        val coordinator = startedCoordinator()
        val player = RecordingVoicePlayer()
        val viewModel = viewModel(coordinator, ManualTickSource(), StandardTestDispatcher(testScheduler), voice = coach(player))
        advanceUntilIdle()
        viewModel.onAction(LiveWorkoutAction.End)

        assertTrue(coordinator.start(validatedPlan()) is WorkoutSessionStarterResult.Started)
        viewModel.attachCurrentSession()

        assertEquals(listOf("WORKOUT_START 0", "ENDED 0", "WORKOUT_START 0"), player.spoken)
    }

    @Test
    fun `voice toggle mutes the coach and shows the voice state`() = runTest {
        val coordinator = startedCoordinator()
        val ticks = ManualTickSource()
        val player = RecordingVoicePlayer()
        val viewModel = viewModel(coordinator, ticks, StandardTestDispatcher(testScheduler), voice = coach(player))
        advanceUntilIdle()
        assertEquals(true, assertActive(viewModel.state.value).isVoiceOn)

        viewModel.onAction(LiveWorkoutAction.ToggleVoice)
        ticks.emit(120)
        advanceUntilIdle()

        assertEquals(false, assertActive(viewModel.state.value).isVoiceOn)
        assertEquals(listOf("WORKOUT_START 0"), player.spoken)

        viewModel.onAction(LiveWorkoutAction.ToggleVoice)
        assertEquals(true, assertActive(viewModel.state.value).isVoiceOn)
    }

    @Test
    fun `stopVoice immediately stops queued or active voice playback without muting future sessions`() = runTest {
        val coordinator = startedCoordinator()
        val player = RecordingVoicePlayer()
        val viewModel = viewModel(coordinator, ManualTickSource(), StandardTestDispatcher(testScheduler), voice = coach(player))
        advanceUntilIdle()

        viewModel.stopVoice()

        assertEquals(1, player.stopCalls)
        assertEquals(true, assertActive(viewModel.state.value).isVoiceOn)
    }

    @Test
    fun `equipment controller syncs start manual overrides segment transitions pause resume and stop`() = runTest {
        val coordinator = startedCoordinator()
        val ticks = ManualTickSource()
        val equipment = RecordingEquipmentController()
        val viewModel = LiveWorkoutViewModel(
            controller = coordinator,
            tickSource = ticks,
            dispatcher = StandardTestDispatcher(testScheduler),
            getProgramDetail = GetProgramDetail(ProgramDetailCatalog { null }),
            nowElapsedRealtimeMillis = { 1_000L },
            equipmentController = equipment,
        )
        advanceUntilIdle()

        val initial = assertActive(viewModel.state.value)
        assertEquals(true, initial.deviceControlEnabled)
        assertEquals(
            listOf(
                "START_RECORDING",
                "START",
                "SPEED:${initial.targetSpeed.value}",
                "INCLINE:${initial.targetIncline.value}",
            ),
            equipment.commands,
        )
        equipment.commands.clear()

        viewModel.onAction(LiveWorkoutAction.AdjustSpeed(1))
        assertEquals(SpeedTenths(initial.targetSpeed.value + 1), assertActive(viewModel.state.value).targetSpeed)
        assertEquals(listOf("SPEED:${initial.targetSpeed.value + 1}"), equipment.commands)
        equipment.commands.clear()

        viewModel.onAction(LiveWorkoutAction.SetTargetIncline(InclineTenths(80)))
        assertEquals(InclineTenths(80), assertActive(viewModel.state.value).targetIncline)
        assertEquals(listOf("INCLINE:80"), equipment.commands)
        equipment.commands.clear()

        viewModel.onAction(LiveWorkoutAction.AdjustIncline(-10))
        assertEquals(InclineTenths(70), assertActive(viewModel.state.value).targetIncline)
        assertEquals(listOf("INCLINE:70"), equipment.commands)
        equipment.commands.clear()

        viewModel.onAction(LiveWorkoutAction.PauseResume)
        assertEquals(listOf("STOP"), equipment.commands)
        equipment.commands.clear()

        viewModel.onAction(LiveWorkoutAction.PauseResume)
        val resumed = assertActive(viewModel.state.value)
        assertEquals(
            listOf("START", "SPEED:${resumed.targetSpeed.value}", "INCLINE:${resumed.targetIncline.value}"),
            equipment.commands,
        )
        equipment.commands.clear()

        // Advance past Warm Up (120s) into next segment
        ticks.emit(120)
        advanceUntilIdle()
        val next = assertActive(viewModel.state.value)
        assertEquals(
            listOf("SPEED:${next.targetSpeed.value}", "INCLINE:${next.targetIncline.value}"),
            equipment.commands,
        )
        equipment.commands.clear()

        viewModel.onAction(LiveWorkoutAction.End)
        assertEquals(listOf("STOP", "END_RECORDING:true"), equipment.commands)
    }

    @Test
    fun `ending from paused state still ends recorded session for upload`() = runTest {
        val coordinator = startedCoordinator()
        val equipment = RecordingEquipmentController()
        val viewModel = LiveWorkoutViewModel(
            controller = coordinator,
            tickSource = ManualTickSource(),
            dispatcher = StandardTestDispatcher(testScheduler),
            getProgramDetail = GetProgramDetail(ProgramDetailCatalog { null }),
            nowElapsedRealtimeMillis = { 1_000L },
            equipmentController = equipment,
        )
        advanceUntilIdle()
        equipment.commands.clear()

        viewModel.onAction(LiveWorkoutAction.PauseResume)
        assertEquals(listOf("STOP"), equipment.commands)
        equipment.commands.clear()

        viewModel.onAction(LiveWorkoutAction.End)
        assertEquals(listOf("END_RECORDING:true"), equipment.commands)
    }

    @Test
    fun `hardware speed and incline telemetry updates live targets without echoing commands back`() = runTest {
        var nowMs = 10_000L
        val coordinator = startedCoordinator()
        val equipment = RecordingEquipmentController()
        val viewModel = LiveWorkoutViewModel(
            controller = coordinator,
            tickSource = ManualTickSource(),
            dispatcher = StandardTestDispatcher(testScheduler),
            getProgramDetail = GetProgramDetail(ProgramDetailCatalog { null }),
            nowElapsedRealtimeMillis = { nowMs },
            equipmentController = equipment,
        )
        advanceUntilIdle()
        val initial = assertActive(viewModel.state.value)
        equipment.commands.clear()

        // Machine converges to initial target
        nowMs += 500L
        viewModel.onEquipmentStateChanged(
            readyEquipmentState(
                speedMph = initial.targetSpeed.value / 10.0,
                inclineLevel = initial.targetIncline.value / 10,
                elapsedRealtimeMillis = nowMs,
            ),
        )

        // User presses physical speed (+) and incline (+) buttons on the treadmill
        nowMs += 400L
        viewModel.onEquipmentStateChanged(
            readyEquipmentState(
                speedMph = 5.8,
                inclineLevel = 8,
                elapsedRealtimeMillis = nowMs,
            ),
        )

        val updated = assertActive(viewModel.state.value)
        assertEquals(SpeedTenths(58), updated.targetSpeed)
        assertEquals(InclineTenths(80), updated.targetIncline)
        assertEquals(emptyList<String>(), equipment.commands)

        // Subsequent screen (+) adjusts from the hardware-synced 5.8 -> 5.9
        viewModel.onAction(LiveWorkoutAction.AdjustSpeed(1))
        assertEquals(SpeedTenths(59), assertActive(viewModel.state.value).targetSpeed)
        assertEquals(listOf("SPEED:59"), equipment.commands)
    }

    @Test
    fun `stale telemetry inside settle window does not overwrite an in-flight screen speed command`() = runTest {
        var nowMs = 20_000L
        val coordinator = startedCoordinator()
        val equipment = RecordingEquipmentController()
        val viewModel = LiveWorkoutViewModel(
            controller = coordinator,
            tickSource = ManualTickSource(),
            dispatcher = StandardTestDispatcher(testScheduler),
            getProgramDetail = GetProgramDetail(ProgramDetailCatalog { null }),
            nowElapsedRealtimeMillis = { nowMs },
            equipmentController = equipment,
        )
        advanceUntilIdle()
        val initial = assertActive(viewModel.state.value)

        // Converge initial target
        nowMs += 500L
        viewModel.onEquipmentStateChanged(
            readyEquipmentState(
                speedMph = initial.targetSpeed.value / 10.0,
                inclineLevel = initial.targetIncline.value / 10,
                elapsedRealtimeMillis = nowMs,
            ),
        )
        equipment.commands.clear()

        // Tap 5.0 MPH on screen
        nowMs += 500L
        viewModel.onAction(LiveWorkoutAction.SetTargetSpeed(SpeedTenths(50)))
        assertEquals(SpeedTenths(50), assertActive(viewModel.state.value).targetSpeed)

        // Stale telemetry from before the belt finished ramping arrives 400ms later
        nowMs += 400L
        viewModel.onEquipmentStateChanged(
            readyEquipmentState(
                speedMph = initial.targetSpeed.value / 10.0,
                inclineLevel = initial.targetIncline.value / 10,
                elapsedRealtimeMillis = nowMs,
            ),
        )
        assertEquals(SpeedTenths(50), assertActive(viewModel.state.value).targetSpeed)

        // Machine reaches 5.0 MPH
        nowMs += 400L
        viewModel.onEquipmentStateChanged(
            readyEquipmentState(
                speedMph = 5.0,
                inclineLevel = initial.targetIncline.value / 10,
                elapsedRealtimeMillis = nowMs,
            ),
        )
        assertEquals(SpeedTenths(50), assertActive(viewModel.state.value).targetSpeed)

        // Now physical button adjusts to 5.5 MPH -> immediately reflected
        nowMs += 400L
        viewModel.onEquipmentStateChanged(
            readyEquipmentState(
                speedMph = 5.5,
                inclineLevel = initial.targetIncline.value / 10,
                elapsedRealtimeMillis = nowMs,
            ),
        )
        assertEquals(SpeedTenths(55), assertActive(viewModel.state.value).targetSpeed)
    }

    @Test
    fun `hardware pause and resume control state callbacks sync live session state`() = runTest {
        var nowMs = 30_000L
        val coordinator = startedCoordinator()
        val equipment = RecordingEquipmentController()
        val viewModel = LiveWorkoutViewModel(
            controller = coordinator,
            tickSource = ManualTickSource(),
            dispatcher = StandardTestDispatcher(testScheduler),
            getProgramDetail = GetProgramDetail(ProgramDetailCatalog { null }),
            nowElapsedRealtimeMillis = { nowMs },
            equipmentController = equipment,
        )
        advanceUntilIdle()
        val initial = assertActive(viewModel.state.value)
        equipment.commands.clear()

        // Machine reports STARTED
        nowMs += 500L
        viewModel.onEquipmentStateChanged(
            readyEquipmentState(
                speedMph = initial.targetSpeed.value / 10.0,
                inclineLevel = initial.targetIncline.value / 10,
                controlState = EquipmentControlState.STARTED,
                elapsedRealtimeMillis = nowMs,
            ),
        )

        // Runner hits physical PAUSE on treadmill
        nowMs += 2_000L
        viewModel.onEquipmentStateChanged(
            readyEquipmentState(
                speedMph = 0.0,
                inclineLevel = initial.targetIncline.value / 10,
                controlState = EquipmentControlState.PAUSED,
                elapsedRealtimeMillis = nowMs,
            ),
        )
        assertEquals(true, assertActive(viewModel.state.value).isPaused)
        assertEquals(emptyList<String>(), equipment.commands)

        // Runner hits physical START on treadmill
        nowMs += 2_000L
        viewModel.onEquipmentStateChanged(
            readyEquipmentState(
                speedMph = initial.targetSpeed.value / 10.0,
                inclineLevel = initial.targetIncline.value / 10,
                controlState = EquipmentControlState.STARTED,
                elapsedRealtimeMillis = nowMs,
            ),
        )
        assertEquals(false, assertActive(viewModel.state.value).isPaused)
        assertEquals(emptyList<String>(), equipment.commands)
    }

    @Test
    fun `without a voice coach the read model has no voice state`() = runTest {
        val viewModel = viewModel(startedCoordinator(), ManualTickSource(), StandardTestDispatcher(testScheduler))
        advanceUntilIdle()

        assertEquals(null, assertActive(viewModel.state.value).isVoiceOn)
    }

    @Test
    fun `initial running session maps complete active read model`() = runTest {
        val coordinator = startedCoordinator()
        val ticks = ManualTickSource()
        val viewModel = viewModel(coordinator, ticks, StandardTestDispatcher(testScheduler))
        advanceUntilIdle()

        val active = assertActive(viewModel.state.value)
        assertEquals(ProgramId("FAT_BURN"), active.programId)
        assertEquals(0, active.elapsedSeconds)
        assertEquals(360, active.remainingSeconds)
        assertEquals(LiveWorkoutSegment(0, "Warm Up"), active.currentSegment)
        assertEquals(LiveWorkoutSegment(1, "Build"), active.nextSegment)
        assertEquals(120, active.secondsUntilNextSegment)
        assertEquals(SpeedTenths(55), active.targetSpeed)
        assertEquals(InclineTenths(50), active.targetIncline)
        assertEquals(false, active.isPaused)
        assertEquals(null, active.runWalkSummary)
    }

    @Test
    fun `run walk summary excludes unannotated timeline segments`() = runTest {
        val timeline = WorkoutTimeline(
            programId = ProgramId("5K_READY"),
            totalDurationSeconds = 180,
            segments = listOf(
                WorkoutTimelineSegment(
                    name = "RUN",
                    startSecond = 0,
                    endSecond = 60,
                    targetSpeed = SpeedTenths(40),
                    targetIncline = InclineTenths(0),
                    annotation = WorkoutTimelineAnnotation.Run(1, 1),
                ),
                WorkoutTimelineSegment(
                    name = "WALK RECOVERY",
                    startSecond = 60,
                    endSecond = 120,
                    targetSpeed = SpeedTenths(30),
                    targetIncline = InclineTenths(0),
                    annotation = WorkoutTimelineAnnotation.WalkRecovery,
                ),
                WorkoutTimelineSegment(
                    name = "UNANNOTATED",
                    startSecond = 120,
                    endSecond = 180,
                    targetSpeed = SpeedTenths(30),
                    targetIncline = InclineTenths(0),
                ),
            ),
        )
        val running = when (
            val result = WorkoutSessionStateMachine.start(
                WorkoutSessionState.NotStarted(timeline),
            )
        ) {
            is WorkoutSessionResult.Valid -> result.state as WorkoutSessionState.Running
            is WorkoutSessionResult.Invalid -> error("Expected valid running state, got $result")
        }
        val viewModel = viewModel(
            controller = FixedStateController(running),
            tickSource = ManualTickSource(),
            dispatcher = StandardTestDispatcher(testScheduler),
        )
        advanceUntilIdle()

        assertEquals(
            LiveWorkoutRunWalkSummary(runMinutes = 1, walkMinutes = 1),
            assertActive(viewModel.state.value).runWalkSummary,
        )
    }

    @Test
    fun `read model carries current and next segment effort`() = runTest {
        val timeline = WorkoutTimeline(
            programId = ProgramId("FAT_BURN"),
            totalDurationSeconds = 120,
            segments = listOf(
                WorkoutTimelineSegment(
                    name = "Push",
                    startSecond = 0,
                    endSecond = 60,
                    targetSpeed = SpeedTenths(45),
                    targetIncline = InclineTenths(30),
                    effort = EffortLevel.VERY_HARD,
                ),
                WorkoutTimelineSegment(
                    name = "Climb",
                    startSecond = 60,
                    endSecond = 120,
                    targetSpeed = SpeedTenths(32),
                    targetIncline = InclineTenths(100),
                    effort = EffortLevel.HARD,
                ),
            ),
        )
        val running = when (
            val result = WorkoutSessionStateMachine.start(WorkoutSessionState.NotStarted(timeline))
        ) {
            is WorkoutSessionResult.Valid -> result.state as WorkoutSessionState.Running
            is WorkoutSessionResult.Invalid -> error("Expected valid running state, got $result")
        }
        val viewModel = viewModel(
            controller = FixedStateController(running),
            tickSource = ManualTickSource(),
            dispatcher = StandardTestDispatcher(testScheduler),
        )
        advanceUntilIdle()

        val active = assertActive(viewModel.state.value)
        assertEquals(EffortLevel.VERY_HARD, active.currentSegment.effort)
        assertEquals(EffortLevel.HARD, active.nextSegment?.effort)
        assertEquals(timeline.segments, active.plan)
    }

    @Test
    fun `read model and summary use the catalog official title`() = runTest {
        val coordinator = startedCoordinator()
        val ticks = ManualTickSource()
        val viewModel = viewModel(
            controller = coordinator,
            tickSource = ticks,
            dispatcher = StandardTestDispatcher(testScheduler),
            getProgramDetail = GetProgramDetail(
                ProgramDetailCatalog {
                    detail().copy(
                        title = "CLIENT CATALOG TITLE",
                        previewMode = ProgramPreviewMode.HEART_RATE_PREVIEW,
                    )
                },
            ),
        )
        advanceUntilIdle()

        val active = assertActive(viewModel.state.value)
        assertEquals("CLIENT CATALOG TITLE", active.programTitle)
        assertEquals(ProgramPreviewMode.HEART_RATE_PREVIEW, active.previewMode)

        ticks.emit(360)
        advanceUntilIdle()

        val completed = viewModel.state.value as LiveWorkoutUiState.Completed
        assertEquals("CLIENT CATALOG TITLE", completed.summary.programTitle)
    }

    @Test
    fun `missing catalog detail uses the program id as a safe title fallback`() = runTest {
        val coordinator = startedCoordinator()
        val viewModel = viewModel(
            controller = coordinator,
            tickSource = ManualTickSource(),
            dispatcher = StandardTestDispatcher(testScheduler),
        )
        advanceUntilIdle()

        val active = assertActive(viewModel.state.value)
        assertEquals("FAT BURN", active.programTitle)
        assertEquals(ProgramPreviewMode.FIXED_PROFILE_PREVIEW, active.previewMode)
    }

    @Test
    fun `ticks update elapsed state and crossing a segment updates countdown`() = runTest {
        val coordinator = startedCoordinator()
        val ticks = ManualTickSource()
        val viewModel = viewModel(coordinator, ticks, StandardTestDispatcher(testScheduler))
        advanceUntilIdle()

        ticks.emit(90)
        advanceUntilIdle()
        val beforeBoundary = assertActive(viewModel.state.value)
        assertEquals(90, beforeBoundary.elapsedSeconds)
        assertEquals(LiveWorkoutSegment(0, "Warm Up"), beforeBoundary.currentSegment)
        assertEquals(30, beforeBoundary.secondsUntilNextSegment)

        ticks.emit(30)
        advanceUntilIdle()
        val atBoundary = assertActive(viewModel.state.value)
        assertEquals(120, atBoundary.elapsedSeconds)
        assertEquals(LiveWorkoutSegment(1, "Build"), atBoundary.currentSegment)
        assertEquals(LiveWorkoutSegment(2, "Cool Down"), atBoundary.nextSegment)
        assertEquals(120, atBoundary.secondsUntilNextSegment)
    }

    @Test
    fun `skip action moves a middle segment to the next one and reports skippability`() = runTest {
        val coordinator = startedCoordinator()
        val ticks = ManualTickSource()
        val viewModel = viewModel(coordinator, ticks, StandardTestDispatcher(testScheduler))
        advanceUntilIdle()
        assertEquals(false, assertActive(viewModel.state.value).canSkipSegment)

        ticks.emit(130)
        advanceUntilIdle()
        assertEquals(true, assertActive(viewModel.state.value).canSkipSegment)

        viewModel.onAction(LiveWorkoutAction.SkipSegment)
        advanceUntilIdle()

        val skipped = assertActive(viewModel.state.value)
        assertEquals(240, skipped.elapsedSeconds)
        assertEquals(LiveWorkoutSegment(2, "Cool Down"), skipped.currentSegment)
        assertEquals(false, skipped.canSkipSegment)
    }

    @Test
    fun `completed summary reports active time without the skipped segment`() = runTest {
        val coordinator = startedCoordinator()
        val ticks = ManualTickSource()
        val viewModel = viewModel(coordinator, ticks, StandardTestDispatcher(testScheduler))
        advanceUntilIdle()

        ticks.emit(130)
        advanceUntilIdle()
        viewModel.onAction(LiveWorkoutAction.SkipSegment)
        advanceUntilIdle()
        ticks.emit(120)
        advanceUntilIdle()

        val completed = viewModel.state.value as LiveWorkoutUiState.Completed
        assertEquals(250, completed.summary.elapsedSeconds)
        assertEquals(360, completed.summary.totalDurationSeconds)
        assertEquals(1, completed.summary.report?.count(SegmentOutcome.SKIPPED))
        assertEquals(WorkoutOutcome.COMPLETED, completed.summary.report?.outcome)
    }

    @Test
    fun `pause blocks ticks and resume continues from the paused position`() = runTest {
        val coordinator = startedCoordinator()
        val ticks = ManualTickSource()
        val viewModel = viewModel(coordinator, ticks, StandardTestDispatcher(testScheduler))
        advanceUntilIdle()

        viewModel.onAction(LiveWorkoutAction.PauseResume)
        advanceUntilIdle()
        val paused = assertActive(viewModel.state.value)
        assertTrue(paused.isPaused)
        assertEquals(0, paused.elapsedSeconds)

        ticks.emit(60)
        advanceUntilIdle()
        assertEquals(paused, assertActive(viewModel.state.value))

        viewModel.onAction(LiveWorkoutAction.PauseResume)
        advanceUntilIdle()
        assertEquals(false, assertActive(viewModel.state.value).isPaused)

        ticks.emit(60)
        advanceUntilIdle()
        assertEquals(60, assertActive(viewModel.state.value).elapsedSeconds)
    }

    @Test
    fun `end action maps a running session to stopped`() = runTest {
        val coordinator = startedCoordinator()
        val viewModel = viewModel(coordinator, ManualTickSource(), StandardTestDispatcher(testScheduler))
        advanceUntilIdle()

        viewModel.onAction(LiveWorkoutAction.End)
        advanceUntilIdle()

        val stopped = viewModel.state.value as LiveWorkoutUiState.Stopped
        assertEquals(ProgramId("FAT_BURN"), stopped.summary.programId)
        assertEquals(0, stopped.summary.elapsedSeconds)
        assertEquals(360, stopped.summary.totalDurationSeconds)
    }

    @Test
    fun `exact finish maps completed state and later ticks are ignored`() = runTest {
        val coordinator = startedCoordinator()
        val ticks = ManualTickSource()
        val viewModel = viewModel(coordinator, ticks, StandardTestDispatcher(testScheduler))
        advanceUntilIdle()

        ticks.emit(360)
        advanceUntilIdle()
        val completed = viewModel.state.value as LiveWorkoutUiState.Completed
        assertEquals(360, completed.summary.elapsedSeconds)

        ticks.emit(30)
        advanceUntilIdle()
        assertEquals(completed, viewModel.state.value)
        assertEquals(completed.summary.elapsedSeconds, (coordinator.currentState() as WorkoutSessionState.Completed).elapsedSeconds)
    }

    @Test
    fun `completed summary preserves every preview mode`() = runTest {
        ProgramPreviewMode.values().forEach { mode ->
            val ticks = ManualTickSource()
            val viewModel = viewModel(
                controller = startedCoordinator(),
                tickSource = ticks,
                dispatcher = StandardTestDispatcher(testScheduler),
                getProgramDetail = GetProgramDetail(
                    ProgramDetailCatalog { detail().copy(previewMode = mode) },
                ),
            )
            advanceUntilIdle()

            ticks.emit(360)
            advanceUntilIdle()

            val completed = viewModel.state.value as LiveWorkoutUiState.Completed
            assertEquals(mode, completed.summary.previewMode)
        }
    }

    @Test
    fun `exact completion cancels the tick subscription`() = runTest {
        val coordinator = startedCoordinator()
        val ticks = TrackingTickSource()
        val viewModel = viewModel(coordinator, ticks, StandardTestDispatcher(testScheduler))
        advanceUntilIdle()
        assertTrue(ticks.subscribed)

        ticks.emit(360)
        advanceUntilIdle()

        assertTrue(ticks.cancelled)
        assertTrue(viewModel.state.value is LiveWorkoutUiState.Completed)
    }

    @Test
    fun `end action cancels the tick subscription`() = runTest {
        val ticks = TrackingTickSource()
        val viewModel = viewModel(startedCoordinator(), ticks, StandardTestDispatcher(testScheduler))
        advanceUntilIdle()
        assertTrue(ticks.subscribed)

        viewModel.onAction(LiveWorkoutAction.End)
        advanceUntilIdle()

        assertTrue(ticks.cancelled)
        assertTrue(viewModel.state.value is LiveWorkoutUiState.Stopped)
    }

    @Test
    fun `reattach refreshes a new session after stopped without duplicate subscriptions`() = runTest {
        val ticks = TrackingTickSource()
        val coordinator = startedCoordinator()
        val viewModel = viewModel(coordinator, ticks, StandardTestDispatcher(testScheduler))
        advanceUntilIdle()

        viewModel.onAction(LiveWorkoutAction.End)
        advanceUntilIdle()
        assertTrue(ticks.cancelled)

        assertTrue(coordinator.start(validatedPlan()) is WorkoutSessionStarterResult.Started)
        viewModel.attachCurrentSession()
        advanceUntilIdle()

        assertTrue(viewModel.state.value is LiveWorkoutUiState.Active)
        assertEquals(2, ticks.subscriptionCount)
        assertEquals(1, ticks.activeSubscriptionCount)

        viewModel.attachCurrentSession()
        advanceUntilIdle()
        assertEquals(2, ticks.subscriptionCount)
        assertEquals(1, ticks.activeSubscriptionCount)

        ticks.emit(15)
        advanceUntilIdle()
        assertEquals(15, assertActive(viewModel.state.value).elapsedSeconds)
    }

    @Test
    fun `reattach refreshes a new session after completion`() = runTest {
        val ticks = TrackingTickSource()
        val coordinator = startedCoordinator()
        val viewModel = viewModel(coordinator, ticks, StandardTestDispatcher(testScheduler))
        advanceUntilIdle()

        ticks.emit(360)
        advanceUntilIdle()
        assertTrue(viewModel.state.value is LiveWorkoutUiState.Completed)
        assertTrue(ticks.cancelled)

        assertTrue(coordinator.start(validatedPlan()) is WorkoutSessionStarterResult.Started)
        viewModel.attachCurrentSession()
        advanceUntilIdle()

        assertTrue(viewModel.state.value is LiveWorkoutUiState.Active)
        assertEquals(2, ticks.subscriptionCount)
        assertEquals(1, ticks.activeSubscriptionCount)
    }

    @Test
    fun `no session remains explicit and transition failure maps safe error`() = runTest {
        val noSessionTicks = TrackingTickSource()
        val noSession = viewModel(
            controller = InMemoryWorkoutSessionCoordinator(ProgramDetailCatalog { null }),
            tickSource = noSessionTicks,
            dispatcher = StandardTestDispatcher(testScheduler),
        )
        advanceUntilIdle()

        assertEquals(LiveWorkoutUiState.NoSession, noSession.state.value)
        assertTrue(noSessionTicks.subscribed)
        noSession.onAction(LiveWorkoutAction.PauseResume)
        noSession.onAction(LiveWorkoutAction.End)
        noSessionTicks.emit(1)
        advanceUntilIdle()
        assertEquals(LiveWorkoutUiState.NoSession, noSession.state.value)

        val coordinator = startedCoordinator()
        coordinator.advance(360)
        val failed = viewModel(
            controller = coordinator,
            tickSource = ManualTickSource(),
            dispatcher = StandardTestDispatcher(testScheduler),
        )
        advanceUntilIdle()
        failed.onAction(LiveWorkoutAction.End)
        advanceUntilIdle()
        assertEquals(
            LiveWorkoutUiState.Error("Workout controls are unavailable right now."),
            failed.state.value,
        )
        assertEquals(
            WorkoutSessionCommandResult.Failed(
                WorkoutSessionCommandFailure.Transition(
                    WorkoutSessionError.InvalidTransition(
                        WorkoutSessionAction.STOP,
                        WorkoutSessionStateKind.COMPLETED,
                    ),
                ),
            ),
            coordinator.stop(),
        )
    }

    @Test
    fun `tick cancellation does not become a user-facing error`() = runTest {
        val viewModel = viewModel(
            controller = startedCoordinator(),
            tickSource = object : WorkoutSessionTickSource {
                override fun ticks(): Flow<Int> = flow {
                    throw CancellationException("test cancellation")
                }
            },
            dispatcher = StandardTestDispatcher(testScheduler),
        )
        advanceUntilIdle()

        assertTrue(viewModel.state.value is LiveWorkoutUiState.Active)
        assertTrue(viewModel.state.value !is LiveWorkoutUiState.Error)
    }

    @Test
    fun `tick source failure maps to a safe error`() = runTest {
        val viewModel = viewModel(
            controller = startedCoordinator(),
            tickSource = FailingTickSource(),
            dispatcher = StandardTestDispatcher(testScheduler),
        )
        advanceUntilIdle()

        assertEquals(
            LiveWorkoutUiState.Error("Workout session updates are unavailable right now."),
            viewModel.state.value,
        )
    }

    private fun viewModel(
        controller: WorkoutSessionController,
        tickSource: WorkoutSessionTickSource,
        dispatcher: CoroutineDispatcher,
        getProgramDetail: GetProgramDetail = GetProgramDetail(ProgramDetailCatalog { null }),
        voice: AnnounceVoiceCues? = null,
    ): LiveWorkoutViewModel = LiveWorkoutViewModel(
        controller,
        tickSource,
        dispatcher,
        getProgramDetail,
        announceVoiceCues = voice,
    )

    private fun coach(player: VoicePlayer) = AnnounceVoiceCues({ cue, _, _ -> "${cue.kind} ${cue.segmentIndex}" }, player)

    private fun readyEquipmentState(
        speedMph: Double,
        inclineLevel: Int,
        controlState: EquipmentControlState = EquipmentControlState.STARTED,
        elapsedRealtimeMillis: Long,
    ): EquipmentReadState = EquipmentReadState(
        connection = EquipmentConnection.Ready,
        apiVersion = 5,
        equipment = EquipmentDescriptor(
            connectionStatus = "connected",
            equipmentType = EquipmentType.RUN,
            runType = "NORMAL_Run",
            deviceName = "Echelon",
            isMetric = false,
            isBindDevice = true,
            controlState = controlState,
        ),
        telemetry = EquipmentTelemetry(
            elapsedRealtimeMillis = elapsedRealtimeMillis,
            elapsedTime = null,
            speed = EquipmentSpeed(
                canonicalKmh = SpeedKmh(speedMph * 1.60934),
                displayValue = speedMph,
                unit = EquipmentSpeedUnit.MILES_PER_HOUR,
            ),
            incline = EquipmentInclineLevel(inclineLevel),
            heartRateBpm = null,
            distance = null,
            calories = null,
        ),
    )

    private class RecordingEquipmentController : EquipmentController {
        val commands = mutableListOf<String>()

        override fun startRecordedSession() {
            commands += "START_RECORDING"
        }

        override fun endRecordedSession(upload: Boolean) {
            commands += "END_RECORDING:$upload"
        }

        override fun startWorkout() {
            commands += "START"
        }

        override fun stopWorkout() {
            commands += "STOP"
        }

        override fun setSpeed(speed: SpeedTenths) {
            commands += "SPEED:${speed.value}"
        }

        override fun setIncline(incline: InclineTenths) {
            commands += "INCLINE:${incline.value}"
        }
    }

    private class RecordingVoicePlayer : VoicePlayer {
        val spoken = mutableListOf<String>()
        var stopCalls = 0
            private set

        override fun speak(text: String, interrupt: Boolean) {
            spoken += text
        }

        override fun isSpeaking(): Boolean = false

        override fun stop() {
            stopCalls += 1
        }

        override fun shutdown() = Unit
    }

    private class FixedStateController(
        private val state: WorkoutSessionState,
    ) : WorkoutSessionController {
        override fun currentState(): WorkoutSessionState = state

        override fun advance(elapsedSeconds: Int): WorkoutSessionCommandResult =
            WorkoutSessionCommandResult.Failed(WorkoutSessionCommandFailure.NoSession)

        override fun pause(): WorkoutSessionCommandResult =
            WorkoutSessionCommandResult.Failed(WorkoutSessionCommandFailure.NoSession)

        override fun resume(): WorkoutSessionCommandResult =
            WorkoutSessionCommandResult.Failed(WorkoutSessionCommandFailure.NoSession)

        override fun skipSegment(): WorkoutSessionCommandResult =
            WorkoutSessionCommandResult.Failed(WorkoutSessionCommandFailure.NoSession)

        override fun stop(): WorkoutSessionCommandResult =
            WorkoutSessionCommandResult.Failed(WorkoutSessionCommandFailure.NoSession)
    }

    private fun startedCoordinator(): InMemoryWorkoutSessionCoordinator {
        val coordinator = InMemoryWorkoutSessionCoordinator(
            ProgramDetailCatalog { requestedId -> detail().takeIf { it.programId == requestedId } },
        )
        val result = ValidatedWorkoutPlan.create(plan(), capabilities)
        val validated = when (result) {
            is ValidatedWorkoutPlanResult.Valid -> result.plan
            is ValidatedWorkoutPlanResult.Invalid -> error("Expected valid plan, got $result")
        }
        coordinator.start(validated)
        return coordinator
    }

    private fun assertActive(state: LiveWorkoutUiState): LiveWorkoutReadModel = when (state) {
        is LiveWorkoutUiState.Active -> state.workout
        else -> error("Expected active state, got $state")
    }

    private class ManualTickSource : WorkoutSessionTickSource {
        private val events = MutableSharedFlow<Int>(extraBufferCapacity = 16)

        override fun ticks(): Flow<Int> = events

        suspend fun emit(seconds: Int) {
            events.emit(seconds)
        }
    }

    private class TrackingTickSource : WorkoutSessionTickSource {
        private val events = MutableSharedFlow<Int>(extraBufferCapacity = 16)

        var subscribed = false
            private set
        var cancelled = false
            private set
        var subscriptionCount = 0
            private set
        var activeSubscriptionCount = 0
            private set

        override fun ticks(): Flow<Int> = flow {
            subscribed = true
            subscriptionCount += 1
            activeSubscriptionCount += 1
            try {
                events.collect { emit(it) }
            } finally {
                activeSubscriptionCount -= 1
                cancelled = true
            }
        }

        suspend fun emit(seconds: Int) {
            events.emit(seconds)
        }
    }

    private class FailingTickSource : WorkoutSessionTickSource {
        override fun ticks(): Flow<Int> = flow {
            throw IllegalStateException("private tick source details")
        }
    }

    private companion object {
        val capabilities = DeviceCapabilities(
            duration = DurationLimits(DurationMinutes(1), DurationMinutes(60), DurationMinutes(1)),
            speed = SpeedRange(SpeedTenths(20), SpeedTenths(120)),
            incline = InclineRange(InclineTenths(0), InclineTenths(150)),
        )

        fun plan(): WorkoutPlan = WorkoutPlan(
            programId = ProgramId("FAT_BURN"),
            settings = detail().defaultSettings,
        )

        fun validatedPlan(): ValidatedWorkoutPlan = when (
            val result = ValidatedWorkoutPlan.create(plan(), capabilities)
        ) {
            is ValidatedWorkoutPlanResult.Valid -> result.plan
            is ValidatedWorkoutPlanResult.Invalid -> error("Expected valid plan, got $result")
        }

        fun detail(): ProgramDetail = ProgramDetail(
            programId = ProgramId("FAT_BURN"),
            title = "FAT BURN",
            promise = "A fixed profile for a controlled burn.",
            defaultSettings = PlanSettings(
                duration = DurationMinutes(6),
                intensity = PlanIntensity.MEDIUM,
                focus = PlanFocus.BALANCED,
                maxSpeed = SpeedTenths(55),
                maxIncline = InclineTenths(50),
                adaptToYou = false,
            ),
            speedRange = SpeedRange(SpeedTenths(20), SpeedTenths(100)),
            inclineRange = InclineRange(InclineTenths(0), InclineTenths(120)),
            profile = listOf(
                ProgramSegmentSummary("Warm Up", DurationMinutes(2), SpeedTenths(70), InclineTenths(80)),
                ProgramSegmentSummary("Build", DurationMinutes(2), SpeedTenths(60), InclineTenths(70)),
                ProgramSegmentSummary("Cool Down", DurationMinutes(2), SpeedTenths(25), InclineTenths(0)),
            ),
        )
    }
}
