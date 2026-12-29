package com.echelon.console.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class WorkoutCoachingAdvisorTest {
    private val nowMillis = 1_750_000_000_000L
    private val recentAssessedAt = nowMillis - 10L * 24 * 60 * 60 * 1000
    private val staleAssessedAt = nowMillis - 120L * 24 * 60 * 60 * 1000

    private val freshGerkin = FitnessAssessmentProfile(
        protocol = FitnessAssessmentProtocol.GERKIN,
        assessedAtMillis = recentAssessedAt,
        fitLevel = 5,
        vo2Max = 39f,
        hrMaxBpm = 185,
        thresholdPaceSecPerKm = 360,
        maxSafeInclineTenths = InclineTenths(95),
    )

    @Test
    fun `strong adherence with too easy feeling recommends leveling up and fitness retest`() {
        val report = completedReport(programId = "FAT_BURN", skipped = false)

        val insight = WorkoutCoachingAdvisor.evaluate(
            report = report,
            feeling = PostWorkoutFeeling.TOO_EASY,
            fitnessProfile = freshGerkin,
            nowEpochMillis = nowMillis,
        )

        assertEquals(AdherenceTier.STRONG, insight.adherenceTier)
        assertEquals(100, insight.adherencePercent)
        assertTrue(insight.suggestFitnessRetest)
        assertEquals(CoachingVoiceFeedback.SUGGEST_LEVEL_UP, insight.voiceFeedback)
        assertEquals(ProgramId("SWEAT_30"), insight.nextProgram.programId)
    }

    @Test
    fun `strong adherence with just right feeling affirms sweet spot without forcing retest`() {
        val report = completedReport(programId = "POWER_WALK", skipped = false)

        val insight = WorkoutCoachingAdvisor.evaluate(
            report = report,
            feeling = PostWorkoutFeeling.JUST_RIGHT,
            fitnessProfile = freshGerkin,
            nowEpochMillis = nowMillis,
        )

        assertEquals(AdherenceTier.STRONG, insight.adherenceTier)
        assertFalse(insight.suggestFitnessRetest)
        assertEquals(CoachingVoiceFeedback.SUGGEST_SWEET_SPOT, insight.voiceFeedback)
        assertEquals(ProgramId("FAT_BURN"), insight.nextProgram.programId)
    }

    @Test
    fun `strong adherence with very hard feeling recommends consolidation and recovery walk next`() {
        val report = completedReport(programId = "HIIT_20", skipped = false)

        val insight = WorkoutCoachingAdvisor.evaluate(
            report = report,
            feeling = PostWorkoutFeeling.VERY_HARD,
            fitnessProfile = freshGerkin,
            nowEpochMillis = nowMillis,
        )

        assertEquals(AdherenceTier.STRONG, insight.adherenceTier)
        assertFalse(insight.suggestFitnessRetest)
        assertEquals(CoachingVoiceFeedback.SUGGEST_CONSOLIDATE, insight.voiceFeedback)
        assertEquals(ProgramId("RECOVERY_WALK"), insight.nextProgram.programId)
    }

    @Test
    fun `partial session ended early responds empathetically and suggests recovery walk`() {
        val report = stoppedEarlyReport(programId = "GLUTE_BLAST")

        val insight = WorkoutCoachingAdvisor.evaluate(
            report = report,
            feeling = null,
            fitnessProfile = freshGerkin,
            nowEpochMillis = nowMillis,
        )

        assertEquals(AdherenceTier.PARTIAL, insight.adherenceTier)
        assertTrue(insight.adherencePercent < 70)
        assertEquals(CoachingVoiceFeedback.SUGGEST_REBUILD, insight.voiceFeedback)
        assertEquals(ProgramId("RECOVERY_WALK"), insight.nextProgram.programId)
    }

    @Test
    fun `stale fitness assessment prompts retest even when feeling is just right`() {
        val staleProfile = freshGerkin.copy(assessedAtMillis = staleAssessedAt)
        val report = completedReport(programId = "FAT_BURN", skipped = false)

        val insight = WorkoutCoachingAdvisor.evaluate(
            report = report,
            feeling = PostWorkoutFeeling.JUST_RIGHT,
            fitnessProfile = staleProfile,
            nowEpochMillis = nowMillis,
        )

        assertTrue(insight.suggestFitnessRetest)
    }

    private fun completedReport(programId: String, skipped: Boolean): WorkoutReport {
        val segments = listOf(
            SegmentReport(
                segment = WorkoutTimelineSegment("Warm Up", 0, 120, SpeedTenths(30), InclineTenths(10), effort = EffortLevel.EASY),
                activeSeconds = 120,
                outcome = SegmentOutcome.COMPLETED,
            ),
            SegmentReport(
                segment = WorkoutTimelineSegment("Push", 120, 240, SpeedTenths(50), InclineTenths(50), effort = EffortLevel.HARD),
                activeSeconds = if (skipped) 30 else 120,
                outcome = if (skipped) SegmentOutcome.SKIPPED else SegmentOutcome.COMPLETED,
            ),
            SegmentReport(
                segment = WorkoutTimelineSegment("Cool Down", 240, 360, SpeedTenths(28), InclineTenths(0), effort = EffortLevel.EASY),
                activeSeconds = 120,
                outcome = SegmentOutcome.COMPLETED,
            ),
        )
        return WorkoutReport(
            programId = ProgramId(programId),
            outcome = WorkoutOutcome.COMPLETED,
            activeSeconds = segments.sumOf { it.activeSeconds },
            plannedSeconds = 360,
            targetDistanceMiles = 0.4,
            targetElevationFeet = 40.0,
            averageSpeed = SpeedTenths(36),
            averageIncline = InclineTenths(20),
            segments = segments,
        )
    }

    private fun stoppedEarlyReport(programId: String): WorkoutReport {
        val segments = listOf(
            SegmentReport(
                segment = WorkoutTimelineSegment("Warm Up", 0, 120, SpeedTenths(30), InclineTenths(10), effort = EffortLevel.EASY),
                activeSeconds = 120,
                outcome = SegmentOutcome.COMPLETED,
            ),
            SegmentReport(
                segment = WorkoutTimelineSegment("Push", 120, 240, SpeedTenths(50), InclineTenths(50), effort = EffortLevel.HARD),
                activeSeconds = 30,
                outcome = SegmentOutcome.ENDED_HERE,
            ),
            SegmentReport(
                segment = WorkoutTimelineSegment("Cool Down", 240, 360, SpeedTenths(28), InclineTenths(0), effort = EffortLevel.EASY),
                activeSeconds = 0,
                outcome = SegmentOutcome.NOT_REACHED,
            ),
        )
        return WorkoutReport(
            programId = ProgramId(programId),
            outcome = WorkoutOutcome.ENDED_EARLY,
            activeSeconds = 150,
            plannedSeconds = 360,
            targetDistanceMiles = 0.15,
            targetElevationFeet = 10.0,
            averageSpeed = SpeedTenths(34),
            averageIncline = InclineTenths(18),
            segments = segments,
        )
    }
}
