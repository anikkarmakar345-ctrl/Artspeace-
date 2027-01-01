package com.example.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.Base64
import android.util.Log
import com.example.model.AgeSafetyPolicy
import com.google.firebase.Firebase
import com.google.firebase.FirebaseApp
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.ContentBlockedException
import com.google.firebase.ai.type.FinishReason
import com.google.firebase.ai.type.HarmBlockThreshold
import com.google.firebase.ai.type.HarmCategory
import com.google.firebase.ai.type.PromptBlockedException
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.ResponseStoppedException
import com.google.firebase.ai.type.SafetySetting
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.json.JSONException
import org.json.JSONObject

private const val TAG = "MatureContentDetector"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L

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

private val SAFETY_BLOCK_FINISH_REASONS = setOf(
    FinishReason.SAFETY,
    FinishReason.PROHIBITED_CONTENT,
    FinishReason.IMAGE_SAFETY,
    FinishReason.IMAGE_PROHIBITED_CONTENT,
    FinishReason.BLOCKLIST
)

sealed interface MatureScanResult {
    data class Safe(val reason: String) : MatureScanResult
    data class MatureDetected(val confidence: String, val reason: String) : MatureScanResult
    data class Error(val message: String, val isUnavailable: Boolean = false) : MatureScanResult
}

/**
 * Automatically detects 18+ mature content (nudity, explicit/suggestive sexual themes,
 * graphic gore/violence, or adult language) using Firebase AI Logic (`Firebase.ai`)
 * with structured JSON output, permissive classifier safety thresholds, and automatic
 * failover to `gemini-3.5-flash-lite`.
 */
object MatureContentDetector {

    private val moderationSchema = Schema.obj(
        properties = mapOf(
            "isMature" to Schema.boolean(
                description = "True if any image or text contains 18+ mature content such as nudity, sexually explicit or heavily suggestive imagery/language, graphic violence or gore, or explicit adult themes."
            ),
            "confidence" to Schema.enumeration(
                values = listOf("low", "medium", "high"),
                description = "Confidence level of the classification."
            ),
            "reason" to Schema.string(
                description = "Short, clear single-sentence explanation (max 120 chars) for the rating decision."
            )
        )
    )

    // Allow borderline/suggestive art to reach our classifier prompt so Gemini can return structured
    // JSON rather than aborting with PromptBlockedException on artistic or moderate 18+ submissions.
    private val moderationSafetySettings = listOf(
        SafetySetting(HarmCategory.HARASSMENT, HarmBlockThreshold.ONLY_HIGH),
        SafetySetting(HarmCategory.HATE_SPEECH, HarmBlockThreshold.ONLY_HIGH),
        SafetySetting(HarmCategory.SEXUALLY_EXPLICIT, HarmBlockThreshold.ONLY_HIGH),
        SafetySetting(HarmCategory.DANGEROUS_CONTENT, HarmBlockThreshold.ONLY_HIGH)
    )

    private fun buildConfig(level: ThinkingLevel) = generationConfig {
        responseMimeType = "application/json"
        responseSchema = moderationSchema
        maxOutputTokens = 4096
        thinkingConfig = thinkingConfig {
            thinkingLevel = level
        }
    }

