package com.example

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import android.media.ExifInterface
import androidx.test.core.app.ApplicationProvider
import com.example.data.ArtspaceDownloadProvenance
import com.example.model.ArtworkItem
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.ByteArrayOutputStream
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ArtspaceDownloadProvenanceTest {

    private fun sampleArtwork() = ArtworkItem(
        id = "curated_anime_042",
        title = "Starlight Samurai!",
        description = "Anime illustration sample",
        creatorId = "creator_hina",
        creatorUsername = "HinaDraws",
        category = "Anime Art",
        isShowcase = true
    )

    @Test
    fun `filenames are prefixed with Artspace and gallery description credits creator`() {
        val artwork = sampleArtwork()
        val imgName = ArtspaceDownloadProvenance.buildArtspaceFileName(artwork.title, isVideo = false, timestampMs = 123456L)
        val vidName = ArtspaceDownloadProvenance.buildArtspaceFileName("My Reel", isVideo = true, timestampMs = 999L)

        assertEquals("Artspace_Starlight_Samurai_123456.jpg", imgName)
        assertEquals("Artspace_My_Reel_999.mp4", vidName)

        val description = ArtspaceDownloadProvenance.buildGalleryDescription(artwork)
        assertTrue(description.contains("Artspace"))
        assertTrue(description.contains("HinaDraws"))
    }

    @Test
    fun `provenance metadata embeds verifiable Artspace tags and SHA-256 hash into JPEG`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val artwork = sampleArtwork()

        val bitmap = Bitmap.createBitmap(640, 800, Bitmap.Config.ARGB_8888).apply {
            eraseColor(Color.rgb(220, 230, 240))
        }
        val rawOut = ByteArrayOutputStream()
        bitmap.compress(Bitmap.CompressFormat.JPEG, 90, rawOut)
        bitmap.recycle()

        val originalBytes = rawOut.toByteArray()
        val stampedBytes = ArtspaceDownloadProvenance.stampAndEmbedProvenance(
            context = context,
            sourceBytes = originalBytes,
            artwork = artwork,
            downloadedAtMs = 1_735_750_000_000L
        )
        assertTrue(stampedBytes.isNotEmpty())

        val outFile = File.createTempFile("verify_artspace_", ".jpg", context.cacheDir)
        try {
            outFile.writeBytes(stampedBytes)

            val originalDecoded = android.graphics.BitmapFactory.decodeByteArray(originalBytes, 0, originalBytes.size)
            val savedDecoded = android.graphics.BitmapFactory.decodeByteArray(stampedBytes, 0, stampedBytes.size)
            try {
                // Bottom-right area must remain identical (no visible watermark)
                assertEquals(
                    originalDecoded.getPixel(610, 770),
                    savedDecoded.getPixel(610, 770)
                )
            } finally {
                originalDecoded.recycle()
                savedDecoded.recycle()
            }

            val exif = ExifInterface(outFile.absolutePath)

            assertEquals("Artspace App", exif.getAttribute(ExifInterface.TAG_MAKE))
            assertTrue(exif.getAttribute(ExifInterface.TAG_SOFTWARE).orEmpty().contains("Artspace App"))
            assertTrue(exif.getAttribute(ExifInterface.TAG_SOFTWARE).orEmpty().contains(BuildConfig.APPLICATION_ID))
            assertEquals("HinaDraws", exif.getAttribute(ExifInterface.TAG_ARTIST))
            assertTrue(exif.getAttribute(ExifInterface.TAG_COPYRIGHT).orEmpty().contains("Artspace App"))
            assertTrue(exif.getAttribute(ExifInterface.TAG_IMAGE_DESCRIPTION).orEmpty().contains("Starlight Samurai!"))

            val parsed = ArtspaceDownloadProvenance.readProvenance(outFile)
            assertNotNull("Expected valid Artspace provenance JSON", parsed)
            assertEquals("Artspace", parsed!!.getString("app"))
            assertEquals(BuildConfig.APPLICATION_ID, parsed.getString("pkg"))
            assertEquals("curated_anime_042", parsed.getString("postId"))
            assertEquals("HinaDraws", parsed.getString("creator"))
            assertEquals(64, parsed.getString("proof").length)
        } finally {
            outFile.delete()
        }
    }
}
