package io.github.kurtking514_byte.capricorn.ui

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sign
import kotlin.math.sin

/**
 * The built-in Capri, drawn in code (9.1): what everyone without a sprite skin sees.
 * Port of `preview/standin-lab.html` (https://claude.ai/artifact/DhVdXp6n816KsfEhAESHHG), modeled on
 * the measured show reference (CAPRI_REFERENCE.md part 1): a tiny thin black body with crimson panels
 * under a huge crimson fan of hair blades, one green face panel. Our own drawing, no show art.
 *
 * Same frame layout as a skin (SKINS.md): square, ground line at 0.93, only the names in
 * [CapriSkin.ALLOWED]. Each frame is built once into flat shapes and then drawn at any size:
 * [CapriSkin] turns them into bitmaps for the sprite pipeline, the hair fan draws the head straight
 * from the shapes so it stays sharp at 2.6x screen width.
 */
object StandIn {
    /** Top of her hair in every frame, 0..1 down the frame (for the speech bubble). */
    const val TOP = 0.10f
    /** Bitmap size for the sprite pipeline (a skin frame is 627 px). */
    const val PX = 768

    private val frames = HashMap<String, Frame>()

    /** Draws frame [name] as a [size] x [size] square with its top-left corner at the canvas origin. */
    fun draw(canvas: Canvas, name: String, size: Float) {
        val f = frame(name)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        canvas.save()
        canvas.scale(size / K, size / K)
        for (op in f.hair) op.draw(canvas, paint, op.color)
        // the edge line: her whole body + head once in violet, shifted down-right, under the real thing
        canvas.translate(EDGE_D * K, EDGE_D * K)
        for (op in f.body) op.draw(canvas, paint, EDGE)
        canvas.translate(-EDGE_D * K, -EDGE_D * K)
        for (op in f.body) op.draw(canvas, paint, op.color)
        canvas.restore()
    }

    fun bitmap(name: String, px: Int = PX): Bitmap =
        Bitmap.createBitmap(px, px, Bitmap.Config.ARGB_8888).also { draw(Canvas(it), name, px.toFloat()) }

    private fun frame(name: String): Frame = synchronized(frames) {
        frames.getOrPut(name) { build(POSES[name] ?: POSES.getValue("neutral")) }
    }

    // ---------------------------------------------------------------- data

    private class Op(val path: Path, val color: Int, val stroke: Float = 0f) {
        fun draw(canvas: Canvas, paint: Paint, c: Int) {
            paint.color = c
            if (stroke > 0f) {
                paint.style = Paint.Style.STROKE
                paint.strokeWidth = stroke
                paint.strokeJoin = Paint.Join.MITER
                paint.strokeCap = Paint.Cap.BUTT
            } else paint.style = Paint.Style.FILL
            canvas.drawPath(path, paint)
        }
    }

    /** [body] = body + head, the part that gets the edge line. */
    private class Frame(val hair: List<Op>, val body: List<Op>)

    private enum class Eyes { OPEN, NARROW, FLAT, SMUG, WIDE, HALF, CLOSED }
    private enum class Mouth { CLOSED, FLAT, SMALL, WIDE, ROUND, SMIRK, SMIRK_L, GRIN }

    /** Elbow, wrist, finger direction (degrees, 0 = right, 90 = down), finger spread. */
    private class Arm(
        val ex: Float, val ey: Float, val wx: Float, val wy: Float, val h: Float, val open: Float,
        val point: Boolean = false, val front: Boolean = false,
    )
    private class Arms(val l: Arm, val r: Arm, val rFirst: Boolean = false, val lift: Float = 0f)

    private class Pose(
        val arms: Arms, val eyes: Eyes = Eyes.OPEN, val gx: Float = 0f, val gy: Float = 0f,
        val mouth: Mouth = Mouth.CLOSED, val tilt: Float = 0f, val turn: Int = 0,
    )

    /** One hair blade: angle, length, half width, notch side, tone (0 crimson, 1 / 2 darker accent). */
    private class Blade(val a: Float, val len: Float, val w: Float, val side: Int, val tone: Int)

    // All shapes are built in frame units x K: Skia's path math is happier with numbers this size.
    private const val K = 1000f
    private const val EDGE_D = 0.0034f
    private const val FRONT_D = 0.0026f

