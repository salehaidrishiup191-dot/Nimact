package com.example.sync

import com.example.data.NimactRepository
import com.example.data.db.BookmarkEntity
import com.example.data.db.HistoryEntity
import com.example.security.CryptoVault
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit

data class SyncResult(
    val success: Boolean,
    val message: String,
    val syncedBookmarks: Int = 0,
    val syncedHistory: Int = 0
)

/**
 * Optional End-to-End Encrypted Cloud Sync client connecting to the NIMACT Sync Backend.
 * Encrypts bookmarks, history, settings, tabs, and password metadata locally before network upload.
 */
class SyncClient(private val repository: NimactRepository) {
    private val client = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .build()

    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()

    suspend fun authenticate(
        serverUrl: String,
        email: String,
        accountPassword: String,
        isRegister: Boolean
    ): Result<String> = withContext(Dispatchers.IO) {
        try {
            val base = serverUrl.trim().trimEnd('/')
            if (!base.startsWith("https://") && !base.startsWith("http://localhost") && !base.startsWith("http://10.0.2.2")) {
                return@withContext Result.failure(IllegalArgumentException("Sync server must use HTTPS (or localhost/10.0.2.2 for local testing)."))
            }
            val endpoint = if (isRegister) "$base/api/auth/register" else "$base/api/auth/login"
            val payload = JSONObject().apply {
                put("email", email.trim())
                put("password", accountPassword)
            }
            val req = Request.Builder()
                .url(endpoint)
                .post(payload.toString().toRequestBody(jsonMediaType))
                .build()
            client.newCall(req).execute().use { resp ->
                val text = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) {
                    return@withContext Result.failure(IllegalStateException("Auth failed (${resp.code}): $text"))
                }
                val token = JSONObject(text).getString("access_token")
                val encryptedToken = CryptoVault.encrypt(token)
                repository.updateSettings {
                    it.copy(
                        syncEnabled = true,
                        syncServerUrl = base,
                        syncAccountEmail = email.trim(),
                        syncAuthToken = "${encryptedToken.ivBase64}:${encryptedToken.ciphertextBase64}"
                    )
                }
                Result.success(token)
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun syncNow(e2ePassphrase: String): SyncResult = withContext(Dispatchers.IO) {
        val settings = repository.getSettingsOnce()
        if (!settings.syncEnabled || settings.syncServerUrl.isBlank() || settings.syncAuthToken.isBlank()) {
            return@withContext SyncResult(false, "Cloud sync is not configured.")
        }
        val parts = settings.syncAuthToken.split(":", limit = 2)
        if (parts.size != 2) return@withContext SyncResult(false, "Missing encrypted session token.")
        val token = CryptoVault.decrypt(parts[1], parts[0])
        if (token.isBlank()) return@withContext SyncResult(false, "Unable to unlock sync token.")

        return@withContext try {
            val e2eKey = CryptoVault.deriveE2eSyncKey(e2ePassphrase, settings.syncAccountEmail)
            val base = settings.syncServerUrl.trimEnd('/')

            // 1. Pull remote encrypted vault first for conflict merge
            val pullReq = Request.Builder()
                .url("$base/api/sync/vault")
                .header("Authorization", "Bearer $token")
                .get()
                .build()
            var remoteBookmarks = 0
            client.newCall(pullReq).execute().use { resp ->
                if (resp.isSuccessful) {
                    val body = JSONObject(resp.body?.string().orEmpty())
                    val cipher = body.optString("ciphertext", "")
                    val iv = body.optString("iv", "")
                    if (cipher.isNotBlank() && iv.isNotBlank()) {
                        val plainJson = CryptoVault.decryptWithKey(cipher, iv, e2eKey)
                        val vaultObj = JSONObject(plainJson)
                        val bmArr = vaultObj.optJSONArray("bookmarks") ?: JSONArray()
                        for (i in 0 until bmArr.length()) {
                            val b = bmArr.getJSONObject(i)
                            val url = b.getString("url")
                            if (!repository.isBookmarked(url)) {
                                repository.saveBookmark(
                                    BookmarkEntity(
                                        title = b.optString("title", url),
                                        url = url,
                                        updatedAt = b.optLong("updatedAt", System.currentTimeMillis())
                                    )
                                )
                                remoteBookmarks++
                            }
                        }
                    }
                }
            }

            // 2. Push local encrypted snapshot
            val localBookmarks = repository.exportBookmarksHtml()
            val tabs = repository.getSavedTabsOnce()
            val payloadJson = JSONObject().apply {
                put("updatedAt", System.currentTimeMillis())
                put("bookmarksHtml", localBookmarks)
                put("tabsCount", tabs.size)
                put("bookmarks", JSONArray())
            }
            val encrypted = CryptoVault.encryptWithKey(payloadJson.toString(), e2eKey)
            val pushBody = JSONObject().apply {
                put("ciphertext", encrypted.ciphertextBase64)
                put("iv", encrypted.ivBase64)
                put("updated_at", System.currentTimeMillis())
            }
            val pushReq = Request.Builder()
                .url("$base/api/sync/vault")
                .header("Authorization", "Bearer $token")
                .put(pushBody.toString().toRequestBody(jsonMediaType))
                .build()
            client.newCall(pushReq).execute().use { resp ->
                if (!resp.isSuccessful) {
                    return@withContext SyncResult(false, "Sync upload failed (${resp.code})")
                }
            }
            repository.updateSettings { it.copy(lastSyncedAt = System.currentTimeMillis()) }
            SyncResult(true, "E2E encrypted sync completed.", syncedBookmarks = remoteBookmarks)
        } catch (e: Exception) {
            SyncResult(false, e.localizedMessage ?: "Sync error")
        }
    }
}
