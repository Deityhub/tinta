package com.example.ai

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.Base64
import android.util.Log
import androidx.core.graphics.scale
import com.example.data.AiProviderConfig
import com.example.data.AiProviderType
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
                return@withContext ImageGenerationResult.Error("Enter your Gemini API key in AI Engine & BYOK first.")
            }
            val safeModel = model.trim().ifBlank { AiProviderType.GEMINI_BYOK.defaultImageModel }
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

            httpClient.newCall(request).execute().use { response ->
                val rawBody = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    val errorDetail = extractApiErrorMessage(rawBody)
                    return@withContext ImageGenerationResult.Error(
                        "Gemini API error (${response.code}): ${errorDetail.ifBlank { response.message }}",
                    )
                }
                val bitmap = parseGeminiInlineImage(rawBody)
                    ?: return@withContext ImageGenerationResult.Error(
                        "Gemini API responded without an image. Verify that \"$safeModel\" supports image output.",
                    )
                ImageGenerationResult.Success(bitmap)
            }
        } catch (e: Exception) {
            Log.e(TAG, "BYOK Gemini generation failed", e)
            ImageGenerationResult.Error(e.localizedMessage ?: "Gemini API request failed.")
        }
    }

    suspend fun enhancePromptWithGemini(
        apiKey: String,
        systemInstruction: String,
        userRequest: String,
    ): PromptEnhanceResult = withContext(Dispatchers.IO) {
        try {
            if (apiKey.isBlank()) {
                return@withContext PromptEnhanceResult.Error("Enter your Gemini API key in AI Engine & BYOK first.")
            }
            val endpoint = "https://generativelanguage.googleapis.com/v1beta/models/gemini-2.5-flash:generateContent"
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
                    return@withContext PromptEnhanceResult.Error(
                        "Gemini API error (${response.code}): ${errorDetail.ifBlank { response.message }}",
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
                    PromptEnhanceResult.Error("Empty response from Gemini API.")
                } else {
                    PromptEnhanceResult.Success(text)
                }
            }
        } catch (e: Exception) {
            Log.e(TAG, "BYOK Gemini prompt enhance failed", e)
            PromptEnhanceResult.Error(e.localizedMessage ?: "Prompt refinement failed.")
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
                return@withContext ImageGenerationResult.Error("Enter your Together AI API key in AI Engine & BYOK first.")
            }
            if (sourceBitmap != null) {
                return@withContext ImageGenerationResult.Error(
                    "Photo remix is currently supported on Gemini API and OpenAI (gpt-image-1). Switch providers in AI Engine & BYOK to remix a photo.",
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

            val request = Request.Builder()
                .url("https://api.together.ai/v1/images/generations")
                .addHeader("Authorization", "Bearer ${apiKey.trim()}")
                .post(body.toString().toRequestBody(JSON_MEDIA_TYPE))
                .build()

            httpClient.newCall(request).execute().use { response ->
                val rawBody = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    val errorDetail = extractApiErrorMessage(rawBody)
                    return@withContext ImageGenerationResult.Error(
                        "Together AI error (${response.code}): ${errorDetail.ifBlank { response.message }}",
                    )
                }
                val bitmap = parseOpenAiImageResponse(rawBody)
                    ?: return@withContext ImageGenerationResult.Error(
                        "Together AI response did not contain a readable image.",
                    )
                ImageGenerationResult.Success(bitmap)
            }
        } catch (e: Exception) {
            Log.e(TAG, "BYOK Together AI generation failed", e)
            ImageGenerationResult.Error(e.localizedMessage ?: "Together AI request failed.")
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
                return@withContext ImageGenerationResult.Error("Enter your xAI API key in AI Engine & BYOK first.")
            }
            if (sourceBitmap != null) {
                return@withContext ImageGenerationResult.Error(
                    "Photo remix is currently supported on Gemini API and OpenAI (gpt-image-1). Switch providers in AI Engine & BYOK to remix a photo.",
                )
            }
            val safeModel = model.trim().ifBlank { AiProviderType.XAI_BYOK.defaultImageModel }
            val sizeLabel = if (resolution == WallpaperResolution.RES_1K) "1K" else "2K"
            val body = JSONObject()
                .put("model", safeModel)
                .put("prompt", prompt)
                .put("aspect_ratio", aspect.apiRatio)
                .put("size", sizeLabel)
                .put("n", 1)

            val request = Request.Builder()
                .url("https://api.x.ai/v1/images/generations")
                .addHeader("Authorization", "Bearer ${apiKey.trim()}")
                .post(body.toString().toRequestBody(JSON_MEDIA_TYPE))
                .build()

            httpClient.newCall(request).execute().use { response ->
                val rawBody = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    val errorDetail = extractApiErrorMessage(rawBody)
                    return@withContext ImageGenerationResult.Error(
                        "xAI error (${response.code}): ${errorDetail.ifBlank { response.message }}",
                    )
                }
                val bitmap = parseOpenAiImageResponse(rawBody)
                    ?: return@withContext ImageGenerationResult.Error(
                        "xAI response did not contain a readable image.",
                    )
                ImageGenerationResult.Success(bitmap)
            }
        } catch (e: Exception) {
            Log.e(TAG, "BYOK xAI generation failed", e)
            ImageGenerationResult.Error(e.localizedMessage ?: "xAI request failed.")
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
        try {
            val cleanBase = baseUrl.trim().trimEnd('/')
            if (!cleanBase.startsWith("https://")) {
                return@withContext ImageGenerationResult.Error(
                    "Base URL must start with https:// so your API key stays encrypted in transit.",
                )
            }
            if (apiKey.isBlank()) {
                return@withContext ImageGenerationResult.Error("Enter your API key in AI Engine & BYOK first.")
            }

            val size = when (aspect) {
                WallpaperAspect.PORTRAIT_9_16, WallpaperAspect.PORTRAIT_3_4 -> "1024x1536"
                WallpaperAspect.SQUARE_1_1 -> "1024x1024"
                WallpaperAspect.LANDSCAPE_16_9 -> "1536x1024"
            }

            val request = if (sourceBitmap != null && isOfficialOpenAi) {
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
                if (sourceBitmap != null && !isOfficialOpenAi) {
                    return@withContext ImageGenerationResult.Error(
                        "Photo remix is supported on Gemini API and OpenAI (gpt-image-1). Switch providers in AI Engine & BYOK to remix a photo.",
                    )
                }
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

            httpClient.newCall(request).execute().use { response ->
                val rawBody = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    val errorDetail = extractApiErrorMessage(rawBody)
                    return@withContext ImageGenerationResult.Error(
                        "Provider error (${response.code}): ${errorDetail.ifBlank { response.message }}",
                    )
                }
                val bitmap = parseOpenAiImageResponse(rawBody)
                    ?: return@withContext ImageGenerationResult.Error(
                        "Provider response did not contain a readable image.",
                    )
                ImageGenerationResult.Success(bitmap)
            }
        } catch (e: Exception) {
            Log.e(TAG, "BYOK OpenAI-compatible generation failed", e)
            ImageGenerationResult.Error(e.localizedMessage ?: "Provider request failed.")
        }
    }

    suspend fun enhancePromptWithOpenAi(
        baseUrl: String,
        apiKey: String,
        model: String,
        systemInstruction: String,
        userRequest: String,
    ): PromptEnhanceResult = withContext(Dispatchers.IO) {
        try {
            val cleanBase = baseUrl.trim().trimEnd('/')
            if (!cleanBase.startsWith("https://")) {
                return@withContext PromptEnhanceResult.Error("Base URL must start with https://.")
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
                    return@withContext PromptEnhanceResult.Error(
                        "Provider error (${response.code}): ${extractApiErrorMessage(rawBody).ifBlank { response.message }}",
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
                    PromptEnhanceResult.Error("Empty response from provider.")
                } else {
                    PromptEnhanceResult.Success(text)
                }
            }
        } catch (e: Exception) {
            PromptEnhanceResult.Error(e.localizedMessage ?: "Prompt refinement failed.")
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

    private fun extractApiErrorMessage(rawBody: String): String = runCatching {
        val json = JSONObject(rawBody)
        json.optJSONObject("error")?.optString("message")
            ?: json.optString("message")
    }.getOrDefault("").orEmpty()
}

fun AiProviderConfig.summaryLabel(): String = when (activeProvider) {
    AiProviderType.GEMINI_BYOK -> if (geminiApiKey.isNotBlank()) "Gemini API" else "Gemini · Setup Key"
    AiProviderType.OPENAI_BYOK -> if (openAiApiKey.isNotBlank()) "OpenAI" else "OpenAI · Setup Key"
    AiProviderType.TOGETHER_BYOK -> if (togetherApiKey.isNotBlank()) "Together FLUX" else "Together · Setup Key"
    AiProviderType.XAI_BYOK -> if (xAiApiKey.isNotBlank()) "xAI Grok" else "xAI · Setup Key"
    AiProviderType.CUSTOM_BYOK -> if (hasKeyFor(AiProviderType.CUSTOM_BYOK)) "Custom API" else "Custom · Setup Key"
}
