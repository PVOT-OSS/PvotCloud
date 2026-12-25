// SPDX-FileCopyrightText: 2026 Saalim Quadri <danascape@gmail.com>
// SPDX-License-Identifier: AGPL-3.0-or-later

package org.prauga.cloud.core.data

import javax.inject.Inject
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import org.prauga.cloud.core.datastore.BackupFoldersDataSource
import org.prauga.cloud.core.datastore.BackupSettingsDataSource
import org.prauga.cloud.core.model.BackupCategory
import org.prauga.cloud.core.model.BackupLocation
import org.prauga.cloud.core.model.BackupOverview
import org.prauga.cloud.core.model.BackupSchedule
import org.prauga.cloud.core.model.CategoryStatus
import org.prauga.cloud.core.model.SavedFolder
import org.prauga.cloud.core.model.SavedLocation

class SettingsBackupStatusRepository
@Inject
constructor(
    private val dataSource: BackupSettingsDataSource,
    private val folderSource: BackupFoldersDataSource,
    private val folderAccess: FolderAccess,
    @IoDispatcher private val ioDispatcher: CoroutineDispatcher,
) : BackupStatusRepository {

    override val overview: Flow<BackupOverview> =
        combine(dataSource.settings, folderSource.folders) { settings, folders ->
            BackupOverview.notSetUp()
                .copy(
                    location =
                        settings.location?.let {
                            BackupLocation(it.name, onNetwork = it is SavedLocation.Cloud)
                        },
                    categories =
                        BackupCategory.entries.map {
                            CategoryStatus(
                                it,
                                settings.counts[it]?.items,
                                settings.counts[it]?.bytes,
                                included = it in settings.categories,
                            )
                        },
                    recoveryPhraseSaved = settings.phraseConfirmed,
                    lastBackup = settings.lastBackup,
                    lastVerified = settings.lastVerified,
                    connectedApps = settings.includedApps.size,
                    schedule = settings.schedule,
                    folders = folders,
                )
        }

    override suspend fun setSchedule(schedule: BackupSchedule) = dataSource.setSchedule(schedule)

    override suspend fun setIncluded(category: BackupCategory, included: Boolean) {
        val categories = dataSource.settings.first().categories
        dataSource.setCategories(if (included) categories + category else categories - category)
    }

    override suspend fun addFolder(treeUri: String): Boolean {
        val name = withContext(ioDispatcher) { folderAccess.keep(treeUri) } ?: return false
        folderSource.add(SavedFolder(treeUri, name))
        return true
    }

    override suspend fun removeFolder(uri: String) {
        folderSource.remove(uri)
        withContext(ioDispatcher) { folderAccess.release(uri) }
    }
}
