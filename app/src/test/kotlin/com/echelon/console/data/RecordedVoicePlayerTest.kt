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
class RecordedVoicePlayerTest {
    private val jobs = ArrayDeque<Runnable>()
    private val loaded = mutableListOf<String>()
    private val played = mutableListOf<ShortArray>()
    private var onPlay: (cancelled: () -> Boolean) -> Unit = {}
    private var released = false

    private val player = RecordedVoicePlayer(
        loadClip = { id ->
            loaded += id
            when (id) {
                "missing" -> null
                "broken" -> error("decode failure")
                else -> ShortArray(id.length) { 1000 }
            }
        },
        play = { pcm, cancelled ->
            played += pcm
            onPlay(cancelled)
        },
        release = { released = true },
        pauseSamples = 4,
        worker = Executor { jobs.addLast(it) },
    )

    private fun runJobs() {
        while (jobs.isNotEmpty()) jobs.removeFirst().run()
    }

    @Test
    fun `speakClips concatenates multiple clips with exact pause samples`() {
        player.speakClips(listOf("abc", "defg"), fallbackText = "ignored", interrupt = false)
        runJobs()

        assertEquals(listOf("abc", "defg"), loaded)
        assertEquals(1, played.size)
        // 3 samples + 4 pause samples + 4 samples = 11 samples
        assertEquals(11, played.single().size)
        assertEquals(listOf<Short>(1000, 1000, 1000, 0, 0, 0, 0, 1000, 1000, 1000, 1000), played.single().toList())
    }

    @Test
    fun `required cue drops queued optional clips and interrupts active playback`() {
        var cutOff = false
        onPlay = { cancelled ->
            onPlay = {}
            player.speakClips(listOf("common_paused"), fallbackText = "Paused.", interrupt = true)
            cutOff = cancelled()
        }
        player.speakClips(listOf("first"), fallbackText = "first", interrupt = false)
        player.speakClips(listOf("queued_optional"), fallbackText = "queued", interrupt = false)
        runJobs()

        assertTrue(cutOff)
        assertEquals(listOf("first", "common_paused"), loaded)
    }

    @Test
    fun `missing or broken clips are skipped gracefully without crashing`() {
        player.speakClips(listOf("missing", "ok"), fallbackText = "ok", interrupt = false)
        player.speakClips(listOf("broken"), fallbackText = "broken", interrupt = false)
        runJobs()

        assertEquals(1, played.size)
        assertEquals(2, played.single().size)
        assertFalse(player.isSpeaking())
    }

    @Test
    fun `stop cancels pending clips and shutdown releases resources`() {
        player.speakClips(listOf("common_paused"), fallbackText = "Paused.", interrupt = false)
        assertTrue(player.isSpeaking())

        player.stop()
        player.shutdown()
        runJobs()

        assertTrue(loaded.isEmpty())
        assertTrue(released)
        assertFalse(player.isSpeaking())
    }

    @Test
    fun `trimSilence removes AAC priming padding while keeping breath margins`() {
        val pcm = ShortArray(200) { idx -> if (idx in 80..120) 5000 else 0 }
        val trimmed = RecordedVoicePlayer.trimSilence(pcm, leadSamples = 10, tailSamples = 15)

        assertEquals(120 - 80 + 1 + 10 + 15, trimmed.size)
    }
}
