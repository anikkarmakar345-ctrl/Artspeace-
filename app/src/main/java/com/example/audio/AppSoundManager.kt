package com.example.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioManager
import android.media.SoundPool
import com.example.R
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.EnumMap

enum class AppSound(val label: String) {
    CLICK("Click"),
    ACCEPT("Accept"),
    CANCEL("Cancel"),
    DENIED("Denied")
}

/**
 * Low-latency SoundPool manager for Artspace's four UI sound cues (Click, Accept, Cancel, Denied).
 * Respects both the in-app Sound Effects preference and the device ringer mode.
 */
object AppSoundManager {
    private const val PREFS_NAME = "artspace_sound_prefs"
    private const val KEY_SOUND_ENABLED = "sound_enabled"

    private val _soundEnabled = MutableStateFlow(true)
    val soundEnabled: StateFlow<Boolean> = _soundEnabled.asStateFlow()

    @Volatile
    private var initialized = false
    private var appContext: Context? = null
    private var soundPool: SoundPool? = null
    private val soundIds = EnumMap<AppSound, Int>(AppSound::class.java)
    private val loadedIds = mutableSetOf<Int>()

    fun init(context: Context) {
        if (initialized) return
        val ctx = context.applicationContext
        appContext = ctx
        val prefs = ctx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        _soundEnabled.value = prefs.getBoolean(KEY_SOUND_ENABLED, true)

        val attrs = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build()

        val pool = SoundPool.Builder()
            .setMaxStreams(4)
            .setAudioAttributes(attrs)
            .build()

        pool.setOnLoadCompleteListener { _, sampleId, status ->
            if (status == 0) {
                synchronized(loadedIds) {
                    loadedIds.add(sampleId)
                }
            }
        }

        soundIds[AppSound.CLICK] = pool.load(ctx, R.raw.sfx_click, 1)
        soundIds[AppSound.ACCEPT] = pool.load(ctx, R.raw.sfx_accept, 1)
        soundIds[AppSound.CANCEL] = pool.load(ctx, R.raw.sfx_cancel, 1)
        soundIds[AppSound.DENIED] = pool.load(ctx, R.raw.sfx_denied, 1)
        soundPool = pool
        initialized = true
    }

    fun setSoundEnabled(context: Context, enabled: Boolean) {
        _soundEnabled.value = enabled
        context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_SOUND_ENABLED, enabled)
            .apply()
        if (enabled) {
            play(AppSound.ACCEPT, ignoreRingerMode = false)
        }
    }

    fun play(sound: AppSound, ignoreRingerMode: Boolean = false) {
        if (!initialized || !_soundEnabled.value) return
        val ctx = appContext ?: return
        if (!ignoreRingerMode) {
            val audioManager = ctx.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
            if (audioManager != null && audioManager.ringerMode != AudioManager.RINGER_MODE_NORMAL) {
                return
            }
        }
        val id = soundIds[sound] ?: return
        val isReady = synchronized(loadedIds) { id in loadedIds }
        if (!isReady) return

        val volume = when (sound) {
            AppSound.CLICK -> 0.55f
            AppSound.ACCEPT -> 0.72f
            AppSound.CANCEL -> 0.65f
            AppSound.DENIED -> 0.75f
        }
        soundPool?.play(id, volume, volume, 1, 0, 1.0f)
    }

    fun playClick() = play(AppSound.CLICK)
    fun playAccept() = play(AppSound.ACCEPT)
    fun playCancel() = play(AppSound.CANCEL)
    fun playDenied() = play(AppSound.DENIED)

    fun release() {
        soundPool?.release()
        soundPool = null
        soundIds.clear()
        synchronized(loadedIds) { loadedIds.clear() }
        initialized = false
    }
}
