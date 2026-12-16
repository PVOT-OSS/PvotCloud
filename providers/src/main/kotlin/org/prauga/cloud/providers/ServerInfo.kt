// SPDX-FileCopyrightText: 2026 Saalim Quadri <danascape@gmail.com>
// SPDX-License-Identifier: AGPL-3.0-or-later

package org.prauga.cloud.providers

data class ServerInfo(
    val address: ServerAddress,
    val kind: ProviderKind,
    val productName: String?,
    val version: String?,
)
