package io.github.kurtking514_byte.capricorn.ui

import android.os.SystemClock
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.statusBars
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.kurtking514_byte.capricorn.capri.Backup
import io.github.kurtking514_byte.capricorn.ui.theme.CapriColors

/**
 * 5.7: the backup / restore readout under the clock (designed in preview/backup-lab.html), same look as
 * the status scan: black panel, purple offset, crimson edge, each line struck by a bolt and split
 * green/crimson for 83 ms as it snaps in.
 * - SAVED: after the red hit, the lines of what went in + the file name; held 3.5 s, then 2 steps of bars.
 * - CONFIRM: now → file for each part, then RESTORE / CANCEL, held until you choose (anywhere else = cancel).
 * - RESTORED: after the red hit each line glitches to its new value, RESTORE turns into a green DONE; 2.6 s, then bars.
 */
object BackupUi {
    enum class Kind { SAVED, CONFIRM, RESTORED, CANCEL }

    data class State(
        val kind: Kind,
        val at: Long,
        val title: String,
        val tag: String,
        val rows: List<Backup.Row>,
        val foot: String? = null,
        val doneAt: Long = 0L,
        val cancelAt: Long = 0L,
    )

    var state by mutableStateOf<State?>(null)
        private set

    /** The RESTORE / CANCEL question is up. */
    val asking: Boolean get() = state?.kind == Kind.CONFIRM

    fun saved(rows: List<Backup.Row>, foot: String?) {
        state = State(Kind.SAVED, SystemClock.uptimeMillis(), "BACKUP //", "SAVED", rows, foot)
    }

    fun confirm(rows: List<Backup.Row>, tag: String) {
        state = State(Kind.CONFIRM, SystemClock.uptimeMillis(), "RESTORE //", tag, rows)
    }

    fun restored() {
        state = state?.takeIf { it.kind == Kind.CONFIRM }?.copy(kind = Kind.RESTORED, tag = "RESTORED", doneAt = SystemClock.uptimeMillis())
    }

    /** CANCEL / tap outside / Back: breaks into bars. */
    fun cancel() {
        state = state?.takeIf { it.kind == Kind.CONFIRM }?.copy(kind = Kind.CANCEL, cancelAt = SystemClock.uptimeMillis())
    }

    /** Leaving home: gone at once. */
    fun clear() { state = null }
}

private const val FIRST_AFTER_HIT = 110L       // SAVED: the panel comes in after the red hit
private const val ROW_GAP = 55L
private const val STEP_MS = 83L
private const val BOLT_MS = 90L
private const val BOLT_THICK_MS = 45L
private const val HOLD_MS = 3_500L
private const val RESTORED_HOLD_MS = 2_600L
private const val SWAP_AT = 110L               // RESTORED: first line swaps 110 ms after the hit, then every 45 ms
private const val SWAP_GAP = 45L
private val PURPLE = Color(0xFF37197B)
private val OFF = Color(0xFF4A4458)

private class Buttons { var ok = Rect.Zero; var no = Rect.Zero }

