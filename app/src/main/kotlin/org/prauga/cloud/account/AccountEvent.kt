// SPDX-FileCopyrightText: 2026 Saalim Quadri <danascape@gmail.com>
// SPDX-License-Identifier: AGPL-3.0-or-later

package org.prauga.cloud.account

sealed interface AccountEvent {
    data object Refresh : AccountEvent

    data object SignOut : AccountEvent

    data class SetPhotos(val enabled: Boolean) : AccountEvent
}
