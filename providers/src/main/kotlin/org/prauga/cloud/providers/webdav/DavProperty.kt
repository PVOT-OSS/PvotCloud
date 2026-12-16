// SPDX-FileCopyrightText: 2026 Saalim Quadri <danascape@gmail.com>
// SPDX-License-Identifier: AGPL-3.0-or-later

package org.prauga.cloud.providers.webdav

data class DavProperty(val namespace: String, val name: String) {
    val key: String
        get() = "{$namespace}$name"

    companion object {
        const val DAV = "DAV:"
        const val OWNCLOUD = "http://owncloud.org/ns"
        const val CALDAV = "urn:ietf:params:xml:ns:caldav"
        val RESOURCE_TYPE = DavProperty(DAV, "resourcetype")
        val CONTENT_LENGTH = DavProperty(DAV, "getcontentlength")
        val QUOTA_USED = DavProperty(DAV, "quota-used-bytes")
        val QUOTA_AVAILABLE = DavProperty(DAV, "quota-available-bytes")
        val OC_SIZE = DavProperty(OWNCLOUD, "size")
        val ETAG = DavProperty(DAV, "getetag")
        val COMPONENTS = DavProperty(CALDAV, "supported-calendar-component-set")
    }
}
