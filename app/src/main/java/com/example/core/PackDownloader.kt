package com.example.core

import android.content.Context
import android.os.Environment
import android.os.Process
import android.os.StatFs
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.security.MessageDigest
import java.util.concurrent.TimeUnit
import kotlin.coroutines.coroutineContext

data class DownloadProgress(
    val downloadedBytes: Long,
    val totalBytes: Long,
    val statusNote: String = ""
) {
    val fraction: Float
        get() = if (totalBytes > 0L) (downloadedBytes.toFloat() / totalBytes).coerceIn(0f, 1f) else 0f
}

data class DownloadedZimResult(
    val file: File,
    val bytesTotal: Long,
    val sha256: String,
    val headerInfo: ZimHeaderInfo
)

data class DownloadedGgufResult(
    val file: File,
    val bytesTotal: Long,
    val sha256: String,
    val headerInfo: GgufHeaderInfo
)

data class DownloadedKolibriResult(
    val file: File,
    val bytesTotal: Long,
    val sha256: String,
    val headerValid: Boolean
)

/**
 * Resumable HTTPS pack downloader supporting:
 * - Safe writable directory resolution (external app files dir when mounted, internal filesDir fallback)
 * - Free-space check prior to streaming
 * - Automatic recovery from HTTP 416 stale partial files
 * - Content-type guard rejecting HTML/torrent/metalink responses
 * - fsync + atomic rename with copy fallback so files always commit reliably
 * - Deterministic hash-suffixed filenames to prevent cross-archive collisions
 */
object PackDownloader {
    internal const val IO_BUFFER_BYTES = 256 * 1024
    internal const val UI_PROGRESS_INTERVAL_MS = 450L
    private const val NANOS_PER_MS = 1_000_000L
    private val HEX_CHARS = "0123456789abcdef".toCharArray()

    private val httpClient = OkHttpClient.Builder()
        .connectTimeout(25, TimeUnit.SECONDS)
        .readTimeout(90, TimeUnit.SECONDS)
        .writeTimeout(60, TimeUnit.SECONDS)
        .followRedirects(true)
        .followSslRedirects(true)
        .build()

    internal fun shouldEmitProgress(nowMs: Long, lastEmitMs: Long, force: Boolean = false): Boolean {
        return force || lastEmitMs <= 0L || (nowMs - lastEmitMs) >= UI_PROGRESS_INTERVAL_MS
    }

    internal fun bytesToHex(bytes: ByteArray): String {
        val out = CharArray(bytes.size * 2)
        for (i in bytes.indices) {
            val v = bytes[i].toInt() and 0xFF
            out[i * 2] = HEX_CHARS[v ushr 4]
            out[i * 2 + 1] = HEX_CHARS[v and 0x0F]
        }
        return String(out)
    }

    private inline fun <T> withBackgroundPriority(block: () -> T): T {
        val prevPriority = runCatching { Process.getThreadPriority(Process.myTid()) }.getOrNull()
        runCatching { Process.setThreadPriority(Process.THREAD_PRIORITY_BACKGROUND) }
        return try {
            block()
        } finally {
            if (prevPriority != null) {
                runCatching { Process.setThreadPriority(prevPriority) }
            }
        }
    }

    private fun monotonicMs(): Long = System.nanoTime() / NANOS_PER_MS

    fun resolveWritablePacksDir(
        context: Context,
        subFolder: String,
        preferredVolumeId: String = StorageLocationManager.PREF_AUTO
    ): File = StorageLocationManager.resolveWritablePacksDir(context, subFolder, preferredVolumeId)

    fun clearPartialFiles(context: Context): Int {
        var removed = 0
        StorageLocationManager.allPackRoots(context).forEach { root ->
            if (!root.exists()) return@forEach
            root.walkTopDown().forEach { f ->
                if (f.isFile && f.name.endsWith(".part") && f.delete()) {
                    removed++
                }
            }
        }
        return removed
    }

