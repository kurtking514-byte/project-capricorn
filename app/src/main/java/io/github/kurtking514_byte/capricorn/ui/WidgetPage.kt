package io.github.kurtking514_byte.capricorn.ui

import androidx.compose.animation.core.FastOutSlowInEasing
import android.appwidget.AppWidgetHost
import android.appwidget.AppWidgetManager
import android.content.Context
import android.os.Bundle
import android.os.SystemClock
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import io.github.kurtking514_byte.capricorn.ui.theme.CapriColors
import kotlin.math.abs
import kotlin.math.roundToInt

/** 5.5: one widget on the page: its Android widget id and how many rows tall it is. */
class PlacedWidget(val id: Int, val rows: Int)

enum class WidgetAction { BIGGER, SMALLER, REMOVE, CANCEL }

/**
 * 5.5: the widget page (designed in preview/widget-lab.html). A straight swipe right on the empty
 * home screen snaps it in with a glitch; swipe left, Back or Home snaps back. Widgets are stacked in
 * see-through ink panels with a thin crimson edge (PANELS strength); she peeks in from the right
 * edge. Hold a widget and drag it onto her = red hit, then BIGGER / SMALLER / REMOVE / CANCEL.
 * Saved in SharedPreferences "widgets" as "id:rows,id:rows".
 */
object Widgets {
    val list = mutableStateListOf<PlacedWidget>()
    var open by mutableStateOf(false)
        private set
    /** When the page last switched (open or close), for the glitch. */
    var switchedAt by mutableLongStateOf(0L)
        private set
    /** A widget that just snapped in or changed size (glitch), and when. */
    var snapId by mutableIntStateOf(-1)
    var snapAt by mutableLongStateOf(0L)
    /** A widget glitching out before it's removed. */
    var leavingId by mutableIntStateOf(-1)
    var leavingAt by mutableLongStateOf(0L)
    /** Red command hit on the page (the home screen's hit is hidden behind it). */
    var hitAt by mutableLongStateOf(0L)

    private var app: Context? = null

    fun init(context: Context) {
        if (app != null) return
        app = context.applicationContext
        val saved = prefs()?.getString("list", "").orEmpty()
        list.clear()
        saved.split(',').mapNotNull { e ->
            val (id, rows) = e.split(':').takeIf { it.size == 2 } ?: return@mapNotNull null
            PlacedWidget(id.toIntOrNull() ?: return@mapNotNull null, rows.toIntOrNull() ?: 1)
        }.let { list.addAll(it) }
    }

    private fun prefs() = app?.getSharedPreferences("widgets", Context.MODE_PRIVATE)
    private fun save() { prefs()?.edit()?.putString("list", list.joinToString(",") { "${it.id}:${it.rows}" })?.apply() }

    fun show(on: Boolean) {
        if (open == on) return
        open = on
        switchedAt = SystemClock.uptimeMillis()
    }

    fun add(id: Int, rows: Int) {
        list.add(PlacedWidget(id, rows.coerceIn(MIN_ROWS, MAX_ROWS)))
        save()
        snap(id)
    }

    fun resize(id: Int, by: Int): Boolean {
        val i = list.indexOfFirst { it.id == id }.takeIf { it >= 0 } ?: return false
        val rows = (list[i].rows + by).coerceIn(MIN_ROWS, MAX_ROWS)
        if (rows == list[i].rows) return false
        list[i] = PlacedWidget(id, rows)
        save()
        snap(id)
        return true
    }

    fun remove(id: Int) { list.removeAll { it.id == id }; save() }

    fun startLeaving(id: Int) { leavingId = id; leavingAt = SystemClock.uptimeMillis() }

    fun hit() { hitAt = SystemClock.uptimeMillis() }

    private fun snap(id: Int) { snapId = id; snapAt = SystemClock.uptimeMillis() }

    const val MIN_ROWS = 1
    const val MAX_ROWS = 5
}

private const val STEP = 83L
private const val CALM_SLIDE_MS = 320L                         // 10.3: page slide when the show effects are off
private val ROW = 72.dp
private val PEEK_ROOM = 60.dp                 // right margin left free for her peek
private val PURPLE = Color(0xFF37197B)

