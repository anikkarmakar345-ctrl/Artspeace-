package com.example.model

/**
 * Pure relevance ranker that selects related artworks to show beneath an opened post
 * based on shared hashtags, category, creator, keywords, AI disclosure, and media type.
 */
object RelatedArtworkFinder {

    private val stopWords = setOf(
        "with", "from", "that", "this", "into", "your", "about", "under", "over",
        "very", "have", "been", "were", "their", "them", "they", "will", "just",
        "some", "more", "most", "also", "than", "then", "when", "what", "made",
        "using", "free", "artwork", "piece", "study", "image", "photo", "post"
    )

    private fun extractKeywords(text: String): Set<String> =
        text.lowercase()
            .split(Regex("[^a-z0-9]+"))
            .filter { it.length >= 4 && it !in stopWords }
            .toSet()

    fun findRelated(
        target: ArtworkItem,
        candidates: List<ArtworkItem>,
        limit: Int = 12
    ): List<ArtworkItem> {
        if (candidates.isEmpty() || limit <= 0) return emptyList()

        val targetTags = target.hashtags
            .map { HashtagHelper.normalizeTag(it) }
            .filter { it.isNotEmpty() }
            .toSet()
        val targetKeywords = extractKeywords("${target.title} ${target.description}")

        return candidates
            .asSequence()
            .filter { it.id != target.id }
            .distinctBy { it.id }
            .map { item ->
                var score = 0

                if (item.category.equals(target.category, ignoreCase = true)) {
                    score += 10
                }

                if (targetTags.isNotEmpty() && item.hashtags.isNotEmpty()) {
                    val itemTags = item.hashtags
                        .map { HashtagHelper.normalizeTag(it) }
                        .filter { it.isNotEmpty() }
                        .toSet()
                    score += targetTags.intersect(itemTags).size * 6
                }

                if (item.creatorId.isNotBlank() && item.creatorId == target.creatorId) {
                    score += 4
                }

                if (item.isVideo == target.isVideo && target.isVideo) {
                    score += 2
                }

                if (item.madeWithAi == target.madeWithAi) {
                    score += 1
                }

                if (targetKeywords.isNotEmpty()) {
                    val itemKeywords = extractKeywords("${item.title} ${item.description}")
                    val sharedKeywords = targetKeywords.intersect(itemKeywords).size.coerceAtMost(5)
                    score += sharedKeywords * 2
                }

                item to score
            }
            .sortedWith(
                compareByDescending<Pair<ArtworkItem, Int>> { it.second }
                    .thenByDescending { it.first.likeCount }
                    .thenByDescending { it.first.createdAt?.seconds ?: 0L }
            )
            .take(limit)
            .map { it.first }
            .toList()
    }
}
