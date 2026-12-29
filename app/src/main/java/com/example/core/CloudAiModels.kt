package com.example.core

import android.content.Context
import android.content.SharedPreferences
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import org.json.JSONArray
import org.json.JSONObject
import java.net.Inet4Address
import java.net.InetAddress
import java.security.KeyStore
import java.util.Locale
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

enum class CloudAiProtocol {
    OPENAI_COMPATIBLE,
    GEMINI,
    ANTHROPIC
}

enum class CloudAiProvider(
    val id: String,
    val displayName: String,
    val shortName: String,
    val defaultBaseUrl: String,
    val protocol: CloudAiProtocol,
    val requiresApiKey: Boolean = true,
    val supportsCustomBaseUrl: Boolean = false
) {
    GEMINI(
        id = "gemini",
        displayName = "Google Gemini",
        shortName = "Gemini",
        defaultBaseUrl = "https://generativelanguage.googleapis.com/v1beta",
        protocol = CloudAiProtocol.GEMINI
    ),
    OPENAI(
        id = "openai",
        displayName = "OpenAI",
        shortName = "OpenAI",
        defaultBaseUrl = "https://api.openai.com/v1",
        protocol = CloudAiProtocol.OPENAI_COMPATIBLE
    ),
    DEEPSEEK(
        id = "deepseek",
        displayName = "DeepSeek",
        shortName = "DeepSeek",
        defaultBaseUrl = "https://api.deepseek.com/v1",
        protocol = CloudAiProtocol.OPENAI_COMPATIBLE
    ),
    OPENROUTER(
        id = "openrouter",
        displayName = "OpenRouter",
        shortName = "OpenRouter",
        defaultBaseUrl = "https://openrouter.ai/api/v1",
        protocol = CloudAiProtocol.OPENAI_COMPATIBLE
    ),
    GROQ(
        id = "groq",
        displayName = "Groq",
        shortName = "Groq",
        defaultBaseUrl = "https://api.groq.com/openai/v1",
        protocol = CloudAiProtocol.OPENAI_COMPATIBLE
    ),
    MISTRAL(
        id = "mistral",
        displayName = "Mistral AI",
        shortName = "Mistral",
        defaultBaseUrl = "https://api.mistral.ai/v1",
        protocol = CloudAiProtocol.OPENAI_COMPATIBLE
    ),
    XAI(
        id = "xai",
        displayName = "xAI",
        shortName = "xAI",
        defaultBaseUrl = "https://api.x.ai/v1",
        protocol = CloudAiProtocol.OPENAI_COMPATIBLE
    ),
    TOGETHER(
        id = "together",
        displayName = "Together AI",
        shortName = "Together",
        defaultBaseUrl = "https://api.together.xyz/v1",
        protocol = CloudAiProtocol.OPENAI_COMPATIBLE
    ),
    ANTHROPIC(
        id = "anthropic",
        displayName = "Anthropic",
        shortName = "Anthropic",
        defaultBaseUrl = "https://api.anthropic.com/v1",
        protocol = CloudAiProtocol.ANTHROPIC
    ),
    CUSTOM(
        id = "custom",
        displayName = "Custom (OpenAI API)",
        shortName = "Custom",
        defaultBaseUrl = "",
        protocol = CloudAiProtocol.OPENAI_COMPATIBLE,
        requiresApiKey = false,
        supportsCustomBaseUrl = true
    );

    companion object {
        fun fromId(id: String?): CloudAiProvider? =
            entries.firstOrNull { it.id.equals(id, ignoreCase = true) || it.name.equals(id, ignoreCase = true) }
    }
}

data class CloudModelInfo(
    val id: String,
    val displayName: String,
    val provider: CloudAiProvider,
    val contextLength: Int? = null,
    val ownedBy: String = "",
    val isFreeTier: Boolean = false
)

data class CloudProviderState(
    val provider: CloudAiProvider,
    val hasApiKey: Boolean = false,
    val maskedKeyPreview: String = "",
    val customBaseUrl: String = "",
    val customLabel: String = "",
    val fetchedModels: List<CloudModelInfo> = emptyList(),
    val selectedModelId: String? = null,
    val fetchedAtMs: Long = 0L
) {
    val effectiveLabel: String
        get() = if (provider == CloudAiProvider.CUSTOM && customLabel.isNotBlank()) customLabel.trim() else provider.displayName

    val effectiveShortLabel: String
        get() = if (provider == CloudAiProvider.CUSTOM && customLabel.isNotBlank()) customLabel.trim().take(16) else provider.shortName

    val effectiveBaseUrl: String
        get() = if (provider.supportsCustomBaseUrl) customBaseUrl.trim() else provider.defaultBaseUrl

    val isConfigured: Boolean
        get() = when {
            provider == CloudAiProvider.CUSTOM -> customBaseUrl.isNotBlank()
            else -> hasApiKey
        }
}

