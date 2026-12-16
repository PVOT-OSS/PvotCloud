// SPDX-FileCopyrightText: 2026 Saalim Quadri <danascape@gmail.com>
// SPDX-License-Identifier: AGPL-3.0-or-later

package org.prauga.cloud.core.data

import org.prauga.cloud.sources.MediaItem

private val STORAGE_ROOTS = setOf("DCIM", "Pictures", "Movies")

internal fun MediaItem.cloudPath(): String {
    val segments = relativePath.split('/').filter(String::isNotEmpty)
    val folders = if (segments.firstOrNull() in STORAGE_ROOTS) segments.drop(1) else segments
    return (folders + name).joinToString("/")
}
