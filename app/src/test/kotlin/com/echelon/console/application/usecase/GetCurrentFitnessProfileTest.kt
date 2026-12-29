package com.echelon.console.application.usecase

import com.echelon.console.domain.FitnessAssessmentProfile
import com.echelon.console.domain.FitnessAssessmentProtocol
import com.echelon.console.domain.InclineTenths
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class GetCurrentFitnessProfileTest {
    @Test
    fun `returns fresh fitness profile from source on each invocation`() {
        val first = FitnessAssessmentProfile(
            protocol = FitnessAssessmentProtocol.GERKIN,
            assessedAtMillis = 1_750_000_000_000L,
            fitLevel = 5,
            vo2Max = 39.0f,
            hrMaxBpm = 185,
            thresholdPaceSecPerKm = 360,
            maxSafeInclineTenths = InclineTenths(95),
        )
        var current: FitnessAssessmentProfile? = first
        val useCase = GetCurrentFitnessProfile { current }

        assertEquals(first, useCase())

        current = null
        assertNull(useCase())
    }
}
