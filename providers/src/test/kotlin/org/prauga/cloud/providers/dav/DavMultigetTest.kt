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

class DavMultigetTest {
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
    fun fetch_returnsTheRawDataOfEachMember() = runTest {
        tls.multistatus(
            response(
                "/card/a.vcf",
                "<d:getetag>\"e1\"</d:getetag><a:address-data><![CDATA[BEGIN:VCARD\nEND:VCARD]]></a:address-data>",
            ) +
                "<d:response><d:href>/card/gone.vcf</d:href><d:status>HTTP/1.1 404 Not Found</d:status></d:response>"
        )

        val result =
            DavMultiget(session())
                .fetch(
                    tls.httpUrl("/card/"),
                    DavCollectionKind.ADDRESS_BOOK,
                    listOf(tls.httpUrl("/card/a.vcf"), tls.httpUrl("/card/gone.vcf")),
                )

        assertThat(result)
            .isEqualTo(
                ProviderResult.Success(
                    listOf(
                        DavObject(tls.httpUrl("/card/a.vcf"), "\"e1\"", "BEGIN:VCARD\nEND:VCARD")
                    )
                )
            )
        val body = tls.server.takeRequest().body?.utf8().orEmpty()
        assertThat(body).contains("<a:addressbook-multiget")
        assertThat(body).contains("<d:href>/card/gone.vcf</d:href>")
    }

    @Test
    fun fetch_calendar_asksForCalendarData() = runTest {
        tls.multistatus("")

        DavMultiget(session()).fetch(tls.httpUrl("/cal/"), DavCollectionKind.CALENDAR, emptyList())

        assertThat(tls.server.takeRequest().body?.utf8().orEmpty()).contains("<c:calendar-data/>")
    }
}
