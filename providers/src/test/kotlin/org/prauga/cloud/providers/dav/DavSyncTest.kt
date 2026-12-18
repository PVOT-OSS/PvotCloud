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

class DavSyncTest {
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
    fun changes_reportsChangedAndDeletedMembersWithTheNewToken() = runTest {
        tls.multistatus(
            response("/cal/a.ics", "<d:getetag>\"e1\"</d:getetag>") +
                "<d:response><d:href>/cal/b.ics</d:href><d:status>HTTP/1.1 404 Not Found</d:status></d:response>" +
                "<d:sync-token>t2</d:sync-token>"
        )

        val result = DavSync(session()).changes(tls.httpUrl("/cal/"), "t1&")

        assertThat(result)
            .isEqualTo(
                ProviderResult.Success(
                    DavChanges.Delta(
                        listOf(DavEtag(tls.httpUrl("/cal/a.ics"), "\"e1\"")),
                        listOf(tls.httpUrl("/cal/b.ics")),
                        "t2",
                    )
                )
            )
        val request = tls.server.takeRequest()
        assertThat(request.method).isEqualTo("REPORT")
        assertThat(request.headers["Depth"]).isEqualTo("0")
        assertThat(request.body?.utf8().orEmpty()).contains("<d:sync-token>t1&amp;</d:sync-token>")
    }

    @Test
    fun changes_refusedToken_listsEveryMemberForAFullResync() = runTest {
        tls.status(403)
        tls.multistatus(
            response("/cal/", "<d:sync-token>t9</d:sync-token>") +
                response("/cal/a.ics", "<d:getetag>\"e1\"</d:getetag>")
        )

        val result = DavSync(session()).changes(tls.httpUrl("/cal/"), "old")

        assertThat(result)
            .isEqualTo(
                ProviderResult.Success(
                    DavChanges.Full(listOf(DavEtag(tls.httpUrl("/cal/a.ics"), "\"e1\"")), "t9")
                )
            )
        tls.server.takeRequest()
        assertThat(tls.server.takeRequest().method).isEqualTo("PROPFIND")
    }

    @Test
    fun changes_serverError_isFailed() = runTest {
        tls.status(500)

        assertThat(DavSync(session()).changes(tls.httpUrl("/cal/"), null))
            .isEqualTo(ProviderResult.Failed(500))
    }
}
