package com.echelon.console.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ProgramProfileSummaryTest {
    private val profile = listOf(
        segment(minutes = 5, inclineTenths = 10, effort = EffortLevel.EASY),
        segment(minutes = 3, inclineTenths = 50, effort = EffortLevel.HARD),
        segment(minutes = 2, inclineTenths = 120, effort = EffortLevel.MAX),
    )

    @Test
    fun `average incline is weighted by segment duration`() {
        assertEquals(InclineTenths(44), profile.averageIncline())
    }

    @Test
    fun `peak effort is the highest segment effort`() {
        assertEquals(EffortLevel.MAX, profile.peakEffort())
    }

    @Test
    fun `an empty profile has no summary`() {
        assertNull(emptyList<ProgramSegmentSummary>().averageIncline())
        assertNull(emptyList<ProgramSegmentSummary>().peakEffort())
    }

    private fun segment(minutes: Int, inclineTenths: Int, effort: EffortLevel) = ProgramSegmentSummary(
        name = "Block",
        duration = DurationMinutes(minutes),
        speed = SpeedTenths(30),
        incline = InclineTenths(inclineTenths),
        effort = effort,
    )
}
