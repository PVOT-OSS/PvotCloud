// SPDX-FileCopyrightText: 2026 Saalim Quadri <danascape@gmail.com>
// SPDX-License-Identifier: AGPL-3.0-or-later

package org.prauga.cloud.core.data

import kotlinx.coroutines.flow.Flow
import org.prauga.cloud.core.model.BackupCategory
import org.prauga.cloud.core.model.BackupOverview
import org.prauga.cloud.core.model.BackupSchedule

interface BackupStatusRepository {
    val overview: Flow<BackupOverview>

    suspend fun setSchedule(schedule: BackupSchedule)

    suspend fun setIncluded(category: BackupCategory, included: Boolean)

    /** Adds the folder at [treeUri] to the backup; false if Android refused access to it. */
    suspend fun addFolder(treeUri: String): Boolean

    suspend fun removeFolder(uri: String)
}
