package io.github.kurtking514_byte.capricorn.ui

import android.content.ComponentName
import android.content.Context
import android.graphics.Bitmap
import android.media.MediaMetadata
import android.media.session.MediaController
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.kurtking514_byte.capricorn.overlay.CapriNotifListener
import io.github.kurtking514_byte.capricorn.ui.theme.CapriColors
import kotlinx.coroutines.delay
import kotlin.math.abs

/**
 * 5.6: what's playing right now, from Android's media sessions (needs Notification access, which the
 * listener already has). Started by [CapriNotifListener] while it's connected. Only changed on the main thread.
 */
object NowPlaying {
    class Track(
        val title: String,
        val artist: String?,
        val art: ImageBitmap?,
        val durationMs: Long,
        val pkg: String,
    )

    var track by mutableStateOf<Track?>(null); private set
    var playing by mutableStateOf(false); private set
    var pausedAt by mutableLongStateOf(0L); private set           // uptime it was paused (0 = playing / nothing)
    var changedAt by mutableLongStateOf(0L); private set          // uptime of the last track change (card glitch)

    private var posMs = 0L                                         // position at posAt
    private var posAt = 0L                                         // elapsedRealtime of posMs
    private var speed = 1f

    /** Home sets this: a new song started (true = music just started from nothing). */
    var onTrack: ((Track, first: Boolean) -> Unit)? = null

    private val main = Handler(Looper.getMainLooper())
    private var manager: MediaSessionManager? = null
    private var controller: MediaController? = null
    private var who: ComponentName? = null

    /** Paused longer than this = the card goes away. */
    const val PAUSE_HIDE_MS = 10 * 60_000L

    /** Show the card? Playing, or paused for less than 10 minutes. */
    fun visible(now: Long = SystemClock.uptimeMillis()): Boolean =
        track != null && (playing || (pausedAt != 0L && now - pausedAt < PAUSE_HIDE_MS))

    fun positionMs(): Long {
        val t = track ?: return 0L
        val p = if (playing) posMs + ((SystemClock.elapsedRealtime() - posAt) * speed).toLong() else posMs
        return if (t.durationMs > 0) p.coerceIn(0L, t.durationMs) else p.coerceAtLeast(0L)
    }

    fun start(context: Context) {
        if (manager != null) return
        val m = context.getSystemService(MediaSessionManager::class.java) ?: return
        val w = ComponentName(context, CapriNotifListener::class.java)
        try {
            m.addOnActiveSessionsChangedListener(sessionsChanged, w, main)
            manager = m
            who = w
            pickController(m.getActiveSessions(w), quiet = true)
        } catch (e: SecurityException) {
            manager = null                          // no Notification access after all
        }
    }

    fun stop() {
        try { manager?.removeOnActiveSessionsChangedListener(sessionsChanged) } catch (e: Exception) { }
        manager = null
        controller?.unregisterCallback(callback)
        controller = null
        main.post { track = null; playing = false; pausedAt = 0L }
    }

    // ---- the card's buttons ----
    fun playPause() = controller?.transportControls?.let { if (playing) it.pause() else it.play() }
    fun next() = controller?.transportControls?.skipToNext()
    fun previous() = controller?.transportControls?.skipToPrevious()

    private val sessionsChanged = MediaSessionManager.OnActiveSessionsChangedListener { list -> pickController(list, quiet = false) }

    /** The one to follow: whichever is playing, else the top one Android lists. */
    private fun pickController(list: List<MediaController>?, quiet: Boolean) {
        val all = list.orEmpty()
        val best = all.firstOrNull { isPlaying(it.playbackState) }
            ?: all.firstOrNull { it.sessionToken == controller?.sessionToken }
            ?: all.firstOrNull()
        if (best?.sessionToken != controller?.sessionToken) {
            controller?.unregisterCallback(callback)
            controller = best
            best?.registerCallback(callback, main)
        }
        update(quiet)
    }

