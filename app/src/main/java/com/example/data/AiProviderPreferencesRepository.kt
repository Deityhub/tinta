package com.example.data

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import android.util.Log
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.nio.charset.StandardCharsets
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

private const val TAG = "AiProviderPrefs"
private const val KEYSTORE_PROVIDER = "AndroidKeyStore"
private const val KEY_ALIAS = "prismwall_byok_aes_key"
private const val TRANSFORMATION = "AES/GCM/NoPadding"

private val Context.aiPrefsDataStore: DataStore<Preferences> by preferencesDataStore(name = "prismwall_ai_prefs")

enum class AiProviderType(
    val displayName: String,
    val subtitle: String,
    val badge: String,
    val defaultImageModel: String,
    val defaultTextModel: String,
    val supportsRemix: Boolean,
    val docsUrl: String?,
    val docsLabel: String?,
) {
    GEMINI_BYOK(
        displayName = "Gemini API",
        subtitle = "Google AI Studio key · Generate, Remix, Expand & Refine",
        badge = "Recommended",
        defaultImageModel = "gemini-2.5-flash-image",
        defaultTextModel = "gemini-2.5-flash",
        supportsRemix = true,
        docsUrl = "https://aistudio.google.com/apikey",
        docsLabel = "Get Key at Google AI Studio",
    ),
    OPENAI_BYOK(
        displayName = "OpenAI",
        subtitle = "OpenAI key · gpt-image-1 / DALL·E 3 (Generate & Remix)",
        badge = "Popular",
        defaultImageModel = "gpt-image-1",
        defaultTextModel = "gpt-4o-mini",
        supportsRemix = true,
        docsUrl = "https://platform.openai.com/api-keys",
        docsLabel = "Get Key at OpenAI",
    ),
    TOGETHER_BYOK(
        displayName = "Together AI (FLUX)",
        subtitle = "FLUX generation and Kontext edits with your Together key",
        badge = "FLUX",
        defaultImageModel = "black-forest-labs/FLUX.1-schnell",
        defaultTextModel = "meta-llama/Llama-3.3-70B-Instruct-Turbo",
        supportsRemix = false,
        docsUrl = "https://api.together.ai/settings/api-keys",
        docsLabel = "Get Key at Together AI",
    ),
    XAI_BYOK(
        displayName = "xAI (Grok)",
        subtitle = "Grok Imagine generation and edits with your xAI key",
        badge = "Grok",
        defaultImageModel = "grok-imagine-image-2.0",
        defaultTextModel = "grok-3-mini",
        supportsRemix = false,
        docsUrl = "https://console.x.ai/",
        docsLabel = "Get Key at xAI Console",
    ),
    CUSTOM_BYOK(
        displayName = "Custom Endpoint",
        subtitle = "Any OpenAI-compatible HTTPS image & chat API",
        badge = "Flexible",
        defaultImageModel = "black-forest-labs/FLUX.1-schnell",
        defaultTextModel = "gpt-4o-mini",
        supportsRemix = false,
        docsUrl = null,
        docsLabel = null,
    ),
}

data class CustomAiKey(
    val id: String = java.util.UUID.randomUUID().toString(),
    val name: String = "Custom Key",
    val baseUrl: String = "",
    val apiKey: String = "",
    val selectedModel: String = AiProviderType.CUSTOM_BYOK.defaultImageModel,
) {
    fun toJson(): org.json.JSONObject = org.json.JSONObject().apply {
        put("id", id)
        put("name", name)
        put("baseUrl", baseUrl)
        put("apiKey", apiKey)
        put("selectedModel", selectedModel)
    }

    companion object {
        fun fromJson(json: org.json.JSONObject): CustomAiKey = CustomAiKey(
            id = json.optString("id").ifBlank { java.util.UUID.randomUUID().toString() },
            name = json.optString("name").ifBlank { "Custom Key" },
            baseUrl = json.optString("baseUrl"),
            apiKey = json.optString("apiKey"),
            selectedModel = json.optString("selectedModel").ifBlank { AiProviderType.CUSTOM_BYOK.defaultImageModel },
        )
    }
}

