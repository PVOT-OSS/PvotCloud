// SPDX-FileCopyrightText: 2026 Saalim Quadri <danascape@gmail.com>
// SPDX-License-Identifier: AGPL-3.0-or-later

package org.prauga.cloud.providers.dav

import okhttp3.HttpUrl
import org.prauga.cloud.providers.ProviderResult
import org.prauga.cloud.providers.flatMap
import org.prauga.cloud.providers.map

data class DavEtag(val url: HttpUrl, val etag: String)

sealed interface DavChanges {
    data class Delta(
        val changed: List<DavEtag>,
        val deleted: List<HttpUrl>,
        val syncToken: String?,
    ) : DavChanges

    data class Full(val members: List<DavEtag>, val syncToken: String?) : DavChanges
}

class DavSync(private val session: DavSession) {

    suspend fun changes(collection: HttpUrl, syncToken: String?): ProviderResult<DavChanges> {
        val delta = session.multistatus("REPORT", collection, 0, syncCollection(syncToken))
        return when {
            delta is ProviderResult.Failed && delta.httpCode in RESYNC_CODES -> full(collection)
            else -> delta.map { it.toDelta(collection) }
        }
    }

    suspend fun full(collection: HttpUrl): ProviderResult<DavChanges> =
        session
            .multistatus("PROPFIND", collection, 1, DavXml.propfind("<d:getetag/><d:sync-token/>"))
            .flatMap { listing ->
                val members =
                    listing.members(collection).mapNotNull { (url, response) ->
                        response.properties[ETAG]?.text?.let { DavEtag(url, it) }
                    }
                val token =
                    listing.multistatus.responses
                        .firstOrNull { listing.resolve(it.href) == collection }
                        ?.properties
                        ?.get(SYNC_TOKEN)
                        ?.text
                ProviderResult.Success(DavChanges.Full(members, token?.ifEmpty { null }))
            }

    private fun DavListing.toDelta(collection: HttpUrl): DavChanges.Delta {
        val members = members(collection)
        val deleted =
            members.filter { (_, response) -> response.status == HTTP_NOT_FOUND }.map { it.first }
        val changed = members.mapNotNull { (url, response) ->
            response.properties[ETAG]
                ?.text
                ?.takeIf { response.status != HTTP_NOT_FOUND }
                ?.let { DavEtag(url, it) }
        }
        return DavChanges.Delta(changed, deleted, multistatus.syncToken)
    }

    private fun DavListing.members(collection: HttpUrl): List<Pair<HttpUrl, DavResponse>> =
        multistatus.responses.mapNotNull { response ->
            resolve(response.href)?.takeIf { it != collection }?.let { it to response }
        }

    private fun syncCollection(token: String?): String =
        DavXml.report(
            "d:sync-collection",
            "<d:sync-token>${token?.let(DavXml::escape).orEmpty()}</d:sync-token>" +
                "<d:sync-level>1</d:sync-level><d:prop><d:getetag/></d:prop>",
        )

    private companion object {
        const val HTTP_NOT_FOUND = 404
        const val ETAG = "{DAV:}getetag"
        const val SYNC_TOKEN = "{DAV:}sync-token"
        val RESYNC_CODES = setOf(400, 403, 405, 409, 501)
    }
}
