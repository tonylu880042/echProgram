package com.echelon.console.data

import com.echelon.console.domain.EffortLevel
import com.echelon.console.domain.FiveKReadyBaselinePace
import com.echelon.console.domain.FiveKReadyBaselineSource
import com.echelon.console.domain.FiveKReadySessionGenerationResult
import com.echelon.console.domain.FiveKReadySessionGenerator
import com.echelon.console.domain.FiveKReadySessionGeneratorInput
import com.echelon.console.domain.InclineTenths
import com.echelon.console.domain.ProgramDetail
import com.echelon.console.domain.ProgramId
import com.echelon.console.domain.SpeedTenths
import com.echelon.console.domain.SurpriseWorkoutEffort
import com.echelon.console.domain.SurpriseWorkoutGenerationResult
import com.echelon.console.domain.SurpriseWorkoutGenerator
import com.echelon.console.domain.SurpriseWorkoutGeneratorInput
import com.echelon.console.domain.VerticalTarget
import com.echelon.console.domain.VerticalWorkoutGenerationResult
import com.echelon.console.domain.VerticalWorkoutGenerator
import com.echelon.console.domain.VerticalWorkoutGeneratorInput
import com.echelon.console.domain.VoiceCue
import com.echelon.console.domain.VoiceCueKind
import com.echelon.console.domain.WorkoutTimeline
import com.echelon.console.domain.WorkoutTimelineSegment
import com.echelon.console.domain.Zone2HeartRateStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class StaticCoachClipCatalogTest {
    private val programs = StaticProgramCatalog()
    private val clips = StaticCoachClipCatalog()
    private val allIds = programs.listHeroPrograms().map { it.id } + programs.listPrograms().map { it.id }

    private val sample = WorkoutTimeline(
        programId = ProgramId("FAT_BURN"),
        totalDurationSeconds = 1800,
        segments = listOf(
            segment("Warm Up", 0, 300, speed = 30, incline = 10, EffortLevel.EASY),
            segment("Climb", 300, 600, speed = 35, incline = 80, EffortLevel.HARD),
            segment("Push", 600, 900, speed = 45, incline = 30, EffortLevel.VERY_HARD),
            segment("Big Climb", 900, 1200, speed = 45, incline = 120, EffortLevel.MAX),
            segment("Cool Down", 1200, 1800, speed = 28, incline = 10, EffortLevel.EASY),
        ),
    )

    @Test
    fun `workout start composes program, duration, first segment targets, and persona clips`() {
        assertEquals(
            listOf(
                "prog_start_fat_burn",
                "dur_30",
                "conn_first_up",
                "seg_warm_up",
                "conn_set_speed",
                "spd_30",
                "conn_and_incline",
                "inc_10",
                "persona_start_fat_burn",
            ),
            clips.clips(VoiceCue(VoiceCueKind.WORKOUT_START, 0), sample, null),
        )
    }

    @Test
    fun `segment preview stitches direction changes cleanly and uses hold pace when unchanged`() {
        // Both rise: verb once
        assertEquals(
            listOf("conn_get_ready_ten", "seg_climb", "conn_raise_speed", "spd_35", "conn_and_incline", "inc_80"),
            clips.clips(VoiceCue(VoiceCueKind.SEGMENT_PREVIEW, 1), sample, null),
        )
        // Speed rises, incline lowers
        assertEquals(
            listOf("conn_ten_seconds_next", "seg_push", "conn_raise_speed", "spd_45", "conn_lower_incline", "inc_30"),
            clips.clips(VoiceCue(VoiceCueKind.SEGMENT_PREVIEW, 2), sample, null),
        )
        // Speed unchanged, incline rises
        assertEquals(
            listOf("conn_get_ready_ten", "seg_big_climb", "conn_raise_incline", "inc_120"),
            clips.clips(VoiceCue(VoiceCueKind.SEGMENT_PREVIEW, 3), sample, null),
        )
        // Preview of segment 0 (no change) -> hold pace
        assertEquals(
            listOf("conn_ten_seconds_next", "seg_warm_up", "conn_hold_pace"),
            clips.clips(VoiceCue(VoiceCueKind.SEGMENT_PREVIEW, 0), sample, null),
        )
    }

    @Test
    fun `peak, halfway, zone2, final, pause, resume, skip, complete, and end resolve expected clip IDs`() {
        assertEquals(
            listOf("seg_big_climb", "effort_5_short", "persona_peak_fat_burn"),
            clips.clips(VoiceCue(VoiceCueKind.PEAK_START, 3), sample, null),
        )
        assertEquals(
            listOf("common_halfway_0"),
            clips.clips(VoiceCue(VoiceCueKind.HALFWAY, 0), sample, null),
        )
        assertEquals(
            listOf("persona_halfway_fat_burn"),
            clips.clips(VoiceCue(VoiceCueKind.HALFWAY, 2), sample, null),
        )
        assertEquals(
            listOf("zone2_too_high"),
            clips.clips(VoiceCue(VoiceCueKind.HALFWAY, 1), sample, Zone2HeartRateStatus.TOO_HIGH),
        )
        assertEquals(
            listOf("seg_cool_down", "common_final_suffix"),
            clips.clips(VoiceCue(VoiceCueKind.FINAL_SEGMENT, 4), sample, null),
        )
        assertEquals(listOf("common_paused"), clips.clips(VoiceCue(VoiceCueKind.PAUSED, 1), sample, null))
        assertEquals(listOf("common_ended"), clips.clips(VoiceCue(VoiceCueKind.ENDED, 1), sample, null))
        assertEquals(
            listOf("conn_back_at_it", "seg_push", "conn_speed", "spd_45", "conn_incline", "inc_30"),
            clips.clips(VoiceCue(VoiceCueKind.RESUMED, 2), sample, null),
        )
        assertEquals(
            listOf("conn_skipping_ahead", "seg_push", "conn_set_speed", "spd_45", "conn_and_incline", "inc_30"),
            clips.clips(VoiceCue(VoiceCueKind.SKIPPED, 2), sample, null),
        )
        assertEquals(listOf("common_complete_0"), clips.clips(VoiceCue(VoiceCueKind.WORKOUT_COMPLETE, 4), sample, null))
    }

    @Test
    fun `fractional inclines and high speeds snap to treadmill hardware clip steps`() {
        val dynamic = WorkoutTimeline(
            programId = ProgramId("SURPRISE_ME"),
            totalDurationSeconds = 1200,
            segments = listOf(
                segment("Warm Up", 0, 600, speed = 28, incline = 0, EffortLevel.EASY),
                segment("Build 1", 600, 1200, speed = 73, incline = 24, EffortLevel.HARD),
            ),
        )

        assertEquals(
            listOf("conn_get_ready_ten", "seg_build_1", "conn_raise_speed", "spd_75", "conn_and_incline", "inc_25"),
            clips.clips(VoiceCue(VoiceCueKind.SEGMENT_PREVIEW, 1), dynamic, null),
        )
    }

    @Test
    fun `every clip ID produced across all 22 static and generated programs is valid and non-empty`() {
        val validPattern = Regex("^[a-z0-9_]+$")
        val timelines = allIds.map { id -> timelineOf(requireNotNull(programs.findProgramDetail(id))) } +
            generatedTimelines()

        timelines.forEach { timeline ->
            VoiceCueKind.entries.forEach { kind ->
                timeline.segments.indices.forEach { index ->
                    val ids = clips.clips(VoiceCue(kind, index), timeline, null)
                    assertTrue("${timeline.programId.value} $kind $index produced no clips", ids.isNotEmpty())
                    ids.forEach { clipId ->
                        assertTrue("Invalid clip ID '$clipId'", validPattern.matches(clipId))
                    }
                }
            }
        }
    }

    private fun generatedTimelines(): List<WorkoutTimeline> {
        val surprise = (
            SurpriseWorkoutGenerator().generate(
                SurpriseWorkoutGeneratorInput(
                    durationMinutes = 45,
                    effort = SurpriseWorkoutEffort.HARD,
                    userProfileRevision = "rev-1",
                    regenerationIndex = 1,
                    generatorVersion = "v1",
                    userMaxSpeed = SpeedTenths(80),
                    machineMaxSpeed = SpeedTenths(120),
                    userMaxIncline = InclineTenths(100),
                    machineMaxIncline = InclineTenths(150),
                ),
            ) as SurpriseWorkoutGenerationResult.Generated
            ).draft
        val fiveK = (
            FiveKReadySessionGenerator().generate(
                FiveKReadySessionGeneratorInput(
                    durationMinutes = 30,
                    baselinePace = FiveKReadyBaselinePace(SpeedTenths(47), FiveKReadyBaselineSource.USER_ENTERED),
                    userMaxSpeed = SpeedTenths(60),
                    machineMaxSpeed = SpeedTenths(120),
                    userMaxIncline = InclineTenths(60),
                    machineMaxIncline = InclineTenths(150),
                ),
            ) as FiveKReadySessionGenerationResult.Generated
            ).draft
        val vertical = (
            VerticalWorkoutGenerator().generate(
                VerticalWorkoutGeneratorInput(
                    target = VerticalTarget.ONE_THOUSAND_FEET,
                    userMaxSpeed = SpeedTenths(40),
                    machineMaxSpeed = SpeedTenths(120),
                    userMaxIncline = InclineTenths(150),
                    machineMaxIncline = InclineTenths(150),
                ),
            ) as VerticalWorkoutGenerationResult.Generated
            ).draft

        return listOf(
            timelineFromProfile(ProgramId("SURPRISE_ME"), surprise.profile),
            timelineFromProfile(ProgramId("5K_READY"), fiveK.profile),
            timelineFromProfile(ProgramId("VERTICAL"), vertical.profile),
        )
    }

    private fun timelineOf(detail: ProgramDetail): WorkoutTimeline =
        timelineFromProfile(detail.programId, detail.profile)

    private fun timelineFromProfile(
        programId: ProgramId,
        profile: List<com.echelon.console.domain.ProgramSegmentSummary>,
    ): WorkoutTimeline {
        var start = 0
        val segments = profile.map { summary ->
            val end = start + summary.duration.value * 60
            WorkoutTimelineSegment(summary.name, start, end, summary.speed, summary.incline, effort = summary.effort)
                .also { start = end }
        }
        return WorkoutTimeline(programId, start, segments)
    }

    private fun segment(name: String, start: Int, end: Int, speed: Int, incline: Int, effort: EffortLevel) =
        WorkoutTimelineSegment(name, start, end, SpeedTenths(speed), InclineTenths(incline), effort = effort)
}
