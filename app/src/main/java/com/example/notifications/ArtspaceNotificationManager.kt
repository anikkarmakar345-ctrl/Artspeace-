package com.example.notifications

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.text.format.DateUtils
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import com.example.MainActivity
import com.example.R
import com.example.data.AppIconManager
import com.example.model.NotificationTtlPolicy
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject
import java.util.Calendar
import java.util.concurrent.TimeUnit

data class LocalReminderEvent(
    val id: String,
    val title: String,
    val body: String,
    val createdAtMs: Long
)

enum class ReminderInterval(
    val hours: Long,
    val label: String,
    val subtitle: String
) {
    EVERY_6_HOURS(6L, "6 hours", "Every 6 hours"),
    EVERY_12_HOURS(12L, "12 hours", "Twice a day"),
    DAILY(24L, "24 hours", "Once a day");

    companion object {
        fun fromHours(hours: Long): ReminderInterval =
            entries.firstOrNull { it.hours == hours } ?: EVERY_6_HOURS
    }
}

private data class ReminderMessage(
    val title: String,
    val body: String
)

/**
 * Manages Artspace's periodic gallery reminder notifications (every 6 hours by default),
 * followed-creator post notifications, notification channel creation, quiet-hours check,
 * rotating copy, and WorkManager scheduling.
 */
object ArtspaceNotificationManager {

    const val CHANNEL_ID = "artspace_gallery_reminders"
    const val FOLLOWING_CHANNEL_ID = "artspace_following_posts"
    const val EXTRA_ARTWORK_ID = "artspace_notification_artwork_id"
    const val EXTRA_OPEN_NOTIFICATIONS = "artspace_open_notifications"

    private const val WORK_NAME = "artspace_periodic_gallery_reminder"
    private const val NOTIFICATION_ID = 6001
    private const val FOLLOWING_NOTIFICATION_BASE_ID = 20000
    private const val NOTIFICATION_ACCENT_COLOR = 0xFF111111.toInt()

    private const val PREFS_NAME = "artspace_notification_prefs"
    private const val KEY_ENABLED = "reminders_enabled"
    private const val KEY_INTERVAL_HOURS = "reminder_interval_hours"
    private const val KEY_QUIET_HOURS = "quiet_hours_enabled"
    private const val KEY_MESSAGE_INDEX = "reminder_message_index"
    private const val KEY_LAST_SENT_MS = "last_sent_ms"
    private const val KEY_PROMPTED_PERMISSION = "prompted_notification_permission"
    private const val KEY_LOCAL_REMINDERS = "local_reminder_events"
    private const val MAX_LOCAL_REMINDER_EVENTS = 30

    private val reminderMessages = listOf(
        ReminderMessage(
            title = "Fresh inspiration awaits",
            body = "Take a calm break and explore today's new artworks on Artspace."
        ),
        ReminderMessage(
            title = "Time for a creative pause",
            body = "See what fellow artists have shared in the last 6 hours."
        ),
        ReminderMessage(
            title = "Have a sketch or idea?",
            body = "Share your latest artwork or reel with the free Artspace community."
        ),
        ReminderMessage(
            title = "Check the Weekly Leaderboard",
            body = "Discover rising creators and cast your vote before the week resets."
        ),
        ReminderMessage(
            title = "Today's gallery is updated",
            body = "Pull down on Home to refresh and see the newest uploads first."
        ),
        ReminderMessage(
            title = "Revisit your saved art",
            body = "Open your bookmarked collection for a spark of creative calm."
        )
    )

    private val _notificationsEnabled = MutableStateFlow(true)
    val notificationsEnabled: StateFlow<Boolean> = _notificationsEnabled.asStateFlow()

    private val _interval = MutableStateFlow(ReminderInterval.EVERY_6_HOURS)
    val interval: StateFlow<ReminderInterval> = _interval.asStateFlow()

    private val _quietHoursEnabled = MutableStateFlow(false)
    val quietHoursEnabled: StateFlow<Boolean> = _quietHoursEnabled.asStateFlow()

