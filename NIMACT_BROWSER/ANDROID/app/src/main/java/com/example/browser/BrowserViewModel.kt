package com.example.browser

import android.app.Application
import android.content.Intent
import android.net.Uri
import android.webkit.GeolocationPermissions
import android.webkit.PermissionRequest
import android.webkit.ValueCallback
import android.webkit.WebChromeClient
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.NimactApplication
import com.example.data.NimactRepository
import com.example.data.db.AutofillProfileEntity
import com.example.data.db.BookmarkEntity
import com.example.data.db.BookmarkFolderEntity
import com.example.data.db.BrowserExtensionEntity
import com.example.data.db.BrowserSettingsEntity
import com.example.data.db.DownloadEntity
import com.example.data.db.HistoryEntity
import com.example.data.db.HomepageShortcutEntity
import com.example.data.db.PasswordEntity
import com.example.data.db.RecentlyClosedTabEntity
import com.example.data.db.SavedTabEntity
import com.example.data.db.SitePermissionEntity
import com.example.data.db.TabGroupEntity
import com.example.security.CryptoVault
import com.example.sync.SyncClient
import com.example.sync.SyncResult
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.UUID

sealed class BrowserEvent {
    data class ShowMessage(val text: String) : BrowserEvent()
    data class ShareText(val title: String, val text: String) : BrowserEvent()
    data class LaunchFileChooser(
        val callback: ValueCallback<Array<Uri>>,
        val params: WebChromeClient.FileChooserParams
    ) : BrowserEvent()
    data class ExportBookmarksHtml(val htmlContent: String) : BrowserEvent()
}

data class ContextMenuTarget(
    val url: String,
    val isImage: Boolean
)

data class ReaderModeContent(
    val title: String,
    val body: String
)

class BrowserViewModel(application: Application) : AndroidViewModel(application), WebViewEventListener {
    private val app = application as NimactApplication
    val repository: NimactRepository = app.repository
    val downloadManager = BrowserDownloadManager(application, repository)
    val syncClient = SyncClient(repository)
    val webViewManager = WebViewManager(application, this)

    private val _events = MutableSharedFlow<BrowserEvent>()
    val events = _events.asSharedFlow()

    private val _tabs = MutableStateFlow<List<BrowserTab>>(listOf(BrowserTab()))
    val tabs: StateFlow<List<BrowserTab>> = _tabs.asStateFlow()

    private val _activeTabId = MutableStateFlow(_tabs.value.first().id)
    val activeTabId: StateFlow<String> = _activeTabId.asStateFlow()

    val activeTab: StateFlow<BrowserTab> = combine(_tabs, _activeTabId) { list, id ->
        list.find { it.id == id } ?: list.firstOrNull() ?: BrowserTab()
    }.stateIn(viewModelScope, SharingStarted.Eagerly, BrowserTab())

    val settings: StateFlow<BrowserSettingsEntity> = repository.settings
        .stateIn(viewModelScope, SharingStarted.Eagerly, BrowserSettingsEntity())

    val bookmarks: StateFlow<List<BookmarkEntity>> = repository.bookmarks
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val bookmarkFolders: StateFlow<List<BookmarkFolderEntity>> = repository.bookmarkFolders
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val history: StateFlow<List<HistoryEntity>> = repository.history
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val frequentSites: StateFlow<List<HistoryEntity>> = repository.frequentSites
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val downloads: StateFlow<List<DownloadEntity>> = repository.downloads
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val tabGroups: StateFlow<List<TabGroupEntity>> = repository.tabGroups
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val recentlyClosedTabs: StateFlow<List<RecentlyClosedTabEntity>> = repository.recentlyClosedTabs
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val passwords: StateFlow<List<PasswordEntity>> = repository.passwords
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val autofillProfiles: StateFlow<List<AutofillProfileEntity>> = repository.autofillProfiles
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val sitePermissions: StateFlow<List<SitePermissionEntity>> = repository.sitePermissions
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val shortcuts: StateFlow<List<HomepageShortcutEntity>> = repository.shortcuts
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val extensions: StateFlow<List<BrowserExtensionEntity>> = repository.extensions
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _searchSuggestions = MutableStateFlow<List<String>>(emptyList())
    val searchSuggestions: StateFlow<List<String>> = _searchSuggestions.asStateFlow()

