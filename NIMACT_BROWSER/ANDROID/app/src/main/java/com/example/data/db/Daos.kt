package com.example.data.db

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface BookmarkDao {
    @Query("SELECT * FROM bookmarks ORDER BY position ASC, createdAt DESC")
    fun observeBookmarks(): Flow<List<BookmarkEntity>>

    @Query("SELECT * FROM bookmarks ORDER BY position ASC, createdAt DESC")
    suspend fun getAllBookmarksSync(): List<BookmarkEntity>

    @Query("SELECT * FROM bookmark_folders ORDER BY name ASC")
    fun observeFolders(): Flow<List<BookmarkFolderEntity>>

    @Query("SELECT * FROM bookmarks WHERE url = :url LIMIT 1")
    suspend fun findByUrl(url: String): BookmarkEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertBookmark(bookmark: BookmarkEntity): Long

    @Update
    suspend fun updateBookmark(bookmark: BookmarkEntity)

    @Query("DELETE FROM bookmarks WHERE id = :id")
    suspend fun deleteBookmarkById(id: Long)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertFolder(folder: BookmarkFolderEntity): Long

    @Query("DELETE FROM bookmark_folders WHERE id = :id")
    suspend fun deleteFolderById(id: Long)

    @Query("DELETE FROM bookmarks")
    suspend fun clearAllBookmarks()
}

@Dao
interface HistoryDao {
    @Query("SELECT * FROM browsing_history ORDER BY lastVisitedAt DESC LIMIT 500")
    fun observeHistory(): Flow<List<HistoryEntity>>

    @Query("SELECT * FROM browsing_history ORDER BY visitCount DESC, lastVisitedAt DESC LIMIT 8")
    fun observeFrequentSites(): Flow<List<HistoryEntity>>

    @Query("SELECT * FROM browsing_history WHERE title LIKE '%' || :query || '%' OR url LIKE '%' || :query || '%' ORDER BY visitCount DESC, lastVisitedAt DESC LIMIT 8")
    suspend fun searchHistorySuggestions(query: String): List<HistoryEntity>

    @Query("SELECT * FROM browsing_history WHERE url = :url LIMIT 1")
    suspend fun findByUrl(url: String): HistoryEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entry: HistoryEntity): Long

    @Update
    suspend fun update(entry: HistoryEntity)

    @Query("DELETE FROM browsing_history WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM browsing_history WHERE id IN (:ids)")
    suspend fun deleteByIds(ids: List<Long>)

    @Query("DELETE FROM browsing_history")
    suspend fun clearAll()
}

@Dao
interface DownloadDao {
    @Query("SELECT * FROM download_history ORDER BY createdAt DESC")
    fun observeDownloads(): Flow<List<DownloadEntity>>

    @Query("SELECT * FROM download_history WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): DownloadEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(download: DownloadEntity): Long

    @Update
    suspend fun update(download: DownloadEntity)

    @Query("DELETE FROM download_history WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM download_history")
    suspend fun clearAll()
}

@Dao
interface SettingsDao {
    @Query("SELECT * FROM browser_settings WHERE id = 1")
    fun observeSettings(): Flow<BrowserSettingsEntity?>

    @Query("SELECT * FROM browser_settings WHERE id = 1")
    suspend fun getSettingsOnce(): BrowserSettingsEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun saveSettings(settings: BrowserSettingsEntity)
}

@Dao
interface SessionDao {
    @Query("SELECT * FROM saved_sessions ORDER BY isPinned DESC, position ASC")
    fun observeTabs(): Flow<List<SavedTabEntity>>

    @Query("SELECT * FROM saved_sessions ORDER BY isPinned DESC, position ASC")
    suspend fun getTabsOnce(): List<SavedTabEntity>

    @Query("SELECT * FROM tab_groups")
    fun observeTabGroups(): Flow<List<TabGroupEntity>>

    @Query("SELECT * FROM recently_closed_tabs ORDER BY closedAt DESC LIMIT 25")
    fun observeRecentlyClosed(): Flow<List<RecentlyClosedTabEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertTab(tab: SavedTabEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertTabs(tabs: List<SavedTabEntity>)

    @Query("DELETE FROM saved_sessions WHERE tabId = :tabId")
    suspend fun deleteTab(tabId: String)

    @Query("DELETE FROM saved_sessions")
    suspend fun clearTabs()

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertTabGroup(group: TabGroupEntity)

    @Query("DELETE FROM tab_groups WHERE id = :groupId")
    suspend fun deleteTabGroup(groupId: String)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertRecentlyClosed(item: RecentlyClosedTabEntity)

    @Query("DELETE FROM recently_closed_tabs WHERE id = :id")
    suspend fun deleteRecentlyClosed(id: Long)

    @Query("DELETE FROM recently_closed_tabs")
    suspend fun clearRecentlyClosed()
}

@Dao
interface VaultDao {
    @Query("SELECT * FROM password_credentials ORDER BY domain ASC, username ASC")
    fun observePasswords(): Flow<List<PasswordEntity>>

    @Query("SELECT * FROM password_credentials WHERE domain = :domain")
    suspend fun findPasswordsForDomain(domain: String): List<PasswordEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPassword(entity: PasswordEntity): Long

    @Update
    suspend fun updatePassword(entity: PasswordEntity)

    @Query("DELETE FROM password_credentials WHERE id = :id")
    suspend fun deletePasswordById(id: Long)

    @Query("SELECT * FROM autofill_profiles ORDER BY updatedAt DESC")
    fun observeAutofillProfiles(): Flow<List<AutofillProfileEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAutofillProfile(profile: AutofillProfileEntity): Long

    @Delete
    suspend fun deleteAutofillProfile(profile: AutofillProfileEntity)

    @Query("SELECT * FROM site_permissions ORDER BY updatedAt DESC")
    fun observeSitePermissions(): Flow<List<SitePermissionEntity>>

    @Query("SELECT * FROM site_permissions WHERE origin = :origin LIMIT 1")
    suspend fun getSitePermission(origin: String): SitePermissionEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun saveSitePermission(permission: SitePermissionEntity)

    @Query("DELETE FROM site_permissions WHERE origin = :origin")
    suspend fun deleteSitePermission(origin: String)
}

@Dao
interface ShortcutAndExtensionDao {
    @Query("SELECT * FROM homepage_shortcuts ORDER BY position ASC")
    fun observeShortcuts(): Flow<List<HomepageShortcutEntity>>

    @Query("SELECT COUNT(*) FROM homepage_shortcuts")
    suspend fun countShortcuts(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertShortcut(shortcut: HomepageShortcutEntity): Long

    @Query("DELETE FROM homepage_shortcuts WHERE id = :id")
    suspend fun deleteShortcut(id: Long)

    @Query("SELECT * FROM browser_extensions ORDER BY installedAt ASC")
    fun observeExtensions(): Flow<List<BrowserExtensionEntity>>

    @Query("SELECT COUNT(*) FROM browser_extensions")
    suspend fun countExtensions(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertExtension(extension: BrowserExtensionEntity)

    @Query("DELETE FROM browser_extensions WHERE id = :id")
    suspend fun deleteExtension(id: String)
}