    private val callback = object : MediaController.Callback() {
        override fun onMetadataChanged(metadata: MediaMetadata?) = update(false)
        override fun onPlaybackStateChanged(state: PlaybackState?) = update(false)
        override fun onSessionDestroyed() {
            controller?.unregisterCallback(this)
            controller = null
            val m = manager
            if (m == null) update(false)
            else try { pickController(m.getActiveSessions(who), false) } catch (e: Exception) { update(false) }
        }
    }

    private fun isPlaying(s: PlaybackState?) = s != null &&
        (s.state == PlaybackState.STATE_PLAYING || s.state == PlaybackState.STATE_BUFFERING ||
            s.state == PlaybackState.STATE_FAST_FORWARDING || s.state == PlaybackState.STATE_REWINDING)

    private fun update(quiet: Boolean) {
        val c = controller
        val md = c?.metadata
        val st = c?.playbackState
        val title = md?.getString(MediaMetadata.METADATA_KEY_TITLE)?.takeIf { it.isNotBlank() }
            ?: md?.getString(MediaMetadata.METADATA_KEY_DISPLAY_TITLE)?.takeIf { it.isNotBlank() }
        if (c == null || md == null || st == null || title == null ||
            st.state == PlaybackState.STATE_STOPPED || st.state == PlaybackState.STATE_NONE || st.state == PlaybackState.STATE_ERROR
        ) {
            track = null; playing = false; pausedAt = 0L
            return
        }
        val artist = (md.getString(MediaMetadata.METADATA_KEY_ARTIST) ?: md.getString(MediaMetadata.METADATA_KEY_ALBUM_ARTIST)
            ?: md.getString(MediaMetadata.METADATA_KEY_DISPLAY_SUBTITLE))?.takeIf { it.isNotBlank() }
        val old = track
        val same = old != null && old.title == title && old.artist == artist && old.pkg == c.packageName
        val nowPlaying = isPlaying(st)
        val t = if (same) old else {
            val bmp: Bitmap? = md.getBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART)
                ?: md.getBitmap(MediaMetadata.METADATA_KEY_ART) ?: md.getBitmap(MediaMetadata.METADATA_KEY_DISPLAY_ICON)
            val art = bmp?.let { try { Bitmap.createScaledBitmap(it, 128, 128, true).asImageBitmap() } catch (e: Exception) { null } }
            Track(title, artist, art, md.getLong(MediaMetadata.METADATA_KEY_DURATION), c.packageName)
        }
        posMs = st.position; posAt = st.lastPositionUpdateTime.takeIf { it > 0 } ?: SystemClock.elapsedRealtime()
        speed = st.playbackSpeed.takeIf { it > 0f } ?: 1f
        val wasVisible = visible()
        track = t
        // the 10-minute clock only starts when it goes from playing to paused (a session found paused stays hidden)
        if (nowPlaying) pausedAt = 0L else if (playing) pausedAt = SystemClock.uptimeMillis()
        playing = nowPlaying
        if (!same && !quiet) {
            if (old != null && wasVisible) changedAt = SystemClock.uptimeMillis()     // a new song: the card glitches
            if (nowPlaying) onTrack?.invoke(t, !wasVisible)
        }
    }
}

/** 5.6: what you did on the card (home answers with her line). */
enum class MusicTap { PLAY_PAUSE, NEXT, PREVIOUS }

private const val STEP = 83L
private const val SWIPE_DP = 60

/** What the card on screen is doing in or out: arrive / leave glitch, or the track-change glitch. */
private enum class CardPhase { IN, OUT, CHANGE, NONE }

/**
 * 5.6: the music card she holds in her left hand (left side of the screen; the notification cards sit on
 * her right). Cover art, song + artist, thin crimson progress bar, ⏮ ⏯ ⏭. Swipe left = next, right = previous.
 * Glitches in (2 steps of 83 ms, green + crimson copies), glitches on every track change, glitches out
 * when the music stops or has been paused for 10 minutes.
 */
