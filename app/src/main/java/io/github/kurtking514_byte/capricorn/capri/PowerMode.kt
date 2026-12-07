package io.github.kurtking514_byte.capricorn.capri

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.PowerManager
import android.provider.Settings
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.ContextCompat

/**
 * 9.3: power saving / normal / performance without opening Settings.
 *
 * Battery saver is Android's own switch (Settings.Global "low_power"). Apps can only flip it with
 * WRITE_SECURE_SETTINGS, which Android never asks for: it is granted once over USB with
 * `adb shell pm grant io.github.kurtking514_byte.capricorn android.permission.WRITE_SECURE_SETTINGS`.
 * Without it she opens the battery saver page instead.
 *
 * Realme's "high performance" switch is Settings.System "high_performance_mode_on" (1 / 0), found on the
 * Realme 12 Pro+ (9.3b: flipped in Settings, compared `settings list` before and after; writing it from adb
 * flips the mode). On phones without it, or if Android refuses the write, PERFORMANCE turns battery saver
 * off and opens the battery page.
 *
 * Realme / ColorOS blocks the adb grant until Developer options -> "Disable permission monitoring" is on.
 */
object PowerMode {
    enum class Mode(val label: String) { SAVING("SAVING"), NORMAL("NORMAL"), PERFORMANCE("PERFORMANCE") }
    enum class Result { DONE, NO_PERMISSION, NO_PERFORMANCE, FAILED }

    /** Where a switch lives: Settings table ("global" / "secure" / "system"), key, and its on / off values. */
    private class Key(val table: String, val name: String, val on: Int, val off: Int)

    /** Realme's high performance switch (9.3b). Only used on phones that have the setting. */
    private val REALME_PERF = Key("system", "high_performance_mode_on", 1, 0)

    /** The performance switch on this phone, or null if it has none. */
    private var perf: Key? = null
    private var looked = false

    private fun perfKey(context: Context): Key? {
        if (!looked) {
            perf = REALME_PERF.takeIf { read(context, it) != null }
            looked = true
        }
        return perf
    }

    private const val SECURE = "android.permission.WRITE_SECURE_SETTINGS"

    /** What's on now (refreshed by [check]: on Home, the status scan and after every switch). */
    var current by mutableStateOf(Mode.NORMAL)
        private set

    /** She can flip the switches herself (the one-time USB grant was done). */
    fun canSwitch(context: Context) = ContextCompat.checkSelfPermission(context, SECURE) == PackageManager.PERMISSION_GRANTED

    fun performanceKnown(context: Context) = perfKey(context) != null

    fun check(context: Context): Mode {
        val saver = context.getSystemService(PowerManager::class.java)?.isPowerSaveMode == true
        val perf = perfKey(context)?.let { read(context, it) == it.on } == true
        current = when {
            saver -> Mode.SAVING
            perf -> Mode.PERFORMANCE
            else -> Mode.NORMAL
        }
        return current
    }

    /** Chat "power" on its own: the next mode (performance is skipped while it can't be switched). */
    fun next(context: Context): Mode = when (check(context)) {
        Mode.NORMAL -> if (perfKey(context) != null) Mode.PERFORMANCE else Mode.SAVING
        Mode.PERFORMANCE -> Mode.SAVING
        Mode.SAVING -> Mode.NORMAL
    }

    fun set(context: Context, mode: Mode): Result {
        if (!canSwitch(context)) return Result.NO_PERMISSION
        val cr = context.contentResolver
        val ok = try {
            Settings.Global.putInt(cr, "low_power", if (mode == Mode.SAVING) 1 else 0)
        } catch (e: Exception) {
            false
        }
        if (!ok) return Result.FAILED
        val key = perfKey(context)
        val perfOk = key?.let { write(context, it, if (mode == Mode.PERFORMANCE) it.on else it.off) } == true
        if (mode == Mode.PERFORMANCE && !perfOk) {
            current = Mode.NORMAL
            return Result.NO_PERFORMANCE
        }
        current = mode                      // the power manager reports the change a moment later
        return Result.DONE
    }

    /** Android's battery saver page (no permission yet). */
    fun saverIntent() = Intent(Settings.ACTION_BATTERY_SAVER_SETTINGS)

    /** The phone's battery page, where Realme keeps its performance switch. */
    fun batteryIntent() = Intent(Intent.ACTION_POWER_USAGE_SUMMARY)

    private fun read(context: Context, k: Key): Int? = try {
        val cr = context.contentResolver
        when (k.table) {
            "global" -> Settings.Global.getInt(cr, k.name)
            "secure" -> Settings.Secure.getInt(cr, k.name)
            else -> Settings.System.getInt(cr, k.name)
        }
    } catch (e: Exception) {
        null
    }

    private fun write(context: Context, k: Key, v: Int): Boolean = try {
        val cr = context.contentResolver
        when (k.table) {
            "global" -> Settings.Global.putInt(cr, k.name, v)
            "secure" -> Settings.Secure.putInt(cr, k.name, v)
            else -> Settings.System.putInt(cr, k.name, v)
        }
    } catch (e: Exception) {
        false
    }
}