data class CloudChatMessage(
    val role: String, // "user" or "assistant"
    val content: String
)

data class CloudChatOutcome(
    val text: String,
    val elapsedMs: Long,
    val modelId: String,
    val toolCallsExecuted: Int
)

sealed interface CloudUrlValidation {
    data class Valid(val normalizedBaseUrl: String) : CloudUrlValidation
    data class Invalid(val reason: String) : CloudUrlValidation
}

object CloudUrlValidator {
    fun validateAndNormalizeBaseUrl(rawUrl: String): CloudUrlValidation {
        val trimmed = rawUrl.trim().trimEnd('/')
        if (trimmed.isEmpty()) {
            return CloudUrlValidation.Invalid("Enter a server Base URL (e.g. https://your-server/v1).")
        }
        val parsed = trimmed.toHttpUrlOrNull()
            ?: return CloudUrlValidation.Invalid("Enter a valid http:// or https:// Base URL.")
        if (parsed.username.isNotEmpty() || parsed.password.isNotEmpty()) {
            return CloudUrlValidation.Invalid("Do not embed credentials inside the Base URL.")
        }
        val host = parsed.host.lowercase(Locale.US)
        if (host.isBlank()) {
            return CloudUrlValidation.Invalid("Base URL must include a valid host.")
        }
        if (!parsed.isHttps && !isPrivateOrLocalHost(host)) {
            return CloudUrlValidation.Invalid("Use https:// for remote API servers (http:// is allowed only for local LAN addresses).")
        }
        val normalized = parsed.toString().trimEnd('/')
        return CloudUrlValidation.Valid(normalized)
    }

    internal fun isPrivateOrLocalHost(rawHost: String): Boolean {
        val host = rawHost.trim().lowercase(Locale.US).removePrefix("[").removeSuffix("]")
        if (host == "localhost" || host == "127.0.0.1" || host == "::1" || host.endsWith(".local")) {
            return true
        }
        val ipMatch = Regex("""^(\d{1,3})\.(\d{1,3})\.(\d{1,3})\.(\d{1,3})$""").matchEntire(host) ?: return false
        val octets = ipMatch.groupValues.drop(1).map { it.toIntOrNull() ?: return false }
        if (octets.any { it !in 0..255 }) return false
        return runCatching {
            val bytes = octets.map { it.toByte() }.toByteArray()
            val addr = InetAddress.getByAddress(bytes)
            addr is Inet4Address && (addr.isLoopbackAddress || addr.isSiteLocalAddress || addr.isLinkLocalAddress)
        }.getOrDefault(false)
    }
}

object CloudAiKeyVault {
    private const val KEYSTORE_PROVIDER = "AndroidKeyStore"
    private const val KEY_ALIAS = "campo_libre_cloud_ai_aes_key"
    private const val TRANSFORMATION = "AES/GCM/NoPadding"
    private const val GCM_TAG_BITS = 128

    private fun getOrCreateKey(): SecretKey? = runCatching {
        val ks = KeyStore.getInstance(KEYSTORE_PROVIDER).apply { load(null) }
        val existing = ks.getKey(KEY_ALIAS, null) as? SecretKey
        if (existing != null) return@runCatching existing

        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, KEYSTORE_PROVIDER)
        val spec = KeyGenParameterSpec.Builder(
            KEY_ALIAS,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
        )
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(256)
            .setRandomizedEncryptionRequired(true)
            .build()
        generator.init(spec)
        generator.generateKey()
    }.getOrNull()

    fun encrypt(plaintext: String): String {
        val clean = plaintext.trim()
        if (clean.isEmpty()) return ""
        val key = getOrCreateKey() ?: return ""
        return runCatching {
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.ENCRYPT_MODE, key)
            val iv = cipher.iv
            val ciphertext = cipher.doFinal(clean.toByteArray(Charsets.UTF_8))
            val ivB64 = Base64.encodeToString(iv, Base64.NO_WRAP)
            val ctB64 = Base64.encodeToString(ciphertext, Base64.NO_WRAP)
            "ks:$ivB64:$ctB64"
        }.getOrDefault("")
    }

    fun decrypt(stored: String?): String {
        if (stored.isNullOrBlank()) return ""
        if (!stored.startsWith("ks:")) return ""
        val parts = stored.split(":", limit = 3)
        if (parts.size != 3) return ""
        val key = getOrCreateKey() ?: return ""
        return runCatching {
            val iv = Base64.decode(parts[1], Base64.NO_WRAP)
            val ct = Base64.decode(parts[2], Base64.NO_WRAP)
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(GCM_TAG_BITS, iv))
            String(cipher.doFinal(ct), Charsets.UTF_8)
        }.getOrDefault("")
    }

    fun maskPreview(rawKey: String): String {
        val clean = rawKey.trim()
        if (clean.isEmpty()) return ""
        return when {
            clean.length <= 6 -> "••••••"
            clean.length <= 12 -> "${clean.take(2)}••••${clean.takeLast(2)}"
            else -> "${clean.take(4)}••••${clean.takeLast(4)}"
        }
    }
}

