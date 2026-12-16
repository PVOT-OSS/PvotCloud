// SPDX-FileCopyrightText: 2026 Saalim Quadri <danascape@gmail.com>
// SPDX-License-Identifier: AGPL-3.0-or-later

package org.prauga.cloud.providers.nextcloud

import assertk.assertThat
import assertk.assertions.isEqualTo
import assertk.assertions.isInstanceOf
import assertk.assertions.prop
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import mockwebserver3.MockResponse
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.prauga.cloud.providers.AccountCredentials
import org.prauga.cloud.providers.ProviderKind
import org.prauga.cloud.providers.ServerAddress
import org.prauga.cloud.providers.TlsServer

class NextcloudLoginFlowTest {
    private val tls = TlsServer()

    @Before
    fun setUp() {
        tls.start()
    }

    @After
    fun tearDown() {
        tls.close()
    }

    @Test
    fun start_postsToLoginV2_andReturnsTheBrowserUrl() = runTest {
        tls.server.enqueue(json(startBody()))

        val result = flow().start(tls.address)

        assertThat(result)
            .isInstanceOf<LoginFlowStart.Started>()
            .transform { it.session.loginUrl.toString() }
            .isEqualTo(tls.url("/login/v2/flow/abc"))
        val request = tls.server.takeRequest()
        assertThat(request.method).isEqualTo("POST")
        assertThat(request.url.encodedPath).isEqualTo("/index.php/login/v2")
    }

    @Test
    fun start_serverWithoutLoginFlow_isNotSupported() = runTest {
        tls.server.enqueue(MockResponse.Builder().code(404).build())

        assertThat(flow().start(tls.address)).isEqualTo(LoginFlowStart.NotSupported)
    }

    @Test
    fun start_plainHttpPollEndpoint_isNotSupported() = runTest {
        tls.server.enqueue(json(startBody(endpoint = "http://evil.example/poll")))

        assertThat(flow().start(tls.address)).isEqualTo(LoginFlowStart.NotSupported)
    }

    @Test
    fun start_closedServer_isUnreachable() = runTest {
        val address = tls.address
        tls.close()

        assertThat(flow().start(address)).isEqualTo(LoginFlowStart.Unreachable)
    }

    @Test
    fun await_pollsUntilGranted_andSendsTheToken() = runTest {
        tls.server.enqueue(json(startBody()))
        tls.server.enqueue(MockResponse.Builder().code(404).build())
        tls.server.enqueue(MockResponse.Builder().code(404).build())
        tls.server.enqueue(json(grantBody()))
        val testSubject = flow()
        val session = (testSubject.start(tls.address) as LoginFlowStart.Started).session

        val result = testSubject.await(session)

        assertThat(result)
            .isInstanceOf<LoginFlowResult.Granted>()
            .prop(LoginFlowResult.Granted::credentials)
            .isEqualTo(
                AccountCredentials(
                    requireNotNull(ServerAddress.parse("https://murena.io")),
                    ProviderKind.NEXTCLOUD,
                    "jane",
                    "app-secret",
                )
            )
        tls.server.takeRequest()
        val poll = tls.server.takeRequest()
        assertThat(poll.url.encodedPath).isEqualTo("/login/v2/poll")
        assertThat(poll.body?.utf8()).isEqualTo("token=poll-token")
    }

    @Test
    fun await_grantWithoutPassword_isRefused() = runTest {
        tls.server.enqueue(json(startBody()))
        tls.server.enqueue(json(grantBody(password = "")))
        val testSubject = flow()
        val session = (testSubject.start(tls.address) as LoginFlowStart.Started).session

        assertThat(testSubject.await(session)).isEqualTo(LoginFlowResult.Refused)
    }

    @Test
    fun await_neverGranted_expires() = runTest {
        tls.server.enqueue(json(startBody()))
        repeat(POLLS_BEFORE_TIMEOUT) {
            tls.server.enqueue(MockResponse.Builder().code(404).build())
        }
        val testSubject = flow()
        val session = (testSubject.start(tls.address) as LoginFlowStart.Started).session

        assertThat(testSubject.await(session)).isEqualTo(LoginFlowResult.Expired)
    }

    private fun TestScope.flow() =
        NextcloudLoginFlow(
            tls.client,
            StandardTestDispatcher(testScheduler),
            pollInterval = 1.seconds,
            timeout = POLLS_BEFORE_TIMEOUT.seconds,
        )

    private fun startBody(endpoint: String = tls.url("/login/v2/poll")) =
        """{"poll":{"token":"poll-token","endpoint":"$endpoint"},"login":"${tls.url("/login/v2/flow/abc")}"}"""

    private fun grantBody(password: String = "app-secret") =
        """{"server":"https://murena.io","loginName":"jane","appPassword":"$password"}"""

    private fun json(body: String) =
        MockResponse.Builder().addHeader("Content-Type", "application/json").body(body).build()

    private companion object {
        const val POLLS_BEFORE_TIMEOUT = 3
    }
}
