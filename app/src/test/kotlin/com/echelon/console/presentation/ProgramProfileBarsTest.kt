package com.echelon.console.presentation

import com.echelon.console.domain.DurationMinutes
import com.echelon.console.domain.InclineTenths
import com.echelon.console.domain.ProgramSegmentSummary
import com.echelon.console.domain.SpeedTenths
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ProgramProfileBarsTest {
    @Test
    fun `plan shape counts speed and incline against the plan peak`() {
        assertEquals(
            listOf(0.5f, 1f, 0.25f),
            planShape(listOf(segment(30, 100), segment(60, 100), segment(30, 0))),
        )
    }

    @Test
    fun `an easy plan stays low instead of being stretched to full height`() {
        assertTrue(planShape(listOf(segment(28, 0), segment(31, 4))).all { it in 0.4f..0.5f })
    }

    @Test
    fun `an empty plan has no bars`() {
        assertEquals(emptyList<Float>(), planShape(emptyList()))
    }

    private fun segment(speed: Int, incline: Int) =
        ProgramSegmentSummary("BLOCK", DurationMinutes(5), SpeedTenths(speed), InclineTenths(incline))
}
