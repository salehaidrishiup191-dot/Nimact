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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Extension
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.example.data.db.AutofillProfileEntity
import com.example.data.db.BrowserExtensionEntity
import com.example.data.db.BrowserSettingsEntity
import com.example.data.db.PasswordEntity
import java.util.UUID

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VaultScreen(
    settings: BrowserSettingsEntity,
    isUnlocked: Boolean,
    passwords: List<PasswordEntity>,
    autofillProfiles: List<AutofillProfileEntity>,
    decryptPassword: (PasswordEntity) -> String,
    onUnlock: (String) -> Boolean,
    onSetMasterPassphrase: (String) -> Unit,
    onDisableMasterPassphrase: () -> Unit,
    onSavePassword: (String, String, String, String) -> Unit,
    onUpdatePassword: (PasswordEntity, String?) -> Unit,
    onDeletePassword: (Long) -> Unit,
    onSaveProfile: (String, String, String, String, String, String, String, String, String, String, String) -> Unit,
    onDeleteProfile: (AutofillProfileEntity) -> Unit,
    onAutofillProfileNow: (AutofillProfileEntity) -> Unit,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)

    var selectedTab by remember { mutableIntStateOf(0) }
    var unlockInput by remember { mutableStateOf("") }
    var unlockError by remember { mutableStateOf(false) }
    var showAddPasswordDialog by remember { mutableStateOf(false) }
    var editingPassword by remember { mutableStateOf<PasswordEntity?>(null) }
    var showAddProfileDialog by remember { mutableStateOf(false) }
    var showMasterSetupDialog by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Passwords & Autofill") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    if (isUnlocked) {
                        IconButton(onClick = { showMasterSetupDialog = true }) {
                            Icon(Icons.Default.Lock, contentDescription = "Master authentication")
                        }
                        IconButton(onClick = {
                            if (selectedTab == 0) showAddPasswordDialog = true
                            else showAddProfileDialog = true
                        }) {
                            Icon(Icons.Default.Add, contentDescription = "Add entry")
                        }
                    }
                }
            )
        }
    ) { padding ->
        if (settings.masterLockEnabled && !isUnlocked) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Icon(Icons.Default.Lock, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Spacer(Modifier.height(12.dp))
                Text("Unlock NIMACT Vault", style = MaterialTheme.typography.headlineMedium)
                Spacer(Modifier.height(6.dp))
                Text(
                    "Enter your master passphrase to decrypt saved passwords stored via Android Keystore.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(16.dp))
                OutlinedTextField(
                    value = unlockInput,
                    onValueChange = {
                        unlockInput = it
                        unlockError = false
                    },
                    label = { Text("Master Passphrase") },
                    visualTransformation = PasswordVisualTransformation(),
                    isError = unlockError,
                    singleLine = true
                )
                if (unlockError) {
                    Text("Incorrect passphrase", color = MaterialTheme.colorScheme.error)
                }
                Spacer(Modifier.height(12.dp))
                Button(onClick = {
                    if (!onUnlock(unlockInput)) unlockError = true
                }) {
                    Text("Unlock")
                }
            }
            return@Scaffold
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            TabRow(selectedTabIndex = selectedTab) {
                Tab(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    text = { Text("Passwords (${passwords.size})") },
                    icon = { Icon(Icons.Default.Key, contentDescription = null) }
                )
                Tab(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    text = { Text("Autofill (${autofillProfiles.size})") },
                    icon = { Icon(Icons.Default.Person, contentDescription = null) }
                )
            }

            if (selectedTab == 0) {
                var query by remember { mutableStateOf("") }
                val filtered = remember(passwords, query) {
                    if (query.isBlank()) passwords
                    else passwords.filter {
                        it.domain.contains(query, ignoreCase = true) ||
                            it.username.contains(query, ignoreCase = true)
                    }
                }
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = { Text("Search saved accounts") },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp)
                )
                LazyColumn(
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(filtered, key = { it.id }) { item ->
                        var revealed by remember(item.id) { mutableStateOf(false) }
                        Card(modifier = Modifier.fillMaxWidth()) {
                            Column(modifier = Modifier.padding(14.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(item.domain, style = MaterialTheme.typography.titleMedium)
                                        Text(item.username, style = MaterialTheme.typography.bodyMedium)
                                        Text(
                                            text = if (revealed) decryptPassword(item) else "••••••••••••",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                    IconButton(onClick = { revealed = !revealed }) {
                                        Icon(
                                            if (revealed) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                            contentDescription = "Reveal password"
                                        )
                                    }
                                    IconButton(onClick = { editingPassword = item }) {
                                        Icon(Icons.Default.Edit, contentDescription = "Edit password")
                                    }
                                    IconButton(onClick = { onDeletePassword(item.id) }) {
                                        Icon(Icons.Default.Delete, contentDescription = "Delete password")
                                    }
                                }
                            }
                        }
                    }
                }
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(autofillProfiles, key = { it.id }) { profile ->
                        Card(modifier = Modifier.fillMaxWidth()) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        profile.label,
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.weight(1f)
                                    )
                                    OutlinedButton(onClick = {
                                        onAutofillProfileNow(profile)
                                        onBack()
                                    }) {
                                        Text("Fill Page")
                                    }
                                    IconButton(onClick = { onDeleteProfile(profile) }) {
                                        Icon(Icons.Default.Delete, contentDescription = "Delete profile")
                                    }
                                }
                                Text("${profile.fullName} • ${profile.email}", style = MaterialTheme.typography.bodyMedium)
                                Text("${profile.phone} • ${profile.streetAddress}, ${profile.city}", style = MaterialTheme.typography.bodySmall)
                                if (profile.cardLast4.isNotBlank()) {
                                    Text(
                                        "Encrypted Card: •••• ${profile.cardLast4} (Exp ${profile.cardExpiry})",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAddPasswordDialog || editingPassword != null) {
        val existing = editingPassword
        var domain by remember(existing) { mutableStateOf(existing?.domain ?: "") }
        var username by remember(existing) { mutableStateOf(existing?.username ?: "") }
        var rawPwd by remember(existing) {
            mutableStateOf(if (existing != null) decryptPassword(existing) else "")
        }
        AlertDialog(
            onDismissRequest = {
                showAddPasswordDialog = false
                editingPassword = null
            },
            title = { Text(if (existing == null) "Save Credential" else "Edit Credential") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = domain, onValueChange = { domain = it }, label = { Text("Domain (e.g. github.com)") }, singleLine = true)
                    OutlinedTextField(value = username, onValueChange = { username = it }, label = { Text("Username / Email") }, singleLine = true)
                    OutlinedTextField(
                        value = rawPwd,
                        onValueChange = { rawPwd = it },
                        label = { Text("Password") },
                        visualTransformation = PasswordVisualTransformation(),
                        singleLine = true
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    if (domain.isNotBlank() && username.isNotBlank() && rawPwd.isNotBlank()) {
                        if (existing == null) {
                            onSavePassword(domain.trim(), "https://${domain.trim()}", username.trim(), rawPwd)
                        } else {
                            onUpdatePassword(existing.copy(domain = domain.trim(), username = username.trim()), rawPwd)
                        }
                    }
                    showAddPasswordDialog = false
                    editingPassword = null
                }) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = {
                    showAddPasswordDialog = false
                    editingPassword = null
                }) { Text("Cancel") }
            }
        )
    }

    if (showAddProfileDialog) {
        var label by remember { mutableStateOf("Personal") }
        var fullName by remember { mutableStateOf("") }
        var email by remember { mutableStateOf("") }
        var phone by remember { mutableStateOf("") }
        var street by remember { mutableStateOf("") }
        var city by remember { mutableStateOf("") }
        var postal by remember { mutableStateOf("") }
        var country by remember { mutableStateOf("") }
        var includePayment by remember { mutableStateOf(false) }
        var cardNumber by remember { mutableStateOf("") }
        var cardExpiry by remember { mutableStateOf("") }

        AlertDialog(
            onDismissRequest = { showAddProfileDialog = false },
            title = { Text("Add Autofill Profile") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedTextField(value = label, onValueChange = { label = it }, label = { Text("Label") }, singleLine = true)
                    OutlinedTextField(value = fullName, onValueChange = { fullName = it }, label = { Text("Full Name") }, singleLine = true)
                    OutlinedTextField(value = email, onValueChange = { email = it }, label = { Text("Email") }, singleLine = true)
                    OutlinedTextField(value = phone, onValueChange = { phone = it }, label = { Text("Phone") }, singleLine = true)
                    OutlinedTextField(value = street, onValueChange = { street = it }, label = { Text("Street Address") }, singleLine = true)
                    OutlinedTextField(value = city, onValueChange = { city = it }, label = { Text("City") }, singleLine = true)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = includePayment, onCheckedChange = { includePayment = it })
                        Text("Consent to Keystore-encrypted card storage")
                    }
                    if (includePayment) {
                        OutlinedTextField(value = cardNumber, onValueChange = { cardNumber = it }, label = { Text("Card Number") }, singleLine = true)
                        OutlinedTextField(value = cardExpiry, onValueChange = { cardExpiry = it }, label = { Text("MM/YY") }, singleLine = true)
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    onSaveProfile(
                        label, fullName, email, phone, street, city, postal, country,
                        if (includePayment) cardNumber else "",
                        if (includePayment) cardExpiry else "",
                        fullName
                    )
                    showAddProfileDialog = false
                }) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { showAddProfileDialog = false }) { Text("Cancel") }
            }
        )
    }

    if (showMasterSetupDialog) {
        var newPass by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showMasterSetupDialog = false },
            title = { Text("Master Vault Authentication") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        if (settings.masterLockEnabled) "Master lock is active. Set a new passphrase or disable lock."
                        else "Require a master passphrase before viewing or editing saved passwords."
                    )
                    OutlinedTextField(
                        value = newPass,
                        onValueChange = { newPass = it },
                        label = { Text("Master Passphrase") },
                        visualTransformation = PasswordVisualTransformation(),
                        singleLine = true
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    if (newPass.length >= 4) onSetMasterPassphrase(newPass)
                    showMasterSetupDialog = false
                }) { Text("Enable / Update") }
            },
            dismissButton = {
                Row {
                    if (settings.masterLockEnabled) {
                        TextButton(onClick = {
                            onDisableMasterPassphrase()
                            showMasterSetupDialog = false
                        }) { Text("Disable") }
                    }
                    TextButton(onClick = { showMasterSetupDialog = false }) { Text("Cancel") }
                }
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExtensionsScreen(
    extensions: List<BrowserExtensionEntity>,
    onToggleExtension: (BrowserExtensionEntity, Boolean) -> Unit,
    onInstallExtension: (BrowserExtensionEntity) -> Unit,
    onDeleteExtension: (String) -> Unit,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)

    var showInstallDialog by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Extensions") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    IconButton(onClick = { showInstallDialog = true }) {
                        Icon(Icons.Default.Add, contentDescription = "Install extension")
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
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("Android WebView Extension Architecture", style = MaterialTheme.typography.titleMedium)
                        Text(
                            "Android WebView does not natively support Chrome Web Store CRX packages or chrome.tabs/chrome.webRequest background service workers. NIMACT implements a transparent WebView UserScript & Content-Script Extension Engine with explicit per-extension permissions.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            items(extensions, key = { it.id }) { ext ->
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.Extension, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Spacer(Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text("${ext.name} (v${ext.version})", style = MaterialTheme.typography.titleMedium)
                                Text("By ${ext.author} • Match: ${ext.matchPattern}", style = MaterialTheme.typography.labelSmall)
                            }
                            Switch(
                                checked = ext.enabled,
                                onCheckedChange = { onToggleExtension(ext, it) }
                            )
                        }
                        Text(ext.description, style = MaterialTheme.typography.bodyMedium)
                        Text(
                            "Permissions: ${ext.permissionsSummary}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.secondary
                        )
                        if (!ext.isBuiltIn) {
                            OutlinedButton(onClick = { onDeleteExtension(ext.id) }) {
                                Text("Remove Extension")
                            }
                        }
                    }
                }
            }
        }
    }

    if (showInstallDialog) {
        var name by remember { mutableStateOf("") }
        var desc by remember { mutableStateOf("") }
        var pattern by remember { mutableStateOf("*") }
        var script by remember { mutableStateOf("(function(){ /* your JS */ })();") }

        AlertDialog(
            onDismissRequest = { showInstallDialog = false },
            title = { Text("Install NIMACT Content Script") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Extension Name") }, singleLine = true)
                    OutlinedTextField(value = desc, onValueChange = { desc = it }, label = { Text("Description") }, singleLine = true)
                    OutlinedTextField(value = pattern, onValueChange = { pattern = it }, label = { Text("Host Match (* or domain.com)") }, singleLine = true)
                    OutlinedTextField(value = script, onValueChange = { script = it }, label = { Text("JavaScript Payload") }, minLines = 3)
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    if (name.isNotBlank() && script.isNotBlank()) {
                        onInstallExtension(
                            BrowserExtensionEntity(
                                id = "user_${UUID.randomUUID()}",
                                name = name.trim(),
                                version = "1.0.0",
                                description = desc.ifBlank { "User-installed content script" },
                                author = "Local Developer",
                                permissionsSummary = "Inject JS on '${pattern.ifBlank { "*" }}'",
                                matchPattern = pattern.ifBlank { "*" },
                                jsPayload = script,
                                enabled = true,
                                isBuiltIn = false
                            )
                        )
                    }
                    showInstallDialog = false
                }) { Text("Install") }
            },
            dismissButton = {
                TextButton(onClick = { showInstallDialog = false }) { Text("Cancel") }
            }
        )
    }
}
