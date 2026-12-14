package com.echelon.console.domain

import org.junit.Assert.assertEquals
import org.junit.Test

class EffortLevelTest {
    @Test
    fun `effort levels run from easy to max with talk test copy`() {
        assertEquals(listOf(1, 2, 3, 4, 5), EffortLevel.entries.map { it.level })
        assertEquals(
            listOf("EASY", "MODERATE", "HARD", "VERY HARD", "MAX"),
            EffortLevel.entries.map { it.label },
        )
        assertEquals("Only a few words at a time.", EffortLevel.VERY_HARD.talkTest)
    }
}