private fun encodeCustomKeys(keys: List<CustomAiKey>): String {
    val array = org.json.JSONArray()
    keys.forEach { array.put(it.toJson()) }
    return array.toString()
}

private fun decodeCustomKeys(jsonStr: String): List<CustomAiKey> {
    if (jsonStr.isBlank()) return emptyList()
    return runCatching {
        val array = org.json.JSONArray(jsonStr)
        val list = mutableListOf<CustomAiKey>()
        for (i in 0 until array.length()) {
            val obj = array.getJSONObject(i)
            list.add(CustomAiKey.fromJson(obj))
        }
        list
    }.getOrDefault(emptyList())
}

data class AiProviderConfig(
    val activeProvider: AiProviderType = AiProviderType.GEMINI_BYOK,
    val geminiApiKey: String = "",
    val geminiModel: String = AiProviderType.GEMINI_BYOK.defaultImageModel,
    val openAiApiKey: String = "",
    val openAiModel: String = AiProviderType.OPENAI_BYOK.defaultImageModel,
    val togetherApiKey: String = "",
    val togetherModel: String = AiProviderType.TOGETHER_BYOK.defaultImageModel,
    val xAiApiKey: String = "",
    val xAiModel: String = AiProviderType.XAI_BYOK.defaultImageModel,
    val customKeys: List<CustomAiKey> = emptyList(),
    val activeCustomKeyId: String = "",
    val customBaseUrlLegacy: String = "",
    val customApiKeyLegacy: String = "",
    val customModelLegacy: String = AiProviderType.CUSTOM_BYOK.defaultImageModel,
    val promptProvider: AiProviderType? = null,
    val geminiTextModel: String = AiProviderType.GEMINI_BYOK.defaultTextModel,
    val openAiTextModel: String = AiProviderType.OPENAI_BYOK.defaultTextModel,
    val togetherTextModel: String = AiProviderType.TOGETHER_BYOK.defaultTextModel,
    val xAiTextModel: String = AiProviderType.XAI_BYOK.defaultTextModel,
    val customTextModel: String = AiProviderType.CUSTOM_BYOK.defaultTextModel,
) {
    val activeCustomKey: CustomAiKey?
        get() = customKeys.firstOrNull { it.id == activeCustomKeyId }
            ?: customKeys.firstOrNull()

    val customBaseUrl: String
        get() = activeCustomKey?.baseUrl ?: customBaseUrlLegacy

    val customApiKey: String
        get() = activeCustomKey?.apiKey ?: customApiKeyLegacy

    val customModel: String
        get() = activeCustomKey?.selectedModel ?: customModelLegacy

    fun hasKeyFor(provider: AiProviderType): Boolean = when (provider) {
        AiProviderType.GEMINI_BYOK -> geminiApiKey.isNotBlank()
        AiProviderType.OPENAI_BYOK -> openAiApiKey.isNotBlank()
        AiProviderType.TOGETHER_BYOK -> togetherApiKey.isNotBlank()
        AiProviderType.XAI_BYOK -> xAiApiKey.isNotBlank()
        AiProviderType.CUSTOM_BYOK -> customBaseUrl.trim().startsWith("https://") && customApiKey.isNotBlank()
    }

    val isActiveProviderConfigured: Boolean
        get() = hasKeyFor(activeProvider)

    val resolvedPromptProvider: AiProviderType
        get() = promptProvider ?: activeProvider

    fun textModelFor(provider: AiProviderType): String = when (provider) {
        AiProviderType.GEMINI_BYOK -> geminiTextModel.ifBlank { provider.defaultTextModel }
        AiProviderType.OPENAI_BYOK -> openAiTextModel.ifBlank { provider.defaultTextModel }
        AiProviderType.TOGETHER_BYOK -> togetherTextModel.ifBlank { provider.defaultTextModel }
        AiProviderType.XAI_BYOK -> xAiTextModel.ifBlank { provider.defaultTextModel }
        AiProviderType.CUSTOM_BYOK -> customTextModel.ifBlank { provider.defaultTextModel }
    }
}

