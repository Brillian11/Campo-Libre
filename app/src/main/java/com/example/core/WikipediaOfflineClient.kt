package com.example.core

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.net.URLEncoder
import java.util.concurrent.TimeUnit

data class WikiSearchResult(
    val pageId: Long,
    val title: String,
    val snippet: String
)

data class WikiArticleContent(
    val title: String,
    val extract: String,
    val url: String
)

/**
 * Live MediaWiki API client allowing instant offline saving of real Wikipedia
 * articles into the local Room database + BM25 search + sandboxed WebView.
 * Requires zero API keys.
 */
object WikipediaOfflineClient {
    private val httpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .build()

    private fun normalizeLang(lang2: String): String {
        val cleaned = lang2.lowercase().filter { it in 'a'..'z' || it == '-' }.take(6)
        return cleaned.ifBlank { "en" }
    }

    suspend fun searchArticles(
        query: String,
        limit: Int = 10,
        lang2: String = "en"
    ): Result<List<WikiSearchResult>> =
        withContext(Dispatchers.IO) {
            runCatching {
                val lang = normalizeLang(lang2)
                val q = URLEncoder.encode(query.trim(), "UTF-8")
                val url = "https://$lang.wikipedia.org/w/api.php?action=query&list=search&srsearch=$q&srlimit=$limit&format=json&utf8=1"
                val req = Request.Builder()
                    .url(url)
                    .header("User-Agent", "CampoLibreAndroid/1.0 (OpenSource Offline Companion)")
                    .build()
                val body = httpClient.newCall(req).execute().use { resp ->
                    check(resp.isSuccessful) { "Wikipedia ($lang) search HTTP ${resp.code}" }
                    resp.body?.string() ?: error("Empty Wikipedia search response")
                }
                val root = JSONObject(body)
                val arr = root.optJSONObject("query")?.optJSONArray("search") ?: return@runCatching emptyList()
                buildList {
                    for (i in 0 until arr.length()) {
                        val obj = arr.getJSONObject(i)
                        val cleanSnippet = obj.optString("snippet")
                            .replace(Regex("<[^>]+>"), "")
                            .replace("&quot;", "\"")
                            .replace("&#039;", "'")
                            .replace("&amp;", "&")
                            .trim()
                        add(
                            WikiSearchResult(
                                pageId = obj.optLong("pageid"),
                                title = obj.optString("title"),
                                snippet = cleanSnippet
                            )
                        )
                    }
                }
            }
        }

    suspend fun fetchFullArticle(
        title: String,
        lang2: String = "en"
    ): Result<WikiArticleContent> =
        withContext(Dispatchers.IO) {
            runCatching {
                val lang = normalizeLang(lang2)
                val enc = URLEncoder.encode(title.trim(), "UTF-8")
                val url = "https://$lang.wikipedia.org/w/api.php?action=query&prop=extracts&explaintext=1&redirects=1&titles=$enc&format=json&utf8=1"
                val req = Request.Builder()
                    .url(url)
                    .header("User-Agent", "CampoLibreAndroid/1.0 (OpenSource Offline Companion)")
                    .build()
                val body = httpClient.newCall(req).execute().use { resp ->
                    check(resp.isSuccessful) { "Wikipedia ($lang) article HTTP ${resp.code}" }
                    resp.body?.string() ?: error("Empty article body")
                }
                val pages = JSONObject(body).optJSONObject("query")?.optJSONObject("pages")
                    ?: error("Missing article payload")
                val firstKey = pages.keys().asSequence().firstOrNull() ?: error("Article not found")
                val page = pages.getJSONObject(firstKey)
                val resolvedTitle = page.optString("title", title)
                val extract = page.optString("extract").trim()
                check(extract.isNotEmpty()) { "Wikipedia article has no extract text" }
                val wikiUrl = "https://$lang.wikipedia.org/wiki/${resolvedTitle.replace(' ', '_')}"
                WikiArticleContent(resolvedTitle, extract, wikiUrl)
            }
        }
}
