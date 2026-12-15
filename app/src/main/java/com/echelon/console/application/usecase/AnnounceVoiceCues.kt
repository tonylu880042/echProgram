package com.echelon.console.application.usecase

import com.echelon.console.domain.VoiceCuePlanner
import com.echelon.console.domain.WorkoutSessionAction
import com.echelon.console.domain.WorkoutSessionState

/**
 * Speaks the cues a session transition produces (docs/VOICE_COACH.md section 3): required cues
 * interrupt, optional cues are dropped while anything is speaking, and nothing is said while muted.
 */
class AnnounceVoiceCues(
    private val scripts: CoachScriptCatalog,
    private val player: VoicePlayer,
) {
    var isMuted: Boolean = false
        private set

    // ponytail: no 20-second gap between optional cues. HALFWAY is the only optional cue and only
    // fires in blocks of 3+ minutes, so two are always 180+ seconds apart. Add the gap with a second optional cue.
    operator fun invoke(previous: WorkoutSessionState, current: WorkoutSessionState, action: WorkoutSessionAction) {
        if (isMuted) return
        VoiceCuePlanner.plan(previous, current, action).forEach { cue ->
            if (!cue.kind.required && player.isSpeaking()) return@forEach
            player.speak(scripts.line(cue, current.timeline), interrupt = cue.kind.required)
        }
    }

    fun setMuted(muted: Boolean) {
        isMuted = muted
        if (muted) player.stop()
    }

    fun release() = player.shutdown()
}
