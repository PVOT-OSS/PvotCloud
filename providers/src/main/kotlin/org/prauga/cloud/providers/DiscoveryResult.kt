// SPDX-FileCopyrightText: 2026 Saalim Quadri <danascape@gmail.com>
// SPDX-License-Identifier: AGPL-3.0-or-later

package org.prauga.cloud.providers

sealed interface DiscoveryResult {
    data class Found(val server: ServerInfo) : DiscoveryResult

    data object InvalidInput : DiscoveryResult

    data object InMaintenance : DiscoveryResult

    data object NotFound : DiscoveryResult

    data object Unreachable : DiscoveryResult
}
