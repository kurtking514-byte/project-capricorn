package io.github.kurtking514_byte.capricorn.ui

import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.foundation.layout.statusBarsIgnoringVisibility
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.launch
import androidx.compose.runtime.withFrameMillis
import io.github.kurtking514_byte.capricorn.capri.ContactNumber
import io.github.kurtking514_byte.capricorn.capri.Contacts
import io.github.kurtking514_byte.capricorn.capri.SettingPage
import io.github.kurtking514_byte.capricorn.capri.SettingsSearch

import android.text.format.DateFormat
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.ui.text.font.FontFamily
import io.github.kurtking514_byte.capricorn.capri.Focus
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.graphics.Shadow
import androidx.compose.foundation.layout.fillMaxHeight
import io.github.kurtking514_byte.capricorn.data.Gestures
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import io.github.kurtking514_byte.capricorn.data.AppEntry
import io.github.kurtking514_byte.capricorn.ui.theme.CapriColors
import io.github.kurtking514_byte.capricorn.ui.theme.Exo2
import kotlinx.coroutines.delay
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.random.Random

/**
 * Home: a cyberpunk clock, Capri standing free in the middle with her speech bubble right
 * above her head, the chatbox, and the dock. The chatbox is the main way to do things:
 * type an app name or a command. Swiping up still opens the full app list.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun HomeScreen(
    apps: List<AppEntry>,
    dockApps: List<AppEntry>,
    dockKeys: Set<String>,
    skin: CapriSkin?,
    capriLine: String,
    lineId: Int,
    mood: String,
    resumeTick: Int,
    commandId: Int,                 // goes up each time she runs a command (red hit)
    onSubmit: (String) -> Unit,
    onPoke: (held: Boolean) -> Unit,
    onOpenDrawer: () -> Unit,
    onLaunch: (AppEntry) -> Unit,
    onToggleDock: (AppEntry) -> Unit,
    onAppInfo: (AppEntry) -> Unit,
    onGrabAction: (AppEntry, GrabAction) -> Unit,
    letterPick: Pair<Char, List<AppEntry>>?,       // 3.5: several apps start with the drawn letter
    onLetter: (Char?) -> Unit,
    onPickLetterApp: (AppEntry) -> Unit,
    contactPick: List<ContactNumber>? = null,        // 3.13: "call alex" matched several numbers
    onPickContact: (ContactNumber) -> Unit = {},
    onOpenSetting: (SettingPage) -> Unit = {},        // 3.14: a settings chip in the live search
    onDoubleTapEmpty: () -> Unit,                   // 3.6: lock
    onTwoFingerDown: () -> Unit,                    // 3.7: flashlight
    onTwoFingerHold: () -> Unit,                    // 3.9a: status scan
    nowApps: List<AppEntry> = emptyList(),          // 5.1: apps you usually open around now
    bubbleTap: Boolean = false,                     // 5.1: her line names an app; tap the bubble to open it
    onBubbleTap: () -> Unit = {},
    onOpenNotif: (NotifCards.Card) -> Unit = {},    // 5.2: tap a notification card beside her
    onMusic: (MusicTap) -> Unit = {},               // 5.6: the music card's buttons / swipes
    onRestore: () -> Unit = {},                     // 5.7: RESTORE on the readout
    onRestoreCancel: () -> Unit = {},               // 5.7: CANCEL / tap outside
    onVoiceConfirm: () -> Unit = {},                // 6.1: DOWNLOAD on mobile data
    onVoiceCancel: () -> Unit = {},
    onVoiceOutside: () -> Unit = {},                // 6.1: tap outside the VOICE panel
    vaultApps: List<AppEntry> = emptyList(),         // 5.3: the hidden apps, shown while the vault is open
    onVaultOpen: (AppEntry) -> Unit = {},
    onVaultUnhide: (AppEntry) -> Unit = {},
    onVaultClosed: () -> Unit = {},
    onHidden: () -> Unit = {},                      // 10.10: the App Library's Hidden folder (Android's unlock first)
    onFocusStart: (Int) -> Unit = {},               // 5.4: a length from the clock's row
    onFocusQuit: () -> Unit = {},                   // 5.4: clock held while focus is on
    onFocusApps: () -> Unit = {},
    onFocusAsk: () -> Unit = {},                    // 5.4: the length row just opened (her line)
    onFocusTick: () -> Unit = {},                   // 5.4: the countdown reached zero
    onWidgets: () -> Unit = {},                     // 5.5: straight swipe right = widget page
    onTalk: () -> Unit = {},                        // 6.2: held her with TALK on
    onChatFocus: () -> Unit = {},                   // 7.3: the chatbox got focus (her brain may load ahead)
    onLaunchFrom: (AppEntry, androidx.compose.ui.geometry.Rect) -> Unit = { a, _ -> onLaunch(a) },   // 10.5: grows from its icon
) {
    val openDrawer by rememberUpdatedState(onOpenDrawer)
    val keyboard = LocalSoftwareKeyboardController.current
    val typing = WindowInsets.isImeVisible
    var query by remember { mutableStateOf("") }
    // 10.4: the chat button grows into the type box; Capri hops small to the top while it's open
    val focusManager = LocalFocusManager.current
    val scope = rememberCoroutineScope()
    val tickView = androidx.compose.ui.platform.LocalView.current      // 10.8: light haptic ticks
    var chatOpen by remember { mutableStateOf(false) }
    var small by remember { mutableStateOf(false) }                 // where she's drawn right now
    var hopAt by remember { mutableLongStateOf(0L) }
    var hopK by remember { mutableLongStateOf(Long.MAX_VALUE) }     // ms into the hop glitch
    var boxTop by remember { mutableFloatStateOf(0f) }              // the type box's top edge (root px): she stands on it while small
    val morph = remember { Animatable(0f) }                          // 0 = round button, 1 = type box
    val talkingNow = io.github.kurtking514_byte.capricorn.capri.Talk.live
    val expanded = chatOpen || talkingNow                            // 6.2: words show in the box while you talk
    val chatFocusEarly = remember { FocusRequester() }
    // 5.4: the focus length row under the clock (hides by itself after 8 s)
    var focusLengths by remember { mutableStateOf(false) }
    LaunchedEffect(focusLengths) { if (focusLengths) { delay(8_000); focusLengths = false } }
    // 3.2: long-press on her puts the cursor in the chatbox and brings up the keyboard
    val chatFocus = chatFocusEarly
    fun openChat() {
        if (chatOpen) return
        if (!AppPages.atHome) AppPages.goTo(0)           // 10.5: she answers on home
        tick(tickView)                                   // 10.8: a light tick as the pill starts to grow
        chatOpen = true
        scope.launch {                                   // like the preview: the keyboard follows the grow
            delay(200)
            runCatching { chatFocus.requestFocus() }
            keyboard?.show()
        }
    }
    fun closeChat() {
        if (!chatOpen) return
        chatOpen = false
        query = ""                                       // results go with it
        focusManager.clearFocus()
        keyboard?.hide()
    }
    LaunchedEffect(expanded) { morph.animateTo(if (expanded) 1f else 0f, tween(CHAT_MORPH_MS, easing = CALM_EASE)) }
    LaunchedEffect(chatOpen) {                           // her hop: out where she is, in at the other spot
        if (small == chatOpen) return@LaunchedEffect
        hopAt = android.os.SystemClock.uptimeMillis()
        hopK = 0L
        delay(HOP_OUT_MS)
        small = chatOpen
    }
    LaunchedEffect(hopAt) {
        if (hopAt == 0L) return@LaunchedEffect
        do { withFrameMillis { }; hopK = android.os.SystemClock.uptimeMillis() - hopAt } while (hopK < HOP_MS)
        hopK = Long.MAX_VALUE
    }
    // the keyboard went down (Back): the box goes too
    var imeSeen by remember { mutableStateOf(false) }
    LaunchedEffect(typing, chatOpen) {
        if (!chatOpen) imeSeen = false else if (typing) imeSeen = true else if (imeSeen) closeChat()
    }
    // back home from an app: closed, she's in her spot, no glitch
    LaunchedEffect(resumeTick) {
        if (!chatOpen && !small) return@LaunchedEffect
        small = false; hopK = Long.MAX_VALUE
        chatOpen = false
        query = ""
        morph.snapTo(0f)
        focusManager.clearFocus()
    }
    BackHandler(enabled = chatOpen) { closeChat() }

    // 10.6: the island opens on coming home (and once at start); Android's status bar hides on home
    var islandReq by remember { mutableIntStateOf(0) }
    val activity = LocalContext.current as? android.app.Activity
    val rootView = androidx.compose.ui.platform.LocalView.current
    LaunchedEffect(resumeTick) {
        activity?.window?.let { w ->
            androidx.core.view.WindowCompat.getInsetsController(w, rootView).apply {
                systemBarsBehavior = androidx.core.view.WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
                hide(androidx.core.view.WindowInsetsCompat.Type.statusBars())
            }
        }
        delay(450)
        islandReq++
    }

    // 10.5: app pages to the right of home (home = page 0); pageX 0 = home showing
    var pageW by remember { mutableFloatStateOf(0f) }
    val pageX = remember { Animatable(0f) }
    val pinnedOrder = remember(dockApps) { dockApps.map { it.key } }
    val appPages = remember(apps, pinnedOrder) { appPageList(apps, pinnedOrder) }
    AppPages.count = 2 + appPages.size                  // 10.10: home, the App Library, then the icon pages
    LaunchedEffect(AppPages.target) { if (AppPages.target != 1) Library.reset() }   // leaving the library closes its search / folder
    var landed by remember { mutableIntStateOf(0) }
    LaunchedEffect(AppPages.req, pageW) {
        val to = -AppPages.target.coerceAtMost(appPages.size + 1) * pageW
        val v0 = AppPages.velocity
        AppPages.velocity = 0f
        if (AppPages.animate && pageW > 0f) {
            // 10.8: a spring with no bounce that keeps your flick's speed (capped so it never shoots past)
            val d = pageX.value - to
            val v = if (d * v0 < 0f && kotlin.math.abs(v0) > PAGE_OMEGA * kotlin.math.abs(d)) -kotlin.math.sign(d) * PAGE_OMEGA * kotlin.math.abs(d) else v0
            pageX.animateTo(to, spring(dampingRatio = 1f, stiffness = PAGE_STIFFNESS), initialVelocity = v)
            if (AppPages.target != landed) tick(tickView, TICK_PAGE)          // 10.8: a tiny tick as the page lands
        } else pageX.snapTo(to)
        landed = AppPages.target
    }
    var grabFrom by remember { mutableFloatStateOf(0f) }               // 10.8: where the pages were when grabbed
    val pokeOrListen: (Boolean) -> Unit = { held ->
        if (held && Gestures.talk) onTalk()             // 6.2: push-to-talk
        else {
            if (held) openChat()                         // 10.4: holding her opens the type box
            onPoke(held)
        }
    }
    // 6.2: the newest heard word glitches in for one 83 ms step
    var wordGlitch by remember { mutableStateOf(false) }
    LaunchedEffect(io.github.kurtking514_byte.capricorn.capri.Talk.wordAt) {
        if (io.github.kurtking514_byte.capricorn.capri.Talk.wordAt == 0L || !Effects.show) return@LaunchedEffect
        wordGlitch = true; delay(83); wordGlitch = false
    }

    // Her line types itself out; she "talks" while it does.
    var shown by remember { mutableIntStateOf(0) }
    val lineNow by rememberUpdatedState(capriLine)               // 7.2: a brain reply keeps growing while it streams
    LaunchedEffect(lineId) {
        shown = 0
        var idle = 0                                              // a few quiet ticks first: the last words may still be landing
        while (true) {
            if (shown < lineNow.length) { shown++; idle = 0 }
            else if (!io.github.kurtking514_byte.capricorn.capri.Brain.streaming && ++idle > 3) break
            delay(22)
        }
    }
    val speaking = shown < capriLine.length

    // Smooth entrance once the boot has finished (her first line), a spring "pop" on her
    // speech bubble for every new line, and a quick crimson flash across the screen.
    val enter = remember { Animatable(0f) }
    val pop = remember { Animatable(1f) }
    val flash = remember { Animatable(0f) }
    LaunchedEffect(lineId > 0) {
        if (lineId > 0) {
            if (Effects.show) enter.snapTo(1f)         // 4.6d: the boot snaps off and home is already in place
            else enter.animateTo(1f, tween(450, easing = CALM_EASE))   // 10.3: calm, soft fade + slide in
        }
    }
    LaunchedEffect(lineId) {
        if (lineId > 0) {
            pop.snapTo(0f)
            pop.animateTo(1f, spring(dampingRatio = 0.5f, stiffness = Spring.StiffnessMediumLow))
        }
    }
    LaunchedEffect(lineId) {
        if (lineId > 1 && Effects.show) {             // 10.3: no crimson flash on her lines when calm
            flash.snapTo(0.34f)
            flash.animateTo(0f, tween(240))
        }
    }
    // C3: 0 = nothing, 1 = full-screen crimson, 2 = crimson slash
    var commandHit by remember { mutableIntStateOf(0) }
    LaunchedEffect(commandId) {
        if (commandId == 0 || !Effects.show) return@LaunchedEffect   // 10.3: no red hit when calm
        commandHit = 1; delay(70)
        commandHit = 0; delay(40)
        commandHit = 2; delay(60)
        commandHit = 0
    }

    val suggestions = remember(query, apps) {
        val q = query.trim().replace(Regex("^(open|launch|start|run)\\s+", RegexOption.IGNORE_CASE), "")
        if (q.isEmpty()) emptyList()
        else (apps.filter { it.label.startsWith(q, ignoreCase = true) } +
            apps.filter { !it.label.startsWith(q, ignoreCase = true) && it.label.contains(q, ignoreCase = true) })
            .take(4)
    }
    // 3.14: the same live search also finds contacts (only if Contacts access is already on) and settings pages
    val context = androidx.compose.ui.platform.LocalContext.current
    val contactHits = remember(query) {
        val q = query.trim().replace(Regex("^(call|phone|dial|ring)\\s+", RegexOption.IGNORE_CASE), "")
        if (q.length < 2) emptyList() else Contacts.find(context, q, all = true).take(3)
    }
    val settingHits = remember(query) { SettingsSearch.search(query, 3) }
    val labeled = listOf(suggestions.isNotEmpty(), contactHits.isNotEmpty(), settingHits.isNotEmpty()).count { it } > 1

    fun submit() {
        if (query.isNotBlank()) tick(tickView)           // 10.8: a light tick on send
        val text = query
        query = ""
        onSubmit(text)
    }

    // 10.7: the glass redraws while pages slide / the chat box grows, so its blur stays lined up with the photo
    CompositionLocalProvider(LocalGlassMotion provides { pageX.value; morph.value }) {
    Box(
        Modifier
            .fillMaxSize()                               // 4.6a: no background, the wallpaper shows through
            .onSizeChanged { pageW = it.width.toFloat() }
            .trackGaze()                                 // she looks toward wherever you touch
            // straight swipe up = app list; any other one-finger stroke on the empty screen = a letter (3.5)
            .homeStrokes(onDrawer = { if (!Vault.isOpen) openDrawer() }, onLetter = onLetter, onDoubleTap = onDoubleTapEmpty,
                onTwoFingerDown = onTwoFingerDown, onTwoFingerHold = onTwoFingerHold,
                onSwipeRight = { if (!Vault.isOpen) onWidgets() },
                onSwipeLeft = { if (!Vault.isOpen) openDrawer() },            // 10.5: the app pages
                active = { AppPages.atHome },
                // 10.8: a flat swipe left follows your finger and settles on let go
                onPageGrab = { scope.launch { pageX.stop() }; grabFrom = pageX.value },
                onPageDrag = { dx -> if (!Vault.isOpen) scope.launch { pageX.snapTo(rubber(grabFrom + dx, pageW)) } },
                onPageRelease = { dx, vx ->
                    AppPages.settle(pageX.value, pageW, dx, vx, FLICK_DP_PER_S * tickView.resources.displayMetrics.density)
                },
                // 10.9: swipe down = the type box, growing out of the pill under your finger
                pullOk = { AppPages.atHome && kotlin.math.abs(pageX.value) < 1f && !chatOpen && !Vault.isOpen },
                onPull = { dy ->
                    val d = tickView.resources.displayMetrics.density
                    scope.launch { morph.snapTo(((dy - PULL_AT_DP * d) / (PULL_LEN_DP * d)).coerceIn(0f, 1f)) }
                },
                onPullEnd = { dy, vy ->
                    val d = tickView.resources.displayMetrics.density
                    if (dy >= 0f && (morph.value > PULL_OPEN || vy > PULL_FLICK_DP_PER_S * d)) openChat()
                    else scope.launch { morph.animateTo(0f, tween(300, easing = CALM_EASE)) }
                })
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer { translationX = pageX.value }     // 10.5: slides away as the app pages come in
                .windowInsetsPadding(WindowInsets.statusBarsIgnoringVisibility)   // 10.6: the status bar is hidden on home
                .navigationBarsPadding()
                .padding(horizontal = 16.dp),
        ) {
            run {                                       // 10.6: the clock is the island now (old Clock code kept)
                Spacer(Modifier.height(16.dp))
                if (focusLengths) FocusLengths(
                    onPick = { focusLengths = false; onFocusStart(it) },
                    onApps = { focusLengths = false; onFocusApps() },
                )
            }

            CapriStage(
                skin = skin,
                text = capriLine.take(shown),
                speaking = speaking,
                mood = mood,
                moodId = lineId,
                enter = {
                    when {
                        BootDock.active -> 0f                              // 4.6d: the boot draws her
                        !Effects.show -> if (lineId > 0) 1f else 0f        // 10.3: she glitches in herself (CapriAway.appear)
                        else -> enter.value.coerceIn(0f, 1f)
                    }
                },
                pop = { pop.value },
                onPoke = pokeOrListen,
                bubbleTap = bubbleTap,
                onBubbleTap = onBubbleTap,
                onOpenNotif = onOpenNotif,
                onMusic = onMusic,
                small = small,
                hopK = { hopK },
                boxTop = { boxTop },
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
            )

            Spacer(Modifier.height(150.dp))               // 10.8: she stands in the middle of the screen (was 92 dp)
            // 10.4: the dock is hidden (code kept: Dock); pinned apps stay saved for the app pages (10.5)
        }

        // 10.5: the app pages and their dots
        AppPagesLayer(
            pages = appPages, x = pageX, width = pageW, pinned = dockKeys,
            onLaunch = onLaunchFrom, onTogglePin = onToggleDock, onAppInfo = onAppInfo,
            library = { m -> LibraryPage(apps, dockKeys, onLaunchFrom, onToggleDock, onAppInfo, onHidden, m) },
        )
        PageDots(
            count = 2 + appPages.size, x = { pageX.value }, width = pageW,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(bottom = 104.dp)
                .graphicsLayer { alpha = if (Library.searching) 0f else 1f - morph.value.coerceIn(0f, 1f) },
        )

        // 10.6: the island clock at the top middle (around the camera hole)
        Island(
            openReq = islandReq,
            shut = chatOpen,
            resumeTick = resumeTick,
            onHold = { if (Focus.active) onFocusQuit() else { focusLengths = true; onFocusAsk() } },
            onFocusTick = onFocusTick,
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = 8.dp)
                .bootSlot(BootDock.CLOCK)                   // 4.6d: struck with the chat button
                .graphicsLayer {
                    alpha = if (BootDock.active || BootDock.CLOCK in BootDock.struck) 1f else enter.value.coerceIn(0f, 1f)
                },
        )

        // 10.4: tap anywhere outside the type box = close it
        if (chatOpen) Box(Modifier.fillMaxSize().pointerInput(Unit) { detectTapGestures { closeChat() } })

        // 10.4: the chat button / type box at the bottom middle, search results and picks above it
        // (10.10: out of the way while you search the App Library)
        if (!Library.searching) BoxWithConstraints(
            Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.ime.union(WindowInsets.navigationBars))
                .padding(horizontal = 12.dp),
            contentAlignment = Alignment.BottomCenter,
        ) {
            val full = maxWidth
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = androidx.compose.ui.unit.lerp(28.dp, 10.dp, morph.value.coerceIn(0f, 1f))),
            ) {
                if (suggestions.isNotEmpty() || contactHits.isNotEmpty() || settingHits.isNotEmpty()) {
                    fun done() { query = ""; closeChat() }
                    if (labeled && suggestions.isNotEmpty()) SearchLabel("APPS")
                    if (suggestions.isNotEmpty()) Row(
                        horizontalArrangement = Arrangement.SpaceEvenly,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 6.dp),
                    ) {
                        suggestions.forEach { app ->
                            AppItem(
                                app = app,
                                inDock = app.key in dockKeys,
                                showLabel = true,
                                onLaunch = { done(); onLaunch(it) },
                                onToggleDock = onToggleDock,
                                onAppInfo = onAppInfo,
                                modifier = Modifier.weight(1f),
                                draggable = false,                          // 10.4: she's small up top while you type
                            )
                        }
                    }
                    if (contactHits.isNotEmpty()) {
                        if (labeled) SearchLabel("CONTACTS")
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth().padding(top = 4.dp)) {
                            contactHits.forEach { c -> SearchChip(c.name, c.type, Modifier.weight(1f)) { done(); onPickContact(c) } }
                            repeat(3 - contactHits.size) { Spacer(Modifier.weight(1f)) }
                        }
                    }
                    if (settingHits.isNotEmpty()) {
                        if (labeled) SearchLabel("SETTINGS")
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth().padding(top = 4.dp)) {
                            settingHits.forEach { pg -> SearchChip(pg.title, if (pg.isCapri) "CAPRI" else "SETTINGS", Modifier.weight(1f)) { done(); onOpenSetting(pg) } }
                            repeat(3 - settingHits.size) { Spacer(Modifier.weight(1f)) }
                        }
                    }
                } else if (contactPick != null) {
                    // 3.13: "Call who?": up to 4 matching numbers; tap one = dialer with it typed in
                    Text(
                        "Call who?", color = Color.White.copy(alpha = 0.7f),
                        style = MaterialTheme.typography.labelSmall, letterSpacing = 1.5.sp,
                        modifier = Modifier.fillMaxWidth().padding(top = 6.dp, start = 4.dp),
                    )
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                    ) {
                        contactPick.forEach { c ->
                            Column(
                                Modifier.weight(1f).clip(RoundedCornerShape(14.dp)).glass(RoundedCornerShape(14.dp))   // 10.6
                                    .clickable { onPickContact(c) }
                                    .padding(horizontal = 10.dp, vertical = 8.dp),
                            ) {
                                Text(c.name, color = Color.White, fontSize = 14.sp, maxLines = 1,
                                    overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
                                Text(c.type, color = CapriColors.Dim, fontSize = 10.sp, fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace, maxLines = 1)
                            }
                        }
                    }
                } else if (letterPick != null) {
                    // 3.5: "Pick one": up to 4 apps that start with the letter you drew, most used first
                    Text(
                        "Starts with ${letterPick.first}", color = Color.White.copy(alpha = 0.7f),
                        style = MaterialTheme.typography.labelSmall, letterSpacing = 1.5.sp,
                        modifier = Modifier.fillMaxWidth().padding(top = 6.dp, start = 4.dp),
                    )
                    Row(
                        horizontalArrangement = Arrangement.SpaceEvenly,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        letterPick.second.forEach { app ->
                            AppItem(
                                app = app,
                                inDock = app.key in dockKeys,
                                showLabel = true,
                                onLaunch = onPickLetterApp,
                                onToggleDock = onToggleDock,
                                onAppInfo = onAppInfo,
                                modifier = Modifier.weight(1f),
                                draggable = true,
                            )
                        }
                    }
                } else if (nowApps.isNotEmpty() && chatOpen && query.isEmpty()) {   // 10.4: NOW lives in the open box
                    NowRow(
                        nowApps, dockKeys, onLaunch, onToggleDock, onAppInfo,
                        Modifier.graphicsLayer { alpha = ((morph.value - 0.3f) / 0.7f).coerceIn(0f, 1f) },
                    )
                }
                Spacer(Modifier.height(10.dp))
                val talking = talkingNow
                ChatBox(
                    m = morph.value.coerceIn(0f, 1f),
                    fullWidth = full,
                    value = if (talking) io.github.kurtking514_byte.capricorn.capri.Talk.words else query,
                    onValueChange = { if (!talking) query = it },
                    readOnly = talking,
                    placeholder = if (talking) "…" else "Say something to Capri",
                    transformation = if (talking && wordGlitch) LastWordGlitch else VisualTransformation.None,
                    focus = chatFocus,
                    onFocused = onChatFocus,
                    onOpen = ::openChat,
                    onSend = ::submit,
                    modifier = Modifier
                        .onGloballyPositioned { boxTop = it.positionInRoot().y }   // she stands on top of it while small
                        .bootSlot(BootDock.CHAT)                // boot lightning reveals the chat button
                        .graphicsLayer {
                            // struck in the boot: already in place; otherwise it slides in
                            val struck = BootDock.CHAT in BootDock.struck
                            translationY = if (struck || BootDock.active) 0f else 90.dp.toPx() * (1f - enter.value)
                            alpha = if (struck || BootDock.active) 1f else enter.value.coerceIn(0f, 1f)
                        },
                )
            }
        }

        // 3.3: the app you drag, the app she holds + her options menu, the pin lightning
        GrabLayer(inDock = { it.key in dockKeys }, onAction = onGrabAction)
        LetterTrail()                                   // 3.5: the lightning under your finger
        StatusScanPanel()                               // 3.9a: two-finger hold readout
        VaultPanel(vaultApps, onVaultOpen, onVaultUnhide, onVaultClosed)   // 5.3: hidden apps
        LibraryFolderLayer(                                                 // 10.10: an open App Library folder
            vaultApps, dockKeys, onLaunchFrom, onToggleDock, onAppInfo, onVaultOpen, onVaultUnhide, onVaultClosed,
        )
        BackupPanel(onRestore = onRestore, onCancel = onRestoreCancel)       // 5.7: backup / restore readout
        VoicePanel(onVoiceConfirm, onVoiceCancel, onVoiceOutside)             // 6.1: voice model download

        // Crimson flash whenever she does or says something (no touch handling, so it never blocks taps).
        Canvas(Modifier.fillMaxSize()) {
            // C3: hard red hit when she actually does something (full screen, then a slash)
            when (commandHit) {
                1 -> drawRect(CapriColors.Pink)
                2 -> {
                    val cy = size.height * 0.45f
                    val band = size.height * 0.12f
                    val dx = size.width
                    val slash = androidx.compose.ui.graphics.Path().apply {
                        moveTo(-dx, cy + band * 1.6f); lineTo(size.width + dx, cy - band * 2.4f)
                        lineTo(size.width + dx, cy - band * 1.4f); lineTo(-dx, cy + band * 2.6f); close()
                    }
                    drawPath(slash, CapriColors.Pink)
                }
            }
            val a = flash.value
            if (a > 0.004f) {
                drawRect(CapriColors.Pink, alpha = a)
                // two hard-edged slashes across the flash, like her red taking over the screen
                val w = size.width
                val h = size.height
                val dark = (a * 2.2f).coerceAtMost(0.8f)
                drawPath(Path().apply {
                    moveTo(0f, h * 0.30f); lineTo(w, h * 0.18f); lineTo(w, h * 0.24f); lineTo(0f, h * 0.42f); close()
                }, Color.Black, alpha = dark)
                drawPath(Path().apply {
                    moveTo(0f, h * 0.74f); lineTo(w, h * 0.60f); lineTo(w, h * 0.63f); lineTo(0f, h * 0.80f); close()
                }, Color.Black, alpha = dark)
            }
        }
    }
    }
}

/** 5.4: focus time left as mm:ss (h:mm:ss from an hour up). */
internal fun focusLeft(ms: Long): String {
    val s = (ms + 999) / 1_000
    return if (s >= 3_600) "%d:%02d:%02d".format(s / 3_600, s / 60 % 60, s % 60) else "%02d:%02d".format(s / 60, s % 60)
}

