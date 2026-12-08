package io.github.kurtking514_byte.capricorn.ui

import androidx.compose.animation.core.FastOutSlowInEasing
import android.os.SystemClock
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.kurtking514_byte.capricorn.data.AppEntry
import io.github.kurtking514_byte.capricorn.ui.theme.CapriColors
import kotlin.math.roundToInt

/**
 * 5.3: the vault for hidden apps, "Readout" look (designed in preview/vault-lab.html). Draw a V on
 * the empty home screen, unlock with the phone's own lock, then after the C3 red hit a black panel
 * (crimson edge, purple offset, like the status scan) snaps in under the clock. Each app is struck by
 * a bolt from the top, one after another: crimson 70 ms, then a green/crimson split for 83 ms.
 * Tap = open it (it stays hidden). Hold = OPEN / UNHIDE; unhide glitches it out in 2 steps.
 * Tap outside or Back = 2 steps of bars, then shut. Leaving Home locks it at once ([lockNow]).
 */
object Vault {
    /** When it opened (uptime ms); 0 = shut. */
    var openAt by mutableLongStateOf(0L)
        private set
    /** When the closing glitch started; 0 = not closing. */
    var closeAt by mutableLongStateOf(0L)
        private set
    val isOpen: Boolean get() = openAt != 0L

    fun open() { openAt = SystemClock.uptimeMillis(); closeAt = 0L }
    /** Animated close (tap outside, Back). */
    fun close() { if (openAt != 0L && closeAt == 0L) closeAt = SystemClock.uptimeMillis() }
    /** Shut at once, no animation (you left Home). */
    fun lockNow() { openAt = 0L; closeAt = 0L }
}

private const val STRIKE_AT = 40L          // first app is struck this long after the panel snaps in
private const val STRIKE_GAP = 50L         // then one every 50 ms ...
private const val STRIKE_SPAN = 400L       // ... but all of them within 0.4 s, however many there are
private const val HIT_MS = 70L
private const val STEP = 83L
private const val BOLT_MS = 60L
private const val BOLT_THICK_MS = 35L
private const val CLOSE_MS = 2 * STEP
private const val UNHIDE_MS = 2 * STEP
private val PURPLE = Color(0xFF37197B)

