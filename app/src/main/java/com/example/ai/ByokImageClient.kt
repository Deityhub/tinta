package com.example.ai

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.Base64
import android.util.Log
import androidx.core.graphics.scale
import com.example.data.AiProviderConfig
import com.example.data.AiProviderType
import com.example.data.ErrorContext
import com.example.data.SnackbarActionType
import com.example.data.UserFriendlyErrorMapper
import com.example.data.WallpaperAspect
import com.example.data.WallpaperResolution
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.util.concurrent.TimeUnit

private const val TAG = "ByokImageClient"
private val JSON_MEDIA_TYPE = "application/json; charset=utf-8".toMediaType()
private val PNG_MEDIA_TYPE = "image/png".toMediaType()

/**
 * Handles direct BYOK REST calls for user-supplied Gemini, OpenAI, Together AI (FLUX),
 * xAI (Grok), and custom OpenAI-compatible image generation / editing endpoints.
 */
class ByokImageClient {
    private val httpClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(25, TimeUnit.SECONDS)
        .readTimeout(90, TimeUnit.SECONDS)
        .writeTimeout(45, TimeUnit.SECONDS)
        .build()

    suspend fun generateWithGemini(
        apiKey: String,
        model: String,
        prompt: String,
        aspect: WallpaperAspect,
        sourceBitmap: Bitmap? = null,
    ): ImageGenerationResult = withContext(Dispatchers.IO) {
        try {
            if (apiKey.isBlank()) {
                return@withContext ImageGenerationResult.Error(
                    message = "Add your Gemini API key in AI Settings to continue.",
                    actionLabel = "Settings",
                    action = SnackbarActionType.OPEN_AI_SETTINGS,
                )
            }
            val safeModel = model.trim().ifBlank { AiProviderType.GEMINI_BYOK.defaultImageModel }

            if (safeModel.startsWith("imagen", ignoreCase = true)) {
                if (sourceBitmap != null) {
                    return@withContext ImageGenerationResult.Error(
                        message = "Photo remix needs a Gemini image model like gemini-2.5-flash-image.",
                        actionLabel = "Settings",
                        action = SnackbarActionType.OPEN_AI_SETTINGS,
                    )
                }
                val predictEndpoint = "https://generativelanguage.googleapis.com/v1beta/models/$safeModel:predict"
                val body = JSONObject()
                    .put("instances", JSONArray().put(JSONObject().put("prompt", prompt)))
                    .put(
                        "parameters",
                        JSONObject()
                            .put("sampleCount", 1)
                            .put("aspectRatio", aspect.apiRatio),
                    )
                val request = Request.Builder()
                    .url(predictEndpoint)
                    .addHeader("x-goog-api-key", apiKey.trim())
                    .post(body.toString().toRequestBody(JSON_MEDIA_TYPE))
                    .build()
                httpClient.newCall(request).execute().use { response ->
                    val rawBody = response.body?.string().orEmpty()
                    if (!response.isSuccessful) {
                        val errorDetail = extractApiErrorMessage(rawBody)
                        Log.w(TAG, "Imagen HTTP ${response.code}: $errorDetail")
                        val friendly = UserFriendlyErrorMapper.fromHttpError(
                            providerName = "Gemini",
                            statusCode = response.code,
                            rawDetail = errorDetail,
                            context = ErrorContext.IMAGE_GENERATION,
                        )
                        return@withContext ImageGenerationResult.Error(
                            message = friendly.message,
                            actionLabel = friendly.actionLabel,
                            action = friendly.action,
                        )
                    }
                    val bitmap = parseImagenPredictResponse(rawBody)
                        ?: return@withContext ImageGenerationResult.Error(
                            message = "This model didn't return an image. Try another prompt or model.",
                            actionLabel = "Settings",
                            action = SnackbarActionType.OPEN_AI_SETTINGS,
                        )
                    return@withContext ImageGenerationResult.Success(bitmap)
                }
            }

            val endpoint = "https://generativelanguage.googleapis.com/v1beta/models/$safeModel:generateContent"

            val partsArray = JSONArray()
            if (sourceBitmap != null) {
                val base64Image = encodeBitmapToBase64Jpeg(sourceBitmap)
                partsArray.put(
                    JSONObject().put(
                        "inline_data",
                        JSONObject()
                            .put("mime_type", "image/jpeg")
                            .put("data", base64Image),
                    ),
                )
            }
            val aspectHint = "Compose for a ${aspect.apiRatio} aspect ratio wallpaper."
            partsArray.put(JSONObject().put("text", "$prompt $aspectHint"))

            val bodyJson = JSONObject()
                .put("contents", JSONArray().put(JSONObject().put("parts", partsArray)))
                .put(
                    "generationConfig",
                    JSONObject().put("responseModalities", JSONArray().put("IMAGE")),
                )

            val request = Request.Builder()
                .url(endpoint)
                .addHeader("x-goog-api-key", apiKey.trim())
                .post(bodyJson.toString().toRequestBody(JSON_MEDIA_TYPE))
                .build()

            val errCtx = if (sourceBitmap != null) ErrorContext.PHOTO_REMIX else ErrorContext.IMAGE_GENERATION
            httpClient.newCall(request).execute().use { response ->
                val rawBody = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    val errorDetail = extractApiErrorMessage(rawBody)
                    Log.w(TAG, "Gemini HTTP ${response.code}: $errorDetail")
                    val friendly = UserFriendlyErrorMapper.fromHttpError(
                        providerName = "Gemini",
                        statusCode = response.code,
                        rawDetail = errorDetail,
                        context = errCtx,
                    )
                    return@withContext ImageGenerationResult.Error(
                        message = friendly.message,
                        actionLabel = friendly.actionLabel,
                        action = friendly.action,
                    )
                }
                val bitmap = parseGeminiInlineImage(rawBody)
                    ?: return@withContext ImageGenerationResult.Error(
                        message = "This model couldn't return an image. Pick an image model in AI Settings.",
                        actionLabel = "Settings",
                        action = SnackbarActionType.OPEN_AI_SETTINGS,
                    )
                ImageGenerationResult.Success(bitmap)
            }
        } catch (e: OutOfMemoryError) {
            Log.e(TAG, "OOM during BYOK Gemini generation", e)
            val friendly = UserFriendlyErrorMapper.fromThrowable(e, "Gemini")
            ImageGenerationResult.Error(friendly.message, friendly.actionLabel, friendly.action)
        } catch (e: Exception) {
            Log.e(TAG, "BYOK Gemini generation failed", e)
            val friendly = UserFriendlyErrorMapper.fromThrowable(
                throwable = e,
                providerName = "Gemini",
                context = if (sourceBitmap != null) ErrorContext.PHOTO_REMIX else ErrorContext.IMAGE_GENERATION,
                fallback = "Couldn't generate wallpaper with Gemini. Please try again.",
            )
            ImageGenerationResult.Error(friendly.message, friendly.actionLabel, friendly.action)
        }
    }

    suspend fun testAndFetchModels(
        provider: AiProviderType,
        apiKey: String,
        customBaseUrl: String = "",
    ): ConnectionTestResult = withContext(Dispatchers.IO) {
        try {
            val cleanKey = apiKey.trim()
            if (cleanKey.isBlank()) {
                return@withContext ConnectionTestResult.Error("Enter an API key first to test and fetch models.")
            }
            when (provider) {
                AiProviderType.GEMINI_BYOK -> {
                    val request = Request.Builder()
                        .url("https://generativelanguage.googleapis.com/v1beta/models?pageSize=100")
                        .addHeader("x-goog-api-key", cleanKey)
                        .get()
                        .build()
                    executeModelsRequest(provider, request, "Gemini API")
                }
                AiProviderType.OPENAI_BYOK -> {
                    val request = Request.Builder()
                        .url("https://api.openai.com/v1/models")
                        .addHeader("Authorization", "Bearer $cleanKey")
                        .get()
                        .build()
                    executeModelsRequest(provider, request, "OpenAI")
                }
                AiProviderType.TOGETHER_BYOK -> {
                    val request = Request.Builder()
                        .url("https://api.together.ai/v1/models")
                        .addHeader("Authorization", "Bearer $cleanKey")
                        .get()
                        .build()
                    executeModelsRequest(provider, request, "Together AI")
                }
                AiProviderType.XAI_BYOK -> {
                    val imgRequest = Request.Builder()
                        .url("https://api.x.ai/v1/image-generation-models")
                        .addHeader("Authorization", "Bearer $cleanKey")
                        .get()
                        .build()
                    httpClient.newCall(imgRequest).execute().use { resp ->
                        val raw = resp.body?.string().orEmpty()
                        if (resp.isSuccessful) {
                            val parsed = parseProviderModelsResponse(provider, raw)
                            if (parsed.isNotEmpty()) {
                                return@withContext ConnectionTestResult.Success(
                                    message = "xAI key verified · ${parsed.size} model${if (parsed.size == 1) "" else "s"} ready",
                                    models = parsed,
                                )
                            }
                        } else if (resp.code == 401 || resp.code == 403) {
                            val detail = extractApiErrorMessage(raw)
                            Log.w(TAG, "xAI key check HTTP ${resp.code}: $detail")
                            val friendly = UserFriendlyErrorMapper.fromHttpError(
                                providerName = "xAI",
                                statusCode = resp.code,
                                rawDetail = detail,
                                context = ErrorContext.MODEL_CHECK,
                            )
                            return@withContext ConnectionTestResult.Error(
                                message = friendly.message,
                                actionLabel = friendly.actionLabel,
                                action = friendly.action,
                            )
                        }
                    }
                    val fallbackRequest = Request.Builder()
                        .url("https://api.x.ai/v1/models")
                        .addHeader("Authorization", "Bearer $cleanKey")
                        .get()
                        .build()
                    executeModelsRequest(provider, fallbackRequest, "xAI")
                }
                AiProviderType.CUSTOM_BYOK -> {
                    val cleanBase = customBaseUrl.trim().trimEnd('/')
                    if (!cleanBase.startsWith("https://")) {
                        return@withContext ConnectionTestResult.Error(
                            "Enter a valid https:// base URL before testing.",
                        )
                    }
                    val request = Request.Builder()
                        .url("$cleanBase/models")
                        .addHeader("Authorization", "Bearer $cleanKey")
                        .get()
                        .build()
                    executeModelsRequest(provider, request, "Custom endpoint")
                }
            }
        } catch (e: Exception) {
            Log.e(TAG, "Connection test failed for $provider", e)
            val friendly = UserFriendlyErrorMapper.fromThrowable(
                throwable = e,
                providerName = provider.displayName,
                context = ErrorContext.MODEL_CHECK,
                fallback = "Couldn't reach ${provider.displayName}. Check your connection and try again.",
            )
            ConnectionTestResult.Error(friendly.message, friendly.actionLabel, friendly.action)
        }
    }

    private fun executeModelsRequest(
        provider: AiProviderType,
        request: Request,
        providerLabel: String,
    ): ConnectionTestResult {
        httpClient.newCall(request).execute().use { response ->
            val rawBody = response.body?.string().orEmpty()
            if (!response.isSuccessful) {
                val detail = extractApiErrorMessage(rawBody)
                Log.w(TAG, "$providerLabel models HTTP ${response.code}: $detail")
                val friendly = UserFriendlyErrorMapper.fromHttpError(
                    providerName = providerLabel,
                    statusCode = response.code,
                    rawDetail = detail,
                    context = ErrorContext.MODEL_CHECK,
                )
                return ConnectionTestResult.Error(
                    message = friendly.message,
                    actionLabel = friendly.actionLabel,
                    action = friendly.action,
                )
            }
            val models = parseProviderModelsResponse(provider, rawBody)
            if (models.isEmpty()) {
                return ConnectionTestResult.Success(
                    message = "$providerLabel key verified, but no models were listed.",
                    models = emptyList(),
                )
            }
            val imageCount = models.count { it.isRecommendedImageModel }
            val summary = if (imageCount > 0) {
                "$providerLabel key verified · $imageCount image model${if (imageCount == 1) "" else "s"} (${models.size} total)"
            } else {
                "$providerLabel key verified · ${models.size} models fetched"
            }
            return ConnectionTestResult.Success(
                message = summary,
                models = models,
            )
        }
    }

    suspend fun enhancePromptWithGemini(
        apiKey: String,
        systemInstruction: String,
        userRequest: String,
        model: String = AiProviderType.GEMINI_BYOK.defaultTextModel,
    ): PromptEnhanceResult = withContext(Dispatchers.IO) {
        try {
            if (apiKey.isBlank()) {
                return@withContext PromptEnhanceResult.Error(
                    message = "Add your Gemini API key in AI Settings to refine prompts.",
                    actionLabel = "Settings",
                    action = SnackbarActionType.OPEN_AI_SETTINGS,
                )
            }
            val safeModel = model.trim().ifBlank { AiProviderType.GEMINI_BYOK.defaultTextModel }
            val endpoint = "https://generativelanguage.googleapis.com/v1beta/models/$safeModel:generateContent"
            val bodyJson = JSONObject()
                .put(
                    "system_instruction",
                    JSONObject().put("parts", JSONArray().put(JSONObject().put("text", systemInstruction))),
                )
                .put(
                    "contents",
                    JSONArray().put(
                        JSONObject().put("parts", JSONArray().put(JSONObject().put("text", userRequest))),
                    ),
                )

            val request = Request.Builder()
                .url(endpoint)
                .addHeader("x-goog-api-key", apiKey.trim())
                .post(bodyJson.toString().toRequestBody(JSON_MEDIA_TYPE))
                .build()

            httpClient.newCall(request).execute().use { response ->
                val rawBody = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    val errorDetail = extractApiErrorMessage(rawBody)
                    Log.w(TAG, "Gemini prompt enhance HTTP ${response.code}: $errorDetail")
                    val friendly = UserFriendlyErrorMapper.fromHttpError(
                        providerName = "Gemini",
                        statusCode = response.code,
                        rawDetail = errorDetail,
                        context = ErrorContext.PROMPT_ENHANCE,
                    )
                    return@withContext PromptEnhanceResult.Error(
                        message = friendly.message,
                        actionLabel = friendly.actionLabel,
                        action = friendly.action,
                    )
                }
                val json = JSONObject(rawBody)
                val text = json.optJSONArray("candidates")
                    ?.optJSONObject(0)
                    ?.optJSONObject("content")
                    ?.optJSONArray("parts")
                    ?.optJSONObject(0)
                    ?.optString("text")
                    ?.trim()
                    .orEmpty()
                if (text.isBlank()) {
                    PromptEnhanceResult.Error("Couldn't refine your prompt right now. Please try again.")
                } else {
                    PromptEnhanceResult.Success(text)
                }
            }
        } catch (e: Exception) {
            Log.e(TAG, "BYOK Gemini prompt enhance failed", e)
            val friendly = UserFriendlyErrorMapper.fromThrowable(
                throwable = e,
                providerName = "Gemini",
                context = ErrorContext.PROMPT_ENHANCE,
                fallback = "Couldn't refine your prompt right now. Please try again.",
            )
            PromptEnhanceResult.Error(friendly.message, friendly.actionLabel, friendly.action)
        }
    }

    suspend fun generateWithTogether(
        apiKey: String,
        model: String,
        prompt: String,
        aspect: WallpaperAspect,
        sourceBitmap: Bitmap? = null,
    ): ImageGenerationResult = withContext(Dispatchers.IO) {
        try {
            if (apiKey.isBlank()) {
                return@withContext ImageGenerationResult.Error(
                    message = "Add your Together AI API key in AI Settings to continue.",
                    actionLabel = "Settings",
                    action = SnackbarActionType.OPEN_AI_SETTINGS,
                )
            }
            val safeModel = model.trim().ifBlank { AiProviderType.TOGETHER_BYOK.defaultImageModel }
            val (width, height) = when (aspect) {
                WallpaperAspect.PORTRAIT_9_16 -> 832 to 1472
                WallpaperAspect.PORTRAIT_3_4 -> 896 to 1152
                WallpaperAspect.SQUARE_1_1 -> 1024 to 1024
                WallpaperAspect.LANDSCAPE_16_9 -> 1472 to 832
            }
            val steps = if (safeModel.contains("schnell", ignoreCase = true)) 4 else 20
            val body = JSONObject()
                .put("model", safeModel)
                .put("prompt", prompt)
                .put("width", width)
                .put("height", height)
                .put("steps", steps)
                .put("n", 1)
                .put("response_format", "base64")
            if (sourceBitmap != null) {
                body.put(
                    "image_url",
                    "data:image/jpeg;base64,${encodeBitmapToBase64Jpeg(sourceBitmap)}",
                )
            }

            val request = Request.Builder()
                .url("https://api.together.ai/v1/images/generations")
                .addHeader("Authorization", "Bearer ${apiKey.trim()}")
                .post(body.toString().toRequestBody(JSON_MEDIA_TYPE))
                .build()

            httpClient.newCall(request).execute().use { response ->
                val rawBody = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    val errorDetail = extractApiErrorMessage(rawBody)
                    Log.w(TAG, "Together AI HTTP ${response.code}: $errorDetail")
                    if (sourceBitmap != null && response.code in listOf(400, 404, 405, 415, 422)) {
                        return@withContext ImageGenerationResult.Error(
                            message = "Together AI couldn't edit that photo with $safeModel. Pick a FLUX Kontext editing model in AI Settings or switch to Gemini/OpenAI.",
                            actionLabel = "Settings",
                            action = SnackbarActionType.OPEN_AI_SETTINGS,
                        )
                    }
                    val friendly = UserFriendlyErrorMapper.fromHttpError(
                        providerName = "Together AI",
                        statusCode = response.code,
                        rawDetail = errorDetail,
                        context = if (sourceBitmap != null) ErrorContext.PHOTO_REMIX else ErrorContext.IMAGE_GENERATION,
                    )
                    return@withContext ImageGenerationResult.Error(
                        message = friendly.message,
                        actionLabel = friendly.actionLabel,
                        action = friendly.action,
                    )
                }
                val bitmap = parseOpenAiImageResponse(rawBody)
                    ?: return@withContext ImageGenerationResult.Error(
                        message = "This model couldn't return an image. Pick an image model in AI Settings.",
                        actionLabel = "Settings",
                        action = SnackbarActionType.OPEN_AI_SETTINGS,
                    )
                ImageGenerationResult.Success(bitmap)
            }
        } catch (e: OutOfMemoryError) {
            Log.e(TAG, "OOM during BYOK Together AI generation", e)
            val friendly = UserFriendlyErrorMapper.fromThrowable(e, "Together AI")
            ImageGenerationResult.Error(friendly.message, friendly.actionLabel, friendly.action)
        } catch (e: Exception) {
            Log.e(TAG, "BYOK Together AI generation failed", e)
            val friendly = UserFriendlyErrorMapper.fromThrowable(
                throwable = e,
                providerName = "Together AI",
                context = if (sourceBitmap != null) ErrorContext.PHOTO_REMIX else ErrorContext.IMAGE_GENERATION,
                fallback = "Couldn't generate wallpaper with Together AI. Please try again.",
            )
            ImageGenerationResult.Error(friendly.message, friendly.actionLabel, friendly.action)
        }
    }

    suspend fun generateWithXai(
        apiKey: String,
        model: String,
        prompt: String,
        aspect: WallpaperAspect,
        resolution: WallpaperResolution,
        sourceBitmap: Bitmap? = null,
    ): ImageGenerationResult = withContext(Dispatchers.IO) {
        try {
            if (apiKey.isBlank()) {
                return@withContext ImageGenerationResult.Error(
                    message = "Add your xAI API key in AI Settings to continue.",
                    actionLabel = "Settings",
                    action = SnackbarActionType.OPEN_AI_SETTINGS,
                )
            }
            val safeModel = model.trim().ifBlank { AiProviderType.XAI_BYOK.defaultImageModel }
            val sizeLabel = if (resolution == WallpaperResolution.RES_1K) "1K" else "2K"
            val request = if (sourceBitmap != null) {
                val pngBytes = encodeBitmapToPngBytes(sourceBitmap)
                val multipart = MultipartBody.Builder()
                    .setType(MultipartBody.FORM)
                    .addFormDataPart("model", safeModel)
                    .addFormDataPart("prompt", prompt)
                    .addFormDataPart("image", "source.png", pngBytes.toRequestBody(PNG_MEDIA_TYPE))
                    .build()
                Request.Builder()
                    .url("https://api.x.ai/v1/images/edits")
                    .addHeader("Authorization", "Bearer ${apiKey.trim()}")
                    .post(multipart)
                    .build()
            } else {
                val body = JSONObject()
                    .put("model", safeModel)
                    .put("prompt", prompt)
                    .put("aspect_ratio", aspect.apiRatio)
                    .put("size", sizeLabel)
                    .put("n", 1)
                Request.Builder()
                    .url("https://api.x.ai/v1/images/generations")
                    .addHeader("Authorization", "Bearer ${apiKey.trim()}")
                    .post(body.toString().toRequestBody(JSON_MEDIA_TYPE))
                    .build()
            }

            httpClient.newCall(request).execute().use { response ->
                val rawBody = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    val errorDetail = extractApiErrorMessage(rawBody)
                    Log.w(TAG, "xAI HTTP ${response.code}: $errorDetail")
                    if (sourceBitmap != null && response.code in listOf(400, 404, 405, 415, 422)) {
                        return@withContext ImageGenerationResult.Error(
                            message = "xAI couldn't edit that photo with $safeModel. Pick an image-editing model in AI Settings or switch to Gemini/OpenAI.",
                            actionLabel = "Settings",
                            action = SnackbarActionType.OPEN_AI_SETTINGS,
                        )
                    }
                    val friendly = UserFriendlyErrorMapper.fromHttpError(
                        providerName = "xAI",
                        statusCode = response.code,
                        rawDetail = errorDetail,
                        context = if (sourceBitmap != null) ErrorContext.PHOTO_REMIX else ErrorContext.IMAGE_GENERATION,
                    )
                    return@withContext ImageGenerationResult.Error(
                        message = friendly.message,
                        actionLabel = friendly.actionLabel,
                        action = friendly.action,
                    )
                }
                val bitmap = parseOpenAiImageResponse(rawBody)
                    ?: return@withContext ImageGenerationResult.Error(
                        message = "This model couldn't return an image. Pick an image model in AI Settings.",
                        actionLabel = "Settings",
                        action = SnackbarActionType.OPEN_AI_SETTINGS,
                    )
                ImageGenerationResult.Success(bitmap)
            }
        } catch (e: OutOfMemoryError) {
            Log.e(TAG, "OOM during BYOK xAI generation", e)
            val friendly = UserFriendlyErrorMapper.fromThrowable(e, "xAI")
            ImageGenerationResult.Error(friendly.message, friendly.actionLabel, friendly.action)
        } catch (e: Exception) {
            Log.e(TAG, "BYOK xAI generation failed", e)
            val friendly = UserFriendlyErrorMapper.fromThrowable(
                throwable = e,
                providerName = "xAI",
                context = if (sourceBitmap != null) ErrorContext.PHOTO_REMIX else ErrorContext.IMAGE_GENERATION,
                fallback = "Couldn't generate wallpaper with xAI. Please try again.",
            )
            ImageGenerationResult.Error(friendly.message, friendly.actionLabel, friendly.action)
        }
    }

    suspend fun generateWithOpenAiCompatible(
        baseUrl: String,
        apiKey: String,
        model: String,
        prompt: String,
        aspect: WallpaperAspect,
        sourceBitmap: Bitmap? = null,
        isOfficialOpenAi: Boolean = false,
    ): ImageGenerationResult = withContext(Dispatchers.IO) {
        val providerLabel = if (isOfficialOpenAi) "OpenAI" else "Custom endpoint"
        try {
            val cleanBase = baseUrl.trim().trimEnd('/')
            if (!cleanBase.startsWith("https://")) {
                return@withContext ImageGenerationResult.Error(
                    message = "Enter a valid https:// base URL in AI Settings.",
                    actionLabel = "Settings",
                    action = SnackbarActionType.OPEN_AI_SETTINGS,
                )
            }
            if (apiKey.isBlank()) {
                return@withContext ImageGenerationResult.Error(
                    message = "Add your $providerLabel API key in AI Settings to continue.",
                    actionLabel = "Settings",
                    action = SnackbarActionType.OPEN_AI_SETTINGS,
                )
            }

            val size = when (aspect) {
                WallpaperAspect.PORTRAIT_9_16, WallpaperAspect.PORTRAIT_3_4 -> "1024x1536"
                WallpaperAspect.SQUARE_1_1 -> "1024x1024"
                WallpaperAspect.LANDSCAPE_16_9 -> "1536x1024"
            }

            val request = if (sourceBitmap != null) {
                val pngBytes = encodeBitmapToPngBytes(sourceBitmap)
                val multipart = MultipartBody.Builder()
                    .setType(MultipartBody.FORM)
                    .addFormDataPart("model", model.trim().ifBlank { "gpt-image-1" })
                    .addFormDataPart("prompt", prompt)
                    .addFormDataPart("size", size)
                    .addFormDataPart("image", "source.png", pngBytes.toRequestBody(PNG_MEDIA_TYPE))
                    .build()
                Request.Builder()
                    .url("$cleanBase/images/edits")
                    .addHeader("Authorization", "Bearer ${apiKey.trim()}")
                    .post(multipart)
                    .build()
            } else {
                val body = JSONObject()
                    .put("model", model.trim())
                    .put("prompt", prompt)
                    .put("n", 1)
                if (isOfficialOpenAi && model.startsWith("dall-e-3")) {
                    body.put(
                        "size",
                        when (aspect) {
                            WallpaperAspect.SQUARE_1_1 -> "1024x1024"
                            WallpaperAspect.LANDSCAPE_16_9 -> "1792x1024"
                            else -> "1024x1792"
                        },
                    )
                    body.put("response_format", "b64_json")
                } else {
                    body.put("size", size)
                }
                Request.Builder()
                    .url("$cleanBase/images/generations")
                    .addHeader("Authorization", "Bearer ${apiKey.trim()}")
                    .post(body.toString().toRequestBody(JSON_MEDIA_TYPE))
                    .build()
            }

            val errCtx = if (sourceBitmap != null) ErrorContext.PHOTO_REMIX else ErrorContext.IMAGE_GENERATION
            httpClient.newCall(request).execute().use { response ->
                val rawBody = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    val errorDetail = extractApiErrorMessage(rawBody)
                    Log.w(TAG, "$providerLabel HTTP ${response.code}: $errorDetail")
                    if (sourceBitmap != null && !isOfficialOpenAi && response.code in listOf(400, 404, 405, 415, 422)) {
                        return@withContext ImageGenerationResult.Error(
                            message = "Custom endpoint couldn't edit that photo. Use an OpenAI-compatible /images/edits server or switch to Gemini/OpenAI.",
                            actionLabel = "Settings",
                            action = SnackbarActionType.OPEN_AI_SETTINGS,
                        )
                    }
                    val friendly = UserFriendlyErrorMapper.fromHttpError(
                        providerName = providerLabel,
                        statusCode = response.code,
                        rawDetail = errorDetail,
                        context = errCtx,
                    )
                    return@withContext ImageGenerationResult.Error(
                        message = friendly.message,
                        actionLabel = friendly.actionLabel,
                        action = friendly.action,
                    )
                }
                val bitmap = parseOpenAiImageResponse(rawBody)
                    ?: return@withContext ImageGenerationResult.Error(
                        message = "This model couldn't return an image. Pick an image model in AI Settings.",
                        actionLabel = "Settings",
                        action = SnackbarActionType.OPEN_AI_SETTINGS,
                    )
                ImageGenerationResult.Success(bitmap)
            }
        } catch (e: OutOfMemoryError) {
            Log.e(TAG, "OOM during BYOK $providerLabel generation", e)
            val friendly = UserFriendlyErrorMapper.fromThrowable(e, providerLabel)
            ImageGenerationResult.Error(friendly.message, friendly.actionLabel, friendly.action)
        } catch (e: Exception) {
            Log.e(TAG, "BYOK $providerLabel generation failed", e)
            val friendly = UserFriendlyErrorMapper.fromThrowable(
                throwable = e,
                providerName = providerLabel,
                context = if (sourceBitmap != null) ErrorContext.PHOTO_REMIX else ErrorContext.IMAGE_GENERATION,
                fallback = "Couldn't generate wallpaper with $providerLabel. Please try again.",
            )
            ImageGenerationResult.Error(friendly.message, friendly.actionLabel, friendly.action)
        }
    }

    suspend fun enhancePromptWithOpenAi(
        baseUrl: String,
        apiKey: String,
        model: String,
        systemInstruction: String,
        userRequest: String,
        providerName: String = "OpenAI",
    ): PromptEnhanceResult = withContext(Dispatchers.IO) {
        try {
            val cleanBase = baseUrl.trim().trimEnd('/')
            if (!cleanBase.startsWith("https://")) {
                return@withContext PromptEnhanceResult.Error(
                    message = "Enter a valid https:// base URL in AI Settings.",
                    actionLabel = "Settings",
                    action = SnackbarActionType.OPEN_AI_SETTINGS,
                )
            }
            if (apiKey.isBlank()) {
                return@withContext PromptEnhanceResult.Error(
                    message = "Add your $providerName API key in AI Settings to refine prompts.",
                    actionLabel = "Settings",
                    action = SnackbarActionType.OPEN_AI_SETTINGS,
                )
            }
            val body = JSONObject()
                .put("model", model)
                .put(
                    "messages",
                    JSONArray()
                        .put(JSONObject().put("role", "system").put("content", systemInstruction))
                        .put(JSONObject().put("role", "user").put("content", userRequest)),
                )
            val request = Request.Builder()
                .url("$cleanBase/chat/completions")
                .addHeader("Authorization", "Bearer ${apiKey.trim()}")
                .post(body.toString().toRequestBody(JSON_MEDIA_TYPE))
                .build()

            httpClient.newCall(request).execute().use { response ->
                val rawBody = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    val errorDetail = extractApiErrorMessage(rawBody)
                    Log.w(TAG, "$providerName prompt enhance HTTP ${response.code}: $errorDetail")
                    val friendly = UserFriendlyErrorMapper.fromHttpError(
                        providerName = providerName,
                        statusCode = response.code,
                        rawDetail = errorDetail,
                        context = ErrorContext.PROMPT_ENHANCE,
                    )
                    return@withContext PromptEnhanceResult.Error(
                        message = friendly.message,
                        actionLabel = friendly.actionLabel,
                        action = friendly.action,
                    )
                }
                val text = JSONObject(rawBody)
                    .optJSONArray("choices")
                    ?.optJSONObject(0)
                    ?.optJSONObject("message")
                    ?.optString("content")
                    ?.trim()
                    .orEmpty()
                if (text.isBlank()) {
                    PromptEnhanceResult.Error("Couldn't refine your prompt right now. Please try again.")
                } else {
                    PromptEnhanceResult.Success(text)
                }
            }
        } catch (e: Exception) {
            Log.e(TAG, "BYOK $providerName prompt enhance failed", e)
            val friendly = UserFriendlyErrorMapper.fromThrowable(
                throwable = e,
                providerName = providerName,
                context = ErrorContext.PROMPT_ENHANCE,
                fallback = "Couldn't refine your prompt right now. Please try again.",
            )
            PromptEnhanceResult.Error(friendly.message, friendly.actionLabel, friendly.action)
        }
    }

    private fun parseGeminiInlineImage(rawJson: String): Bitmap? {
        val candidates = JSONObject(rawJson).optJSONArray("candidates") ?: return null
        for (i in 0 until candidates.length()) {
            val parts = candidates.optJSONObject(i)
                ?.optJSONObject("content")
                ?.optJSONArray("parts") ?: continue
            for (j in 0 until parts.length()) {
                val part = parts.optJSONObject(j) ?: continue
                val inlineData = part.optJSONObject("inlineData") ?: part.optJSONObject("inline_data")
                val b64 = inlineData?.optString("data")
                if (!b64.isNullOrBlank()) {
                    val bytes = Base64.decode(b64, Base64.DEFAULT)
                    val bitmap = BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
                    if (bitmap != null) return bitmap
                }
            }
        }
        return null
    }

    private fun parseOpenAiImageResponse(rawJson: String): Bitmap? {
        val dataItem = JSONObject(rawJson)
            .optJSONArray("data")
            ?.optJSONObject(0) ?: return null

        val b64 = dataItem.optString("b64_json")
        if (b64.isNotBlank()) {
            val bytes = Base64.decode(b64, Base64.DEFAULT)
            return BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
        }

        val url = dataItem.optString("url")
        if (url.startsWith("https://")) {
            val downloadReq = Request.Builder().url(url).get().build()
            httpClient.newCall(downloadReq).execute().use { resp ->
                if (resp.isSuccessful) {
                    val bytes = resp.body?.bytes() ?: return null
                    return BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
                }
            }
        }
        return null
    }

    private fun encodeBitmapToBase64Jpeg(bitmap: Bitmap): String {
        val scaled = scaleDownIfNeeded(bitmap, 1280)
        val out = ByteArrayOutputStream()
        scaled.compress(Bitmap.CompressFormat.JPEG, 90, out)
        if (scaled !== bitmap) scaled.recycle()
        return Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP)
    }

    private fun encodeBitmapToPngBytes(bitmap: Bitmap): ByteArray {
        val scaled = scaleDownIfNeeded(bitmap, 1024)
        val out = ByteArrayOutputStream()
        scaled.compress(Bitmap.CompressFormat.PNG, 100, out)
        if (scaled !== bitmap) scaled.recycle()
        return out.toByteArray()
    }

    private fun scaleDownIfNeeded(bitmap: Bitmap, maxDim: Int): Bitmap {
        val maxSide = maxOf(bitmap.width, bitmap.height)
        if (maxSide <= maxDim) return bitmap
        val ratio = maxDim.toFloat() / maxSide.toFloat()
        val targetW = (bitmap.width * ratio).toInt().coerceAtLeast(1)
        val targetH = (bitmap.height * ratio).toInt().coerceAtLeast(1)
        return bitmap.scale(targetW, targetH)
    }

    private fun parseImagenPredictResponse(rawJson: String): Bitmap? {
        val predictions = JSONObject(rawJson).optJSONArray("predictions") ?: return null
        for (i in 0 until predictions.length()) {
            val b64 = predictions.optJSONObject(i)?.optString("bytesBase64Encoded")
            if (!b64.isNullOrBlank()) {
                val bytes = Base64.decode(b64, Base64.DEFAULT)
                val bitmap = BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
                if (bitmap != null) return bitmap
            }
        }
        return null
    }

    private fun extractApiErrorMessage(rawBody: String): String = runCatching {
        val json = JSONObject(rawBody)
        json.optJSONObject("error")?.optString("message")
            ?: json.optString("message")
    }.getOrDefault("").orEmpty()
}

