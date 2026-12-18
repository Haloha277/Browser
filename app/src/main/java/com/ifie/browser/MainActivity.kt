package com.ifie.browser

import android.app.DownloadManager
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Environment
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.DownloadListener
import android.webkit.URLUtil
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebStorage
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.ArrowForward
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Tab
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsControllerCompat
import org.json.JSONArray
import org.json.JSONObject

private val Ink = Color(0xFFF4F6FC)
private val Muted = Color(0xFF929CB1)
private val Accent = Color(0xFF7893FF)
private val Bg = Color(0xFF090D17)
private val Panel = Color(0xFF151F32)
private val Panel2 = Color(0xFF1C2940)
private const val HOME = "ifie://home"
private const val HOME_HTML = """<!doctype html><html><head><meta name="viewport" content="width=device-width,initial-scale=1"><meta charset="utf-8"><style>
*{box-sizing:border-box}body{margin:0;background:#090d17;color:#f4f6fc;font:15px system-ui,sans-serif}main{max-width:680px;margin:auto;padding:15vh 24px 50px}.brand{display:flex;justify-content:center;align-items:center;gap:12px;margin-bottom:34px}.mark{width:48px;height:48px;border-radius:17px;background:linear-gradient(135deg,#829aff,#5269dc);display:grid;place-items:center;font-size:27px;font-weight:800}.name{font-size:36px;font-weight:800;letter-spacing:-2px}form{display:flex;gap:12px;align-items:center;background:#151e30;border:1px solid #28344c;border-radius:20px;padding:9px 10px 9px 18px}input{min-width:0;flex:1;border:0;outline:0;background:transparent;color:#f4f6fc;font:inherit;padding:12px 0}button{width:44px;height:44px;border:0;border-radius:14px;background:#7893ff;color:white;font-size:21px}h2{font-size:11px;letter-spacing:1.5px;color:#8793ab;text-transform:uppercase;margin:40px 0 16px}.sites{display:grid;grid-template-columns:repeat(4,1fr);gap:10px}a{color:inherit;text-decoration:none}.site{display:flex;align-items:center;flex-direction:column;gap:10px;padding:14px 2px}.tile{width:52px;height:52px;border-radius:18px;background:#1b2942;display:grid;place-items:center;color:#a9baff;font-size:21px;font-weight:750}.label{font-size:12px;color:#b0bad0}.hint{text-align:center;color:#69758c;font-size:12px;margin-top:48px}</style></head><body><main><div class="brand"><div class="mark">i</div><div class="name">IFIE</div></div><form action="https://www.google.com/search" method="get"><input name="q" type="search" placeholder="Search the web or enter an address"><button>⌕</button></form><h2>Speed dial</h2><div class="sites"><a class="site" href="https://google.com"><span class="tile">G</span><span class="label">Google</span></a><a class="site" href="https://youtube.com"><span class="tile">▶</span><span class="label">YouTube</span></a><a class="site" href="https://wikipedia.org"><span class="tile">W</span><span class="label">Wikipedia</span></a><a class="site" href="https://github.com"><span class="tile">⌘</span><span class="label">GitHub</span></a></div><p class="hint">A calmer way to explore the web.</p></main></body></html>"""

