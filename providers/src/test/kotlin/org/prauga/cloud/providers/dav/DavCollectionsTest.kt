// SPDX-FileCopyrightText: 2026 Saalim Quadri <danascape@gmail.com>
// SPDX-License-Identifier: AGPL-3.0-or-later

package org.prauga.cloud.providers.dav

import assertk.assertThat
import assertk.assertions.contains
import assertk.assertions.isEqualTo
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.prauga.cloud.providers.ProviderResult
import org.prauga.cloud.providers.TlsServer

class DavCollectionsTest {
    private val tls = TlsServer()

    @Before
    fun setUp() {
        tls.start()
    }

    @After
    fun tearDown() {
        tls.close()
    }

    private fun TestScope.session() = tls.session(StandardTestDispatcher(testScheduler))

    @Test
    fun list_keepsCalendarsAndAddressBooksWithTheirProperties() = runTest {
        tls.multistatus(
            response("/cal/", "<d:resourcetype><d:collection/></d:resourcetype>") +
                response(
                    "/cal/work/",
                    "<d:resourcetype><d:collection/><c:calendar/></d:resourcetype>" +
                        "<d:displayname>Work &amp; life</d:displayname><i:calendar-color>#FF0000</i:calendar-color>" +
                        "<s:getctag>c1</s:getctag><d:sync-token>t1</d:sync-token>" +
                        "<c:supported-calendar-component-set><c:comp name=\"VTODO\"/></c:supported-calendar-component-set>" +
                        "<d:current-user-privilege-set><d:privilege><d:read/></d:privilege></d:current-user-privilege-set>",
                ) +
                response(
                    "/cal/contacts/",
                    "<d:resourcetype><d:collection/><a:addressbook/></d:resourcetype>" +
                        "<d:current-user-privilege-set><d:privilege><d:write/></d:privilege></d:current-user-privilege-set>",
                )
        )

        val result = DavCollections(session()).list(tls.httpUrl("/cal/"))

        assertThat(result)
            .isEqualTo(
                ProviderResult.Success(
                    listOf(
                        DavCollection(
                            tls.httpUrl("/cal/work/"),
                            DavCollectionKind.CALENDAR,
                            "Work & life",
                            "#FF0000",
                            "c1",
                            "t1",
                            setOf("VTODO"),
                            readOnly = true,
                        ),
                        DavCollection(
                            tls.httpUrl("/cal/contacts/"),
                            DavCollectionKind.ADDRESS_BOOK,
                            null,
                            null,
                            null,
                            null,
                            emptySet(),
                            readOnly = false,
                        ),
                    )
                )
            )
        val request = tls.server.takeRequest()
        assertThat(request.headers["Depth"]).isEqualTo("1")
        assertThat(request.body?.utf8().orEmpty()).contains("<i:calendar-color/>")
    }
}
