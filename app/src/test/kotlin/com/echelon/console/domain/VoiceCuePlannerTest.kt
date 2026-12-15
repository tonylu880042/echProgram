package com.echelon.console.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class VoiceCuePlannerTest {
    private val timeline = timeline(
        segment("Warm Up", 0, 120, EffortLevel.EASY),
        segment("Build", 120, 300, EffortLevel.MODERATE),
        segment("Peak", 300, 420, EffortLevel.MAX),
        segment("Push", 420, 600, EffortLevel.VERY_HARD),
        segment("Cool Down", 600, 720, EffortLevel.EASY),
    )

    @Test
    fun `a full run announces start, previews, segment starts, halfway, peak, final and completion`() {
        var state = started(timeline)
        val cues = mutableListOf(cue(VoiceCueKind.WORKOUT_START, 0))
        while (state is WorkoutSessionState.Running) {
            val next = WorkoutSessionStateMachine.advance(state, 1).valid()
            cues += VoiceCuePlanner.plan(state, next, WorkoutSessionAction.ADVANCE)
            state = next
        }

        assertEquals(
            listOf(
                cue(VoiceCueKind.WORKOUT_START, 0),
                cue(VoiceCueKind.SEGMENT_PREVIEW, 1),
                cue(VoiceCueKind.SEGMENT_START, 1),
                cue(VoiceCueKind.HALFWAY, 1),
                cue(VoiceCueKind.SEGMENT_PREVIEW, 2),
                cue(VoiceCueKind.PEAK_START, 2),
                cue(VoiceCueKind.SEGMENT_PREVIEW, 3),
                cue(VoiceCueKind.SEGMENT_START, 3),
                cue(VoiceCueKind.HALFWAY, 3),
                cue(VoiceCueKind.SEGMENT_PREVIEW, 4),
                cue(VoiceCueKind.FINAL_SEGMENT, 4),
                cue(VoiceCueKind.WORKOUT_COMPLETE, 4),
            ),
            cues,
        )
    }

    @Test
    fun `start announces the workout and its first segment`() {
        val notStarted = WorkoutSessionStateMachine.create(timeline).valid()
        val running = WorkoutSessionStateMachine.start(notStarted).valid()

        assertEquals(
            listOf(cue(VoiceCueKind.WORKOUT_START, 0)),
            VoiceCuePlanner.plan(notStarted, running, WorkoutSessionAction.START),
        )
    }

    @Test
    fun `preview fires when the warning window is entered`() {
        val before = runningAt(timeline, 120 - SEGMENT_CHANGE_WARNING_SECONDS - 1)
        val entering = WorkoutSessionStateMachine.advance(before, 1).valid()

        assertEquals(
            listOf(cue(VoiceCueKind.SEGMENT_PREVIEW, 1)),
            VoiceCuePlanner.plan(before, entering, WorkoutSessionAction.ADVANCE),
        )
    }

    @Test
    fun `a tick that jumps past the preview and the boundary only announces the new segment`() {
        val before = runningAt(timeline, 100)
        val after = WorkoutSessionStateMachine.advance(before, 50).valid()

        assertEquals(
            listOf(cue(VoiceCueKind.SEGMENT_START, 1)),
            VoiceCuePlanner.plan(before, after, WorkoutSessionAction.ADVANCE),
        )
    }

    @Test
    fun `segments shorter than three minutes have no halfway cue`() {
        val before = runningAt(timeline, 359)
        val after = WorkoutSessionStateMachine.advance(before, 1).valid()

        assertEquals(emptyList<VoiceCue>(), VoiceCuePlanner.plan(before, after, WorkoutSessionAction.ADVANCE))
    }

    @Test
    fun `pause and resume each announce once and name the current segment`() {
        val running = runningAt(timeline, 150)
        val paused = WorkoutSessionStateMachine.pause(running).valid()
        val resumed = WorkoutSessionStateMachine.resume(paused).valid()

        assertEquals(
            listOf(cue(VoiceCueKind.PAUSED, 1)),
            VoiceCuePlanner.plan(running, paused, WorkoutSessionAction.PAUSE),
        )
        assertEquals(
            listOf(cue(VoiceCueKind.RESUMED, 1)),
            VoiceCuePlanner.plan(paused, resumed, WorkoutSessionAction.RESUME),
        )
    }

    @Test
    fun `skipping into the peak segment only announces the skip`() {
        val running = runningAt(timeline, 150)
        val skipped = WorkoutSessionStateMachine.skipSegment(running).valid()

        assertEquals(
            listOf(cue(VoiceCueKind.SKIPPED, 2)),
            VoiceCuePlanner.plan(running, skipped, WorkoutSessionAction.SKIP_SEGMENT),
        )
    }

    @Test
    fun `stopping early announces the end from running or paused`() {
        val running = runningAt(timeline, 150)
        val paused = WorkoutSessionStateMachine.pause(running).valid()

        assertEquals(
            listOf(cue(VoiceCueKind.ENDED, 1)),
            VoiceCuePlanner.plan(running, WorkoutSessionStateMachine.stop(running).valid(), WorkoutSessionAction.STOP),
        )
        assertEquals(
            listOf(cue(VoiceCueKind.ENDED, 1)),
            VoiceCuePlanner.plan(paused, WorkoutSessionStateMachine.stop(paused).valid(), WorkoutSessionAction.STOP),
        )
    }

    @Test
    fun `an unchanged state or a manual override says nothing`() {
        val running = runningAt(timeline, 150)

        assertEquals(emptyList<VoiceCue>(), VoiceCuePlanner.plan(running, running, WorkoutSessionAction.ADVANCE))
        assertEquals(emptyList<VoiceCue>(), VoiceCuePlanner.plan(running, running, WorkoutSessionAction.MANUAL_OVERRIDE))
    }

    @Test
    fun `without effort levels the hardest segment is a normal segment start`() {
        val unrated = timeline(
            segment("Warm Up", 0, 120, null),
            segment("Climb", 120, 300, null),
            segment("Cool Down", 300, 420, null),
        )
        val before = runningAt(unrated, 119)
        val after = WorkoutSessionStateMachine.advance(before, 1).valid()

        assertEquals(
            listOf(cue(VoiceCueKind.SEGMENT_START, 1)),
            VoiceCuePlanner.plan(before, after, WorkoutSessionAction.ADVANCE),
        )
    }

    @Test
    fun `only halfway may be dropped when another cue is speaking`() {
        assertFalse(VoiceCueKind.HALFWAY.required)
        VoiceCueKind.entries.filter { it != VoiceCueKind.HALFWAY }.forEach {
            assertTrue("$it must be spoken", it.required)
        }
    }

    private fun cue(kind: VoiceCueKind, segmentIndex: Int) = VoiceCue(kind, segmentIndex)

    private fun started(timeline: WorkoutTimeline): WorkoutSessionState =
        WorkoutSessionStateMachine.start(WorkoutSessionStateMachine.create(timeline).valid()).valid()

    private fun runningAt(timeline: WorkoutTimeline, elapsedSeconds: Int): WorkoutSessionState {
        val started = started(timeline)
        return if (elapsedSeconds == 0) started else WorkoutSessionStateMachine.advance(started, elapsedSeconds).valid()
    }

    private fun WorkoutSessionResult.valid(): WorkoutSessionState = (this as WorkoutSessionResult.Valid).state

    private fun timeline(vararg segments: WorkoutTimelineSegment) = WorkoutTimeline(
        programId = ProgramId("VOICE_TEST"),
        totalDurationSeconds = segments.last().endSecond,
        segments = segments.toList(),
    )

    private fun segment(name: String, start: Int, end: Int, effort: EffortLevel?) = WorkoutTimelineSegment(
        name = name,
        startSecond = start,
        endSecond = end,
        targetSpeed = SpeedTenths(30),
        targetIncline = InclineTenths(10),
        effort = effort,
    )
}
