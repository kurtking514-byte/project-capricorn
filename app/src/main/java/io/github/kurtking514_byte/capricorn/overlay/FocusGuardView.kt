package io.github.kurtking514_byte.capricorn.overlay

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PorterDuff
import android.graphics.PorterDuffColorFilter
import android.graphics.RectF
import android.os.SystemClock
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import android.util.TypedValue
import android.view.MotionEvent
import android.view.View
import io.github.kurtking514_byte.capricorn.ui.CapriSkin
import kotlin.random.Random

/**
 * 5.4 guard, "she appears over it" (picked in preview/focus-lab.html): over a blocked app, mini Capri
 * glitches in at the bottom right, arms crossed, with her line in a black box. She holds for
 * [HOLD_MS], then the C3 red hit plays (full crimson 70 ms, gap 40 ms, slash 60 ms) while
 * [onHome] sends you to the home screen. Swallows every touch while it's up.
 */
@SuppressLint("ViewConstructor")
class FocusGuardView(context: Context, skin: CapriSkin?, private val line: String, private val onHome: () -> Unit, private val onDone: () -> Unit) : View(context) {

    private val her: Bitmap? = skin?.bitmap("arms_crossed_annoyed") ?: skin?.bitmap("neutral")
    private val born = SystemClock.uptimeMillis()
    private val calm = io.github.kurtking514_byte.capricorn.ui.Effects.let { it.init(context); !it.show }   // 10.3
    private var wentHome = false
    private var finished = false
    private val paint = Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG)
    private val green = Paint(paint).apply { colorFilter = PorterDuffColorFilter(GREEN, PorterDuff.Mode.SRC_IN) }
    private val crimson = Paint(paint).apply { colorFilter = PorterDuffColorFilter(CRIMSON, PorterDuff.Mode.SRC_IN) }
    private val fill = Paint(Paint.ANTI_ALIAS_FLAG)
    private val text = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(0xE6, 0xF4, 0xF4); textSize = sp(15f); isFakeBoldText = true }
    private val label = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { color = PINK; textSize = sp(9f); isFakeBoldText = true; letterSpacing = 0.2f }
    private val seed = Random.nextInt()

    private fun dp(v: Float) = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v, resources.displayMetrics)
    private fun sp(v: Float) = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, v, resources.displayMetrics)

    @SuppressLint("ClickableViewAccessibility")
    override fun onTouchEvent(event: MotionEvent): Boolean = true          // the app behind gets nothing

    override fun onDraw(canvas: Canvas) {
        val k = SystemClock.uptimeMillis() - born
        if (k >= HOLD_MS && !wentHome) { wentHome = true; onHome() }
        if (k >= HOLD_MS + HIT_END) {
            if (!finished) { finished = true; post(onDone) }
            return
        }
        if (k < HOLD_MS) drawHer(canvas, k) else if (!calm) drawHit(canvas, k - HOLD_MS)   // 10.3: no red hit when calm
        postInvalidateOnAnimation()
    }

    private fun drawHer(c: Canvas, k: Long) {
        val w = width.toFloat(); val h = height.toFloat()
        val bh = h * 0.30f
        val bw = her?.let { bh * it.width / it.height } ?: 0f
        val right = w - dp(10f)
        val bottom = h - dp(70f)
        val dst = RectF(right - bw, bottom - bh, right, bottom)
        val glitching = k < STEP                                           // appears: one 83 ms step split green / crimson
        her?.let { b ->
            if (glitching) {
                c.drawBitmap(b, null, RectF(dst).apply { offset(-dp(4f), 0f) }, green)
                c.drawBitmap(b, null, RectF(dst).apply { offset(dp(4f), 0f) }, crimson)
            }
            c.drawBitmap(b, null, RectF(dst).apply { if (glitching) offset(dp(2f), 0f) }, paint)
        }
        // her line in a black box with a crimson edge, left of her
        val boxW = (w * 0.52f).coerceAtMost(dp(220f))
        val pad = dp(10f)
        val layout = StaticLayout.Builder.obtain(line, 0, line.length, text, (boxW - 2 * pad).toInt())
            .setAlignment(Layout.Alignment.ALIGN_NORMAL).build()
        val boxH = layout.height + pad * 2 + dp(14f)
        val bx = (dst.left - boxW + dp(6f)).coerceAtLeast(dp(10f))
        val by = dst.top + bh * 0.18f
        if (glitching) { fill.color = GREEN; c.drawRect(bx - dp(4f), by, bx - dp(4f) + boxW, by + boxH, fill) }
        fill.color = Color.BLACK; c.drawRect(bx, by, bx + boxW, by + boxH, fill)
        fill.style = Paint.Style.STROKE; fill.strokeWidth = dp(1.5f); fill.color = CRIMSON
        c.drawRect(bx, by, bx + boxW, by + boxH, fill)
        fill.style = Paint.Style.FILL
        c.drawText("CAPRI //", bx + pad, by + pad + dp(8f), label)
        c.save(); c.translate(bx + pad, by + pad + dp(14f)); layout.draw(c); c.restore()
        if (glitching) bars(c, RectF(bx, dst.top, dst.right, dst.bottom))
    }

    private fun drawHit(c: Canvas, k: Long) {
        fill.color = PINK
        when {
            k < 70 -> c.drawRect(0f, 0f, width.toFloat(), height.toFloat(), fill)
            k in 110 until 170 -> {
                val w = width.toFloat(); val h = height.toFloat()
                val cy = h * 0.45f; val band = h * 0.12f
                c.drawPath(Path().apply {
                    moveTo(-w, cy + band * 1.6f); lineTo(2 * w, cy - band * 2.4f)
                    lineTo(2 * w, cy - band * 1.4f); lineTo(-w, cy + band * 2.6f); close()
                }, fill)
            }
        }
    }

    private fun bars(c: Canvas, box: RectF) {
        val r = Random(seed)
        repeat(4 + r.nextInt(8)) {
            val y = box.top + r.nextFloat() * box.height()
            val bh = height * (0.003f + 0.018f * r.nextFloat() * r.nextFloat())
            val len = width * (0.05f + 0.25f * r.nextFloat())
            val x = box.left + r.nextFloat() * box.width()
            fill.color = if (r.nextFloat() < 0.55f) GREEN else CRIMSON
            val x0 = if (r.nextBoolean()) x - len else x
            c.drawRect(x0, y, x0 + len, y + bh, fill)
        }
    }

    companion object {
        const val HOLD_MS = 1_150L
        private const val HIT_END = 190L
        private const val STEP = 83L
        private val GREEN = Color.rgb(0x00, 0xB1, 0x44)
        private val CRIMSON = Color.rgb(0xBC, 0x00, 0x2B)
        private val PINK = Color.rgb(0xFF, 0x3C, 0x68)
    }
}
