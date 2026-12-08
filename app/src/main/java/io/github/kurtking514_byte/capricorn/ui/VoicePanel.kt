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
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.kurtking514_byte.capricorn.capri.BrainModel
import io.github.kurtking514_byte.capricorn.capri.VoiceModel
import io.github.kurtking514_byte.capricorn.capri.VoiceModel.State
import io.github.kurtking514_byte.capricorn.ui.theme.CapriColors

/**
 * 6.1: the VOICE readout under the clock (chat "voice"; designed in preview/voice-lab.html). Same look
 * as the status scan / backup panels. Shows the model, then the download (% + 10 blocks + MB), live.
 * On mobile data it asks first with DOWNLOAD / CANCEL. READY holds 3 s, a failure 3.5 s, then bars.
 * While it's up it takes every tap: outside = it goes (the download keeps going).
 * 7.1: the same panel shows the brain download (chat "brain"): [VoiceUi.kind].
 */
enum class ModelKind { VOICE, BRAIN }

object VoiceUi {
    var kind by mutableStateOf(ModelKind.VOICE)
        private set
    var visible by mutableStateOf(false)
        private set
    var shownAt by mutableLongStateOf(0L)
        private set
    var leavingAt by mutableLongStateOf(0L)
        private set

    fun show(k: ModelKind = ModelKind.VOICE) {
        if (visible && leavingAt == 0L && kind == k) return
        kind = k
        visible = true
        shownAt = SystemClock.uptimeMillis()
        leavingAt = 0L
    }

    /** 2 steps of bars, then gone. */
    fun leave() {
        if (visible && leavingAt == 0L) leavingAt = SystemClock.uptimeMillis()
    }

    fun clear() {
        visible = false
        leavingAt = 0L
    }
}

private const val ROW_GAP = 55L
private const val STEP_MS = 83L
private const val BOLT_MS = 90L
private const val BOLT_THICK_MS = 45L
private const val READY_HOLD_MS = 3_000L
private const val FAIL_HOLD_MS = 3_500L
private val PURPLE = Color(0xFF37197B)
private val OFF = Color(0xFF4A4458)
private val SEG_OFF = Color(0xFF1C1824)

private class VoiceButtons { var ok = Rect.Zero; var no = Rect.Zero }

private class VRow(val label: String, val value: String, val sub: String?, val color: Color, val blocks: Int = -1)

/** What the readout shows for the download it's about: 6.1 voice model or 7.1 brain. */
private class DView(
    val state: State, val fail: VoiceModel.Fail?, val percent: Int, val gotMb: Int, val totalMb: Int, val changedAt: Long,
    val title: String, val model: String, val sizeMb: Int, val checking: String, val checkingSub: String, val readySub: String, val retry: String,
)

private fun view(): DView = if (VoiceUi.kind == ModelKind.BRAIN) DView(
    BrainModel.state, BrainModel.fail, BrainModel.percent, BrainModel.gotMb, BrainModel.totalMb, BrainModel.changedAt,
    "BRAIN //", "QWEN 2.5 · 0.5B", BrainModel.SIZE_MB, "CHECKING", "MAKING SURE IT'S WHOLE", "JUST TALK TO ME", "SAY \"BRAIN\" · PICKS UP FROM HERE",
) else DView(
    VoiceModel.state, VoiceModel.fail, VoiceModel.percent, VoiceModel.gotMb, VoiceModel.totalMb, VoiceModel.changedAt,
    "VOICE //", "SMALL US ENGLISH", VoiceModel.SIZE_MB, "UNPACKING", "CHECKING IT WORKS", "HOLD ME AND TALK", "SAY \"VOICE\" TO RETRY",
)

private fun rows(d: DView): List<VRow> {
    val model = VRow("MODEL", d.model, "OFFLINE · ~${d.sizeMb} MB · ONCE", CapriColors.Text)
    val second = when (d.state) {
        State.ASKING -> VRow("CONNECTION", "MOBILE DATA", "${d.sizeMb} MB OF YOUR DATA", GLITCH_CRIMSON)
        State.DOWNLOADING -> VRow("DOWNLOAD", "${d.percent}%", "${d.gotMb} OF ${d.totalMb} MB", CapriColors.Text, d.percent / 10)
        State.UNPACKING -> VRow("DOWNLOAD", d.checking, d.checkingSub, CapriColors.Text, 10)
        State.READY -> VRow("STATUS", "READY", d.readySub, GLITCH_GREEN)
        State.ERROR -> VRow(
            "DOWNLOAD",
            when (d.fail) {
                VoiceModel.Fail.NO_INTERNET -> "NO INTERNET"
                VoiceModel.Fail.NO_SPACE -> "NO SPACE"
                else -> "BROKE AT ${d.percent}%"
            },
            d.retry, GLITCH_CRIMSON,
        )
        State.NONE -> VRow("DOWNLOAD", "NOT YET", null, CapriColors.Dim)
    }
    return listOf(model, second)
}

