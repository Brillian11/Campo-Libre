package com.example.core

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.RandomAccessFile
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.Locale
import java.util.zip.GZIPInputStream

data class DictionaryEntry(
    val headword: String,
    val languageCode: String,
    val partOfSpeech: String,
    val pronunciation: String = "",
    val definitions: List<String>,
    val synonyms: List<String> = emptyList(),
    val antonyms: List<String> = emptyList(),
    val examples: List<String> = emptyList(),
    val etymology: String = "",
    val inflections: List<String> = emptyList(),
    val quickGloss: String = "",
    val sourceLabel: String = "Offline Lexicon"
)

data class ImportedDictionaryMeta(
    val fileName: String,
    val entryCount: Int,
    val byteSize: Long,
    val formatLabel: String
)

/**
 * Offline lexical dictionary engine (Mode 1 of the Unified UX Switch).
 * Searches:
 * 1. User-imported local dictionaries (.json, .tsv, .txt, and StarDict .idx+.dict/.dict.dz)
 * 2. Built-in bilingual (English + Indonesian) everyday & field/survival lexicon
 * Includes light stemming and prefix suggestions for fast typo-tolerant lookup.
 */
object OfflineDictionaryEngine {

    private const val DICT_DIR = "offline_dictionaries"

    private fun dictDir(context: Context): File {
        return File(context.filesDir, DICT_DIR).apply { if (!exists()) mkdirs() }
    }

    /**
     * Exact + stemmed lookup across imported user dictionaries and built-in lexicon.
     */
    suspend fun lookup(
        context: Context,
        rawQuery: String,
        preferredLang: String? = null
    ): List<DictionaryEntry> = withContext(Dispatchers.IO) {
        val cleaned = normalizeToken(rawQuery)
        if (cleaned.isBlank()) return@withContext emptyList()

        val candidates = buildStemCandidates(cleaned)
        val results = mutableListOf<DictionaryEntry>()

        // 1. Imported custom dictionaries (.json / .tsv / .txt / StarDict .idx)
        val dir = dictDir(context)
        val importedFiles = dir.listFiles().orEmpty().sortedBy { it.name.lowercase(Locale.ROOT) }
        for (file in importedFiles) {
            val lower = file.name.lowercase(Locale.ROOT)
            when {
                lower.endsWith(".json") -> results.addAll(searchJsonDictionary(file, candidates))
                lower.endsWith(".tsv") || lower.endsWith(".txt") -> results.addAll(searchTsvDictionary(file, candidates))
                lower.endsWith(".idx") -> {
                    val baseName = file.nameWithoutExtension
                    val dictFile = File(dir, "$baseName.dict")
                    val dictDzFile = File(dir, "$baseName.dict.dz")
                    val dataFile = when {
                        dictFile.exists() -> dictFile
                        dictDzFile.exists() -> dictDzFile
                        else -> null
                    }
                    if (dataFile != null) {
                        results.addAll(searchStarDict(file, dataFile, candidates))
                    }
                }
            }
        }

        // 2. Built-in bilingual English / Indonesian lexicon
        val builtInMatches = BuiltInLexicon.entries.filter { entry ->
            val hw = entry.headword.lowercase(Locale.ROOT)
            hw in candidates || entry.inflections.any { it.lowercase(Locale.ROOT) in candidates }
        }
        val orderedBuiltIn = if (!preferredLang.isNullOrBlank()) {
            builtInMatches.sortedBy { if (it.languageCode.equals(preferredLang, true)) 0 else 1 }
        } else {
            builtInMatches
        }
        results.addAll(orderedBuiltIn)

        results.distinctBy { "${it.headword.lowercase()}_${it.languageCode}_${it.sourceLabel}" }
    }

