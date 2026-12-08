package io.github.kurtking514_byte.capricorn.ui

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.dp

/**
 * 4.6b: how dark the see-through ink panels behind the clock, speech bubble, chatbox and dock are
 * (designed in preview/panel-lab.html). OFF = outlines only, the wallpaper shows fully.
 * Set on the Gestures screen or with chat "panels" (next step). Saved in prefs "panels".
 */
object Panels {
    val LEVELS = listOf("OFF", "LIGHT", "MEDIUM", "STRONG")
    private val ALPHA = floatArrayOf(0f, 0.40f, 0.65f, 0.85f)
    private const val START = 2                              // MEDIUM

    var level by mutableIntStateOf(START)
        private set

    private val GLASS = floatArrayOf(0.15f, 0.25f, 0.35f, 0.5f)
    /** 10.6: how dark the glass panels are right now. */
    val glass: Float get() = GLASS[level]

    /** Panel opacity right now (multiply into CapriColors.Panel). */
    val alpha: Float get() = ALPHA[level]

    fun init(context: Context) {
        level = prefs(context).getInt("level", START).coerceIn(0, LEVELS.lastIndex)
    }

    fun set(context: Context, l: Int) {
        level = l.coerceIn(0, LEVELS.lastIndex)
        prefs(context).edit().putInt("level", level).apply()
    }

    /** Chat "panels": the next step, wrapping STRONG → OFF. Returns the new level. */
    fun next(context: Context): Int = (level + 1).mod(LEVELS.size).also { set(context, it) }

    private fun prefs(context: Context) = context.getSharedPreferences("panels", Context.MODE_PRIVATE)
}

/** 10.6: the calm home's thin white glass edge. */
internal val GlassEdge = Color.White.copy(alpha = 0.22f)

/**
 * 10.6: "frosted" glass panel: dark see-through tint (PANELS strength) + a thin edge. Android can't blur
 * the wallpaper behind one panel without reading the wallpaper image, so it's a tint, not a blur.
 */
internal fun Modifier.glass(shape: Shape, edge: Color = GlassEdge): Modifier =
    this.background(Color.Black.copy(alpha = Panels.glass), shape).border(1.dp, edge, shape)
