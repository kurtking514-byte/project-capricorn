package io.github.kurtking514_byte.capricorn.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.statusBarsIgnoringVisibility
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.kurtking514_byte.capricorn.data.AppEntry
import kotlinx.coroutines.launch
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.roundToInt
import kotlin.math.sqrt

/*
 * 10.5: the calm home's app pages (preview/home-lab.html, approved 2026-12-08). Home is page 0; the
 * app pages sit to its right, 15 apps each (3 across x 5 down). From home a straight swipe left (or
 * swipe up) slides page 1 in once you let go (letters keep working); on the app pages the pages
 * follow your finger, flick or drag past 18 % to turn, rubber band at the ends, swipe right back home.
 * Replaces the hair fan / swipe-up list (their code is kept in AppDrawer.kt / HairFan.kt).
 */

/** Which page is asked for (0 = home). [req] goes up on every request so the same page re-snaps. */
object AppPages {
    var target by mutableIntStateOf(0)
        private set
    var req by mutableIntStateOf(0)
        private set
    var animate = true
        private set
    /** Home + app pages, set by the layer. */
    var count = 1

    fun goTo(page: Int, animate: Boolean = true) {
        target = page.coerceIn(0, maxOf(0, count - 1))
        this.animate = animate
        req++
    }

    val atHome get() = target == 0

    /** 10.8: the finger's speed (px/s) for the next slide, so the page keeps your flick's speed. */
    var velocity = 0f

    /**
     * 10.8: you let go of a page at [x] (0 = home, -width = page 1, ...) after dragging [moved] px at [v] px/s.
     * A flick goes on in its direction; otherwise 18 % of the way past a page turns it. Works from anywhere,
     * also when you caught a page mid-slide.
     */
    fun settle(x: Float, width: Float, moved: Float, v: Float, flick: Float) {
        if (width <= 0f) return
        val at = -x / width
        val to = when {
            v < -flick -> floor(at).toInt() + 1
            v > flick -> ceil(at).toInt() - 1
            moved < 0f -> floor(at + 1f - TURN_AT).toInt()
            moved > 0f -> ceil(at - 1f + TURN_AT).toInt()
            else -> kotlin.math.round(at).toInt()                  // caught and let go without dragging: nearest page
        }
        velocity = v
        goTo(to)
    }
}

/** 10.8: pages settle on a spring with no bounce (the preview's K = 200) that starts at your flick's speed. */
internal const val PAGE_STIFFNESS = 200f
internal val PAGE_OMEGA = sqrt(PAGE_STIFFNESS)

internal const val APPS_PER_PAGE = 15
private const val COLS = 3
internal const val PAGE_SLIDE_MS = 500
private const val TURN_AT = 0.18f            // of the screen width
internal const val FLICK_DP_PER_S = 450f
/** 10.8: rubber band past the first / last page. */
internal fun rubber(raw: Float, width: Float): Float {
    val min = -(AppPages.count - 1) * width
    return when {
        raw > 0f -> raw * 0.3f
        raw < min -> min + (raw - min) * 0.3f
        else -> raw
    }
}

/** Pinned apps first (in pin order), then everything else A-Z, 15 a page. */
internal fun appPageList(apps: List<AppEntry>, pinned: List<String>): List<List<AppEntry>> {
    val byKey = apps.associateBy { it.key }
    val front = pinned.mapNotNull { byKey[it] }
    val rest = apps.filter { it.key !in pinned }.sortedBy { it.label.lowercase() }
    return (front + rest).chunked(APPS_PER_PAGE)
}

/**
 * The app pages, drawn to the right of home at [x] (0 = home showing, -width = page 1, ...).
 * Takes the horizontal drag only while an app page is asked for, so home keeps its own gestures.
 */
