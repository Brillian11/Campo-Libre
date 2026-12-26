package com.example.core

import android.content.Context
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.BufferedInputStream
import java.io.DataInputStream
import java.io.EOFException
import java.io.File
import java.io.InputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder

data class GgufHeaderInfo(
    val fileName: String,
    val fileSizeBytes: Long,
    val isValid: Boolean,
    val magicText: String,
    val version: Int,
    val tensorCount: Long,
    val metadataKvCount: Long,
    val architecture: String?,
    val modelName: String?,
    val contextLength: Long?,
    val fileTypeLabel: String?,
    val note: String,
    val generalType: String? = null,
    val splitCount: Int = 1,
    val splitIndex: Int = 0
) {
    val isVisionProjector: Boolean
        get() {
            val arch = architecture.orEmpty().lowercase()
            val gType = generalType.orEmpty().lowercase()
            val lowerName = fileName.lowercase()
            return gType == "mmproj" ||
                arch == "clip" ||
                arch == "siglip" ||
                arch == "vision" ||
                lowerName.contains("mmproj") ||
                lowerName.contains("projector")
        }

    val isSplitShard: Boolean
        get() = splitCount > 1 || SplitShardRegex.containsMatchIn(fileName)

    fun preflightError(expectedSizeBytes: Long? = null): String? {
        if (!isValid) return note
        if (fileSizeBytes < 1024L * 1024L) {
            return "Model file is too small (${fileSizeBytes / 1024L} KB) or corrupted. Delete and re-download it."
        }
        if (expectedSizeBytes != null && expectedSizeBytes > 0L && fileSizeBytes < (expectedSizeBytes * 0.98).toLong()) {
            val gotMb = fileSizeBytes / (1024L * 1024L)
            val expMb = expectedSizeBytes / (1024L * 1024L)
            return "Download is incomplete ($gotMb MB of $expMb MB). Delete and re-download this model."
        }
        if (isSplitShard) {
            val parts = splitCount.coerceAtLeast(2)
            return "This is a multi-part split GGUF shard ($parts parts). The mobile engine requires a single standalone .gguf file."
        }
        if (isVisionProjector) {
            return "This file is a vision projector (${architecture ?: generalType ?: "mmproj"}), not a standalone chat LLM. Choose a text GGUF such as Qwen2.5-0.5B or Llama-3.2-1B."
        }
        return null
    }
}

private val SplitShardRegex = Regex("-\\d{5}-of-\\d{5}\\.gguf$", RegexOption.IGNORE_CASE)

/**
 * Pure-Kotlin little-endian GGUF v2/v3 binary header and metadata parser.
 * Reads only the leading header + bounded metadata entries so large multi-GB models stay fast and safe.
 */
object GgufInspector {

    private const val GGUF_MAGIC_INT = 0x46554747 // "GGUF" little-endian
    private const val MAX_KV_SCAN = 128
    private const val MAX_STRING_BYTES = 1024

    suspend fun inspectFile(file: File): GgufHeaderInfo = withContext(Dispatchers.IO) {
        if (!file.exists()) {
            return@withContext invalid(file.name, 0L, "File does not exist on disk")
        }
        runCatching {
            file.inputStream().use { parseStream(file.name, file.length(), it) }
        }.getOrElse { err ->
            invalid(file.name, file.length(), err.message ?: "Unable to parse GGUF header")
        }
    }

    suspend fun inspectUri(context: Context, uri: Uri, displayName: String): GgufHeaderInfo =
        withContext(Dispatchers.IO) {
            runCatching {
                context.contentResolver.openInputStream(uri)?.use {
                    parseStream(displayName, 0L, it)
                } ?: invalid(displayName, 0L, "Could not open file stream")
            }.getOrElse { err ->
                invalid(displayName, 0L, err.message ?: "Unable to inspect GGUF stream")
            }
        }

