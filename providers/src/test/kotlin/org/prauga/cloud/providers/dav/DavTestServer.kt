// SPDX-FileCopyrightText: 2026 Saalim Quadri <danascape@gmail.com>
// SPDX-License-Identifier: AGPL-3.0-or-later

package org.prauga.cloud.providers.dav

import kotlinx.coroutines.CoroutineDispatcher
import mockwebserver3.MockResponse
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrl
import org.prauga.cloud.providers.TlsServer

internal fun TlsServer.session(dispatcher: CoroutineDispatcher) =
    DavSession(client, "Basic token", dispatcher)

internal fun TlsServer.httpUrl(path: String): HttpUrl = url(path).toHttpUrl()

internal fun TlsServer.multistatus(body: String) =
    server.enqueue(
        MockResponse.Builder()
            .code(207)
            .body(
                """<d:multistatus xmlns:d="DAV:" xmlns:c="urn:ietf:params:xml:ns:caldav" """ +
                    """xmlns:a="urn:ietf:params:xml:ns:carddav" xmlns:s="http://calendarserver.org/ns/" """ +
                    """xmlns:i="http://apple.com/ns/ical/">$body</d:multistatus>"""
            )
            .build()
    )

internal fun TlsServer.status(code: Int) = server.enqueue(MockResponse.Builder().code(code).build())

internal fun response(href: String, props: String) =
    "<d:response><d:href>$href</d:href><d:propstat><d:prop>$props</d:prop>" +
        "<d:status>HTTP/1.1 200 OK</d:status></d:propstat></d:response>"
