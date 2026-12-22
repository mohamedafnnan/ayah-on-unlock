package com.example.verses

import android.os.Handler
import android.os.Looper
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger

/**
 * User-initiated selective per-Surah audio downloader.
 *
 * Never triggers automatic or bulk downloads. Writes to a temporary `.part` file and atomically
 * renames to `.mp3` only after successful completion. All callbacks run on the main thread.
 */
object AudioDownloadManager {
    private const val CONNECT_TIMEOUT_MS = 15_000
    private const val READ_TIMEOUT_MS = 30_000
    private const val BUFFER_SIZE = 16 * 1024
    private const val PROGRESS_INTERVAL_MS = 150L

    private val threadCounter = AtomicInteger(1)
    private val executor: ExecutorService = Executors.newFixedThreadPool(2) { runnable ->
        Thread(runnable, "audio-download-${threadCounter.getAndIncrement()}").apply {
            isDaemon = true
        }
    }
    private val mainHandler = Handler(Looper.getMainLooper())
    private val activeFlags = ConcurrentHashMap<String, AtomicBoolean>()

    private fun downloadKey(reciterId: String, surahNumber: Int): String {
        val reciter = AudioCatalog.reciterById(reciterId)
        return "${reciter.id}:${AudioCatalog.paddedSurah(surahNumber)}"
    }

    fun isDownloading(reciterId: String, surahNumber: Int): Boolean {
        val key = downloadKey(reciterId, surahNumber)
        return activeFlags.containsKey(key)
    }

    fun cancel(reciterId: String, surahNumber: Int): Boolean {
        val key = downloadKey(reciterId, surahNumber)
        val flag = activeFlags[key] ?: return false
        flag.set(true)
        return true
    }

    /**
     * Starts an explicit user-initiated download for a single Surah.
     *
     * @return `true` if the download was scheduled (or already downloaded), `false` if already in progress.
     */
    fun downloadSurah(
        filesDir: File,
        reciterId: String,
        surahNumber: Int,
        onProgress: (surahNumber: Int, downloadedBytes: Long, totalBytes: Long) -> Unit = { _, _, _ -> },
        onComplete: (surahNumber: Int, file: File) -> Unit = { _, _ -> },
        onError: (surahNumber: Int, message: String) -> Unit = { _, _ -> }
    ): Boolean {
        val reciter = AudioCatalog.reciterById(reciterId)
        val validSurah = AudioCatalog.requireValidSurah(surahNumber)
        val targetFile = AudioCatalog.surahFile(filesDir, reciter.id, validSurah)

        if (targetFile.isFile && targetFile.length() > 0L) {
            mainHandler.post { onComplete(validSurah, targetFile) }
            return true
        }

        val key = downloadKey(reciter.id, validSurah)
        val cancelFlag = AtomicBoolean(false)
        if (activeFlags.putIfAbsent(key, cancelFlag) != null) {
            return false
        }

        val urlString = AudioCatalog.surahUrl(reciter.id, validSurah)
        val partFile = File(targetFile.parentFile, "${targetFile.name}.part")

        executor.execute {
            var connection: HttpURLConnection? = null
            try {
                val parent = targetFile.parentFile
                if (parent != null && !parent.exists() && !parent.mkdirs()) {
                    throw IllegalStateException("Could not create audio cache directory.")
                }
                if (partFile.exists()) {
                    partFile.delete()
                }

                connection = (URL(urlString).openConnection() as HttpURLConnection).apply {
                    requestMethod = "GET"
                    connectTimeout = CONNECT_TIMEOUT_MS
                    readTimeout = READ_TIMEOUT_MS
                    instanceFollowRedirects = true
                }
                connection.connect()

                val responseCode = connection.responseCode
                if (responseCode != HttpURLConnection.HTTP_OK) {
                    throw IllegalStateException("Server returned HTTP $responseCode")
                }

                val totalBytes = connection.contentLengthLong.coerceAtLeast(-1L)
                var downloadedBytes = 0L
                var lastProgressPostMs = 0L

                connection.inputStream.use { input ->
                    FileOutputStream(partFile).use { output ->
                        val buffer = ByteArray(BUFFER_SIZE)
                        while (true) {
                            if (cancelFlag.get()) {
                                throw CancelledDownloadException()
                            }
                            val read = input.read(buffer)
                            if (read == -1) break
                            output.write(buffer, 0, read)
                            downloadedBytes += read

                            val now = System.currentTimeMillis()
                            if (now - lastProgressPostMs >= PROGRESS_INTERVAL_MS) {
                                lastProgressPostMs = now
                                val snapshotBytes = downloadedBytes
                                mainHandler.post { onProgress(validSurah, snapshotBytes, totalBytes) }
                            }
                        }
                        output.fd.sync()
                    }
                }

                if (cancelFlag.get()) {
                    throw CancelledDownloadException()
                }
                if (downloadedBytes <= 0L) {
                    throw IllegalStateException("Downloaded audio file was empty.")
                }

                if (targetFile.exists() && !targetFile.delete()) {
                    throw IllegalStateException("Could not replace existing audio file.")
                }
                if (!partFile.renameTo(targetFile)) {
                    throw IllegalStateException("Could not finalize downloaded audio file.")
                }

                mainHandler.post {
                    onProgress(validSurah, downloadedBytes, if (totalBytes > 0L) totalBytes else downloadedBytes)
                    onComplete(validSurah, targetFile)
                }
            } catch (_: CancelledDownloadException) {
                if (partFile.exists()) partFile.delete()
                mainHandler.post { onError(validSurah, "Download cancelled") }
            } catch (e: Exception) {
                if (partFile.exists()) partFile.delete()
                val msg = e.message?.takeIf { it.isNotBlank() } ?: "Download failed"
                mainHandler.post { onError(validSurah, msg) }
            } finally {
                connection?.disconnect()
                activeFlags.remove(key, cancelFlag)
            }
        }
        return true
    }

    private class CancelledDownloadException : RuntimeException()
}
