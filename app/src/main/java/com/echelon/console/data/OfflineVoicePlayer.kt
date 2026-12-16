package com.echelon.console.data

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.util.Log
import com.echelon.console.application.usecase.VoicePlayer
import com.k2fsa.sherpa.onnx.OfflineTts
import com.k2fsa.sherpa.onnx.OfflineTtsConfig
import com.k2fsa.sherpa.onnx.OfflineTtsModelConfig
import com.k2fsa.sherpa.onnx.OfflineTtsVitsModelConfig
import java.util.concurrent.Executor
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicInteger

/**
 * Speaks with the voice bundled in the app (sherpa-onnx, Piper "kristin", docs/VOICE_COACH.md section 5), so the
 * console needs no system text-to-speech engine. Lines are synthesized and played one at a time on [worker]; a
 * required line drops everything queued and cuts off the line playing. A line that fails is skipped silently.
 */
class OfflineVoicePlayer(
    private val synthesize: (String) -> FloatArray,
    private val play: (pcm: FloatArray, cancelled: () -> Boolean) -> Unit,
    private val release: () -> Unit,
    private val worker: Executor = Executors.newSingleThreadExecutor(),
) : VoicePlayer {
    /** Bumped by every interrupt, stop, and shutdown; a job from an older generation does nothing. */
    private val generation = AtomicInteger()
    private val pending = AtomicInteger()

    override fun speak(text: String, interrupt: Boolean) {
        val mine = if (interrupt) generation.incrementAndGet() else generation.get()
        val cancelled = { generation.get() != mine }
        pending.incrementAndGet()
        worker.execute {
            try {
                if (!cancelled()) synthesize(text).let { pcm -> if (!cancelled()) play(pcm, cancelled) }
            } catch (e: Exception) {
                Log.w(TAG, "Voice line skipped: ${e.message}")
            } finally {
                pending.decrementAndGet()
            }
        }
    }

    override fun isSpeaking(): Boolean = pending.get() > 0

    override fun stop() {
        generation.incrementAndGet()
    }

    override fun shutdown() {
        generation.incrementAndGet()
        worker.execute(release)
        (worker as? ExecutorService)?.shutdown()
    }

    companion object {
        private const val TAG = "VoiceCoach"
        private const val VOICE_DIR = "voice"

        // ponytail: 2 threads is a guess for the console CPU; measure on the device and tune.
        private const val SYNTHESIS_THREADS = 2

        /** Loads the voice on first use, off the main thread; stays silent if it cannot load. */
        fun create(context: Context): OfflineVoicePlayer {
            val assets = context.applicationContext.assets
            val voice = lazy {
                runCatching {
                    OfflineTts(
                        assets,
                        OfflineTtsConfig(
                            model = OfflineTtsModelConfig(
                                vits = OfflineTtsVitsModelConfig(
                                    model = "$VOICE_DIR/kristin.onnx",
                                    tokens = "$VOICE_DIR/kristin-tokens.txt",
                                    lexicon = "$VOICE_DIR/lexicon-en-us.txt",
                                ),
                                numThreads = SYNTHESIS_THREADS,
                            ),
                            ruleFsts = "$VOICE_DIR/english_tn.fst",
                        ),
                    )
                }.onFailure { Log.w(TAG, "Voice coaching unavailable: ${it.message}") }.getOrNull()
            }
            val output = lazy { voice.value?.let { SpeechOutput(it.sampleRate()) } }
            return OfflineVoicePlayer(
                synthesize = { text ->
                    val started = System.nanoTime()
                    val audio = voice.value?.generate(text) ?: return@OfflineVoicePlayer FloatArray(0)
                    Log.d(TAG, "Synthesized ${audio.samples.size / audio.sampleRate.toFloat()}s of speech in " +
                        "${(System.nanoTime() - started) / 1_000_000}ms")
                    audio.samples
                },
                play = { pcm, cancelled -> output.value?.play(pcm, cancelled) },
                release = {
                    if (output.isInitialized()) output.value?.release()
                    if (voice.isInitialized()) voice.value?.release()
                },
            )
        }
    }
}

/** Mono float PCM on the media stream, so the coach follows the media volume. */
private class SpeechOutput(sampleRate: Int) {
    private val track = AudioTrack.Builder()
        .setAudioAttributes(
            AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_MEDIA)
                .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                .build(),
        )
        .setAudioFormat(
            AudioFormat.Builder()
                .setEncoding(AudioFormat.ENCODING_PCM_FLOAT)
                .setSampleRate(sampleRate)
                .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                .build(),
        )
        .setTransferMode(AudioTrack.MODE_STREAM)
        .build()
    private val chunk = sampleRate / 10

    /** Blocks until [pcm] has played or [cancelled] turns true, checked every 100 ms. */
    fun play(pcm: FloatArray, cancelled: () -> Boolean) {
        val start = track.playbackHeadPosition
        track.play()
        var written = 0
        while (written < pcm.size && !cancelled()) {
            val n = minOf(chunk, pcm.size - written)
            track.write(pcm, written, n, AudioTrack.WRITE_BLOCKING)
            written += n
        }
        while (!cancelled() && track.playbackHeadPosition - start < written) Thread.sleep(20)
        track.pause()
        track.flush()
    }

    fun release() = track.release()
}
