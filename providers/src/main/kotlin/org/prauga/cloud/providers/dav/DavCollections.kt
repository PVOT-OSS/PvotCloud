// SPDX-FileCopyrightText: 2026 Saalim Quadri <danascape@gmail.com>
// SPDX-License-Identifier: AGPL-3.0-or-later

package org.prauga.cloud.providers.dav

import okhttp3.HttpUrl
import org.prauga.cloud.providers.ProviderResult
import org.prauga.cloud.providers.map

enum class DavCollectionKind {
    ADDRESS_BOOK,
    CALENDAR,
}

data class DavCollection(
    val url: HttpUrl,
    val kind: DavCollectionKind,
    val displayName: String?,
    val color: String?,
    val ctag: String?,
    val syncToken: String?,
    val components: Set<String>,
    val readOnly: Boolean,
)

class DavCollections(private val session: DavSession) {

    suspend fun list(home: HttpUrl): ProviderResult<List<DavCollection>> =
        session.multistatus("PROPFIND", home, 1, DavXml.propfind(PROPS)).map { listing ->
            listing.multistatus.responses.mapNotNull { response ->
                listing.resolve(response.href)?.let { collection(it, response.properties) }
            }
        }

    private fun collection(url: HttpUrl, properties: Map<String, DavValue>): DavCollection? {
        val types = properties[RESOURCE_TYPE]?.names.orEmpty()
        val kind =
            when {
                "addressbook" in types -> DavCollectionKind.ADDRESS_BOOK
                "calendar" in types -> DavCollectionKind.CALENDAR
                else -> null
            }
        return kind?.let {
            DavCollection(
                url = url,
                kind = it,
                displayName = properties.text(DISPLAY_NAME),
                color = properties.text(COLOR),
                ctag = properties.text(CTAG),
                syncToken = properties.text(SYNC_TOKEN),
                components = properties[COMPONENTS]?.names.orEmpty().toSet(),
                readOnly =
                    properties[PRIVILEGES]?.names?.none { name -> name in WRITE_PRIVILEGES }
                        ?: false,
            )
        }
    }

    private fun Map<String, DavValue>.text(key: String): String? = get(key)?.text?.ifEmpty { null }

    private companion object {
        const val PROPS =
            "<d:resourcetype/><d:displayname/><i:calendar-color/><s:getctag/><d:sync-token/>" +
                "<c:supported-calendar-component-set/><d:current-user-privilege-set/>"
        const val RESOURCE_TYPE = "{DAV:}resourcetype"
        const val DISPLAY_NAME = "{DAV:}displayname"
        const val COLOR = "{${DavXml.APPLE}}calendar-color"
        const val CTAG = "{${DavXml.CALENDARSERVER}}getctag"
        const val SYNC_TOKEN = "{DAV:}sync-token"
        const val COMPONENTS = "{${DavXml.CALDAV}}supported-calendar-component-set"
        const val PRIVILEGES = "{DAV:}current-user-privilege-set"
        val WRITE_PRIVILEGES = setOf("all", "write", "write-content", "bind")
    }
}
