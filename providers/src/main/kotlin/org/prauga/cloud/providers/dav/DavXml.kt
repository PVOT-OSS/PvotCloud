// SPDX-FileCopyrightText: 2026 Saalim Quadri <danascape@gmail.com>
// SPDX-License-Identifier: AGPL-3.0-or-later

package org.prauga.cloud.providers.dav

internal object DavXml {
    const val DAV = "DAV:"
    const val CALDAV = "urn:ietf:params:xml:ns:caldav"
    const val CARDDAV = "urn:ietf:params:xml:ns:carddav"
    const val CALENDARSERVER = "http://calendarserver.org/ns/"
    const val APPLE = "http://apple.com/ns/ical/"

    private const val DECLARATIONS =
        "xmlns:d=\"$DAV\" xmlns:c=\"$CALDAV\" xmlns:a=\"$CARDDAV\" xmlns:s=\"$CALENDARSERVER\" xmlns:i=\"$APPLE\""

    fun propfind(props: String): String =
        "<?xml version=\"1.0\" encoding=\"utf-8\"?><d:propfind $DECLARATIONS><d:prop>$props</d:prop></d:propfind>"

    fun report(root: String, inner: String): String =
        "<?xml version=\"1.0\" encoding=\"utf-8\"?><$root $DECLARATIONS>$inner</$root>"

    fun escape(text: String): String =
        text.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;")
}
