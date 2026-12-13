package com.example

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Bundle
import android.speech.RecognizerIntent
import android.webkit.ValueCallback
import android.webkit.WebChromeClient
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.example.browser.BrowserEvent
import com.example.browser.BrowserViewModel
import com.example.browser.SecurityState
import com.example.ui.screens.AboutScreen
import com.example.ui.screens.BookmarksScreen
import com.example.ui.screens.BrowserMainViewport
import com.example.ui.screens.BrowserMenuSheet
import com.example.ui.screens.DownloadsScreen
import com.example.ui.screens.ExtensionsScreen
import com.example.ui.screens.HistoryScreen
import com.example.ui.screens.PrivacyDashboardScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.TabsSheetScreen
import com.example.ui.screens.TextViewerDialog
import com.example.ui.screens.VaultScreen
import com.example.ui.theme.NimactBrowserTheme
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    private val viewModel: BrowserViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        handleIncomingIntent(intent)

        setContent {
            NimactBrowserApp(viewModel = viewModel)
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleIncomingIntent(intent)
    }

    private fun handleIncomingIntent(intent: Intent?) {
        val data = intent?.dataString
        if (intent?.action == Intent.ACTION_VIEW && !data.isNullOrBlank()) {
            viewModel.handleExternalUrl(data)
        }
    }
}

