package com.example.data

import org.json.JSONException
import java.io.EOFException
import java.io.FileNotFoundException
import java.io.IOException
import java.net.ConnectException
import java.net.MalformedURLException
import java.net.NoRouteToHostException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import java.util.concurrent.TimeoutException
import javax.net.ssl.SSLException

enum class SnackbarActionType {
    OPEN_AI_SETTINGS,
    RETRY_GENERATION,
}

data class FriendlyError(
    val message: String,
    val actionLabel: String? = null,
    val action: SnackbarActionType? = null,
)

enum class ErrorContext {
    GENERAL,
    IMAGE_GENERATION,
    PHOTO_REMIX,
    PROMPT_ENHANCE,
    MODEL_CHECK,
    MEDIA_IO,
}

/**
 * Translates raw exceptions, HTTP responses, and technical provider errors into
 * concise, user-friendly messages suitable for Material You toast notifications.
 */
object UserFriendlyErrorMapper {

    fun fromHttpError(
        providerName: String,
        statusCode: Int,
        rawDetail: String = "",
        context: ErrorContext = ErrorContext.GENERAL,
    ): FriendlyError {
        val detailLower = rawDetail.lowercase()
        val label = providerName.ifBlank { "AI provider" }

        return when {
            statusCode == 401 || statusCode == 403 ||
                detailLower.contains("invalid_api_key") ||
                detailLower.contains("api key not valid") ||
                detailLower.contains("incorrect api key") ||
                detailLower.contains("unauthenticated") ||
                detailLower.contains("permission_denied") ||
                detailLower.contains("unauthorized") -> {
                FriendlyError(
                    message = "Your $label API key wasn't accepted. Check it in AI Settings.",
                    actionLabel = "Settings",
                    action = SnackbarActionType.OPEN_AI_SETTINGS,
                )
            }

            detailLower.contains("insufficient_quota") ||
                detailLower.contains("billing") ||
                detailLower.contains("out of credits") ||
                detailLower.contains("exceeded your current quota") ||
                detailLower.contains("credit balance") -> {
                FriendlyError(
                    message = "Your $label account is out of credits. Check your billing settings.",
                    actionLabel = "Settings",
                    action = SnackbarActionType.OPEN_AI_SETTINGS,
                )
            }

            statusCode == 429 ||
                detailLower.contains("rate limit") ||
                detailLower.contains("rate_limit") ||
                detailLower.contains("resource_exhausted") ||
                detailLower.contains("quota") ||
                detailLower.contains("too many requests") -> {
                FriendlyError(
                    message = "Too many requests right now. Wait a moment and try again.",
                    actionLabel = if (context == ErrorContext.IMAGE_GENERATION || context == ErrorContext.PHOTO_REMIX) "Retry" else null,
                    action = if (context == ErrorContext.IMAGE_GENERATION || context == ErrorContext.PHOTO_REMIX) SnackbarActionType.RETRY_GENERATION else null,
                )
            }

            detailLower.contains("safety") ||
                detailLower.contains("content_policy") ||
                detailLower.contains("content policy") ||
                detailLower.contains("moderation") ||
                detailLower.contains("prohibited") ||
                detailLower.contains("blocked") ||
                detailLower.contains("policy violation") -> {
                FriendlyError(
                    message = "That prompt was blocked by the safety filter. Try rewording it.",
                )
            }

            statusCode == 404 ||
                detailLower.contains("model_not_found") ||
                detailLower.contains("does not exist") ||
                detailLower.contains("not found for api version") ||
                detailLower.contains("unknown model") -> {
                FriendlyError(
                    message = if (context == ErrorContext.MODEL_CHECK) {
                        "Couldn't fetch models from $label. Check the base URL or endpoint."
                    } else {
                        "That model isn't available on $label. Pick another model in AI Settings."
                    },
                    actionLabel = "Settings",
                    action = SnackbarActionType.OPEN_AI_SETTINGS,
                )
            }

            statusCode in 500..504 ||
                detailLower.contains("overloaded") ||
                detailLower.contains("unavailable") ||
                detailLower.contains("internal server error") ||
                detailLower.contains("bad gateway") -> {
                FriendlyError(
                    message = "$label is temporarily unavailable. Please try again shortly.",
                    actionLabel = if (context == ErrorContext.IMAGE_GENERATION || context == ErrorContext.PHOTO_REMIX) "Retry" else null,
                    action = if (context == ErrorContext.IMAGE_GENERATION || context == ErrorContext.PHOTO_REMIX) SnackbarActionType.RETRY_GENERATION else null,
                )
            }

            statusCode == 400 || statusCode == 422 ||
                detailLower.contains("invalid_argument") ||
                detailLower.contains("invalid_request_error") -> {
                if (detailLower.contains("image") && (detailLower.contains("not support") || detailLower.contains("modalit"))) {
                    FriendlyError(
                        message = "This model doesn't support image output. Pick an image model in AI Settings.",
                        actionLabel = "Settings",
                        action = SnackbarActionType.OPEN_AI_SETTINGS,
                    )
                } else {
                    FriendlyError(
                        message = "$label couldn't process that request. Check your prompt or model.",
                        actionLabel = if (context == ErrorContext.MODEL_CHECK) null else "Settings",
                        action = if (context == ErrorContext.MODEL_CHECK) null else SnackbarActionType.OPEN_AI_SETTINGS,
                    )
                }
            }

            statusCode == 408 -> {
                FriendlyError(
                    message = "Request timed out. Check your connection and try again.",
                )
            }

            else -> {
                FriendlyError(
                    message = when (context) {
                        ErrorContext.MODEL_CHECK -> "Couldn't verify your $label key. Double-check it and try again."
                        ErrorContext.PROMPT_ENHANCE -> "Couldn't refine your prompt right now. Please try again."
                        ErrorContext.PHOTO_REMIX -> "Couldn't remix that photo right now. Please try again."
                        else -> "Couldn't finish that request with $label. Please try again."
                    },
                )
            }
        }
    }

