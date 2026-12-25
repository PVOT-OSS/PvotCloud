// SPDX-FileCopyrightText: 2026 Saalim Quadri <danascape@gmail.com>
// SPDX-License-Identifier: AGPL-3.0-or-later

package org.prauga.cloud.core.data

import javax.inject.Inject
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import org.prauga.cloud.core.datastore.BackupSettingsDataSource
import org.prauga.cloud.core.model.BackupCategory
import org.prauga.cloud.core.model.BackupLocation
import org.prauga.cloud.core.model.BackupOverview
import org.prauga.cloud.core.model.BackupSchedule
import org.prauga.cloud.core.model.CategoryStatus
import org.prauga.cloud.core.model.SavedLocation

class SettingsBackupStatusRepository
@Inject
constructor(private val dataSource: BackupSettingsDataSource) : BackupStatusRepository {

    override val overview: Flow<BackupOverview> =
        dataSource.settings.map { settings ->
            BackupOverview.notSetUp()
                .copy(
                    location =
                        settings.location?.let {
                            BackupLocation(it.name, onNetwork = it is SavedLocation.Cloud)
                        },
                    categories =
                        BackupCategory.entries
                            .filter { it in settings.categories }
                            .map {
                                CategoryStatus(
                                    it,
                                    settings.counts[it]?.items,
                                    settings.counts[it]?.bytes,
                                )
                            },
                    recoveryPhraseSaved = settings.phraseConfirmed,
                    lastBackup = settings.lastBackup,
                    lastVerified = settings.lastVerified,
                    connectedApps = settings.includedApps.size,
                    schedule = settings.schedule,
                )
        }

    override suspend fun setSchedule(schedule: BackupSchedule) = dataSource.setSchedule(schedule)
}
