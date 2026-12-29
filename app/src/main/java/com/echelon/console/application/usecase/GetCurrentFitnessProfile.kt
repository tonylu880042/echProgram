package com.echelon.console.application.usecase

import com.echelon.console.domain.FitnessAssessmentProfile

class GetCurrentFitnessProfile(
    private val source: FitnessResultSource,
) {
    operator fun invoke(): FitnessAssessmentProfile? = source.currentFitnessProfile()
}
