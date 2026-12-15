package com.echelon.console.application.usecase

import com.echelon.console.domain.VoiceCue
import com.echelon.console.domain.WorkoutTimeline

/** Turns a planned voice cue into the sentence the coach speaks. */
fun interface CoachScriptCatalog {
    fun line(cue: VoiceCue, timeline: WorkoutTimeline): String
}
