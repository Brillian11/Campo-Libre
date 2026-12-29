package com.example.core

import android.content.Context
import android.util.Xml
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import org.xmlpull.v1.XmlPullParser
import java.io.File
import java.io.FileOutputStream
import java.io.StringReader
import java.net.URLEncoder
import java.util.Locale
import java.util.concurrent.TimeUnit

enum class ResearchSource(
    val id: String,
    val label: String,
    val shortBadge: String,
    val supportsLangFilter: Boolean = false
) {
    ALL("all", "All OA", "ALL"),
    OPENALEX("openalex", "OpenAlex", "OpenAlex", supportsLangFilter = true),
    ARXIV("arxiv", "arXiv", "arXiv"),
    EUROPE_PMC("europe_pmc", "Europe PMC", "PMC"),
    BIORXIV_MEDRXIV("biorxiv", "bioRxiv / medRxiv", "Preprint"),
    SEMANTIC_SCHOLAR("semantic", "Semantic Scholar", "S2"),
    DOAJ("doaj", "DOAJ", "DOAJ"),
    ZENODO("zenodo", "Zenodo", "Zenodo"),
    HAL("hal", "HAL", "HAL", supportsLangFilter = true),
    INTERNET_ARCHIVE("archive", "Internet Archive", "Archive", supportsLangFilter = true),
    OPEN_LIBRARY("openlibrary", "OpenLibrary", "Books", supportsLangFilter = true)
}

data class ResearchPaperItem(
    val id: String,
    val title: String,
    val authors: String,
    val year: String,
    val source: ResearchSource,
    val abstractText: String,
    val pdfUrl: String?,
    val landingUrl: String?,
    val doi: String?,
    val license: String?,
    val language: String?,
    val formatLabel: String = "PDF",
    val thumbnailUrl: String? = null
)

data class SourceEvaluationRow(
    val name: String,
    val category: String,
    val apiStatus: String,
    val supportsDirectPdf: String,
    val legalRiskNote: String,
    val integrated: Boolean,
    val isRestrictedRisk: Boolean = false
)

val EvaluatedResearchSources: List<SourceEvaluationRow> = listOf(
    SourceEvaluationRow(
        name = "OpenAlex",
        category = "Scholarly Graph",
        apiStatus = "Open REST API (no key required; polite User-Agent/email recommended)",
        supportsDirectPdf = "Yes (OA PDF endpoint)",
        legalRiskNote = "Low — CC0 metadata; links strictly to publisher/repository open-access copies.",
        integrated = true
    ),
    SourceEvaluationRow(
        name = "arXiv",
        category = "Preprints",
        apiStatus = "Open Atom API (no key; ~1 req/3s courtesy limit)",
        supportsDirectPdf = "Yes (direct PDF)",
        legalRiskNote = "Low — author-deposited open preprints in physics, CS, math, q-bio, stats.",
        integrated = true
    ),
    SourceEvaluationRow(
        name = "Europe PMC / PubMed Central",
        category = "Biomedical OA",
        apiStatus = "Open REST JSON API (no key)",
        supportsDirectPdf = "Yes (OA PMC PDFs)",
        legalRiskNote = "Low — peer-reviewed open-access biomedical & life-science literature.",
        integrated = true
    ),
    SourceEvaluationRow(
        name = "bioRxiv / medRxiv",
        category = "Life/Med Preprints",
        apiStatus = "Indexed via Europe PMC preprint feed (SRC:PPR); bioRxiv API lacks full-text search",
        supportsDirectPdf = "Yes (where PDF is open)",
        legalRiskNote = "Low — author-submitted preprints (not peer-reviewed; verify clinical claims).",
        integrated = true
    ),
    SourceEvaluationRow(
        name = "Semantic Scholar",
        category = "Scholarly AI Search",
        apiStatus = "Public Graph API (no key; rate-limited under shared IP)",
        supportsDirectPdf = "Yes (openAccessPdf)",
        legalRiskNote = "Low — surfaces legitimate open-access PDFs and citation metadata.",
        integrated = true
    ),
    SourceEvaluationRow(
        name = "DOAJ",
        category = "OA Journals",
        apiStatus = "Open Search REST API (no key)",
        supportsDirectPdf = "Metadata + full-text link",
        legalRiskNote = "Low — strictly curated directory of legitimate open-access journals.",
        integrated = true
    ),
    SourceEvaluationRow(
        name = "Zenodo",
        category = "Open Repository",
        apiStatus = "Open REST API (no key; access_right=open filter)",
        supportsDirectPdf = "Yes (direct PDF files)",
        legalRiskNote = "Low — CERN-operated open research repository with explicit licenses.",
        integrated = true
    ),
    SourceEvaluationRow(
        name = "HAL",
        category = "Open Archive",
        apiStatus = "Open Solr JSON API (no key; strong French/European coverage)",
        supportsDirectPdf = "Yes (fileMain_s PDF)",
        legalRiskNote = "Low — French national open academic archive.",
        integrated = true
    ),
    SourceEvaluationRow(
        name = "Internet Archive",
        category = "Books & Texts",
        apiStatus = "Open Advanced Search API (no key)",
        supportsDirectPdf = "Yes (public-domain PDFs)",
        legalRiskNote = "Low–Medium — prefer public-domain/open collections; respects Archive lending rules.",
        integrated = true
    ),
    SourceEvaluationRow(
        name = "OpenLibrary",
        category = "Public Domain Books",
        apiStatus = "Open Search JSON API (no key)",
        supportsDirectPdf = "Links to IA PDF when public",
        legalRiskNote = "Low — Internet Archive book catalog metadata.",
        integrated = true
    ),
    SourceEvaluationRow(
        name = "Unpaywall",
        category = "DOI OA Resolver",
        apiStatus = "Open REST API v2 by DOI (requires contact email parameter)",
        supportsDirectPdf = "Resolves legal OA PDF",
        legalRiskNote = "Low — resolves legal green/gold open-access copies from DOIs on demand.",
        integrated = true
    ),
    SourceEvaluationRow(
        name = "CORE",
        category = "OA Aggregator",
        apiStatus = "API v3 requires a registered API key (not bundled in client app)",
        supportsDirectPdf = "Yes (with API key)",
        legalRiskNote = "Low — legitimate OA aggregator; omitted from live search until user key backend exists.",
        integrated = false
    ),
    SourceEvaluationRow(
        name = "BASE",
        category = "Academic Search",
        apiStatus = "OAI/API requires institutional IP registration",
        supportsDirectPdf = "Mostly metadata/links",
        legalRiskNote = "Low — Bielefeld University index; excluded from direct client search due to IP gating.",
        integrated = false
    ),
    SourceEvaluationRow(
        name = "Anna's Archive",
        category = "Shadow Library",
        apiStatus = "Not integrated",
        supportsDirectPdf = "Blocked / Not supported",
        legalRiskNote = "HIGH LEGAL & ToS RISK — distributes copyrighted/paywalled works without authorization. Intentionally excluded.",
        integrated = false,
        isRestrictedRisk = true
    ),
    SourceEvaluationRow(
        name = "Sci-Hub",
        category = "Shadow Library",
        apiStatus = "Not integrated",
        supportsDirectPdf = "Blocked / Not supported",
        legalRiskNote = "HIGH LEGAL & ToS RISK — circumvents publisher paywalls/DRM and faces copyright injunctions. Intentionally excluded.",
        integrated = false,
        isRestrictedRisk = true
    )
)

