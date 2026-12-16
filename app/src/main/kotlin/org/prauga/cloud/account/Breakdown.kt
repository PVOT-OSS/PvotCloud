// SPDX-FileCopyrightText: 2026 Saalim Quadri <danascape@gmail.com>
// SPDX-License-Identifier: AGPL-3.0-or-later

package org.prauga.cloud.account

import org.prauga.cloud.core.model.StorageEntry

sealed interface Breakdown {
    data object Loading : Breakdown

    data class Loaded(val entries: List<StorageEntry>) : Breakdown

    data object SignedOut : Breakdown

    data object Unavailable : Breakdown
}
