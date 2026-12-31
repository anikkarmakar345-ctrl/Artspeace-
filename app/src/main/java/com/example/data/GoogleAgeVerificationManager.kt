package com.example.data

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.IntentSender
import android.util.Log
import com.example.model.AgeSafetyPolicy
import com.google.android.gms.auth.api.identity.AuthorizationRequest
import com.google.android.gms.auth.api.identity.Identity
import com.google.android.gms.common.api.Scope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.util.Calendar
import kotlin.coroutines.resume

sealed interface BirthdayAuthResult {
    data class Authorized(val accessToken: String) : BirthdayAuthResult
    data class NeedsConsent(val intentSender: IntentSender) : BirthdayAuthResult
    data class Failed(val message: String) : BirthdayAuthResult
}

sealed interface GoogleAgeCheckOutcome {
    data class VerifiedAdult(
        val birthYear: Long,
        val exactAge: Int,
        val statusLabel: String
    ) : GoogleAgeCheckOutcome

    data class VerifiedMinor(
        val birthYear: Long,
        val exactAge: Int,
        val statusLabel: String
    ) : GoogleAgeCheckOutcome

    data class Unavailable(val reason: String) : GoogleAgeCheckOutcome
}

/**
 * Verifies a user's age automatically via Google Identity Services AuthorizationClient
 * (`user.birthday.read` scope) and the Google People API across all Android devices and regions.
 * Never fabricates or simulates verification when a Google account has no birth year saved
 * or when authorization/network access fails.
 */
object GoogleAgeVerificationManager {
    private const val TAG = "GoogleAgeCheck"
    const val BIRTHDAY_SCOPE = "https://www.googleapis.com/auth/user.birthday.read"
    private const val PEOPLE_BIRTHDAY_ENDPOINT =
        "https://people.googleapis.com/v1/people/me?personFields=birthdays"

    /**
     * Requests an OAuth 2.0 access token for the user's Google birthday scope.
     * Returns [BirthdayAuthResult.NeedsConsent] if the user hasn't granted permission yet,
     * [BirthdayAuthResult.Authorized] if a token is immediately ready, or [BirthdayAuthResult.Failed].
     */
    suspend fun authorizeBirthdayAccess(activity: Activity): BirthdayAuthResult {
        return try {
            val request = AuthorizationRequest.builder()
                .setRequestedScopes(listOf(Scope(BIRTHDAY_SCOPE)))
                .build()

            suspendCancellableCoroutine { cont ->
                Identity.getAuthorizationClient(activity)
                    .authorize(request)
                    .addOnSuccessListener { result ->
                        if (!cont.isActive) return@addOnSuccessListener
                        when {
                            result.hasResolution() -> {
                                val pendingIntent = result.pendingIntent
                                if (pendingIntent != null) {
                                    cont.resume(BirthdayAuthResult.NeedsConsent(pendingIntent.intentSender))
                                } else {
                                    cont.resume(
                                        BirthdayAuthResult.Failed(
                                            "Could not open Google age confirmation prompt. Please try again."
                                        )
                                    )
                                }
                            }
                            !result.accessToken.isNullOrBlank() -> {
                                cont.resume(BirthdayAuthResult.Authorized(result.accessToken!!))
                            }
                            else -> {
                                cont.resume(
                                    BirthdayAuthResult.Failed(
                                        "Google did not return an authorization token. Please try again."
                                    )
                                )
                            }
                        }
                    }
                    .addOnFailureListener { error ->
                        if (!cont.isActive) return@addOnFailureListener
                        Log.w(TAG, "Google birthday authorization failed", error)
                        cont.resume(
                            BirthdayAuthResult.Failed(
                                "Google verification couldn't start. Check your Google sign-in and try again."
                            )
                        )
                    }
            }
        } catch (t: Throwable) {
            Log.w(TAG, "AuthorizationClient error", t)
            BirthdayAuthResult.Failed(
                "Google verification couldn't start on this device. Please try again later."
            )
        }
    }

    /**
     * Extracts the OAuth access token returned by the consent activity result intent.
     */
    fun extractAccessTokenFromIntent(context: Context, data: Intent?): String? {
        if (data == null) return null
        return try {
            val result = Identity.getAuthorizationClient(context)
                .getAuthorizationResultFromIntent(data)
            result.accessToken?.takeIf { it.isNotBlank() }
        } catch (t: Throwable) {
            Log.w(TAG, "Failed to read authorization result from intent", t)
            null
        }
    }