    private val _historySuggestions = MutableStateFlow<List<HistoryEntity>>(emptyList())
    val historySuggestions: StateFlow<List<HistoryEntity>> = _historySuggestions.asStateFlow()

    private val _weather = MutableStateFlow<WeatherSnapshot?>(null)
    val weather: StateFlow<WeatherSnapshot?> = _weather.asStateFlow()

    private val _isFullScreen = MutableStateFlow(false)
    val isFullScreen: StateFlow<Boolean> = _isFullScreen.asStateFlow()

    private val _findInPageState = MutableStateFlow(FindInPageState())
    val findInPageState: StateFlow<FindInPageState> = _findInPageState.asStateFlow()

    private val _pendingSslWarning = MutableStateFlow<PendingSslWarning?>(null)
    val pendingSslWarning: StateFlow<PendingSslWarning?> = _pendingSslWarning.asStateFlow()

    private val _pendingPasswordSave = MutableStateFlow<PendingPasswordSavePrompt?>(null)
    val pendingPasswordSave: StateFlow<PendingPasswordSavePrompt?> = _pendingPasswordSave.asStateFlow()

    private val _pendingSitePermission = MutableStateFlow<PendingSitePermissionPrompt?>(null)
    val pendingSitePermission: StateFlow<PendingSitePermissionPrompt?> = _pendingSitePermission.asStateFlow()

    private val _contextMenuTarget = MutableStateFlow<ContextMenuTarget?>(null)
    val contextMenuTarget: StateFlow<ContextMenuTarget?> = _contextMenuTarget.asStateFlow()

    private val _consoleLogs = MutableStateFlow<List<String>>(emptyList())
    val consoleLogs: StateFlow<List<String>> = _consoleLogs.asStateFlow()

    private val _pageSourceModal = MutableStateFlow<String?>(null)
    val pageSourceModal: StateFlow<String?> = _pageSourceModal.asStateFlow()

    private val _readerModeContent = MutableStateFlow<ReaderModeContent?>(null)
    val readerModeContent: StateFlow<ReaderModeContent?> = _readerModeContent.asStateFlow()

    private val _isVaultUnlocked = MutableStateFlow(false)
    val isVaultUnlocked: StateFlow<Boolean> = _isVaultUnlocked.asStateFlow()

    private val _matchingPasswordsForTab = MutableStateFlow<List<Pair<PasswordEntity, String>>>(emptyList())
    val matchingPasswordsForTab: StateFlow<List<Pair<PasswordEntity, String>>> = _matchingPasswordsForTab.asStateFlow()

    private val _syncStatusMessage = MutableStateFlow<String?>(null)
    val syncStatusMessage: StateFlow<String?> = _syncStatusMessage.asStateFlow()

    init {
        viewModelScope.launch {
            repository.ensureDefaultsSeeded()
            restoreSessionOrStartup()
            refreshWeather()
        }
        viewModelScope.launch {
            combine(settings, extensions) { s, exts -> s to exts }.collect { (s, exts) ->
                webViewManager.updateSettingsAndExtensions(s, exts)
                if (!s.masterLockEnabled) _isVaultUnlocked.value = true
            }
        }
    }

    private suspend fun restoreSessionOrStartup() {
        val currentSettings = repository.getSettingsOnce()
        when (currentSettings.startupMode) {
            "restore_session" -> {
                val saved = repository.getSavedTabsOnce()
                if (saved.isNotEmpty()) {
                    val restored = saved.map {
                        BrowserTab(
                            id = it.tabId,
                            title = it.title,
                            url = it.url,
                            isPinned = it.isPinned,
                            isMuted = it.isMuted,
                            isDesktopMode = it.isDesktopMode,
                            groupId = it.groupId
                        )
                    }
                    _tabs.value = restored
                    _activeTabId.value = saved.firstOrNull { it.isActive }?.tabId ?: restored.first().id
                }
            }
            "custom_url" -> {
                val url = SearchEngineHelper.resolveInputToUrl(
                    currentSettings.startupCustomUrl,
                    currentSettings.defaultSearchEngine,
                    currentSettings.customSearchUrl
                )
                val tab = BrowserTab(title = "Home", url = url)
                _tabs.value = listOf(tab)
                _activeTabId.value = tab.id
            }
            else -> {
                val tab = BrowserTab()
                _tabs.value = listOf(tab)
                _activeTabId.value = tab.id
            }
        }
    }

