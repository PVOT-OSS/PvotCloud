// SPDX-FileCopyrightText: 2026 Saalim Quadri <danascape@gmail.com>
// SPDX-License-Identifier: AGPL-3.0-or-later

package org.prauga.cloud.core.data

import java.time.Clock
import java.util.UUID
import java.util.concurrent.atomic.AtomicReference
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
import org.prauga.cloud.providers.DiscoveryResult
import org.prauga.cloud.providers.ProviderKind
import org.prauga.cloud.providers.ProviderResult
import org.prauga.cloud.providers.ServerAddress
import org.prauga.cloud.providers.ServerDiscovery
import org.prauga.cloud.providers.nextcloud.LoginFlowResult
import org.prauga.cloud.providers.nextcloud.LoginFlowSession
import org.prauga.cloud.providers.nextcloud.LoginFlowStart
import org.prauga.cloud.providers.nextcloud.NextcloudLoginFlow

@Singleton
class DefaultCloudAccountRepository
@Inject
constructor(
    private val source: CloudAccountsDataSource,
    private val secrets: AccountSecretStore,
    private val discovery: ServerDiscovery,
    private val loginFlow: NextcloudLoginFlow,
    private val clients: AccountClientFactory,
    private val clock: Clock,
) : CloudAccountRepository {

    private val pending = AtomicReference<LoginFlowSession?>(null)

    override val accounts: Flow<List<CloudAccount>> = source.accounts

    override suspend fun startSignIn(address: String): SignInStart {
        return when (val found = discovery.discover(address)) {
            DiscoveryResult.InvalidInput -> SignInStart.InvalidAddress
            DiscoveryResult.InMaintenance -> SignInStart.InMaintenance
            DiscoveryResult.Unreachable -> SignInStart.Unreachable
            DiscoveryResult.NotFound -> SignInStart.NotFound
            is DiscoveryResult.Found ->
                when (found.server.kind) {
                    ProviderKind.NEXTCLOUD,
                    ProviderKind.OWNCLOUD -> startBrowserFlow(found.server.address)
                    ProviderKind.WEBDAV -> SignInStart.NotSupported
                }
        }
    }

    override suspend fun finishSignIn(): SignInOutcome {
        val session = checkNotNull(pending.get()) { "no sign-in in progress" }
        val result = loginFlow.await(session)
        pending.compareAndSet(session, null)
        return when (result) {
            LoginFlowResult.Expired -> SignInOutcome.Expired
            LoginFlowResult.Refused -> SignInOutcome.Refused
            is LoginFlowResult.Granted -> SignInOutcome.SignedIn(save(result.credentials))
        }
    }

    override fun cancelSignIn() {
        pending.set(null)
    }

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

    private suspend fun startBrowserFlow(server: ServerAddress): SignInStart =
        when (val started = loginFlow.start(server)) {
            is LoginFlowStart.Started -> {
                pending.set(started.session)
                SignInStart.OpenBrowser(started.session.loginUrl.toString())
            }
            LoginFlowStart.NotSupported -> SignInStart.NotSupported
            LoginFlowStart.Unreachable -> SignInStart.Unreachable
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