    private const val PANEL = 0xFF00B144.toInt()
    private const val EYE = 0xFF00030D.toInt()
    private const val BLACK = 0xFF0E0A16.toInt()
    private const val IRIS = 0xFF0040A0.toInt()
    private const val PUPIL = 0xFFB3B3B3.toInt()
    private const val MOUTH = 0xFFB2B4B4.toInt()
    private const val PURPLE = 0xFF37197B.toInt()
    private const val HAIR_RED = 0xFFBC002B.toInt()
    private const val HAIR_D1 = 0xFF9E0027.toInt()
    private const val HAIR_D2 = 0xFF77122F.toInt()
    private const val BODY = 0xFFBB003D.toInt()
    private const val WINE = 0xFF640327.toInt()
    /** "Brighter violet" edge (user's pick in the lab): her black body still shows on dark wallpapers. */
    private const val EDGE = 0xFF6A3BE4.toInt()

    private val DOWN_L = Arm(.444f, .528f, .442f, .648f, 94f, .25f)
    private val DOWN_R = Arm(.556f, .528f, .558f, .648f, 86f, .25f)
    private val DOWN = Arms(DOWN_L, DOWN_R)
    private val HIP_R = Arms(DOWN_L, Arm(.616f, .500f, .546f, .582f, 118f, .2f))
    private val CROSSED = Arms(
        l = Arm(.440f, .510f, .549f, .476f, -52f, .15f, front = true),
        r = Arm(.560f, .510f, .452f, .490f, -128f, .15f, front = true), rFirst = true,
    )
    private val SHRUG = Arms(Arm(.433f, .513f, .382f, .468f, -150f, .9f), Arm(.567f, .513f, .618f, .468f, -30f, .9f), lift = .008f)
    private val THINKING = Arms(
        Arm(.442f, .524f, .552f, .500f, -20f, .15f, front = true),
        Arm(.570f, .482f, .521f, .386f, -104f, 0f, point = true, front = true),
    )
    private val RAISE_R = Arms(DOWN_L, Arm(.574f, .275f, .588f, .155f, -82f, 1f))
    private val WAVE_A = Arms(DOWN_L, Arm(.670f, .360f, .690f, .245f, -76f, 1f))
    private val WAVE_B = Arms(DOWN_L, Arm(.670f, .360f, .650f, .245f, -106f, 1f))

    /** Every frame in [CapriSkin.ALLOWED]. Safe standing poses only. */
    private val POSES = mapOf(
        "neutral" to Pose(DOWN),
        "idle_smirk" to Pose(DOWN, Eyes.NARROW, .45f, .1f, Mouth.SMIRK, -5f),
        "hand_on_hip_smirk" to Pose(HIP_R, Eyes.NARROW, -.4f, .1f, Mouth.SMIRK_L, 6f),
        "arms_crossed_annoyed" to Pose(CROSSED, Eyes.FLAT, -.55f, .05f, Mouth.FLAT, -3f),
        "idle_shrug" to Pose(SHRUG, Eyes.SMUG, mouth = Mouth.SMIRK, tilt = 8f),
        "idle_thinking" to Pose(THINKING, Eyes.OPEN, -.45f, -.5f, Mouth.CLOSED, -4f),
        "idle_look_left" to Pose(DOWN, gx = -.6f, turn = -1),
        "idle_look_right" to Pose(DOWN, gx = .6f, turn = 1),
        "idle_wave_raise" to Pose(RAISE_R, Eyes.WIDE, .3f, -.45f, Mouth.GRIN),
        "idle_blink_half" to Pose(DOWN, Eyes.HALF),
        "idle_blink_closed" to Pose(DOWN, Eyes.CLOSED),
        "idle_mouth_small" to Pose(DOWN, mouth = Mouth.SMALL),
        "idle_mouth_wide" to Pose(DOWN, mouth = Mouth.WIDE),
        "idle_mouth_round" to Pose(DOWN, mouth = Mouth.ROUND),
        "idle_wave_a" to Pose(WAVE_A, gx = .1f, mouth = Mouth.SMIRK),
        "idle_wave_b" to Pose(WAVE_B, gx = .1f, mouth = Mouth.SMIRK),
    )

