// SPDX-FileCopyrightText: 2026 Saalim Quadri <danascape@gmail.com>
// SPDX-License-Identifier: AGPL-3.0-or-later

package org.prauga.cloud.core.data

import android.content.Context
import android.net.Uri
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import org.prauga.cloud.core.model.SavedLocation
import org.prauga.cloud.repo.Backend
import org.prauga.cloud.storage.SafBackend
import org.prauga.cloud.storage.SafDocumentTree

class BackupBackends
@Inject
constructor(
    @ApplicationContext private val context: Context,
    private val accountClients: AccountClients,
) {
    suspend fun forLocation(location: SavedLocation): Backend? =
        when (location) {
            is SavedLocation.Folder ->
                SafBackend(SafDocumentTree(context.contentResolver, Uri.parse(location.uri)))
            is SavedLocation.Cloud ->
                accountClients.backupBackend(location.accountId, location.folder)
        }
}
