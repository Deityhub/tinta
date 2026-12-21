package com.example.ai

import android.graphics.Bitmap
import android.util.Log
import com.example.data.AiProviderConfig
import com.example.data.AiProviderType
import com.example.data.WallpaperAspect
import com.example.data.WallpaperResolution
import com.example.data.WallpaperStyle
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.AspectRatio
import com.google.firebase.ai.type.ImageConfig
import com.google.firebase.ai.type.ImagePart
import com.google.firebase.ai.type.ImageSize
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.ResponseModality
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout

private const val TAG = "WallpaperAiRepository"
private const val IMAGE_TIMEOUT_MS = 60_000L
private const val PRIMARY_TEXT_TIMEOUT_MS = 25_000L
private const val FALLBACK_TEXT_TIMEOUT_MS = 35_000L
private const val PROMPT_SYSTEM_INSTRUCTION =
    "You are a world-class mobile wallpaper art director. Rewrite the user's idea into " +
        "one concise, vivid image-generation prompt (under 55 words). Describe lighting, " +
        "material texture, color palette, depth, and clean composition suited for phone " +
        "icons and lock screen clocks. Never include text, watermarks, or quotes."

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded",
)

sealed interface ImageGenerationResult {
    data class Success(val bitmap: Bitmap) : ImageGenerationResult
    data class Error(val message: String) : ImageGenerationResult
}

sealed interface PromptEnhanceResult {
    data class Success(val enhancedPrompt: String) : PromptEnhanceResult
    data class Error(val message: String) : PromptEnhanceResult
}

