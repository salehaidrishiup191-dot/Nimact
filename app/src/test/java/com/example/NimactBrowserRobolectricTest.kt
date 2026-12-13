package com.example

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.browser.SearchEngineHelper
import com.example.data.NimactRepository
import com.example.data.db.NimactDatabase
import com.example.security.CryptoVault
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class NimactBrowserRobolectricTest {

    private lateinit var db: NimactDatabase
    private lateinit var repo: NimactRepository

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, NimactDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        repo = NimactRepository(db)
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun `url auto detection and search engine routing`() {
        assertEquals(
            "https://www.google.com/search?q=kotlin%20browser",
            SearchEngineHelper.resolveInputToUrl("kotlin browser", "google")
        )
        assertEquals(
            "https://duckduckgo.com/?q=privacy",
            SearchEngineHelper.resolveInputToUrl("privacy", "duckduckgo")
        )
        assertEquals(
            "https://youtube.com/watch?v=123",
            SearchEngineHelper.resolveInputToUrl("youtube.com/watch?v=123", "google")
        )
        assertEquals(
            "http://localhost:8080/test",
            SearchEngineHelper.resolveInputToUrl("localhost:8080/test", "google")
        )
        assertEquals(
            "https://example.org",
            SearchEngineHelper.resolveInputToUrl("https://example.org", "google")
        )
    }

    @Test
    fun `bookmarks html export and import roundtrip`() = runTest {
        repo.ensureDefaultsSeeded()
        val added = repo.toggleBookmark("Wikipedia", "https://www.wikipedia.org")
        assertTrue(added)
        val html = repo.exportBookmarksHtml()
        assertTrue(html.contains("https://www.wikipedia.org"))

        repo.toggleBookmark("Wikipedia", "https://www.wikipedia.org")
        assertFalse(repo.isBookmarked("https://www.wikipedia.org"))

        val importedCount = repo.importBookmarksHtml(html)
        assertEquals(1, importedCount)
        assertTrue(repo.isBookmarked("https://www.wikipedia.org"))
    }

    @Test
    fun `history recording and clearing`() = runTest {
        repo.recordVisit("YouTube", "https://www.youtube.com")
        repo.recordVisit("YouTube", "https://www.youtube.com")
        val list = repo.history.first()
        assertEquals(1, list.size)
        assertEquals(2, list.first().visitCount)

        repo.clearHistory()
        assertTrue(repo.history.first().isEmpty())
    }

    @Test
    fun `encrypted password storage and master passphrase verification`() = runTest {
        repo.savePassword("github.com", "https://github.com/login", "nimact_user", "S3cur3P@ss!")
        val stored = repo.passwords.first().single()
        assertNotEquals("S3cur3P@ss!", stored.encryptedPassword)
        assertEquals("S3cur3P@ss!", repo.decryptPassword(stored))

        val salt = CryptoVault.generateSaltBase64()
        val hash = CryptoVault.hashMasterPassphrase("VaultMaster99", salt)
        assertTrue(CryptoVault.verifyMasterPassphrase("VaultMaster99", salt, hash))
        assertFalse(CryptoVault.verifyMasterPassphrase("WrongPass", salt, hash))
    }

    @Test
    fun `e2e sync key derivation encrypts and decrypts cleanly`() {
        val key = CryptoVault.deriveE2eSyncKey("MyE2EPassphrase", "user@nimact.dev")
        val payload = """{"bookmarks":[{"title":"NIMACT","url":"https://nimact.dev"}]}"""
        val encrypted = CryptoVault.encryptWithKey(payload, key)
        assertNotEquals(payload, encrypted.ciphertextBase64)
        val decrypted = CryptoVault.decryptWithKey(encrypted.ciphertextBase64, encrypted.ivBase64, key)
        assertEquals(payload, decrypted)
    }
}
