package com.echelon.console.presentation

import android.os.SystemClock
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.echelon.console.application.usecase.AnnounceVoiceCues
import com.echelon.console.application.usecase.EquipmentController
import com.echelon.console.application.usecase.EvaluateCalorieTargetEquipmentSnapshot
import com.echelon.console.application.usecase.EvaluateCalorieTargetEquipmentSnapshotRequest
import com.echelon.console.application.usecase.EvaluateZone2EquipmentHeartRate
import com.echelon.console.application.usecase.EvaluateZone2EquipmentHeartRateRequest
import com.echelon.console.application.usecase.GetCurrentFitnessProfile
import com.echelon.console.application.usecase.GetProgramDetail
import com.echelon.console.application.usecase.ProgramDetailResult
import com.echelon.console.application.usecase.WorkoutSessionCommandFailure
import com.echelon.console.application.usecase.WorkoutSessionCommandResult
import com.echelon.console.application.usecase.WorkoutSessionController
import com.echelon.console.application.usecase.Zone2EquipmentHeartRateResult
import com.echelon.console.domain.EquipmentConnection
import com.echelon.console.domain.EquipmentControlState
import com.echelon.console.domain.EquipmentReadState
import com.echelon.console.domain.InclineTenths
import com.echelon.console.domain.PostWorkoutFeeling
import com.echelon.console.domain.ProgramId
import com.echelon.console.domain.ProgramPreviewMode
import com.echelon.console.domain.SpeedTenths
import com.echelon.console.domain.WorkoutCoachingAdvisor
import com.echelon.console.domain.WorkoutReport
import com.echelon.console.domain.WorkoutSessionAction
import com.echelon.console.domain.WorkoutSessionProgress
import com.echelon.console.domain.WorkoutSessionState
import com.echelon.console.domain.WorkoutSessionStateMachine
import com.echelon.console.domain.WorkoutTimeline
import com.echelon.console.domain.WorkoutTimelineAnnotation
import com.echelon.console.domain.WorkoutTimelineContext
import com.echelon.console.domain.WorkoutTimelineSegment
import com.echelon.console.domain.Zone2HeartRateStatus
import com.echelon.console.domain.toReport
import java.util.Locale
import kotlin.math.roundToInt
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.launch

