package com.example.model

import com.google.firebase.Timestamp
import java.util.Calendar
import java.util.TimeZone
import kotlin.math.pow
import kotlin.random.Random

/**
 * Ordering helper for the Home feed:
 * - On initial load (shuffleSeed == 0L): surfaces today's uploads first (newest first),
 *   followed by earlier community uploads and curated showcase artwork.
 * - On manual refresh (shuffleSeed != 0L): runs a view-weighted random shuffle across
 *   EVERY post (today + earlier + showcase), favoring posts the user views most frequently.
 */
object HomeFeedOrdering {

    fun startOfTodayEpochMs(
        nowMs: Long = System.currentTimeMillis(),
        timeZone: TimeZone = TimeZone.getDefault()
    ): Long {
        val calendar = Calendar.getInstance(timeZone).apply {
            timeInMillis = nowMs
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        return calendar.timeInMillis
    }

    fun isUploadedToday(
        artwork: ArtworkItem,
        todayStartMs: Long = startOfTodayEpochMs()
    ): Boolean {
        if (artwork.isShowcase) return false
        val createdMs = artwork.createdAt?.toDate()?.time ?: return false
        return createdMs >= todayStartMs
    }

    fun countUploadedToday(
        artworks: List<ArtworkItem>,
        todayStartMs: Long = startOfTodayEpochMs()
    ): Int = artworks.count { isUploadedToday(it, todayStartMs) }

    fun sortTodayFirst(
        communityItems: List<ArtworkItem>,
        showcaseItems: List<ArtworkItem>,
        todayStartMs: Long = startOfTodayEpochMs(),
        showcaseShuffleSeed: Long = 0L,
        viewCounts: Map<String, Int> = emptyMap()
    ): List<ArtworkItem> {
        if (showcaseShuffleSeed != 0L) {
            return sortWeightedRandom(
                allItems = communityItems + showcaseItems,
                viewCounts = viewCounts,
                seed = showcaseShuffleSeed,
                todayStartMs = todayStartMs
            )
        }

        val newestComparator = compareByDescending<ArtworkItem> {
            it.createdAt ?: Timestamp(0, 0)
        }.thenBy { it.id }

        val (todayUploads, earlierUploads) = communityItems.partition {
            isUploadedToday(it, todayStartMs)
        }

        val sortedToday = todayUploads.sortedWith(newestComparator)
        val sortedEarlier = earlierUploads.sortedWith(newestComparator)
        return sortedToday + sortedEarlier + showcaseItems
    }

    /**
     * Efraimidis–Spirakis weighted random shuffle across all posts.
     * Posts viewed more frequently receive higher weight so they appear earlier more often
     * while every single post still shuffles randomly on each refresh.
     */
    fun sortWeightedRandom(
        allItems: List<ArtworkItem>,
        viewCounts: Map<String, Int>,
        seed: Long,
        todayStartMs: Long = startOfTodayEpochMs()
    ): List<ArtworkItem> {
        if (allItems.size <= 1) return allItems
        val random = Random(seed)
        return allItems
            .map { item ->
                val views = (viewCounts[item.id] ?: 0).coerceAtLeast(0)
                val todayBoost = if (isUploadedToday(item, todayStartMs)) 0.45 else 0.0
                val weight = (1.0 + views * 1.65 + todayBoost).coerceAtLeast(1.0)
                val u = random.nextDouble().coerceIn(1e-9, 1.0)
                val score = u.pow(1.0 / weight)
                score to item
            }
            .sortedByDescending { it.first }
            .map { it.second }
    }
}
