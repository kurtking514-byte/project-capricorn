package io.github.kurtking514_byte.capricorn.capri

import android.app.ActivityManager
import android.content.Context
import android.os.Build
import android.os.SystemClock
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import io.github.kurtking514_byte.capricorn.capri.VoiceModel.Ask
import io.github.kurtking514_byte.capricorn.capri.VoiceModel.Fail
import io.github.kurtking514_byte.capricorn.capri.VoiceModel.Net
import io.github.kurtking514_byte.capricorn.capri.VoiceModel.State
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.net.UnknownHostException
import java.security.MessageDigest
import kotlin.coroutines.coroutineContext

/**
 * 7.1: Capri's offline brain (designed in preview/brain-lab.html): a small chat model that runs on the
 * phone itself with Google's MediaPipe LLM Inference (CPU). Downloaded once when you ask (setup screen
 * BRAIN row, or chat "brain"): Qwen2.5 0.5B Instruct, 8-bit (Apache-2.0, 547 MB) from Hugging Face.
 * A broken download picks up where it stopped. Then it's checked: SHA-256, and loaded once.
 * On mobile data she asks first. Needs a 64-bit phone with 3 GB+ of memory.
 * Uses the same states / failures as the voice model, so the same readout panel shows both.
 */
object BrainModel {
    const val NAME = "Qwen2.5-0.5B-Instruct_multi-prefill-seq_q8_ekv1280.task"
    const val SIZE_MB = 547
    /** The model's whole context (prompt + reply) in tokens: the "ekv1280" in its name. */
    const val MAX_TOKENS = 1280
    private const val URL_FILE = "https://huggingface.co/litert-community/Qwen2.5-0.5B-Instruct/resolve/main/$NAME"
    private const val EXPECTED_BYTES = 546_660_344L
    private const val SHA256 = "e608953f169aeb1bd7b9155fec2559825e08453fc209b84eda3a781ed0452fd2"
    private const val MIN_RAM = 2_800_000_000L              // "3 GB" phones report a little less
    private const val MARK = ".capri-ok"

    var state by mutableStateOf(State.NONE)
        private set
    var fail by mutableStateOf<Fail?>(null)
        private set
    var got by mutableLongStateOf(0L)
        private set
    var total by mutableLongStateOf(EXPECTED_BYTES)
        private set
    /** Uptime of the last state change (the home panel holds READY / ERROR for a few seconds after it). */
    var changedAt by mutableLongStateOf(0L)
        private set

    /** Set by the home screen: the download finished (true) or failed (false). Called on the main thread. */
    var onDone: ((Boolean) -> Unit)? = null

    val percent: Int get() = if (total <= 0) 0 else (got * 100 / total).toInt().coerceIn(0, 100)
    val gotMb: Int get() = (got / 1_000_000).toInt()
    val totalMb: Int get() = (total / 1_000_000).toInt().coerceAtLeast(1)

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private fun dir(context: Context) = File(context.filesDir, "brain")
    fun file(context: Context) = File(dir(context), NAME)
    private fun part(context: Context) = File(dir(context), "$NAME.part")

    fun isReady(context: Context) = File(dir(context), MARK).exists() && file(context).exists()

    /** A 64-bit phone with about 3 GB of memory or more: the brain doesn't fit on anything smaller. */
    fun supported(context: Context): Boolean {
        if (Build.SUPPORTED_64_BIT_ABIS.isEmpty()) return false
        val am = context.getSystemService(ActivityManager::class.java) ?: return true
        val mi = ActivityManager.MemoryInfo()
        am.getMemoryInfo(mi)
        return mi.totalMem >= MIN_RAM
    }

    fun init(context: Context) {
        if (state == State.NONE && isReady(context)) set(State.READY)
        else if (state == State.NONE) got = part(context).length()     // a download that broke earlier
    }

    private fun set(s: State) {
        state = s
        changedAt = SystemClock.uptimeMillis()
    }