/**
 * Device-local credential & server-fetched model cache for Cloud AI providers.
 * API keys are encrypted via Android Keystore (AES-256-GCM) when available and never exported in backups.
 * Zero placeholder models are ever seeded.
 */
class CloudAiConfigStore(context: Context) {
    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    // In-memory session cache so Robolectric/devices without Keystore keep entered keys usable in-process
    private val sessionKeyFallback = HashMap<CloudAiProvider, String>()

    fun saveApiKey(provider: CloudAiProvider, rawKey: String) {
        val clean = rawKey.trim()
        if (clean.isEmpty()) {
            clearApiKey(provider)
            return
        }
        val encrypted = CloudAiKeyVault.encrypt(clean)
        if (encrypted.isNotBlank()) {
            sessionKeyFallback.remove(provider)
            prefs.edit()
                .putString(keyEncrypted(provider), encrypted)
                .putString(keyMask(provider), CloudAiKeyVault.maskPreview(clean))
                .apply()
        } else {
            // Do NOT store unencrypted API keys on disk if Keystore is unavailable
            sessionKeyFallback[provider] = clean
            prefs.edit()
                .remove(keyEncrypted(provider))
                .putString(keyMask(provider), CloudAiKeyVault.maskPreview(clean))
                .apply()
        }
    }

    fun clearApiKey(provider: CloudAiProvider) {
        sessionKeyFallback.remove(provider)
        prefs.edit()
            .remove(keyEncrypted(provider))
            .remove(keyMask(provider))
            .apply()
    }

    fun getApiKey(provider: CloudAiProvider): String {
        sessionKeyFallback[provider]?.let { if (it.isNotBlank()) return it }
        val stored = prefs.getString(keyEncrypted(provider), null)
        return CloudAiKeyVault.decrypt(stored)
    }

    fun hasApiKey(provider: CloudAiProvider): Boolean =
        getApiKey(provider).isNotBlank()

    fun saveCustomEndpoint(baseUrl: String, displayLabel: String) {
        prefs.edit()
            .putString(KEY_CUSTOM_BASE_URL, baseUrl.trim().trimEnd('/'))
            .putString(KEY_CUSTOM_LABEL, displayLabel.trim().take(36))
            .apply()
    }

    fun saveFetchedModels(provider: CloudAiProvider, models: List<CloudModelInfo>, fetchedAtMs: Long = System.currentTimeMillis()) {
        val arr = JSONArray()
        for (m in models) {
            val obj = JSONObject()
                .put("id", m.id)
                .put("displayName", m.displayName)
                .put("ownedBy", m.ownedBy)
                .put("isFreeTier", m.isFreeTier)
            if (m.contextLength != null) obj.put("contextLength", m.contextLength)
            arr.put(obj)
        }
        prefs.edit()
            .putString(keyModelsJson(provider), arr.toString())
            .putLong(keyFetchedAt(provider), fetchedAtMs)
            .apply()
    }

    fun clearFetchedModels(provider: CloudAiProvider) {
        prefs.edit()
            .remove(keyModelsJson(provider))
            .remove(keyFetchedAt(provider))
            .remove(keySelectedModel(provider))
            .apply()
    }