    fun fromThrowable(
        throwable: Throwable,
        providerName: String? = null,
        context: ErrorContext = ErrorContext.GENERAL,
        fallback: String = "Something went wrong. Please try again.",
    ): FriendlyError {
        val label = providerName?.takeIf { it.isNotBlank() } ?: "the AI provider"
        val rawMsg = throwable.message.orEmpty().lowercase()

        return when (throwable) {
            is WallpaperBlockedBySystemException -> FriendlyError(
                message = "Your device blocked changing the wallpaper. Try the system picker.",
            )
            is OutOfMemoryError -> FriendlyError(
                message = "Not enough memory for this image. Try a lower resolution.",
            )
            is SocketTimeoutException, is TimeoutException -> FriendlyError(
                message = "Request timed out. Check your connection and try again.",
            )
            is UnknownHostException, is ConnectException, is NoRouteToHostException -> FriendlyError(
                message = "No internet connection. Check your network and try again.",
            )
            is SSLException -> FriendlyError(
                message = "Couldn't connect securely to $label. Check your network or endpoint URL.",
            )
            is MalformedURLException -> FriendlyError(
                message = "Enter a valid https:// base URL in AI Settings.",
                actionLabel = "Settings",
                action = SnackbarActionType.OPEN_AI_SETTINGS,
            )
            is JSONException, is EOFException -> FriendlyError(
                message = "Received an unexpected response from $label. Try again shortly.",
            )
            is SecurityException -> FriendlyError(
                message = "Permission denied for that file or action. Please try again.",
            )
            is FileNotFoundException -> FriendlyError(
                message = "Couldn't find that file on your device. Try selecting it again.",
            )
            is IOException -> when {
                rawMsg.contains("enospc") || rawMsg.contains("no space") || rawMsg.contains("disk full") ->
                    FriendlyError("Not enough storage space on your device.")
                rawMsg.contains("cloud") || rawMsg.contains("unable to read") ->
                    FriendlyError("Couldn't read that photo. If it's in the cloud, download it first.")
                rawMsg.contains("not a supported image") || rawMsg.contains("unable to decode") ->
                    FriendlyError("That image format isn't supported. Try JPG, PNG, or WebP.")
                context == ErrorContext.MEDIA_IO ->
                    FriendlyError("Couldn't access that file. Please try again.")
                rawMsg.contains("timeout") || rawMsg.contains("timed out") ->
                    FriendlyError("Request timed out. Check your connection and try again.")
                rawMsg.contains("connection reset") || rawMsg.contains("broken pipe") ->
                    FriendlyError("Connection dropped. Check your network and try again.")
                else -> fromMessage(throwable.message.orEmpty(), providerName, fallback)
            }
            is IllegalArgumentException -> when {
                rawMsg.contains("url") || rawMsg.contains("https") || rawMsg.contains("scheme") ->
                    FriendlyError(
                        message = "Enter a valid https:// base URL in AI Settings.",
                        actionLabel = "Settings",
                        action = SnackbarActionType.OPEN_AI_SETTINGS,
                    )
                else -> fromMessage(throwable.message.orEmpty(), providerName, fallback)
            }
            else -> fromMessage(throwable.message.orEmpty(), providerName, fallback)
        }
    }

