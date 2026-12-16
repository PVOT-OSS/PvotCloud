// SPDX-FileCopyrightText: 2026 Saalim Quadri <danascape@gmail.com>
// SPDX-License-Identifier: AGPL-3.0-or-later

package org.prauga.cloud.home

sealed interface HomeEvent {
    data object Retry : HomeEvent

    data object BackUpNow : HomeEvent

    data object RefreshAccounts : HomeEvent

    data object Verify : HomeEvent
}