    fun parseStream(fileName: String, fileSizeBytes: Long, rawStream: InputStream): GgufHeaderInfo {
        val input = DataInputStream(BufferedInputStream(rawStream, 32 * 1024))
        val magicBytes = ByteArray(4)
        try {
            input.readFully(magicBytes)
        } catch (_: EOFException) {
            return invalid(fileName, fileSizeBytes, "File shorter than 4-byte GGUF magic")
        }
        val magicInt = ByteBuffer.wrap(magicBytes).order(ByteOrder.LITTLE_ENDIAN).int
        val magicAscii = String(magicBytes, Charsets.US_ASCII)
        if (magicInt != GGUF_MAGIC_INT) {
            return invalid(fileName, fileSizeBytes, "Missing GGUF magic header (got '$magicAscii')")
        }

        val version = readU32LE(input).toInt()
        if (version !in 1..5) {
            return GgufHeaderInfo(
                fileName = fileName,
                fileSizeBytes = fileSizeBytes,
                isValid = false,
                magicText = magicAscii,
                version = version,
                tensorCount = 0L,
                metadataKvCount = 0L,
                architecture = null,
                modelName = null,
                contextLength = null,
                fileTypeLabel = null,
                note = "Unsupported GGUF version v$version"
            )
        }

        val tensorCount = if (version >= 2) readU64LE(input) else readU32LE(input)
        val kvCount = if (version >= 2) readU64LE(input) else readU32LE(input)

        var architecture: String? = null
        var modelName: String? = null
        var contextLength: Long? = null
        var fileTypeCode: Int? = null
        var generalType: String? = null
        var splitCount = 1
        var splitIndex = 0

        val scanCount = kvCount.coerceAtMost(MAX_KV_SCAN.toLong()).toInt()
        runCatching {
            repeat(scanCount) {
                val key = readGgufString(input, version) ?: return@repeat
                val valueType = readU32LE(input).toInt()
                when (valueType) {
                    8 -> { // GGUF_TYPE_STRING
                        val s = readGgufString(input, version)
                        if (key == "general.architecture") architecture = s
                        if (key == "general.name") modelName = s
                        if (key == "general.type") generalType = s
                    }
                    2 -> { // UINT16
                        val v = readU16LE(input)
                        if (key == "split.count") splitCount = v
                        if (key == "split.no") splitIndex = v
                    }
                    3 -> { // INT16
                        val v = readU16LE(input)
                        if (key == "split.count") splitCount = v
                        if (key == "split.no") splitIndex = v
                    }
                    4 -> { // UINT32
                        val v = readU32LE(input)
                        if (key == "general.file_type") fileTypeCode = v.toInt()
                        if (key.endsWith(".context_length")) contextLength = v
                        if (key == "split.count") splitCount = v.toInt()
                        if (key == "split.no") splitIndex = v.toInt()
                    }
                    5 -> { // INT32
                        val v = readI32LE(input)
                        if (key == "general.file_type") fileTypeCode = v
                        if (key.endsWith(".context_length")) contextLength = v.toLong()
                        if (key == "split.count") splitCount = v
                        if (key == "split.no") splitIndex = v
                    }
                    10, 11 -> { // UINT64 / INT64
                        val v = readU64LE(input)
                        if (key.endsWith(".context_length")) contextLength = v
                    }
                    0, 1, 7 -> skipFully(input, 1) // UINT8 / INT8 / BOOL
                    6 -> skipFully(input, 4) // FLOAT32
                    12 -> skipFully(input, 8) // FLOAT64
                    9 -> { // ARRAY — skip safely, stopping scan if huge
                        val elemType = readU32LE(input).toInt()
                        val count = readU64LE(input)
                        if (!skipArray(input, elemType, count, version)) {
                            return@runCatching
                        }
                    }
                    else -> return@runCatching
                }
            }
        }

        val fileTypeLabel = fileTypeCode?.let { decodeFileType(it) }
        return GgufHeaderInfo(
            fileName = fileName,
            fileSizeBytes = fileSizeBytes,
            isValid = true,
            magicText = magicAscii,
            version = version,
            tensorCount = tensorCount,
            metadataKvCount = kvCount,
            architecture = architecture,
            modelName = modelName,
            contextLength = contextLength,
            fileTypeLabel = fileTypeLabel,
            note = "Valid GGUF v$version binary · $tensorCount tensors · $kvCount metadata keys",
            generalType = generalType,
            splitCount = splitCount,
            splitIndex = splitIndex
        )
    }

