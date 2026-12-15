package com.echelon.console.domain

import org.junit.Assert.assertEquals
import org.junit.Test

class WorkoutReportTest {
    @Test
    fun `full run reports active time, target estimates, and every segment completed`() {
        val report = completed(advance(start(), 180)).toReport()

        assertEquals(WorkoutOutcome.COMPLETED, report.outcome)
        assertEquals(180, report.activeSeconds)
        assertEquals(180, report.plannedSeconds)
        // (3.0 + 4.0 + 5.0 mph) x 60 s
        assertEquals(0.2, report.targetDistanceMiles, 1e-9)
        // (3.0 x 1% + 4.0 x 2% + 5.0 x 3%) mph x 60 s, in feet
        assertEquals(22.88, report.targetElevationFeet, 1e-9)
        assertEquals(SpeedTenths(40), report.averageSpeed)
        assertEquals(InclineTenths(20), report.averageIncline)
        assertEquals(List(3) { SegmentOutcome.COMPLETED }, report.segments.map { it.outcome })
        assertEquals(listOf(60, 60, 60), report.segments.map { it.activeSeconds })
    }

    @Test
    fun `skipped segment time is not counted as exercise`() {
        val atBuild = advance(start(), 60)
        val atFinish = running(WorkoutSessionStateMachine.skipSegment(atBuild))

        val report = completed(advance(atFinish, 60)).toReport()

        assertEquals(120, report.activeSeconds)
        assertEquals(180, report.plannedSeconds)
        assertEquals(
            listOf(SegmentOutcome.COMPLETED, SegmentOutcome.SKIPPED, SegmentOutcome.COMPLETED),
            report.segments.map { it.outcome },
        )
        assertEquals(listOf(60, 0, 60), report.segments.map { it.activeSeconds })
        assertEquals((3.0 + 5.0) * 60 / 3600, report.targetDistanceMiles, 1e-9)
    }

    @Test
    fun `partly run segment that is skipped keeps its seconds and reads skipped`() {
        val midBuild = advance(start(), 90)
        val atFinish = running(WorkoutSessionStateMachine.skipSegment(midBuild))

        val report = completed(advance(atFinish, 60)).toReport()

        assertEquals(150, report.activeSeconds)
        assertEquals(SegmentOutcome.SKIPPED, report.segments[1].outcome)
        assertEquals(30, report.segments[1].activeSeconds)
    }

    @Test
    fun `ending early marks the current segment and leaves later ones not reached`() {
        val stopped = WorkoutSessionStateMachine.stop(advance(start(), 90))

        val report = (valid(stopped) as WorkoutSessionState.Stopped).toReport()

        assertEquals(WorkoutOutcome.ENDED_EARLY, report.outcome)
        assertEquals(90, report.activeSeconds)
        assertEquals(
            listOf(SegmentOutcome.COMPLETED, SegmentOutcome.ENDED_HERE, SegmentOutcome.NOT_REACHED),
            report.segments.map { it.outcome },
        )
        assertEquals(listOf(60, 30, 0), report.segments.map { it.activeSeconds })
    }

    @Test
    fun `paused time is not counted`() {
        val paused = valid(WorkoutSessionStateMachine.pause(advance(start(), 30)))
        val stillPaused = valid(WorkoutSessionStateMachine.advance(paused, 45))
        val resumed = running(WorkoutSessionStateMachine.resume(stillPaused))

        val report = (valid(WorkoutSessionStateMachine.stop(resumed)) as WorkoutSessionState.Stopped).toReport()

        assertEquals(30, report.activeSeconds)
    }

    @Test
    fun `manual override target is what the estimate follows until the segment ends`() {
        val overridden = running(
            WorkoutSessionStateMachine.applyManualOverride(advance(start(), 30), SpeedTenths(60), InclineTenths(0)),
        )

        val report = completed(advance(overridden, 150)).toReport()

        // Warm Up: 3.0 mph x 30 s then 6.0 mph x 30 s; Build and Finish follow the profile.
        assertEquals((3.0 * 30 + 6.0 * 30 + 4.0 * 60 + 5.0 * 60) / 3600, report.targetDistanceMiles, 1e-9)
        assertEquals(180, report.activeSeconds)
    }

    @Test
    fun `ending before any movement has no averages`() {
        val stopped = valid(WorkoutSessionStateMachine.stop(start())) as WorkoutSessionState.Stopped

        val report = stopped.toReport()

        assertEquals(0, report.activeSeconds)
        assertEquals(null, report.averageSpeed)
        assertEquals(null, report.averageIncline)
        assertEquals(SegmentOutcome.ENDED_HERE, report.segments[0].outcome)
    }

    private fun timeline() = WorkoutTimeline(
        programId = ProgramId("TEST"),
        totalDurationSeconds = 180,
        segments = listOf(
            WorkoutTimelineSegment("Warm Up", 0, 60, SpeedTenths(30), InclineTenths(10)),
            WorkoutTimelineSegment("Build", 60, 120, SpeedTenths(40), InclineTenths(20)),
            WorkoutTimelineSegment("Finish", 120, 180, SpeedTenths(50), InclineTenths(30)),
        ),
    )

    private fun start(): WorkoutSessionState.Running =
        running(WorkoutSessionStateMachine.start(valid(WorkoutSessionStateMachine.create(timeline()))))

    private fun advance(state: WorkoutSessionState, seconds: Int): WorkoutSessionState =
        valid(WorkoutSessionStateMachine.advance(state, seconds))

    private fun valid(result: WorkoutSessionResult): WorkoutSessionState =
        (result as? WorkoutSessionResult.Valid)?.state ?: error("Expected valid result, got $result")

    private fun running(result: WorkoutSessionResult) = valid(result) as WorkoutSessionState.Running

    private fun completed(state: WorkoutSessionState) = state as WorkoutSessionState.Completed
}