    private val _lastSentAtMs = MutableStateFlow(0L)
    val lastSentAtMs: StateFlow<Long> = _lastSentAtMs.asStateFlow()

    private val _localReminderEvents = MutableStateFlow<List<LocalReminderEvent>>(emptyList())
    val localReminderEvents: StateFlow<List<LocalReminderEvent>> = _localReminderEvents.asStateFlow()

    @Volatile
    private var initialized = false

    fun init(context: Context) {
        val appContext = context.applicationContext
        val prefs = appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        if (!initialized) {
            _notificationsEnabled.value = prefs.getBoolean(KEY_ENABLED, true)
            _interval.value = ReminderInterval.fromHours(
                prefs.getLong(KEY_INTERVAL_HOURS, ReminderInterval.EVERY_6_HOURS.hours)
            )
            _quietHoursEnabled.value = prefs.getBoolean(KEY_QUIET_HOURS, false)
            _lastSentAtMs.value = prefs.getLong(KEY_LAST_SENT_MS, 0L)
            _localReminderEvents.value = loadValidReminderEvents(prefs)
            initialized = true
        }
        createNotificationChannel(appContext)
        if (_notificationsEnabled.value) {
            schedulePeriodicWork(appContext, replaceExisting = false)
        }
    }

    fun setEnabled(context: Context, enabled: Boolean) {
        val appContext = context.applicationContext
        _notificationsEnabled.value = enabled
        appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_ENABLED, enabled)
            .apply()
        initialized = true
        createNotificationChannel(appContext)
        if (enabled) {
            schedulePeriodicWork(appContext, replaceExisting = true)
        } else {
            cancelPeriodicWork(appContext)
        }
    }

    fun setInterval(context: Context, interval: ReminderInterval) {
        val appContext = context.applicationContext
        _interval.value = interval
        appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putLong(KEY_INTERVAL_HOURS, interval.hours)
            .apply()
        initialized = true
        if (_notificationsEnabled.value) {
            schedulePeriodicWork(appContext, replaceExisting = true)
        }
    }

    fun setQuietHoursEnabled(context: Context, enabled: Boolean) {
        val appContext = context.applicationContext
        _quietHoursEnabled.value = enabled
        appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_QUIET_HOURS, enabled)
            .apply()
        initialized = true
    }

    fun shouldPromptRuntimePermission(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return false
        if (hasNotificationPermission(context)) return false
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return !prefs.getBoolean(KEY_PROMPTED_PERMISSION, false)
    }

    fun markRuntimePermissionPrompted(context: Context) {
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_PROMPTED_PERMISSION, true)
            .apply()
    }

    fun hasNotificationPermission(context: Context): Boolean {
        val appContext = context.applicationContext
        val runtimeGranted = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                appContext,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
        return runtimeGranted && NotificationManagerCompat.from(appContext).areNotificationsEnabled()
    }

    fun openSystemNotificationSettings(context: Context) {
        val intent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
                putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
            }
        } else {
            Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                data = Uri.fromParts("package", context.packageName, null)
            }
        }.apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { context.startActivity(intent) }
    }

    fun isInQuietHours(nowMs: Long = System.currentTimeMillis()): Boolean {
        val hour = Calendar.getInstance().apply { timeInMillis = nowMs }.get(Calendar.HOUR_OF_DAY)
        return hour >= 22 || hour < 8
    }

    fun formatLastSentLabel(timestampMs: Long): String? {
        if (timestampMs <= 0L) return null
        return DateUtils.getRelativeTimeSpanString(
            timestampMs,
            System.currentTimeMillis(),
            DateUtils.MINUTE_IN_MILLIS
        ).toString()
    }

    fun schedulePeriodicWork(context: Context, replaceExisting: Boolean) {
        val appContext = context.applicationContext
        val hours = _interval.value.hours
        val request = PeriodicWorkRequestBuilder<GalleryReminderWorker>(hours, TimeUnit.HOURS)
            .setInitialDelay(hours, TimeUnit.HOURS)
            .addTag(WORK_NAME)
            .build()

        val policy = if (replaceExisting) {
            ExistingPeriodicWorkPolicy.UPDATE
        } else {
            ExistingPeriodicWorkPolicy.KEEP
        }
        runCatching {
            WorkManager.getInstance(appContext).enqueueUniquePeriodicWork(WORK_NAME, policy, request)
        }
    }

    fun cancelPeriodicWork(context: Context) {
        runCatching {
            WorkManager.getInstance(context.applicationContext).cancelUniqueWork(WORK_NAME)
        }
    }

    fun createNotificationChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val appContext = context.applicationContext
            val manager = appContext.getSystemService(NotificationManager::class.java) ?: return
            val reminderChannel = NotificationChannel(
                CHANNEL_ID,
                appContext.getString(R.string.notification_channel_name),
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = appContext.getString(R.string.notification_channel_desc)
                setShowBadge(true)
            }
            val followingChannel = NotificationChannel(
                FOLLOWING_CHANNEL_ID,
                appContext.getString(R.string.notification_following_channel_name),
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = appContext.getString(R.string.notification_following_channel_desc)
                setShowBadge(true)
            }
            manager.createNotificationChannels(listOf(reminderChannel, followingChannel))
        }
    }

    /**
     * Posts a calm Artspace reminder notification and records it so it also appears
     * inside the in-app Notification Place for 3 days.
     */
    fun showReminderNotification(context: Context, force: Boolean = false): Boolean {
        val appContext = context.applicationContext
        createNotificationChannel(appContext)
        if (!force && !_notificationsEnabled.value) return false
        if (!force && _quietHoursEnabled.value && isInQuietHours()) return false
        if (!hasNotificationPermission(appContext)) return false

        val prefs = appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val index = prefs.getInt(KEY_MESSAGE_INDEX, 0).coerceAtLeast(0)
        val message = reminderMessages[index % reminderMessages.size]
        val nextIndex = (index + 1) % reminderMessages.size
        val nowMs = System.currentTimeMillis()
        prefs.edit()
            .putInt(KEY_MESSAGE_INDEX, nextIndex)
            .putLong(KEY_LAST_SENT_MS, nowMs)
            .apply()
        _lastSentAtMs.value = nowMs

        val launchIntent = Intent(appContext, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
            putExtra(EXTRA_OPEN_NOTIFICATIONS, true)
        }
        val contentPendingIntent = PendingIntent.getActivity(
            appContext,
            NOTIFICATION_ID,
            launchIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val largeIcon = decodeNotificationLargeIcon(appContext)

        val builder = NotificationCompat.Builder(appContext, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification_artspace)
            .setColor(NOTIFICATION_ACCENT_COLOR)
            .setContentTitle(message.title)
            .setContentText(message.body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(message.body))
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setAutoCancel(true)
            .setContentIntent(contentPendingIntent)

        if (largeIcon != null) {
            builder.setLargeIcon(largeIcon)
        }

        val posted = runCatching {
            NotificationManagerCompat.from(appContext).notify(NOTIFICATION_ID, builder.build())
            true
        }.getOrDefault(false)

        if (posted) {
            recordLocalReminderEvent(
                prefs = prefs,
                event = LocalReminderEvent(
                    id = "rem_$nowMs",
                    title = message.title,
                    body = message.body,
                    createdAtMs = nowMs
                )
            )
        }
        return posted
    }

    /**
     * Posts an Android notification when a creator whom the user is following ("Traking")
     * shares a new artwork. Returns true if delivered to the OS notification tray.
     */
    fun showFollowingPostNotification(
        context: Context,
        creatorUsername: String,
        artworkTitle: String,
        artworkId: String,
        categoryLabel: String = ""
    ): Boolean {
        val appContext = context.applicationContext
        createNotificationChannel(appContext)
        if (!_notificationsEnabled.value) return false
        if (_quietHoursEnabled.value && isInQuietHours()) return false
        if (!hasNotificationPermission(appContext)) return false

        val safeCreator = creatorUsername.trim().ifBlank { "Creator" }.take(40)
        val safeTitle = artworkTitle.trim().ifBlank { "New Artwork" }.take(80)
        val notifTitle = "$safeCreator shared a new post"
        val notifBody = if (categoryLabel.isNotBlank()) {
            "\"$safeTitle\" in $categoryLabel"
        } else {
            "\"$safeTitle\" on Artspace"
        }

        val requestCode = FOLLOWING_NOTIFICATION_BASE_ID + (artworkId.hashCode() and 0x0FFF)
        val launchIntent = Intent(appContext, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
            putExtra(EXTRA_ARTWORK_ID, artworkId)
        }
        val contentPendingIntent = PendingIntent.getActivity(
            appContext,
            requestCode,
            launchIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val largeIcon = decodeNotificationLargeIcon(appContext)

        val builder = NotificationCompat.Builder(appContext, FOLLOWING_CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification_artspace)
            .setColor(NOTIFICATION_ACCENT_COLOR)
            .setContentTitle(notifTitle)
            .setContentText(notifBody)
            .setStyle(NotificationCompat.BigTextStyle().bigText(notifBody))
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setCategory(NotificationCompat.CATEGORY_SOCIAL)
            .setAutoCancel(true)
            .setContentIntent(contentPendingIntent)

        if (largeIcon != null) {
            builder.setLargeIcon(largeIcon)
        }

        return runCatching {
            NotificationManagerCompat.from(appContext).notify(requestCode, builder.build())
            true
        }.getOrDefault(false)
    }

    private fun decodeNotificationLargeIcon(appContext: Context): android.graphics.Bitmap? = runCatching {
        AppIconManager.init(appContext)
        val resId = AppIconManager.selectedIcon.value.previewDrawableRes
        BitmapFactory.decodeResource(appContext.resources, resId)
            ?: BitmapFactory.decodeResource(appContext.resources, R.drawable.ic_artspace_symbol)
    }.getOrNull()

    private fun recordLocalReminderEvent(
        prefs: android.content.SharedPreferences,
        event: LocalReminderEvent
    ) {
        val current = loadValidReminderEvents(prefs, event.createdAtMs)
        val next = (listOf(event) + current.filterNot { it.id == event.id })
            .take(MAX_LOCAL_REMINDER_EVENTS)
        _localReminderEvents.value = next
        saveReminderEvents(prefs, next)
    }

    private fun loadValidReminderEvents(
        prefs: android.content.SharedPreferences,
        nowMs: Long = System.currentTimeMillis()
    ): List<LocalReminderEvent> {
        val raw = prefs.getString(KEY_LOCAL_REMINDERS, null) ?: return emptyList()
        return try {
            val arr = JSONArray(raw)
            val valid = buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.getJSONObject(i)
                    val createdMs = obj.optLong("createdAtMs", 0L)
                    if (createdMs > 0L && nowMs - createdMs < NotificationTtlPolicy.THREE_DAYS_MS) {
                        add(
                            LocalReminderEvent(
                                id = obj.getString("id"),
                                title = obj.optString("title", "Artspace reminder"),
                                body = obj.optString("body", ""),
                                createdAtMs = createdMs
                            )
                        )
                    }
                }
            }.sortedByDescending { it.createdAtMs }
            if (valid.size != arr.length()) {
                saveReminderEvents(prefs, valid)
            }
            valid
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun saveReminderEvents(
        prefs: android.content.SharedPreferences,
        events: List<LocalReminderEvent>
    ) {
        val arr = JSONArray()
        events.forEach { ev ->
            arr.put(JSONObject().apply {
                put("id", ev.id)
                put("title", ev.title)
                put("body", ev.body)
                put("createdAtMs", ev.createdAtMs)
            })
        }
        prefs.edit().putString(KEY_LOCAL_REMINDERS, arr.toString()).apply()
    }
}
