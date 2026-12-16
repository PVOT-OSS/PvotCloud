// SPDX-FileCopyrightText: 2026 Saalim Quadri <danascape@gmail.com>
// SPDX-License-Identifier: AGPL-3.0-or-later

package org.prauga.cloud.core.model

data class CloudServiceSummary(
    val service: CloudService,
    val items: Int,
    val bytes: Long? = null,
    val collections: Int? = null,
)
