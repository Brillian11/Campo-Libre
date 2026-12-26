package com.example.core

import android.content.Context
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.ParcelFileDescriptor
import android.provider.DocumentsContract
import android.text.Html
import android.util.Xml
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.xmlpull.v1.XmlPullParser
import java.io.File
import java.io.FileOutputStream
import java.io.InputStream
import java.security.MessageDigest
import java.util.Locale
import java.util.zip.ZipEntry
import java.util.zip.ZipFile

enum class BookFormat(val extension: String, val label: String) {
    PDF("pdf", "PDF"),
    EPUB("epub", "EPUB")
}

data class CopiedBookFile(
    val file: File,
    val format: BookFormat,
    val byteSize: Long,
    val sha256: String,
    val displayName: String
)

data class EpubChapter(
    val title: String,
    val text: String
)

data class ParsedEpub(
    val title: String,
    val author: String?,
    val language: String?,
    val chapters: List<EpubChapter>
)

data class ScannedBookCandidate(
    val id: String,
    val displayName: String,
    val format: BookFormat,
    val sizeBytes: Long,
    val uri: Uri?,
    val localFile: File? = null,
    val sourceFolder: String
)

/**
 * Zero-permission PDF & EPUB validation, local archival, metadata inspection,
 * EPUB spine/chapter parsing, and SAF folder scanning helpers.
 */
object BookDocumentProcessor {

    private const val BOOKS_DIR_NAME = "library_books"
    private const val MAX_BOOK_BYTES = 150L * 1024L * 1024L
    private const val MAX_EPUB_ENTRY_BYTES = 4 * 1024 * 1024
    private const val MAX_EPUB_TOTAL_CHARS = 3_500_000

    fun resolveBooksDir(context: Context): File =
        File(context.filesDir, BOOKS_DIR_NAME).apply {
            if (!exists()) mkdirs()
        }

    fun isInsideBooksDir(context: Context, path: String?): Boolean {
        if (path.isNullOrBlank()) return false
        val root = runCatching { resolveBooksDir(context).canonicalPath }.getOrNull() ?: return false
        val candidate = runCatching { File(path).canonicalPath }.getOrNull() ?: return false
        return candidate.startsWith(root + File.separator)
    }

    fun detectFormat(displayName: String, mimeType: String?, header: ByteArray, headerLen: Int): BookFormat? {
        val lowerName = displayName.lowercase(Locale.ROOT)
        val lowerMime = mimeType?.lowercase(Locale.ROOT).orEmpty()
        val isPdfMagic = headerLen >= 5 &&
            header[0] == '%'.code.toByte() &&
            header[1] == 'P'.code.toByte() &&
            header[2] == 'D'.code.toByte() &&
            header[3] == 'F'.code.toByte() &&
            header[4] == '-'.code.toByte()
        if (isPdfMagic || lowerName.endsWith(".pdf") || lowerMime == "application/pdf") {
            return BookFormat.PDF
        }
        val isZipMagic = headerLen >= 4 &&
            header[0] == 'P'.code.toByte() &&
            header[1] == 'K'.code.toByte() &&
            ((header[2] == 3.toByte() && header[3] == 4.toByte()) ||
                (header[2] == 5.toByte() && header[3] == 6.toByte()))
        if (lowerName.endsWith(".epub") || lowerMime == "application/epub+zip" || (isZipMagic && lowerName.endsWith(".epub"))) {
            return BookFormat.EPUB
        }
        return null
    }

