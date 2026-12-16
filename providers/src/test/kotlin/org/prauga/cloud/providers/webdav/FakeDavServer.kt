// SPDX-FileCopyrightText: 2026 Saalim Quadri <danascape@gmail.com>
// SPDX-License-Identifier: AGPL-3.0-or-later

package org.prauga.cloud.providers.webdav

import java.util.concurrent.ConcurrentHashMap
import mockwebserver3.Dispatcher
import mockwebserver3.MockResponse
import mockwebserver3.RecordedRequest
import okhttp3.HttpUrl.Companion.toHttpUrl

class FakeDavServer : Dispatcher() {
    val files: MutableMap<String, ByteArray> = ConcurrentHashMap()
    val folders: MutableSet<String> = ConcurrentHashMap.newKeySet<String>().apply { add("/") }
    val failNext: MutableMap<String, Int> = ConcurrentHashMap()
    val mtimes: MutableMap<String, String> = ConcurrentHashMap()
    val puts: MutableList<String> = java.util.Collections.synchronizedList(mutableListOf())

    @Volatile var full = false

    @Volatile var refuseInfinity = false

    override fun dispatch(request: RecordedRequest): MockResponse =
        rejected(request) ?: route(request)

    private fun rejected(request: RecordedRequest): MockResponse? {
        val failing = failNext[request.method]?.takeIf { it > 0 }
        if (failing != null) failNext[request.method] = failing - 1
        return when {
            failing != null -> status(503)
            request.headers["Authorization"] == null -> status(401)
            else -> null
        }
    }

    private fun route(request: RecordedRequest): MockResponse {
        val path = request.url.encodedPath
        return when (request.method) {
            "MKCOL" -> mkcol(path)
            "PUT" -> put(path, request)
            "MOVE" ->
                move(
                    path,
                    request.headers["Destination"].orEmpty().toHttpUrl().encodedPath,
                    request.headers["Overwrite"],
                )
            "GET" ->
                files[path]?.let { MockResponse.Builder().body(okio.Buffer().write(it)).build() }
                    ?: status(404)
            "HEAD" -> if (path in files) status(200) else status(404)
            "DELETE" -> if (files.remove(path) != null) status(204) else status(404)
            "PROPFIND" -> propfind(path, request.headers["Depth"])
            else -> status(405)
        }
    }

    private fun mkcol(path: String): MockResponse =
        when {
            path in folders -> status(405)
            parentOf(path) !in folders -> status(409)
            else -> status(201).also { folders += path }
        }

    private fun put(path: String, request: RecordedRequest): MockResponse =
        when {
            full -> status(507)
            parentOf(path) !in folders -> status(409)
            else -> {
                files[path] = request.body?.toByteArray() ?: ByteArray(0)
                puts += path
                request.headers["X-OC-Mtime"]?.let { mtimes[path] = it }
                status(201)
            }
        }

    private fun move(from: String, to: String, overwrite: String?): MockResponse {
        val data = files[from]
        return when {
            data == null -> status(404)
            to in files && overwrite == "F" -> status(412)
            else -> {
                files.remove(from)
                files[to] = data
                status(201)
            }
        }
    }

    private fun propfind(path: String, depth: String?): MockResponse {
        val infinite = depth == "infinity"
        return when {
            infinite && refuseInfinity -> status(403)
            path !in folders -> status(404)
            else -> listing(path, infinite)
        }
    }

    private fun listing(path: String, infinite: Boolean): MockResponse {
        fun below(candidate: String) =
            candidate != path &&
                candidate.startsWith(path) &&
                (infinite || parentOf(candidate) == path)
        val children =
            folders.filter(::below).map {
                "<d:response><d:href>$it</d:href>$COLLECTION</d:response>"
            } +
                files
                    .filter { below(it.key) }
                    .map { (href, data) ->
                        "<d:response><d:href>$href</d:href>${file(data.size)}</d:response>"
                    }
        val body =
            """<d:multistatus xmlns:d="DAV:"><d:response><d:href>$path</d:href>$COLLECTION</d:response>""" +
                children.joinToString("") +
                "</d:multistatus>"
        return MockResponse.Builder().code(207).body(body).build()
    }

    private fun file(size: Int) =
        "<d:propstat><d:prop><d:resourcetype/><d:getcontentlength>$size</d:getcontentlength></d:prop>" +
            "<d:status>HTTP/1.1 200 OK</d:status></d:propstat>"

    private fun parentOf(path: String): String = path.trimEnd('/').substringBeforeLast('/') + "/"

    private fun status(code: Int) = MockResponse.Builder().code(code).build()

    private companion object {
        const val COLLECTION =
            "<d:propstat><d:prop><d:resourcetype><d:collection/></d:resourcetype></d:prop><d:status>HTTP/1.1 200 OK</d:status></d:propstat>"
    }
}
