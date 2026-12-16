// SPDX-FileCopyrightText: 2026 Saalim Quadri <danascape@gmail.com>
// SPDX-License-Identifier: AGPL-3.0-or-later

package org.prauga.cloud.providers.webdav

import java.io.IOException
import okhttp3.OkHttpClient
import okhttp3.Request

internal class RetryingCaller(
    private val client: OkHttpClient,
    private val authorization: String,
    private val attempts: Int,
    private val pause: (Long) -> Unit,
) {
    fun send(request: Request.Builder): Reply {
        val built = request.header("Authorization", authorization).build()
        var attempt = 1
        var reply = tryOnce(built, attempt)
        while (reply.retryable && attempt < attempts) {
            pause(waitMillis(attempt, reply.retryAfterSeconds))
            attempt++
            reply = tryOnce(built, attempt)
        }
        return reply
    }

    private fun tryOnce(request: Request, attempt: Int): Reply =
        try {
            client.newCall(request).execute().use { response ->
                Reply(
                    response.code,
                    response.body.bytes(),
                    response.header("Retry-After")?.toLongOrNull(),
                )
            }
        } catch (e: IOException) {
            if (attempt >= attempts) throw e
            Reply(NO_REPLY, ByteArray(0), null)
        }

    private fun waitMillis(attempt: Int, retryAfterSeconds: Long?): Long =
        (retryAfterSeconds?.times(MILLIS) ?: (BACKOFF_MILLIS shl (attempt - 1))).coerceAtMost(
            MAX_WAIT_MILLIS
        )

    class Reply(val code: Int, val body: ByteArray, val retryAfterSeconds: Long?) {
        val retryable: Boolean
            get() = code == NO_REPLY || code == HTTP_TOO_MANY || code >= HTTP_SERVER_ERROR
    }

    private companion object {
        const val NO_REPLY = -1
        const val HTTP_TOO_MANY = 429
        const val HTTP_SERVER_ERROR = 500
        const val BACKOFF_MILLIS = 1_000L
        const val MAX_WAIT_MILLIS = 30_000L
        const val MILLIS = 1_000L
    }
}
