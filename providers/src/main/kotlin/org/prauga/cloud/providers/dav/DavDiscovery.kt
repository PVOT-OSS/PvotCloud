// SPDX-FileCopyrightText: 2026 Saalim Quadri <danascape@gmail.com>
// SPDX-License-Identifier: AGPL-3.0-or-later

package org.prauga.cloud.providers.dav

import okhttp3.HttpUrl
import org.prauga.cloud.providers.ProviderResult
import org.prauga.cloud.providers.flatMap

data class DavHomes(val principal: HttpUrl, val addressBooks: HttpUrl?, val calendars: HttpUrl?)

class DavDiscovery(private val session: DavSession) {

    suspend fun discover(base: HttpUrl): ProviderResult<DavHomes> =
        principal(base).flatMap { homes(it) }

    private suspend fun principal(base: HttpUrl): ProviderResult<HttpUrl> {
        var last: ProviderResult<HttpUrl> = ProviderResult.Failed(HTTP_NOT_FOUND)
        for (candidate in candidates(base)) {
            last = principalAt(candidate)
            if (last !is ProviderResult.Failed) break
        }
        return last
    }

    private fun candidates(base: HttpUrl): List<HttpUrl> =
        listOfNotNull(
            base.resolve("/.well-known/caldav"),
            base.resolve("/.well-known/carddav"),
            base,
        )

    private suspend fun principalAt(url: HttpUrl): ProviderResult<HttpUrl> =
        session
            .multistatus("PROPFIND", url, 0, DavXml.propfind("<d:current-user-principal/>"))
            .flatMap { listing ->
                listing.multistatus.responses
                    .firstNotNullOfOrNull {
                        it.properties[CURRENT_USER_PRINCIPAL]?.hrefs?.firstOrNull()
                    }
                    ?.let(listing::resolve)
                    ?.let { ProviderResult.Success(it) } ?: ProviderResult.Failed(HTTP_NOT_FOUND)
            }

    private suspend fun homes(principal: HttpUrl): ProviderResult<DavHomes> =
        session
            .multistatus(
                "PROPFIND",
                principal,
                0,
                DavXml.propfind("<a:addressbook-home-set/><c:calendar-home-set/>"),
            )
            .flatMap { listing ->
                val properties = listing.multistatus.responses.firstOrNull()?.properties.orEmpty()
                fun home(key: String) = properties[key]?.hrefs?.firstOrNull()?.let(listing::resolve)
                ProviderResult.Success(
                    DavHomes(principal, home(ADDRESSBOOK_HOME), home(CALENDAR_HOME))
                )
            }

    private companion object {
        const val HTTP_NOT_FOUND = 404
        const val CURRENT_USER_PRINCIPAL = "{${DavXml.DAV}}current-user-principal"
        const val ADDRESSBOOK_HOME = "{${DavXml.CARDDAV}}addressbook-home-set"
        const val CALENDAR_HOME = "{${DavXml.CALDAV}}calendar-home-set"
    }
}
