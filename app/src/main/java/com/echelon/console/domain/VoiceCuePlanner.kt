package com.echelon.console.domain

private const val HALFWAY_MIN_SEGMENT_SECONDS = 180

/**
 * Decides which voice cues a session transition produces. The caller passes the [WorkoutSessionAction]
 * that caused the transition, so a skip is never mistaken for a natural segment change.
 */
object VoiceCuePlanner {
    fun plan(
        previous: WorkoutSessionState,
        current: WorkoutSessionState,
        action: WorkoutSessionAction,
    ): List<VoiceCue> {
        if (previous == current) return emptyList()
        return when (action) {
            WorkoutSessionAction.START -> listOfNotNull(current.cueAtCurrentSegment(VoiceCueKind.WORKOUT_START))
            WorkoutSessionAction.ADVANCE -> advanceCues(previous, current)
            WorkoutSessionAction.PAUSE -> listOfNotNull(current.cueAtCurrentSegment(VoiceCueKind.PAUSED))
            WorkoutSessionAction.RESUME -> listOfNotNull(current.cueAtCurrentSegment(VoiceCueKind.RESUMED))
            WorkoutSessionAction.SKIP_SEGMENT -> listOfNotNull(current.cueAtCurrentSegment(VoiceCueKind.SKIPPED))
            WorkoutSessionAction.STOP ->
                if (current is WorkoutSessionState.Stopped) listOfNotNull(previous.cueAtCurrentSegment(VoiceCueKind.ENDED)) else emptyList()
            WorkoutSessionAction.MANUAL_OVERRIDE -> emptyList()
        }
    }

    private fun advanceCues(previous: WorkoutSessionState, current: WorkoutSessionState): List<VoiceCue> {
        val before = (previous as? WorkoutSessionState.Running)?.progress ?: return emptyList()
        return when (current) {
            is WorkoutSessionState.Completed ->
                listOf(VoiceCue(VoiceCueKind.WORKOUT_COMPLETE, current.timeline.segments.lastIndex))
            is WorkoutSessionState.Running -> {
                val after = current.progress
                if (after.currentSegmentIndex != before.currentSegmentIndex) {
                    listOf(VoiceCue(segmentStartKind(current.timeline, after.currentSegmentIndex), after.currentSegmentIndex))
                } else {
                    listOfNotNull(halfwayCue(before, after), previewCue(before, after))
                }
            }
            else -> emptyList()
        }
    }

    private fun halfwayCue(before: WorkoutSessionProgress, after: WorkoutSessionProgress): VoiceCue? {
        val segment = after.currentSegment
        if (segment.durationSeconds < HALFWAY_MIN_SEGMENT_SECONDS) return null
        val halfway = segment.startSecond + segment.durationSeconds / 2
        return if (before.elapsedSeconds < halfway && after.elapsedSeconds >= halfway) {
            VoiceCue(VoiceCueKind.HALFWAY, after.currentSegmentIndex)
        } else {
            null
        }
    }

    private fun previewCue(before: WorkoutSessionProgress, after: WorkoutSessionProgress): VoiceCue? {
        val left = after.secondsUntilNextSegment ?: return null
        val leftBefore = before.secondsUntilNextSegment ?: return null
        return if (leftBefore > SEGMENT_CHANGE_WARNING_SECONDS && left <= SEGMENT_CHANGE_WARNING_SECONDS) {
            VoiceCue(VoiceCueKind.SEGMENT_PREVIEW, after.currentSegmentIndex + 1)
        } else {
            null
        }
    }

    private fun segmentStartKind(timeline: WorkoutTimeline, index: Int): VoiceCueKind = when (index) {
        timeline.segments.lastIndex -> VoiceCueKind.FINAL_SEGMENT
        peakIndex(timeline) -> VoiceCueKind.PEAK_START
        else -> VoiceCueKind.SEGMENT_START
    }

    /** First segment with the highest effort level, or null when the timeline has no effort levels. */
    private fun peakIndex(timeline: WorkoutTimeline): Int? {
        val highest = timeline.segments.mapNotNull { it.effort?.level }.maxOrNull() ?: return null
        return timeline.segments.indexOfFirst { it.effort?.level == highest }
    }

    private fun WorkoutSessionState.cueAtCurrentSegment(kind: VoiceCueKind): VoiceCue? {
        val index = when (this) {
            is WorkoutSessionState.Running -> progress.currentSegmentIndex
            is WorkoutSessionState.Paused -> progress.currentSegmentIndex
            else -> return null
        }
        return VoiceCue(kind, index)
    }
}