@Composable
fun BackupPanel(onRestore: () -> Unit, onCancel: () -> Unit) {
    val s = BackupUi.state ?: return
    val restore by rememberUpdatedState(onRestore)
    val cancel by rememberUpdatedState(onCancel)
    val first = if (s.kind == BackupUi.Kind.SAVED) FIRST_AFTER_HIT else 0L
    val n = s.rows.size
    val lastIn = first + (n - 1) * ROW_GAP
    val endAt = when (s.kind) {
        BackupUi.Kind.SAVED -> lastIn + HOLD_MS
        BackupUi.Kind.RESTORED -> s.doneAt - s.at + RESTORED_HOLD_MS
        BackupUi.Kind.CANCEL -> s.cancelAt - s.at
        BackupUi.Kind.CONFIRM -> Long.MAX_VALUE
    }
    var now by remember { mutableLongStateOf(SystemClock.uptimeMillis()) }
    LaunchedEffect(s) {
        while (true) {
            withFrameMillis { }
            now = SystemClock.uptimeMillis()
            if (endAt != Long.MAX_VALUE && now - s.at > endAt + 2 * STEP_MS) {
                if (BackupUi.state === s) BackupUi.clear()
                break
            }
        }
    }
    val measurer = rememberTextMeasurer(cacheSize = 48)
    val topInset = WindowInsets.statusBars.getTop(LocalDensity.current).toFloat()
    val buttons = remember { Buttons() }

    // while it asks, it takes every tap: RESTORE, or anything else = cancel
    val touch = if (s.kind == BackupUi.Kind.CONFIRM) Modifier.pointerInput(s) {
        detectTapGestures { p -> if (buttons.ok.contains(p)) restore() else cancel() }
    } else Modifier

    val calm = !Effects.show                                     // 10.3: fades instead of bolts, splits and bars
    Box(Modifier.fillMaxSize().then(touch)) {
        Canvas(Modifier.fillMaxSize().graphicsLayer {
            if (calm) {
                val k = now - s.at
                alpha = if (k >= endAt) 1f - ((k - endAt) / (2f * STEP_MS)).coerceIn(0f, 1f)
                        else ((k - first) / CALM_FADE_MS.toFloat()).coerceIn(0f, 1f)
            }
        }) {
            val k = now - s.at
            if (k < first) return@Canvas
            val W = size.width
            val px = W * 0.06f
            val pw = W * 0.88f
            val py = topInset + size.height * 0.15f
            val head = 32.dp.toPx()
            val lh = 52.dp.toPx()
            val extra = 16.dp.toPx()
            val tops = s.rows.runningFold(0f) { acc, r -> acc + lh + (if (r.sub != null) extra else 0f) }
            val asks = s.kind != BackupUi.Kind.SAVED
            val foot = when { asks -> 58.dp.toPx(); s.foot != null -> 30.dp.toPx(); else -> 8.dp.toPx() }
            val ph = head + 6.dp.toPx() + tops.last() + foot
            val x0 = px + 14.dp.toPx()
            val textW = pw - 28.dp.toPx()

            if (k >= endAt && !calm) {                          // break into bars, 2 steps
                val step = ((k - endAt) / STEP_MS).toInt()
                var i = 0
                fun r() = capriJitter(step * 31 + s.at.toInt(), i++) * 0.5f + 0.5f
                repeat(if (step == 0) 14 else 7) {
                    drawRect(
                        if (r() < 0.55f) GLITCH_GREEN else GLITCH_CRIMSON,
                        Offset(px + r() * pw * 0.7f, py + r() * ph),
                        Size(W * (0.1f + 0.35f * r()), size.height * (0.004f + 0.016f * r() * r())),
                    )
                }
                return@Canvas
            }

            // panel (snaps in: one 83 ms step with green + crimson copies peeking out)
            val o = 4.dp.toPx()
            drawRect(PURPLE, Offset(px + o, py + o), Size(pw, ph))
            if (!calm && k - first < STEP_MS) {
                drawRect(GLITCH_GREEN, Offset(px - o, py), Size(pw, ph))
                drawRect(GLITCH_CRIMSON, Offset(px + o, py + ph * 0.3f), Size(pw, ph * 0.25f))
            }
            drawRect(Color.Black, Offset(px, py), Size(pw, ph))
            drawRect(GLITCH_CRIMSON, Offset(px, py), Size(pw, ph), style = Stroke(2.dp.toPx()))
            drawRect(GLITCH_CRIMSON, Offset(px, py + head), Size(pw, 2.dp.toPx()))
            readoutText(measurer, s.title, x0, py + 8.dp.toPx(), 14.sp, CapriColors.Pink)
            val tagColor = if (s.kind == BackupUi.Kind.RESTORED || s.kind == BackupUi.Kind.SAVED) GLITCH_GREEN else CapriColors.Dim
            val tw = readoutMeasure(measurer, s.tag, 11.sp, tagColor, FontFamily.Monospace, textW / 2).size.width
            readoutText(measurer, s.tag, px + pw - 12.dp.toPx() - tw, py + 10.dp.toPx(), 11.sp, tagColor, FontFamily.Monospace, textW / 2)

            val doneK = if (s.kind == BackupUi.Kind.RESTORED) now - s.doneAt else -1L
            s.rows.forEachIndexed { i, row ->
                val at = first + i * ROW_GAP
                if (k < at) return@forEachIndexed
                val ki = k - at
                val top = py + head + 10.dp.toPx() + tops[i]
                val valueY = top + 14.dp.toPx()
                if (!calm && ki < BOLT_MS) readoutBolt(i * 31 + s.at.toInt(), x0 + 40.dp.toPx(), valueY + 10.dp.toPx(), W, ki < BOLT_THICK_MS)
                readoutText(measurer, row.label, x0, top, 11.sp, CapriColors.Dim, FontFamily.Monospace, textW)
                val swapAt = SWAP_AT + i * SWAP_GAP
                val swapped = doneK >= swapAt
                val value = if (swapped) row.done else row.value
                if (!calm && (ki < STEP_MS || (swapped && doneK < swapAt + STEP_MS))) {
                    readoutText(measurer, value, x0 - 4.dp.toPx(), valueY, 22.sp, GLITCH_GREEN, maxW = textW)
                    readoutText(measurer, value, x0 + 4.dp.toPx(), valueY, 22.sp, GLITCH_CRIMSON, maxW = textW)
                    return@forEachIndexed
                }
                val restored = doneK >= 0
                val color = when { row.bad && !restored -> GLITCH_CRIMSON; row.dim && !restored -> CapriColors.Dim; else -> CapriColors.Text }
                readoutText(measurer, value, x0, valueY, 22.sp, color, maxW = textW)
                row.sub?.let { sub ->
                    if (!(restored && row.done == "SAME")) readoutText(measurer, sub, x0, valueY + 30.dp.toPx(), 11.sp,
                        if (row.bad) GLITCH_CRIMSON else CapriColors.Dim, FontFamily.Monospace, textW)
                }
            }

            val fy = py + head + 6.dp.toPx() + tops.last()
            if (k < lastIn + STEP_MS) return@Canvas
            if (!asks) {
                s.foot?.let { readoutText(measurer, "→ $it", x0, fy + 6.dp.toPx(), 11.sp, GLITCH_GREEN, FontFamily.Monospace, textW) }
                return@Canvas
            }
            // RESTORE (crimson; green DONE once it's done) and CANCEL
            val gap = 12.dp.toPx()
            val bw = (pw - 3 * gap) / 2
            val bh = 36.dp.toPx()
            val by = fy + 10.dp.toPx()
            buttons.ok = Rect(Offset(px + gap, by), Size(bw, bh))
            buttons.no = Rect(Offset(px + 2 * gap + bw, by), Size(bw, bh))
            val done = s.kind == BackupUi.Kind.RESTORED
            drawRect(if (done) GLITCH_GREEN else GLITCH_CRIMSON, buttons.ok.topLeft, buttons.ok.size)
            drawRect(OFF, buttons.no.topLeft, buttons.no.size, style = Stroke(1.dp.toPx()))
            readoutCentered(measurer, if (done) "DONE" else "RESTORE", buttons.ok, Color.Black)
            readoutCentered(measurer, "CANCEL", buttons.no, if (done) OFF else CapriColors.Text)
        }
    }
}

