package io.github.kurtking514_byte.capricorn.capri

import android.app.NotificationManager
import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.SharedPreferences
import android.content.pm.ApplicationInfo
import android.os.SystemClock
import android.provider.Telephony
import android.telecom.TelecomManager
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/**
 * 5.4: focus mode (designed in preview/focus-lab.html). For a set time she blocks the apps you
 * picked: her overlay service catches them however you open them and sends you home (the guard,
 * "she appears over it"). Do Not Disturb goes on for the length if Capri has DND access, and back off
 * at the end only if it's still the way she set it. The clock counts down, she stands guard.
 *
 * Kept in SharedPreferences "focus" so the overlay service and a restarted app agree.
 * Blocked apps are package names.
 */
object Focus {
    private var sp: SharedPreferences? = null

    /** Wall-clock end time; 0 = focus is off. */
    var endAt by mutableLongStateOf(0L)
        private set
    var lenMin by mutableIntStateOf(25)
        private set
    var tries by mutableIntStateOf(0)
        private set
    var blocked by mutableStateOf<Set<String>>(emptySet())
        private set
    /** True once you've seen / saved the pick list (the first start shows it). */
    var picked by mutableStateOf(false)
        private set
    /** The length you used last (clock hold, gesture). */
    var lastLen by mutableIntStateOf(25)
        private set
    /** Set when focus ends; home says it (and clears it). */
    var verdict by mutableStateOf<Verdict?>(null)
    /** True while Do Not Disturb is on because focus turned it on. */
    var dnd by mutableStateOf(false)
        private set
    /** Uptime of the last time the guard sent you home (home says "Told you."). */
    var bouncedAt = 0L

    class Verdict(val len: Int, val doneMin: Int, val tries: Int, val early: Boolean)

    /** Called when focus starts or stops, so timers can be set again. */
    val listeners = mutableListOf<() -> Unit>()

    val active: Boolean get() = endAt != 0L
    fun leftMs(): Long = (endAt - System.currentTimeMillis()).coerceAtLeast(0L)

    fun init(context: Context) {
        if (sp != null) return
        val p = context.applicationContext.getSharedPreferences("focus", Context.MODE_PRIVATE)
        sp = p
        endAt = p.getLong("endAt", 0L)
        lenMin = p.getInt("len", 25)
        tries = p.getInt("tries", 0)
        blocked = p.getStringSet("blocked", emptySet()).orEmpty().toSet()
        picked = p.getBoolean("picked", false)
        lastLen = p.getInt("lastLen", 25)
        dnd = endAt != 0L && p.getBoolean("dndByUs", false)
    }

    fun saveBlocked(pkgs: Set<String>) {
        blocked = pkgs
        picked = true
        sp?.edit()?.putStringSet("blocked", pkgs)?.putBoolean("picked", true)?.apply()
    }

    /** True if [pkg] should be bounced right now. */
    fun isBlocked(pkg: String): Boolean {
        if (!active) return false
        if (System.currentTimeMillis() >= endAt) return false
        return pkg in blocked
    }

    /** Starts focus. Returns true if Do Not Disturb went on. */
    fun start(context: Context, minutes: Int): Boolean {
        init(context)
        endAt = System.currentTimeMillis() + minutes * 60_000L
        lenMin = minutes
        lastLen = minutes
        tries = 0
        verdict = null
        dnd = dndOn(context)
        sp?.edit()?.putLong("endAt", endAt)?.putInt("len", minutes)?.putInt("lastLen", minutes)?.putInt("tries", 0)
            ?.putBoolean("dndByUs", dnd)?.apply()
        listeners.toList().forEach { it() }
        return dnd
    }