    fun loadFetchedModels(provider: CloudAiProvider): List<CloudModelInfo> {
        val raw = prefs.getString(keyModelsJson(provider), null).orEmpty()
        if (raw.isBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            val list = ArrayList<CloudModelInfo>(arr.length())
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val id = obj.optString("id").trim()
                if (id.isEmpty()) continue
                val displayName = obj.optString("displayName").trim().ifBlank { id }
                val ctx = if (obj.has("contextLength") && !obj.isNull("contextLength")) obj.optInt("contextLength") else null
                list.add(
                    CloudModelInfo(
                        id = id,
                        displayName = displayName,
                        provider = provider,
                        contextLength = ctx?.takeIf { it > 0 },
                        ownedBy = obj.optString("ownedBy").trim(),
                        isFreeTier = obj.optBoolean("isFreeTier", false)
                    )
                )
            }
            list
        }.getOrDefault(emptyList())
    }

    fun saveSelectedModel(provider: CloudAiProvider, modelId: String?) {
        val editor = prefs.edit()
        if (modelId.isNullOrBlank()) {
            editor.remove(keySelectedModel(provider))
        } else {
            editor.putString(keySelectedModel(provider), modelId.trim())
            editor.putString(KEY_ACTIVE_PROVIDER, provider.id)
            editor.putString(KEY_ACTIVE_MODEL_ID, modelId.trim())
        }
        editor.apply()
    }

    fun getActiveProvider(): CloudAiProvider =
        CloudAiProvider.fromId(prefs.getString(KEY_ACTIVE_PROVIDER, null)) ?: CloudAiProvider.GEMINI

    fun setActiveProvider(provider: CloudAiProvider) {
        prefs.edit().putString(KEY_ACTIVE_PROVIDER, provider.id).apply()
    }

    fun getActiveModelId(): String? =
        prefs.getString(KEY_ACTIVE_MODEL_ID, null)?.takeIf { it.isNotBlank() }

    fun setActiveSelection(provider: CloudAiProvider, modelId: String?) {
        prefs.edit().apply {
            putString(KEY_ACTIVE_PROVIDER, provider.id)
            if (modelId.isNullOrBlank()) remove(KEY_ACTIVE_MODEL_ID)
            else {
                putString(KEY_ACTIVE_MODEL_ID, modelId.trim())
                putString(keySelectedModel(provider), modelId.trim())
            }
        }.apply()
    }

    fun isKbSearchEnabled(): Boolean =
        prefs.getBoolean(KEY_KB_SEARCH_ENABLED, true)

    fun setKbSearchEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_KB_SEARCH_ENABLED, enabled).apply()
    }

    fun snapshotProviderState(provider: CloudAiProvider): CloudProviderState {
        val key = getApiKey(provider)
        val mask = if (key.isNotBlank()) prefs.getString(keyMask(provider), null).orEmpty().ifBlank {
            CloudAiKeyVault.maskPreview(key)
        } else ""
        val models = loadFetchedModels(provider)
        val selected = prefs.getString(keySelectedModel(provider), null)
            ?.takeIf { sel -> sel.isNotBlank() && models.any { it.id == sel } }
        return CloudProviderState(
            provider = provider,
            hasApiKey = key.isNotBlank(),
            maskedKeyPreview = mask,
            customBaseUrl = if (provider == CloudAiProvider.CUSTOM) prefs.getString(KEY_CUSTOM_BASE_URL, "").orEmpty() else "",
            customLabel = if (provider == CloudAiProvider.CUSTOM) prefs.getString(KEY_CUSTOM_LABEL, "").orEmpty() else "",
            fetchedModels = models,
            selectedModelId = selected,
            fetchedAtMs = prefs.getLong(keyFetchedAt(provider), 0L)
        )
    }

    fun snapshotAllProviders(): List<CloudProviderState> =
        CloudAiProvider.entries.map { snapshotProviderState(it) }

    private fun keyEncrypted(p: CloudAiProvider) = "api_key_enc_${p.id}"
    private fun keyMask(p: CloudAiProvider) = "api_key_mask_${p.id}"
    private fun keyModelsJson(p: CloudAiProvider) = "models_json_${p.id}"
    private fun keyFetchedAt(p: CloudAiProvider) = "models_fetched_at_${p.id}"
    private fun keySelectedModel(p: CloudAiProvider) = "selected_model_${p.id}"

    companion object {
        private const val PREFS_NAME = "cloud_ai_vault_prefs"
        private const val KEY_ACTIVE_PROVIDER = "active_provider"
        private const val KEY_ACTIVE_MODEL_ID = "active_model_id"
        private const val KEY_CUSTOM_BASE_URL = "custom_base_url"
        private const val KEY_CUSTOM_LABEL = "custom_label"
        private const val KEY_KB_SEARCH_ENABLED = "kb_search_enabled"
    }
}
