// SPDX-FileCopyrightText: 2026 Saalim Quadri <danascape@gmail.com>
// SPDX-License-Identifier: AGPL-3.0-or-later

package org.prauga.cloud.core.model

/** A folder the user added to the backup; [uri] is its document tree. */
data class SavedFolder(val uri: String, val name: String)