@Composable
fun MusicCard(
    onPlayPause: () -> Unit,
    onNext: () -> Unit,
    onPrevious: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val density = LocalDensity.current
    var now by remember { mutableLongStateOf(SystemClock.uptimeMillis()) }
    val want = NowPlaying.visible(now)
    var shown by remember { mutableStateOf<NowPlaying.Track?>(null) }   // what's drawn (kept while it glitches out)
    var phase by remember { mutableStateOf(CardPhase.NONE) }
    var phaseAt by remember { mutableLongStateOf(0L) }
    var drag by remember { mutableFloatStateOf(0f) }

    // in / out
    LaunchedEffect(want) {
        if (want && shown == null) { shown = NowPlaying.track; phase = CardPhase.IN; phaseAt = SystemClock.uptimeMillis() }
        else if (!want && shown != null) { phase = CardPhase.OUT; phaseAt = SystemClock.uptimeMillis() }
    }
    // a new song: glitch, and the new song shows from the 2nd step (like the preview)
    LaunchedEffect(NowPlaying.changedAt) {
        if (NowPlaying.changedAt != 0L && shown != null && want) { phase = CardPhase.CHANGE; phaseAt = NowPlaying.changedAt }
    }
    // the clock: every frame during a glitch, 4 times a second for the bar, and to notice the 10-minute pause
    LaunchedEffect(phase, want) {
        while (true) {
            if (phase != CardPhase.NONE) withFrameMillis { } else delay(250)
            now = SystemClock.uptimeMillis()
            val k = now - phaseAt
            if (phase == CardPhase.CHANGE && k >= STEP) shown = NowPlaying.track ?: shown
            if (phase != CardPhase.NONE && k >= STEP * 2) {
                if (phase == CardPhase.OUT) shown = null
                phase = CardPhase.NONE
            }
            if (want && phase == CardPhase.NONE && NowPlaying.track != null) shown = NowPlaying.track
            if (!want && shown == null) break
        }
    }
    val t = shown ?: return

    val k = now - phaseAt
    val step = if (phase == CardPhase.NONE) -1 else if (k < STEP) 0 else 1
    val playing = NowPlaying.playing
    val shape = if (Effects.show) CutCornerShape(topEnd = 10.dp, bottomStart = 10.dp) else androidx.compose.foundation.shape.RoundedCornerShape(16.dp)
    val dur = t.durationMs
    val frac = if (dur > 0) (NowPlaying.positionMs().toFloat() / dur).coerceIn(0f, 1f) else 0f

    Column(
        modifier
            .graphicsLayer {
                if (!Effects.show) {                      // 10.3 calm: fade in / out, a soft dip on a new song
                    val p = if (phase == CardPhase.NONE) 1f else (k / (2f * STEP)).coerceIn(0f, 1f)
                    translationX = drag * 0.3f
                    when (phase) {
                        CardPhase.IN -> { alpha = p; translationY = (1f - p) * 8.dp.toPx() }
                        CardPhase.OUT -> alpha = 1f - p
                        CardPhase.CHANGE -> alpha = 0.4f + 0.6f * kotlin.math.abs(2f * p - 1f)
                        else -> Unit
                    }
                    return@graphicsLayer
                }
                translationX = drag * 0.3f + when (step) { 0 -> 4.dp.toPx(); 1 -> (-4).dp.toPx(); else -> 0f }
                alpha = if (step == 1) 0.55f else 1f
            }
            .drawBehind {
                // purple offset (like the readout panels), then the glitch copies
                drawRect(Color(0xFF3B1E5A), Offset(4.dp.toPx(), 4.dp.toPx()), size)
                if (step < 0 || !Effects.show) return@drawBehind
                val d = 4.dp.toPx()
                drawRect(GLITCH_GREEN, Offset(-d, 0f), size)
                drawRect(GLITCH_CRIMSON, Offset(d, size.height * (if (step == 0) 0.15f else 0.45f)), size.copy(height = size.height * 0.3f))
            }
            .then(                                                  // 10.6: dark glass in the calm home
                if (Effects.show) Modifier.background(Color(0xFF05080C), shape)
                    .border(1.dp, GLITCH_CRIMSON, shape)
                else Modifier.glass(shape)
            )
            .pointerInput(Unit) {
                detectHorizontalDragGestures(
                    onDragEnd = {
                        val past = SWIPE_DP * density.density
                        if (drag < -past) onNext() else if (drag > past) onPrevious()
                        drag = 0f
                    },
                    onDragCancel = { drag = 0f },
                ) { change, dx ->
                    change.consume()
                    drag += dx
                }
            }
            .padding(8.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            val dim = if (playing) 1f else 0.55f
            if (t.art != null) {
                Image(t.art, null, contentScale = ContentScale.Crop, modifier = Modifier.size(40.dp).graphicsLayer { alpha = dim })
            } else {
                Canvas(Modifier.size(40.dp).graphicsLayer { alpha = dim }) {           // no cover: a flat stand-in
                    drawRect(CapriColors.Panel)
                    drawPath(Path().apply { moveTo(0f, size.height); lineTo(size.width, size.height * 0.2f); lineTo(size.width, size.height); close() }, GLITCH_CRIMSON)
                }
            }
            Spacer(Modifier.width(8.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    t.title, color = CapriColors.Text.copy(alpha = if (playing) 1f else 0.55f), fontSize = 12.sp, fontFamily = FAN_FONT,
                    maxLines = 1, overflow = TextOverflow.Ellipsis,
                )
                val sub = listOfNotNull(t.artist?.uppercase(), if (dur > 0) clock(dur) else null).joinToString(" · ")
                if (sub.isNotEmpty()) Text(
                    sub, color = CapriColors.Dim, fontSize = 9.sp, letterSpacing = 0.5.sp, fontFamily = FontFamily.Monospace,
                    maxLines = 1, overflow = TextOverflow.Ellipsis,
                )
            }
        }
        // thin crimson progress bar
        Box(Modifier.fillMaxWidth().height(3.dp).background(Color.White.copy(alpha = 0.12f))) {
            Box(Modifier.fillMaxWidth(frac).height(3.dp).background(GLITCH_CRIMSON))
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            MusicButton(MusicIcon.PREV, CapriColors.Text, onPrevious)
            MusicButton(if (playing) MusicIcon.PAUSE else MusicIcon.PLAY, CapriColors.Pink, onPlayPause)
            MusicButton(MusicIcon.NEXT, CapriColors.Text, onNext)
        }
    }
}

