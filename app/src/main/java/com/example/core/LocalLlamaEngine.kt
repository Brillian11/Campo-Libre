package com.example.core

import android.os.Process
import dev.ffmpegkit.llama.Llama
import dev.ffmpegkit.llama.LlamaConfig
import dev.ffmpegkit.llama.LlamaModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

data class LocalLlamaReply(
    val text: String,
    val elapsedMs: Long,
    val tokensPerSecond: Float
)

enum class OfflineLlmProfile(
    val label: String,
    val shortLabel: String,
    val targetThreads: Int,
    val summary: String
) {
    ECO(
        label = "Low-RAM / Eco",
        shortLabel = "Eco · 2T",
        targetThreads = 2,
        summary = "2 threads · 1024 ctx · coolest & safest for 4 GB phones"
    ),
    BALANCED(
        label = "Balanced",
        shortLabel = "Balanced · 4T",
        targetThreads = 4,
        summary = "4 threads · 2048 ctx · best default for offline CPU chat"
    ),
    PERFORMANCE(
        label = "Performance",
        shortLabel = "Fast · 6T",
        targetThreads = 6,
        summary = "Up to 6 threads · 2048–4096 ctx · faster on 8-core SoCs"
    );

    fun resolveConfig(hw: HardwareSnapshot, maxMode: Boolean = false): Pair<Int, Int> {
        val maxCores = hw.cpuCores.coerceAtLeast(1)
        // Mobile big.LITTLE CPUs lose tok/s when every efficiency core fights for barrier sync.
        // Cap cleanly at 4–6 threads on octa-core SoCs for peak sustained decode speed.
        if (maxMode) {
            val perfThreads = when {
                maxCores >= 8 -> 6
                maxCores >= 6 -> 4
                else -> (maxCores - 1).coerceAtLeast(1)
            }
            val maxCtx = if (hw.tier == DeviceTier.COMPACT_4GB) 1536 else 2560
            return maxCtx to perfThreads
        }
        val thermalCap = when {
            hw.thermalSeverity >= 2 || hw.isLowRamDevice -> 2
            maxCores >= 8 -> targetThreads.coerceAtMost(4)
            else -> targetThreads.coerceAtMost((maxCores - 1).coerceAtLeast(1))
        }
        val threads = thermalCap.coerceIn(1, maxCores)
        val ctx = when (this) {
            ECO -> 1024
            BALANCED -> if (hw.tier == DeviceTier.COMPACT_4GB || hw.availRamMb < 2200L) 1536 else 2048
            PERFORMANCE -> if (hw.tier == DeviceTier.COMPACT_4GB) 1536 else hw.tier.recommendedCtx.coerceIn(1536, 3072)
        }
        return ctx to threads
    }
}

/**
 * Real on-device llama.cpp inference engine backed by dev.ffmpegkit-maintained:llama-android.
 * Loads any downloaded GGUF model directly from disk (internal storage or MicroSD card)
 * with zero internet requirement. Keeps default mmap loading (safe for low-RAM Android).
 */
object LocalLlamaEngine {

    private val mutex = Mutex()
    private var loadedHandle: LlamaModel? = null
    private var loadedPath: String? = null

    val isLoaded: Boolean get() = loadedHandle != null
    val activeContextSize: Int get() = loadedHandle?.config?.contextSize ?: 0
    val activeThreads: Int get() = loadedHandle?.config?.threads ?: 0
    val activeModelPath: String? get() = loadedPath

    suspend fun loadModel(
        modelPath: String,
        contextSize: Int = 2048,
        threads: Int = 4,
        forceReload: Boolean = false
    ): Result<Unit> = withContext(Dispatchers.IO) {
        mutex.withLock {
            runCatching {
                val maxCores = Runtime.getRuntime().availableProcessors().coerceAtLeast(1)
                val primaryCtx = contextSize.coerceIn(512, 8192)
                val primaryThreads = threads.coerceIn(1, maxCores)
                if (!forceReload &&
                    loadedPath == modelPath &&
                    loadedHandle != null &&
                    loadedHandle?.config?.contextSize == primaryCtx &&
                    loadedHandle?.config?.threads == primaryThreads
                ) {
                    return@runCatching
                }
                releaseLocked()
                val attempts = buildList {
                    add(primaryCtx to primaryThreads)
                    if (primaryCtx > 1024 || primaryThreads > 2) {
                        add(1024 to minOf(2, maxCores))
                    }
                }
                var lastError: Throwable? = null
                for ((ctx, thr) in attempts) {
                    try {
                        val config = LlamaConfig(
                            contextSize = ctx,
                            threads = thr,
                            temperature = 0.25f,
                            topP = 0.85f,
                            topK = 24
                        )
                        loadedHandle = Llama.loadModel(modelPath = modelPath, config = config)
                        loadedPath = modelPath
                        return@runCatching
                    } catch (err: Throwable) {
                        lastError = err
                        releaseLocked()
                    }
                }
                throw lastError ?: IllegalStateException("Failed to initialize local GGUF engine.")
            }
        }
    }

