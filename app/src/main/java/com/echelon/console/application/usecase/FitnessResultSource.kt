package com.echelon.console.application.usecase

import com.echelon.console.domain.FitnessAssessmentProfile

/**
 * Port for reading the signed-in member's latest fitness assessment from the host.
 * Callers must read fresh before each use and never cache across member sign-ins.
 */
fun interface FitnessResultSource {
    fun currentFitnessProfile(): FitnessAssessmentProfile?
}