class LiveWorkoutViewModel(
    private val controller: WorkoutSessionController,
    private val tickSource: WorkoutSessionTickSource = DefaultWorkoutSessionTickSource,
    private val dispatcher: CoroutineDispatcher = Dispatchers.Main.immediate,
    private val getProgramDetail: GetProgramDetail,
    private val evaluateZone2EquipmentHeartRate: EvaluateZone2EquipmentHeartRate =
        EvaluateZone2EquipmentHeartRate(),
    private val evaluateCalorieTargetEquipmentSnapshot: EvaluateCalorieTargetEquipmentSnapshot =
        EvaluateCalorieTargetEquipmentSnapshot(),
    private val nowElapsedRealtimeMillis: () -> Long = { SystemClock.elapsedRealtime() },
    private val announceVoiceCues: AnnounceVoiceCues? = null,
    private val equipmentController: EquipmentController? = null,
    private val getCurrentFitnessProfile: GetCurrentFitnessProfile = GetCurrentFitnessProfile { null },
    private val nowEpochMillis: () -> Long = System::currentTimeMillis,
) : ViewModel() {
    private val _state = MutableStateFlow<LiveWorkoutUiState>(LiveWorkoutUiState.NoSession)
    private var tickJob: Job? = null
    private var equipmentState: EquipmentReadState = EquipmentReadState()
    private var lastSession: WorkoutSessionState? = null
    private var pendingSpeedCommandTenths: Int? = null
    private var lastSpeedCommandMillis: Long = 0L
    private var lastObservedSpeedTenths: Int? = null
    private var pendingInclineCommandTenths: Int? = null
    private var lastInclineCommandMillis: Long = 0L
    private var lastObservedInclineTenths: Int? = null
    private var pendingControlState: EquipmentControlState? = null
    private var lastControlCommandMillis: Long = 0L
    private var lastObservedControlState: EquipmentControlState? = null
    private var recordingSessionActive: Boolean = false
    private var selectedPostWorkoutFeeling: PostWorkoutFeeling? = null

    val state: StateFlow<LiveWorkoutUiState> = _state.asStateFlow()

    init {
        attachCurrentSession()
    }

    fun attachCurrentSession() {
        val current = controller.currentState()
        observeSessionTransition(current, action = null)
        _state.value = stateFor(current)
        when (current) {
            null,
            is WorkoutSessionState.NotStarted,
            is WorkoutSessionState.Running,
            is WorkoutSessionState.Paused,
            -> ensureTicking()

            is WorkoutSessionState.Completed,
            is WorkoutSessionState.Stopped,
            -> stopTicking()
        }
    }

    fun onEquipmentStateChanged(equipmentState: EquipmentReadState) {
        this.equipmentState = equipmentState
        syncFromHardware(equipmentState)
        _state.value = stateFor(controller.currentState())
    }

    fun onAction(action: LiveWorkoutAction) {
        when (action) {
            LiveWorkoutAction.PauseResume -> pauseOrResume()
            LiveWorkoutAction.SkipSegment -> apply(controller.skipSegment(), WorkoutSessionAction.SKIP_SEGMENT)
            LiveWorkoutAction.End -> apply(controller.stop(), WorkoutSessionAction.STOP)
            LiveWorkoutAction.ToggleVoice -> {
                announceVoiceCues?.let { it.setMuted(!it.isMuted) }
                _state.value = stateFor(controller.currentState())
            }
            is LiveWorkoutAction.SetTargetSpeed -> applyManualSpeed(action.speed)
            is LiveWorkoutAction.SetTargetIncline -> applyManualIncline(action.incline)
            is LiveWorkoutAction.AdjustSpeed -> {
                val running = controller.currentState() as? WorkoutSessionState.Running ?: return
                val next = SpeedTenths((running.progress.target.speed.value + action.deltaTenths).coerceAtLeast(0))
                applyManualSpeed(next)
            }
            is LiveWorkoutAction.AdjustIncline -> {
                val running = controller.currentState() as? WorkoutSessionState.Running ?: return
                val next = InclineTenths((running.progress.target.incline.value + action.deltaTenths).coerceAtLeast(0))
                applyManualIncline(next)
            }
            is LiveWorkoutAction.SelectPostWorkoutFeeling -> selectPostWorkoutFeeling(action.feeling)
        }
    }

    private fun selectPostWorkoutFeeling(feeling: PostWorkoutFeeling) {
        selectedPostWorkoutFeeling = feeling
        val updated = stateFor(controller.currentState())
        _state.value = updated
        val insight = when (updated) {
            is LiveWorkoutUiState.Completed -> updated.summary.coachingInsight
            is LiveWorkoutUiState.Stopped -> updated.summary.coachingInsight
            else -> null
        }
        if (insight != null) {
            announceVoiceCues?.speakFeedback(
                clipId = insight.voiceFeedback.clipId,
                fallbackText = insight.voiceFeedback.spokenLine,
                interrupt = true,
            )
        }
    }

    private fun applyManualSpeed(requested: SpeedTenths) {
        val running = controller.currentState() as? WorkoutSessionState.Running ?: return
        val clamped = clampSpeed(requested)
        val previous = running.progress.target.speed
        apply(
            controller.applyManualOverride(speed = clamped, incline = running.progress.target.incline),
            WorkoutSessionAction.MANUAL_OVERRIDE,
        )
        if (clamped == previous) {
            equipmentController?.let { sendSpeed(it, clamped) }
        }
    }

    private fun applyManualIncline(requested: InclineTenths) {
        val running = controller.currentState() as? WorkoutSessionState.Running ?: return
        val clamped = clampIncline(requested)
        val previous = running.progress.target.incline
        apply(
            controller.applyManualOverride(speed = running.progress.target.speed, incline = clamped),
            WorkoutSessionAction.MANUAL_OVERRIDE,
        )
        if (clamped == previous) {
            equipmentController?.let { sendIncline(it, clamped) }
        }
    }

    private fun clampSpeed(speed: SpeedTenths): SpeedTenths {
        val limits = equipmentState.limits?.runSpeedKmh
        val minTenths = limits?.let { ((it.min / MPH_TO_KMH) * 10.0).roundToInt().coerceAtLeast(MIN_SPEED_TENTHS) }
            ?: MIN_SPEED_TENTHS
        val maxTenths = limits?.let { ((it.max / MPH_TO_KMH) * 10.0).roundToInt().coerceAtLeast(minTenths) }
            ?: MAX_SPEED_TENTHS
        return SpeedTenths(speed.value.coerceIn(minTenths, maxTenths))
    }

    private fun clampIncline(incline: InclineTenths): InclineTenths {
        val limits = equipmentState.limits?.runIncline
        val minTenths = limits?.let { it.min.value * 10 } ?: MIN_INCLINE_TENTHS
        val maxTenths = limits?.let { it.max.value * 10 } ?: MAX_INCLINE_TENTHS
        return InclineTenths(incline.value.coerceIn(minTenths, maxTenths))
    }

    private fun pauseOrResume() {
        val current = controller.currentState()
        if (current == null) {
            _state.value = LiveWorkoutUiState.NoSession
            return
        }
        when (current) {
            is WorkoutSessionState.Paused -> apply(controller.resume(), WorkoutSessionAction.RESUME)
            is WorkoutSessionState.Running -> apply(controller.pause(), WorkoutSessionAction.PAUSE)
            is WorkoutSessionState.NotStarted,
            is WorkoutSessionState.Completed,
            is WorkoutSessionState.Stopped,
            -> apply(controller.pause(), WorkoutSessionAction.PAUSE)
        }
    }

    private fun advanceIfRunning(elapsedSeconds: Int) {
        if (elapsedSeconds <= 0 || controller.currentState() !is WorkoutSessionState.Running) {
            return
        }
        apply(controller.advance(elapsedSeconds), WorkoutSessionAction.ADVANCE)
    }

    private fun refreshIfPausedOrRunning() {
        val current = controller.currentState()
        when (current) {
            is WorkoutSessionState.Paused,
            is WorkoutSessionState.Running,
            -> _state.value = stateFor(current)

            null,
            is WorkoutSessionState.NotStarted,
            is WorkoutSessionState.Completed,
            is WorkoutSessionState.Stopped,
            -> Unit
        }
    }

    private fun apply(result: WorkoutSessionCommandResult, action: WorkoutSessionAction) {
        when (result) {
            is WorkoutSessionCommandResult.Updated -> {
                observeSessionTransition(result.state, action)
                _state.value = stateFor(result.state)
                if (result.state is WorkoutSessionState.Completed ||
                    result.state is WorkoutSessionState.Stopped
                ) {
                    stopTicking()
                }
            }
            is WorkoutSessionCommandResult.Failed -> when (result.failure) {
                WorkoutSessionCommandFailure.NoSession -> {
                    _state.value = LiveWorkoutUiState.NoSession
                }
                is WorkoutSessionCommandFailure.Transition -> {
                    _state.value = LiveWorkoutUiState.Error(COMMAND_ERROR_MESSAGE)
                }
            }
        }
    }

    /**
     * The first sighting of a running session is its start: sessions are started by the coordinator
     * before this screen attaches. Later transitions are announced with the action that caused them.
     */
    private fun observeSessionTransition(current: WorkoutSessionState?, action: WorkoutSessionAction?) {
        val previous = lastSession
        lastSession = current
        val wasActive = previous is WorkoutSessionState.Running || previous is WorkoutSessionState.Paused
        if (!wasActive && current is WorkoutSessionState.Running) {
            selectedPostWorkoutFeeling = null
        }
        speak(previous, current, action)
        syncEquipment(previous, current)
    }

    private fun speak(
        previous: WorkoutSessionState?,
        current: WorkoutSessionState?,
        action: WorkoutSessionAction?,
    ) {
        val coach = announceVoiceCues ?: return
        val wasActive = previous is WorkoutSessionState.Running || previous is WorkoutSessionState.Paused
        when {
            !wasActive && current is WorkoutSessionState.Running -> coach(
                WorkoutSessionState.NotStarted(current.timeline),
                current,
                WorkoutSessionAction.START,
                heartRateFor(current.timeline),
            )
            wasActive && current != null && action != null ->
                coach(previous, current, action, heartRateFor(current.timeline))
        }
    }

    private fun syncEquipment(
        previous: WorkoutSessionState?,
        current: WorkoutSessionState?,
    ) {
        val equipment = equipmentController ?: return
        val wasActive = previous is WorkoutSessionState.Running || previous is WorkoutSessionState.Paused
        val wasRunning = previous is WorkoutSessionState.Running
        if (!wasActive && current is WorkoutSessionState.Running) {
            lastObservedSpeedTenths = null
            lastObservedInclineTenths = null
            lastObservedControlState = null
            equipment.startRecordedSession()
            recordingSessionActive = true
        }
        when {
            !wasRunning && current is WorkoutSessionState.Running -> {
                sendStartWorkout(equipment)
                sendSpeed(equipment, current.progress.target.speed)
                sendIncline(equipment, current.progress.target.incline)
            }
            wasRunning && current is WorkoutSessionState.Running -> {
                val previousTarget = (previous as WorkoutSessionState.Running).progress.target
                val nextTarget = current.progress.target
                if (nextTarget.speed != previousTarget.speed) {
                    sendSpeed(equipment, nextTarget.speed)
                }
                if (nextTarget.incline != previousTarget.incline) {
                    sendIncline(equipment, nextTarget.incline)
                }
            }
            wasRunning && current is WorkoutSessionState.Paused -> {
                pendingSpeedCommandTenths = null
                pendingInclineCommandTenths = null
                sendStopWorkout(equipment)
            }
            wasActive && (
                current is WorkoutSessionState.Stopped ||
                    current is WorkoutSessionState.Completed
                ) -> {
                pendingSpeedCommandTenths = null
                pendingInclineCommandTenths = null
                if (wasRunning) {
                    sendStopWorkout(equipment)
                }
                if (recordingSessionActive) {
                    recordingSessionActive = false
                    equipment.endRecordedSession(upload = true)
                }
            }
        }
    }

    private fun sendStartWorkout(equipment: EquipmentController) {
        pendingControlState = EquipmentControlState.STARTED
        lastControlCommandMillis = nowElapsedRealtimeMillis()
        equipment.startWorkout()
    }

    private fun sendStopWorkout(equipment: EquipmentController) {
        pendingControlState = EquipmentControlState.STOPPED
        lastControlCommandMillis = nowElapsedRealtimeMillis()
        equipment.stopWorkout()
    }

    private fun sendSpeed(equipment: EquipmentController, speed: SpeedTenths) {
        pendingSpeedCommandTenths = speed.value
        lastSpeedCommandMillis = nowElapsedRealtimeMillis()
        equipment.setSpeed(speed)
    }

    private fun sendIncline(equipment: EquipmentController, incline: InclineTenths) {
        pendingInclineCommandTenths = incline.value
        lastInclineCommandMillis = nowElapsedRealtimeMillis()
        equipment.setIncline(incline)
    }

    private fun syncFromHardware(state: EquipmentReadState) {
        if (equipmentController == null || state.connection !is EquipmentConnection.Ready) return
        val now = nowElapsedRealtimeMillis()
        syncControlStateFromHardware(state.equipment?.controlState, now)

        val running = controller.currentState() as? WorkoutSessionState.Running ?: return
        val telemetry = state.telemetry ?: return
        val currentTarget = running.progress.target
        val observedSpeedTenths = telemetry.speed?.let {
            ((it.canonicalKmh.value / MPH_TO_KMH) * 10.0).roundToInt()
        }
        val syncedSpeed = resolveHardwareTarget(
            observed = observedSpeedTenths?.takeIf { it > 0 },
            currentTarget = currentTarget.speed.value,
            pending = pendingSpeedCommandTenths,
            lastCommandMillis = lastSpeedCommandMillis,
            lastObserved = lastObservedSpeedTenths,
            nowMillis = now,
            onPendingCleared = { pendingSpeedCommandTenths = null },
            onObservedUpdated = { lastObservedSpeedTenths = it },
        )
        val observedInclineTenths = telemetry.incline?.let { it.value * 10 }
        val syncedIncline = resolveHardwareTarget(
            observed = observedInclineTenths,
            currentTarget = currentTarget.incline.value,
            pending = pendingInclineCommandTenths,
            lastCommandMillis = lastInclineCommandMillis,
            lastObserved = lastObservedInclineTenths,
            nowMillis = now,
            onPendingCleared = { pendingInclineCommandTenths = null },
            onObservedUpdated = { lastObservedInclineTenths = it },
        )
        if (syncedSpeed != null || syncedIncline != null) {
            val nextSpeed = syncedSpeed?.let { clampSpeed(SpeedTenths(it)) } ?: currentTarget.speed
            val nextIncline = syncedIncline?.let { clampIncline(InclineTenths(it)) } ?: currentTarget.incline
            if (nextSpeed != currentTarget.speed || nextIncline != currentTarget.incline) {
                applyHardwareSessionUpdate(
                    controller.applyManualOverride(speed = nextSpeed, incline = nextIncline),
                    WorkoutSessionAction.MANUAL_OVERRIDE,
                )
            }
        }
    }

    private fun syncControlStateFromHardware(controlState: EquipmentControlState?, nowMillis: Long) {
        if (controlState == null || controlState == EquipmentControlState.UNKNOWN) return
        val pending = pendingControlState
        if (pending != null) {
            val converged = (pending == EquipmentControlState.STARTED && controlState == EquipmentControlState.STARTED) ||
                (
                    pending == EquipmentControlState.STOPPED &&
                        (controlState == EquipmentControlState.STOPPED || controlState == EquipmentControlState.PAUSED)
                    )
            if (converged) {
                pendingControlState = null
                lastObservedControlState = controlState
                return
            }
            if (nowMillis - lastControlCommandMillis < HARDWARE_SYNC_GRACE_MILLIS) {
                return
            }
            pendingControlState = null
        }
        val previous = lastObservedControlState
        lastObservedControlState = controlState
        if (previous == null || previous == controlState) return

        when (controlState) {
            EquipmentControlState.PAUSED,
            EquipmentControlState.STOPPED,
            -> if (controller.currentState() is WorkoutSessionState.Running) {
                applyHardwareSessionUpdate(controller.pause(), WorkoutSessionAction.PAUSE)
            }

            EquipmentControlState.STARTED -> if (controller.currentState() is WorkoutSessionState.Paused) {
                applyHardwareSessionUpdate(controller.resume(), WorkoutSessionAction.RESUME)
            }

            EquipmentControlState.UNKNOWN -> Unit
        }
    }

    private fun resolveHardwareTarget(
        observed: Int?,
        currentTarget: Int,
        pending: Int?,
        lastCommandMillis: Long,
        lastObserved: Int?,
        nowMillis: Long,
        onPendingCleared: () -> Unit,
        onObservedUpdated: (Int) -> Unit,
    ): Int? {
        if (observed == null) return null
        if (pending != null) {
            if (observed == pending) {
                onPendingCleared()
                onObservedUpdated(observed)
                return null
            }
            if (nowMillis - lastCommandMillis < HARDWARE_SYNC_GRACE_MILLIS) {
                return null
            }
            onPendingCleared()
            onObservedUpdated(observed)
            return observed.takeIf { it != currentTarget }
        }
        if (lastObserved == null) {
            onObservedUpdated(observed)
            return null
        }
        if (observed != lastObserved) {
            onObservedUpdated(observed)
            return observed.takeIf { it != currentTarget }
        }
        return null
    }

    private fun applyHardwareSessionUpdate(
        result: WorkoutSessionCommandResult,
        action: WorkoutSessionAction,
    ) {
        if (result !is WorkoutSessionCommandResult.Updated) return
        val previous = lastSession
        lastSession = result.state
        speak(previous, result.state, action)
    }

    fun stopVoice() {
        announceVoiceCues?.stop()
    }

    override fun onCleared() {
        if (recordingSessionActive) {
            recordingSessionActive = false
            equipmentController?.endRecordedSession(upload = true)
        }
        announceVoiceCues?.release()
    }

    private fun stateFor(state: WorkoutSessionState?): LiveWorkoutUiState = when (state) {
        null,
        is WorkoutSessionState.NotStarted,
        -> LiveWorkoutUiState.NoSession

        is WorkoutSessionState.Running -> LiveWorkoutUiState.Active(
            workout = readModel(state.timeline, state.progress, isPaused = false)
                .copy(canSkipSegment = WorkoutSessionStateMachine.canSkipSegment(state)),
        )
        is WorkoutSessionState.Paused -> LiveWorkoutUiState.Active(
            workout = readModel(state.timeline, state.progress, isPaused = true),
        )
        is WorkoutSessionState.Completed -> LiveWorkoutUiState.Completed(
            summary = summaryFor(state.timeline, state.toReport()),
        )
        is WorkoutSessionState.Stopped -> LiveWorkoutUiState.Stopped(
            summary = summaryFor(state.timeline, state.toReport()),
        )
    }

    private fun readModel(
        timeline: WorkoutTimeline,
        progress: WorkoutSessionProgress,
        isPaused: Boolean,
    ): LiveWorkoutReadModel {
        val presentation = presentationFor(timeline.programId)
        return LiveWorkoutReadModel(
            programId = timeline.programId,
            elapsedSeconds = progress.elapsedSeconds,
            remainingSeconds = progress.remainingSeconds,
            currentSegment = LiveWorkoutSegment(
                index = progress.currentSegmentIndex,
                name = progress.currentSegment.name,
                annotation = progress.currentSegment.annotation,
                displayLabel = displayLabel(progress.currentSegment),
                effort = progress.currentSegment.effort,
            ),
            nextSegment = progress.nextSegment?.let { segment ->
                LiveWorkoutSegment(
                    index = progress.currentSegmentIndex + 1,
                    name = segment.name,
                    annotation = segment.annotation,
                    displayLabel = displayLabel(segment),
                    effort = segment.effort,
                )
            },
            secondsUntilNextSegment = progress.secondsUntilNextSegment,
            targetSpeed = progress.target.speed,
            targetIncline = progress.target.incline,
            isPaused = isPaused,
            programTitle = presentation.title,
            previewMode = presentation.previewMode,
            runWalkSummary = runWalkSummaryFor(timeline),
            verticalContext = verticalContextFor(timeline),
            zone2Context = zone2ContextFor(timeline),
            calorieTargetContext = calorieTargetContextFor(timeline),
            plan = timeline.segments,
            isVoiceOn = announceVoiceCues?.let { !it.isMuted },
            deviceControlEnabled = equipmentController != null,
        )
    }

    private fun summaryFor(
        timeline: WorkoutTimeline,
        report: WorkoutReport,
    ): LiveWorkoutSummary {
        val presentation = presentationFor(timeline.programId)
        val fitnessProfile = runCatching { getCurrentFitnessProfile() }.getOrNull()
        val insight = WorkoutCoachingAdvisor.evaluate(
            report = report,
            feeling = selectedPostWorkoutFeeling,
            fitnessProfile = fitnessProfile,
            nowEpochMillis = nowEpochMillis(),
        )
        return LiveWorkoutSummary(
            programId = timeline.programId,
            elapsedSeconds = report.activeSeconds,
            totalDurationSeconds = timeline.totalDurationSeconds,
            programTitle = presentation.title,
            previewMode = presentation.previewMode,
            runWalkSummary = runWalkSummaryFor(timeline),
            verticalContext = verticalContextFor(timeline),
            zone2Context = zone2ContextFor(timeline),
            calorieTargetContext = calorieTargetContextFor(timeline),
            report = report,
            selectedFeeling = selectedPostWorkoutFeeling,
            coachingInsight = insight,
        )
    }

    private fun zone2ContextFor(timeline: WorkoutTimeline): LiveZone2HeartRateContext? =
        zone2Evaluation(timeline)?.let { LiveZone2HeartRateMapper.map(timeline, it) }

    /** The reading the voice coach advises on; a missing or failed reading counts as a lost signal. */
    private fun heartRateFor(timeline: WorkoutTimeline): Zone2HeartRateStatus? =
        when (val result = zone2Evaluation(timeline)) {
            null -> null
            is Zone2EquipmentHeartRateResult.Evaluated -> result.evaluation.status
            is Zone2EquipmentHeartRateResult.Unavailable -> Zone2HeartRateStatus.HR_SIGNAL_LOST
        }

    private fun zone2Evaluation(timeline: WorkoutTimeline): Zone2EquipmentHeartRateResult? {
        val context = timeline.context as? WorkoutTimelineContext.Zone2Preview ?: return null
        if (
            timeline.programId != ZONE_2_PROGRAM_ID ||
            context.programId != ZONE_2_PROGRAM_ID ||
            context.programId != timeline.programId
        ) {
            return null
        }
        return evaluateZone2EquipmentHeartRate(
            EvaluateZone2EquipmentHeartRateRequest(
                context = context,
                equipmentState = equipmentState,
                nowElapsedRealtimeMillis = nowElapsedRealtimeMillis(),
                staleAfterMillis = ZONE_2_PREVIEW_STALE_AFTER_MILLIS,
            ),
        )
    }

    private fun calorieTargetContextFor(timeline: WorkoutTimeline): LiveCalorieTargetContext? {
        val context = timeline.context as? WorkoutTimelineContext.CalorieTargetPreview ?: return null
        if (
            timeline.programId != CALORIE_TARGET_PROGRAM_ID ||
            context.programId != CALORIE_TARGET_PROGRAM_ID ||
            context.programId != timeline.programId
        ) {
            return null
        }
        val result = evaluateCalorieTargetEquipmentSnapshot(
            EvaluateCalorieTargetEquipmentSnapshotRequest(
                context = context,
                equipmentState = equipmentState,
                nowElapsedRealtimeMillis = nowElapsedRealtimeMillis(),
                staleAfterMillis = CALORIE_TARGET_PREVIEW_STALE_AFTER_MILLIS,
            ),
        )
        return LiveCalorieTargetMapper.map(timeline, result)
    }

    private fun verticalContextFor(timeline: WorkoutTimeline): LiveVerticalWorkoutContext? =
        when (val context = timeline.context) {
            WorkoutTimelineContext.None -> null
            is WorkoutTimelineContext.VerticalPreview -> {
                if (
                    context.programId != timeline.programId ||
                    timeline.programId != VERTICAL_PROGRAM_ID
                ) {
                    null
                } else {
                    LiveVerticalWorkoutContext(
                        target = context.target,
                        proposedTimeLimit = context.proposedTimeLimit,
                        elevationSource = context.elevationSource,
                        progressStatus = context.progressStatus,
                        controlStatus = context.controlStatus,
                    )
                }
            }
            is WorkoutTimelineContext.Zone2Preview -> null
            is WorkoutTimelineContext.CalorieTargetPreview -> null
        }

    private fun displayLabel(segment: WorkoutTimelineSegment): String = when (
        val annotation = segment.annotation
    ) {
        WorkoutTimelineAnnotation.Unannotated -> segment.name
        WorkoutTimelineAnnotation.WarmUpWalk -> "WARM UP WALK"
        is WorkoutTimelineAnnotation.Run -> "RUN ${annotation.ordinal} OF ${annotation.total}"
        WorkoutTimelineAnnotation.WalkRecovery -> "WALK RECOVERY"
        WorkoutTimelineAnnotation.EasyWalk -> "EASY WALK"
        WorkoutTimelineAnnotation.CoolDown -> "COOL DOWN"
    }

    private fun runWalkSummaryFor(timeline: WorkoutTimeline): LiveWorkoutRunWalkSummary? {
        if (timeline.segments.none { it.annotation != WorkoutTimelineAnnotation.Unannotated }) {
            return null
        }
        val runSeconds = timeline.segments
            .filter { it.annotation is WorkoutTimelineAnnotation.Run }
            .sumOf { it.durationSeconds }
        val walkSeconds = timeline.segments
            .filter { isExplicitWalkAnnotation(it.annotation) }
            .sumOf { it.durationSeconds }
        return LiveWorkoutRunWalkSummary(
            runMinutes = runSeconds / SECONDS_PER_MINUTE,
            walkMinutes = walkSeconds / SECONDS_PER_MINUTE,
        )
    }

    private fun isExplicitWalkAnnotation(annotation: WorkoutTimelineAnnotation): Boolean = when (
        annotation
    ) {
        WorkoutTimelineAnnotation.Unannotated,
        is WorkoutTimelineAnnotation.Run,
        -> false
        WorkoutTimelineAnnotation.WarmUpWalk,
        WorkoutTimelineAnnotation.WalkRecovery,
        WorkoutTimelineAnnotation.EasyWalk,
        WorkoutTimelineAnnotation.CoolDown,
        -> true
    }

    private fun presentationFor(programId: ProgramId): LiveWorkoutPresentation =
        when (val result = getProgramDetail(programId)) {
            is ProgramDetailResult.Ready -> LiveWorkoutPresentation(
                title = result.detail.title,
                previewMode = result.detail.previewMode,
            )
            is ProgramDetailResult.NotFound -> LiveWorkoutPresentation(
                title = result.programId.value
                    .replace('_', ' ')
                    .uppercase(Locale.US),
                previewMode = ProgramPreviewMode.FIXED_PROFILE_PREVIEW,
            )
        }

    private fun ensureTicking() {
        if (tickJob?.isActive == true) {
            return
        }
        // Keep NoSession subscribed so a coordinator started elsewhere can be observed.
        tickJob = viewModelScope.launch(dispatcher) {
            tickSource.ticks()
                .catch { exception ->
                    if (exception is CancellationException) {
                        throw exception
                    }
                    _state.value = LiveWorkoutUiState.Error(TICK_SOURCE_ERROR_MESSAGE)
                }
                .collect(::onTick)
        }
    }

    private fun onTick(elapsedSeconds: Int) {
        if (controller.currentState() is WorkoutSessionState.Running && elapsedSeconds > 0) {
            advanceIfRunning(elapsedSeconds)
        } else {
            refreshIfPausedOrRunning()
        }
    }

    private fun stopTicking() {
        tickJob?.cancel()
        tickJob = null
    }

    private companion object {
        const val SECONDS_PER_MINUTE = 60
        const val MPH_TO_KMH = 1.60934
        const val MIN_SPEED_TENTHS = 5
        const val MAX_SPEED_TENTHS = 120
        const val MIN_INCLINE_TENTHS = 0
        const val MAX_INCLINE_TENTHS = 150
        const val HARDWARE_SYNC_GRACE_MILLIS = 1_500L
        const val COMMAND_ERROR_MESSAGE = "Workout controls are unavailable right now."
        const val TICK_SOURCE_ERROR_MESSAGE = "Workout session updates are unavailable right now."
        val VERTICAL_PROGRAM_ID = ProgramId("VERTICAL")
        val ZONE_2_PROGRAM_ID = ProgramId("ZONE_2")
        val CALORIE_TARGET_PROGRAM_ID = ProgramId("CALORIE_TARGET")
        const val ZONE_2_PREVIEW_STALE_AFTER_MILLIS = 3_000L
        const val CALORIE_TARGET_PREVIEW_STALE_AFTER_MILLIS = 3_000L
    }
}

private data class LiveWorkoutPresentation(
    val title: String,
    val previewMode: ProgramPreviewMode,
)