    fun describeLoadFailure(
        modelName: String,
        fileName: String,
        header: GgufHeaderInfo,
        availRamMb: Long,
        totalRamMb: Long
    ): String {
        val lower = "${modelName.lowercase()} ${fileName.lowercase()} ${header.architecture.orEmpty().lowercase()}"
        val fileMb = header.fileSizeBytes / (1024L * 1024L)
        return when {
            header.isVisionProjector || (lower.contains("vision") && !lower.contains("text")) ->
                "\"$modelName\" contains vision/multimodal weights or an unsupported format that this mobile llama.cpp engine cannot load. Try a compact single-file text model like Qwen2.5-0.5B-Instruct (Q4_K_M), Llama-3.2-1B-Instruct (Q4_K_M), or SmolLM2-360M (Q4_K_M)."
            lower.contains("deepseek-v4") || lower.contains("deepseek4") || lower.contains("vq") ->
                "\"$modelName\" (${header.architecture ?: "DeepSeek V4"}, $fileMb MB) uses an architecture or quantization variant not supported by this on-device runtime. Try Qwen2.5-0.5B/1.5B (Q4_K_M) or Llama-3.2-1B (Q4_K_M) instead."
            fileMb > totalRamMb && totalRamMb > 0L ->
                "\"$modelName\" ($fileMb MB) is larger than this device's total RAM ($totalRamMb MB). Download a smaller Q4_K_M model."
            fileMb > (availRamMb * 1.15).toLong() && availRamMb > 0L ->
                "Not enough free RAM to load \"$modelName\" ($fileMb MB needed, $availRamMb MB free). Close other apps or choose a smaller Q4_K_M model."
            else ->
                "Could not load \"$modelName\" (arch: ${header.architecture ?: "unknown"}, quant: ${header.fileTypeLabel ?: "unknown"}, $fileMb MB). The file may use unsupported tensors or exceed available RAM. Try Qwen2.5-0.5B-Instruct (Q4_K_M) or Llama-3.2-1B-Instruct (Q4_K_M)."
        }
    }

    suspend fun complete(
        prompt: String,
        systemPrompt: String = "You are Campo Libre's concise offline assistant. Answer clearly with short Markdown.",
        maxTokens: Int? = null,
        maxMode: Boolean = false
    ): Result<LocalLlamaReply> = withContext(Dispatchers.Default) {
        mutex.withLock {
            val prevPriority = runCatching { Process.getThreadPriority(Process.myTid()) }.getOrNull()
            runCatching {
                Process.setThreadPriority(
                    if (maxMode) Process.THREAD_PRIORITY_URGENT_DISPLAY
                    else Process.THREAD_PRIORITY_MORE_FAVORABLE
                )
            }
            try {
                runCatching {
                    val model = loadedHandle ?: error("No GGUF model is loaded into memory yet.")
                    val defaultCap = if (maxMode) 640 else 384
                    val effectiveMaxTokens = (maxTokens ?: defaultCap)
                        .coerceIn(128, model.config.contextSize.coerceAtLeast(256))
                    val startNs = System.nanoTime()
                    val res = Llama.complete(
                        model = model,
                        prompt = prompt,
                        systemPrompt = systemPrompt,
                        maxTokens = effectiveMaxTokens
                    )
                    val elapsedMs = ((System.nanoTime() - startNs) / 1_000_000L).coerceAtLeast(1L)
                    val text = cleanSpecialTokens(res.text)
                    if (text.isEmpty()) error("Local model returned an empty response.")
                    LocalLlamaReply(
                        text = text,
                        elapsedMs = elapsedMs,
                        tokensPerSecond = res.tokensPerSecond.toFloat()
                    )
                }
            } finally {
                if (prevPriority != null) {
                    runCatching { Process.setThreadPriority(prevPriority) }
                }
            }
        }
    }

    suspend fun benchmarkShort(
        prompt: String = "Give three short tips for purifying drinking water.",
        maxTokens: Int = 36
    ): Result<LocalLlamaReply> = withContext(Dispatchers.IO) {
        mutex.withLock {
            runCatching {
                val model = loadedHandle ?: error("Load a GGUF model first.")
                val startNs = System.nanoTime()
                val res = Llama.complete(
                    model = model,
                    prompt = prompt,
                    systemPrompt = "Answer concisely in plain text.",
                    maxTokens = maxTokens.coerceIn(16, 64)
                )
                val elapsedMs = ((System.nanoTime() - startNs) / 1_000_000L).coerceAtLeast(1L)
                LocalLlamaReply(
                    text = cleanSpecialTokens(res.text),
                    elapsedMs = elapsedMs,
                    tokensPerSecond = res.tokensPerSecond.toFloat()
                )
            }
        }
    }

    private fun cleanSpecialTokens(raw: String): String {
        val tokens = listOf(
            "<|im_end|>",
            "<|im_start|>assistant",
            "<|im_start|>user",
            "<|im_start|>system",
            "<|im_start|>",
            "<|eot_id|>",
            "<|start_header_id|>assistant<|end_header_id|>",
            "<|start_header_id|>",
            "<|end_header_id|>",
            "<|assistant|>",
            "<|user|>",
            "<|system|>",
            "<|end|>",
            "<|endoftext|>",
            "<start_of_turn>model",
            "<start_of_turn>user",
            "<end_of_turn>",
            "</s>",
            "<s>"
        )
        var cleaned = raw
        for (tok in tokens) {
            cleaned = cleaned.replace(tok, "")
        }
        cleaned = cleaned
            .replace(Regex("^(?:Assistant|Answer|Reply):\\s*", RegexOption.IGNORE_CASE), "")
            .trim()
        return cleaned
    }

    suspend fun unload() = withContext(Dispatchers.IO) {
        mutex.withLock {
            releaseLocked()
        }
    }

    private suspend fun releaseLocked() {
        val current = loadedHandle
        loadedHandle = null
        loadedPath = null
        if (current != null) {
            runCatching { Llama.releaseModel(current) }
        }
    }
}
