package io.github.kurtking514_byte.capricorn.ui

import android.content.pm.ApplicationInfo
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsIgnoringVisibility
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.kurtking514_byte.capricorn.data.AppEntry

/*
 * 10.10: the App Library (preview/home-lab.html, approved 2026-12-08). Page 2, right beside Capri (the A-Z icon
 * pages come after it). Every app sits in a folder, sorted for you: the category the app gives Android, else
 * Capri's guess from its name, else Other. Folders are glass squares, 2 a row: 3 big icons you can tap + 4 small
 * ones (tap = the whole folder opens, growing out of its square). Hidden at the bottom shows only a lock: Android's
 * own fingerprint / face / PIN check, then the hidden apps open as a folder (hold one = Open / Unhide), locked again
 * when it closes or you leave home. The search bar on top turns the page into one A-Z list that filters as you type.
 */

/** What the library shows right now. */
object Library {
    var searching by mutableStateOf(false)
    var query by mutableStateOf("")
    var folder by mutableStateOf<LibFolder?>(null)
        private set
    /** Where the Hidden folder's lock sits, so the hidden apps grow out of it. */
    var hiddenFrom = Rect.Zero

    fun open(f: LibFolder) { folder = f }
    fun openHidden() { folder = LibFolder("Hidden", emptyList(), hiddenFrom, hidden = true) }

    /** Closes the open folder; true if it was the hidden one (she says it's locked). */
    fun closeFolder(): Boolean {
        val f = folder ?: return false
        folder = null
        return f.hidden
    }

    fun endSearch() { searching = false; query = "" }
    fun reset() { endSearch(); folder = null }
    /** Leaving home: the hidden apps lock at once. */
    fun lock() { if (folder?.hidden == true) folder = null }
}

class LibFolder(val name: String, val apps: List<AppEntry>, val from: Rect, val hidden: Boolean = false)

internal enum class Shelf(val title: String) {
    SOCIAL("Social"), PRODUCTIVITY("Productivity"), GAMES("Games"), MUSIC("Music & audio"), VIDEO("Videos"),
    PHOTOS("Photos & art"), NEWS("News & reading"), MAPS("Maps & travel"), MONEY("Money & shopping"),
    HEALTH("Health & fitness"), LEARNING("Learning"), UTILITIES("Utilities"), OTHER("Other"),
}

/**
 * Capri's guesses for apps that give Android no category, checked in this order (the first hit wins).
 * Words of 6+ letters match anywhere in the package name or label; shorter ones only as a whole word.
 */
private val GUESSES: List<Pair<Shelf, List<String>>> = listOf(
    Shelf.PRODUCTIVITY to listOf("chatgpt", "openai", "gemini", "bard", "claude", "copilot", "perplexity"),
    Shelf.LEARNING to listOf("duolingo", "learn", "study", "translate", "classroom", "khanacademy", "coursera", "quizlet", "brainly", "photomath", "school", "dictionary"),
    Shelf.SOCIAL to listOf("whatsapp", "telegram", "messenger", "messaging", "messages", "instagram", "facebook", "snapchat", "twitter", "tiktok", "musically", "discord", "signal", "reddit", "linkedin", "threads", "wechat", "viber", "contacts", "dialer", "phone", "mail", "gmail", "outlook", "email"),
    Shelf.MONEY to listOf("bank", "banking", "pay", "gpay", "paytm", "phonepe", "wallet", "paypal", "venmo", "cash", "amazon", "shop", "shopping", "flipkart", "ebay", "temu", "shein", "aliexpress", "myntra", "meesho", "finance", "invest", "trading", "zerodha", "groww", "crypto", "coinbase", "binance"),
    Shelf.HEALTH to listOf("health", "fitness", "fitbit", "workout", "strava", "sleep", "calm", "headspace", "yoga", "food", "eats", "zomato", "swiggy", "doordash", "recipe", "meditat"),
    Shelf.MUSIC to listOf("music", "spotify", "soundcloud", "deezer", "shazam", "podcast", "audible", "radio", "recorder", "audio"),
    Shelf.VIDEO to listOf("youtube", "netflix", "primevideo", "disney", "hotstar", "twitch", "video", "videos", "mxplayer", "tv"),
    Shelf.PHOTOS to listOf("camera", "photos", "photo", "gallery", "lens", "snapseed", "lightroom", "picsart", "canva", "pinterest", "paint", "sketch"),
    Shelf.MAPS to listOf("maps", "waze", "uber", "lyft", "grab", "ola", "booking", "airbnb", "travel", "transit", "flight", "flights", "train", "metro", "compass", "trip", "tripadvisor"),
    Shelf.GAMES to listOf("game", "games", "gaming", "chess", "puzzle", "sudoku", "solitaire", "roblox", "minecraft"),
    Shelf.NEWS to listOf("news", "kindle", "books", "reader", "medium", "wikipedia", "quora", "flipboard", "magazines", "comics", "manga"),
    Shelf.PRODUCTIVITY to listOf("calendar", "docs", "drive", "sheets", "slides", "keep", "notes", "notion", "todo", "tasks", "office", "word", "excel", "powerpoint", "files", "documentsui", "scanner", "dropbox", "onedrive", "zoom", "meet", "teams", "slack", "trello"),
    Shelf.UTILITIES to listOf("clock", "deskclock", "alarm", "calculator", "settings", "chrome", "browser", "firefox", "opera", "brave", "flashlight", "torch", "weather", "vending", "quicksearchbox", "launcher", "security", "cleaner", "authenticator", "vpn", "backup"),
)

