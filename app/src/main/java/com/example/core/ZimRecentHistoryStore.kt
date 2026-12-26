package com.example.core

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

data class ZimRecentArticle(
    val zimKey: String,
    val entryIndex: Int,
    val namespace: Char,
    val url: String,
    val title: String,
    val viewedAtMs: Long
)

/**
 * Lightweight persistent store keeping recently viewed OpenZIM articles per archive
 * in strict most-recent-first order across reader sessions and app restarts.
 */
object ZimRecentHistoryStore {
    private const val FILE_NAME = "zim_recent_articles.json"
    private const val MAX_PER_ZIM = 40
    private val mutex = Mutex()

    private fun storeFile(context: Context): File = File(context.applicationContext.filesDir, FILE_NAME)

    suspend fun getRecents(context: Context, zimFilePath: String): List<ZimRecentArticle> =
        withContext(Dispatchers.IO) {
            mutex.withLock {
                val key = File(zimFilePath).name.ifBlank { zimFilePath }
                readAllLocked(context)
                    .filter { it.zimKey == key }
                    .sortedByDescending { it.viewedAtMs }
            }
        }

    suspend fun recordView(
        context: Context,
        zimFilePath: String,
        entryIndex: Int,
        namespace: Char,
        url: String,
        title: String
    ): List<ZimRecentArticle> = withContext(Dispatchers.IO) {
        mutex.withLock {
            val key = File(zimFilePath).name.ifBlank { zimFilePath }
            val cleanUrl = url.trim()
            if (cleanUrl.isBlank()) return@withLock emptyList()
            val cleanTitle = title.trim().ifBlank { cleanUrl.substringAfterLast('/').replace('_', ' ') }

            val all = readAllLocked(context).toMutableList()
            all.removeAll { it.zimKey == key && it.namespace == namespace && it.url == cleanUrl }
            val newEntry = ZimRecentArticle(
                zimKey = key,
                entryIndex = entryIndex,
                namespace = namespace,
                url = cleanUrl,
                title = cleanTitle,
                viewedAtMs = System.currentTimeMillis()
            )
            all.add(0, newEntry)

            val forThisZim = all.filter { it.zimKey == key }.sortedByDescending { it.viewedAtMs }.take(MAX_PER_ZIM)
            val others = all.filter { it.zimKey != key }
            writeAllLocked(context, forThisZim + others)
            forThisZim
        }
    }

    suspend fun clearForZim(context: Context, zimFilePath: String) = withContext(Dispatchers.IO) {
        mutex.withLock {
            val key = File(zimFilePath).name.ifBlank { zimFilePath }
            val remaining = readAllLocked(context).filter { it.zimKey != key }
            writeAllLocked(context, remaining)
        }
    }

    private fun readAllLocked(context: Context): List<ZimRecentArticle> {
        val file = storeFile(context)
        if (!file.exists()) return emptyList()
        return runCatching {
            val arr = JSONArray(file.readText(Charsets.UTF_8))
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val zimKey = obj.optString("zimKey")
                    val url = obj.optString("url")
                    if (zimKey.isBlank() || url.isBlank()) continue
                    val nsStr = obj.optString("namespace", "C")
                    add(
                        ZimRecentArticle(
                            zimKey = zimKey,
                            entryIndex = obj.optInt("entryIndex", -1),
                            namespace = nsStr.firstOrNull() ?: 'C',
                            url = url,
                            title = obj.optString("title", url),
                            viewedAtMs = obj.optLong("viewedAtMs", 0L)
                        )
                    )
                }
            }
        }.getOrDefault(emptyList())
    }

    private fun writeAllLocked(context: Context, items: List<ZimRecentArticle>) {
        runCatching {
            val arr = JSONArray()
            items.forEach { item ->
                val obj = JSONObject()
                obj.put("zimKey", item.zimKey)
                obj.put("entryIndex", item.entryIndex)
                obj.put("namespace", item.namespace.toString())
                obj.put("url", item.url)
                obj.put("title", item.title)
                obj.put("viewedAtMs", item.viewedAtMs)
                arr.put(obj)
            }
            val target = storeFile(context)
            val tmp = File(target.parentFile, "$FILE_NAME.tmp")
            tmp.writeText(arr.toString(), Charsets.UTF_8)
            tmp.renameTo(target)
        }
    }
}
