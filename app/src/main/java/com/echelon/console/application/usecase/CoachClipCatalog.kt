package com.echelon.console.application.usecase

import com.echelon.console.domain.VoiceCue
import com.echelon.console.domain.WorkoutTimeline
import com.echelon.console.domain.Zone2HeartRateStatus

/**
 * Turns a planned voice cue into the ordered pre-recorded clip IDs the coach plays.
 * [heartRate] is the ZONE 2 reading at the moment of the cue, or null when no HR advice applies.
 */
fun interface CoachClipCatalog {
    fun clips(cue: VoiceCue, timeline: WorkoutTimeline, heartRate: Zone2HeartRateStatus?): List<String>
}
