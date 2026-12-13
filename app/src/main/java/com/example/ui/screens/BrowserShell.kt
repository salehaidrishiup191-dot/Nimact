package com.example.ui.screens

import android.view.ViewGroup
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DesktopWindows
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Extension
import androidx.compose.material.icons.filled.FindInPage
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.FullscreenExit
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.SaveAlt
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material.icons.filled.Translate
import androidx.compose.material.icons.filled.ZoomIn
import androidx.compose.material.icons.filled.ZoomOut
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.browser.BrowserTab
import com.example.browser.BrowserViewModel
import com.example.browser.FindInPageState
import com.example.browser.ReaderModeContent
import com.example.browser.SearchEngineHelper
import com.example.browser.WeatherSnapshot
import com.example.data.db.BookmarkEntity
import com.example.data.db.BrowserSettingsEntity
import com.example.data.db.HistoryEntity
import com.example.data.db.HomepageShortcutEntity
import com.example.data.db.PasswordEntity
import com.example.ui.components.BrowserBottomBar
import com.example.ui.components.BrowserTopBar

@Composable
fun BrowserMainViewport(
    viewModel: BrowserViewModel,
    activeTab: BrowserTab,
    tabsCount: Int,
    settings: BrowserSettingsEntity,
    bookmarks: List<BookmarkEntity>,
    shortcuts: List<HomepageShortcutEntity>,
    frequentSites: List<HistoryEntity>,
    recentHistory: List<HistoryEntity>,
    searchSuggestions: List<String>,
    historySuggestions: List<HistoryEntity>,
    findInPageState: FindInPageState,
    matchingPasswords: List<Pair<PasswordEntity, String>>,
    weather: WeatherSnapshot?,
    isFullScreen: Boolean,
    readerContent: ReaderModeContent?,
    snackbarHostState: SnackbarHostState,
    onVoiceSearch: () -> Unit,
    onOpenTabs: () -> Unit,
    onOpenMenu: () -> Unit,
    onInspectSecurity: () -> Unit
) {
    val isCurrentBookmarked = bookmarks.any { it.url == activeTab.url }
    val isInternal = SearchEngineHelper.isInternalPage(activeTab.url)

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            if (!isFullScreen) {
                BrowserTopBar(
                    activeTab = activeTab,
                    isBookmarked = isCurrentBookmarked,
                    showBookmarksBar = settings.showBookmarksBar,
                    bookmarks = bookmarks,
                    searchSuggestions = searchSuggestions,
                    historySuggestions = historySuggestions,
                    findInPageState = findInPageState,
                    matchingPasswords = matchingPasswords,
                    tabCount = tabsCount,
                    onNavigate = { viewModel.navigateActiveTab(it) },
                    onQueryChanged = { viewModel.updateOmniboxSuggestions(it) },
                    onReloadOrStop = { viewModel.reloadOrStop() },
                    onHome = { viewModel.goHome() },
                    onToggleBookmark = { viewModel.toggleCurrentBookmark() },
                    onOpenTabs = onOpenTabs,
                    onOpenMenu = onOpenMenu,
                    onVoiceSearch = onVoiceSearch,
                    onInspectSecurity = onInspectSecurity,
                    onFindQueryChange = { viewModel.updateFindQuery(it) },
                    onFindNext = { viewModel.findNext(it) },
                    onCloseFind = { viewModel.closeFindInPage() },
                    onAutofillCredential = { u, p -> viewModel.autofillPasswordOnActiveTab(u, p) }
                )
            }
        },
        bottomBar = {
            if (!isFullScreen) {
                BrowserBottomBar(
                    canGoBack = activeTab.canGoBack || !isInternal,
                    canGoForward = activeTab.canGoForward,
                    canShare = !isInternal,
                    onBack = { viewModel.goBack() },
                    onForward = { viewModel.goForward() },
                    onNewTab = { viewModel.openNewTab(isPrivate = activeTab.isPrivate) },
                    onShare = { viewModel.shareCurrentUrl() },
                    onOpenQuickMenu = onOpenMenu
                )
            }
        },
        floatingActionButton = {
            if (isFullScreen) {
                FloatingActionButton(onClick = { viewModel.toggleFullScreen() }) {
                    Icon(Icons.Default.FullscreenExit, contentDescription = "Exit full screen")
                }
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            if (isInternal) {
                BrowserHomeScreen(
                    isPrivate = activeTab.isPrivate,
                    settings = settings,
                    shortcuts = shortcuts,
                    frequentSites = frequentSites,
                    recentHistory = recentHistory,
                    weather = weather,
                    onNavigate = { viewModel.navigateActiveTab(it) },
                    onVoiceSearch = onVoiceSearch,
                    onAddShortcut = { title, url -> viewModel.addShortcut(title, url) },
                    onDeleteShortcut = { id -> viewModel.deleteShortcut(id) }
                )
            } else {
                key(activeTab.id) {
                    AndroidView(
                        factory = {
                            viewModel.webViewManager.getOrCreateWebView(activeTab).apply {
                                (parent as? ViewGroup)?.removeView(this)
                                layoutParams = ViewGroup.LayoutParams(
                                    ViewGroup.LayoutParams.MATCH_PARENT,
                                    ViewGroup.LayoutParams.MATCH_PARENT
                                )
                            }
                        },
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }

            if (readerContent != null) {
                Surface(
                    color = MaterialTheme.colorScheme.background,
                    modifier = Modifier.fillMaxSize()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState())
                            .padding(20.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Reader Mode", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                            TextButton(onClick = { viewModel.dismissReaderMode() }) { Text("Exit Reader") }
                        }
                        Text(readerContent.title, style = MaterialTheme.typography.headlineMedium)
                        Text(readerContent.body, style = MaterialTheme.typography.bodyLarge)
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BrowserMenuSheet(
    activeTab: BrowserTab,
    isFullScreen: Boolean,
    onDismiss: () -> Unit,
    onNewTab: (Boolean) -> Unit,
    onNavigateRoute: (String) -> Unit,
    onFindInPage: () -> Unit,
    onToggleDesktop: () -> Unit,
    onToggleReader: () -> Unit,
    onTranslate: () -> Unit,
    onPrint: () -> Unit,
    onSaveWebpage: () -> Unit,
    onCopyUrl: () -> Unit,
    onShareUrl: () -> Unit,
    onZoomDelta: (Int) -> Unit,
    onToggleFullScreen: () -> Unit,
    onViewSource: () -> Unit,
    onOpenDevTools: () -> Unit
) {
    val isWeb = !SearchEngineHelper.isInternalPage(activeTab.url)

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text("NIMACT Browser", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(6.dp))

            MenuActionRow(Icons.Default.Shield, "New Private Tab") {
                onDismiss()
                onNewTab(true)
            }
            MenuActionRow(Icons.Default.Bookmark, "Bookmarks") {
                onDismiss()
                onNavigateRoute("bookmarks")
            }
            MenuActionRow(Icons.Default.History, "History") {
                onDismiss()
                onNavigateRoute("history")
            }
            MenuActionRow(Icons.Default.Download, "Downloads") {
                onDismiss()
                onNavigateRoute("downloads")
            }
            MenuActionRow(Icons.Default.Key, "Passwords & Autofill") {
                onDismiss()
                onNavigateRoute("vault")
            }
            MenuActionRow(Icons.Default.Extension, "Extensions") {
                onDismiss()
                onNavigateRoute("extensions")
            }
            MenuActionRow(Icons.Default.Security, "Privacy Dashboard") {
                onDismiss()
                onNavigateRoute("privacy")
            }

            if (isWeb) {
                HorizontalDivider(modifier = Modifier.padding(vertical = 6.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 6.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.DesktopWindows, contentDescription = null)
                        Spacer(Modifier.width(12.dp))
                        Text("Desktop Site", style = MaterialTheme.typography.bodyLarge)
                    }
                    Switch(checked = activeTab.isDesktopMode, onCheckedChange = {
                        onToggleDesktop()
                        onDismiss()
                    })
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Page Zoom (${activeTab.zoomPercent}%)", style = MaterialTheme.typography.bodyLarge)
                    Row {
                        IconButton(onClick = { onZoomDelta(-15) }) {
                            Icon(Icons.Default.ZoomOut, contentDescription = "Zoom out")
                        }
                        IconButton(onClick = { onZoomDelta(15) }) {
                            Icon(Icons.Default.ZoomIn, contentDescription = "Zoom in")
                        }
                    }
                }
                MenuActionRow(Icons.Default.FindInPage, "Find in Page") {
                    onDismiss()
                    onFindInPage()
                }
                MenuActionRow(Icons.Default.MenuBook, "Reader Mode") {
                    onDismiss()
                    onToggleReader()
                }
                MenuActionRow(Icons.Default.Translate, "Translate Page") {
                    onDismiss()
                    onTranslate()
                }
                MenuActionRow(Icons.Default.Print, "Print / Save as PDF") {
                    onDismiss()
                    onPrint()
                }
                MenuActionRow(Icons.Default.SaveAlt, "Save Webpage Offline") {
                    onDismiss()
                    onSaveWebpage()
                }
                MenuActionRow(Icons.Default.ContentCopy, "Copy URL") {
                    onDismiss()
                    onCopyUrl()
                }
                MenuActionRow(Icons.Default.Share, "Share URL") {
                    onDismiss()
                    onShareUrl()
                }
                MenuActionRow(Icons.Default.Fullscreen, if (isFullScreen) "Exit Fullscreen" else "Fullscreen Mode") {
                    onDismiss()
                    onToggleFullScreen()
                }
                MenuActionRow(Icons.Default.Code, "View Page Source") {
                    onDismiss()
                    onViewSource()
                }
                MenuActionRow(Icons.Default.Terminal, "Developer Console") {
                    onDismiss()
                    onOpenDevTools()
                }
            }

            HorizontalDivider(modifier = Modifier.padding(vertical = 6.dp))
            MenuActionRow(Icons.Default.Settings, "Settings") {
                onDismiss()
                onNavigateRoute("settings")
            }
            Spacer(Modifier.height(20.dp))
        }
    }
}

@Composable
private fun MenuActionRow(icon: ImageVector, label: String, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 11.dp, horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.width(14.dp))
        Text(label, style = MaterialTheme.typography.bodyLarge)
    }
}

@Composable
fun TextViewerDialog(
    title: String,
    content: String,
    onDismiss: () -> Unit
) {
    val clipboard = LocalClipboardManager.current
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(
                modifier = Modifier
                    .height(340.dp)
                    .verticalScroll(rememberScrollState())
            ) {
                Text(content.ifBlank { "No output captured yet." }, style = MaterialTheme.typography.labelSmall)
            }
        },
        confirmButton = {
            TextButton(onClick = {
                clipboard.setText(AnnotatedString(content))
                onDismiss()
            }) { Text("Copy & Close") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Close") }
        }
    )
}