    // Hair: a sideways fan, short at the top, wide at the sides; the two longest hang past her shoulders.
    private const val HCX = .5f
    private const val HCY = .292f
    private val HAIR = listOf(
        Blade(127f, .300f, .026f, 1, 0), Blade(145f, .262f, .044f, -1, 1), Blade(163f, .250f, .050f, 1, 0),
        Blade(181f, .232f, .048f, -1, 0), Blade(198f, .246f, .046f, 1, 2), Blade(216f, .200f, .044f, -1, 0),
        Blade(233f, .214f, .040f, 1, 0), Blade(250f, .178f, .038f, -1, 1), Blade(266f, .196f, .036f, 1, 0),
        Blade(53f, .286f, .028f, -1, 0), Blade(36f, .254f, .044f, 1, 0), Blade(18f, .262f, .050f, -1, 2),
        Blade(1f, .226f, .048f, 1, 0), Blade(344f, .242f, .046f, -1, 0), Blade(327f, .196f, .044f, 1, 1),
        Blade(310f, .212f, .040f, -1, 0), Blade(293f, .172f, .038f, 1, 0), Blade(279f, .188f, .036f, -1, 2),
    )
    /** Long thin triangles between the blades: angle, length, half width. */
    private val NEEDLES = listOf(
        floatArrayOf(136f, .318f, .012f), floatArrayOf(172f, .286f, .014f), floatArrayOf(207f, .262f, .012f),
        floatArrayOf(241f, .230f, .011f), floatArrayOf(272f, .212f, .011f), floatArrayOf(301f, .236f, .011f),
        floatArrayOf(335f, .262f, .012f), floatArrayOf(10f, .292f, .014f), floatArrayOf(45f, .312f, .012f),
    )
    private val GREEN_TIPS = intArrayOf(2, 11, 14)
    private val SHOULDER_L = floatArrayOf(.448f, .401f)
    private val SHOULDER_R = floatArrayOf(.552f, .401f)

    // ---------------------------------------------------------------- shape helpers (frame units in, K units out)

    private fun cosd(d: Float) = cos(d * PI / 180).toFloat()
    private fun sind(d: Float) = sin(d * PI / 180).toFloat()

    /** Closed polygon from x, y pairs. */
    private fun poly(vararg xy: Float) = Path().apply {
        moveTo(xy[0] * K, xy[1] * K)
        var i = 2
        while (i < xy.size) { lineTo(xy[i] * K, xy[i + 1] * K); i += 2 }
        close()
    }

    /** Open polyline from x, y pairs (for strokes). */
    private fun polyline(vararg xy: Float) = Path().apply {
        moveTo(xy[0] * K, xy[1] * K)
        var i = 2
        while (i < xy.size) { lineTo(xy[i] * K, xy[i + 1] * K); i += 2 }
    }

    private fun circle(x: Float, y: Float, r: Float) = Path().apply { addCircle(x * K, y * K, r * K, Path.Direction.CW) }

    /** A ring of width [w] centered on radius [r]. */
    private fun ring(x: Float, y: Float, r: Float, w: Float) = Path().apply {
        fillType = Path.FillType.EVEN_ODD
        addCircle(x * K, y * K, (r + w / 2) * K, Path.Direction.CW)
        addCircle(x * K, y * K, (r - w / 2) * K, Path.Direction.CW)
    }

    private infix fun Path.and(clip: Path) = Path(this).apply { op(clip, Path.Op.INTERSECT) }
    private fun Path.moved(dx: Float, dy: Float) = Path(this).apply { offset(dx * K, dy * K) }

    private class Ops {
        val list = ArrayList<Op>()
        fun fill(p: Path, c: Int) { list += Op(p, c) }
        fun stroke(p: Path, c: Int, w: Float) { list += Op(p, c, w * K) }
        fun turn(m: Matrix?) { if (m != null) for (op in list) op.path.transform(m) }
    }

    /** A point along a hair shard: t = 0..1 from the hair center outward, s = sideways. */
    private class Ray(a: Float, len0: Float) {
        private val dx = cos(a * PI / 180).toFloat()
        private val dy = sin(a * PI / 180).toFloat()
        private val len = if (dy < .6f) len0 * .92f else len0   // a bit narrower at the sides and top

        /** Closed polygon from t, s pairs. */
        fun shard(vararg ts: Float): Path {
            val xy = FloatArray(ts.size)
            var i = 0
            while (i < ts.size) {
                xy[i] = HCX + dx * len * ts[i] - dy * ts[i + 1]
                xy[i + 1] = HCY + dy * len * ts[i] + dx * ts[i + 1]
                i += 2
            }
            return poly(*xy)
        }
    }

