package io.github.kurtking514_byte.capricorn.ui

import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.kurtking514_byte.capricorn.capri.CapriRingtone
import io.github.kurtking514_byte.capricorn.capri.PowerMode
import io.github.kurtking514_byte.capricorn.data.Gesture
import io.github.kurtking514_byte.capricorn.data.GestureJob
import io.github.kurtking514_byte.capricorn.data.Gestures
import io.github.kurtking514_byte.capricorn.ui.theme.CapriColors

/**
 * 3.12: gesture settings, opened by chat "gestures". One switch per gesture; the three
 * empty-screen trigger gestures also get a row of jobs to pick from. Changes apply at once.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun GestureScreen(onClose: () -> Unit, onWake: (Boolean) -> Unit, onRingtone: (Boolean) -> Unit, onPower: (PowerMode.Mode) -> Unit) {
    val ctx = LocalContext.current
    val hasRingtone = remember { CapriRingtone.available(ctx) }   // 9.6: only builds with her ringtone file
    Column(
        Modifier.fillMaxSize().background(Color.Black)
            .pointerInput(Unit) { awaitEachGesture { awaitFirstDown(requireUnconsumed = false) } } // nothing falls through to home
            .statusBarsPadding().navigationBarsPadding(),
    ) {
        Row(Modifier.fillMaxWidth().padding(start = 16.dp, end = 8.dp, top = 10.dp, bottom = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("GESTURES", fontFamily = FAN_FONT, fontSize = 20.sp, color = CapriColors.Text, letterSpacing = 1.sp)
            Spacer(Modifier.weight(1f))
            Text(
                "✕", fontSize = 20.sp, color = CapriColors.Dim,
                modifier = Modifier.clickable(onClick = onClose).padding(horizontal = 12.dp, vertical = 6.dp),
            )
        }
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 8.dp)) {
            Gesture.entries.groupBy { it.group }.forEach { (group, list) ->
                Text(
                    group, Modifier.padding(top = 14.dp, bottom = 6.dp),
                    fontFamily = FontFamily.Monospace, fontSize = 11.sp, letterSpacing = 2.sp, color = GLITCH_CRIMSON,
                )
                Box(Modifier.fillMaxWidth().height(2.dp).background(GLITCH_CRIMSON))
                for (g in list) GestureRow(g)
            }
            // 6.3: "Hey Capri"
            Text(
                "VOICE", Modifier.padding(top = 14.dp, bottom = 6.dp),
                fontFamily = FontFamily.Monospace, fontSize = 11.sp, letterSpacing = 2.sp, color = GLITCH_CRIMSON,
            )
            Box(Modifier.fillMaxWidth().height(2.dp).background(GLITCH_CRIMSON))
            WakeRow(onWake)
            // 4.6b: panel strength (not a gesture, but this is Capri's settings screen)
            Text(
                "HOME SCREEN", Modifier.padding(top = 14.dp, bottom = 6.dp),
                fontFamily = FontFamily.Monospace, fontSize = 11.sp, letterSpacing = 2.sp, color = GLITCH_CRIMSON,
            )
            Box(Modifier.fillMaxWidth().height(2.dp).background(GLITCH_CRIMSON))
            PanelsRow()
            EffectsRow()
            // 9.3: power mode
            Text(
                "PHONE", Modifier.padding(top = 14.dp, bottom = 6.dp),
                fontFamily = FontFamily.Monospace, fontSize = 11.sp, letterSpacing = 2.sp, color = GLITCH_CRIMSON,
            )
            Box(Modifier.fillMaxWidth().height(2.dp).background(GLITCH_CRIMSON))
            PowerRow(onPower)
            if (hasRingtone) {
                Text(
                    "CALLS", Modifier.padding(top = 14.dp, bottom = 6.dp),
                    fontFamily = FontFamily.Monospace, fontSize = 11.sp, letterSpacing = 2.sp, color = GLITCH_CRIMSON,
                )
                Box(Modifier.fillMaxWidth().height(2.dp).background(GLITCH_CRIMSON))
                RingtoneRow(onRingtone)
            }
            Spacer(Modifier.height(24.dp))
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun GestureRow(g: Gesture) {
    val on = Gestures.on(g)
    val job = Gestures.job(g)
    Column(Modifier.fillMaxWidth().padding(vertical = 10.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(g.title.uppercase(), fontFamily = FAN_FONT, fontSize = 15.sp, color = if (on) CapriColors.Text else CapriColors.Dim)
                val talk = g == Gesture.HER_HOLD && Gestures.talk
                val what = when {
                    job != null -> "Does: ${job.label.lowercase()}"
                    talk && !io.github.kurtking514_byte.capricorn.capri.VoiceModel.isReady(LocalContext.current) ->
                        "Talk to her · needs the voice model (say \"voice\")"
                    talk -> "Talk to her (let go = send)"
                    else -> g.what
                }
                Text(what, fontFamily = FontFamily.Monospace, fontSize = 11.sp, color = CapriColors.Dim)
            }
            Spacer(Modifier.width(12.dp))
            Chip(if (on) "ON" else "OFF", on, Modifier.width(64.dp)) { Gestures.setOn(g, !on) }
        }
        if (g == Gesture.HER_HOLD && on) {               // 6.2: TYPE = keyboard, TALK = push-to-talk
            FlowRow(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Chip("TYPE", !Gestures.talk) { Gestures.useTalk(false) }
                Chip("TALK", Gestures.talk) { Gestures.useTalk(true) }
            }
        }
        if (job != null && on) {
            FlowRow(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                for (j in GestureJob.entries) Chip(j.label, j == job) { Gestures.setJob(g, j) }
            }
        }
    }
}

/** 6.3: "Hey Capri" on / off. Turning it on checks the voice model and asks for the mic (MainActivity.setWake). */
@Composable
private fun WakeRow(onWake: (Boolean) -> Unit) {
    val on = Gestures.wake
    val ready = io.github.kurtking514_byte.capricorn.capri.VoiceModel.isReady(LocalContext.current)
    Row(Modifier.fillMaxWidth().padding(vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text("HEY CAPRI", fontFamily = FAN_FONT, fontSize = 15.sp, color = if (on) CapriColors.Text else CapriColors.Dim)
            Text(
                when {
                    !ready -> "Needs the voice model (say \"voice\")"
                    on -> "She listens for her name on the home screen"
                    else -> "Off: the mic stays shut until you hold her"
                },
                fontFamily = FontFamily.Monospace, fontSize = 11.sp, color = CapriColors.Dim,
            )
        }
        Spacer(Modifier.width(12.dp))
        Chip(if (on) "ON" else "OFF", on, Modifier.width(64.dp)) { onWake(!on) }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PanelsRow() {
    val ctx = LocalContext.current
    Column(Modifier.fillMaxWidth().padding(vertical = 10.dp)) {
        Text("PANELS", fontFamily = FAN_FONT, fontSize = 15.sp, color = CapriColors.Text)
        Text(
            "Dark see-through panels behind the clock, bubble, chatbox and dock.",
            fontFamily = FontFamily.Monospace, fontSize = 11.sp, color = CapriColors.Dim,
        )
        FlowRow(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Panels.LEVELS.forEachIndexed { i, label -> Chip(label, i == Panels.level) { Panels.set(ctx, i) } }
        }
    }
}

/** 10.3: CALM (show effects off, the default) / SHOW (red hits, lightning, glitch bars). Same as chat "effects". */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun EffectsRow() {
    val ctx = LocalContext.current
    Column(Modifier.fillMaxWidth().padding(vertical = 10.dp)) {
        Text("EFFECTS", fontFamily = FAN_FONT, fontSize = 15.sp, color = CapriColors.Text)
        Text(
            if (Effects.show) "Show: red hits, lightning and glitch bars"
            else "Calm: smooth fades, no red hits or lightning (she still snaps)",
            fontFamily = FontFamily.Monospace, fontSize = 11.sp, color = CapriColors.Dim,
        )
        FlowRow(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Chip("CALM", !Effects.show) { Effects.set(ctx, false) }
            Chip("SHOW", Effects.show) { Effects.set(ctx, true) }
        }
    }
}

/** 9.3: SAVING / NORMAL / PERFORMANCE, same as chat "power saving" etc. (MainActivity.setPower). */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PowerRow(onPower: (PowerMode.Mode) -> Unit) {
    val ctx = LocalContext.current
    val now = PowerMode.current
    val self = remember { PowerMode.canSwitch(ctx) }
    Column(Modifier.fillMaxWidth().padding(vertical = 10.dp)) {
        Text("POWER MODE", fontFamily = FAN_FONT, fontSize = 15.sp, color = CapriColors.Text)
        Text(
            when {
                !self -> "Opens the phone's battery page (a one-time USB setup lets her flip it herself)"
                !PowerMode.performanceKnown(ctx) -> "She flips battery saver herself · this phone has no performance switch she knows"
                else -> "She flips it herself, no Settings"
            },
            fontFamily = FontFamily.Monospace, fontSize = 11.sp, color = CapriColors.Dim,
        )
        FlowRow(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            for (m in PowerMode.Mode.entries) Chip(m.label, m == now) { onPower(m) }
        }
    }
}

/** 9.6: CAPRI = her ringtone for calls, DEFAULT = the ringtone you had before (MainActivity.setRingtone). */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun RingtoneRow(onRingtone: (Boolean) -> Unit) {
    val on = CapriRingtone.on
    Column(Modifier.fillMaxWidth().padding(vertical = 10.dp)) {
        Text("RINGTONE", fontFamily = FAN_FONT, fontSize = 15.sp, color = CapriColors.Text)
        Text(
            if (on) "Calls ring with Capri's ringtone" else "Calls ring with your own ringtone",
            fontFamily = FontFamily.Monospace, fontSize = 11.sp, color = CapriColors.Dim,
        )
        FlowRow(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Chip("CAPRI", on) { onRingtone(true) }
            Chip("DEFAULT", !on) { onRingtone(false) }
        }
    }
}

/** Flat crimson-edged button; filled crimson when [selected]. */
@Composable
private fun Chip(label: String, selected: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Box(
        modifier.background(if (selected) GLITCH_CRIMSON else Color.Black).border(1.5.dp, if (selected) GLITCH_CRIMSON else CapriColors.Dim)
            .clickable(onClick = onClick).padding(horizontal = 10.dp, vertical = 7.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(label, fontFamily = FAN_FONT, fontSize = 12.sp, color = if (selected) Color.Black else CapriColors.Text)
    }
}
