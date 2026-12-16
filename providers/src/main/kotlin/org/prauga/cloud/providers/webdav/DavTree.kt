// SPDX-FileCopyrightText: 2026 Saalim Quadri <danascape@gmail.com>
// SPDX-License-Identifier: AGPL-3.0-or-later

package org.prauga.cloud.providers.webdav

import java.io.IOException
import java.util.concurrent.ConcurrentHashMap
import okhttp3.HttpUrl
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody

internal class DavTree(private val caller: RetryingCaller, private val root: HttpUrl) {
    private val directories = ConcurrentHashMap.newKeySet<String>()

    fun file(path: String): HttpUrl = root.newBuilder().addPathSegments(path).build()

    fun folder(path: String): HttpUrl =
        if (path.isEmpty()) root
        else root.newBuilder().addPathSegments(path).addPathSegment("").build()

    fun ensureDirectory(path: String) {
        val segments = path.split('/').filter(String::isNotEmpty)
        for (depth in 0..segments.size) {
            val prefix = segments.take(depth).joinToString("/")
            if (prefix in directories) continue
            val reply = caller.send(Request.Builder().url(folder(prefix)).method("MKCOL", null))
            if (reply.code !in SUCCESS && reply.code != HTTP_METHOD_NOT_ALLOWED) {
                throw IOException("could not create $prefix: HTTP ${reply.code}")
            }
            directories += prefix
        }
    }

    fun walk(path: String): List<DavEntry>? =
        when (val everything = propfind(path, DEPTH_INFINITY)) {
            is Listing.Found -> everything.entries
            Listing.Missing -> null
            Listing.Refused -> walkByLevel(path)
        }

    private fun walkByLevel(path: String): List<DavEntry>? {
        val level =
            when (val listed = propfind(path, "1")) {
                is Listing.Found -> listed.entries
                Listing.Missing -> return null
                Listing.Refused -> throw IOException("listing refused")
            }
        return level.flatMap { entry ->
            if (entry.isFolder) {
                listOf(entry) +
                    walkByLevel(join(path, entry.path)).orEmpty().map {
                        it.copy(path = join(entry.path, it.path))
                    }
            } else {
                listOf(entry)
            }
        }
    }

    private fun propfind(path: String, depth: String): Listing {
        val url = folder(path)
        val reply =
            caller.send(
                Request.Builder()
                    .url(url)
                    .header("Depth", depth)
                    .method("PROPFIND", propfindBody(PROPERTIES).toRequestBody(XML))
            )
        return when (reply.code) {
            HTTP_MULTI_STATUS -> Listing.Found(entries(url, reply.body))
            HTTP_NOT_FOUND -> Listing.Missing
            HTTP_FORBIDDEN,
            HTTP_BAD_REQUEST,
            HTTP_NOT_IMPLEMENTED -> Listing.Refused
            else -> throw IOException("listing failed with HTTP ${reply.code}")
        }
    }

    private fun entries(url: HttpUrl, body: ByteArray): List<DavEntry> {
        val resources =
            Multistatus.parse(body.toString(Charsets.UTF_8))
                ?: throw IOException("unreadable listing")
        val base = url.pathSegments.filter(String::isNotEmpty)
        return resources.mapNotNull { resource ->
            val segments = root.resolve(resource.href)?.pathSegments?.filter(String::isNotEmpty)
            if (segments == null || segments.size <= base.size || segments.take(base.size) != base)
                null
            else
                DavEntry(
                    segments.drop(base.size).joinToString("/"),
                    resource.isCollection,
                    resource.bytes(),
                )
        }
    }

    private fun join(parent: String, child: String): String =
        if (parent.isEmpty()) child else "$parent/$child"

    private sealed interface Listing {
        data class Found(val entries: List<DavEntry>) : Listing

        data object Missing : Listing

        data object Refused : Listing
    }

    private companion object {
        const val DEPTH_INFINITY = "infinity"
        const val HTTP_MULTI_STATUS = 207
        const val HTTP_BAD_REQUEST = 400
        const val HTTP_FORBIDDEN = 403
        const val HTTP_NOT_FOUND = 404
        const val HTTP_METHOD_NOT_ALLOWED = 405
        const val HTTP_NOT_IMPLEMENTED = 501
        val SUCCESS = 200..299
        val PROPERTIES =
            listOf(DavProperty.RESOURCE_TYPE, DavProperty.CONTENT_LENGTH, DavProperty.OC_SIZE)
        val XML = "application/xml; charset=utf-8".toMediaType()
    }
}