    /** Straight edges, wider in the middle, one notch cut into one side. */
    private fun blade(a: Float, len: Float, w: Float, side: Int): Path {
        val n = side.toFloat()
        return Ray(a, len).shard(
            .12f, w * .8f * n, .38f, w * 1.15f * n, .52f, w * .55f * n, .64f, w * .8f * n, 1f, 0f,
            .6f, -w * .62f * n, .34f, -w * 1.05f * n, .12f, -w * .8f * n,
        )
    }

    /** Same numbers as the lab's mulberry32, so the hair core and sparkle match the preview. */
    private class Rng(private var s: Int) {
        fun next(): Float {
            s += 0x6D2B79F5
            var t = (s xor (s ushr 15)) * (1 or s)
            t = (t + (t xor (t ushr 7)) * (61 or t)) xor t
            return ((t xor (t ushr 14)).toLong() and 0xFFFFFFFFL).toFloat() / 4294967296f
        }
    }

    // ---------------------------------------------------------------- building a frame

    private fun build(pose: Pose): Frame {
        val turn = if (pose.tilt != 0f) Matrix().apply { setRotate(pose.tilt, .5f * K, .372f * K) } else null

        val hair = Ops().also { hair(it) }
        hair.turn(turn)

        val body = Ops()
        body(body, pose)
        val head = Ops().also { head(it, pose) }
        head.turn(turn)
        body.list += head.list
        // the thinking hand stays in front of her face
        if (pose.arms === THINKING) arm(body, false, THINKING.r, 0f)
        return Frame(hair.list, body.list)
    }

    private fun hair(ops: Ops) {
        // black shadow blades peek out between the crimson ones
        val shadow = Path()
        HAIR.forEachIndexed { i, b -> if (i % 3 != 1) shadow.addPath(blade(b.a + 8f * b.side, b.len * .86f, b.w * .7f, -b.side)) }
        ops.fill(shadow, BLACK)

        val mass = Path()
        for (b in HAIR) mass.addPath(blade(b.a, b.len, b.w, b.side))
        for (n in NEEDLES) mass.addPath(Ray(n[0], n[1]).shard(.15f, n[2], 1f, 0f, .15f, -n[2]))
        // uneven core so the blades read as one mass behind her head
        val r = Rng(11)
        val core = FloatArray(24)
        for (k in 0 until 12) {
            val ang = k * 30f - 90f
            val rr = .072f + r.next() * .022f
            core[2 * k] = HCX + cosd(ang) * rr * 1.25f
            core[2 * k + 1] = HCY + sind(ang) * rr * .95f
        }
        mass.addPath(poly(*core))
        ops.fill(mass, HAIR_RED)

        // darker accent slivers along one edge of a few blades, kept inside the hair
        for (b in HAIR) {
            if (b.tone == 0) continue
            val s = b.side.toFloat()
            val p = Ray(b.a, b.len).shard(.3f, -b.w * .25f * s, .9f, -b.w * .05f * s, .6f, -b.w * .6f * s, .34f, -b.w * s)
            ops.fill(p and mass, if (b.tone == 1) HAIR_D1 else HAIR_D2)
        }

        // sparkle static: small white squares, in 3 brightness steps
        val sp = Rng(42)
        val dots = Array(3) { Path() }
        repeat(340) {
            val x = .2f + sp.next() * .6f
            val y = .06f + sp.next() * .44f
            val d = .0018f + sp.next() * .0024f
            val a = .55f + sp.next() * .45f
            dots[((a - .55f) / .45f * 3f).toInt().coerceIn(0, 2)].addRect(x * K, y * K, (x + d) * K, (y + d) * K, Path.Direction.CW)
        }
        dots.forEachIndexed { i, p ->
            val alpha = ((.55f + .45f * (i + .5f) / 3f) * 255).toInt()
            ops.fill(p and mass, (alpha shl 24) or 0xFFFFFF)
        }

        // a few green tips
        for (i in GREEN_TIPS) {
            val b = HAIR[i]
            ops.fill(Ray(b.a, b.len).shard(.66f, b.w * .32f, .9f, 0f, .72f, -b.w * .3f), PANEL)
        }
    }

    private fun panel(ops: Ops, vararg xy: Float) {
        val p = poly(*xy)
        ops.fill(p, BODY)
        ops.stroke(p, WINE, .0014f)
    }

