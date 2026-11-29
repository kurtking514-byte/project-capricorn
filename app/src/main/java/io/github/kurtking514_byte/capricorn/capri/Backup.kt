package io.github.kurtking514_byte.capricorn.capri

import android.content.Context
import android.net.Uri
import io.github.kurtking514_byte.capricorn.data.Gesture
import io.github.kurtking514_byte.capricorn.data.GestureJob
import io.github.kurtking514_byte.capricorn.data.Gestures
import io.github.kurtking514_byte.capricorn.data.Prefs
import io.github.kurtking514_byte.capricorn.ui.Panels
import io.github.kurtking514_byte.capricorn.ui.Setup
import io.github.kurtking514_byte.capricorn.ui.SetupItem
import org.json.JSONArray
import org.json.JSONObject
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Locale

/**
 * 5.7: backup / restore to a file you pick (designed in preview/backup-lab.html).
 * The file is plain JSON with: pinned apps (dock), gesture on/off + remaps, panel strength and the
 * battery guide ticks. Never hidden apps, classes, the focus list or widgets.
 */
object Backup {
    private const val FORMAT = "capri_backup"
    private const val VERSION = 1
    private const val MAX_BYTES = 256 * 1024

    /** What's in a backup. Null parts = the file didn't have them (left as they are on restore). */
    class Data(
        val savedAt: Long,
        val dock: List<String>?,
        val gestureOn: Map<String, Boolean>,
        val gestureJob: Map<String, String>,
        val panels: Int?,
        val ticks: Map<String, Boolean>,
        val talk: Boolean? = null,                         // 6.2: hold her = talk
        val wake: Boolean? = null,                         // 6.3: "Hey Capri"
    )

    /** One line of the readout panel. [done] = what it says after RESTORE. */
    class Row(val label: String, val value: String, val sub: String? = null, val bad: Boolean = false, val dim: Boolean = false, val done: String = value)

    private val TICKABLE get() = SetupItem.entries.filter { it.self }

    fun fileName(): String = "capri-backup-${LocalDate.now()}.json"

    fun current(context: Context, dock: List<String>) = Data(
        savedAt = System.currentTimeMillis(),
        dock = dock,
        gestureOn = Gesture.entries.associate { it.name to Gestures.on(it) },
        gestureJob = Gesture.entries.mapNotNull { g -> Gestures.job(g)?.let { g.name to it.name } }.toMap(),
        panels = Panels.level,
        ticks = TICKABLE.associate { it.name to Setup.ticked(context, it) },
        talk = Gestures.talk,
        wake = Gestures.wake,
    )

    fun toJson(d: Data): String = JSONObject().apply {
        put(FORMAT, VERSION)
        put("saved", d.savedAt)
        put("dock", JSONArray(d.dock.orEmpty()))
        put("gestures", JSONObject().apply {
            for ((k, on) in d.gestureOn) put(k, JSONObject().apply {
                put("on", on)
                d.gestureJob[k]?.let { put("job", it) }
            })
        })
        d.panels?.let { put("panels", Panels.LEVELS[it]) }
        d.talk?.let { put("hold_talk", it) }
        d.wake?.let { put("wake_word", it) }
        put("battery_guide", JSONObject().apply { for ((k, v) in d.ticks) put(k, v) })
    }.toString(2)

    /** Null if it isn't a Capri backup (or can't be read). */
    fun parse(text: String): Data? = try {
        val o = JSONObject(text)
        if (o.optInt(FORMAT, 0) < 1) null
        else {
            val dock = o.optJSONArray("dock")?.let { a ->
                (0 until a.length()).map { a.optString(it) }.filter { it.isNotBlank() }.distinct().take(Prefs.MAX_DOCK)
            }
            val on = mutableMapOf<String, Boolean>()
            val job = mutableMapOf<String, String>()
            o.optJSONObject("gestures")?.let { g ->
                for (k in g.keys()) {
                    val e = g.optJSONObject(k) ?: continue
                    if (e.has("on")) on[k] = e.optBoolean("on", true)
                    e.optString("job").takeIf { it.isNotBlank() }?.let { job[k] = it }
                }
            }
            val panels = Panels.LEVELS.indexOf(o.optString("panels")).takeIf { it >= 0 }
            val ticks = mutableMapOf<String, Boolean>()
            o.optJSONObject("battery_guide")?.let { t -> for (k in t.keys()) ticks[k] = t.optBoolean(k, false) }
            val talk = if (o.has("hold_talk")) o.optBoolean("hold_talk") else null
            val wake = if (o.has("wake_word")) o.optBoolean("wake_word") else null
            Data(o.optLong("saved", 0L), dock, on, job, panels, ticks, talk, wake)
        }
    } catch (e: Exception) {
        null
    }

