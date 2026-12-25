// SPDX-FileCopyrightText: 2026 Saalim Quadri <danascape@gmail.com>
// SPDX-License-Identifier: AGPL-3.0-or-later

package org.prauga.cloud.core.datastore

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringSetPreferencesKey
import javax.inject.Inject
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import org.prauga.cloud.core.model.SavedFolder

class BackupFoldersDataSource @Inject constructor(private val dataStore: DataStore<Preferences>) {

    val folders: Flow<List<SavedFolder>> =
        dataStore.data.map { preferences ->
            preferences[FOLDERS]
                .orEmpty()
                .mapNotNull { stored ->
                    val uri = stored.substringBefore(SEPARATOR, "")
                    val name = stored.substringAfter(SEPARATOR, "")
                    if (uri.isEmpty()) null else SavedFolder(uri, name)
                }
                .sortedBy { it.name.lowercase() }
        }

    suspend fun add(folder: SavedFolder) {
        dataStore.edit { it[FOLDERS] = it[FOLDERS].orEmpty() + encode(folder) }
    }

    suspend fun remove(uri: String) {
        dataStore.edit { preferences ->
            preferences[FOLDERS] =
                preferences[FOLDERS].orEmpty().filterNot { it.startsWith(uri + SEPARATOR) }.toSet()
        }
    }

    private fun encode(folder: SavedFolder) = folder.uri + SEPARATOR + folder.name

    private companion object {
        val FOLDERS = stringSetPreferencesKey("folders")
        const val SEPARATOR = "\n"
    }
}
