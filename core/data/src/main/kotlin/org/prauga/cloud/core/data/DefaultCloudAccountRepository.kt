// SPDX-FileCopyrightText: 2026 Saalim Quadri <danascape@gmail.com>
// SPDX-License-Identifier: AGPL-3.0-or-later

package org.prauga.cloud.core.data

import java.time.Clock
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import org.prauga.cloud.core.datastore.CloudAccountsDataSource
import org.prauga.cloud.core.keys.AccountSecretStore
import org.prauga.cloud.core.model.CloudAccount
import org.prauga.cloud.core.model.CloudResult
import org.prauga.cloud.core.model.CloudServiceSummary
import org.prauga.cloud.core.model.CloudStorage
import org.prauga.cloud.core.model.RefreshOutcome
import org.prauga.cloud.core.model.SignInOutcome
import org.prauga.cloud.core.model.SignInStart
import org.prauga.cloud.core.model.SignOutOutcome
import org.prauga.cloud.core.model.StorageEntry
import org.prauga.cloud.providers.AccountClient
import org.prauga.cloud.providers.AccountCredentials
import org.prauga.cloud.providers.ProviderResult
import org.prauga.cloud.providers.ServerAddress
import org.prauga.cloud.providers.nextcloud.LoginFlowResult

@Singleton
class DefaultCloudAccountRepository
@Inject
constructor(
    private val source: CloudAccountsDataSource,
    private val secrets: AccountSecretStore,
    private val signIn: PendingSignIn,
    private val clients: AccountClientFactory,
    private val clock: Clock,
) : CloudAccountRepository {

    override val accounts: Flow<List<CloudAccount>> = source.accounts

    override suspend fun startSignIn(address: String): SignInStart = signIn.start(address)

    override suspend fun finishSignIn(): SignInOutcome =
        when (val result = signIn.awaitBrowser()) {
            LoginFlowResult.Expired -> SignInOutcome.Expired
            LoginFlowResult.Refused -> SignInOutcome.Refused
            is LoginFlowResult.Granted -> SignInOutcome.SignedIn(save(result.credentials))
        }

    override suspend fun signInWithPassword(loginName: String, password: String): SignInOutcome {
        val server = signIn.passwordServer()
        val credentials =
            AccountCredentials(server.address, server.kind, loginName.trim(), password)
        return when (clients.create(credentials).profile()) {
            is ProviderResult.Success -> {
                signIn.cancel()
                SignInOutcome.SignedIn(save(credentials))
            }
            ProviderResult.Unreachable -> SignInOutcome.Unreachable
            ProviderResult.SignedOut,
            is ProviderResult.Failed -> SignInOutcome.Refused
        }
    }

    override fun cancelSignIn() = signIn.cancel()

    override suspend fun refresh(accountId: String): RefreshOutcome {
        val client = find(accountId)?.let { clientFor(it) } ?: return RefreshOutcome.SIGNED_OUT
        return when (val result = client.profile()) {
            is ProviderResult.Success -> {
                val profile = result.value
                source.updateProfile(
                    accountId,
                    profile.displayName,
                    profile.email,
                    CloudStorage(
                        profile.storage.usedBytes,
                        profile.storage.totalBytes,
                        clock.instant(),
                    ),
                )
                RefreshOutcome.UPDATED
            }
            ProviderResult.SignedOut -> RefreshOutcome.SIGNED_OUT
            ProviderResult.Unreachable -> RefreshOutcome.UNREACHABLE
            is ProviderResult.Failed -> RefreshOutcome.FAILED
        }
    }

    override suspend fun storageBreakdown(accountId: String): CloudResult<List<StorageEntry>> {
        val client = find(accountId)?.let { clientFor(it) } ?: return CloudResult.SignedOut
        return client.storageBreakdown().toCloudResult { items ->
            items
                .map { StorageEntry(it.name, it.bytes, it.isFolder) }
                .sortedByDescending { it.bytes }
        }
    }

    override suspend fun services(accountId: String): CloudResult<List<CloudServiceSummary>> {
        val client = find(accountId)?.let { clientFor(it) } ?: return CloudResult.SignedOut
        return client.services().toCloudResult { summaries ->
            summaries.map {
                CloudServiceSummary(it.kind.toModel(), it.items, it.bytes, it.collections)
            }
        }
    }

    override suspend fun signOut(accountId: String): SignOutOutcome {
        val revoked =
            find(accountId)
                ?.let { clientFor(it) }
                ?.revoke()
                .let {
                    it is ProviderResult.Success || it == ProviderResult.SignedOut
                }
        secrets.delete(accountId)
        source.remove(accountId)
        return if (revoked) SignOutOutcome.REVOKED else SignOutOutcome.NOT_REVOKED
    }

    private suspend fun save(credentials: AccountCredentials): CloudAccount {
        val server = credentials.server.toString()
        val existing =
            source.accounts.first().firstOrNull {
                it.server == server && it.loginName == credentials.loginName
            }
        val replaced = existing?.let { clientFor(it) }
        val id = existing?.id ?: UUID.randomUUID().toString()
        secrets.save(id, credentials.secret)
        if (existing == null) {
            source.add(
                CloudAccount(
                    id,
                    credentials.kind.toModel(),
                    server,
                    credentials.loginName,
                    null,
                    null,
                    null,
                ),
                clock.instant(),
            )
        }
        replaced?.revoke()
        refresh(id)
        return checkNotNull(find(id)) { "the account was removed while signing in" }
    }

    private suspend fun find(accountId: String): CloudAccount? =
        source.accounts.first().firstOrNull { it.id == accountId }

    private suspend fun clientFor(account: CloudAccount): AccountClient? {
        val secret = secrets.load(account.id)
        val server = ServerAddress.parse(account.server)
        return if (secret == null || server == null) null
        else
            clients.create(
                AccountCredentials(server, account.provider.toKind(), account.loginName, secret)
            )
    }
}
