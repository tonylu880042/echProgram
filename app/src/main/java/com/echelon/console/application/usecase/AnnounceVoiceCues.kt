package com.echelon.console.application.usecase

import com.echelon.console.domain.VoiceCueKind
import com.echelon.console.domain.VoiceCuePlanner
import com.echelon.console.domain.WorkoutSessionAction
import com.echelon.console.domain.WorkoutSessionState
import com.echelon.console.domain.Zone2HeartRateStatus

/**
 * Speaks the cues a session transition produces (docs/VOICE_COACH.md section 3): required cues
 * interrupt, optional cues are dropped while anything is speaking, and nothing is said while muted.
 */
class AnnounceVoiceCues(
    private val scripts: CoachScriptCatalog,
    private val player: VoicePlayer,
    private val clips: CoachClipCatalog? = null,
) {
    var isMuted: Boolean = false
        private set

    private var missingHeartRateMentioned = false

    // ponytail: no 20-second gap between optional cues. HALFWAY is the only optional cue and only
    // fires in blocks of 3+ minutes, so two are always 180+ seconds apart. Add the gap with a second optional cue.
    /** [heartRate] is the ZONE 2 reading now, or null when the workout gives no heart-rate advice. */
    operator fun invoke(
        previous: WorkoutSessionState,
        current: WorkoutSessionState,
        action: WorkoutSessionAction,
        heartRate: Zone2HeartRateStatus? = null,
    ) {
        if (action == WorkoutSessionAction.START) missingHeartRateMentioned = false
        if (isMuted) return
        // A missing signal is mentioned once per workout; later cues fall back to the normal lines.
        val reading = heartRate.takeUnless { it == Zone2HeartRateStatus.HR_SIGNAL_LOST && missingHeartRateMentioned }
        VoiceCuePlanner.plan(previous, current, action).forEach { cue ->
            if (!cue.kind.required && player.isSpeaking()) return@forEach
            val fallbackText = scripts.line(cue, current.timeline, reading)
            if (clips != null) {
                player.speakClips(
                    clipIds = clips.clips(cue, current.timeline, reading),
                    fallbackText = fallbackText,
                    interrupt = cue.kind.required,
                )
            } else {
                player.speak(fallbackText, interrupt = cue.kind.required)
            }
            if (cue.kind == VoiceCueKind.HALFWAY && reading == Zone2HeartRateStatus.HR_SIGNAL_LOST) {
                missingHeartRateMentioned = true
            }
        }
    }

    fun speakFeedback(
        clipId: String,
        fallbackText: String,
        interrupt: Boolean = true,
    ) {
        if (isMuted) return
        if (clips != null) {
            player.speakClips(
                clipIds = listOf(clipId),
                fallbackText = fallbackText,
                interrupt = interrupt,
            )
        } else {
            player.speak(fallbackText, interrupt = interrupt)
        }
    }

    fun setMuted(muted: Boolean) {
        isMuted = muted
        if (muted) player.stop()
    }

    fun stop() = player.stop()

    fun release() = player.shutdown()
}
