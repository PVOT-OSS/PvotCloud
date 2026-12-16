// SPDX-FileCopyrightText: 2026 Saalim Quadri <danascape@gmail.com>
// SPDX-License-Identifier: AGPL-3.0-or-later

package org.prauga.cloud.core.model

enum class VerifyOutcome {
    VERIFIED,
    PROBLEMS_FOUND,
    NOT_SET_UP,
    LOCATION_UNAVAILABLE,
    ACCOUNT_SIGNED_OUT,
    WRONG_PHRASE,
}