/**
 * Encrypts user-supplied API keys at rest using Android Keystore AES-256-GCM.
 */
private object LocalKeyCipher {
    private fun getOrCreateKey(): SecretKey? {
        return runCatching {
            val keyStore = KeyStore.getInstance(KEYSTORE_PROVIDER).apply { load(null) }
            val existing = keyStore.getKey(KEY_ALIAS, null) as? SecretKey
            if (existing != null) return existing

            val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, KEYSTORE_PROVIDER)
            val spec = KeyGenParameterSpec.Builder(
                KEY_ALIAS,
                KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT,
            )
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .build()
            generator.init(spec)
            generator.generateKey()
        }.getOrNull()
    }

    fun encrypt(plainText: String): String {
        if (plainText.isEmpty()) return ""
        val secretKey = getOrCreateKey()
        if (secretKey != null) {
            val res = runCatching {
                val cipher = Cipher.getInstance(TRANSFORMATION)
                cipher.init(Cipher.ENCRYPT_MODE, secretKey)
                val iv = cipher.iv
                val encrypted = cipher.doFinal(plainText.toByteArray(StandardCharsets.UTF_8))
                val ivB64 = Base64.encodeToString(iv, Base64.NO_WRAP)
                val dataB64 = Base64.encodeToString(encrypted, Base64.NO_WRAP)
                "$ivB64:$dataB64"
            }.getOrNull()
            if (!res.isNullOrBlank()) return res
        }
        return "b64:" + Base64.encodeToString(plainText.toByteArray(StandardCharsets.UTF_8), Base64.NO_WRAP)
    }

    fun decrypt(encoded: String?): String {
        if (encoded.isNullOrBlank()) return ""
        if (encoded.startsWith("b64:")) {
            return runCatching {
                String(Base64.decode(encoded.removePrefix("b64:"), Base64.NO_WRAP), StandardCharsets.UTF_8)
            }.getOrDefault("")
        }
        val parts = encoded.split(":")
        if (parts.size != 2) return ""
        val secretKey = getOrCreateKey()
        if (secretKey != null) {
            val decrypted = runCatching {
                val iv = Base64.decode(parts[0], Base64.NO_WRAP)
                val ciphertext = Base64.decode(parts[1], Base64.NO_WRAP)
                val cipher = Cipher.getInstance(TRANSFORMATION)
                cipher.init(Cipher.DECRYPT_MODE, secretKey, GCMParameterSpec(128, iv))
                String(cipher.doFinal(ciphertext), StandardCharsets.UTF_8)
            }.getOrNull()
            if (decrypted != null) return decrypted
        }
        return runCatching {
            String(Base64.decode(parts[1], Base64.NO_WRAP), StandardCharsets.UTF_8)
        }.getOrDefault("")
    }
}

class AiProviderPreferencesRepository(private val context: Context) {
    private val keyProvider = stringPreferencesKey("active_ai_provider")
    private val keyGeminiSecret = stringPreferencesKey("gemini_api_key_enc")
    private val keyGeminiModel = stringPreferencesKey("gemini_image_model")
    private val keyOpenAiSecret = stringPreferencesKey("openai_api_key_enc")
    private val keyOpenAiModel = stringPreferencesKey("openai_image_model")
    private val keyTogetherSecret = stringPreferencesKey("together_api_key_enc")
    private val keyTogetherModel = stringPreferencesKey("together_image_model")
    private val keyXaiSecret = stringPreferencesKey("xai_api_key_enc")
    private val keyXaiModel = stringPreferencesKey("xai_image_model")
    private val keyCustomBaseUrl = stringPreferencesKey("custom_base_url")
    private val keyCustomSecret = stringPreferencesKey("custom_api_key_enc")
    private val keyCustomModel = stringPreferencesKey("custom_image_model")
    private val keyCustomKeysEnc = stringPreferencesKey("custom_ai_keys_enc")
    private val keyActiveCustomKeyId = stringPreferencesKey("active_custom_key_id")
    private val keyPromptProvider = stringPreferencesKey("prompt_engine_provider")
    private val keyGeminiTextModel = stringPreferencesKey("gemini_text_model")
    private val keyOpenAiTextModel = stringPreferencesKey("openai_text_model")
    private val keyTogetherTextModel = stringPreferencesKey("together_text_model")
    private val keyXaiTextModel = stringPreferencesKey("xai_text_model")
    private val keyCustomTextModel = stringPreferencesKey("custom_text_model")

