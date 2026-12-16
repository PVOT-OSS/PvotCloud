// SPDX-FileCopyrightText: 2026 Saalim Quadri <danascape@gmail.com>
// SPDX-License-Identifier: AGPL-3.0-or-later

package org.prauga.cloud.account

data class SignInUiState(
    val address: String = "",
    val phase: SignInPhase = SignInPhase.ENTERING,
    val error: SignInError? = null,
    val host: String? = null,
    val login: String = "",
    val password: String = "",
)
