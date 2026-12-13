package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.browser.BrowserTab
import com.example.data.db.RecentlyClosedTabEntity
import com.example.data.db.TabGroupEntity

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TabsSheetScreen(
    tabs: List<BrowserTab>,
    activeTabId: String,
    tabGroups: List<TabGroupEntity>,
    recentlyClosed: List<RecentlyClosedTabEntity>,
    onBack: () -> Unit,
    onSelectTab: (String) -> Unit,
    onNewTab: (Boolean) -> Unit,
    onCloseTab: (String) -> Unit,
    onDuplicateTab: (String) -> Unit,
    onTogglePin: (String) -> Unit,
    onToggleMute: (String) -> Unit,
    onMoveTab: (Int, Int) -> Unit,
    onCreateGroup: (String, String, Long) -> Unit,
    onReopenLastClosed: () -> Unit,
    onRestoreClosed: (RecentlyClosedTabEntity) -> Unit,
    onCloseAllPrivate: () -> Unit
) {
    BackHandler(onBack = onBack)

    var showPrivateOnly by remember { mutableStateOf(false) }
    var groupTargetTabId by remember { mutableStateOf<String?>(null) }

    val filteredTabs = remember(tabs, showPrivateOnly) {
        tabs.filter { it.isPrivate == showPrivateOnly }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Tabs (${tabs.size})") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    if (recentlyClosed.isNotEmpty()) {
                        IconButton(onClick = {
                            onReopenLastClosed()
                            onBack()
                        }) {
                            Icon(Icons.Default.Restore, contentDescription = "Reopen closed tab")
                        }
                    }
                    IconButton(
                        onClick = {
                            onNewTab(showPrivateOnly)
                            onBack()
                        },
                        modifier = Modifier.testTag("tabs_add_button")
                    ) {
                        Icon(Icons.Default.Add, contentDescription = "New tab")
                    }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                FilterChip(
                    selected = !showPrivateOnly,
                    onClick = { showPrivateOnly = false },
                    label = { Text("Standard (${tabs.count { !it.isPrivate }})") }
                )
                FilterChip(
                    selected = showPrivateOnly,
                    onClick = { showPrivateOnly = true },
                    leadingIcon = { Icon(Icons.Default.Shield, contentDescription = null, modifier = Modifier.size(16.dp)) },
                    label = { Text("Private (${tabs.count { it.isPrivate }})") }
                )
                Spacer(Modifier.weight(1f))
                if (showPrivateOnly && tabs.any { it.isPrivate }) {
                    OutlinedButton(onClick = onCloseAllPrivate) {
                        Icon(Icons.Default.DeleteSweep, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Clear")
                    }
                }
            }

            LazyColumn(
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.weight(1f)
            ) {
                itemsIndexed(filteredTabs, key = { _, t -> t.id }) { idx, tab ->
                    val globalIndex = tabs.indexOfFirst { it.id == tab.id }
                    val group = tabGroups.find { it.id == tab.groupId }
                    val isActive = tab.id == activeTabId

                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                onSelectTab(tab.id)
                                onBack()
                            },
                        border = if (isActive) BorderStroke(2.dp, MaterialTheme.colorScheme.primary) else null,
                        colors = CardDefaults.cardColors(
                            containerColor = if (tab.isPrivate) MaterialTheme.colorScheme.surfaceVariant else MaterialTheme.colorScheme.surface
                        )
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                if (group != null) {
                                    Surface(
                                        shape = RoundedCornerShape(6.dp),
                                        color = Color(group.colorHex).copy(alpha = 0.2f),
                                        modifier = Modifier.padding(end = 8.dp)
                                    ) {
                                        Text(
                                            text = group.name,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = Color(group.colorHex),
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                        )
                                    }
                                }
                                if (tab.isPinned) {
                                    Icon(
                                        Icons.Default.PushPin,
                                        contentDescription = "Pinned",
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier
                                            .size(16.dp)
                                            .padding(end = 4.dp)
                                    )
                                }
                                Text(
                                    text = tab.title.ifBlank { "New Tab" },
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = if (isActive) FontWeight.Bold else FontWeight.Medium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                IconButton(
                                    onClick = { onCloseTab(tab.id) },
                                    modifier = Modifier.size(32.dp)
                                ) {
                                    Icon(Icons.Default.Close, contentDescription = "Close tab", modifier = Modifier.size(18.dp))
                                }
                            }
                            Text(
                                text = tab.url,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(Modifier.height(6.dp))
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                IconButton(
                                    onClick = { onTogglePin(tab.id) },
                                    modifier = Modifier.size(34.dp)
                                ) {
                                    Icon(
                                        Icons.Default.PushPin,
                                        contentDescription = "Pin tab",
                                        tint = if (tab.isPinned) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                                IconButton(
                                    onClick = { onToggleMute(tab.id) },
                                    modifier = Modifier.size(34.dp)
                                ) {
                                    Icon(
                                        if (tab.isMuted) Icons.AutoMirrored.Filled.VolumeOff else Icons.AutoMirrored.Filled.VolumeUp,
                                        contentDescription = "Mute tab",
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                                IconButton(
                                    onClick = { onDuplicateTab(tab.id) },
                                    modifier = Modifier.size(34.dp)
                                ) {
                                    Icon(Icons.Default.ContentCopy, contentDescription = "Duplicate tab", modifier = Modifier.size(18.dp))
                                }
                                IconButton(
                                    onClick = { groupTargetTabId = tab.id },
                                    modifier = Modifier.size(34.dp)
                                ) {
                                    Icon(Icons.Default.Folder, contentDescription = "Group tab", modifier = Modifier.size(18.dp))
                                }
                                if (globalIndex > 0) {
                                    IconButton(
                                        onClick = { onMoveTab(globalIndex, globalIndex - 1) },
                                        modifier = Modifier.size(34.dp)
                                    ) {
                                        Icon(Icons.Default.ArrowUpward, contentDescription = "Move tab up", modifier = Modifier.size(18.dp))
                                    }
                                }
                                if (globalIndex in 0 until tabs.lastIndex) {
                                    IconButton(
                                        onClick = { onMoveTab(globalIndex, globalIndex + 1) },
                                        modifier = Modifier.size(34.dp)
                                    ) {
                                        Icon(Icons.Default.ArrowDownward, contentDescription = "Move tab down", modifier = Modifier.size(18.dp))
                                    }
                                }
                            }
                        }
                    }
                }

                if (!showPrivateOnly && recentlyClosed.isNotEmpty()) {
                    item {
                        Spacer(Modifier.height(10.dp))
                        Text(
                            text = "Recently Closed Tabs",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    itemsIndexed(recentlyClosed.take(6)) { _, closed ->
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            tonalElevation = 1.dp,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    onRestoreClosed(closed)
                                    onBack()
                                }
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Default.Restore, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(closed.title, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text(
                                        closed.url,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }
            }

            if (filteredTabs.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Button(onClick = {
                        onNewTab(showPrivateOnly)
                        onBack()
                    }) {
                        Text(if (showPrivateOnly) "Open Private Tab" else "Open New Tab")
                    }
                }
            }
        }
    }

    groupTargetTabId?.let { tid ->
        var groupName by remember { mutableStateOf("Work") }
        var selectedColor by remember { mutableStateOf(0xFF2451E8L) }
        AlertDialog(
            onDismissRequest = { groupTargetTabId = null },
            title = { Text("Create Tab Group") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = groupName,
                        onValueChange = { groupName = it },
                        label = { Text("Group Name") },
                        singleLine = true
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        listOf(0xFF2451E8L, 0xFF6D4AFFL, 0xFF14B876L, 0xFFD97706L, 0xFFE11D48L).forEach { colorHex ->
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = Color(colorHex),
                                border = if (selectedColor == colorHex) BorderStroke(3.dp, MaterialTheme.colorScheme.onSurface) else null,
                                modifier = Modifier
                                    .size(30.dp)
                                    .clickable { selectedColor = colorHex }
                            ) {}
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    onCreateGroup(tid, groupName.ifBlank { "Group" }, selectedColor)
                    groupTargetTabId = null
                }) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { groupTargetTabId = null }) { Text("Cancel") }
            }
        )
    }
}