    fun fromMessage(
        rawMessage: String,
        providerName: String? = null,
        fallback: String = "Something went wrong. Please try again.",
    ): FriendlyError {
        val trimmed = rawMessage.trim()
        if (trimmed.isEmpty()) return FriendlyError(fallback)

        val lower = trimmed.lowercase()
        val label = providerName?.takeIf { it.isNotBlank() } ?: "AI provider"

        return when {
            lower.contains("add your") && lower.contains("api key") ||
                lower.contains("enter your") && lower.contains("api key") ||
                lower.contains("enter an api key") ||
                lower.contains("setup ai first") ||
                lower.contains("no api key") -> {
                FriendlyError(
                    message = "Add your $label API key in AI Settings to continue.",
                    actionLabel = "Settings",
                    action = SnackbarActionType.OPEN_AI_SETTINGS,
                )
            }
            lower.contains("rejected this key") ||
                lower.contains("invalid_api_key") ||
                lower.contains("invalid api key") ||
                lower.contains("api key not valid") ||
                lower.contains("unauthenticated") ||
                lower.contains("unauthorized") ||
                lower.contains("(401)") || lower.contains("(403)") -> {
                FriendlyError(
                    message = "Your $label API key wasn't accepted. Check it in AI Settings.",
                    actionLabel = "Settings",
                    action = SnackbarActionType.OPEN_AI_SETTINGS,
                )
            }
            lower.contains("out of credits") ||
                lower.contains("insufficient_quota") ||
                lower.contains("billing") ||
                lower.contains("credit balance") -> {
                FriendlyError(
                    message = "Your $label account is out of credits. Check your billing settings.",
                    actionLabel = "Settings",
                    action = SnackbarActionType.OPEN_AI_SETTINGS,
                )
            }
            lower.contains("(429)") ||
                lower.contains("rate limit") ||
                lower.contains("quota") ||
                lower.contains("resource_exhausted") ||
                lower.contains("too many requests") -> {
                FriendlyError(
                    message = "Too many requests right now. Wait a moment and try again.",
                )
            }
            lower.contains("safety") ||
                lower.contains("content policy") ||
                lower.contains("content_policy") ||
                lower.contains("moderation") ||
                lower.contains("prohibited") ||
                lower.contains("blocked by") -> {
                FriendlyError(
                    message = "That prompt was blocked by the safety filter. Try rewording it.",
                )
            }
            lower.contains("photo remix") && (lower.contains("gemini") || lower.contains("openai")) -> {
                FriendlyError(
                    message = "Photo remix requires Gemini or OpenAI. Switch in AI Settings.",
                    actionLabel = "Settings",
                    action = SnackbarActionType.OPEN_AI_SETTINGS,
                )
            }
            lower.contains("without an image") ||
                lower.contains("without a readable image") ||
                lower.contains("did not contain a readable image") ||
                lower.contains("supports image output") ||
                lower.contains("model_not_found") ||
                lower.contains("(404)") -> {
                FriendlyError(
                    message = "This model couldn't return an image. Pick an image model in AI Settings.",
                    actionLabel = "Settings",
                    action = SnackbarActionType.OPEN_AI_SETTINGS,
                )
            }
            lower.contains("https://") && lower.contains("base url") -> {
                FriendlyError(
                    message = "Enter a valid https:// base URL in AI Settings.",
                    actionLabel = "Settings",
                    action = SnackbarActionType.OPEN_AI_SETTINGS,
                )
            }
            lower.contains("timed out") || lower.contains("timeout") -> {
                FriendlyError("Request timed out. Check your connection and try again.")
            }
            lower.contains("unable to resolve host") ||
                lower.contains("no internet") ||
                lower.contains("failed to connect") ||
                lower.contains("network is unreachable") -> {
                FriendlyError("No internet connection. Check your network and try again.")
            }
            lower.contains("(500)") || lower.contains("(502)") ||
                lower.contains("(503)") || lower.contains("(504)") ||
                lower.contains("temporarily unavailable") || lower.contains("overloaded") -> {
                FriendlyError("$label is temporarily unavailable. Please try again shortly.")
            }
            lower.contains("no space") || lower.contains("enospc") -> {
                FriendlyError("Not enough storage space on your device.")
            }
            lower.contains("cloud") && lower.contains("download it first") -> {
                FriendlyError("Couldn't read that photo. If it's in the cloud, download it first.")
            }
            lower.contains("not a supported image") || lower.contains("unable to decode") -> {
                FriendlyError("That image format isn't supported. Try JPG, PNG, or WebP.")
            }
            lower.contains("empty response") -> {
                FriendlyError("Got an empty response from $label. Please try again.")
            }
            looksTechnicalOrVerbose(trimmed) -> FriendlyError(fallback)
            else -> FriendlyError(trimmed)
        }
    }

    private fun looksTechnicalOrVerbose(text: String): Boolean {
        if (text.length > 96) return true
        val lower = text.lowercase()
        return text.contains('{') ||
            text.contains('}') ||
            text.contains("<!doctype", ignoreCase = true) ||
            text.contains("<html", ignoreCase = true) ||
            text.contains("exception:", ignoreCase = true) ||
            text.contains("error (", ignoreCase = true) ||
            lower.contains("http ") ||
            lower.contains("javax.") ||
            lower.contains("java.io.") ||
            lower.contains("java.net.") ||
            lower.contains("okhttp") ||
            lower.contains("stacktrace") ||
            lower.contains("null pointer")
    }
}
