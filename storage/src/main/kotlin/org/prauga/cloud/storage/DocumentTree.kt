// SPDX-FileCopyrightText: 2026 Saalim Quadri <danascape@gmail.com>
// SPDX-License-Identifier: AGPL-3.0-or-later

package org.prauga.cloud.storage

import java.io.InputStream

interface DocumentTree {
    val rootId: String

    fun children(directoryId: String): List<DocumentEntry>

    fun createDirectory(parentId: String, name: String): String

    fun createFile(parentId: String, name: String): String

    fun write(documentId: String, data: ByteArray)

    fun writeFrom(documentId: String, input: InputStream) = write(documentId, input.readBytes())

    fun read(documentId: String): ByteArray

    fun openInput(documentId: String): InputStream = read(documentId).inputStream()

    fun rename(documentId: String, name: String): String

    fun delete(documentId: String)
}
