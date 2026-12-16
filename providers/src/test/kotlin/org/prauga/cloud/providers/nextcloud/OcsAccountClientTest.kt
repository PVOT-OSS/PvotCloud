// SPDX-FileCopyrightText: 2026 Saalim Quadri <danascape@gmail.com>
// SPDX-License-Identifier: AGPL-3.0-or-later

package org.prauga.cloud.providers.nextcloud

import assertk.assertThat
import assertk.assertions.isEqualTo
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import mockwebserver3.MockResponse
import okhttp3.Credentials
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.prauga.cloud.providers.AccountCredentials
import org.prauga.cloud.providers.AccountProfile
import org.prauga.cloud.providers.ProviderKind
import org.prauga.cloud.providers.ProviderResult
import org.prauga.cloud.providers.StorageUsage
import org.prauga.cloud.providers.TlsServer

class OcsAccountClientTest {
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
    fun profile_readsNameEmailAndQuota() = runTest {
        tls.server.enqueue(
            json(
                user(quota = """{"free":1000,"used":250,"total":1250,"relative":20,"quota":1250}""")
            )
        )

        val result = client().profile()

        assertThat(result)
            .isEqualTo(
                ProviderResult.Success(
                    AccountProfile("Jane Doe", "jane@murena.io", StorageUsage(250, 1250))
                )
            )
        val request = tls.server.takeRequest()
        assertThat(request.url.encodedPath).isEqualTo("/ocs/v2.php/cloud/user")
        assertThat(request.headers["OCS-APIRequest"]).isEqualTo("true")
        assertThat(request.headers["Authorization"])
            .isEqualTo(Credentials.basic("jane", "app-secret"))
    }

    @Test
    fun profile_unlimitedQuota_hasNoTotal() = runTest {
        tls.server.enqueue(
            json(user(quota = """{"free":-3,"used":4096,"total":4093,"relative":0,"quota":-3}"""))
        )

        assertThat(client().profile())
            .isEqualTo(
                ProviderResult.Success(
                    AccountProfile("Jane Doe", "jane@murena.io", StorageUsage(4096, null))
                )
            )
    }

    @Test
    fun profile_blankEmail_isNull() = runTest {
        tls.server.enqueue(json(user(email = "", quota = """{"used":1,"total":2,"quota":2}""")))

        assertThat(client().profile())
            .isEqualTo(ProviderResult.Success(AccountProfile("Jane Doe", null, StorageUsage(1, 2))))
    }

    @Test
    fun profile_revokedPassword_isSignedOut() = runTest {
        tls.server.enqueue(MockResponse.Builder().code(401).build())

        assertThat(client().profile()).isEqualTo(ProviderResult.SignedOut)
    }

    @Test
    fun profile_serverError_isFailed() = runTest {
        tls.server.enqueue(MockResponse.Builder().code(503).build())

        assertThat(client().profile()).isEqualTo(ProviderResult.Failed(503))
    }

    @Test
    fun profile_closedServer_isUnreachable() = runTest {
        val testSubject = client()
        tls.close()

        assertThat(testSubject.profile()).isEqualTo(ProviderResult.Unreachable)
    }

    @Test
    fun revoke_deletesTheAppPassword() = runTest {
        tls.server.enqueue(json("""{"ocs":{"meta":{"status":"ok"},"data":[]}}"""))

        assertThat(client().revoke()).isEqualTo(ProviderResult.Success(Unit))
        val request = tls.server.takeRequest()
        assertThat(request.method).isEqualTo("DELETE")
        assertThat(request.url.encodedPath).isEqualTo("/ocs/v2.php/core/apppassword")
    }

    private fun TestScope.client() =
        OcsAccountClient(
            AccountCredentials(tls.address, ProviderKind.NEXTCLOUD, "jane", "app-secret"),
            tls.client,
            StandardTestDispatcher(testScheduler),
        )

    private fun user(email: String = "jane@murena.io", quota: String) =
        """{"ocs":{"meta":{"status":"ok","statuscode":200},"data":{"id":"jane","displayname":"Jane Doe",""" +
            """"email":"$email","quota":$quota}}}"""

    private fun json(body: String) =
        MockResponse.Builder().addHeader("Content-Type", "application/json").body(body).build()
}
