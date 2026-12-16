// SPDX-FileCopyrightText: 2026 Saalim Quadri <danascape@gmail.com>
// SPDX-License-Identifier: AGPL-3.0-or-later

package org.prauga.cloud.core.datastore

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import java.time.Instant
import javax.inject.Inject

private val LAST_VERIFIED_AT = longPreferencesKey("last_verified_at")

internal fun Preferences.readLastVerified(): Instant? =
    this[LAST_VERIFIED_AT]?.let(Instant::ofEpochMilli)

class VerificationDataSource @Inject constructor(private val dataStore: DataStore<Preferences>) {
    suspend fun recordVerified(at: Instant) {
        dataStore.edit { it[LAST_VERIFIED_AT] = at.toEpochMilli() }
    }
}