    suspend fun downloadZim(
        context: Context,
        entry: KiwixCatalogEntry,
        preferredVolumeId: String = StorageLocationManager.PREF_AUTO,
        onProgress: (DownloadProgress) -> Unit
    ): Result<DownloadedZimResult> = withContext(Dispatchers.IO) {
        runCatching {
            val zimDir = resolveWritablePacksDir(context, "zim", preferredVolumeId)
            val shortHash = shortHexHash(entry.downloadUrl)
            val safePrefix = entry.title
                .lowercase()
                .replace(Regex("[^a-z0-9]+"), "_")
                .trim('_')
                .take(40)
                .ifBlank { "archive" }
            val safeName = "${safePrefix}_${shortHash}.zim"

            checkFreeSpace(zimDir, entry.sizeBytes, entry.title)

            val (finalFile, sha) = downloadWithResume(
                url = entry.downloadUrl,
                targetDir = zimDir,
                safeFileName = safeName,
                fallbackTotalBytes = entry.sizeBytes,
                onProgress = onProgress
            )
            onProgress(DownloadProgress(finalFile.length(), finalFile.length(), "Inspecting OpenZIM header…"))
            val header = ZimInspector.inspectFile(finalFile)
            DownloadedZimResult(finalFile, finalFile.length(), sha, header)
        }.onFailure { err ->
            if (err is CancellationException) throw err
        }
    }

    suspend fun downloadGguf(
        context: Context,
        modelFile: HfGgufFile,
        preferredVolumeId: String = StorageLocationManager.PREF_AUTO,
        onProgress: (DownloadProgress) -> Unit
    ): Result<DownloadedGgufResult> = withContext(Dispatchers.IO) {
        runCatching {
            val ggufDir = resolveWritablePacksDir(context, "gguf", preferredVolumeId)
            val shortHash = shortHexHash("${modelFile.repoId}/${modelFile.fileName}")
            val safePrefix = modelFile.fileName
                .substringAfterLast('/')
                .substringBeforeLast('.')
                .lowercase()
                .replace(Regex("[^a-z0-9._-]+"), "_")
                .trim('_')
                .take(48)
                .ifBlank { "model" }
            val safeName = "${safePrefix}_${shortHash}.gguf"

            checkFreeSpace(ggufDir, modelFile.sizeBytes, modelFile.fileName)

            val (finalFile, sha) = downloadWithResume(
                url = modelFile.downloadUrl,
                targetDir = ggufDir,
                safeFileName = safeName,
                fallbackTotalBytes = modelFile.sizeBytes,
                onProgress = onProgress
            )
            onProgress(DownloadProgress(finalFile.length(), finalFile.length(), "Inspecting GGUF header…"))
            val header = GgufInspector.inspectFile(finalFile)
            DownloadedGgufResult(finalFile, finalFile.length(), sha, header)
        }.onFailure { err ->
            if (err is CancellationException) throw err
        }
    }

    suspend fun downloadKolibriDatabase(
        context: Context,
        channel: KolibriChannel,
        preferredVolumeId: String = StorageLocationManager.PREF_AUTO,
        onProgress: (DownloadProgress) -> Unit
    ): Result<DownloadedKolibriResult> = withContext(Dispatchers.IO) {
        runCatching {
            val kolibriDir = resolveWritablePacksDir(context, "kolibri", preferredVolumeId)
            val safePrefix = channel.name
                .lowercase()
                .replace(Regex("[^a-z0-9]+"), "_")
                .trim('_')
                .take(36)
                .ifBlank { "kolibri" }
            val safeName = "${safePrefix}_${channel.id.take(12)}.sqlite3"

            var lastErr: Throwable? = null
            var downloaded: Pair<File, String>? = null
            for (candidateUrl in channel.dbDownloadUrls) {
                try {
                    downloaded = downloadWithResume(
                        url = candidateUrl,
                        targetDir = kolibriDir,
                        safeFileName = safeName,
                        fallbackTotalBytes = 0L,
                        onProgress = onProgress
                    )
                    break
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Throwable) {
                    lastErr = e
                }
            }
            val (finalFile, sha) = downloaded
                ?: error(lastErr?.message?.let { "Kolibri index unavailable ($it)" } ?: "Kolibri index could not be downloaded.")
            onProgress(DownloadProgress(finalFile.length(), finalFile.length(), "Verifying Kolibri SQLite index…"))
            val valid = KolibriArchiveReader.isValidSqliteFile(finalFile)
            if (!valid) {
                finalFile.delete()
                error("Downloaded file is not a valid Kolibri SQLite database. This channel may be private or unpublished.")
            }
            DownloadedKolibriResult(finalFile, finalFile.length(), sha, valid)
        }.onFailure { err ->
            if (err is CancellationException) throw err
        }
    }

