package com.echelon.console.presentation

import org.junit.Assert.assertEquals
import org.junit.Test

class ConsoleDisplayScaleTest {
    @Test
    fun `1920x1200 mdpi console scales to fill viewport with larger typography`() {
        val scaled = consoleDisplayDensity(
            widthPx = 1920,
            heightPx = 1200,
            rawDensity = 1.0f,
            rawFontScale = 1.0f,
        )

        assertEquals(1.5f, scaled.density, 0.001f)
        assertEquals(1.12f, scaled.fontScale, 0.001f)
    }

    @Test
    fun `standard 1280x800 mdpi viewport keeps unity density`() {
        val scaled = consoleDisplayDensity(
            widthPx = 1280,
            heightPx = 800,
            rawDensity = 1.0f,
            rawFontScale = 1.0f,
        )

        assertEquals(1.0f, scaled.density, 0.001f)
        assertEquals(1.0f, scaled.fontScale, 0.001f)
    }

    @Test
    fun `already scaled high density 1920x1200 display does not double scale`() {
        val scaled = consoleDisplayDensity(
            widthPx = 1920,
            heightPx = 1200,
            rawDensity = 1.5f,
            rawFontScale = 1.0f,
        )

        assertEquals(1.5f, scaled.density, 0.001f)
        assertEquals(1.0f, scaled.fontScale, 0.001f)
    }
}