@Composable
fun VoicePanel(onConfirm: () -> Unit, onCancelAsk: () -> Unit, onTapOutside: () -> Unit) {
    if (!VoiceUi.visible) return
    val confirm by rememberUpdatedState(onConfirm)
    val cancelAsk by rememberUpdatedState(onCancelAsk)
    val outside by rememberUpdatedState(onTapOutside)
    val shownAt = VoiceUi.shownAt
    var now by remember { mutableLongStateOf(SystemClock.uptimeMillis()) }
    LaunchedEffect(shownAt) {
        while (true) {
            withFrameMillis { }
            now = SystemClock.uptimeMillis()
            // READY / failure hold a few seconds; a cancelled question goes at once
            val d = view()
            val since = now - maxOf(shownAt, d.changedAt)
            when (d.state) {
                State.READY -> if (since > READY_HOLD_MS) VoiceUi.leave()
                State.ERROR -> if (since > FAIL_HOLD_MS) VoiceUi.leave()
                State.NONE -> VoiceUi.leave()
                else -> Unit
            }
            val l = VoiceUi.leavingAt
            if (l != 0L && now - l > 2 * STEP_MS) { VoiceUi.clear(); break }
            if (!VoiceUi.visible) break
        }
    }
    val measurer = rememberTextMeasurer(cacheSize = 32)
    val topInset = WindowInsets.statusBars.getTop(LocalDensity.current).toFloat()
    val buttons = remember { VoiceButtons() }
    val leaving = VoiceUi.leavingAt != 0L

    Box(
        Modifier.fillMaxSize().then(
            if (leaving) Modifier else Modifier.pointerInput(shownAt) {
                detectTapGestures { p ->
                    if (view().state == State.ASKING) {
                        if (buttons.ok.contains(p)) confirm() else cancelAsk()
                    } else outside()
                }
            }
        )
    ) {
        val calm = !Effects.show                                 // 10.3: fades instead of bolts, splits and bars
        Canvas(Modifier.fillMaxSize().graphicsLayer {
            if (calm) {
                val l = VoiceUi.leavingAt
                alpha = if (l != 0L) 1f - ((now - l) / (2f * STEP_MS)).coerceIn(0f, 1f)
                        else ((now - shownAt) / CALM_FADE_MS.toFloat()).coerceIn(0f, 1f)
            }
        }) {
            val k = now - shownAt
            val d = view()
            val list = rows(d)
            val asking = d.state == State.ASKING
            val W = size.width
            val px = W * 0.06f
            val pw = W * 0.88f
            val py = topInset + size.height * 0.15f
            val head = 32.dp.toPx()
            val lh = 68.dp.toPx()
            val foot = if (asking) 58.dp.toPx() else 10.dp.toPx()
            val ph = head + 6.dp.toPx() + list.size * lh + foot
            val x0 = px + 14.dp.toPx()
            val textW = pw - 28.dp.toPx()

            val l = VoiceUi.leavingAt
            if (l != 0L && !calm) {                               // break into bars, 2 steps
                val step = ((now - l) / STEP_MS).toInt()
                var i = 0
                fun r() = capriJitter(step * 31 + l.toInt(), i++) * 0.5f + 0.5f
                repeat(if (step == 0) 14 else 7) {
                    drawRect(
                        if (r() < 0.55f) GLITCH_GREEN else GLITCH_CRIMSON,
                        Offset(px + r() * pw * 0.7f, py + r() * ph),
                        Size(W * (0.1f + 0.35f * r()), size.height * (0.004f + 0.016f * r() * r())),
                    )
                }
                return@Canvas
            }

            val o = 4.dp.toPx()
            drawRect(PURPLE, Offset(px + o, py + o), Size(pw, ph))
            if (!calm && k < STEP_MS) {                           // snaps in with green + crimson copies
                drawRect(GLITCH_GREEN, Offset(px - o, py), Size(pw, ph))
                drawRect(GLITCH_CRIMSON, Offset(px + o, py + ph * 0.3f), Size(pw, ph * 0.25f))
            }
            drawRect(Color.Black, Offset(px, py), Size(pw, ph))
            drawRect(GLITCH_CRIMSON, Offset(px, py), Size(pw, ph), style = Stroke(2.dp.toPx()))
            drawRect(GLITCH_CRIMSON, Offset(px, py + head), Size(pw, 2.dp.toPx()))
            readoutText(measurer, d.title, x0, py + 8.dp.toPx(), 14.sp, CapriColors.Pink)
            val tag = when (d.state) { State.READY -> "ON"; State.ERROR -> "FAILED"; else -> "OFFLINE" }
            val tagColor = when (d.state) { State.READY -> GLITCH_GREEN; State.ERROR -> GLITCH_CRIMSON; else -> CapriColors.Dim }
            val tw = readoutMeasure(measurer, tag, 11.sp, tagColor, FontFamily.Monospace, textW / 2).size.width
            readoutText(measurer, tag, px + pw - 12.dp.toPx() - tw, py + 10.dp.toPx(), 11.sp, tagColor, FontFamily.Monospace, textW / 2)

            // the status line glitches for one step whenever it changes (downloading → ready, …)
            val changedK = now - d.changedAt
            list.forEachIndexed { i, row ->
                val at = i * ROW_GAP
                if (k < at) return@forEachIndexed
                val ki = k - at
                val top = py + head + 10.dp.toPx() + i * lh
                val valueY = top + 14.dp.toPx()
                if (!calm && ki < BOLT_MS) readoutBolt(i * 31 + shownAt.toInt(), x0 + 40.dp.toPx(), valueY + 10.dp.toPx(), W, ki < BOLT_THICK_MS)
                readoutText(measurer, row.label, x0, top, 11.sp, CapriColors.Dim, FontFamily.Monospace, textW)
                val split = !calm && (ki < STEP_MS || (i == 1 && d.changedAt > shownAt && changedK < STEP_MS))
                if (split) {
                    readoutText(measurer, row.value, x0 - 4.dp.toPx(), valueY, 22.sp, GLITCH_GREEN, maxW = textW)
                    readoutText(measurer, row.value, x0 + 4.dp.toPx(), valueY, 22.sp, GLITCH_CRIMSON, maxW = textW)
                    return@forEachIndexed
                }
                readoutText(measurer, row.value, x0, valueY, 22.sp, row.color, maxW = textW)
                if (row.blocks >= 0) {                            // 10 green blocks, right of the %
                    val vw = readoutMeasure(measurer, row.value, 22.sp, row.color, FAN_FONT, textW).size.width
                    val bx = x0 + vw + 14.dp.toPx()
                    val sw = 9.dp.toPx(); val sh = 16.dp.toPx(); val sg = 3.dp.toPx()
                    for (j in 0 until 10) drawRect(if (j < row.blocks) GLITCH_GREEN else SEG_OFF, Offset(bx + j * (sw + sg), valueY + 8.dp.toPx()), Size(sw, sh))
                }
                row.sub?.let {
                    readoutText(measurer, it, x0, valueY + 30.dp.toPx(), 11.sp,
                        if (row.color == GLITCH_CRIMSON) GLITCH_CRIMSON else CapriColors.Dim, FontFamily.Monospace, textW)
                }
            }

            if (asking && k >= ROW_GAP + STEP_MS) {               // DOWNLOAD (crimson) / CANCEL
                val fy = py + head + 6.dp.toPx() + list.size * lh
                val gap = 12.dp.toPx()
                val bw = (pw - 3 * gap) / 2
                val bh = 36.dp.toPx()
                val by = fy + 10.dp.toPx()
                buttons.ok = Rect(Offset(px + gap, by), Size(bw, bh))
                buttons.no = Rect(Offset(px + 2 * gap + bw, by), Size(bw, bh))
                drawRect(GLITCH_CRIMSON, buttons.ok.topLeft, buttons.ok.size)
                drawRect(OFF, buttons.no.topLeft, buttons.no.size, style = Stroke(1.dp.toPx()))
                readoutCentered(measurer, "DOWNLOAD", buttons.ok, Color.Black)
                readoutCentered(measurer, "CANCEL", buttons.no, CapriColors.Text)
            } else {
                buttons.ok = Rect.Zero
                buttons.no = Rect.Zero
            }
        }
    }
}
