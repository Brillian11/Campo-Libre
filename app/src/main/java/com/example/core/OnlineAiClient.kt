package com.example.core

enum class AskEngineMode(
    val label: String,
    val shortLabel: String,
    val isOnline: Boolean = false
) {
    LOCAL_BM25("Offline Library Search", "Search", false),
    LOCAL_GGUF("Local GGUF Model", "Local AI", false),
    CLOUD_API("Cloud AI (API Key)", "Cloud AI", true)
}

sealed interface OnlineAiUiState {
    data object Idle : OnlineAiUiState
    data class Loading(val modelLabel: String, val query: String = "", val userImagePath: String? = null) : OnlineAiUiState
    data class Streaming(val query: String, val text: String, val modelLabel: String, val userImagePath: String? = null) : OnlineAiUiState
    data class Error(val query: String, val message: String, val userImagePath: String? = null) : OnlineAiUiState
}
