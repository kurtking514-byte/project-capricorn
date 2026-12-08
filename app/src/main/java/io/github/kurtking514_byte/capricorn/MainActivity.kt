package io.github.kurtking514_byte.capricorn

import io.github.kurtking514_byte.capricorn.ui.AppPages
import io.github.kurtking514_byte.capricorn.ui.Backdrop
import io.github.kurtking514_byte.capricorn.ui.BackdropImage
import androidx.activity.result.PickVisualMediaRequest
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.LauncherApps
import android.os.BatteryManager
import android.os.Build
import android.app.role.RoleManager
import android.provider.Settings
import android.os.Bundle
import android.os.UserHandle
import android.widget.Toast
import android.net.Uri
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import io.github.kurtking514_byte.capricorn.capri.CapriBrain
import io.github.kurtking514_byte.capricorn.capri.CapriRingtone
import io.github.kurtking514_byte.capricorn.capri.PowerMode
import io.github.kurtking514_byte.capricorn.data.AppEntry
import io.github.kurtking514_byte.capricorn.data.AppRepository
import io.github.kurtking514_byte.capricorn.data.Prefs
import io.github.kurtking514_byte.capricorn.overlay.CapriNotifListener
import io.github.kurtking514_byte.capricorn.overlay.CapriOverlayService
import io.github.kurtking514_byte.capricorn.ui.DRAWER_CLOSE_MS
import io.github.kurtking514_byte.capricorn.ui.AppDrawer
import io.github.kurtking514_byte.capricorn.ui.ClassGrid
import io.github.kurtking514_byte.capricorn.ui.GestureScreen
import io.github.kurtking514_byte.capricorn.ui.Setup
import io.github.kurtking514_byte.capricorn.ui.SetupItem
import io.github.kurtking514_byte.capricorn.ui.SetupScreen
import io.github.kurtking514_byte.capricorn.data.GestureJob
import io.github.kurtking514_byte.capricorn.data.Gesture
import io.github.kurtking514_byte.capricorn.data.Gestures
import io.github.kurtking514_byte.capricorn.capri.Weather
import io.github.kurtking514_byte.capricorn.capri.FaceDown
import io.github.kurtking514_byte.capricorn.capri.ContactNumber
import io.github.kurtking514_byte.capricorn.capri.SettingsSearch
import android.Manifest
import androidx.activity.result.contract.ActivityResultContracts
import io.github.kurtking514_byte.capricorn.ui.StatusScan
import io.github.kurtking514_byte.capricorn.capri.PhoneStatus
import io.github.kurtking514_byte.capricorn.capri.BatteryTracker
import io.github.kurtking514_byte.capricorn.ui.AppGrab
import io.github.kurtking514_byte.capricorn.ui.CapriAway
import io.github.kurtking514_byte.capricorn.ui.GrabAction
import io.github.kurtking514_byte.capricorn.ui.BootOverlay
import io.github.kurtking514_byte.capricorn.ui.CapriSkin
import io.github.kurtking514_byte.capricorn.ui.CapriTime
import io.github.kurtking514_byte.capricorn.ui.HomeScreen
import io.github.kurtking514_byte.capricorn.ui.theme.CapriTheme
import kotlinx.coroutines.Job
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import io.github.kurtking514_byte.capricorn.capri.Suggest
import io.github.kurtking514_byte.capricorn.ui.NotifCards
import io.github.kurtking514_byte.capricorn.ui.Vault
import io.github.kurtking514_byte.capricorn.ui.Library
import io.github.kurtking514_byte.capricorn.ui.MusicTap
import io.github.kurtking514_byte.capricorn.ui.BackupUi
import io.github.kurtking514_byte.capricorn.ui.VoiceUi
import io.github.kurtking514_byte.capricorn.capri.VoiceModel
import io.github.kurtking514_byte.capricorn.capri.Talk
import io.github.kurtking514_byte.capricorn.capri.Backup
import io.github.kurtking514_byte.capricorn.ui.NowPlaying
import io.github.kurtking514_byte.capricorn.ui.Widgets
import io.github.kurtking514_byte.capricorn.ui.ModelKind
import io.github.kurtking514_byte.capricorn.capri.BrainModel
import io.github.kurtking514_byte.capricorn.capri.Brain
import androidx.compose.runtime.LaunchedEffect
import io.github.kurtking514_byte.capricorn.ui.WidgetPage
import io.github.kurtking514_byte.capricorn.ui.WidgetAction
import io.github.kurtking514_byte.capricorn.ui.PageSwitchBars
import io.github.kurtking514_byte.capricorn.ui.pageLayer
import android.appwidget.AppWidgetHost
import android.appwidget.AppWidgetManager
import io.github.kurtking514_byte.capricorn.capri.Focus
import io.github.kurtking514_byte.capricorn.ui.FocusPick
import android.app.KeyguardManager
import android.hardware.biometrics.BiometricManager
import android.hardware.biometrics.BiometricPrompt
import android.os.CancellationSignal
import android.app.ActivityOptions
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {

    private lateinit var repo: AppRepository
    private lateinit var prefs: Prefs

    private var allApps by mutableStateOf<List<AppEntry>>(emptyList())
    private var hidden by mutableStateOf<Set<String>>(emptySet())     // 3.3: hidden by dragging onto her
    private val apps: List<AppEntry> get() = allApps.filter { it.key !in hidden }
    private val hiddenApps: List<AppEntry> get() = allApps.filter { it.key in hidden }.sortedBy { it.label.lowercase() }   // 5.3 vault
    private var dockKeys by mutableStateOf<List<String>>(emptyList())
    private var launchCounts by mutableStateOf<Map<String, Int>>(emptyMap())
    /** 10.5: "the app list" is now the app pages: true = an app page shows (old callers still set it). */
    private var drawerOpen: Boolean
        get() = !AppPages.atHome
        set(v) { if (v) { if (AppPages.atHome) AppPages.goTo(1) } else if (!AppPages.atHome) AppPages.goTo(0, animate = resumed) }
    private var gesturesOpen by mutableStateOf(false)              // 3.12 gesture settings
    private var setupOpen by mutableStateOf(false)                 // 4.4 setup checklist
    private var nowApps by mutableStateOf<List<AppEntry>>(emptyList())   // 5.1 suggestions row
    private var bubbleApp by mutableStateOf<AppEntry?>(null)             // 5.1 her bubble opens this app
    private var lastNamed = 0L
    private var classesOpen by mutableStateOf(false)               // 3.9d week grid
    private var focusPickFor by mutableStateOf<Int?>(null)          // 5.4: the BLOCK THESE list (minutes to start, 0 = only save)
    private var showBoot by mutableStateOf(true)
    private var resumed by mutableStateOf(false)                     // 6.3: "Hey Capri" only while home is in front
    private var resumeTick by mutableIntStateOf(0)
    private var commandId by mutableIntStateOf(0)
    private var loadJob: Job? = null

    private lateinit var brain: CapriBrain
    private var capriLine by mutableStateOf("")
    private var lineId by mutableIntStateOf(0)

    private var mood by mutableStateOf("neutral")
    private var letterPick by mutableStateOf<Pair<Char, List<AppEntry>>?>(null)   // 3.5
    private var contactPick by mutableStateOf<List<ContactNumber>?>(null)          // 3.13
    private var skin: CapriSkin? = null

    private fun say(line: String) {
        if (brain.mood == "reboot") {       // "boot" chat command: play the boot again
            showBoot = true
            brain.consumeActed()
            return
        }
        when (val req = brain.consumeRequest()) {
            "widgets" -> { brain.consumeActed(); addWidget(); return }                   // 5.5
            "backup" -> { brain.consumeActed(); startBackup(); return }                  // 5.7
            "voice" -> { brain.consumeActed(); startVoice(fromSetup = false); return }   // 6.1
            "wakeOn" -> { brain.consumeActed(); setWake(true); return }                 // 6.3
            "brain" -> { brain.consumeActed(); startBrain(fromSetup = false); return }   // 7.1
            "wakeOff" -> { brain.consumeActed(); setWake(false); return }
            "restore" -> { brain.consumeActed(); startRestore(); return }
            "wallpaper" -> { brain.consumeActed(); pickPhoto(); return }                // 10.7
            "wallpaperOff" -> {
                val had = Backdrop.hasPhoto
                if (had) Backdrop.clear(this)
                say(brain.wallpaperOff(had)); return
            }
            "focus", "focusOff", "focusApps" -> {                                          // 5.4
                brain.consumeActed()
                when (req) {
                    "focus" -> startFocus(brain.focusMin)
                    "focusOff" -> quitFocus()
                    else -> openFocusPick(0)
                }
                return
            }
            "askContacts" -> askContacts.launch(Manifest.permission.READ_CONTACTS)         // 3.13
            "pickContact" -> {
                val shown = brain.contactChoices
                contactPick = shown
                window.decorView.postDelayed({ if (contactPick === shown) contactPick = null }, 8_000)
            }
            "gestures" -> gesturesOpen = true                                              // 3.12
            "setup" -> setupOpen = true                                                    // 4.4
            "classes" -> classesOpen = true                                                // 3.9d week grid
            "askLocation" -> askLocation.launch(Manifest.permission.ACCESS_COARSE_LOCATION) // 3.9e
            "fetchWeather" -> fetchWeather()
        }
        bubbleApp = null                          // 5.1: any new line ends a tap-to-open suggestion
        Brain.cancel()                            // 7.2: a new line of hers drops a reply still being thought up
        capriLine = line
        mood = brain.mood
        lineId++
        if (brain.consumeActed()) commandId++     // C3 red hit
    }

    // 3.9e: rough location for the weather; on yes she fetches and says it.
    private val askLocation = registerForActivityResult(ActivityResultContracts.RequestPermission()) { ok ->
        if (ok) fetchWeather() else say(brain.weatherDenied())
    }

    // 3.13: Contacts access for "call <name>"; on yes she looks the name up again.
    private val askContacts = registerForActivityResult(ActivityResultContracts.RequestPermission()) { ok ->
        val name = brain.pendingCall
        say(if (ok && name != null) brain.call(name) else brain.contactsDenied())
    }

    // 4.4: permissions asked from the setup screen. If Android answers "no" at once (it stopped
    // showing the pop-up after earlier no's), open the page where it can still be switched on.
    private var setupAskedAt = 0L
    private fun answeredAtOnce() = android.os.SystemClock.uptimeMillis() - setupAskedAt < 400

    private val askSetupPerm = registerForActivityResult(ActivityResultContracts.RequestPermission()) { ok ->
        if (ok) return@registerForActivityResult
        if (answeredAtOnce()) openSetting(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", packageName, null))
        else Setup.deny()
    }
    private val askHomeRole = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { r ->
        if (r.resultCode == RESULT_OK) return@registerForActivityResult
        if (answeredAtOnce()) openSetting(Settings.ACTION_HOME_SETTINGS) else Setup.deny()
    }

    private fun setupAllow(item: SetupItem) {
        setupAskedAt = android.os.SystemClock.uptimeMillis()
        when (item) {
            SetupItem.HOME -> {
                val rm = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) getSystemService(RoleManager::class.java) else null
                if (rm != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && rm.isRoleAvailable(RoleManager.ROLE_HOME)) {
                    askHomeRole.launch(rm.createRequestRoleIntent(RoleManager.ROLE_HOME))
                } else openSetting(Settings.ACTION_HOME_SETTINGS)
            }
            SetupItem.OVERLAY -> openSetting(Settings.ACTION_ACCESSIBILITY_SETTINGS)
            SetupItem.NOTIFS -> openSetting(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)
            SetupItem.USAGE -> openSetting(Settings.ACTION_USAGE_ACCESS_SETTINGS)
            SetupItem.DND -> openSetting(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS)
            SetupItem.LOCATION -> askSetupPerm.launch(Manifest.permission.ACCESS_COARSE_LOCATION)
            SetupItem.CONTACTS -> askSetupPerm.launch(Manifest.permission.READ_CONTACTS)
            SetupItem.BATTERY_SAVER -> try {                                   // 4.5: Android's own yes/no pop-up
                startActivity(Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, Uri.fromParts("package", packageName, null)))
            } catch (e: Exception) {
                openSetting(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)
            }
            SetupItem.AUTO_LAUNCH -> openSetting(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", packageName, null))
            SetupItem.RECENTS_LOCK -> Unit                                     // only her instructions
            SetupItem.VOICE -> startVoice(fromSetup = true)                    // 6.1: a download, not a permission
            SetupItem.BRAIN -> startBrain(fromSetup = true)                    // 7.1
        }
    }

    private fun openSetting(action: String, data: Uri? = null) {
        try {
            startActivity(Intent(action).apply { if (data != null) setData(data) })
        } catch (e: Exception) {
            try { startActivity(Intent(Settings.ACTION_SETTINGS)) } catch (_: Exception) { }
        }
    }

    private fun closeSetup(later: Boolean) {
        setupOpen = false
        val total = SetupItem.entries.size
        say(brain.setupClosed(SetupItem.entries.count { it.isOn(this) }, total, later))
    }

    /**
     * 5.1: re-reads which apps you usually open around now (cached per hour, off the main thread).
     * With [name], she may also say the top one: only on the home screen, only a clear favorite,
     * at most once every 30 min.
     */
    private fun refreshNow(name: Boolean) {
        lifecycleScope.launch {
            val picks = withContext(Dispatchers.IO) { Suggest.rank(this@MainActivity) }
            val docked = dockKeys.map { it.substringBefore('/') }.toSet()
            val byPkg = apps.groupBy { it.packageName }
            val list = picks.filter { it.pkg !in docked && it.pkg in byPkg }
            nowApps = list.mapNotNull { byPkg[it.pkg]?.firstOrNull() }.take(4)
            val now = System.currentTimeMillis()
            if (!name || CapriAway.away || (lastNamed != 0L && now - lastNamed < NAME_GAP_MS) || !Suggest.clear(list)) return@launch
            val app = byPkg[list[0].pkg]?.firstOrNull() ?: return@launch
            if (react { brain.suggestApp(app.label) }) {
                bubbleApp = app
                lastNamed = now
            }
        }
    }

    // ---- 6.2 push-to-talk ----

    private var micAskedAt = 0L
    private var wakeAfterMic = false                             // 6.3: the mic was asked for to turn "Hey Capri" on
    private val askMic = registerForActivityResult(ActivityResultContracts.RequestPermission()) { ok ->
        val forWake = wakeAfterMic.also { wakeAfterMic = false }
        when {
            ok && forWake -> { Gestures.useWake(true); say(brain.wakeOn()) }
            ok -> { Talk.warm(this); say(brain.micYes()) }
            android.os.SystemClock.uptimeMillis() - micAskedAt < 400 -> {     // Android stopped asking: open the page
                say(brain.micBlocked())
                openSetting(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", packageName, null))
            }
            else -> say(if (forWake) brain.wakeMicNo() else brain.micNo())
        }
    }

    /** Held her with TALK on: listen (or say what's missing first). */
    private fun talkStart() {
        CapriTime.wake()
        when {
            !VoiceModel.isReady(this) -> say(brain.talkNoModel())
            !Talk.micAllowed(this) -> {
                micAskedAt = android.os.SystemClock.uptimeMillis()
                askMic.launch(Manifest.permission.RECORD_AUDIO)
            }
            else -> { Talk.start(this); Brain.prewarm(this) }      // 7.3: load her brain ahead if you've talked lately
        }
    }

    /** Let go (or you stopped talking after her name): send what she heard exactly like typed chat. */
    private fun talkDone(text: String, cancelled: Boolean, handsFree: Boolean) {
        when {
            cancelled -> if (!handsFree) say(brain.talkCancelled())     // hands-free is only cancelled by leaving / covering home
            text.isBlank() -> say(if (handsFree) brain.wakeNothing() else brain.talkNothing())
            else -> chat(text)
        }
    }

    // ---- 9.6 her call ringtone ----

    /** Gestures screen RINGTONE row: same as chat "ringtone on / off" (red hit, her line, 2 s preview). */
    private fun setRingtone(on: Boolean) = chat(if (on) "ringtone on" else "ringtone off")

    /** 9.3: Gestures screen POWER MODE row: same as chat (red hit + her line). */
    private fun setPower(mode: PowerMode.Mode) = chat(when (mode) {
        PowerMode.Mode.SAVING -> "power saving"
        PowerMode.Mode.NORMAL -> "power normal"
        PowerMode.Mode.PERFORMANCE -> "performance"
    })

    // ---- 6.3 "Hey Capri" ----

    /** Gestures screen switch or chat "wake on / off": needs the voice model and the mic. */
    private fun setWake(on: Boolean) {
        when {
            !on -> { Gestures.useWake(false); say(brain.wakeOff()) }
            !VoiceModel.isReady(this) -> say(brain.talkNoModel())
            !Talk.micAllowed(this) -> {
                wakeAfterMic = true
                micAskedAt = android.os.SystemClock.uptimeMillis()
                askMic.launch(Manifest.permission.RECORD_AUDIO)
            }
            else -> { Gestures.useWake(true); say(brain.wakeOn()) }
        }
    }

    /** She heard her name: double blink (CapriSprite), "Yeah?", then she listens hands-free. */
    private fun wakeHeard() {
        CapriTime.wake()
        letterPick = null
        contactPick = null
        say(brain.wakeHeard())
        Brain.prewarm(this)                       // 7.3
    }

    // ---- 6.1 voice model ----

    private var voiceNews: Boolean? = null                  // finished while you were in another app: tell on return
    private val voiceDoneRef: (Boolean) -> Unit = { ok -> voiceDone(ok) }

    /** Chat "voice" (panel under the clock) or the setup row (her line in the setup box). */
    private fun startVoice(fromSetup: Boolean) {
        val r = VoiceModel.request(this, dataOk = fromSetup && VoiceModel.state == VoiceModel.State.ASKING)
        val line = brain.voice(r, VoiceModel.percent)
        if (fromSetup) Setup.line = line
        else {
            say(line)
            VoiceUi.show()
        }
    }

    /** DOWNLOAD on the panel's mobile data question (the panel shows the voice model or, 7.1, the brain). */
    private fun voiceConfirm() =
        if (VoiceUi.kind == ModelKind.BRAIN) say(brain.brainDl(BrainModel.request(this, dataOk = true), BrainModel.percent))
        else say(brain.voice(VoiceModel.request(this, dataOk = true), VoiceModel.percent))

    private fun voiceCancelAsk() {
        if (VoiceUi.kind == ModelKind.BRAIN) BrainModel.cancelAsk() else VoiceModel.cancelAsk()
        say(brain.voiceLater())
    }

    private fun voiceTapOutside() {
        val forBrain = VoiceUi.kind == ModelKind.BRAIN
        val s = if (forBrain) BrainModel.state else VoiceModel.state
        val busy = s == VoiceModel.State.DOWNLOADING || s == VoiceModel.State.UNPACKING
        if (busy) say(if (forBrain) brain.brainKeepGoing() else brain.voiceKeepGoing())
        VoiceUi.leave()
    }

    // ---- 7.2 her brain answers what she doesn't know ----

    /** Typed or spoken chat: a command, or (7.2) her brain answers what she didn't understand. */
    private fun chat(text: String) {
        val line = brain.respond(text, apps, ::launchSoon) { drawerOpen = true }
        if (brain.consumeUnknown() && BrainModel.isReady(this)) think(text) else say(line)
    }

    /** THINKING in her bubble (thinking pose), then the reply types itself in as it streams. No red hit: it's talk. */
    private fun think(text: String) {
        brain.consumeActed()
        say(brain.thinking())
        var started = false
        Brain.ask(this, text,
            onPart = { part ->
                capriLine = part
                if (!started) {                       // first words: a new line (pop) and she snaps to a smirk
                    started = true
                    mood = "smug"
                    lineId++
                }
            },
            onDone = { reply ->
                when {
                    reply == null -> say(brain.brainBlank())
                    started -> capriLine = reply
                    else -> { capriLine = reply; mood = "smug"; lineId++ }
                }
            },
        )
    }

    // ---- 7.1 brain model ----

    private var brainNews: Boolean? = null                  // finished while you were in another app: tell on return
    private val brainDoneRef: (Boolean) -> Unit = { ok -> brainDone(ok) }

    /** Chat "brain" (the same panel under the clock) or the setup row (her line in the setup box). */
    private fun startBrain(fromSetup: Boolean) {
        val r = BrainModel.request(this, dataOk = fromSetup && BrainModel.state == VoiceModel.State.ASKING)
        val line = brain.brainDl(r, BrainModel.percent)
        if (fromSetup) Setup.line = line
        else {
            say(line)
            if (r != VoiceModel.Ask.UNSUPPORTED) VoiceUi.show(ModelKind.BRAIN)
        }
    }

    /** The brain download finished or failed: red hit + her line on home, the setup box if that's open, else later. */
    private fun brainDone(ok: Boolean) {
        when {
            setupOpen -> Setup.line = if (ok) SetupItem.BRAIN.yes else brain.brainFailed(BrainModel.fail)
            onHome() -> {
                if (ok) commandId++
                say(if (ok) brain.brainReady() else brain.brainFailed(BrainModel.fail))
                if (!ok) VoiceUi.show(ModelKind.BRAIN)
            }
            else -> brainNews = ok
        }
    }

    /** The download finished or failed: red hit + her line on home, the setup box if that's open, else later. */
    private fun voiceDone(ok: Boolean) {
        if (ok) { Gestures.useTalk(true); Talk.warm(this) }   // 6.2: downloaded = holding her talks
        when {
            setupOpen -> Setup.line = if (ok) SetupItem.VOICE.yes else brain.voiceFailed(VoiceModel.fail)
            onHome() -> {
                if (ok) commandId++
                say(if (ok) brain.voiceReady() else brain.voiceFailed(VoiceModel.fail))
                if (!ok) VoiceUi.show()
            }
            else -> voiceNews = ok
        }
    }

    // ---- 5.7 backup / restore ----

    private var pendingRestore: Backup.Data? = null
    private var pendingDock: List<String>? = null
    private var pendingSkipped = 0
    private var backupJustNow = false

    private val saveBackup = registerForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        backupJustNow = true
        if (uri == null) { say(brain.backupNever()); return@registerForActivityResult }
        val d = Backup.current(this, dockKeys)
        if (!Backup.write(this, uri, Backup.toJson(d))) { say(brain.backupFailed()); return@registerForActivityResult }
        val byKey = allApps.associateBy { it.key }
        commandId++                                           // red hit: it's saved
        BackupUi.saved(Backup.savedRows(d, dockKeys.mapNotNull { byKey[it]?.label }), Backup.displayName(this, uri) ?: Backup.fileName())
        say(brain.backupSaved())
    }

    private val openBackup = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        backupJustNow = true
        if (uri == null) { say(brain.restoreNever()); return@registerForActivityResult }
        val d = Backup.read(this, uri)?.let(Backup::parse)
        if (d == null) { say(brain.restoreNotMine()); return@registerForActivityResult }
        val usable = allApps.map { it.key }.toSet() - hidden
        val c = Backup.compare(this, d, dockKeys, usable)
        pendingRestore = d
        pendingDock = c.dock
        pendingSkipped = c.skipped
        BackupUi.confirm(c.rows, Backup.fromTag(d))
        say(brain.restoreConfirm(Backup.ageDays(d), c.same))
    }

    /** Chat "backup": her line, then Android's own save screen (you pick where). */
    // 10.7: a photo for home, from Android's photo picker (no permission); the glass blurs it
    private val photoPick = registerForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri == null) { say(brain.wallpaperNever()); return@registerForActivityResult }
        lifecycleScope.launch { say(if (Backdrop.setPhoto(this@MainActivity, uri)) brain.wallpaperSet() else brain.wallpaperFailed()) }
    }

    private fun pickPhoto() {
        try {
            photoPick.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
        } catch (e: Exception) { say(brain.wallpaperFailed()) }
    }

    private fun startBackup() {
        say(brain.backupAsk())
        try { saveBackup.launch(Backup.fileName()) } catch (e: Exception) { say(brain.backupFailed()) }
    }

    /** Chat "restore": her line, then Android's file picker. Nothing changes until RESTORE. */
    private fun startRestore() {
        say(brain.restoreAsk())
        try { openBackup.launch(arrayOf("*/*")) } catch (e: Exception) { say(brain.restoreNever()) }
    }

    /** RESTORE on the readout: red hit, settings + dock change, changed dock slots get struck. */
    private fun restoreNow() {
        val d = pendingRestore ?: return
        pendingRestore = null
        Backup.apply(this, d)
        val newDock = pendingDock
        if (newDock != null) {
            val old = dockKeys
            dockKeys = newDock
            prefs.setDock(newDock)
            val changed = newDock.indices.filter { old.getOrNull(it) != newDock[it] }
            window.decorView.postDelayed({ AppGrab.strikeAll(changed) }, 160)
        }
        commandId++
        BackupUi.restored()
        say(brain.restoreDone(pendingSkipped))
    }

    private fun restoreCancel() {
        if (!BackupUi.asking) return
        pendingRestore = null
        BackupUi.cancel()
        say(brain.restoreKept())
    }

    // ---- 5.6 music card ----

    private var lastMusicLine = 0L

    /** A new song started (or music started from nothing): her comment, at most once every 5 minutes. */
    private fun musicTrack(t: NowPlaying.Track, first: Boolean) {
        val now = android.os.SystemClock.uptimeMillis()
        if (lastMusicLine != 0L && now - lastMusicLine < MUSIC_LINE_GAP_MS) return
        if (react { brain.musicTrack(t.title, t.artist, first) }) lastMusicLine = now
    }

    /** A button or swipe on the card: it acts on the player, and she answers right away. */
    private fun musicTap(tap: MusicTap) {
        val was = NowPlaying.playing
        when (tap) {
            MusicTap.PLAY_PAUSE -> NowPlaying.playPause()
            MusicTap.NEXT -> NowPlaying.next()
            MusicTap.PREVIOUS -> NowPlaying.previous()
        }
        say(brain.musicTap(tap, was))
        if (tap != MusicTap.PLAY_PAUSE) lastMusicLine = android.os.SystemClock.uptimeMillis()   // no second line for the same skip
    }

    /** 5.2: tap a notification card: red hit, then it opens (its own action, else the app itself). */
    private fun openNotif(c: NotifCards.Card) {
        commandId++
        window.decorView.postDelayed({
            val pi = c.intent
            val ok = pi != null && try {
                val opts = if (Build.VERSION.SDK_INT >= 34) ActivityOptions.makeBasic()
                    .setPendingIntentBackgroundActivityStartMode(ActivityOptions.MODE_BACKGROUND_ACTIVITY_START_ALLOWED).toBundle() else null
                pi.send(this, 0, null, null, null, null, opts)
                true
            } catch (e: Exception) { false }
            if (!ok) packageManager.getLaunchIntentForPackage(c.pkg)?.let { try { startActivity(it) } catch (e: Exception) { } }
            if (c.autoCancel) NotifCards.dismiss(c.key)
        }, 180)
    }

    private fun fetchWeather() = Weather.refresh(this, force = true) { w ->
        say(if (w != null) brain.weatherLine(w) else brain.weatherFailed())
        if (w != null) StatusScan.update(PhoneStatus.read(this))
    }

    /** 3.12: a remappable gesture does whatever job it's set to (nothing if it's switched off). */
    private fun runGesture(g: Gesture) {
        if (!Gestures.on(g) || Vault.isOpen) return
        when (Gestures.job(g)) {
            GestureJob.LOCK -> lockFromHome()
            GestureJob.FLASHLIGHT -> say(brain.torch())
            GestureJob.SCAN -> {
                val st = PhoneStatus.read(this)
                StatusScan.show(st)
                // 3.9e: stale weather -> fetch quietly; the panel updates if it's still up
                Weather.refresh(this) { if (it != null) StatusScan.update(PhoneStatus.read(this)) }
                say(brain.scan(st))
            }
            GestureJob.APPS -> drawerOpen = true
            GestureJob.WEEK -> classesOpen = true
            GestureJob.FOCUS -> startFocus(Focus.lastLen)                       // 5.4
            null -> {}
        }
    }

    private fun onHome() = !showBoot && lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)

    /** C5: a phone reaction. Only while home is on screen and the boot is done; returns true if she said it. */
    private fun react(line: () -> String): Boolean {
        if (showBoot || !lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) return false
        CapriTime.wake()
        say(line())
        return true
    }

    // C5: charger plugged in → smug; battery at LOW_BATTERY% or less (not charging) → annoyed, once.
    private var wasPlugged: Boolean? = null
    private var lowWarned = false
    private val batteryReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            val plugged = intent.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0) != 0
            val level = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
            val scale = intent.getIntExtra(BatteryManager.EXTRA_SCALE, 100).coerceAtLeast(1)
            val pct = if (level < 0) -1 else level * 100 / scale
            val before = wasPlugged
            wasPlugged = plugged
            if (before == false && plugged) react { brain.charging() }
            when {
                plugged || pct > LOW_BATTERY + 5 -> lowWarned = false
                pct in 0..LOW_BATTERY && !lowWarned -> lowWarned = react { brain.lowBattery(pct) }
            }
        }
    }

    // C5: new notification → she glances up and says who it's from (throttled).
    private var lastNotif = 0L
    private fun onNotification(pkg: String) {
        val now = android.os.SystemClock.uptimeMillis()
        if (now - lastNotif < NOTIF_GAP_MS) return
        val label = apps.firstOrNull { it.packageName == pkg }?.label
        if (react { brain.notification(label) }) lastNotif = now
    }

    // Refresh the app list when apps are installed, removed or updated.
    private val packageCallback = object : LauncherApps.Callback() {
        override fun onPackageRemoved(packageName: String?, user: UserHandle?) = reloadApps()
        override fun onPackageAdded(packageName: String?, user: UserHandle?) = reloadApps()
        override fun onPackageChanged(packageName: String?, user: UserHandle?) = reloadApps()
        override fun onPackagesAvailable(packageNames: Array<out String>?, user: UserHandle?, replacing: Boolean) = reloadApps()
        override fun onPackagesUnavailable(packageNames: Array<out String>?, user: UserHandle?, replacing: Boolean) = reloadApps()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Gestures.init(this)                        // 3.12: which gestures are on
        io.github.kurtking514_byte.capricorn.ui.Panels.init(this)   // 4.6b: panel strength
        io.github.kurtking514_byte.capricorn.ui.Effects.init(this)  // 10.3: show effects on / off (calm)
        lifecycleScope.launch { Backdrop.init(this@MainActivity) }   // 10.7: home photo + the wallpaper's colour
        CapriRingtone.check(this)                  // 9.6: is her ringtone the call ringtone?
        BatteryTracker.start(this)                 // 3.9b: learns the real drain for the battery estimate
        // Capri is always dark, so keep status/nav bar icons light even if the phone is in light mode.
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
        )

        repo = AppRepository(this)
        prefs = Prefs(this)
        brain = CapriBrain(this)
        skin = CapriSkin.load(this)
        dockKeys = prefs.dock()
        hidden = prefs.hidden()
        Focus.init(this)                           // 5.4
        VoiceModel.init(this)                      // 6.1
        VoiceModel.onDone = voiceDoneRef
        BrainModel.init(this)                      // 7.1
        BrainModel.onDone = brainDoneRef
        Talk.onText = { text, cancelled, handsFree -> talkDone(text, cancelled, handsFree) }   // 6.2
        Talk.onWake = { wakeHeard() }              // 6.3
        Widgets.init(this)                         // 5.5
        widgetHost = AppWidgetHost(this, WIDGET_HOST_ID)
        Focus.listeners += focusChanged
        AppGrab.onHover = { over -> if (over) say(brain.grabHover()) }
        AppGrab.onDrop = { say(brain.grab(it.label)) }
        CapriAway.onChange = { away -> if (!away) say(brain.back()) }
        // 3.10: face down = quiet (she glitches out here), picked up = sound back + she glitches in
        FaceDown.onFaceDown = { if (onHome()) CapriAway.leave() }
        FaceDown.onPickedUp = { full -> if (onHome()) { CapriAway.appear(); say(brain.backOnline(full)) } else CapriAway.reset() }
        launchCounts = prefs.launchCounts()
        getSystemService(LauncherApps::class.java).registerCallback(packageCallback)
        ContextCompat.registerReceiver(
            this, batteryReceiver, IntentFilter(Intent.ACTION_BATTERY_CHANGED), ContextCompat.RECEIVER_NOT_EXPORTED,
        )
        reloadApps()

        setContent {
            CapriTheme {
                // A launcher never "goes back" past home; back just closes the drawer.
                BackHandler { if (BackupUi.asking) restoreCancel() else if (Vault.isOpen) Vault.close() else if (Library.folder != null) { if (Library.closeFolder()) say(brain.vaultClosed()) } else if (Library.searching) Library.endSearch() else if (Widgets.open) closeWidgets() else if (focusPickFor != null) focusPickFor = null else if (setupOpen) closeSetup(true) else if (gesturesOpen) gesturesOpen = false else if (classesOpen) classesOpen = false else drawerOpen = false }

                val byKey = remember(apps) { apps.associateBy { it.key } }
                val dockApps = remember(byKey, dockKeys) { dockKeys.mapNotNull { byKey[it] } }
                val dockSet = remember(dockKeys) { dockKeys.toSet() }
                val frequent = remember(apps, launchCounts) {
                    apps.filter { (launchCounts[it.key] ?: 0) > 0 }
                        .sortedByDescending { launchCounts[it.key] ?: 0 }
                        .take(4)
                }
                // 6.3: wait for "Hey Capri" only while the home screen itself is showing
                val wakeOk = Gestures.wake && resumed && !showBoot && !drawerOpen && !classesOpen && !gesturesOpen && !setupOpen &&
                    focusPickFor == null && !Widgets.open && !Vault.isOpen && !CapriAway.away
                LaunchedEffect(wakeOk, resumeTick, VoiceModel.state) { Talk.waitForName(this@MainActivity, wakeOk) }

                Box(Modifier.fillMaxSize()) {
                    BackdropImage(Modifier.fillMaxSize())        // 10.7: the picked photo (none = the phone's wallpaper shows)
                    // 5.5: home and the widget page swap with a glitch; home stays composed (hidden) while the page shows
                    val homeLayer = pageLayer(isPage = false)
                    Box(homeLayer ?: Modifier.graphicsLayer { alpha = 0f }) {
                    HomeScreen(
                        apps = apps,
                        dockApps = dockApps,
                        dockKeys = dockSet,
                        skin = skin,
                        capriLine = capriLine,
                        lineId = lineId,
                        mood = mood,
                        resumeTick = resumeTick,
                        commandId = commandId,
                        onSubmit = ::chat,
                        onPoke = { held ->
                            say(when {
                                CapriTime.wake() -> brain.wakeUp()      // C4: she was dozing
                                held -> brain.hold()
                                else -> brain.poke { brain.repeatLast(apps, ::launchSoon) { drawerOpen = true } }
                            })
                        },
                        onOpenDrawer = { drawerOpen = true },
                        onLaunch = { launchApp(it) },
                        onToggleDock = ::toggleDock,
                        onAppInfo = ::openAppInfo,
                        onGrabAction = ::grabAction,
                        letterPick = letterPick,
                        onLetter = ::onLetter,
                        onDoubleTapEmpty = { runGesture(Gesture.DOUBLE_TAP) },
                        onTwoFingerDown = { runGesture(Gesture.TWO_DOWN) },
                        onTwoFingerHold = { runGesture(Gesture.TWO_HOLD) },
                        contactPick = contactPick,
                        onPickContact = {
                            contactPick = null
                            say(brain.contactPicked(it))
                        },
                        onOpenSetting = { pg ->                      // 3.14: Capri's own pages go through her chat
                            if (pg.chat != null) say(brain.respond(pg.chat, apps, ::launchSoon) { drawerOpen = true })
                            else if (SettingsSearch.open(this@MainActivity, pg)) say(brain.settingOpened(pg.title))
                        },
                        onPickLetterApp = {
                            letterPick = null
                            say(brain.letterPicked(it.label))
                            launchSoon(it)
                        },
                        nowApps = nowApps.filter { it.key !in dockSet },
                        onOpenNotif = ::openNotif,
                        onMusic = ::musicTap,
                        onRestore = ::restoreNow,
                        onRestoreCancel = ::restoreCancel,
                        onTalk = ::talkStart,
                        onLaunchFrom = ::launchFrom,
                        onChatFocus = { Brain.prewarm(this@MainActivity) },   // 7.3
                        onVoiceConfirm = ::voiceConfirm,
                        onVoiceCancel = ::voiceCancelAsk,
                        onVoiceOutside = ::voiceTapOutside,
                        vaultApps = hiddenApps,
                        onVaultOpen = { app ->                      // 5.3: red hit, opens; leaving Home locks the vault
                            commandId++
                            launchSoon(app)
                        },
                        onVaultUnhide = { app ->
                            hidden = hidden - app.key
                            prefs.setHidden(hidden)
                            say(brain.vaultUnhid(app.label, hidden.size))
                        },
                        onVaultClosed = { say(brain.vaultClosed()) },
                        onHidden = { unlockVault(toLibrary = true) },          // 10.10: the App Library's Hidden folder
                        onFocusStart = ::startFocus,
                        onFocusQuit = ::quitFocus,
                        onFocusApps = { openFocusPick(0) },
                        onFocusAsk = { say(brain.focusLengths()) },
                        onFocusTick = ::focusTimeUp,
                        onWidgets = ::openWidgets,
                        bubbleTap = bubbleApp != null,
                        onBubbleTap = {
                            bubbleApp?.let { app ->
                                bubbleApp = null
                                commandId++                          // C3 red hit, then it opens
                                launchSoon(app)
                            }
                        },
                    )
                    }
                    pageLayer(isPage = true)?.let { layer ->
                        WidgetPage(
                            host = widgetHost,
                            skin = skin,
                            line = capriLine,
                            onSubmit = ::chat,
                            onClose = ::closeWidgets,
                            onHover = { say(brain.grabHover()) },
                            onDrop = { w -> say(brain.widgetDropped(widgetLabel(w.id))) },
                            onAction = ::widgetAction,
                            modifier = layer,
                        )
                    }
                    PageSwitchBars()
                    AnimatedVisibility(
                        visible = false,                                           // 10.5: replaced by the app pages (code kept)
                        // 3.8: snaps in, rows get struck; bars, then gone. 10.3 calm: a soft fade in and out
                        enter = if (io.github.kurtking514_byte.capricorn.ui.Effects.show) EnterTransition.None else fadeIn(tween(220)),
                        exit = if (io.github.kurtking514_byte.capricorn.ui.Effects.show) fadeOut(tween(durationMillis = 1, delayMillis = DRAWER_CLOSE_MS))
                               else fadeOut(tween(200)),
                    ) {
                        AppDrawer(
                            apps = apps,
                            frequent = frequent,
                            dockKeys = dockSet,
                            onLaunch = { launchApp(it) },
                            onToggleDock = ::toggleDock,
                            onAppInfo = ::openAppInfo,
                            onClose = { drawerOpen = false },
                            closing = !drawerOpen,
                            skin = skin,
                        )
                    }
                    if (classesOpen) ClassGrid(onClose = { classesOpen = false })
                    if (gesturesOpen) GestureScreen(onClose = { gesturesOpen = false }, onWake = ::setWake, onRingtone = ::setRingtone, onPower = ::setPower)
                    if (setupOpen) SetupScreen(onAllow = ::setupAllow, onClose = ::closeSetup)
                    focusPickFor?.let { min ->
                        FocusPick(apps = apps, minutes = min, onCancel = { focusPickFor = null }, onDone = { set ->
                            focusPickFor = null
                            Focus.saveBlocked(set)
                            if (min > 0) beginFocus(min) else say(brain.focusListSaved(set.size))
                        })
                    }
                    AnimatedVisibility(visible = showBoot, enter = EnterTransition.None, exit = ExitTransition.None) {   // 4.6d: snaps off
                        val bootDone = {
                            if (showBoot) {
                                showBoot = false
                                say(brain.greeting())
                                if (!prefs.setupSeen()) {               // 4.4: first launch only
                                    prefs.markSetupSeen()
                                    setupOpen = true
                                }
                            }
                        }
                        if (io.github.kurtking514_byte.capricorn.ui.Effects.show) BootOverlay(skin = skin, onDone = bootDone)
                        else LaunchedEffect(Unit) {                   // 10.3 calm: no flashes or lightning;
                            CapriAway.appear()                        // she glitches in at her spot, home fades in
                            bootDone()
                        }
                    }
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        resumed = true
        resumeTick++
        FaceDown.watch(this, "home", true)
        Weather.refresh(this)                     // 3.9e: keep the weather fresh (skips if not allowed / still fresh)
        CapriNotifListener.onNew = { pkg -> runOnUiThread { onNotification(pkg) } }
        NowPlaying.onTrack = ::musicTrack                    // 5.6
        // 5.4: focus may have ended while you were away; or the guard just sent you home
        Focus.checkEnd(this)
        scheduleFocusEnd()
        val caught = android.os.SystemClock.uptimeMillis() - Focus.bouncedAt < 5_000
        if (Focus.verdict != null) speakVerdict()
        else if (caught) { Focus.bouncedAt = 0L; say(brain.focusCaught()) }
        val unlocked = vaultPending.also { vaultPending = false }
        if (unlocked) openVaultNow()             // 5.3: unlocked with the PIN screen
        if (Gestures.talk || Gestures.wake) Talk.warm(this)   // 6.2 / 6.3: load the voice model while home is showing
        voiceNews?.let { ok -> voiceNews = null; say(if (ok) brain.voiceReady() else brain.voiceFailed(VoiceModel.fail)) }   // 6.1
        brainNews?.let { ok -> brainNews = null; say(if (ok) brain.brainReady() else brain.brainFailed(BrainModel.fail)) }   // 7.1
        val backupLine = backupJustNow.also { backupJustNow = false }     // 5.7: keep her backup line
        // 9.6: you may have picked another ringtone in Settings; or you're back from "Modify system settings"
        CapriRingtone.check(this)
        PowerMode.check(this)                       // 9.3: you may have switched it in Settings / quick panel
        val rang = CapriRingtone.pending?.let { want ->
            CapriRingtone.pending = null
            if (CapriRingtone.canWrite(this)) chat(if (want) "ringtone on" else "ringtone off") else say(brain.ringtoneNoPermission())
            true
        } ?: false
        refreshNow(name = !unlocked && !caught && !backupLine && !rang)    // 5.1: NOW row, and maybe she names the top pick
    }

    override fun onStart() {
        super.onStart()
        runCatching { widgetHost.startListening() }   // 5.5: widgets update while Capri is on screen
    }

    override fun onStop() {
        runCatching { widgetHost.stopListening() }
        Vault.lockNow()                           // 5.3: every visit to the vault needs the unlock again
        Library.lock()                            // 10.10: the Hidden folder too
        Talk.sleep()                              // 6.2: stop listening, free the voice model
        Brain.sleep()                             // 7.3: free her brain too (it loads again when needed)
        BackupUi.clear()                          // 5.7: a RESTORE question doesn't wait while you're away
        pendingRestore = null
        super.onStop()
    }

    /** 7.3: memory getting low: her brain goes first. */
    override fun onTrimMemory(level: Int) {
        super.onTrimMemory(level)
        if (level >= android.content.ComponentCallbacks2.TRIM_MEMORY_RUNNING_LOW) Brain.lowMemory()
    }

    override fun onPause() {
        resumed = false
        FaceDown.watch(this, "home", false)
        CapriNotifListener.onNew = null
        NowPlaying.onTrack = null
        super.onPause()
    }

    // Pressing the Home button while Capri is already open: go back to the home screen.
    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        Vault.lockNow()
        Library.lock()
        if (Widgets.open) Widgets.show(false)     // 5.5: Home = back to the home screen
        drawerOpen = false
        classesOpen = false
        gesturesOpen = false
    }

    override fun onDestroy() {
        if (VoiceModel.onDone == voiceDoneRef) VoiceModel.onDone = null
        if (BrainModel.onDone == brainDoneRef) BrainModel.onDone = null
        Focus.listeners -= focusChanged
        focusHandler.removeCallbacks(focusEnd)
        getSystemService(LauncherApps::class.java).unregisterCallback(packageCallback)
        unregisterReceiver(batteryReceiver)
        super.onDestroy()
    }

    private fun reloadApps() {
        loadJob?.cancel()
        loadJob = lifecycleScope.launch { allApps = repo.loadApps(); refreshNow(false) }
    }

    /** Opens an app from chat a moment later, so the red hit (C3) shows before the app covers it. */
    private fun launchSoon(app: AppEntry): Boolean {
        window.decorView.postDelayed({ launchApp(app) }, 180)
        return true
    }

    private fun launchApp(app: AppEntry): Boolean = try {
        repo.launch(app)
        prefs.recordLaunch(app.key)
        launchCounts = prefs.launchCounts()
        classesOpen = false
        gesturesOpen = false
        true
    } catch (e: Exception) {
        Toast.makeText(this, "Couldn't open ${app.label}", Toast.LENGTH_SHORT).show()
        false
    }

    /** 10.5: an app tapped on the app pages opens growing out of its icon (Android's scale-up). */
    private fun launchFrom(app: AppEntry, from: androidx.compose.ui.geometry.Rect) {
        if (from.isEmpty) { launchApp(app); return }
        try {
            val r = android.graphics.Rect(from.left.toInt(), from.top.toInt(), from.right.toInt(), from.bottom.toInt())
            val intent = Intent(Intent.ACTION_MAIN)
                .addCategory(Intent.CATEGORY_LAUNCHER)
                .setComponent(android.content.ComponentName(app.packageName, app.activityName))
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED)
                .apply { sourceBounds = r }
            val opts = android.app.ActivityOptions.makeScaleUpAnimation(window.decorView, r.left, r.top, r.width(), r.height())
            startActivity(intent, opts.toBundle())
            prefs.recordLaunch(app.key)
            launchCounts = prefs.launchCounts()
        } catch (e: Exception) {
            launchApp(app)
        }
    }

    private fun toggleDock(app: AppEntry) {
        dockKeys = when {
            app.key in dockKeys -> dockKeys - app.key
            dockKeys.size >= Prefs.MAX_DOCK -> {
                Toast.makeText(this, "Only ${Prefs.MAX_DOCK} apps can be pinned to the front", Toast.LENGTH_SHORT).show()
                dockKeys
            }
            else -> dockKeys + app.key
        }
        prefs.setDock(dockKeys)
    }

    /** 3.3: what she does with an app you dragged onto her. */
    private fun grabAction(app: AppEntry, action: GrabAction) {
        AppGrab.held = null
        when (action) {
            GrabAction.PIN -> {
                val was = app.key in dockKeys
                toggleDock(app)
                val slot = dockKeys.indexOf(app.key)
                say(when {
                    was -> brain.grabUnpinned()
                    slot < 0 -> brain.grabDockFull()
                    else -> brain.grabPinned().also { AppGrab.strike(slot) }   // lightning onto the new slot
                })
            }
            GrabAction.INFO -> {
                say(brain.grabInfo())
                openAppInfo(app)
            }
            GrabAction.UNINSTALL -> {
                say(brain.grabUninstall())
                try {
                    startActivity(Intent(Intent.ACTION_DELETE, Uri.fromParts("package", app.packageName, null)))
                } catch (e: Exception) {
                    Toast.makeText(this, "Couldn't uninstall ${app.label}", Toast.LENGTH_SHORT).show()
                }
            }
            GrabAction.HIDE -> {
                hidden = hidden + app.key
                prefs.setHidden(hidden)
                if (app.key in dockKeys) {
                    dockKeys = dockKeys - app.key
                    prefs.setDock(dockKeys)
                }
                say(brain.grabHidden())
            }
            GrabAction.CANCEL -> say(brain.grabCancel())
        }
    }

    /**
     * 3.5: you drew a letter (null = not a letter). She answers 120 ms after you let go, while the
     * trail flashes: one app → red hit, opens 180 ms later; several → "Pick one" (most used first).
     */
    private fun onLetter(letter: Char?) {
        if (Vault.isOpen) return
        letterPick = null
        window.decorView.postDelayed({
            if (letter == null) { say(brain.letterFail()); return@postDelayed }
            if (letter.uppercaseChar() == 'V') { say(brain.vaultAsk()); unlockVault(); return@postDelayed }   // 5.3
            val found = apps.filter { it.label.startsWith(letter, ignoreCase = true) }
                .sortedByDescending { launchCounts[it.key] ?: 0 }
            when (found.size) {
                0 -> say(brain.letterNone(letter))
                1 -> { say(brain.letterOpen(letter, found[0].label)); launchSoon(found[0]) }
                else -> {
                    say(brain.letterPick(letter, found.size))
                    letterPick = letter to found.take(4)
                    val shown = letterPick
                    window.decorView.postDelayed({ if (letterPick === shown) letterPick = null }, 8_000)
                }
            }
        }, 120)
    }

    /**
     * 3.6: double-tap the empty home screen = lock. Red command hit, she glitches out (3.4's
     * glitch-out, 250 ms), then the screen locks at 320 ms. Locking needs her accessibility
     * service; without it she tells you to say "overlay".
     */
    private fun lockFromHome() {
        val overlay = CapriOverlayService.instance
        if (overlay == null) { say(brain.lockNeedsOverlay()); return }
        say(brain.lockHome())
        if (!CapriAway.away) CapriAway.toggle()
        window.decorView.postDelayed({ overlay.lockScreen() }, LOCK_AFTER_MS)
        window.decorView.postDelayed({ CapriAway.reset() }, LOCK_AFTER_MS + 600)
    }

    /**
     * 5.3: Android's own unlock (fingerprint, face or the screen-lock PIN) before the vault opens;
     * Capri never sees any of it. With no screen lock at all it opens anyway and she nags you.
     * On success: red command hit, the vault snaps in 110 ms later (during the hit's gap).
     */
    // ---- 5.5 widgets ----

    private lateinit var widgetHost: AppWidgetHost
    private val widgetManager by lazy { AppWidgetManager.getInstance(this) }
    private var pendingWidget = -1

    private fun openWidgets() {
        if (Widgets.open) return
        Widgets.show(true)
        drawerOpen = false
        window.decorView.postDelayed({ say(brain.widgetsPage(Widgets.list.size)) }, 83)
    }

    private fun closeWidgets() {
        if (!Widgets.open) return
        Widgets.show(false)
        window.decorView.postDelayed({ say(brain.widgetsBack()) }, 83)
    }

    private fun widgetLabel(id: Int): String? = widgetManager.getAppWidgetInfo(id)?.loadLabel(packageManager)

    // Android's own widget list. It binds the widget itself; if it hands back a provider instead,
    // Capri asks to bind it (Android's "allow Capri to create widgets" the first time).
    private val pickWidget = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { r ->
        val id = r.data?.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, pendingWidget) ?: pendingWidget
        if (r.resultCode != RESULT_OK || id == -1) { dropPendingWidget(); return@registerForActivityResult }
        pendingWidget = id
        if (widgetManager.getAppWidgetInfo(id) == null) {
            @Suppress("DEPRECATION")
            val provider = r.data?.getParcelableExtra<android.content.ComponentName>(AppWidgetManager.EXTRA_APPWIDGET_PROVIDER)
            if (provider == null) { dropPendingWidget(); return@registerForActivityResult }
            if (!widgetManager.bindAppWidgetIdIfAllowed(id, provider)) {
                bindWidget.launch(Intent(AppWidgetManager.ACTION_APPWIDGET_BIND)
                    .putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id)
                    .putExtra(AppWidgetManager.EXTRA_APPWIDGET_PROVIDER, provider))
                return@registerForActivityResult
            }
        }
        configureOrPlace(id)
    }

    private val bindWidget = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { r ->
        if (r.resultCode == RESULT_OK) configureOrPlace(pendingWidget) else dropPendingWidget()
    }

    /** Chat "widgets": the page comes in, then Android's widget list. */
    private fun addWidget() {
        openWidgets()
        if (pendingWidget != -1) dropPendingWidget(quiet = true)
        val id = widgetHost.allocateAppWidgetId()
        pendingWidget = id
        try {
            pickWidget.launch(Intent(AppWidgetManager.ACTION_APPWIDGET_PICK).putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id))
            window.decorView.postDelayed({ say(brain.widgetPick()) }, 120)
        } catch (e: Exception) {
            dropPendingWidget(quiet = true)
            say(brain.widgetNoPicker())
        }
    }

    private fun configureOrPlace(id: Int) {
        val info = widgetManager.getAppWidgetInfo(id) ?: run { dropPendingWidget(); return }
        if (info.configure != null) {
            try {
                widgetHost.startAppWidgetConfigureActivityForResult(this, id, 0, REQ_WIDGET_CONFIGURE, null)
                return
            } catch (e: Exception) { /* no setup screen after all: just place it */ }
        }
        placeWidget(id)
    }

    @Deprecated("Needed for AppWidgetHost.startAppWidgetConfigureActivityForResult")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        @Suppress("DEPRECATION")
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode != REQ_WIDGET_CONFIGURE) return
        if (resultCode == RESULT_OK && pendingWidget != -1) placeWidget(pendingWidget) else dropPendingWidget()
    }

    private fun placeWidget(id: Int) {
        pendingWidget = -1
        val info = widgetManager.getAppWidgetInfo(id)
        val minDp = (info?.minHeight ?: 0) / resources.displayMetrics.density
        val rows = kotlin.math.ceil((minDp + 12f) / 72f).toInt()
        if (!Widgets.open) Widgets.show(true)
        Widgets.add(id, rows)
        Widgets.hit()                                   // the page's own red hit
        say(brain.widgetAdded(widgetLabel(id)))
        brain.consumeActed()
    }

    private fun dropPendingWidget(quiet: Boolean = false) {
        if (pendingWidget != -1) runCatching { widgetHost.deleteAppWidgetId(pendingWidget) }
        pendingWidget = -1
        if (!quiet) say(brain.widgetCancel())
    }

    /** What you picked after dropping a widget onto her. */
    private fun widgetAction(w: io.github.kurtking514_byte.capricorn.ui.PlacedWidget, a: WidgetAction) {
        when (a) {
            WidgetAction.BIGGER -> if (Widgets.resize(w.id, 1)) say(brain.widgetBigger().also { brain.consumeActed() })
            WidgetAction.SMALLER -> if (Widgets.resize(w.id, -1)) say(brain.widgetSmaller().also { brain.consumeActed() })
            WidgetAction.REMOVE -> {
                Widgets.startLeaving(w.id)
                window.decorView.postDelayed({
                    Widgets.remove(w.id)
                    runCatching { widgetHost.deleteAppWidgetId(w.id) }
                    say(brain.widgetRemoved().also { brain.consumeActed() })
                }, 166)
            }
            WidgetAction.CANCEL -> say(brain.widgetKeep())
        }
    }

    // ---- 5.4 focus mode ----

    private val focusHandler = android.os.Handler(android.os.Looper.getMainLooper())
    private val focusEnd = Runnable { focusTimeUp() }
    private val focusChanged: () -> Unit = { focusHandler.post { scheduleFocusEnd() } }

    private fun scheduleFocusEnd() {
        focusHandler.removeCallbacks(focusEnd)
        if (Focus.active) focusHandler.postDelayed(focusEnd, Focus.leftMs() + 150)
    }

    /** The countdown ran out (clock tick or timer): end it and, if home is showing, say the verdict. */
    private fun focusTimeUp() {
        Focus.checkEnd(this)
        if (onHome()) speakVerdict()
    }

    private fun speakVerdict() {
        val v = Focus.verdict ?: return
        Focus.verdict = null
        say(brain.focusVerdict(v))
    }

    /** Chat "focus 25", a clock length, or the gesture: the first time shows the BLOCK THESE list. */
    private fun startFocus(min: Int) {
        when {
            Focus.active -> say(brain.focusAlready((Focus.leftMs() + 59_999) / 60_000))
            !Focus.picked -> openFocusPick(min)
            else -> beginFocus(min)
        }
    }

    private fun openFocusPick(min: Int) {
        focusPickFor = min
        say(if (min > 0) brain.focusPickFirst() else brain.focusEditList())
    }

    private fun beginFocus(min: Int) {
        Focus.start(this, min)
        say(brain.focusStart(min, guard = CapriOverlayService.instance != null))
    }

    /** "focus off" or holding the clock while it runs: quit early. */
    private fun quitFocus() {
        if (!Focus.active) { say(brain.focusNotOn()); return }
        Focus.stop(this, early = true)
        speakVerdict()
    }

    private var vaultPending = false

    private fun openVaultNow() {
        commandId++
        val toLibrary = vaultToLibrary
        window.decorView.postDelayed({
            if (onHome()) {
                if (toLibrary) Library.openHidden() else Vault.open()   // 10.10: the hidden apps open as a library folder
                say(brain.vaultOpen(hiddenApps.size))
            }
        }, 110)
    }

    private var vaultToLibrary = false

    private fun unlockVault(toLibrary: Boolean = false) {
        vaultToLibrary = toLibrary
        // after the PIN screen the success can arrive before Capri is back on screen: then it opens on resume
        val openIt = { if (onHome()) openVaultNow() else vaultPending = true }
        if (!getSystemService(KeyguardManager::class.java).isDeviceSecure) {
            openIt()
            window.decorView.postDelayed({ say(brain.vaultNoLock()) }, 2_500)
            return
        }
        val b = BiometricPrompt.Builder(this)
            .setTitle("Open the vault")
            .setSubtitle("Use your fingerprint, face or screen lock")
        if (Build.VERSION.SDK_INT >= 30) {
            b.setAllowedAuthenticators(BiometricManager.Authenticators.BIOMETRIC_WEAK or BiometricManager.Authenticators.DEVICE_CREDENTIAL)
        } else {
            @Suppress("DEPRECATION") b.setDeviceCredentialAllowed(true)
        }
        try {
            b.build().authenticate(CancellationSignal(), mainExecutor, object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult?) = openIt()
                override fun onAuthenticationError(errorCode: Int, errString: CharSequence?) { say(brain.vaultDenied()) }
            })
        } catch (e: Exception) {
            say(brain.vaultDenied())
        }
    }

    private fun openAppInfo(app: AppEntry) {
        try {
            repo.openAppInfo(app)
        } catch (e: Exception) {
            Toast.makeText(this, "Couldn't open app info", Toast.LENGTH_SHORT).show()
        }
    }
}

/** 5.5: Capri's widget host id, and the request code for a widget's own setup screen. */
private const val WIDGET_HOST_ID = 0x0CA9
private const val REQ_WIDGET_CONFIGURE = 0x0C51

/** 3.6: the screen locks this long after the double-tap, so the red hit and her glitch-out show. */
private const val LOCK_AFTER_MS = 320L

/** C5: she complains once when the battery drops to this percent (not charging). */
private const val LOW_BATTERY = 15

/** C5: at most one notification reaction this often. */
private const val NAME_GAP_MS = 30 * 60_000L   // 5.1: she names a suggested app at most every 30 min
private const val NOTIF_GAP_MS = 10_000L
private const val MUSIC_LINE_GAP_MS = 5 * 60_000L   // 5.6: her song comments at most every 5 min
