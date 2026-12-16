// SPDX-FileCopyrightText: 2026 Saalim Quadri <danascape@gmail.com>
// SPDX-License-Identifier: AGPL-3.0-or-later

package org.prauga.cloud.providers.nextcloud

import java.io.IOException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.JsonArray
import okhttp3.HttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import org.prauga.cloud.providers.ProviderResult
import org.prauga.cloud.providers.ServerAddress
import org.prauga.cloud.providers.ServiceKind
import org.prauga.cloud.providers.ServiceSummary
import org.prauga.cloud.providers.fetch
import org.prauga.cloud.providers.lenientJson
import org.prauga.cloud.providers.webdav.DavProperty
import org.prauga.cloud.providers.webdav.DavResource
import org.prauga.cloud.providers.webdav.WebDav
import org.prauga.cloud.providers.webdav.bytes
import org.prauga.cloud.providers.webdav.isAt
import org.prauga.cloud.providers.webdav.tokens

internal class NextcloudServices(
    private val server: ServerAddress,
    private val userId: String,
    private val client: OkHttpClient,
    private val authorization: String,
    private val webDav: WebDav,
    private val dispatcher: CoroutineDispatcher,
) {
    suspend fun all(): List<ServiceSummary> = coroutineScope {
        val files = FILE_TYPES.map { (kind, types) -> async { files(kind, types) } }
        val others =
            listOf(
                async { contacts() },
                async { calendars(ServiceKind.CALENDARS, "VEVENT") },
                async { calendars(ServiceKind.TASKS, "VTODO") },
                async { notes() },
                async { trash() },
            )
        (files + others).awaitAll().filterNotNull()
    }

    private suspend fun files(kind: ServiceKind, types: List<String>): ServiceSummary? {
        val found =
            webDav.search(dav(), "/files/$userId", types, listOf(DavProperty.CONTENT_LENGTH))
        return (found as? ProviderResult.Success)
            ?.value
            ?.filterNot { it.isCollection }
            ?.let { matches ->
                ServiceSummary(kind, matches.size, matches.sumOf { it.bytes() })
            }
    }

    private suspend fun contacts(): ServiceSummary? {
        val books = collections(dav("addressbooks", "users", userId)) ?: return null
        return total(books)?.let {
            ServiceSummary(ServiceKind.CONTACTS, it, collections = books.size)
        }
    }

    private suspend fun calendars(kind: ServiceKind, component: String): ServiceSummary? {
        val all = collections(dav("calendars", userId)) ?: return null
        val matching = all.filter {
            "calendar" in it.tokens(DavProperty.RESOURCE_TYPE) &&
                component in it.tokens(DavProperty.COMPONENTS)
        }
        return total(matching)?.let { ServiceSummary(kind, it, collections = matching.size) }
    }

    private suspend fun notes(): ServiceSummary? {
        val url =
            server
                .resolve("index.php/apps/notes/api/v1/notes")
                .newBuilder()
                .addQueryParameter("exclude", "content,etag,readonly,category,favorite,modified")
                .build()
        val request =
            Request.Builder()
                .url(url)
                .header("Authorization", authorization)
                .header("Accept", "application/json")
        return try {
            client.newCall(request.build()).fetch(dispatcher) { response ->
                if (response.isSuccessful)
                    jsonArraySize(response.body.string())?.let {
                        ServiceSummary(ServiceKind.NOTES, it)
                    }
                else null
            }
        } catch (_: IOException) {
            null
        }
    }

    private suspend fun trash(): ServiceSummary? {
        val listed =
            webDav.propfind(
                dav("trashbin", userId, "trash"),
                1,
                listOf(DavProperty.RESOURCE_TYPE, DavProperty.OC_SIZE, DavProperty.CONTENT_LENGTH),
            )
        val root = dav("trashbin", userId, "trash")
        return (listed as? ProviderResult.Success)
            ?.value
            ?.filterNot { it.isAt(server.url, root) }
            ?.let { items ->
                ServiceSummary(ServiceKind.TRASH, items.size, items.sumOf { it.bytes() })
            }
    }

    private suspend fun collections(home: HttpUrl): List<DavResource>? {
        val listed =
            webDav.propfind(home, 1, listOf(DavProperty.RESOURCE_TYPE, DavProperty.COMPONENTS))
        return (listed as? ProviderResult.Success)?.value?.filter {
            it.isCollection && !it.isAt(server.url, home)
        }
    }

    private suspend fun total(collections: List<DavResource>): Int? {
        var sum = 0
        for (collection in collections) sum += members(collection) ?: return null
        return sum
    }

    private suspend fun members(collection: DavResource): Int? {
        val url = server.url.resolve(collection.href) ?: return null
        val listed = webDav.propfind(url, 1, listOf(DavProperty.ETAG))
        return (listed as? ProviderResult.Success)?.value?.count { !it.isCollection }
    }

    private fun dav(vararg segments: String): HttpUrl =
        server
            .resolve("remote.php/dav")
            .newBuilder()
            .apply { segments.forEach(::addPathSegment) }
            .addPathSegment("")
            .build()

    private companion object {
        val FILE_TYPES =
            listOf(
                ServiceKind.PHOTOS to listOf("image/%", "video/%"),
                ServiceKind.DOCUMENTS to
                    listOf(
                        "application/pdf",
                        "application/msword",
                        "application/rtf",
                        "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
                        "application/vnd.oasis.opendocument.text",
                    ),
                ServiceKind.SPREADSHEETS to
                    listOf(
                        "text/csv",
                        "application/vnd.ms-excel",
                        "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
                        "application/vnd.oasis.opendocument.spreadsheet",
                    ),
                ServiceKind.PRESENTATIONS to
                    listOf(
                        "application/vnd.ms-powerpoint",
                        "application/vnd.openxmlformats-officedocument.presentationml.presentation",
                        "application/vnd.oasis.opendocument.presentation",
                    ),
            )
    }
}

private fun jsonArraySize(body: String): Int? =
    try {
        (lenientJson.parseToJsonElement(body) as? JsonArray)?.size
    } catch (_: SerializationException) {
        null
    }
