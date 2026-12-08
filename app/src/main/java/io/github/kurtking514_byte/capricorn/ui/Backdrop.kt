package io.github.kurtking514_byte.capricorn.ui

import android.app.WallpaperColors
import android.app.WallpaperManager
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.ImageDecoder
import android.graphics.Paint
import android.net.Uri
import android.os.Handler
import android.os.Looper
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.addOutline
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * 10.7: the home background and its glass (learned from Vitreo / Folio, preview/home-lab.html "A · real blur").
 * Android only lets an app read the phone's wallpaper image with All files access, so the real blur works on a
 * photo you pick inside Capri (Android's photo picker, no permission): Capri keeps a copy, draws it behind home
 * and keeps a small blurred copy that every glass panel shows through. With no photo the phone's own wallpaper
 * shows (4.6a) and the glass is a light frost in its colour (WallpaperColors, no permission).
 */
object Backdrop {
    /** The picked photo, drawn behind home. Null = the phone's own wallpaper shows. */
    var sharp by mutableStateOf<ImageBitmap?>(null)
        private set
    /** Small, blurred, a little more saturated copy of [sharp]: what the glass shows. */
    var blurred by mutableStateOf<ImageBitmap?>(null)
        private set
    /** The one colour everything takes: from the photo, else from the phone's wallpaper. */
    var tint by mutableStateOf(Color(0xFF8A63D2))
        private set
    /** Where the photo is drawn on screen (cropped to fill it, centred); set by [BackdropImage]. */
    internal var screen = Size.Zero

    private const val KEEP_SIDE = 1600          // longest side of the saved copy
    private const val BLUR_SIDE = 160           // longest side of the blurred copy
    private const val BLUR_RADIUS = 4           // 3 box passes at BLUR_SIDE ≈ the preview's blur(24px)
    private const val SATURATE = 1.6f

    private var systemTint: Color? = null
    private var listening = false

    private fun file(c: Context) = File(c.filesDir, "backdrop.jpg")

    /** Loads a saved photo (background thread) and follows the phone wallpaper's colour. */
    suspend fun init(context: Context) {
        val app = context.applicationContext
        if (!listening) {
            listening = true
            val wm = WallpaperManager.getInstance(app)
            readSystem(wm)
            wm.addOnColorsChangedListener({ colors, which ->
                if (which and WallpaperManager.FLAG_SYSTEM != 0) {
                    systemTint = colors?.let { Color(it.primaryColor.toArgb()) }
                    if (sharp == null) systemTint?.let { tint = it }
                }
            }, Handler(Looper.getMainLooper()))
        }
        val f = file(app)
        val bmp = if (f.exists()) withContext(Dispatchers.IO) { BitmapFactory.decodeFile(f.path) } else null
        if (bmp != null) show(bmp) else systemTint?.let { tint = it }
    }

    private fun readSystem(wm: WallpaperManager) {
        systemTint = runCatching { wm.getWallpaperColors(WallpaperManager.FLAG_SYSTEM) }.getOrNull()
            ?.let { Color(it.primaryColor.toArgb()) }
    }

    /** Chat "wallpaper": keeps a copy of the picked photo and shows it. False = it couldn't be read. */
    suspend fun setPhoto(context: Context, uri: Uri): Boolean {
        val bmp = withContext(Dispatchers.IO) {
            runCatching {
                val src = ImageDecoder.createSource(context.contentResolver, uri)
                val decoded = ImageDecoder.decodeBitmap(src) { d, info, _ ->
                    val s = min(1.0, KEEP_SIDE.toDouble() / max(info.size.width, info.size.height))
                    d.setTargetSize(max(1, (info.size.width * s).roundToInt()), max(1, (info.size.height * s).roundToInt()))
                    d.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                }
                // opaque copy (a see-through PNG would show the phone's wallpaper through it)
                val out = Bitmap.createBitmap(decoded.width, decoded.height, Bitmap.Config.ARGB_8888)
                android.graphics.Canvas(out).apply { drawColor(android.graphics.Color.BLACK); drawBitmap(decoded, 0f, 0f, null) }
                file(context).outputStream().use { out.compress(Bitmap.CompressFormat.JPEG, 92, it) }
                out
            }.getOrNull()
        } ?: return false
        show(bmp)
        return true
    }

    /** Chat "phone wallpaper": forget the photo, the phone's own wallpaper shows again. */
    fun clear(context: Context) {
        file(context).delete()
        sharp = null; blurred = null
        readSystem(WallpaperManager.getInstance(context.applicationContext))
        tint = systemTint ?: Color(0xFF8A63D2)
    }

    val hasPhoto: Boolean get() = sharp != null

    private suspend fun show(bmp: Bitmap) {
        val (blur, colour) = withContext(Dispatchers.Default) {
            blurCopy(bmp) to runCatching { WallpaperColors.fromBitmap(bmp).primaryColor.toArgb() }.getOrNull()
        }
        sharp = bmp.asImageBitmap()
        blurred = blur.asImageBitmap()
        colour?.let { tint = Color(it) }
    }

    /** Shrink, 3 box-blur passes (≈ a Gaussian, edges repeat), then a little more colour, like iOS glass. */
    private fun blurCopy(src: Bitmap): Bitmap {
        val s = BLUR_SIDE.toFloat() / max(src.width, src.height)
        val w = max(1, (src.width * s).roundToInt()); val h = max(1, (src.height * s).roundToInt())
        val small = Bitmap.createScaledBitmap(src, w, h, true)
        val px = IntArray(w * h).also { small.getPixels(it, 0, w, 0, 0, w, h) }
        repeat(3) { boxBlur(px, w, h, BLUR_RADIUS) }
        val blurred = Bitmap.createBitmap(px, w, h, Bitmap.Config.ARGB_8888)
        val out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val paint = Paint(Paint.FILTER_BITMAP_FLAG).apply {
            colorFilter = ColorMatrixColorFilter(ColorMatrix().apply { setSaturation(SATURATE) })
        }
        android.graphics.Canvas(out).drawBitmap(blurred, 0f, 0f, paint)
        return out
    }

    private fun boxBlur(px: IntArray, w: Int, h: Int, r: Int) {
        val tmp = IntArray(px.size)
        pass(px, tmp, w, h, r, horizontal = true)
        pass(tmp, px, w, h, r, horizontal = false)
    }

    private fun pass(src: IntArray, dst: IntArray, w: Int, h: Int, r: Int, horizontal: Boolean) {
        val lines = if (horizontal) h else w
        val len = if (horizontal) w else h
        val n = 2 * r + 1
        for (line in 0 until lines) {
            fun at(i: Int): Int { val k = i.coerceIn(0, len - 1); return if (horizontal) line * w + k else k * w + line }
            var rs = 0; var gs = 0; var bs = 0
            for (i in -r..r) { val c = src[at(i)]; rs += c shr 16 and 255; gs += c shr 8 and 255; bs += c and 255 }
            for (i in 0 until len) {
                dst[at(i)] = (255 shl 24) or ((rs / n) shl 16) or ((gs / n) shl 8) or (bs / n)
                val out = src[at(i - r)]; val inn = src[at(i + r + 1)]
                rs += (inn shr 16 and 255) - (out shr 16 and 255)
                gs += (inn shr 8 and 255) - (out shr 8 and 255)
                bs += (inn and 255) - (out and 255)
            }
        }
    }

    /** Where an image of [w] x [h] lands when it fills the screen (cropped, centred). */
    internal fun fit(w: Int, h: Int): Pair<IntOffset, IntSize> {
        val sc = max(screen.width / w, screen.height / h)
        val dw = (w * sc).roundToInt(); val dh = (h * sc).roundToInt()
        return IntOffset(((screen.width - dw) / 2).roundToInt(), ((screen.height - dh) / 2).roundToInt()) to IntSize(dw, dh)
    }
}

/** 10.7: the picked photo behind everything (nothing when there is none: the phone's wallpaper shows). */
@Composable
internal fun BackdropImage(modifier: Modifier = Modifier) {
    val img = Backdrop.sharp
    Canvas(modifier) {
        Backdrop.screen = size
        if (img != null) {
            val (at, sz) = Backdrop.fit(img.width, img.height)
            drawImage(img, dstOffset = at, dstSize = sz, filterQuality = FilterQuality.Medium)
        }
    }
}

/**
 * 10.7: anything that slides or grows with graphicsLayer (app pages, the chat morph) provides a state read here,
 * so the glass redraws while it moves and its blur stays lined up with the photo behind.
 */
internal val LocalGlassMotion = compositionLocalOf<() -> Unit> { {} }

/** The lit edge, like the iPhone's: bright top-left, faint in the middle, a little light bottom-right (Vitreo's numbers). */
private fun rimBrush(size: Size) = Brush.linearGradient(
    0f to Color.White.copy(alpha = 0.47f), 0.35f to Color.White.copy(alpha = 0.09f),
    0.65f to Color.White.copy(alpha = 0.03f), 1f to Color.White.copy(alpha = 0.30f),
    start = Offset.Zero, end = Offset(size.width, size.height),
)

/**
 * 10.7: clear glass. With a photo: its blurred copy shows through (lined up with the photo), a light white fill
 * with a touch of the wallpaper colour (PANELS strength), and a lit edge. Without one: a light frost in the
 * wallpaper's colour. [edge] other than [GlassEdge] (the speech bubble's crimson "tap me") is drawn flat.
 */
internal fun Modifier.glass(shape: Shape, edge: Color = GlassEdge): Modifier = composed {
    val motion = LocalGlassMotion.current
    val where = remember { arrayOfNulls<LayoutCoordinates>(1) }
    this
        .onGloballyPositioned { where[0] = it }
        .drawWithCache {
            val path = Path().apply { addOutline(shape.createOutline(size, layoutDirection, this@drawWithCache)) }
            val rim = rimBrush(size)
            val stroke = Stroke(1.dp.toPx())
            onDrawBehind {
                motion()
                val img = Backdrop.blurred
                val fill = if (img != null) {
                    clipPath(path) { drawBlur(img, where[0]) }
                    lerp(Color.White, Backdrop.tint, 0.14f).copy(alpha = Panels.glass)
                } else lerp(Color.White, Backdrop.tint, 0.38f).copy(alpha = Panels.glass + 0.14f)
                drawPath(path, fill)
                if (edge == GlassEdge) drawPath(path, rim, style = stroke) else drawPath(path, edge, style = stroke)
            }
        }
}

private fun DrawScope.drawBlur(img: ImageBitmap, c: LayoutCoordinates?) {
    if (Backdrop.screen == Size.Zero) return
    val p = if (c != null && c.isAttached) c.positionInRoot() else Offset.Zero
    val (at, sz) = Backdrop.fit(img.width, img.height)
    drawImage(
        img, dstOffset = IntOffset(at.x - p.x.roundToInt(), at.y - p.y.roundToInt()), dstSize = sz,
        filterQuality = FilterQuality.Low,
    )
}
