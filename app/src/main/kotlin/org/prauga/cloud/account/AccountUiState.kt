// SPDX-FileCopyrightText: 2026 Saalim Quadri <danascape@gmail.com>
// SPDX-License-Identifier: AGPL-3.0-or-later

package org.prauga.cloud.account

import org.prauga.cloud.core.model.CloudAccount
import org.prauga.cloud.core.model.CloudServiceSummary
import org.prauga.cloud.core.model.StorageEntry

data class AccountUiState(
    val account: CloudAccount? = null,
    val breakdown: Loadable<List<StorageEntry>> = Loadable.Loading,
    val services: Loadable<List<CloudServiceSummary>> = Loadable.Loading,
    val signingOut: Boolean = false,
)