/** Time since [at] (uptime ms), ticking every frame for [forMs]; Long.MAX_VALUE when idle. */
@Composable
private fun since(at: Long, forMs: Long = 400L): Long {
    var k by remember { mutableLongStateOf(Long.MAX_VALUE) }
    LaunchedEffect(at) {
        if (at == 0L) return@LaunchedEffect
        k = SystemClock.uptimeMillis() - at
        while (k <= forMs) { withFrameMillis { }; k = SystemClock.uptimeMillis() - at }
        k = Long.MAX_VALUE
    }
    return if (at == 0L) Long.MAX_VALUE else k
}

/**
 * Page switch glitch for one layer: the page you leave shifts for one 83 ms step, then is gone; the
 * page you go to snaps in on the next step, half see-through and shifted the other way, then holds.
 * Returns null when the layer isn't shown at all.
 */
@Composable
fun pageLayer(isPage: Boolean): Modifier? {
    val k = since(Widgets.switchedAt)
    val target = Widgets.open == isPage                        // this layer is the one being shown
    if (!Effects.show) {                                       // 10.3 calm: the pages slide, following the swipe
        if (k >= CALM_SLIDE_MS) return if (target) Modifier else null
        val p = FastOutSlowInEasing.transform(k / CALM_SLIDE_MS.toFloat())
        val dir = if (Widgets.open) 1f else -1f                // swipe right = the page comes in from the left
        return Modifier.graphicsLayer {
            translationX = if (target) -dir * (1f - p) * size.width else dir * p * size.width
        }
    }
    val shown = if (target) k >= STEP else k < STEP
    if (!shown) return null
    return Modifier.graphicsLayer {
        when {
            !target -> translationX = 5.dp.toPx()              // leaving
            k in STEP until 2 * STEP -> { translationX = -4.dp.toPx(); alpha = 0.6f }
        }
    }
}

/** Green / crimson bars across the whole screen while the page switches (2 steps). */
@Composable
fun PageSwitchBars() {
    val k = since(Widgets.switchedAt)
    if (k >= 2 * STEP || !Effects.show) return
    val seed = Widgets.switchedAt.toInt()
    Canvas(Modifier.fillMaxSize()) {
        val s = (k / STEP).toInt()
        widgetBars(s, if (s == 0) 0.9f else 0.5f, seed, Rect(Offset.Zero, size))
    }
}

