// SPDX-FileCopyrightText: 2026 Saalim Quadri <danascape@gmail.com>
// SPDX-License-Identifier: AGPL-3.0-or-later

package org.prauga.cloud.providers

sealed interface ProbeResult {
    data class Found(val server: ServerInfo) : ProbeResult

    data object InMaintenance : ProbeResult

    data object Unreachable : ProbeResult
}