    private fun body(ops: Ops, pose: Pose) {
        val lift = pose.arms.lift
        // legs: straight, together, tapering to points on the ground line
        ops.fill(poly(.461f, .598f, .4975f, .630f, .4955f, .760f, .4975f, .905f, .4935f, .930f, .4875f, .890f, .4745f, .760f), BLACK)
        ops.fill(poly(.539f, .598f, .5025f, .630f, .5045f, .760f, .5025f, .905f, .5065f, .930f, .5125f, .890f, .5255f, .760f), BLACK)
        panel(ops, .4635f, .640f, .4790f, .652f, .4770f, .712f, .4690f, .700f)   // thigh patches
        panel(ops, .5365f, .640f, .5210f, .652f, .5230f, .712f, .5310f, .700f)
        panel(ops, .4795f, .800f, .4900f, .812f, .4915f, .862f, .4850f, .856f)   // shin patches
        panel(ops, .5205f, .800f, .5100f, .812f, .5085f, .862f, .5150f, .856f)

        // torso with pointed shoulders
        ops.fill(
            poly(
                .436f, .404f - lift, .449f, .394f - lift, .551f, .394f - lift, .564f, .404f - lift, .546f, .426f,
                .526f, .520f, .541f, .596f, .5f, .634f, .459f, .596f, .474f, .520f, .454f, .426f,
            ), BLACK,
        )
        panel(ops, .455f, .433f, .545f, .425f, .541f, .449f, .459f, .457f)       // chest band
        ops.fill(poly(.486f, .461f, .514f, .459f, .5f, .489f), PANEL)             // green chest V
        panel(ops, .463f, .584f, .537f, .584f, .5f, .630f)                       // hip "brief"
        ops.fill(poly(.519f, .589f, .531f, .589f, .524f, .603f), PANEL)           // small green hip mark

        // neck
        ops.fill(poly(.4885f, .360f, .5115f, .360f, .5095f, .398f - lift, .4905f, .398f - lift), BLACK)

        val a = pose.arms
        if (a.rFirst) { arm(ops, false, a.r, lift); arm(ops, true, a.l, lift) }
        else { arm(ops, true, a.l, lift); arm(ops, false, a.r, lift) }
    }

    /** A tapered limb piece from (ax, ay) to (bx, by). */
    private fun seg(ax: Float, ay: Float, bx: Float, by: Float, wa: Float, wb: Float): Path {
        val dx = bx - ax
        val dy = by - ay
        val l = hypot(dx, dy)
        val px = -dy / l
        val py = dx / l
        return poly(ax + px * wa, ay + py * wa, bx + px * wb, by + py * wb, bx - px * wb, by - py * wb, ax - px * wa, ay - py * wa)
    }

    private fun arm(ops: Ops, left: Boolean, a: Arm, lift: Float) {
        val sh = if (left) SHOULDER_L else SHOULDER_R
        val sx = sh[0]
        val sy = sh[1] - lift
        ops.fill(seg(sx, sy, a.ex, a.ey, .0125f, .0092f), BLACK)
        // pointed elbow
        val ex = a.ex - sx
        val ey = a.ey - sy
        val el = hypot(ex, ey)
        val o = if (left) 1f else -1f
        ops.fill(
            poly(
                a.ex - ey / el * .0095f * o, a.ey + ex / el * .0095f * o,
                a.ex + ex / el * .010f, a.ey + ey / el * .010f,
                a.ex + ey / el * .0095f * o, a.ey - ex / el * .0095f * o,
            ), BLACK,
        )
        // a forearm in front of her body gets the violet offset edge, or it vanishes black on black
        if (a.front) for (p in forearm(a)) ops.fill(p.moved(FRONT_D, FRONT_D), EDGE)
        for (p in forearm(a)) ops.fill(p, BLACK)
    }

    private fun forearm(a: Arm): List<Path> {
        val out = ArrayList<Path>()
        out += seg(a.ex, a.ey, a.wx, a.wy, .0090f, .0062f)
        val dx = cosd(a.h)
        val dy = sind(a.h)
        val px0 = a.wx + dx * .011f
        val py0 = a.wy + dy * .011f
        out += seg(a.wx, a.wy, px0, py0, .0055f, .0062f)
        val fingers = if (a.point) listOf(floatArrayOf(0f, .024f, .0028f))
        else listOf(floatArrayOf(-24f, .017f, .0024f), floatArrayOf(-8f, .021f, .0024f), floatArrayOf(8f, .020f, .0024f), floatArrayOf(24f, .016f, .0022f))
        for (f in fingers) {
            val ang = a.h + f[0] * (if (a.point) 1f else .35f + a.open)
            val c = cosd(ang)
            val s = sind(ang)
            out += poly(px0 - s * f[2], py0 + c * f[2], px0 + c * f[1], py0 + s * f[1], px0 + s * f[2], py0 - c * f[2])
        }
        // pointing: the curled fingers are a small knuckle block
        if (a.point) out += poly(px0 - dy * .006f, py0 + dx * .006f, px0 + dx * .008f, py0 + dy * .008f, px0 + dy * .006f, py0 - dx * .006f)
        return out
    }