    fun refreshWeather() {
        viewModelScope.launch {
            if (settings.value.showWeatherWidget) {
                _weather.value = SearchEngineHelper.fetchWeather()
            }
        }
    }

    private fun persistTabsSnapshot() {
        viewModelScope.launch {
            val activeId = _activeTabId.value
            val publicTabs = _tabs.value.filter { !it.isPrivate }.mapIndexed { index, tab ->
                SavedTabEntity(
                    tabId = tab.id,
                    title = tab.title,
                    url = tab.url,
                    groupId = tab.groupId,
                    isPinned = tab.isPinned,
                    isMuted = tab.isMuted,
                    isDesktopMode = tab.isDesktopMode,
                    position = index,
                    isActive = tab.id == activeId
                )
            }
            repository.saveTabsSnapshot(publicTabs)
        }
    }

    fun handleExternalUrl(url: String) {
        if (url.startsWith("http://") || url.startsWith("https://")) {
            openNewTab(url = url, isPrivate = false)
        }
    }

    fun navigateActiveTab(rawInput: String) {
        val currentSettings = settings.value
        val resolved = SearchEngineHelper.resolveInputToUrl(
            rawInput,
            currentSettings.defaultSearchEngine,
            currentSettings.customSearchUrl
        )
        val tab = activeTab.value
        _tabs.update { list ->
            list.map {
                if (it.id == tab.id) it.copy(
                    url = resolved,
                    title = if (SearchEngineHelper.isInternalPage(resolved)) "New Tab" else resolved,
                    isReaderMode = false,
                    securityState = when {
                        resolved.startsWith("https://") -> SecurityState.SECURE_HTTPS
                        resolved.startsWith("http://") -> SecurityState.INSECURE_HTTP
                        else -> SecurityState.INTERNAL
                    }
                ) else it
            }
        }
        if (!SearchEngineHelper.isInternalPage(resolved)) {
            webViewManager.loadUrl(tab.copy(url = resolved), resolved)
        }
        _searchSuggestions.value = emptyList()
        _historySuggestions.value = emptyList()
        persistTabsSnapshot()
    }

    fun updateOmniboxSuggestions(query: String) {
        viewModelScope.launch {
            if (query.isBlank()) {
                _searchSuggestions.value = emptyList()
                _historySuggestions.value = emptyList()
                return@launch
            }
            _historySuggestions.value = repository.searchHistorySuggestions(query)
            if (settings.value.searchSuggestionsEnabled) {
                _searchSuggestions.value = SearchEngineHelper.fetchLiveSuggestions(query)
            } else {
                _searchSuggestions.value = emptyList()
            }
        }
    }

    fun openNewTab(
        url: String = SearchEngineHelper.HOMEPAGE_URL,
        isPrivate: Boolean = false,
        groupId: String? = null
    ) {
        val targetUrl = if (isPrivate && url == SearchEngineHelper.HOMEPAGE_URL) {
            SearchEngineHelper.PRIVATE_HOME_URL
        } else url
        val newTab = BrowserTab(
            title = if (isPrivate) "Private Tab" else "New Tab",
            url = targetUrl,
            isPrivate = isPrivate,
            groupId = groupId
        )
        _tabs.update { it + newTab }
        _activeTabId.value = newTab.id
        if (!SearchEngineHelper.isInternalPage(targetUrl)) {
            webViewManager.loadUrl(newTab, targetUrl)
        }
        persistTabsSnapshot()
    }

    fun selectTab(tabId: String) {
        _activeTabId.value = tabId
        _readerModeContent.value = null
        val tab = _tabs.value.find { it.id == tabId }
        if (tab != null && !SearchEngineHelper.isInternalPage(tab.url)) {
            checkMatchingPasswords(tab.url)
        } else {
            _matchingPasswordsForTab.value = emptyList()
        }
        persistTabsSnapshot()
    }

    fun closeTab(tabId: String) {
        val closing = _tabs.value.find { it.id == tabId } ?: return
        if (!closing.isPrivate && !SearchEngineHelper.isInternalPage(closing.url)) {
            viewModelScope.launch {
                repository.pushRecentlyClosed(closing.title, closing.url)
            }
        }
        webViewManager.destroyTabWebView(tabId, closing.isPrivate)
        val remaining = _tabs.value.filterNot { it.id == tabId }
        if (remaining.isEmpty()) {
            val replacement = BrowserTab(isPrivate = false)
            _tabs.value = listOf(replacement)
            _activeTabId.value = replacement.id
        } else {
            _tabs.value = remaining
            if (_activeTabId.value == tabId) {
                _activeTabId.value = remaining.last().id
            }
        }
        persistTabsSnapshot()
    }

