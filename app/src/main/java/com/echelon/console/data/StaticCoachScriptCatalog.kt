package com.echelon.console.data

import com.echelon.console.application.usecase.CoachScriptCatalog
import com.echelon.console.domain.EffortLevel
import com.echelon.console.domain.VoiceCue
import com.echelon.console.domain.VoiceCueKind
import com.echelon.console.domain.WorkoutTimeline
import com.echelon.console.domain.WorkoutTimelineSegment
import com.echelon.console.domain.Zone2HeartRateStatus

/**
 * English coaching lines from docs/VOICE_COACH.md section 4. Lines that have variants rotate by segment
 * index, so the same segment always gets the same line. Wording is a proposal pending client review.
 */
class StaticCoachScriptCatalog : CoachScriptCatalog {
    override fun line(cue: VoiceCue, timeline: WorkoutTimeline, heartRate: Zone2HeartRateStatus?): String {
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

            VoiceCueKind.HALFWAY -> heartRate?.let(::heartRateLine)
                ?: (HALFWAY_LINES + listOfNotNull(persona?.halfway)).rotate(index)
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

    /** No numbers in ZONE 2 advice: the coach never says heart-rate figures (section 3). */
    private fun heartRateLine(status: Zone2HeartRateStatus): String = when (status) {
        Zone2HeartRateStatus.TOO_HIGH -> "You're above your range. Ease off a little."
        Zone2HeartRateStatus.TOO_LOW -> "You're below your range. You can pick it up a little."
        Zone2HeartRateStatus.IN_ZONE -> "You're in your range. Hold this effort."
        Zone2HeartRateStatus.HR_SIGNAL_LOST -> "Heart rate isn't available. Go by feel."
    }

    /** [halfway] must suit any block of the program, from warm-up to cool down. */
    private data class Persona(val start: String, val peak: String, val halfway: String)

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

        // Proposed lines pending client review (docs/VOICE_COACH.md section 9, question 6). Start lines never
        // state the length: the shared start line already does, and most programs offer several durations.
        val personas = mapOf(
            "FAT_BURN" to Persona(
                start = "Steady work today: climbs and pushes, no sprints.",
                peak = "This is the big climb. Shorter steps, stay tall.",
                halfway = "Halfway. Stay tall and keep your steps steady.",
            ),
            "GLUTE_BLAST" to Persona(
                start = "Hands off the rails if you can. Let your legs do the work.",
                peak = "Push through your heels. Squeeze at the top of each step.",
                halfway = "Halfway. Keep your hands light on the rails, or off them.",
            ),
            "VERTICAL" to Persona(
                start = "One long climb. Pace yourself for the top.",
                peak = "Steepest part. Small steps, steady breathing.",
                halfway = "Halfway through this block. Find a rhythm you can keep.",
            ),
            "SURPRISE_ME" to Persona(
                start = "Let's see what we got today.",
                peak = "Here's the twist. You've got this.",
                halfway = "Halfway there. Stay loose.",
            ),
            "SUMMIT" to Persona(
                start = "We're heading for the summit, one block at a time.",
                peak = "Summit push. Lean in slightly, keep your chest up.",
                halfway = "Halfway. Keep your chest up.",
            ),
            "TWELVE_3_30" to Persona(
                start = "Steep and steady walking. Simple, and no rush.",
                peak = "Stay off the rails. Find your rhythm.",
                halfway = "Halfway. Stay off the rails if you can.",
            ),
            "HIIT_20" to Persona(
                start = "Work hard, recover fully.",
                peak = "All out. Short and sharp.",
                halfway = "Halfway. Shake out your hands.",
            ),
            "SWEAT_30" to Persona(
                start = "Mixed work today. Let's get sweaty.",
                peak = "Keep moving. Shake out your arms.",
                halfway = "Halfway. Loose shoulders, steady breathing.",
            ),
            "PYRAMID" to Persona(
                start = "We build up, hit the top, then come back down.",
                peak = "Top of the pyramid. From here it gets easier.",
                halfway = "Halfway through this step of the pyramid.",
            ),
            "SPEED_LAB" to Persona(
                start = "Speed work today. Quick feet, relaxed shoulders.",
                peak = "Fastest block. Light, quick steps.",
                halfway = "Halfway. Relax your shoulders.",
            ),
            "BOOTY_BURN_15" to Persona(
                start = "Steep and focused today.",
                peak = "Steepest block. Drive from your glutes.",
                halfway = "Halfway. Stay upright and push through your heels.",
            ),
            "5K_READY" to Persona(
                start = "One session toward your 5K. Run your own pace.",
                peak = "Run tall, relax your hands.",
                halfway = "Halfway. Relax your hands and your jaw.",
            ),
            "WALK_RUN" to Persona(
                start = "We'll mix walking and running. Every run counts.",
                peak = "Run block. Easy breathing, you can walk again soon.",
                halfway = "Halfway through this block. Keep your breathing easy.",
            ),
            "ECHELON_CHALLENGE" to Persona(
                start = "A tougher session today. Take it block by block.",
                peak = "Hardest block. Stay with it.",
                halfway = "Halfway. Take it one minute at a time.",
            ),
            "POWER_WALK" to Persona(
                start = "Brisk walking. Swing your arms.",
                peak = "Pick up the pace. Strong arms.",
                halfway = "Halfway. Keep those arms swinging.",
            ),
            "ROLLING_HILLS" to Persona(
                start = "Rolling hills ahead: up, down, and up again.",
                peak = "Top of this hill. Easier ground is coming.",
                halfway = "Halfway. Shorten your stride when it gets steep.",
            ),
            "ENDURANCE" to Persona(
                start = "A long, steady session. Settle into a pace you can hold.",
                peak = "Stay relaxed. Check your shoulders.",
                halfway = "Halfway. Settle in and breathe steadily.",
            ),
            "ZONE_2" to Persona(
                start = "Easy and steady. Stay in the range you set.",
                peak = "Keep it conversational.",
                halfway = "Halfway. Nice and easy.",
            ),
            "RECOVERY_WALK" to Persona(
                start = "Easy recovery today. Nothing to prove.",
                peak = "Loosen your shoulders. Breathe out slowly.",
                halfway = "Halfway. Breathe out slowly.",
            ),
            "QUICK_10" to Persona(
                start = "Short and focused. Let's make it count.",
                peak = "Last push before you cool down.",
                halfway = "Halfway. Keep it tidy.",
            ),
            "CALORIE_TARGET" to Persona(
                start = "We're working toward your calorie goal. Calories are estimates.",
                peak = "Keep a pace you can hold.",
                halfway = "Halfway through this block. Stay consistent.",
            ),
            "ECHELON_HYBRID_RUN" to Persona(
                start = "Running blocks with steady work in between.",
                peak = "Strong finish on this block.",
                halfway = "Halfway. Stay light on your feet.",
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
