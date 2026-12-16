// SPDX-FileCopyrightText: 2026 Saalim Quadri <danascape@gmail.com>
// SPDX-License-Identifier: AGPL-3.0-or-later

package org.prauga.cloud.providers.webdav

import java.io.IOException
import java.io.InputStream
import java.time.Instant
import java.util.concurrent.atomic.AtomicLong
import okhttp3.HttpUrl
import okhttp3.MediaType
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody
import okio.BufferedSink
import okio.source
import org.prauga.cloud.providers.RemoteFolder
import org.prauga.cloud.repo.StorageFullException

class WebDavFolder(
    client: OkHttpClient,
    authorization: String,
    root: HttpUrl,
    private val atomicPut: Boolean = false,
    attempts: Int = DEFAULT_ATTEMPTS,
    pause: (Long) -> Unit = Thread::sleep,
) : RemoteFolder {
    private val caller = RetryingCaller(client, authorization, attempts, pause)
    private val tree = DavTree(caller, root)
    private val counter = AtomicLong()

    override fun files(): Map<String, Long> =
        tree
            .walk("")
            .orEmpty()
            .filter { !it.isFolder && !it.path.substringAfterLast('/').startsWith(TEMP_PREFIX) }
            .associate { it.path to it.bytes }

    override fun upload(path: String, length: Long, modified: Instant, open: () -> InputStream) {
        val folder = path.substringBeforeLast('/', "")
        tree.ensureDirectory(folder)
        if (atomicPut) {
            put(path, length, modified, open)
            return
        }
        val temp =
            (if (folder.isEmpty()) "" else "$folder/") +
                "$TEMP_PREFIX${System.nanoTime()}-${counter.incrementAndGet()}"
        put(temp, length, modified, open)
        val move =
            caller.send(
                Request.Builder()
                    .url(tree.file(temp))
                    .method("MOVE", null)
                    .header("Destination", tree.file(path).toString())
                    .header("Overwrite", "T")
            )
        if (move.code !in SUCCESS) {
            caller.send(Request.Builder().url(tree.file(temp)).delete())
            throw IOException("move failed with HTTP ${move.code}")
        }
    }

    private fun put(path: String, length: Long, modified: Instant, open: () -> InputStream) {
        val put =
            caller.send(
                Request.Builder()
                    .url(tree.file(path))
                    .header("X-OC-Mtime", modified.epochSecond.toString())
                    .put(StreamBody(length, open))
            )
        if (put.code == HTTP_INSUFFICIENT_STORAGE) throw StorageFullException("the account is full")
        if (put.code !in SUCCESS) throw IOException("upload failed with HTTP ${put.code}")
    }

    private class StreamBody(private val length: Long, private val open: () -> InputStream) :
        RequestBody() {
        override fun contentType(): MediaType = OCTET_STREAM

        override fun contentLength(): Long = length

        override fun writeTo(sink: BufferedSink) {
            open().source().use { sink.writeAll(it) }
        }
    }

    private companion object {
        const val TEMP_PREFIX = ".pvot-upload-"
        const val DEFAULT_ATTEMPTS = 4
        const val HTTP_INSUFFICIENT_STORAGE = 507
        val SUCCESS = 200..299
        val OCTET_STREAM = "application/octet-stream".toMediaType()
    }
}
