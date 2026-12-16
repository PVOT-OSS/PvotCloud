// SPDX-FileCopyrightText: 2026 Saalim Quadri <danascape@gmail.com>
// SPDX-License-Identifier: AGPL-3.0-or-later

package org.prauga.cloud.providers.webdav

import assertk.assertThat
import assertk.assertions.isEqualTo
import assertk.assertions.isInstanceOf
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import mockwebserver3.MockResponse
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.prauga.cloud.providers.ProviderResult
import org.prauga.cloud.providers.TlsServer

class WebDavTest {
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
    fun propfind_sendsDepthAuthAndTheRequestedProperties() = runTest {
        tls.server.enqueue(MockResponse.Builder().code(207).body(EMPTY).build())

        val result = webDav().propfind(tls.address.resolve("dav/"), 1, listOf(DavProperty.OC_SIZE))

        assertThat(result).isEqualTo(ProviderResult.Success(emptyList()))
        val request = tls.server.takeRequest()
        assertThat(request.method).isEqualTo("PROPFIND")
        assertThat(request.headers["Depth"]).isEqualTo("1")
        assertThat(request.headers["Authorization"]).isEqualTo("Basic token")
        assertThat(request.body?.utf8())
            .isEqualTo(
                """<?xml version="1.0" encoding="utf-8"?><n1:propfind xmlns:n0="http://owncloud.org/ns" """ +
                    """xmlns:n1="DAV:"><n1:prop><n0:size/></n1:prop></n1:propfind>"""
            )
    }

    @Test
    fun search_matchesAnyOfTheContentTypesBelowTheScope() = runTest {
        tls.server.enqueue(MockResponse.Builder().code(207).body(EMPTY).build())

        webDav()
            .search(
                tls.address.resolve("dav/"),
                "/files/jane & co",
                listOf("image/%", "video/%"),
                listOf(DavProperty.CONTENT_LENGTH),
            )

        val request = tls.server.takeRequest()
        assertThat(request.method).isEqualTo("SEARCH")
        assertThat(request.body?.utf8())
            .isEqualTo(
                "<?xml version=\"1.0\" encoding=\"utf-8\"?><n0:searchrequest xmlns:n0=\"DAV:\"><n0:basicsearch>" +
                    "<n0:select><n0:prop><n0:getcontentlength/></n0:prop></n0:select>" +
                    "<n0:from><n0:scope><n0:href>/files/jane &amp; co</n0:href><n0:depth>infinity</n0:depth></n0:scope></n0:from>" +
                    "<n0:where><n0:or>" +
                    "<n0:like><n0:prop><n0:getcontenttype/></n0:prop><n0:literal>image/%</n0:literal></n0:like>" +
                    "<n0:like><n0:prop><n0:getcontenttype/></n0:prop><n0:literal>video/%</n0:literal></n0:like>" +
                    "</n0:or></n0:where><n0:orderby/></n0:basicsearch></n0:searchrequest>"
            )
    }

    @Test
    fun propfind_unauthorized_isSignedOut() = runTest {
        tls.server.enqueue(MockResponse.Builder().code(401).build())

        assertThat(webDav().propfind(tls.address.resolve("dav/"), 0, emptyList()))
            .isEqualTo(ProviderResult.SignedOut)
    }

    @Test
    fun propfind_notMultistatus_isFailed() = runTest {
        tls.server.enqueue(MockResponse.Builder().code(200).body("<html/>").build())

        assertThat(webDav().propfind(tls.address.resolve("dav/"), 0, emptyList()))
            .isInstanceOf<ProviderResult.Failed>()
    }

    private fun TestScope.webDav() =
        WebDav(tls.client, "Basic token", StandardTestDispatcher(testScheduler))

    private companion object {
        const val EMPTY = """<?xml version="1.0"?><d:multistatus xmlns:d="DAV:"/>"""
    }
}
