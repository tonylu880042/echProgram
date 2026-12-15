package com.echelon.console.domain

data class HeroProgram(
    val id: ProgramId,
    val title: String,
    val promise: String,
    val durationLabel: String = "30 MIN",
    val intensity: PlanIntensity? = null,
    val profile: List<ProgramSegmentSummary> = emptyList(),
)