    fun duplicateTab(tabId: String) {
        val src = _tabs.value.find { it.id == tabId } ?: return
        openNewTab(url = src.url, isPrivate = src.isPrivate, groupId = src.groupId)
    }

    fun reopenLastClosedTab() {
        val recent = recentlyClosedTabs.value.firstOrNull() ?: return
        viewModelScope.launch {
            repository.removeRecentlyClosed(recent.id)
        }
        openNewTab(url = recent.url, isPrivate = false)
    }

    fun restoreClosedTab(item: RecentlyClosedTabEntity) {
        viewModelScope.launch { repository.removeRecentlyClosed(item.id) }
        openNewTab(url = item.url, isPrivate = false)
    }

    fun togglePinTab(tabId: String) {
        _tabs.update { list ->
            list.map { if (it.id == tabId) it.copy(isPinned = !it.isPinned) else it }
                .sortedByDescending { it.isPinned }
        }
        persistTabsSnapshot()
    }

    fun toggleMuteTab(tabId: String) {
        _tabs.update { list ->
            list.map {
                if (it.id == tabId) {
                    val muted = !it.isMuted
                    webViewManager.setMute(tabId, muted)
                    it.copy(isMuted = muted)
                } else it
            }
        }
        persistTabsSnapshot()
    }

    fun moveTab(fromIndex: Int, toIndex: Int) {
        _tabs.update { current ->
            if (fromIndex !in current.indices || toIndex !in current.indices) return@update current
            current.toMutableList().apply {
                val item = removeAt(fromIndex)
                add(toIndex, item)
            }
        }
        persistTabsSnapshot()
    }

    fun createTabGroupAndAssign(tabId: String, groupName: String, colorHex: Long) {
        val groupId = UUID.randomUUID().toString()
        viewModelScope.launch {
            repository.saveTabGroup(TabGroupEntity(id = groupId, name = groupName, colorHex = colorHex))
        }
        _tabs.update { list ->
            list.map { if (it.id == tabId) it.copy(groupId = groupId) else it }
        }
        persistTabsSnapshot()
    }

    fun assignTabToGroup(tabId: String, groupId: String?) {
        _tabs.update { list ->
            list.map { if (it.id == tabId) it.copy(groupId = groupId) else it }
        }
        persistTabsSnapshot()
    }

    fun closeAllPrivateTabs() {
        val privateTabs = _tabs.value.filter { it.isPrivate }
        privateTabs.forEach { webViewManager.destroyTabWebView(it.id, wasPrivate = true) }
        webViewManager.clearPrivateSessionData()
        val remaining = _tabs.value.filterNot { it.isPrivate }
        if (remaining.isEmpty()) {
            val fresh = BrowserTab()
            _tabs.value = listOf(fresh)
            _activeTabId.value = fresh.id
        } else {
            _tabs.value = remaining
            if (privateTabs.any { it.id == _activeTabId.value }) {
                _activeTabId.value = remaining.last().id
            }
        }
        emitMessage("Private session cleared")
    }

    // Navigation controls
    fun goBack(): Boolean {
        val tab = activeTab.value
        val wv = webViewManager.getWebView(tab.id)
        if (!SearchEngineHelper.isInternalPage(tab.url) && wv != null && wv.canGoBack()) {
            wv.goBack()
            return true
        }
        if (!SearchEngineHelper.isInternalPage(tab.url)) {
            navigateActiveTab(
                if (tab.isPrivate) SearchEngineHelper.PRIVATE_HOME_URL else SearchEngineHelper.HOMEPAGE_URL
            )
            return true
        }
        return false
    }

    fun goForward() {
        val tab = activeTab.value
        webViewManager.getWebView(tab.id)?.let { if (it.canGoForward()) it.goForward() }
    }

    fun reloadOrStop() {
        val tab = activeTab.value
        val wv = webViewManager.getWebView(tab.id) ?: return
        if (tab.isLoading) wv.stopLoading() else wv.reload()
    }

    fun goHome() {
        val tab = activeTab.value
        navigateActiveTab(
            if (tab.isPrivate) SearchEngineHelper.PRIVATE_HOME_URL else SearchEngineHelper.HOMEPAGE_URL
        )
    }

