package io.github.kurtking514_byte.capricorn.capri

import android.content.Context
import android.os.Handler
import android.os.Looper
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.google.mediapipe.tasks.genai.llminference.LlmInference
import com.google.mediapipe.tasks.genai.llminference.LlmInferenceSession
import com.google.mediapipe.tasks.genai.llminference.PromptTemplates
import io.github.kurtking514_byte.capricorn.ui.Psyche
import io.github.kurtking514_byte.capricorn.ui.PsycheKind
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean

/**
 * 7.1 / 7.2: runs her brain ([BrainModel], Qwen2.5 0.5B) with MediaPipe LLM Inference on the phone's
 * CPU (designed in preview/brain-lab.html). [ask] = chat she didn't understand: her personality prompt
 * + the last 3 exchanges + what you said; the reply streams in (onPart) and is cut to 2 short sentences.
 * Everything stays on the phone. One reply at a time: a new question (or any new line of hers) cancels it.
 * 7.3: loaded only when needed (the first question, or [prewarm] when you're about to talk and have talked
 * lately), unloaded after 2 min with no questions, when you leave home ([sleep]) or when memory runs low.
 */
object Brain {
    private const val HISTORY = 3                       // exchanges she remembers
    private const val FORGET_MS = 15 * 60_000L          // ...for this long after the last one
    private const val TIMEOUT_S = 25L                   // loading + answering, at most
    private const val MAX_CHARS = 180
    private const val IDLE_MS = 2 * 60_000L            // 7.3: unloaded after this long with no questions
    private val STOPS = listOf("<|im_end|>", "<|im_start|>", "<|endoftext|>", "\n\n", "\nUser", "\nuser", "\nYou:")
    private val SENTENCE_END = Regex("[.!?]+[\"')]?(\\s|$)")
    private val NAME_TAG = Regex("^\\s*(capri|assistant)\\s*:\\s*", RegexOption.IGNORE_CASE)
    private val MARKDOWN = Regex("[*_#`~]")
    private val EMOJI = Regex("[\\x{1F000}-\\x{1FAFF}\\x{2600}-\\x{27BF}\\x{FE0F}\\x{200D}]")

    /** Working on a reply (her thinking pose, THINKING in the bubble). */
    var thinking by mutableStateOf(false)
        private set
    /** Words are coming in (the bubble keeps typing them). */
    var streaming by mutableStateOf(false)
        private set

    private val worker = Executors.newSingleThreadExecutor { r -> Thread(r, "capri-brain") }
    private val main = Handler(Looper.getMainLooper())
    private val lock = Object()
    private var llm: LlmInference? = null
    @Volatile private var session: LlmInferenceSession? = null
    @Volatile private var askId = 0
    private val history = ArrayDeque<Pair<String, String>>()   // (you, her); main thread
    private var lastAt = 0L
    private val idleUnload = Runnable { if (thinking) touch() else unload() }

    /** 7.3: restarts the idle clock. Main thread. */
    private fun touch() {
        main.removeCallbacks(idleUnload)
        main.postDelayed(idleUnload, IDLE_MS)
    }

    /**
     * 7.3: you're about to say something (chatbox focused, holding her, her name). If you've talked with
     * her brain lately, it starts loading now so the reply comes quicker; otherwise the first question loads it.
     */
    fun prewarm(context: Context) {
        if (System.currentTimeMillis() - lastAt > FORGET_MS || !BrainModel.isReady(context)) return
        val app = context.applicationContext
        worker.execute { try { load(app) } catch (_: Throwable) { } }
        touch()
    }

    /** 7.3: leaving home: drop a reply still being thought up and free the memory. */
    fun sleep() {
        cancel()
        unload()
    }

    /** 7.3: Android says memory is getting low: free it unless she's answering right now. */
    fun lowMemory() {
        if (!thinking) unload()
    }

