package io.github.kurtking514_byte.capricorn.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.kurtking514_byte.capricorn.capri.Focus
import io.github.kurtking514_byte.capricorn.data.AppEntry
import io.github.kurtking514_byte.capricorn.ui.theme.CapriColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private val PURPLE = Color(0xFF37197B)

private class Info(val minutes: Map<String, Int>, val essential: Set<String>)

/** 5.4: hold the clock → 15 / 25 / 45 / 60 / APPS under it. */
@Composable
fun FocusLengths(onPick: (Int) -> Unit, onApps: () -> Unit, modifier: Modifier = Modifier) {
    Row(modifier.fillMaxWidth().padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        for (m in listOf(15, 25, 45, 60)) LengthButton("$m", CapriColors.Text, Modifier.weight(1f)) { onPick(m) }
        LengthButton("APPS", CapriColors.Acid, Modifier.weight(1.3f), onApps)
    }
}

@Composable
private fun LengthButton(label: String, color: Color, modifier: Modifier, onClick: () -> Unit) {
    Text(
        label, color = color, fontFamily = FontFamily.Monospace, fontSize = 13.sp, letterSpacing = 1.4.sp, textAlign = TextAlign.Center,
        modifier = modifier
            .background(Color.Black)
            .border(1.dp, GLITCH_CRIMSON)
            .clickable(onClick = onClick)
            .padding(vertical = 11.dp),
    )
}

/**
 * 5.4: "BLOCK THESE //" list. She pre-ticks what you use 30+ minutes a day (last 7 days, Usage
 * access), never the essentials ([Focus.isEssential]); after the first save it shows your own ticks.
 * [minutes] > 0 = the button starts focus, 0 = it only saves.
 */
@Composable
fun FocusPick(apps: List<AppEntry>, minutes: Int, onDone: (Set<String>) -> Unit, onCancel: () -> Unit) {
    val ctx = LocalContext.current
    var info by remember { mutableStateOf<Info?>(null) }
    var ticked by remember { mutableStateOf<Set<String>>(emptySet()) }
    val pkgs = remember(apps) { apps.distinctBy { it.packageName }.filter { it.packageName != ctx.packageName } }
    LaunchedEffect(Unit) {
        val i = withContext(Dispatchers.IO) {
            Info(Focus.dailyMinutes(ctx), pkgs.map { it.packageName }.filter { Focus.isEssential(ctx, it) }.toSet())
        }
        ticked = if (Focus.picked) Focus.blocked
            else pkgs.map { it.packageName }.filter { (i.minutes[it] ?: 0) >= PRETICK_MIN && it !in i.essential }.toSet()
        info = i
    }
    val rows = remember(info, pkgs) {
        val m = info?.minutes.orEmpty()
        pkgs.sortedWith(compareByDescending<AppEntry> { m[it.packageName] ?: 0 }.thenBy { it.label.lowercase() })
    }
    val mono = FontFamily.Monospace

    Box(
        Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.55f))
            .pointerInput(Unit) { detectTapGestures { onCancel() } },
    ) {
        Column(
            Modifier
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(start = 14.dp, end = 18.dp, top = 70.dp, bottom = 40.dp)
                .fillMaxSize()
                .drawBehind {
                    val o = 5.dp.toPx()
                    drawRect(PURPLE, Offset(o, o), size)
                    drawRect(Color.Black)
                    drawRect(GLITCH_CRIMSON, style = Stroke(2.dp.toPx()))
                }
                .pointerInput(Unit) { detectTapGestures { } }          // taps on the panel don't close it
                .padding(12.dp),
        ) {
            Row(Modifier.fillMaxWidth()) {
                Text("BLOCK THESE //", color = CapriColors.Pink, fontFamily = mono, fontSize = 11.sp, letterSpacing = 1.6.sp)
                Spacer(Modifier.weight(1f))
                Text("${ticked.size} BLOCKED", color = CapriColors.Dim, fontFamily = mono, fontSize = 11.sp, letterSpacing = 1.6.sp)
            }
            Spacer(Modifier.height(8.dp))
            val note = when {
                info == null -> "Checking what eats your day…"
                Focus.picked -> "Your naughty list. Tick, untick, done."
                info!!.minutes.isEmpty() -> "No Usage access, so I can't see your habits. Tick them yourself."
                else -> "Pre-ticked: whatever eats your day. Untick what you actually need."
            }
            Text(
                buildCapriNote(note), color = CapriColors.Text, fontSize = 13.sp, lineHeight = 18.sp,
            )
            Spacer(Modifier.height(8.dp))
            Box(Modifier.fillMaxWidth().height(2.dp).background(GLITCH_CRIMSON))
            LazyColumn(Modifier.weight(1f).fillMaxWidth()) {
                items(rows, key = { it.packageName }) { app ->
                    val on = app.packageName in ticked
                    val m = info?.minutes?.get(app.packageName) ?: 0
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { ticked = if (on) ticked - app.packageName else ticked + app.packageName }
                            .padding(vertical = 7.dp),
                    ) {
                        Box(
                            Modifier.size(18.dp)
                                .background(if (on) GLITCH_CRIMSON else Color.Transparent)
                                .border(1.5.dp, if (on) GLITCH_CRIMSON else CapriColors.Dim),
                        )
                        Spacer(Modifier.width(10.dp))
                        Image(app.icon, null, Modifier.size(32.dp))
                        Spacer(Modifier.width(10.dp))
                        Text(app.label, color = CapriColors.Text, fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                        if (m > 0) Text(
                            (if (m >= 60) "${m / 60} H ${m % 60} M" else "$m M") + " / DAY",
                            color = CapriColors.Dim, fontFamily = mono, fontSize = 10.sp, letterSpacing = 0.8.sp,
                        )
                    }
                    Box(Modifier.fillMaxWidth().height(1.dp).background(CapriColors.Dim.copy(alpha = 0.2f)))
                }
            }
            Spacer(Modifier.height(10.dp))
            Text(
                if (minutes > 0) "START $minutes MIN" else "SAVE",
                color = Color.Black, fontFamily = FAN_FONT, fontSize = 16.sp, letterSpacing = 1.2.sp, textAlign = TextAlign.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .background(CapriColors.Pink)
                    .clickable(enabled = info != null) { onDone(ticked) }
                    .padding(vertical = 13.dp),
            )
        }
    }
}

private fun buildCapriNote(note: String) = androidx.compose.ui.text.buildAnnotatedString {
    pushStyle(androidx.compose.ui.text.SpanStyle(color = CapriColors.Pink, fontSize = 9.sp, letterSpacing = 1.8.sp))
    append("CAPRI //  ")
    pop()
    append(note)
}

/** Apps used this many minutes a day (on average) get pre-ticked. */
private const val PRETICK_MIN = 30
