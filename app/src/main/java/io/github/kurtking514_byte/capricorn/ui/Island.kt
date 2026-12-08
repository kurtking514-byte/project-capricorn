package io.github.kurtking514_byte.capricorn.ui

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.BatteryManager
import android.telephony.TelephonyManager
import android.text.format.DateFormat
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.lerp
import androidx.compose.ui.unit.sp
import io.github.kurtking514_byte.capricorn.capri.Focus
import kotlinx.coroutines.delay
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale

/*
 * 10.6: the island clock (preview/home-lab.html 10.2, approved 2026-12-08). At rest a small black
 * pill at the top middle (around the camera hole); it springs open with a slight overshoot into a
 * big black card with signal, Wi-Fi and battery on top, then the big thin time and the date; holds
 * 2.8 s, then tucks back. Opens on coming home, on tap and once at start; closes when the type box
 * opens. While Focus is on the pill is a little wider with a crimson countdown (a "live" pill) and
 * the card shows the time left with a draining bar. Hold it = the focus lengths / quit (5.4).
 * Android's own status bar is hidden on home (HomeScreen), so this is the only clock there.
 */

private val REST_W = 112.dp
private val LIVE_W = 150.dp
private val REST_H = 34.dp
private val BIG_W = 356.dp
private val BIG_H = 176.dp
private val FOCUS_H = 196.dp
internal const val ISLAND_HOLD_MS = 2_800L

/** Signal / Wi-Fi / battery as they are right now (read each time it opens). */
private class Bars(val signal: Int, val wifi: Boolean, val battery: Int, val charging: Boolean)

private fun readBars(context: Context): Bars {
    val bm = context.getSystemService(BatteryManager::class.java)
    val battery = bm?.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY) ?: -1
    val charging = bm?.isCharging == true
    val cm = context.getSystemService(ConnectivityManager::class.java)
    val wifi = runCatching {
        cm?.getNetworkCapabilities(cm.activeNetwork)?.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) == true
    }.getOrDefault(false)
    val signal = runCatching {
        context.getSystemService(TelephonyManager::class.java)?.signalStrength?.level ?: 0
    }.getOrDefault(0)
    return Bars(signal, wifi, battery, charging)
}

/**
 * [openReq] goes up = open for [ISLAND_HOLD_MS]; [shut] true = tuck back now (the type box is open).
 */
@Composable
internal fun Island(
    openReq: Int,
    shut: Boolean,
    resumeTick: Int,
    onHold: () -> Unit,
    onFocusTick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val view = androidx.compose.ui.platform.LocalView.current
    val context = LocalContext.current
    var big by remember { mutableStateOf(false) }
    var tapReq by remember { mutableStateOf(0) }
    var bars by remember { mutableStateOf(readBars(context)) }
    var now by remember { mutableStateOf(LocalDateTime.now()) }
    val p = remember { Animatable(0f) }

    LaunchedEffect(openReq, tapReq) {
        if (openReq == 0 && tapReq == 0) return@LaunchedEffect
        if (shut) return@LaunchedEffect
        bars = readBars(context)
        now = LocalDateTime.now()
        big = true
        delay(ISLAND_HOLD_MS)
        big = false
    }
    LaunchedEffect(shut) { if (shut) big = false }
    LaunchedEffect(big) {
        if (big) p.animateTo(1f, spring(dampingRatio = 0.62f, stiffness = Spring.StiffnessMediumLow))   // slight overshoot
        else p.animateTo(0f, tween(450, easing = CALM_EASE))
    }
    // the time: re-synced on every resume, then each minute
    LaunchedEffect(resumeTick) {
        while (true) {
            now = LocalDateTime.now()
            delay(60_000L - System.currentTimeMillis() % 60_000L)
        }
    }
    // 5.4: focus countdown, every second while it runs
    val focusOn = Focus.active
    var leftMs by remember { mutableLongStateOf(Focus.leftMs()) }
    val tick by rememberUpdatedState(onFocusTick)
    LaunchedEffect(Focus.endAt, resumeTick) {
        while (Focus.active) {
            leftMs = Focus.leftMs()
            if (leftMs <= 0L) { tick(); break }
            delay((leftMs - 1) % 1_000 + 1)
        }
    }

    val pattern = if (DateFormat.is24HourFormat(context)) "HH:mm" else "h:mm"
    val clock = now.format(DateTimeFormatter.ofPattern(pattern))
    val left = focusLeft(leftMs)

    BoxWithConstraints(modifier.fillMaxWidth(), contentAlignment = Alignment.TopCenter) {
        val bigW = minOf(BIG_W, maxWidth - 24.dp)
        val f = p.value                                         // may go a little past 1 (the spring)
        val restW = if (focusOn) LIVE_W else REST_W
        val w = lerp(restW, bigW, f)
        val h = lerp(REST_H, if (focusOn) FOCUS_H else BIG_H, f)
        val corner = lerp(17.dp, 46.dp, f.coerceIn(0f, 1f))
        Box(
            Modifier
                .size(w.coerceAtLeast(restW), h.coerceAtLeast(REST_H))
                .clip(RoundedCornerShape(corner))
                .background(Color.Black)
                .pointerInput(Unit) {
                    detectTapGestures(
                        onTap = { if (big) big = false else { tapReq++; tick(view) } },   // 10.8: light tick
                        onLongPress = { onHold() },
                    )
                },
            contentAlignment = Alignment.Center,
        ) {
            // the pill: a live countdown while focusing; a crimson dot while the mic waits for her name (6.3)
            val pillA = (1f - f * 3f).coerceIn(0f, 1f)
            if (pillA > 0f) Row(
                Modifier.fillMaxWidth().graphicsLayer { alpha = pillA }.padding(horizontal = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,       // the camera hole sits in the middle
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (focusOn) Box(Modifier.size(6.dp).clip(CircleShape).background(GLITCH_CRIMSON))
                    if (io.github.kurtking514_byte.capricorn.capri.Talk.waiting) {
                        if (focusOn) Spacer(Modifier.width(4.dp))
                        Box(Modifier.size(6.dp).clip(CircleShape).background(CapriColorsPink))
                    }
                }
                if (focusOn) Text(left, color = CapriColorsPink, fontSize = 13.sp, fontWeight = FontWeight.Medium, maxLines = 1)
            }
            // the card: fades in a beat after it starts growing
            val cardA = ((f - 0.35f) / 0.65f).coerceIn(0f, 1f)
            if (cardA > 0f) Column(
                Modifier.graphicsLayer {
                    alpha = cardA
                    val s = 0.86f + 0.14f * cardA
                    scaleX = s; scaleY = s
                },
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                StatusRow(bars)
                Spacer(Modifier.height(10.dp))
                Text(
                    if (focusOn) left else clock,
                    color = if (focusOn) CapriColorsPink else Color.White,
                    fontSize = 66.sp, fontWeight = FontWeight.ExtraLight, letterSpacing = (-1).sp, maxLines = 1,
                )
                Spacer(Modifier.height(8.dp))
                if (focusOn) {
                    val frac = (leftMs.toFloat() / (Focus.lenMin * 60_000f)).coerceIn(0f, 1f)
                    Box(Modifier.width(bigW * 0.6f).height(3.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.15f))) {
                        Box(Modifier.fillMaxWidth(frac).height(3.dp).background(GLITCH_CRIMSON))
                    }
                    Spacer(Modifier.height(8.dp))
                    val ends = java.time.Instant.ofEpochMilli(Focus.endAt).atZone(java.time.ZoneId.systemDefault())
                        .toLocalTime().format(DateTimeFormatter.ofPattern(pattern))
                    Text("Focus · ends $ends" + if (Focus.dnd) " · DND" else "", color = Color.White.copy(alpha = 0.75f), fontSize = 15.sp, maxLines = 1)
                } else Text(
                    now.format(DateTimeFormatter.ofPattern("EEEE d MMMM", Locale.getDefault())),
                    color = Color.White.copy(alpha = 0.75f), fontSize = 15.sp, maxLines = 1,
                )
            }
        }
    }
}

