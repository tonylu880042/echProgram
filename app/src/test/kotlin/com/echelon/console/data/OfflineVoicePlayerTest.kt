package com.echelon.console.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.concurrent.Executor

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class OfflineVoicePlayerTest {
    private val jobs = ArrayDeque<Runnable>()
    private val synthesized = mutableListOf<String>()
    private val played = mutableListOf<Int>()
    private var onPlay: (cancelled: () -> Boolean) -> Unit = {}
    private var released = false

    private val player = OfflineVoicePlayer(
        synthesize = { text ->
            synthesized += text
            if (text == "broken") error("synthesis failed")
            FloatArray(text.length)
        },
        play = { pcm, cancelled ->
            played += pcm.size
            onPlay(cancelled)
        },
        release = { released = true },
        worker = Executor { jobs.addLast(it) },
    )

    private fun runJobs() {
        while (jobs.isNotEmpty()) jobs.removeFirst().run()
    }

    @Test
    fun `optional lines play in order after what is already queued`() {
        player.speak("Ten seconds.", interrupt = false)
        player.speak("Halfway.", interrupt = false)
        runJobs()

        assertEquals(listOf("Ten seconds.", "Halfway."), synthesized)
        assertEquals(listOf(12, 8), played)
    }

    @Test
    fun `a required line drops lines still waiting to play`() {
        player.speak("Ten seconds.", interrupt = false)
        player.speak("Paused.", interrupt = true)
        runJobs()

        assertEquals(listOf("Paused."), synthesized)
    }

    @Test
    fun `a required line cuts off the line that is playing`() {
        var cutOff = false
        onPlay = { cancelled ->
            onPlay = {}
            player.speak("Paused.", interrupt = true)
            cutOff = cancelled()
        }
        player.speak("Ten seconds.", interrupt = false)
        runJobs()

        assertTrue(cutOff)
        assertEquals(listOf("Ten seconds.", "Paused."), synthesized)
    }

    @Test
    fun `speaking lasts until queued lines finish and stop silences them`() {
        player.speak("Ten seconds.", interrupt = false)
        assertTrue(player.isSpeaking())

        player.stop()
        runJobs()

        assertTrue(synthesized.isEmpty())
        assertFalse(player.isSpeaking())
    }

    @Test
    fun `a line that fails to synthesize is skipped and the next one plays`() {
        player.speak("broken", interrupt = false)
        player.speak("Halfway.", interrupt = false)
        runJobs()

        assertEquals(listOf(8), played)
        assertFalse(player.isSpeaking())
    }

    @Test
    fun `shutdown releases the voice after work in flight`() {
        player.speak("Ten seconds.", interrupt = false)
        player.shutdown()
        assertFalse(released)

        runJobs()

        assertTrue(released)
        assertTrue(synthesized.isEmpty())
    }
}
