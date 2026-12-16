// SPDX-FileCopyrightText: 2026 Saalim Quadri <danascape@gmail.com>
// SPDX-License-Identifier: AGPL-3.0-or-later

package org.prauga.cloud.providers.nextcloud

import okhttp3.HttpUrl
import org.prauga.cloud.providers.ServerAddress

internal class NextcloudFiles(private val server: ServerAddress) {
    fun root(userId: String): HttpUrl =
        server
            .resolve("remote.php/dav/files")
            .newBuilder()
            .addPathSegment(userId)
            .addPathSegment("")
            .build()

    fun folder(userId: String, folder: String): HttpUrl =
        root(userId).newBuilder().addPathSegment(folder).addPathSegment("").build()
}