private val WORD_SPLIT = Regex("[^\\p{L}\\p{N}]+")

internal fun shelfOf(app: AppEntry): Shelf {
    when (app.category) {
        ApplicationInfo.CATEGORY_GAME -> return Shelf.GAMES
        ApplicationInfo.CATEGORY_AUDIO -> return Shelf.MUSIC
        ApplicationInfo.CATEGORY_VIDEO -> return Shelf.VIDEO
        ApplicationInfo.CATEGORY_IMAGE -> return Shelf.PHOTOS
        ApplicationInfo.CATEGORY_SOCIAL -> return Shelf.SOCIAL
        ApplicationInfo.CATEGORY_NEWS -> return Shelf.NEWS
        ApplicationInfo.CATEGORY_MAPS -> return Shelf.MAPS
        ApplicationInfo.CATEGORY_PRODUCTIVITY -> return Shelf.PRODUCTIVITY
        ApplicationInfo.CATEGORY_ACCESSIBILITY -> return Shelf.UTILITIES
    }
    val hay = (app.packageName + " " + app.label).lowercase()
    val words = hay.split(WORD_SPLIT).toSet()
    for ((shelf, keys) in GUESSES) {
        if (keys.any { if (it.length >= 6) it in hay else it in words }) return shelf
    }
    return Shelf.OTHER
}

/** The folders: biggest first, Other last; apps A-Z inside each. */
internal fun libraryFolders(apps: List<AppEntry>): List<Pair<Shelf, List<AppEntry>>> =
    apps.groupBy(::shelfOf).toList()
        .sortedWith(compareBy({ it.first == Shelf.OTHER }, { -it.second.size }))
        .map { (s, l) -> s to l.sortedBy { it.label.lowercase() } }

private val TILE = RoundedCornerShape(28.dp)
private val LABEL = TextStyle(color = Color.White, fontSize = 13.sp, shadow = Shadow(Color.Black.copy(alpha = 0.35f), Offset(0f, 2f), 4f))

/** The folders and their apps fade out softly at the top and bottom of the scrolling area. */
private fun Modifier.fadeEdges(): Modifier = graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
    .drawWithContent {
        drawContent()
        val f = (16.dp.toPx() / size.height).coerceIn(0f, 0.5f)
        drawRect(
            Brush.verticalGradient(0f to Color.Transparent, f to Color.Black, 1f - f to Color.Black, 1f to Color.Transparent),
            blendMode = BlendMode.DstIn,
        )
    }

