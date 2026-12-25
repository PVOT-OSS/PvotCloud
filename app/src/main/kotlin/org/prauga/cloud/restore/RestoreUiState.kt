// SPDX-FileCopyrightText: 2026 Saalim Quadri <danascape@gmail.com>
// SPDX-License-Identifier: AGPL-3.0-or-later

package org.prauga.cloud.restore

import org.prauga.cloud.core.model.BrowseItem
import org.prauga.cloud.core.model.RestoreOpen
import org.prauga.cloud.core.model.RestoreSummary
import org.prauga.cloud.core.model.SnapshotInfo

/** [snapshot] is null while choosing a snapshot; then [path] is the folder being browsed. */
data class RestoreUiState(
    val loading: Boolean = true,
    val failure: RestoreOpen? = null,
    val snapshots: List<SnapshotInfo> = emptyList(),
    val snapshot: SnapshotInfo? = null,
    val path: String = "",
    val items: List<BrowseItem> = emptyList(),
    val selected: Set<String> = emptySet(),
    val restoring: Boolean = false,
    val restored: Int = 0,
    val summary: RestoreSummary? = null,
    val importable: List<BrowseItem> = emptyList(),
    val hasAppData: Boolean = false,
)
