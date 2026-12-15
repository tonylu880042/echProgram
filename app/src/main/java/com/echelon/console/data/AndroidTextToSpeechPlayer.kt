package com.echelon.console.data

import android.content.Context
import android.speech.tts.TextToSpeech
import android.util.Log
import com.echelon.console.application.usecase.VoicePlayer
import java.util.Locale

/**
 * Speaks with the platform text-to-speech engine in US English. The engine starts asynchronously, so
 * the latest line sent before it is ready plays once it is. When the engine or its English voice is
 * missing, every call is silently ignored and the workout carries on (docs/VOICE_COACH.md section 5).
 */
class AndroidTextToSpeechPlayer(context: Context) : VoicePlayer, TextToSpeech.OnInitListener {
    private val engine = TextToSpeech(context.applicationContext, this)
    private var ready = false
    private var pendingLine: String? = null

    override fun onInit(status: Int) {
        val language = if (status == TextToSpeech.SUCCESS) engine.setLanguage(Locale.US) else TextToSpeech.LANG_NOT_SUPPORTED
        ready = language >= TextToSpeech.LANG_AVAILABLE
        if (!ready) Log.w(TAG, "Voice coaching unavailable: engine status $status, language result $language")
        pendingLine?.let { if (ready) speak(it, interrupt = true) }
        pendingLine = null
    }

    override fun speak(text: String, interrupt: Boolean) {
        if (!ready) {
            pendingLine = text
            return
        }
        engine.speak(text, if (interrupt) TextToSpeech.QUEUE_FLUSH else TextToSpeech.QUEUE_ADD, null, UTTERANCE_ID)
    }

    override fun isSpeaking(): Boolean = ready && engine.isSpeaking

    override fun stop() {
        pendingLine = null
        if (ready) engine.stop()
    }

    override fun shutdown() = engine.shutdown()

    private companion object {
        const val TAG = "VoiceCoach"
        const val UTTERANCE_ID = "voice-coach"
    }
}
