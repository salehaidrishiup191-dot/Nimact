package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AssistChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.browser.BrowserTab
import com.example.browser.FindInPageState
import com.example.browser.SearchEngineHelper
import com.example.browser.SecurityState
import com.example.data.db.BookmarkEntity
import com.example.data.db.HistoryEntity
import com.example.data.db.PasswordEntity
import com.example.ui.theme.NimactDangerRed
import com.example.ui.theme.NimactSecureGreen
import com.example.ui.theme.NimactWarningAmber

@Composable
fun BrowserTopBar(
    activeTab: BrowserTab,
    isBookmarked: Boolean,
    showBookmarksBar: Boolean,
    bookmarks: List<BookmarkEntity>,
    searchSuggestions: List<String>,
    historySuggestions: List<HistoryEntity>,
    findInPageState: FindInPageState,
    matchingPasswords: List<Pair<PasswordEntity, String>>,
    tabCount: Int,
    onNavigate: (String) -> Unit,
    onQueryChanged: (String) -> Unit,
    onReloadOrStop: () -> Unit,
    onHome: () -> Unit,
    onToggleBookmark: () -> Unit,
    onOpenTabs: () -> Unit,
    onOpenMenu: () -> Unit,
    onVoiceSearch: () -> Unit,
    onInspectSecurity: () -> Unit,
    onFindQueryChange: (String) -> Unit,
    onFindNext: (Boolean) -> Unit,
    onCloseFind: () -> Unit,
    onAutofillCredential: (String, String) -> Unit
) {
    val focusManager = LocalFocusManager.current
    var omniboxText by remember(activeTab.id) {
        mutableStateOf(if (SearchEngineHelper.isInternalPage(activeTab.url)) "" else activeTab.url)
    }
    var isFocused by remember { mutableStateOf(false) }

    LaunchedEffect(activeTab.url, isFocused) {
        if (!isFocused) {
            omniboxText = if (SearchEngineHelper.isInternalPage(activeTab.url)) "" else activeTab.url
        }
    }

    Surface(
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 3.dp
    ) {
        Column(modifier = Modifier.statusBarsPadding()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = onHome,
                    modifier = Modifier.testTag("top_home_button")
                ) {
                    Icon(Icons.Default.Home, contentDescription = "Home")
                }

                // Omnibox Pill
                Surface(
                    shape = RoundedCornerShape(24.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier
                        .weight(1f)
                        .height(44.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = 10.dp)
                    ) {
                        IconButton(
                            onClick = onInspectSecurity,
                            modifier = Modifier.size(30.dp)
                        ) {
                            when {
                                activeTab.isPrivate -> Icon(
                                    Icons.Default.Shield,
                                    contentDescription = "Private session",
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp)
                                )
                                activeTab.securityState == SecurityState.SECURE_HTTPS -> Icon(
                                    Icons.Default.Lock,
                                    contentDescription = "Secure HTTPS",
                                    tint = NimactSecureGreen,
                                    modifier = Modifier.size(18.dp)
                                )
                                activeTab.securityState == SecurityState.CERT_WARNING -> Icon(
                                    Icons.Default.Warning,
                                    contentDescription = "Certificate warning",
                                    tint = NimactDangerRed,
                                    modifier = Modifier.size(18.dp)
                                )
                                activeTab.securityState == SecurityState.INSECURE_HTTP -> Icon(
                                    Icons.Default.LockOpen,
                                    contentDescription = "Not secure HTTP",
                                    tint = NimactWarningAmber,
                                    modifier = Modifier.size(18.dp)
                                )
                                else -> Icon(
                                    Icons.Default.Search,
                                    contentDescription = "Search",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }

                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .padding(horizontal = 6.dp),
                            contentAlignment = Alignment.CenterStart
                        ) {
                            if (omniboxText.isEmpty()) {
                                Text(
                                    text = if (activeTab.isPrivate) "Private search or URL" else "Search or type URL",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            BasicTextField(
                                value = omniboxText,
                                onValueChange = {
                                    omniboxText = it
                                    onQueryChanged(it)
                                },
                                singleLine = true,
                                textStyle = MaterialTheme.typography.bodyMedium.copy(
                                    color = MaterialTheme.colorScheme.onSurface
                                ),
                                cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Go),
                                keyboardActions = KeyboardActions(
                                    onGo = {
                                        onNavigate(omniboxText)
                                        focusManager.clearFocus()
                                    }
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("omnibox_input")
                                    .onFocusChanged { focusState ->
                                        isFocused = focusState.isFocused
                                    }
                            )
                        }

                        if (isFocused && omniboxText.isNotEmpty()) {
                            IconButton(
                                onClick = {
                                    omniboxText = ""
                                    onQueryChanged("")
                                },
                                modifier = Modifier.size(28.dp)
                            ) {
                                Icon(Icons.Default.Close, contentDescription = "Clear", modifier = Modifier.size(16.dp))
                            }
                        } else if (!SearchEngineHelper.isInternalPage(activeTab.url)) {
                            IconButton(
                                onClick = onReloadOrStop,
                                modifier = Modifier.size(30.dp)
                            ) {
                                Icon(
                                    if (activeTab.isLoading) Icons.Default.Close else Icons.Default.Refresh,
                                    contentDescription = if (activeTab.isLoading) "Stop" else "Reload",
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        } else {
                            IconButton(
                                onClick = onVoiceSearch,
                                modifier = Modifier.size(30.dp)
                            ) {
                                Icon(Icons.Default.Mic, contentDescription = "Voice search", modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                }

                if (!SearchEngineHelper.isInternalPage(activeTab.url)) {
                    IconButton(
                        onClick = onToggleBookmark,
                        modifier = Modifier.testTag("bookmark_star_button")
                    ) {
                        Icon(
                            if (isBookmarked) Icons.Default.Bookmark else Icons.Default.BookmarkBorder,
                            contentDescription = "Bookmark page",
                            tint = if (isBookmarked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                // Tab count pill button
                Box(
                    modifier = Modifier
                        .padding(horizontal = 4.dp)
                        .size(width = 32.dp, height = 32.dp)
                        .clickable(onClick = onOpenTabs)
                        .testTag("tab_switcher_button"),
                    contentAlignment = Alignment.Center
                ) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        border = androidx.compose.foundation.BorderStroke(
                            1.8.dp,
                            MaterialTheme.colorScheme.onSurface
                        ),
                        color = MaterialTheme.colorScheme.surface,
                        modifier = Modifier.size(24.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = tabCount.toString(),
                                style = MaterialTheme.typography.labelSmall
                            )
                        }
                    }
                }

                IconButton(
                    onClick = onOpenMenu,
                    modifier = Modifier.testTag("browser_menu_button")
                ) {
                    Icon(Icons.Default.MoreVert, contentDescription = "More options")
                }
            }

            if (activeTab.isLoading) {
                LinearProgressIndicator(
                    progress = { (activeTab.progress.coerceIn(5, 100)) / 100f },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(2.5.dp)
                )
            }

            // Bookmarks Toolbar
            if (showBookmarksBar && bookmarks.isNotEmpty()) {
                LazyRow(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f))
                        .padding(horizontal = 10.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(bookmarks.filter { it.showOnToolbar }.ifEmpty { bookmarks.take(8) }) { bm ->
                        AssistChip(
                            onClick = { onNavigate(bm.url) },
                            label = {
                                Text(
                                    text = bm.title.take(18),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        )
                    }
                }
            }

            // Saved Password Autofill Banner
            if (matchingPasswords.isNotEmpty() && !SearchEngineHelper.isInternalPage(activeTab.url)) {
                LazyRow(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f))
                        .padding(horizontal = 12.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    items(matchingPasswords) { (entity, rawPwd) ->
                        AssistChip(
                            onClick = { onAutofillCredential(entity.username, rawPwd) },
                            label = { Text("Fill ${entity.username}") },
                            leadingIcon = {
                                Icon(Icons.Default.Key, contentDescription = null, modifier = Modifier.size(16.dp))
                            }
                        )
                    }
                }
            }

            // Find in Page Bar
            if (findInPageState.isActive) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = findInPageState.query,
                        onValueChange = onFindQueryChange,
                        placeholder = { Text("Find in page") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "${findInPageState.activeMatchIndex}/${findInPageState.totalMatches}",
                        style = MaterialTheme.typography.labelSmall
                    )
                    IconButton(onClick = { onFindNext(false) }) {
                        Icon(Icons.Default.ArrowUpward, contentDescription = "Previous match")
                    }
                    IconButton(onClick = { onFindNext(true) }) {
                        Icon(Icons.Default.ArrowDownward, contentDescription = "Next match")
                    }
                    IconButton(onClick = onCloseFind) {
                        Icon(Icons.Default.Close, contentDescription = "Close find")
                    }
                }
            }

            // Omnibox Live Search & History Suggestions Dropdown
            if (isFocused && (searchSuggestions.isNotEmpty() || historySuggestions.isNotEmpty())) {
                Surface(
                    tonalElevation = 6.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(vertical = 4.dp)) {
                        historySuggestions.take(3).forEach { hist ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        onNavigate(hist.url)
                                        focusManager.clearFocus()
                                    }
                                    .padding(horizontal = 16.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    Icons.Default.History,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(hist.title, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text(
                                        hist.url,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                        if (historySuggestions.isNotEmpty() && searchSuggestions.isNotEmpty()) {
                            HorizontalDivider()
                        }
                        searchSuggestions.take(5).forEach { suggestion ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        onNavigate(suggestion)
                                        focusManager.clearFocus()
                                    }
                                    .padding(horizontal = 16.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    Icons.Default.Search,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(Modifier.width(12.dp))
                                Text(suggestion, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }
                }
            }
        }
    }
}
