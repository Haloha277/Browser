package com.ifie.browser

import android.app.Activity
import android.app.AlertDialog
import android.app.DownloadManager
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
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.ProgressBar
import android.widget.PopupMenu
import android.widget.TextView
import android.widget.Toast

class MainActivity : Activity() {
    private data class BrowserTab(
        val webView: WebView,
        var title: String = "New tab",
        var url: String = HOME_URL
    )

    private lateinit var addressBar: EditText
    private lateinit var webContainer: FrameLayout
    private lateinit var progressBar: ProgressBar
    private lateinit var pageTitle: TextView
    private lateinit var tabsButton: TextView
    private lateinit var backButton: TextView
    private lateinit var forwardButton: TextView
    private lateinit var securityIcon: TextView

    private val tabs = mutableListOf<BrowserTab>()
    private var currentTabIndex = -1
    private var desktopSiteEnabled = false
    private var mobileUserAgent: String? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        window.statusBarColor = Color.WHITE
        window.navigationBarColor = Color.WHITE
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            window.decorView.systemUiVisibility = View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR
        }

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
        findViewById<TextView>(R.id.home_button).setOnClickListener { currentWebView()?.loadUrl(HOME_URL) }
        tabsButton.setOnClickListener { showTabSwitcher() }
        findViewById<TextView>(R.id.menu_button).setOnClickListener { showBrowserMenu(it) }

        addressBar.setOnEditorActionListener { _, actionId, event ->
            val enterPressed = event?.keyCode == android.view.KeyEvent.KEYCODE_ENTER
            if (actionId == EditorInfo.IME_ACTION_GO ||
                actionId == EditorInfo.IME_ACTION_SEARCH ||
                enterPressed
            ) {
                navigateFromAddress()
                true
            } else {
                false
            }
        }

        createTab(HOME_URL)
    }

    private fun createTab(initialUrl: String = HOME_URL) {
        val webView = WebView(this)
        webView.settings.apply {
            javaScriptEnabled = true
            domStorageEnabled = true
            loadsImagesAutomatically = true
            builtInZoomControls = false
            displayZoomControls = false
            mediaPlaybackRequiresUserGesture = true
            javaScriptCanOpenWindowsAutomatically = false
            setSupportMultipleWindows(false)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) safeBrowsingEnabled = true
        }
        if (mobileUserAgent == null) mobileUserAgent = webView.settings.userAgentString
        if (desktopSiteEnabled) applyDesktopUserAgent(webView) else webView.settings.userAgentString = mobileUserAgent

        webView.webViewClient = object : WebViewClient() {
            override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean {
                val uri = request.url
                val scheme = uri.scheme?.lowercase()
                if (scheme == "http" || scheme == "https") return false

                return try {
                    startActivity(Intent(Intent.ACTION_VIEW, uri))
                    true
                } catch (_: Exception) {
                    Toast.makeText(this@MainActivity, "No app can open this link", Toast.LENGTH_SHORT).show()
                    true
                }
            }

            override fun onPageStarted(view: WebView, url: String?, favicon: android.graphics.Bitmap?) {
                super.onPageStarted(view, url, favicon)
                val tab = tabFor(view) ?: return
                tab.url = url ?: tab.url
                if (view == currentWebView()) {
                    addressBar.setText(tab.url)
                    securityIcon.text = if (tab.url.startsWith("https://")) "●" else "○"
                    securityIcon.setTextColor(if (tab.url.startsWith("https://")) Color.rgb(22, 163, 106) else Color.GRAY)
                    progressBar.visibility = View.VISIBLE
                }
                updateNavigationControls()
            }

            override fun onPageFinished(view: WebView, url: String?) {
                super.onPageFinished(view, url)
                val tab = tabFor(view) ?: return
                tab.url = url ?: tab.url
                tab.title = view.title?.takeIf { it.isNotBlank() } ?: tab.url
                if (view == currentWebView()) {
                    addressBar.setText(tab.url)
                    pageTitle.text = tab.title
                    progressBar.visibility = View.GONE
                }
                updateNavigationControls()
            }
        }

        webView.webChromeClient = object : WebChromeClient() {
            override fun onProgressChanged(view: WebView, newProgress: Int) {
                if (view == currentWebView()) {
                    progressBar.progress = newProgress
                    progressBar.visibility = if (newProgress in 1..99) View.VISIBLE else View.GONE
                }
            }

            override fun onReceivedTitle(view: WebView, title: String?) {
                val tab = tabFor(view) ?: return
                if (!title.isNullOrBlank()) tab.title = title
                if (view == currentWebView()) pageTitle.text = tab.title
            }
        }

        webView.setDownloadListener(DownloadListener { url, userAgent, contentDisposition, mimeType, _ ->
            startDownload(url, userAgent, contentDisposition, mimeType)
        })

        val tab = BrowserTab(webView = webView, url = initialUrl)
        tabs.add(tab)
        webContainer.addView(
            webView,
            FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            )
        )
        switchToTab(tabs.lastIndex)
        webView.loadUrl(initialUrl)
    }

    private fun navigateFromAddress() {
        val raw = addressBar.text.toString().trim()
        if (raw.isEmpty()) return

        val destination = when {
            raw.startsWith("https://", true) || raw.startsWith("http://", true) -> raw
            !raw.contains(" ") && (android.util.Patterns.WEB_URL.matcher(raw).matches() || raw.startsWith("localhost")) -> "https://$raw"
            else -> "https://www.google.com/search?q=${Uri.encode(raw)}"
        }
        currentWebView()?.loadUrl(destination)
        addressBar.clearFocus()
    }

    private fun switchToTab(index: Int) {
        if (index !in tabs.indices) return
        currentTabIndex = index
        tabs.forEachIndexed { i, tab ->
            tab.webView.visibility = if (i == index) View.VISIBLE else View.GONE
        }
        val tab = tabs[index]
        addressBar.setText(tab.url)
        pageTitle.text = tab.title
        securityIcon.text = if (tab.url.startsWith("https://")) "●" else "○"
        updateNavigationControls()
    }

    private fun closeCurrentTab() {
        if (tabs.isEmpty()) return
        if (tabs.size == 1) {
            currentWebView()?.loadUrl(HOME_URL)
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
            "${index + 1}. ${tab.title.ifBlank { "New tab" }}"
        }.toTypedArray()

        AlertDialog.Builder(this)
            .setTitle("Tabs · ${tabs.size}")
            .setItems(labels) { _, which -> switchToTab(which) }
            .setPositiveButton("New tab") { _, _ -> createTab() }
            .setNegativeButton("Close current") { _, _ -> closeCurrentTab() }
            .show()
    }

    private fun showBrowserMenu(anchor: View) {
        val popup = PopupMenu(this, anchor)
        popup.menu.add(Menu.NONE, 1, 1, "New tab")
        popup.menu.add(Menu.NONE, 2, 2, "Reload")
        popup.menu.add(Menu.NONE, 3, 3, if (desktopSiteEnabled) "Mobile site" else "Desktop site")
        popup.menu.add(Menu.NONE, 4, 4, "Share page")
        popup.menu.add(Menu.NONE, 5, 5, "Close tab")
        popup.menu.add(Menu.NONE, 6, 6, "About IFIE")
        popup.setOnMenuItemClickListener { item ->
            when (item.itemId) {
                1 -> createTab()
                2 -> currentWebView()?.reload()
                3 -> toggleDesktopSite()
                4 -> shareCurrentPage()
                5 -> closeCurrentTab()
                6 -> AlertDialog.Builder(this)
                    .setTitle("IFIE Browser")
                    .setMessage("IFIE is an early Android browser build powered by the system WebView.")
                    .setPositiveButton("OK", null)
                    .show()
            }
            true
        }
        popup.show()
    }

    private fun toggleDesktopSite() {
        desktopSiteEnabled = !desktopSiteEnabled
        val webView = currentWebView() ?: return
        if (desktopSiteEnabled) applyDesktopUserAgent(webView)
        else webView.settings.userAgentString = mobileUserAgent
        webView.settings.useWideViewPort = desktopSiteEnabled
        webView.settings.loadWithOverviewMode = desktopSiteEnabled
        webView.reload()
    }

    private fun applyDesktopUserAgent(webView: WebView) {
        webView.settings.userAgentString =
            "Mozilla/5.0 (X11; Linux x86_64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0.0.0 Safari/537.36"
    }

    private fun shareCurrentPage() {
        val url = currentWebView()?.url ?: return
        val send = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, url)
        }
        startActivity(Intent.createChooser(send, "Share page"))
    }

    private fun startDownload(url: String, userAgent: String, contentDisposition: String, mimeType: String) {
        try {
            val request = DownloadManager.Request(Uri.parse(url)).apply {
                setMimeType(mimeType)
                if (userAgent.isNotBlank()) addRequestHeader("User-Agent", userAgent)
                setTitle(URLUtil.guessFileName(url, contentDisposition, mimeType))
                setDescription("Downloading with IFIE")
                setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
                setDestinationInExternalPublicDir(
                    Environment.DIRECTORY_DOWNLOADS,
                    URLUtil.guessFileName(url, contentDisposition, mimeType)
                )
            }
            val manager = getSystemService(DOWNLOAD_SERVICE) as DownloadManager
            manager.enqueue(request)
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
        if (webView?.canGoBack() == true) {
            webView.goBack()
        } else if (tabs.size > 1) {
            closeCurrentTab()
        } else {
            super.onBackPressed()
        }
    }

    override fun onDestroy() {
        tabs.forEach { tab ->
            tab.webView.stopLoading()
            tab.webView.destroy()
        }
        tabs.clear()
        super.onDestroy()
    }

    companion object {
        private const val HOME_URL = "https://www.google.com"
    }
}