internal fun parseProviderModelsResponse(
    provider: AiProviderType,
    rawJson: String,
): List<RemoteModelOption> {
    val trimmed = rawJson.trim()
    if (trimmed.isEmpty()) return emptyList()

    val entries: List<JSONObject> = runCatching {
        when {
            trimmed.startsWith("[") -> {
                val arr = JSONArray(trimmed)
                List(arr.length()) { arr.optJSONObject(it) }.filterNotNull()
            }
            else -> {
                val root = JSONObject(trimmed)
                val arr = root.optJSONArray("models")
                    ?: root.optJSONArray("data")
                    ?: JSONArray()
                List(arr.length()) { arr.optJSONObject(it) }.filterNotNull()
            }
        }
    }.getOrDefault(emptyList())

    val rawOptions = entries.mapNotNull { obj ->
        when (provider) {
            AiProviderType.GEMINI_BYOK -> {
                val rawName = obj.optString("name").ifBlank { obj.optString("id") }.trim()
                val id = rawName.removePrefix("models/")
                if (id.isBlank()) return@mapNotNull null
                val lower = id.lowercase()
                if (lower.contains("embedding") || lower.contains("aqa") ||
                    lower.contains("tts") || lower.contains("veo") ||
                    lower.contains("robotics") || lower.contains("computer-use")
                ) {
                    return@mapNotNull null
                }
                val methods = obj.optJSONArray("supportedGenerationMethods")
                val methodList = if (methods != null) {
                    List(methods.length()) { methods.optString(it) }
                } else {
                    emptyList()
                }
                val supportsGen = methodList.isEmpty() ||
                    methodList.any { it == "generateContent" || it == "predict" }
                if (!supportsGen) return@mapNotNull null

                val isImage = lower.contains("image") || lower.contains("imagen")
                val displayName = obj.optString("displayName").ifBlank { id }
                RemoteModelOption(
                    id = id,
                    displayName = displayName,
                    badge = if (isImage) "Image" else "Gemini",
                    isRecommendedImageModel = isImage,
                )
            }
            AiProviderType.OPENAI_BYOK -> {
                val id = obj.optString("id").trim()
                if (id.isBlank()) return@mapNotNull null
                val lower = id.lowercase()
                if (lower.contains("embedding") || lower.contains("whisper") ||
                    lower.contains("tts") || lower.contains("moderation") ||
                    lower.contains("transcribe")
                ) {
                    return@mapNotNull null
                }
                val isImage = lower.startsWith("gpt-image") ||
                    lower.startsWith("chatgpt-image") ||
                    lower.startsWith("dall-e")
                RemoteModelOption(
                    id = id,
                    displayName = id,
                    badge = if (isImage) "Image" else "",
                    isRecommendedImageModel = isImage,
                )
            }
            AiProviderType.TOGETHER_BYOK -> {
                val id = obj.optString("id").trim()
                if (id.isBlank()) return@mapNotNull null
                val type = obj.optString("type").trim()
                val lower = id.lowercase()
                val isImage = type.equals("image", ignoreCase = true) ||
                    lower.contains("flux") ||
                    lower.contains("stable-diffusion") ||
                    lower.contains("sdxl") ||
                    lower.contains("imagen") ||
                    lower.contains("ideogram") ||
                    lower.contains("recraft") ||
                    lower.contains("image")
                if (type.isNotBlank() && !type.equals("image", ignoreCase = true) && !isImage) {
                    return@mapNotNull null
                }
                val displayName = obj.optString("display_name")
                    .ifBlank { obj.optString("displayName") }
                    .ifBlank { id.substringAfterLast('/') }
                RemoteModelOption(
                    id = id,
                    displayName = displayName,
                    badge = when {
                        lower.contains("flux") -> "FLUX"
                        isImage -> "Image"
                        else -> type
                    },
                    isRecommendedImageModel = isImage,
                )
            }
            AiProviderType.XAI_BYOK -> {
                val id = obj.optString("id").ifBlank { obj.optString("name") }.trim()
                if (id.isBlank()) return@mapNotNull null
                val lower = id.lowercase()
                val isImage = lower.contains("imagine") || lower.contains("image")
                RemoteModelOption(
                    id = id,
                    displayName = id,
                    badge = if (isImage) "Image" else "",
                    isRecommendedImageModel = isImage,
                )
            }
            AiProviderType.CUSTOM_BYOK -> {
                val id = obj.optString("id").ifBlank { obj.optString("name") }.trim()
                if (id.isBlank()) return@mapNotNull null
                val lower = id.lowercase()
                val isImage = lower.contains("flux") ||
                    lower.contains("image") ||
                    lower.contains("imagine") ||
                    lower.contains("imagen") ||
                    lower.contains("sdxl") ||
                    lower.contains("diffusion") ||
                    lower.contains("dall") ||
                    lower.contains("recraft")
                val displayName = obj.optString("display_name")
                    .ifBlank { obj.optString("displayName") }
                    .ifBlank { id }
                RemoteModelOption(
                    id = id,
                    displayName = displayName,
                    badge = if (isImage) "Image" else "",
                    isRecommendedImageModel = isImage,
                )
            }
        }
    }

    return rawOptions
        .distinctBy { it.id }
        .sortedWith(
            compareByDescending<RemoteModelOption> { it.isRecommendedImageModel }
                .thenBy { modelPreferenceRank(provider, it.id) }
                .thenBy { it.displayName.lowercase() },
        )
}

