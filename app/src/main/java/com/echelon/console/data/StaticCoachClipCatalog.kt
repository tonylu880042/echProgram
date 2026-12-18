package com.echelon.console.data

import com.echelon.console.application.usecase.CoachClipCatalog
import com.echelon.console.domain.VoiceCue
import com.echelon.console.domain.VoiceCueKind
import com.echelon.console.domain.WorkoutTimeline
import com.echelon.console.domain.WorkoutTimelineSegment
import com.echelon.console.domain.Zone2HeartRateStatus

/**
 * Maps every coaching cue into the exact deterministic sequence of pre-recorded Fenrir clip IDs
 * defined in `tools/voice_coach/clip_catalog.py`.
 */
class StaticCoachClipCatalog : CoachClipCatalog {
    override fun clips(
        cue: VoiceCue,
        timeline: WorkoutTimeline,
        heartRate: Zone2HeartRateStatus?,
    ): List<String> {
        val index = cue.segmentIndex
        val segment = timeline.segments[index]
        val programSlug = KNOWN_PROGRAMS[timeline.programId.value]
        val segmentClip = segmentClipId(segment.name)

        return when (cue.kind) {
            VoiceCueKind.WORKOUT_START -> buildList {
                add(if (programSlug != null) "prog_start_$programSlug" else "prog_start_default")
                durationClipId(timeline.totalDurationSeconds / 60)?.let(::add)
                add("conn_first_up")
                add(segmentClip)
                add("conn_set_speed")
                add(speedClipId(segment.targetSpeed.value))
                add("conn_and_incline")
                add(inclineClipId(segment.targetIncline.value))
                if (programSlug != null) add("persona_start_$programSlug")
            }

            VoiceCueKind.SEGMENT_PREVIEW -> previewClips(
                current = timeline.segments.getOrNull(index - 1) ?: segment,
                next = segment,
                index = index,
            )

            VoiceCueKind.SEGMENT_START -> buildList {
                add(segmentClip)
                segment.effort?.let { add("effort_${it.level}_full") }
            }

            VoiceCueKind.PEAK_START -> buildList {
                add(segmentClip)
                segment.effort?.let { add("effort_${it.level}_short") }
                add(if (programSlug != null) "persona_peak_$programSlug" else "common_peak_fallback")
            }

            VoiceCueKind.HALFWAY -> listOf(
                heartRate?.let(::heartRateClipId)
                    ?: (HALFWAY_CLIPS + listOfNotNull(programSlug?.let { "persona_halfway_$it" })).rotate(index),
            )

            VoiceCueKind.FINAL_SEGMENT -> listOf(segmentClip, "common_final_suffix")
            VoiceCueKind.WORKOUT_COMPLETE -> listOf(COMPLETE_CLIPS.rotate(index))
            VoiceCueKind.PAUSED -> listOf("common_paused")
            VoiceCueKind.RESUMED -> listOf(
                "conn_back_at_it",
                segmentClip,
                "conn_speed",
                speedClipId(segment.targetSpeed.value),
                "conn_incline",
                inclineClipId(segment.targetIncline.value),
            )

            VoiceCueKind.SKIPPED -> listOf(
                "conn_skipping_ahead",
                segmentClip,
                "conn_set_speed",
                speedClipId(segment.targetSpeed.value),
                "conn_and_incline",
                inclineClipId(segment.targetIncline.value),
            )

            VoiceCueKind.ENDED -> listOf("common_ended")
        }
    }

    private fun previewClips(
        current: WorkoutTimelineSegment,
        next: WorkoutTimelineSegment,
        index: Int,
    ): List<String> = buildList {
        add(if (index % 2 == 0) "conn_ten_seconds_next" else "conn_get_ready_ten")
        add(segmentClipId(next.name))

        val speedDir = direction(current.targetSpeed.value, next.targetSpeed.value)
        val inclineDir = direction(current.targetIncline.value, next.targetIncline.value)

        when {
            speedDir == 0 && inclineDir == 0 -> add("conn_hold_pace")
            speedDir != 0 && inclineDir == speedDir -> {
                add(if (speedDir > 0) "conn_raise_speed" else "conn_lower_speed")
                add(speedClipId(next.targetSpeed.value))
                add("conn_and_incline")
                add(inclineClipId(next.targetIncline.value))
            }

            else -> {
                if (speedDir != 0) {
                    add(if (speedDir > 0) "conn_raise_speed" else "conn_lower_speed")
                    add(speedClipId(next.targetSpeed.value))
                }
                if (inclineDir != 0) {
                    add(if (inclineDir > 0) "conn_raise_incline" else "conn_lower_incline")
                    add(inclineClipId(next.targetIncline.value))
                }
            }
        }
    }