class WallpaperAiRepository(
    private val byokClient: ByokImageClient = ByokImageClient(),
) {
    private val promptSystemContent = content { text(PROMPT_SYSTEM_INSTRUCTION) }

    private val primaryPromptModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-4-hydrogen",
            generationConfig = generationConfig {
                maxOutputTokens = 1024
                thinkingConfig = thinkingConfig {
                    thinkingLevel = ThinkingLevel.LOW
                }
            },
            systemInstruction = promptSystemContent,
        )
    }

    private val fallbackPromptModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = generationConfig {
                maxOutputTokens = 1024
                thinkingConfig = thinkingConfig {
                    thinkingLevel = ThinkingLevel.MINIMAL
                }
            },
            systemInstruction = promptSystemContent,
        )
    }

    private fun createImageModel(
        aspect: WallpaperAspect,
        resolution: WallpaperResolution,
    ): GenerativeModel {
        val ratio = when (aspect) {
            WallpaperAspect.PORTRAIT_9_16 -> AspectRatio.PORTRAIT_9x16
            WallpaperAspect.PORTRAIT_3_4 -> AspectRatio.PORTRAIT_3x4
            WallpaperAspect.SQUARE_1_1 -> AspectRatio.SQUARE_1x1
            WallpaperAspect.LANDSCAPE_16_9 -> AspectRatio.LANDSCAPE_16x9
        }
        val size = when (resolution) {
            WallpaperResolution.RES_1K -> ImageSize.SIZE_1K
            WallpaperResolution.RES_2K -> ImageSize.SIZE_2K
            WallpaperResolution.RES_4K -> ImageSize.SIZE_4K
        }
        return Firebase.ai.generativeModel(
            modelName = "gemini-nano-banana-2.1",
            generationConfig = generationConfig {
                responseModalities = listOf(ResponseModality.IMAGE)
                imageConfig = ImageConfig.builder()
                    .setAspectRatio(ratio)
                    .setImageSize(size)
                    .build()
            },
        )
    }

    suspend fun generateWallpaper(
        config: AiProviderConfig,
        userPrompt: String,
        style: WallpaperStyle,
        aspect: WallpaperAspect,
        resolution: WallpaperResolution,
        negativePrompt: String = "",
    ): ImageGenerationResult {
        val composedPrompt = buildString {
            append(userPrompt.trim())
            if (style != WallpaperStyle.ALL && style.promptSuffix.isNotBlank()) {
                append(", ")
                append(style.promptSuffix)
            } else {
                append(", ultra high-fidelity phone wallpaper, crisp detail, balanced negative space, zero text")
            }
            val neg = negativePrompt.trim()
            if (neg.isNotEmpty()) {
                append(". Strictly avoid: ")
                append(neg)
            }
        }

        return when (config.activeProvider) {
            AiProviderType.FIREBASE_AI_LOGIC -> generateWithFirebase(composedPrompt, aspect, resolution)
            AiProviderType.GEMINI_BYOK -> byokClient.generateWithGemini(
                apiKey = config.geminiApiKey,
                model = config.geminiModel,
                prompt = composedPrompt,
                aspect = aspect,
                sourceBitmap = null,
            )
            AiProviderType.OPENAI_BYOK -> byokClient.generateWithOpenAiCompatible(
                baseUrl = "https://api.openai.com/v1",
                apiKey = config.openAiApiKey,
                model = config.openAiModel,
                prompt = composedPrompt,
                aspect = aspect,
                sourceBitmap = null,
                isOfficialOpenAi = true,
            )
            AiProviderType.CUSTOM_BYOK -> byokClient.generateWithOpenAiCompatible(
                baseUrl = config.customBaseUrl,
                apiKey = config.customApiKey,
                model = config.customModel,
                prompt = composedPrompt,
                aspect = aspect,
                sourceBitmap = null,
                isOfficialOpenAi = false,
            )
        }
    }

    suspend fun remixWallpaper(
        config: AiProviderConfig,
        sourceBitmap: Bitmap,
        instruction: String,
        aspect: WallpaperAspect,
        resolution: WallpaperResolution,
        negativePrompt: String = "",
    ): ImageGenerationResult {
        val cleanInstruction = buildString {
            append(instruction.trim())
            val neg = negativePrompt.trim()
            if (neg.isNotEmpty()) {
                append(". Strictly avoid: ")
                append(neg)
            }
        }
        return when (config.activeProvider) {
            AiProviderType.FIREBASE_AI_LOGIC -> remixWithFirebase(
                sourceBitmap = sourceBitmap,
                instruction = cleanInstruction,
                aspect = aspect,
                resolution = resolution,
            )
            AiProviderType.GEMINI_BYOK -> byokClient.generateWithGemini(
                apiKey = config.geminiApiKey,
                model = config.geminiModel,
                prompt = cleanInstruction,
                aspect = aspect,
                sourceBitmap = sourceBitmap,
            )
            AiProviderType.OPENAI_BYOK -> byokClient.generateWithOpenAiCompatible(
                baseUrl = "https://api.openai.com/v1",
                apiKey = config.openAiApiKey,
                model = config.openAiModel,
                prompt = cleanInstruction,
                aspect = aspect,
                sourceBitmap = sourceBitmap,
                isOfficialOpenAi = true,
            )
            AiProviderType.CUSTOM_BYOK -> byokClient.generateWithOpenAiCompatible(
                baseUrl = config.customBaseUrl,
                apiKey = config.customApiKey,
                model = config.customModel,
                prompt = cleanInstruction,
                aspect = aspect,
                sourceBitmap = sourceBitmap,
                isOfficialOpenAi = false,
            )
        }
    }

    private suspend fun generateWithFirebase(
        prompt: String,
        aspect: WallpaperAspect,
        resolution: WallpaperResolution,
    ): ImageGenerationResult {
        return try {
            val model = createImageModel(aspect, resolution)
            val bitmap = withTimeout(IMAGE_TIMEOUT_MS) {
                val response = model.generateContent(prompt)
                response.candidates.firstOrNull()
                    ?.content?.parts
                    ?.filterIsInstance<ImagePart>()
                    ?.firstOrNull()
                    ?.image
            }
            if (bitmap != null) {
                ImageGenerationResult.Success(bitmap)
            } else {
                ImageGenerationResult.Error("No image was returned by the model. Try adjusting your prompt.")
            }
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Image generation timed out after ${IMAGE_TIMEOUT_MS}ms", e)
            ImageGenerationResult.Error("Generation timed out after 60 seconds. Please try again.")
        } catch (e: QuotaExceededException) {
            Log.e(TAG, "Image generation quota exceeded", e)
            ImageGenerationResult.Error(
                "Quota reached on Firebase AI Logic (Blaze plan required for images). Tap AI Settings to add your own API key.",
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Image generation failed", e)
            ImageGenerationResult.Error(e.localizedMessage ?: "Image generation failed.")
        }
    }

    private suspend fun remixWithFirebase(
        sourceBitmap: Bitmap,
        instruction: String,
        aspect: WallpaperAspect,
        resolution: WallpaperResolution,
    ): ImageGenerationResult {
        return try {
            val model = createImageModel(aspect, resolution)
            val promptContent = content {
                image(sourceBitmap)
                text(instruction)
            }
            val bitmap = withTimeout(IMAGE_TIMEOUT_MS) {
                val response = model.generateContent(promptContent)
                response.candidates.firstOrNull()
                    ?.content?.parts
                    ?.filterIsInstance<ImagePart>()
                    ?.firstOrNull()
                    ?.image
            }
            if (bitmap != null) {
                ImageGenerationResult.Success(bitmap)
            } else {
                ImageGenerationResult.Error("No edited image was returned. Try a different remix instruction.")
            }
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Image remix timed out after ${IMAGE_TIMEOUT_MS}ms", e)
            ImageGenerationResult.Error("Remix timed out after 60 seconds. Please try again.")
        } catch (e: QuotaExceededException) {
            Log.e(TAG, "Image remix quota exceeded", e)
            ImageGenerationResult.Error(
                "Quota reached on Firebase AI Logic (Blaze plan required for images). Tap AI Settings to add your own API key.",
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Image remix failed", e)
            ImageGenerationResult.Error(e.localizedMessage ?: "Image remix failed.")
        }
    }

    suspend fun enhancePrompt(
        config: AiProviderConfig,
        draft: String,
        style: WallpaperStyle,
        onStreamDelta: (String) -> Unit = {},
    ): PromptEnhanceResult {
        val request = if (draft.isBlank()) {
            "Create one original high-fidelity wallpaper concept in the style of ${style.displayName.takeIf { style != WallpaperStyle.ALL } ?: "minimalist luxury"}."
        } else {
            val styleHint = if (style != WallpaperStyle.ALL) " Style: ${style.displayName}." else ""
            "Refine this wallpaper idea:$styleHint\n$draft"
        }

        return when (config.activeProvider) {
            AiProviderType.FIREBASE_AI_LOGIC -> enhanceWithFirebase(request, onStreamDelta)
            AiProviderType.GEMINI_BYOK -> byokClient.enhancePromptWithGemini(
                apiKey = config.geminiApiKey,
                systemInstruction = PROMPT_SYSTEM_INSTRUCTION,
                userRequest = request,
            )
            AiProviderType.OPENAI_BYOK -> byokClient.enhancePromptWithOpenAi(
                baseUrl = "https://api.openai.com/v1",
                apiKey = config.openAiApiKey,
                model = "gpt-4o-mini",
                systemInstruction = PROMPT_SYSTEM_INSTRUCTION,
                userRequest = request,
            )
            AiProviderType.CUSTOM_BYOK -> enhanceWithFirebase(request, onStreamDelta)
        }
    }

    private suspend fun enhanceWithFirebase(
        request: String,
        onStreamDelta: (String) -> Unit,
    ): PromptEnhanceResult {
        return try {
            val enhanced = runTextWithFallback { model ->
                val buffer = StringBuilder()
                model.generateContentStream(request).collect { chunk ->
                    val delta = chunk.text
                    if (!delta.isNullOrEmpty()) {
                        buffer.append(delta)
                        onStreamDelta(buffer.toString())
                    }
                }
                buffer.toString().trim()
            }
            if (enhanced.isNotBlank()) {
                PromptEnhanceResult.Success(enhanced)
            } else {
                PromptEnhanceResult.Error("Could not refine prompt. Please try again.")
            }
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Prompt enhancement timed out after fallback attempt", e)
            PromptEnhanceResult.Error("Prompt refinement timed out. Please try again.")
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Prompt enhancement failed", e)
            PromptEnhanceResult.Error(e.localizedMessage ?: "Prompt refinement failed.")
        }
    }

    private suspend fun <T> runTextWithFallback(
        block: suspend (GenerativeModel) -> T,
    ): T {
        try {
            return withTimeout(PRIMARY_TEXT_TIMEOUT_MS) { block(primaryPromptModel) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary prompt model timed out; falling back", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) {
                throw e
            }
            Log.w(TAG, "Primary prompt model hit transient error; falling back", e)
        }
        return withTimeout(FALLBACK_TEXT_TIMEOUT_MS) { block(fallbackPromptModel) }
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) return true
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { phrase -> phrase in message }
        }
        return false
    }
}
