package com.echelon.console.presentation

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.semantics.Role
import java.util.EnumMap
import java.util.concurrent.Executors
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

internal enum class ConsoleSoundKind {
    TAP,
    STEP_UP,
    STEP_DOWN,
    END,
}

/** Replaces the key click, for tests. Null plays the console media-stream tone. */
internal val LocalClickSound = staticCompositionLocalOf<(() -> Unit)?> { null }

/** Replaces directional console sound playback, for tests. */
internal val LocalConsoleSound = staticCompositionLocalOf<((ConsoleSoundKind) -> Unit)?> { null }

private const val TONE_SAMPLE_RATE = 24_000
private const val TONE_AMPLITUDE = 13_000.0

/**
 * Generates a short, click-free 16-bit mono PCM tone for treadmill console touch feedback.
 * Played on `USAGE_MEDIA` (`STREAM_MUSIC`) so it follows the FitOS console volume slider even
 * when Android's `STREAM_SYSTEM` volume is muted at 0.
 */
internal fun synthesizeConsoleTone(
    kind: ConsoleSoundKind,
    sampleRate: Int = TONE_SAMPLE_RATE,
): ShortArray {
    val (durationMs, startHz, endHz, harmonicMix) = when (kind) {
        ConsoleSoundKind.TAP -> ToneSpec(durationMs = 32, startHz = 1050.0, endHz = 1050.0, harmonicMix = 0.20)
        ConsoleSoundKind.STEP_UP -> ToneSpec(durationMs = 46, startHz = 960.0, endHz = 1380.0, harmonicMix = 0.15)
        ConsoleSoundKind.STEP_DOWN -> ToneSpec(durationMs = 46, startHz = 900.0, endHz = 620.0, harmonicMix = 0.15)
        ConsoleSoundKind.END -> ToneSpec(durationMs = 68, startHz = 560.0, endHz = 410.0, harmonicMix = 0.10)
    }
    val count = ((sampleRate * durationMs) / 1000).coerceAtLeast(2)
    val pcm = ShortArray(count)
    var phase = 0.0
    var harmonicPhase = 0.0
    for (i in 0 until count) {
        val progress = i.toDouble() / (count - 1).toDouble()
        val freq = startHz + (endHz - startHz) * progress
        val envelope = 0.5 * (1.0 - cos(2.0 * PI * progress))
        phase += 2.0 * PI * freq / sampleRate
        harmonicPhase += 2.0 * PI * (freq * 2.0) / sampleRate
        val wave = sin(phase) * (1.0 - harmonicMix) + sin(harmonicPhase) * harmonicMix
        pcm[i] = (wave * envelope * TONE_AMPLITUDE)
            .roundToInt()
            .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
            .toShort()
    }
    return pcm
}

private data class ToneSpec(
    val durationMs: Int,
    val startHz: Double,
    val endHz: Double,
    val harmonicMix: Double,
)

private object ConsoleToneBank {
    private val worker = Executors.newSingleThreadExecutor { runnable ->
        Thread(runnable, "ConsoleClickTone").apply { isDaemon = true }
    }
    private val tracks = EnumMap<ConsoleSoundKind, AudioTrack>(ConsoleSoundKind::class.java)

    fun play(kind: ConsoleSoundKind) {
        worker.execute {
            runCatching {
                val track = tracks.getOrPut(kind) { createStaticTrack(kind) }
                if (track.state != AudioTrack.STATE_INITIALIZED) return@runCatching
                if (track.playState == AudioTrack.PLAYSTATE_PLAYING) {
                    track.stop()
                }
                track.reloadStaticData()
                track.play()
            }
        }
    }

    private fun createStaticTrack(kind: ConsoleSoundKind): AudioTrack {
        val tone = synthesizeConsoleTone(kind)
        val minBytes = AudioTrack.getMinBufferSize(
            TONE_SAMPLE_RATE,
            AudioFormat.CHANNEL_OUT_MONO,
            AudioFormat.ENCODING_PCM_16BIT,
        ).coerceAtLeast(tone.size * 2)
        val paddedSamples = maxOf(tone.size, (minBytes + 1) / 2)
        val buffer = if (paddedSamples == tone.size) tone else tone.copyOf(paddedSamples)
        return AudioTrack.Builder()
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build(),
            )
            .setAudioFormat(
                AudioFormat.Builder()
                    .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                    .setSampleRate(TONE_SAMPLE_RATE)
                    .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                    .build(),
            )
            .setBufferSizeInBytes(buffer.size * 2)
            .setTransferMode(AudioTrack.MODE_STATIC)
            .build()
            .apply { write(buffer, 0, buffer.size) }
    }
}

/**
 * Plays a crisp console key tone on the media stream so touch feedback follows the treadmill
 * console's volume control even when Android's system sound stream is at 0.
 */
@Composable
internal fun clickSound(kind: ConsoleSoundKind = ConsoleSoundKind.TAP): () -> Unit {
    val soundOverride = LocalConsoleSound.current
    val legacyOverride = LocalClickSound.current
    return when {
        soundOverride != null -> ({ soundOverride(kind) })
        legacyOverride != null -> legacyOverride
        else -> ({ ConsoleToneBank.play(kind) })
    }
}

@Composable
internal fun withClickSound(onClick: () -> Unit): () -> Unit =
    withClickSound(sound = ConsoleSoundKind.TAP, onClick = onClick)

@Composable
internal fun withClickSound(
    sound: ConsoleSoundKind,
    onClick: () -> Unit,
): () -> Unit {
    val click = clickSound(sound)
    return {
        click()
        onClick()
    }
}

/**
 * `clickable` that plays the console key tone before acting and shrinks while held. Put it before
 * the fill and border, so the whole control shrinks and not only its label.
 */
internal fun Modifier.consoleClickable(
    role: Role? = null,
    sound: ConsoleSoundKind = ConsoleSoundKind.TAP,
    onClick: () -> Unit,
): Modifier = composed {
    val click = clickSound(sound)
    val source = remember { MutableInteractionSource() }
    pressScale(source).clickable(interactionSource = source, indication = LocalIndication.current, role = role) {
        click()
        onClick()
    }
}
