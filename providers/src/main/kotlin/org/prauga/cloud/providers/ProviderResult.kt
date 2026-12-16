// SPDX-FileCopyrightText: 2026 Saalim Quadri <danascape@gmail.com>
// SPDX-License-Identifier: AGPL-3.0-or-later

package org.prauga.cloud.providers

sealed interface ProviderResult<out T> {
    data class Success<T>(val value: T) : ProviderResult<T>

    data object SignedOut : ProviderResult<Nothing>

    data object Unreachable : ProviderResult<Nothing>

    data class Failed(val httpCode: Int) : ProviderResult<Nothing>
}