    suspend fun suggest(context: Context, rawQuery: String, limit: Int = 6): List<String> =
        withContext(Dispatchers.IO) {
            val prefix = normalizeToken(rawQuery)
            if (prefix.length < 2) return@withContext emptyList()
            val matches = LinkedHashSet<String>()
            for (entry in BuiltInLexicon.entries) {
                if (entry.headword.lowercase(Locale.ROOT).startsWith(prefix)) {
                    matches.add(entry.headword)
                }
                if (matches.size >= limit) break
            }
            if (matches.size < limit) {
                for (entry in BuiltInLexicon.entries) {
                    if (entry.headword.lowercase(Locale.ROOT).contains(prefix)) {
                        matches.add(entry.headword)
                    }
                    if (matches.size >= limit) break
                }
            }
            matches.toList()
        }

    fun listImportedDictionaries(context: Context): List<ImportedDictionaryMeta> {
        val dir = dictDir(context)
        return dir.listFiles().orEmpty()
            .filter {
                val n = it.name.lowercase(Locale.ROOT)
                n.endsWith(".json") || n.endsWith(".tsv") || n.endsWith(".txt") || n.endsWith(".idx")
            }
            .sortedBy { it.name.lowercase(Locale.ROOT) }
            .map { file ->
                val lower = file.name.lowercase(Locale.ROOT)
                val format = when {
                    lower.endsWith(".json") -> "JSON"
                    lower.endsWith(".idx") -> "StarDict"
                    lower.endsWith(".tsv") -> "TSV"
                    else -> "TXT"
                }
                val count = runCatching {
                    when (format) {
                        "TSV", "TXT" -> file.useLines { seq -> seq.count { it.isNotBlank() } }
                        "JSON" -> {
                            val txt = file.readText().trim()
                            if (txt.startsWith("[")) JSONArray(txt).length() else JSONObject(txt).length()
                        }
                        else -> countStarDictEntries(file)
                    }
                }.getOrDefault(0)
                ImportedDictionaryMeta(
                    fileName = file.name,
                    entryCount = count,
                    byteSize = file.length(),
                    formatLabel = format
                )
            }
    }