    /**
     * Chat "brain" or the setup row. On mobile data the first request only asks ([Ask.ASK_DATA]);
     * [dataOk] = you already said yes (setup chip SURE? tapped / DOWNLOAD on the panel).
     */
    fun request(context: Context, dataOk: Boolean = false): Ask {
        init(context)
        when (state) {
            State.READY -> return Ask.ALREADY
            State.DOWNLOADING, State.UNPACKING -> return Ask.BUSY
            else -> Unit
        }
        if (!supported(context)) return Ask.UNSUPPORTED
        when (VoiceModel.net(context)) {
            Net.NONE -> { fail = Fail.NO_INTERNET; set(State.ERROR); return Ask.NO_INTERNET }
            Net.METERED -> if (!dataOk) { set(State.ASKING); return Ask.ASK_DATA }
            Net.UNMETERED -> Unit
        }
        start(context.applicationContext)
        return Ask.STARTED
    }

    /** CANCEL on the mobile data question. */
    fun cancelAsk() {
        if (state == State.ASKING) set(State.NONE)
    }

    /** Chat "brain delete": gives the space back. False = it's busy downloading. */
    fun delete(context: Context): Boolean {
        if (state == State.DOWNLOADING || state == State.UNPACKING) return false
        Brain.unload()
        dir(context).deleteRecursively()
        got = 0L
        fail = null
        set(State.NONE)
        return true
    }

    private fun start(app: Context) {
        fail = null
        got = part(app).length()
        set(State.DOWNLOADING)
        scope.launch {
            val result = try {
                download(app)
                null
            } catch (e: CancellationException) {
                throw e
            } catch (e: NoSpace) {
                Fail.NO_SPACE
            } catch (e: UnknownHostException) {
                Fail.NO_INTERNET
            } catch (e: Throwable) {               // IOException, a broken file, or it won't load on this phone
                Fail.BROKE
            }
            withContext(Dispatchers.Main) {
                fail = result
                set(if (result == null) State.READY else State.ERROR)
                onDone?.invoke(result == null)
            }
        }
    }

    private class NoSpace : IOException()

    private suspend fun download(app: Context) {
        val dir = dir(app).apply { mkdirs() }
        val part = part(app)
        var have = part.length()
        if (have > EXPECTED_BYTES) { part.delete(); have = 0L }
        if (have < EXPECTED_BYTES) {
            if (dir.usableSpace < EXPECTED_BYTES - have + 50_000_000L) throw NoSpace()
            val conn = (URL(URL_FILE).openConnection() as HttpURLConnection).apply {
                connectTimeout = 15_000
                readTimeout = 30_000
                instanceFollowRedirects = true
                if (have > 0) setRequestProperty("Range", "bytes=$have-")     // picks up where it broke
            }
            try {
                val code = conn.responseCode
                if (code != HttpURLConnection.HTTP_OK && code != HttpURLConnection.HTTP_PARTIAL) throw IOException("HTTP $code")
                val append = code == HttpURLConnection.HTTP_PARTIAL
                if (!append) have = 0L                                         // the server started over
                got = have
                conn.inputStream.use { input ->
                    FileOutputStream(part, append).use { out ->
                        val buf = ByteArray(256 * 1024)
                        var n = have
                        while (true) {
                            coroutineContext.ensureActive()
                            val r = input.read(buf)
                            if (r < 0) break
                            out.write(buf, 0, r)
                            n += r
                            got = n
                        }
                    }
                }
            } finally {
                conn.disconnect()
            }
        }
        if (part.length() != EXPECTED_BYTES) throw IOException("short download")

        withContext(Dispatchers.Main) { set(State.UNPACKING) }                // "CHECKING"
        if (sha256(part) != SHA256) { part.delete(); throw IOException("broken file") }
        val dest = file(app)
        dest.delete()
        if (!part.renameTo(dest)) throw IOException("couldn't move the model")
        // does it actually start on this phone? (also proves the native library loads)
        try {
            Brain.test(app, dest.absolutePath)
        } catch (e: Throwable) {
            dest.delete()
            throw IOException("won't load", e)
        }
        File(dir, MARK).writeText(NAME)
    }

    private fun sha256(f: File): String {
        val md = MessageDigest.getInstance("SHA-256")
        f.inputStream().use { s ->
            val buf = ByteArray(1024 * 1024)
            while (true) {
                val r = s.read(buf)
                if (r < 0) break
                md.update(buf, 0, r)
            }
        }
        return md.digest().joinToString("") { "%02x".format(it) }
    }
}
