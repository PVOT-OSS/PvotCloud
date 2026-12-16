// SPDX-FileCopyrightText: 2026 Saalim Quadri <danascape@gmail.com>
// SPDX-License-Identifier: AGPL-3.0-or-later

package org.prauga.cloud.backup

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.content.pm.ServiceInfo
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.ForegroundInfo
import androidx.work.WorkerParameters
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import kotlinx.coroutines.CancellationException
import org.prauga.cloud.R
import org.prauga.cloud.core.data.PhotoSyncRunner
import org.prauga.cloud.core.model.PhotoSyncResult

@HiltWorker
class PhotoSyncWorker
@AssistedInject
constructor(
    @Assisted context: Context,
    @Assisted params: WorkerParameters,
    private val runner: PhotoSyncRunner,
    private val scheduler: WorkManagerPhotoSyncScheduler,
) : CoroutineWorker(context, params) {

    private var lastUpdate = 0L

    override suspend fun doWork(): Result {
        setForeground(foregroundInfo(0, 0))
        val result = runner.run { done, total ->
            if (isStopped) throw CancellationException("photo upload stopped")
            val now = System.currentTimeMillis()
            if (now - lastUpdate >= UPDATE_INTERVAL_MS) {
                lastUpdate = now
                setForegroundAsync(foregroundInfo(done, total))
            }
        }
        scheduler.watchForNewPhotos()
        return when (result) {
            PhotoSyncResult.UNREACHABLE -> Result.retry()
            PhotoSyncResult.DONE,
            PhotoSyncResult.PARTLY_DONE,
            PhotoSyncResult.NOTHING_TO_DO,
            PhotoSyncResult.SIGNED_OUT,
            PhotoSyncResult.STORAGE_FULL -> Result.success()
        }
    }

    override suspend fun getForegroundInfo(): ForegroundInfo = foregroundInfo(0, 0)

    private fun foregroundInfo(done: Int, total: Int): ForegroundInfo {
        val manager = applicationContext.getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(
            NotificationChannel(
                CHANNEL_ID,
                applicationContext.getString(R.string.notification_channel_photos),
                NotificationManager.IMPORTANCE_LOW,
            )
        )
        val builder =
            NotificationCompat.Builder(applicationContext, CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_t_photo)
                .setContentTitle(
                    applicationContext.getString(R.string.notification_uploading_photos)
                )
                .setOngoing(true)
                .setOnlyAlertOnce(true)
        if (total <= 0) {
            builder.setProgress(0, 0, true)
        } else {
            builder
                .setProgress(total, done, false)
                .setContentText(
                    applicationContext.resources.getQuantityString(
                        R.plurals.notification_photos,
                        total,
                        done,
                        total,
                    )
                )
        }
        val notification = builder.build()
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            ForegroundInfo(
                NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC,
            )
        } else {
            ForegroundInfo(NOTIFICATION_ID, notification)
        }
    }

    private companion object {
        const val CHANNEL_ID = "photo_uploads"
        const val NOTIFICATION_ID = 2
        const val UPDATE_INTERVAL_MS = 500L
    }
}
