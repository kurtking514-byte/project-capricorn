package io.github.kurtking514_byte.capricorn.data

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/** What a remappable gesture does (3.12). */
enum class GestureJob(val label: String) {
    LOCK("LOCK"), FLASHLIGHT("FLASHLIGHT"), SCAN("STATUS SCAN"), APPS("APP LIST"), WEEK("WEEK GRID"), FOCUS("FOCUS"),
}

/**
 * Every gesture (3.12). [job] is set for the three remappable ones: that's their default job.
 * [group] is the heading it's listed under in the gestures screen.
 */
enum class Gesture(val group: String, val title: String, val what: String, val job: GestureJob? = null) {
    HER_DOUBLE_TAP("ON HER", "Double-tap her", "Repeats your last chat command"),
    HER_HOLD("ON HER", "Hold her", "She listens: the chatbox opens"),
    HER_DRAG("ON HER", "Drag an app onto her", "Pin, info, uninstall, hide"),
    HER_SWIPE("ON HER", "Swipe her sideways", "Sends her away (swipe again = back)"),
    LETTER("EMPTY SCREEN", "Draw a letter", "Opens an app starting with it"),
    SWIPE_UP("EMPTY SCREEN", "Swipe up", "App list"),
    SWIPE_DOWN("EMPTY SCREEN", "Swipe down", "Search: the type box follows your finger"),   // 10.9
    SWIPE_RIGHT("EMPTY SCREEN", "Swipe right", "Widget page"),
    DOUBLE_TAP("EMPTY SCREEN", "Double-tap", "", GestureJob.LOCK),
    TWO_DOWN("EMPTY SCREEN", "Two fingers down", "", GestureJob.FLASHLIGHT),
    TWO_HOLD("EMPTY SCREEN", "Two-finger hold", "", GestureJob.SCAN),
    FACE_DOWN("PHONE", "Face down", "Silent until you pick it up"),
}

/**
 * 3.12: which gestures are on and what the remappable ones do. Saved in SharedPreferences
 * "gestures"; read as Compose state, so switches take effect at once. Everything is on by default.
 */
object Gestures {
    private const val PREFS = "gestures"
    private val onMap = mutableStateMapOf<Gesture, Boolean>()
    private val jobMap = mutableStateMapOf<Gesture, GestureJob>()
    private var app: Context? = null

    /** 6.2: holding her = TALK (push-to-talk) instead of TYPE (keyboard). */
    var talk by mutableStateOf(false)
        private set
    /** 6.3: "Hey Capri" wake word (home screen only). Off until you turn it on. */
    var wake by mutableStateOf(false)
        private set

    /** Loads the saved settings once (home screen and overlay service both call it). */
    fun init(context: Context) {
        if (app != null) return
        app = context.applicationContext
        val p = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        talk = p.getBoolean("hold_talk", false)
        wake = p.getBoolean("wake_word", false)
        for (g in Gesture.entries) {
            onMap[g] = p.getBoolean("on_${g.name}", true)
            g.job?.let { def ->
                jobMap[g] = p.getString("job_${g.name}", null)?.let { s -> GestureJob.entries.firstOrNull { it.name == s } } ?: def
            }
        }
    }

    fun on(g: Gesture): Boolean = onMap[g] ?: true

    fun job(g: Gesture): GestureJob? = jobMap[g] ?: g.job

    fun setOn(g: Gesture, value: Boolean) {
        onMap[g] = value
        app?.getSharedPreferences(PREFS, Context.MODE_PRIVATE)?.edit()?.putBoolean("on_${g.name}", value)?.apply()
    }

    fun useTalk(value: Boolean) {
        talk = value
        app?.getSharedPreferences(PREFS, Context.MODE_PRIVATE)?.edit()?.putBoolean("hold_talk", value)?.apply()
    }

    fun useWake(value: Boolean) {
        wake = value
        app?.getSharedPreferences(PREFS, Context.MODE_PRIVATE)?.edit()?.putBoolean("wake_word", value)?.apply()
    }

    fun setJob(g: Gesture, value: GestureJob) {
        jobMap[g] = value
        app?.getSharedPreferences(PREFS, Context.MODE_PRIVATE)?.edit()?.putString("job_${g.name}", value.name)?.apply()
    }
}
