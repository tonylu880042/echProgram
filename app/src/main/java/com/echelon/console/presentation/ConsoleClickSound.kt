package com.echelon.console.presentation

import android.media.AudioManager
import androidx.compose.foundation.clickable
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role

/** Replaces the key click, for tests. Null plays the system key click. */
internal val LocalClickSound = staticCompositionLocalOf<(() -> Unit)?> { null }

/** -1 is AudioManager's default effect volume: the music stream volume minus 3 dB. */
private const val DEFAULT_EFFECT_VOLUME = -1f

/**
 * The key click every console control plays when it acts. It is played through AudioManager directly,
 * so it sounds even when the system touch-sound setting is off, as treadmill consoles usually ship.
 */
@Composable
internal fun clickSound(): () -> Unit {
    val override = LocalClickSound.current
    val context = LocalContext.current
    val system = remember(context) {
        val audio = context.getSystemService(AudioManager::class.java)
        val play: () -> Unit = { audio?.playSoundEffect(AudioManager.FX_KEY_CLICK, DEFAULT_EFFECT_VOLUME) }
        play
    }
    return override ?: system
}

@Composable
internal fun withClickSound(onClick: () -> Unit): () -> Unit {
    val click = clickSound()
    return {
        click()
        onClick()
    }
}

/** `clickable` that plays the console key click before acting. */
internal fun Modifier.consoleClickable(role: Role? = null, onClick: () -> Unit): Modifier = composed {
    val click = clickSound()
    clickable(role = role) {
        click()
        onClick()
    }
}