@Composable
fun WidgetPage(
    host: AppWidgetHost,
    skin: CapriSkin?,
    line: String,
    onSubmit: (String) -> Unit,
    onClose: () -> Unit,
    onHover: () -> Unit,
    onDrop: (PlacedWidget) -> Unit,
    onAction: (PlacedWidget, WidgetAction) -> Unit,
    modifier: Modifier = Modifier,
) {
    val ctx = LocalContext.current
    val density = LocalDensity.current
    val awm = remember { AppWidgetManager.getInstance(ctx) }
    val mono = FontFamily.Monospace

    // drag a widget onto her
    var dragging by remember { mutableStateOf<PlacedWidget?>(null) }
    var dragBox by remember { mutableStateOf(Rect.Zero) }        // ghost rect, in root px
    var over by remember { mutableStateOf(false) }
    var herBox by remember { mutableStateOf(Rect.Zero) }
    var menuFor by remember { mutableStateOf<PlacedWidget?>(null) }
    var menuAt by remember { mutableLongStateOf(0L) }
    val cards = remember { mutableMapOf<Int, Rect>() }

    val hitK = since(Widgets.hitAt)
    val snapK = since(Widgets.snapAt)
    val leaveK = since(Widgets.leavingAt)
    val menuK = since(menuAt)
    val herFrame = remember(skin, over) {
        (if (over) skin?.bitmap("idle_smirk") else skin?.bitmap("idle_look_left") ?: skin?.bitmap("neutral"))?.asImageBitmap()
    }

    BoxWithConstraints(
        modifier
            .fillMaxSize()
            // swipe left anywhere = back home (not while dragging a widget)
            .pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    var end = down.position
                    while (true) {
                        val ev = awaitPointerEvent()
                        val c = ev.changes.firstOrNull { it.id == down.id } ?: break
                        end = c.position
                        if (!c.pressed) break
                    }
                    val dx = end.x - down.position.x
                    val dy = end.y - down.position.y
                    if (dragging == null && menuFor == null && dx < -100.dp.toPx() && abs(dy) < abs(dx) * 0.4f) onClose()
                }
            },
    ) {
        val maxH = maxHeight
        Column(
            Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .imePadding()
                .padding(start = 14.dp, end = 14.dp, top = 14.dp, bottom = 10.dp),
        ) {
            Row(Modifier.fillMaxWidth().padding(end = PEEK_ROOM)) {
                Text("WIDGETS //", color = CapriColors.Pink, fontFamily = mono, fontSize = 11.sp, letterSpacing = 1.6.sp)
                Spacer(Modifier.weight(1f))
                if (Widgets.list.isNotEmpty()) Text("${Widgets.list.size} ON THE WALL", color = CapriColors.Text, fontFamily = mono, fontSize = 11.sp, letterSpacing = 1.6.sp)
            }
            Spacer(Modifier.height(10.dp))
            Column(
                Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(end = PEEK_ROOM)
                    .verticalScroll(rememberScrollState()),
            ) {
                if (Widgets.list.isEmpty()) {
                    Text(
                        "NO WIDGETS //\nsay \"widgets\" in chat", color = CapriColors.Text, fontFamily = mono, fontSize = 12.sp,
                        lineHeight = 20.sp, modifier = Modifier.fillMaxWidth().padding(top = maxH * 0.25f),
                        textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                    )
                }
                for (w in Widgets.list) key(w.id) {
                    val info = remember(w.id) { awm.getAppWidgetInfo(w.id) }
                    if (info != null) {                                     // null = its app was removed
                    val shape = CutCornerShape(topEnd = 12.dp, bottomStart = 12.dp)
                    val snapping = Effects.show && Widgets.snapId == w.id && snapK < 2 * STEP
                    val leaving = Effects.show && Widgets.leavingId == w.id && leaveK < 2 * STEP
                    val lifted = dragging?.id == w.id
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .height(ROW * w.rows)
                            .onGloballyPositioned { cards[w.id] = it.boundsInRoot() }
                            .graphicsLayer {
                                alpha = if (lifted) 0.25f else 1f
                                val k = if (snapping) snapK else if (leaving) leaveK else -1L
                                if (k >= 0) {
                                    translationX = (if (k < STEP) 3 else -3).dp.toPx()
                                    if (k >= STEP) alpha = 0.5f
                                }
                            }
                            .background(CapriColors.Panel.copy(alpha = Panels.alpha), shape)            // 4.6b panels
                            .border(1.dp, GLITCH_CRIMSON, shape)
                            .padding(6.dp)
                            // hold 0.4 s without moving, then drag; anything else goes to the widget itself
                            .pointerInput(w.id) {
                                awaitEachGesture {
                                    val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                                    // null = held still for HOLD_MS (a drag starts); true = a tap or a scroll (the widget's)
                                    val quick = withTimeoutOrNull(HOLD_MS) {
                                        var gone = false
                                        while (!gone) {
                                            val ev = awaitPointerEvent(PointerEventPass.Initial)
                                            val c = ev.changes.firstOrNull { it.id == down.id }
                                            gone = c == null || !c.pressed || (c.position - down.position).getDistance() > viewConfiguration.touchSlop
                                        }
                                        true
                                    }
                                    if (quick != null || menuFor != null) return@awaitEachGesture
                                    val card = cards[w.id] ?: return@awaitEachGesture
                                    val grab = down.position
                                    dragging = w
                                    dragBox = card
                                    while (true) {
                                        val ev = awaitPointerEvent(PointerEventPass.Initial)
                                        val c = ev.changes.firstOrNull { it.id == down.id } ?: break
                                        c.consume()
                                        if (!c.pressed) break
                                        val at = card.topLeft + c.position
                                        dragBox = Rect(at - grab, card.size)
                                        val nowOver = herBox.contains(at)
                                        if (nowOver && !over) onHover()
                                        over = nowOver
                                    }
                                    val dropped = over
                                    dragging = null
                                    over = false
                                    if (dropped) {
                                        Widgets.hit()
                                        menuFor = w
                                        menuAt = SystemClock.uptimeMillis()
                                        onDrop(w)
                                    }
                                }
                            },
                    ) {
                        AndroidView(
                            factory = { c -> host.createView(c, w.id, info).apply { setAppWidget(w.id, info) } },
                            update = { v ->
                                val wDp = with(density) { (v.width.takeIf { it > 0 } ?: 0).toDp().value.roundToInt() }
                                val hDp = (ROW * w.rows).value.roundToInt() - 12
                                if (wDp > 0) {
                                    @Suppress("DEPRECATION")
                                    v.updateAppWidgetSize(Bundle(), wDp, hDp, wDp, hDp)
                                }
                            },
                            modifier = Modifier.fillMaxSize(),
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
            PageChat(onSubmit)
        }

        // she peeks in from the right edge, looking at the widgets
        val herH = maxH * 0.42f
        val herW = herFrame?.let { herH * (it.width.toFloat() / it.height) } ?: 0.dp
        if (herFrame != null) {
            Image(
                herFrame, null, contentScale = ContentScale.FillBounds,
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(bottom = 90.dp)
                    .offset(x = herW * 0.45f - (if (over) 6.dp else 0.dp))
                    .size(herW, herH)
                    .onGloballyPositioned { r ->
                        val b = r.boundsInRoot()
                        herBox = Rect(b.left - 24f, b.top, b.right, b.bottom)
                    },
            )
        } else {
            // no skin: a crimson tab on the edge is the drop spot
            Box(
                Modifier.align(Alignment.CenterEnd).width(18.dp).height(140.dp).background(GLITCH_CRIMSON)
                    .onGloballyPositioned { r -> herBox = r.boundsInRoot().let { Rect(it.left - 40f, it.top, it.right, it.bottom) } },
            )
        }
        // her line, left of her head
        if (line.isNotBlank()) {
            Column(
                Modifier
                    .align(Alignment.BottomEnd)
                    .padding(end = 52.dp, bottom = 90.dp + herH * 0.80f)
                    .widthIn(max = 190.dp)
                    .background(Color.Black)
                    .border(1.dp, CapriColors.Cyan)
                    .padding(horizontal = 9.dp, vertical = 6.dp),
            ) {
                Text("CAPRI //", color = CapriColors.Pink, fontSize = 8.sp, letterSpacing = 1.6.sp)
                Text(line, color = CapriColors.Text, fontSize = 13.sp, lineHeight = 17.sp)
            }
        }

        // BIGGER / SMALLER / REMOVE / CANCEL beside her, after the red hit
        menuFor?.takeIf { menuK >= 170L }?.let { w ->
            val label = remember(w.id) { awm.getAppWidgetInfo(w.id)?.loadLabel(ctx.packageManager)?.uppercase() ?: "WIDGET" }
            val shape = CutCornerShape(0.dp)
            Column(
                Modifier
                    .align(Alignment.BottomEnd)
                    .padding(end = 64.dp, bottom = 90.dp + herH * 0.25f)
                    .width(150.dp)
                    .graphicsLayer { if (menuK < 170L + STEP) { translationX = 3.dp.toPx() } else if (menuK < 170L + 2 * STEP) { translationX = -3.dp.toPx(); alpha = 0.6f } }
                    .background(PURPLE, shape)
                    .padding(end = 4.dp, bottom = 4.dp)
                    .background(Color.Black)
                    .border(1.dp, GLITCH_CRIMSON),
            ) {
                Text(label, color = CapriColors.Dim, fontFamily = mono, fontSize = 10.sp, letterSpacing = 1.4.sp, maxLines = 1,
                    modifier = Modifier.padding(start = 10.dp, end = 10.dp, top = 8.dp, bottom = 2.dp))
                val choose = { a: WidgetAction -> menuFor = null; onAction(w, a) }
                MenuLine("BIGGER", w.rows < Widgets.MAX_ROWS, CapriColors.Text) { choose(WidgetAction.BIGGER) }
                MenuLine("SMALLER", w.rows > Widgets.MIN_ROWS, CapriColors.Text) { choose(WidgetAction.SMALLER) }
                MenuLine("REMOVE", true, CapriColors.Acid) { choose(WidgetAction.REMOVE) }
                MenuLine("CANCEL", true, CapriColors.Text) { choose(WidgetAction.CANCEL) }
            }
        }

        // the ghost you're dragging
        dragging?.let {
            val b = dragBox
            Box(
                Modifier
                    .offset { IntOffset(b.left.roundToInt(), b.top.roundToInt()) }
                    .size(with(density) { b.width.toDp() }, with(density) { b.height.toDp() })
                    .graphicsLayer { scaleX = 0.94f; scaleY = 0.94f; alpha = 0.85f }
                    .background(CapriColors.Panel.copy(alpha = 0.85f))
                    .border(1.5.dp, if (over) CapriColors.Pink else GLITCH_CRIMSON),
            )
        }

        // bars on a widget that snapped in / resized / is leaving, and the red hit
        if (Effects.show) Canvas(Modifier.fillMaxSize()) {                 // 10.3: none of this when calm
            if (snapK < 2 * STEP) cards[Widgets.snapId]?.let { widgetBars((snapK / STEP).toInt(), if (snapK < STEP) 1f else 0.5f, Widgets.snapAt.toInt(), it) }
            if (leaveK < 2 * STEP) cards[Widgets.leavingId]?.let { widgetBars((leaveK / STEP).toInt(), if (leaveK < STEP) 1f else 0.5f, Widgets.leavingAt.toInt(), it) }
            when {
                hitK < 70 -> drawRect(CapriColors.Pink)
                hitK in 110 until 170 -> {
                    val cy = size.height * 0.45f; val band = size.height * 0.12f; val w = size.width
                    drawPath(androidx.compose.ui.graphics.Path().apply {
                        moveTo(-w, cy + band * 1.6f); lineTo(2 * w, cy - band * 2.4f)
                        lineTo(2 * w, cy - band * 1.4f); lineTo(-w, cy + band * 2.6f); close()
                    }, CapriColors.Pink)
                }
            }
        }
    }
}

@Composable
private fun MenuLine(label: String, enabled: Boolean, color: Color, onClick: () -> Unit) {
    Text(
        label, color = if (enabled) color else CapriColors.Dim.copy(alpha = 0.4f), fontFamily = FontFamily.Monospace,
        fontSize = 13.sp, letterSpacing = 1.6.sp,
        modifier = Modifier.fillMaxWidth().clickable(enabled = enabled, onClick = onClick).padding(horizontal = 10.dp, vertical = 11.dp),
    )
}

/** A plain chatbox on the page, so "widgets" works here too. */
@Composable
private fun PageChat(onSubmit: (String) -> Unit) {
    var text by remember { mutableStateOf("") }
    val shape = CutCornerShape(topStart = 12.dp, bottomEnd = 12.dp)
    fun send() { val t = text; text = ""; if (t.isNotBlank()) onSubmit(t) }
    Box(
        Modifier
            .fillMaxWidth()
            .background(CapriColors.Panel.copy(alpha = Panels.alpha), shape)
            .border(1.5.dp, CapriColors.Cyan, shape)
            .padding(horizontal = 14.dp, vertical = 13.dp),
    ) {
        if (text.isEmpty()) Text("Talk to Capri…", color = CapriColors.Dim, fontSize = 15.sp)
        BasicTextField(
            value = text, onValueChange = { text = it }, singleLine = true,
            textStyle = TextStyle(color = CapriColors.Text, fontSize = 15.sp),
            cursorBrush = SolidColor(CapriColors.Cyan),
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
            keyboardActions = KeyboardActions(onSend = { send() }),
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

/** The show's green / crimson bars over [box], one 83 ms step at a time (2 steps). */
private fun DrawScope.widgetBars(step: Int, intensity: Float, seed: Int, box: Rect) {
    if (step > 1 || box.width <= 0f) return
    var i = 0
    fun rnd() = capriJitter(step * 7919 + seed, i++) * 0.5f + 0.5f
    repeat((3 + 9 * intensity * rnd()).roundToInt()) {
        val y = box.top + rnd() * box.height
        val h = size.height * (0.003f + 0.018f * rnd() * rnd())
        val len = size.width * (0.05f + 0.25f * rnd())
        val x = box.left + rnd() * box.width
        drawRect(if (rnd() < 0.55f) GLITCH_GREEN else GLITCH_CRIMSON, Offset(if (rnd() < 0.5f) x - len else x, y), Size(len, h))
    }
}

private const val HOLD_MS = 400L
