package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CloudSync
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.Security
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.example.data.db.BrowserSettingsEntity
import com.example.data.db.SitePermissionEntity
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    settings: BrowserSettingsEntity,
    syncStatusMessage: String?,
    onUpdateSettings: ((BrowserSettingsEntity) -> BrowserSettingsEntity) -> Unit,
    onResetSettings: () -> Unit,
    onClearBrowsingData: (Boolean, Boolean, Boolean, Boolean) -> Unit,
    onSyncAuth: (String, String, String, Boolean) -> Unit,
    onRunSync: (String) -> Unit,
    onOpenPrivacyDashboard: () -> Unit,
    onOpenAbout: () -> Unit,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)

    var showClearDialog by remember { mutableStateOf(false) }
    var showSyncDialog by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Settings") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    IconButton(onClick = onResetSettings) {
                        Icon(Icons.Default.Restore, contentDescription = "Reset settings")
                    }
                }
            )
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // 1. Appearance
            item {
                SettingsSectionCard("1. Appearance") {
                    Text("Theme Mode", style = MaterialTheme.typography.labelLarge)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("system" to "System", "light" to "Light", "dark" to "Dark").forEach { (key, label) ->
                            FilterChip(
                                selected = settings.themeMode == key,
                                onClick = { onUpdateSettings { it.copy(themeMode = key) } },
                                label = { Text(label) }
                            )
                        }
                    }
                    SettingToggle("Show Bookmarks Toolbar", settings.showBookmarksBar) { v ->
                        onUpdateSettings { it.copy(showBookmarksBar = v) }
                    }
                }
            }

            // 2. Homepage
            item {
                SettingsSectionCard("2. Homepage") {
                    SettingToggle("Show Weather Widget", settings.showWeatherWidget) { v ->
                        onUpdateSettings { it.copy(showWeatherWidget = v) }
                    }
                    SettingToggle("Show News Shortcuts", settings.showNewsShortcuts) { v ->
                        onUpdateSettings { it.copy(showNewsShortcuts = v) }
                    }
                    SettingToggle("Show Frequently Visited Sites", settings.showFrequentSites) { v ->
                        onUpdateSettings { it.copy(showFrequentSites = v) }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("aurora" to "Aurora", "gradient" to "Gradient").forEach { (styleKey, label) ->
                            FilterChip(
                                selected = settings.homepageBackgroundStyle == styleKey,
                                onClick = { onUpdateSettings { it.copy(homepageBackgroundStyle = styleKey) } },
                                label = { Text(label) }
                            )
                        }
                    }
                }
            }

            // 3. Search Engine
            item {
                SettingsSectionCard("3. Search Engine") {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("google" to "Google", "bing" to "Bing", "duckduckgo" to "DuckDuckGo", "yahoo" to "Yahoo", "custom" to "Custom")
                            .take(4)
                            .forEach { (key, label) ->
                                FilterChip(
                                    selected = settings.defaultSearchEngine == key,
                                    onClick = { onUpdateSettings { it.copy(defaultSearchEngine = key) } },
                                    label = { Text(label) }
                                )
                            }
                    }
                    FilterChip(
                        selected = settings.defaultSearchEngine == "custom",
                        onClick = { onUpdateSettings { it.copy(defaultSearchEngine = "custom") } },
                        label = { Text("Custom Search Engine") }
                    )
                    if (settings.defaultSearchEngine == "custom") {
                        OutlinedTextField(
                            value = settings.customSearchUrl,
                            onValueChange = { url -> onUpdateSettings { it.copy(customSearchUrl = url) } },
                            label = { Text("Template (use %s for query)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    SettingToggle("Live Search Suggestions", settings.searchSuggestionsEnabled) { v ->
                        onUpdateSettings { it.copy(searchSuggestionsEnabled = v) }
                    }
                }
            }

            // 4. On Startup
            item {
                SettingsSectionCard("4. On Startup") {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(
                            "homepage" to "Homepage",
                            "restore_session" to "Restore Session",
                            "custom_url" to "Specific Page"
                        ).forEach { (mode, label) ->
                            FilterChip(
                                selected = settings.startupMode == mode,
                                onClick = { onUpdateSettings { it.copy(startupMode = mode) } },
                                label = { Text(label) }
                            )
                        }
                    }
                    if (settings.startupMode == "custom_url") {
                        OutlinedTextField(
                            value = settings.startupCustomUrl,
                            onValueChange = { u -> onUpdateSettings { it.copy(startupCustomUrl = u) } },
                            label = { Text("Startup URL") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }

            // 5. Privacy & 6. Security & 7. Site Settings
            item {
                SettingsSectionCard("5–7. Privacy, Security & Site Settings") {
                    SettingToggle("Tracking Protection", settings.trackingProtection) { v ->
                        onUpdateSettings { it.copy(trackingProtection = v) }
                    }
                    SettingToggle("Block Third-Party Cookies", settings.blockThirdPartyCookies) { v ->
                        onUpdateSettings { it.copy(blockThirdPartyCookies = v) }
                    }
                    SettingToggle("Block Popups", settings.blockPopups) { v ->
                        onUpdateSettings { it.copy(blockPopups = v) }
                    }
                    SettingToggle("Safe Browsing Protection", settings.safeBrowsingEnabled) { v ->
                        onUpdateSettings { it.copy(safeBrowsingEnabled = v) }
                    }
                    SettingToggle("HTTPS-Only Upgrade", settings.httpsOnlyMode) { v ->
                        onUpdateSettings { it.copy(httpsOnlyMode = v) }
                    }
                    SettingToggle("Enable JavaScript", settings.javascriptEnabled) { v ->
                        onUpdateSettings { it.copy(javascriptEnabled = v) }
                    }
                    SettingToggle("Default to Desktop Site", settings.desktopModeDefault) { v ->
                        onUpdateSettings { it.copy(desktopModeDefault = v) }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = { showClearDialog = true }) { Text("Clear Browsing Data") }
                        OutlinedButton(onClick = onOpenPrivacyDashboard) { Text("Privacy Dashboard") }
                    }
                }
            }

            // 8. Passwords & 9. Autofill & 10. Downloads
            item {
                SettingsSectionCard("8–10. Passwords, Autofill & Downloads") {
                    SettingToggle("Offer to Save Passwords", settings.offerToSavePasswords) { v ->
                        onUpdateSettings { it.copy(offerToSavePasswords = v) }
                    }
                    SettingToggle("Enable Profile Autofill", settings.autofillProfileEnabled) { v ->
                        onUpdateSettings { it.copy(autofillProfileEnabled = v) }
                    }
                    Text("Download Folder: ${settings.downloadDirectoryLabel}", style = MaterialTheme.typography.bodyMedium)
                }
            }

            // 11. Languages & 12. Accessibility
            item {
                SettingsSectionCard("11–12. Languages & Accessibility") {
                    SettingToggle("Offer Page Translation", settings.offerTranslation) { v ->
                        onUpdateSettings { it.copy(offerTranslation = v) }
                    }
                    Text("Page Text Zoom: ${settings.textZoomPercent}%", style = MaterialTheme.typography.bodyMedium)
                    Slider(
                        value = settings.textZoomPercent.toFloat(),
                        onValueChange = { v -> onUpdateSettings { it.copy(textZoomPercent = v.roundToInt()) } },
                        valueRange = 75f..175f
                    )
                }
            }

            // 13. Notifications & 14. System & Cloud Sync
            item {
                SettingsSectionCard("13–14. Notifications, System & Optional E2E Sync") {
                    SettingToggle("Download Notifications", settings.downloadNotificationsEnabled) { v ->
                        onUpdateSettings { it.copy(downloadNotificationsEnabled = v) }
                    }
                    SettingToggle("Crash Logging", settings.crashLoggingEnabled) { v ->
                        onUpdateSettings { it.copy(crashLoggingEnabled = v) }
                    }
                    Button(onClick = { showSyncDialog = true }) {
                        Icon(Icons.Default.CloudSync, contentDescription = null)
                        Spacer(Modifier.padding(4.dp))
                        Text(if (settings.syncEnabled) "Manage Cloud Sync (${settings.syncAccountEmail})" else "Configure Optional Cloud Sync")
                    }
                    syncStatusMessage?.let { msg ->
                        Text(msg, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                    }
                }
            }

            // 15. About
            item {
                SettingsSectionCard("15. About NIMACT Browser") {
                    Text("NIMACT Browser v1.0.0 — Developer: NIMACT", style = MaterialTheme.typography.bodyMedium)
                    OutlinedButton(onClick = onOpenAbout) {
                        Text("Open About & Diagnostics")
                    }
                }
            }
        }
    }

    if (showClearDialog) {
        var clearHistory by remember { mutableStateOf(true) }
        var clearCookies by remember { mutableStateOf(true) }
        var clearCache by remember { mutableStateOf(true) }
        var clearDownloads by remember { mutableStateOf(false) }

        AlertDialog(
            onDismissRequest = { showClearDialog = false },
            title = { Text("Clear Browsing Data") },
            text = {
                Column {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = clearHistory, onCheckedChange = { clearHistory = it })
                        Text("Browsing History")
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = clearCookies, onCheckedChange = { clearCookies = it })
                        Text("Cookies & Site Data")
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = clearCache, onCheckedChange = { clearCache = it })
                        Text("Cached Images & Files")
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = clearDownloads, onCheckedChange = { clearDownloads = it })
                        Text("Download History")
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    onClearBrowsingData(clearHistory, clearCookies, clearCache, clearDownloads)
                    showClearDialog = false
                }) { Text("Clear Now") }
            },
            dismissButton = {
                TextButton(onClick = { showClearDialog = false }) { Text("Cancel") }
            }
        )
    }

    if (showSyncDialog) {
        var serverUrl by remember { mutableStateOf(settings.syncServerUrl.ifBlank { "http://10.0.2.2:8787" }) }
        var email by remember { mutableStateOf(settings.syncAccountEmail) }
        var accountPassword by remember { mutableStateOf("") }
        var e2ePassphrase by remember { mutableStateOf("") }
        var isRegister by remember { mutableStateOf(false) }

        AlertDialog(
            onDismissRequest = { showSyncDialog = false },
            title = { Text("Optional E2E Cloud Sync") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "Connect to your self-hosted NIMACT Sync Backend. Bookmarks and vault payloads are encrypted locally before upload.",
                        style = MaterialTheme.typography.bodySmall
                    )
                    OutlinedTextField(value = serverUrl, onValueChange = { serverUrl = it }, label = { Text("Sync Server URL") }, singleLine = true)
                    OutlinedTextField(value = email, onValueChange = { email = it }, label = { Text("Account Email") }, singleLine = true)
                    OutlinedTextField(
                        value = accountPassword,
                        onValueChange = { accountPassword = it },
                        label = { Text("Account Password") },
                        visualTransformation = PasswordVisualTransformation(),
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = e2ePassphrase,
                        onValueChange = { e2ePassphrase = it },
                        label = { Text("E2E Encryption Passphrase") },
                        visualTransformation = PasswordVisualTransformation(),
                        singleLine = true
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = isRegister, onCheckedChange = { isRegister = it })
                        Text("Register new account")
                    }
                }
            },
            confirmButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TextButton(onClick = {
                        onSyncAuth(serverUrl, email, accountPassword, isRegister)
                    }) { Text(if (isRegister) "Register" else "Sign In") }
                    TextButton(onClick = {
                        if (e2ePassphrase.isNotBlank()) onRunSync(e2ePassphrase)
                        showSyncDialog = false
                    }) { Text("Sync Now") }
                }
            },
            dismissButton = {
                TextButton(onClick = { showSyncDialog = false }) { Text("Close") }
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PrivacyDashboardScreen(
    settings: BrowserSettingsEntity,
    sitePermissions: List<SitePermissionEntity>,
    onDeletePermission: (String) -> Unit,
    onClearAllData: () -> Unit,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Privacy Dashboard") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Card {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.Security, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Spacer(Modifier.padding(4.dp))
                            Text("Active Protections", style = MaterialTheme.typography.titleMedium)
                        }
                        Text("• Certificate validation: Enforced (invalid SSL blocked)")
                        Text("• Third-party cookies: ${if (settings.blockThirdPartyCookies) "Blocked" else "Allowed"}")
                        Text("• Safe Browsing: ${if (settings.safeBrowsingEnabled) "Enabled" else "Off"}")
                        Text("• Tracking protection: ${if (settings.trackingProtection) "Enabled" else "Off"}")
                        Spacer(Modifier.height(6.dp))
                        Button(onClick = onClearAllData) { Text("Clear History, Cookies & Cache") }
                    }
                }
            }
            item {
                Text("Per-Site Permissions (${sitePermissions.size})", style = MaterialTheme.typography.titleMedium)
            }
            items(sitePermissions, key = { it.origin }) { perm ->
                Card {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(perm.origin, fontWeight = FontWeight.SemiBold)
                            Text(
                                "Location: ${perm.locationAllowed} • Camera: ${perm.cameraAllowed} • Mic: ${perm.microphoneAllowed}",
                                style = MaterialTheme.typography.labelSmall
                            )
                        }
                        IconButton(onClick = { onDeletePermission(perm.origin) }) {
                            Icon(Icons.Default.Delete, contentDescription = "Reset site permission")
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AboutScreen(onBack: () -> Unit) {
    BackHandler(onBack = onBack)
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("About NIMACT Browser") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text("NIMACT Browser", style = MaterialTheme.typography.headlineMedium)
            Text("Version: 1.0.0", style = MaterialTheme.typography.titleMedium)
            Text("Developer: NIMACT", style = MaterialTheme.typography.bodyLarge)
            Text(
                "Engine: Chromium-based Android WebView (System WebView)",
                style = MaterialTheme.typography.bodyMedium
            )
            Text(
                "Storage: Local Room SQLite + Hardware-Backed Android Keystore (AES-256-GCM)",
                style = MaterialTheme.typography.bodyMedium
            )
            Text(
                "Optional Cloud Sync: End-to-End Encrypted Sync API",
                style = MaterialTheme.typography.bodyMedium
            )
        }
    }
}

@Composable
private fun SettingsSectionCard(title: String, content: @Composable () -> Unit) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            content()
        }
    }
}

@Composable
private fun SettingToggle(label: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
