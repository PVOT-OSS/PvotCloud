// SPDX-FileCopyrightText: 2026 Saalim Quadri <danascape@gmail.com>
// SPDX-License-Identifier: AGPL-3.0-or-later

package org.prauga.cloud.core.data

import android.content.Context
import android.content.Intent
import android.net.Uri
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject

/** Keeps or gives up the app's read access to a folder the user picked. */
interface FolderAccess {
    /** Returns the folder's name, or null if Android refused to keep access to it. */
    fun keep(treeUri: String): String?

    fun release(treeUri: String)
}

class AndroidFolderAccess @Inject constructor(@ApplicationContext private val context: Context) :
    FolderAccess {

    override fun keep(treeUri: String): String? {
        val uri = Uri.parse(treeUri)
        return try {
            context.contentResolver.takePersistableUriPermission(
                uri,
                Intent.FLAG_GRANT_READ_URI_PERMISSION,
            )
            context.contentResolver.treeDisplayName(uri)
        } catch (_: SecurityException) {
            null
        }
    }

    override fun release(treeUri: String) {
        try {
            context.contentResolver.releasePersistableUriPermission(
                Uri.parse(treeUri),
                Intent.FLAG_GRANT_READ_URI_PERMISSION,
            )
        } catch (_: SecurityException) {
            // Already released, for example when the folder was deleted; nothing to undo.
        }
    }
}