private data class Entry(val title: String, val url: String)
private data class TabState(val view: WebView, val title: String, val url: String)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        window.statusBarColor = android.graphics.Color.TRANSPARENT
        window.navigationBarColor = android.graphics.Color.TRANSPARENT
        if (Build.VERSION.SDK_INT >= 29) {
            window.isNavigationBarContrastEnforced = false
            window.isStatusBarContrastEnforced = false
        }
        WindowInsetsControllerCompat(window, window.decorView).apply {
            isAppearanceLightStatusBars = false
            isAppearanceLightNavigationBars = false
        }
        setContent { IfieApp() }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun IfieApp() {
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences("ifie_browser", Context.MODE_PRIVATE) }
    val tabs = remember { mutableStateListOf<TabState>() }
    val bookmarks = remember { mutableStateListOf<Entry>().apply { addAll(readEntries(prefs, "bookmarks")) } }
    val history = remember { mutableStateListOf<Entry>().apply { addAll(readEntries(prefs, "history")) } }
    var active by remember { mutableIntStateOf(0) }
    var address by remember { mutableStateOf("") }
    var addressFocused by remember { mutableStateOf(false) }
    var libraryQuery by remember { mutableStateOf("") }
    var title by remember { mutableStateOf("New tab") }
    var progress by remember { mutableIntStateOf(0) }
    var menu by remember { mutableStateOf(false) }
    var dialog by remember { mutableStateOf("") }
    var desktop by remember { mutableStateOf(false) }
    var javascriptPreference by remember { mutableStateOf(prefs.getBoolean("javascript_enabled", true)) }
    var safeBrowsingPreference by remember { mutableStateOf(prefs.getBoolean("safe_browsing", true)) }
    var thirdPartyCookiesEnabled by remember { mutableStateOf(prefs.getBoolean("third_party_cookies", false)) }
    var lift by remember { mutableFloatStateOf(prefs.getFloat("bottom_lift", 18f).coerceIn(6f, 88f)) }
    val current = tabs.getOrNull(active)
    val animatedProgress by animateFloatAsState(progress / 100f, label = "progress")

    fun createTab() {
        lateinit var web: WebView
        web = WebView(context).apply {
            setBackgroundColor(android.graphics.Color.rgb(9, 13, 23))
            settings.apply {
                javaScriptEnabled = javascriptPreference
                domStorageEnabled = true
                loadsImagesAutomatically = true
                cacheMode = WebSettings.LOAD_DEFAULT
                builtInZoomControls = false
                displayZoomControls = false
                mediaPlaybackRequiresUserGesture = true
                javaScriptCanOpenWindowsAutomatically = false
                setSupportMultipleWindows(false)
                allowFileAccess = false
                allowContentAccess = false
                mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
                if (Build.VERSION.SDK_INT >= 26) safeBrowsingEnabled = safeBrowsingPreference
            }
            webViewClient = object : WebViewClient() {
                override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean {
                    val uri = request.url
                    if (uri.scheme == "http" || uri.scheme == "https" || uri.scheme == "about" || uri.scheme == "data" || uri.scheme == "blob") return false
                    return try { context.startActivity(Intent(Intent.ACTION_VIEW, uri)); true } catch (_: Exception) { true }
                }
                override fun onPageFinished(view: WebView, url: String?) {
                    val actual = url ?: ""
                    val safeUrl = if (actual.startsWith("https://ifie.local")) HOME else actual
                    val pageTitle = if (safeUrl == HOME) "New tab" else view.title?.takeIf { it.isNotBlank() } ?: safeUrl
                    val index = tabs.indexOfFirst { it.view === view }
                    if (index >= 0) tabs[index] = tabs[index].copy(title = pageTitle, url = safeUrl)
                    if (index == active) {
                        title = pageTitle
                        address = safeUrl.takeUnless { it == HOME }.orEmpty()
                    }
                    if (safeUrl.startsWith("http")) {
                        history.removeAll { it.url == safeUrl }
                        history.add(0, Entry(pageTitle, safeUrl))
                        while (history.size > 250) history.removeAt(history.lastIndex)
                        saveEntries(prefs, "history", history)
                    }
                }
            }
            webChromeClient = object : WebChromeClient() {
                override fun onProgressChanged(view: WebView, value: Int) { if (tabs.getOrNull(active)?.view === view) progress = value }
            }
            setDownloadListener(DownloadListener { url, agent, disposition, mime, _ ->
                try {
                    val request = DownloadManager.Request(Uri.parse(url)).apply {
                        setMimeType(mime)
                        if (agent.isNotBlank()) addRequestHeader("User-Agent", agent)
                        setTitle(URLUtil.guessFileName(url, disposition, mime))
                        setDescription("Downloading with IFIE")
                        setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
                        setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS, URLUtil.guessFileName(url, disposition, mime))
                    }
                    (context.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager).enqueue(request)
                    Toast.makeText(context, "Download started", Toast.LENGTH_SHORT).show()
                } catch (error: Exception) { Toast.makeText(context, "Download failed: ${error.localizedMessage}", Toast.LENGTH_LONG).show() }
            })
        }
        CookieManager.getInstance().setAcceptThirdPartyCookies(web, thirdPartyCookiesEnabled)
        tabs.add(TabState(web, "New tab", HOME))
        active = tabs.lastIndex
        title = "New tab"
        address = ""
        web.loadDataWithBaseURL("https://ifie.local/", HOME_HTML, "text/html", "UTF-8", null)
    }

    fun navigate(raw: String) {
        val value = raw.trim()
        if (value.isEmpty()) return
        val target = when {
            value.startsWith("https://", true) || value.startsWith("http://", true) -> value
            value.contains("://") -> value
            !value.contains(" ") && android.util.Patterns.WEB_URL.matcher(value).matches() -> "https://$value"
            else -> "https://www.google.com/search?q=" + Uri.encode(value)
        }
        current?.view?.loadUrl(target)
        address = target
    }
    fun home() {
        current?.view?.loadDataWithBaseURL("https://ifie.local/", HOME_HTML, "text/html", "UTF-8", null)
        if (current != null) tabs[active] = current.copy(title = "New tab", url = HOME)
        title = "New tab"
        address = ""
    }
    fun closeTab(index: Int) {
        if (index !in tabs.indices) return
        if (tabs.size == 1) { home(); return }
        tabs[index].view.stopLoading()
        tabs[index].view.destroy()
        tabs.removeAt(index)
        active = (if (index <= active) active - 1 else active).coerceIn(0, tabs.lastIndex)
        title = tabs[active].title
        address = tabs[active].url.takeUnless { it == HOME }.orEmpty()
    }
    fun bookmark() {
        val tab = current ?: return
        if (!tab.url.startsWith("http")) return
        if (bookmarks.none { it.url == tab.url }) {
            bookmarks.add(0, Entry(tab.title, tab.url))
            saveEntries(prefs, "bookmarks", bookmarks)
        }
        Toast.makeText(context, "Bookmark saved", Toast.LENGTH_SHORT).show()
    }

    LaunchedEffect(Unit) { if (tabs.isEmpty()) createTab() }
    DisposableEffect(Unit) { onDispose { tabs.forEach { it.view.stopLoading(); it.view.destroy() } } }
    BackHandler(enabled = current != null) {
        if (current?.view?.canGoBack() == true) current.view.goBack() else if (tabs.size > 1) closeTab(active) else home()
    }

    MaterialTheme(colorScheme = darkColorScheme(primary = Accent, background = Bg, surface = Panel, onSurface = Ink, onBackground = Ink, secondary = Muted)) {
        Box(Modifier.fillMaxSize().background(Bg)) {
            Column(Modifier.fillMaxSize().statusBarsPadding()) {
                Row(Modifier.fillMaxWidth().height(54.dp).padding(horizontal = 20.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(32.dp).clip(RoundedCornerShape(11.dp)).background(Accent), contentAlignment = Alignment.Center) { Text("i", color = Color.White, fontSize = 21.sp, fontWeight = FontWeight.ExtraBold) }
                    Spacer(Modifier.width(10.dp))
                    Text("IFIE", color = Ink, fontSize = 21.sp, fontWeight = FontWeight.Bold, letterSpacing = (-0.8).sp)
                    Spacer(Modifier.weight(1f))
                    Text(title, color = Muted, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                Row(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 5.dp).height(52.dp).clip(RoundedCornerShape(18.dp)).background(Panel).padding(horizontal = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(if (current?.url?.startsWith("https://") == true) "●" else "⌕", color = if (current?.url?.startsWith("https://") == true) Color(0xFF55D6A1) else Muted)
                    Spacer(Modifier.width(10.dp))
                    BasicTextField(value = address, onValueChange = { address = it }, modifier = Modifier.weight(1f).onFocusChanged { addressFocused = it.isFocused }, singleLine = true, textStyle = TextStyle(color = Ink, fontSize = 14.sp), keyboardOptions = KeyboardOptions(imeAction = ImeAction.Go), keyboardActions = KeyboardActions(onGo = { navigate(address) }), decorationBox = { inner -> Box { if (address.isEmpty()) Text("Search or enter address", color = Muted, fontSize = 14.sp); inner() } })
                    Spacer(Modifier.width(8.dp))
                    if (address.isNotEmpty()) Text("×", color = Muted, fontSize = 19.sp, modifier = Modifier.clickable { address = "" }.padding(horizontal = 3.dp))
                    Text("→", color = Accent, fontSize = 22.sp, modifier = Modifier.clickable { navigate(address); addressFocused = false })
                }
                val suggestions = if (address.isBlank()) emptyList() else (bookmarks.toList() + history.toList()).distinctBy { it.url }.filter { it.title.contains(address, true) || it.url.contains(address, true) }.take(5)
                AnimatedVisibility(addressFocused && suggestions.isNotEmpty()) {
                    Column(Modifier.fillMaxWidth().padding(horizontal = 14.dp).clip(RoundedCornerShape(16.dp)).background(Panel2).padding(8.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        suggestions.forEach { entry ->
                            Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(11.dp)).clickable { navigate(entry.url); addressFocused = false }.padding(horizontal = 10.dp, vertical = 9.dp), verticalAlignment = Alignment.CenterVertically) {
                                Text("↗", color = Accent, fontSize = 17.sp)
                                Spacer(Modifier.width(10.dp))
                                Column(Modifier.weight(1f)) {
                                    Text(entry.title, color = Ink, fontSize = 12.sp, maxLines = 1)
                                    Text(entry.url, color = Muted, fontSize = 10.sp, maxLines = 1)
                                }
                            }
                        }
                    }
                }
                AnimatedVisibility(progress in 1..99) {
                    Box(Modifier.fillMaxWidth().height(2.dp).background(Panel2)) { Box(Modifier.fillMaxWidth(animatedProgress).height(2.dp).background(Accent)) }
                }
                Box(Modifier.fillMaxSize()) {
                    if (current != null && current.url != HOME) {
                        AndroidView(factory = { (current.view.parent as? ViewGroup)?.removeView(current.view); current.view }, modifier = Modifier.fillMaxSize())
                    } else {
                        HomeDashboard(
                            bookmarks = bookmarks.toList(),
                            history = history.take(5),
                            onOpen = { navigate(it) },
                            onAddBookmark = { bookmark() },
                            onShowBookmarks = { dialog = "bookmarks" },
                            onShowHistory = { dialog = "history" },
                            onNewTab = { createTab() }
                        )
                    }
                }
            }
            Row(Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(start = 22.dp, end = 22.dp, bottom = lift.dp).fillMaxWidth().height(62.dp).clip(RoundedCornerShape(23.dp)).background(Color(0xF21A2438)).pointerInput(Unit) { detectDragGestures { change, drag -> change.consume(); lift = (lift - drag.y).coerceIn(6f, 88f); prefs.edit().putFloat("bottom_lift", lift).apply() } }.padding(horizontal = 7.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceEvenly) {
                NavItem(Icons.Filled.ArrowBack, "Back", current?.view?.canGoBack() == true) { current?.view?.goBack() }
                NavItem(Icons.Filled.ArrowForward, "Forward", current?.view?.canGoForward() == true) { current?.view?.goForward() }
                NavItem(Icons.Filled.Home, "Home") { home() }
                NavItem(Icons.Filled.Tab, "Tabs ${tabs.size}") { dialog = "tabs" }
                NavItem(Icons.Filled.MoreVert, "Menu") { menu = true }
            }
            if (menu) {
                ModalBottomSheet(onDismissRequest = { menu = false }, containerColor = Panel) {
                    Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp).padding(bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(17.dp)) {
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text("Quick tools", color = Ink, fontSize = 22.sp, fontWeight = FontWeight.Bold)
                            Text("Everything you need, one tap away.", color = Muted, fontSize = 12.sp)
                        }
                        val actions = listOf(
                            Triple("＋", "New tab", "New tab"), Triple("↻", "Reload", "Reload"), Triple("☆", "Bookmark", "Add bookmark"),
                            Triple("▣", "Bookmarks", "Bookmarks"), Triple("◷", "History", "History"), Triple("▤", "Desktop", "Desktop site"),
                            Triple("⚙", "Settings", "Settings"), Triple("↗", "Share", "Share page"), Triple("⧉", "Copy link", "Copy link")
                        )
                        actions.chunked(3).forEach { group ->
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                group.forEach { item ->
                                    MenuTile(item.first, item.second, Modifier.weight(1f)) {
                                        menu = false
                                        when (item.third) {
                                            "New tab" -> createTab()
                                            "Reload" -> current?.view?.reload()
                                            "Add bookmark" -> bookmark()
                                            "Bookmarks" -> dialog = "bookmarks"
                                            "History" -> dialog = "history"
                                            "Desktop site" -> {
                                                desktop = !desktop
                                                current?.view?.settings?.apply {
                                                    userAgentString = if (desktop) "Mozilla/5.0 (X11; Linux x86_64) AppleWebKit/537.36 Chrome/131.0.0.0 Safari/537.36" else WebSettings.getDefaultUserAgent(context)
                                                    useWideViewPort = desktop
                                                    loadWithOverviewMode = desktop
                                                }
                                                current?.view?.reload()
                                            }
                                            "Settings" -> dialog = "settings"
                                            "Share page" -> if (current?.url?.startsWith("http") == true) context.startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).apply { type = "text/plain"; putExtra(Intent.EXTRA_TEXT, current.url) }, "Share page"))
                                            "Copy link" -> if (current?.url?.startsWith("http") == true) {
                                                (context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager).setPrimaryClip(ClipData.newPlainText("IFIE URL", current.url))
                                                Toast.makeText(context, "Link copied", Toast.LENGTH_SHORT).show()
                                            }
                                        }
                                    }
                                }
                                repeat(3 - group.size) { Spacer(Modifier.weight(1f)) }
                            }
                        }
                    }
                }
            }
        }
        when (dialog) {
            "tabs" -> Dialog(onDismissRequest = { dialog = "" }, properties = DialogProperties(usePlatformDefaultWidth = false)) {
                Surface(Modifier.fillMaxWidth().fillMaxHeight(.88f).padding(horizontal = 12.dp, vertical = 20.dp), shape = RoundedCornerShape(28.dp), color = Panel) {
                    Column(Modifier.fillMaxSize().padding(18.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text("Tabs", color = Ink, fontSize = 25.sp, fontWeight = FontWeight.Bold)
                                Text("${tabs.size} open · Switch between pages", color = Muted, fontSize = 11.sp)
                            }
                            Box(Modifier.size(40.dp).clip(RoundedCornerShape(14.dp)).background(Panel2).clickable { dialog = "" }, contentAlignment = Alignment.Center) { Text("×", color = Ink, fontSize = 23.sp) }
                        }
                        Spacer(Modifier.height(18.dp))
                        LazyVerticalGrid(columns = GridCells.Fixed(2), modifier = Modifier.weight(1f), contentPadding = PaddingValues(bottom = 12.dp), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            itemsIndexed(tabs) { index, tab ->
                                Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(19.dp)).background(if (index == active) Color(0xFF26395B) else Panel2).clickable { active = index; title = tab.title; address = tab.url.takeUnless { it == HOME }.orEmpty(); dialog = "" }.padding(10.dp)) {
                                    Box(Modifier.fillMaxWidth().height(112.dp).clip(RoundedCornerShape(12.dp)).background(Color(0xFF0E1728))) {
                                        Column(Modifier.fillMaxSize().padding(11.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                            Row(verticalAlignment = Alignment.CenterVertically) {
                                                Box(Modifier.size(7.dp).clip(RoundedCornerShape(50)).background(Accent))
                                                Spacer(Modifier.width(5.dp))
                                                Box(Modifier.weight(1f).height(5.dp).clip(RoundedCornerShape(8.dp)).background(Color(0xFF34435E)))
                                                Box(Modifier.size(15.dp).clip(RoundedCornerShape(5.dp)).background(Color(0xFF25344E)))
                                            }
                                            Box(Modifier.fillMaxWidth(.72f).height(7.dp).clip(RoundedCornerShape(8.dp)).background(Color(0xFF34435E)))
                                            Box(Modifier.fillMaxWidth(.48f).height(5.dp).clip(RoundedCornerShape(8.dp)).background(Color(0xFF263750)))
                                            Spacer(Modifier.height(2.dp))
                                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                                repeat(3) { Box(Modifier.weight(1f).height(27.dp).clip(RoundedCornerShape(7.dp)).background(Color(0xFF1D2D48))) }
                                            }
                                        }
                                        Box(Modifier.align(Alignment.TopEnd).padding(6.dp).size(25.dp).clip(RoundedCornerShape(50)).background(Color(0xCC090D17)).clickable { closeTab(index) }, contentAlignment = Alignment.Center) { Text("×", color = Color.White, fontSize = 16.sp) }
                                        if (index == active) Box(Modifier.align(Alignment.BottomStart).padding(7.dp).clip(RoundedCornerShape(50)).background(Accent).padding(horizontal = 7.dp, vertical = 3.dp)) { Text("ACTIVE", color = Color.White, fontSize = 8.sp, fontWeight = FontWeight.Bold) }
                                    }
                                    Spacer(Modifier.height(10.dp))
                                    Text(tab.title, color = Ink, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text(if (tab.url == HOME) "Start page" else tab.url, color = Muted, fontSize = 9.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                            }
                        }
                        Spacer(Modifier.height(12.dp))
                        Button(onClick = { createTab(); dialog = "" }, modifier = Modifier.fillMaxWidth().height(52.dp), shape = RoundedCornerShape(16.dp)) {
                            Text("+   New tab", fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }
            "bookmarks", "history" -> {
                val isBookmarks = dialog == "bookmarks"
                val entries = if (isBookmarks) bookmarks.toList() else history.toList()
                val filtered = entries.filter { it.title.contains(libraryQuery, true) || it.url.contains(libraryQuery, true) }
                Dialog(onDismissRequest = { dialog = "" }, properties = DialogProperties(usePlatformDefaultWidth = false)) {
                    Surface(Modifier.fillMaxWidth().fillMaxHeight(.9f).padding(horizontal = 12.dp, vertical = 18.dp), shape = RoundedCornerShape(28.dp), color = Panel) {
                        Column(Modifier.fillMaxSize().padding(20.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) {
                                    Text(if (isBookmarks) "Bookmarks" else "History", color = Ink, fontSize = 25.sp, fontWeight = FontWeight.Bold)
                                    Text(entries.size.toString() + if (isBookmarks) " saved pages" else " recent pages", color = Muted, fontSize = 11.sp)
                                }
                                if (!isBookmarks && history.isNotEmpty()) Text("CLEAR", color = Accent, fontSize = 10.sp, fontWeight = FontWeight.Bold, modifier = Modifier.clickable { history.clear(); saveEntries(prefs, "history", history) }.padding(10.dp))
                                Box(Modifier.size(40.dp).clip(RoundedCornerShape(14.dp)).background(Panel2).clickable { dialog = "" }, contentAlignment = Alignment.Center) { Text("×", color = Ink, fontSize = 23.sp) }
                            }
                            Spacer(Modifier.height(18.dp))
                            Row(Modifier.fillMaxWidth().height(46.dp).clip(RoundedCornerShape(14.dp)).background(Panel2).padding(horizontal = 13.dp), verticalAlignment = Alignment.CenterVertically) {
                                Text("⌕", color = Muted, fontSize = 20.sp)
                                Spacer(Modifier.width(9.dp))
                                BasicTextField(value = libraryQuery, onValueChange = { libraryQuery = it }, modifier = Modifier.weight(1f), singleLine = true, textStyle = TextStyle(color = Ink, fontSize = 13.sp), decorationBox = { inner -> Box { if (libraryQuery.isEmpty()) Text("Search " + if (isBookmarks) "bookmarks" else "history", color = Muted, fontSize = 13.sp); inner() } })
                                if (libraryQuery.isNotEmpty()) Text("×", color = Muted, modifier = Modifier.clickable { libraryQuery = "" })
                            }
                            Spacer(Modifier.height(12.dp))
                            if (filtered.isEmpty()) {
                                Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(7.dp)) {
                                        Text(if (isBookmarks) "☆" else "◷", color = Muted, fontSize = 34.sp)
                                        Text(if (entries.isEmpty()) "Nothing saved yet" else "No matching pages", color = Ink, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                                        Text(if (isBookmarks) "Save a page to find it here later." else "Pages you visit will appear here.", color = Muted, fontSize = 11.sp)
                                    }
                                }
                            } else {
                                Column(Modifier.weight(1f).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    filtered.forEach { entry ->
                                        Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(15.dp)).background(Panel2).clickable { navigate(entry.url); dialog = "" }.padding(horizontal = 12.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                                            Box(Modifier.size(38.dp).clip(RoundedCornerShape(12.dp)).background(Color(0xFF26395B)), contentAlignment = Alignment.Center) { Text(entry.title.take(1).uppercase(), color = Accent, fontWeight = FontWeight.Bold) }
                                            Spacer(Modifier.width(11.dp))
                                            Column(Modifier.weight(1f)) {
                                                Text(entry.title, color = Ink, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                                Text(entry.url, color = Muted, fontSize = 10.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                            }
                                            Text("×", color = Muted, fontSize = 20.sp, modifier = Modifier.clickable {
                                                if (isBookmarks) { bookmarks.removeAll { it.url == entry.url }; saveEntries(prefs, "bookmarks", bookmarks) }
                                                else { history.removeAll { it.url == entry.url }; saveEntries(prefs, "history", history) }
                                            }.padding(start = 12.dp, end = 3.dp))
                                        }
                                    }
                                }
                            }
                            Spacer(Modifier.height(12.dp))
                            OutlinedButton(onClick = { dialog = "" }, modifier = Modifier.fillMaxWidth().height(48.dp), shape = RoundedCornerShape(15.dp)) { Text("Done") }
                        }
                    }
                }
            }
            "settings" -> Dialog(onDismissRequest = { dialog = "" }, properties = DialogProperties(usePlatformDefaultWidth = false)) {
                Surface(Modifier.fillMaxWidth().fillMaxHeight(.9f).padding(horizontal = 12.dp, vertical = 18.dp), shape = RoundedCornerShape(28.dp), color = Panel) {
                    Column(Modifier.fillMaxSize().padding(20.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text("Settings", color = Ink, fontSize = 25.sp, fontWeight = FontWeight.Bold)
                                Text("Make IFIE work the way you do.", color = Muted, fontSize = 11.sp)
                            }
                            Box(Modifier.size(40.dp).clip(RoundedCornerShape(14.dp)).background(Panel2).clickable { dialog = "" }, contentAlignment = Alignment.Center) { Text("×", color = Ink, fontSize = 23.sp) }
                        }
                        Spacer(Modifier.height(18.dp))
                        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(20.dp)) {
                            Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
                                Text("APPEARANCE", color = Accent, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.2.sp)
                                Text("Bottom bar position", color = Ink, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                                Text("Drag the floating bar anywhere to reposition it, or fine-tune it here.", color = Muted, fontSize = 11.sp)
                                Text(lift.toInt().toString() + " dp from navigation area", color = Muted, fontSize = 11.sp)
                                Slider(value = lift, onValueChange = { lift = it }, valueRange = 6f..88f)
                            }
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text("PRIVACY & SECURITY", color = Accent, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.2.sp)
                                SettingsToggle("Safe Browsing", "Use Android WebView unsafe-site protection.", safeBrowsingPreference) { checked ->
                                    safeBrowsingPreference = checked
                                    prefs.edit().putBoolean("safe_browsing", checked).apply()
                                    if (Build.VERSION.SDK_INT >= 26) tabs.forEach { it.view.settings.safeBrowsingEnabled = checked }
                                }
                                SettingsToggle("Third-party cookies", "Allow cookies from other websites.", thirdPartyCookiesEnabled) { checked ->
                                    thirdPartyCookiesEnabled = checked
                                    prefs.edit().putBoolean("third_party_cookies", checked).apply()
                                    tabs.forEach { CookieManager.getInstance().setAcceptThirdPartyCookies(it.view, checked) }
                                }
                            }
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text("WEB CONTENT", color = Accent, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.2.sp)
                                SettingsToggle("JavaScript", "Required by many modern websites.", javascriptPreference) { checked ->
                                    javascriptPreference = checked
                                    prefs.edit().putBoolean("javascript_enabled", checked).apply()
                                    tabs.forEach { it.view.settings.javaScriptEnabled = checked }
                                }
                            }
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text("BROWSING DATA", color = Accent, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.2.sp)
                                Text("Clear cached pages, cookies, and local browsing history. Bookmarks stay saved.", color = Muted, fontSize = 11.sp)
                                OutlinedButton(onClick = {
                                    tabs.forEach { it.view.apply { clearCache(true); clearHistory(); clearFormData(); clearSslPreferences() } }
                                    history.clear()
                                    saveEntries(prefs, "history", history)
                                    CookieManager.getInstance().removeAllCookies(null)
                                    CookieManager.getInstance().flush()
                                    WebStorage.getInstance().deleteAllData()
                                    Toast.makeText(context, "Browsing data cleared", Toast.LENGTH_SHORT).show()
                                }, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(14.dp)) { Text("Clear browsing data") }
                            }
                        }
                        Spacer(Modifier.height(12.dp))
                        Button(onClick = { prefs.edit().putFloat("bottom_lift", lift).apply(); dialog = "" }, modifier = Modifier.fillMaxWidth().height(50.dp), shape = RoundedCornerShape(15.dp)) { Text("Done") }
                    }
                }
            }
        }
    }
}

