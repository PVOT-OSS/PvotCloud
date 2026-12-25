// SPDX-FileCopyrightText: 2026 Saalim Quadri <danascape@gmail.com>
// SPDX-License-Identifier: AGPL-3.0-or-later

package org.prauga.cloud.home

import org.prauga.cloud.core.model.BackupCategory
import org.prauga.cloud.core.model.BackupSchedule

sealed interface HomeEvent {
    data object Retry : HomeEvent

    data object BackUpNow : HomeEvent

    data object RefreshAccounts : HomeEvent

    data object Verify : HomeEvent

    data class SetSchedule(val schedule: BackupSchedule) : HomeEvent

    data class SetIncluded(val category: BackupCategory, val included: Boolean) : HomeEvent

    data object RevealPhrase : HomeEvent

    data class AddFolder(val treeUri: String) : HomeEvent

    data class RemoveFolder(val uri: String) : HomeEvent

    data object HidePhrase : HomeEvent
}
