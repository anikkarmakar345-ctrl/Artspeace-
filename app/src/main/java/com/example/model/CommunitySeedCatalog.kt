package com.example.model

import android.content.Context
import android.util.Log
import androidx.annotation.DrawableRes
import com.example.R
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import org.json.JSONArray
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Loads 2,200 completely distinct curated gallery artworks from assets/curated_artworks.json
 * (782 open-access CC0 works from the Cleveland Museum of Art, 218 unique Picsum photographs,
 * 200 curated original scenery anime wallpapers, and 1,000 curated SFW anime illustrations
 * across One Piece, Dragon Ball, Attack on Titan, Naruto, Demon Slayer, Jujutsu Kaisen, and more)
 * off the main thread so startup stays instant and every post has its own unique image, title,
 * creator, hashtags, and description.
 */
object CommunitySeedCatalog {

    private const val TAG = "CommunitySeedCatalog"
    private const val ASSET_FILE = "curated_artworks.json"

    private val drawablesByKey: Map<String, Int> = mapOf(
        "terracotta_arch" to R.drawable.img_art_terracotta_arch,
        "anime_lantern_alley" to R.drawable.art_anime_lantern_alley,
        "minimal_dunes_wallpaper" to R.drawable.art_minimal_dunes_wallpaper,
        "ceramic_still_life" to R.drawable.img_art_ceramic_still_life,
        "coffee_cafe_illustration" to R.drawable.art_coffee_cafe_illustration,
        "sculptural_3d_forms" to R.drawable.art_sculptural_3d_forms,
        "botanical_sketch" to R.drawable.img_art_botanical_sketch,
        "cozy_gaming_desk" to R.drawable.art_cozy_gaming_desk,
        "cinematic_train_window" to R.drawable.art_cinematic_train_window,
        "misty_hills" to R.drawable.img_art_misty_hills,
        "artist_hands_sketch" to R.drawable.art_artist_hands_sketch,
        "golden_forest_stream" to R.drawable.art_golden_forest_stream,
        "vintage_camera_reel" to R.drawable.art_vintage_camera_reel
    )

    private val loadAttempted = AtomicBoolean(false)

    private val _postsFlow = MutableStateFlow<List<ArtworkItem>>(emptyList())
    val postsFlow: StateFlow<List<ArtworkItem>> = _postsFlow.asStateFlow()

    @Volatile
    private var descriptionsById: Map<String, String> = emptyMap()

    val loadedPosts: List<ArtworkItem>
        get() = _postsFlow.value

    suspend fun ensureLoaded(context: Context) {
        if (!loadAttempted.compareAndSet(false, true)) return
        val appContext = context.applicationContext
        val parsed = withContext(Dispatchers.IO) {
            parseCatalogAsset(appContext)
        }
        if (parsed.isNotEmpty()) {
            descriptionsById = parsed.associate { it.id to it.description }
            _postsFlow.value = parsed
        } else {
            loadAttempted.set(false)
        }
    }

    private fun parseCatalogAsset(context: Context): List<ArtworkItem> {
        return try {
            val raw = context.assets.open(ASSET_FILE).bufferedReader(Charsets.UTF_8).use { it.readText() }
            val array = JSONArray(raw)
            val result = ArrayList<ArtworkItem>(array.length())
            for (i in 0 until array.length()) {
                val obj = array.getJSONObject(i)
                val id = obj.getString("id")
                val creatorName = obj.optString("c", "Artist").ifBlank { "Artist" }
                val creatorSlug = creatorName.lowercase().replace(Regex("[^a-z0-9]+"), "_").trim('_').ifBlank { "archive" }
                val title = obj.optString("t", "Untitled Study").ifBlank { "Untitled Study" }
                val description = obj.optString("d", "")
                val category = obj.optString("k", ArtCategory.OTHER.label)
                val imageUrl = obj.optString("u", "")
                val ratio = obj.optDouble("r", 0.75).toFloat().coerceIn(0.56f, 1.78f)
                val likes = obj.optLong("l", 24L)
                val saves = obj.optLong("s", 10L)
                val tagsJson = obj.optJSONArray("h")
                val hashtags = if (tagsJson != null && tagsJson.length() > 0) {
                    buildList(tagsJson.length()) {
                        for (tIdx in 0 until tagsJson.length()) {
                            val normalized = HashtagHelper.normalizeTag(tagsJson.optString(tIdx, ""))
                            if (normalized.isNotEmpty()) add(normalized)
                        }
                    }.distinct().take(10)
                } else {
                    emptyList()
                }

                if (imageUrl.startsWith("https://")) {
                    result.add(
                        ArtworkItem(
                            id = id,
                            creatorId = "curated_$creatorSlug",
                            creatorUsername = creatorName,
                            title = title,
                            description = description,
                            category = category,
                            imageUrl = imageUrl,
                            aspectRatio = ratio,
                            hashtags = hashtags,
                            likeCount = likes,
                            saveCount = saves,
                            isShowcase = true,
                            showcaseKey = id
                        )
                    )
                }
            }
            result
        } catch (e: Exception) {
            Log.w(TAG, "Failed to load $ASSET_FILE", e)
            emptyList()
        }
    }

    @DrawableRes
    fun drawableForKey(key: String): Int? = drawablesByKey[key]

    fun descriptionForKey(key: String): String? = descriptionsById[key]
}
