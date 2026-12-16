// SPDX-FileCopyrightText: 2026 Saalim Quadri <danascape@gmail.com>
// SPDX-License-Identifier: AGPL-3.0-or-later

package org.prauga.cloud.core.datastore

import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import java.time.Instant
import org.prauga.cloud.core.model.PhotoSync

private fun enabledKey(id: String) = booleanPreferencesKey("photos_enabled_$id")

private fun syncedKey(id: String) = longPreferencesKey("photos_synced_at_$id")

private fun uploadedKey(id: String) = intPreferencesKey("photos_uploaded_$id")

private fun totalKey(id: String) = intPreferencesKey("photos_total_$id")

internal fun photoKeys(id: String): List<Preferences.Key<*>> =
    listOf(enabledKey(id), syncedKey(id), uploadedKey(id), totalKey(id))

internal fun Preferences.readPhotoSync(id: String): PhotoSync =
    PhotoSync(
        enabled = this[enabledKey(id)] ?: false,
        syncedAt = this[syncedKey(id)]?.let(Instant::ofEpochMilli),
        uploaded = this[uploadedKey(id)] ?: 0,
        total = this[totalKey(id)] ?: 0,
    )

internal fun MutablePreferences.writePhotosEnabled(id: String, enabled: Boolean) {
    this[enabledKey(id)] = enabled
}

internal fun MutablePreferences.writePhotoSync(id: String, at: Instant, uploaded: Int, total: Int) {
    this[syncedKey(id)] = at.toEpochMilli()
    this[uploadedKey(id)] = uploaded
    this[totalKey(id)] = total
}
