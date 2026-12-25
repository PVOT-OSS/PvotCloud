// SPDX-FileCopyrightText: 2026 Saalim Quadri <danascape@gmail.com>
// SPDX-License-Identifier: AGPL-3.0-or-later

package org.prauga.cloud.core.model

data class CategoryStatus(
    val category: BackupCategory,
    val items: Int?,
    val bytes: Long?,
    val included: Boolean = true,
)