    private fun checkFreeSpace(targetDir: File, expectedBytes: Long, label: String) {
        if (expectedBytes <= 0L) return
        val stat = runCatching { StatFs(targetDir.absolutePath) }.getOrNull() ?: return
        val availBytes = stat.availableBytes
        val safetyMargin = 64L * 1024L * 1024L
        if (availBytes < expectedBytes + safetyMargin) {
            val needMb = (expectedBytes + safetyMargin) / (1024L * 1024L)
            val freeMb = availBytes / (1024L * 1024L)
            error("Not enough free storage for \"$label\" (need ~$needMb MB, only $freeMb MB free).")
        }
    }

    private suspend fun downloadWithResume(
        url: String,
        targetDir: File,
        safeFileName: String,
        fallbackTotalBytes: Long,
        onProgress: (DownloadProgress) -> Unit
    ): Pair<File, String> = withBackgroundPriority {
        val partFile = File(targetDir, "$safeFileName.part")
        val finalFile = File(targetDir, safeFileName)
        var allowResume = partFile.exists() && partFile.length() > 0L
        var inlineSha256: String? = null

        for (attempt in 0..1) {
            val existingBytes = if (allowResume && partFile.exists()) partFile.length() else 0L
            val reqBuilder = Request.Builder()
                .url(url)
                .header("User-Agent", "CampoLibreAndroid/1.0 (OpenSource Offline Companion)")
                .header("Accept", "*/*")
            if (existingBytes > 0L) {
                reqBuilder.header("Range", "bytes=$existingBytes-")
            }

            val shouldRetryFromZero = httpClient.newCall(reqBuilder.build()).execute().use { resp ->
                if (resp.code == 416 && existingBytes > 0L && attempt == 0) {
                    // Stale partial file exceeds or mismatches server length — restart cleanly.
                    partFile.delete()
                    allowResume = false
                    return@use true
                }
                if (!resp.isSuccessful && resp.code != 206) {
                    error("Server returned HTTP ${resp.code} (${resp.message.ifBlank { "download error" }})")
                }

                val contentType = resp.header("Content-Type").orEmpty().lowercase()
                if (contentType.contains("text/html") ||
                    contentType.contains("application/xhtml") ||
                    contentType.contains("application/x-bittorrent") ||
                    contentType.contains("application/metalink")
                ) {
                    error("Server returned unexpected content type ($contentType) instead of a package file.")
                }

                val isResumed = resp.code == 206 && existingBytes > 0L
                val contentLength = resp.body?.contentLength() ?: -1L
                val expectedTotal = when {
                    isResumed && contentLength > 0 -> existingBytes + contentLength
                    contentLength > 0 -> contentLength
                    else -> fallbackTotalBytes
                }
                var written = if (isResumed) existingBytes else 0L
                val stream = resp.body?.byteStream() ?: error("Empty download stream from server.")
                // Compute SHA-256 inline for fresh downloads so we never re-read multi-GB files twice.
                val inlineDigest = if (!isResumed) MessageDigest.getInstance("SHA-256") else null

                FileOutputStream(partFile, isResumed).use { rawOut ->
                    BufferedOutputStream(rawOut, IO_BUFFER_BYTES).use { out ->
                        val buf = ByteArray(IO_BUFFER_BYTES)
                        var lastEmitMs = 0L
                        val statusNote = if (isResumed) "Resuming" else "Downloading"
                        while (true) {
                            coroutineContext.ensureActive()
                            val read = stream.read(buf)
                            if (read <= 0) break
                            out.write(buf, 0, read)
                            inlineDigest?.update(buf, 0, read)
                            written += read
                            val nowMs = monotonicMs()
                            if (shouldEmitProgress(nowMs, lastEmitMs)) {
                                lastEmitMs = nowMs
                                onProgress(
                                    DownloadProgress(
                                        downloadedBytes = written,
                                        totalBytes = expectedTotal,
                                        statusNote = statusNote
                                    )
                                )
                            }
                        }
                        out.flush()
                    }
                    runCatching { rawOut.fd.sync() }
                }
                if (inlineDigest != null) {
                    inlineSha256 = bytesToHex(inlineDigest.digest())
                } else {
                    onProgress(DownloadProgress(written, expectedTotal, "Verifying SHA-256…"))
                }
                false
            }
            if (!shouldRetryFromZero) break
        }

        check(partFile.exists() && partFile.length() > 0L) {
            "Downloaded file is empty — server closed the connection early."
        }

        val sha = inlineSha256 ?: computeFileSha256(partFile) { hashed, total ->
            val pct = if (total > 0L) ((hashed * 100L) / total).toInt().coerceIn(0, 100) else 0
            onProgress(DownloadProgress(hashed, total, "Verifying SHA-256 ($pct%)…"))
        }

        commitFileSafely(partFile, finalFile)
        finalFile to sha
    }

