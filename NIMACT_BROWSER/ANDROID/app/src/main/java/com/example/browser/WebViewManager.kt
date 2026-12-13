package com.example.browser

import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.net.http.SslError
import android.os.Build
import android.os.Message
import android.print.PrintAttributes
import android.print.PrintManager
import android.view.View
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.GeolocationPermissions
import android.webkit.JavascriptInterface
import android.webkit.PermissionRequest
import android.webkit.RenderProcessGoneDetail
import android.webkit.SslErrorHandler
import android.webkit.URLUtil
import android.webkit.ValueCallback
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebStorage
import android.webkit.WebView
import android.webkit.WebViewClient
import com.example.data.db.BrowserExtensionEntity
import com.example.data.db.BrowserSettingsEntity
import java.io.File

interface WebViewEventListener {
    fun onTabMetadataChanged(
        tabId: String,
        url: String? = null,
        title: String? = null,
        isLoading: Boolean? = null,
        progress: Int? = null,
        canGoBack: Boolean? = null,
        canGoForward: Boolean? = null,
        securityState: SecurityState? = null,
        sslIssuer: String? = null,
        sslSubject: String? = null,
        sslValidUntil: String? = null
    )
    fun onPageCommitted(tabId: String, title: String, url: String, isPrivate: Boolean)
    fun onOpenNewTabRequested(url: String, isPrivate: Boolean)
    fun onDownloadRequested(url: String, userAgent: String, contentDisposition: String?, mimeType: String?)
    fun onSslWarning(tabId: String, url: String, errorSummary: String)
    fun onGeolocationPrompt(origin: String, callback: GeolocationPermissions.Callback)
    fun onMediaPermissionPrompt(request: PermissionRequest)
    fun onFileChooserRequested(callback: ValueCallback<Array<Uri>>, params: WebChromeClient.FileChooserParams)
    fun onContextMenuUrl(url: String, isImage: Boolean)
    fun onFindMatchesUpdated(activeIndex: Int, total: Int)
    fun onConsoleLog(level: String, message: String)
    fun onPageSourceCaptured(sourceHtml: String)
    fun onReaderContentExtracted(title: String, bodyText: String)
    fun onCredentialsCaptured(domain: String, originUrl: String, username: String, password: String)
}

