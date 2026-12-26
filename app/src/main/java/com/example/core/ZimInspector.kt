package com.example.core

import android.content.Context
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder

data class ZimHeaderInfo(
    val isValid: Boolean,
    val fileName: String,
    val fileSizeBytes: Long,
    val magicHex: String,
    val majorVersion: Int,
    val minorVersion: Int,
    val uuidHex: String,
    val articleCount: UInt,
    val clusterCount: UInt,
    val urlPtrPos: Long,
    val titlePtrPos: Long,
    val clusterPtrPos: Long,
    val mimeListPos: Long,
    val mainPageIndex: UInt,
    val layoutPageIndex: UInt,
    val checksumPos: Long,
    val note: String
)

/**
 * Parses the official 80-byte OpenZIM binary header (little-endian) without
 * requiring libzim.so or any network server. Mirrors Phase 2 inspection before
 * native libzim integration.
 */
object ZimInspector {
    private const val ZIM_MAGIC = 0x044D495A // "ZIM\x04" little-endian
    private const val HEADER_SIZE = 80

    suspend fun inspectFile(file: File): ZimHeaderInfo = withContext(Dispatchers.IO) {
        if (!file.exists() || !file.isFile) {
            return@withContext invalid(file.name, 0L, "File does not exist on disk")
        }
        val header = ByteArray(HEADER_SIZE)
        val read = file.inputStream().use { it.read(header) }
        parseHeader(file.name, file.length(), header, read)
    }

    suspend fun inspectUri(context: Context, uri: Uri, displayName: String): ZimHeaderInfo =
        withContext(Dispatchers.IO) {
            val header = ByteArray(HEADER_SIZE)
            var totalBytes = 0L
            val read = runCatching {
                context.contentResolver.openInputStream(uri)?.use { stream ->
                    totalBytes = stream.available().toLong().coerceAtLeast(0L)
                    stream.read(header)
                } ?: -1
            }.getOrDefault(-1)
            parseHeader(displayName, totalBytes, header, read)
        }

    fun parseHeader(
        fileName: String,
        fileSizeBytes: Long,
        header: ByteArray,
        bytesRead: Int
    ): ZimHeaderInfo {
        if (bytesRead < HEADER_SIZE) {
            return invalid(
                fileName,
                fileSizeBytes,
                "Archive shorter than 80-byte OpenZIM header (read ${bytesRead.coerceAtLeast(0)} B)"
            )
        }

        val buf = ByteBuffer.wrap(header, 0, HEADER_SIZE).order(ByteOrder.LITTLE_ENDIAN)
        val magic = buf.int
        val magicHex = "0x%08X".format(magic)
        val major = buf.short.toInt() and 0xFFFF
        val minor = buf.short.toInt() and 0xFFFF

        val uuidBytes = ByteArray(16)
        buf.get(uuidBytes)
        val uuidHex = buildString {
            uuidBytes.forEachIndexed { idx, b ->
                if (idx == 4 || idx == 6 || idx == 8 || idx == 10) append('-')
                append("%02x".format(b))
            }
        }

        val articleCount = buf.int.toUInt()
        val clusterCount = buf.int.toUInt()
        val urlPtrPos = buf.long
        val titlePtrPos = buf.long
        val clusterPtrPos = buf.long
        val mimeListPos = buf.long
        val mainPage = buf.int.toUInt()
        val layoutPage = buf.int.toUInt()
        val checksumPos = buf.long

        val valid = magic == ZIM_MAGIC
        val note = if (valid) {
            "Valid OpenZIM v$major.$minor container · $articleCount entries across $clusterCount clusters"
        } else {
            "Magic mismatch ($magicHex != 0x044D495A). Not a valid ZIM archive."
        }

        return ZimHeaderInfo(
            isValid = valid,
            fileName = fileName,
            fileSizeBytes = fileSizeBytes,
            magicHex = magicHex,
            majorVersion = major,
            minorVersion = minor,
            uuidHex = uuidHex,
            articleCount = articleCount,
            clusterCount = clusterCount,
            urlPtrPos = urlPtrPos,
            titlePtrPos = titlePtrPos,
            clusterPtrPos = clusterPtrPos,
            mimeListPos = mimeListPos,
            mainPageIndex = mainPage,
            layoutPageIndex = layoutPage,
            checksumPos = checksumPos,
            note = note
        )
    }

    private fun invalid(name: String, size: Long, note: String) = ZimHeaderInfo(
        isValid = false,
        fileName = name,
        fileSizeBytes = size,
        magicHex = "—",
        majorVersion = 0,
        minorVersion = 0,
        uuidHex = "—",
        articleCount = 0u,
        clusterCount = 0u,
        urlPtrPos = 0L,
        titlePtrPos = 0L,
        clusterPtrPos = 0L,
        mimeListPos = 0L,
        mainPageIndex = 0u,
        layoutPageIndex = 0u,
        checksumPos = 0L,
        note = note
    )
}