    internal suspend fun computeFileSha256(
        file: File,
        onProgress: ((hashedBytes: Long, totalBytes: Long) -> Unit)? = null
    ): String {
        val digest = MessageDigest.getInstance("SHA-256")
        val total = file.length()
        var hashed = 0L
        var lastEmitMs = 0L
        BufferedInputStream(FileInputStream(file), IO_BUFFER_BYTES).use { input ->
            val buf = ByteArray(IO_BUFFER_BYTES)
            while (true) {
                coroutineContext.ensureActive()
                val r = input.read(buf)
                if (r <= 0) break
                digest.update(buf, 0, r)
                hashed += r
                if (onProgress != null) {
                    val nowMs = monotonicMs()
                    if (shouldEmitProgress(nowMs, lastEmitMs, force = hashed >= total)) {
                        lastEmitMs = nowMs
                        onProgress(hashed, total)
                    }
                }
            }
        }
        return bytesToHex(digest.digest())
    }

    private fun commitFileSafely(partFile: File, finalFile: File) {
        if (finalFile.exists()) {
            finalFile.delete()
        }
        if (partFile.renameTo(finalFile) && finalFile.exists() && finalFile.length() > 0L) {
            return
        }
        // Fallback for Android storage/FUSE edge cases where renameTo() returns false.
        BufferedInputStream(FileInputStream(partFile), IO_BUFFER_BYTES).use { input ->
            FileOutputStream(finalFile).use { rawOut ->
                BufferedOutputStream(rawOut, IO_BUFFER_BYTES).use { output ->
                    val buf = ByteArray(IO_BUFFER_BYTES)
                    while (true) {
                        val r = input.read(buf)
                        if (r <= 0) break
                        output.write(buf, 0, r)
                    }
                    output.flush()
                }
                runCatching { rawOut.fd.sync() }
            }
        }
        partFile.delete()
        check(finalFile.exists() && finalFile.length() > 0L) {
            "Failed to save file to ${finalFile.parentFile?.absolutePath ?: "app storage"}"
        }
    }

    private fun shortHexHash(value: String): String =
        bytesToHex(
            MessageDigest.getInstance("SHA-256")
                .digest(value.toByteArray(Charsets.UTF_8))
                .copyOf(4)
        )
}
