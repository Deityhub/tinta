package com.example.ai

import android.graphics.Bitmap
import com.example.data.AiProviderConfig
import com.example.data.AiProviderType
import com.example.data.SnackbarActionType
import com.example.data.WallpaperAspect
import com.example.data.WallpaperResolution
import com.example.data.WallpaperStyle

private const val PROMPT_SYSTEM_INSTRUCTION =
    "You are a world-class mobile wallpaper art director. Rewrite the user's idea into " +
        "one concise, vivid image-generation prompt (under 55 words). Describe lighting, " +
        "material texture, color palette, depth, and clean composition suited for phone " +
        "icons and lock screen clocks. Never include text, watermarks, or quotes."

sealed interface ImageGenerationResult {
    data class Success(val bitmap: Bitmap) : ImageGenerationResult
    data class Error(
        val message: String,
        val actionLabel: String? = null,
        val action: SnackbarActionType? = null,
    ) : ImageGenerationResult
}

sealed interface PromptEnhanceResult {
    data class Success(val enhancedPrompt: String) : PromptEnhanceResult
    data class Error(
        val message: String,
        val actionLabel: String? = null,
        val action: SnackbarActionType? = null,
    ) : PromptEnhanceResult
}

data class RemoteModelOption(
    val id: String,
    val displayName: String,
    val badge: String = "",
    val isRecommendedImageModel: Boolean = false,
)

sealed interface ConnectionTestResult {
    data class Success(
        val message: String,
        val models: List<RemoteModelOption>,
    ) : ConnectionTestResult

    data class Error(
        val message: String,
        val actionLabel: String? = null,
        val action: SnackbarActionType? = null,
    ) : ConnectionTestResult
}

/**
 * Pure BYOK wallpaper AI repository. Every request uses the end user's own
 * API key and chosen provider — no shared backend or Firebase project.
 */
class WallpaperAiRepository(
    private val byokClient: ByokImageClient = ByokImageClient(),
) {
    suspend fun testAndFetchModels(
        provider: AiProviderType,
        apiKey: String,
        customBaseUrl: String = "",
    ): ConnectionTestResult = byokClient.testAndFetchModels(
        provider = provider,
        apiKey = apiKey,
        customBaseUrl = customBaseUrl,
    )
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
            AiProviderType.TOGETHER_BYOK -> byokClient.generateWithTogether(
                apiKey = config.togetherApiKey,
                model = config.togetherModel,
                prompt = composedPrompt,
                aspect = aspect,
                sourceBitmap = null,
            )
            AiProviderType.XAI_BYOK -> byokClient.generateWithXai(
                apiKey = config.xAiApiKey,
                model = config.xAiModel,
                prompt = composedPrompt,
                aspect = aspect,
                resolution = resolution,
                sourceBitmap = null,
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
            AiProviderType.TOGETHER_BYOK -> byokClient.generateWithTogether(
                apiKey = config.togetherApiKey,
                model = config.togetherModel,
                prompt = cleanInstruction,
                aspect = aspect,
                sourceBitmap = sourceBitmap,
            )
            AiProviderType.XAI_BYOK -> byokClient.generateWithXai(
                apiKey = config.xAiApiKey,
                model = config.xAiModel,
                prompt = cleanInstruction,
                aspect = aspect,
                resolution = resolution,
                sourceBitmap = sourceBitmap,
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

    suspend fun enhancePrompt(
        config: AiProviderConfig,
        draft: String,
        style: WallpaperStyle,
        @Suppress("UNUSED_PARAMETER") onStreamDelta: (String) -> Unit = {},
    ): PromptEnhanceResult {
        val request = if (draft.isBlank()) {
            "Create one original high-fidelity wallpaper concept in the style of ${style.displayName.takeIf { style != WallpaperStyle.ALL } ?: "minimalist luxury"}."
        } else {
            val styleHint = if (style != WallpaperStyle.ALL) " Style: ${style.displayName}." else ""
            "Refine this wallpaper idea:$styleHint\n$draft"
        }

        val promptProvider = config.resolvedPromptProvider
        if (!config.hasKeyFor(promptProvider)) {
            val message = if (promptProvider == AiProviderType.CUSTOM_BYOK) {
                "Enter your Custom Endpoint HTTPS base URL and API key in AI Settings to refine prompts."
            } else {
                "Add your ${promptProvider.displayName} API key in AI Settings to refine prompts."
            }
            return PromptEnhanceResult.Error(
                message = message,
                actionLabel = "Settings",
                action = SnackbarActionType.OPEN_AI_SETTINGS,
            )
        }

        return when (promptProvider) {
            AiProviderType.GEMINI_BYOK -> byokClient.enhancePromptWithGemini(
                apiKey = config.geminiApiKey,
                systemInstruction = PROMPT_SYSTEM_INSTRUCTION,
                userRequest = request,
                model = config.textModelFor(promptProvider),
            )
            AiProviderType.OPENAI_BYOK -> byokClient.enhancePromptWithOpenAi(
                baseUrl = "https://api.openai.com/v1",
                apiKey = config.openAiApiKey,
                model = config.textModelFor(promptProvider),
                systemInstruction = PROMPT_SYSTEM_INSTRUCTION,
                userRequest = request,
                providerName = "OpenAI",
            )
            AiProviderType.TOGETHER_BYOK -> byokClient.enhancePromptWithOpenAi(
                baseUrl = "https://api.together.xyz/v1",
                apiKey = config.togetherApiKey,
                model = config.textModelFor(promptProvider),
                systemInstruction = PROMPT_SYSTEM_INSTRUCTION,
                userRequest = request,
                providerName = "Together AI",
            )
            AiProviderType.XAI_BYOK -> byokClient.enhancePromptWithOpenAi(
                baseUrl = "https://api.x.ai/v1",
                apiKey = config.xAiApiKey,
                model = config.textModelFor(promptProvider),
                systemInstruction = PROMPT_SYSTEM_INSTRUCTION,
                userRequest = request,
                providerName = "xAI",
            )
            AiProviderType.CUSTOM_BYOK -> byokClient.enhancePromptWithOpenAi(
                baseUrl = config.customBaseUrl,
                apiKey = config.customApiKey,
                model = config.textModelFor(promptProvider),
                systemInstruction = PROMPT_SYSTEM_INSTRUCTION,
                userRequest = request,
                providerName = "Custom endpoint",
            )
        }
    }
}
