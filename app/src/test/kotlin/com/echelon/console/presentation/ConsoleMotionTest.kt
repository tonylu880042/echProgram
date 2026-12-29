package com.echelon.console.presentation

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ConsoleMotionTest {
    @Test
    fun `chart bars grow one after another and all finish at full height`() {
        assertEquals(0f, barGrowth(elapsedMillis = 0f, index = 0), 0f)
        assertTrue(barGrowth(250f, index = 0) > barGrowth(250f, index = 3))
        assertEquals("bar 9 waits 270 ms", 0f, barGrowth(260f, index = 9), 0f)
        assertEquals(1f, barGrowth(500f, index = 0), 0.001f)
        listOf(0, 20, 200).forEach { index ->
            assertEquals(1f, barGrowth(BAR_CHART_MILLIS.toFloat(), index), 0.001f)
        }
    }
}
