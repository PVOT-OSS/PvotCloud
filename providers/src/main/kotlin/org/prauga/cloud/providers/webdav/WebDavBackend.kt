// SPDX-FileCopyrightText: 2026 Saalim Quadri <danascape@gmail.com>
// SPDX-License-Identifier: AGPL-3.0-or-later

package org.prauga.cloud.providers.webdav

import java.io.FileNotFoundException
import java.io.IOException
import java.util.concurrent.atomic.AtomicLong
import okhttp3.HttpUrl
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.prauga.cloud.repo.Backend
import org.prauga.cloud.repo.FileType
import org.prauga.cloud.repo.RepositoryLayout
import org.prauga.cloud.repo.StorageFullException

class WebDavBackend(
    client: OkHttpClient,
    authorization: String,
    private val root: HttpUrl,
    attempts: Int = DEFAULT_ATTEMPTS,
    pause: (Long) -> Unit = Thread::sleep,
) : Backend {
    private val caller = RetryingCaller(client, authorization, attempts, pause)
    private val tree = DavTree(caller, root)
    private val counter = AtomicLong()

    override fun save(type: FileType, name: String, data: ByteArray) {
        val path = RepositoryLayout.path(type, name)
        val folder = path.substringBeforeLast('/', "")
        tree.ensureDirectory(folder)
        val temp =
            (if (folder.isEmpty()) "" else "$folder/") +
                "$TEMP_PREFIX${System.nanoTime()}-${counter.incrementAndGet()}"
        upload(temp, data)
        val move =
            caller.send(
                request(file(temp))
                    .method("MOVE", null)
                    .header("Destination", file(path).toString())
                    .header("Overwrite", "F")
            )
        if (move.code !in SUCCESS) {
            caller.send(request(file(temp)).delete())
            if (move.code != HTTP_PRECONDITION_FAILED)
                throw IOException("move failed with HTTP ${move.code}")
        }
    }

    private fun upload(path: String, data: ByteArray) {
        val put = caller.send(request(file(path)).put(data.toRequestBody(OCTET_STREAM)))
        if (put.code == HTTP_INSUFFICIENT_STORAGE) throw StorageFullException("the account is full")
        if (put.code !in SUCCESS) throw IOException("upload failed with HTTP ${put.code}")
    }

    override fun load(type: FileType, name: String): ByteArray {
        val path = RepositoryLayout.path(type, name)
        val reply = caller.send(request(file(path)).get())
        return when (reply.code) {
            HTTP_OK -> reply.body
            HTTP_NOT_FOUND -> throw FileNotFoundException(path)
            else -> throw IOException("download failed with HTTP ${reply.code}")
        }
    }

    override fun exists(type: FileType, name: String): Boolean {
        val reply = caller.send(request(file(RepositoryLayout.path(type, name))).head())
        return when (reply.code) {
            HTTP_OK -> true
            HTTP_NOT_FOUND -> false
            else -> throw IOException("lookup failed with HTTP ${reply.code}")
        }
    }

    override fun list(type: FileType): List<String> =
        tree
            .walk(RepositoryLayout.directory(type))
            .orEmpty()
            .filter { !it.isFolder }
            .map { it.path.substringAfterLast('/') }
            .filterNot { it.startsWith(TEMP_PREFIX) }

    override fun delete(type: FileType, name: String) {
        val reply = caller.send(request(file(RepositoryLayout.path(type, name))).delete())
        if (reply.code !in SUCCESS && reply.code != HTTP_NOT_FOUND) {
            throw IOException("delete failed with HTTP ${reply.code}")
        }
    }

    private fun request(url: HttpUrl): Request.Builder = Request.Builder().url(url)

    private fun file(path: String): HttpUrl = tree.file(path)

    private companion object {
        const val TEMP_PREFIX = ".tmp-"
        const val DEFAULT_ATTEMPTS = 4
        const val HTTP_OK = 200
        const val HTTP_NOT_FOUND = 404
        const val HTTP_PRECONDITION_FAILED = 412
        const val HTTP_INSUFFICIENT_STORAGE = 507
        val SUCCESS = 200..299
        val OCTET_STREAM = "application/octet-stream".toMediaType()
    }
}