    private fun direction(from: Int, to: Int): Int = when {
        to > from -> 1
        to < from -> -1
        else -> 0
    }

    private fun durationClipId(minutes: Int): String? =
        if (minutes in MIN_DURATION_MINUTES..MAX_DURATION_MINUTES && minutes % DURATION_STEP_MINUTES == 0) {
            "dur_$minutes"
        } else {
            null
        }

    private fun speedClipId(tenths: Int): String {
        val clamped = tenths.coerceIn(MIN_SPEED_TENTHS, MAX_SPEED_TENTHS)
        val snapped = if (clamped <= FINE_SPEED_MAX_TENTHS) clamped else roundToStep(clamped, 5)
        return "spd_${snapped.coerceIn(MIN_SPEED_TENTHS, MAX_SPEED_TENTHS)}"
    }

    private fun inclineClipId(tenths: Int): String {
        val clamped = tenths.coerceIn(MIN_INCLINE_TENTHS, MAX_INCLINE_TENTHS)
        val snapped = roundToStep(clamped, 5).coerceIn(MIN_INCLINE_TENTHS, MAX_INCLINE_TENTHS)
        return "inc_$snapped"
    }

    private fun roundToStep(value: Int, step: Int): Int = ((value + step / 2) / step) * step

    private fun segmentClipId(name: String): String {
        val slug = NON_ALNUM.replace(name.lowercase(), "_").trim('_')
        return "seg_$slug"
    }

    private fun heartRateClipId(status: Zone2HeartRateStatus): String = when (status) {
        Zone2HeartRateStatus.TOO_HIGH -> "zone2_too_high"
        Zone2HeartRateStatus.TOO_LOW -> "zone2_too_low"
        Zone2HeartRateStatus.IN_ZONE -> "zone2_in_zone"
        Zone2HeartRateStatus.HR_SIGNAL_LOST -> "zone2_signal_lost"
    }

    private companion object {
        const val MIN_DURATION_MINUTES = 10
        const val MAX_DURATION_MINUTES = 90
        const val DURATION_STEP_MINUTES = 5
        const val MIN_SPEED_TENTHS = 20
        const val FINE_SPEED_MAX_TENTHS = 60
        const val MAX_SPEED_TENTHS = 120
        const val MIN_INCLINE_TENTHS = 0
        const val MAX_INCLINE_TENTHS = 150

        val NON_ALNUM = Regex("[^a-z0-9]+")
        val HALFWAY_CLIPS = listOf("common_halfway_0", "common_halfway_1")
        val COMPLETE_CLIPS = listOf("common_complete_0", "common_complete_1")

        val KNOWN_PROGRAMS = mapOf(
            "FAT_BURN" to "fat_burn",
            "GLUTE_BLAST" to "glute_blast",
            "VERTICAL" to "vertical",
            "SURPRISE_ME" to "surprise_me",
            "SUMMIT" to "summit",
            "HIIT_20" to "hiit_20",
            "SWEAT_30" to "sweat_30",
            "SPEED_LAB" to "speed_lab",
            "BOOTY_BURN_15" to "booty_burn_15",
            "5K_READY" to "5k_ready",
            "ECHELON_CHALLENGE" to "echelon_challenge",
            "TWELVE_3_30" to "twelve_3_30",
            "POWER_WALK" to "power_walk",
            "ROLLING_HILLS" to "rolling_hills",
            "ZONE_2" to "zone_2",
            "WALK_RUN" to "walk_run",
            "ENDURANCE" to "endurance",
            "PYRAMID" to "pyramid",
            "RECOVERY_WALK" to "recovery_walk",
            "QUICK_10" to "quick_10",
            "CALORIE_TARGET" to "calorie_target",
            "ECHELON_HYBRID_RUN" to "echelon_hybrid_run",
        )
    }
}

private fun List<String>.rotate(index: Int): String = this[index % size]
