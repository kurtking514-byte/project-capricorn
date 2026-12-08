package io.github.kurtking514_byte.capricorn.ui

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.lerp
import androidx.compose.ui.unit.sp
import io.github.kurtking514_byte.capricorn.ui.theme.CapriColors

/*
 * 10.4: the calm home's chat (preview/home-lab.html, approved 2026-12-08). A small round button with a
 * crimson ring at the bottom middle grows into the type box (0.55 s, the preview's soft curve) and the
 * keyboard comes up; Capri glitches away from her spot and back in small at the top while you type,
 * and the same in reverse when it closes.
 */

/** The preview's soft curve, cubic-bezier(.32, .72, 0, 1). */
internal val CALM_EASE = CubicBezierEasing(0.32f, 0.72f, 0f, 1f)
internal const val CHAT_MORPH_MS = 550

/** Capri's hop: glitch out at her spot, then in at the other one (preview: 0.14 s + 0.16 s). */
internal const val HOP_OUT_MS = 140L
internal const val HOP_IN_MS = 160L
internal const val HOP_MS = HOP_OUT_MS + HOP_IN_MS
/** While typing she stands small at the top left (preview: scale .44 from the top-left corner). */
internal const val SMALL_SCALE = 0.44f
/** 10.8: lying on the type box, her length is this much of the screen width (preview: .68). */
internal const val LIE_WIDTH = 0.68f
/** 10.8: how tall she is lying down, hair top to the box, as a part of her frame (her lie frames: .30 to .93). */
internal const val LIE_TOP = 0.63f
/** 10.8: the resting "Talk to Capri" pill (preview: 200 x 48). */
private val PILL_W = 200.dp
private val PILL_H = 48.dp

/**
 * The round chat button ([m] = 0) that grows into the type box ([m] = 1). Collapsed, a tap calls
 * [onOpen]; open, it holds the text field and the send button.
 */
