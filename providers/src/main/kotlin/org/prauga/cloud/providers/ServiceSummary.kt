// SPDX-FileCopyrightText: 2026 Saalim Quadri <danascape@gmail.com>
// SPDX-License-Identifier: AGPL-3.0-or-later

package org.prauga.cloud.providers

data class ServiceSummary(
    val kind: ServiceKind,
    val items: Int,
    val bytes: Long? = null,
    val collections: Int? = null,
)
