// SPDX-FileCopyrightText: 2026 Saalim Quadri <danascape@gmail.com>
// SPDX-License-Identifier: AGPL-3.0-or-later

package org.prauga.cloud.core.datastore

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import java.time.Instant
import javax.inject.Inject
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import org.prauga.cloud.core.model.CloudAccount
import org.prauga.cloud.core.model.CloudProvider
import org.prauga.cloud.core.model.CloudStorage

class CloudAccountsDataSource
@Inject
constructor(@CloudAccounts private val dataStore: DataStore<Preferences>) {

    val accounts: Flow<List<CloudAccount>> =
        dataStore.data.map { preferences ->
            preferences[IDS]
                .orEmpty()
                .mapNotNull { id ->
                    account(preferences, id)?.let { it to (preferences[addedKey(id)] ?: 0L) }
                }
                .sortedBy { it.second }
                .map { it.first }
        }

    suspend fun add(account: CloudAccount, addedAt: Instant) {
        dataStore.edit { preferences ->
            preferences[IDS] = preferences[IDS].orEmpty() + account.id
            preferences[addedKey(account.id)] = addedAt.toEpochMilli()
            preferences[providerKey(account.id)] = account.provider.name
            preferences[serverKey(account.id)] = account.server
            preferences[loginKey(account.id)] = account.loginName
            writeProfile(
                preferences,
                account.id,
                account.displayName,
                account.email,
                account.storage,
            )
        }
    }

    suspend fun updateProfile(
        id: String,
        displayName: String?,
        email: String?,
        storage: CloudStorage,
    ) {
        dataStore.edit { preferences ->
            if (id in preferences[IDS].orEmpty())
                writeProfile(preferences, id, displayName, email, storage)
        }
    }

    suspend fun setPhotosEnabled(id: String, enabled: Boolean) {
        dataStore.edit { preferences ->
            if (id in preferences[IDS].orEmpty()) preferences.writePhotosEnabled(id, enabled)
        }
    }

    suspend fun recordPhotoSync(id: String, at: Instant, uploaded: Int, total: Int) {
        dataStore.edit { preferences ->
            if (id in preferences[IDS].orEmpty())
                preferences.writePhotoSync(id, at, uploaded, total)
        }
    }

    suspend fun remove(id: String) {
        dataStore.edit { preferences ->
            preferences[IDS] = preferences[IDS].orEmpty() - id
            keysFor(id).forEach { preferences.remove(it) }
        }
    }

    private fun account(preferences: Preferences, id: String): CloudAccount? {
        val provider = CloudProvider.entries.firstOrNull { it.name == preferences[providerKey(id)] }
        val server = preferences[serverKey(id)]
        val login = preferences[loginKey(id)]
        return if (provider == null || server == null || login == null) {
            null
        } else {
            CloudAccount(
                id = id,
                provider = provider,
                server = server,
                loginName = login,
                displayName = preferences[nameKey(id)],
                email = preferences[emailKey(id)],
                storage = storage(preferences, id),
                photos = preferences.readPhotoSync(id),
            )
        }
    }

    private fun storage(preferences: Preferences, id: String): CloudStorage? {
        val used = preferences[usedKey(id)]
        val checkedAt = preferences[checkedKey(id)]
        return if (used == null || checkedAt == null) null
        else CloudStorage(used, preferences[totalKey(id)], Instant.ofEpochMilli(checkedAt))
    }

    private fun writeProfile(
        preferences: MutablePreferences,
        id: String,
        displayName: String?,
        email: String?,
        storage: CloudStorage?,
    ) {
        preferences.putOrRemove(nameKey(id), displayName)
        preferences.putOrRemove(emailKey(id), email)
        preferences.putOrRemove(usedKey(id), storage?.usedBytes)
        preferences.putOrRemove(totalKey(id), storage?.totalBytes)
        preferences.putOrRemove(checkedKey(id), storage?.checkedAt?.toEpochMilli())
    }

    private fun <T> MutablePreferences.putOrRemove(key: Preferences.Key<T>, value: T?) {
        if (value == null) remove(key) else this[key] = value
    }

    private companion object {
        val IDS = stringSetPreferencesKey("account_ids")

        fun addedKey(id: String) = longPreferencesKey("added_at_$id")

        fun providerKey(id: String) = stringPreferencesKey("provider_$id")

        fun serverKey(id: String) = stringPreferencesKey("server_$id")

        fun loginKey(id: String) = stringPreferencesKey("login_$id")

        fun nameKey(id: String) = stringPreferencesKey("display_name_$id")

        fun emailKey(id: String) = stringPreferencesKey("email_$id")

        fun usedKey(id: String) = longPreferencesKey("used_bytes_$id")

        fun totalKey(id: String) = longPreferencesKey("total_bytes_$id")

        fun checkedKey(id: String) = longPreferencesKey("checked_at_$id")

        fun keysFor(id: String): List<Preferences.Key<*>> =
            listOf(
                addedKey(id),
                providerKey(id),
                serverKey(id),
                loginKey(id),
                nameKey(id),
                emailKey(id),
                usedKey(id),
                totalKey(id),
                checkedKey(id),
            ) + photoKeys(id)
    }
}