@Composable
fun NimactBrowserApp(viewModel: BrowserViewModel) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val navController = rememberNavController()
    val snackbarHostState = remember { SnackbarHostState() }

    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val tabs by viewModel.tabs.collectAsStateWithLifecycle()
    val activeTab by viewModel.activeTab.collectAsStateWithLifecycle()
    val bookmarks by viewModel.bookmarks.collectAsStateWithLifecycle()
    val bookmarkFolders by viewModel.bookmarkFolders.collectAsStateWithLifecycle()
    val history by viewModel.history.collectAsStateWithLifecycle()
    val frequentSites by viewModel.frequentSites.collectAsStateWithLifecycle()
    val downloads by viewModel.downloads.collectAsStateWithLifecycle()
    val tabGroups by viewModel.tabGroups.collectAsStateWithLifecycle()
    val recentlyClosed by viewModel.recentlyClosedTabs.collectAsStateWithLifecycle()
    val passwords by viewModel.passwords.collectAsStateWithLifecycle()
    val autofillProfiles by viewModel.autofillProfiles.collectAsStateWithLifecycle()
    val sitePermissions by viewModel.sitePermissions.collectAsStateWithLifecycle()
    val shortcuts by viewModel.shortcuts.collectAsStateWithLifecycle()
    val extensions by viewModel.extensions.collectAsStateWithLifecycle()
    val searchSuggestions by viewModel.searchSuggestions.collectAsStateWithLifecycle()
    val historySuggestions by viewModel.historySuggestions.collectAsStateWithLifecycle()
    val weather by viewModel.weather.collectAsStateWithLifecycle()
    val isFullScreen by viewModel.isFullScreen.collectAsStateWithLifecycle()
    val findInPageState by viewModel.findInPageState.collectAsStateWithLifecycle()
    val pendingSslWarning by viewModel.pendingSslWarning.collectAsStateWithLifecycle()
    val pendingPasswordSave by viewModel.pendingPasswordSave.collectAsStateWithLifecycle()
    val pendingSitePermission by viewModel.pendingSitePermission.collectAsStateWithLifecycle()
    val contextMenuTarget by viewModel.contextMenuTarget.collectAsStateWithLifecycle()
    val consoleLogs by viewModel.consoleLogs.collectAsStateWithLifecycle()
    val pageSourceModal by viewModel.pageSourceModal.collectAsStateWithLifecycle()
    val readerContent by viewModel.readerModeContent.collectAsStateWithLifecycle()
    val isVaultUnlocked by viewModel.isVaultUnlocked.collectAsStateWithLifecycle()
    val matchingPasswords by viewModel.matchingPasswordsForTab.collectAsStateWithLifecycle()
    val syncStatusMessage by viewModel.syncStatusMessage.collectAsStateWithLifecycle()

    var showMenuSheet by remember { mutableStateOf(false) }
    var showSecurityDialog by remember { mutableStateOf(false) }
    var showConsoleDialog by remember { mutableStateOf(false) }
    var pendingFileCallback by remember { mutableStateOf<ValueCallback<Array<Uri>>?>(null) }
    var pendingExportHtml by remember { mutableStateOf<String?>(null) }

    val fileChooserLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        val uris = WebChromeClient.FileChooserParams.parseResult(result.resultCode, result.data)
        pendingFileCallback?.onReceiveValue(uris)
        pendingFileCallback = null
    }

    val voiceSearchLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val spoken = result.data
                ?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
                ?.firstOrNull()
            if (!spoken.isNullOrBlank()) {
                viewModel.navigateActiveTab(spoken)
            }
        }
    }

    val micPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            try {
                val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                    putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                    putExtra(RecognizerIntent.EXTRA_PROMPT, "Speak to search with NIMACT")
                }
                voiceSearchLauncher.launch(intent)
            } catch (_: Exception) {
                viewModel.emitMessage("Speech recognition not available on this device")
            }
        } else {
            viewModel.emitMessage("Microphone permission denied")
        }
    }

    val runtimePermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { grants ->
        val prompt = pendingSitePermission ?: return@rememberLauncherForActivityResult
        if (grants.values.all { it }) prompt.onGrant() else prompt.onDeny()
    }

    val importBookmarksLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        uri?.let {
            runCatching {
                context.contentResolver.openInputStream(it)?.bufferedReader()?.use { r -> r.readText() }
            }.getOrNull()?.let { html -> viewModel.importBookmarks(html) }
        }
    }

    val exportBookmarksLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("text/html")
    ) { uri ->
        val html = pendingExportHtml ?: return@rememberLauncherForActivityResult
        uri?.let {
            runCatching {
                context.contentResolver.openOutputStream(it)?.bufferedWriter()?.use { w -> w.write(html) }
            }
            viewModel.emitMessage("Bookmarks exported")
        }
        pendingExportHtml = null
    }

    LaunchedEffect(Unit) {
        viewModel.events.collect { event ->
            when (event) {
                is BrowserEvent.ShowMessage -> snackbarHostState.showSnackbar(event.text)
                is BrowserEvent.ShareText -> {
                    val shareIntent = Intent.createChooser(
                        Intent(Intent.ACTION_SEND).apply {
                            type = "text/plain"
                            putExtra(Intent.EXTRA_SUBJECT, event.title)
                            putExtra(Intent.EXTRA_TEXT, event.text)
                        },
                        "Share via NIMACT"
                    )
                    context.startActivity(shareIntent)
                }
                is BrowserEvent.LaunchFileChooser -> {
                    pendingFileCallback?.onReceiveValue(null)
                    pendingFileCallback = event.callback
                    try {
                        fileChooserLauncher.launch(event.params.createIntent())
                    } catch (_: Exception) {
                        pendingFileCallback?.onReceiveValue(null)
                        pendingFileCallback = null
                    }
                }
                is BrowserEvent.ExportBookmarksHtml -> {
                    pendingExportHtml = event.htmlContent
                    exportBookmarksLauncher.launch("nimact_bookmarks.html")
                }
            }
        }
    }

    val triggerVoiceSearch: () -> Unit = {
        val granted = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
        if (granted) {
            try {
                val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                    putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                    putExtra(RecognizerIntent.EXTRA_PROMPT, "Speak to search with NIMACT")
                }
                voiceSearchLauncher.launch(intent)
            } catch (_: Exception) {
                viewModel.emitMessage("Speech recognition not available on this device")
            }
        } else {
            micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
        }
    }

    NimactBrowserTheme(
        themeMode = settings.themeMode,
        isPrivateMode = activeTab.isPrivate
    ) {
        NavHost(navController = navController, startDestination = "browser") {
            composable("browser") {
                BackHandler(enabled = isFullScreen || findInPageState.isActive || readerContent != null || activeTab.canGoBack || !com.example.browser.SearchEngineHelper.isInternalPage(activeTab.url)) {
                    when {
                        isFullScreen -> viewModel.toggleFullScreen()
                        readerContent != null -> viewModel.dismissReaderMode()
                        findInPageState.isActive -> viewModel.closeFindInPage()
                        else -> viewModel.goBack()
                    }
                }

                BrowserMainViewport(
                    viewModel = viewModel,
                    activeTab = activeTab,
                    tabsCount = tabs.size,
                    settings = settings,
                    bookmarks = bookmarks,
                    shortcuts = shortcuts,
                    frequentSites = frequentSites,
                    recentHistory = history,
                    searchSuggestions = searchSuggestions,
                    historySuggestions = historySuggestions,
                    findInPageState = findInPageState,
                    matchingPasswords = matchingPasswords,
                    weather = weather,
                    isFullScreen = isFullScreen,
                    readerContent = readerContent,
                    snackbarHostState = snackbarHostState,
                    onVoiceSearch = triggerVoiceSearch,
                    onOpenTabs = { navController.navigate("tabs") },
                    onOpenMenu = { showMenuSheet = true },
                    onInspectSecurity = { showSecurityDialog = true }
                )
            }

            composable("tabs") {
                TabsSheetScreen(
                    tabs = tabs,
                    activeTabId = activeTab.id,
                    tabGroups = tabGroups,
                    recentlyClosed = recentlyClosed,
                    onBack = { navController.popBackStack() },
                    onSelectTab = { viewModel.selectTab(it) },
                    onNewTab = { isPriv -> viewModel.openNewTab(isPrivate = isPriv) },
                    onCloseTab = { viewModel.closeTab(it) },
                    onDuplicateTab = { viewModel.duplicateTab(it) },
                    onTogglePin = { viewModel.togglePinTab(it) },
                    onToggleMute = { viewModel.toggleMuteTab(it) },
                    onMoveTab = { f, t -> viewModel.moveTab(f, t) },
                    onCreateGroup = { tid, name, col -> viewModel.createTabGroupAndAssign(tid, name, col) },
                    onReopenLastClosed = { viewModel.reopenLastClosedTab() },
                    onRestoreClosed = { viewModel.restoreClosedTab(it) },
                    onCloseAllPrivate = { viewModel.closeAllPrivateTabs() }
                )
            }

            composable("bookmarks") {
                BookmarksScreen(
                    bookmarks = bookmarks,
                    folders = bookmarkFolders,
                    onBack = { navController.popBackStack() },
                    onOpenUrl = { viewModel.navigateActiveTab(it) },
                    onSaveBookmark = { bm -> viewModel.viewModelScope.launch { viewModel.repository.saveBookmark(bm) } },
                    onDeleteBookmark = { id -> viewModel.viewModelScope.launch { viewModel.repository.deleteBookmark(id) } },
                    onCreateFolder = { name -> viewModel.viewModelScope.launch { viewModel.repository.createFolder(name) } },
                    onImportHtml = { importBookmarksLauncher.launch(arrayOf("text/html", "*/*")) },
                    onExportHtml = { viewModel.exportBookmarks() }
                )
            }

            composable("history") {
                HistoryScreen(
                    history = history,
                    onBack = { navController.popBackStack() },
                    onOpenUrl = { viewModel.navigateActiveTab(it) },
                    onDeleteItem = { id -> viewModel.viewModelScope.launch { viewModel.repository.deleteHistoryItem(id) } },
                    onDeleteBulk = { ids -> viewModel.viewModelScope.launch { viewModel.repository.deleteHistoryItems(ids) } },
                    onClearAll = { viewModel.viewModelScope.launch { viewModel.repository.clearHistory() } }
                )
            }

            composable("downloads") {
                DownloadsScreen(
                    downloads = downloads,
                    onBack = { navController.popBackStack() },
                    onPause = { viewModel.downloadManager.pauseDownload(it) },
                    onResume = {
                        viewModel.downloadManager.resumeDownload(
                            it,
                            "NIMACT-Browser/1.0",
                            settings.downloadNotificationsEnabled
                        )
                    },
                    onCancel = { viewModel.downloadManager.cancelDownload(it) },
                    onRetry = {
                        viewModel.downloadManager.retryDownload(
                            it,
                            "NIMACT-Browser/1.0",
                            settings.downloadNotificationsEnabled
                        )
                    },
                    onOpenFile = { entity ->
                        if (!viewModel.downloadManager.openDownloadedFile(entity)) {
                            viewModel.emitMessage("Unable to open downloaded file")
                        }
                    },
                    onDeleteRecord = { id -> viewModel.viewModelScope.launch { viewModel.repository.deleteDownload(id) } },
                    onClearAll = { viewModel.viewModelScope.launch { viewModel.repository.clearDownloads() } }
                )
            }

            composable("vault") {
                VaultScreen(
                    settings = settings,
                    isUnlocked = isVaultUnlocked,
                    passwords = passwords,
                    autofillProfiles = autofillProfiles,
                    decryptPassword = { viewModel.repository.decryptPassword(it) },
                    onUnlock = { viewModel.unlockVault(it) },
                    onSetMasterPassphrase = { viewModel.setMasterPassphrase(it) },
                    onDisableMasterPassphrase = { viewModel.disableMasterPassphrase() },
                    onSavePassword = { d, u, usr, pwd ->
                        viewModel.viewModelScope.launch { viewModel.repository.savePassword(d, u, usr, pwd) }
                    },
                    onUpdatePassword = { ent, raw ->
                        viewModel.viewModelScope.launch { viewModel.repository.updatePassword(ent, raw) }
                    },
                    onDeletePassword = { id ->
                        viewModel.viewModelScope.launch { viewModel.repository.deletePassword(id) }
                    },
                    onSaveProfile = { lbl, fn, em, ph, st, ct, po, co, cn, ce, ch ->
                        viewModel.viewModelScope.launch {
                            viewModel.repository.saveAutofillProfile(lbl, fn, em, ph, st, ct, po, co, cn, ce, ch)
                        }
                    },
                    onDeleteProfile = { prof ->
                        viewModel.viewModelScope.launch { viewModel.repository.deleteAutofillProfile(prof) }
                    },
                    onAutofillProfileNow = { viewModel.autofillProfileOnActiveTab(it) },
                    onBack = { navController.popBackStack() }
                )
            }

            composable("extensions") {
                ExtensionsScreen(
                    extensions = extensions,
                    onToggleExtension = { ext, enabled ->
                        viewModel.viewModelScope.launch {
                            viewModel.repository.upsertExtension(ext.copy(enabled = enabled))
                        }
                    },
                    onInstallExtension = { ext ->
                        viewModel.viewModelScope.launch { viewModel.repository.upsertExtension(ext) }
                    },
                    onDeleteExtension = { id ->
                        viewModel.viewModelScope.launch { viewModel.repository.deleteExtension(id) }
                    },
                    onBack = { navController.popBackStack() }
                )
            }

            composable("settings") {
                SettingsScreen(
                    settings = settings,
                    syncStatusMessage = syncStatusMessage,
                    onUpdateSettings = { transform ->
                        viewModel.viewModelScope.launch { viewModel.repository.updateSettings(transform) }
                    },
                    onResetSettings = {
                        viewModel.viewModelScope.launch { viewModel.repository.resetSettings() }
                    },
                    onClearBrowsingData = { h, c, ca, d -> viewModel.clearBrowsingData(h, c, ca, d) },
                    onSyncAuth = { srv, em, pw, reg -> viewModel.syncAccountAuth(srv, em, pw, reg) },
                    onRunSync = { pass -> viewModel.runManualSync(pass) },
                    onOpenPrivacyDashboard = { navController.navigate("privacy") },
                    onOpenAbout = { navController.navigate("about") },
                    onBack = { navController.popBackStack() }
                )
            }

            composable("privacy") {
                PrivacyDashboardScreen(
                    settings = settings,
                    sitePermissions = sitePermissions,
                    onDeletePermission = { orig ->
                        viewModel.viewModelScope.launch { viewModel.repository.deleteSitePermission(orig) }
                    },
                    onClearAllData = { viewModel.clearBrowsingData(true, true, true, false) },
                    onBack = { navController.popBackStack() }
                )
            }

            composable("about") {
                AboutScreen(onBack = { navController.popBackStack() })
            }
        }
    }

    if (showMenuSheet) {
        BrowserMenuSheet(
            activeTab = activeTab,
            isFullScreen = isFullScreen,
            onDismiss = { showMenuSheet = false },
            onNewTab = { isPriv -> viewModel.openNewTab(isPrivate = isPriv) },
            onNavigateRoute = { route -> navController.navigate(route) },
            onFindInPage = { viewModel.openFindInPage() },
            onToggleDesktop = { viewModel.toggleDesktopMode() },
            onToggleReader = { viewModel.toggleReaderMode() },
            onTranslate = { viewModel.translateCurrentPage() },
            onPrint = { viewModel.printCurrentPage() },
            onSaveWebpage = { viewModel.saveCurrentWebpage() },
            onCopyUrl = {
                clipboard.setText(AnnotatedString(activeTab.url))
                viewModel.emitMessage("URL copied")
            },
            onShareUrl = { viewModel.shareCurrentUrl() },
            onZoomDelta = { viewModel.changeZoom(it) },
            onToggleFullScreen = { viewModel.toggleFullScreen() },
            onViewSource = { viewModel.requestViewPageSource() },
            onOpenDevTools = { showConsoleDialog = true }
        )
    }

    if (showSecurityDialog) {
        AlertDialog(
            onDismissRequest = { showSecurityDialog = false },
            title = { Text("Connection Security") },
            text = {
                Column {
                    val label = when (activeTab.securityState) {
                        SecurityState.SECURE_HTTPS -> "Connection is encrypted (HTTPS)"
                        SecurityState.INSECURE_HTTP -> "Warning: Unencrypted HTTP connection"
                        SecurityState.CERT_WARNING -> "Certificate Validation Failed"
                        SecurityState.INTERNAL -> "NIMACT Internal Page"
                    }
                    Text(label)
                    if (activeTab.sslIssuer.isNotBlank()) {
                        Text("Issuer: ${activeTab.sslIssuer}")
                    }
                    if (activeTab.sslSubject.isNotBlank()) {
                        Text("Issued To: ${activeTab.sslSubject}")
                    }
                    if (activeTab.sslValidUntil.isNotBlank()) {
                        Text("Expires: ${activeTab.sslValidUntil}")
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showSecurityDialog = false }) { Text("OK") }
            }
        )
    }

    pendingSslWarning?.let { warn ->
        AlertDialog(
            onDismissRequest = { viewModel.dismissSslWarning() },
            title = { Text("Security Warning") },
            text = { Text("${warn.url}\n\n${warn.errorSummary}") },
            confirmButton = {
                TextButton(onClick = { viewModel.dismissSslWarning() }) { Text("Back to Safety") }
            }
        )
    }

    pendingPasswordSave?.let { pwdPrompt ->
        AlertDialog(
            onDismissRequest = { viewModel.confirmSavePassword(false) },
            title = { Text("Save Password?") },
            text = {
                Text("Save encrypted credentials for ${pwdPrompt.username} on ${pwdPrompt.domain} in NIMACT Keystore Vault?")
            },
            confirmButton = {
                TextButton(onClick = { viewModel.confirmSavePassword(true) }) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { viewModel.confirmSavePassword(false) }) { Text("Never") }
            }
        )
    }

    pendingSitePermission?.let { permPrompt ->
        AlertDialog(
            onDismissRequest = {
                permPrompt.onDeny()
                viewModel.dismissSitePermissionPrompt()
            },
            title = { Text("Site Permission Request") },
            text = {
                Text("${permPrompt.origin} is requesting ${if (permPrompt.permissionType == "location") "location" else "camera/microphone"} access.")
            },
            confirmButton = {
                TextButton(onClick = {
                    val needed = if (permPrompt.permissionType == "location") {
                        arrayOf(Manifest.permission.ACCESS_COARSE_LOCATION)
                    } else {
                        arrayOf(Manifest.permission.CAMERA, Manifest.permission.RECORD_AUDIO)
                    }
                    val allGranted = needed.all {
                        ContextCompat.checkSelfPermission(context, it) == PackageManager.PERMISSION_GRANTED
                    }
                    if (allGranted) permPrompt.onGrant()
                    else runtimePermissionLauncher.launch(needed)
                }) { Text("Allow") }
            },
            dismissButton = {
                TextButton(onClick = {
                    permPrompt.onDeny()
                    viewModel.dismissSitePermissionPrompt()
                }) { Text("Block") }
            }
        )
    }

    contextMenuTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { viewModel.dismissContextMenu() },
            title = { Text(if (target.isImage) "Image Options" else "Link Options") },
            text = { Text(target.url) },
            confirmButton = {
                Column {
                    TextButton(onClick = {
                        viewModel.openNewTab(target.url, isPrivate = activeTab.isPrivate)
                        viewModel.dismissContextMenu()
                    }) { Text(if (target.isImage) "Open Image in New Tab" else "Open Link in New Tab") }
                    if (target.isImage) {
                        TextButton(onClick = { viewModel.downloadImageFromContext(target.url) }) {
                            Text("Download Image")
                        }
                    }
                    TextButton(onClick = {
                        clipboard.setText(AnnotatedString(target.url))
                        viewModel.emitMessage("Copied link")
                        viewModel.dismissContextMenu()
                    }) { Text("Copy Address") }
                }
            },
            dismissButton = {
                TextButton(onClick = { viewModel.dismissContextMenu() }) { Text("Cancel") }
            }
        )
    }

    pageSourceModal?.let { html ->
        TextViewerDialog(
            title = "Page Source",
            content = html,
            onDismiss = { viewModel.dismissPageSource() }
        )
    }

    if (showConsoleDialog) {
        TextViewerDialog(
            title = "Developer Console",
            content = consoleLogs.joinToString("\n"),
            onDismiss = { showConsoleDialog = false }
        )
    }
}