@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
internal fun AppPagesLayer(
    pages: List<List<AppEntry>>,
    x: Animatable<Float, *>,
    width: Float,
    pinned: Set<String>,
    onLaunch: (AppEntry, Rect) -> Unit,
    onTogglePin: (AppEntry) -> Unit,
    onAppInfo: (AppEntry) -> Unit,
    library: @Composable (Modifier) -> Unit,            // 10.10: page 2, right beside home
) {
    val scope = rememberCoroutineScope()
    if (width <= 0f) return
    // 10.8: also takes the drag while a page is still sliding home, so you can catch it mid-way
    val drag = if (!AppPages.atHome || x.value < -1f) Modifier.pointerInput(width, pages.size) {
        val vt = VelocityTracker()
        var raw = 0f
        var start = 0f
        detectHorizontalDragGestures(
            onDragStart = { vt.resetTracking(); raw = x.value; start = raw; scope.launch { x.stop() } },
            onDragEnd = {
                AppPages.settle(x.value, width, raw - start, vt.calculateVelocity().x, FLICK_DP_PER_S * density)
            },
            onDragCancel = { AppPages.settle(x.value, width, raw - start, 0f, FLICK_DP_PER_S * density) },
        ) { change, dx ->
            change.consume()
            vt.addPosition(change.uptimeMillis, change.position)
            raw += dx
            scope.launch { x.snapTo(rubber(raw, width)) }
        }
    }.pointerInput(width) {
        // 10.8: a finger landing on a sliding page stops it right there; lift without dragging = nearest page
        awaitEachGesture {
            awaitFirstDown(requireUnconsumed = false)
            val moving = x.isRunning
            if (moving) scope.launch { x.stop() }
            val up = waitForUpOrCancellation()                     // null = the drag above took it
            if (moving && up != null) AppPages.settle(x.value, width, 0f, 0f, FLICK_DP_PER_S * density)
        }
    } else Modifier
    Box(Modifier.fillMaxSize().then(drag)) {
        if (width + x.value < width && width + x.value > -width) {
            library(Modifier.graphicsLayer { translationX = width + x.value })
        }
        pages.forEachIndexed { i, apps ->
            val left = (i + 2) * width                     // 10.10: the A-Z icon pages come after the library
            if (left + x.value >= width || left + x.value <= -width) return@forEachIndexed   // off screen
            Column(
                Modifier
                    .fillMaxSize()
                    .graphicsLayer { translationX = left + x.value }
                    .windowInsetsPadding(WindowInsets.statusBarsIgnoringVisibility)   // 10.6: status bar hidden
                    .padding(top = 28.dp, start = 28.dp, end = 28.dp),
                verticalArrangement = Arrangement.spacedBy(18.dp),
            ) {
                apps.chunked(COLS).forEach { row ->
                    Row(Modifier.fillMaxWidth()) {
                        row.forEach { app ->
                            AppTile(app, onLaunch, pinMenu(app, app.key in pinned, onTogglePin, onAppInfo), Modifier.weight(1f))
                        }
                        repeat(COLS - row.size) { Spacer(Modifier.weight(1f)) }
                    }
                }
            }
        }
    }
}

/** Page dots above the chat button: home + every app page; the one showing is white. */
@Composable
internal fun PageDots(count: Int, x: () -> Float, width: Float, modifier: Modifier = Modifier) {
    if (count < 2 || width <= 0f) return
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        repeat(count) { i ->
            val on = (-x() / width).roundToInt() == i
            val a by animateFloatAsState(if (on) 1f else 0.38f, tween(300, easing = CALM_EASE), label = "dot")
            Box(Modifier.size(7.dp).clip(CircleShape).background(Color.White.copy(alpha = a)))
        }
    }
}

/** The usual hold menu: pin to the front / unpin, app info. */
internal fun pinMenu(app: AppEntry, pinned: Boolean, onTogglePin: (AppEntry) -> Unit, onAppInfo: (AppEntry) -> Unit) =
    listOf<Pair<String, () -> Unit>>(
        (if (pinned) "Unpin from the front" else "Pin to the front") to { onTogglePin(app) },
        "App info" to { onAppInfo(app) },
    )

/** One app: its icon ([size], 56 dp on the pages), white label with a soft shadow, shrinks a little while pressed; hold = [menu]. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun AppTile(
    app: AppEntry,
    onLaunch: (AppEntry, Rect) -> Unit,
    menu: List<Pair<String, () -> Unit>>,
    modifier: Modifier = Modifier,
    size: Dp = 56.dp,
    corner: Dp = 14.dp,
    label: Boolean = true,
) {
    val items = menu
    var open by remember { mutableStateOf(false) }
    var bounds by remember { mutableStateOf(Rect.Zero) }
    val press = remember { MutableInteractionSource() }
    val pressed by press.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed) 0.92f else 1f, tween(150), label = "press")
    Box(modifier, contentAlignment = Alignment.TopCenter) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .graphicsLayer { scaleX = scale; scaleY = scale }
                .combinedClickable(
                    interactionSource = press, indication = null,
                    onLongClick = { open = true },
                    onClick = { onLaunch(app, bounds) },
                ),
        ) {
            AppIcon(app, size, corner, Modifier.onGloballyPositioned { bounds = it.boundsInRoot() })   // crystal icon
            if (label) Spacer(Modifier.height(6.dp))
            if (label) Text(
                app.label, maxLines = 1, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center,
                style = TextStyle(
                    color = Color.White, fontSize = 12.sp,
                    shadow = Shadow(Color.Black.copy(alpha = 0.35f), Offset(0f, 2f), 4f),
                ),
                modifier = Modifier.widthIn(max = 76.dp),
            )
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            items.forEach { (name, act) ->
                DropdownMenuItem(text = { Text(name) }, onClick = { open = false; act() })
            }
        }
    }
}
