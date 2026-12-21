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
    val requiresKey: Boolean,
) {
    FIREBASE_AI_LOGIC(
        displayName = "Firebase AI Logic",
        subtitle = "App default via App Check — switch to BYOK to use your own key",
        badge = "Blaze required",
        defaultImageModel = "gemini-nano-banana-2.1",
        requiresKey = false,
    ),
    GEMINI_BYOK(
        displayName = "Gemini API",
        subtitle = "Use your own Google AI Studio key & quota",
        badge = "Recommended BYOK",
        defaultImageModel = "gemini-2.5-flash-image",
        requiresKey = true,
    ),
    OPENAI_BYOK(
        displayName = "OpenAI",
        subtitle = "Use your own OpenAI key (gpt-image-1 / DALL·E)",
        badge = "BYOK",
        defaultImageModel = "gpt-image-1",
        requiresKey = true,
    ),
    CUSTOM_BYOK(
        displayName = "Custom Provider",
        subtitle = "Any OpenAI-compatible image endpoint (FLUX, etc.)",
        badge = "BYOK",
        defaultImageModel = "black-forest-labs/FLUX.1-schnell",
        requiresKey = true,
    ),
}

data class AiProviderConfig(
    val activeProvider: AiProviderType = AiProviderType.FIREBASE_AI_LOGIC,
    val geminiApiKey: String = "",
    val geminiModel: String = AiProviderType.GEMINI_BYOK.defaultImageModel,
    val openAiApiKey: String = "",
    val openAiModel: String = AiProviderType.OPENAI_BYOK.defaultImageModel,
    val customBaseUrl: String = "",
    val customApiKey: String = "",
    val customModel: String = AiProviderType.CUSTOM_BYOK.defaultImageModel,
) {
    fun hasKeyFor(provider: AiProviderType): Boolean = when (provider) {
        AiProviderType.FIREBASE_AI_LOGIC -> true
        AiProviderType.GEMINI_BYOK -> geminiApiKey.isNotBlank()
        AiProviderType.OPENAI_BYOK -> openAiApiKey.isNotBlank()
        AiProviderType.CUSTOM_BYOK -> customBaseUrl.isNotBlank() && customApiKey.isNotBlank()
    }
}

/**
 * Encrypts user-supplied API keys at rest using Android Keystore AES-256-GCM.
 */
private object LocalKeyCipher {
    private fun getOrCreateKey(): SecretKey {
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
        return generator.generateKey()
    }

    fun encrypt(plainText: String): String {
        if (plainText.isEmpty()) return ""
        return runCatching {
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.ENCRYPT_MODE, getOrCreateKey())
            val iv = cipher.iv
            val encrypted = cipher.doFinal(plainText.toByteArray(StandardCharsets.UTF_8))
            val ivB64 = Base64.encodeToString(iv, Base64.NO_WRAP)
            val dataB64 = Base64.encodeToString(encrypted, Base64.NO_WRAP)
            "$ivB64:$dataB64"
        }.onFailure {
            Log.e(TAG, "Failed to encrypt API key", it)
        }.getOrDefault("")
    }

    fun decrypt(encoded: String?): String {
        if (encoded.isNullOrBlank()) return ""
        val parts = encoded.split(":")
        if (parts.size != 2) return ""
        return runCatching {
            val iv = Base64.decode(parts[0], Base64.NO_WRAP)
            val ciphertext = Base64.decode(parts[1], Base64.NO_WRAP)
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.DECRYPT_MODE, getOrCreateKey(), GCMParameterSpec(128, iv))
            String(cipher.doFinal(ciphertext), StandardCharsets.UTF_8)
        }.onFailure {
            Log.w(TAG, "Failed to decrypt stored API key", it)
        }.getOrDefault("")
    }
}

class AiProviderPreferencesRepository(private val context: Context) {
    private val keyProvider = stringPreferencesKey("active_ai_provider")
    private val keyGeminiSecret = stringPreferencesKey("gemini_api_key_enc")
    private val keyGeminiModel = stringPreferencesKey("gemini_image_model")
    private val keyOpenAiSecret = stringPreferencesKey("openai_api_key_enc")
    private val keyOpenAiModel = stringPreferencesKey("openai_image_model")
    private val keyCustomBaseUrl = stringPreferencesKey("custom_base_url")
    private val keyCustomSecret = stringPreferencesKey("custom_api_key_enc")
    private val keyCustomModel = stringPreferencesKey("custom_image_model")

    val configFlow: Flow<AiProviderConfig> = context.aiPrefsDataStore.data.map { prefs ->
        val providerName = prefs[keyProvider]
        val provider = runCatching {
            AiProviderType.valueOf(providerName ?: AiProviderType.FIREBASE_AI_LOGIC.name)
        }.getOrDefault(AiProviderType.FIREBASE_AI_LOGIC)

        AiProviderConfig(
            activeProvider = provider,
            geminiApiKey = LocalKeyCipher.decrypt(prefs[keyGeminiSecret]),
            geminiModel = prefs[keyGeminiModel]?.takeIf { it.isNotBlank() }
                ?: AiProviderType.GEMINI_BYOK.defaultImageModel,
            openAiApiKey = LocalKeyCipher.decrypt(prefs[keyOpenAiSecret]),
            openAiModel = prefs[keyOpenAiModel]?.takeIf { it.isNotBlank() }
                ?: AiProviderType.OPENAI_BYOK.defaultImageModel,
            customBaseUrl = prefs[keyCustomBaseUrl].orEmpty(),
            customApiKey = LocalKeyCipher.decrypt(prefs[keyCustomSecret]),
            customModel = prefs[keyCustomModel]?.takeIf { it.isNotBlank() }
                ?: AiProviderType.CUSTOM_BYOK.defaultImageModel,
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
            prefs[keyCustomBaseUrl] = config.customBaseUrl.trim()
            prefs[keyCustomSecret] = LocalKeyCipher.encrypt(config.customApiKey.trim())
            prefs[keyCustomModel] = config.customModel.trim()
                .ifBlank { AiProviderType.CUSTOM_BYOK.defaultImageModel }
        }
    }

    suspend fun clearKeyFor(provider: AiProviderType) {
        context.aiPrefsDataStore.edit { prefs ->
            when (provider) {
                AiProviderType.GEMINI_BYOK -> prefs.remove(keyGeminiSecret)
                AiProviderType.OPENAI_BYOK -> prefs.remove(keyOpenAiSecret)
                AiProviderType.CUSTOM_BYOK -> prefs.remove(keyCustomSecret)
                AiProviderType.FIREBASE_AI_LOGIC -> Unit
            }
        }
    }
}
