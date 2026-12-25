// SPDX-FileCopyrightText: 2026 Saalim Quadri <danascape@gmail.com>
// SPDX-License-Identifier: AGPL-3.0-or-later

package org.prauga.cloud.core.data

import java.io.File
import org.prauga.cloud.core.model.BrowseItem
import org.prauga.cloud.core.model.RestoreOpen
import org.prauga.cloud.core.model.RestoreSummary
import org.prauga.cloud.core.model.SnapshotInfo

/**
 * Reads files back out of the backup at the current location. [open] unlocks the backup once with
 * the stored recovery phrase; the other calls need it to have succeeded.
 */
interface RestoreRepository {
    suspend fun open(): RestoreOpen

    suspend fun snapshots(): List<SnapshotInfo>

    suspend fun children(snapshotId: String, path: String): List<BrowseItem>

    suspend fun restore(
        snapshotId: String,
        paths: Set<String>,
        targetTreeUri: String,
        onProgress: (restored: Int) -> Unit,
    ): RestoreSummary

    /** Copies one file out of the backup into the app's cache, for handing to another app. */
    suspend fun extract(snapshotId: String, path: String): File?

    /** Whether the snapshot holds app data, which apps restore themselves from Apps. */
    suspend fun hasAppData(snapshotId: String): Boolean

    fun close()
}
