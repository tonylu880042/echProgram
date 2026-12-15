package com.echelon.console.domain

/** Moments the voice coach may speak; see docs/VOICE_COACH.md section 2. */
enum class VoiceCueKind(
    /** A required cue interrupts optional speech; an optional cue is dropped while anything is speaking. */
    val required: Boolean = true,
) {
    WORKOUT_START,
    SEGMENT_PREVIEW,
    SEGMENT_START,
    PEAK_START,
    HALFWAY(required = false),
    FINAL_SEGMENT,
    WORKOUT_COMPLETE,
    PAUSED,
    RESUMED,
    SKIPPED,
    ENDED,
}

/** One cue about the timeline segment at [segmentIndex]; SEGMENT_PREVIEW names the upcoming segment. */
data class VoiceCue(
    val kind: VoiceCueKind,
    val segmentIndex: Int,
)
