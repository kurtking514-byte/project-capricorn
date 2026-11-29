package io.github.kurtking514_byte.capricorn.capri

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.SystemClock
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.net.UnknownHostException
import java.util.zip.ZipInputStream
import kotlin.coroutines.coroutineContext

/**
 * 6.1: Capri's offline voice model (Vosk "small US English", designed in preview/voice-lab.html).
 * Downloaded once when you ask (setup screen VOICE row, or chat "voice"), unpacked into the app's own
 * files, then checked by loading it with Vosk once. On mobile data she asks first.
 * Nothing listens yet: push-to-talk is step 6.2.
 */
object VoiceModel {
    enum class State { NONE, ASKING, DOWNLOADING, UNPACKING, READY, ERROR }
    enum class Fail { NO_INTERNET, BROKE, NO_SPACE }
    enum class Net { UNMETERED, METERED, NONE }

    /** What a "voice" request did, so she can say the right line. */
    enum class Ask { ALREADY, BUSY, NO_INTERNET, ASK_DATA, STARTED, UNSUPPORTED }   // UNSUPPORTED: 7.1 brain only

    const val NAME = "vosk-model-small-en-us-0.15"
    const val SIZE_MB = 40
    private const val URL_ZIP = "https://alphacephei.com/vosk/models/$NAME.zip"
    private const val EXPECTED_BYTES = 41_205_931L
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

    /** Where the unpacked model lives (6.2 loads it from here). */
    fun dir(context: Context) = File(context.filesDir, "vosk/en-us")

    fun isReady(context: Context) = File(dir(context), MARK).exists()

    fun init(context: Context) {
        if (state == State.NONE && isReady(context)) set(State.READY)
    }

    private fun set(s: State) {
        state = s
        changedAt = SystemClock.uptimeMillis()
    }

    fun net(context: Context): Net {
        val cm = context.getSystemService(ConnectivityManager::class.java) ?: return Net.NONE
        val caps = cm.getNetworkCapabilities(cm.activeNetwork) ?: return Net.NONE
        if (!caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)) return Net.NONE
        return if (caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_METERED)) Net.UNMETERED else Net.METERED
    }

    /**
     * Chat "voice" or the setup row. On mobile data the first request only asks ([Ask.ASK_DATA]);
     * [dataOk] = you already said yes (setup chip SURE? tapped / DOWNLOAD on the panel).
     */
    fun request(context: Context, dataOk: Boolean = false): Ask {
        init(context)
        when (state) {
            State.READY -> return Ask.ALREADY
            State.DOWNLOADING, State.UNPACKING -> return Ask.BUSY
            else -> Unit
        }
        when (net(context)) {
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

    private fun start(app: Context) {
        fail = null
        got = 0L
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
            } catch (e: Throwable) {               // IOException, or Vosk couldn't load it
                Fail.BROKE
            }
            if (result != null) cleanUp(app)
            withContext(Dispatchers.Main) {
                fail = result
                set(if (result == null) State.READY else State.ERROR)
                onDone?.invoke(result == null)
            }
        }
    }

    private class NoSpace : IOException()

    private suspend fun download(app: Context) {
        val zip = File(app.cacheDir, "$NAME.zip")
        zip.delete()
        val conn = (URL(URL_ZIP).openConnection() as HttpURLConnection).apply {
            connectTimeout = 15_000
            readTimeout = 30_000
            instanceFollowRedirects = true
        }
        try {
            if (conn.responseCode != HttpURLConnection.HTTP_OK) throw IOException("HTTP ${conn.responseCode}")
            val len = conn.contentLengthLong
            if (len > 0) total = len
            // the zip, plus the unpacked model (about twice the zip) while both exist
            if (app.filesDir.usableSpace < total * 3) throw NoSpace()
            conn.inputStream.use { input ->
                zip.outputStream().use { out ->
                    val buf = ByteArray(64 * 1024)
                    var n = 0L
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
        if (zip.length() != total) throw IOException("short download")

        withContext(Dispatchers.Main) { set(State.UNPACKING) }
        val base = File(app.filesDir, "vosk").apply { mkdirs() }
        val tmp = File(base, "tmp")
        tmp.deleteRecursively()
        tmp.mkdirs()
        unzip(zip, tmp)
        zip.delete()
        val inner = File(tmp, NAME).takeIf { it.isDirectory } ?: tmp

        // does Vosk actually load it? (also proves the native library works on this phone)
        org.vosk.LibVosk.setLogLevel(org.vosk.LogLevel.WARNINGS)
        org.vosk.Model(inner.absolutePath).close()

        val dest = dir(app)
        dest.deleteRecursively()
        dest.parentFile?.mkdirs()
        if (!inner.renameTo(dest)) throw IOException("couldn't move the model")
        tmp.deleteRecursively()
        File(dest, MARK).writeText(NAME)
    }

    /** Unpacks [zip] into [into]; refuses entries that would land outside it. */
    private fun unzip(zip: File, into: File) {
        val root = into.canonicalPath + File.separator
        ZipInputStream(zip.inputStream().buffered()).use { z ->
            while (true) {
                val e = z.nextEntry ?: break
                val f = File(into, e.name)
                if (!f.canonicalPath.startsWith(root)) throw IOException("bad zip entry")
                if (e.isDirectory) f.mkdirs()
                else {
                    f.parentFile?.mkdirs()
                    f.outputStream().use { z.copyTo(it) }
                }
            }
        }
    }

    private fun cleanUp(app: Context) {
        File(app.cacheDir, "$NAME.zip").delete()
        File(app.filesDir, "vosk/tmp").deleteRecursively()
    }
}
