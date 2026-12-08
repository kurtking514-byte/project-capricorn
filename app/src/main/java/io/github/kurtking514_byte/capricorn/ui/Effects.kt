package io.github.kurtking514_byte.capricorn.ui

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/**
 * 10.3: one switch for the show effects around her: red command hits, the crimson flash on her
 * lines, the boot's flashes + lightning, lightning reveals (dock, app list, status scan, vault,
 * readouts), the letter bolt and the green / crimson bars on panels, cards and page switches.
 * CALM (off, the default) = smooth fades and slides instead; all the show code stays.
 * Capri's OWN snaps are never switched off: pose glitch, appear / leave, blinks, mouth.
 * Set on the Gestures screen (EFFECTS) or with chat "effects on" / "effects off". Prefs "effects".
 */
object Effects {
    var show by mutableStateOf(false)
        private set

    fun init(context: Context) {
        show = prefs(context).getBoolean("show", false)
    }

    fun set(context: Context, on: Boolean) {
        show = on
        prefs(context).edit().putBoolean("show", on).apply()
    }

    private fun prefs(context: Context) = context.getSharedPreferences("effects", Context.MODE_PRIVATE)
}

/** 10.3: how long a panel or line takes to fade in when the show effects are off. */
internal const val CALM_FADE_MS = 200L