class WebViewManager(
    private val context: Context,
    private val listener: WebViewEventListener
) {
    private val webViews = mutableMapOf<String, WebView>()
    private val pendingSslHandlers = mutableMapOf<String, SslErrorHandler>()
    private var currentSettings = BrowserSettingsEntity()
    private var activeExtensions: List<BrowserExtensionEntity> = emptyList()

    companion object {
        private const val DESKTOP_USER_AGENT =
            "Mozilla/5.0 (X11; Linux x86_64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36"
    }

    fun updateSettingsAndExtensions(
        settings: BrowserSettingsEntity,
        extensions: List<BrowserExtensionEntity>
    ) {
        currentSettings = settings
        activeExtensions = extensions.filter { it.enabled }
        webViews.values.forEach { wv ->
            applySettingsToWebView(wv, isDesktop = false, zoomPercent = settings.textZoomPercent)
        }
    }

    fun getOrCreateWebView(tab: BrowserTab): WebView {
        webViews[tab.id]?.let { existing ->
            existing.settings.javaScriptEnabled = currentSettings.javascriptEnabled
            return existing
        }
        val webView = createConfiguredWebView(tab)
        webViews[tab.id] = webView
        if (!SearchEngineHelper.isInternalPage(tab.url)) {
            webView.loadUrl(tab.url)
        }
        return webView
    }

    fun getWebView(tabId: String): WebView? = webViews[tabId]

    fun destroyTabWebView(tabId: String, wasPrivate: Boolean) {
        pendingSslHandlers.remove(tabId)?.cancel()
        webViews.remove(tabId)?.apply {
            stopLoading()
            clearHistory()
            if (wasPrivate) {
                clearCache(true)
                clearFormData()
            }
            destroy()
        }
        if (wasPrivate && webViews.isEmpty()) {
            clearPrivateSessionData()
        }
    }

    fun clearPrivateSessionData() {
        CookieManager.getInstance().removeSessionCookies(null)
        CookieManager.getInstance().flush()
    }

    fun clearAllBrowsingData(clearCookies: Boolean, clearCache: Boolean) {
        webViews.values.forEach { wv ->
            if (clearCache) wv.clearCache(true)
            wv.clearFormData()
        }
        if (clearCookies) {
            CookieManager.getInstance().removeAllCookies(null)
            CookieManager.getInstance().flush()
            WebStorage.getInstance().deleteAllData()
        }
    }

    fun loadUrl(tab: BrowserTab, url: String) {
        val wv = getOrCreateWebView(tab)
        applySettingsToWebView(wv, tab.isDesktopMode, tab.zoomPercent)
        if (!SearchEngineHelper.isInternalPage(url)) {
            wv.loadUrl(url)
        }
    }

    fun toggleDesktopMode(tab: BrowserTab) {
        val wv = webViews[tab.id] ?: return
        applySettingsToWebView(wv, tab.isDesktopMode, tab.zoomPercent)
        if (!SearchEngineHelper.isInternalPage(tab.url)) {
            wv.reload()
        }
    }

    fun setMute(tabId: String, muted: Boolean) {
        val wv = webViews[tabId] ?: return
        val js = """
            document.querySelectorAll('video, audio').forEach(function(m){
                m.muted = $muted;
            });
        """.trimIndent()
        wv.evaluateJavascript(js, null)
    }

    fun updateZoom(tabId: String, zoomPercent: Int) {
        webViews[tabId]?.settings?.textZoom = zoomPercent.coerceIn(50, 200)
    }

    fun findInPage(tabId: String, query: String) {
        val wv = webViews[tabId] ?: return
        if (query.isBlank()) {
            wv.clearMatches()
            listener.onFindMatchesUpdated(0, 0)
        } else {
            wv.findAllAsync(query)
        }
    }

    fun findNext(tabId: String, forward: Boolean) {
        webViews[tabId]?.findNext(forward)
    }

    fun clearFind(tabId: String) {
        webViews[tabId]?.clearMatches()
    }

    fun printPage(tabId: String, title: String) {
        val wv = webViews[tabId] ?: return
        val printManager = context.getSystemService(Context.PRINT_SERVICE) as? PrintManager ?: return
        val jobName = title.ifBlank { "NIMACT_Page" }
        val adapter = wv.createPrintDocumentAdapter(jobName)
        printManager.print(jobName, adapter, PrintAttributes.Builder().build())
    }

    fun saveWebArchive(tabId: String, title: String, onSaved: (String?) -> Unit) {
        val wv = webViews[tabId] ?: return onSaved(null)
        val dir = File(context.filesDir, "saved_pages").apply { if (!exists()) mkdirs() }
        val safe = title.replace(Regex("[^a-zA-Z0-9._-]"), "_").take(40).ifBlank { "page" }
        val file = File(dir, "${safe}_${System.currentTimeMillis()}.mht")
        wv.saveWebArchive(file.absolutePath, false) { savedPath ->
            onSaved(savedPath)
        }
    }

    fun requestPageSource(tabId: String) {
        val wv = webViews[tabId] ?: return
        wv.evaluateJavascript("document.documentElement.outerHTML") { raw ->
            val unescaped = raw?.trim('"')
                ?.replace("\\u003C", "<")
                ?.replace("\\n", "\n")
                ?.replace("\\\"", "\"")
                .orEmpty()
            listener.onPageSourceCaptured(unescaped)
        }
    }

    fun extractReaderMode(tabId: String) {
        val wv = webViews[tabId] ?: return
        val js = """
            (function(){
                var title = document.title || '';
                var article = document.querySelector('article') || document.querySelector('main') || document.body;
                var text = article ? article.innerText : '';
                return JSON.stringify({title: title, body: text});
            })();
        """.trimIndent()
        wv.evaluateJavascript(js) { raw ->
            try {
                val clean = raw.trim().removeSurrounding("\"")
                    .replace("\\\"", "\"")
                    .replace("\\n", "\n")
                    .replace("\\\\", "\\")
                val obj = org.json.JSONObject(clean)
                listener.onReaderContentExtracted(obj.optString("title"), obj.optString("body"))
            } catch (_: Exception) {
                listener.onReaderContentExtracted("Reader Mode", "Unable to extract article text on this page.")
            }
        }
    }

    fun injectAutofill(tabId: String, fullName: String, email: String, phone: String, address: String) {
        val wv = webViews[tabId] ?: return
        val js = """
            (function(){
                function setVal(el, val){
                    if(!el || !val) return;
                    el.value = val;
                    el.dispatchEvent(new Event('input', {bubbles:true}));
                    el.dispatchEvent(new Event('change', {bubbles:true}));
                }
                document.querySelectorAll('input').forEach(function(inp){
                    var hint = ((inp.name||'') + ' ' + (inp.id||'') + ' ' + (inp.autocomplete||'') + ' ' + (inp.type||'')).toLowerCase();
                    if(hint.includes('email')) setVal(inp, ${org.json.JSONObject.quote(email)});
                    else if(hint.includes('tel') || hint.includes('phone')) setVal(inp, ${org.json.JSONObject.quote(phone)});
                    else if(hint.includes('name')) setVal(inp, ${org.json.JSONObject.quote(fullName)});
                    else if(hint.includes('address') || hint.includes('street')) setVal(inp, ${org.json.JSONObject.quote(address)});
                });
            })();
        """.trimIndent()
        wv.evaluateJavascript(js, null)
    }

    fun injectSavedCredentials(tabId: String, username: String, password: String) {
        val wv = webViews[tabId] ?: return
        val js = """
            (function(){
                function setVal(el, val){
                    if(!el || !val) return;
                    el.value = val;
                    el.dispatchEvent(new Event('input', {bubbles:true}));
                    el.dispatchEvent(new Event('change', {bubbles:true}));
                }
                var pwd = document.querySelector('input[type="password"]');
                var usr = document.querySelector('input[type="email"], input[type="text"], input[name*="user"], input[name*="login"]');
                setVal(usr, ${org.json.JSONObject.quote(username)});
                setVal(pwd, ${org.json.JSONObject.quote(password)});
            })();
        """.trimIndent()
        wv.evaluateJavascript(js, null)
    }

    fun cancelSslWarning(tabId: String) {
        pendingSslHandlers.remove(tabId)?.cancel()
    }

    @SuppressLint("SetJavaScriptEnabled")
    private fun createConfiguredWebView(tab: BrowserTab): WebView {
        val webView = WebView(context)
        applySettingsToWebView(webView, tab.isDesktopMode, tab.zoomPercent)

        CookieManager.getInstance().setAcceptCookie(true)
        CookieManager.getInstance().setAcceptThirdPartyCookies(
            webView,
            !currentSettings.blockThirdPartyCookies && !tab.isPrivate
        )

        webView.addJavascriptInterface(object {
            @JavascriptInterface
            fun onFormSubmitCredentials(originUrl: String, username: String, password: String) {
                if (username.isNotBlank() && password.isNotBlank() && !tab.isPrivate) {
                    val host = Uri.parse(originUrl).host ?: return
                    listener.onCredentialsCaptured(host, originUrl, username, password)
                }
            }
        }, "NimactBridge")

        webView.setFindListener { activeOrdinal, numberOfMatches, isDone ->
            if (isDone) {
                listener.onFindMatchesUpdated(
                    if (numberOfMatches > 0) activeOrdinal + 1 else 0,
                    numberOfMatches
                )
            }
        }

        webView.setDownloadListener { url, userAgent, contentDisposition, mimeType, _ ->
            listener.onDownloadRequested(url, userAgent, contentDisposition, mimeType)
        }

        webView.setOnLongClickListener { view ->
            val result = (view as WebView).hitTestResult
            val extra = result.extra
            if (!extra.isNullOrBlank()) {
                when (result.type) {
                    WebView.HitTestResult.SRC_ANCHOR_TYPE,
                    WebView.HitTestResult.SRC_IMAGE_ANCHOR_TYPE -> {
                        listener.onContextMenuUrl(extra, isImage = false)
                        true
                    }
                    WebView.HitTestResult.IMAGE_TYPE -> {
                        listener.onContextMenuUrl(extra, isImage = true)
                        true
                    }
                    else -> false
                }
            } else false
        }

        webView.webViewClient = object : WebViewClient() {
            override fun shouldOverrideUrlLoading(
                view: WebView?,
                request: WebResourceRequest?
            ): Boolean {
                val url = request?.url?.toString() ?: return false
                if (url.startsWith("http://") || url.startsWith("https://")) {
                    if (currentSettings.httpsOnlyMode && url.startsWith("http://")) {
                        val upgraded = "https://" + url.removePrefix("http://")
                        view?.loadUrl(upgraded)
                        return true
                    }
                    return false
                }
                // Handle tel:, mailto:, intent:// external app links safely
                return try {
                    val intent = if (url.startsWith("intent://")) {
                        Intent.parseUri(url, Intent.URI_INTENT_SCHEME)
                    } else {
                        Intent(Intent.ACTION_VIEW, Uri.parse(url))
                    }
                    intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    context.startActivity(intent)
                    true
                } catch (_: Exception) {
                    true
                }
            }

            override fun onPageStarted(view: WebView?, url: String?, favicon: android.graphics.Bitmap?) {
                val safeUrl = url ?: return
                val secState = when {
                    safeUrl.startsWith("https://") -> SecurityState.SECURE_HTTPS
                    safeUrl.startsWith("http://") -> SecurityState.INSECURE_HTTP
                    else -> SecurityState.INTERNAL
                }
                listener.onTabMetadataChanged(
                    tabId = tab.id,
                    url = safeUrl,
                    isLoading = true,
                    progress = 10,
                    canGoBack = view?.canGoBack() ?: false,
                    canGoForward = view?.canGoForward() ?: false,
                    securityState = secState
                )
            }

            override fun onPageFinished(view: WebView?, url: String?) {
                val safeUrl = url ?: return
                val title = view?.title?.ifBlank { safeUrl } ?: safeUrl
                val cert = view?.certificate
                val secState = when {
                    cert != null && safeUrl.startsWith("https://") -> SecurityState.SECURE_HTTPS
                    safeUrl.startsWith("https://") -> SecurityState.SECURE_HTTPS
                    safeUrl.startsWith("http://") -> SecurityState.INSECURE_HTTP
                    else -> SecurityState.INTERNAL
                }
                listener.onTabMetadataChanged(
                    tabId = tab.id,
                    url = safeUrl,
                    title = title,
                    isLoading = false,
                    progress = 100,
                    canGoBack = view?.canGoBack() ?: false,
                    canGoForward = view?.canGoForward() ?: false,
                    securityState = secState,
                    sslIssuer = cert?.issuedBy?.dName ?: "",
                    sslSubject = cert?.issuedTo?.dName ?: "",
                    sslValidUntil = cert?.validNotAfterDate?.toString() ?: ""
                )
                listener.onPageCommitted(tab.id, title, safeUrl, tab.isPrivate)

                // Inject enabled WebView content-script extensions & credential capture hook
                if (view != null && currentSettings.javascriptEnabled) {
                    activeExtensions.forEach { ext ->
                        if (ext.matchPattern == "*" || safeUrl.contains(ext.matchPattern, ignoreCase = true)) {
                            view.evaluateJavascript(ext.jsPayload, null)
                        }
                    }
                    if (currentSettings.offerToSavePasswords && !tab.isPrivate) {
                        val hook = """
                            (function(){
                                if(window.__nimactPwdHooked) return;
                                window.__nimactPwdHooked = true;
                                document.addEventListener('submit', function(e){
                                    var form = e.target;
                                    if(!form || !form.querySelector) return;
                                    var pwd = form.querySelector('input[type="password"]');
                                    if(!pwd || !pwd.value) return;
                                    var usr = form.querySelector('input[type="email"], input[type="text"], input[name*="user"], input[name*="login"]');
                                    if(usr && usr.value && window.NimactBridge){
                                        window.NimactBridge.onFormSubmitCredentials(location.href, usr.value, pwd.value);
                                    }
                                }, true);
                            })();
                        """.trimIndent()
                        view.evaluateJavascript(hook, null)
                    }
                }
            }

            override fun onReceivedSslError(
                view: WebView?,
                handler: SslErrorHandler?,
                error: SslError?
            ) {
                // NEVER silently bypass SSL certificate errors. Cancel and warn user.
                handler?.let { pendingSslHandlers[tab.id] = it }
                handler?.cancel()
                pendingSslHandlers.remove(tab.id)
                listener.onTabMetadataChanged(
                    tabId = tab.id,
                    securityState = SecurityState.CERT_WARNING
                )
                listener.onSslWarning(
                    tab.id,
                    error?.url ?: view?.url.orEmpty(),
                    "SSL certificate validation failed (code ${error?.primaryError ?: -1}). Connection blocked to protect your privacy."
                )
            }

            override fun onRenderProcessGone(
                view: WebView?,
                detail: RenderProcessGoneDetail?
            ): Boolean {
                // Recover gracefully if Chromium renderer exits (e.g. GPU/rendernode fallback on emulators)
                webViews.remove(tab.id)
                (view?.parent as? ViewGroup)?.removeView(view)
                view?.destroy()
                listener.onTabMetadataChanged(tabId = tab.id, isLoading = false, progress = 100)
                return true
            }
        }

        webView.webChromeClient = object : WebChromeClient() {
            override fun onProgressChanged(view: WebView?, newProgress: Int) {
                listener.onTabMetadataChanged(
                    tabId = tab.id,
                    progress = newProgress,
                    isLoading = newProgress < 100
                )
            }

            override fun onReceivedTitle(view: WebView?, title: String?) {
                if (!title.isNullOrBlank()) {
                    listener.onTabMetadataChanged(tabId = tab.id, title = title)
                }
            }

            override fun onCreateWindow(
                view: WebView?,
                isDialog: Boolean,
                isUserGesture: Boolean,
                resultMsg: Message?
            ): Boolean {
                if (currentSettings.blockPopups && !isUserGesture) {
                    return false
                }
                val href = view?.hitTestResult?.extra
                if (!href.isNullOrBlank() && URLUtil.isNetworkUrl(href)) {
                    listener.onOpenNewTabRequested(href, tab.isPrivate)
                    return true
                }
                return false
            }

            override fun onGeolocationPermissionsShowPrompt(
                origin: String?,
                callback: GeolocationPermissions.Callback?
            ) {
                if (origin != null && callback != null) {
                    listener.onGeolocationPrompt(origin, callback)
                }
            }

            override fun onPermissionRequest(request: PermissionRequest?) {
                if (request != null) {
                    listener.onMediaPermissionPrompt(request)
                }
            }

            override fun onShowFileChooser(
                webView: WebView?,
                filePathCallback: ValueCallback<Array<Uri>>?,
                fileChooserParams: FileChooserParams?
            ): Boolean {
                if (filePathCallback != null && fileChooserParams != null) {
                    listener.onFileChooserRequested(filePathCallback, fileChooserParams)
                    return true
                }
                return false
            }

            override fun onConsoleMessage(consoleMessage: android.webkit.ConsoleMessage?): Boolean {
                consoleMessage?.let {
                    listener.onConsoleLog(it.messageLevel().name, "${it.sourceId()}:${it.lineNumber()} — ${it.message()}")
                }
                return super.onConsoleMessage(consoleMessage)
            }
        }

        return webView
    }

    @SuppressLint("SetJavaScriptEnabled")
    private fun applySettingsToWebView(wv: WebView, isDesktop: Boolean, zoomPercent: Int) {
        wv.setLayerType(
            if (currentSettings.hardwareAcceleration) View.LAYER_TYPE_NONE else View.LAYER_TYPE_SOFTWARE,
            null
        )
        val s = wv.settings
        s.javaScriptEnabled = currentSettings.javascriptEnabled
        s.domStorageEnabled = true
        s.databaseEnabled = true
        s.setSupportZoom(true)
        s.builtInZoomControls = true
        s.displayZoomControls = false
        s.useWideViewPort = isDesktop || currentSettings.desktopModeDefault
        s.loadWithOverviewMode = true
        s.javaScriptCanOpenWindowsAutomatically = !currentSettings.blockPopups
        s.setSupportMultipleWindows(true)
        s.mediaPlaybackRequiresUserGesture = false
        s.allowFileAccess = false
        s.allowContentAccess = true
        s.textZoom = zoomPercent.coerceIn(50, 200)
        s.mixedContentMode = if (currentSettings.httpsOnlyMode) {
            WebSettings.MIXED_CONTENT_NEVER_ALLOW
        } else {
            WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            s.safeBrowsingEnabled = currentSettings.safeBrowsingEnabled
        }
        s.userAgentString = if (isDesktop || currentSettings.desktopModeDefault) {
            DESKTOP_USER_AGENT
        } else {
            WebSettings.getDefaultUserAgent(context)
        }
    }
}
