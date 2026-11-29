package io.github.kurtking514_byte.capricorn.capri

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.ContextCompat
import org.json.JSONObject
import kotlin.concurrent.thread
import kotlin.math.sqrt

/**
 * 6.2: push-to-talk (designed in preview/talk-lab.html). Hold Capri = [start]: the mic is recorded
 * (16 kHz mono) and fed to Vosk; the words so far are in [words] (typed live into the chatbox) and the
 * loudness in [level] (her level blocks). Let go = [stop]: the last words are worked out and [onText]
 * gets them, to be sent like typed chat. Slide far off her before letting go = cancelled.
 * The model is loaded in the background while home is showing with TALK on ([warm]) and freed when
 * you leave ([sleep]).
 */
object Talk {
    private const val RATE = 16_000
    private const val MAX_MS = 20_000L                 // a hold longer than this ends by itself

    /** Recording now (finger on her). */
    var listening by mutableStateOf(false)
        private set
    /** Recording, or working out the last words after you let go: the chatbox shows [words]. */
    var live by mutableStateOf(false)
        private set
    var words by mutableStateOf("")
        private set
    /** Uptime the newest word appeared (it glitches in for 83 ms). */
    var wordAt by mutableLongStateOf(0L)
        private set
    /** 0..1, how loud the mic is right now. */
    var level by mutableFloatStateOf(0f)
        private set
    /** Your finger slid far off her: letting go now cancels. */
    var cancelArmed by mutableStateOf(false)

    /** Set on each touch of her; true once that touch started talking (so it isn't also a swipe). */
    @Volatile var usedThisPress = false

    /** Set by the home screen: what you said (blank = nothing heard), or cancelled. Main thread. */
    var onText: ((text: String, cancelled: Boolean) -> Unit)? = null

    private val main = Handler(Looper.getMainLooper())
    private val lock = Object()
    @Volatile private var model: org.vosk.Model? = null
    @Volatile private var loading = false
    @Volatile private var running = false
    @Volatile private var cancelled = false
    private var startedAt = 0L

    fun micAllowed(context: Context) =
        ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED

    /** Loads the model in the background (takes a second or two), if it's downloaded and not loaded yet. */
    fun warm(context: Context) {
        if (model != null || loading || !VoiceModel.isReady(context)) return
        loading = true
        val path = VoiceModel.dir(context).absolutePath
        thread(name = "capri-voice-load") {
            val m = try {
                org.vosk.LibVosk.setLogLevel(org.vosk.LogLevel.WARNINGS)
                org.vosk.Model(path)
            } catch (e: Throwable) {
                null
            }
            synchronized(lock) { model = m; loading = false }
        }
    }

    /** Leaving home: stop listening (cancelled) and free the model. */
    fun sleep() {
        if (running) stop(cancel = true)
        thread(name = "capri-voice-free") {
            // wait for a recording that's still finishing, then free it
            var n = 0
            while (live && n++ < 50) Thread.sleep(20)
            synchronized(lock) { model?.close(); model = null }
        }
    }

    /** Finger held on her long enough: start recording. Mic permission and the model are checked by the caller. */
    @SuppressLint("MissingPermission")
    fun start(context: Context) {
        if (running) return
        warm(context)
        running = true
        usedThisPress = true
        cancelled = false
        cancelArmed = false
        listening = true
        live = true
        words = ""
        level = 0f
        startedAt = SystemClock.uptimeMillis()
        thread(name = "capri-voice-listen") { listen() }
        main.postDelayed(maxCut, MAX_MS)
    }

    private val maxCut = Runnable { if (running) stop(cancel = false) }

    /** Let go: stop and send (or cancel). */
    fun stop(cancel: Boolean) {
        if (!running) return
        cancelled = cancel || cancelArmed
        running = false
        listening = false
        level = 0f
        main.removeCallbacks(maxCut)
    }

    @SuppressLint("MissingPermission")
    private fun listen() {
        val minBuf = AudioRecord.getMinBufferSize(RATE, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT)
        val rec = try {
            AudioRecord(MediaRecorder.AudioSource.VOICE_RECOGNITION, RATE, AudioFormat.CHANNEL_IN_MONO,
                AudioFormat.ENCODING_PCM_16BIT, maxOf(minBuf, RATE / 2))
        } catch (e: Exception) {
            null
        }
        if (rec == null || rec.state != AudioRecord.STATE_INITIALIZED) {
            rec?.release()
            finish("", cancelled = false)
            return
        }
        val waiting = ArrayList<ShortArray>()             // audio from before the model finished loading
        var recog: org.vosk.Recognizer? = null
        val done = StringBuilder()                        // finished pieces (Vosk splits at pauses)
        val buf = ShortArray(RATE / 10)                   // 100 ms
        fun feed(r: org.vosk.Recognizer, data: ShortArray, n: Int) {
            if (r.acceptWaveForm(data, n)) add(done, text(r.result, "text"))
            val partial = text(r.partialResult, "partial")
            post(join(done.toString(), partial))
        }
        try {
            rec.startRecording()
            while (running) {
                val n = rec.read(buf, 0, buf.size)
                if (n <= 0) continue
                var sum = 0.0
                for (i in 0 until n) sum += buf[i] * buf[i].toDouble()
                val rms = sqrt(sum / n) / 32768.0
                val lv = (rms * 9).toFloat().coerceIn(0f, 1f)
                main.post { if (listening) level = lv }
                if (recog == null) {
                    val m = model
                    if (m == null) { waiting += buf.copyOf(n); continue }
                    recog = org.vosk.Recognizer(m, RATE.toFloat())
                    for (w in waiting) feed(recog, w, w.size)
                    waiting.clear()
                }
                feed(recog, buf, n)
            }
        } catch (e: Throwable) {
            // mic taken by another app, or Vosk failed: whatever was heard so far still counts
        } finally {
            try { rec.stop() } catch (_: Exception) { }
            rec.release()
        }
        if (cancelled) { recog?.close(); finish("", cancelled = true); return }
        // let go before the model was ready: give it up to 3 s, then work through the saved audio
        if (recog == null && waiting.isNotEmpty()) {
            var t = 0
            while (model == null && loading && t++ < 150) Thread.sleep(20)
            val m = model
            if (m != null) {
                recog = try { org.vosk.Recognizer(m, RATE.toFloat()) } catch (e: Throwable) { null }
                recog?.let { r -> for (w in waiting) if (r.acceptWaveForm(w, w.size)) add(done, text(r.result, "text")) }
            }
        }
        val last = try { recog?.finalResult?.let { text(it, "text") } ?: "" } catch (e: Throwable) { "" }
        recog?.close()
        finish(join(done.toString(), last), cancelled = false)
    }

    private fun finish(text: String, cancelled: Boolean) = main.post {
        live = false
        listening = false
        words = ""
        onText?.invoke(text.trim(), cancelled)
    }

    private fun post(s: String) = main.post {
        if (!live) return@post
        val clean = s.trim()
        if (clean.split(' ').size > words.split(' ').filter { it.isNotBlank() }.size && clean.isNotEmpty()) wordAt = SystemClock.uptimeMillis()
        words = clean
    }

    private fun text(json: String?, key: String): String = try {
        if (json == null) "" else JSONObject(json).optString(key, "")
    } catch (e: Exception) {
        ""
    }

    private fun add(sb: StringBuilder, s: String) {
        if (s.isBlank()) return
        if (sb.isNotEmpty()) sb.append(' ')
        sb.append(s.trim())
    }

    private fun join(a: String, b: String) = listOf(a, b).filter { it.isNotBlank() }.joinToString(" ")
}
