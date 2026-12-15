package com.echelon.console.application.usecase

import com.echelon.console.domain.VoiceCue
import com.echelon.console.domain.WorkoutTimeline
import com.echelon.console.domain.Zone2HeartRateStatus

/**
 * Turns a planned voice cue into the sentence the coach speaks. [heartRate] is the ZONE 2 reading at
 * the moment of the cue, or null when the workout gives no heart-rate advice.
 */
fun interface CoachScriptCatalog {
    fun line(cue: VoiceCue, timeline: WorkoutTimeline, heartRate: Zone2HeartRateStatus?): String
}

fun CoachScriptCatalog.line(cue: VoiceCue, timeline: WorkoutTimeline): String = line(cue, timeline, null)
