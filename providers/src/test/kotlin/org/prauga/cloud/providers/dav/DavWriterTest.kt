// SPDX-FileCopyrightText: 2026 Saalim Quadri <danascape@gmail.com>
// SPDX-License-Identifier: AGPL-3.0-or-later

package org.prauga.cloud.providers.dav

import assertk.assertThat
import assertk.assertions.contains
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

class DavWriterTest {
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
    fun put_new_createsOnlyIfAbsentAndReturnsTheEtag() = runTest {
        tls.server.enqueue(MockResponse.Builder().code(201).addHeader("ETag", "\"n1\"").build())

        val result =
            DavWriter(session())
                .put(tls.httpUrl("/cal/a.ics"), "BEGIN:VCALENDAR", DavWriter.ICALENDAR, null)

        assertThat(result).isEqualTo(ProviderResult.Success(DavWrite.Done("\"n1\"")))
        val request = tls.server.takeRequest()
        assertThat(request.headers["If-None-Match"]).isEqualTo("*")
        assertThat(request.body?.utf8()).isEqualTo("BEGIN:VCALENDAR")
    }

    @Test
    fun put_staleEtag_isConflict() = runTest {
        tls.status(412)

        val result =
            DavWriter(session()).put(tls.httpUrl("/cal/a.ics"), "x", DavWriter.ICALENDAR, "\"e1\"")

        assertThat(result).isEqualTo(ProviderResult.Success(DavWrite.Conflict))
        assertThat(tls.server.takeRequest().headers["If-Match"]).isEqualTo("\"e1\"")
    }

    @Test
    fun put_withoutEtagHeader_returnsNoEtag() = runTest {
        tls.status(204)

        assertThat(DavWriter(session()).put(tls.httpUrl("/c/a.vcf"), "x", DavWriter.VCARD, "\"e\""))
            .isEqualTo(ProviderResult.Success(DavWrite.Done(null)))
    }

    @Test
    fun delete_sendsIfMatchAndTreatsMissingAsDone() = runTest {
        tls.status(404)

        val result = DavWriter(session()).delete(tls.httpUrl("/cal/a.ics"), "\"e1\"")

        assertThat(result).isEqualTo(ProviderResult.Success(DavWrite.Done(null)))
        val request = tls.server.takeRequest()
        assertThat(request.method).isEqualTo("DELETE")
        assertThat(request.headers["If-Match"]).isEqualTo("\"e1\"")
    }

    @Test
    fun delete_unauthorized_isSignedOut() = runTest {
        tls.status(401)

        assertThat(DavWriter(session()).delete(tls.httpUrl("/cal/a.ics"), null))
            .isEqualTo(ProviderResult.SignedOut)
    }
}
