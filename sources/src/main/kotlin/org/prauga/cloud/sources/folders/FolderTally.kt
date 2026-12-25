// SPDX-FileCopyrightText: 2026 Saalim Quadri <danascape@gmail.com>
// SPDX-License-Identifier: AGPL-3.0-or-later

package org.prauga.cloud.sources.folders

import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicLong

/** Counts the files a backup finds in the chosen folders while it walks them. */
class FolderTally {
    private val fileCount = AtomicInteger()
    private val byteCount = AtomicLong()

    val files: Int
        get() = fileCount.get()

    val bytes: Long
        get() = byteCount.get()

    internal fun add(size: Long) {
        fileCount.incrementAndGet()
        byteCount.addAndGet(size)
    }
}
