package com.echelon.console.domain

enum class WorkoutOutcome { COMPLETED, ENDED_EARLY }

enum class SegmentOutcome { COMPLETED, SKIPPED, ENDED_HERE, NOT_REACHED }

data class SegmentReport(
    val segment: WorkoutTimelineSegment,
    val activeSeconds: Int,
    val outcome: SegmentOutcome,
)

/**
 * The result of one session. Times are measured; distance, elevation and averages are
 * integrated from the displayed targets, so they are estimates until equipment data is wired.
 */
data class WorkoutReport(
    val programId: ProgramId,
    val outcome: WorkoutOutcome,
    val activeSeconds: Int,
    val plannedSeconds: Int,
    val targetDistanceMiles: Double,
    val targetElevationFeet: Double,
    val averageSpeed: SpeedTenths?,
    val averageIncline: InclineTenths?,
    val segments: List<SegmentReport>,
) {
    fun count(outcome: SegmentOutcome): Int = segments.count { it.outcome == outcome }
}

fun WorkoutSessionState.Completed.toReport(): WorkoutReport =
    reportOf(timeline, log, timeline.totalDurationSeconds, WorkoutOutcome.COMPLETED)

fun WorkoutSessionState.Stopped.toReport(): WorkoutReport =
    reportOf(timeline, log, elapsedSeconds, WorkoutOutcome.ENDED_EARLY)

private const val SECONDS_PER_HOUR = 3_600.0
private const val FEET_PER_MILE = 5_280.0
private const val TENTHS = 10.0
private const val PERCENT = 100.0

private fun reportOf(
    timeline: WorkoutTimeline,
    log: WorkoutSessionLog,
    endPositionSeconds: Int,
    outcome: WorkoutOutcome,
): WorkoutReport {
    val efforts = timeline.segments.indices.map(log::effortAt)
    val activeSeconds = efforts.sumOf { it.activeSeconds }
    val speedTenthSeconds = efforts.sumOf { it.speedTenthSeconds }
    val inclineTenthSeconds = efforts.sumOf { it.inclineTenthSeconds }
    val climbSeconds = efforts.sumOf { it.climbSeconds }
    return WorkoutReport(
        programId = timeline.programId,
        outcome = outcome,
        activeSeconds = activeSeconds,
        plannedSeconds = timeline.totalDurationSeconds,
        targetDistanceMiles = speedTenthSeconds / TENTHS / SECONDS_PER_HOUR,
        targetElevationFeet = climbSeconds / (TENTHS * TENTHS * PERCENT) / SECONDS_PER_HOUR * FEET_PER_MILE,
        averageSpeed = roundedAverage(speedTenthSeconds, activeSeconds)?.let(::SpeedTenths),
        averageIncline = roundedAverage(inclineTenthSeconds, activeSeconds)?.let(::InclineTenths),
        segments = timeline.segments.mapIndexed { index, segment ->
            SegmentReport(
                segment = segment,
                activeSeconds = efforts[index].activeSeconds,
                outcome = segmentOutcome(segment, efforts[index].activeSeconds, endPositionSeconds, outcome),
            )
        },
    )
}

private fun roundedAverage(total: Long, seconds: Int): Int? =
    if (seconds == 0) null else ((total + seconds / 2) / seconds).toInt()

private fun segmentOutcome(
    segment: WorkoutTimelineSegment,
    activeSeconds: Int,
    endPositionSeconds: Int,
    outcome: WorkoutOutcome,
): SegmentOutcome = when {
    segment.endSecond <= endPositionSeconds ->
        if (activeSeconds >= segment.durationSeconds) SegmentOutcome.COMPLETED else SegmentOutcome.SKIPPED
    outcome == WorkoutOutcome.ENDED_EARLY && segment.startSecond <= endPositionSeconds -> SegmentOutcome.ENDED_HERE
    else -> SegmentOutcome.NOT_REACHED
}