    fun toggleDesktopMode() {
        val tab = activeTab.value
        val updated = tab.copy(isDesktopMode = !tab.isDesktopMode)
        _tabs.update { list -> list.map { if (it.id == tab.id) updated else it } }
        webViewManager.toggleDesktopMode(updated)
        persistTabsSnapshot()
    }

    fun changeZoom(delta: Int) {
        val tab = activeTab.value
        val nextZoom = (tab.zoomPercent + delta).coerceIn(50, 200)
        _tabs.update { list -> list.map { if (it.id == tab.id) it.copy(zoomPercent = nextZoom) else it } }
        webViewManager.updateZoom(tab.id, nextZoom)
    }

    fun toggleFullScreen() {
        _isFullScreen.value = !_isFullScreen.value
    }

    fun toggleReaderMode() {
        val tab = activeTab.value
        if (SearchEngineHelper.isInternalPage(tab.url)) return
        if (_readerModeContent.value != null) {
            _readerModeContent.value = null
        } else {
            webViewManager.extractReaderMode(tab.id)
        }
    }

    fun dismissReaderMode() {
        _readerModeContent.value = null
    }

    fun translateCurrentPage() {
        val tab = activeTab.value
        if (SearchEngineHelper.isInternalPage(tab.url)) return
        val lang = settings.value.preferredLanguage.substringBefore("-").ifBlank { "en" }
        val translateUrl = "https://translate.google.com/translate?sl=auto&tl=$lang&u=${Uri.encode(tab.url)}"
        navigateActiveTab(translateUrl)
    }

    fun printCurrentPage() {
        val tab = activeTab.value
        if (SearchEngineHelper.isInternalPage(tab.url)) return
        webViewManager.printPage(tab.id, tab.title)
    }

    fun saveCurrentWebpage() {
        val tab = activeTab.value
        if (SearchEngineHelper.isInternalPage(tab.url)) return
        webViewManager.saveWebArchive(tab.id, tab.title) { path ->
            emitMessage(if (path != null) "Saved webpage archive" else "Failed to save webpage")
        }
    }

    fun shareCurrentUrl() {
        val tab = activeTab.value
        if (SearchEngineHelper.isInternalPage(tab.url)) return
        viewModelScope.launch {
            _events.emit(BrowserEvent.ShareText(tab.title, tab.url))
        }
    }

    // Find in Page
    fun openFindInPage() {
        _findInPageState.value = FindInPageState(isActive = true)
    }

    fun updateFindQuery(query: String) {
        _findInPageState.update { it.copy(query = query) }
        webViewManager.findInPage(activeTab.value.id, query)
    }

    fun findNext(forward: Boolean) {
        webViewManager.findNext(activeTab.value.id, forward)
    }

    fun closeFindInPage() {
        webViewManager.clearFind(activeTab.value.id)
        _findInPageState.value = FindInPageState()
    }

    // Bookmarks
    fun toggleCurrentBookmark() {
        val tab = activeTab.value
        if (SearchEngineHelper.isInternalPage(tab.url)) return
        viewModelScope.launch {
            val added = repository.toggleBookmark(tab.title, tab.url)
            emitMessage(if (added) "Bookmark saved" else "Bookmark removed")
        }
    }

    fun exportBookmarks() {
        viewModelScope.launch {
            val html = repository.exportBookmarksHtml()
            _events.emit(BrowserEvent.ExportBookmarksHtml(html))
        }
    }

    fun importBookmarks(html: String) {
        viewModelScope.launch {
            val count = repository.importBookmarksHtml(html)
            emitMessage("Imported $count bookmarks")
        }
    }

    // Passwords & Autofill
    private fun checkMatchingPasswords(url: String) {
        val host = Uri.parse(url).host ?: return
        viewModelScope.launch {
            _matchingPasswordsForTab.value = repository.findDecryptedPasswordsForDomain(host)
        }
    }

    fun autofillPasswordOnActiveTab(username: String, rawPassword: String) {
        webViewManager.injectSavedCredentials(activeTab.value.id, username, rawPassword)
    }

    fun autofillProfileOnActiveTab(profile: AutofillProfileEntity) {
        val fullAddress = listOf(profile.streetAddress, profile.city, profile.postalCode, profile.country)
            .filter { it.isNotBlank() }
            .joinToString(", ")
        webViewManager.injectAutofill(
            activeTab.value.id,
            profile.fullName,
            profile.email,
            profile.phone,
            fullAddress
        )
        emitMessage("Autofilled profile ${profile.label}")
    }

