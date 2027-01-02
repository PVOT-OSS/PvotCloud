// SPDX-FileCopyrightText: 2026 Saalim Quadri <danascape@gmail.com>
// SPDX-License-Identifier: AGPL-3.0-or-later

package org.prauga.cloud.core.model

sealed interface SavedLocation {
    val name: String

    data class Folder(val uri: String, override val name: String, val folder: String? = null) :
        SavedLocation

    data class Cloud(
        val accountId: String,
        override val name: String,
        val folder: String = DEFAULT_FOLDER,
    ) : SavedLocation {
        companion object {
            const val DEFAULT_FOLDER = SHARED_FOLDER
        }
    }

    companion object {
        const val SHARED_FOLDER = "Pvot Cloud"

        fun phoneFolder(model: String): String = "$SHARED_FOLDER ($model)"

        fun isPhoneFolder(name: String): Boolean =
            name.startsWith("$SHARED_FOLDER (") && name.endsWith(")")
    }
}
