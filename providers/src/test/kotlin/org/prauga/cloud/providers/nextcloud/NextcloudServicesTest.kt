// SPDX-FileCopyrightText: 2026 Saalim Quadri <danascape@gmail.com>
// SPDX-License-Identifier: AGPL-3.0-or-later

package org.prauga.cloud.providers.nextcloud

import assertk.assertThat
import assertk.assertions.isEqualTo
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.runTest
import mockwebserver3.Dispatcher
import mockwebserver3.MockResponse
import mockwebserver3.RecordedRequest
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.prauga.cloud.providers.AccountCredentials
import org.prauga.cloud.providers.ProviderKind
import org.prauga.cloud.providers.ProviderResult
import org.prauga.cloud.providers.ServiceKind
import org.prauga.cloud.providers.ServiceSummary
import org.prauga.cloud.providers.TlsServer

class NextcloudServicesTest {
    private val tls = TlsServer()

    @Before
    fun setUp() {
        tls.server.dispatcher =
            object : Dispatcher() {
                override fun dispatch(request: RecordedRequest): MockResponse = route(request)
            }
        tls.start()
    }

    @After
    fun tearDown() {
        tls.close()
    }

    @Test
    fun services_summariseWhatTheAccountKeepsAndSkipWhatFails() = runTest {
        val testSubject =
            OcsAccountClient(
                AccountCredentials(tls.address, ProviderKind.NEXTCLOUD, "jane", "secret"),
                tls.client,
                StandardTestDispatcher(testScheduler),
            )

        assertThat(testSubject.services())
            .isEqualTo(
                ProviderResult.Success(
                    listOf(
                        ServiceSummary(ServiceKind.PHOTOS, 2, 300),
                        ServiceSummary(ServiceKind.DOCUMENTS, 1, 50),
                        ServiceSummary(ServiceKind.SPREADSHEETS, 0, 0),
                        ServiceSummary(ServiceKind.CONTACTS, 2, collections = 1),
                        ServiceSummary(ServiceKind.CALENDARS, 3, collections = 1),
                        ServiceSummary(ServiceKind.TASKS, 1, collections = 1),
                        ServiceSummary(ServiceKind.NOTES, 2),
                        ServiceSummary(ServiceKind.TRASH, 1, 40),
                    )
                )
            )
    }

    private fun route(request: RecordedRequest): MockResponse {
        val path = request.url.encodedPath
        val body = request.body?.utf8().orEmpty()
        return if (request.method == "SEARCH") {
            SEARCHES.entries.firstOrNull { it.key in body }?.value?.let { dav(*it.toTypedArray()) }
                ?: MockResponse.Builder().code(500).build()
        } else {
            routes()[path] ?: MockResponse.Builder().code(404).build()
        }
    }

    private fun routes(): Map<String, MockResponse> {
        val books = "/remote.php/dav/addressbooks/users/jane/"
        val calendars = "/remote.php/dav/calendars/jane/"
        val trash = "/remote.php/dav/trashbin/jane/trash/"
        return mapOf(
            "/ocs/v2.php/cloud/user" to
                json("""{"ocs":{"data":{"id":"jane","quota":{"used":1}}}}"""),
            books to dav(folder(books), folder("${books}contacts/")),
            "${books}contacts/" to
                dav(folder("${books}contacts/"), file("1.vcf", 1), file("2.vcf", 1)),
            calendars to
                dav(
                    folder(calendars),
                    calendar("${calendars}personal/", "VEVENT"),
                    calendar("${calendars}tasks/", "VTODO"),
                    folder("${calendars}inbox/"),
                ),
            "${calendars}personal/" to
                dav(
                    folder("${calendars}personal/"),
                    file("1.ics", 1),
                    file("2.ics", 1),
                    file("3.ics", 1),
                ),
            "${calendars}tasks/" to dav(folder("${calendars}tasks/"), file("4.ics", 1)),
            "/index.php/apps/notes/api/v1/notes" to json("""[{"id":1},{"id":2}]"""),
            trash to dav(folder(trash), file("old.txt.d1", 40)),
        )
    }

    private fun json(body: String) =
        MockResponse.Builder().addHeader("Content-Type", "application/json").body(body).build()

    private fun dav(vararg responses: String) =
        MockResponse.Builder()
            .code(207)
            .body(
                """<d:multistatus xmlns:d="DAV:" xmlns:c="urn:ietf:params:xml:ns:caldav">""" +
                    responses.joinToString("") +
                    "</d:multistatus>"
            )
            .build()

    private fun folder(href: String) =
        response(href, "<d:resourcetype><d:collection/></d:resourcetype>")

    private fun calendar(href: String, component: String) =
        response(
            href,
            "<d:resourcetype><d:collection/><c:calendar/></d:resourcetype>" +
                """<c:supported-calendar-component-set><c:comp name="$component"/></c:supported-calendar-component-set>""",
        )

    private companion object {
        val SEARCHES =
            mapOf(
                "image/%" to listOf(file("/f/a.jpg", 100), file("/f/b.mp4", 200)),
                "application/pdf" to listOf(file("/f/c.pdf", 50)),
                "text/csv" to emptyList(),
            )

        fun file(href: String, bytes: Long) =
            response(href, "<d:resourcetype/><d:getcontentlength>$bytes</d:getcontentlength>")

        fun response(href: String, props: String) =
            "<d:response><d:href>$href</d:href><d:propstat><d:prop>$props</d:prop>" +
                "<d:status>HTTP/1.1 200 OK</d:status></d:propstat></d:response>"
    }
}
