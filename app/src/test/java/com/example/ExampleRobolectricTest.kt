package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.ai.parseProviderModelsResponse
import com.example.data.AiProviderType
import com.example.data.ProceduralConfig
import com.example.data.ProceduralPattern
import com.example.data.ProceduralWallpaperEngine
import com.example.data.WallpaperAspect
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

  @Test
  fun `read string from context`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val appName = context.getString(R.string.app_name)
    assertTrue("Expected non-blank app_name", appName.isNotBlank())
  }

  @Test
  fun `all procedural patterns render valid preview bitmaps`() = runBlocking {
    ProceduralPattern.entries.forEach { pattern ->
      val bmp = ProceduralWallpaperEngine.generatePreview(
        config = ProceduralConfig(pattern = pattern),
        aspect = WallpaperAspect.PORTRAIT_9_16,
      )
      assertTrue("Width invalid for $pattern", bmp.width > 0)
      assertTrue("Height invalid for $pattern", bmp.height > 0)
      bmp.recycle()
    }
  }

  @Test
  fun `parseProviderModelsResponse handles Gemini OpenAI Together xAI and Custom payloads`() {
    val geminiJson = """
      {"models": [
        {"name": "models/text-embedding-004", "displayName": "Embedding", "supportedGenerationMethods": ["embedContent"]},
        {"name": "models/gemini-2.5-flash", "displayName": "Gemini 2.5 Flash", "supportedGenerationMethods": ["generateContent"]},
        {"name": "models/gemini-2.5-flash-image", "displayName": "Gemini 2.5 Flash Image", "supportedGenerationMethods": ["generateContent"]}
      ]}
    """.trimIndent()
    val geminiModels = parseProviderModelsResponse(AiProviderType.GEMINI_BYOK, geminiJson)
    assertEquals("gemini-2.5-flash-image", geminiModels.first().id)
    assertTrue(geminiModels.first().isRecommendedImageModel)
    assertFalse(geminiModels.any { it.id.contains("embedding") })

    val openAiJson = """
      {"data": [
        {"id": "gpt-4o-mini"},
        {"id": "dall-e-3"},
        {"id": "gpt-image-1"}
      ]}
    """.trimIndent()
    val openAiModels = parseProviderModelsResponse(AiProviderType.OPENAI_BYOK, openAiJson)
    assertEquals("gpt-image-1", openAiModels.first().id)
    assertTrue(openAiModels.first().isRecommendedImageModel)

    val togetherJson = """
      [
        {"id": "meta-llama/Llama-3-8B", "type": "chat", "display_name": "Llama 3"},
        {"id": "black-forest-labs/FLUX.1-dev", "type": "image", "display_name": "FLUX.1 Dev"},
        {"id": "black-forest-labs/FLUX.1-schnell", "type": "image", "display_name": "FLUX.1 Schnell"}
      ]
    """.trimIndent()
    val togetherModels = parseProviderModelsResponse(AiProviderType.TOGETHER_BYOK, togetherJson)
    assertEquals(2, togetherModels.size)
    assertEquals("black-forest-labs/FLUX.1-schnell", togetherModels.first().id)

    val xAiJson = """
      {"models": [{"id": "grok-imagine-image-2.0"}]}
    """.trimIndent()
    val xAiModels = parseProviderModelsResponse(AiProviderType.XAI_BYOK, xAiJson)
    assertEquals("grok-imagine-image-2.0", xAiModels.single().id)
    assertTrue(xAiModels.single().isRecommendedImageModel)

    val customJson = """
      {"data": [{"id": "my-custom-sdxl"}, {"id": "other-chat"}]}
    """.trimIndent()
    val customModels = parseProviderModelsResponse(AiProviderType.CUSTOM_BYOK, customJson)
    assertEquals("my-custom-sdxl", customModels.first().id)
  }

  @Test
  fun `UserFriendlyErrorMapper translates HTTP, network, storage, and raw errors cleanly`() {
    val authErr = com.example.data.UserFriendlyErrorMapper.fromHttpError(
      providerName = "Gemini",
      statusCode = 401,
      rawDetail = "API_KEY_INVALID",
    )
    assertTrue(authErr.message.contains("API key", ignoreCase = true))
    assertEquals(com.example.data.SnackbarActionType.OPEN_AI_SETTINGS, authErr.action)

    val billingErr = com.example.data.UserFriendlyErrorMapper.fromHttpError(
      providerName = "OpenAI",
      statusCode = 429,
      rawDetail = "You exceeded your current quota, please check your billing details.",
    )
    assertTrue(billingErr.message.contains("credits", ignoreCase = true))

    val rateErr = com.example.data.UserFriendlyErrorMapper.fromHttpError(
      providerName = "Gemini",
      statusCode = 429,
      rawDetail = "Too many requests",
      context = com.example.data.ErrorContext.IMAGE_GENERATION,
    )
    assertTrue(rateErr.message.contains("Too many requests", ignoreCase = true))
    assertEquals(com.example.data.SnackbarActionType.RETRY_GENERATION, rateErr.action)

    val safetyErr = com.example.data.UserFriendlyErrorMapper.fromHttpError(
      providerName = "OpenAI",
      statusCode = 400,
      rawDetail = "Rejected by content_policy safety system",
    )
    assertTrue(safetyErr.message.contains("safety filter", ignoreCase = true))

    val modelErr = com.example.data.UserFriendlyErrorMapper.fromHttpError(
      providerName = "xAI",
      statusCode = 404,
      rawDetail = "model_not_found",
    )
    assertEquals(com.example.data.SnackbarActionType.OPEN_AI_SETTINGS, modelErr.action)

    val offlineErr = com.example.data.UserFriendlyErrorMapper.fromThrowable(
      java.net.UnknownHostException("generativelanguage.googleapis.com"),
    )
    assertTrue(offlineErr.message.contains("No internet", ignoreCase = true))

    val timeoutErr = com.example.data.UserFriendlyErrorMapper.fromThrowable(
      java.net.SocketTimeoutException("Read timed out"),
    )
    assertTrue(timeoutErr.message.contains("timed out", ignoreCase = true))

    val spaceErr = com.example.data.UserFriendlyErrorMapper.fromThrowable(
      java.io.IOException("write failed: ENOSPC (No space left on device)"),
    )
    assertTrue(spaceErr.message.contains("storage space", ignoreCase = true))

    val rawJsonFallback = com.example.data.UserFriendlyErrorMapper.fromMessage(
      rawMessage = """{"error":{"code":500,"message":"Internal stacktrace at com.foo.Bar"}}""",
      fallback = "Something went wrong. Please try again.",
    )
    assertEquals("Something went wrong. Please try again.", rawJsonFallback.message)
  }

  @Test
  fun `processPreviewBitmap and downscaleForPreview preserve 2K wallpaper dimensions`() {
    val src = android.graphics.Bitmap.createBitmap(1440, 2560, android.graphics.Bitmap.Config.ARGB_8888)
    val previewBase = com.example.data.WallpaperEditRenderer.downscaleForPreview(src)
    assertEquals(1440, previewBase.width)
    assertEquals(2560, previewBase.height)

    val edited = com.example.data.WallpaperEditRenderer.processPreviewBitmap(
      previewBase,
      com.example.data.WallpaperEditParams(oledBlackBoost = 0.2f, sharpness = 0.4f),
    )
    assertEquals(1440, edited.width)
    assertEquals(2560, edited.height)
    edited.recycle()
    src.recycle()
  }

  @Test
  fun `custom AI key profile serialization and selection`() = runBlocking {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val repo = com.example.data.AiProviderPreferencesRepository(context)

    val key1 = com.example.data.CustomAiKey(
      name = "Together FLUX",
      baseUrl = "https://api.together.xyz/v1",
      apiKey = "together-secret-123",
      selectedModel = "black-forest-labs/FLUX.1-schnell",
    )
    val key2 = com.example.data.CustomAiKey(
      name = "Local vLLM",
      baseUrl = "https://my-local-vllm.internal/v1",
      apiKey = "vllm-secret-456",
      selectedModel = "meta-llama/Llama-3.2-Vision",
    )

    val config = com.example.data.AiProviderConfig(
      activeProvider = com.example.data.AiProviderType.CUSTOM_BYOK,
      customKeys = listOf(key1, key2),
      activeCustomKeyId = key2.id,
    )

    repo.saveConfig(config)

    val loaded = repo.getConfig()
    assertEquals(com.example.data.AiProviderType.CUSTOM_BYOK, loaded.activeProvider)
    assertEquals(2, loaded.customKeys.size)
    assertEquals(key2.id, loaded.activeCustomKeyId)
    assertEquals("Local vLLM", loaded.activeCustomKey?.name)
    assertEquals("https://my-local-vllm.internal/v1", loaded.customBaseUrl)
    assertEquals("vllm-secret-456", loaded.customApiKey)
    assertEquals("meta-llama/Llama-3.2-Vision", loaded.customModel)
    assertTrue(loaded.hasKeyFor(com.example.data.AiProviderType.CUSTOM_BYOK))
  }
}
