package com.example.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        BookmarkFolderEntity::class,
        BookmarkEntity::class,
        HistoryEntity::class,
        DownloadEntity::class,
        BrowserSettingsEntity::class,
        TabGroupEntity::class,
        SavedTabEntity::class,
        RecentlyClosedTabEntity::class,
        PasswordEntity::class,
        AutofillProfileEntity::class,
        SitePermissionEntity::class,
        HomepageShortcutEntity::class,
        BrowserExtensionEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class NimactDatabase : RoomDatabase() {
    abstract fun bookmarkDao(): BookmarkDao
    abstract fun historyDao(): HistoryDao
    abstract fun downloadDao(): DownloadDao
    abstract fun settingsDao(): SettingsDao
    abstract fun sessionDao(): SessionDao
    abstract fun vaultDao(): VaultDao
    abstract fun shortcutAndExtensionDao(): ShortcutAndExtensionDao

    companion object {
        @Volatile
        private var INSTANCE: NimactDatabase? = null

        fun getInstance(context: Context): NimactDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    NimactDatabase::class.java,
                    "nimact_browser.db"
                )
                    .fallbackToDestructiveMigration(true)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
