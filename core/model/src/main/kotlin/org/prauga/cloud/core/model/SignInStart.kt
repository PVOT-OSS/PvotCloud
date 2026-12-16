// SPDX-FileCopyrightText: 2026 Saalim Quadri <danascape@gmail.com>
// SPDX-License-Identifier: AGPL-3.0-or-later

package org.prauga.cloud.core.model

sealed interface SignInStart {
    data class OpenBrowser(val url: String) : SignInStart

    data object InvalidAddress : SignInStart

    data object Unreachable : SignInStart

    data object InMaintenance : SignInStart

    data object NotSupported : SignInStart

    data object NotFound : SignInStart

    data class NeedsPassword(val host: String) : SignInStart
}
