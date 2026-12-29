package com.example

import androidx.test.core.app.ApplicationProvider
import com.example.core.CloudAiClient
import com.example.core.CloudAiConfigStore
import com.example.core.CloudAiProtocol
import com.example.core.CloudAiProvider
import com.example.core.CloudModelInfo
import com.example.core.CloudUrlValidation
import com.example.core.CloudUrlValidator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class CloudAiTest {

    @Test
    fun `fresh config store contains zero placeholder models for every provider`() {
        val ctx = ApplicationProvider.getApplicationContext<android.app.Application>()
        val store = CloudAiConfigStore(ctx)
        store.snapshotAllProviders().forEach { state ->
            assertTrue(
                "${state.provider.name} must start with zero placeholder models",
                state.fetchedModels.isEmpty()
            )
            assertNull(state.selectedModelId)
            assertFalse(state.hasApiKey)
        }
        assertTrue(store.isKbSearchEnabled())
    }

    @Test
    fun `parses Gemini models filtering only generateContent and stripping models prefix`() {
        val json = """
            {
              "models": [
                {
                  "name": "models/server-alpha",
                  "displayName": "Server Alpha",
                  "inputTokenLimit": 1048576,
                  "supportedGenerationMethods": ["generateContent", "countTokens"]
                },
                {
                  "name": "models/embed-only",
                  "displayName": "Embed Only",
                  "supportedGenerationMethods": ["embedContent"]
                }
              ]
            }
        """.trimIndent()

        val parsed = CloudAiClient.parseGeminiModels(json)
        assertEquals(1, parsed.size)
        assertEquals("server-alpha", parsed[0].id)
        assertEquals("Server Alpha", parsed[0].displayName)
        assertEquals(1048576, parsed[0].contextLength)
        assertEquals(CloudAiProvider.GEMINI, parsed[0].provider)
        assertTrue(CloudAiClient.parseGeminiModels("{}").isEmpty())
        assertTrue(CloudAiClient.parseGeminiModels("not-json").isEmpty())
    }

    @Test
    fun `parses OpenAI compatible and OpenRouter models cleanly without placeholders`() {
        val openAiJson = """
            {
              "data": [
                { "id": "chat-model-a", "owned_by": "openai" },
                { "id": "text-embedding-3-small", "owned_by": "openai" },
                { "id": "whisper-1", "owned_by": "openai" }
              ]
            }
        """.trimIndent()
        val openAiParsed = CloudAiClient.parseOpenAiCompatibleModels(openAiJson, CloudAiProvider.OPENAI)
        assertEquals(1, openAiParsed.size)
        assertEquals("chat-model-a", openAiParsed[0].id)

        val openRouterJson = """
            {
              "data": [
                {
                  "id": "vendor/free-chat",
                  "name": "Vendor Free Chat",
                  "context_length": 128000,
                  "pricing": { "prompt": "0", "completion": "0" }
                },
                {
                  "id": "vendor/paid-chat",
                  "name": "Vendor Paid Chat",
                  "context_length": 64000,
                  "pricing": { "prompt": "0.000001", "completion": "0.000002" }
                }
              ]
            }
        """.trimIndent()
        val orParsed = CloudAiClient.parseOpenAiCompatibleModels(openRouterJson, CloudAiProvider.OPENROUTER)
        assertEquals(2, orParsed.size)
        assertTrue(orParsed.first { it.id == "vendor/free-chat" }.isFreeTier)
        assertFalse(orParsed.first { it.id == "vendor/paid-chat" }.isFreeTier)
        assertEquals(128000, orParsed.first { it.id == "vendor/free-chat" }.contextLength)
        assertTrue(CloudAiClient.parseOpenAiCompatibleModels("""{"data":[]}""", CloudAiProvider.DEEPSEEK).isEmpty())
    }

    @Test
    fun `parses Anthropic models list`() {
        val json = """
            {
              "data": [
                { "id": "claude-srv-1", "display_name": "Claude Server One" }
              ]
            }
        """.trimIndent()
        val parsed = CloudAiClient.parseAnthropicModels(json)
        assertEquals(1, parsed.size)
        assertEquals("claude-srv-1", parsed[0].id)
        assertEquals("Claude Server One", parsed[0].displayName)
        assertEquals(CloudAiProtocol.ANTHROPIC, parsed[0].provider.protocol)
    }

    @Test
    fun `URL validator enforces HTTPS for remote hosts and allows HTTP on private LAN`() {
        assertTrue(CloudUrlValidator.validateAndNormalizeBaseUrl("https://api.example.com/v1/") is CloudUrlValidation.Valid)
        val norm = (CloudUrlValidator.validateAndNormalizeBaseUrl("https://api.example.com/v1/") as CloudUrlValidation.Valid).normalizedBaseUrl
        assertEquals("https://api.example.com/v1", norm)

        assertTrue(CloudUrlValidator.validateAndNormalizeBaseUrl("http://192.168.1.42:11434/v1") is CloudUrlValidation.Valid)
        assertTrue(CloudUrlValidator.validateAndNormalizeBaseUrl("http://localhost:1234/v1") is CloudUrlValidation.Valid)
        assertTrue(CloudUrlValidator.validateAndNormalizeBaseUrl("http://10.0.2.2:11434/v1") is CloudUrlValidation.Valid)

        assertTrue(CloudUrlValidator.validateAndNormalizeBaseUrl("http://api.public-server.com/v1") is CloudUrlValidation.Invalid)
        assertTrue(CloudUrlValidator.validateAndNormalizeBaseUrl("https://user:pass@api.example.com/v1") is CloudUrlValidation.Invalid)
        assertTrue(CloudUrlValidator.validateAndNormalizeBaseUrl("file:///etc/passwd") is CloudUrlValidation.Invalid)
    }

    @Test
    fun `error sanitizer redacts user API keys and common key patterns`() {
        val secret = "my-super-secret-key-987654"
        val msg = "Invalid auth token: $secret and sk-1234567890abcdefghijklmnop"
        val sanitized = CloudAiClient.sanitizeError(msg, secret)
        assertFalse(sanitized.contains(secret))
        assertFalse(sanitized.contains("sk-1234567890"))
        assertTrue(sanitized.contains("[REDACTED]"))
    }

    @Test
    fun `config store caches server-fetched models and clears them when key is removed`() {
        val ctx = ApplicationProvider.getApplicationContext<android.app.Application>()
        val store = CloudAiConfigStore(ctx)
        val fetched = listOf(
            CloudModelInfo(id = "srv-model-1", displayName = "Server Model 1", provider = CloudAiProvider.DEEPSEEK)
        )
        store.saveApiKey(CloudAiProvider.DEEPSEEK, "test-key-value-123456")
        store.saveFetchedModels(CloudAiProvider.DEEPSEEK, fetched)
        store.setActiveSelection(CloudAiProvider.DEEPSEEK, "srv-model-1")
        store.setKbSearchEnabled(false)

        val state = store.snapshotProviderState(CloudAiProvider.DEEPSEEK)
        assertTrue(state.hasApiKey)
        assertEquals(1, state.fetchedModels.size)
        assertEquals("srv-model-1", state.selectedModelId)
        assertFalse(store.isKbSearchEnabled())

        store.clearApiKey(CloudAiProvider.DEEPSEEK)
        store.clearFetchedModels(CloudAiProvider.DEEPSEEK)
        store.setKbSearchEnabled(true)

        val cleared = store.snapshotProviderState(CloudAiProvider.DEEPSEEK)
        assertFalse(cleared.hasApiKey)
        assertTrue(cleared.fetchedModels.isEmpty())
        assertNull(cleared.selectedModelId)
    }
}
