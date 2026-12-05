package com.example.tools

import com.example.data.local.DownloadTaskEntity
import com.example.data.local.ToolsDao
import com.example.data.model.DownloadStatus
import com.example.data.model.MediaType
import com.example.data.repository.MediaRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.RandomAccessFile
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit

class DownloadManagerEngine(
    private val toolsDao: ToolsDao,
    private val mediaRepository: MediaRepository
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val activeJobs = ConcurrentHashMap<Long, Job>()

    private val client = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(45, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()

    fun enqueueDownload(url: String, customFileName: String? = null) {
        scope.launch {
            val cleanUrl = url.trim()
            val guessedName = customFileName?.takeIf { it.isNotBlank() }
                ?: cleanUrl.substringAfterLast('/').substringBefore('?').takeIf { it.contains('.') }
                ?: "ms_download_${System.currentTimeMillis()}.mp4"

            val safeName = guessedName.replace(Regex("[^a-zA-Z0-9._-]"), "_")
            val destFile = File(mediaRepository.downloadsDir, safeName)

            val id = toolsDao.insertDownload(
                DownloadTaskEntity(
                    url = cleanUrl,
                    fileName = safeName,
                    localFilePath = destFile.absolutePath,
                    downloadedBytes = 0L,
                    totalBytes = -1L,
                    status = DownloadStatus.QUEUED
                )
            )
            startOrResume(id, cleanUrl, destFile)
        }
    }

    fun resumeDownload(task: DownloadTaskEntity) {
        if (activeJobs.containsKey(task.id)) return
        startOrResume(task.id, task.url, File(task.localFilePath))
    }

    fun pauseDownload(taskId: Long) {
        activeJobs.remove(taskId)?.cancel()
        scope.launch {
            // Keep existing bytes on disk for HTTP Range resume
            val current = toolsDao.observeDownloads()
            // Direct update via stored progress
            toolsDao.updateDownloadProgress(taskId, 0L, -1L, DownloadStatus.PAUSED, null)
        }
    }

    fun pauseTaskWithBytes(task: DownloadTaskEntity) {
        activeJobs.remove(task.id)?.cancel()
        scope.launch {
            val existingLen = File(task.localFilePath).takeIf { it.exists() }?.length() ?: task.downloadedBytes
            toolsDao.updateDownloadProgress(task.id, existingLen, task.totalBytes, DownloadStatus.PAUSED, null)
        }
    }

    fun deleteDownload(task: DownloadTaskEntity) {
        activeJobs.remove(task.id)?.cancel()
        scope.launch {
            runCatching { File(task.localFilePath).delete() }
            toolsDao.deleteDownload(task.id)
        }
    }

    private fun startOrResume(taskId: Long, url: String, destFile: File) {
        val job = scope.launch {
            try {
                destFile.parentFile?.mkdirs()
                var existingBytes = if (destFile.exists()) destFile.length() else 0L

                val reqBuilder = Request.Builder()
                    .url(url)
                    .header("User-Agent", "MSPlayer/1.0")
                if (existingBytes > 0L) {
                    reqBuilder.header("Range", "bytes=$existingBytes-")
                }

                toolsDao.updateDownloadProgress(taskId, existingBytes, -1L, DownloadStatus.DOWNLOADING, null)

                client.newCall(reqBuilder.build()).execute().use { response ->
                    if (!response.isSuccessful && response.code != 206) {
                        toolsDao.updateDownloadProgress(
                            taskId,
                            existingBytes,
                            -1L,
                            DownloadStatus.FAILED,
                            "HTTP ${response.code}"
                        )
                        return@launch
                    }

                    val body = response.body ?: throw IllegalStateException("Empty response body")
                    val isPartial = response.code == 206
                    if (!isPartial) {
                        existingBytes = 0L
                    }
                    val contentLength = body.contentLength()
                    val totalBytes = if (contentLength > 0) existingBytes + contentLength else -1L

                    RandomAccessFile(destFile, "rw").use { raf ->
                        raf.seek(existingBytes)
                        val buffer = ByteArray(16 * 1024)
                        var downloaded = existingBytes
                        var lastEmit = 0L

                        body.byteStream().use { input ->
                            while (true) {
                                val read = input.read(buffer)
                                if (read == -1) break
                                raf.write(buffer, 0, read)
                                downloaded += read
                                val now = System.currentTimeMillis()
                                if (now - lastEmit >= 250L) {
                                    lastEmit = now
                                    toolsDao.updateDownloadProgress(
                                        taskId,
                                        downloaded,
                                        totalBytes,
                                        DownloadStatus.DOWNLOADING,
                                        null
                                    )
                                }
                            }
                        }

                        toolsDao.updateDownloadProgress(
                            taskId,
                            downloaded,
                            totalBytes.takeIf { it > 0 } ?: downloaded,
                            DownloadStatus.COMPLETED,
                            null
                        )
                    }

                    // Register into MS Player Media Library
                    val ext = destFile.extension.lowercase()
                    val mediaType = MediaRepository.detectMediaType("", ext) ?: MediaType.VIDEO
                    mediaRepository.registerLocalFile(destFile, mediaType, "Downloads", isDownloaded = true)
                }
            } catch (_: CancellationException) {
                // Handled by pause/delete
            } catch (t: Throwable) {
                val len = destFile.takeIf { it.exists() }?.length() ?: 0L
                toolsDao.updateDownloadProgress(
                    taskId,
                    len,
                    -1L,
                    DownloadStatus.FAILED,
                    t.localizedMessage ?: "Download error"
                )
            } finally {
                activeJobs.remove(taskId)
            }
        }
        activeJobs[taskId] = job
    }
}
