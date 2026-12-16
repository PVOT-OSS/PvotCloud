// SPDX-FileCopyrightText: 2026 Saalim Quadri <danascape@gmail.com>
// SPDX-License-Identifier: AGPL-3.0-or-later

package org.prauga.cloud.core.model

sealed interface CloudResult<out T> {
    data class Loaded<T>(val value: T) : CloudResult<T>

    data object SignedOut : CloudResult<Nothing>

    data object Unreachable : CloudResult<Nothing>

    data object Failed : CloudResult<Nothing>
}
