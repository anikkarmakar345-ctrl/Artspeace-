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

/**
 * Lifecycle-aware looping MediaPlayer manager for Artspace's background music.
 * Supports both the bundled peaceful gallery loop and a user-selected audio file from the
 * device's audio gallery/files (copied safely into internal app storage).
 */
object BackgroundMusicManager {
    private const val TAG = "BackgroundMusicManager"
    private const val PREFS_NAME = "artspace_sound_prefs"
    private const val KEY_MUSIC_ENABLED = "music_enabled"
    private const val KEY_MUSIC_VOLUME = "music_volume"
    private const val KEY_CUSTOM_TRACK_NAME = "custom_music_name"
    private const val CUSTOM_AUDIO_FILENAME = "custom_bgm_audio"
    private const val TEMP_AUDIO_FILENAME = "custom_bgm_audio_tmp"
    private const val DEFAULT_VOLUME = 0.42f
    private const val MAX_CUSTOM_AUDIO_BYTES = 50L * 1024L * 1024L

    private val _musicEnabled = MutableStateFlow(true)
    val musicEnabled: StateFlow<Boolean> = _musicEnabled.asStateFlow()

    private val _musicVolume = MutableStateFlow(DEFAULT_VOLUME)
    val musicVolume: StateFlow<Float> = _musicVolume.asStateFlow()

    private val _customTrackName = MutableStateFlow<String?>(null)
    val customTrackName: StateFlow<String?> = _customTrackName.asStateFlow()

    @Volatile
    private var initialized = false
    private var appContext: Context? = null
    private var mediaPlayer: MediaPlayer? = null
    private var isPrepared = false
    private var isAppInForeground = false
    private var pauseRefCount = 0

    fun init(context: Context) {
        if (initialized) return
        val ctx = context.applicationContext
        appContext = ctx
        val prefs = ctx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        _musicEnabled.value = prefs.getBoolean(KEY_MUSIC_ENABLED, true)
        _musicVolume.value = prefs.getFloat(KEY_MUSIC_VOLUME, DEFAULT_VOLUME).coerceIn(0.05f, 1.0f)
        val savedName = prefs.getString(KEY_CUSTOM_TRACK_NAME, null)
        val customFile = customAudioFile(ctx)
        _customTrackName.value = if (!savedName.isNullOrBlank() && customFile.exists() && customFile.length() > 0L) {
            savedName
        } else {
            null
        }
        initialized = true
    }

    private fun customAudioFile(context: Context): File = File(context.filesDir, CUSTOM_AUDIO_FILENAME)

    fun setMusicEnabled(context: Context, enabled: Boolean) {
        init(context)
        _musicEnabled.value = enabled
        context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_MUSIC_ENABLED, enabled)
            .apply()
        syncPlayback()
    }

    fun setMusicVolume(context: Context, volume: Float) {
        init(context)
        val clamped = volume.coerceIn(0.05f, 1.0f)
        _musicVolume.value = clamped
        context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putFloat(KEY_MUSIC_VOLUME, clamped)
            .apply()
        try {
            mediaPlayer?.setVolume(clamped, clamped)
        } catch (_: IllegalStateException) {
            // Ignored if player is transitioning state
        }
    }

    /**
     * Copies a user-selected audio file from the system picker into internal storage,
     * verifies it can be decoded by MediaPlayer, and activates it as the looping background track.
     */
    suspend fun setCustomTrackFromUri(context: Context, uri: Uri): Result<String> {
        val ctx = context.applicationContext
        init(ctx)
        val copyResult = withContext(Dispatchers.IO) {
            runCatching {
                val (displayName, reportedSize) = queryAudioMetadata(ctx, uri)
                if (reportedSize > MAX_CUSTOM_AUDIO_BYTES) {
                    throw IllegalArgumentException("Audio file is too large (max 50 MB).")
                }

                val tempFile = File(ctx.filesDir, TEMP_AUDIO_FILENAME)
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

                val targetFile = customAudioFile(ctx)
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
                    .putString(KEY_CUSTOM_TRACK_NAME, cleanName)
                    .putBoolean(KEY_MUSIC_ENABLED, true)
                    .apply()

                cleanName
            }
        }

        return copyResult.onSuccess { cleanName ->
            _customTrackName.value = cleanName
            _musicEnabled.value = true
            reloadPlayer()
        }
    }

    fun clearCustomTrack(context: Context) {
        val ctx = context.applicationContext
        init(ctx)
        runCatching {
            val file = customAudioFile(ctx)
            if (file.exists()) file.delete()
        }
        ctx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .remove(KEY_CUSTOM_TRACK_NAME)
            .apply()
        _customTrackName.value = null
        reloadPlayer()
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
        if (!initialized || !_musicEnabled.value || !isAppInForeground || pauseRefCount > 0) {
            return false
        }
        val ctx = appContext ?: return false
        val audioManager = ctx.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
        return audioManager == null || audioManager.ringerMode == AudioManager.RINGER_MODE_NORMAL
    }

    private fun ensurePlayer(): MediaPlayer? {
        mediaPlayer?.let { return it }
        val ctx = appContext ?: return null
        return try {
            val attrs = AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_MEDIA)
                .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                .build()
            val player = MediaPlayer().apply {
                setAudioAttributes(attrs)
                val customFile = customAudioFile(ctx)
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
                    isPrepared = true
                    if (shouldPlay()) {
                        try {
                            mp.start()
                        } catch (_: IllegalStateException) {
                        }
                    }
                }
                setOnErrorListener { _, what, extra ->
                    Log.w(TAG, "MediaPlayer error: what=$what extra=$extra")
                    if (_customTrackName.value != null) {
                        // Fall back cleanly to default track if a custom audio file fails during playback.
                        clearCustomTrack(ctx)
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
                clearCustomTrack(ctx)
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
        try {
            mediaPlayer?.stop()
        } catch (_: Exception) {
        }
        try {
            mediaPlayer?.release()
        } catch (_: Exception) {
        }
        mediaPlayer = null
        isPrepared = false
    }

    fun release() {
        releasePlayerOnly()
        pauseRefCount = 0
    }
}
