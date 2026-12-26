package com.example.core

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import java.net.URLEncoder
import java.util.concurrent.TimeUnit

data class HfGgufModel(
    val repoId: String,
    val author: String,
    val displayName: String,
    val downloads: Long,
    val likes: Int,
    val licenseTag: String,
    val isLicenseRestricted: Boolean
)

data class HfGgufFile(
    val repoId: String,
    val fileName: String,
    val sizeBytes: Long,
    val downloadUrl: String,
    val quantHint: String,
    val remoteSha256: String? = null
) {
    val sourceKey: String get() = "hf:$repoId/$fileName"
    val sizeMb: Int get() = (sizeBytes / (1024L * 1024L)).toInt().coerceAtLeast(1)
    val sizeLabel: String
        get() = when {
            sizeBytes <= 0L -> "Size TBD"
            sizeBytes >= 1024L * 1024L * 1024L -> "%.2f GB".format(sizeBytes / (1024.0 * 1024.0 * 1024.0))
            else -> "%.0f MB".format(sizeBytes / (1024.0 * 1024.0))
        }
    val estRamMb: Int
        get() = if (sizeBytes > 0L) (sizeMb * 1.35f).toInt() + 180 else 700
    val offlineTierLabel: String
        get() = when {
            quantHint == "Q4_K_M" -> "BEST OFFLINE"
            quantHint in setOf("Q4_0", "Q4_K_S", "IQ4_XS", "IQ4_NL") -> "LOW-RAM"
            quantHint in setOf("Q8_0", "F16", "BF16", "F32") -> "HEAVY RAM"
            quantHint.startsWith("Q2") || quantHint.startsWith("IQ2") || quantHint.startsWith("IQ1") -> "LOW QUAL"
            else -> ""
        }
    val isRecommendedOffline: Boolean
        get() = quantHint == "Q4_K_M" || quantHint in setOf("Q4_0", "Q4_K_S", "IQ4_XS", "IQ4_NL")
}

/**
 * Queries the public Hugging Face Hub REST API for downloadable GGUF models and exact quant files.
 * No API token is required for public open-weight repositories.
 */
object HuggingFaceModelClient {

    private val client = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(25, TimeUnit.SECONDS)
        .build()

    suspend fun searchGgufModels(query: String, limit: Int = 14): Result<List<HfGgufModel>> =
        withContext(Dispatchers.IO) {
            runCatching {
                val encoded = URLEncoder.encode(query.trim(), "UTF-8")
                val url = "https://huggingface.co/api/models?filter=gguf&sort=downloads&direction=-1&limit=$limit&search=$encoded"
                val req = Request.Builder()
                    .url(url)
                    .header("User-Agent", "CampoLibreAndroid/1.0")
                    .build()
                client.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) error("Hugging Face API returned HTTP ${resp.code}")
                    val body = resp.body?.string().orEmpty()
                    val arr = JSONArray(body)
                    buildList {
                        for (i in 0 until arr.length()) {
                            val obj = arr.optJSONObject(i) ?: continue
                            val id = obj.optString("id").takeIf { it.isNotBlank() } ?: continue
                            val gated = obj.optBoolean("gated", false)
                            if (gated) continue // skip gated repos requiring auth token
                            val tags = obj.optJSONArray("tags")
                            var license = "Check repo"
                            if (tags != null) {
                                for (t in 0 until tags.length()) {
                                    val tag = tags.optString(t)
                                    if (tag.startsWith("license:")) {
                                        license = tag.removePrefix("license:").uppercase()
                                        break
                                    }
                                }
                            }
                            val restricted = license.contains("GEMMA") || license.contains("LLAMA") ||
                                license.contains("OTHER") || license.contains("NON")
                            add(
                                HfGgufModel(
                                    repoId = id,
                                    author = id.substringBefore('/'),
                                    displayName = id.substringAfter('/'),
                                    downloads = obj.optLong("downloads", 0L),
                                    likes = obj.optInt("likes", 0),
                                    licenseTag = license,
                                    isLicenseRestricted = restricted
                                )
                            )
                        }
                    }
                }
            }
        }

    suspend fun fetchGgufFiles(repoId: String): Result<List<HfGgufFile>> =
        withContext(Dispatchers.IO) {
            runCatching {
                val url = "https://huggingface.co/api/models/$repoId/tree/main?recursive=true"
                val req = Request.Builder()
                    .url(url)
                    .header("User-Agent", "CampoLibreAndroid/1.0")
                    .build()
                client.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) error("Could not list model files (HTTP ${resp.code})")
                    val body = resp.body?.string().orEmpty()
                    val arr = JSONArray(body)
                    buildList {
                        for (i in 0 until arr.length()) {
                            val obj = arr.optJSONObject(i) ?: continue
                            val type = obj.optString("type", "file")
                            if (type != "file") continue
                            val path = obj.optString("path")
                            val lowerPath = path.lowercase()
                            if (!lowerPath.endsWith(".gguf")) continue
                            if (lowerPath.contains("mmproj") ||
                                lowerPath.contains("projector") ||
                                lowerPath.contains("engram") ||
                                Regex("-\\d{5}-of-\\d{5}\\.gguf$").containsMatchIn(lowerPath)
                            ) continue
                            val lfsObj = obj.optJSONObject("lfs")
                            val size = obj.optLong("size", 0L).let { s ->
                                if (s > 0L) s else lfsObj?.optLong("size", 0L) ?: 0L
                            }
                            val remoteSha = lfsObj?.optString("oid")?.takeIf { it.length == 64 }
                            val encodedPath = path.split("/")
                                .joinToString("/") { segment ->
                                    URLEncoder.encode(segment, "UTF-8").replace("+", "%20")
                                }
                            val dlUrl = "https://huggingface.co/$repoId/resolve/main/$encodedPath?download=true"
                            add(
                                HfGgufFile(
                                    repoId = repoId,
                                    fileName = path,
                                    sizeBytes = size,
                                    downloadUrl = dlUrl,
                                    quantHint = extractQuantHint(path),
                                    remoteSha256 = remoteSha
                                )
                            )
                        }
                    }.sortedWith(compareBy<HfGgufFile> { quantSortOrder(it.quantHint) }.thenBy { it.sizeBytes })
                }
            }
        }

    private fun extractQuantHint(fileName: String): String {
        val upper = fileName.uppercase()
        val match = Regex("(IQ[1-4]_[A-Z0-9]+|Q[2-8]_[A-Z0-9_]+|F16|BF16|F32)").find(upper)
        return match?.value ?: "GGUF"
    }

    private fun quantSortOrder(q: String): Int = when {
        q == "Q4_K_M" -> 0
        q == "Q4_K_S" -> 1
        q == "Q4_0" -> 2
        q == "Q5_K_M" -> 3
        q == "Q8_0" -> 4
        q.startsWith("Q3") -> 5
        q.startsWith("Q2") -> 6
        q == "F16" || q == "BF16" -> 8
        else -> 7
    }
}