@Composable
internal fun ChatBox(
    m: Float,
    fullWidth: Dp,
    value: String,
    onValueChange: (String) -> Unit,
    readOnly: Boolean,
    placeholder: String,
    transformation: VisualTransformation,
    focus: FocusRequester,
    onFocused: () -> Unit,
    onOpen: () -> Unit,
    onSend: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val shape = RoundedCornerShape(50)
    Box(
        modifier
            .size(lerp(PILL_W, fullWidth, m), lerp(PILL_H, 52.dp, m))
            .clip(shape)
            .background(Color.Black.copy(alpha = maxOf(Panels.glass, 0.35f)), shape)     // 10.6: dark glass
            .border(1.dp, GlassEdge, shape)                                               // 10.8: thin white edge, no crimson ring
            .then(
                if (m < 0.02f) Modifier.clickable(
                    interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onOpen,
                ) else Modifier
            ),
        contentAlignment = Alignment.Center,
    ) {
        // 10.8: the chat mark + "Talk to Capri", fading out as it opens
        if (m < 0.5f) Row(
            Modifier.graphicsLayer { alpha = (1f - m * 4f).coerceIn(0f, 1f) },
            verticalAlignment = Alignment.CenterVertically,
        ) {
        Canvas(Modifier.size(20.dp)) {
            val u = size.width / 26f
            val p = Path().apply {
                moveTo(13 * u, 4.5f * u)
                cubicTo(8 * u, 4.5f * u, 4 * u, 7.7f * u, 4 * u, 11.8f * u)
                cubicTo(4 * u, 14.1f * u, 5.3f * u, 16.2f * u, 7.3f * u, 17.5f * u)
                lineTo(6.5f * u, 21.5f * u); lineTo(11.1f * u, 19.1f * u)
                cubicTo(11.7f * u, 19.2f * u, 12.4f * u, 19.3f * u, 13 * u, 19.3f * u)
                cubicTo(18 * u, 19.3f * u, 22 * u, 16 * u, 22 * u, 11.9f * u)
                cubicTo(22 * u, 7.8f * u, 18 * u, 4.5f * u, 13 * u, 4.5f * u)
                close()
            }
            drawPath(p, Color.White, style = Stroke(1.8f * u, cap = StrokeCap.Round, join = StrokeJoin.Round))
        }
        Spacer(Modifier.width(9.dp))
        Text("Talk to Capri", color = Color.White.copy(alpha = 0.9f), fontSize = 15.sp, maxLines = 1)
        }
        // the text field + send, fading in once it has room
        if (m > 0.02f) Row(
            Modifier
                .fillMaxSize()
                .graphicsLayer { alpha = ((m - 0.3f) / 0.7f).coerceIn(0f, 1f) }
                .padding(start = 18.dp, end = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            BasicTextField(
                value = value,
                onValueChange = onValueChange,
                readOnly = readOnly,
                singleLine = true,
                visualTransformation = transformation,
                textStyle = TextStyle(color = Color.White, fontSize = 16.sp),
                cursorBrush = SolidColor(CapriColors.Pink),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                keyboardActions = KeyboardActions(onSend = { onSend() }),
                modifier = Modifier
                    .weight(1f)
                    .focusRequester(focus)
                    .onFocusChanged { if (it.isFocused) onFocused() },
                decorationBox = { field ->
                    Box(contentAlignment = Alignment.CenterStart) {
                        if (value.isEmpty()) Text(placeholder, color = Color.White.copy(alpha = 0.6f), fontSize = 16.sp, maxLines = 1)
                        field()
                    }
                },
            )
            Spacer(Modifier.width(8.dp))
            Box(
                Modifier
                    .size(38.dp)
                    .clip(CircleShape)
                    .background(CapriColors.Pink)
                    .clickable(onClick = onSend),
                contentAlignment = Alignment.Center,
            ) {
                Canvas(Modifier.size(18.dp)) {               // the up arrow
                    val u = size.width / 18f
                    val p = Path().apply {
                        moveTo(9 * u, 15 * u); lineTo(9 * u, 3 * u)
                        moveTo(4 * u, 8 * u); lineTo(9 * u, 3 * u); lineTo(14 * u, 8 * u)
                    }
                    drawPath(p, Color.White, style = Stroke(2.2f * u, cap = StrokeCap.Round, join = StrokeJoin.Round))
                }
            }
        }
    }
}

/** One moment of the preview's strip keyframes: what's left of her (insets), the shift and the fade. */
private class HopStrip(val top: Float, val bottom: Float, val shiftDp: Float, val alpha: Float)

private fun mix(a: Float, b: Float, f: Float) = a + (b - a) * f

/** Linear between the keyframes 0 / 30 / 60 / 100 % (opacity only has 0 / 60 / 100 %). [p] 0 = whole, 1 = gone. */
private fun stripAt(p: Float): HopStrip {
    val top = floatArrayOf(0f, 0.08f, 0.30f, 0.50f)
    val bot = floatArrayOf(0f, 0.30f, 0.22f, 0.50f)
    val dx = floatArrayOf(0f, -6f, 6f, 0f)
    val keys = floatArrayOf(0f, 0.3f, 0.6f, 1f)
    val i = when { p < 0.3f -> 0; p < 0.6f -> 1; else -> 2 }
    val f = ((p - keys[i]) / (keys[i + 1] - keys[i])).coerceIn(0f, 1f)
    val a = if (p < 0.6f) mix(1f, 0.8f, p / 0.6f) else mix(0.8f, 0f, (p - 0.6f) / 0.4f)
    return HopStrip(mix(top[i], top[i + 1], f), mix(bot[i], bot[i + 1], f), mix(dx[i], dx[i + 1], f), a)
}

/**
 * Capri's hop glitch ([k] = ms since the hop started, Long.MAX_VALUE = none): soft strips closing to
 * the middle with a thin crimson / green split, then the same backwards at her new spot, plus light
 * bars (60 %, 35 %) in 45 ms steps in each half. Her own glitch, so it plays with effects CALM too.
 */
internal fun Modifier.hopGlitch(k: () -> Long): Modifier = drawWithContent {
    val ms = k()
    if (ms >= HOP_MS) { drawContent(); return@drawWithContent }
    val out = ms < HOP_OUT_MS
    val p = if (out) ms / HOP_OUT_MS.toFloat() else 1f - (ms - HOP_OUT_MS) / HOP_IN_MS.toFloat()
    val s = stripAt(p.coerceIn(0f, 1f))
    val all = Rect(Offset(-size.width, -size.height), Size(size.width * 3, size.height * 3))
    val split = 3.dp.toPx()
    clipRect(top = size.height * s.top, bottom = size.height * (1f - s.bottom)) {
        translate(left = s.shiftDp.dp.toPx()) {
            this@drawWithContent.hopCopy(all, GLITCH_GREEN, -split, s.alpha)
            this@drawWithContent.hopCopy(all, GLITCH_CRIMSON, split, s.alpha)
            drawContext.canvas.saveLayer(all, Paint().apply { alpha = s.alpha })
            this@drawWithContent.drawContent()
            drawContext.canvas.restore()
        }
    }
    // light bars over where she stands
    val phaseMs = if (out) ms else ms - HOP_OUT_MS
    val bars = floatArrayOf(0.6f, 0.35f, 0f).getOrElse((phaseMs / 45L).toInt()) { 0f }
    if (bars > 0f) {
        val seed = (phaseMs / 45L).toInt() * 31 + (if (out) 0 else 17)
        var n = 0
        fun r() = capriJitter(seed, n++) * 0.5f + 0.5f
        repeat(5) {
            drawRect(
                (if (r() < 0.5f) GLITCH_GREEN else GLITCH_CRIMSON).copy(alpha = bars),
                Offset(size.width * (0.3f + 0.3f * r()), size.height * (0.2f + 0.7f * r())),
                Size(size.width * (0.08f + 0.18f * r()), size.height * (0.004f + 0.01f * r())),
            )
        }
    }
}

/** Her drawing tinted one color, shifted sideways (the split copies behind her). */
private fun ContentDrawScope.hopCopy(all: Rect, color: Color, dx: Float, alpha: Float) {
    drawContext.canvas.saveLayer(all, Paint().apply { colorFilter = ColorFilter.tint(color, BlendMode.SrcIn); this.alpha = alpha * 0.8f })
    translate(left = dx) { this@hopCopy.drawContent() }
    drawContext.canvas.restore()
}
