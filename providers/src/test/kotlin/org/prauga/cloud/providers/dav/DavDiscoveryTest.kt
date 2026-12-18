// SPDX-FileCopyrightText: 2026 Saalim Quadri <danascape@gmail.com>
// SPDX-License-Identifier: AGPL-3.0-or-later

package org.prauga.cloud.providers.dav

import assertk.assertThat
import assertk.assertions.isEqualTo
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import mockwebserver3.MockResponse
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.prauga.cloud.providers.ProviderResult
import org.prauga.cloud.providers.TlsServer

class DavDiscoveryTest {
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
    fun discover_followsTheWellKnownRedirectToThePrincipalAndItsHomes() = runTest {
        tls.server.enqueue(
            MockResponse.Builder().code(301).addHeader("Location", "/remote.php/dav/").build()
        )
        tls.multistatus(
            response(
                "/remote.php/dav/",
                "<d:current-user-principal><d:href>principals/jane/</d:href></d:current-user-principal>",
            )
        )
        tls.multistatus(
            response(
                "/remote.php/dav/principals/jane/",
                "<a:addressbook-home-set><d:href>/remote.php/dav/addressbooks/users/jane/</d:href>" +
                    "</a:addressbook-home-set><c:calendar-home-set>" +
                    "<d:href>/remote.php/dav/calendars/jane/</d:href></c:calendar-home-set>",
            )
        )

        val result = discovery().discover(tls.httpUrl("/"))

        assertThat(result)
            .isEqualTo(
                ProviderResult.Success(
                    DavHomes(
                        tls.httpUrl("/remote.php/dav/principals/jane/"),
                        tls.httpUrl("/remote.php/dav/addressbooks/users/jane/"),
                        tls.httpUrl("/remote.php/dav/calendars/jane/"),
                    )
                )
            )
        val first = tls.server.takeRequest()
        assertThat(first.method).isEqualTo("PROPFIND")
        assertThat(first.url.encodedPath).isEqualTo("/.well-known/caldav")
        assertThat(tls.server.takeRequest().headers["Depth"]).isEqualTo("0")
    }

    @Test
    fun discover_withoutWellKnown_asksTheBaseUrl() = runTest {
        tls.status(404)
        tls.status(404)
        tls.multistatus(
            response(
                "/dav/",
                "<d:current-user-principal><d:href>/dav/p/</d:href></d:current-user-principal>",
            )
        )
        tls.multistatus(
            response(
                "/dav/p/",
                "<c:calendar-home-set><d:href>/dav/cal/</d:href></c:calendar-home-set>",
            )
        )

        val result = discovery().discover(tls.httpUrl("/dav/"))

        assertThat(result)
            .isEqualTo(
                ProviderResult.Success(
                    DavHomes(tls.httpUrl("/dav/p/"), null, tls.httpUrl("/dav/cal/"))
                )
            )
    }

    @Test
    fun discover_unauthorized_isSignedOut() = runTest {
        tls.status(401)

        assertThat(discovery().discover(tls.httpUrl("/"))).isEqualTo(ProviderResult.SignedOut)
    }

    private fun TestScope.discovery() =
        DavDiscovery(tls.session(StandardTestDispatcher(testScheduler)))
}
