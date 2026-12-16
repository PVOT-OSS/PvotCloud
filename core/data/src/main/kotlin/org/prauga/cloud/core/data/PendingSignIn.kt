// SPDX-FileCopyrightText: 2026 Saalim Quadri <danascape@gmail.com>
// SPDX-License-Identifier: AGPL-3.0-or-later

package org.prauga.cloud.core.data

import java.util.concurrent.atomic.AtomicReference
import javax.inject.Inject
import org.prauga.cloud.core.model.SignInStart
import org.prauga.cloud.providers.DiscoveryResult
import org.prauga.cloud.providers.ProviderKind
import org.prauga.cloud.providers.ServerDiscovery
import org.prauga.cloud.providers.ServerInfo
import org.prauga.cloud.providers.nextcloud.LoginFlowResult
import org.prauga.cloud.providers.nextcloud.LoginFlowSession
import org.prauga.cloud.providers.nextcloud.LoginFlowStart
import org.prauga.cloud.providers.nextcloud.NextcloudLoginFlow

class PendingSignIn
@Inject
constructor(private val discovery: ServerDiscovery, private val loginFlow: NextcloudLoginFlow) {
    private val browser = AtomicReference<LoginFlowSession?>(null)
    private val password = AtomicReference<ServerInfo?>(null)

    suspend fun start(address: String): SignInStart =
        when (val found = discovery.discover(address)) {
            DiscoveryResult.InvalidInput -> SignInStart.InvalidAddress
            DiscoveryResult.InMaintenance -> SignInStart.InMaintenance
            DiscoveryResult.Unreachable -> SignInStart.Unreachable
            DiscoveryResult.NotFound -> SignInStart.NotFound
            is DiscoveryResult.Found ->
                when (found.server.kind) {
                    ProviderKind.NEXTCLOUD,
                    ProviderKind.OWNCLOUD -> startBrowser(found.server)
                    ProviderKind.WEBDAV -> askForPassword(found.server)
                }
        }

    suspend fun awaitBrowser(): LoginFlowResult {
        val session = checkNotNull(browser.get()) { "no sign-in in progress" }
        return loginFlow.await(session).also { browser.compareAndSet(session, null) }
    }

    fun passwordServer(): ServerInfo =
        checkNotNull(password.get()) { "no password sign-in in progress" }

    fun cancel() {
        browser.set(null)
        password.set(null)
    }

    private suspend fun startBrowser(server: ServerInfo): SignInStart =
        when (val started = loginFlow.start(server.address)) {
            is LoginFlowStart.Started -> {
                browser.set(started.session)
                SignInStart.OpenBrowser(started.session.loginUrl.toString())
            }
            LoginFlowStart.NotSupported -> askForPassword(server)
            LoginFlowStart.Unreachable -> SignInStart.Unreachable
        }

    private fun askForPassword(server: ServerInfo): SignInStart {
        password.set(server)
        return SignInStart.NeedsPassword(server.address.url.host)
    }
}
