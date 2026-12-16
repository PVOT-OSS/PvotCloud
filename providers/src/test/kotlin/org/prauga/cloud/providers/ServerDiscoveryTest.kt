// SPDX-FileCopyrightText: 2026 Saalim Quadri <danascape@gmail.com>
// SPDX-License-Identifier: AGPL-3.0-or-later

package org.prauga.cloud.providers

import assertk.assertThat
import assertk.assertions.isEqualTo
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import mockwebserver3.Dispatcher
import mockwebserver3.MockResponse
import mockwebserver3.RecordedRequest
import org.junit.After
import org.junit.Before
import org.junit.Test

class ServerDiscoveryTest {
    private val tls = TlsServer()
    private val routes = mutableMapOf<String, MockResponse>()

    @Before
    fun setUp() {
        tls.server.dispatcher =
            object : Dispatcher() {
                override fun dispatch(request: RecordedRequest): MockResponse =
                    routes[request.url.encodedPath] ?: MockResponse.Builder().code(404).build()
            }
        tls.start()
    }

    @After
    fun tearDown() {
        tls.close()
    }

    @Test
    fun email_onAServerOfItsOwnDomain_findsThatServer() = runTest {
        routes["/status.php"] = json(NEXTCLOUD)

        assertThat(discovery().discover("jane@${host()}"))
            .isEqualTo(
                DiscoveryResult.Found(
                    ServerInfo(tls.address, ProviderKind.NEXTCLOUD, "Nextcloud", "33.0.8")
                )
            )
    }

    @Test
    fun email_followsTheWellKnownRedirect() = runTest {
        routes["/.well-known/caldav"] =
            MockResponse.Builder().code(301).addHeader("Location", "/cloud/remote.php/dav/").build()
        routes["/cloud/status.php"] = json(NEXTCLOUD)

        assertThat(discovery().discover("jane@${host()}"))
            .isEqualTo(
                DiscoveryResult.Found(
                    ServerInfo(
                        tls.address.resolve("cloud/").toAddress(),
                        ProviderKind.NEXTCLOUD,
                        "Nextcloud",
                        "33.0.8",
                    )
                )
            )
    }

    @Test
    fun email_onAHostedCloud_usesItsServer() = runTest {
        routes["/status.php"] = json(NEXTCLOUD)
        val testSubject = discovery(hosted = mapOf("mail.example" to host()))

        assertThat(testSubject.discover("jane@mail.example"))
            .isEqualTo(
                DiscoveryResult.Found(
                    ServerInfo(tls.address, ProviderKind.NEXTCLOUD, "Nextcloud", "33.0.8")
                )
            )
    }

    @Test
    fun email_withNoCloud_isNotFound() = runTest {
        assertThat(discovery().discover("jane@${host()}")).isEqualTo(DiscoveryResult.NotFound)
    }

    @Test
    fun brokenEmail_isInvalid() = runTest {
        assertThat(discovery().discover("jane@@example")).isEqualTo(DiscoveryResult.InvalidInput)
    }

    @Test
    fun address_isProbedDirectly() = runTest {
        routes["/status.php"] = json(NEXTCLOUD)

        assertThat(discovery().discover(tls.address.toString()))
            .isEqualTo(
                DiscoveryResult.Found(
                    ServerInfo(tls.address, ProviderKind.NEXTCLOUD, "Nextcloud", "33.0.8")
                )
            )
    }

    private fun TestScope.discovery(hosted: Map<String, String> = emptyMap()): ServerDiscovery {
        val io = StandardTestDispatcher(testScheduler)
        return ServerDiscovery(tls.client, ServerProbe(tls.client, io), io, hosted)
    }

    private fun host() = "${tls.server.hostName}:${tls.server.port}"

    private fun okhttp3.HttpUrl.toAddress() = requireNotNull(ServerAddress.parse(toString()))

    private fun json(body: String) =
        MockResponse.Builder().addHeader("Content-Type", "application/json").body(body).build()

    private companion object {
        const val NEXTCLOUD =
            """{"installed":true,"maintenance":false,"versionstring":"33.0.8","productname":"Nextcloud",""" +
                """"extendedSupport":false}"""
    }
}
