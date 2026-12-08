package io.github.kurtking514_byte.capricorn.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import io.github.kurtking514_byte.capricorn.data.AppEntry
import io.github.kurtking514_byte.capricorn.data.Crystal
import io.github.kurtking514_byte.capricorn.data.Crystals
import androidx.compose.foundation.Image
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.platform.LocalContext

private val TILE = Color(0xFF121216)

/**
 * Crystal app icon (user's pick, preview `preview/home-lab.html`): a dark tile with the wallpaper's colour
 * glowing up from the bottom, and the app's symbol as see-through glass in that colour: soft glow behind,
 * faint fill, thin bright outline and one light streak.
 */
@Composable
internal fun CrystalIcon(crystal: Crystal?, label: String, size: Dp, corner: Dp, modifier: Modifier = Modifier) {
    val tint = Backdrop.tint
    Canvas(
        modifier
            .size(size)
            .clip(RoundedCornerShape(corner))
            .semantics { contentDescription = label },
    ) {
        val w = this.size.width; val h = this.size.height
        drawRect(TILE)
        drawRect(
            Brush.radialGradient(
                0f to lerp(tint, Color.White, 0.25f), 0.2f to tint, 0.46f to tint.copy(alpha = 0.45f), 0.78f to Color.Transparent,
                center = Offset(w / 2f, h * 1.08f), radius = h * 0.85f,
            ),
        )
        val cr = corner.toPx()
        val edge = Stroke(1.dp.toPx())
        if (crystal == null) {                       // still being built: the tile and its glow only
            drawRoundRect(Color.White.copy(alpha = 0.08f), cornerRadius = CornerRadius(cr, cr), style = edge)
            return@Canvas
        }
        val dst = IntSize(w.toInt(), h.toInt())
        drawImage(crystal.glow, dstSize = dst, alpha = 0.9f, colorFilter = ColorFilter.tint(tint), filterQuality = FilterQuality.Low)
        drawImage(crystal.fill, dstSize = dst, alpha = 0.38f, colorFilter = ColorFilter.tint(tint), filterQuality = FilterQuality.Low)
        drawImage(crystal.light, dstSize = dst, colorFilter = ColorFilter.tint(lerp(tint, Color.White, 0.7f)), filterQuality = FilterQuality.Low)
        drawRoundRect(Color.White.copy(alpha = 0.08f), cornerRadius = CornerRadius(cr, cr), style = edge)
    }
}

/**
 * An app's icon on home: its crystal icon (built in the background the first time; until then the empty tile),
 * or its own icon if it's an old-style one. [clipOwn]: round the corners of an own icon too.
 */
@Composable
internal fun AppIcon(app: AppEntry, size: Dp, corner: Dp, modifier: Modifier = Modifier, clipOwn: Boolean = true) {
    val context = LocalContext.current
    LaunchedEffect(app.key) { Crystals.build(context, app) }
    val crystal = Crystals.get(app)
    if (crystal != null || !Crystals.known(app)) CrystalIcon(crystal, app.label, size, corner, modifier)
    else Image(
        bitmap = app.icon, contentDescription = app.label,
        modifier = modifier.size(size).then(if (clipOwn) Modifier.clip(RoundedCornerShape(corner)) else Modifier),
    )
}
