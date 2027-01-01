package com.example.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioManager
import android.media.MediaPlayer
import android.net.Uri
import android.provider.OpenableColumns
import android.util.Log
import com.example.R
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.security.MessageDigest

/**
 * Lifecycle- and account-aware looping MediaPlayer manager for Artspace's background music.
 *
 * Rules:
 * - Background music only plays while a user or guest session is active (`activeUserId != null`).
 *   On the sign-in screen (or right after signing out), playback is stopped and released.
 * - Each account stores its own enabled toggle, volume, and custom audio file so switching
 *   accounts preserves every account's previously selected song independently.
 */
object BackgroundMusicManager {
    private const val TAG = "BackgroundMusicManager"
    private const val PREFS_NAME = "artspace_sound_prefs"
    private const val KEY_MUSIC_ENABLED_PREFIX = "music_enabled_"
    private const val KEY_MUSIC_VOLUME_PREFIX = "music_volume_"
    private const val KEY_CUSTOM_TRACK_NAME_PREFIX = "custom_music_name_"
    private const val CUSTOM_AUDIO_DIR = "bgm_tracks"
    private const val CUSTOM_AUDIO_PREFIX = "custom_bgm_"
    private const val TEMP_AUDIO_PREFIX = "custom_bgm_tmp_"
    private const val DEFAULT_VOLUME = 0.42f
    private const val MAX_CUSTOM_AUDIO_BYTES = 50L * 1024L * 1024L

    private val _musicEnabled = MutableStateFlow(false)
    val musicEnabled: StateFlow<Boolean> = _musicEnabled.asStateFlow()

    private val _musicVolume = MutableStateFlow(DEFAULT_VOLUME)
    val musicVolume: StateFlow<Float> = _musicVolume.asStateFlow()

    private val _customTrackName = MutableStateFlow<String?>(null)
    val customTrackName: StateFlow<String?> = _customTrackName.asStateFlow()

    @Volatile
    private var initialized = false
    @Volatile
    private var activeUserId: String? = null
    private var appContext: Context? = null
    private var mediaPlayer: MediaPlayer? = null
    private var isPrepared = false
    private var isAppInForeground = false
    private var pauseRefCount = 0

    fun init(context: Context) {
        if (initialized) return
        appContext = context.applicationContext
        initialized = true
    }

    /**
     * Binds background music state and playback to [userId], or stops and releases playback
     * completely when [userId] is null/blank (signed-out / sign-in screen).
     */
    fun setActiveUser(context: Context, userId: String?) {
        val ctx = context.applicationContext
        init(ctx)
        val normalized = userId?.trim()?.takeIf { it.isNotEmpty() }

        if (normalized == null) {
            activeUserId = null
            releasePlayerOnly()
            _musicEnabled.value = false
            _musicVolume.value = DEFAULT_VOLUME
            _customTrackName.value = null
            return
        }

        if (normalized == activeUserId) {
            syncPlayback()
            return
        }

        // Stop the previous account's player immediately before loading the new account's track.
        releasePlayerOnly()
        activeUserId = normalized
        loadPreferencesForUser(ctx, normalized)
        syncPlayback()
    }

    /**
     * Removes saved background music preferences and custom audio file for a deleted account.
     */
    fun clearUserMusicData(context: Context, userId: String) {
        val ctx = context.applicationContext
        val normalized = userId.trim().takeIf { it.isNotEmpty() } ?: return
        val key = userStorageKey(normalized)
        runCatching {
            val file = customAudioFile(ctx, normalized)
            if (file.exists()) file.delete()
        }
        ctx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .remove("$KEY_MUSIC_ENABLED_PREFIX$key")
            .remove("$KEY_MUSIC_VOLUME_PREFIX$key")
            .remove("$KEY_CUSTOM_TRACK_NAME_PREFIX$key")
            .apply()
        if (activeUserId == normalized) {
            releasePlayerOnly()
            _customTrackName.value = null
            _musicEnabled.value = false
            _musicVolume.value = DEFAULT_VOLUME
        }
    }

    private fun loadPreferencesForUser(ctx: Context, userId: String) {
        val key = userStorageKey(userId)
        val prefs = ctx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        _musicEnabled.value = prefs.getBoolean("$KEY_MUSIC_ENABLED_PREFIX$key", true)
        _musicVolume.value = prefs.getFloat("$KEY_MUSIC_VOLUME_PREFIX$key", DEFAULT_VOLUME)
            .coerceIn(0.05f, 1.0f)
        val savedName = prefs.getString("$KEY_CUSTOM_TRACK_NAME_PREFIX$key", null)
        val customFile = customAudioFile(ctx, userId)
        _customTrackName.value = if (!savedName.isNullOrBlank() && customFile.exists() && customFile.length() > 0L) {
            savedName
        } else {
            null
        }
    }

    internal fun userStorageKey(userId: String): String {
        val digest = MessageDigest.getInstance("SHA-256")
            .digest(userId.trim().toByteArray(Charsets.UTF_8))
        return digest.take(12).joinToString("") { "%02x".format(it) }
    }

