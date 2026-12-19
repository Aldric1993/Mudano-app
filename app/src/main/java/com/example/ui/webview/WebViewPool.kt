package com.example.ui.webview

import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebStorage
import android.webkit.WebView
import android.webkit.WebViewClient
import com.example.data.model.SocialAppEntity
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.util.Locale

data class WebPaneMeta(
    val currentUrl: String = "",
    val pageTitle: String = "",
    val progress: Int = 0,
    val isLoading: Boolean = false,
    val canGoBack: Boolean = false,
    val canGoForward: Boolean = false,
    val isSecure: Boolean = true,
    val hasError: Boolean = false,
    val errorMessage: String? = null,
    val isDesktopMode: Boolean = false,
)

class WebViewPool {
    private val views = mutableMapOf<String, WebView>()
    private val _paneStates = MutableStateFlow<Map<String, WebPaneMeta>>(emptyMap())
    val paneStates: StateFlow<Map<String, WebPaneMeta>> = _paneStates.asStateFlow()

    private var defaultMobileUa: String = ""
    private val desktopUa =
        "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36"

    var onExternalLinkBlocked: ((String) -> Unit)? = null
    var openExternalLinksAutomatically: Boolean = false

    fun getOrCreate(
        context: Context,
        app: SocialAppEntity,
        effectiveDesktopMode: Boolean,
    ): WebView {
        val existing = views[app.id]
        if (existing != null) {
            applyUserAgentIfChanged(existing, app.id, effectiveDesktopMode)
            detachFromParent(existing)
            return existing
        }

        val webView = createConfiguredWebView(context, app, effectiveDesktopMode)
        views[app.id] = webView
        _paneStates.update { current ->
            current + (app.id to WebPaneMeta(
                currentUrl = app.url,
                pageTitle = app.name,
                isLoading = true,
                isSecure = app.url.startsWith("https://", ignoreCase = true),
                isDesktopMode = effectiveDesktopMode,
            ))
        }
        webView.loadUrl(app.url)
        return webView
    }

    fun detachFromParent(webView: WebView) {
        val parent = webView.parent
        if (parent is ViewGroup) {
            parent.removeView(webView)
        }
    }

    fun detachById(appId: String) {
        views[appId]?.let { detachFromParent(it) }
    }

    fun goBack(appId: String): Boolean {
        val wv = views[appId] ?: return false
        return if (wv.canGoBack()) {
            wv.goBack()
            true
        } else {
            false
        }
    }

    fun goForward(appId: String): Boolean {
        val wv = views[appId] ?: return false
        return if (wv.canGoForward()) {
            wv.goForward()
            true
        } else {
            false
        }
    }

    fun reload(appId: String, fallbackUrl: String) {
        val wv = views[appId] ?: return
        _paneStates.update { map ->
            val prev = map[appId] ?: WebPaneMeta(currentUrl = fallbackUrl)
            map + (appId to prev.copy(hasError = false, errorMessage = null, isLoading = true))
        }
        if (wv.url.isNullOrBlank()) {
            wv.loadUrl(fallbackUrl)
        } else {
            wv.reload()
        }
    }

    fun goHome(app: SocialAppEntity) {
        val wv = views[app.id] ?: return
        _paneStates.update { map ->
            val prev = map[app.id] ?: WebPaneMeta()
            map + (app.id to prev.copy(hasError = false, errorMessage = null, isLoading = true))
        }
        wv.loadUrl(app.url)
    }

    fun setDesktopMode(appId: String, desktop: Boolean) {
        val wv = views[appId] ?: return
        applyUserAgentIfChanged(wv, appId, desktop)
        wv.reload()
    }

    fun hasWarmSession(appId: String): Boolean = views.containsKey(appId)

    fun activeSessionCount(): Int = views.size

    fun evict(appId: String) {
        val wv = views.remove(appId) ?: return
        detachFromParent(wv)
        wv.stopLoading()
        wv.destroy()
        _paneStates.update { it - appId }
    }

    fun evictExcept(keepIds: Set<String>) {
        val toRemove = views.keys.filter { it !in keepIds }
        toRemove.forEach { evict(it) }
    }

    fun clearAllCookiesAndCache(context: Context) {
        val cookieManager = CookieManager.getInstance()
        cookieManager.removeAllCookies(null)
        cookieManager.flush()
        WebStorage.getInstance().deleteAllData()
        views.values.forEach { wv ->
            wv.clearCache(true)
            wv.clearHistory()
            wv.reload()
        }
    }

    fun destroyAll() {
        views.values.forEach { wv ->
            detachFromParent(wv)
            wv.stopLoading()
            wv.destroy()
        }
        views.clear()
        _paneStates.value = emptyMap()
    }

    private fun applyUserAgentIfChanged(webView: WebView, appId: String, desktop: Boolean) {
        val currentMeta = _paneStates.value[appId]
        if (currentMeta?.isDesktopMode == desktop) return
        val settings = webView.settings
        if (defaultMobileUa.isEmpty()) {
            defaultMobileUa = settings.userAgentString.replace("; wv", "")
        }
        settings.userAgentString = if (desktop) desktopUa else defaultMobileUa
        settings.useWideViewPort = true
        settings.loadWithOverviewMode = true
        _paneStates.update { map ->
            val prev = map[appId] ?: WebPaneMeta()
            map + (appId to prev.copy(isDesktopMode = desktop))
        }
    }

