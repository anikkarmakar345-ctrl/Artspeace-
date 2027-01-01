package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.audio.BackgroundMusicManager
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class BackgroundMusicManagerTest {

    private lateinit var context: Context

    @Before
    fun setup() {
        context = ApplicationProvider.getApplicationContext()
        context.getSharedPreferences("artspace_sound_prefs", Context.MODE_PRIVATE).edit().clear().commit()
        File(context.filesDir, "bgm_tracks").deleteRecursively()
        BackgroundMusicManager.release()
        BackgroundMusicManager.init(context)
    }

    private fun seedCustomTrack(userId: String, trackName: String) {
        val key = BackgroundMusicManager.userStorageKey(userId)
        val dir = File(context.filesDir, "bgm_tracks").apply { mkdirs() }
        File(dir, "custom_bgm_$key").writeBytes(byteArrayOf(1, 2, 3, 4))
        context.getSharedPreferences("artspace_sound_prefs", Context.MODE_PRIVATE)
            .edit()
            .putString("custom_music_name_$key", trackName)
            .putBoolean("music_enabled_$key", true)
            .commit()
    }

    @Test
    fun `music is off when signed out and restores each account track independently`() {
        // Signed out initially -> background music must be off
        BackgroundMusicManager.setActiveUser(context, null)
        assertFalse(BackgroundMusicManager.musicEnabled.value)
        assertNull(BackgroundMusicManager.customTrackName.value)

        // Account A chooses Song A and custom volume
        seedCustomTrack("uid_alice", "Ocean Dreams")
        BackgroundMusicManager.setActiveUser(context, "uid_alice")
        BackgroundMusicManager.setMusicVolume(context, 0.73f)
        assertTrue(BackgroundMusicManager.musicEnabled.value)
        assertEquals("Ocean Dreams", BackgroundMusicManager.customTrackName.value)
        assertEquals(0.73f, BackgroundMusicManager.musicVolume.value, 0.001f)

        // Sign out -> music automatically turns off and clears active track
        BackgroundMusicManager.setActiveUser(context, null)
        assertFalse(BackgroundMusicManager.musicEnabled.value)
        assertNull(BackgroundMusicManager.customTrackName.value)

        // Account B signs in -> starts with its own default state, not Alice's song
        BackgroundMusicManager.setActiveUser(context, "uid_bob")
        assertTrue(BackgroundMusicManager.musicEnabled.value)
        assertNull(BackgroundMusicManager.customTrackName.value)

        // Account B chooses Song B and lowers volume
        seedCustomTrack("uid_bob", "Night Lo-Fi")
        BackgroundMusicManager.setActiveUser(context, null)
        BackgroundMusicManager.setActiveUser(context, "uid_bob")
        BackgroundMusicManager.setMusicVolume(context, 0.25f)
        assertEquals("Night Lo-Fi", BackgroundMusicManager.customTrackName.value)
        assertEquals(0.25f, BackgroundMusicManager.musicVolume.value, 0.001f)

        // Sign out of B -> music off again
        BackgroundMusicManager.setActiveUser(context, null)
        assertFalse(BackgroundMusicManager.musicEnabled.value)
        assertNull(BackgroundMusicManager.customTrackName.value)

        // Sign back into A -> Alice's original song and volume are restored
        BackgroundMusicManager.setActiveUser(context, "uid_alice")
        assertTrue(BackgroundMusicManager.musicEnabled.value)
        assertEquals("Ocean Dreams", BackgroundMusicManager.customTrackName.value)
        assertEquals(0.73f, BackgroundMusicManager.musicVolume.value, 0.001f)

        // Toggling music off on A does not affect B
        BackgroundMusicManager.setMusicEnabled(context, false)
        assertFalse(BackgroundMusicManager.musicEnabled.value)
        BackgroundMusicManager.setActiveUser(context, "uid_bob")
        assertTrue(BackgroundMusicManager.musicEnabled.value)
        assertEquals("Night Lo-Fi", BackgroundMusicManager.customTrackName.value)

        // Clearing B's data leaves A intact
        BackgroundMusicManager.clearUserMusicData(context, "uid_bob")
        assertNull(BackgroundMusicManager.customTrackName.value)
        BackgroundMusicManager.setActiveUser(context, "uid_alice")
        assertEquals("Ocean Dreams", BackgroundMusicManager.customTrackName.value)
        assertFalse(BackgroundMusicManager.musicEnabled.value)
    }
}
