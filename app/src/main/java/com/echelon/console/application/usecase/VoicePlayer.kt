package com.echelon.console.application.usecase

/** Speaks coaching lines; follows the device media volume. */
interface VoicePlayer {
    /** [interrupt] cuts off anything playing; otherwise the line plays after it. */
    fun speak(text: String, interrupt: Boolean)

    fun isSpeaking(): Boolean

    fun stop()

    fun shutdown()
}
