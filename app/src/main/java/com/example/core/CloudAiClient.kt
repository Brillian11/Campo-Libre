package com.example.core

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.net.URLEncoder
import java.util.concurrent.TimeUnit

/**
 * Multi-provider Cloud AI HTTP client supporting Gemini, OpenAI, DeepSeek, OpenRouter,
 * Groq, Mistral, xAI, Together, Anthropic, and custom OpenAI-compatible servers.
 *
 * Strictly fetches models live from the configured server endpoint — zero placeholder models.
 * Never logs or echoes API keys in errors.
 */
object CloudAiClient {
    private val JSON_MEDIA = "application/json; charset=utf-8".toMediaType()
    private const val ANTHROPIC_VERSION = "2023-06-01"
    private const val TOOL_NAME_LOCAL_SEARCH = "search_local_knowledge"
    private const val MAX_TOOL_ROUNDS = 3

    private val httpClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(20, TimeUnit.SECONDS)
            .readTimeout(90, TimeUnit.SECONDS)
            .writeTimeout(30, TimeUnit.SECONDS)
            .followRedirects(true)
            .followSslRedirects(true)
            .build()
    }

    suspend fun fetchModels(
        provider: CloudAiProvider,
        apiKey: String,
        customBaseUrl: String = ""
    ): Result<List<CloudModelInfo>> = withContext(Dispatchers.IO) {
        runCatching {
            val cleanKey = apiKey.trim()
            if (provider.requiresApiKey && cleanKey.isEmpty()) {
                error("Enter an API key for ${provider.displayName} first.")
            }
            val rawBase = if (provider.supportsCustomBaseUrl) customBaseUrl else provider.defaultBaseUrl
            val baseUrl = when (val v = CloudUrlValidator.validateAndNormalizeBaseUrl(rawBase)) {
                is CloudUrlValidation.Valid -> v.normalizedBaseUrl
                is CloudUrlValidation.Invalid -> error(v.reason)
            }
            val url = "$baseUrl/models"
            val reqBuilder = Request.Builder().url(url).get()
            applyAuthHeaders(reqBuilder, provider, cleanKey)

            val response = executeSafe(reqBuilder.build(), cleanKey)
            response.use { res ->
                val body = res.body?.string().orEmpty()
                if (!res.isSuccessful) {
                    val detail = extractServerError(body, cleanKey)
                    error("HTTP ${res.code}: $detail")
                }
                val models = when (provider.protocol) {
                    CloudAiProtocol.GEMINI -> parseGeminiModels(body)
                    CloudAiProtocol.ANTHROPIC -> parseAnthropicModels(body)
                    CloudAiProtocol.OPENAI_COMPATIBLE -> parseOpenAiCompatibleModels(body, provider)
                }
                if (models.isEmpty()) {
                    error("Server returned no chat-compatible models.")
                }
                models
            }
        }
    }

    suspend fun completeChat(
        provider: CloudAiProvider,
        apiKey: String,
        modelId: String,
        systemPrompt: String,
        conversation: List<CloudChatMessage>,
        customBaseUrl: String = "",
        enableKnowledgeSearchTool: Boolean = false,
        onExecuteLocalSearch: (suspend (query: String, topK: Int) -> String)? = null
    ): Result<CloudChatOutcome> = withContext(Dispatchers.IO) {
        runCatching {
            val cleanKey = apiKey.trim()
            val cleanModel = modelId.trim()
            if (provider.requiresApiKey && cleanKey.isEmpty()) {
                error("API key is missing for ${provider.displayName}. Open AI API Keys to configure it.")
            }
            if (cleanModel.isEmpty()) {
                error("No model selected. Fetch models from ${provider.displayName} and select one.")
            }
            val rawBase = if (provider.supportsCustomBaseUrl) customBaseUrl else provider.defaultBaseUrl
            val baseUrl = when (val v = CloudUrlValidator.validateAndNormalizeBaseUrl(rawBase)) {
                is CloudUrlValidation.Valid -> v.normalizedBaseUrl
                is CloudUrlValidation.Invalid -> error(v.reason)
            }
            val startNs = System.nanoTime()
            val allowTools = enableKnowledgeSearchTool && onExecuteLocalSearch != null

            val (text, toolCount) = when (provider.protocol) {
                CloudAiProtocol.GEMINI -> runGeminiLoop(
                    baseUrl = baseUrl,
                    apiKey = cleanKey,
                    modelId = cleanModel,
                    systemPrompt = systemPrompt,
                    conversation = conversation,
                    allowTools = allowTools,
                    onExecuteLocalSearch = onExecuteLocalSearch
                )
                CloudAiProtocol.ANTHROPIC -> runAnthropicLoop(
                    baseUrl = baseUrl,
                    apiKey = cleanKey,
                    modelId = cleanModel,
                    systemPrompt = systemPrompt,
                    conversation = conversation,
                    allowTools = allowTools,
                    onExecuteLocalSearch = onExecuteLocalSearch
                )
                CloudAiProtocol.OPENAI_COMPATIBLE -> runOpenAiLoop(
                    provider = provider,
                    baseUrl = baseUrl,
                    apiKey = cleanKey,
                    modelId = cleanModel,
                    systemPrompt = systemPrompt,
                    conversation = conversation,
                    allowTools = allowTools,
                    onExecuteLocalSearch = onExecuteLocalSearch
                )
            }

            val elapsedMs = ((System.nanoTime() - startNs) / 1_000_000L).coerceAtLeast(1L)
            CloudChatOutcome(
                text = text.trim(),
                elapsedMs = elapsedMs,
                modelId = cleanModel,
                toolCallsExecuted = toolCount
            )
        }
    }

    private suspend fun runOpenAiLoop(
        provider: CloudAiProvider,
        baseUrl: String,
        apiKey: String,
        modelId: String,
        systemPrompt: String,
        conversation: List<CloudChatMessage>,
        allowTools: Boolean,
        onExecuteLocalSearch: (suspend (query: String, topK: Int) -> String)?
    ): Pair<String, Int> {
        val messages = JSONArray()
        if (systemPrompt.isNotBlank()) {
            messages.put(JSONObject().put("role", "system").put("content", systemPrompt))
        }
        for (msg in conversation) {
            messages.put(JSONObject().put("role", msg.role).put("content", msg.content))
        }

        var useToolsNow = allowTools
        var totalToolCalls = 0
        val endpoint = "$baseUrl/chat/completions"

        for (round in 0..MAX_TOOL_ROUNDS) {
            val payload = JSONObject()
                .put("model", modelId)
                .put("messages", messages)
                .put("temperature", 0.35)
            if (useToolsNow && round < MAX_TOOL_ROUNDS) {
                payload.put("tools", buildOpenAiToolsJson())
                payload.put("tool_choice", "auto")
            }

            val reqBuilder = Request.Builder()
                .url(endpoint)
                .post(payload.toString().toRequestBody(JSON_MEDIA))
            applyAuthHeaders(reqBuilder, provider, apiKey)

            val resBody = executeSafe(reqBuilder.build(), apiKey).use { res ->
                val raw = res.body?.string().orEmpty()
                if (!res.isSuccessful) {
                    val errText = extractServerError(raw, apiKey)
                    // Gracefully retry without tools if model/server doesn't support function calling
                    if (useToolsNow && isUnsupportedToolError(res.code, errText)) {
                        useToolsNow = false
                        return@use null
                    }
                    error("HTTP ${res.code}: $errText")
                }
                raw
            }
            if (resBody == null) {
                // Retry immediately without tool declarations
                continue
            }

            val root = JSONObject(resBody)
            val choice = root.optJSONArray("choices")?.optJSONObject(0)
                ?: error("Server returned an empty response.")
            val message = choice.optJSONObject("message")
                ?: error("Server returned a malformed message.")
            val toolCalls = message.optJSONArray("tool_calls")

            if (toolCalls != null && toolCalls.length() > 0 && onExecuteLocalSearch != null && round < MAX_TOOL_ROUNDS) {
                messages.put(message)
                for (i in 0 until toolCalls.length()) {
                    val tc = toolCalls.optJSONObject(i) ?: continue
                    val tcId = tc.optString("id", "call_$i")
                    val fn = tc.optJSONObject("function") ?: continue
                    val fnName = fn.optString("name")
                    val argsRaw = fn.optString("arguments", "{}")
                    val resultText = if (fnName == TOOL_NAME_LOCAL_SEARCH) {
                        val args = runCatching { JSONObject(argsRaw) }.getOrNull()
                        val q = args?.optString("query").orEmpty().trim()
                        val topK = (args?.optInt("top_k", 5) ?: 5).coerceIn(1, 8)
                        if (q.isNotBlank()) {
                            totalToolCalls++
                            onExecuteLocalSearch(q, topK)
                        } else {
                            "{\"results\":[]}"
                        }
                    } else {
                        "{\"error\":\"Unknown tool\"}"
                    }
                    messages.put(
                        JSONObject()
                            .put("role", "tool")
                            .put("tool_call_id", tcId)
                            .put("content", resultText)
                    )
                }
                continue
            }

            val content = extractOpenAiContent(message)
            if (content.isBlank()) error("Model returned an empty reply.")
            return content to totalToolCalls
        }
        error("Reached maximum tool-call rounds without a final answer.")
    }

    private suspend fun runGeminiLoop(
        baseUrl: String,
        apiKey: String,
        modelId: String,
        systemPrompt: String,
        conversation: List<CloudChatMessage>,
        allowTools: Boolean,
        onExecuteLocalSearch: (suspend (query: String, topK: Int) -> String)?
    ): Pair<String, Int> {
        val contents = JSONArray()
        for (msg in conversation) {
            val geminiRole = if (msg.role == "assistant") "model" else "user"
            contents.put(
                JSONObject()
                    .put("role", geminiRole)
                    .put("parts", JSONArray().put(JSONObject().put("text", msg.content)))
            )
        }
        val encodedModel = URLEncoder.encode(modelId.removePrefix("models/"), "UTF-8").replace("+", "%20")
        val endpoint = "$baseUrl/models/$encodedModel:generateContent"
        var useToolsNow = allowTools
        var totalToolCalls = 0

        for (round in 0..MAX_TOOL_ROUNDS) {
            val payload = JSONObject().put("contents", contents)
            if (systemPrompt.isNotBlank()) {
                payload.put(
                    "systemInstruction",
                    JSONObject().put("parts", JSONArray().put(JSONObject().put("text", systemPrompt)))
                )
            }
            payload.put("generationConfig", JSONObject().put("temperature", 0.35))
            if (useToolsNow && round < MAX_TOOL_ROUNDS) {
                payload.put("tools", buildGeminiToolsJson())
            }

            val reqBuilder = Request.Builder()
                .url(endpoint)
                .post(payload.toString().toRequestBody(JSON_MEDIA))
            applyAuthHeaders(reqBuilder, CloudAiProvider.GEMINI, apiKey)

            val resBody = executeSafe(reqBuilder.build(), apiKey).use { res ->
                val raw = res.body?.string().orEmpty()
                if (!res.isSuccessful) {
                    val errText = extractServerError(raw, apiKey)
                    if (useToolsNow && isUnsupportedToolError(res.code, errText)) {
                        useToolsNow = false
                        return@use null
                    }
                    error("HTTP ${res.code}: $errText")
                }
                raw
            }
            if (resBody == null) continue

            val root = JSONObject(resBody)
            val candidate = root.optJSONArray("candidates")?.optJSONObject(0)
                ?: error("Gemini returned no candidates.")
            val contentObj = candidate.optJSONObject("content")
                ?: error("Gemini returned empty content.")
            val parts = contentObj.optJSONArray("parts") ?: JSONArray()

            val fnCalls = ArrayList<Pair<String, JSONObject>>()
            val textParts = StringBuilder()
            for (i in 0 until parts.length()) {
                val p = parts.optJSONObject(i) ?: continue
                val fc = p.optJSONObject("functionCall")
                if (fc != null) {
                    val name = fc.optString("name")
                    val args = fc.optJSONObject("args") ?: JSONObject()
                    fnCalls.add(name to args)
                } else {
                    val t = p.optString("text")
                    if (t.isNotEmpty()) {
                        if (textParts.isNotEmpty()) textParts.append("\n")
                        textParts.append(t)
                    }
                }
            }

            if (fnCalls.isNotEmpty() && onExecuteLocalSearch != null && round < MAX_TOOL_ROUNDS) {
                contents.put(contentObj)
                val responseParts = JSONArray()
                for ((name, args) in fnCalls) {
                    val outText = if (name == TOOL_NAME_LOCAL_SEARCH) {
                        val q = args.optString("query").trim()
                        val topK = args.optInt("top_k", 5).coerceIn(1, 8)
                        if (q.isNotBlank()) {
                            totalToolCalls++
                            onExecuteLocalSearch(q, topK)
                        } else {
                            "{\"results\":[]}"
                        }
                    } else {
                        "{\"error\":\"Unknown tool\"}"
                    }
                    val respObj = JSONObject().put("result", outText)
                    responseParts.put(
                        JSONObject().put(
                            "functionResponse",
                            JSONObject()
                                .put("name", name)
                                .put("response", respObj)
                        )
                    )
                }
                contents.put(JSONObject().put("role", "user").put("parts", responseParts))
                continue
            }

            val finalText = textParts.toString().trim()
            if (finalText.isBlank()) error("Gemini returned an empty reply.")
            return finalText to totalToolCalls
        }
        error("Reached maximum tool-call rounds without a final answer.")
    }

    private suspend fun runAnthropicLoop(
        baseUrl: String,
        apiKey: String,
        modelId: String,
        systemPrompt: String,
        conversation: List<CloudChatMessage>,
        allowTools: Boolean,
        onExecuteLocalSearch: (suspend (query: String, topK: Int) -> String)?
    ): Pair<String, Int> {
        val messages = JSONArray()
        for (msg in conversation) {
            messages.put(JSONObject().put("role", msg.role).put("content", msg.content))
        }
        val endpoint = "$baseUrl/messages"
        var useToolsNow = allowTools
        var totalToolCalls = 0

        for (round in 0..MAX_TOOL_ROUNDS) {
            val payload = JSONObject()
                .put("model", modelId)
                .put("max_tokens", 2048)
                .put("messages", messages)
            if (systemPrompt.isNotBlank()) {
                payload.put("system", systemPrompt)
            }
            if (useToolsNow && round < MAX_TOOL_ROUNDS) {
                payload.put("tools", buildAnthropicToolsJson())
            }

            val reqBuilder = Request.Builder()
                .url(endpoint)
                .post(payload.toString().toRequestBody(JSON_MEDIA))
            applyAuthHeaders(reqBuilder, CloudAiProvider.ANTHROPIC, apiKey)

            val resBody = executeSafe(reqBuilder.build(), apiKey).use { res ->
                val raw = res.body?.string().orEmpty()
                if (!res.isSuccessful) {
                    val errText = extractServerError(raw, apiKey)
                    if (useToolsNow && isUnsupportedToolError(res.code, errText)) {
                        useToolsNow = false
                        return@use null
                    }
                    error("HTTP ${res.code}: $errText")
                }
                raw
            }
            if (resBody == null) continue

            val root = JSONObject(resBody)
            val contentArr = root.optJSONArray("content") ?: JSONArray()
            val toolUses = ArrayList<JSONObject>()
            val textParts = StringBuilder()

            for (i in 0 until contentArr.length()) {
                val block = contentArr.optJSONObject(i) ?: continue
                when (block.optString("type")) {
                    "tool_use" -> toolUses.add(block)
                    "text" -> {
                        val t = block.optString("text")
                        if (t.isNotEmpty()) {
                            if (textParts.isNotEmpty()) textParts.append("\n")
                            textParts.append(t)
                        }
                    }
                }
            }

            if (toolUses.isNotEmpty() && onExecuteLocalSearch != null && round < MAX_TOOL_ROUNDS) {
                messages.put(JSONObject().put("role", "assistant").put("content", contentArr))
                val resultsArr = JSONArray()
                for (tu in toolUses) {
                    val useId = tu.optString("id")
                    val name = tu.optString("name")
                    val input = tu.optJSONObject("input") ?: JSONObject()
                    val resultText = if (name == TOOL_NAME_LOCAL_SEARCH) {
                        val q = input.optString("query").trim()
                        val topK = input.optInt("top_k", 5).coerceIn(1, 8)
                        if (q.isNotBlank()) {
                            totalToolCalls++
                            onExecuteLocalSearch(q, topK)
                        } else {
                            "{\"results\":[]}"
                        }
                    } else {
                        "{\"error\":\"Unknown tool\"}"
                    }
                    resultsArr.put(
                        JSONObject()
                            .put("type", "tool_result")
                            .put("tool_use_id", useId)
                            .put("content", resultText)
                    )
                }
                messages.put(JSONObject().put("role", "user").put("content", resultsArr))
                continue
            }

            val finalText = textParts.toString().trim()
            if (finalText.isBlank()) error("Anthropic returned an empty reply.")
            return finalText to totalToolCalls
        }
        error("Reached maximum tool-call rounds without a final answer.")
    }

    private fun applyAuthHeaders(builder: Request.Builder, provider: CloudAiProvider, apiKey: String) {
        builder.header("Accept", "application/json")
        when (provider.protocol) {
            CloudAiProtocol.GEMINI -> {
                if (apiKey.isNotBlank()) builder.header("x-goog-api-key", apiKey)
            }
            CloudAiProtocol.ANTHROPIC -> {
                if (apiKey.isNotBlank()) builder.header("x-api-key", apiKey)
                builder.header("anthropic-version", ANTHROPIC_VERSION)
            }
            CloudAiProtocol.OPENAI_COMPATIBLE -> {
                if (apiKey.isNotBlank()) builder.header("Authorization", "Bearer $apiKey")
                if (provider == CloudAiProvider.OPENROUTER) {
                    builder.header("HTTP-Referer", "https://campolibre.app")
                    builder.header("X-Title", "Campo Libre")
                }
            }
        }
    }

    private fun executeSafe(request: Request, apiKey: String): okhttp3.Response {
        try {
            return httpClient.newCall(request).execute()
        } catch (e: IOException) {
            throw IOException(sanitizeError(e.message ?: "Network error while contacting server.", apiKey))
        }
    }

    private fun buildOpenAiToolsJson(): JSONArray {
        val params = JSONObject()
            .put("type", "object")
            .put(
                "properties",
                JSONObject()
                    .put(
                        "query",
                        JSONObject()
                            .put("type", "string")
                            .put("description", "Natural language query or keywords for semantic search over the user's offline documents, notes, field guides, and ZIM archives.")
                    )
                    .put(
                        "top_k",
                        JSONObject()
                            .put("type", "integer")
                            .put("description", "Maximum number of local passages to retrieve (1-8).")
                    )
            )
            .put("required", JSONArray().put("query"))
        val fn = JSONObject()
            .put("name", TOOL_NAME_LOCAL_SEARCH)
            .put("description", "Perform hybrid semantic search over the user's local offline knowledge base (documents, saved notes, field guides, and OpenZIM archives). Use this whenever local facts, guides, or citations may help answer the question.")
            .put("parameters", params)
        return JSONArray().put(JSONObject().put("type", "function").put("function", fn))
    }

    private fun buildGeminiToolsJson(): JSONArray {
        val params = JSONObject()
            .put("type", "OBJECT")
            .put(
                "properties",
                JSONObject()
                    .put(
                        "query",
                        JSONObject()
                            .put("type", "STRING")
                            .put("description", "Natural language query or keywords for semantic search over the user's offline library and ZIM archives.")
                    )
                    .put(
                        "top_k",
                        JSONObject()
                            .put("type", "INTEGER")
                            .put("description", "Maximum number of passages to retrieve (1-8).")
                    )
            )
            .put("required", JSONArray().put("query"))
        val fn = JSONObject()
            .put("name", TOOL_NAME_LOCAL_SEARCH)
            .put("description", "Perform hybrid semantic search over the user's local offline knowledge base (documents, saved notes, field guides, and OpenZIM archives).")
            .put("parameters", params)
        return JSONArray().put(JSONObject().put("functionDeclarations", JSONArray().put(fn)))
    }

    private fun buildAnthropicToolsJson(): JSONArray {
        val schema = JSONObject()
            .put("type", "object")
            .put(
                "properties",
                JSONObject()
                    .put(
                        "query",
                        JSONObject()
                            .put("type", "string")
                            .put("description", "Natural language query or keywords for semantic search over the user's offline library and ZIM archives.")
                    )
                    .put(
                        "top_k",
                        JSONObject()
                            .put("type", "integer")
                            .put("description", "Maximum number of passages to retrieve (1-8).")
                    )
            )
            .put("required", JSONArray().put("query"))
        return JSONArray().put(
            JSONObject()
                .put("name", TOOL_NAME_LOCAL_SEARCH)
                .put("description", "Perform hybrid semantic search over the user's local offline knowledge base (documents, saved notes, field guides, and OpenZIM archives).")
                .put("input_schema", schema)
        )
    }

    private fun extractOpenAiContent(message: JSONObject): String {
        val raw = message.opt("content")
        return when (raw) {
            is String -> raw.trim()
            is JSONArray -> {
                val sb = StringBuilder()
                for (i in 0 until raw.length()) {
                    val part = raw.optJSONObject(i) ?: continue
                    val t = part.optString("text")
                    if (t.isNotBlank()) {
                        if (sb.isNotEmpty()) sb.append("\n")
                        sb.append(t)
                    }
                }
                sb.toString().trim()
            }
            else -> ""
        }
    }

    internal fun parseGeminiModels(rawJson: String): List<CloudModelInfo> {
        val root = runCatching { JSONObject(rawJson) }.getOrNull() ?: return emptyList()
        val arr = root.optJSONArray("models") ?: return emptyList()
        val out = ArrayList<CloudModelInfo>(arr.length())
        for (i in 0 until arr.length()) {
            val obj = arr.optJSONObject(i) ?: continue
            val methods = obj.optJSONArray("supportedGenerationMethods")
            var supportsGenerate = false
            if (methods != null) {
                for (m in 0 until methods.length()) {
                    if (methods.optString(m) == "generateContent") {
                        supportsGenerate = true
                        break
                    }
                }
            }
            if (!supportsGenerate) continue
            val rawName = obj.optString("name").trim()
            val id = rawName.removePrefix("models/").trim()
            if (id.isEmpty()) continue
            val display = obj.optString("displayName").trim().ifBlank { id }
            val ctx = obj.optInt("inputTokenLimit", 0).takeIf { it > 0 }
            out.add(
                CloudModelInfo(
                    id = id,
                    displayName = display,
                    provider = CloudAiProvider.GEMINI,
                    contextLength = ctx,
                    ownedBy = "Google"
                )
            )
        }
        return out.distinctBy { it.id }.sortedBy { it.displayName.lowercase() }
    }

    internal fun parseAnthropicModels(rawJson: String): List<CloudModelInfo> {
        val root = runCatching { JSONObject(rawJson) }.getOrNull() ?: return emptyList()
        val arr = root.optJSONArray("data") ?: return emptyList()
        val out = ArrayList<CloudModelInfo>(arr.length())
        for (i in 0 until arr.length()) {
            val obj = arr.optJSONObject(i) ?: continue
            val id = obj.optString("id").trim()
            if (id.isEmpty()) continue
            val display = obj.optString("display_name").trim().ifBlank { id }
            out.add(
                CloudModelInfo(
                    id = id,
                    displayName = display,
                    provider = CloudAiProvider.ANTHROPIC,
                    ownedBy = "Anthropic"
                )
            )
        }
        return out.distinctBy { it.id }.sortedBy { it.displayName.lowercase() }
    }

    internal fun parseOpenAiCompatibleModels(rawJson: String, provider: CloudAiProvider): List<CloudModelInfo> {
        val root = runCatching { JSONObject(rawJson) }.getOrNull() ?: return emptyList()
        val arr = root.optJSONArray("data") ?: root.optJSONArray("models") ?: return emptyList()
        val out = ArrayList<CloudModelInfo>(arr.length())
        for (i in 0 until arr.length()) {
            val obj = arr.optJSONObject(i) ?: continue
            val id = obj.optString("id").ifBlank { obj.optString("name") }.trim()
            if (id.isEmpty()) continue
            if (provider == CloudAiProvider.OPENAI && isNonChatOpenAiModel(id)) continue
            val display = obj.optString("name").trim().ifBlank { id }
            val ownedBy = obj.optString("owned_by").trim()
            val ctx = obj.optInt("context_length", obj.optInt("context_window", 0)).takeIf { it > 0 }
            val pricing = obj.optJSONObject("pricing")
            val isFree = if (pricing != null) {
                val p = pricing.optString("prompt").toDoubleOrNull()
                val c = pricing.optString("completion").toDoubleOrNull()
                p == 0.0 && c == 0.0
            } else {
                id.endsWith(":free", ignoreCase = true)
            }
            out.add(
                CloudModelInfo(
                    id = id,
                    displayName = display,
                    provider = provider,
                    contextLength = ctx,
                    ownedBy = ownedBy,
                    isFreeTier = isFree
                )
            )
        }
        return out.distinctBy { it.id }.sortedBy { it.displayName.lowercase() }
    }

    private fun isNonChatOpenAiModel(id: String): Boolean {
        val lower = id.lowercase()
        val blockedFragments = listOf(
            "embedding", "whisper", "tts-", "dall-e", "moderation",
            "transcribe", "sora", "babbage", "davinci", "curie", "ada-002",
            "image-", "-image", "realtime", "audio-preview"
        )
        return blockedFragments.any { lower.contains(it) }
    }

    private fun isUnsupportedToolError(httpCode: Int, message: String): Boolean {
        if (httpCode != 400 && httpCode != 422 && httpCode != 404) return false
        val lower = message.lowercase()
        return lower.contains("tool") || lower.contains("function") || lower.contains("unsupported")
    }

    internal fun extractServerError(body: String, apiKey: String): String {
        val parsed = runCatching {
            val root = JSONObject(body)
            val errObj = root.optJSONObject("error")
            errObj?.optString("message")?.takeIf { it.isNotBlank() }
                ?: root.optString("message").takeIf { it.isNotBlank() }
                ?: root.optString("detail").takeIf { it.isNotBlank() }
        }.getOrNull()
        val raw = parsed ?: body.take(220).ifBlank { "Request failed" }
        return sanitizeError(raw, apiKey)
    }

    internal fun sanitizeError(message: String, apiKey: String): String {
        var clean = message.trim()
        val key = apiKey.trim()
        if (key.length >= 4 && clean.contains(key)) {
            clean = clean.replace(key, "[REDACTED]")
        }
        clean = clean.replace(Regex("AIza[0-9A-Za-z_\\-]{20,}"), "[REDACTED]")
        clean = clean.replace(Regex("sk-[0-9A-Za-z_\\-]{16,}"), "[REDACTED]")
        return clean.take(260)
    }
}