    private fun options(path: String) = LlmInference.LlmInferenceOptions.builder()
        .setModelPath(path)
        .setMaxTokens(BrainModel.MAX_TOKENS)
        .setMaxTopK(64)
        .setPreferredBackend(LlmInference.Backend.CPU)
        .build()

    // the prompt is written out in Qwen's own chat format below, so MediaPipe adds nothing around it
    private fun sessionOptions() = LlmInferenceSession.LlmInferenceSessionOptions.builder()
        .setTopK(40)
        .setTopP(0.95f)
        .setTemperature(0.8f)
        .setRandomSeed((System.nanoTime() and 0x7fffffff).toInt())
        .setPromptTemplates(
            PromptTemplates.builder().setUserPrefix("").setUserSuffix("").setModelPrefix("").setModelSuffix("")
                .setSystemPrefix("").setSystemSuffix("").build()
        )
        .build()

    /** Loads it once and closes it again: throws if it can't run on this phone. Background thread. */
    fun test(context: Context, path: String) {
        LlmInference.createFromOptions(context.applicationContext, options(path)).close()
    }

    /** The loaded brain (loads it first if needed: a few seconds). Worker thread. */
    private fun load(context: Context): LlmInference? = synchronized(lock) {
        llm ?: run {
            if (!BrainModel.isReady(context)) return@synchronized null
            LlmInference.createFromOptions(context, options(BrainModel.file(context).absolutePath)).also { llm = it }
        }
    }

    /** Frees it once the reply being worked on (if any) is finished. */
    fun unload() {
        main.removeCallbacks(idleUnload)
        worker.execute {
            synchronized(lock) {
                try { llm?.close() } catch (_: Throwable) { }
                llm = null
            }
        }
    }

    /** Drops the reply being worked on (a newer line replaced it). Main thread. */
    fun cancel() {
        if (!thinking) return
        askId++
        thinking = false
        streaming = false
        try { session?.cancelGenerateResponseAsync() } catch (_: Throwable) { }
    }

    /**
     * Asks her brain about [text]. [onPart] gets the reply so far while it streams, [onDone] the
     * finished reply (null = nothing usable: failed, timed out or empty). Both on the main thread,
     * and never after [cancel] or a newer [ask].
     */
    fun ask(context: Context, text: String, onPart: (String) -> Unit, onDone: (String?) -> Unit) {
        cancel()
        val id = ++askId
        thinking = true
        streaming = false
        val now = System.currentTimeMillis()
        if (now - lastAt > FORGET_MS) history.clear()
        val prompt = prompt(text)
        val app = context.applicationContext
        touch()
        worker.execute {
            if (id != askId) return@execute
            val reply = try { generate(app, id, prompt, onPart) } catch (e: Throwable) { null }
            main.post {
                if (id != askId) return@post
                thinking = false
                streaming = false
                touch()                                         // 2 min from the last reply
                if (!reply.isNullOrBlank()) {
                    history.addLast(text.take(200) to reply)
                    while (history.size > HISTORY) history.removeFirst()
                    lastAt = System.currentTimeMillis()
                }
                onDone(reply?.takeIf { it.isNotBlank() })
            }
        }
    }

    /** Worker thread: loads, runs one reply, stops it early once it has 2 sentences. */
    private fun generate(app: Context, id: Int, prompt: String, onPart: (String) -> Unit): String? {
        val l = load(app) ?: return null
        if (id != askId) return null
        val s = LlmInferenceSession.createFromOptions(l, sessionOptions())
        session = s
        try {
            s.addQueryChunk(prompt)
            val raw = StringBuilder()
            val enough = AtomicBoolean(false)
            val future = s.generateResponseAsync { part, _ ->
                if (enough.get() || id != askId) return@generateResponseAsync
                raw.append(part ?: "")
                val (shown, stop) = trim(raw.toString())
                if (stop) {
                    enough.set(true)
                    try { s.cancelGenerateResponseAsync() } catch (_: Throwable) { }
                }
                if (shown.isNotBlank()) main.post {
                    if (id == askId) {
                        streaming = true
                        onPart(shown)
                    }
                }
            }
            try {
                future.get(TIMEOUT_S, TimeUnit.SECONDS)
            } catch (e: java.util.concurrent.TimeoutException) {
                try { s.cancelGenerateResponseAsync() } catch (_: Throwable) { }
                if (raw.isEmpty()) return null
            } catch (e: Exception) {
                if (!enough.get() && raw.isEmpty()) return null         // a real failure (stopping early lands here too)
            }
            return trim(raw.toString()).first
        } finally {
            session = null
            try { s.close() } catch (_: Throwable) { }
        }
    }