@Composable
private fun NavItem(icon: ImageVector, label: String, enabled: Boolean = true, onClick: () -> Unit) {
    Column(Modifier.width(55.dp).height(54.dp).clip(RoundedCornerShape(15.dp)).clickable(enabled = enabled, onClick = onClick), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        Icon(icon, contentDescription = label, tint = if (enabled) Ink else Muted.copy(alpha = .35f), modifier = Modifier.size(21.dp))
        Spacer(Modifier.height(3.dp))
        Text(label, color = if (enabled) Muted else Muted.copy(alpha = .35f), fontSize = 8.sp, maxLines = 1)
    }
}

private fun readEntries(prefs: android.content.SharedPreferences, key: String): List<Entry> {
    val entries = mutableListOf<Entry>()
    return try {
        val array = JSONArray(prefs.getString(key, "[]") ?: "[]")
        for (i in 0 until array.length()) {
            val item = array.optJSONObject(i) ?: continue
            val url = item.optString("url")
            if (url.startsWith("http://") || url.startsWith("https://")) entries.add(Entry(item.optString("title", url), url))
        }
        entries
    } catch (_: Exception) { entries }
}

private fun saveEntries(prefs: android.content.SharedPreferences, key: String, entries: List<Entry>) {
    val array = JSONArray()
    entries.forEach { array.put(JSONObject().put("title", it.title).put("url", it.url)) }
    prefs.edit().putString(key, array.toString()).apply()
}