/**
 * Cyberpunk clock: a heavy slanted time with a crimson/cyan split, the date on an
 * acid-yellow tag, and a bar of 24 segments showing how far through the day it is.
 */
@Composable
private fun Clock(resumeTick: Int, onHold: () -> Unit, onFocusTick: () -> Unit, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    var now by remember { mutableStateOf(LocalDateTime.now()) }

    // 5.4: focus = the time left in crimson, a draining bar, ENDS / NOW under it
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
    // the clock glitches (2 steps of 83 ms) every time focus starts or stops
    var glitch by remember { mutableIntStateOf(0) }
    var seenFocus by remember { mutableStateOf(focusOn) }
    LaunchedEffect(focusOn) {
        if (focusOn == seenFocus) return@LaunchedEffect
        seenFocus = focusOn
        if (!Effects.show) return@LaunchedEffect                  // 10.3: no clock glitch when calm
        glitch = 1; delay(83); glitch = 2; delay(83); glitch = 0
    }

    // Re-sync on every resume (the phone may have slept), then tick on each minute.
    LaunchedEffect(resumeTick) {
        while (true) {
            now = LocalDateTime.now()
            delay(60_000L - System.currentTimeMillis() % 60_000L)
        }
    }

    val pattern = if (DateFormat.is24HourFormat(context)) "HH:mm" else "h:mm"
    val time = if (focusOn) focusLeft(leftMs) else now.format(DateTimeFormatter.ofPattern(pattern))
    val day = now.format(DateTimeFormatter.ofPattern("EEE", Locale.getDefault())).uppercase()
    val date = now.format(DateTimeFormatter.ofPattern("dd.MM.yy"))
    val timeStyle = TextStyle(
        fontFamily = Exo2,
        fontWeight = FontWeight.Black,
        fontStyle = FontStyle.Italic,
        fontSize = if (time.length > 5) 50.sp else 64.sp,
        letterSpacing = (-1).sp,
    )

    Column(
        modifier.fillMaxWidth()
            .graphicsLayer {
                when (glitch) {
                    1 -> translationX = 3.dp.toPx()
                    2 -> { translationX = -4.dp.toPx(); alpha = 0.6f }
                }
            }
            .pointerInput(Unit) { detectTapGestures(onLongPress = { onHold() }) }
            .background(CapriColors.Panel.copy(alpha = Panels.alpha), CutCornerShape(topEnd = 12.dp, bottomStart = 12.dp))   // 4.6b
            .padding(horizontal = 12.dp, vertical = 8.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                if (focusOn) "// FOCUS" else "// LOCAL TIME",
                color = if (focusOn) CapriColors.Pink else CapriColors.Acid,
                style = MaterialTheme.typography.labelSmall,
                letterSpacing = 3.sp,
                fontWeight = FontWeight.Bold,
            )
            Spacer(Modifier.width(8.dp))
            Box(
                Modifier
                    .weight(1f)
                    .height(1.dp)
                    .background(Psyche.accent.copy(alpha = 0.4f))
            )
            Spacer(Modifier.width(8.dp))
            if (focusOn && Focus.dnd) Text(
                "DND", color = CapriColors.Black, style = MaterialTheme.typography.labelSmall, letterSpacing = 2.sp, fontWeight = FontWeight.Bold,
                modifier = Modifier.background(GLITCH_CRIMSON).padding(horizontal = 4.dp),
            ) else Text("NC-SYS", color = CapriColors.Dim, style = MaterialTheme.typography.labelSmall, letterSpacing = 2.sp)
            if (io.github.kurtking514_byte.capricorn.capri.Talk.waiting) {      // 6.3: mic open, waiting for her name
                Spacer(Modifier.width(6.dp))
                Box(Modifier.size(7.dp).background(GLITCH_CRIMSON))
            }
        }
        Row(verticalAlignment = Alignment.Bottom) {
            // the time, drawn three times: crimson and cyan copies pushed apart behind the white one
            Box {
                Text(time, style = timeStyle, color = if (focusOn) GLITCH_CRIMSON else CapriColors.Pink, modifier = Modifier.offset(x = (-3).dp, y = 1.dp))
                Text(time, style = timeStyle, color = Psyche.accent, modifier = Modifier.offset(x = 3.dp, y = (-1).dp))
                Text(time, style = timeStyle, color = if (focusOn) CapriColors.Pink else CapriColors.Text)
            }
            Spacer(Modifier.weight(1f))
            Column(horizontalAlignment = Alignment.End, modifier = Modifier.padding(bottom = 12.dp)) {
                Text(
                    day,
                    color = CapriColors.Black,
                    fontWeight = FontWeight.Black,
                    style = MaterialTheme.typography.titleMedium,
                    letterSpacing = 3.sp,
                    modifier = Modifier
                        .background(CapriColors.Acid, CutCornerShape(topStart = 8.dp))
                        .padding(start = 12.dp, end = 8.dp, top = 1.dp, bottom = 1.dp),
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    date,
                    color = Psyche.accent,
                    fontWeight = FontWeight.SemiBold,
                    style = MaterialTheme.typography.titleSmall,
                    letterSpacing = 2.sp,
                )
            }
        }
        if (focusOn) {
            // 5.4: thin crimson bar draining as focus runs out, ENDS / NOW under it
            val frac = (leftMs.toFloat() / (Focus.lenMin * 60_000f)).coerceIn(0f, 1f)
            Box(Modifier.fillMaxWidth().height(4.dp).background(Color.White.copy(alpha = 0.12f))) {
                Box(Modifier.fillMaxWidth(frac).height(4.dp).background(GLITCH_CRIMSON))
            }
            Spacer(Modifier.height(5.dp))
            val fmt = DateTimeFormatter.ofPattern(pattern)
            val ends = java.time.Instant.ofEpochMilli(Focus.endAt).atZone(java.time.ZoneId.systemDefault()).toLocalTime().format(fmt)
            Row(Modifier.fillMaxWidth()) {
                Text("ENDS $ends", color = CapriColors.Dim, fontFamily = FontFamily.Monospace, fontSize = 10.sp, letterSpacing = 1.4.sp)
                Spacer(Modifier.weight(1f))
                Text("NOW ${now.format(fmt)}", color = CapriColors.Dim, fontFamily = FontFamily.Monospace, fontSize = 10.sp, letterSpacing = 1.4.sp)
            }
        } else
        // how far through the day: 24 slanted segments, one per hour
        Canvas(
            Modifier
                .fillMaxWidth()
                .height(8.dp)
        ) {
            val gap = 3.dp.toPx()
            val slant = size.height * 0.6f
            val seg = (size.width - slant - gap * 23) / 24f
            for (hour in 0 until 24) {
                val x = hour * (seg + gap)
                val color = when {
                    hour < now.hour -> Psyche.accent
                    hour == now.hour -> CapriColors.Pink
                    else -> Psyche.accent.copy(alpha = 0.18f)
                }
                drawPath(Path().apply {
                    moveTo(x + slant, 0f); lineTo(x + seg + slant, 0f); lineTo(x + seg, size.height); lineTo(x, size.height); close()
                }, color)
            }
        }
    }
}

