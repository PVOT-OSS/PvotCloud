// SPDX-FileCopyrightText: 2026 Saalim Quadri <danascape@gmail.com>
// SPDX-License-Identifier: AGPL-3.0-or-later

package org.prauga.cloud.providers.notes

import kotlinx.serialization.Serializable

@Serializable
data class NoteDraft(
    val content: String,
    val title: String,
    val category: String,
    val favorite: Boolean,
)
