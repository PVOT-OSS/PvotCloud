// SPDX-FileCopyrightText: 2026 Saalim Quadri <danascape@gmail.com>
// SPDX-License-Identifier: AGPL-3.0-or-later

package org.prauga.cloud.core.model

sealed interface SignInOutcome {
    data class SignedIn(val account: CloudAccount) : SignInOutcome

    data object Expired : SignInOutcome

    data object Refused : SignInOutcome

    data object Unreachable : SignInOutcome
}