/**
 * The open area where Capri stands, with her speech bubble floating right above her
 * head. The bubble follows her: when she sits or lies down, it comes down with her.
 */
@Composable
private fun CapriStage(
    skin: CapriSkin?,
    text: String,
    speaking: Boolean,
    mood: String,
    moodId: Int,
    enter: () -> Float,
    pop: () -> Float,
    onPoke: (held: Boolean) -> Unit,
    bubbleTap: Boolean = false,
    onBubbleTap: () -> Unit = {},
    onOpenNotif: (NotifCards.Card) -> Unit = {},
    onMusic: (MusicTap) -> Unit = {},
    small: Boolean = false,                         // 10.4: she stands small at the top left while you type
    hopK: () -> Long = { Long.MAX_VALUE },          // 10.4: ms into her hop glitch
    boxTop: () -> Float = { 0f },                   // the type box's top edge (root px): small, she stands on it
    modifier: Modifier = Modifier,
) {
    val poke by rememberUpdatedState(onPoke)
    val cards by animateFloatAsState(if (small) 0f else 1f, tween(200, easing = CALM_EASE), label = "cards")   // cards step aside while typing
    val density = LocalDensity.current
    val gap = with(density) { 8.dp.toPx() }
    var bubbleHeight by remember { mutableIntStateOf(0) }
    var headTop by remember { mutableFloatStateOf(0f) }
    var stageTop by remember { mutableFloatStateOf(0f) }
    val screenW = with(density) { LocalConfiguration.current.screenWidthDp.dp.toPx() }
    var stageH by remember { mutableFloatStateOf(0f) }
    /** While typing she stands small with her feet on the type box (no lying: user 2026-12-08); stage px she moves down by. */
    fun standDrop(): Float = boxTop() - stageTop - stageH

    Box(modifier.onGloballyPositioned { stageTop = it.positionInRoot().y; stageH = it.size.height.toFloat() }) {
        if (skin != null) {
            CapriSpriteFigure(
                skin = skin,
                speaking = speaking,
                mood = mood,
                moodId = moodId,
                topInset = bubbleHeight + gap * 2.5f,
                onHeadTop = { headTop = it },
                onPoke = onPoke,
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        alpha = enter()
                        if (small) {                         // small, standing on the type box, left of her bubble
                            transformOrigin = TransformOrigin(0.5f, 1f)
                            scaleX = SMALL_SCALE; scaleY = SMALL_SCALE
                            translationX = -SMALL_X * screenW
                            translationY = standDrop()
                        }
                    }
                    .hopGlitch(hopK),
            )
        }

        // 5.2: notification cards she pulled in, on her right (hidden during the boot like she is)
        NotifStack(
            onOpen = onOpenNotif,
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .fillMaxWidth(0.42f)
                .graphicsLayer { alpha = enter() * cards },
        )

        // 5.6: the music card in her left hand (left side of the screen); gone while she's away
        if (!CapriAway.away && cards > 0f) MusicCard(
            onPlayPause = { onMusic(MusicTap.PLAY_PAUSE) },
            onNext = { onMusic(MusicTap.NEXT) },
            onPrevious = { onMusic(MusicTap.PREVIOUS) },
            modifier = Modifier
                .align(androidx.compose.ui.BiasAlignment(-1f, 0.25f))
                .fillMaxWidth(0.42f)
                .graphicsLayer { alpha = enter() * cards },
        )

        val bubbleY by animateFloatAsState(
            targetValue = (headTop - bubbleHeight - gap).coerceAtLeast(0f),
            animationSpec = spring(dampingRatio = 0.7f, stiffness = Spring.StiffnessLow),
            label = "bubbleY",
        )
        SpeechBubble(
            text = text,
            tap = bubbleTap,
            onTap = onBubbleTap,
            tail = !small,
            modifier = Modifier
                .align(if (small) Alignment.TopEnd else Alignment.TopCenter)
                .fillMaxWidth(if (small) 0.56f else 0.92f)           // 10.4: beside her small figure
                .onSizeChanged { if (!small) bubbleHeight = it.height }
                .graphicsLayer {
                    val y = when {
                        small -> stageH - (stageH - headTop) * SMALL_SCALE + standDrop()   // level with her small head
                        else -> bubbleY
                    }
                    translationY = y + 14.dp.toPx() * (1f - pop())
                    val k = hopK()                                   // 10.4: fades out and back in with her hop
                    val hop = when {
                        k < HOP_OUT_MS -> 1f - k / HOP_OUT_MS.toFloat()
                        k < HOP_MS -> (k - HOP_OUT_MS) / HOP_IN_MS.toFloat()
                        else -> 1f
                    }
                    alpha = (if (CapriAway.away) 0f else enter()) * hop  // 3.4: clean home while she's away
                    scaleX = 0.94f + 0.06f * pop()
                    scaleY = 0.94f + 0.06f * pop()
                },
        )
    }
}

