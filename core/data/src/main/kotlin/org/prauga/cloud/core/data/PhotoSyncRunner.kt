// SPDX-FileCopyrightText: 2026 Saalim Quadri <danascape@gmail.com>
// SPDX-License-Identifier: AGPL-3.0-or-later

package org.prauga.cloud.core.data

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.IOException
import java.time.Clock
import javax.inject.Inject
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import org.prauga.cloud.core.datastore.CloudAccountsDataSource
import org.prauga.cloud.core.model.CloudAccount
import org.prauga.cloud.core.model.PhotoSyncResult
import org.prauga.cloud.providers.ProviderResult
import org.prauga.cloud.providers.RemoteFolder
import org.prauga.cloud.repo.StorageFullException
import org.prauga.cloud.sources.MediaItem
import org.prauga.cloud.sources.MediaStoreSource

class PhotoSyncRunner
@Inject
constructor(
    @ApplicationContext private val context: Context,
    private val accounts: CloudAccountsDataSource,
    private val accountClients: AccountClients,
    private val clock: Clock,
    @IoDispatcher private val ioDispatcher: CoroutineDispatcher,
) {
    suspend fun run(onProgress: (done: Int, total: Int) -> Unit): PhotoSyncResult =
        withContext(ioDispatcher) {
            val enabled = accounts.accounts.first().filter { it.photos.enabled }
            if (enabled.isEmpty() || !canReadMedia())
                return@withContext PhotoSyncResult.NOTHING_TO_DO
            val media = MediaStoreSource(context)
            val items = media.items()
            enabled
                .map { account -> sync(account, media, items, onProgress) }
                .minByOrNull { it.ordinal } ?: PhotoSyncResult.NOTHING_TO_DO
        }

    private suspend fun sync(
        account: CloudAccount,
        media: MediaStoreSource,
        items: List<MediaItem>,
        onProgress: (Int, Int) -> Unit,
    ): PhotoSyncResult {
        val folder =
            (accountClients.forAccount(account)?.filesFolder(FOLDER) as? ProviderResult.Success)
                ?.value ?: return PhotoSyncResult.SIGNED_OUT
        return try {
            val uploaded = upload(folder, media, items, onProgress)
            accounts.recordPhotoSync(account.id, clock.instant(), uploaded, items.size)
            if (uploaded == items.size) PhotoSyncResult.DONE else PhotoSyncResult.PARTLY_DONE
        } catch (_: StorageFullException) {
            PhotoSyncResult.STORAGE_FULL
        } catch (_: IOException) {
            PhotoSyncResult.UNREACHABLE
        }
    }

    private suspend fun upload(
        folder: RemoteFolder,
        media: MediaStoreSource,
        items: List<MediaItem>,
        onProgress: (Int, Int) -> Unit,
    ): Int {
        val remote = folder.files()
        var present = 0
        items.forEachIndexed { index, item ->
            currentCoroutineContext().ensureActive()
            val path = item.cloudPath()
            if (remote[path] != item.size) {
                try {
                    folder.upload(path, item.size, item.modified) { media.open(item) }
                } catch (_: SecurityException) {
                    return@forEachIndexed
                }
            }
            present++
            onProgress(index + 1, items.size)
        }
        return present
    }

    private fun canReadMedia(): Boolean {
        val permission =
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU)
                Manifest.permission.READ_MEDIA_IMAGES
            else Manifest.permission.READ_EXTERNAL_STORAGE
        val partial =
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE &&
                context.checkSelfPermission(Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED) ==
                    PackageManager.PERMISSION_GRANTED
        return partial ||
            context.checkSelfPermission(permission) == PackageManager.PERMISSION_GRANTED
    }

    private companion object {
        const val FOLDER = "Photos"
    }
}
