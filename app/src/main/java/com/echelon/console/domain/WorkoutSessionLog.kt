package com.echelon.console.domain

/** Seconds actually spent in one segment, with the displayed targets integrated over that time. */
data class SegmentEffort(
    val activeSeconds: Int = 0,
    val speedTenthSeconds: Long = 0,
    val inclineTenthSeconds: Long = 0,
    /** Speed tenths x incline tenths x seconds: the vertical component of the target travel. */
    val climbSeconds: Long = 0,
)

/** What the runner actually did, per segment index. Skipped and paused time never enter it. */
data class WorkoutSessionLog(
    val efforts: Map<Int, SegmentEffort> = emptyMap(),
) {
    fun effortAt(segmentIndex: Int): SegmentEffort = efforts[segmentIndex] ?: SegmentEffort()

    fun record(segmentIndex: Int, seconds: Int, target: WorkoutSessionTarget): WorkoutSessionLog {
        val current = effortAt(segmentIndex)
        val speed = target.speed.value.toLong()
        val incline = target.incline.value.toLong()
        return copy(
            efforts = efforts + (
                segmentIndex to SegmentEffort(
                    activeSeconds = current.activeSeconds + seconds,
                    speedTenthSeconds = current.speedTenthSeconds + speed * seconds,
                    inclineTenthSeconds = current.inclineTenthSeconds + incline * seconds,
                    climbSeconds = current.climbSeconds + speed * incline * seconds,
                )
                ),
        )
    }
}
