// SPDX-FileCopyrightText: 2026 Saalim Quadri <danascape@gmail.com>
// SPDX-License-Identifier: Apache-2.0

package org.prauga.cloud.sdk.agent

/** The first part of every path in an app data archive: where on the phone the file lives. */
internal object ArchiveDomain {
    const val FILE = "file"
    const val DATABASE = "db"
    const val SHARED_PREFS = "sp"
    const val ROOT = "root"
    const val EXTERNAL = "ext"

    /** Device-protected storage, readable before the first unlock (alarms, for example). */
    const val DEVICE = "de"
}