    private fun createModel(modelName: String, level: ThinkingLevel): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            generationConfig = buildConfig(level),
            safetySettings = moderationSafetySettings,
            systemInstruction = content {
                text(
                    "You are an automated content safety classifier for Artspace, a community art and video gallery. " +
                        "Decide whether a submission must be rated 18+ Mature so it is hidden from minors and Family Mode. " +
                        "Flag isMature=true ONLY for genuine adult content in any attached image or text: nudity or exposed genitalia/breasts, " +
                        "sexually explicit or strongly suggestive/erotic poses, fetish content, graphic gore/blood/severe violence, " +
                        "self-harm imagery, or explicit adult sexual/NSFW text or hashtags. " +
                        "Do NOT flag normal fine art, portraits, landscapes, anime, swimwear at a beach, harmless sketches, or gaming art unless sexually explicit or graphically violent."
                )
            }
        )

    private val primaryModel by lazy {
        createModel(modelName = "gemini-4-hydrogen", level = ThinkingLevel.LOW)
    }

    private val fallbackModel by lazy {
        createModel(modelName = "gemini-3.5-flash-lite", level = ThinkingLevel.MINIMAL)
    }

    private fun isSafetyStop(e: ResponseStoppedException): Boolean {
        val reason = e.response.candidates.firstOrNull()?.finishReason
        return reason in SAFETY_BLOCK_FINISH_REASONS
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) return true
        if (e is ResponseStoppedException) {
            return !isSafetyStop(e)
        }
        if (e is JSONException || e is EmptyModerationResponseException) {
            return true
        }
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

    private suspend fun <T> runWithFallback(block: suspend (GenerativeModel) -> T): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primaryModel) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary moderation model timed out after ${PRIMARY_TIMEOUT_MS}ms; falling back", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) {
                throw e
            }
            Log.w(TAG, "Primary moderation model hit transient error; falling back", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallbackModel) }
    }

    suspend fun analyzeSubmission(
        context: Context? = null,
        title: String,
        description: String,
        categoryLabel: String,
        hashtags: List<String>,
        thumbnailBase64: String? = null,
        extraThumbnailsBase64: List<String> = emptyList(),
        imageUrl: String = "",
        isVideo: Boolean = false
    ): MatureScanResult {
        // Fast local keyword check catches obvious adult tags immediately before network call
        if (AgeSafetyPolicy.hasMatureKeywords(title, description, hashtags)) {
            return MatureScanResult.MatureDetected(
                confidence = "high",
                reason = "Detected 18+ keywords or adult tags in post text."
            )
        }

        if (context != null && FirebaseApp.getApps(context).isEmpty()) {
            return MatureScanResult.Error(
                message = "Automatic 18+ cloud scanner is unavailable because Firebase is not configured in this APK build.",
                isUnavailable = true
            )
        }

        val resolvedPrimaryThumb = when {
            !thumbnailBase64.isNullOrBlank() -> thumbnailBase64
            !isVideo && (imageUrl.startsWith("https://") || imageUrl.startsWith("http://")) ->
                ImageMediaHelper.fetchUrlThumbnailBase64(imageUrl)
            else -> null
        }

        val candidateBase64List = buildList {
            if (!resolvedPrimaryThumb.isNullOrBlank()) add(resolvedPrimaryThumb)
            extraThumbnailsBase64.filter { it.isNotBlank() }.take(5).forEach { add(it) }
        }

        val bitmaps: List<Bitmap> = if (candidateBase64List.isNotEmpty()) {
            withContext(Dispatchers.IO) {
                candidateBase64List.mapNotNull { decodeThumbnailBitmap(it) }
            }
        } else {
            emptyList()
        }

        val mediaDesc = when {
            bitmaps.size > 1 -> "Inspect all ${bitmaps.size} attached artwork images and metadata."
            bitmaps.isNotEmpty() && isVideo -> "Inspect the attached video preview frame and metadata."
            bitmaps.isNotEmpty() -> "Inspect the attached artwork image and metadata."
            else -> "No inline image preview was provided; classify using the metadata text below."
        }
        val tagsText = if (hashtags.isEmpty()) "none" else hashtags.joinToString(", ")

        val prompt = content {
            bitmaps.forEach { bmp ->
                image(bmp)
            }
            text(
                "$mediaDesc\n" +
                    "Title: $title\n" +
                    "Category: $categoryLabel\n" +
                    "Description: ${description.ifBlank { "none" }}\n" +
                    "Hashtags: $tagsText\n" +
                    "Return whether this post contains 18+ mature content."
            )
        }

        return try {
            val scanJson = runWithFallback { model ->
                val buffer = StringBuilder()
                var lastFinishReason: FinishReason? = null
                var promptBlocked = false
                model.generateContentStream(prompt).collect { chunk ->
                    if (chunk.promptFeedback?.blockReason != null) {
                        promptBlocked = true
                    }
                    chunk.candidates.firstOrNull()?.finishReason?.let { reason ->
                        lastFinishReason = reason
                    }
                    buffer.append(chunk.text.orEmpty())
                }
                val raw = buffer.toString().trim()
                if (raw.isBlank()) {
                    if (promptBlocked || lastFinishReason in SAFETY_BLOCK_FINISH_REASONS) {
                        throw SafetyFilterBlockedException()
                    }
                    throw EmptyModerationResponseException()
                }
                // Validate JSON inside runWithFallback so malformed primary output retries on fallback
                JSONObject(raw)
            }

            val isMature = scanJson.optBoolean("isMature", false)
            val confidence = scanJson.optString("confidence", "medium").lowercase()
            val reason = scanJson.optString("reason", "").trim().ifBlank {
                if (isMature) "Potential 18+ mature themes detected." else "Looks appropriate for all ages."
            }

            if (isMature && confidence != "low") {
                MatureScanResult.MatureDetected(confidence = confidence, reason = reason)
            } else {
                MatureScanResult.Safe(reason = reason)
            }
        } catch (_: SafetyFilterBlockedException) {
            MatureScanResult.MatureDetected(
                confidence = "high",
                reason = "Explicit adult or graphic content detected by safety filter."
            )
        } catch (_: PromptBlockedException) {
            MatureScanResult.MatureDetected(
                confidence = "high",
                reason = "Explicit adult or graphic content detected by safety filter."
            )
        } catch (_: ContentBlockedException) {
            MatureScanResult.MatureDetected(
                confidence = "high",
                reason = "Explicit adult or graphic content detected by safety filter."
            )
        } catch (e: ResponseStoppedException) {
            if (isSafetyStop(e)) {
                MatureScanResult.MatureDetected(
                    confidence = "high",
                    reason = "Explicit adult or graphic content detected by safety filter."
                )
            } else {
                Log.e(TAG, "18+ content scan stopped unexpectedly", e)
                MatureScanResult.Error("Automatic 18+ scan could not complete. Please try again.")
            }
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "18+ content scan timed out after fallback attempt", e)
            MatureScanResult.Error("Automatic 18+ scan timed out. Please check your connection and try again.")
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "18+ content scan failed", e)
            MatureScanResult.Error(
                message = formatFriendlyScanError(e),
                isUnavailable = isInfrastructureUnavailableError(e)
            )
        } finally {
            bitmaps.forEach { bmp ->
                try {
                    if (!bmp.isRecycled) bmp.recycle()
                } catch (_: Throwable) {
                }
            }
        }
    }

    private fun isInfrastructureUnavailableError(e: Exception): Boolean {
        if (e is IllegalStateException) return true
        val msg = e.message.orEmpty().lowercase()
        return "firebaseapp" in msg || "not initialized" in msg
    }

    private fun formatFriendlyScanError(e: Exception): String {
        val msg = e.message.orEmpty()
        val lower = msg.lowercase()
        return when {
            "firebaseapp" in lower || "not initialized" in lower ->
                "Automatic 18+ cloud scanner is not configured in this APK build."
            "app check" in lower || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(lower) ->
                "App verification failed for the 18+ scanner. Please update to the latest Artspace APK."
            "unable to resolve host" in lower || "failed to connect" in lower || "network" in lower ->
                "Network error during 18+ check. Please check your internet connection."
            msg.isNotBlank() -> msg
            else -> "Automatic 18+ scan failed. Please try again."
        }
    }

    private fun decodeThumbnailBitmap(base64: String): Bitmap? {
        return try {
            val bytes = Base64.decode(base64, Base64.NO_WRAP)
            if (bytes.isEmpty()) return null
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
        } catch (_: Throwable) {
            null
        }
    }

    private class EmptyModerationResponseException : Exception("Content scanner returned an empty response.")
    private class SafetyFilterBlockedException : Exception("Prompt or response blocked by safety filter.")
}