    /**
     * Queries the Google People API with the authorized bearer token and computes exact age
     * against today's date when month/day are available (otherwise uses birth year).
     */
    suspend fun fetchGoogleAge(accessToken: String): GoogleAgeCheckOutcome =
        withContext(Dispatchers.IO) {
            var connection: HttpURLConnection? = null
            try {
                val url = URL(PEOPLE_BIRTHDAY_ENDPOINT)
                connection = (url.openConnection() as HttpURLConnection).apply {
                    requestMethod = "GET"
                    connectTimeout = 10_000
                    readTimeout = 10_000
                    setRequestProperty("Authorization", "Bearer $accessToken")
                    setRequestProperty("Accept", "application/json")
                }

                val code = connection.responseCode
                val body = try {
                    val stream = if (code in 200..299) connection.inputStream else connection.errorStream
                    stream?.bufferedReader()?.use { it.readText() }.orEmpty()
                } catch (_: Throwable) {
                    ""
                }

                if (code !in 200..299) {
                    Log.w(TAG, "People API returned HTTP $code: $body")
                    val reason = when (code) {
                        401 -> "Google authorization expired. Tap Verify with Google to reconnect."
                        403 -> if (body.contains("SERVICE_DISABLED", ignoreCase = true) ||
                            body.contains("has not been used in project", ignoreCase = true) ||
                            body.contains("people.googleapis.com", ignoreCase = true)
                        ) {
                            "Google People API is not enabled for this app's Google Cloud project yet."
                        } else {
                            "Permission to read your Google birth date was denied. Tap Verify with Google to allow it."
                        }
                        else -> "Could not reach Google to confirm your age (HTTP $code). Please try again."
                    }
                    return@withContext GoogleAgeCheckOutcome.Unavailable(reason)
                }

                parseBirthdayResponse(body)
            } catch (t: Throwable) {
                Log.w(TAG, "People API birthday fetch failed", t)
                GoogleAgeCheckOutcome.Unavailable(
                    "Couldn't connect to Google to verify your age. Check your internet connection and try again."
                )
            } finally {
                connection?.disconnect()
            }
        }

    internal fun parseBirthdayResponse(jsonBody: String): GoogleAgeCheckOutcome {
        return try {
            val root = JSONObject(jsonBody)
            val birthdays = root.optJSONArray("birthdays")
                ?: return GoogleAgeCheckOutcome.Unavailable(
                    "Your Google account doesn't have a birth year saved. Add it in your Google Account settings to unlock 18+ features."
                )

            var chosenYear = 0
            var chosenMonth = 0
            var chosenDay = 0
            var chosenFromAccount = false

            for (i in 0 until birthdays.length()) {
                val entry = birthdays.optJSONObject(i) ?: continue
                val dateObj = entry.optJSONObject("date") ?: continue
                val year = dateObj.optInt("year", 0)
                if (year < AgeSafetyPolicy.MIN_BIRTH_YEAR) continue

                val sourceType = entry.optJSONObject("metadata")
                    ?.optJSONObject("source")
                    ?.optString("type", "")
                    .orEmpty()
                val isAccountSource = sourceType.equals("ACCOUNT", ignoreCase = true)

                if (chosenYear == 0 || (isAccountSource && !chosenFromAccount)) {
                    chosenYear = year
                    chosenMonth = dateObj.optInt("month", 0)
                    chosenDay = dateObj.optInt("day", 0)
                    chosenFromAccount = isAccountSource
                }
            }

            val today = Calendar.getInstance()
            val nowYear = today.get(Calendar.YEAR)
            if (chosenYear < AgeSafetyPolicy.MIN_BIRTH_YEAR || chosenYear > nowYear) {
                return GoogleAgeCheckOutcome.Unavailable(
                    "Your Google account doesn't have a birth year saved. Add it in your Google Account settings to unlock 18+ features."
                )
            }

            var exactAge = nowYear - chosenYear
            if (chosenMonth in 1..12 && chosenDay in 1..31) {
                val nowMonth = today.get(Calendar.MONTH) + 1
                val nowDay = today.get(Calendar.DAY_OF_MONTH)
                val hadBirthdayThisYear =
                    nowMonth > chosenMonth || (nowMonth == chosenMonth && nowDay >= chosenDay)
                if (!hadBirthdayThisYear) {
                    exactAge -= 1
                }
            }
            exactAge = exactAge.coerceAtLeast(0)

            // Firestore rules check year <= request.time.year() - 18.
            // If exactAge < 18 (e.g., birthday hasn't passed this year), store a year guaranteed < 18 in rules.
            val storedYear = if (exactAge >= AgeSafetyPolicy.MIN_ADULT_AGE) {
                chosenYear.toLong().coerceAtMost((nowYear - AgeSafetyPolicy.MIN_ADULT_AGE).toLong())
            } else {
                maxOf(chosenYear.toLong(), (nowYear - AgeSafetyPolicy.MIN_ADULT_AGE + 1).toLong())
            }

            if (exactAge >= AgeSafetyPolicy.MIN_ADULT_AGE) {
                GoogleAgeCheckOutcome.VerifiedAdult(
                    birthYear = storedYear,
                    exactAge = exactAge,
                    statusLabel = "18+ confirmed automatically by Google"
                )
            } else {
                GoogleAgeCheckOutcome.VerifiedMinor(
                    birthYear = storedYear,
                    exactAge = exactAge,
                    statusLabel = "Under 18 confirmed automatically by Google"
                )
            }
        } catch (t: Throwable) {
            Log.w(TAG, "Failed to parse Google birthday JSON", t)
            GoogleAgeCheckOutcome.Unavailable(
                "Couldn't read your birth year from Google. Please try again later."
            )
        }
    }
}
