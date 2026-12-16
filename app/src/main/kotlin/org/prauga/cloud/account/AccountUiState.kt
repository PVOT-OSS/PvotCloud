// SPDX-FileCopyrightText: 2026 Saalim Quadri <danascape@gmail.com>
// SPDX-License-Identifier: AGPL-3.0-or-later

package org.prauga.cloud.account

import org.prauga.cloud.core.model.CloudAccount

data class AccountUiState(
    val account: CloudAccount? = null,
    val breakdown: Breakdown = Breakdown.Loading,
    val signingOut: Boolean = false,
)
