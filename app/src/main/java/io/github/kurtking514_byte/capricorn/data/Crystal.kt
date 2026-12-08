package io.github.kurtking514_byte.capricorn.data

import android.content.ComponentName
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.PorterDuff
import android.graphics.PorterDuffColorFilter
import android.graphics.drawable.AdaptiveIconDrawable
import android.os.Build
import androidx.compose.runtime.mutableStateMapOf
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Crystal icons (preview `preview/home-lab.html`): an app's symbol as see-through glass, kept as three small
 * alpha masks so the home screen can colour them with the wallpaper's colour at draw time:
 * [fill] = the symbol itself (drawn faint), [light] = its thin outline + one diagonal light streak (drawn bright),
 * [glow] = a soft blurred copy behind it.
 */
class Crystal(val fill: ImageBitmap, val light: ImageBitmap, val glow: ImageBitmap)

/**
 * Crystal icons are built one by one in the background the first time an icon shows (never while the app list
 * loads: that has to stay quick), two at a time, and kept for as long as Capri runs.
 */
object Crystals {
    private val cache = mutableStateMapOf<String, Crystal?>()     // not in it = not built yet; null = old-style icon
    private val pending = HashSet<String>()
    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    private val worker = Dispatchers.Default.limitedParallelism(2)

    /** True once [app]'s icon has been looked at (read as Compose state). */
    fun known(app: AppEntry): Boolean = cache.containsKey(app.key)
    fun get(app: AppEntry): Crystal? = cache[app.key]

    /** Every build runs to the end, even if its icon scrolls or slides away meanwhile (else it would never be retried). */
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    fun build(context: Context, app: AppEntry) {
        if (cache.containsKey(app.key) || !pending.add(app.key)) return
        val ctx = context.applicationContext
        scope.launch {
            val made = withContext(worker) {
                runCatching {
                    val d = ctx.packageManager.getActivityIcon(ComponentName(app.packageName, app.activityName))
                    symbolOf(d, (48 * ctx.resources.displayMetrics.density).toInt())
                }.getOrNull()
            }
            cache[app.key] = made
            pending.remove(app.key)
        }
    }

    /**
     * The icon's symbol: Android 13+ monochrome icon (white), else the adaptive icon's front layer in grey.
     * Old-style icons: null (they keep their own icon).
     */
    private fun symbolOf(d: android.graphics.drawable.Drawable, s: Int): Crystal? {
        if (d !is AdaptiveIconDrawable) return null
        val mono = if (Build.VERSION.SDK_INT >= 33) d.monochrome else null
        val layer = (mono ?: d.foreground ?: return null).mutate()
        val out = Bitmap.createBitmap(s, s, Bitmap.Config.ARGB_8888)
        layer.setBounds(-s / 4, -s / 4, s + s / 4, s + s / 4)   // layers are 108 dp, the visible part is the middle 72
        layer.colorFilter = if (mono != null) PorterDuffColorFilter(android.graphics.Color.WHITE, PorterDuff.Mode.SRC_IN)
        else ColorMatrixColorFilter(ColorMatrix().apply { setSaturation(0f) })
        layer.draw(Canvas(out))
        return crystalOf(out, mono != null)
    }
}

/**
 * Builds the masks from a square symbol bitmap. [mono]: Android's monochrome icon (alpha is the shape); otherwise
 * a grey front layer, where darker parts count less so some of its detail survives.
 */
internal fun crystalOf(src: Bitmap, mono: Boolean): Crystal {
    val s = src.width
    val px = IntArray(s * s).also { src.getPixels(it, 0, s, 0, 0, s, s) }
    val a = FloatArray(s * s) { i ->
        val c = px[i]
        val al = (c ushr 24) / 255f
        if (mono) al else {
            val lum = ((c shr 16 and 255) * 0.3f + (c shr 8 and 255) * 0.59f + (c and 255) * 0.11f) / 255f
            al * (0.35f + 0.65f * lum)
        }
    }
    // outline: the shape minus a slightly shrunk copy of it (about 1 dp)
    val inner = minFilter(a, s, max(1, (s / 48f).roundToInt()))
    // one light streak running across, from top-left to bottom-right, a little above the middle
    val light = FloatArray(s * s) { i ->
        val x = i % s; val y = i / s
        val t = (x + y) / (2f * s)
        val streak = a[i] * max(0f, 1f - abs(t - 0.46f) / 0.08f) * 0.8f
        max((a[i] - inner[i]).coerceAtLeast(0f), streak)
    }
    val glow = a.copyOf().also { g -> repeat(3) { boxBlur(g, s, max(2, s / 16)) } }
    return Crystal(mask(a, s), mask(light, s), mask(glow, s))
}

/** An alpha-only (ALPHA_8) bitmap: small, and drawn in whatever colour the paint has. */
private fun mask(v: FloatArray, s: Int): ImageBitmap {
    val argb = IntArray(s * s) { i -> ((v[i].coerceIn(0f, 1f) * 255f).roundToInt() shl 24) or 0xFFFFFF }
    return Bitmap.createBitmap(argb, s, s, Bitmap.Config.ARGB_8888).extractAlpha().asImageBitmap()
}

/** Each value becomes the smallest one within [r] (a square window), done as two passes. */
private fun minFilter(v: FloatArray, s: Int, r: Int): FloatArray {
    val tmp = FloatArray(v.size)
    for (y in 0 until s) for (x in 0 until s) {
        var m = 1f
        for (k in -r..r) m = min(m, v[y * s + (x + k).coerceIn(0, s - 1)])
        tmp[y * s + x] = m
    }
    val out = FloatArray(v.size)
    for (y in 0 until s) for (x in 0 until s) {
        var m = 1f
        for (k in -r..r) m = min(m, tmp[(y + k).coerceIn(0, s - 1) * s + x])
        out[y * s + x] = m
    }
    return out
}

/** Box blur in place, horizontal then vertical (edges count as empty, so the glow fades out). */
private fun boxBlur(v: FloatArray, s: Int, r: Int) {
    val n = 2 * r + 1
    val tmp = FloatArray(v.size)
    for (y in 0 until s) for (x in 0 until s) {
        var sum = 0f
        for (k in -r..r) { val xx = x + k; if (xx in 0 until s) sum += v[y * s + xx] }
        tmp[y * s + x] = sum / n
    }
    for (y in 0 until s) for (x in 0 until s) {
        var sum = 0f
        for (k in -r..r) { val yy = y + k; if (yy in 0 until s) sum += tmp[yy * s + x] }
        v[y * s + x] = sum / n
    }
}