data class ResearchSearchResponse(
    val items: List<ResearchPaperItem>,
    val sourceWarnings: List<String>
)

/**
 * Multi-source open-access research & public-domain book search client.
 * Queries legitimate open APIs only — zero paywall circumvention, zero API keys required.
 */
object OpenResearchClient {
    private const val USER_AGENT = "CampoLibreAndroid/1.0 (https://campolibre.local; mailto:open-access@campolibre.local)"
    private const val BROWSER_USER_AGENT =
        "Mozilla/5.0 (Linux; Android 14; Mobile) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/130.0.0.0 Mobile Safari/537.36"
    private const val POLITE_EMAIL = "open-access@campolibre.local"
    private val PMC_ID_REGEX = Regex("""(PMC\d{4,})""", RegexOption.IGNORE_CASE)
    private val META_CITATION_PDF_REGEX = Regex(
        """<meta[^>]+name\s*=\s*["']citation_pdf_url["'][^>]+content\s*=\s*["']([^"']+)["']""",
        RegexOption.IGNORE_CASE
    )
    private val META_CITATION_PDF_REV_REGEX = Regex(
        """<meta[^>]+content\s*=\s*["']([^"']+)["'][^>]+name\s*=\s*["']citation_pdf_url["']""",
        RegexOption.IGNORE_CASE
    )
    private val EMBED_PDF_REGEX = Regex(
        """(?:href|src)\s*=\s*["']([^"']+\.pdf(?:\?[^"']*)?)["']""",
        RegexOption.IGNORE_CASE
    )

    private val httpClient = OkHttpClient.Builder()
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(18, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()

    private val downloadClient = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(45, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()

    suspend fun search(
        query: String,
        source: ResearchSource = ResearchSource.ALL,
        lang2: String = "",
        lang3: String = ""
    ): ResearchSearchResponse = withContext(Dispatchers.IO) {
        val cleanQ = query.trim()
        if (cleanQ.length < 2) return@withContext ResearchSearchResponse(emptyList(), emptyList())

        val sourcesToQuery = if (source == ResearchSource.ALL) {
            listOf(
                ResearchSource.OPENALEX,
                ResearchSource.ARXIV,
                ResearchSource.EUROPE_PMC,
                ResearchSource.BIORXIV_MEDRXIV,
                ResearchSource.SEMANTIC_SCHOLAR,
                ResearchSource.ZENODO,
                ResearchSource.DOAJ,
                ResearchSource.HAL,
                ResearchSource.INTERNET_ARCHIVE,
                ResearchSource.OPEN_LIBRARY
            )
        } else {
            listOf(source)
        }

        val perSourceLimit = if (source == ResearchSource.ALL) 4 else 12
        val results = coroutineScope {
            sourcesToQuery.map { s ->
                async {
                    s to runCatching {
                        when (s) {
                            ResearchSource.ALL -> emptyList()
                            ResearchSource.OPENALEX -> searchOpenAlex(cleanQ, lang2, perSourceLimit)
                            ResearchSource.ARXIV -> searchArxiv(cleanQ, perSourceLimit)
                            ResearchSource.EUROPE_PMC -> searchEuropePmc(cleanQ, preprintsOnly = false, limit = perSourceLimit)
                            ResearchSource.BIORXIV_MEDRXIV -> searchEuropePmc(cleanQ, preprintsOnly = true, limit = perSourceLimit)
                            ResearchSource.SEMANTIC_SCHOLAR -> searchSemanticScholar(cleanQ, perSourceLimit)
                            ResearchSource.DOAJ -> searchDoaj(cleanQ, perSourceLimit)
                            ResearchSource.ZENODO -> searchZenodo(cleanQ, perSourceLimit)
                            ResearchSource.HAL -> searchHal(cleanQ, lang2, perSourceLimit)
                            ResearchSource.INTERNET_ARCHIVE -> searchInternetArchive(cleanQ, lang3, perSourceLimit)
                            ResearchSource.OPEN_LIBRARY -> searchOpenLibrary(cleanQ, lang3, perSourceLimit)
                        }
                    }
                }
            }.awaitAll()
        }

        val warnings = mutableListOf<String>()
        val combined = mutableListOf<ResearchPaperItem>()
        for ((src, res) in results) {
            res.onSuccess { list -> combined.addAll(list) }
                .onFailure { err ->
                    warnings.add("${src.label}: ${err.message?.take(60) ?: "unavailable"}")
                }
        }
        // Prioritize direct PDF items first while keeping source variety
        val sorted = combined
            .distinctBy { it.title.lowercase(Locale.US).take(64) }
            .sortedByDescending { if (!it.pdfUrl.isNullOrBlank()) 1 else 0 }

        ResearchSearchResponse(items = sorted, sourceWarnings = warnings)
    }

    suspend fun resolveUnpaywallPdf(doi: String): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val urls = resolveUnpaywallAllPdfUrls(doi)
            urls.firstOrNull() ?: error("No legal open-access copy found via Unpaywall")
        }
    }

