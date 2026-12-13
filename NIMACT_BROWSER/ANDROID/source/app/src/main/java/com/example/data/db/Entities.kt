package com.example.data.db

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "bookmark_folders")
data class BookmarkFolderEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val parentId: Long? = null,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "bookmarks",
    indices = [Index(value = ["url"]), Index(value = ["folderId"])]
)
data class BookmarkEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val url: String,
    val folderId: Long? = null,
    val showOnToolbar: Boolean = false,
    val position: Int = 0,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "browsing_history",
    indices = [Index(value = ["url"]), Index(value = ["lastVisitedAt"])]
)
data class HistoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val url: String,
    val visitCount: Int = 1,
    val lastVisitedAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "download_history",
    indices = [Index(value = ["createdAt"])]
)
data class DownloadEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val fileName: String,
    val url: String,
    val localPath: String = "",
    val mimeType: String = "application/octet-stream",
    val totalBytes: Long = -1L,
    val downloadedBytes: Long = 0L,
    val status: String = "PENDING", // PENDING, DOWNLOADING, PAUSED, COMPLETED, FAILED, CANCELLED
    val errorMessage: String? = null,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "browser_settings")
data class BrowserSettingsEntity(
    @PrimaryKey val id: Int = 1,
    // 1. Appearance
    val themeMode: String = "system", // system, light, dark
    val showBookmarksBar: Boolean = false,
    val compactToolbar: Boolean = false,
    // 2. Homepage
    val showWeatherWidget: Boolean = true,
    val showNewsShortcuts: Boolean = true,
    val showFrequentSites: Boolean = true,
    val homepageBackgroundStyle: String = "aurora", // aurora, minimal, solid
    // 3. Search engine
    val defaultSearchEngine: String = "google", // google, bing, yahoo, duckduckgo, custom
    val customSearchUrl: String = "",
    val searchSuggestionsEnabled: Boolean = true,
    // 4. On startup
    val startupMode: String = "homepage", // homepage, restore_session, custom_url
    val startupCustomUrl: String = "https://www.google.com",
    // 5. Privacy & 6. Security
    val blockThirdPartyCookies: Boolean = true,
    val doNotTrack: Boolean = true,
    val trackingProtection: Boolean = true,
    val blockPopups: Boolean = true,
    val safeBrowsingEnabled: Boolean = true,
    val httpsOnlyMode: Boolean = false,
    // 7. Site settings
    val javascriptEnabled: Boolean = true,
    val desktopModeDefault: Boolean = false,
    // 8. Passwords
    val offerToSavePasswords: Boolean = true,
    val autoSignInEnabled: Boolean = false,
    val masterLockEnabled: Boolean = false,
    val masterPasswordHash: String = "",
    val masterPasswordSalt: String = "",
    // 9. Autofill
    val autofillProfileEnabled: Boolean = true,
    val autofillPaymentEnabled: Boolean = false,
    // 10. Downloads
    val askWhereToSave: Boolean = false,
    val downloadDirectoryLabel: String = "App Downloads/NIMACT",
    // 11. Languages
    val preferredLanguage: String = "en-US",
    val offerTranslation: Boolean = true,
    // 12. Accessibility
    val textZoomPercent: Int = 100,
    val forceEnableZoom: Boolean = true,
    // 13. Notifications
    val downloadNotificationsEnabled: Boolean = true,
    val siteNotificationsEnabled: Boolean = false,
    // 14. System
    val hardwareAcceleration: Boolean = true,
    val crashLoggingEnabled: Boolean = true,
    // Sync (optional)
    val syncEnabled: Boolean = false,
    val syncServerUrl: String = "",
    val syncAccountEmail: String = "",
    val syncAuthToken: String = "",
    val lastSyncedAt: Long = 0L
)

@Entity(tableName = "tab_groups")
data class TabGroupEntity(
    @PrimaryKey val id: String,
    val name: String,
    val colorHex: Long,
    val isCollapsed: Boolean = false
)

@Entity(
    tableName = "saved_sessions",
    indices = [Index(value = ["position"])]
)
data class SavedTabEntity(
    @PrimaryKey val tabId: String,
    val title: String,
    val url: String,
    val groupId: String? = null,
    val isPinned: Boolean = false,
    val isMuted: Boolean = false,
    val isDesktopMode: Boolean = false,
    val position: Int = 0,
    val isActive: Boolean = false,
    val lastActiveAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "recently_closed_tabs")
data class RecentlyClosedTabEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val url: String,
    val closedAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "password_credentials",
    indices = [Index(value = ["domain"])]
)
data class PasswordEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val domain: String,
    val originUrl: String,
    val username: String,
    val encryptedPassword: String,
    val iv: String,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "autofill_profiles")
data class AutofillProfileEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val label: String,
    val fullName: String,
    val email: String,
    val phone: String,
    val streetAddress: String,
    val city: String,
    val postalCode: String,
    val country: String,
    val encryptedCardNumber: String = "",
    val cardIv: String = "",
    val cardLast4: String = "",
    val cardExpiry: String = "",
    val cardHolderName: String = "",
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "site_permissions")
data class SitePermissionEntity(
    @PrimaryKey val origin: String,
    val javascriptAllowed: Boolean = true,
    val cookiesAllowed: Boolean = true,
    val popupsAllowed: Boolean = false,
    val cameraAllowed: Boolean = false,
    val microphoneAllowed: Boolean = false,
    val locationAllowed: Boolean = false,
    val notificationsAllowed: Boolean = false,
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "homepage_shortcuts")
data class HomepageShortcutEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val url: String,
    val accentHex: Long = 0xFF2451E8,
    val position: Int = 0
)

@Entity(tableName = "browser_extensions")
data class BrowserExtensionEntity(
    @PrimaryKey val id: String,
    val name: String,
    val version: String,
    val description: String,
    val author: String,
    val permissionsSummary: String,
    val matchPattern: String, // e.g., "*" or "wikipedia.org"
    val jsPayload: String,
    val enabled: Boolean = true,
    val isBuiltIn: Boolean = false,
    val installedAt: Long = System.currentTimeMillis()
)
