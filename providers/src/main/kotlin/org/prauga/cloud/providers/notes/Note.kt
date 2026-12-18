// SPDX-FileCopyrightText: 2026 Saalim Quadri <danascape@gmail.com>
// SPDX-License-Identifier: AGPL-3.0-or-later

package org.prauga.cloud.providers.notes

import kotlinx.serialization.Serializable

@Serializable
data class Note(
    val id: Long,
    val etag: String = "",
    val title: String = "",
    val category: String = "",
    val favorite: Boolean = false,
    val modified: Long = 0,
    val readonly: Boolean = false,
    val content: String? = null,
)
