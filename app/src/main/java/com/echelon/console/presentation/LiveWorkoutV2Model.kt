package com.echelon.console.presentation

import com.echelon.console.domain.WorkoutTimelineSegment

/** Seconds before a segment change when the screen switches to the GET READY countdown. */
internal const val SEGMENT_CHANGE_WARNING_SECONDS = 10

internal const val LADDER_ROWS = 5

internal fun LiveWorkoutReadModel.isChangeCountdown(): Boolean {
    val secondsLeft = secondsUntilNextSegment ?: return false
    return !isPaused && nextSegment != null && secondsLeft <= SEGMENT_CHANGE_WARNING_SECONDS
}

/** Typed-context programs keep their dedicated panels until they move to the v2 layout. */
internal fun LiveWorkoutReadModel.usesIntensityPlanLayout(): Boolean =
    plan.isNotEmpty() &&
        runWalkSummary == null &&
        verticalContext == null &&
        zone2Context == null &&
        calorieTargetContext == null

internal fun LiveWorkoutReadModel.nextPlanSegment(): WorkoutTimelineSegment? =
    nextSegment?.let { plan.getOrNull(it.index) }

/**
 * Picks up to [LADDER_ROWS] ascending target values that contain [current] and, when they
 * fit together, [next]. If they cannot both fit, the window centres on [current].
 */
internal fun ladderWindow(values: List<Int>, current: Int, next: Int?): List<Int> {
    val sorted = (values + current + listOfNotNull(next)).distinct().sorted()
    if (sorted.size <= LADDER_ROWS) return sorted
    val currentIndex = sorted.indexOf(current)
    val nextIndex = next?.let(sorted::indexOf) ?: currentIndex
    val low = minOf(currentIndex, nextIndex)
    val span = maxOf(currentIndex, nextIndex) - low
    val start = if (span < LADDER_ROWS) {
        low - (LADDER_ROWS - 1 - span) / 2
    } else {
        currentIndex - LADDER_ROWS / 2
    }.coerceIn(0, sorted.size - LADDER_ROWS)
    return sorted.subList(start, start + LADDER_ROWS)
}