    // ---------------------------------------------------------------- head + face

    private fun head(ops: Ops, pose: Pose) {
        val t = pose.turn * .0065f
        // black head with a spiky top that merges into the hair
        ops.fill(
            poly(
                .453f, .302f, .443f, .262f, .468f, .282f, .478f, .250f, .493f, .277f, .503f, .244f, .513f, .277f,
                .528f, .252f, .536f, .283f, .557f, .263f, .547f, .302f,
                .546f, .336f, .528f, .359f, .5f, .372f, .472f, .359f, .454f, .336f,
            ), BLACK,
        )
        // face panel: inverted trapezoid with the purple offset on its lower-right edges
        val cx = .5f + t
        val pw = .104f
        val pb = .076f
        val top = .286f
        val bot = .324f
        val panel = floatArrayOf(cx - pw / 2, top, cx + pw / 2, top, cx + pb / 2, bot, cx - pb / 2, bot)
        ops.fill(poly(*panel).moved(.0022f, .0022f), PURPLE)
        ops.fill(poly(*panel), PANEL)
        // eyes (the one on the side she turns to gets narrower)
        val ew = .044f
        val eh = .024f
        val ey = .3045f
        eye(ops, cx - .0228f, ey, ew * (if (pose.turn < 0) .86f else 1f), eh, -1f, pose)
        eye(ops, cx + .0228f, ey, ew * (if (pose.turn > 0) .86f else 1f), eh, 1f, pose)
        mouth(ops, pose.mouth, .5f + t * 1.2f, .344f)
    }

    /** Almond eye, outer corner a little higher. [side] -1 = left eye on screen, +1 = right. */
    private fun eyeShape(cx: Float, cy: Float, w: Float, h: Float, side: Float) = Path().apply {
        val ox = cx + side * w / 2
        val ix = cx - side * w / 2
        moveTo(ox * K, (cy - h * .14f) * K)
        quadTo((cx + side * w * .05f) * K, (cy - h * 1.05f) * K, ix * K, (cy + h * .12f) * K)
        quadTo(cx * K, (cy + h * .95f) * K, ox * K, (cy - h * .14f) * K)
        close()
    }