@Composable
fun VaultPanel(
    apps: List<AppEntry>,                  // the hidden apps
    onOpen: (AppEntry) -> Unit,
    onUnhide: (AppEntry) -> Unit,
    onClosed: () -> Unit,
) {
    val start = Vault.openAt
    if (start == 0L) return
    val latestApps by rememberUpdatedState(apps)
    val unhide by rememberUpdatedState(onUnhide)
    val closed by rememberUpdatedState(onClosed)

    var now by remember { mutableLongStateOf(SystemClock.uptimeMillis()) }
    val rects = remember(start) { mutableStateMapOf<String, Rect>() }
    val leaving = remember(start) { mutableStateMapOf<String, Long>() }
    var panelRect by remember(start) { mutableStateOf(Rect.Zero) }
    var menu by remember(start) { mutableStateOf<AppEntry?>(null) }
    // strike order is fixed when it opens (unhiding later doesn't re-strike anyone)
    val order = remember(start) { apps.withIndex().associate { (i, a) -> a.key to i } }
    val gap = remember(start) { if (apps.isEmpty()) 0L else minOf(STRIKE_GAP, STRIKE_SPAN / apps.size) }

    LaunchedEffect(start) {
        while (true) {
            withFrameMillis { }
            now = SystemClock.uptimeMillis()
            leaving.entries.filter { now - it.value >= UNHIDE_MS }.forEach { (key, _) ->
                leaving.remove(key)
                latestApps.firstOrNull { it.key == key }?.let(unhide)
            }
            val c = Vault.closeAt
            if (c != 0L && now - c >= CLOSE_MS) { Vault.lockNow(); closed(); break }
            if (Vault.openAt != start) break
        }
    }

    val k = now - start
    val closing = Vault.closeAt.let { if (it == 0L) -1L else now - it }
    val density = LocalDensity.current
    val mono = FontFamily.Monospace

    BoxWithConstraints(
        Modifier
            .fillMaxSize()
            // tap anywhere outside the panel = shut (a tap with the menu up only closes the menu)
            .pointerInput(start) { detectTapGestures { if (menu != null) menu = null else Vault.close() } }
    ) {
        val screenW = constraints.maxWidth
        val maxH = maxHeight
        Column(
            Modifier
                .statusBarsPadding()
                .padding(top = maxH * 0.15f)
                .padding(horizontal = maxWidth * 0.08f)
                .fillMaxWidth()
                .onGloballyPositioned { panelRect = it.boundsInRoot() }
                .graphicsLayer {
                    if (!Effects.show) {                     // 10.3 calm: fades in, fades out
                        alpha = if (closing >= 0) 1f - (closing / CLOSE_MS.toFloat()).coerceIn(0f, 1f)
                                else (k / CALM_FADE_MS.toFloat()).coerceIn(0f, 1f)
                        return@graphicsLayer
                    }
                    when {                                   // closing: 2 glitch steps
                        closing in 0 until STEP -> translationX = 3.dp.toPx()
                        closing >= STEP -> { translationX = -4.dp.toPx(); alpha = 0.5f }
                    }
                }
                .drawBehind {
                    val o = 4.dp.toPx()
                    drawRect(PURPLE, Offset(o, o), size)
                    drawRect(Color.Black)
                    drawRect(GLITCH_CRIMSON, style = Stroke(2.dp.toPx()))
                }
                .pointerInput(start) { detectTapGestures { menu = null } }   // taps on the panel itself don't shut it
                .padding(12.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                Text("VAULT //", color = CapriColors.Pink, fontFamily = mono, fontSize = 11.sp, letterSpacing = 1.6.sp)
                Spacer(Modifier.weight(1f))
                Text("${apps.size} HIDDEN", color = CapriColors.Dim, fontFamily = mono, fontSize = 11.sp, letterSpacing = 1.6.sp)
            }
            Spacer(Modifier.height(8.dp))
            Box(Modifier.fillMaxWidth().height(2.dp).background(GLITCH_CRIMSON))
            Spacer(Modifier.height(8.dp))
            if (apps.isEmpty()) {
                Text(
                    "EMPTY\nDrag an app onto her and pick Hide",
                    color = CapriColors.Dim, fontFamily = mono, fontSize = 11.sp, lineHeight = 18.sp,
                    textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(vertical = 14.dp),
                )
            } else {
                Column(Modifier.heightIn(max = maxH * 0.5f).verticalScroll(rememberScrollState())) {
                    apps.chunked(4).forEach { row ->
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            row.forEach { app ->
                                val tk = k - (STRIKE_AT + (order[app.key] ?: 0) * gap)
                                val leave = leaving[app.key]?.let { now - it }
                                VaultTile(
                                    app = app,
                                    tk = tk,
                                    leave = leave,
                                    modifier = Modifier
                                        .weight(1f)
                                        .onGloballyPositioned { rects[app.key] = it.boundsInRoot() }
                                        .pointerInput(app.key) {
                                            detectTapGestures(
                                                onTap = {
                                                    when {
                                                        menu != null -> menu = null
                                                        Vault.closeAt == 0L && app.key !in leaving -> onOpen(app)
                                                    }
                                                },
                                                onLongPress = { if (Vault.closeAt == 0L && app.key !in leaving) menu = app },
                                            )
                                        },
                                )
                            }
                            repeat(4 - row.size) { Spacer(Modifier.weight(1f)) }
                        }
                    }
                }
            }
        }

        // hold menu: OPEN / UNHIDE, under the app (above it if there's no room)
        menu?.let { app ->
            val r = rects[app.key] ?: return@let
            val menuW = with(density) { 150.dp.toPx() }
            val pad = with(density) { 8.dp.toPx() }
            val x = r.left.coerceIn(pad, (screenW - menuW - pad).coerceAtLeast(pad))
            Column(
                Modifier
                    .offset { IntOffset(x.roundToInt(), (r.bottom + pad / 2).roundToInt()) }
                    .width(150.dp)
                    .drawBehind {
                        val o = 4.dp.toPx()
                        drawRect(PURPLE, Offset(o, o), size)
                    }
                    .background(Color.Black)
                    .border(1.dp, GLITCH_CRIMSON),
            ) {
                Text(app.label.uppercase(), color = CapriColors.Dim, fontFamily = mono, fontSize = 10.sp, letterSpacing = 1.4.sp,
                    maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(start = 10.dp, end = 10.dp, top = 8.dp, bottom = 2.dp))
                MenuButton("OPEN", CapriColors.Text) { menu = null; onOpen(app) }
                Box(Modifier.fillMaxWidth().height(1.dp).background(CapriColors.Dim.copy(alpha = 0.3f)))
                MenuButton("UNHIDE", CapriColors.Acid) { menu = null; leaving[app.key] = SystemClock.uptimeMillis() }
            }
        }

        // bolts onto each app as it's struck, bars when an app leaves or the vault shuts
        if (Effects.show) Canvas(Modifier.fillMaxSize()) {           // 10.3: none of this when calm
            apps.forEach { app ->
                val tk = k - (STRIKE_AT + (order[app.key] ?: 0) * gap)
                val r = rects[app.key] ?: return@forEach
                if (tk in 0 until BOLT_MS) vaultBolt(r, (order[app.key] ?: 0) * 31 + start.toInt(), tk < BOLT_THICK_MS)
                leaving[app.key]?.let { t ->
                    val s = ((now - t) / STEP).toInt()
                    vaultBars(s, if (s == 0) 1f else 0.5f, t.toInt(), r)
                }
            }
            if (closing >= 0) {
                val s = (closing / STEP).toInt()
                vaultBars(s, if (s == 0) 0.9f else 0.5f, Vault.closeAt.toInt(), panelRect)
            }
        }
    }
}

