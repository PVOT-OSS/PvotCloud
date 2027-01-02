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

    /**
     * The backups at [location]: the shared one and each phone's own ("Pvot Cloud (phone)"), only
     * those that hold a backup, shared one first. For a folder, the shared one is the folder
     * itself.
     */
    suspend fun backups(location: SavedLocation): List<SavedLocation>

    suspend fun checkPhrase(location: SavedLocation, words: List<String>): PhraseCheck

    suspend fun chooseSeparateBackup(location: SavedLocation): SavedLocation
}
