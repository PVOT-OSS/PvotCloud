// SPDX-FileCopyrightText: 2026 Saalim Quadri <danascape@gmail.com>
// SPDX-License-Identifier: AGPL-3.0-or-later

package org.prauga.cloud.providers.dav

import java.io.IOException
import kotlinx.coroutines.CoroutineDispatcher
import okhttp3.HttpUrl
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.prauga.cloud.providers.ProviderResult
import org.prauga.cloud.providers.fetch
import org.prauga.cloud.providers.flatMap

internal data class DavReply(val code: Int, val body: String, val url: HttpUrl, val etag: String?)

internal data class DavListing(val url: HttpUrl, val multistatus: DavMultistatus) {
    fun resolve(href: String): HttpUrl? = url.resolve(href)
}

class DavSession(
    private val client: OkHttpClient,
    private val authorization: String,
    private val dispatcher: CoroutineDispatcher,
) {
    internal suspend fun send(request: Request.Builder): ProviderResult<DavReply> =
        try {
            client.newCall(request.header("Authorization", authorization).build()).fetch(
                dispatcher
            ) { response ->
                if (response.code == HTTP_UNAUTHORIZED) {
                    ProviderResult.SignedOut
                } else {
                    ProviderResult.Success(
                        DavReply(
                            response.code,
                            response.peekBody(MAX_BYTES).string(),
                            response.request.url,
                            response.header("ETag"),
                        )
                    )
                }
            }
        } catch (_: IOException) {
            ProviderResult.Unreachable
        }

    internal suspend fun multistatus(
        method: String,
        url: HttpUrl,
        depth: Int,
        body: String,
    ): ProviderResult<DavListing> =
        send(
                Request.Builder()
                    .url(url)
                    .header("Depth", depth.toString())
                    .method(method, body.toRequestBody(XML))
            )
            .flatMap { reply ->
                val parsed =
                    DavMultistatus.parse(reply.body).takeIf { reply.code == HTTP_MULTI_STATUS }
                parsed?.let { ProviderResult.Success(DavListing(reply.url, it)) }
                    ?: ProviderResult.Failed(reply.code)
            }

    private companion object {
        val XML = "application/xml; charset=utf-8".toMediaType()
        const val HTTP_MULTI_STATUS = 207
        const val HTTP_UNAUTHORIZED = 401
        const val MAX_BYTES = 64L * 1024 * 1024
    }
}
