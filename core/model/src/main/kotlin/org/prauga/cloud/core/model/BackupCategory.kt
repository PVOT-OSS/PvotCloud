// SPDX-FileCopyrightText: 2026 Saalim Quadri <danascape@gmail.com>
// SPDX-License-Identifier: AGPL-3.0-or-later

package org.prauga.cloud.core.model

/** [available] is false for a category the app shows but can't back up yet. */
enum class BackupCategory(val available: Boolean) {
    PHOTOS(available = true),
    CONTACTS(available = false),
    CALENDARS(available = false),
    MESSAGES(available = false),
    APPS(available = true),
    FOLDERS(available = false),
}