    suspend fun copyBookFromUri(
        context: Context,
        uri: Uri,
        displayName: String,
        mimeType: String?
    ): Result<CopiedBookFile> = withContext(Dispatchers.IO) {
        runCatching {
            val booksDir = resolveBooksDir(context)
            val staging = File(booksDir, "staging_${System.nanoTime()}.part")
            val digest = MessageDigest.getInstance("SHA-256")
            var total = 0L
            val header = ByteArray(16)
            var headerLen = 0

            try {
                context.contentResolver.openInputStream(uri)?.use { input ->
                    FileOutputStream(staging).use { output ->
                        val buf = ByteArray(64 * 1024)
                        while (true) {
                            val read = input.read(buf)
                            if (read <= 0) break
                            total += read
                            require(total <= MAX_BOOK_BYTES) { "Book exceeds 150 MB offline limit" }
                            if (headerLen < header.size) {
                                val take = (header.size - headerLen).coerceAtMost(read)
                                System.arraycopy(buf, 0, header, headerLen, take)
                                headerLen += take
                            }
                            digest.update(buf, 0, read)
                            output.write(buf, 0, read)
                        }
                        output.flush()
                    }
                } ?: error("Cannot open selected file")

                val format = detectFormat(displayName, mimeType, header, headerLen)
                    ?: error("Unsupported book format — select a PDF or EPUB file")
                validateMagic(format, header, headerLen)

                val sha = digest.digest().joinToString("") { "%02x".format(it) }
                val cleanBase = displayName.substringBeforeLast('.')
                    .replace(Regex("[^A-Za-z0-9._-]+"), "_")
                    .trim('_')
                    .take(48)
                    .ifBlank { "book" }
                val dest = File(booksDir, "${sha.take(12)}_${cleanBase}.${format.extension}")
                if (dest.exists() && dest.length() == total) {
                    staging.delete()
                } else {
                    if (dest.exists()) dest.delete()
                    if (!staging.renameTo(dest)) {
                        staging.copyTo(dest, overwrite = true)
                        staging.delete()
                    }
                }
                CopiedBookFile(
                    file = dest,
                    format = format,
                    byteSize = dest.length(),
                    sha256 = sha,
                    displayName = displayName
                )
            } catch (t: Throwable) {
                staging.delete()
                throw t
            }
        }
    }

    suspend fun copyBookFromLocalFile(
        context: Context,
        sourceFile: File
    ): Result<CopiedBookFile> = withContext(Dispatchers.IO) {
        runCatching {
            require(sourceFile.exists() && sourceFile.isFile) { "File not found: ${sourceFile.name}" }
            require(sourceFile.length() <= MAX_BOOK_BYTES) { "Book exceeds 150 MB offline limit" }
            val header = ByteArray(16)
            val headerLen = sourceFile.inputStream().use { it.read(header) }.coerceAtLeast(0)
            val format = detectFormat(sourceFile.name, null, header, headerLen)
                ?: error("Not a valid PDF or EPUB file")
            validateMagic(format, header, headerLen)

            val digest = MessageDigest.getInstance("SHA-256")
            sourceFile.inputStream().use { input ->
                val buf = ByteArray(64 * 1024)
                while (true) {
                    val r = input.read(buf)
                    if (r <= 0) break
                    digest.update(buf, 0, r)
                }
            }
            val sha = digest.digest().joinToString("") { "%02x".format(it) }
            val booksDir = resolveBooksDir(context)
            val cleanBase = sourceFile.name.substringBeforeLast('.')
                .replace(Regex("[^A-Za-z0-9._-]+"), "_")
                .trim('_')
                .take(48)
                .ifBlank { "book" }
            val dest = File(booksDir, "${sha.take(12)}_${cleanBase}.${format.extension}")
            if (!dest.exists() || dest.length() != sourceFile.length()) {
                sourceFile.copyTo(dest, overwrite = true)
            }
            CopiedBookFile(
                file = dest,
                format = format,
                byteSize = dest.length(),
                sha256 = sha,
                displayName = sourceFile.name
            )
        }
    }

    private fun validateMagic(format: BookFormat, header: ByteArray, headerLen: Int) {
        when (format) {
            BookFormat.PDF -> {
                val ok = headerLen >= 5 &&
                    header[0] == '%'.code.toByte() &&
                    header[1] == 'P'.code.toByte() &&
                    header[2] == 'D'.code.toByte() &&
                    header[3] == 'F'.code.toByte() &&
                    header[4] == '-'.code.toByte()
                require(ok) { "File is not a valid PDF (missing %PDF- header)" }
            }
            BookFormat.EPUB -> {
                val ok = headerLen >= 4 &&
                    header[0] == 'P'.code.toByte() &&
                    header[1] == 'K'.code.toByte()
                require(ok) { "File is not a valid EPUB archive (missing ZIP header)" }
            }
        }
    }