/** What Capri is saying: a flat cut-corner bubble with a small tail pointing down at her. */
@Composable
private fun SpeechBubble(text: String, modifier: Modifier = Modifier, tap: Boolean = false, onTap: () -> Unit = {}, tail: Boolean = true) {
    // 10.6: dark glass, round corners, white text, no label or tail; a crimson edge = tap me (5.1)
    val shape = RoundedCornerShape(20.dp)
    Column(
        modifier
            .padding(bottom = 9.dp)
            .clip(shape)
            .glass(shape, if (tap) CapriColors.Pink else GlassEdge)
            .then(if (tap) Modifier.clickable(onClick = onTap) else Modifier)
            .padding(horizontal = 16.dp, vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(Modifier.fillMaxWidth()) {
            val thinking = io.github.kurtking514_byte.capricorn.capri.Brain.thinking && !io.github.kurtking514_byte.capricorn.capri.Brain.streaming
            Text(
                text = text.ifEmpty { " " },
                color = if (io.github.kurtking514_byte.capricorn.capri.Talk.listening || thinking) Color.Transparent else Color.White,   // 6.2: same height while listening
                fontSize = 16.sp,
                lineHeight = 22.sp,
                textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                minLines = 2,
                modifier = Modifier.fillMaxWidth(),
            )
            if (io.github.kurtking514_byte.capricorn.capri.Talk.listening) ListeningLevels(
                if (io.github.kurtking514_byte.capricorn.capri.Talk.handsFree) text.uppercase() else "LISTENING",   // 6.3: "YEAH?" after her name
                Modifier.align(Alignment.BottomCenter),
            ) else if (thinking) ThinkingBlocks(Modifier.align(Alignment.BottomCenter))   // 7.2
        }
        if (tap) Text(
            "Tap to open", color = Color.White.copy(alpha = 0.6f), fontSize = 11.sp, modifier = Modifier.padding(top = 2.dp),
        )
    }
}

/** 6.2: LISTENING (6.3: her answer to her name) + a row of crimson blocks that jump with your voice (snapping every 83 ms). */
@Composable
private fun ListeningLevels(label: String, modifier: Modifier = Modifier) {
    var heights by remember { mutableStateOf(List(14) { 0.1f }) }
    LaunchedEffect(Unit) {
        while (true) {
            val lv = io.github.kurtking514_byte.capricorn.capri.Talk.level
            heights = List(14) { (0.1f + lv * (0.4f + 0.6f * Random.nextFloat())).coerceIn(0.1f, 1f) }
            delay(83)
        }
    }
    Column(modifier) {
        Text(label, color = CapriColors.Pink, fontSize = 10.sp, letterSpacing = 2.sp, maxLines = 1,
            fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace)
        Spacer(Modifier.height(4.dp))
        Row(Modifier.height(22.dp), horizontalArrangement = Arrangement.spacedBy(3.dp), verticalAlignment = Alignment.Bottom) {
            for (h in heights) Box(Modifier.width(7.dp).fillMaxHeight(h).background(GLITCH_CRIMSON))
        }
    }
}

/** 7.2: THINKING + three crimson blocks lighting up one by one (snapping every 166 ms) while her brain works. */
@Composable
private fun ThinkingBlocks(modifier: Modifier = Modifier) {
    var step by remember { mutableIntStateOf(0) }
    LaunchedEffect(Unit) {
        while (true) { delay(166); step++ }
    }
    Column(modifier) {
        Text("THINKING", color = CapriColors.Pink, fontSize = 10.sp, letterSpacing = 2.sp,
            fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace)
        Spacer(Modifier.height(4.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            for (i in 0 until 3) Box(Modifier.size(9.dp).background(if (step % 4 > i) GLITCH_CRIMSON else Color(0xFF1C1824)))
        }
    }
}

/** 6.2: the newest word in the chatbox, crimson with a green copy beside it (one glitch step). */
private object LastWordGlitch : VisualTransformation {
    override fun filter(text: AnnotatedString): TransformedText {
        val s = text.text
        val start = s.trimEnd().lastIndexOf(' ') + 1
        val out = buildAnnotatedString {
            append(s)
            if (start < s.length) addStyle(
                SpanStyle(color = GLITCH_CRIMSON, shadow = Shadow(GLITCH_GREEN, Offset(-8f, 0f), 0f)), start, s.length,
            )
        }
        return TransformedText(out, OffsetMapping.Identity)
    }
}

/** 5.1: apps you usually open around now (Suggest), above the chatbox; snaps with a short glitch when they change. */
@Composable
private fun NowRow(
    apps: List<AppEntry>,
    dockKeys: Set<String>,
    onLaunch: (AppEntry) -> Unit,
    onToggleDock: (AppEntry) -> Unit,
    onAppInfo: (AppEntry) -> Unit,
    modifier: Modifier = Modifier,
) {
    val key = apps.joinToString { it.key }
    var seen by remember { mutableStateOf(key) }
    var step by remember { mutableIntStateOf(-1) }
    LaunchedEffect(key) {
        if (key == seen) return@LaunchedEffect
        seen = key
        if (!Effects.show) return@LaunchedEffect                  // 10.3: no glitch when calm
        step = 0; delay(83); step = 1; delay(83); step = -1
    }
    Row(
        modifier
            .fillMaxWidth()
            .padding(top = 6.dp)
            .offset(x = when (step) { 0 -> 3.dp; 1 -> (-2).dp; else -> 0.dp })
            .drawBehind {
                val d = 4.dp.toPx()
                if (step == 0) {
                    drawRect(GLITCH_GREEN, Offset(-d, 0f), size)
                    drawRect(GLITCH_CRIMSON, Offset(d, 0f), size)
                }
            }
            .glass(RoundedCornerShape(20.dp))                               // 10.6
            .padding(horizontal = 8.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            "Now", color = Color.White.copy(alpha = 0.6f), fontSize = 11.sp, modifier = Modifier.padding(start = 4.dp, end = 4.dp),
        )
        apps.forEach { app ->
            AppItem(
                app = app,
                inDock = app.key in dockKeys,
                showLabel = true,
                onLaunch = onLaunch,
                onToggleDock = onToggleDock,
                onAppInfo = onAppInfo,
                modifier = Modifier.weight(1f),
                draggable = true,
            )
        }
        repeat(4 - apps.size) { Spacer(Modifier.weight(1f)) }
    }
}

/** Empty slots shown in the dock when no apps are pinned. */
private const val EMPTY_SLOTS = 4

@Composable
private fun Dock(
    apps: List<AppEntry>,
    onLaunch: (AppEntry) -> Unit,
    onToggleDock: (AppEntry) -> Unit,
    onAppInfo: (AppEntry) -> Unit,
    onEmptySlot: () -> Unit,
) {
    val shape = CutCornerShape(topStart = 12.dp, bottomEnd = 12.dp)
    LaunchedEffect(apps.size) {                         // forget slots that no longer exist
        val used = if (apps.isEmpty()) EMPTY_SLOTS else apps.size
        BootDock.slots.keys.filter { it >= used && it < BootDock.CHAT }.forEach { BootDock.slots.remove(it) }
    }
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, CapriColors.Cyan.copy(alpha = 0.5f), shape)
            .background(CapriColors.Panel.copy(alpha = Panels.alpha), shape)                  // 4.6b
            .padding(vertical = 6.dp, horizontal = 8.dp),
    ) {
        if (apps.isEmpty()) {
            // Nothing pinned: 4 empty slots (the boot's lightning reveals them). Tap one to pick an app.
            val slotShape = CutCornerShape(topStart = 8.dp, bottomEnd = 8.dp)
            Row(
                horizontalArrangement = Arrangement.SpaceEvenly,
                modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
            ) {
                repeat(EMPTY_SLOTS) { i ->
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .bootSlot(i)
                            .size(48.dp)
                            .border(1.dp, CapriColors.Cyan.copy(alpha = 0.35f), slotShape)
                            .clickable(onClick = onEmptySlot),
                    ) {
                        Text("+", color = CapriColors.Dim, style = MaterialTheme.typography.titleMedium)
                    }
                }
            }
        } else {
            Row(
                horizontalArrangement = Arrangement.SpaceEvenly,
                modifier = Modifier.fillMaxWidth(),
            ) {
                apps.forEachIndexed { i, app ->
                    Box(Modifier.bootSlot(i)) {          // boot lightning reveals each slot
                        AppItem(
                            app = app,
                            inDock = true,
                            showLabel = false,
                            onLaunch = onLaunch,
                            onToggleDock = onToggleDock,
                            onAppInfo = onAppInfo,
                            draggable = true,
                        )
                    }
                }
            }
        }
    }
}

/** 3.14: small label over a live search row (APPS / CONTACTS / SETTINGS). */
@Composable
private fun SearchLabel(text: String) {
    Text(
        text.lowercase().replaceFirstChar { it.uppercase() }, color = Color.White.copy(alpha = 0.7f), fontSize = 12.sp,
        modifier = Modifier.fillMaxWidth().padding(top = 6.dp, start = 4.dp),
    )
}

/** 3.14: flat crimson-edged chip: [title] on top, small [sub] (MOBILE / SETTINGS / CAPRI) under it. */
@Composable
private fun SearchChip(title: String, sub: String, modifier: Modifier, onClick: () -> Unit) {
    Column(
        modifier.clip(RoundedCornerShape(14.dp)).glass(RoundedCornerShape(14.dp))          // 10.6
            .clickable(onClick = onClick).padding(horizontal = 10.dp, vertical = 8.dp),
    ) {
        Text(title, color = Color.White, fontSize = 14.sp, maxLines = 1,
            overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
        Text(sub.lowercase().replaceFirstChar { it.uppercase() }, color = Color.White.copy(alpha = 0.6f), fontSize = 11.sp, maxLines = 1)
    }
}
