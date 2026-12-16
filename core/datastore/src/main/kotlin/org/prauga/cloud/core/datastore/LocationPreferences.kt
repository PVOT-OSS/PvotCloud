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

internal fun Preferences.readLocation(): SavedLocation? {
    val name = this[LOCATION_NAME] ?: return null
    val account = this[LOCATION_ACCOUNT]
    val uri = this[LOCATION_URI]
    return when {
        account != null -> SavedLocation.Cloud(account, name)
        uri != null -> SavedLocation.Folder(uri, name)
        else -> null
    }
}

internal fun MutablePreferences.writeLocation(location: SavedLocation) {
    this[LOCATION_NAME] = location.name
    when (location) {
        is SavedLocation.Folder -> {
            this[LOCATION_URI] = location.uri
            remove(LOCATION_ACCOUNT)
        }
        is SavedLocation.Cloud -> {
            this[LOCATION_ACCOUNT] = location.accountId
            remove(LOCATION_URI)
        }
    }
}
