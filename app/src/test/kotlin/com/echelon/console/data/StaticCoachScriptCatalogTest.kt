package com.echelon.console.data

import com.echelon.console.application.usecase.line
import com.echelon.console.domain.EffortLevel
import com.echelon.console.domain.InclineTenths
import com.echelon.console.domain.ProgramDetail
import com.echelon.console.domain.ProgramId
import com.echelon.console.domain.SpeedTenths
import com.echelon.console.domain.VoiceCue
import com.echelon.console.domain.VoiceCueKind
import com.echelon.console.domain.WorkoutTimeline
import com.echelon.console.domain.WorkoutTimelineSegment
import com.echelon.console.domain.Zone2HeartRateStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class StaticCoachScriptCatalogTest {
    private val programs = StaticProgramCatalog()
    private val scripts = StaticCoachScriptCatalog()
    private val allIds = (programs.listHeroPrograms().map { it.id } + programs.listPrograms().map { it.id })

    private val sample = timeline(
        "FAT_BURN",
        segment("Warm Up", 0, 300, speed = 30, incline = 10, EffortLevel.EASY),
        segment("Climb", 300, 480, speed = 35, incline = 80, EffortLevel.HARD),
        segment("Push", 480, 660, speed = 45, incline = 30, EffortLevel.VERY_HARD),
        segment("Big Climb", 660, 840, speed = 45, incline = 120, EffortLevel.MAX),
        segment("Cool Down", 840, 1080, speed = 28, incline = 10, EffortLevel.EASY),
    )

    @Test
    fun `every catalog program has a spoken line for every cue at every segment`() {
        assertEquals(22, allIds.size)
        allIds.forEach { id ->
            val timeline = timelineOf(requireNotNull(programs.findProgramDetail(id)))
            VoiceCueKind.entries.forEach { kind ->
                timeline.segments.indices.forEach { index ->
                    val line = scripts.line(VoiceCue(kind, index), timeline)
                    assertTrue("${id.value} $kind $index is blank", line.isNotBlank())
                    assertFalse("${id.value} $kind $index has an unfilled slot: $line", '{' in line)
                }
            }
        }
    }

    @Test
    fun `no spoken line makes a claim the product cannot back`() {
        val banned = listOf(
            "burn fat", "fat loss", "lose weight", "weight loss", "guarantee", "personal best",
            "record", "bpm", "beats per minute", "heart rate", "calories burned", "cure",
        )
        allIds.forEach { id ->
            val timeline = timelineOf(requireNotNull(programs.findProgramDetail(id)))
            VoiceCueKind.entries.forEach { kind ->
                timeline.segments.indices.forEach { index ->
                    val line = scripts.line(VoiceCue(kind, index), timeline).lowercase()
                    banned.forEach { phrase -> assertFalse("${id.value} $kind says '$phrase': $line", phrase in line) }
                }
            }
        }
    }

    @Test
    fun `workout start names the program, its length and the first targets`() {
        assertEquals(
            "Let's start Fat Burn. 18 minutes today. First up, Warm Up: set your speed to 3 miles per hour " +
                "and your incline to 1 percent. Steady work today: climbs and pushes, no sprints.",
            scripts.line(VoiceCue(VoiceCueKind.WORKOUT_START, 0), sample),
        )
    }

    @Test
    fun `preview tells which way each target moves and leaves out targets that stay the same`() {
        assertEquals(
            "Ten seconds. Next is Push: raise your speed to 4.5 miles per hour and lower your incline to 3 percent.",
            scripts.line(VoiceCue(VoiceCueKind.SEGMENT_PREVIEW, 2), sample),
        )
        assertEquals(
            "Get ready for Big Climb in ten. Raise your incline to 12 percent.",
            scripts.line(VoiceCue(VoiceCueKind.SEGMENT_PREVIEW, 3), sample),
        )
    }

    @Test
    fun `when both targets move the same way the verb is said once`() {
        assertEquals(
            "Get ready for Climb in ten. Raise your speed to 3.5 miles per hour and your incline to 8 percent.",
            scripts.line(VoiceCue(VoiceCueKind.SEGMENT_PREVIEW, 1), sample),
        )
    }

    @Test
    fun `halfway never borrows the peak line`() {
        sample.segments.indices.forEach { index ->
            val line = scripts.line(VoiceCue(VoiceCueKind.HALFWAY, index), sample)
            assertFalse("halfway at $index says the peak line: $line", "big climb" in line.lowercase())
        }
    }

    @Test
    fun `segment start describes effort with the talk test`() {
        assertEquals(
            "Climb. Hard now. Short phrases only.",
            scripts.line(VoiceCue(VoiceCueKind.SEGMENT_START, 1), sample),
        )
        assertEquals(
            "Push. Very hard. Just a few words at a time.",
            scripts.line(VoiceCue(VoiceCueKind.SEGMENT_START, 2), sample),
        )
    }

    @Test
    fun `hero programs speak their own line at the peak`() {
        assertEquals(
            "Big Climb. Max effort. This is the big climb. Shorter steps, stay tall.",
            scripts.line(VoiceCue(VoiceCueKind.PEAK_START, 3), sample),
        )
    }

    @Test
    fun `a program without its own lines falls back to the shared peak line`() {
        val custom = sample.copy(programId = ProgramId("CUSTOM"))

        assertEquals(
            "Big Climb. Max effort. This is the hardest block today.",
            scripts.line(VoiceCue(VoiceCueKind.PEAK_START, 3), custom),
        )
    }

    @Test
    fun `every catalog program has its own start, peak and halfway line`() {
        val shared = setOf("Halfway through this block.", "Half done. Keep your breathing steady.")
        allIds.forEach { id ->
            val timeline = timelineOf(requireNotNull(programs.findProgramDetail(id)))
            val start = scripts.line(VoiceCue(VoiceCueKind.WORKOUT_START, 0), timeline)
            val peak = scripts.line(VoiceCue(VoiceCueKind.PEAK_START, 1), timeline)
            val halfways = (0..2).map { scripts.line(VoiceCue(VoiceCueKind.HALFWAY, it), timeline) }

            assertTrue("${id.value} start has no own line: $start", start.substringAfter(" percent.").isNotBlank())
            assertFalse("${id.value} peak is the shared line", peak.endsWith("This is the hardest block today."))
            assertTrue("${id.value} halfway has no own line: $halfways", halfways.any { it !in shared })
        }
    }

    @Test
    fun `workout start states the length once because programs can change duration`() {
        allIds.forEach { id ->
            val timeline = timelineOf(requireNotNull(programs.findProgramDetail(id)))
            val start = scripts.line(VoiceCue(VoiceCueKind.WORKOUT_START, 0), timeline)

            assertEquals("${id.value}: $start", 1, Regex("minute").findAll(start.lowercase()).count())
        }
    }

    @Test
    fun `a program halfway line takes its turn with the shared ones`() {
        val speedLab = sample.copy(programId = ProgramId("SPEED_LAB"))

        assertEquals(
            listOf("Halfway through this block.", "Half done. Keep your breathing steady.", "Halfway. Relax your shoulders."),
            (0..2).map { scripts.line(VoiceCue(VoiceCueKind.HALFWAY, it), speedLab) },
        )
    }

    @Test
    fun `zone 2 halfway gives heart-rate advice without numbers`() {
        val zone2 = sample.copy(programId = ProgramId("ZONE_2"))
        val halfway = VoiceCue(VoiceCueKind.HALFWAY, 1)

        assertEquals(
            "You're above your range. Ease off a little.",
            scripts.line(halfway, zone2, Zone2HeartRateStatus.TOO_HIGH),
        )
        assertEquals(
            "You're below your range. You can pick it up a little.",
            scripts.line(halfway, zone2, Zone2HeartRateStatus.TOO_LOW),
        )
        assertEquals(
            "You're in your range. Hold this effort.",
            scripts.line(halfway, zone2, Zone2HeartRateStatus.IN_ZONE),
        )
        assertEquals(
            "Heart rate isn't available. Go by feel.",
            scripts.line(halfway, zone2, Zone2HeartRateStatus.HR_SIGNAL_LOST),
        )
        assertEquals(
            scripts.line(VoiceCue(VoiceCueKind.PAUSED, 1), zone2),
            scripts.line(VoiceCue(VoiceCueKind.PAUSED, 1), zone2, Zone2HeartRateStatus.TOO_HIGH),
        )
    }

    @Test
    fun `resume and skip restate the current targets`() {
        assertEquals(
            "Back at it. Push: speed 4.5 miles per hour, incline 3 percent.",
            scripts.line(VoiceCue(VoiceCueKind.RESUMED, 2), sample),
        )
        assertEquals(
            "Skipping ahead. Push: set your speed to 4.5 miles per hour and your incline to 3 percent.",
            scripts.line(VoiceCue(VoiceCueKind.SKIPPED, 2), sample),
        )
    }

    @Test
    fun `lines rotate by segment index and repeat for the same segment`() {
        val first = scripts.line(VoiceCue(VoiceCueKind.HALFWAY, 1), sample)
        val second = scripts.line(VoiceCue(VoiceCueKind.HALFWAY, 2), sample)

        assertNotEquals(first, second)
        assertEquals(first, scripts.line(VoiceCue(VoiceCueKind.HALFWAY, 1), sample))
    }

    @Test
    fun `an unknown program still gets a neutral line`() {
        val custom = sample.copy(programId = ProgramId("CUSTOM"))

        assertTrue(
            scripts.line(VoiceCue(VoiceCueKind.WORKOUT_START, 0), custom).startsWith("Let's start your workout."),
        )
    }

    private fun timelineOf(detail: ProgramDetail): WorkoutTimeline {
        var start = 0
        val segments = detail.profile.map { summary ->
            val end = start + summary.duration.value * 60
            WorkoutTimelineSegment(summary.name, start, end, summary.speed, summary.incline, effort = summary.effort)
                .also { start = end }
        }
        return WorkoutTimeline(detail.programId, start, segments)
    }

    private fun timeline(id: String, vararg segments: WorkoutTimelineSegment) =
        WorkoutTimeline(ProgramId(id), segments.last().endSecond, segments.toList())

    private fun segment(name: String, start: Int, end: Int, speed: Int, incline: Int, effort: EffortLevel) =
        WorkoutTimelineSegment(name, start, end, SpeedTenths(speed), InclineTenths(incline), effort = effort)
}
