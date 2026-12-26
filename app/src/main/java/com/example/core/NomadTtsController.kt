package com.example.core

import android.content.Context
import android.media.AudioAttributes
import android.os.Handler
import android.os.Looper
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.Locale

data class TtsPlaybackState(
    val isReady: Boolean = false,
    val isSpeaking: Boolean = false,
    val isPaused: Boolean = false,
    val title: String = "",
    val sourceKey: String = "",
    val currentChunkIndex: Int = 0,
    val totalChunks: Int = 0,
    val speed: Float = 1.0f,
    val errorMessage: String? = null
) {
    val isActive: Boolean get() = isSpeaking || isPaused
}

/**
 * 100% offline Android TextToSpeech controller with sentence-boundary chunking,
 * speed presets, pause/resume from current chunk, and deterministic lifecycle cleanup.
 */
class NomadTtsController(context: Context) {
    private val appContext = context.applicationContext
    private val mainHandler = Handler(Looper.getMainLooper())
    private var tts: TextToSpeech? = null
    private var isInitializing: Boolean = false
    private var chunks: List<String> = emptyList()
    private var currentTitle: String = ""
    private var currentSourceKey: String = ""
    private var currentSpeed: Float = 1.0f
    private var currentIndex: Int = 0
    private var pendingAutoPlay: Boolean = false
    private var requestedLanguageCode: String? = null

    private val _state = MutableStateFlow(TtsPlaybackState())
    val state: StateFlow<TtsPlaybackState> = _state.asStateFlow()

    @Synchronized
    private fun ensureInitialized() {
        if (tts != null || isInitializing) return
        isInitializing = true
        val createEngine = Runnable {
            synchronized(this@NomadTtsController) {
                if (tts != null) {
                    isInitializing = false
                    return@Runnable
                }
                var created: TextToSpeech? = null
                created = TextToSpeech(appContext) { status ->
                    onTtsInitCompleted(created, status)
                }
                tts = created
            }
        }
        if (Looper.myLooper() == Looper.getMainLooper()) {
            createEngine.run()
        } else {
            mainHandler.post(createEngine)
        }
    }

