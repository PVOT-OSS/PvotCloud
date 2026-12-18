// SPDX-FileCopyrightText: 2026 Saalim Quadri <danascape@gmail.com>
// SPDX-License-Identifier: AGPL-3.0-or-later

package org.prauga.cloud.providers.dav

import okhttp3.HttpUrl
import org.prauga.cloud.providers.ProviderResult
import org.prauga.cloud.providers.map

data class DavObject(val url: HttpUrl, val etag: String?, val data: String)

class DavMultiget(private val session: DavSession) {

    suspend fun fetch(
        collection: HttpUrl,
        kind: DavCollectionKind,
        members: List<HttpUrl>,
    ): ProviderResult<List<DavObject>> {
        val (root, dataProp, dataKey) =
            when (kind) {
                DavCollectionKind.ADDRESS_BOOK ->
                    Triple("a:addressbook-multiget", "a:address-data", ADDRESS_DATA)
                DavCollectionKind.CALENDAR ->
                    Triple("c:calendar-multiget", "c:calendar-data", CALENDAR_DATA)
            }
        val hrefs = members.joinToString("") { "<d:href>${DavXml.escape(it.encodedPath)}</d:href>" }
        val body = DavXml.report(root, "<d:prop><d:getetag/><$dataProp/></d:prop>$hrefs")
        return session.multistatus("REPORT", collection, 1, body).map { listing ->
            listing.multistatus.responses.mapNotNull { response ->
                val data = response.properties[dataKey]?.text
                val url = listing.resolve(response.href)
                if (data == null || url == null) {
                    null
                } else {
                    DavObject(url, response.properties[ETAG]?.text?.ifEmpty { null }, data)
                }
            }
        }
    }

    private companion object {
        const val ETAG = "{DAV:}getetag"
        const val ADDRESS_DATA = "{${DavXml.CARDDAV}}address-data"
        const val CALENDAR_DATA = "{${DavXml.CALDAV}}calendar-data"
    }
}
