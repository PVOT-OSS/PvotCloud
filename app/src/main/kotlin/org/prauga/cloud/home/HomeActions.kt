// SPDX-FileCopyrightText: 2026 Saalim Quadri <danascape@gmail.com>
// SPDX-License-Identifier: AGPL-3.0-or-later

package org.prauga.cloud.home

/** What the home screen's rows open, outside the home screen itself. */
internal data class HomeActions(
    val onOpenApps: () -> Unit,
    val onOpenRestore: () -> Unit,
    val onAddAccount: () -> Unit,
    val onOpenAccount: (String) -> Unit,
    val onChangeLocation: () -> Unit,
    val onRevealPhrase: () -> Unit,
)