private fun clock(ms: Long): String {
    val s = ms / 1000
    return if (s >= 3600) "%d:%02d:%02d".format(s / 3600, s / 60 % 60, s % 60) else "%d:%02d".format(s / 60, s % 60)
}

private enum class MusicIcon { PREV, PLAY, PAUSE, NEXT }

/** Flat drawn icons (the ⏮ ⏯ ⏭ characters turn into emoji on some phones). */
@Composable
private fun MusicButton(icon: MusicIcon, color: Color, onClick: () -> Unit) {
    Canvas(
        Modifier
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 5.dp)
            .size(16.dp)
    ) {
        val w = size.width; val h = size.height
        fun tri(x0: Float, x1: Float) = Path().apply { moveTo(x0, 0f); lineTo(x1, h / 2); lineTo(x0, h); close() }
        when (icon) {
            MusicIcon.PLAY -> drawPath(tri(w * 0.18f, w * 0.9f), color)
            MusicIcon.PAUSE -> {
                drawRect(color, Offset(w * 0.18f, 0f), size.copy(width = w * 0.22f))
                drawRect(color, Offset(w * 0.6f, 0f), size.copy(width = w * 0.22f))
            }
            MusicIcon.NEXT -> {
                drawPath(tri(w * 0.05f, w * 0.75f), color)
                drawRect(color, Offset(w * 0.78f, 0f), size.copy(width = w * 0.14f))
            }
            MusicIcon.PREV -> {
                drawRect(color, Offset(w * 0.08f, 0f), size.copy(width = w * 0.14f))
                drawPath(Path().apply { moveTo(w * 0.95f, 0f); lineTo(w * 0.25f, h / 2); lineTo(w * 0.95f, h); close() }, color)
            }
        }
    }
}