    private fun resolveUnpaywallAllPdfUrls(doi: String): List<String> {
        val cleanDoi = doi.trim()
            .removePrefix("https://doi.org/")
            .removePrefix("http://doi.org/")
            .removePrefix("doi:")
        if (!cleanDoi.contains('/')) return emptyList()
        return runCatching {
            val enc = URLEncoder.encode(cleanDoi, "UTF-8")
            val url = "https://api.unpaywall.org/v2/$enc?email=$POLITE_EMAIL"
            val root = JSONObject(httpGet(url))
            val out = LinkedHashSet<String>()
            val best = root.optJSONObject("best_oa_location")
            best?.optString("url_for_pdf")?.takeIf { it.startsWith("http") }?.let { out.add(it) }
            val locs = root.optJSONArray("oa_locations")
            if (locs != null) {
                for (i in 0 until locs.length()) {
                    val loc = locs.optJSONObject(i) ?: continue
                    loc.optString("url_for_pdf").takeIf { it.startsWith("http") }?.let { out.add(it) }
                }
            }
            best?.optString("url")?.takeIf { it.startsWith("http") }?.let { out.add(it) }
            out.toList()
        }.getOrDefault(emptyList())
    }

    private fun extractPmcId(vararg sources: String?): String? {
        for (src in sources) {
            if (src.isNullOrBlank()) continue
            val m = PMC_ID_REGEX.find(src)
            if (m != null) return m.groupValues[1].uppercase(Locale.US)
        }
        return null
    }

    private fun resolveNcbiOaPdfUrl(pmcid: String): String? = runCatching {
        val xml = httpGet("https://www.ncbi.nlm.nih.gov/pmc/utils/oa/oa.fcgi?id=${enc(pmcid)}")
        val parser = Xml.newPullParser()
        parser.setFeature(XmlPullParser.FEATURE_PROCESS_NAMESPACES, false)
        parser.setInput(StringReader(xml))
        var event = parser.eventType
        while (event != XmlPullParser.END_DOCUMENT) {
            if (event == XmlPullParser.START_TAG && parser.name.equals("link", true)) {
                val fmt = parser.getAttributeValue(null, "format").orEmpty()
                val href = parser.getAttributeValue(null, "href").orEmpty()
                if (fmt.equals("pdf", true) && href.isNotBlank()) {
                    val normalized = href.replaceFirst("ftp://ftp.ncbi.nlm.nih.gov/", "https://ftp.ncbi.nlm.nih.gov/")
                    if (normalized.startsWith("https://") || normalized.startsWith("http://")) {
                        return@runCatching normalized
                    }
                }
            }
            event = parser.next()
        }
        null
    }.getOrNull()

    private fun buildInitialCandidateUrls(url: String, landingUrl: String?): MutableList<String> {
        val ordered = LinkedHashSet<String>()
        val cleanUrl = url.trim()
        val pmcid = extractPmcId(cleanUrl, landingUrl)
        val isBrokenEpmcRender = cleanUrl.contains("europepmc.org/backend/ptpmcrender.fcgi", true)

        if (!isBrokenEpmcRender && cleanUrl.startsWith("http")) {
            ordered.add(cleanUrl)
        }
        if (cleanUrl.contains("arxiv.org/abs/", true)) {
            val pdfVer = cleanUrl.replaceFirst("http://", "https://").replace("/abs/", "/pdf/")
            ordered.add(if (pdfVer.endsWith(".pdf")) pdfVer else "$pdfVer.pdf")
        }
        if (pmcid != null) {
            // Try direct PMC PDF / NCBI endpoints ahead of europepmc ptpmcrender.fcgi (which frequently 520s)
            ordered.add("https://pmc.ncbi.nlm.nih.gov/articles/$pmcid/pdf/")
            ordered.add("https://www.ncbi.nlm.nih.gov/pmc/articles/$pmcid/pdf/")
            ordered.add("https://europepmc.org/articles/$pmcid?pdf=render")
        }
        if (cleanUrl.startsWith("http")) {
            ordered.add(cleanUrl)
        }
        return ordered.toMutableList()
    }

    suspend fun downloadPdfToFile(
        context: Context,
        url: String,
        title: String,
        doi: String? = null,
        landingUrl: String? = null,
        onProgress: (Float, String) -> Unit
    ): Result<File> = withContext(Dispatchers.IO) {
        runCatching {
            require(url.startsWith("https://") || url.startsWith("http://")) {
                "Unsupported download URL"
            }
            val safeName = title
                .replace(Regex("[^a-zA-Z0-9._ -]+"), " ")
                .trim()
                .replace(Regex("\\s+"), "_")
                .take(64)
                .ifBlank { "research_paper" }
            val cacheDir = File(context.cacheDir, "research_downloads").apply { mkdirs() }
            val target = File(cacheDir, "$safeName.pdf")
            downloadWithMirrors(
                primaryUrl = url,
                targetFile = target,
                doi = doi,
                landingUrl = landingUrl,
                maxBytes = 150L * 1024L * 1024L,
                onProgress = onProgress
            )
            target
        }
    }

    /**
     * Downloads a small remote open-access PDF (capped at [maxBytes]) to a temporary file
     * for rendering a genuine Page-1 Store cover thumbnail. Returns null cleanly if larger or unavailable.
     */
    suspend fun downloadPdfPreviewToTempFile(
        context: Context,
        url: String,
        doi: String? = null,
        landingUrl: String? = null,
        maxBytes: Long = 6L * 1024L * 1024L
    ): File? = withContext(Dispatchers.IO) {
        if (!url.startsWith("https://") && !url.startsWith("http://")) return@withContext null
        val thumbDir = File(context.cacheDir, "store_pdf_tmp").apply { mkdirs() }
        val tmp = File(thumbDir, "tmp_${System.nanoTime()}.pdf")
        val ok = runCatching {
            downloadWithMirrors(
                primaryUrl = url,
                targetFile = tmp,
                doi = doi,
                landingUrl = landingUrl,
                maxBytes = maxBytes,
                onProgress = { _, _ -> }
            )
            true
        }.getOrDefault(false)
        if (ok && tmp.exists() && tmp.length() > 100L) tmp else {
            runCatching { tmp.delete() }
            null
        }
    }

