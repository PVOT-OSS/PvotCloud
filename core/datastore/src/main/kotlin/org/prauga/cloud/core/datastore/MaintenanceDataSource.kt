// SPDX-FileCopyrightText: 2026 Saalim Quadri <danascape@gmail.com>
// SPDX-License-Identifier: AGPL-3.0-or-later

package org.prauga.cloud.core.datastore

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import java.time.Instant
import javax.inject.Inject
import kotlinx.coroutines.flow.first

class MaintenanceDataSource @Inject constructor(private val dataStore: DataStore<Preferences>) {

    suspend fun lastCleanUp(): Instant? =
        dataStore.data.first()[LAST_CLEAN_UP]?.let(Instant::ofEpochMilli)

    suspend fun recordCleanUp(at: Instant) {
        dataStore.edit { it[LAST_CLEAN_UP] = at.toEpochMilli() }
    }

    private companion object {
        val LAST_CLEAN_UP = longPreferencesKey("last_clean_up")
    }
}