    suspend fun getPdfPageCount(file: File): Result<Int> = withContext(Dispatchers.IO) {
        runCatching {
            ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
                PdfRenderer(pfd).use { renderer ->
                    renderer.pageCount
                }
            }
        }
    }

    /**
     * Renders page 1 of a local PDF into a small, RAM-safe cover thumbnail bitmap.
     */
    suspend fun renderPdfCoverBitmap(
        file: File,
        targetWidthPx: Int = 220
    ): android.graphics.Bitmap? = withContext(Dispatchers.IO) {
        if (!file.exists()) return@withContext null
        runCatching {
            ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
                PdfRenderer(pfd).use { renderer ->
                    if (renderer.pageCount <= 0) return@use null
                    renderer.openPage(0).use { page ->
                        val ratio = page.height.toFloat() / page.width.coerceAtLeast(1).toFloat()
                        val outW = targetWidthPx.coerceIn(120, 320)
                        val outH = (outW * ratio).toInt().coerceIn(140, 440)
                        val bmp = android.graphics.Bitmap.createBitmap(
                            outW,
                            outH,
                            android.graphics.Bitmap.Config.ARGB_8888
                        )
                        bmp.eraseColor(android.graphics.Color.WHITE)
                        page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                        bmp
                    }
                }
            }
        }.getOrNull()
    }

    /**
     * Extracts the embedded cover image bytes from an EPUB archive using EPUB 3 cover-image,
     * EPUB 2 meta cover reference, filename matching, or first embedded image fallback.
     */
    suspend fun extractEpubCoverBytes(file: File, maxBytes: Int = 3 * 1024 * 1024): ByteArray? =
        withContext(Dispatchers.IO) {
            if (!file.exists()) return@withContext null
            runCatching {
                ZipFile(file).use { zip ->
                    val opfPath = readContainerOpfPath(zip)
                    val opfDir = opfPath?.substringBeforeLast('/', missingDelimiterValue = "").orEmpty()
                    var coverPath: String? = null

                    if (!opfPath.isNullOrBlank()) {
                        val opfEntry = findZipEntrySafe(zip, opfPath)
                        if (opfEntry != null) {
                            coverPath = findOpfCoverPath(zip.getInputStream(opfEntry), opfDir)
                        }
                    }

                    val candidateEntry = coverPath?.let { findZipEntrySafe(zip, it) }
                        ?: run {
                            val images = ArrayList<ZipEntry>()
                            val entries = zip.entries()
                            while (entries.hasMoreElements()) {
                                val e = entries.nextElement()
                                if (e.isDirectory || e.name.contains("__MACOSX")) continue
                                val lower = e.name.lowercase(Locale.ROOT)
                                if (lower.endsWith(".jpg") || lower.endsWith(".jpeg") ||
                                    lower.endsWith(".png") || lower.endsWith(".webp")
                                ) {
                                    images.add(e)
                                }
                            }
                            images.firstOrNull { it.name.lowercase(Locale.ROOT).contains("cover") }
                                ?: images.firstOrNull()
                        } ?: return@use null

                    readEntryBytesBounded(zip, candidateEntry, maxBytes)
                }
            }.getOrNull()
        }

    private fun findOpfCoverPath(input: InputStream, opfDir: String): String? {
        var metaCoverId: String? = null
        var propCoverHref: String? = null
        val imageManifest = LinkedHashMap<String, String>()

        input.use { stream ->
            val parser = Xml.newPullParser()
            parser.setFeature(XmlPullParser.FEATURE_PROCESS_NAMESPACES, false)
            parser.setInput(stream, "UTF-8")
            var event = parser.eventType
            while (event != XmlPullParser.END_DOCUMENT) {
                if (event == XmlPullParser.START_TAG) {
                    val localName = parser.name.substringAfter(':').lowercase(Locale.ROOT)
                    when (localName) {
                        "meta" -> {
                            val name = parser.getAttributeValue(null, "name")
                            val content = parser.getAttributeValue(null, "content")
                            if (name.equals("cover", true) && !content.isNullOrBlank()) {
                                metaCoverId = content
                            }
                        }
                        "item" -> {
                            val id = parser.getAttributeValue(null, "id").orEmpty()
                            val href = parser.getAttributeValue(null, "href").orEmpty()
                            val media = parser.getAttributeValue(null, "media-type").orEmpty().lowercase(Locale.ROOT)
                            val props = parser.getAttributeValue(null, "properties").orEmpty().lowercase(Locale.ROOT)
                            val isImage = media.startsWith("image/") ||
                                href.lowercase(Locale.ROOT).let {
                                    it.endsWith(".jpg") || it.endsWith(".jpeg") || it.endsWith(".png") || it.endsWith(".webp")
                                }
                            if (isImage && href.isNotBlank()) {
                                val decoded = Uri.decode(href).substringBefore('#')
                                if (props.contains("cover-image") && propCoverHref == null) {
                                    propCoverHref = decoded
                                }
                                if (id.isNotBlank()) imageManifest[id] = decoded
                            }
                        }
                    }
                }
                event = parser.next()
            }
        }

        val chosen = propCoverHref
            ?: metaCoverId?.let { imageManifest[it] }
            ?: imageManifest.entries.firstOrNull {
                it.key.contains("cover", true) || it.value.contains("cover", true)
            }?.value
            ?: imageManifest.values.firstOrNull()
        return chosen?.let { resolveZipRelativePath(opfDir, it) }
    }

    private fun readEntryBytesBounded(zip: ZipFile, entry: ZipEntry, maxBytes: Int): ByteArray? {
        zip.getInputStream(entry).use { input ->
            val buf = ByteArray(16 * 1024)
            val out = java.io.ByteArrayOutputStream()
            var total = 0
            while (total < maxBytes) {
                val read = input.read(buf, 0, minOf(buf.size, maxBytes - total))
                if (read <= 0) break
                out.write(buf, 0, read)
                total += read
            }
            return out.toByteArray().takeIf { it.isNotEmpty() }
        }
    }

    suspend fun parseEpub(file: File, fallbackTitle: String): Result<ParsedEpub> = withContext(Dispatchers.IO) {
        runCatching {
            ZipFile(file).use { zip ->
                val opfPath = readContainerOpfPath(zip)
                val opfDir = opfPath?.substringBeforeLast('/', missingDelimiterValue = "").orEmpty()

                var bookTitle: String? = null
                var bookAuthor: String? = null
                var bookLang: String? = null
                val orderedPaths = ArrayList<String>()

                if (!opfPath.isNullOrBlank()) {
                    val opfEntry = findZipEntrySafe(zip, opfPath)
                    if (opfEntry != null) {
                        val parsed = parseOpfPackage(zip.getInputStream(opfEntry))
                        bookTitle = parsed.title?.takeIf { it.isNotBlank() }
                        bookAuthor = parsed.author?.takeIf { it.isNotBlank() }
                        bookLang = parsed.language?.takeIf { it.isNotBlank() }
                        for (idref in parsed.spineIds) {
                            val rawHref = parsed.manifestHrefs[idref] ?: continue
                            val resolved = resolveZipRelativePath(opfDir, rawHref.substringBefore('#'))
                            if (resolved.isNotBlank() && isHtmlLike(resolved)) {
                                orderedPaths.add(resolved)
                            }
                        }
                        if (orderedPaths.isEmpty()) {
                            parsed.manifestHrefs.values.filter { isHtmlLike(it) }.forEach { rawHref ->
                                val resolved = resolveZipRelativePath(opfDir, rawHref.substringBefore('#'))
                                if (resolved.isNotBlank()) orderedPaths.add(resolved)
                            }
                        }
                    }
                }

                // Fallback when container.xml/opf is missing or malformed
                if (orderedPaths.isEmpty()) {
                    val entries = zip.entries()
                    while (entries.hasMoreElements()) {
                        val entry = entries.nextElement()
                        if (!entry.isDirectory && isHtmlLike(entry.name) && !entry.name.contains("__MACOSX")) {
                            orderedPaths.add(entry.name)
                        }
                    }
                    orderedPaths.sort()
                }

                val chapters = ArrayList<EpubChapter>()
                var totalChars = 0
                for ((idx, path) in orderedPaths.distinct().withIndex()) {
                    if (totalChars >= MAX_EPUB_TOTAL_CHARS) break
                    val entry = findZipEntrySafe(zip, path) ?: continue
                    val html = readEntryTextBounded(zip, entry)
                    if (html.isBlank()) continue
                    val (chapterTitle, plainText) = extractHtmlChapter(
                        html = html,
                        fallbackTitle = path.substringAfterLast('/').substringBeforeLast('.')
                            .replace(Regex("[_-]+"), " ")
                            .replaceFirstChar { it.titlecase(Locale.ROOT) }
                            .ifBlank { "Chapter ${idx + 1}" }
                    )
                    if (plainText.length < 15) continue
                    val remaining = (MAX_EPUB_TOTAL_CHARS - totalChars).coerceAtLeast(0)
                    val trimmedText = if (plainText.length > remaining) plainText.take(remaining) else plainText
                    chapters.add(EpubChapter(title = chapterTitle, text = trimmedText))
                    totalChars += trimmedText.length
                }

                require(chapters.isNotEmpty()) { "No readable chapters found inside EPUB" }
                ParsedEpub(
                    title = bookTitle ?: fallbackTitle,
                    author = bookAuthor,
                    language = bookLang,
                    chapters = chapters
                )
            }
        }
    }

    private fun readContainerOpfPath(zip: ZipFile): String? {
        val entry = findZipEntrySafe(zip, "META-INF/container.xml") ?: return null
        return runCatching {
            zip.getInputStream(entry).use { input ->
                val parser = Xml.newPullParser()
                parser.setFeature(XmlPullParser.FEATURE_PROCESS_NAMESPACES, false)
                parser.setInput(input, "UTF-8")
                var event = parser.eventType
                while (event != XmlPullParser.END_DOCUMENT) {
                    if (event == XmlPullParser.START_TAG && parser.name.substringAfter(':').equals("rootfile", true)) {
                        val fullPath = parser.getAttributeValue(null, "full-path")
                        if (!fullPath.isNullOrBlank()) return@use fullPath
                    }
                    event = parser.next()
                }
                null
            }
        }.getOrNull()
    }

    private data class OpfInfo(
        val title: String?,
        val author: String?,
        val language: String?,
        val manifestHrefs: Map<String, String>,
        val spineIds: List<String>
    )

    private fun parseOpfPackage(input: InputStream): OpfInfo {
        var title: String? = null
        var author: String? = null
        var language: String? = null
        val manifest = LinkedHashMap<String, String>()
        val spine = ArrayList<String>()

        input.use { stream ->
            val parser = Xml.newPullParser()
            parser.setFeature(XmlPullParser.FEATURE_PROCESS_NAMESPACES, false)
            parser.setInput(stream, "UTF-8")
            var event = parser.eventType
            var currentTag = ""
            while (event != XmlPullParser.END_DOCUMENT) {
                when (event) {
                    XmlPullParser.START_TAG -> {
                        val localName = parser.name.substringAfter(':').lowercase(Locale.ROOT)
                        currentTag = localName
                        when (localName) {
                            "item" -> {
                                val id = parser.getAttributeValue(null, "id")
                                val href = parser.getAttributeValue(null, "href")
                                val media = parser.getAttributeValue(null, "media-type").orEmpty().lowercase(Locale.ROOT)
                                if (!id.isNullOrBlank() && !href.isNullOrBlank()) {
                                    if (media.contains("html") || media.contains("xml") || isHtmlLike(href)) {
                                        manifest[id] = Uri.decode(href)
                                    }
                                }
                            }
                            "itemref" -> {
                                val idref = parser.getAttributeValue(null, "idref")
                                val linear = parser.getAttributeValue(null, "linear")
                                if (!idref.isNullOrBlank() && !linear.equals("no", true)) {
                                    spine.add(idref)
                                }
                            }
                        }
                    }
                    XmlPullParser.TEXT -> {
                        val text = parser.text?.trim().orEmpty()
                        if (text.isNotEmpty()) {
                            when (currentTag) {
                                "title" -> if (title == null) title = text
                                "creator" -> if (author == null) author = text
                                "language" -> if (language == null) language = text
                            }
                        }
                    }
                    XmlPullParser.END_TAG -> currentTag = ""
                }
                event = parser.next()
            }
        }
        return OpfInfo(title, author, language, manifest, spine)
    }

    private fun extractHtmlChapter(html: String, fallbackTitle: String): Pair<String, String> {
        val headingMatch = Regex("<(h1|h2|title)[^>]*>(.*?)</\\1>", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL))
            .find(html)
        val rawTitle = headingMatch?.groupValues?.getOrNull(2)
            ?.let { stripTagsCompact(it) }
            ?.take(96)
            ?.trim()
        val chapterTitle = rawTitle?.takeIf { it.length in 2..96 } ?: fallbackTitle

        val cleaned = html
            .replace(Regex("<script[^>]*>.*?</script>", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)), " ")
            .replace(Regex("<style[^>]*>.*?</style>", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)), " ")
            .replace(Regex("<head[^>]*>.*?</head>", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)), " ")
            .replace(Regex("(?i)<br\\s*/?>"), "\n")
            .replace(Regex("(?i)</(p|div|li|h[1-6]|tr|blockquote|section|article)>"), "\n\n")
            .replace(Regex("(?i)<li[^>]*>"), "• ")

        val decoded = Html.fromHtml(cleaned, Html.FROM_HTML_MODE_COMPACT).toString()
        val normalized = decoded
            .replace('\u00A0', ' ')
            .lines()
            .map { it.trim().replace(Regex("[ \\t]+"), " ") }
            .joinToString("\n")
            .replace(Regex("\n{3,}"), "\n\n")
            .trim()

        return chapterTitle to normalized
    }

    private fun stripTagsCompact(raw: String): String =
        Html.fromHtml(raw.replace(Regex("<[^>]+>"), " "), Html.FROM_HTML_MODE_COMPACT)
            .toString()
            .replace(Regex("\\s+"), " ")
            .trim()

    private fun isHtmlLike(path: String): Boolean {
        val lower = path.lowercase(Locale.ROOT)
        return lower.endsWith(".xhtml") || lower.endsWith(".html") || lower.endsWith(".htm")
    }

    private fun resolveZipRelativePath(baseDir: String, href: String): String {
        val combined = if (baseDir.isBlank()) href else "$baseDir/$href"
        val segments = ArrayDeque<String>()
        for (part in combined.replace('\\', '/').split('/')) {
            when {
                part.isEmpty() || part == "." -> continue
                part == ".." -> if (segments.isNotEmpty()) segments.removeLast()
                else -> segments.addLast(part)
            }
        }
        return segments.joinToString("/")
    }

    private fun findZipEntrySafe(zip: ZipFile, path: String): ZipEntry? {
        if (path.contains("..")) return null
        zip.getEntry(path)?.let { return it }
        val lower = path.lowercase(Locale.ROOT)
        val entries = zip.entries()
        while (entries.hasMoreElements()) {
            val e = entries.nextElement()
            if (e.name.equals(lower, ignoreCase = true)) return e
        }
        return null
    }

    private fun readEntryTextBounded(zip: ZipFile, entry: ZipEntry): String {
        zip.getInputStream(entry).use { input ->
            val buf = ByteArray(16 * 1024)
            val out = java.io.ByteArrayOutputStream()
            var total = 0
            while (total < MAX_EPUB_ENTRY_BYTES) {
                val read = input.read(buf, 0, minOf(buf.size, MAX_EPUB_ENTRY_BYTES - total))
                if (read <= 0) break
                out.write(buf, 0, read)
                total += read
            }
            return out.toString(Charsets.UTF_8.name())
        }
    }

    /**
     * Recursively scans a user-selected SAF directory tree (zero storage permission)
     * for PDF and EPUB books.
     */
    suspend fun scanDocumentTree(
        context: Context,
        treeUri: Uri,
        maxDepth: Int = 3,
        maxFiles: Int = 80
    ): List<ScannedBookCandidate> = withContext(Dispatchers.IO) {
        val results = ArrayList<ScannedBookCandidate>()
        val rootDocId = runCatching { DocumentsContract.getTreeDocumentId(treeUri) }.getOrNull() ?: return@withContext results
        val rootLabel = rootDocId.substringAfter(':').substringAfterLast('/').ifBlank { "Selected folder" }

        fun walk(parentDocId: String, folderLabel: String, depth: Int) {
            if (depth > maxDepth || results.size >= maxFiles) return
            val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, parentDocId)
            val projection = arrayOf(
                DocumentsContract.Document.COLUMN_DOCUMENT_ID,
                DocumentsContract.Document.COLUMN_DISPLAY_NAME,
                DocumentsContract.Document.COLUMN_MIME_TYPE,
                DocumentsContract.Document.COLUMN_SIZE
            )
            runCatching {
                context.contentResolver.query(childrenUri, projection, null, null, null)?.use { cursor ->
                    val idCol = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_DOCUMENT_ID)
                    val nameCol = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_DISPLAY_NAME)
                    val mimeCol = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_MIME_TYPE)
                    val sizeCol = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_SIZE)
                    while (cursor.moveToNext() && results.size < maxFiles) {
                        val docId = if (idCol >= 0) cursor.getString(idCol) else continue
                        val name = if (nameCol >= 0) cursor.getString(nameCol) ?: "" else ""
                        if (name.startsWith(".")) continue
                        val mime = if (mimeCol >= 0) cursor.getString(mimeCol) ?: "" else ""
                        val size = if (sizeCol >= 0 && !cursor.isNull(sizeCol)) cursor.getLong(sizeCol) else 0L

                        if (mime == DocumentsContract.Document.MIME_TYPE_DIR) {
                            walk(docId, name.ifBlank { folderLabel }, depth + 1)
                        } else {
                            val lower = name.lowercase(Locale.ROOT)
                            val format = when {
                                lower.endsWith(".pdf") || mime == "application/pdf" -> BookFormat.PDF
                                lower.endsWith(".epub") || mime == "application/epub+zip" -> BookFormat.EPUB
                                else -> null
                            } ?: continue
                            val docUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, docId)
                            results.add(
                                ScannedBookCandidate(
                                    id = "tree_${docId.hashCode()}",
                                    displayName = name.ifBlank { "book.${format.extension}" },
                                    format = format,
                                    sizeBytes = size,
                                    uri = docUri,
                                    localFile = null,
                                    sourceFolder = folderLabel
                                )
                            )
                        }
                    }
                }
            }
        }

        walk(rootDocId, rootLabel, 0)
        results.sortedBy { it.displayName.lowercase(Locale.ROOT) }
    }

    /**
     * Scans app-owned storage folders (internal & external filesDir) for any manually
     * placed PDF or EPUB files without requiring storage permissions.
     */
    suspend fun scanAppOwnedDirs(context: Context): List<ScannedBookCandidate> = withContext(Dispatchers.IO) {
        val booksDirCanonical = runCatching { resolveBooksDir(context).canonicalPath }.getOrNull()
        val roots = buildList {
            context.getExternalFilesDir(null)?.let { add(it) }
            add(context.filesDir)
        }
        val found = ArrayList<ScannedBookCandidate>()
        val seenPaths = HashSet<String>()

        fun walk(dir: File, depth: Int) {
            if (depth > 3 || found.size >= 60) return
            val canonical = runCatching { dir.canonicalPath }.getOrNull() ?: return
            if (canonical == booksDirCanonical) return
            if (dir.name.startsWith(".") || dir.name in setOf("databases", "shared_prefs", "datastore", "cache", "code_cache")) return
            val children = dir.listFiles() ?: return
            for (child in children) {
                if (child.isDirectory) {
                    walk(child, depth + 1)
                } else if (child.isFile && child.length() > 0L) {
                    val lower = child.name.lowercase(Locale.ROOT)
                    val format = when {
                        lower.endsWith(".pdf") -> BookFormat.PDF
                        lower.endsWith(".epub") -> BookFormat.EPUB
                        else -> null
                    } ?: continue
                    val path = runCatching { child.canonicalPath }.getOrNull() ?: continue
                    if (seenPaths.add(path)) {
                        found.add(
                            ScannedBookCandidate(
                                id = "local_${path.hashCode()}",
                                displayName = child.name,
                                format = format,
                                sizeBytes = child.length(),
                                uri = null,
                                localFile = child,
                                sourceFolder = child.parentFile?.name ?: "App storage"
                            )
                        )
                    }
                }
            }
        }

        roots.forEach { walk(it, 0) }
        found.sortedBy { it.displayName.lowercase(Locale.ROOT) }
    }
}
