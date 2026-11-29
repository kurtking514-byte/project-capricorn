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
 * 6.2 push-to-talk + 6.3 "Hey Capri" (designed in preview/talk-lab.html and preview/wake-lab.html).
 * One mic loop (16 kHz mono into Vosk) does three jobs:
 * - waiting for her name: the wake word is on and the home screen is showing ([waitForName]). A tiny
 *   recognizer that only knows "hey capri" checks the mic; everything else is thrown away at once.
 *   Hearing her name starts a hands-free listen.
 * - push: you hold her ([start]) and let go ([stop]) = sent. Slide far off her first = cancelled.
 * - hands-free (after her name): 1.2 s with no new words after you spoke = sent, nothing said for
 *   4 s = she gives up, 8 s at most.
 * The words so far are in [words] (typed live into the chatbox), the loudness in [level] (her level
 * blocks). The model is loaded while home is showing ([warm]) and freed when you leave ([sleep]).
 */
object Talk {
    private const val RATE = 16_000
    private const val MAX_MS = 20_000L                 // a hold longer than this ends by itself
    private const val QUIET_MS = 1_200L                // hands-free: no new words this long after you spoke = sent
    private const val GIVE_UP_MS = 4_000L              // hands-free: nothing said this long after her name = she gives up
    private const val HANDS_FREE_MAX_MS = 8_000L
    private const val NAME = "hey capri"
    private const val NAME_GRAMMAR = "[\"hey capri\", \"[unk]\"]"   // "capri" is in the small model's word list

    /** Recording words now (finger on her, or after her name): she stares, level blocks. */
    var listening by mutableStateOf(false)
        private set
    /** Recording, or working out the last words: the chatbox shows [words]. */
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
    /** 6.3: the mic is open, waiting for her name (the square by the clock). */
    var waiting by mutableStateOf(false)
        private set
    /** 6.3: this listen started with her name (hands-free), not a hold. */
    var handsFree by mutableStateOf(false)
        private set
    /** 6.3: uptime she last heard her name (she double-blinks). */
    var wokeAt by mutableLongStateOf(0L)
        private set

    /** Set on each touch of her; true once that touch started talking (so it isn't also a swipe). */
    @Volatile var usedThisPress = false

    /** Set by the home screen: what you said (blank = nothing heard), cancelled, and whether it was hands-free. Main thread. */
    var onText: ((text: String, cancelled: Boolean, handsFree: Boolean) -> Unit)? = null
    /** 6.3: she heard her name. Main thread. */
    var onWake: (() -> Unit)? = null

    /** One thing you say: a hold, or what follows her name. */
    private class Utterance(val push: Boolean) {
        @Volatile var ending = false
        @Volatile var cancelled = false
        var recog: org.vosk.Recognizer? = null
        val early = ArrayList<ShortArray>()           // audio from before the model finished loading
        val done = StringBuilder()                    // finished pieces (Vosk splits at pauses)
        val startedAt = SystemClock.uptimeMillis()
        var lastText = ""
        var changedAt = 0L                            // when the words last changed (0 = nothing said yet)
    }

    private val main = Handler(Looper.getMainLooper())
    private val lock = Object()
    @Volatile private var model: org.vosk.Model? = null
    @Volatile private var loading = false
    @Volatile private var wantModel = false
    @Volatile private var wantName = false
    @Volatile private var looping = false
    @Volatile private var utt: Utterance? = null

    fun micAllowed(context: Context) =
        ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED

