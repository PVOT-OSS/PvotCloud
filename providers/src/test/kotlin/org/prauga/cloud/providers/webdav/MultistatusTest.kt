// SPDX-FileCopyrightText: 2026 Saalim Quadri <danascape@gmail.com>
// SPDX-License-Identifier: AGPL-3.0-or-later

package org.prauga.cloud.providers.webdav

import assertk.assertThat
import assertk.assertions.containsExactly
import assertk.assertions.isNull
import org.junit.Test

class MultistatusTest {
    @Test
    fun parse_readsHrefsCollectionsAndOkProperties() {
        val xml =
            """
            <?xml version="1.0"?>
            <d:multistatus xmlns:d="DAV:" xmlns:oc="http://owncloud.org/ns">
              <d:response>
                <d:href>/remote.php/dav/files/jane/</d:href>
                <d:propstat>
                  <d:prop><d:resourcetype><d:collection/></d:resourcetype><oc:size>300</oc:size></d:prop>
                  <d:status>HTTP/1.1 200 OK</d:status>
                </d:propstat>
              </d:response>
              <d:response>
                <d:href>/remote.php/dav/files/jane/My%20Photos/</d:href>
                <d:propstat>
                  <d:prop><d:resourcetype><d:collection/></d:resourcetype><oc:size>200</oc:size></d:prop>
                  <d:status>HTTP/1.1 200 OK</d:status>
                </d:propstat>
                <d:propstat>
                  <d:prop><d:getcontentlength/></d:prop>
                  <d:status>HTTP/1.1 404 Not Found</d:status>
                </d:propstat>
              </d:response>
              <d:response>
                <d:href>/remote.php/dav/files/jane/notes.txt</d:href>
                <d:propstat>
                  <d:prop><d:resourcetype/><d:getcontentlength>100</d:getcontentlength></d:prop>
                  <d:status>HTTP/1.1 200 OK</d:status>
                </d:propstat>
              </d:response>
            </d:multistatus>
            """
                .trimIndent()

        assertThat(Multistatus.parse(xml))
            .isNotNullAnd()
            .containsExactly(
                DavResource(
                    "/remote.php/dav/files/jane/",
                    true,
                    mapOf(TYPE to "collection", SIZE to "300"),
                ),
                DavResource(
                    "/remote.php/dav/files/jane/My%20Photos/",
                    true,
                    mapOf(TYPE to "collection", SIZE to "200"),
                ),
                DavResource(
                    "/remote.php/dav/files/jane/notes.txt",
                    false,
                    mapOf(TYPE to "", LENGTH to "100"),
                ),
            )
    }

    @Test
    fun parse_listsTheChildElementsOfAnEmptyProperty() {
        val xml =
            """
            <d:multistatus xmlns:d="DAV:" xmlns:cal="urn:ietf:params:xml:ns:caldav">
              <d:response>
                <d:href>/remote.php/dav/calendars/jane/tasks/</d:href>
                <d:propstat>
                  <d:prop>
                    <d:resourcetype><d:collection/><cal:calendar/></d:resourcetype>
                    <cal:supported-calendar-component-set><cal:comp name="VTODO"/></cal:supported-calendar-component-set>
                  </d:prop>
                  <d:status>HTTP/1.1 200 OK</d:status>
                </d:propstat>
              </d:response>
            </d:multistatus>
            """
                .trimIndent()

        assertThat(Multistatus.parse(xml))
            .isNotNullAnd()
            .containsExactly(
                DavResource(
                    "/remote.php/dav/calendars/jane/tasks/",
                    true,
                    mapOf(
                        TYPE to "collection,calendar",
                        "{urn:ietf:params:xml:ns:caldav}supported-calendar-component-set" to
                            "VTODO",
                    ),
                )
            )
    }

    @Test
    fun parse_refusesDocumentTypes() {
        val xml =
            """<?xml version="1.0"?><!DOCTYPE d [<!ENTITY x SYSTEM "file:///etc/passwd">]>""" +
                """<d:multistatus xmlns:d="DAV:"><d:response><d:href>&x;</d:href></d:response></d:multistatus>"""

        assertThat(Multistatus.parse(xml)).isNull()
    }

    @Test
    fun parse_brokenXml_isNull() {
        assertThat(Multistatus.parse("<d:multistatus xmlns:d=\"DAV:\"><d:response>")).isNull()
    }

    private fun <T : Any> assertk.Assert<T?>.isNotNullAnd(): assertk.Assert<T> = transform {
        requireNotNull(it)
    }

    private companion object {
        const val TYPE = "{DAV:}resourcetype"
        const val SIZE = "{http://owncloud.org/ns}size"
        const val LENGTH = "{DAV:}getcontentlength"
    }
}
