// SPDX-FileCopyrightText: 2026 Saalim Quadri <danascape@gmail.com>
// SPDX-License-Identifier: AGPL-3.0-or-later

package org.prauga.cloud.core.datastore

import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.stringPreferencesKey
import org.prauga.cloud.core.model.SavedLocation

private val LOCATION_URI = stringPreferencesKey("location_uri")
private val LOCATION_NAME = stringPreferencesKey("location_name")
private val LOCATION_ACCOUNT = stringPreferencesKey("location_account")
private val LOCATION_FOLDER = stringPreferencesKey("location_folder")

internal fun Preferences.readLocation(): SavedLocation? {
    val name = this[LOCATION_NAME] ?: return null
    val account = this[LOCATION_ACCOUNT]
    val uri = this[LOCATION_URI]
    return when {
        account != null ->
            SavedLocation.Cloud(
                account,
                name,
                this[LOCATION_FOLDER] ?: SavedLocation.Cloud.DEFAULT_FOLDER,
            )
        uri != null -> SavedLocation.Folder(uri, name, this[LOCATION_FOLDER])
        else -> null
    }
}

internal fun MutablePreferences.writeLocation(location: SavedLocation) {
    this[LOCATION_NAME] = location.name
    when (location) {
        is SavedLocation.Folder -> {
            this[LOCATION_URI] = location.uri
            remove(LOCATION_ACCOUNT)
            val folder = location.folder
            if (folder == null) remove(LOCATION_FOLDER) else this[LOCATION_FOLDER] = folder
        }
        is SavedLocation.Cloud -> {
            this[LOCATION_ACCOUNT] = location.accountId
            this[LOCATION_FOLDER] = location.folder
            remove(LOCATION_URI)
        }
    }
}
