package com.ifie.browser

import android.app.Activity
import android.app.AlertDialog
import android.app.DownloadManager
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Intent
import android.graphics.Color
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Environment
import android.view.Menu
import android.view.View
import android.view.inputmethod.EditorInfo
import android.webkit.DownloadListener
import android.webkit.URLUtil
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.ProgressBar
import android.widget.PopupMenu
import android.widget.TextView
import android.widget.Toast
import org.json.JSONArray
import org.json.JSONObject

class MainActivity : Activity() {
    private data class BrowserTab(val webView: WebView, var title: String = "New tab", var url: String = HOME_URL)
    private data class SavedPage(val title: String, val url: String)

    private lateinit var addressBar: EditText
    private lateinit var webContainer: FrameLayout
    private lateinit var progressBar: ProgressBar
    private lateinit var pageTitle: TextView
    private lateinit var tabsButton: TextView
    private lateinit var backButton: TextView
    private lateinit var forwardButton: TextView
    private lateinit var securityIcon: TextView

    private val tabs = mutableListOf<BrowserTab>()
    private val bookmarks = mutableListOf<SavedPage>()
    private val history = mutableListOf<SavedPage>()
    private val preferences by lazy { getSharedPreferences("ifie_browser", MODE_PRIVATE) }
    private var currentTabIndex = -1
    private var desktopSiteEnabled = false
    private var mobileUserAgent: String? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)
        window.statusBarColor = Color.WHITE
        window.navigationBarColor = Color.WHITE
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) window.decorView.systemUiVisibility = View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR
        bookmarks.addAll(readPages("bookmarks"))
        history.addAll(readPages("history"))

        addressBar = findViewById(R.id.address_bar)
        webContainer = findViewById(R.id.web_container)
        progressBar = findViewById(R.id.page_progress)
        pageTitle = findViewById(R.id.page_title)
        tabsButton = findViewById(R.id.tabs_button)
        backButton = findViewById(R.id.back_button)
        forwardButton = findViewById(R.id.forward_button)
        securityIcon = findViewById(R.id.security_icon)

        findViewById<TextView>(R.id.go_button).setOnClickListener { navigateFromAddress() }
        backButton.setOnClickListener { currentWebView()?.let { if (it.canGoBack()) it.goBack() } }
        forwardButton.setOnClickListener { currentWebView()?.let { if (it.canGoForward()) it.goForward() } }
        findViewById<TextView>(R.id.home_button).setOnClickListener { showHomePage() }
        tabsButton.setOnClickListener { showTabSwitcher() }
        findViewById<TextView>(R.id.menu_button).setOnClickListener { showBrowserMenu(it) }
        addressBar.setOnEditorActionListener { _, actionId, event ->
            val enter = event?.keyCode == android.view.KeyEvent.KEYCODE_ENTER
            if (actionId == EditorInfo.IME_ACTION_GO || actionId == EditorInfo.IME_ACTION_SEARCH || enter) {
                navigateFromAddress()
                true
            } else false
        }
        addressBar.setOnFocusChangeListener { _, focused -> if (focused) addressBar.post { addressBar.selectAll() } }
        createTab()
    }

    private fun readPages(key: String): List<SavedPage> {
        val pages = mutableListOf<SavedPage>()
        try {
            val array = JSONArray(preferences.getString(key, "[]") ?: "[]")
            for (i in 0 until array.length()) {
                val item = array.optJSONObject(i) ?: continue
                val url = item.optString("url")
                if (url.startsWith("https://") || url.startsWith("http://")) pages.add(SavedPage(item.optString("title", url), url))
            }
        } catch (_: Exception) {
            preferences.edit().putString(key, "[]").apply()
        }
        return pages
    }

    private fun savePages(key: String, pages: List<SavedPage>) {
        val array = JSONArray()
        pages.forEach { array.put(JSONObject().put("title", it.title).put("url", it.url)) }
        preferences.edit().putString(key, array.toString()).apply()
    }

    private fun createTab(initialUrl: String = HOME_URL) {
        val webView = WebView(this)
        webView.setBackgroundColor(Color.WHITE)
        webView.settings.apply {
            javaScriptEnabled = true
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
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) safeBrowsingEnabled = true
        }
        if (mobileUserAgent == null) mobileUserAgent = webView.settings.userAgentString
        configureUserAgent(webView)
        webView.webViewClient = object : WebViewClient() {
            override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean {
                val uri = request.url
                val scheme = uri.scheme?.lowercase()
                if (scheme == "http" || scheme == "https" || scheme == "about" || scheme == "data" || scheme == "blob") return false
                return try {
                    startActivity(Intent(Intent.ACTION_VIEW, uri))
                    true
                } catch (_: Exception) {
                    Toast.makeText(this@MainActivity, "No compatible app can open this link", Toast.LENGTH_SHORT).show()
                    true
                }
            }

            override fun onPageStarted(view: WebView, url: String?, favicon: android.graphics.Bitmap?) {
                super.onPageStarted(view, url, favicon)
                val tab = tabFor(view) ?: return
                tab.url = if ((url ?: "").startsWith(HOME_BASE)) HOME_URL else url ?: tab.url
                if (view == currentWebView()) {
                    addressBar.setText(if (tab.url == HOME_URL) "" else tab.url)
                    updateSecurityIndicator(tab.url)
                    progressBar.visibility = View.VISIBLE
                }
                updateNavigationControls()
            }

            override fun onPageFinished(view: WebView, url: String?) {
                super.onPageFinished(view, url)
                val tab = tabFor(view) ?: return
                tab.url = if ((url ?: "").startsWith(HOME_BASE)) HOME_URL else url ?: tab.url
                tab.title = if (tab.url == HOME_URL) "New tab" else view.title?.takeIf { it.isNotBlank() } ?: tab.url
                if (tab.url != HOME_URL) addToHistory(tab.title, tab.url)
                if (view == currentWebView()) {
                    addressBar.setText(if (tab.url == HOME_URL) "" else tab.url)
                    pageTitle.text = tab.title
                    progressBar.visibility = View.GONE
                    updateSecurityIndicator(tab.url)
                }
                updateNavigationControls()
            }
        }
        webView.webChromeClient = object : WebChromeClient() {
            override fun onProgressChanged(view: WebView, progress: Int) {
                if (view == currentWebView()) {
                    progressBar.progress = progress
                    progressBar.visibility = if (progress in 1..99) View.VISIBLE else View.GONE
                }
            }
            override fun onReceivedTitle(view: WebView, title: String?) {
                val tab = tabFor(view) ?: return
                if (!title.isNullOrBlank()) tab.title = title
                if (view == currentWebView()) pageTitle.text = tab.title
            }
        }
        webView.setDownloadListener(DownloadListener { url, agent, disposition, mime, _ -> startDownload(url, agent, disposition, mime) })
        tabs.add(BrowserTab(webView, url = initialUrl))
        webContainer.addView(webView, FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT))
        switchToTab(tabs.lastIndex)
        if (initialUrl == HOME_URL) loadHomeInto(webView) else webView.loadUrl(initialUrl)
    }

    private fun loadHomeInto(webView: WebView) {
        webView.loadDataWithBaseURL(HOME_BASE, HOME_HTML, "text/html", "UTF-8", null)
    }

    private fun showHomePage() {
        val tab = tabs.getOrNull(currentTabIndex) ?: return
        tab.url = HOME_URL
        tab.title = "New tab"
        loadHomeInto(tab.webView)
        addressBar.setText("")
        pageTitle.text = "New tab"
        updateSecurityIndicator(HOME_URL)
    }

    private fun navigateFromAddress() {
        val raw = addressBar.text.toString().trim()
        if (raw.isEmpty()) return
        val destination = when {
            raw.startsWith("https://", true) || raw.startsWith("http://", true) -> raw
            raw.contains("://") -> raw
            !raw.contains(" ") && (android.util.Patterns.WEB_URL.matcher(raw).matches() || raw.startsWith("localhost")) -> "https://$raw"
            else -> "https://www.google.com/search?q=${Uri.encode(raw)}"
        }
        currentWebView()?.loadUrl(destination)
        addressBar.clearFocus()
    }

    private fun switchToTab(index: Int) {
        if (index !in tabs.indices) return
        currentTabIndex = index
        tabs.forEachIndexed { i, tab -> tab.webView.visibility = if (i == index) View.VISIBLE else View.GONE }
        val tab = tabs[index]
        addressBar.setText(if (tab.url == HOME_URL) "" else tab.url)
        pageTitle.text = tab.title
        updateSecurityIndicator(tab.url)
        updateNavigationControls()
    }

    private fun closeCurrentTab() {
        if (tabs.isEmpty()) return
        if (tabs.size == 1) {
            showHomePage()
            return
        }
        val removed = tabs.removeAt(currentTabIndex)
        webContainer.removeView(removed.webView)
        removed.webView.stopLoading()
        removed.webView.destroy()
        currentTabIndex = (currentTabIndex - 1).coerceAtLeast(0)
        switchToTab(currentTabIndex)
    }

    private fun showTabSwitcher() {
        if (tabs.isEmpty()) {
            createTab()
            return
        }
        val labels = tabs.mapIndexed { index, tab ->
            "${if (index == currentTabIndex) "● " else ""}${index + 1}. ${tab.title.ifBlank { "New tab" }}"
        }.toTypedArray()
        AlertDialog.Builder(this).setTitle("Your tabs · ${tabs.size}")
            .setItems(labels) { _, which -> switchToTab(which) }
            .setPositiveButton("＋ New tab") { _, _ -> createTab() }
            .setNegativeButton("Close current") { _, _ -> closeCurrentTab() }.show()
    }

    private fun showBrowserMenu(anchor: View) {
        val popup = PopupMenu(this, anchor)
        popup.menu.add(Menu.NONE, 1, 1, "New tab")
        popup.menu.add(Menu.NONE, 2, 2, "Reload")
        popup.menu.add(Menu.NONE, 3, 3, if (desktopSiteEnabled) "Mobile site" else "Desktop site")
        popup.menu.add(Menu.NONE, 4, 4, "Add bookmark")
        popup.menu.add(Menu.NONE, 5, 5, "Bookmarks")
        popup.menu.add(Menu.NONE, 6, 6, "History")
        popup.menu.add(Menu.NONE, 7, 7, "Share page")
        popup.menu.add(Menu.NONE, 8, 8, "Copy link")
        popup.menu.add(Menu.NONE, 9, 9, "Clear browsing history")
        popup.menu.add(Menu.NONE, 10, 10, "About IFIE")
        popup.setOnMenuItemClickListener { item ->
            when (item.itemId) {
                1 -> createTab()
                2 -> currentWebView()?.reload()
                3 -> toggleDesktopSite()
                4 -> addCurrentBookmark()
                5 -> showSavedPages(bookmarks, "Bookmarks")
                6 -> showSavedPages(history, "History")
                7 -> shareCurrentPage()
                8 -> copyCurrentPage()
                9 -> confirmClearHistory()
                10 -> AlertDialog.Builder(this).setTitle("IFIE Browser")
                    .setMessage("IFIE is a lightweight Android browser built with Kotlin and Android System WebView. Version 0.2.0.")
                    .setPositiveButton("OK", null).show()
            }
            true
        }
        popup.show()
    }

    private fun addToHistory(title: String, url: String) {
        if (!url.startsWith("http://") && !url.startsWith("https://")) return
        history.removeAll { it.url == url }
        history.add(0, SavedPage(title, url))
        if (history.size > 250) history.removeAt(history.lastIndex)
        savePages("history", history)
    }

    private fun addCurrentBookmark() {
        val tab = tabs.getOrNull(currentTabIndex) ?: return
        if (tab.url == HOME_URL || (!tab.url.startsWith("http://") && !tab.url.startsWith("https://"))) {
            Toast.makeText(this, "Open a webpage before bookmarking", Toast.LENGTH_SHORT).show()
            return
        }
        if (bookmarks.any { it.url == tab.url }) {
            Toast.makeText(this, "Already bookmarked", Toast.LENGTH_SHORT).show()
            return
        }
        bookmarks.add(0, SavedPage(tab.title, tab.url))
        savePages("bookmarks", bookmarks)
        Toast.makeText(this, "Bookmark saved", Toast.LENGTH_SHORT).show()
    }

    private fun showSavedPages(pages: List<SavedPage>, heading: String) {
        if (pages.isEmpty()) {
            AlertDialog.Builder(this).setTitle(heading).setMessage("Nothing here yet.").setPositiveButton("OK", null).show()
            return
        }
        val labels = pages.map { "${it.title}\n${it.url}" }.toTypedArray()
        AlertDialog.Builder(this).setTitle(heading).setItems(labels) { _, which ->
            currentWebView()?.loadUrl(pages[which].url)
        }.setNeutralButton("Done", null).show()
    }

    private fun confirmClearHistory() {
        AlertDialog.Builder(this).setTitle("Clear browsing history?")
            .setMessage("This removes the saved history list on this device. It does not clear cookies or website data.")
            .setNegativeButton("Cancel", null)
            .setPositiveButton("Clear") { _, _ ->
                history.clear()
                savePages("history", history)
                Toast.makeText(this, "History cleared", Toast.LENGTH_SHORT).show()
            }.show()
    }

    private fun toggleDesktopSite() {
        desktopSiteEnabled = !desktopSiteEnabled
        tabs.forEach {
            configureUserAgent(it.webView)
            it.webView.settings.useWideViewPort = desktopSiteEnabled
            it.webView.settings.loadWithOverviewMode = desktopSiteEnabled
        }
        currentWebView()?.reload()
    }

    private fun configureUserAgent(webView: WebView) {
        webView.settings.userAgentString = if (desktopSiteEnabled) {
            "Mozilla/5.0 (X11; Linux x86_64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36"
        } else mobileUserAgent
    }

    private fun updateSecurityIndicator(url: String) {
        val secure = url.startsWith("https://")
        securityIcon.text = if (secure) "●" else if (url == HOME_URL) "⌕" else "○"
        securityIcon.setTextColor(if (secure) Color.rgb(22, 163, 106) else Color.rgb(126, 137, 153))
    }

    private fun shareCurrentPage() {
        val tab = tabs.getOrNull(currentTabIndex) ?: return
        if (tab.url == HOME_URL) return
        val send = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, tab.url)
        }
        startActivity(Intent.createChooser(send, "Share page"))
    }

    private fun copyCurrentPage() {
        val tab = tabs.getOrNull(currentTabIndex) ?: return
        if (tab.url == HOME_URL) return
        val clipboard = getSystemService(CLIPBOARD_SERVICE) as ClipboardManager
        clipboard.setPrimaryClip(ClipData.newPlainText("IFIE page URL", tab.url))
        Toast.makeText(this, "Link copied", Toast.LENGTH_SHORT).show()
    }

    private fun startDownload(url: String, agent: String, disposition: String, mimeType: String) {
        try {
            val request = DownloadManager.Request(Uri.parse(url)).apply {
                setMimeType(mimeType)
                if (agent.isNotBlank()) addRequestHeader("User-Agent", agent)
                setTitle(URLUtil.guessFileName(url, disposition, mimeType))
                setDescription("Downloading with IFIE")
                setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
                setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS, URLUtil.guessFileName(url, disposition, mimeType))
            }
            (getSystemService(DOWNLOAD_SERVICE) as DownloadManager).enqueue(request)
            Toast.makeText(this, "Download started", Toast.LENGTH_SHORT).show()
        } catch (error: Exception) {
            Toast.makeText(this, "Download failed: ${error.localizedMessage}", Toast.LENGTH_LONG).show()
        }
    }

    private fun currentWebView(): WebView? = tabs.getOrNull(currentTabIndex)?.webView
    private fun tabFor(view: WebView): BrowserTab? = tabs.firstOrNull { it.webView == view }

    private fun updateNavigationControls() {
        val webView = currentWebView()
        backButton.alpha = if (webView?.canGoBack() == true) 1f else 0.35f
        forwardButton.alpha = if (webView?.canGoForward() == true) 1f else 0.35f
        tabsButton.text = "▢ ${tabs.size}"
    }

    @Deprecated("Deprecated in Android API; kept for broad device compatibility")
    override fun onBackPressed() {
        val webView = currentWebView()
        if (webView?.canGoBack() == true) webView.goBack()
        else if (tabs.size > 1) closeCurrentTab()
        else super.onBackPressed()
    }

    override fun onDestroy() {
        tabs.forEach {
            it.webView.stopLoading()
            it.webView.destroy()
        }
        tabs.clear()
        super.onDestroy()
    }

    companion object {
        private const val HOME_URL = "ifie://home"
        private const val HOME_BASE = "https://ifie.local/"
        private val HOME_HTML = """
            <!doctype html><html lang="en"><head><meta name="viewport" content="width=device-width, initial-scale=1"><meta charset="utf-8">
            <title>New tab · IFIE</title><style>
            :root{color-scheme:light;--ink:#172033;--muted:#778398;--blue:#246bfd;--line:#e8edf5;--surface:#f5f7fb}
            *{box-sizing:border-box}body{margin:0;background:#fff;color:var(--ink);font:15px -apple-system,BlinkMacSystemFont,"Segoe UI",sans-serif}
            main{max-width:620px;margin:0 auto;padding:15vh 22px 36px}.brand{display:flex;align-items:center;justify-content:center;gap:10px;margin-bottom:34px}
            .mark{width:38px;height:38px;border-radius:13px;background:var(--blue);color:#fff;display:grid;place-items:center;font-weight:800;font-size:22px;box-shadow:0 7px 20px #246bfd35}
            .name{font-size:29px;font-weight:750;letter-spacing:-1.4px}form{display:flex;align-items:center;gap:10px;border:1px solid var(--line);border-radius:18px;padding:7px 8px 7px 16px;box-shadow:0 8px 28px #1a2b4810;background:#fff}
            input{border:0;outline:0;flex:1;min-width:0;font:inherit;font-size:15px;color:var(--ink);padding:9px 0}
            button{border:0;background:var(--blue);color:#fff;border-radius:12px;width:42px;height:42px;font-size:20px}
            h2{font-size:12px;text-transform:uppercase;letter-spacing:1.1px;color:var(--muted);font-weight:700;margin:38px 0 15px}
            .sites{display:grid;grid-template-columns:repeat(4,1fr);gap:10px}a{color:inherit;text-decoration:none}
            .site{display:flex;flex-direction:column;align-items:center;gap:9px;padding:14px 4px;border-radius:16px}.site:active{background:var(--surface)}
            .tile{width:48px;height:48px;border-radius:16px;background:var(--surface);display:grid;place-items:center;font-size:19px;font-weight:700;color:var(--blue)}
            .label{font-size:12px;color:#566278}.hint{text-align:center;color:#a0a9b8;font-size:12px;margin-top:48px}
            @media(min-height:850px){main{padding-top:19vh}}</style></head><body><main>
            <div class="brand"><div class="mark">i</div><div class="name">IFIE</div></div>
            <form action="https://www.google.com/search" method="get"><input name="q" type="search" placeholder="Search the web or enter a URL" autocomplete="off"><button type="submit" aria-label="Search">⌕</button></form>
            <h2>Quick access</h2><div class="sites">
            <a class="site" href="https://www.google.com"><span class="tile">G</span><span class="label">Google</span></a>
            <a class="site" href="https://www.youtube.com"><span class="tile">▶</span><span class="label">YouTube</span></a>
            <a class="site" href="https://www.wikipedia.org"><span class="tile">W</span><span class="label">Wikipedia</span></a>
            <a class="site" href="https://github.com"><span class="tile">⌘</span><span class="label">GitHub</span></a>
            </div><p class="hint">A calmer way to explore the web.</p></main></body></html>
        """.trimIndent()
    }
}
