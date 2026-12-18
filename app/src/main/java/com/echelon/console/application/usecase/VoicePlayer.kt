package com.echelon.console.application.usecase

/** Speaks coaching lines; follows the device media volume. */
interface VoicePlayer {
    /** [interrupt] cuts off anything playing; otherwise the line plays after it. */
    fun speak(text: String, interrupt: Boolean)

    /** Plays an ordered sequence of pre-recorded clip IDs; falls back to [speak] by default. */
    fun speakClips(clipIds: List<String>, fallbackText: String, interrupt: Boolean) {
        speak(fallbackText, interrupt)
    }

    fun isSpeaking(): Boolean

    fun stop()

    fun shutdown()
}
