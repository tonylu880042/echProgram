package com.echelon.console.data

import com.echelon.console.domain.ProgramDetail
import com.echelon.console.domain.VoiceCue
import com.echelon.console.domain.VoiceCueKind
import com.echelon.console.domain.WorkoutTimeline
import com.echelon.console.domain.WorkoutTimelineSegment
import com.echelon.console.domain.Zone2HeartRateStatus
import org.junit.Assert.assertEquals
import org.junit.Test
import java.io.File

/** The offline voice skips any word missing from its lexicon, so every word the coach can say must be in it. */
class CoachLexiconCoverageTest {
    private val programs = StaticProgramCatalog()
    private val scripts = StaticCoachScriptCatalog()

    @Test
    fun `the bundled lexicon covers every word the coach can say`() {
        val lexicon = File("src/main/assets/voice/lexicon-en-us.txt").useLines { lines ->
            lines.filterNot { it.startsWith("#") }.map { it.substringBefore(" || ") }.toSet()
        }
        val heartRates = listOf(null) + Zone2HeartRateStatus.entries
        // ponytail: generated programs (Surprise Me, 5K Ready, Vertical) are covered through their catalog
        // profiles only; their generators use plain words like BUILD and RECOVERY. Enumerate them if that changes.
        val words = (programs.listPrograms().map { it.id } + programs.listHeroPrograms().map { it.id }).toSet()
            .flatMap { id ->
                val timeline = timelineOf(requireNotNull(programs.findProgramDetail(id)))
                VoiceCueKind.entries.flatMap { kind ->
                    timeline.segments.indices.flatMap { index ->
                        heartRates.map { scripts.line(VoiceCue(kind, index), timeline, it) }
                    }
                }
            }
            .flatMap { line -> WORD.findAll(line.lowercase()).map { it.value } }
            .filterNot { word -> word.all(Char::isDigit) } // numbers are spelled out by the text normalizer
            .toSet()

        assertEquals(emptySet<String>(), words - lexicon)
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

    private companion object {
        val WORD = Regex("[a-z0-9']+")
    }
}
