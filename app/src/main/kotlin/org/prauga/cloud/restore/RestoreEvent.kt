// SPDX-FileCopyrightText: 2026 Saalim Quadri <danascape@gmail.com>
// SPDX-License-Identifier: AGPL-3.0-or-later

package org.prauga.cloud.restore

sealed interface RestoreEvent {
    data object Retry : RestoreEvent

    data class OpenSnapshot(val id: String) : RestoreEvent

    data class OpenFolder(val path: String) : RestoreEvent

    data object Back : RestoreEvent

    data class Toggle(val path: String) : RestoreEvent

    data class RestoreTo(val treeUri: String) : RestoreEvent

    data class RestoreAllTo(val treeUri: String) : RestoreEvent

    data object DismissSummary : RestoreEvent

    data class Import(val path: String) : RestoreEvent
}