private fun modelPreferenceRank(provider: AiProviderType, id: String): Int {
    val lower = id.lowercase()
    return when (provider) {
        AiProviderType.GEMINI_BYOK -> when {
            lower == "gemini-2.5-flash-image" -> 0
            lower.contains("3") && lower.contains("image") -> 1
            lower.contains("image") -> 2
            lower.contains("imagen") -> 3
            else -> 10
        }
        AiProviderType.OPENAI_BYOK -> when {
            lower == "gpt-image-1.5" -> 0
            lower == "gpt-image-1" -> 1
            lower.startsWith("gpt-image") -> 2
            lower == "dall-e-3" -> 3
            lower.startsWith("dall-e") -> 4
            else -> 10
        }
        AiProviderType.TOGETHER_BYOK -> when {
            lower.contains("flux.1-schnell") -> 0
            lower.contains("flux.1.1-pro") -> 1
            lower.contains("flux.1-dev") -> 2
            lower.contains("flux") -> 3
            else -> 10
        }
        AiProviderType.XAI_BYOK -> when {
            lower.contains("grok-imagine-image") -> 0
            lower.contains("imagine") -> 1
            else -> 10
        }
        AiProviderType.CUSTOM_BYOK -> if (lower.contains("flux") || lower.contains("image")) 0 else 5
    }
}

fun AiProviderConfig.summaryLabel(): String = when (activeProvider) {
    AiProviderType.GEMINI_BYOK -> if (geminiApiKey.isNotBlank()) "Gemini API" else "Gemini · Setup Key"
    AiProviderType.OPENAI_BYOK -> if (openAiApiKey.isNotBlank()) "OpenAI" else "OpenAI · Setup Key"
    AiProviderType.TOGETHER_BYOK -> if (togetherApiKey.isNotBlank()) "Together FLUX" else "Together · Setup Key"
    AiProviderType.XAI_BYOK -> if (xAiApiKey.isNotBlank()) "xAI Grok" else "xAI · Setup Key"
    AiProviderType.CUSTOM_BYOK -> if (hasKeyFor(AiProviderType.CUSTOM_BYOK)) "Custom API" else "Custom · Setup Key"
}
