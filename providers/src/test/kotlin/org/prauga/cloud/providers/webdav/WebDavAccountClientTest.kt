// SPDX-FileCopyrightText: 2026 Saalim Quadri <danascape@gmail.com>
// SPDX-License-Identifier: AGPL-3.0-or-later

package org.prauga.cloud.providers.webdav

import assertk.assertThat
import assertk.assertions.isEqualTo
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import mockwebserver3.MockResponse
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.prauga.cloud.providers.AccountCredentials
import org.prauga.cloud.providers.AccountProfile
import org.prauga.cloud.providers.ProviderKind
import org.prauga.cloud.providers.ProviderResult
import org.prauga.cloud.providers.StorageItem
import org.prauga.cloud.providers.StorageUsage
import org.prauga.cloud.providers.TlsServer

class WebDavAccountClientTest {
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
    fun profile_readsTheQuotaOfTheRoot() = runTest {
        tls.server.enqueue(
            dav(
                response(
                    "/",
                    "<d:quota-used-bytes>300</d:quota-used-bytes><d:quota-available-bytes>700</d:quota-available-bytes>",
                )
            )
        )

        assertThat(client().profile())
            .isEqualTo(ProviderResult.Success(AccountProfile(null, null, StorageUsage(300, 1000))))
        assertThat(tls.server.takeRequest().headers["Depth"]).isEqualTo("0")
    }

    @Test
    fun profile_unknownSpaceLeft_hasNoTotal() = runTest {
        tls.server.enqueue(
            dav(
                response(
                    "/",
                    "<d:quota-used-bytes>300</d:quota-used-bytes><d:quota-available-bytes>-3</d:quota-available-bytes>",
                )
            )
        )

        assertThat(client().profile())
            .isEqualTo(ProviderResult.Success(AccountProfile(null, null, StorageUsage(300, null))))
    }

    @Test
    fun profile_wrongPassword_isSignedOut() = runTest {
        tls.server.enqueue(MockResponse.Builder().code(401).build())

        assertThat(client().profile()).isEqualTo(ProviderResult.SignedOut)
    }

    @Test
    fun storageBreakdown_listsTheRootsChildren() = runTest {
        tls.server.enqueue(
            dav(
                response("/", "<d:resourcetype><d:collection/></d:resourcetype>"),
                response(
                    "/Music/",
                    "<d:resourcetype><d:collection/></d:resourcetype><d:quota-used-bytes>90</d:quota-used-bytes>",
                ),
                response("/a.zip", "<d:resourcetype/><d:getcontentlength>10</d:getcontentlength>"),
            )
        )

        assertThat(client().storageBreakdown())
            .isEqualTo(
                ProviderResult.Success(
                    listOf(StorageItem("Music", 90, true), StorageItem("a.zip", 10, false))
                )
            )
    }

    private fun TestScope.client() =
        WebDavAccountClient(
            AccountCredentials(tls.address, ProviderKind.WEBDAV, "jane", "secret"),
            tls.client,
            StandardTestDispatcher(testScheduler),
        )

    private fun dav(vararg responses: String) =
        MockResponse.Builder()
            .code(207)
            .body("""<d:multistatus xmlns:d="DAV:">${responses.joinToString("")}</d:multistatus>""")
            .build()

    private fun response(href: String, props: String) =
        "<d:response><d:href>$href</d:href><d:propstat><d:prop>$props</d:prop>" +
            "<d:status>HTTP/1.1 200 OK</d:status></d:propstat></d:response>"
}
