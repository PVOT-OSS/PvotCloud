// SPDX-FileCopyrightText: 2026 Saalim Quadri <danascape@gmail.com>
// SPDX-License-Identifier: AGPL-3.0-or-later

package org.prauga.cloud.providers

import assertk.assertThat
import assertk.assertions.isEqualTo
import assertk.assertions.isInstanceOf
import assertk.assertions.prop
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.runTest
import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer
import okhttp3.OkHttpClient
import org.junit.After
import org.junit.Before
import org.junit.Test

class ServerProbeTest {
    private val server = MockWebServer()

    @Before
    fun setUp() {
        server.start()
    }

    @After
    fun tearDown() {
        server.close()
    }

    @Test
    fun probe_nextcloudStatus_isNextcloud() = runTest {
        server.enqueue(json(NEXTCLOUD_STATUS))

        val result = probe()

        assertThat(result)
            .isInstanceOf<ProbeResult.Found>()
            .prop(ProbeResult.Found::server)
            .isEqualTo(ServerInfo(address(), ProviderKind.NEXTCLOUD, "Murena Workspace", "31.0.9"))
        assertThat(server.takeRequest().url.encodedPath).isEqualTo("/status.php")
    }

    @Test
    fun probe_statusWithoutExtendedSupport_isOwnCloud() = runTest {
        server.enqueue(json(OWNCLOUD_STATUS))

        assertThat(probe())
            .isInstanceOf<ProbeResult.Found>()
            .transform { it.server.kind }
            .isEqualTo(ProviderKind.OWNCLOUD)
    }

    @Test
    fun probe_noStatusPage_isPlainWebDav() = runTest {
        server.enqueue(MockResponse.Builder().code(404).build())

        assertThat(probe())
            .isInstanceOf<ProbeResult.Found>()
            .transform { it.server.kind }
            .isEqualTo(ProviderKind.WEBDAV)
    }

    @Test
    fun probe_htmlStatusPage_isPlainWebDav() = runTest {
        server.enqueue(MockResponse.Builder().body("<html></html>").build())

        assertThat(probe())
            .isInstanceOf<ProbeResult.Found>()
            .transform { it.server.kind }
            .isEqualTo(ProviderKind.WEBDAV)
    }

    @Test
    fun probe_maintenance_isReported() = runTest {
        server.enqueue(
            json(NEXTCLOUD_STATUS.replace("\"maintenance\":false", "\"maintenance\":true"))
        )

        assertThat(probe()).isEqualTo(ProbeResult.InMaintenance)
    }

    @Test
    fun probe_closedPort_isUnreachable() = runTest {
        val address = address()
        server.close()

        assertThat(
                ServerProbe(OkHttpClient(), StandardTestDispatcher(testScheduler)).probe(address)
            )
            .isEqualTo(ProbeResult.Unreachable)
    }

    private suspend fun kotlinx.coroutines.test.TestScope.probe(): ProbeResult =
        ServerProbe(OkHttpClient(), StandardTestDispatcher(testScheduler)).probe(address())

    private fun address() = ServerAddress(server.url("/"))

    private fun json(body: String) =
        MockResponse.Builder().addHeader("Content-Type", "application/json").body(body).build()

    private companion object {
        const val NEXTCLOUD_STATUS =
            """{"installed":true,"maintenance":false,"needsDbUpgrade":false,"version":"31.0.9.1",""" +
                """"versionstring":"31.0.9","edition":"","productname":"Murena Workspace",""" +
                """"extendedSupport":false}"""
        const val OWNCLOUD_STATUS =
            """{"installed":"true","maintenance":"false","needsDbUpgrade":"false",""" +
                """"version":"10.15.0.2","versionstring":"10.15.0","edition":"Community",""" +
                """"productname":"ownCloud","product":"ownCloud"}"""
    }
}
