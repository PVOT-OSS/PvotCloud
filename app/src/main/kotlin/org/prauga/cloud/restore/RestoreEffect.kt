// SPDX-FileCopyrightText: 2026 Saalim Quadri <danascape@gmail.com>
// SPDX-License-Identifier: AGPL-3.0-or-later

package org.prauga.cloud.restore

import java.io.File

sealed interface RestoreEffect {
    /** Hand [file] to the app that imports it, such as Contacts for a vCard. */
    data class Open(val file: File) : RestoreEffect

    data object ImportFailed : RestoreEffect
}