    suspend fun importDictionaryFile(context: Context, uri: Uri): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val displayName = resolveDisplayName(context, uri)
                .replace(Regex("[^a-zA-Z0-9._-]"), "_")
                .ifBlank { "imported_dict.tsv" }
            val dest = File(dictDir(context), displayName)
            context.contentResolver.openInputStream(uri)?.use { input ->
                dest.outputStream().use { output -> input.copyTo(output) }
            } ?: error("Unable to read selected dictionary file.")
            displayName
        }
    }

    fun deleteImportedDictionary(context: Context, fileName: String) {
        val dir = dictDir(context)
        val file = File(dir, fileName)
        if (file.exists()) file.delete()
        if (fileName.endsWith(".idx", ignoreCase = true)) {
            val base = file.nameWithoutExtension
            File(dir, "$base.dict").takeIf { it.exists() }?.delete()
            File(dir, "$base.dict.dz").takeIf { it.exists() }?.delete()
            File(dir, "$base.ifo").takeIf { it.exists() }?.delete()
        }
    }

    fun normalizeToken(raw: String): String {
        return raw.trim()
            .trim { !it.isLetterOrDigit() && it != '-' && it != '\'' }
            .lowercase(Locale.ROOT)
    }

    fun tokenizeSentence(text: String): List<String> {
        return text.trim()
            .split(Regex("\\s+"))
            .map { it.trim() }
            .filter { it.isNotBlank() }
    }

    private fun buildStemCandidates(token: String): Set<String> {
        val out = LinkedHashSet<String>()
        out.add(token)
        // English light stemming
        if (token.length > 4 && token.endsWith("ing")) {
            out.add(token.dropLast(3))
            out.add(token.dropLast(3) + "e")
            if (token.length > 5 && token[token.length - 4] == token[token.length - 5]) {
                out.add(token.dropLast(4))
            }
        }
        if (token.length > 3 && token.endsWith("ed")) {
            out.add(token.dropLast(2))
            out.add(token.dropLast(1))
        }
        if (token.length > 3 && token.endsWith("es")) out.add(token.dropLast(2))
        if (token.length > 2 && token.endsWith("s")) out.add(token.dropLast(1))
        if (token.length > 4 && token.endsWith("ies")) out.add(token.dropLast(3) + "y")
        // Indonesian prefix/suffix light stemming
        for (prefix in listOf("ber", "ter", "men", "mem", "me", "di", "pe", "ke")) {
            if (token.length > prefix.length + 2 && token.startsWith(prefix)) {
                out.add(token.removePrefix(prefix))
            }
        }
        for (suffix in listOf("nya", "kan", "an", "ku", "mu")) {
            if (token.length > suffix.length + 2 && token.endsWith(suffix)) {
                out.add(token.removeSuffix(suffix))
            }
        }
        if (token.startsWith("per") && token.endsWith("an") && token.length > 7) {
            out.add(token.removePrefix("per").removeSuffix("an"))
        }
        return out
    }

    private fun searchTsvDictionary(file: File, candidates: Set<String>): List<DictionaryEntry> {
        val out = mutableListOf<DictionaryEntry>()
        val sourceLabel = "Imported: ${file.name}"
        runCatching {
            file.useLines { lines ->
                for (line in lines) {
                    if (line.isBlank() || line.startsWith("#")) continue
                    val parts = when {
                        '\t' in line -> line.split('\t', limit = 3)
                        ':' in line -> line.split(':', limit = 2)
                        else -> continue
                    }
                    val hw = parts[0].trim()
                    if (hw.lowercase(Locale.ROOT) in candidates) {
                        val defText = parts.getOrNull(1)?.trim().orEmpty()
                        val gloss = parts.getOrNull(2)?.trim().orEmpty()
                        if (defText.isNotBlank()) {
                            out.add(
                                DictionaryEntry(
                                    headword = hw,
                                    languageCode = "",
                                    partOfSpeech = "entry",
                                    definitions = defText.split(';').map { it.trim() }.filter { it.isNotBlank() },
                                    quickGloss = gloss,
                                    sourceLabel = sourceLabel
                                )
                            )
                        }
                    }
                }
            }
        }
        return out
    }

    private fun searchJsonDictionary(file: File, candidates: Set<String>): List<DictionaryEntry> {
        val out = mutableListOf<DictionaryEntry>()
        val sourceLabel = "Imported: ${file.name}"
        runCatching {
            val raw = file.readText().trim()
            if (raw.startsWith("[")) {
                val arr = JSONArray(raw)
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val hw = obj.optString("word", obj.optString("headword")).trim()
                    if (hw.lowercase(Locale.ROOT) in candidates) {
                        out.add(parseJsonEntry(hw, obj, sourceLabel))
                    }
                }
            } else if (raw.startsWith("{")) {
                val root = JSONObject(raw)
                for (key in candidates) {
                    val direct = root.opt(key) ?: continue
                    when (direct) {
                        is String -> out.add(
                            DictionaryEntry(
                                headword = key,
                                languageCode = "",
                                partOfSpeech = "entry",
                                definitions = listOf(direct),
                                sourceLabel = sourceLabel
                            )
                        )
                        is JSONObject -> out.add(parseJsonEntry(key, direct, sourceLabel))
                    }
                }
            }
        }
        return out
    }

    private fun parseJsonEntry(word: String, obj: JSONObject, sourceLabel: String): DictionaryEntry {
        fun stringList(vararg keys: String): List<String> {
            for (k in keys) {
                val arr = obj.optJSONArray(k)
                if (arr != null) {
                    return (0 until arr.length()).mapNotNull { arr.optString(it).takeIf(String::isNotBlank) }
                }
                val single = obj.optString(k)
                if (single.isNotBlank()) return listOf(single)
            }
            return emptyList()
        }
        return DictionaryEntry(
            headword = word,
            languageCode = obj.optString("lang"),
            partOfSpeech = obj.optString("pos", "entry"),
            pronunciation = obj.optString("pron", obj.optString("ipa")),
            definitions = stringList("definitions", "def", "meaning"),
            synonyms = stringList("synonyms", "syn"),
            antonyms = stringList("antonyms", "ant"),
            examples = stringList("examples", "ex"),
            etymology = obj.optString("etymology", obj.optString("etym")),
            quickGloss = obj.optString("gloss", obj.optString("translation")),
            sourceLabel = sourceLabel
        )
    }

    private fun searchStarDict(idxFile: File, dictFile: File, candidates: Set<String>): List<DictionaryEntry> {
        val out = mutableListOf<DictionaryEntry>()
        val sourceLabel = "StarDict: ${idxFile.nameWithoutExtension}"
        runCatching {
            val idxBytes = idxFile.readBytes()
            val buf = ByteBuffer.wrap(idxBytes).order(ByteOrder.BIG_ENDIAN)
            while (buf.hasRemaining()) {
                val start = buf.position()
                var end = start
                while (end < idxBytes.size && idxBytes[end].toInt() != 0) end++
                if (end >= idxBytes.size || end + 9 > idxBytes.size) break
                val word = String(idxBytes, start, end - start, Charsets.UTF_8)
                buf.position(end + 1)
                val offset = buf.int.toLong() and 0xFFFFFFFFL
                val size = buf.int
                if (word.lowercase(Locale.ROOT) in candidates && size in 1..65536) {
                    val defText = readStarDictChunk(dictFile, offset, size)
                    if (defText.isNotBlank()) {
                        out.add(
                            DictionaryEntry(
                                headword = word,
                                languageCode = "",
                                partOfSpeech = "StarDict",
                                definitions = defText.lines().map { it.trim() }.filter { it.isNotBlank() }.take(8),
                                sourceLabel = sourceLabel
                            )
                        )
                    }
                }
            }
        }
        return out
    }

    private fun countStarDictEntries(idxFile: File): Int {
        var count = 0
        val bytes = idxFile.readBytes()
        var pos = 0
        while (pos < bytes.size) {
            while (pos < bytes.size && bytes[pos].toInt() != 0) pos++
            if (pos + 9 > bytes.size) break
            pos += 9
            count++
        }
        return count
    }

    private fun readStarDictChunk(dictFile: File, offset: Long, size: Int): String {
        return if (dictFile.name.endsWith(".dz", ignoreCase = true)) {
            dictFile.inputStream().use { fis ->
                GZIPInputStream(fis).use { gzis ->
                    var skipped = 0L
                    val skipBuf = ByteArray(4096)
                    while (skipped < offset) {
                        val toRead = minOf(skipBuf.size.toLong(), offset - skipped).toInt()
                        val n = gzis.read(skipBuf, 0, toRead)
                        if (n <= 0) break
                        skipped += n
                    }
                    val baos = ByteArrayOutputStream()
                    val chunkBuf = ByteArray(minOf(4096, size))
                    var total = 0
                    while (total < size) {
                        val n = gzis.read(chunkBuf, 0, minOf(chunkBuf.size, size - total))
                        if (n <= 0) break
                        baos.write(chunkBuf, 0, n)
                        total += n
                    }
                    baos.toString("UTF-8")
                }
            }
        } else {
            RandomAccessFile(dictFile, "r").use { raf ->
                raf.seek(offset)
                val data = ByteArray(size)
                raf.readFully(data)
                String(data, Charsets.UTF_8)
            }
        }
    }

    private fun resolveDisplayName(context: Context, uri: Uri): String {
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
            if (c.moveToFirst()) return c.getString(0) ?: ""
        }
        return uri.lastPathSegment?.substringAfterLast('/') ?: ""
    }
}