    private fun eye(ops: Ops, cx: Float, cy: Float, w0: Float, h0: Float, side: Float, pose: Pose) {
        val st = pose.eyes
        if (st == Eyes.CLOSED) {          // blink: eyes gone, one dark lid line each
            val p = Path().apply {
                moveTo((cx + side * w0 / 2) * K, (cy - h0 * .05f) * K)
                quadTo(cx * K, (cy + h0 * .38f) * K, (cx - side * w0 / 2) * K, (cy + h0 * .05f) * K)
            }
            ops.stroke(p, EYE, .0026f)
            return
        }
        if (st == Eyes.SMUG) {            // smug closed: drooping arcs with a small spike
            val p = Path().apply {
                moveTo((cx + side * w0 / 2) * K, (cy + h0 * .25f) * K)
                quadTo((cx + side * w0 * .1f) * K, (cy - h0 * .45f) * K, (cx - side * w0 / 2) * K, (cy + h0 * .05f) * K)
            }
            ops.stroke(p, EYE, .0034f)
            ops.fill(poly(cx - side * w0 * .28f, cy - h0 * .02f, cx - side * w0 * .36f, cy + h0 * .32f, cx - side * w0 * .2f, cy + h0 * .02f), EYE)
            return
        }
        val big = if (st == Eyes.WIDE) 1.08f else 1f
        val w = w0 * big
        val h = h0 * big
        val ox = cx + side * w / 2
        val ix = cx - side * w / 2
        // lids cut away the top for narrow / half / flat eyes
        val lid = when (st) {
            Eyes.NARROW -> poly(ox, cy - h * .22f, ix, cy + h * .02f, ix, cy + h, ox, cy + h)
            Eyes.HALF -> poly(ox, cy - h * .02f, ix, cy - h * .02f, ix, cy + h, ox, cy + h)
            Eyes.FLAT -> poly(ox, cy - h * .12f, ix, cy - h * .05f, ix, cy + h, ox, cy + h)
            else -> null
        }
        val shape = eyeShape(cx, cy, w, h, side)
        val area = if (lid != null) shape and lid else shape
        // purple offset (lower-right), then the black eye
        val offset = shape.moved(.0016f, .0016f)
        ops.fill(if (lid != null) offset and lid else offset, PURPLE)
        ops.fill(area, EYE)
        // spikes: one up from the top inner edge, one small one down
        if (st == Eyes.OPEN || st == Eyes.WIDE) {
            ops.fill(poly(cx - side * w * .30f, cy - h * .36f, cx - side * w * .43f, cy - h * .78f, cx - side * w * .18f, cy - h * .44f), EYE)
        }
        ops.fill(poly(cx + side * w * .02f, cy + h * .44f, cx + side * w * .12f, cy + h * .74f, cx + side * w * .20f, cy + h * .40f), EYE)
        // ring, iris, pupil, all inside the eye
        val narrow = st == Eyes.NARROW
        val shift = if (narrow) .15f else .25f
        val gxSign = if (pose.gx == 0f) 1f else sign(pose.gx)
        val ix0 = cx + pose.gx * w * shift + (if (narrow) gxSign * w * .04f else 0f)
        val iy0 = cy + .0006f + pose.gy * h * .3f
        val r = h * .40f
        ops.fill(ring(ix0, iy0, r, .0011f) and area, PANEL)
        ops.fill(circle(ix0 + .0009f, iy0 + .0009f, r * .74f) and area, PURPLE)
        ops.fill(circle(ix0, iy0, r * .74f) and area, IRIS)
        ops.fill(circle(ix0, iy0, r * .40f) and area, PUPIL)
        ops.fill(ring(ix0, iy0, r * .40f, .0006f) and area, EYE)
    }

    private fun mouth(ops: Ops, kind: Mouth, mx: Float, my: Float) {
        fun pts(vararg d: Float) = FloatArray(d.size) { i -> d[i] + if (i % 2 == 0) mx else my }
        fun shape(outline: Boolean, vararg d: Float) {
            val p = poly(*pts(*d))
            ops.fill(p, MOUTH)
            if (outline) ops.stroke(p, PANEL, .0009f)
        }
        when (kind) {
            Mouth.CLOSED -> ops.stroke(polyline(*pts(-.011f, 0f, -.0055f, -.0022f, 0f, .0016f, .0055f, -.0022f, .011f, 0f)), PANEL, .0019f)
            Mouth.FLAT -> ops.stroke(polyline(*pts(-.008f, .0004f, .008f, -.0004f)), PANEL, .0019f)
            Mouth.SMALL -> shape(false, -.011f, -.0012f, .011f, -.0012f, 0f, .0026f)
            Mouth.WIDE -> shape(true, -.011f, -.0034f, .011f, -.0034f, 0f, .0078f)
            Mouth.ROUND -> shape(true, 0f, -.0040f, .0058f, 0f, 0f, .0050f, -.0058f, 0f)
            Mouth.SMIRK -> shape(false, -.010f, .0010f, .012f, -.0046f, .0085f, .0006f, .0055f, -.0012f, .0025f, .0030f, -.0010f, .0004f, -.0045f, .0040f)
            Mouth.SMIRK_L -> shape(false, .010f, .0010f, -.012f, -.0046f, -.0085f, .0006f, -.0055f, -.0012f, -.0025f, .0030f, .0010f, .0004f, .0045f, .0040f)
            Mouth.GRIN -> shape(false, -.014f, -.0032f, .014f, -.0032f, .0105f, .0040f, .007f, .0006f, .0035f, .0066f, 0f, .0012f, -.0035f, .0066f, -.007f, .0006f, -.0105f, .0040f)
        }
    }
}

/** Cheap deterministic noise in -1..1 (the boot, glitches and lightning all use it). */
internal fun capriJitter(seed: Int, i: Int): Float {
    var x = seed * 374761393 + i * 668265263
    x = (x xor (x ushr 13)) * 1274126177
    x = x xor (x ushr 16)
    return (x and 0xFFFF) / 32767.5f - 1f
}
