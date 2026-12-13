package com.example.data

import com.example.data.db.AutofillProfileEntity
import com.example.data.db.BookmarkDao
import com.example.data.db.BookmarkEntity
import com.example.data.db.BookmarkFolderEntity
import com.example.data.db.BrowserExtensionEntity
import com.example.data.db.BrowserSettingsEntity
import com.example.data.db.DownloadDao
import com.example.data.db.DownloadEntity
import com.example.data.db.HistoryDao
import com.example.data.db.HistoryEntity
import com.example.data.db.HomepageShortcutEntity
import com.example.data.db.NimactDatabase
import com.example.data.db.PasswordEntity
import com.example.data.db.RecentlyClosedTabEntity
import com.example.data.db.SavedTabEntity
import com.example.data.db.SessionDao
import com.example.data.db.SettingsDao
import com.example.data.db.ShortcutAndExtensionDao
import com.example.data.db.SitePermissionEntity
import com.example.data.db.TabGroupEntity
import com.example.data.db.VaultDao
import com.example.security.CryptoVault
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class NimactRepository(private val db: NimactDatabase) {
    private val bookmarkDao: BookmarkDao = db.bookmarkDao()
    private val historyDao: HistoryDao = db.historyDao()
    private val downloadDao: DownloadDao = db.downloadDao()
    private val settingsDao: SettingsDao = db.settingsDao()
    private val sessionDao: SessionDao = db.sessionDao()
    private val vaultDao: VaultDao = db.vaultDao()
    private val shortcutExtDao: ShortcutAndExtensionDao = db.shortcutAndExtensionDao()

    val bookmarks: Flow<List<BookmarkEntity>> = bookmarkDao.observeBookmarks()
    val bookmarkFolders: Flow<List<BookmarkFolderEntity>> = bookmarkDao.observeFolders()
    val history: Flow<List<HistoryEntity>> = historyDao.observeHistory()
    val frequentSites: Flow<List<HistoryEntity>> = historyDao.observeFrequentSites()
    val downloads: Flow<List<DownloadEntity>> = downloadDao.observeDownloads()
    val settings: Flow<BrowserSettingsEntity> = settingsDao.observeSettings().map {
        it ?: BrowserSettingsEntity()
    }
    val savedTabs: Flow<List<SavedTabEntity>> = sessionDao.observeTabs()
    val tabGroups: Flow<List<TabGroupEntity>> = sessionDao.observeTabGroups()
    val recentlyClosedTabs: Flow<List<RecentlyClosedTabEntity>> = sessionDao.observeRecentlyClosed()
    val passwords: Flow<List<PasswordEntity>> = vaultDao.observePasswords()
    val autofillProfiles: Flow<List<AutofillProfileEntity>> = vaultDao.observeAutofillProfiles()
    val sitePermissions: Flow<List<SitePermissionEntity>> = vaultDao.observeSitePermissions()
    val shortcuts: Flow<List<HomepageShortcutEntity>> = shortcutExtDao.observeShortcuts()
    val extensions: Flow<List<BrowserExtensionEntity>> = shortcutExtDao.observeExtensions()

    suspend fun ensureDefaultsSeeded() {
        if (settingsDao.getSettingsOnce() == null) {
            settingsDao.saveSettings(BrowserSettingsEntity())
        }
        if (shortcutExtDao.countShortcuts() == 0) {
            val defaults = listOf(
                HomepageShortcutEntity(title = "Google", url = "https://www.google.com", accentHex = 0xFF2451E8, position = 0),
                HomepageShortcutEntity(title = "YouTube", url = "https://www.youtube.com", accentHex = 0xFFE11D48, position = 1),
                HomepageShortcutEntity(title = "Wikipedia", url = "https://www.wikipedia.org", accentHex = 0xFF475569, position = 2),
                HomepageShortcutEntity(title = "GitHub", url = "https://github.com", accentHex = 0xFF1E293B, position = 3),
                HomepageShortcutEntity(title = "Amazon", url = "https://www.amazon.com", accentHex = 0xFFD97706, position = 4),
                HomepageShortcutEntity(title = "ChatGPT", url = "https://chatgpt.com", accentHex = 0xFF059669, position = 5)
            )
            defaults.forEach { shortcutExtDao.insertShortcut(it) }
        }
        if (shortcutExtDao.countExtensions() == 0) {
            val builtIns = listOf(
                BrowserExtensionEntity(
                    id = "nimact_reader_enhancer",
                    name = "NIMACT Night & Reader Enhancer",
                    version = "1.0.0",
                    description = "Improves article contrast and strips sticky overlay banners on compatible webpages via WebView content injection.",
                    author = "NIMACT",
                    permissionsSummary = "Read and modify page styling on visited sites",
                    matchPattern = "*",
                    jsPayload = """
                        (function(){
                          var overlays = document.querySelectorAll('[class*="cookie-banner"],[id*="cookie-banner"]');
                          overlays.forEach(function(el){ el.style.display='none'; });
                        })();
                    """.trimIndent(),
                    enabled = false,
                    isBuiltIn = true
                ),
                BrowserExtensionEntity(
                    id = "nimact_tracker_shield",
                    name = "NIMACT Script Tracker Guard",
                    version = "1.0.0",
                    description = "Blocks common analytics beacons and navigator.sendBeacon tracking calls inside WebView tabs.",
                    author = "NIMACT",
                    permissionsSummary = "Intercept page beacon APIs",
                    matchPattern = "*",
                    jsPayload = """
                        (function(){
                          if (navigator && navigator.sendBeacon) {
                            navigator.sendBeacon = function(){ return false; };
                          }
                        })();
                    """.trimIndent(),
                    enabled = true,
                    isBuiltIn = true
                )
            )
            builtIns.forEach { shortcutExtDao.upsertExtension(it) }
        }
    }

    // Settings
    suspend fun getSettingsOnce(): BrowserSettingsEntity =
        settingsDao.getSettingsOnce() ?: BrowserSettingsEntity().also { settingsDao.saveSettings(it) }

    suspend fun updateSettings(transform: (BrowserSettingsEntity) -> BrowserSettingsEntity) {
        val current = getSettingsOnce()
        settingsDao.saveSettings(transform(current))
    }

    suspend fun resetSettings() {
        settingsDao.saveSettings(BrowserSettingsEntity())
    }

    // History
    suspend fun recordVisit(title: String, url: String) {
        if (url.isBlank() || url.startsWith("nimact://")) return
        val existing = historyDao.findByUrl(url)
        val cleanTitle = title.ifBlank { url }
        if (existing != null) {
            historyDao.update(
                existing.copy(
                    title = cleanTitle,
                    visitCount = existing.visitCount + 1,
                    lastVisitedAt = System.currentTimeMillis()
                )
            )
        } else {
            historyDao.insert(HistoryEntity(title = cleanTitle, url = url))
        }
    }

    suspend fun searchHistorySuggestions(query: String): List<HistoryEntity> =
        if (query.isBlank()) emptyList() else historyDao.searchHistorySuggestions(query)

    suspend fun deleteHistoryItem(id: Long) = historyDao.deleteById(id)
    suspend fun deleteHistoryItems(ids: List<Long>) = historyDao.deleteByIds(ids)
    suspend fun clearHistory() = historyDao.clearAll()

    // Bookmarks
    suspend fun isBookmarked(url: String): Boolean = bookmarkDao.findByUrl(url) != null

    suspend fun toggleBookmark(title: String, url: String, folderId: Long? = null, showOnToolbar: Boolean = false): Boolean {
        val existing = bookmarkDao.findByUrl(url)
        return if (existing != null) {
            bookmarkDao.deleteBookmarkById(existing.id)
            false
        } else {
            bookmarkDao.insertBookmark(
                BookmarkEntity(
                    title = title.ifBlank { url },
                    url = url,
                    folderId = folderId,
                    showOnToolbar = showOnToolbar
                )
            )
            true
        }
    }

    suspend fun saveBookmark(bookmark: BookmarkEntity) {
        if (bookmark.id == 0L) bookmarkDao.insertBookmark(bookmark)
        else bookmarkDao.updateBookmark(bookmark.copy(updatedAt = System.currentTimeMillis()))
    }

    suspend fun deleteBookmark(id: Long) = bookmarkDao.deleteBookmarkById(id)

    suspend fun createFolder(name: String, parentId: Long? = null): Long =
        bookmarkDao.insertFolder(BookmarkFolderEntity(name = name, parentId = parentId))

    suspend fun deleteFolder(id: Long) = bookmarkDao.deleteFolderById(id)

    suspend fun exportBookmarksHtml(): String {
        val list = bookmarkDao.getAllBookmarksSync()
        val sb = StringBuilder()
        sb.appendLine("<!DOCTYPE NETSCAPE-Bookmark-file-1>")
        sb.appendLine("<META HTTP-EQUIV=\"Content-Type\" CONTENT=\"text/html; charset=UTF-8\">")
        sb.appendLine("<TITLE>NIMACT Browser Bookmarks</TITLE>")
        sb.appendLine("<H1>Bookmarks</H1>")
        sb.appendLine("<DL><p>")
        list.forEach { b ->
            val safeUrl = b.url.replace("\"", "&quot;")
            val safeTitle = b.title.replace("<", "&lt;").replace(">", "&gt;")
            sb.appendLine("    <DT><A HREF=\"$safeUrl\" ADD_DATE=\"${b.createdAt / 1000}\">$safeTitle</A>")
        }
        sb.appendLine("</DL><p>")
        return sb.toString()
    }

    suspend fun importBookmarksHtml(html: String): Int {
        val regex = Regex("""<A\s+[^>]*HREF=["']([^"']+)["'][^>]*>(.*?)</A>""", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL))
        var count = 0
        regex.findAll(html).forEach { match ->
            val url = match.groupValues[1].trim()
            val title = match.groupValues[2].replace(Regex("<[^>]+>"), "").trim().ifBlank { url }
            if (url.startsWith("http://") || url.startsWith("https://")) {
                if (bookmarkDao.findByUrl(url) == null) {
                    bookmarkDao.insertBookmark(BookmarkEntity(title = title, url = url))
                    count++
                }
            }
        }
        return count
    }

    // Downloads
    suspend fun insertDownload(download: DownloadEntity): Long = downloadDao.insert(download)
    suspend fun updateDownload(download: DownloadEntity) = downloadDao.update(download)
    suspend fun getDownloadById(id: Long): DownloadEntity? = downloadDao.getById(id)
    suspend fun deleteDownload(id: Long) = downloadDao.deleteById(id)
    suspend fun clearDownloads() = downloadDao.clearAll()

    // Sessions & Tabs
    suspend fun getSavedTabsOnce(): List<SavedTabEntity> = sessionDao.getTabsOnce()
    suspend fun saveTabsSnapshot(tabs: List<SavedTabEntity>) {
        sessionDao.clearTabs()
        if (tabs.isNotEmpty()) sessionDao.upsertTabs(tabs)
    }

    suspend fun saveTabGroup(group: TabGroupEntity) = sessionDao.upsertTabGroup(group)
    suspend fun deleteTabGroup(groupId: String) = sessionDao.deleteTabGroup(groupId)
    suspend fun pushRecentlyClosed(title: String, url: String) {
        if (url.isNotBlank()) {
            sessionDao.insertRecentlyClosed(RecentlyClosedTabEntity(title = title, url = url))
        }
    }

    suspend fun removeRecentlyClosed(id: Long) = sessionDao.deleteRecentlyClosed(id)
    suspend fun clearRecentlyClosed() = sessionDao.clearRecentlyClosed()

    // Passwords (encrypted via Android Keystore)
    suspend fun savePassword(domain: String, originUrl: String, username: String, rawPassword: String) {
        val enc = CryptoVault.encrypt(rawPassword)
        vaultDao.insertPassword(
            PasswordEntity(
                domain = domain.lowercase(),
                originUrl = originUrl,
                username = username,
                encryptedPassword = enc.ciphertextBase64,
                iv = enc.ivBase64
            )
        )
    }

    suspend fun updatePassword(entity: PasswordEntity, newRawPassword: String?) {
        if (newRawPassword != null) {
            val enc = CryptoVault.encrypt(newRawPassword)
            vaultDao.updatePassword(
                entity.copy(
                    encryptedPassword = enc.ciphertextBase64,
                    iv = enc.ivBase64,
                    updatedAt = System.currentTimeMillis()
                )
            )
        } else {
            vaultDao.updatePassword(entity.copy(updatedAt = System.currentTimeMillis()))
        }
    }

    suspend fun deletePassword(id: Long) = vaultDao.deletePasswordById(id)

    suspend fun findDecryptedPasswordsForDomain(domain: String): List<Pair<PasswordEntity, String>> {
        return vaultDao.findPasswordsForDomain(domain.lowercase()).map { entity ->
            entity to CryptoVault.decrypt(entity.encryptedPassword, entity.iv)
        }
    }

    fun decryptPassword(entity: PasswordEntity): String =
        CryptoVault.decrypt(entity.encryptedPassword, entity.iv)

    // Autofill
    suspend fun saveAutofillProfile(
        label: String,
        fullName: String,
        email: String,
        phone: String,
        streetAddress: String,
        city: String,
        postalCode: String,
        country: String,
        rawCardNumber: String = "",
        cardExpiry: String = "",
        cardHolderName: String = ""
    ) {
        val cleanCard = rawCardNumber.filter { it.isDigit() }
        val encryptedCard = if (cleanCard.isNotEmpty()) CryptoVault.encrypt(cleanCard) else null
        vaultDao.insertAutofillProfile(
            AutofillProfileEntity(
                label = label.ifBlank { fullName.ifBlank { "Profile" } },
                fullName = fullName,
                email = email,
                phone = phone,
                streetAddress = streetAddress,
                city = city,
                postalCode = postalCode,
                country = country,
                encryptedCardNumber = encryptedCard?.ciphertextBase64 ?: "",
                cardIv = encryptedCard?.ivBase64 ?: "",
                cardLast4 = if (cleanCard.length >= 4) cleanCard.takeLast(4) else "",
                cardExpiry = cardExpiry,
                cardHolderName = cardHolderName
            )
        )
    }

    suspend fun deleteAutofillProfile(profile: AutofillProfileEntity) =
        vaultDao.deleteAutofillProfile(profile)

    // Site Permissions
    suspend fun getSitePermission(origin: String): SitePermissionEntity? =
        vaultDao.getSitePermission(origin)

    suspend fun saveSitePermission(permission: SitePermissionEntity) =
        vaultDao.saveSitePermission(permission.copy(updatedAt = System.currentTimeMillis()))

    suspend fun deleteSitePermission(origin: String) = vaultDao.deleteSitePermission(origin)

    // Shortcuts & Extensions
    suspend fun addShortcut(title: String, url: String) {
        val nextPos = shortcutExtDao.countShortcuts()
        shortcutExtDao.insertShortcut(HomepageShortcutEntity(title = title, url = url, position = nextPos))
    }

    suspend fun deleteShortcut(id: Long) = shortcutExtDao.deleteShortcut(id)

    suspend fun upsertExtension(ext: BrowserExtensionEntity) = shortcutExtDao.upsertExtension(ext)
    suspend fun deleteExtension(id: String) = shortcutExtDao.deleteExtension(id)
}