    private fun downloadWithMirrors(
        primaryUrl: String,
        targetFile: File,
        doi: String?,
        landingUrl: String?,
        maxBytes: Long,
        onProgress: (Float, String) -> Unit
    ) {
        val queue = ArrayDeque<String>()
        val seen = HashSet<String>()
        fun enqueue(u: String?, toFront: Boolean = false) {
            val clean = u?.trim().orEmpty()
            if ((clean.startsWith("https://") || clean.startsWith("http://")) && seen.add(clean)) {
                if (toFront) queue.addFirst(clean) else queue.addLast(clean)
            }
        }

        val pmcid = extractPmcId(primaryUrl, landingUrl)
        buildInitialCandidateUrls(primaryUrl, landingUrl).forEach { enqueue(it) }
        var resolvedPmcNcbiOa = false
        var resolvedUnpaywall = false
        var lastError = "unavailable"
        val staging = File(targetFile.parentFile, "${targetFile.name}.${System.nanoTime()}.part")

        try {
            while (true) {
                if (queue.isEmpty() && pmcid != null && !resolvedPmcNcbiOa) {
                    resolvedPmcNcbiOa = true
                    resolveNcbiOaPdfUrl(pmcid)?.let { enqueue(it) }
                }
                if (queue.isEmpty() && !doi.isNullOrBlank() && !resolvedUnpaywall) {
                    resolvedUnpaywall = true
                    resolveUnpaywallAllPdfUrls(doi).forEach { enqueue(it) }
                }
                if (queue.isEmpty()) break

                val currentUrl = queue.removeFirst()
                if (staging.exists()) staging.delete()

                val outcome = tryFetchSingleCandidate(
                    url = currentUrl,
                    referer = landingUrl,
                    staging = staging,
                    maxBytes = maxBytes,
                    onProgress = onProgress
                )
                when (outcome) {
                    is FetchOutcome.PdfReady -> {
                        if (targetFile.exists()) targetFile.delete()
                        if (!staging.renameTo(targetFile)) {
                            staging.copyTo(targetFile, overwrite = true)
                            staging.delete()
                        }
                        return
                    }
                    is FetchOutcome.HtmlRedirect -> {
                        enqueue(outcome.pdfUrl, toFront = true)
                        lastError = "redirected to landing page"
                    }
                    is FetchOutcome.Failed -> {
                        lastError = outcome.reason
                        if (pmcid != null && !resolvedPmcNcbiOa) {
                            resolvedPmcNcbiOa = true
                            resolveNcbiOaPdfUrl(pmcid)?.let { enqueue(it, toFront = true) }
                        }
                        if (queue.isEmpty() && !doi.isNullOrBlank() && !resolvedUnpaywall) {
                            resolvedUnpaywall = true
                            resolveUnpaywallAllPdfUrls(doi).forEach { enqueue(it) }
                        }
                    }
                }
            }
            error("PDF download failed ($lastError) — tap Source to open in browser.")
        } finally {
            if (staging.exists()) staging.delete()
        }
    }

    private sealed interface FetchOutcome {
        data object PdfReady : FetchOutcome
        data class HtmlRedirect(val pdfUrl: String) : FetchOutcome
        data class Failed(val reason: String) : FetchOutcome
    }

    private fun tryFetchSingleCandidate(
        url: String,
        referer: String?,
        staging: File,
        maxBytes: Long,
        onProgress: (Float, String) -> Unit
    ): FetchOutcome {
        val reqBuilder = Request.Builder()
            .url(url)
            .header("User-Agent", BROWSER_USER_AGENT)
            .header("Accept", "application/pdf,application/octet-stream;q=0.9,text/html;q=0.5,*/*;q=0.3")
            .header("Accept-Language", "en-US,en;q=0.9")
        if (!referer.isNullOrBlank() && referer.startsWith("http")) {
            reqBuilder.header("Referer", referer)
        }

        return runCatching {
            downloadClient.newCall(reqBuilder.build()).execute().use { resp ->
                if (!resp.isSuccessful) {
                    return@use FetchOutcome.Failed("HTTP ${resp.code}")
                }
                val body = resp.body ?: return@use FetchOutcome.Failed("empty response")
                val total = body.contentLength()
                if (total > maxBytes && maxBytes > 0L) {
                    return@use FetchOutcome.Failed("exceeds limit")
                }

                val contentType = resp.header("Content-Type").orEmpty().lowercase(Locale.US)
                val finalUrl = resp.request.url

                var done = 0L
                val buf = ByteArray(128 * 1024)
                val headBuf = ByteArray(64 * 1024)
                var headLen = 0
                var isHtml = contentType.contains("text/html") || contentType.contains("application/xhtml")
                var lastEmitMs = 0L
                val prevPriority = runCatching { android.os.Process.getThreadPriority(android.os.Process.myTid()) }.getOrNull()
                runCatching { android.os.Process.setThreadPriority(android.os.Process.THREAD_PRIORITY_BACKGROUND) }

                try {
                    java.io.BufferedOutputStream(FileOutputStream(staging), 128 * 1024).use { out ->
                        body.byteStream().use { input ->
                            while (true) {
                                val read = input.read(buf)
                                if (read <= 0) break
                                done += read
                                if (done > maxBytes) {
                                    return@use FetchOutcome.Failed("exceeds limit")
                                }
                                if (headLen < headBuf.size) {
                                    val take = (headBuf.size - headLen).coerceAtMost(read)
                                    System.arraycopy(buf, 0, headBuf, headLen, take)
                                    headLen += take
                                    if (headLen >= 16 && !isHtml) {
                                        val prefix = String(headBuf, 0, minOf(headLen, 64), Charsets.US_ASCII).trimStart()
                                        if (prefix.startsWith("<!DOCTYPE", ignoreCase = true) ||
                                            prefix.startsWith("<html", ignoreCase = true)
                                        ) {
                                            isHtml = true
                                        }
                                    }
                                }
                                if (!isHtml) {
                                    out.write(buf, 0, read)
                                    val nowMs = System.nanoTime() / 1_000_000L
                                    val isDone = total > 0L && done >= total
                                    if (isDone || nowMs - lastEmitMs >= 450L) {
                                        lastEmitMs = nowMs
                                        val frac = if (total > 0L) (done.toFloat() / total.toFloat()).coerceIn(0f, 1f) else 0f
                                        val doneMb = "%.1f MB".format(done / (1024f * 1024f))
                                        val label = if (total > 0L) {
                                            "$doneMb / ${"%.1f MB".format(total / (1024f * 1024f))}"
                                        } else {
                                            doneMb
                                        }
                                        onProgress(frac, label)
                                    }
                                } else if (headLen >= headBuf.size) {
                                    break
                                }
                            }
                            out.flush()
                        }
                    }
                } finally {
                    if (prevPriority != null) {
                        runCatching { android.os.Process.setThreadPriority(prevPriority) }
                    }
                }

                if (isHtml) {
                    val html = String(headBuf, 0, headLen, Charsets.UTF_8)
                    val extracted = extractPdfUrlFromHtml(html, finalUrl)
                    return@use if (extracted != null) {
                        FetchOutcome.HtmlRedirect(extracted)
                    } else {
                        FetchOutcome.Failed("returned webpage instead of PDF")
                    }
                }

                val prefix = String(headBuf, 0, minOf(headLen, 128), Charsets.US_ASCII)
                if (!prefix.contains("%PDF-")) {
                    val htmlMaybe = String(headBuf, 0, minOf(headLen, 4096), Charsets.UTF_8)
                    val extracted = extractPdfUrlFromHtml(htmlMaybe, finalUrl)
                    return@use if (extracted != null) {
                        FetchOutcome.HtmlRedirect(extracted)
                    } else {
                        FetchOutcome.Failed("not a PDF file")
                    }
                }
                if (!staging.exists() || staging.length() <= 100L) {
                    FetchOutcome.Failed("downloaded file was empty")
                } else {
                    FetchOutcome.PdfReady
                }
            }
        }.getOrElse { err ->
            FetchOutcome.Failed(err.message?.take(48) ?: "network error")
        }
    }

