package io.github.kurtking514_byte.capricorn.data

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.PorterDuff
import android.graphics.PorterDuffColorFilter
import android.graphics.drawable.AdaptiveIconDrawable
import android.graphics.drawable.Drawable
import android.os.Build
import android.net.Uri
import android.provider.Settings
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.graphics.drawable.toBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** One launchable app in the drawer. */
data class AppEntry(
    val label: String,
    val packageName: String,
    val activityName: String,
    val icon: ImageBitmap,
    /** 10.7: the icon's symbol alone (Android's monochrome icon, else the adaptive icon's front layer in grey) for glass tiles; null = keep [icon]. */
    val glyph: ImageBitmap? = null,
) {
    /** Stable id used for the dock and launch counts. */
    val key: String get() = "$packageName/$activityName"
}

/** Reads installed apps and launches them. */
class AppRepository(private val context: Context) {

    // Icons are scaled down once so the drawer stays light on RAM.
    private val iconSizePx = (48 * context.resources.displayMetrics.density).toInt()

    suspend fun loadApps(): List<AppEntry> = withContext(Dispatchers.IO) {
        val pm = context.packageManager
        val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        @Suppress("DEPRECATION")
        pm.queryIntentActivities(intent, 0)
            .filter { it.activityInfo.packageName != context.packageName }
            .map { info ->
                AppEntry(
                    label = info.loadLabel(pm).toString(),
                    packageName = info.activityInfo.packageName,
                    activityName = info.activityInfo.name,
                    icon = info.loadIcon(pm).let { d ->
                        d.toBitmap(iconSizePx, iconSizePx).asImageBitmap()
                    },
                    glyph = runCatching { glyphOf(info.loadIcon(pm)) }.getOrNull(),
                )
            }
            .distinctBy { it.key }
            .sortedBy { it.label.lowercase() }
    }

    /**
     * 10.7: the symbol for a glass tile. Monochrome icons (Android 13+) come out white; other adaptive icons keep
     * their front layer, turned grey and a little brighter, so every tile is one colour. Old-style icons: null.
     */
    private fun glyphOf(d: Drawable): ImageBitmap? {
        if (d !is AdaptiveIconDrawable) return null
        val mono = if (Build.VERSION.SDK_INT >= 33) d.monochrome else null
        val layer = (mono ?: d.foreground ?: return null).mutate()
        val s = iconSizePx
        val out = Bitmap.createBitmap(s, s, Bitmap.Config.ARGB_8888)
        val c = Canvas(out)
        layer.setBounds(-s / 4, -s / 4, s + s / 4, s + s / 4)   // layers are 108 dp, the visible part is the middle 72
        layer.colorFilter = if (mono != null) PorterDuffColorFilter(android.graphics.Color.WHITE, PorterDuff.Mode.SRC_IN)
        else ColorMatrixColorFilter(ColorMatrix().apply {
            setSaturation(0f)
            postConcat(ColorMatrix(floatArrayOf(1.25f, 0f, 0f, 0f, 40f, 0f, 1.25f, 0f, 0f, 40f, 0f, 0f, 1.25f, 0f, 40f, 0f, 0f, 0f, 1f, 0f)))
        })
        layer.draw(c)
        return out.asImageBitmap()
    }

    fun launch(app: AppEntry) {
        val intent = Intent(Intent.ACTION_MAIN)
            .addCategory(Intent.CATEGORY_LAUNCHER)
            .setComponent(ComponentName(app.packageName, app.activityName))
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED)
        context.startActivity(intent)
    }

    fun openAppInfo(app: AppEntry) {
        val intent = Intent(
            Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
            Uri.fromParts("package", app.packageName, null),
        ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(intent)
    }
}