    fun confirmSavePassword(save: Boolean) {
        val pending = _pendingPasswordSave.value ?: return
        _pendingPasswordSave.value = null
        if (save) {
            viewModelScope.launch {
                repository.savePassword(pending.domain, pending.originUrl, pending.username, pending.password)
                emitMessage("Password encrypted and saved to Keystore vault")
            }
        }
    }

    fun setMasterPassphrase(passphrase: String) {
        viewModelScope.launch {
            val salt = CryptoVault.generateSaltBase64()
            val hash = CryptoVault.hashMasterPassphrase(passphrase, salt)
            repository.updateSettings {
                it.copy(masterLockEnabled = true, masterPasswordSalt = salt, masterPasswordHash = hash)
            }
            _isVaultUnlocked.value = true
            emitMessage("Master password enabled")
        }
    }

    fun disableMasterPassphrase() {
        viewModelScope.launch {
            repository.updateSettings {
                it.copy(masterLockEnabled = false, masterPasswordSalt = "", masterPasswordHash = "")
            }
            _isVaultUnlocked.value = true
        }
    }

    fun unlockVault(passphrase: String): Boolean {
        val s = settings.value
        val ok = CryptoVault.verifyMasterPassphrase(passphrase, s.masterPasswordSalt, s.masterPasswordHash)
        if (ok) _isVaultUnlocked.value = true
        return ok
    }

    // Clear browsing data
    fun clearBrowsingData(history: Boolean, cookies: Boolean, cache: Boolean, downloads: Boolean) {
        viewModelScope.launch {
            if (history) repository.clearHistory()
            if (downloads) repository.clearDownloads()
            webViewManager.clearAllBrowsingData(clearCookies = cookies, clearCache = cache)
            emitMessage("Selected browsing data cleared")
        }
    }

    // Context menu actions
    fun dismissContextMenu() {
        _contextMenuTarget.value = null
    }

    fun downloadImageFromContext(url: String) {
        _contextMenuTarget.value = null
        downloadManager.enqueueDownload(
            url = url,
            userAgent = "NIMACT-Browser/1.0",
            contentDisposition = null,
            mimeType = "image/jpeg",
            notificationsEnabled = settings.value.downloadNotificationsEnabled
        )
        emitMessage("Downloading image...")
    }

    fun requestViewPageSource() {
        webViewManager.requestPageSource(activeTab.value.id)
    }

    fun dismissPageSource() {
        _pageSourceModal.value = null
    }

    fun dismissSslWarning() {
        _pendingSslWarning.value?.let { webViewManager.cancelSslWarning(it.tabId) }
        _pendingSslWarning.value = null
        goBack()
    }

    fun dismissSitePermissionPrompt() {
        _pendingSitePermission.value = null
    }

    fun syncAccountAuth(serverUrl: String, email: String, password: String, isRegister: Boolean) {
        viewModelScope.launch {
            val res = syncClient.authenticate(serverUrl, email, password, isRegister)
            _syncStatusMessage.value = res.fold(
                onSuccess = { "Signed in to NIMACT Sync server." },
                onFailure = { it.localizedMessage ?: "Authentication error" }
            )
        }
    }

    fun runManualSync(e2ePassphrase: String) {
        viewModelScope.launch {
            val result: SyncResult = syncClient.syncNow(e2ePassphrase)
            _syncStatusMessage.value = result.message
        }
    }

    fun addShortcut(title: String, url: String) {
        viewModelScope.launch { repository.addShortcut(title, url) }
    }

    fun deleteShortcut(id: Long) {
        viewModelScope.launch { repository.deleteShortcut(id) }
    }

    fun emitMessage(text: String) {
        viewModelScope.launch { _events.emit(BrowserEvent.ShowMessage(text)) }
    }

