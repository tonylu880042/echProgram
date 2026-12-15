package com.echelon.console.data

import com.echelon.console.application.usecase.CoachScriptCatalog
import com.echelon.console.domain.EffortLevel
import com.echelon.console.domain.VoiceCue
import com.echelon.console.domain.VoiceCueKind
import com.echelon.console.domain.WorkoutTimeline
import com.echelon.console.domain.WorkoutTimelineSegment

/**
 * English coaching lines from docs/VOICE_COACH.md section 4. Lines that have variants rotate by segment
 * index, so the same segment always gets the same line. Wording is a proposal pending client review.
 */
class StaticCoachScriptCatalog : CoachScriptCatalog {
    override fun line(cue: VoiceCue, timeline: WorkoutTimeline): String {
        val index = cue.segmentIndex
        val segment = timeline.segments[index]
        val persona = personas[timeline.programId.value]
        return when (cue.kind) {
            VoiceCueKind.WORKOUT_START -> listOfNotNull(
                "Let's start ${spokenNames[timeline.programId.value] ?: "your workout"}.",
                "${timeline.totalDurationSeconds / 60} minutes today.",
                "First up, ${segment.name}: ${setTargets(segment)}.",
                persona?.start,
            ).joinToString(" ")

            VoiceCueKind.SEGMENT_PREVIEW -> preview(timeline.segments.getOrNull(index - 1) ?: segment, segment, index)
            VoiceCueKind.SEGMENT_START -> listOfNotNull(
                "${segment.name}.",
                segment.effort?.let { "${it.shortLabel()} ${it.talkTestLine()}" },
            ).joinToString(" ")

            VoiceCueKind.PEAK_START -> listOfNotNull(
                "${segment.name}.",
                segment.effort?.shortLabel(),
                persona?.peak ?: "This is the hardest block today.",
            ).joinToString(" ")

            VoiceCueKind.HALFWAY -> HALFWAY_LINES.rotate(index)
            VoiceCueKind.FINAL_SEGMENT -> "${segment.name}. Last block. Bring it down and let your breathing settle."
            VoiceCueKind.WORKOUT_COMPLETE -> COMPLETE_LINES.rotate(index)
            VoiceCueKind.PAUSED -> "Paused. Take your time."
            VoiceCueKind.RESUMED ->
                "Back at it. ${segment.name}: speed ${segment.targetSpeed.value.spoken()} miles per hour, " +
                    "incline ${segment.targetIncline.value.spoken()} percent."
            VoiceCueKind.SKIPPED -> "Skipping ahead. ${segment.name}: ${setTargets(segment)}."
            VoiceCueKind.ENDED -> "Workout ended. Good effort."
        }
    }

    private fun preview(current: WorkoutTimelineSegment, next: WorkoutTimelineSegment, index: Int): String {
        val speed = change("speed", current.targetSpeed.value, next.targetSpeed.value, "miles per hour")
        val incline = change("incline", current.targetIncline.value, next.targetIncline.value, "percent")
        val changes = when {
            speed != null && incline != null && speed.first == incline.first ->
                "${speed.first} your ${speed.second} and your ${incline.second}"
            else -> listOfNotNull(speed, incline).joinToString(" and ") { "${it.first} your ${it.second}" }
        }
        return if (index % 2 == 0) {
            "Ten seconds. Next is ${next.name}" + if (changes.isEmpty()) ". Hold your pace." else ": $changes."
        } else {
            "Get ready for ${next.name} in ten. " +
                if (changes.isEmpty()) "Hold your pace." else "${changes.replaceFirstChar(Char::uppercase)}."
        }
    }

    /** Verb and "target to value unit", or null when the target does not change. */
    private fun change(target: String, from: Int, to: Int, unit: String): Pair<String, String>? = when {
        to > from -> "raise" to "$target to ${to.spoken()} $unit"
        to < from -> "lower" to "$target to ${to.spoken()} $unit"
        else -> null
    }

    private fun setTargets(segment: WorkoutTimelineSegment): String =
        "set your speed to ${segment.targetSpeed.value.spoken()} miles per hour " +
            "and your incline to ${segment.targetIncline.value.spoken()} percent"

    private data class Persona(val start: String, val peak: String)

    private companion object {
        val HALFWAY_LINES = listOf("Halfway through this block.", "Half done. Keep your breathing steady.")
        val COMPLETE_LINES = listOf("That's the workout. Nice work today.", "Done. Thanks for showing up.")

        /** Names written the way a speech engine should say them. */
        val spokenNames = mapOf(
            "FAT_BURN" to "Fat Burn",
            "GLUTE_BLAST" to "Glute Blast",
            "VERTICAL" to "Vertical",
            "SURPRISE_ME" to "Surprise Me",
            "SUMMIT" to "Summit",
            "HIIT_20" to "hit twenty",
            "SWEAT_30" to "Sweat thirty",
            "SPEED_LAB" to "Speed Lab",
            "BOOTY_BURN_15" to "Booty Burn fifteen",
            "5K_READY" to "five K Ready",
            "ECHELON_CHALLENGE" to "Echelon Challenge",
            "TWELVE_3_30" to "twelve three thirty",
            "POWER_WALK" to "Power Walk",
            "ROLLING_HILLS" to "Rolling Hills",
            "ZONE_2" to "Zone two",
            "WALK_RUN" to "Walk and Run",
            "ENDURANCE" to "Endurance",
            "PYRAMID" to "Pyramid",
            "RECOVERY_WALK" to "Recovery Walk",
            "QUICK_10" to "Quick ten",
            "CALORIE_TARGET" to "Calorie Target",
            "ECHELON_HYBRID_RUN" to "Echelon Hybrid Run",
        )

        // ponytail: hero programs only (increment V2); the other 18 follow after client review (V4).
        val personas = mapOf(
            "FAT_BURN" to Persona(
                start = "Steady work today: climbs and pushes, no sprints.",
                peak = "This is the big climb. Shorter steps, stay tall.",
            ),
            "GLUTE_BLAST" to Persona(
                start = "Hands off the rails if you can. Let your legs do the work.",
                peak = "Push through your heels. Squeeze at the top of each step.",
            ),
            "VERTICAL" to Persona(
                start = "One long climb. Pace yourself for the top.",
                peak = "Steepest part. Small steps, steady breathing.",
            ),
            "SURPRISE_ME" to Persona(
                start = "Let's see what we got today.",
                peak = "Here's the twist. You've got this.",
            ),
        )
    }
}

private fun List<String>.rotate(index: Int): String = this[index % size]

/** Tenths spoken without a trailing ".0": 30 -> "3", 45 -> "4.5". */
private fun Int.spoken(): String = if (this % 10 == 0) "${this / 10}" else "${this / 10}.${this % 10}"

private fun EffortLevel.shortLabel(): String = when (this) {
    EffortLevel.EASY -> "Easy pace."
    EffortLevel.MODERATE -> "Moderate."
    EffortLevel.HARD -> "Hard now."
    EffortLevel.VERY_HARD -> "Very hard."
    EffortLevel.MAX -> "Max effort."
}

private fun EffortLevel.talkTestLine(): String = when (this) {
    EffortLevel.EASY -> "You should be able to hold a full conversation."
    EffortLevel.MODERATE -> "You can still talk in full sentences."
    EffortLevel.HARD -> "Short phrases only."
    EffortLevel.VERY_HARD -> "Just a few words at a time."
    EffortLevel.MAX -> "Give it everything you have."
}
