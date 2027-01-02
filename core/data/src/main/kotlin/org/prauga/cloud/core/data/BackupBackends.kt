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
            is SavedLocation.Folder -> SafBackend(folderTree(location))
            is SavedLocation.Cloud ->
                accountClients.backupBackend(location.accountId, location.folder)
        }

    /** The backup's folder inside the granted tree, made when a separate backup first uses it. */
    fun folderTree(location: SavedLocation.Folder): SafDocumentTree {
        val tree = SafDocumentTree(context.contentResolver, Uri.parse(location.uri))
        val name = location.folder ?: return tree
        val id =
            tree.children(tree.rootId).firstOrNull { it.isDirectory && it.name == name }?.id
                ?: tree.createDirectory(tree.rootId, name)
        return SafDocumentTree(context.contentResolver, Uri.parse(location.uri), id)
    }
}
