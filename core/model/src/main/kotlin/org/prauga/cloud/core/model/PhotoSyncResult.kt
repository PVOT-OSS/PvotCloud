// SPDX-FileCopyrightText: 2026 Saalim Quadri <danascape@gmail.com>
// SPDX-License-Identifier: AGPL-3.0-or-later

package org.prauga.cloud.core.model

enum class PhotoSyncResult {
    STORAGE_FULL,
    SIGNED_OUT,
    UNREACHABLE,
    PARTLY_DONE,
    DONE,
    NOTHING_TO_DO,
}