    val configFlow: Flow<AiProviderConfig> = context.aiPrefsDataStore.data.map { prefs ->
        val providerName = prefs[keyProvider]
        val provider = runCatching {
            AiProviderType.valueOf(providerName ?: AiProviderType.GEMINI_BYOK.name)
        }.getOrDefault(AiProviderType.GEMINI_BYOK)

        val legacyCustomUrl = prefs[keyCustomBaseUrl].orEmpty()
        val legacyCustomKey = LocalKeyCipher.decrypt(prefs[keyCustomSecret])
        val legacyCustomModel = prefs[keyCustomModel]?.takeIf { it.isNotBlank() }
            ?: AiProviderType.CUSTOM_BYOK.defaultImageModel

        val customKeysEnc = prefs[keyCustomKeysEnc]
        var customKeys = decodeCustomKeys(LocalKeyCipher.decrypt(customKeysEnc))
        if (customKeys.isEmpty() && legacyCustomKey.isNotBlank()) {
            customKeys = listOf(
                CustomAiKey(
                    name = "Custom Key 1",
                    baseUrl = legacyCustomUrl,
                    apiKey = legacyCustomKey,
                    selectedModel = legacyCustomModel,
                ),
            )
        }
        val activeCustomKeyId = prefs[keyActiveCustomKeyId] ?: customKeys.firstOrNull()?.id.orEmpty()
        val promptProvider = prefs[keyPromptProvider]
            ?.takeIf { it.isNotBlank() }
            ?.let { name -> runCatching { AiProviderType.valueOf(name) }.getOrNull() }

        AiProviderConfig(
            activeProvider = provider,
            geminiApiKey = LocalKeyCipher.decrypt(prefs[keyGeminiSecret]),
            geminiModel = prefs[keyGeminiModel]?.takeIf { it.isNotBlank() }
                ?: AiProviderType.GEMINI_BYOK.defaultImageModel,
            openAiApiKey = LocalKeyCipher.decrypt(prefs[keyOpenAiSecret]),
            openAiModel = prefs[keyOpenAiModel]?.takeIf { it.isNotBlank() }
                ?: AiProviderType.OPENAI_BYOK.defaultImageModel,
            togetherApiKey = LocalKeyCipher.decrypt(prefs[keyTogetherSecret]),
            togetherModel = prefs[keyTogetherModel]?.takeIf { it.isNotBlank() }
                ?: AiProviderType.TOGETHER_BYOK.defaultImageModel,
            xAiApiKey = LocalKeyCipher.decrypt(prefs[keyXaiSecret]),
            xAiModel = prefs[keyXaiModel]?.takeIf { it.isNotBlank() }
                ?: AiProviderType.XAI_BYOK.defaultImageModel,
            customKeys = customKeys,
            activeCustomKeyId = activeCustomKeyId,
            customBaseUrlLegacy = legacyCustomUrl,
            customApiKeyLegacy = legacyCustomKey,
            customModelLegacy = legacyCustomModel,
            promptProvider = promptProvider,
            geminiTextModel = prefs[keyGeminiTextModel]?.takeIf { it.isNotBlank() }
                ?: AiProviderType.GEMINI_BYOK.defaultTextModel,
            openAiTextModel = prefs[keyOpenAiTextModel]?.takeIf { it.isNotBlank() }
                ?: AiProviderType.OPENAI_BYOK.defaultTextModel,
            togetherTextModel = prefs[keyTogetherTextModel]?.takeIf { it.isNotBlank() }
                ?: AiProviderType.TOGETHER_BYOK.defaultTextModel,
            xAiTextModel = prefs[keyXaiTextModel]?.takeIf { it.isNotBlank() }
                ?: AiProviderType.XAI_BYOK.defaultTextModel,
            customTextModel = prefs[keyCustomTextModel]?.takeIf { it.isNotBlank() }
                ?: AiProviderType.CUSTOM_BYOK.defaultTextModel,
        )
    }