/** A bolt from the top of the screen onto a line. */
internal fun DrawScope.readoutBolt(seed: Int, nearX: Float, ty: Float, W: Float, thick: Boolean) {
    var n = 0
    fun r() = capriJitter(seed, n++) * 0.5f + 0.5f
    val tx = nearX + r() * W * 0.4f
    val sx = tx + (r() - 0.5f) * W * 0.5f
    val path = Path().apply {
        moveTo(sx, 0f)
        for (q in 1 until 7) {
            val f = q / 7f
            lineTo(sx + (tx - sx) * f + (r() - 0.5f) * W * 0.1f * (1 - f), ty * f)
        }
        lineTo(tx, ty)
    }
    drawPath(path, CapriColors.Pink, style = Stroke((if (thick) 4f else 2.5f).dp.toPx(), join = StrokeJoin.Miter))
}

internal fun readoutMeasure(m: TextMeasurer, s: String, size: TextUnit, color: Color, family: FontFamily, maxW: Float) =
    m.measure(
        s, TextStyle(fontFamily = family, fontSize = size, color = color, letterSpacing = 0.04.sp),
        overflow = TextOverflow.Ellipsis, maxLines = 1,
        constraints = Constraints(maxWidth = maxW.toInt().coerceAtLeast(1)),
    )

/** Draws [s] with its top-left at (x, y), one line, cut with "…" past [maxW]. */
internal fun DrawScope.readoutText(
    m: TextMeasurer, s: String, x: Float, y: Float, size: TextUnit, color: Color,
    family: FontFamily = FAN_FONT, maxW: Float = this.size.width,
) {
    drawText(readoutMeasure(m, s, size, color, family, maxW), topLeft = Offset(x, y))
}

internal fun DrawScope.readoutCentered(m: TextMeasurer, s: String, box: Rect, color: Color) {
    val r = readoutMeasure(m, s, 14.sp, color, FAN_FONT, box.width)
    drawText(r, topLeft = Offset(box.center.x - r.size.width / 2f, box.center.y - r.size.height / 2f))
}
