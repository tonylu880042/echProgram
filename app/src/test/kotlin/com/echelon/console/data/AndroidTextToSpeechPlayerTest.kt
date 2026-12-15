package com.echelon.console.data

import android.speech.tts.TextToSpeech
import androidx.test.core.app.ApplicationProvider
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.shadow.api.Shadow
import org.robolectric.shadows.ShadowTextToSpeech
import java.util.Locale

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class AndroidTextToSpeechPlayerTest {
    private val player = AndroidTextToSpeechPlayer(ApplicationProvider.getApplicationContext())
    private val engine: ShadowTextToSpeech = Shadow.extract(ShadowTextToSpeech.getLastTextToSpeechInstance())

    @After
    fun tearDown() = ShadowTextToSpeech.reset()

    @Test
    fun `speaks in US English once the engine is ready`() {
        ShadowTextToSpeech.addLanguageAvailability(Locale.US)
        player.onInit(TextToSpeech.SUCCESS)

        player.speak("Ten seconds.", interrupt = false)

        assertEquals(Locale.US, engine.currentLanguage)
        assertEquals("Ten seconds.", engine.lastSpokenText)
        assertEquals(TextToSpeech.QUEUE_ADD, engine.queueMode)
    }

    @Test
    fun `a required line flushes whatever is queued`() {
        ShadowTextToSpeech.addLanguageAvailability(Locale.US)
        player.onInit(TextToSpeech.SUCCESS)

        player.speak("Paused. Take your time.", interrupt = true)

        assertEquals(TextToSpeech.QUEUE_FLUSH, engine.queueMode)
    }

    @Test
    fun `the latest line sent while the engine starts plays once it is ready`() {
        ShadowTextToSpeech.addLanguageAvailability(Locale.US)
        player.speak("Paused.", interrupt = true)
        player.speak("Let's start Quick ten.", interrupt = true)
        assertNull(engine.lastSpokenText)

        player.onInit(TextToSpeech.SUCCESS)

        assertEquals(listOf("Let's start Quick ten."), engine.spokenTextList)
    }

    @Test
    fun `a stopped line is not replayed when the engine becomes ready`() {
        ShadowTextToSpeech.addLanguageAvailability(Locale.US)
        player.speak("Let's start Quick ten.", interrupt = true)
        player.stop()

        player.onInit(TextToSpeech.SUCCESS)

        assertNull(engine.lastSpokenText)
    }

    @Test
    fun `stays silent when the engine fails`() {
        player.speak("Too early.", interrupt = true)
        player.onInit(TextToSpeech.ERROR)
        player.speak("Broken engine.", interrupt = true)
        player.stop()

        assertNull(engine.lastSpokenText)
        assertFalse(player.isSpeaking())
    }

    @Test
    fun `stays silent when US English is not installed`() {
        player.onInit(TextToSpeech.SUCCESS)

        player.speak("No voice data.", interrupt = true)

        assertNull(engine.lastSpokenText)
    }

    @Test
    fun `shutdown releases the engine`() {
        player.shutdown()

        assertTrue(engine.isShutdown)
    }
}
