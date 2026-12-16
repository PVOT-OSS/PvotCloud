// SPDX-FileCopyrightText: 2026 Saalim Quadri <danascape@gmail.com>
// SPDX-License-Identifier: AGPL-3.0-or-later

package org.prauga.cloud.providers.nextcloud

sealed interface LoginFlowStart {
    data class Started(val session: LoginFlowSession) : LoginFlowStart

    data object NotSupported : LoginFlowStart

    data object Unreachable : LoginFlowStart
}
