package com.example.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone

@Keep
@IgnoreExtraProperties
data class LeaderboardEntry(
    @DocumentId val id: String = "",
    val weekId: String = "",
    val userId: String = "",
    val username: String = "",
    val avatarUrl: String = "",
    val tagline: String = "",
    val likeCount: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

/**
 * Display row combining direct leaderboard votes and likes received on the creator's
 * artworks published during that same UTC week.
 */
data class RankedLeaderboardEntry(
    val entry: LeaderboardEntry,
    val rank: Int,
    val artworkLikesThisWeek: Long,
    val isCurrentUser: Boolean,
    val hasVoted: Boolean
) {
    val totalLikes: Long get() = entry.likeCount + artworkLikesThisWeek
}

/**
 * Deterministic UTC ISO-week helper (resets every Monday at 00:00:00 UTC).
 * Works consistently across API 24–37 without java.time desugaring requirements.
 */
object WeeklyPeriodUtil {
    private const val DAY_MS = 86_400_000L
    private const val WEEK_MS = 7L * DAY_MS

    private fun utcCalendar(timeMs: Long): Calendar =
        Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
            firstDayOfWeek = Calendar.MONDAY
            minimalDaysInFirstWeek = 4
            timeInMillis = timeMs
        }

    /** Epoch millis of Monday 00:00:00.000 UTC for the week containing [timeMs]. */
    fun startOfWeekUtcMs(timeMs: Long = System.currentTimeMillis()): Long {
        val cal = utcCalendar(timeMs)
        cal.set(Calendar.HOUR_OF_DAY, 0)
        cal.set(Calendar.MINUTE, 0)
        cal.set(Calendar.SECOND, 0)
        cal.set(Calendar.MILLISECOND, 0)
        val dayOfWeek = cal.get(Calendar.DAY_OF_WEEK)
        val daysFromMonday = (dayOfWeek - Calendar.MONDAY + 7) % 7
        cal.add(Calendar.DAY_OF_MONTH, -daysFromMonday)
        return cal.timeInMillis
    }

    /** ISO week key in the form "YYYY-Www" (e.g. "2026-W53"). */
    fun weekIdForTime(timeMs: Long = System.currentTimeMillis()): String {
        val mondayMs = startOfWeekUtcMs(timeMs)
        // Anchor on Thursday of the same ISO week to obtain the true ISO week-year
        val thursdayCal = utcCalendar(mondayMs + 3L * DAY_MS)
        val isoYear = thursdayCal.get(Calendar.YEAR)
        val weekOfYear = thursdayCal.get(Calendar.WEEK_OF_YEAR)
        return String.format(Locale.US, "%04d-W%02d", isoYear, weekOfYear)
    }

    fun currentWeekId(nowMs: Long = System.currentTimeMillis()): String = weekIdForTime(nowMs)

    fun previousWeekId(nowMs: Long = System.currentTimeMillis()): String =
        weekIdForTime(startOfWeekUtcMs(nowMs) - DAY_MS)

    /** Returns (startInclusiveMs, endExclusiveMs) for a "YYYY-Www" week ID. */
    fun weekWindowMs(weekId: String, nowMs: Long = System.currentTimeMillis()): Pair<Long, Long> {
        val currentStart = startOfWeekUtcMs(nowMs)
        return when (weekId) {
            weekIdForTime(currentStart) -> currentStart to (currentStart + WEEK_MS)
            weekIdForTime(currentStart - DAY_MS) -> (currentStart - WEEK_MS) to currentStart
            else -> {
                val parsed = Regex("^(\\d{4})-W(\\d{2})$").matchEntire(weekId)
                if (parsed != null) {
                    val year = parsed.groupValues[1].toInt()
                    val week = parsed.groupValues[2].toInt()
                    val cal = utcCalendar(0L).apply {
                        set(Calendar.YEAR, year)
                        set(Calendar.MONTH, Calendar.JANUARY)
                        set(Calendar.DAY_OF_MONTH, 4)
                        set(Calendar.HOUR_OF_DAY, 0)
                        set(Calendar.MINUTE, 0)
                        set(Calendar.SECOND, 0)
                        set(Calendar.MILLISECOND, 0)
                    }
                    val jan4Start = startOfWeekUtcMs(cal.timeInMillis)
                    val start = jan4Start + (week - 1L) * WEEK_MS
                    start to (start + WEEK_MS)
                } else {
                    currentStart to (currentStart + WEEK_MS)
                }
            }
        }
    }

    /** Human-readable UTC range such as "Dec 28 – Jan 3". */
    fun dateRangeLabel(weekId: String, nowMs: Long = System.currentTimeMillis()): String {
        val (startMs, endExclusiveMs) = weekWindowMs(weekId, nowMs)
        val fmt = SimpleDateFormat("MMM d", Locale.US).apply {
            timeZone = TimeZone.getTimeZone("UTC")
        }
        val endInclusiveMs = endExclusiveMs - DAY_MS
        return "${fmt.format(Date(startMs))} – ${fmt.format(Date(endInclusiveMs))}"
    }

    /** Countdown until next Monday 00:00 UTC reset, e.g. "4d 18h" or "6h 25m". */
    fun resetCountdownLabel(nowMs: Long = System.currentTimeMillis()): String {
        val nextResetMs = startOfWeekUtcMs(nowMs) + WEEK_MS
        val remainingMs = (nextResetMs - nowMs).coerceAtLeast(0L)
        val totalMinutes = remainingMs / 60_000L
        val days = totalMinutes / (60L * 24L)
        val hours = (totalMinutes % (60L * 24L)) / 60L
        val mins = totalMinutes % 60L
        return when {
            days > 0L -> "${days}d ${hours}h"
            hours > 0L -> "${hours}h ${mins}m"
            else -> "${mins.coerceAtLeast(1L)}m"
        }
    }

    fun entryDocId(weekId: String, userId: String): String = "${weekId}_${userId}"
}
