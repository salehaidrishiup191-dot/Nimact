package com.example.browser

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Environment
import android.webkit.MimeTypeMap
import android.webkit.URLUtil
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import com.example.data.NimactRepository
import com.example.data.db.DownloadEntity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.FileOutputStream
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit

class BrowserDownloadManager(
    private val context: Context,
    private val repository: NimactRepository
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val activeJobs = ConcurrentHashMap<Long, Job>()
    private val pausedIds = ConcurrentHashMap.newKeySet<Long>()
    private val cancelledIds = ConcurrentHashMap.newKeySet<Long>()

    private val client = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()

    companion object {
        private const val CHANNEL_ID = "nimact_downloads_channel"
    }

    init {
        ensureNotificationChannel()
    }

    private fun ensureNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
            val channel = NotificationChannel(
                CHANNEL_ID,
                "NIMACT Downloads",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Shows file download progress and completion notifications"
            }
            manager?.createNotificationChannel(channel)
        }
    }

    fun getDownloadsDirectory(): File {
        val base = context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS) ?: context.filesDir
        val dir = File(base, "NIMACT")
        if (!dir.exists()) dir.mkdirs()
        return dir
    }

    private fun resolveUniqueFile(dir: File, requestedName: String): File {
        val safeName = requestedName.replace(Regex("[\\\\/:*?\"<>|]"), "_").ifBlank { "download.bin" }
        var candidate = File(dir, safeName)
        if (!candidate.exists() && !File(dir, "$safeName.part").exists()) return candidate

        val dotIdx = safeName.lastIndexOf('.')
        val stem = if (dotIdx > 0) safeName.substring(0, dotIdx) else safeName
        val ext = if (dotIdx > 0) safeName.substring(dotIdx) else ""
        var counter = 1
        while (candidate.exists() || File(dir, "${candidate.name}.part").exists()) {
            candidate = File(dir, "$stem ($counter)$ext")
            counter++
        }
        return candidate
    }

    fun enqueueDownload(
        url: String,
        userAgent: String,
        contentDisposition: String?,
        mimeType: String?,
        notificationsEnabled: Boolean
    ) {
        val guessedName = URLUtil.guessFileName(url, contentDisposition, mimeType)
        val resolvedMime = mimeType?.takeIf { it.isNotBlank() }
            ?: MimeTypeMap.getSingleton().getMimeTypeFromExtension(
                guessedName.substringAfterLast('.', "").lowercase()
            )
            ?: "application/octet-stream"

        val targetFile = resolveUniqueFile(getDownloadsDirectory(), guessedName)
        scope.launch {
            val id = repository.insertDownload(
                DownloadEntity(
                    fileName = targetFile.name,
                    url = url,
                    localPath = targetFile.absolutePath,
                    mimeType = resolvedMime,
                    status = "DOWNLOADING"
                )
            )
            startOrResume(id, userAgent, notificationsEnabled)
        }
    }

    fun pauseDownload(downloadId: Long) {
        pausedIds.add(downloadId)
        activeJobs[downloadId]?.cancel()
        scope.launch {
            repository.getDownloadById(downloadId)?.let {
                if (it.status == "DOWNLOADING") {
                    repository.updateDownload(it.copy(status = "PAUSED"))
                }
            }
        }
    }

    fun resumeDownload(downloadId: Long, userAgent: String, notificationsEnabled: Boolean) {
        pausedIds.remove(downloadId)
        cancelledIds.remove(downloadId)
        startOrResume(downloadId, userAgent, notificationsEnabled)
    }

    fun cancelDownload(downloadId: Long) {
        cancelledIds.add(downloadId)
        pausedIds.remove(downloadId)
        activeJobs[downloadId]?.cancel()
        scope.launch {
            repository.getDownloadById(downloadId)?.let { entity ->
                File("${entity.localPath}.part").delete()
                repository.updateDownload(entity.copy(status = "CANCELLED"))
            }
        }
    }

    fun retryDownload(downloadId: Long, userAgent: String, notificationsEnabled: Boolean) {
        pausedIds.remove(downloadId)
        cancelledIds.remove(downloadId)
        scope.launch {
            repository.getDownloadById(downloadId)?.let { entity ->
                File("${entity.localPath}.part").delete()
                repository.updateDownload(
                    entity.copy(downloadedBytes = 0L, status = "DOWNLOADING", errorMessage = null)
                )
                startOrResume(downloadId, userAgent, notificationsEnabled)
            }
        }
    }

    private fun startOrResume(downloadId: Long, userAgent: String, notificationsEnabled: Boolean) {
        activeJobs[downloadId]?.cancel()
        val job = scope.launch {
            val entity = repository.getDownloadById(downloadId) ?: return@launch
            val finalFile = File(entity.localPath)
            val partFile = File("${entity.localPath}.part")
            val existingBytes = if (partFile.exists()) partFile.length() else 0L

            try {
                val reqBuilder = Request.Builder()
                    .url(entity.url)
                    .header("User-Agent", userAgent)
                if (existingBytes > 0L) {
                    reqBuilder.header("Range", "bytes=$existingBytes-")
                }

                client.newCall(reqBuilder.build()).execute().use { response ->
                    if (!response.isSuccessful && response.code != 206) {
                        repository.updateDownload(
                            entity.copy(status = "FAILED", errorMessage = "HTTP ${response.code}")
                        )
                        return@launch
                    }

                    val body = response.body ?: run {
                        repository.updateDownload(entity.copy(status = "FAILED", errorMessage = "Empty body"))
                        return@launch
                    }

                    val appendMode = response.code == 206 && existingBytes > 0L
                    val startOffset = if (appendMode) existingBytes else 0L
                    val contentLength = body.contentLength()
                    val totalSize = if (contentLength > 0) startOffset + contentLength else -1L

                    var downloaded = startOffset
                    repository.updateDownload(
                        entity.copy(
                            status = "DOWNLOADING",
                            totalBytes = totalSize,
                            downloadedBytes = downloaded,
                            errorMessage = null
                        )
                    )

                    val buffer = ByteArray(16 * 1024)
                    var lastReportTime = 0L
                    body.byteStream().use { input ->
                        FileOutputStream(partFile, appendMode).use { output ->
                            while (true) {
                                if (pausedIds.contains(downloadId) || cancelledIds.contains(downloadId)) {
                                    break
                                }
                                val read = input.read(buffer)
                                if (read == -1) break
                                output.write(buffer, 0, read)
                                downloaded += read
                                val now = System.currentTimeMillis()
                                if (now - lastReportTime > 300L) {
                                    lastReportTime = now
                                    repository.updateDownload(
                                        entity.copy(
                                            status = "DOWNLOADING",
                                            totalBytes = totalSize,
                                            downloadedBytes = downloaded
                                        )
                                    )
                                }
                            }
                        }
                    }

                    when {
                        cancelledIds.contains(downloadId) -> {
                            partFile.delete()
                            repository.updateDownload(entity.copy(status = "CANCELLED"))
                        }
                        pausedIds.contains(downloadId) -> {
                            repository.updateDownload(
                                entity.copy(
                                    status = "PAUSED",
                                    totalBytes = totalSize,
                                    downloadedBytes = downloaded
                                )
                            )
                        }
                        else -> {
                            if (finalFile.exists()) finalFile.delete()
                            partFile.renameTo(finalFile)
                            val done = entity.copy(
                                status = "COMPLETED",
                                totalBytes = finalFile.length(),
                                downloadedBytes = finalFile.length()
                            )
                            repository.updateDownload(done)
                            if (notificationsEnabled) {
                                postCompletionNotification(done)
                            }
                        }
                    }
                }
            } catch (e: Exception) {
                if (!pausedIds.contains(downloadId) && !cancelledIds.contains(downloadId)) {
                    repository.updateDownload(
                        entity.copy(
                            status = "FAILED",
                            errorMessage = e.localizedMessage ?: "Download failed"
                        )
                    )
                }
            } finally {
                activeJobs.remove(downloadId)
            }
        }
        activeJobs[downloadId] = job
    }

    private fun postCompletionNotification(entity: DownloadEntity) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) return
        }
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.stat_sys_download_done)
            .setContentTitle("Download complete")
            .setContentText(entity.fileName)
            .setAutoCancel(true)
            .build()
        manager.notify(entity.id.toInt(), notification)
    }

    fun openDownloadedFile(entity: DownloadEntity): Boolean {
        return try {
            val file = File(entity.localPath)
            if (!file.exists()) return false
            val uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                file
            )
            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, entity.mimeType)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            true
        } catch (_: Exception) {
            false
        }
    }
}
