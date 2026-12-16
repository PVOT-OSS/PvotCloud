// SPDX-FileCopyrightText: 2026 Saalim Quadri <danascape@gmail.com>
// SPDX-License-Identifier: AGPL-3.0-or-later

package org.prauga.cloud.backup

import android.content.Context
import android.provider.MediaStore
import androidx.work.Constraints
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import org.prauga.cloud.core.data.PhotoSyncScheduler

class WorkManagerPhotoSyncScheduler @Inject constructor(@ApplicationContext context: Context) :
    PhotoSyncScheduler {

    private val workManager = WorkManager.getInstance(context)
    private val online = Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build()

    override fun syncNow() {
        workManager.enqueueUniqueWork(
            SYNC_NOW,
            ExistingWorkPolicy.KEEP,
            OneTimeWorkRequestBuilder<PhotoSyncWorker>().setConstraints(online).build(),
        )
    }

    fun watchForNewPhotos() {
        val constraints =
            Constraints.Builder()
                .setRequiredNetworkType(NetworkType.CONNECTED)
                .addContentUriTrigger(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, true)
                .addContentUriTrigger(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, true)
                .build()
        workManager.enqueueUniqueWork(
            NEW_PHOTOS,
            ExistingWorkPolicy.REPLACE,
            OneTimeWorkRequestBuilder<PhotoSyncWorker>().setConstraints(constraints).build(),
        )
    }

    private companion object {
        const val SYNC_NOW = "photo_sync"
        const val NEW_PHOTOS = "photo_sync_new_photos"
    }
}