/** Page 2: the search bar, then the folders (or the A-Z list while searching). */
@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
internal fun LibraryPage(
    apps: List<AppEntry>,
    pinned: Set<String>,
    onLaunch: (AppEntry, Rect) -> Unit,
    onTogglePin: (AppEntry) -> Unit,
    onAppInfo: (AppEntry) -> Unit,
    onHidden: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val folders = remember(apps) { libraryFolders(apps) }
    val focus = LocalFocusManager.current
    LaunchedEffect(Library.searching) { if (!Library.searching) focus.clearFocus() }
    Column(
        modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.statusBarsIgnoringVisibility)   // 10.6: status bar hidden
            .padding(top = 20.dp),
    ) {
        SearchBar()
        Spacer(Modifier.height(8.dp))
        if (Library.searching) {
            AzList(apps, onLaunch)
        } else {
            val scroll = rememberScrollState()
            val outer = LocalGlassMotion.current
            CompositionLocalProvider(LocalGlassMotion provides { outer(); scroll.value }) {   // glass stays lined up while scrolling
                Column(
                    Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .navigationBarsPadding()
                        .padding(bottom = 120.dp)                 // ends above the dots and the chat button
                        .fadeEdges()
                        .verticalScroll(scroll)
                        .padding(start = 24.dp, end = 24.dp, top = 8.dp, bottom = 24.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    val tiles: List<Pair<Shelf, List<AppEntry>>?> = folders + listOf(null)   // null = Hidden
                    tiles.chunked(2).forEach { row ->
                        Row(horizontalArrangement = Arrangement.spacedBy(22.dp)) {
                            row.forEach { t ->
                                if (t == null) HiddenTile(onHidden, Modifier.weight(1f))
                                else FolderTile(t.first.title, t.second, pinned, onLaunch, onTogglePin, onAppInfo, Modifier.weight(1f))
                            }
                            if (row.size == 1) Spacer(Modifier.weight(1f))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SearchBar() {
    val keyboard = LocalSoftwareKeyboardController.current
    Row(Modifier.fillMaxWidth().padding(horizontal = 24.dp), verticalAlignment = Alignment.CenterVertically) {
        Row(
            Modifier
                .weight(1f)
                .height(40.dp)
                .glass(RoundedCornerShape(20.dp))
                .padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Canvas(Modifier.size(16.dp)) {                       // magnifier
                val u = size.width / 16f
                val st = Stroke(1.8f * u, cap = StrokeCap.Round)
                val c = Color.White.copy(alpha = 0.75f)
                drawCircle(c, 5f * u, Offset(7f * u, 7f * u), style = st)
                drawLine(c, Offset(11f * u, 11f * u), Offset(14.6f * u, 14.6f * u), 1.8f * u, StrokeCap.Round)
            }
            Spacer(Modifier.width(8.dp))
            Box(Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                if (Library.query.isEmpty()) Text("App Library", color = Color.White.copy(alpha = 0.72f), fontSize = 15.sp)
                BasicTextField(
                    value = Library.query,
                    onValueChange = { Library.query = it; Library.searching = true },
                    singleLine = true,
                    textStyle = TextStyle(color = Color.White, fontSize = 15.sp),
                    cursorBrush = SolidColor(Color.White),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(onSearch = { keyboard?.hide() }),
                    modifier = Modifier.fillMaxWidth().onFocusChanged { if (it.isFocused) Library.searching = true },
                )
            }
        }
        if (Library.searching) {
            Text(
                "Cancel", color = Color.White, fontSize = 15.sp,
                modifier = Modifier
                    .padding(start = 12.dp)
                    .clickable(remember { MutableInteractionSource() }, null) { Library.endSearch() },
            )
        }
    }
}

/** One A-Z list of every app, filtered by the start of any word in its name. */
@Composable
private fun androidx.compose.foundation.layout.ColumnScope.AzList(apps: List<AppEntry>, onLaunch: (AppEntry, Rect) -> Unit) {
    val q = Library.query.trim().lowercase()
    val groups = remember(apps, q) {
        apps.filter { a -> q.isEmpty() || a.label.lowercase().split(WORD_SPLIT).any { it.startsWith(q) } || a.label.lowercase().startsWith(q) }
            .sortedBy { it.label.lowercase() }
            .groupBy { a -> a.label.firstOrNull()?.uppercaseChar()?.takeIf { it.isLetter() } ?: '#' }
    }
    LazyColumn(
        Modifier.fillMaxWidth().weight(1f).imePadding().fadeEdges(),
        contentPadding = PaddingValues(start = 24.dp, end = 24.dp, top = 4.dp, bottom = 24.dp),
    ) {
        if (groups.isEmpty()) item {
            Text("No apps match", color = Color.White.copy(alpha = 0.7f), fontSize = 15.sp, modifier = Modifier.padding(top = 18.dp))
        }
        groups.forEach { (letter, list) ->
            item(key = "h$letter") {
                Text(
                    letter.toString(), color = Color.White.copy(alpha = 0.6f), fontSize = 13.sp, fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(top = 12.dp, bottom = 2.dp),
                )
            }
            items(list, key = { it.key }) { app -> AzRow(app, onLaunch) }
        }
    }
}

@Composable
private fun AzRow(app: AppEntry, onLaunch: (AppEntry, Rect) -> Unit) {
    var bounds by remember { mutableStateOf(Rect.Zero) }
    Row(
        Modifier
            .fillMaxWidth()
            .clickable(remember { MutableInteractionSource() }, null) { onLaunch(app, bounds) }
            .padding(vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        AppIcon(app, 40.dp, 11.dp, Modifier.onGloballyPositioned { bounds = it.boundsInRoot() })
        Spacer(Modifier.width(14.dp))
        Text(app.label, color = Color.White, fontSize = 16.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

/** A folder: 3 big icons (tap = that app) + 4 small ones; tap the small ones or the empty space = the whole folder. */
@Composable
private fun FolderTile(
    title: String, apps: List<AppEntry>, pinned: Set<String>,
    onLaunch: (AppEntry, Rect) -> Unit, onTogglePin: (AppEntry) -> Unit, onAppInfo: (AppEntry) -> Unit,
    modifier: Modifier,
) {
    var bounds by remember { mutableStateOf(Rect.Zero) }
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        BoxWithConstraints(
            Modifier
                .fillMaxWidth()
                .aspectRatio(1f)
                .onGloballyPositioned { bounds = it.boundsInRoot() }
                .glass(TILE)
                .clickable(remember { MutableInteractionSource() }, null) { Library.open(LibFolder(title, apps, bounds)) }
                .padding(12.dp),
        ) {
            val cell = (maxWidth - 10.dp) / 2
            val icon: Dp = if (cell < 56.dp) cell else 56.dp
            val big = if (apps.size <= 4) apps else apps.take(3)
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                for (r in 0..1) Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    for (c in 0..1) {
                        val i = r * 2 + c
                        Box(Modifier.size(cell), contentAlignment = Alignment.Center) {
                            when {
                                i < big.size -> AppTile(
                                    big[i], onLaunch, pinMenu(big[i], big[i].key in pinned, onTogglePin, onAppInfo),
                                    size = icon, corner = icon / 4, label = false,
                                )
                                i == 3 && apps.size > 4 -> MiniGrid(apps.drop(3).take(4), icon)
                            }
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(7.dp))
        Text(title, style = LABEL, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

/** The folder's corner of 4 small icons (not tappable one by one: they open the folder). */
@Composable
private fun MiniGrid(apps: List<AppEntry>, size: Dp) {
    val s = (size - 6.dp) / 2
    Column(Modifier.size(size), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        apps.chunked(2).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) { row.forEach { AppIcon(it, s, s * 0.28f) } }
        }
    }
}

/** Hidden: only a lock, never what's inside. */
@Composable
private fun HiddenTile(onHidden: () -> Unit, modifier: Modifier) {
    var bounds by remember { mutableStateOf(Rect.Zero) }
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            Modifier
                .fillMaxWidth()
                .aspectRatio(1f)
                .onGloballyPositioned { bounds = it.boundsInRoot() }
                .glass(TILE)
                .clickable(remember { MutableInteractionSource() }, null) { Library.hiddenFrom = bounds; onHidden() },
            contentAlignment = Alignment.Center,
        ) {
            Canvas(Modifier.size(40.dp)) {
                val u = size.width / 24f
                val st = Stroke(1.5f * u, cap = StrokeCap.Round, join = StrokeJoin.Round)
                val c = Color.White.copy(alpha = 0.85f)
                drawRoundRect(c, Offset(5f * u, 10.5f * u), Size(14f * u, 10f * u), CornerRadius(2.6f * u), style = st)
                val shackle = Path().apply {
                    moveTo(8.2f * u, 10.5f * u)
                    lineTo(8.2f * u, 7.8f * u)
                    arcTo(Rect(8.2f * u, 4f * u, 15.8f * u, 11.6f * u), 180f, 180f, false)
                    lineTo(15.8f * u, 10.5f * u)
                }
                drawPath(shackle, c, style = st)
            }
        }
        Spacer(Modifier.height(7.dp))
        Text("Hidden", style = LABEL)
    }
}

/**
 * An open folder over everything: the screen goes to blurred glass and the folder's apps grow out of its square
 * (and shrink back into it when it closes). Tap outside = close. The hidden apps: tap = open, hold = Open / Unhide.
 */
@Composable
internal fun LibraryFolderLayer(
    hiddenApps: List<AppEntry>,
    pinned: Set<String>,
    onLaunch: (AppEntry, Rect) -> Unit,
    onTogglePin: (AppEntry) -> Unit,
    onAppInfo: (AppEntry) -> Unit,
    onHiddenOpen: (AppEntry) -> Unit,
    onUnhide: (AppEntry) -> Unit,
    onHiddenClosed: () -> Unit,
) {
    val want = Library.folder
    var shown by remember { mutableStateOf<LibFolder?>(null) }
    val p = remember { Animatable(0f) }
    LaunchedEffect(want) {
        if (want != null) {
            if (shown == null) p.snapTo(0f)
            shown = want
            p.animateTo(1f, tween(500, easing = CALM_EASE))
        } else if (shown != null) {
            p.animateTo(0f, tween(380, easing = CALM_EASE))
            shown = null
        }
    }
    val f = shown ?: return
    var panel by remember { mutableStateOf(Rect.Zero) }
    val outer = LocalGlassMotion.current
    CompositionLocalProvider(LocalGlassMotion provides { outer(); p.value }) {
        Box(Modifier.fillMaxSize().graphicsLayer { alpha = p.value.coerceIn(0f, 1f) }, contentAlignment = Alignment.Center) {
            // the screen behind: blurred glass; tap it = close
            Box(
                Modifier
                    .fillMaxSize()
                    .glass(RectangleShape)
                    // with your photo the blur hides the page behind; with the phone's own wallpaper there is no blur, so it's darker
                    .background(Color.Black.copy(alpha = if (Backdrop.blurred != null) 0.25f else 0.62f))
                    .pointerInput(Unit) { detectTapGestures { if (Library.closeFolder()) onHiddenClosed() } },
            )
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    f.name, color = Color.White, fontSize = 26.sp, fontWeight = FontWeight.Medium,
                    style = TextStyle(shadow = Shadow(Color.Black.copy(alpha = 0.25f), Offset(0f, 2f), 6f)),
                )
                Spacer(Modifier.height(18.dp))
                val apps = if (f.hidden) hiddenApps else f.apps
                Box(
                    Modifier
                        .width(330.dp)
                        .heightIn(max = 520.dp)
                        .onGloballyPositioned { panel = it.boundsInRoot() }
                        .graphicsLayer {
                            val t = p.value
                            if (panel.width > 0f && f.from.width > 0f) {
                                val s = f.from.width / panel.width + (1f - f.from.width / panel.width) * t
                                scaleX = s; scaleY = s
                                translationX = (f.from.center.x - panel.center.x) * (1f - t)
                                translationY = (f.from.center.y - panel.center.y) * (1f - t)
                            }
                        }
                        .glass(RoundedCornerShape(36.dp))
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 12.dp, vertical = 26.dp),
                ) {
                    if (apps.isEmpty()) {
                        Text(
                            "Nothing hidden yet", color = Color.White.copy(alpha = 0.8f), fontSize = 15.sp,
                            textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth(),
                        )
                    } else Column(verticalArrangement = Arrangement.spacedBy(24.dp)) {
                        apps.chunked(3).forEach { row ->
                            Row(Modifier.fillMaxWidth()) {
                                row.forEach { a ->
                                    if (f.hidden) AppTile(
                                        a, { app, _ -> onHiddenOpen(app) },
                                        listOf("Open" to { onHiddenOpen(a) }, "Unhide" to { onUnhide(a) }),
                                        Modifier.weight(1f), size = 60.dp, corner = 15.dp,
                                    ) else AppTile(
                                        a, onLaunch, pinMenu(a, a.key in pinned, onTogglePin, onAppInfo),
                                        Modifier.weight(1f), size = 60.dp, corner = 15.dp,
                                    )
                                }
                                repeat(3 - row.size) { Spacer(Modifier.weight(1f)) }
                            }
                        }
                    }
                }
                if (f.hidden && hiddenApps.isNotEmpty()) Text(
                    "Hold one to unhide it. Locks again when you close it",
                    color = Color.White.copy(alpha = 0.75f), fontSize = 13.sp, modifier = Modifier.padding(top = 16.dp),
                )
            }
        }
    }
}