    private fun extractPdfUrlFromHtml(html: String, baseUrl: okhttp3.HttpUrl): String? {
        val rawLink = META_CITATION_PDF_REGEX.find(html)?.groupValues?.getOrNull(1)
            ?: META_CITATION_PDF_REV_REGEX.find(html)?.groupValues?.getOrNull(1)
            ?: EMBED_PDF_REGEX.find(html)?.groupValues?.getOrNull(1)
            ?: return null
        val decoded = rawLink.replace("&amp;", "&").trim()
        if (decoded.isBlank() || decoded.startsWith("javascript:", true)) return null
        return baseUrl.resolve(decoded)?.toString()?.takeIf { it != baseUrl.toString() }
    }

    private fun httpGet(url: String): String {
        val req = Request.Builder()
            .url(url)
            .header("User-Agent", USER_AGENT)
            .build()
        return httpClient.newCall(req).execute().use { resp ->
            check(resp.isSuccessful) { "HTTP ${resp.code}" }
            resp.body?.string() ?: error("Empty response")
        }
    }

    private fun enc(s: String): String = URLEncoder.encode(s, "UTF-8")

    private fun searchOpenAlex(query: String, lang2: String, limit: Int): List<ResearchPaperItem> {
        val langFilter = if (lang2.length == 2) ",language:$lang2" else ""
        val url = "https://api.openalex.org/works?search=${enc(query)}&filter=open_access.is_oa:true$langFilter&per-page=$limit&mailto=$POLITE_EMAIL"
        val arr = JSONObject(httpGet(url)).optJSONArray("results") ?: return emptyList()
        return buildList {
            for (i in 0 until arr.length()) {
                val obj = arr.getJSONObject(i)
                val title = obj.optString("title").trim()
                if (title.isBlank()) continue
                val bestOa = obj.optJSONObject("best_oa_location")
                val primaryOa = obj.optJSONObject("primary_location")
                val locationsArr = obj.optJSONArray("locations")
                val explicitLocationPdf = locationsArr?.let { locs ->
                    (0 until locs.length()).mapNotNull { idx ->
                        locs.optJSONObject(idx)?.optString("pdf_url")?.takeIf { it.startsWith("http") }
                    }.firstOrNull()
                }
                val pdfUrl = bestOa?.optString("pdf_url").orEmpty().takeIf { it.startsWith("http") }
                    ?: primaryOa?.optString("pdf_url").orEmpty().takeIf { it.startsWith("http") }
                    ?: explicitLocationPdf
                    ?: obj.optJSONObject("open_access")?.optString("oa_url").orEmpty()
                        .takeIf { it.startsWith("http") && it.contains("pdf", true) }
                val landing = bestOa?.optString("landing_page_url").orEmpty()
                    .ifBlank { primaryOa?.optString("landing_page_url").orEmpty() }
                    .ifBlank { obj.optString("doi").orEmpty() }
                    .takeIf { it.startsWith("http") }
                val authors = obj.optJSONArray("authorships")?.let { authArr ->
                    (0 until minOf(authArr.length(), 3)).mapNotNull { idx ->
                        authArr.optJSONObject(idx)?.optJSONObject("author")?.optString("display_name")?.takeIf { it.isNotBlank() }
                    }.joinToString(", ")
                }.orEmpty().ifBlank { "OpenAlex" }
                val license = bestOa?.optString("license").orEmpty().takeIf { it.isNotBlank() && it != "null" } ?: "Open Access"
                val doi = obj.optString("doi").orEmpty().removePrefix("https://doi.org/").takeIf { it.isNotBlank() && it != "null" }
                add(
                    ResearchPaperItem(
                        id = "oa_${obj.optString("id").hashCode()}",
                        title = title,
                        authors = authors,
                        year = obj.optInt("publication_year", 0).takeIf { it > 0 }?.toString().orEmpty(),
                        source = ResearchSource.OPENALEX,
                        abstractText = reconstructOpenAlexAbstract(obj.optJSONObject("abstract_inverted_index")),
                        pdfUrl = pdfUrl,
                        landingUrl = landing,
                        doi = doi,
                        license = license,
                        language = obj.optString("language").takeIf { it.isNotBlank() && it != "null" }
                    )
                )
            }
        }
    }

    private fun reconstructOpenAlexAbstract(inv: JSONObject?): String {
        if (inv == null) return ""
        val words = mutableMapOf<Int, String>()
        val keys = inv.keys()
        while (keys.hasNext()) {
            val word = keys.next()
            val posArr = inv.optJSONArray(word) ?: continue
            for (i in 0 until posArr.length()) {
                val pos = posArr.optInt(i, -1)
                if (pos in 0..80) words[pos] = word
            }
        }
        return words.toSortedMap().values.joinToString(" ").trim()
    }

