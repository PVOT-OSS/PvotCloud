// SPDX-FileCopyrightText: 2026 Saalim Quadri <danascape@gmail.com>
// SPDX-License-Identifier: AGPL-3.0-or-later

package org.prauga.cloud.account

import org.prauga.cloud.core.model.CloudResult

sealed interface Loadable<out T> {
    data object Loading : Loadable<Nothing>

    data class Loaded<T>(val value: T) : Loadable<T>

    data object SignedOut : Loadable<Nothing>

    data object Unavailable : Loadable<Nothing>
}

internal fun <T> CloudResult<T>.toLoadable(): Loadable<T> =
    when (this) {
        is CloudResult.Loaded -> Loadable.Loaded(value)
        CloudResult.SignedOut -> Loadable.SignedOut
        CloudResult.Unreachable,
        CloudResult.Failed -> Loadable.Unavailable
    }