    // WebViewEventListener callbacks
    override fun onTabMetadataChanged(
        tabId: String,
        url: String?,
        title: String?,
        isLoading: Boolean?,
        progress: Int?,
        canGoBack: Boolean?,
        canGoForward: Boolean?,
        securityState: SecurityState?,
        sslIssuer: String?,
        sslSubject: String?,
        sslValidUntil: String?
    ) {
        _tabs.update { list ->
            list.map { tab ->
                if (tab.id != tabId) tab
                else tab.copy(
                    url = url ?: tab.url,
                    title = title ?: tab.title,
                    isLoading = isLoading ?: tab.isLoading,
                    progress = progress ?: tab.progress,
                    canGoBack = canGoBack ?: tab.canGoBack,
                    canGoForward = canGoForward ?: tab.canGoForward,
                    securityState = securityState ?: tab.securityState,
                    sslIssuer = sslIssuer ?: tab.sslIssuer,
                    sslSubject = sslSubject ?: tab.sslSubject,
                    sslValidUntil = sslValidUntil ?: tab.sslValidUntil
                )
            }
        }
    }

    override fun onPageCommitted(tabId: String, title: String, url: String, isPrivate: Boolean) {
        if (!isPrivate && !SearchEngineHelper.isInternalPage(url)) {
            viewModelScope.launch { repository.recordVisit(title, url) }
        }
        if (tabId == _activeTabId.value) {
            checkMatchingPasswords(url)
        }
        persistTabsSnapshot()
    }

    override fun onOpenNewTabRequested(url: String, isPrivate: Boolean) {
        openNewTab(url = url, isPrivate = isPrivate)
    }

    override fun onDownloadRequested(
        url: String,
        userAgent: String,
        contentDisposition: String?,
        mimeType: String?
    ) {
        downloadManager.enqueueDownload(
            url = url,
            userAgent = userAgent,
            contentDisposition = contentDisposition,
            mimeType = mimeType,
            notificationsEnabled = settings.value.downloadNotificationsEnabled
        )
        emitMessage("Download started")
    }

    override fun onSslWarning(tabId: String, url: String, errorSummary: String) {
        _pendingSslWarning.value = PendingSslWarning(tabId, url, errorSummary)
    }

    override fun onGeolocationPrompt(origin: String, callback: GeolocationPermissions.Callback) {
        viewModelScope.launch {
            val saved = repository.getSitePermission(origin)
            if (saved?.locationAllowed == true) {
                callback.invoke(origin, true, false)
            } else {
                _pendingSitePermission.value = PendingSitePermissionPrompt(
                    origin = origin,
                    permissionType = "location",
                    onGrant = {
                        viewModelScope.launch {
                            val current = repository.getSitePermission(origin) ?: SitePermissionEntity(origin = origin)
                            repository.saveSitePermission(current.copy(locationAllowed = true))
                        }
                        callback.invoke(origin, true, false)
                        _pendingSitePermission.value = null
                    },
                    onDeny = {
                        callback.invoke(origin, false, false)
                        _pendingSitePermission.value = null
                    }
                )
            }
        }
    }

    override fun onMediaPermissionPrompt(request: PermissionRequest) {
        val origin = request.origin?.toString() ?: "Unknown site"
        _pendingSitePermission.value = PendingSitePermissionPrompt(
            origin = origin,
            permissionType = "camera_mic",
            onGrant = {
                request.grant(request.resources)
                _pendingSitePermission.value = null
            },
            onDeny = {
                request.deny()
                _pendingSitePermission.value = null
            }
        )
    }

    override fun onFileChooserRequested(
        callback: ValueCallback<Array<Uri>>,
        params: WebChromeClient.FileChooserParams
    ) {
        viewModelScope.launch {
            _events.emit(BrowserEvent.LaunchFileChooser(callback, params))
        }
    }

    override fun onContextMenuUrl(url: String, isImage: Boolean) {
        _contextMenuTarget.value = ContextMenuTarget(url, isImage)
    }

    override fun onFindMatchesUpdated(activeIndex: Int, total: Int) {
        _findInPageState.update { it.copy(activeMatchIndex = activeIndex, totalMatches = total) }
    }

    override fun onConsoleLog(level: String, message: String) {
        _consoleLogs.update { (it + "[$level] $message").takeLast(100) }
    }

    override fun onPageSourceCaptured(sourceHtml: String) {
        _pageSourceModal.value = sourceHtml
    }

    override fun onReaderContentExtracted(title: String, bodyText: String) {
        _readerModeContent.value = ReaderModeContent(title, bodyText)
    }

    override fun onCredentialsCaptured(domain: String, originUrl: String, username: String, password: String) {
        if (settings.value.offerToSavePasswords) {
            _pendingPasswordSave.value = PendingPasswordSavePrompt(domain, originUrl, username, password)
        }
    }
}