    private fun searchArxiv(query: String, limit: Int): List<ResearchPaperItem> {
        val url = "https://export.arxiv.org/api/query?search_query=all:${enc(query)}&start=0&max_results=$limit&sortBy=relevance"
        val xml = httpGet(url)
        val parser = Xml.newPullParser()
        parser.setFeature(XmlPullParser.FEATURE_PROCESS_NAMESPACES, false)
        parser.setInput(StringReader(xml))
        val items = mutableListOf<ResearchPaperItem>()
        var inEntry = false
        var tag = ""
        var id = ""
        var title = ""
        var summary = ""
        var published = ""
        val authors = mutableListOf<String>()
        var pdfUrl: String? = null
        var event = parser.eventType
        while (event != XmlPullParser.END_DOCUMENT) {
            when (event) {
                XmlPullParser.START_TAG -> {
                    val name = parser.name.orEmpty().substringAfter(':')
                    if (name == "entry") {
                        inEntry = true
                        id = ""; title = ""; summary = ""; published = ""; authors.clear(); pdfUrl = null
                    } else if (inEntry) {
                        tag = name
                        if (name == "link") {
                            val linkTitle = parser.getAttributeValue(null, "title").orEmpty()
                            val href = parser.getAttributeValue(null, "href").orEmpty()
                            if (linkTitle.equals("pdf", true) && href.startsWith("http")) {
                                pdfUrl = href.replaceFirst("http://", "https://").let {
                                    if (it.endsWith(".pdf")) it else "$it.pdf"
                                }
                            }
                        }
                    }
                }
                XmlPullParser.TEXT -> if (inEntry) {
                    val t = parser.text?.trim().orEmpty()
                    if (t.isNotEmpty()) {
                        when (tag) {
                            "id" -> id += t
                            "title" -> title += if (title.isEmpty()) t else " $t"
                            "summary" -> summary += if (summary.isEmpty()) t else " $t"
                            "published" -> if (published.isEmpty()) published = t.take(4)
                            "name" -> if (authors.size < 3) authors.add(t)
                        }
                    }
                }
                XmlPullParser.END_TAG -> {
                    val name = parser.name.orEmpty().substringAfter(':')
                    if (name == "entry" && inEntry) {
                        inEntry = false
                        val cleanId = id.substringAfterLast('/').ifBlank { title.hashCode().toString() }
                        val resolvedPdf = pdfUrl ?: id.takeIf { it.contains("arxiv.org/abs/") }
                            ?.replaceFirst("http://", "https://")
                            ?.replace("/abs/", "/pdf/")?.plus(".pdf")
                        if (title.isNotBlank()) {
                            items.add(
                                ResearchPaperItem(
                                    id = "arxiv_$cleanId",
                                    title = title.replace(Regex("\\s+"), " ").trim(),
                                    authors = authors.joinToString(", ").ifBlank { "arXiv" },
                                    year = published,
                                    source = ResearchSource.ARXIV,
                                    abstractText = summary.replace(Regex("\\s+"), " ").trim().take(280),
                                    pdfUrl = resolvedPdf,
                                    landingUrl = id.replaceFirst("http://", "https://").takeIf { it.startsWith("http") },
                                    doi = null,
                                    license = "arXiv OA",
                                    language = "en"
                                )
                            )
                        }
                    }
                    if (name == tag) tag = ""
                }
            }
            event = parser.next()
        }
        return items
    }

    private fun searchEuropePmc(query: String, preprintsOnly: Boolean, limit: Int): List<ResearchPaperItem> {
        val filter = if (preprintsOnly) "(SRC:PPR AND (PUBLISHER:bioRxiv OR PUBLISHER:medRxiv OR \"biorxiv\" OR \"medrxiv\"))" else "OPEN_ACCESS:y"
        val url = "https://www.ebi.ac.uk/europepmc/webservices/rest/search?query=${enc("$query AND $filter")}&format=json&pageSize=$limit&resultType=core"
        val arr = JSONObject(httpGet(url)).optJSONObject("resultList")?.optJSONArray("result") ?: return emptyList()
        val src = if (preprintsOnly) ResearchSource.BIORXIV_MEDRXIV else ResearchSource.EUROPE_PMC
        return buildList {
            for (i in 0 until arr.length()) {
                val obj = arr.getJSONObject(i)
                val title = obj.optString("title").trim().trimEnd('.')
                if (title.isBlank()) continue
                val pmcid = obj.optString("pmcid").takeIf { it.isNotBlank() && it != "null" }
                val doi = obj.optString("doi").takeIf { it.isNotBlank() && it != "null" }

                val fullTextPdfUrls = mutableListOf<String>()
                val ftArr = obj.optJSONObject("fullTextUrlList")?.optJSONArray("fullTextUrl")
                if (ftArr != null) {
                    for (j in 0 until ftArr.length()) {
                        val ft = ftArr.optJSONObject(j) ?: continue
                        val docStyle = ft.optString("documentStyle").lowercase(Locale.US)
                        val ftUrl = ft.optString("url").trim()
                        if (docStyle == "pdf" && ftUrl.startsWith("http")) {
                            fullTextPdfUrls.add(ftUrl)
                        }
                    }
                }
                val preferredFtPdf = fullTextPdfUrls.firstOrNull {
                    !it.contains("ptpmcrender.fcgi", true)
                } ?: fullTextPdfUrls.firstOrNull()

                val pdfUrl = when {
                    preferredFtPdf != null -> preferredFtPdf
                    pmcid != null -> "https://pmc.ncbi.nlm.nih.gov/articles/$pmcid/pdf/"
                    else -> null
                }
                val landing = when {
                    pmcid != null -> "https://pmc.ncbi.nlm.nih.gov/articles/$pmcid/"
                    doi != null -> "https://doi.org/$doi"
                    else -> null
                }
                val rawAbstract = obj.optString("abstractText")
                    .replace(Regex("<[^>]+>"), " ")
                    .replace(Regex("\\s+"), " ")
                    .trim()
                    .take(260)
                val fallbackVenue = obj.optJSONObject("journalInfo")?.optJSONObject("journal")?.optString("title").orEmpty()
                    .ifBlank { obj.optString("bookOrReportDetails") }
                add(
                    ResearchPaperItem(
                        id = "${src.id}_${obj.optString("id", title.hashCode().toString())}",
                        title = title,
                        authors = obj.optString("authorString").ifBlank { src.label }.take(90),
                        year = obj.optString("pubYear").takeIf { it.isNotBlank() && it != "null" }.orEmpty(),
                        source = src,
                        abstractText = rawAbstract.ifBlank { fallbackVenue },
                        pdfUrl = pdfUrl,
                        landingUrl = landing,
                        doi = doi,
                        license = if (preprintsOnly) "Preprint" else "Open Access",
                        language = obj.optString("language").takeIf { it.isNotBlank() && it != "null" }
                    )
                )
            }
        }
    }

