// SPDX-FileCopyrightText: 2026 Saalim Quadri <danascape@gmail.com>
// SPDX-License-Identifier: AGPL-3.0-or-later

package org.prauga.cloud.core.model

data class CloudAccount(
    val id: String,
    val provider: CloudProvider,
    val server: String,
    val loginName: String,
    val displayName: String?,
    val email: String?,
    val storage: CloudStorage?,
    val photos: PhotoSync = PhotoSync(),
)
