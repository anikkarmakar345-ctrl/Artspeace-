package com.example.notifications

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters

/**
 * Background worker scheduled by WorkManager every 6 hours (or the user's chosen interval)
 * to deliver a calm Artspace gallery reminder notification.
 */
class GalleryReminderWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        ArtspaceNotificationManager.init(applicationContext)
        ArtspaceNotificationManager.showReminderNotification(applicationContext, force = false)
        return Result.success()
    }
}