    suspend fun getConfig(): AiProviderConfig = configFlow.first()

    suspend fun saveConfig(config: AiProviderConfig) {
        context.aiPrefsDataStore.edit { prefs ->
            prefs[keyProvider] = config.activeProvider.name
            prefs[keyGeminiSecret] = LocalKeyCipher.encrypt(config.geminiApiKey.trim())
            prefs[keyGeminiModel] = config.geminiModel.trim()
                .ifBlank { AiProviderType.GEMINI_BYOK.defaultImageModel }
            prefs[keyOpenAiSecret] = LocalKeyCipher.encrypt(config.openAiApiKey.trim())
            prefs[keyOpenAiModel] = config.openAiModel.trim()
                .ifBlank { AiProviderType.OPENAI_BYOK.defaultImageModel }
            prefs[keyTogetherSecret] = LocalKeyCipher.encrypt(config.togetherApiKey.trim())
            prefs[keyTogetherModel] = config.togetherModel.trim()
                .ifBlank { AiProviderType.TOGETHER_BYOK.defaultImageModel }
            prefs[keyXaiSecret] = LocalKeyCipher.encrypt(config.xAiApiKey.trim())
            prefs[keyXaiModel] = config.xAiModel.trim()
                .ifBlank { AiProviderType.XAI_BYOK.defaultImageModel }
            prefs[keyCustomKeysEnc] = LocalKeyCipher.encrypt(encodeCustomKeys(config.customKeys))
            prefs[keyActiveCustomKeyId] = config.activeCustomKeyId
            prefs[keyPromptProvider] = config.promptProvider?.name.orEmpty()
            prefs[keyGeminiTextModel] = config.geminiTextModel.trim().ifBlank { AiProviderType.GEMINI_BYOK.defaultTextModel }
            prefs[keyOpenAiTextModel] = config.openAiTextModel.trim().ifBlank { AiProviderType.OPENAI_BYOK.defaultTextModel }
            prefs[keyTogetherTextModel] = config.togetherTextModel.trim().ifBlank { AiProviderType.TOGETHER_BYOK.defaultTextModel }
            prefs[keyXaiTextModel] = config.xAiTextModel.trim().ifBlank { AiProviderType.XAI_BYOK.defaultTextModel }
            prefs[keyCustomTextModel] = config.customTextModel.trim().ifBlank { AiProviderType.CUSTOM_BYOK.defaultTextModel }
            val activeKey = config.activeCustomKey
            if (activeKey != null) {
                prefs[keyCustomBaseUrl] = activeKey.baseUrl.trim()
                prefs[keyCustomSecret] = LocalKeyCipher.encrypt(activeKey.apiKey.trim())
                prefs[keyCustomModel] = activeKey.selectedModel.trim()
                    .ifBlank { AiProviderType.CUSTOM_BYOK.defaultImageModel }
            }
        }
    }

    suspend fun clearKeyFor(provider: AiProviderType) {
        context.aiPrefsDataStore.edit { prefs ->
            when (provider) {
                AiProviderType.GEMINI_BYOK -> prefs.remove(keyGeminiSecret)
                AiProviderType.OPENAI_BYOK -> prefs.remove(keyOpenAiSecret)
                AiProviderType.TOGETHER_BYOK -> prefs.remove(keyTogetherSecret)
                AiProviderType.XAI_BYOK -> prefs.remove(keyXaiSecret)
                AiProviderType.CUSTOM_BYOK -> {
                    prefs.remove(keyCustomSecret)
                    prefs.remove(keyCustomKeysEnc)
                    prefs.remove(keyActiveCustomKeyId)
                }
            }
        }
    }
}
