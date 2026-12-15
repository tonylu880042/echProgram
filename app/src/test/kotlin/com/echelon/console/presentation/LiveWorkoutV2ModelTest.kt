package com.echelon.console.presentation

import com.echelon.console.domain.InclineTenths
import com.echelon.console.domain.ProgramId
import com.echelon.console.domain.ProgramPreviewMode
import com.echelon.console.domain.SEGMENT_CHANGE_WARNING_SECONDS
import com.echelon.console.domain.SpeedTenths
import com.echelon.console.domain.WorkoutTimelineSegment
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LiveWorkoutV2ModelTest {
    private val fatBurnInclines = listOf(10, 50, 80, 30, 100, 20, 120, 20, 10)

    @Test
    fun `ladder window keeps current and next inside five ascending rows`() {
        assertEquals(listOf(30, 50, 80, 100, 120), ladderWindow(fatBurnInclines, current = 30, next = 100))
    }

    @Test
    fun `ladder window centres on current when there is no next value`() {
        assertEquals(listOf(10, 20, 30, 50, 80), ladderWindow(fatBurnInclines, current = 30, next = null))
        assertEquals(listOf(30, 50, 80, 100, 120), ladderWindow(fatBurnInclines, current = 120, next = null))
    }

    @Test
    fun `ladder window keeps current when current and next cannot both fit`() {
        val window = ladderWindow(fatBurnInclines, current = 10, next = 120)

        assertEquals(listOf(10, 20, 30, 50, 80), window)
    }

    @Test
    fun `ladder window shows every value when the program has five or fewer`() {
        assertEquals(listOf(25, 30), ladderWindow(listOf(30, 25, 30), current = 25, next = 30))
    }

    @Test
    fun `change countdown starts at ten seconds before a next segment`() {
        assertTrue(workout(secondsUntilNext = SEGMENT_CHANGE_WARNING_SECONDS).isChangeCountdown())
        assertFalse(workout(secondsUntilNext = SEGMENT_CHANGE_WARNING_SECONDS + 1).isChangeCountdown())
    }

    @Test
    fun `change countdown is off while paused or on the final segment`() {
        assertFalse(workout(secondsUntilNext = 5).copy(isPaused = true).isChangeCountdown())
        assertFalse(workout(secondsUntilNext = 5).copy(nextSegment = null).isChangeCountdown())
    }

    @Test
    fun `intensity plan layout is used only for plain profile sessions`() {
        assertTrue(workout(secondsUntilNext = 60).usesIntensityPlanLayout())
        assertFalse(workout(secondsUntilNext = 60).copy(plan = emptyList()).usesIntensityPlanLayout())
        assertFalse(
            workout(secondsUntilNext = 60)
                .copy(runWalkSummary = LiveWorkoutRunWalkSummary(runMinutes = 1, walkMinutes = 1))
                .usesIntensityPlanLayout(),
        )
    }

    @Test
    fun `next plan segment is the timeline segment after the current one`() {
        assertEquals("Push", workout(secondsUntilNext = 60).nextPlanSegment()?.name)
        assertEquals(null, workout(secondsUntilNext = 60).copy(nextSegment = null).nextPlanSegment())
    }

    private fun workout(secondsUntilNext: Int) = LiveWorkoutReadModel(
        programId = ProgramId("FAT_BURN"),
        elapsedSeconds = 60,
        remainingSeconds = 60,
        currentSegment = LiveWorkoutSegment(index = 0, name = "Warm Up"),
        nextSegment = LiveWorkoutSegment(index = 1, name = "Push"),
        secondsUntilNextSegment = secondsUntilNext,
        targetSpeed = SpeedTenths(30),
        targetIncline = InclineTenths(10),
        isPaused = false,
        programTitle = "FAT BURN",
        previewMode = ProgramPreviewMode.FIXED_PROFILE_PREVIEW,
        plan = listOf(
            WorkoutTimelineSegment("Warm Up", 0, 60, SpeedTenths(30), InclineTenths(10)),
            WorkoutTimelineSegment("Push", 60, 120, SpeedTenths(45), InclineTenths(30)),
        ),
    )
}