@Composable
private fun HomeDashboard(
    bookmarks: List<Entry>,
    history: List<Entry>,
    onOpen: (String) -> Unit,
    onAddBookmark: () -> Unit,
    onShowBookmarks: () -> Unit,
    onShowHistory: () -> Unit,
    onNewTab: () -> Unit
) {
    val scroll = rememberScrollState()
    val hour = java.util.Calendar.getInstance().get(java.util.Calendar.HOUR_OF_DAY)
    val greeting = when (hour) { in 5..11 -> "Good morning"; in 12..16 -> "Good afternoon"; in 17..21 -> "Good evening"; else -> "Good night" }
    Column(
        Modifier.fillMaxSize().verticalScroll(scroll).padding(horizontal = 20.dp).padding(top = 16.dp, bottom = 112.dp),
        verticalArrangement = Arrangement.spacedBy(24.dp)
    ) {
        Box(
            Modifier.fillMaxWidth().height(190.dp).clip(RoundedCornerShape(28.dp))
                .background(androidx.compose.ui.graphics.Brush.linearGradient(listOf(Color(0xFF283F70), Color(0xFF172B50), Color(0xFF101A31))))
        ) {
            androidx.compose.foundation.Canvas(Modifier.fillMaxSize()) {
                drawCircle(androidx.compose.ui.graphics.Brush.radialGradient(listOf(Color(0x667B9CFF), Color.Transparent), center = androidx.compose.ui.geometry.Offset(size.width * .82f, size.height * .18f), radius = size.width * .6f), radius = size.width * .6f, center = androidx.compose.ui.geometry.Offset(size.width * .82f, size.height * .18f))
                drawCircle(Color(0x227D9AFF), radius = size.width * .24f, center = androidx.compose.ui.geometry.Offset(size.width * .92f, size.height * .9f))
                drawCircle(Color(0x187D9AFF), radius = size.width * .38f, center = androidx.compose.ui.geometry.Offset(size.width * .72f, size.height * 1.1f))
            }
            Column(Modifier.align(Alignment.CenterStart).padding(horizontal = 23.dp)) {
                Text(greeting, color = Color(0xFFB9C9EF), fontSize = 13.sp, fontWeight = FontWeight.Medium)
                Spacer(Modifier.height(8.dp))
                Text("Explore without limits.", color = Color.White, fontSize = 25.sp, fontWeight = FontWeight.Bold, letterSpacing = (-.7).sp)
                Spacer(Modifier.height(7.dp))
                Text("Your space on the internet.", color = Color(0xFFB5C2DD), fontSize = 12.sp)
                Spacer(Modifier.height(16.dp))
                Row(
                    Modifier.clip(RoundedCornerShape(50)).background(Color(0x337F9FFF)).clickable { onNewTab() }.padding(horizontal = 13.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("+  New tab", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                }
            }
            Box(Modifier.align(Alignment.TopEnd).padding(20.dp).size(42.dp).clip(RoundedCornerShape(15.dp)).background(Color(0x227F9FFF)), contentAlignment = Alignment.Center) {
                Text("✦", color = Color(0xFFD5E0FF), fontSize = 22.sp)
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text("Speed dial", color = Ink, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.weight(1f))
                Text("EDIT", color = Accent, fontSize = 10.sp, fontWeight = FontWeight.Bold, modifier = Modifier.clickable { onShowBookmarks() })
            }
            val shortcuts = listOf(
                Triple("G", "Google", "https://google.com"),
                Triple("▶", "YouTube", "https://youtube.com"),
                Triple("W", "Wikipedia", "https://wikipedia.org"),
                Triple("⌘", "GitHub", "https://github.com"),
                Triple("R", "Reddit", "https://reddit.com"),
                Triple("N", "Netflix", "https://netflix.com"),
                Triple("S", "Spotify", "https://spotify.com"),
                Triple("+", "Add site", "")
            )
            shortcuts.chunked(4).forEach { rowItems ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    rowItems.forEach { item ->
                        Column(
                            Modifier.weight(1f).clip(RoundedCornerShape(18.dp)).clickable { if (item.third.isNotEmpty()) onOpen(item.third) else onShowBookmarks() }.padding(vertical = 7.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Box(Modifier.size(54.dp).clip(RoundedCornerShape(19.dp)).background(Panel2), contentAlignment = Alignment.Center) {
                                Text(item.first, color = if (item.first == "+") Muted else Accent, fontSize = 21.sp, fontWeight = FontWeight.Bold)
                            }
                            Spacer(Modifier.height(8.dp))
                            Text(item.second, color = Muted, fontSize = 10.sp, maxLines = 1)
                        }
                    }
                }
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(13.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text("Your bookmarks", color = Ink, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.weight(1f))
                Text("SEE ALL", color = Accent, fontSize = 10.sp, fontWeight = FontWeight.Bold, modifier = Modifier.clickable { onShowBookmarks() })
            }
            if (bookmarks.isEmpty()) {
                Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(Panel).clickable { onAddBookmark() }.padding(17.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(40.dp).clip(RoundedCornerShape(13.dp)).background(Panel2), contentAlignment = Alignment.Center) { Text("☆", color = Accent, fontSize = 22.sp) }
                    Spacer(Modifier.width(13.dp))
                    Column(Modifier.weight(1f)) {
                        Text("Save pages for later", color = Ink, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                        Text("Your saved websites will appear here.", color = Muted, fontSize = 11.sp)
                    }
                    Text("›", color = Muted, fontSize = 23.sp)
                }
            } else {
                bookmarks.take(3).forEach { entry ->
                    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(Panel).clickable { onOpen(entry.url) }.padding(13.dp), verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(38.dp).clip(RoundedCornerShape(12.dp)).background(Panel2), contentAlignment = Alignment.Center) { Text(entry.title.take(1).uppercase(), color = Accent, fontWeight = FontWeight.Bold) }
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(entry.title, color = Ink, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
                            Text(entry.url, color = Muted, fontSize = 10.sp, maxLines = 1)
                        }
                        Text("›", color = Muted, fontSize = 22.sp)
                    }
                }
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(13.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text("Recently visited", color = Ink, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.weight(1f))
                Text("HISTORY", color = Accent, fontSize = 10.sp, fontWeight = FontWeight.Bold, modifier = Modifier.clickable { onShowHistory() })
            }
            if (history.isEmpty()) {
                Text("The pages you visit will show up here.", color = Muted, fontSize = 12.sp)
            } else {
                history.take(4).forEach { entry ->
                    Row(Modifier.fillMaxWidth().clickable { onOpen(entry.url) }.padding(vertical = 5.dp), verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(34.dp).clip(RoundedCornerShape(11.dp)).background(Panel2), contentAlignment = Alignment.Center) { Text("↗", color = Accent, fontSize = 17.sp) }
                        Spacer(Modifier.width(11.dp))
                        Column(Modifier.weight(1f)) {
                            Text(entry.title, color = Ink, fontSize = 12.sp, maxLines = 1)
                            Text(entry.url, color = Muted, fontSize = 10.sp, maxLines = 1)
                        }
                    }
                }
            }
        }
        Text("IFIE  ·  Browse your way", Modifier.fillMaxWidth(), color = Color(0xFF58647C), fontSize = 10.sp, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
    }
}


@Composable
private fun MenuTile(symbol: String, label: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Column(
        modifier.height(86.dp).clip(RoundedCornerShape(18.dp)).background(Panel2).clickable(onClick = onClick).padding(10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text(symbol, color = Accent, fontSize = 23.sp, fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.height(6.dp))
        Text(label, color = Ink, fontSize = 10.sp, maxLines = 1)
    }
}

@Composable
private fun SettingsToggle(title: String, description: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().padding(vertical = 9.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f).padding(end = 12.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(title, color = Ink, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
            Text(description, color = Muted, fontSize = 10.sp)
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