    private fun decodeFileType(code: Int): String = when (code) {
        0 -> "ALL_F32"
        1 -> "MOSTLY_F16"
        2 -> "MOSTLY_Q4_0"
        3 -> "MOSTLY_Q4_1"
        7 -> "MOSTLY_Q8_0"
        8 -> "MOSTLY_Q5_0"
        9 -> "MOSTLY_Q5_1"
        10 -> "MOSTLY_Q2_K"
        11 -> "MOSTLY_Q3_K_S"
        12 -> "MOSTLY_Q3_K_M"
        13 -> "MOSTLY_Q3_K_L"
        14 -> "MOSTLY_Q4_K_S"
        15 -> "MOSTLY_Q4_K_M"
        16 -> "MOSTLY_Q5_K_S"
        17 -> "MOSTLY_Q5_K_M"
        18 -> "MOSTLY_Q6_K"
        19 -> "MOSTLY_IQ2_XXS"
        20 -> "MOSTLY_IQ2_XS"
        21 -> "MOSTLY_Q2_K_S"
        22 -> "MOSTLY_IQ3_XS"
        23 -> "MOSTLY_IQ3_XXS"
        24 -> "MOSTLY_IQ1_S"
        25 -> "MOSTLY_IQ4_NL"
        26 -> "MOSTLY_IQ3_S"
        27 -> "MOSTLY_IQ3_M"
        28 -> "MOSTLY_IQ2_S"
        29 -> "MOSTLY_IQ2_M"
        30 -> "MOSTLY_IQ4_XS"
        31 -> "MOSTLY_IQ1_M"
        32 -> "MOSTLY_BF16"
        else -> "TYPE_$code"
    }

    private fun readU16LE(input: DataInputStream): Int {
        val buf = ByteArray(2)
        input.readFully(buf)
        return ByteBuffer.wrap(buf).order(ByteOrder.LITTLE_ENDIAN).short.toInt() and 0xFFFF
    }

    private fun readU32LE(input: DataInputStream): Long {
        val buf = ByteArray(4)
        input.readFully(buf)
        return ByteBuffer.wrap(buf).order(ByteOrder.LITTLE_ENDIAN).int.toLong() and 0xFFFF_FFFFL
    }

    private fun readI32LE(input: DataInputStream): Int {
        val buf = ByteArray(4)
        input.readFully(buf)
        return ByteBuffer.wrap(buf).order(ByteOrder.LITTLE_ENDIAN).int
    }

    private fun readU64LE(input: DataInputStream): Long {
        val buf = ByteArray(8)
        input.readFully(buf)
        return ByteBuffer.wrap(buf).order(ByteOrder.LITTLE_ENDIAN).long
    }

    private fun readGgufString(input: DataInputStream, version: Int): String? {
        val len = if (version >= 2) readU64LE(input) else readU32LE(input)
        if (len < 0 || len > 1_000_000L) return null
        if (len <= MAX_STRING_BYTES) {
            val bytes = ByteArray(len.toInt())
            input.readFully(bytes)
            return String(bytes, Charsets.UTF_8)
        }
        skipFully(input, len)
        return null
    }

    private fun skipArray(input: DataInputStream, elemType: Int, count: Long, version: Int): Boolean {
        if (count < 0 || count > 200_000L) return false
        val fixedSize = when (elemType) {
            0, 1, 7 -> 1L
            2, 3 -> 2L
            4, 5, 6 -> 4L
            10, 11, 12 -> 8L
            else -> -1L
        }
        if (fixedSize > 0) {
            skipFully(input, fixedSize * count)
            return true
        }
        if (elemType == 8) {
            if (count > 512L) return false
            repeat(count.toInt()) {
                readGgufString(input, version) ?: return false
            }
            return true
        }
        return false
    }

    private fun skipFully(input: DataInputStream, bytes: Long) {
        var remaining = bytes
        while (remaining > 0) {
            val skipped = input.skip(remaining)
            if (skipped > 0) {
                remaining -= skipped
            } else {
                val b = input.read()
                if (b < 0) throw EOFException("Unexpected EOF while skipping GGUF metadata")
                remaining--
            }
        }
    }

    private fun invalid(fileName: String, sizeBytes: Long, reason: String) = GgufHeaderInfo(
        fileName = fileName,
        fileSizeBytes = sizeBytes,
        isValid = false,
        magicText = "—",
        version = 0,
        tensorCount = 0L,
        metadataKvCount = 0L,
        architecture = null,
        modelName = null,
        contextLength = null,
        fileTypeLabel = null,
        note = reason
    )
}
