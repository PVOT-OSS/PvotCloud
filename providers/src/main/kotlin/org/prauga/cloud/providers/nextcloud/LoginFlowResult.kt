// SPDX-FileCopyrightText: 2026 Saalim Quadri <danascape@gmail.com>
// SPDX-License-Identifier: AGPL-3.0-or-later

package org.prauga.cloud.providers.nextcloud

import org.prauga.cloud.providers.AccountCredentials

sealed interface LoginFlowResult {
    data class Granted(val credentials: AccountCredentials) : LoginFlowResult

    data object Expired : LoginFlowResult

    data object Refused : LoginFlowResult
}
