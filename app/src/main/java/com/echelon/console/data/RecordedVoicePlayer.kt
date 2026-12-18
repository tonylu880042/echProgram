package com.echelon.console.data

import android.content.Context
import android.content.res.AssetManager
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.util.Log
import android.util.LruCache
import com.echelon.console.application.usecase.VoicePlayer
import java.io.ByteArrayOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.concurrent.Executor
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicInteger
import kotlin.math.abs

/**
 * Plays pre-recorded Gemini 3.8 Flash TTS ("Fenrir") coaching clips bundled under
 * `assets/voice_fenrir/<clipId>.m4a`, stitching modular phrases with an exact natural breath pause
 * on a single background [worker] thread.
 *
 * A required cue bumps [generation], dropping queued work and cutting off active playback within
 * one 100 ms chunk. Missing or undecodable clips are skipped silently without breaking the workout.
 */
class RecordedVoicePlayer(
    private val loadClip: (clipId: String) -> ShortArray?,
    private val play: (pcm: ShortArray, cancelled: () -> Boolean) -> Unit,
    private val release: () -> Unit,
    private val pauseSamples: Int = DEFAULT_PAUSE_SAMPLES,
    private val worker: Executor = Executors.newSingleThreadExecutor(),
) : VoicePlayer {
    private val generation = AtomicInteger()
    private val pending = AtomicInteger()

    override fun speak(text: String, interrupt: Boolean) {
        // RecordedVoicePlayer speaks clip sequences via speakClips; raw text-only calls are ignored.
    }

    override fun speakClips(clipIds: List<String>, fallbackText: String, interrupt: Boolean) {
        if (clipIds.isEmpty()) return
        val mine = if (interrupt) generation.incrementAndGet() else generation.get()
        val cancelled = { generation.get() != mine }
        pending.incrementAndGet()
        worker.execute {
            try {
                if (cancelled()) return@execute
                val parts = mutableListOf<ShortArray>()
                for (clipId in clipIds) {
                    if (cancelled()) return@execute
                    val pcm = loadClip(clipId)
                    if (pcm != null && pcm.isNotEmpty()) {
                        parts += pcm
                    }
                }
                if (!cancelled() && parts.isNotEmpty()) {
                    play(concatenate(parts, pauseSamples), cancelled)
                }
            } catch (e: Exception) {
                Log.w(TAG, "Recorded voice cue skipped: ${e.message}")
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
        const val VOICE_DIR = "voice_fenrir"
        const val SAMPLE_RATE = 24_000
        private const val DEFAULT_PAUSE_MS = 130
        const val DEFAULT_PAUSE_SAMPLES = SAMPLE_RATE * DEFAULT_PAUSE_MS / 1000
        private const val TRIM_LEAD_SAMPLES = SAMPLE_RATE * 25 / 1000
        private const val TRIM_TAIL_SAMPLES = SAMPLE_RATE * 40 / 1000
        private const val SILENCE_THRESHOLD = 160 // ~-46 dBFS on 16-bit PCM
        private const val PCM_CACHE_MAX_ENTRIES = 128

        fun hasBundledPack(context: Context): Boolean = runCatching {
            context.applicationContext.assets.list(VOICE_DIR)?.any { it.endsWith(".m4a") } == true
        }.getOrDefault(false)

        fun create(context: Context): RecordedVoicePlayer {
            val assets = context.applicationContext.assets
            val cache = LruCache<String, ShortArray>(PCM_CACHE_MAX_ENTRIES)
            val output = lazy { RecordedSpeechOutput(SAMPLE_RATE) }

            return RecordedVoicePlayer(
                loadClip = { clipId ->
                    cache.get(clipId) ?: decodeM4aAsset(assets, "$VOICE_DIR/$clipId.m4a")
                        ?.let { trimSilence(it) }
                        ?.also { cache.put(clipId, it) }
                },
                play = { pcm, cancelled -> output.value.play(pcm, cancelled) },
                release = {
                    if (output.isInitialized()) output.value.release()
                    cache.evictAll()
                },
            )
        }

        internal fun concatenate(parts: List<ShortArray>, pauseSamples: Int): ShortArray {
            if (parts.size == 1) return parts[0]
            val gap = pauseSamples.coerceAtLeast(0)
            val total = parts.sumOf { it.size } + gap * (parts.size - 1)
            val combined = ShortArray(total)
            var offset = 0
            parts.forEachIndexed { index, chunk ->
                if (index > 0) offset += gap
                chunk.copyInto(combined, destinationOffset = offset)
                offset += chunk.size
            }
            return combined
        }

        /** Trims AAC encoder priming/trailing dead silence while keeping natural breath margins. */
        internal fun trimSilence(
            pcm: ShortArray,
            threshold: Int = SILENCE_THRESHOLD,
            leadSamples: Int = TRIM_LEAD_SAMPLES,
            tailSamples: Int = TRIM_TAIL_SAMPLES,
        ): ShortArray {
            if (pcm.isEmpty()) return pcm
            var first = -1
            var last = -1
            for (i in pcm.indices) {
                if (abs(pcm[i].toInt()) >= threshold) {
                    if (first == -1) first = i
                    last = i
                }
            }
            if (first == -1) return pcm
            val start = (first - leadSamples.coerceAtLeast(0)).coerceAtLeast(0)
            val end = (last + tailSamples.coerceAtLeast(0)).coerceAtMost(pcm.lastIndex)
            return pcm.copyOfRange(start, end + 1)
        }

        private fun decodeM4aAsset(assets: AssetManager, assetPath: String): ShortArray? {
            val afd = runCatching { assets.openFd(assetPath) }
                .onFailure { Log.w(TAG, "Missing recorded clip: $assetPath") }
                .getOrNull() ?: return null

            val extractor = MediaExtractor()
            var codec: MediaCodec? = null
            return try {
                afd.use { fd ->
                    extractor.setDataSource(fd.fileDescriptor, fd.startOffset, fd.length)
                }
                val trackIndex = (0 until extractor.trackCount).firstOrNull { idx ->
                    extractor.getTrackFormat(idx).getString(MediaFormat.KEY_MIME)?.startsWith("audio/") == true
                } ?: return null

                extractor.selectTrack(trackIndex)
                val format = extractor.getTrackFormat(trackIndex)
                val mime = format.getString(MediaFormat.KEY_MIME) ?: return null

                codec = MediaCodec.createDecoderByType(mime).apply {
                    configure(format, null, null, 0)
                    start()
                }
                val decoder = codec
                val bufferInfo = MediaCodec.BufferInfo()
                val pcmBytes = ByteArrayOutputStream()
                var inputDone = false
                var outputDone = false

                while (!outputDone) {
                    if (!inputDone) {
                        val inIndex = decoder.dequeueInputBuffer(10_000)
                        if (inIndex >= 0) {
                            val inBuf = decoder.getInputBuffer(inIndex)!!
                            val sampleSize = extractor.readSampleData(inBuf, 0)
                            if (sampleSize < 0) {
                                decoder.queueInputBuffer(inIndex, 0, 0, 0L, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                                inputDone = true
                            } else {
                                decoder.queueInputBuffer(inIndex, 0, sampleSize, extractor.sampleTime, 0)
                                extractor.advance()
                            }
                        }
                    }

                    val outIndex = decoder.dequeueOutputBuffer(bufferInfo, 10_000)
                    if (outIndex >= 0) {
                        val outBuf = decoder.getOutputBuffer(outIndex)
                        if (outBuf != null && bufferInfo.size > 0) {
                            outBuf.position(bufferInfo.offset)
                            outBuf.limit(bufferInfo.offset + bufferInfo.size)
                            val chunk = ByteArray(bufferInfo.size)
                            outBuf.get(chunk)
                            pcmBytes.write(chunk)
                        }
                        decoder.releaseOutputBuffer(outIndex, false)
                        if (bufferInfo.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM != 0) {
                            outputDone = true
                        }
                    }
                }

                val raw = pcmBytes.toByteArray()
                val shortCount = raw.size / 2
                val shorts = ShortArray(shortCount)
                ByteBuffer.wrap(raw).order(ByteOrder.LITTLE_ENDIAN).asShortBuffer().get(shorts)
                shorts
            } catch (e: Exception) {
                Log.w(TAG, "Failed to decode $assetPath: ${e.message}")
                null
            } finally {
                runCatching { codec?.stop() }
                runCatching { codec?.release() }
                runCatching { extractor.release() }
            }
        }
    }
}

/** Mono 16-bit PCM on the media stream so the Fenrir coach follows the device media volume. */
private class RecordedSpeechOutput(sampleRate: Int) {
    private val minBufBytes = AudioTrack.getMinBufferSize(
        sampleRate,
        AudioFormat.CHANNEL_OUT_MONO,
        AudioFormat.ENCODING_PCM_16BIT,
    ).coerceAtLeast(sampleRate / 5 * 2)

    private val track = AudioTrack.Builder()
        .setAudioAttributes(
            AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_MEDIA)
                .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                .build(),
        )
        .setAudioFormat(
            AudioFormat.Builder()
                .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                .setSampleRate(sampleRate)
                .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                .build(),
        )
        .setBufferSizeInBytes(minBufBytes)
        .setTransferMode(AudioTrack.MODE_STREAM)
        .build()

    private val chunk = sampleRate / 10

    fun play(pcm: ShortArray, cancelled: () -> Boolean) {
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
