// SPDX-FileCopyrightText: 2026 Saalim Quadri <danascape@gmail.com>
// SPDX-License-Identifier: AGPL-3.0-or-later

package org.prauga.cloud.core.model

import java.time.Instant

data class PhotoSync(
    val enabled: Boolean = false,
    val syncedAt: Instant? = null,
    val uploaded: Int = 0,
    val total: Int = 0,
)