private val CapriColorsPink = Color(0xFFF00A55)

/** Signal bars, Wi-Fi, battery % and the battery shape, white (dim = off / empty). */
@Composable
private fun StatusRow(b: Bars) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.graphicsLayer { alpha = 0.9f }) {
        Canvas(Modifier.size(18.dp, 12.dp)) {                  // signal: 4 bars
            val u = size.width / 18f
            for (i in 0 until 4) {
                val bh = (4f + 2.6f * i) * u
                drawRoundRect(
                    if (i < b.signal) Color.White else Color.White.copy(alpha = 0.3f),
                    Offset(i * 5f * u, size.height - bh), Size(3f * u, bh), CornerRadius(u),
                )
            }
        }
        Canvas(Modifier.size(16.dp, 12.dp)) {                  // Wi-Fi
            val u = size.width / 16f
            val path = Path().apply {
                moveTo(1 * u, 4 * u); cubicTo(5 * u, 0f, 11 * u, 0f, 15 * u, 4 * u)
                lineTo(13.3f * u, 5.8f * u); cubicTo(10.4f * u, 3f * u, 5.6f * u, 3f * u, 2.7f * u, 5.8f * u); close()
                moveTo(4.2f * u, 7.3f * u); cubicTo(6.4f * u, 5.3f * u, 9.6f * u, 5.3f * u, 11.8f * u, 7.3f * u)
                lineTo(8 * u, 11.2f * u); close()
            }
            drawPath(path, if (b.wifi) Color.White else Color.White.copy(alpha = 0.3f))
        }
        if (b.battery >= 0) Text("${b.battery}%", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Medium)
        Canvas(Modifier.size(26.dp, 13.dp)) {                  // battery
            val u = size.width / 26f
            drawRoundRect(Color.White.copy(alpha = 0.55f), Offset(0.5f * u, 0.5f * u), Size(22 * u, 12 * u), CornerRadius(3.5f * u), style = Stroke(u))
            val level = (b.battery.coerceIn(0, 100) / 100f)
            drawRoundRect(
                if (b.charging) Color(0xFF0FF56C) else if (b.battery in 0..15) CapriColorsPink else Color.White,
                Offset(2.5f * u, 2.5f * u), Size(maxOf(1.5f, 18f * level) * u, 8 * u), CornerRadius(2 * u),
            )
            drawRoundRect(Color.White.copy(alpha = 0.55f), Offset(23.5f * u, 4.5f * u), Size(2 * u, 4 * u), CornerRadius(u))
        }
    }
}