    private fun searchSemanticScholar(query: String, limit: Int): List<ResearchPaperItem> {
        val url = "https://api.semanticscholar.org/graph/v1/paper/search?query=${enc(query)}&limit=$limit&fields=title,authors,year,abstract,openAccessPdf,externalIds,venue"
        val arr = JSONObject(httpGet(url)).optJSONArray("data") ?: return emptyList()
        return buildList {
            for (i in 0 until arr.length()) {
                val obj = arr.getJSONObject(i)
                val title = obj.optString("title").trim()
                if (title.isBlank()) continue
                val pdf = obj.optJSONObject("openAccessPdf")?.optString("url").orEmpty()
                    .takeIf { it.startsWith("http") }
                val doi = obj.optJSONObject("externalIds")?.optString("DOI").orEmpty()
                    .takeIf { it.isNotBlank() && it != "null" }
                val authors = obj.optJSONArray("authors")?.let { a ->
                    (0 until minOf(a.length(), 3)).mapNotNull { idx ->
                        a.optJSONObject(idx)?.optString("name")?.takeIf { it.isNotBlank() }
                    }.joinToString(", ")
                }.orEmpty().ifBlank { "Semantic Scholar" }
                add(
                    ResearchPaperItem(
                        id = "s2_${obj.optString("paperId", title.hashCode().toString())}",
                        title = title,
                        authors = authors,
                        year = obj.optInt("year", 0).takeIf { it > 0 }?.toString().orEmpty(),
                        source = ResearchSource.SEMANTIC_SCHOLAR,
                        abstractText = obj.optString("abstract").orEmpty().take(260),
                        pdfUrl = pdf,
                        landingUrl = doi?.let { "https://doi.org/$it" }
                            ?: "https://www.semanticscholar.org/paper/${obj.optString("paperId")}",
                        doi = doi,
                        license = if (pdf != null) "Open Access" else "Metadata",
                        language = null
                    )
                )
            }
        }
    }

    private fun searchDoaj(query: String, limit: Int): List<ResearchPaperItem> {
        val url = "https://doaj.org/api/search/articles/${enc(query)}?pageSize=$limit"
        val arr = JSONObject(httpGet(url)).optJSONArray("results") ?: return emptyList()
        return buildList {
            for (i in 0 until arr.length()) {
                val bib = arr.getJSONObject(i).optJSONObject("bibjson") ?: continue
                val title = bib.optString("title").trim()
                if (title.isBlank()) continue
                val authors = bib.optJSONArray("author")?.let { a ->
                    (0 until minOf(a.length(), 3)).mapNotNull { idx ->
                        a.optJSONObject(idx)?.optString("name")?.takeIf { it.isNotBlank() }
                    }.joinToString(", ")
                }.orEmpty().ifBlank { "DOAJ" }
                val links = bib.optJSONArray("link")
                val fullText = links?.let { l ->
                    (0 until l.length()).mapNotNull { idx ->
                        val lo = l.optJSONObject(idx)
                        if (lo?.optString("type") == "fulltext") lo.optString("url") else null
                    }.firstOrNull()
                }
                val pdf = fullText?.takeIf { it.contains(".pdf", true) }
                val doi = bib.optJSONArray("identifier")?.let { ids ->
                    (0 until ids.length()).mapNotNull { idx ->
                        val io = ids.optJSONObject(idx)
                        if (io?.optString("type").equals("doi", true)) io?.optString("id") else null
                    }.firstOrNull()
                }
                add(
                    ResearchPaperItem(
                        id = "doaj_${arr.getJSONObject(i).optString("id", title.hashCode().toString())}",
                        title = title,
                        authors = authors,
                        year = bib.optString("year"),
                        source = ResearchSource.DOAJ,
                        abstractText = bib.optString("abstract").orEmpty().take(260),
                        pdfUrl = pdf,
                        landingUrl = fullText ?: doi?.let { "https://doi.org/$it" },
                        doi = doi,
                        license = "DOAJ OA",
                        language = bib.optJSONObject("journal")?.optJSONArray("language")?.optString(0)
                    )
                )
            }
        }
    }

    private fun searchZenodo(query: String, limit: Int): List<ResearchPaperItem> {
        val url = "https://zenodo.org/api/records?q=${enc(query)}&size=$limit&access_right=open"
        val hits = JSONObject(httpGet(url)).optJSONObject("hits")?.optJSONArray("hits") ?: return emptyList()
        return buildList {
            for (i in 0 until hits.length()) {
                val obj = hits.getJSONObject(i)
                val meta = obj.optJSONObject("metadata") ?: continue
                val title = meta.optString("title").trim()
                if (title.isBlank()) continue
                val creators = meta.optJSONArray("creators")?.let { a ->
                    (0 until minOf(a.length(), 3)).mapNotNull { idx ->
                        a.optJSONObject(idx)?.optString("name")?.takeIf { it.isNotBlank() }
                    }.joinToString(", ")
                }.orEmpty().ifBlank { "Zenodo" }
                val files = obj.optJSONArray("files")
                val pdfFile = files?.let { f ->
                    (0 until f.length()).mapNotNull { idx ->
                        val fo = f.optJSONObject(idx)
                        val key = fo?.optString("key").orEmpty()
                        val self = fo?.optJSONObject("links")?.optString("self").orEmpty()
                        if (key.endsWith(".pdf", true) && self.startsWith("http")) self else null
                    }.firstOrNull()
                }
                val doi = obj.optString("doi").takeIf { it.isNotBlank() && it != "null" }
                val thumb = obj.optJSONObject("links")?.optJSONObject("thumbs")?.let { t ->
                    t.optString("250").ifBlank { t.optString("750") }
                }?.takeIf { it.startsWith("http") }
                add(
                    ResearchPaperItem(
                        id = "zenodo_${obj.optString("id")}",
                        title = title,
                        authors = creators,
                        year = meta.optString("publication_date").take(4),
                        source = ResearchSource.ZENODO,
                        abstractText = meta.optString("description").replace(Regex("<[^>]+>"), " ").trim().take(260),
                        pdfUrl = pdfFile,
                        landingUrl = obj.optJSONObject("links")?.optString("self_html")
                            ?: doi?.let { "https://doi.org/$it" },
                        doi = doi,
                        license = meta.optJSONObject("license")?.optString("id") ?: "Open Access",
                        language = meta.optString("language").takeIf { it.isNotBlank() && it != "null" },
                        thumbnailUrl = thumb
                    )
                )
            }
        }
    }

