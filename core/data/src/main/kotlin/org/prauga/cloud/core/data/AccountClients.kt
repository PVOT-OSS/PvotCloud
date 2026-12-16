// SPDX-FileCopyrightText: 2026 Saalim Quadri <danascape@gmail.com>
// SPDX-License-Identifier: AGPL-3.0-or-later

package org.prauga.cloud.core.data

import javax.inject.Inject
import kotlinx.coroutines.flow.first
import org.prauga.cloud.core.datastore.CloudAccountsDataSource
import org.prauga.cloud.core.keys.AccountSecretStore
import org.prauga.cloud.core.model.CloudAccount
import org.prauga.cloud.providers.AccountClient
import org.prauga.cloud.providers.AccountCredentials
import org.prauga.cloud.providers.ProviderResult
import org.prauga.cloud.providers.ServerAddress
import org.prauga.cloud.repo.Backend

class AccountClients
@Inject
constructor(
    private val source: CloudAccountsDataSource,
    private val secrets: AccountSecretStore,
    private val factory: AccountClientFactory,
) {
    suspend fun find(accountId: String): CloudAccount? =
        source.accounts.first().firstOrNull { it.id == accountId }

    suspend fun forAccount(accountId: String): AccountClient? =
        find(accountId)?.let { forAccount(it) }

    suspend fun forAccount(account: CloudAccount): AccountClient? {
        val secret = secrets.load(account.id)
        val server = ServerAddress.parse(account.server)
        return if (secret == null || server == null) null
        else
            factory.create(
                AccountCredentials(server, account.provider.toKind(), account.loginName, secret)
            )
    }

    suspend fun backupBackend(accountId: String): Backend? =
        (forAccount(accountId)?.backupBackend(BACKUP_FOLDER) as? ProviderResult.Success)?.value

    private companion object {
        const val BACKUP_FOLDER = "Pvot Cloud"
    }
}