    fun write(context: Context, uri: Uri, text: String): Boolean = try {
        (context.contentResolver.openOutputStream(uri, "wt") ?: context.contentResolver.openOutputStream(uri))
            ?.use { it.write(text.toByteArray(Charsets.UTF_8)) } != null
    } catch (e: Exception) {
        false
    }

    /** The file's text, or null (unreadable, or too big to be one of hers). */
    fun read(context: Context, uri: Uri): String? = try {
        context.contentResolver.openInputStream(uri)?.use { s ->
            val buf = java.io.ByteArrayOutputStream()
            val chunk = ByteArray(8 * 1024)
            while (true) {
                val n = s.read(chunk)
                if (n < 0) break
                buf.write(chunk, 0, n)
                if (buf.size() > MAX_BYTES) return@use null
            }
            buf.toString(Charsets.UTF_8.name())
        }
    } catch (e: Exception) {
        null
    }

    /** The name the save screen gave the file (for the panel's last line). */
    fun displayName(context: Context, uri: Uri): String? = try {
        context.contentResolver.query(uri, arrayOf(android.provider.OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
            if (c.moveToFirst()) c.getString(0) else null
        }
    } catch (e: Exception) {
        null
    }

    // ---- the readout lines ----

    private fun onCount(on: Map<String, Boolean>) = Gesture.entries.count { on[it.name] ?: true }

    private fun remaps(job: Map<String, String>) = Gesture.entries.count { g -> g.job != null && job[g.name] != null && job[g.name] != g.job.name }

    private fun ticked(t: Map<String, Boolean>) = TICKABLE.count { t[it.name] == true }

    private fun tickText(n: Int) = if (n == 0) "NONE TICKED" else "$n TICKED"

    /** After a backup is saved: what went in. */
    fun savedRows(d: Data, labels: List<String>): List<Row> {
        val total = Gesture.entries.size
        val r = remaps(d.gestureJob)
        val t = ticked(d.ticks)
        return listOf(
            if (labels.isEmpty()) Row("DOCK", "EMPTY", dim = true)
            else Row("DOCK", "${labels.size} APP${if (labels.size == 1) "" else "S"}", sub = labels.joinToString(" · ") { it.uppercase() }),
            Row("GESTURES", "${onCount(d.gestureOn)} OF $total ON", sub = if (r > 0) "$r REMAPPED" else null),
            Row("PANELS", Panels.LEVELS[d.panels ?: Panels.level]),
            Row("BATTERY GUIDE", tickText(t), dim = t == 0),
        )
    }

    /** What restoring [d] would do: the dock it would set (only apps that are here and not hidden) and the lines. */
    class Compare(val dock: List<String>?, val skipped: Int, val rows: List<Row>, val same: Boolean)

    fun compare(context: Context, d: Data, nowDock: List<String>, usable: Set<String>): Compare {
        val rows = mutableListOf<Row>()
        // dock
        val newDock = d.dock?.filter { it in usable }
        val skipped = (d.dock?.size ?: 0) - (newDock?.size ?: 0)
        val dockSame = newDock == null || newDock == nowDock
        val lose = newDock != null && nowDock.any { it !in newDock }
        rows += when {
            dockSame && skipped == 0 -> Row("DOCK", "SAME", dim = true)
            dockSame -> Row("DOCK", "SAME", sub = "$skipped NOT ON THIS PHONE · SKIPPED", bad = true)
            else -> {
                val n = newDock!!.size
                val apps = "$n APP${if (n == 1) "" else "S"}"
                val value = if (n == nowDock.size) "NEW ORDER" else "${nowDock.size} → $apps"
                Row("DOCK", value, sub = if (skipped > 0) "$skipped NOT ON THIS PHONE · SKIPPED" else null, bad = skipped > 0 || lose,
                    done = apps)
            }
        }
        // gestures
        val changes = mutableListOf<String>()
        for (g in Gesture.entries) {
            val on = d.gestureOn[g.name]
            if (on != null && on != Gestures.on(g)) changes += "${g.title.uppercase()} ${if (on) "ON" else "OFF"}"
            val job = d.gestureJob[g.name]?.let { s -> GestureJob.entries.firstOrNull { it.name == s } }
            if (g.job != null && job != null && job != Gestures.job(g)) changes += "${g.title.uppercase()} → ${job.label}"
        }
        if (d.talk != null && d.talk != Gestures.talk) changes += "HOLD HER → ${if (d.talk) "TALK" else "TYPE"}"
        if (d.wake != null && d.wake != Gestures.wake) changes += "HEY CAPRI → ${if (d.wake) "ON" else "OFF"}"
        val afterOn = Gesture.entries.count { d.gestureOn[it.name] ?: Gestures.on(it) }
        rows += if (changes.isEmpty()) Row("GESTURES", "SAME", dim = true)
        else Row("GESTURES", "${changes.size} CHANGE${if (changes.size == 1) "" else "S"}", sub = changes.joinToString(" · "),
            done = "$afterOn OF ${Gesture.entries.size} ON")
        // panels
        val p = d.panels
        rows += if (p == null || p == Panels.level) Row("PANELS", "SAME", dim = true)
        else Row("PANELS", "${Panels.LEVELS[Panels.level]} → ${Panels.LEVELS[p]}", done = Panels.LEVELS[p])
        // battery guide ticks
        val nowT = TICKABLE.count { Setup.ticked(context, it) }
        val newT = TICKABLE.count { d.ticks[it.name] ?: Setup.ticked(context, it) }
        val tickSame = TICKABLE.all { (d.ticks[it.name] ?: Setup.ticked(context, it)) == Setup.ticked(context, it) }
        rows += if (tickSame) Row("BATTERY GUIDE", "SAME", dim = true)
        else Row("BATTERY GUIDE", "$nowT → ${tickText(newT)}", done = tickText(newT))
        val same = dockSame && changes.isEmpty() && (p == null || p == Panels.level) && tickSame
        return Compare(if (dockSame) null else newDock, skipped, rows, same)
    }

    /** Applies [d] (everything but the dock, which the home screen sets from [Compare.dock]). */
    fun apply(context: Context, d: Data) {
        for (g in Gesture.entries) {
            d.gestureOn[g.name]?.let { if (it != Gestures.on(g)) Gestures.setOn(g, it) }
            if (g.job != null) d.gestureJob[g.name]?.let { s ->
                GestureJob.entries.firstOrNull { it.name == s }?.let { if (it != Gestures.job(g)) Gestures.setJob(g, it) }
            }
        }
        d.panels?.let { if (it != Panels.level) Panels.set(context, it) }
        d.talk?.let { if (it != Gestures.talk) Gestures.useTalk(it) }
        d.wake?.let { if (it != Gestures.wake) Gestures.useWake(it) }
        for (item in TICKABLE) d.ticks[item.name]?.let { Setup.setTicked(context, item, it) }
    }

    /** "FROM 20 NOV" (or "FROM FILE" if the file has no date). */
    fun fromTag(d: Data): String =
        if (d.savedAt <= 0L) "FROM FILE"
        else "FROM " + DateTimeFormatter.ofPattern("d MMM", Locale.ENGLISH)
            .format(Instant.ofEpochMilli(d.savedAt).atZone(ZoneId.systemDefault())).uppercase()

    /** Whole days since it was saved (0 = today; null = unknown). */
    fun ageDays(d: Data): Long? =
        if (d.savedAt <= 0L) null
        else ChronoUnit.DAYS.between(Instant.ofEpochMilli(d.savedAt).atZone(ZoneId.systemDefault()).toLocalDate(), LocalDate.now())
}