    /** Loads the model in the background (takes a second or two), if it's downloaded and not loaded yet. */
    fun warm(context: Context) {
        wantModel = true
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
            synchronized(lock) {
                loading = false
                if (wantModel) model = m else m?.close()
            }
        }
    }

    /** 6.3: the home screen says whether to wait for her name (wake word on, home showing, nothing over it). */
    fun waitForName(context: Context, on: Boolean) {
        val ok = on && micAllowed(context) && VoiceModel.isReady(context)
        if (ok) warm(context)
        synchronized(lock) {
            wantName = ok
            if (ok) startLoop()
        }
        waiting = ok
        if (!ok) utt?.let { if (!it.push) stop(cancel = true) }   // covered up mid-sentence: drop it
    }

    /** Leaving home: stop listening (cancelled) and free the model. */
    fun sleep() {
        synchronized(lock) { wantName = false; wantModel = false }
        waiting = false
        if (utt != null) stop(cancel = true)
        thread(name = "capri-voice-free") {
            var n = 0
            while (looping && n++ < 150) Thread.sleep(20)     // let the mic loop finish first
            synchronized(lock) {
                if (!looping && !wantModel) { model?.close(); model = null }
            }
        }
    }

    /** Finger held on her long enough: start recording. Mic permission and the model are checked by the caller. */
    fun start(context: Context) {
        if (utt != null) return
        warm(context)
        val u = Utterance(push = true)
        synchronized(lock) {
            if (utt != null) return
            utt = u
            startLoop()
        }
        usedThisPress = true
        cancelArmed = false
        handsFree = false
        listening = true
        live = true
        words = ""
        level = 0f
        main.postDelayed(maxCut, MAX_MS)
    }

    private val maxCut = Runnable { if (utt?.push == true) stop(cancel = false) }

    /** Let go (or tapped her while she listens): stop and send. [cancel] = forget it. */
    fun stop(cancel: Boolean) {
        val u = utt ?: return
        if (u.ending) return
        u.cancelled = cancel || (u.push && cancelArmed)
        u.ending = true
        listening = false
        level = 0f
        main.removeCallbacks(maxCut)
    }

    // ---------------- the mic loop ----------------

    /** Call with [lock] held. */
    private fun startLoop() {
        if (looping) return
        looping = true
        thread(name = "capri-voice-mic") { loop() }
    }

    private fun loop() {
        while (true) {
            val ok = runMic()
            var again = false
            synchronized(lock) {
                if (!ok) wantName = false                       // no mic: stop trying until home asks again
                again = ok && (utt != null || wantName)
                if (!again) looping = false
            }
            if (!ok) main.post { waiting = false }
            if (!again) return
        }
    }

    /** Records until nothing needs the mic any more. False = the mic couldn't be opened or died. */
    @SuppressLint("MissingPermission")
    private fun runMic(): Boolean {
        val minBuf = AudioRecord.getMinBufferSize(RATE, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT)
        val rec = try {
            AudioRecord(MediaRecorder.AudioSource.VOICE_RECOGNITION, RATE, AudioFormat.CHANNEL_IN_MONO,
                AudioFormat.ENCODING_PCM_16BIT, maxOf(minBuf, RATE / 2))
        } catch (e: Exception) {
            null
        }
        if (rec == null || rec.state != AudioRecord.STATE_INITIALIZED) {
            rec?.release()
            utt?.let { endUtterance(it) }                       // a hold with no mic: "didn't catch that"
            return false
        }
        var nameRecog: org.vosk.Recognizer? = null
        var nameHits = 0
        var errors = 0
        var ok = true
        val buf = ShortArray(RATE / 10)                         // 100 ms
        try {
            rec.startRecording()
            while (true) {
                val u = utt
                if (u == null && !wantName) break
                val n = rec.read(buf, 0, buf.size)
                if (n <= 0) {
                    if (n < 0 && ++errors > 10) { ok = false; break }   // the mic was taken away
                    continue
                }
                errors = 0
                if (u != null) {
                    var sum = 0.0
                    for (i in 0 until n) sum += buf[i] * buf[i].toDouble()
                    val lv = (sqrt(sum / n) / 32768.0 * 9).toFloat().coerceIn(0f, 1f)
                    main.post { if (listening) level = lv }
                    if (!u.ending) feed(u, buf, n)
                    if (!u.push && !u.ending && handsFreeDone(u)) {
                        u.ending = true
                        main.post { if (utt === u) { listening = false; level = 0f } }
                    }
                    if (u.ending) {
                        endUtterance(u)
                        nameRecog?.reset()
                        nameHits = 0
                    }
                    continue
                }
                // waiting for her name
                val m = model ?: continue                         // still loading
                val r = nameRecog ?: (try { org.vosk.Recognizer(m, RATE.toFloat(), NAME_GRAMMAR) } catch (e: Throwable) { null })
                    ?.also { nameRecog = it } ?: continue
                val final = r.acceptWaveForm(buf, n)
                val heard = if (final) text(r.result, "text") else text(r.partialResult, "partial")
                nameHits = if (NAME in heard) nameHits + 1 else 0
                if ((final && NAME in heard) || nameHits >= 2) {    // twice in a row = not a flicker
                    nameHits = 0
                    r.reset()
                    heardName()
                }
            }
        } catch (e: Throwable) {
            ok = false                                          // Vosk failed: whatever was heard so far still counts
        } finally {
            try { rec.stop() } catch (_: Exception) { }
            rec.release()
            nameRecog?.close()
        }
        utt?.let { endUtterance(it) }
        return ok
    }

    /** Her name: a hands-free listen starts right away (the rest of the sentence is the command). */
    private fun heardName() {
        val u = Utterance(push = false)
        synchronized(lock) {
            if (utt != null) return
            utt = u
        }
        main.post {
            if (utt !== u) return@post
            handsFree = true
            listening = true
            live = true
            words = ""
            level = 0f
            wokeAt = SystemClock.uptimeMillis()
            onWake?.invoke()
        }
    }

    private fun handsFreeDone(u: Utterance): Boolean {
        val now = SystemClock.uptimeMillis()
        return when {
            u.changedAt > 0L -> now - u.changedAt >= QUIET_MS || now - u.startedAt >= HANDS_FREE_MAX_MS
            else -> now - u.startedAt >= GIVE_UP_MS
        }
    }

    private fun feed(u: Utterance, data: ShortArray, n: Int) {
        var r = u.recog
        if (r == null) {
            val m = model
            if (m == null) { u.early += data.copyOf(n); return }
            r = org.vosk.Recognizer(m, RATE.toFloat())
            u.recog = r
            for (w in u.early) feedOne(u, r, w, w.size)
            u.early.clear()
        }
        feedOne(u, r, data, n)
    }

    private fun feedOne(u: Utterance, r: org.vosk.Recognizer, data: ShortArray, n: Int) {
        if (r.acceptWaveForm(data, n)) add(u.done, text(r.result, "text"))
        val now = join(u.done.toString(), text(r.partialResult, "partial"))
        if (now != u.lastText) {
            u.lastText = now
            if (now.isNotBlank()) u.changedAt = SystemClock.uptimeMillis()
            post(u, now)
        }
    }

    /** Works out the last words and hands them over. Loop thread. */
    private fun endUtterance(u: Utterance) {
        synchronized(lock) { if (utt === u) utt = null }
        if (u.cancelled) { u.recog?.close(); finish(u, "", cancelled = true); return }
        // let go before the model was ready: give it up to 3 s, then work through the saved audio
        if (u.recog == null && u.early.isNotEmpty()) {
            var t = 0
            while (model == null && loading && t++ < 150) Thread.sleep(20)
            val m = model
            if (m != null) {
                u.recog = try { org.vosk.Recognizer(m, RATE.toFloat()) } catch (e: Throwable) { null }
                u.recog?.let { r -> for (w in u.early) if (r.acceptWaveForm(w, w.size)) add(u.done, text(r.result, "text")) }
            }
        }
        val last = try { u.recog?.finalResult?.let { text(it, "text") } ?: "" } catch (e: Throwable) { "" }
        u.recog?.close()
        finish(u, join(u.done.toString(), last), cancelled = false)
    }

    private fun finish(u: Utterance, text: String, cancelled: Boolean) = main.post {
        if (utt == null) {
            live = false
            listening = false
            words = ""
            level = 0f
            handsFree = false
        }
        // after her name the recognizer sometimes still catches its tail: "capri call mom" = "call mom"
        val clean = if (u.push) text.trim() else text.trim().removePrefix(NAME).trim().removePrefix("capri").trim()
        onText?.invoke(clean, cancelled, !u.push)
    }

    private fun post(u: Utterance, s: String) = main.post {
        if (utt !== u || !live) return@post
        val clean = s.trim()
        if (clean.isNotEmpty() && clean.split(' ').size > words.split(' ').count { it.isNotBlank() }) wordAt = SystemClock.uptimeMillis()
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
