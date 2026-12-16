// SPDX-FileCopyrightText: 2026 Saalim Quadri <danascape@gmail.com>
// SPDX-License-Identifier: AGPL-3.0-or-later

package org.prauga.cloud.providers

import java.io.InputStream
import java.time.Instant

interface RemoteFolder {
    /** Every file below the folder, by path relative to it, with its size in bytes. Blocking. */
    fun files(): Map<String, Long>

    /**
     * Uploads a file to [path] below the folder, replacing it; [open] may be called again on a
     * retry. Blocking.
     */
    fun upload(path: String, length: Long, modified: Instant, open: () -> InputStream)
}
