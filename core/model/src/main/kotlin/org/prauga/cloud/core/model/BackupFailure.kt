// SPDX-FileCopyrightText: 2026 Saalim Quadri <danascape@gmail.com>
// SPDX-License-Identifier: AGPL-3.0-or-later

package org.prauga.cloud.core.model

enum class BackupFailure {
    NOT_SET_UP,
    LOCATION_UNAVAILABLE,
    ACCOUNT_SIGNED_OUT,
    STORAGE_FULL,
    WRONG_PHRASE,
    DAMAGED_REPOSITORY,
}
