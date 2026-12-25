// SPDX-FileCopyrightText: 2026 Saalim Quadri <danascape@gmail.com>
// SPDX-License-Identifier: AGPL-3.0-or-later

package org.prauga.cloud.core.data

import kotlinx.coroutines.flow.Flow
import org.prauga.cloud.core.model.BackupCategory
import org.prauga.cloud.core.model.BackupCheck
import org.prauga.cloud.core.model.BackupSettings
import org.prauga.cloud.core.model.PhraseCheck
import org.prauga.cloud.core.model.SavedLocation

interface BackupSetupRepository {
    val settings: Flow<BackupSettings>

    suspend fun chooseLocation(treeUri: String): SavedLocation?

    suspend fun chooseCloud(accountId: String): SavedLocation?

    suspend fun useLocation(location: SavedLocation)

    suspend fun setCategories(categories: Set<BackupCategory>)

    suspend fun confirmPhrase()

    suspend fun findBackup(location: SavedLocation): BackupCheck

    suspend fun checkPhrase(location: SavedLocation, words: List<String>): PhraseCheck

    suspend fun chooseSeparateBackup(location: SavedLocation.Cloud): SavedLocation.Cloud
}