@Composable
private fun VaultTile(app: AppEntry, tk: Long, leave: Long?, modifier: Modifier) {
    if (!Effects.show) { CalmVaultTile(app, tk, leave, modifier); return }
    val split = (tk in HIT_MS until HIT_MS + STEP) || (leave != null && leave < STEP)
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier
            .graphicsLayer {
                translationX = when {
                    leave != null -> (if (leave < STEP) 3 else -4).dp.toPx()
                    split -> 2.dp.toPx()
                    else -> 0f
                }
            }
            .drawBehind { if (tk in 0 until HIT_MS) drawRect(GLITCH_CRIMSON) }      // struck: crimson block
            .padding(vertical = 6.dp)
            .graphicsLayer {
                alpha = when {
                    tk < HIT_MS -> 0f                                                // not yet / still crimson
                    leave != null && leave >= STEP -> 0.5f
                    else -> 1f
                }
            },
    ) {
        Box(Modifier.size(44.dp)) {
            if (split) {                                                              // green/crimson split copies
                Image(app.icon, null, Modifier.size(44.dp).offset(x = (-3).dp),
                    colorFilter = ColorFilter.tint(GLITCH_GREEN, BlendMode.SrcIn))
                Image(app.icon, null, Modifier.size(44.dp).offset(x = 3.dp),
                    colorFilter = ColorFilter.tint(GLITCH_CRIMSON, BlendMode.SrcIn))
            }
            Image(app.icon, app.label, Modifier.size(44.dp))
        }
        Spacer(Modifier.height(4.dp))
        Text(app.label, color = CapriColors.Text, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center, modifier = Modifier.padding(horizontal = 2.dp))
    }
}

/** 10.3 calm: the app fades in and slides up a little, one after another; unhide = fades out. */
@Composable
private fun CalmVaultTile(app: AppEntry, tk: Long, leave: Long?, modifier: Modifier) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier
            .graphicsLayer {
                val f = FastOutSlowInEasing.transform((tk / CALM_FADE_MS.toFloat()).coerceIn(0f, 1f))
                alpha = f * (if (leave != null) 1f - (leave / UNHIDE_MS.toFloat()).coerceIn(0f, 1f) else 1f)
                translationY = (1f - f) * 8.dp.toPx()
            }
            .padding(vertical = 6.dp),
    ) {
        Image(app.icon, app.label, Modifier.size(44.dp))
        Spacer(Modifier.height(4.dp))
        Text(app.label, color = CapriColors.Text, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center, modifier = Modifier.padding(horizontal = 2.dp))
    }
}

@Composable
private fun MenuButton(label: String, color: Color, onClick: () -> Unit) {
    Text(
        label, color = color, fontFamily = FontFamily.Monospace, fontSize = 13.sp, letterSpacing = 1.6.sp,
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 10.dp, vertical = 11.dp),
    )
}

/** A bolt from the top of the screen onto [r]'s middle (same build as the status scan's). */
private fun DrawScope.vaultBolt(r: Rect, seed: Int, thick: Boolean) {
    var n = 0
    fun rnd() = capriJitter(seed, n++) * 0.5f + 0.5f
    val w = size.width
    val tx = r.center.x + (rnd() - 0.5f) * r.width * 0.5f
    val ty = r.center.y
    val sx = r.center.x + (rnd() - 0.5f) * w * 0.6f
    val path = Path().apply {
        moveTo(sx, 0f)
        for (q in 1 until 8) {
            val f = q / 8f
            lineTo(sx + (tx - sx) * f + (rnd() - 0.5f) * w * 0.1f * (1 - f), ty * f)
        }
        lineTo(tx, ty)
    }
    drawPath(path, CapriColors.Pink, style = Stroke((if (thick) 4f else 2.5f).dp.toPx(), join = StrokeJoin.Miter))
}

/** The show's green/crimson bars over [box], one 83 ms step at a time. */
private fun DrawScope.vaultBars(step: Int, intensity: Float, seed: Int, box: Rect) {
    if (step > 1 || box.width <= 0f) return
    var i = 0
    fun rnd() = capriJitter(step * 7919 + seed, i++) * 0.5f + 0.5f
    val count = (3 + 9 * intensity * rnd()).roundToInt()
    repeat(count) {
        val y = box.top + rnd() * box.height
        val h = size.height * (0.003f + 0.018f * rnd() * rnd())
        val len = size.width * (0.05f + 0.25f * rnd())
        val x = box.left + rnd() * box.width
        drawRect(if (rnd() < 0.55f) GLITCH_GREEN else GLITCH_CRIMSON, Offset(if (rnd() < 0.5f) x - len else x, y), Size(len, h))
    }
}