    @Synchronized
    private fun onTtsInitCompleted(engine: TextToSpeech?, status: Int) {
        isInitializing = false
        if (status == TextToSpeech.SUCCESS && engine != null) {
            runCatching {
                engine.setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                        .build()
                )
            }
            applyPreferredLanguageLocked(engine)
            engine.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                override fun onStart(utteranceId: String?) = Unit

                override fun onDone(utteranceId: String?) {
                    val idx = utteranceId?.removePrefix("nomad_tts_")?.toIntOrNull() ?: return
                    onChunkFinished(idx)
                }

                @Deprecated("Deprecated in Java")
                override fun onError(utteranceId: String?) {
                    _state.value = _state.value.copy(
                        isSpeaking = false,
                        isPaused = false,
                        errorMessage = "Device voice engine could not speak this passage."
                    )
                }

                override fun onError(utteranceId: String?, errorCode: Int) {
                    _state.value = _state.value.copy(
                        isSpeaking = false,
                        isPaused = false,
                        errorMessage = "Voice synthesis error ($errorCode). Check offline TTS voice in Android settings."
                    )
                }
            })
            _state.value = _state.value.copy(isReady = true, errorMessage = null)
            if (pendingAutoPlay && chunks.isNotEmpty()) {
                pendingAutoPlay = false
                applyPreferredLanguageLocked(engine)
                speakChunkAt(currentIndex)
            }
        } else {
            pendingAutoPlay = false
            runCatching { engine?.shutdown() }
            if (tts === engine) {
                tts = null
            }
            _state.value = _state.value.copy(
                isReady = false,
                isSpeaking = false,
                isPaused = false,
                errorMessage = "Offline speech engine unavailable. Install or enable Speech Services in Android Settings."
            )
        }
    }

    @Synchronized
    fun toggleOrSpeak(title: String, rawText: String, languageCode: String? = null, sourceKey: String = "") {
        val current = _state.value
        if (sourceKey.isNotEmpty() && current.isActive && current.sourceKey == sourceKey) {
            togglePauseResume()
            return
        }
        speak(title, rawText, languageCode, sourceKey)
    }

    @Synchronized
    fun speak(title: String, rawText: String, languageCode: String? = null, sourceKey: String = "") {
        val cleaned = cleanSpeechText(rawText)
        if (cleaned.isBlank()) {
            _state.value = _state.value.copy(errorMessage = "Nothing readable to speak on this page.")
            return
        }
        requestedLanguageCode = languageCode?.takeIf { it.isNotBlank() }
        chunks = chunkForTts(cleaned)
        currentTitle = title.ifBlank { "Reading aloud" }
        currentSourceKey = sourceKey
        currentIndex = 0
        ensureInitialized()
        if (!_state.value.isReady) {
            pendingAutoPlay = true
            _state.value = _state.value.copy(
                isSpeaking = true,
                isPaused = false,
                title = currentTitle,
                sourceKey = currentSourceKey,
                currentChunkIndex = 0,
                totalChunks = chunks.size,
                speed = currentSpeed,
                errorMessage = null
            )
            return
        }
        tts?.let { applyPreferredLanguageLocked(it) }
        speakChunkAt(0)
    }

    private fun applyPreferredLanguageLocked(engine: TextToSpeech) {
        val candidates = buildList {
            requestedLanguageCode?.let { add(Locale.forLanguageTag(it)) }
            add(Locale.getDefault())
            add(Locale.US)
            add(Locale.ENGLISH)
        }
        for (locale in candidates) {
            val res = runCatching { engine.setLanguage(locale) }.getOrDefault(TextToSpeech.LANG_NOT_SUPPORTED)
            if (res >= TextToSpeech.LANG_AVAILABLE) return
        }
        runCatching {
            val fallbackVoice = engine.defaultVoice ?: engine.voices?.firstOrNull()
            if (fallbackVoice != null) {
                engine.voice = fallbackVoice
            }
        }
    }

    @Synchronized
    fun togglePauseResume() {
        val s = _state.value
        if (!s.isActive) return
        if (s.isSpeaking) {
            pendingAutoPlay = false
            runCatching { tts?.stop() }
            _state.value = s.copy(isSpeaking = false, isPaused = true)
        } else if (s.isPaused && chunks.isNotEmpty()) {
            speakChunkAt(currentIndex.coerceIn(0, chunks.lastIndex))
        }
    }

    @Synchronized
    fun setSpeed(speed: Float) {
        currentSpeed = speed.coerceIn(0.75f, 2.0f)
        val wasSpeaking = _state.value.isSpeaking
        _state.value = _state.value.copy(speed = currentSpeed)
        runCatching { tts?.setSpeechRate(currentSpeed) }
        if (wasSpeaking && chunks.isNotEmpty()) {
            runCatching { tts?.stop() }
            speakChunkAt(currentIndex.coerceIn(0, chunks.lastIndex))
        }
    }

    @Synchronized
    fun stop() {
        pendingAutoPlay = false
        runCatching { tts?.stop() }
        chunks = emptyList()
        currentSourceKey = ""
        currentIndex = 0
        _state.value = _state.value.copy(
            isSpeaking = false,
            isPaused = false,
            title = "",
            sourceKey = "",
            currentChunkIndex = 0,
            totalChunks = 0,
            errorMessage = null
        )
    }

    @Synchronized
    fun clearError() {
        _state.value = _state.value.copy(errorMessage = null)
    }

    @Synchronized
    fun shutdown() {
        pendingAutoPlay = false
        isInitializing = false
        runCatching {
            tts?.stop()
            tts?.shutdown()
        }
        tts = null
        chunks = emptyList()
        currentSourceKey = ""
        _state.value = TtsPlaybackState()
    }

    @Synchronized
    private fun onChunkFinished(finishedIndex: Int) {
        if (!_state.value.isSpeaking || finishedIndex != currentIndex) return
        val next = currentIndex + 1
        if (next < chunks.size) {
            speakChunkAt(next)
        } else {
            chunks = emptyList()
            currentSourceKey = ""
            currentIndex = 0
            _state.value = _state.value.copy(
                isSpeaking = false,
                isPaused = false,
                title = "",
                sourceKey = "",
                currentChunkIndex = 0,
                totalChunks = 0
            )
        }
    }

    @Synchronized
    private fun speakChunkAt(index: Int) {
        val engine = tts ?: run {
            _state.value = _state.value.copy(
                isReady = false,
                isSpeaking = false,
                isPaused = false,
                errorMessage = "Speech engine is not ready."
            )
            return
        }
        if (index !in chunks.indices) {
            stop()
            return
        }
        currentIndex = index
        engine.setSpeechRate(currentSpeed)
        var speakResult = runCatching {
            engine.speak(chunks[index], TextToSpeech.QUEUE_FLUSH, null, "nomad_tts_$index")
        }.getOrDefault(TextToSpeech.ERROR)

        if (speakResult == TextToSpeech.ERROR) {
            applyPreferredLanguageLocked(engine)
            speakResult = runCatching {
                engine.speak(chunks[index], TextToSpeech.QUEUE_FLUSH, null, "nomad_tts_$index")
            }.getOrDefault(TextToSpeech.ERROR)
        }

        if (speakResult == TextToSpeech.ERROR) {
            chunks = emptyList()
            currentSourceKey = ""
            currentIndex = 0
            runCatching { engine.shutdown() }
            tts = null
            _state.value = _state.value.copy(
                isReady = false,
                isSpeaking = false,
                isPaused = false,
                title = "",
                sourceKey = "",
                currentChunkIndex = 0,
                totalChunks = 0,
                errorMessage = "Device voice engine failed to speak. Check Android Text-to-Speech settings."
            )
            return
        }

        _state.value = _state.value.copy(
            isSpeaking = true,
            isPaused = false,
            title = currentTitle,
            sourceKey = currentSourceKey,
            currentChunkIndex = index,
            totalChunks = chunks.size,
            speed = currentSpeed,
            errorMessage = null
        )
    }

    /**
     * Speaks a concise offline turn-by-turn or off-route cue using the existing TTS engine
     * without disturbing article reading chunk state.
     */
    @Synchronized
    fun speakNavCue(text: String, urgent: Boolean = false) {
        val clean = text.trim()
        if (clean.isEmpty()) return
        ensureInitialized()
        val engine = tts ?: return
        if (!_state.value.isReady) {
            return
        }
        runCatching {
            engine.setSpeechRate(if (urgent) 1.05f else 1.0f)
            val queueMode = if (urgent) TextToSpeech.QUEUE_FLUSH else TextToSpeech.QUEUE_ADD
            engine.speak(clean, queueMode, null, "nomad_nav_${System.currentTimeMillis()}")
        }
    }

    @Synchronized
    fun warmup() {
        ensureInitialized()
    }

    companion object {
        fun cleanSpeechText(raw: String): String = raw
            .replace(Regex("""\[figure:[^\]]*\|([^\]]*)\]"""), "$1.")
            .replace(Regex("""\[figure:[^\]]*\]"""), " ")
            .replace(Regex("""\[([^\]]+)\]\([^)]+\)"""), "$1")
            .replace(Regex("""\[\d+]"""), " ")
            .replace(Regex("""https?://\S+"""), " ")
            .replace(Regex("[#*`>]+"), " ")
            .replace(Regex("(?m)^\\s*[-•*]\\s+"), "")
            .replace(Regex("\\s+"), " ")
            .trim()

        fun chunkForTts(text: String, maxChunkChars: Int = 1400): List<String> {
            val out = mutableListOf<String>()
            var pos = 0
            while (pos < text.length) {
                val endLimit = (pos + maxChunkChars).coerceAtMost(text.length)
                if (endLimit == text.length) {
                    out.add(text.substring(pos).trim())
                    break
                }
                val slice = text.substring(pos, endLimit)
                val splitIdx = listOf(
                    slice.lastIndexOf(". "),
                    slice.lastIndexOf("! "),
                    slice.lastIndexOf("? "),
                    slice.lastIndexOf("; "),
                    slice.lastIndexOf(", "),
                    slice.lastIndexOf(' ')
                ).firstOrNull { it > maxChunkChars / 3 } ?: (slice.length - 1)
                val nextPos = (pos + splitIdx + 1).coerceAtLeast(pos + 1)
                val chunk = text.substring(pos, nextPos).trim()
                if (chunk.isNotEmpty()) out.add(chunk)
                pos = nextPos
                while (pos < text.length && text[pos].isWhitespace()) pos++
            }
            return out
        }
    }
}