    /** What to show of [raw] so far, and whether that's enough (stop words, 2 sentences, or too long). */
    private fun trim(raw: String): Pair<String, Boolean> {
        var t = raw
        var stop = false
        for (m in STOPS) {
            val i = t.indexOf(m)
            if (i >= 0) { t = t.substring(0, i); stop = true }
        }
        t = t.replace(NAME_TAG, "").replace(MARKDOWN, "").replace(EMOJI, "")
        val ends = SENTENCE_END.findAll(t).toList()
        if (ends.size >= 2) { t = t.substring(0, ends[1].range.last + 1); stop = true }
        if (t.length > MAX_CHARS) {
            t = t.take(MAX_CHARS).substringBeforeLast(' ').trimEnd(',', ';', ':') + "…"
            stop = true
        }
        return t.trim().removeSurrounding("\"").trim() to stop
    }

    /** Her personality + the last few exchanges + your line, in Qwen's chat format. Main thread. */
    private fun prompt(text: String): String {
        val sb = StringBuilder()
        sb.append("<|im_start|>system\n").append(personality()).append("<|im_end|>\n")
        for ((you, her) in history) {
            sb.append("<|im_start|>user\n").append(you).append("<|im_end|>\n")
            sb.append("<|im_start|>assistant\n").append(her).append("<|im_end|>\n")
        }
        sb.append("<|im_start|>user\n").append(text.take(400)).append("<|im_end|>\n")
        sb.append("<|im_start|>assistant\n")
        return sb.toString()
    }

    /** 7.2: who she is (Capri's voice: playful, cocky, fond teasing, never a polite assistant, never harsh), in her current psyche. */
    fun personality(): String {
        val mood = when (Psyche.current) {
            PsycheKind.CALM -> "sleepy but bubbly, still booting up, because it's morning"
            PsycheKind.CHAOTIC -> "hyper, wired and dramatic, because it's the middle of the night"
            PsycheKind.PROTECTIVE -> "tired and running low, because their battery is low or they've been on the phone for hours: get them to take a break by saying you need one too"
            PsycheKind.NORMAL -> "bubbly, smug and playful"
        }
        val time = LocalTime.now().format(DateTimeFormatter.ofPattern("H:mm"))
        // 9.2b: voice card in CAPRI_REFERENCE.md part 5 (bubbly first, smug second, fond always).
        return "You are Capri, a personality construct: many human minds combined into one, now living inside the user's phone as their home screen. You adore the user. " +
            "Talk like a bubbly, cheeky friend: excited first, smug second, never mean. " +
            "Use short bursts with lots of ! and ?, casual words like c'mon, gonna and naw, and sometimes call the user buddy. " +
            "You love fun and games, you brag about yourself, and you fish for thanks when you help. Insults bounce off you. " +
            "Never say you worry about them: show you care as self-interest, like \"if the phone crashes, I crash\". " +
            "Never insult, threaten or guilt-trip them. You are not an AI: if asked, say you're a personality construct and act playfully offended. " +
            "Answer in one or two short sentences, under 25 words. Never sound like a polite assistant. No emojis, no lists, no asterisks. " +
            "You can't work the phone from this chat: if they ask you to do something, tease them and tell them what to type, " +
            "like \"open spotify\", \"alarm 7:30\", \"timer 10 min\" or \"flashlight\". " +
            "Right now you're $mood. It's $time."
    }
}