    private fun searchHal(query: String, lang2: String, limit: Int): List<ResearchPaperItem> {
        val langFilter = if (lang2.length == 2) "&fq=language_s:$lang2" else ""
        val url = "https://api.archives-ouvertes.fr/search/?q=${enc(query)}$langFilter&wt=json&rows=$limit&fl=docid,title_s,authFullName_s,producedDateY_i,fileMain_s,uri_s,language_s,doiId_s,abstract_s"
        val docs = JSONObject(httpGet(url)).optJSONObject("response")?.optJSONArray("docs") ?: return emptyList()
        return buildList {
            for (i in 0 until docs.length()) {
                val d = docs.getJSONObject(i)
                val title = d.optJSONArray("title_s")?.optString(0).orEmpty().ifBlank { d.optString("title_s") }.trim()
                if (title.isBlank()) continue
                val authors = d.optJSONArray("authFullName_s")?.let { a ->
                    (0 until minOf(a.length(), 3)).mapNotNull { a.optString(it).takeIf(String::isNotBlank) }.joinToString(", ")
                }.orEmpty().ifBlank { "HAL" }
                val pdf = d.optString("fileMain_s").takeIf { it.startsWith("http") }
                val doi = d.optString("doiId_s").takeIf { it.isNotBlank() && it != "null" }
                add(
                    ResearchPaperItem(
                        id = "hal_${d.optString("docid")}",
                        title = title,
                        authors = authors,
                        year = d.optInt("producedDateY_i", 0).takeIf { it > 0 }?.toString().orEmpty(),
                        source = ResearchSource.HAL,
                        abstractText = d.optJSONArray("abstract_s")?.optString(0).orEmpty().take(240),
                        pdfUrl = pdf,
                        landingUrl = d.optString("uri_s").takeIf { it.startsWith("http") },
                        doi = doi,
                        license = "HAL Open",
                        language = d.optJSONArray("language_s")?.optString(0)
                    )
                )
            }
        }
    }

    private fun searchInternetArchive(query: String, lang3: String, limit: Int): List<ResearchPaperItem> {
        val langClause = if (lang3.isNotBlank()) " AND language:($lang3)" else ""
        val q = "($query) AND mediatype:(texts) AND format:(PDF)$langClause"
        val url = "https://archive.org/advancedsearch.php?q=${enc(q)}&fl[]=identifier,title,creator,year,language,description&rows=$limit&output=json"
        val docs = JSONObject(httpGet(url)).optJSONObject("response")?.optJSONArray("docs") ?: return emptyList()
        return buildList {
            for (i in 0 until docs.length()) {
                val d = docs.getJSONObject(i)
                val id = d.optString("identifier").trim()
                val title = d.optString("title").trim()
                if (id.isBlank() || title.isBlank()) continue
                val creator = d.optJSONArray("creator")?.optString(0) ?: d.optString("creator").ifBlank { "Internet Archive" }
                val desc = d.optJSONArray("description")?.optString(0) ?: d.optString("description")
                val lang = d.optJSONArray("language")?.optString(0) ?: d.optString("language")
                add(
                    ResearchPaperItem(
                        id = "ia_$id",
                        title = title,
                        authors = creator.take(70),
                        year = d.optString("year"),
                        source = ResearchSource.INTERNET_ARCHIVE,
                        abstractText = desc.replace(Regex("<[^>]+>"), " ").trim().take(240),
                        pdfUrl = "https://archive.org/download/$id/$id.pdf",
                        landingUrl = "https://archive.org/details/$id",
                        doi = null,
                        license = "Archive Text",
                        language = lang.takeIf { it.isNotBlank() && it != "null" },
                        formatLabel = "Book PDF",
                        thumbnailUrl = "https://archive.org/services/img/$id"
                    )
                )
            }
        }
    }

    private fun searchOpenLibrary(query: String, lang3: String, limit: Int): List<ResearchPaperItem> {
        val langParam = if (lang3.isNotBlank()) "&language=$lang3" else ""
        val url = "https://openlibrary.org/search.json?q=${enc(query)}$langParam&limit=$limit"
        val docs = JSONObject(httpGet(url)).optJSONArray("docs") ?: return emptyList()
        return buildList {
            for (i in 0 until docs.length()) {
                val d = docs.getJSONObject(i)
                val title = d.optString("title").trim()
                if (title.isBlank()) continue
                val authors = d.optJSONArray("author_name")?.let { a ->
                    (0 until minOf(a.length(), 2)).mapNotNull { a.optString(it).takeIf(String::isNotBlank) }.joinToString(", ")
                }.orEmpty().ifBlank { "OpenLibrary" }
                val iaId = d.optJSONArray("ia")?.optString(0)?.takeIf { it.isNotBlank() }
                val hasFullText = d.optBoolean("has_fulltext", false) && d.optString("ebook_access") == "public"
                val key = d.optString("key")
                val coverId = d.optInt("cover_i", 0)
                val coverUrl = if (coverId > 0) "https://covers.openlibrary.org/b/id/$coverId-M.jpg"
                else iaId?.let { "https://archive.org/services/img/$it" }
                val pdf = if (hasFullText && iaId != null) "https://archive.org/download/$iaId/$iaId.pdf" else null
                add(
                    ResearchPaperItem(
                        id = "ol_${key.hashCode()}",
                        title = title,
                        authors = authors,
                        year = d.optInt("first_publish_year", 0).takeIf { it > 0 }?.toString().orEmpty(),
                        source = ResearchSource.OPEN_LIBRARY,
                        abstractText = d.optJSONArray("subject")?.let { s ->
                            (0 until minOf(s.length(), 4)).mapNotNull { s.optString(it).takeIf(String::isNotBlank) }.joinToString(" · ")
                        }.orEmpty(),
                        pdfUrl = pdf,
                        landingUrl = if (key.isNotBlank()) "https://openlibrary.org$key" else iaId?.let { "https://archive.org/details/$it" },
                        doi = null,
                        license = if (hasFullText) "Public Domain" else "Catalog",
                        language = d.optJSONArray("language")?.optString(0),
                        formatLabel = if (pdf != null) "Book PDF" else "Catalog",
                        thumbnailUrl = coverUrl
                    )
                )
            }
        }
    }
}
