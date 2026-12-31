package com.example.data

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.Base64
import android.util.Log
import com.example.model.AgeSafetyPolicy
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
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

sealed interface MatureScanResult {
    data class Safe(val reason: String) : MatureScanResult
    data class MatureDetected(val confidence: String, val reason: String) : MatureScanResult
    data class Error(val message: String) : MatureScanResult
}

/**
 * Automatically detects 18+ mature content (nudity, explicit/suggestive sexual themes,
 * graphic gore/violence, or adult language) using Firebase AI Logic (`Firebase.ai`)
 * with structured JSON output and automatic failover to `gemini-3.5-flash-lite`.
 */
object MatureContentDetector {

    private val moderationSchema = Schema.obj(
        properties = mapOf(
            "isMature" to Schema.boolean(
                description = "True if the image or text contains 18+ mature content such as nudity, sexually explicit or heavily suggestive imagery/language, graphic violence or gore, or explicit adult themes."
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
            systemInstruction = content {
                text(
                    "You are an automated content safety classifier for Artspace, a community art and video gallery. " +
                        "Decide whether a submission must be rated 18+ Mature so it is hidden from minors and Family Mode. " +
                        "Flag isMature=true ONLY for genuine adult content: nudity or exposed genitalia/breasts, " +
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
        title: String,
        description: String,
        categoryLabel: String,
        hashtags: List<String>,
        thumbnailBase64: String? = null,
        isVideo: Boolean = false
    ): MatureScanResult {
        // Fast local keyword check catches obvious adult tags immediately before network call
        if (AgeSafetyPolicy.hasMatureKeywords(title, description, hashtags)) {
            return MatureScanResult.MatureDetected(
                confidence = "high",
                reason = "Detected 18+ keywords or adult tags in post text."
            )
        }

        val bitmap: Bitmap? = if (!thumbnailBase64.isNullOrBlank()) {
            withContext(Dispatchers.IO) { decodeThumbnailBitmap(thumbnailBase64) }
        } else {
            null
        }

        val mediaDesc = when {
            bitmap != null && isVideo -> "Inspect the attached video poster frame and metadata."
            bitmap != null -> "Inspect the attached artwork image and metadata."
            else -> "No inline image preview was provided; classify using the metadata text below."
        }
        val tagsText = if (hashtags.isEmpty()) "none" else hashtags.joinToString(", ")

        val prompt = content {
            if (bitmap != null) {
                image(bitmap)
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
            val jsonString = runWithFallback { model ->
                val buffer = StringBuilder()
                model.generateContentStream(prompt).collect { chunk ->
                    buffer.append(chunk.text.orEmpty())
                }
                buffer.toString()
            }
            if (jsonString.isBlank()) {
                return MatureScanResult.Error("Content scanner returned an empty response.")
            }

            val json = JSONObject(jsonString)
            val isMature = json.optBoolean("isMature", false)
            val confidence = json.optString("confidence", "medium").lowercase()
            val reason = json.optString("reason", "").trim().ifBlank {
                if (isMature) "Potential 18+ mature themes detected." else "Looks appropriate for all ages."
            }

            if (isMature && confidence != "low") {
                MatureScanResult.MatureDetected(confidence = confidence, reason = reason)
            } else {
                MatureScanResult.Safe(reason = reason)
            }
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "18+ content scan timed out after fallback attempt", e)
            MatureScanResult.Error("Automatic 18+ scan timed out. Please try again.")
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "18+ content scan failed", e)
            MatureScanResult.Error(e.localizedMessage ?: "Automatic 18+ scan failed.")
        } finally {
            bitmap?.recycle()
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
}