    @SuppressLint("SetJavaScriptEnabled")
    private fun createConfiguredWebView(
        context: Context,
        app: SocialAppEntity,
        desktopMode: Boolean,
    ): WebView {
        val appContext = context.applicationContext
        val webView = WebView(appContext).apply {
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT,
            )
            settings.apply {
                javaScriptEnabled = true
                domStorageEnabled = true
                loadsImagesAutomatically = true
                useWideViewPort = true
                loadWithOverviewMode = true
                setSupportZoom(true)
                builtInZoomControls = true
                displayZoomControls = false
                mediaPlaybackRequiresUserGesture = false
                mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
                allowFileAccess = false
                allowContentAccess = false
                if (defaultMobileUa.isEmpty()) {
                    defaultMobileUa = userAgentString.replace("; wv", "")
                }
                userAgentString = if (desktopMode) desktopUa else defaultMobileUa
            }

            isVerticalScrollBarEnabled = true
            isHorizontalScrollBarEnabled = false
            setBackgroundColor(android.graphics.Color.TRANSPARENT)

            val cookieManager = CookieManager.getInstance()
            cookieManager.setAcceptCookie(true)
            cookieManager.setAcceptThirdPartyCookies(this, true)

            webViewClient = object : WebViewClient() {
                override fun shouldOverrideUrlLoading(
                    view: WebView?,
                    request: WebResourceRequest?,
                ): Boolean {
                    val uri = request?.url ?: return false
                    val scheme = uri.scheme?.lowercase(Locale.US) ?: return false

                    if (scheme == "http" || scheme == "https") {
                        if (openExternalLinksAutomatically && request.isForMainFrame) {
                            val homeHost = runCatching { Uri.parse(app.url).host?.removePrefix("www.")?.removePrefix("m.") }.getOrNull()
                            val targetHost = uri.host?.removePrefix("www.")?.removePrefix("m.")
                            if (!homeHost.isNullOrEmpty() && !targetHost.isNullOrEmpty() &&
                                !targetHost.endsWith(homeHost) && !homeHost.endsWith(targetHost)
                            ) {
                                openExternally(context, uri)
                                return true
                            }
                        }
                        return false
                    }

                    if (scheme == "javascript" || scheme == "file" || scheme == "data") {
                        return true
                    }

                    // Handle deep links / mailto / tel safely without crashing WebView
                    if (request.isForMainFrame) {
                        val opened = openExternally(context, uri)
                        if (!opened) {
                            onExternalLinkBlocked?.invoke(uri.host ?: scheme)
                        }
                    }
                    return true
                }

                override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
                    updateMeta(app.id) {
                        it.copy(
                            currentUrl = url ?: it.currentUrl,
                            isLoading = true,
                            hasError = false,
                            errorMessage = null,
                            isSecure = (url ?: "").startsWith("https://", ignoreCase = true),
                            canGoBack = view?.canGoBack() ?: false,
                            canGoForward = view?.canGoForward() ?: false,
                        )
                    }
                }

                override fun onPageFinished(view: WebView?, url: String?) {
                    CookieManager.getInstance().flush()
                    updateMeta(app.id) {
                        it.copy(
                            currentUrl = url ?: it.currentUrl,
                            pageTitle = view?.title?.takeIf { t -> t.isNotBlank() } ?: app.name,
                            isLoading = false,
                            progress = 100,
                            isSecure = (url ?: "").startsWith("https://", ignoreCase = true),
                            canGoBack = view?.canGoBack() ?: false,
                            canGoForward = view?.canGoForward() ?: false,
                        )
                    }
                }

                override fun onReceivedError(
                    view: WebView?,
                    request: WebResourceRequest?,
                    error: WebResourceError?,
                ) {
                    if (request?.isForMainFrame == true) {
                        updateMeta(app.id) {
                            it.copy(
                                isLoading = false,
                                hasError = true,
                                errorMessage = error?.description?.toString()
                                    ?: "Could not load ${app.name}. Check your connection or open it externally.",
                            )
                        }
                    }
                }
            }

            webChromeClient = object : WebChromeClient() {
                override fun onProgressChanged(view: WebView?, newProgress: Int) {
                    updateMeta(app.id) {
                        it.copy(
                            progress = newProgress,
                            isLoading = newProgress in 1..99,
                            canGoBack = view?.canGoBack() ?: false,
                            canGoForward = view?.canGoForward() ?: false,
                        )
                    }
                }

                override fun onReceivedTitle(view: WebView?, title: String?) {
                    if (!title.isNullOrBlank()) {
                        updateMeta(app.id) { it.copy(pageTitle = title) }
                    }
                }
            }
        }
        return webView
    }

    private fun updateMeta(appId: String, transform: (WebPaneMeta) -> WebPaneMeta) {
        _paneStates.update { map ->
            val current = map[appId] ?: WebPaneMeta()
            map + (appId to transform(current))
        }
    }

    companion object {
        fun openExternally(context: Context, uri: Uri): Boolean {
            return runCatching {
                val intent = Intent(Intent.ACTION_VIEW, uri).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(intent)
                true
            }.getOrDefault(false)
        }
    }
}
