// SPDX-FileCopyrightText: 2026 Saalim Quadri <danascape@gmail.com>
// SPDX-License-Identifier: AGPL-3.0-or-later

package org.prauga.cloud.core.data

import android.content.ContentResolver
import android.net.Uri
import android.provider.DocumentsContract

/** The name the user sees for a folder picked with the document tree picker. */
internal fun ContentResolver.treeDisplayName(tree: Uri): String {
    val documentId = DocumentsContract.getTreeDocumentId(tree)
    val document = DocumentsContract.buildDocumentUriUsingTree(tree, documentId)
    val queried =
        query(document, arrayOf(DocumentsContract.Document.COLUMN_DISPLAY_NAME), null, null, null)
            ?.use { cursor -> if (cursor.moveToFirst()) cursor.getString(0) else null }
    return queried ?: documentId.substringAfterLast(':').ifEmpty { documentId }
}
