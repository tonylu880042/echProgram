package com.echelon.console.domain

/** Time-weighted average incline of a profile, rounded to the nearest tenth of a percent. */
fun List<ProgramSegmentSummary>.averageIncline(): InclineTenths? {
    val totalMinutes = sumOf { it.duration.value }
    if (totalMinutes == 0) return null
    val weighted = sumOf { it.duration.value * it.incline.value }
    return InclineTenths((weighted + totalMinutes / 2) / totalMinutes)
}

fun List<ProgramSegmentSummary>.peakEffort(): EffortLevel? = mapNotNull { it.effort }.maxByOrNull { it.level }
