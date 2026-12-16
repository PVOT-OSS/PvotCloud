// SPDX-FileCopyrightText: 2026 Saalim Quadri <danascape@gmail.com>
// SPDX-License-Identifier: AGPL-3.0-or-later

package org.prauga.cloud.account

sealed interface SignInEvent {
    data class AddressChanged(val address: String) : SignInEvent

    data object Continue : SignInEvent

    data class LoginChanged(val login: String) : SignInEvent

    data class PasswordChanged(val password: String) : SignInEvent

    data object SignInWithPassword : SignInEvent

    data object OpenAgain : SignInEvent

    data object NoBrowser : SignInEvent

    data object Cancel : SignInEvent
}