    private fun customAudioDir(context: Context): File {
        val dir = File(context.filesDir, CUSTOM_AUDIO_DIR)
        if (!dir.exists()) {
            dir.mkdirs()
        }
        return dir
    }

    private fun customAudioFile(context: Context, userId: String): File =
        File(customAudioDir(context), "$CUSTOM_AUDIO_PREFIX${userStorageKey(userId)}")

    fun setMusicEnabled(context: Context, enabled: Boolean) {
        init(context)
        val userId = activeUserId ?: return
        val key = userStorageKey(userId)
        _musicEnabled.value = enabled
        context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putBoolean("$KEY_MUSIC_ENABLED_PREFIX$key", enabled)
            .apply()
        syncPlayback()
    }

    fun setMusicVolume(context: Context, volume: Float) {
        init(context)
        val userId = activeUserId ?: return
        val key = userStorageKey(userId)
        val clamped = volume.coerceIn(0.05f, 1.0f)
        _musicVolume.value = clamped
        context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putFloat("$KEY_MUSIC_VOLUME_PREFIX$key", clamped)
            .apply()
        try {
            mediaPlayer?.setVolume(clamped, clamped)
        } catch (_: IllegalStateException) {
            // Ignored if player is transitioning state
        }
    }

    /**
     * Copies a user-selected audio file from the system picker into internal storage scoped
     * to the active account, verifies it can be decoded by MediaPlayer, and activates it.
     */
    suspend fun setCustomTrackFromUri(context: Context, uri: Uri): Result<String> {
        val ctx = context.applicationContext
        init(ctx)
        val targetUserId = activeUserId
            ?: return Result.failure(IllegalStateException("Please sign in to choose background music."))
        val targetKey = userStorageKey(targetUserId)

        val copyResult = withContext(Dispatchers.IO) {
            runCatching {
                val (displayName, reportedSize) = queryAudioMetadata(ctx, uri)
                if (reportedSize > MAX_CUSTOM_AUDIO_BYTES) {
                    throw IllegalArgumentException("Audio file is too large (max 50 MB).")
                }

                val tempFile = File(customAudioDir(ctx), "$TEMP_AUDIO_PREFIX${targetKey}_${System.nanoTime()}")
                if (tempFile.exists()) tempFile.delete()

                val resolver = ctx.contentResolver
                val inputStream = resolver.openInputStream(uri)
                    ?: throw IllegalStateException("Could not open the selected audio file.")

                var totalCopied = 0L
                inputStream.use { input ->
                    FileOutputStream(tempFile).use { output ->
                        val buffer = ByteArray(16 * 1024)
                        while (true) {
                            val read = input.read(buffer)
                            if (read <= 0) break
                            totalCopied += read
                            if (totalCopied > MAX_CUSTOM_AUDIO_BYTES) {
                                tempFile.delete()
                                throw IllegalArgumentException("Audio file is too large (max 50 MB).")
                            }
                            output.write(buffer, 0, read)
                        }
                    }
                }

                if (totalCopied == 0L) {
                    tempFile.delete()
                    throw IllegalStateException("The selected audio file appears empty.")
                }

                // Verify MediaPlayer can decode this audio format before swapping it in.
                val validator = MediaPlayer()
                try {
                    validator.setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_MEDIA)
                            .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                            .build()
                    )
                    validator.setDataSource(tempFile.absolutePath)
                    validator.prepare()
                } catch (e: Exception) {
                    tempFile.delete()
                    throw IllegalArgumentException("This audio format isn't supported on this device.", e)
                } finally {
                    try {
                        validator.release()
                    } catch (_: Exception) {
                    }
                }

                val targetFile = customAudioFile(ctx, targetUserId)
                if (targetFile.exists()) targetFile.delete()
                if (!tempFile.renameTo(targetFile)) {
                    tempFile.copyTo(targetFile, overwrite = true)
                    tempFile.delete()
                }

                val cleanName = displayName
                    ?.substringBeforeLast('.')
                    ?.trim()
                    ?.takeIf { it.isNotEmpty() }
                    ?: "Custom Audio"

                ctx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                    .edit()
                    .putString("$KEY_CUSTOM_TRACK_NAME_PREFIX$targetKey", cleanName)
                    .putBoolean("$KEY_MUSIC_ENABLED_PREFIX$targetKey", true)
                    .apply()

                cleanName
            }
        }

        return copyResult.onSuccess { cleanName ->
            if (activeUserId == targetUserId) {
                _customTrackName.value = cleanName
                _musicEnabled.value = true
                reloadPlayer()
            }
        }
    }

    fun clearCustomTrack(context: Context, userId: String? = activeUserId) {
        val ctx = context.applicationContext
        init(ctx)
        val targetUserId = userId?.trim()?.takeIf { it.isNotEmpty() } ?: return
        val targetKey = userStorageKey(targetUserId)
        runCatching {
            val file = customAudioFile(ctx, targetUserId)
            if (file.exists()) file.delete()
        }
        ctx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .remove("$KEY_CUSTOM_TRACK_NAME_PREFIX$targetKey")
            .apply()
        if (activeUserId == targetUserId) {
            _customTrackName.value = null
            reloadPlayer()
        }
    }

    private fun queryAudioMetadata(context: Context, uri: Uri): Pair<String?, Long> {
        var name: String? = null
        var size = -1L
        runCatching {
            context.contentResolver.query(
                uri,
                arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE),
                null,
                null,
                null
            )?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val nameIdx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    val sizeIdx = cursor.getColumnIndex(OpenableColumns.SIZE)
                    if (nameIdx >= 0 && !cursor.isNull(nameIdx)) {
                        name = cursor.getString(nameIdx)
                    }
                    if (sizeIdx >= 0 && !cursor.isNull(sizeIdx)) {
                        size = cursor.getLong(sizeIdx)
                    }
                }
            }
        }
        return name to size
    }

    private fun reloadPlayer() {
        val savedPauseCount = pauseRefCount
        releasePlayerOnly()
        pauseRefCount = savedPauseCount
        syncPlayback()
    }

    fun onAppResume() {
        isAppInForeground = true
        syncPlayback()
    }

    fun onAppPause() {
        isAppInForeground = false
        pauseSafely()
    }

    fun pushTemporaryPause() {
        pauseRefCount++
        pauseSafely()
    }

    fun popTemporaryPause() {
        pauseRefCount = (pauseRefCount - 1).coerceAtLeast(0)
        syncPlayback()
    }

    private fun shouldPlay(): Boolean {
        if (!initialized || activeUserId.isNullOrBlank() || !_musicEnabled.value || !isAppInForeground || pauseRefCount > 0) {
            return false
        }
        val ctx = appContext ?: return false
        val audioManager = ctx.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
        return audioManager == null || audioManager.ringerMode == AudioManager.RINGER_MODE_NORMAL
    }

    private fun ensurePlayer(): MediaPlayer? {
        mediaPlayer?.let { return it }
        val ctx = appContext ?: return null
        val playerUserId = activeUserId ?: return null
        return try {
            val attrs = AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_MEDIA)
                .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                .build()
            val player = MediaPlayer().apply {
                setAudioAttributes(attrs)
                val customFile = customAudioFile(ctx, playerUserId)
                val useCustom = _customTrackName.value != null && customFile.exists() && customFile.length() > 0L
                if (useCustom) {
                    setDataSource(customFile.absolutePath)
                } else {
                    val afd = ctx.resources.openRawResourceFd(R.raw.bgm_peaceful_gallery)
                    afd.use {
                        setDataSource(it.fileDescriptor, it.startOffset, it.length)
                    }
                }
                isLooping = true
                val vol = _musicVolume.value
                setVolume(vol, vol)
                setOnPreparedListener { mp ->
                    if (mediaPlayer !== mp) return@setOnPreparedListener
                    isPrepared = true
                    if (shouldPlay()) {
                        try {
                            mp.start()
                        } catch (_: IllegalStateException) {
                        }
                    }
                }
                setOnErrorListener { mp, what, extra ->
                    Log.w(TAG, "MediaPlayer error: what=$what extra=$extra")
                    if (mediaPlayer !== mp) return@setOnErrorListener true
                    if (_customTrackName.value != null) {
                        // Fall back cleanly to default track if a custom audio file fails during playback.
                        clearCustomTrack(ctx, playerUserId)
                    } else {
                        releasePlayerOnly()
                    }
                    true
                }
                prepareAsync()
            }
            mediaPlayer = player
            isPrepared = false
            player
        } catch (e: Exception) {
            Log.w(TAG, "Failed to initialize background music", e)
            if (_customTrackName.value != null) {
                clearCustomTrack(ctx, playerUserId)
            }
            null
        }
    }

    private fun syncPlayback() {
        if (shouldPlay()) {
            val player = ensurePlayer() ?: return
            if (isPrepared) {
                try {
                    val vol = _musicVolume.value
                    player.setVolume(vol, vol)
                    if (!player.isPlaying) {
                        player.start()
                    }
                } catch (_: IllegalStateException) {
                }
            }
        } else {
            pauseSafely()
        }
    }

    private fun pauseSafely() {
        val player = mediaPlayer ?: return
        if (!isPrepared) return
        try {
            if (player.isPlaying) {
                player.pause()
            }
        } catch (_: IllegalStateException) {
        }
    }

    private fun releasePlayerOnly() {
        val player = mediaPlayer
        mediaPlayer = null
        isPrepared = false
        if (player == null) return
        try {
            player.stop()
        } catch (_: Exception) {
        }
        try {
            player.release()
        } catch (_: Exception) {
        }
    }

    fun release() {
        activeUserId = null
        releasePlayerOnly()
        pauseRefCount = 0
        _musicEnabled.value = false
        _customTrackName.value = null
    }
}
