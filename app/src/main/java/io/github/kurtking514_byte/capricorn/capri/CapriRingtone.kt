package io.github.kurtking514_byte.capricorn.capri

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.media.RingtoneManager
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.os.Handler
import android.os.Looper
import android.provider.MediaStore
import android.provider.Settings
import androidx.annotation.RequiresApi
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/**
 * 9.6: Capri's call ringtone. The sound is the user's own copy of the show / game ringtone, looped to ~1 min.
 * It is copyrighted, so it lives ONLY in the git-ignored debug assets (`app/src/debug/assets/ringtone/call.mp3`):
 * never in the repo, a release or the `-Pstandin` build. Builds without it hide the switch ([available] = false).
 *
 * CAPRI copies it into the phone's Ringtones folder (MediaStore, once) and makes it the call ringtone;
 * DEFAULT puts back the ringtone you had before. Changing the ringtone needs "Modify system settings".
 * Saved in prefs "ringtone": uri (her MediaStore entry), prev (your old ringtone, "" = silent).
 */
object CapriRingtone {
    private const val ASSET = "ringtone/call.mp3"
    private const val FILE = "capri-call.mp3"
    private const val TITLE = "Capri call"
    private const val PREVIEW_MS = 2_000L

    enum class Result { ON, OFF, PERMISSION, FAILED }

    /** Is her ringtone the phone's call ringtone right now? Drives the CAPRI / DEFAULT chips. */
    var on by mutableStateOf(false)
        private set

    /** Set when she sent you to the "Modify system settings" page: what to do once you're back. */
    var pending: Boolean? = null

    fun available(context: Context): Boolean = try {
        context.assets.open(ASSET).close(); true
    } catch (e: Exception) { false }

    fun canWrite(context: Context): Boolean = Settings.System.canWrite(context)

    fun permissionIntent(context: Context) =
        Intent(Settings.ACTION_MANAGE_WRITE_SETTINGS, Uri.parse("package:${context.packageName}"))

    /** Re-reads the phone's ringtone: if you picked another one in Settings, she's off. */
    fun check(context: Context) {
        val mine = prefs(context).getString("uri", null)
        on = mine != null && same(current(context), mine)
    }

    fun enable(context: Context): Result {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return Result.FAILED
        if (!canWrite(context)) return Result.PERMISSION
        return try {
            val uri = ensureCopied(context) ?: return Result.FAILED
            val now = current(context) ?: ""
            // remember your ringtone, unless hers is already the one playing
            if (!same(now, uri.toString())) prefs(context).edit().putString("prev", now).apply()
            RingtoneManager.setActualDefaultRingtoneUri(context, RingtoneManager.TYPE_RINGTONE, uri)
            on = true
            Result.ON
        } catch (e: Exception) { Result.FAILED }
    }

    fun disable(context: Context): Result {
        check(context)
        if (!on) return Result.OFF                         // already yours: never touch it
        if (!canWrite(context)) return Result.PERMISSION
        return try {
            val p = prefs(context)
            val back: Uri? = when (val prev = p.getString("prev", null)) {
                null -> firstSystemRingtone(context)        // lost track of yours: the phone's first ringtone
                "" -> null                                  // you had none (silent)
                else -> Uri.parse(prev)
            }
            RingtoneManager.setActualDefaultRingtoneUri(context, RingtoneManager.TYPE_RINGTONE, back)
            p.edit().remove("prev").apply()
            on = false
            Result.OFF
        } catch (e: Exception) { Result.FAILED }
    }

    /** The first 2 s of her ringtone, at ringtone volume (silent / vibrate mode = no sound). */
    fun preview(context: Context) {
        val s = prefs(context).getString("uri", null) ?: return
        stopPreview()
        try {
            val mp = MediaPlayer()
            player = mp
            mp.setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_NOTIFICATION_RINGTONE)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build()
            )
            mp.setDataSource(context.applicationContext, Uri.parse(s))
            mp.setOnPreparedListener { if (player === mp) it.start() }
            mp.prepareAsync()
            Handler(Looper.getMainLooper()).postDelayed({ if (player === mp) stopPreview() }, PREVIEW_MS + 300)
        } catch (e: Exception) { stopPreview() }
    }

    private var player: MediaPlayer? = null

    private fun stopPreview() {
        player?.let { runCatching { it.stop() }; runCatching { it.release() } }
        player = null
    }

    /** Her entry in the phone's Ringtones folder: reused if it's still there, else copied in from the assets. */
    @RequiresApi(Build.VERSION_CODES.Q)
    private fun ensureCopied(context: Context): Uri? {
        val p = prefs(context)
        val r = context.contentResolver
        p.getString("uri", null)?.let { s ->
            val u = Uri.parse(s)
            val there = runCatching { r.query(u, arrayOf(MediaStore.Audio.Media._ID), null, null, null)?.use { it.moveToFirst() } }.getOrNull() == true
            if (there) return u
        }
        val values = ContentValues().apply {
            put(MediaStore.Audio.Media.DISPLAY_NAME, FILE)
            put(MediaStore.Audio.Media.TITLE, TITLE)
            put(MediaStore.Audio.Media.MIME_TYPE, "audio/mpeg")
            put(MediaStore.Audio.Media.RELATIVE_PATH, Environment.DIRECTORY_RINGTONES + "/")
            put(MediaStore.Audio.Media.IS_RINGTONE, 1)
            put(MediaStore.Audio.Media.IS_PENDING, 1)
        }
        val u = r.insert(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, values) ?: return null
        val copied = r.openOutputStream(u)?.use { out -> context.assets.open(ASSET).use { it.copyTo(out) } }
        if (copied == null) { runCatching { r.delete(u, null, null) }; return null }
        r.update(u, ContentValues().apply { put(MediaStore.Audio.Media.IS_PENDING, 0) }, null, null)
        p.edit().putString("uri", u.toString()).apply()
        return u
    }

    private fun current(context: Context): String? = try {
        RingtoneManager.getActualDefaultRingtoneUri(context, RingtoneManager.TYPE_RINGTONE)?.toString()
    } catch (e: Exception) { null }

    private fun firstSystemRingtone(context: Context): Uri? = try {
        val m = RingtoneManager(context).apply { setType(RingtoneManager.TYPE_RINGTONE) }
        if (m.cursor.moveToFirst()) m.getRingtoneUri(0) else null
    } catch (e: Exception) { null }

    /** Some phones add "?title=…" to ringtone links: compare without it. */
    private fun same(a: String?, b: String) = a != null && a.substringBefore('?') == b.substringBefore('?')

    private fun prefs(context: Context) = context.getSharedPreferences("ringtone", Context.MODE_PRIVATE)
}