    /** Ends focus (early = you quit). Leaves a [verdict] for home. */
    fun stop(context: Context, early: Boolean) {
        init(context)
        if (!active) return
        val done = ((lenMin * 60_000L - leftMs()) / 60_000L).toInt().coerceIn(0, lenMin)
        verdict = Verdict(lenMin, if (early) done else lenMin, tries, early)
        endAt = 0L
        dnd = false
        if (sp?.getBoolean("dndByUs", false) == true) dndOff(context)
        sp?.edit()?.putLong("endAt", 0L)?.putBoolean("dndByUs", false)?.apply()
        listeners.toList().forEach { it() }
    }

    /** Ends it if the time is up (safe to call any time, from anywhere). */
    fun checkEnd(context: Context) {
        init(context)
        if (active && System.currentTimeMillis() >= endAt) stop(context, early = false)
    }

    /** The guard caught you in a blocked app. */
    fun caught() {
        tries++
        bouncedAt = SystemClock.uptimeMillis()
        sp?.edit()?.putInt("tries", tries)?.apply()
    }

    private fun dndOn(context: Context): Boolean {
        val nm = context.getSystemService(NotificationManager::class.java) ?: return false
        if (!nm.isNotificationPolicyAccessGranted) return false
        if (nm.currentInterruptionFilter != NotificationManager.INTERRUPTION_FILTER_ALL) return false   // already quiet: leave it
        return runCatching { nm.setInterruptionFilter(NotificationManager.INTERRUPTION_FILTER_PRIORITY) }.isSuccess
    }

    private fun dndOff(context: Context) {
        val nm = context.getSystemService(NotificationManager::class.java) ?: return
        if (!nm.isNotificationPolicyAccessGranted) return
        // only undo it if it's still the way she set it
        if (nm.currentInterruptionFilter == NotificationManager.INTERRUPTION_FILTER_PRIORITY) {
            runCatching { nm.setInterruptionFilter(NotificationManager.INTERRUPTION_FILTER_ALL) }
        }
    }

    /**
     * Minutes a day each app was used, on average over the last 7 days (needs Usage access;
     * empty without it). Package name -> minutes.
     */
    fun dailyMinutes(context: Context): Map<String, Int> {
        val usm = context.getSystemService(UsageStatsManager::class.java) ?: return emptyMap()
        val now = System.currentTimeMillis()
        val stats = runCatching { usm.queryAndAggregateUsageStats(now - 7 * 24 * 60 * 60_000L, now) }.getOrNull() ?: return emptyMap()
        return stats.mapValues { (_, s) -> (s.totalTimeInForeground / 60_000L / 7).toInt() }.filterValues { it > 0 }
    }

    /** Apps she never pre-ticks: phone, texts, clock, calendar, music, maps, and Capri herself. */
    fun isEssential(context: Context, pkg: String): Boolean {
        if (pkg == context.packageName) return true
        val dialer = runCatching { context.getSystemService(TelecomManager::class.java)?.defaultDialerPackage }.getOrNull()
        val sms = runCatching { Telephony.Sms.getDefaultSmsPackage(context) }.getOrNull()
        if (pkg == dialer || pkg == sms) return true
        val p = pkg.lowercase()
        if (listOf("clock", "calendar", "dialer", "contacts", "messag", "mms", "sms").any { it in p }) return true
        val cat = runCatching { context.packageManager.getApplicationInfo(pkg, 0).category }.getOrDefault(ApplicationInfo.CATEGORY_UNDEFINED)
        return cat == ApplicationInfo.CATEGORY_AUDIO || cat == ApplicationInfo.CATEGORY_MAPS || cat == ApplicationInfo.CATEGORY_PRODUCTIVITY
    }

    /** Minutes for a length typed in chat: "focus" = 25, "focus 40", "focus 1h", "focus 90 min". Null = not a start. */
    fun parseStart(t: String): Int? {
        val m = Regex("^focus(?:\\s+(?:for\\s+)?(\\d{1,3})\\s*(m|min|mins|minute|minutes|h|hr|hrs|hour|hours)?)?$").find(t) ?: return null
        val n = m.groupValues[1].toIntOrNull() ?: return 25
        return if (m.groupValues[2].startsWith("h")) n * 60 else n
    }
}
