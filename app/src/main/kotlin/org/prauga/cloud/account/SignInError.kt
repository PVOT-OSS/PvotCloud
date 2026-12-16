// SPDX-FileCopyrightText: 2026 Saalim Quadri <danascape@gmail.com>
// SPDX-License-Identifier: AGPL-3.0-or-later

package org.prauga.cloud.account

enum class SignInError {
    INVALID_ADDRESS,
    UNREACHABLE,
    IN_MAINTENANCE,
    NOT_SUPPORTED,
    NOT_FOUND,
    EXPIRED,
    REFUSED,
    NO_BROWSER,
    WRONG_PASSWORD,
}
