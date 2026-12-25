// SPDX-FileCopyrightText: 2026 Saalim Quadri <danascape@gmail.com>
// SPDX-License-Identifier: AGPL-3.0-or-later

package org.prauga.cloud.core.model

/** A file or folder inside a backup; [path] is relative to the top of the backup. */
data class BrowseItem(val name: String, val path: String, val isDirectory: Boolean, val size: Long)
