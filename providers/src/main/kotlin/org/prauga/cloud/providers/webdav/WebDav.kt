// SPDX-FileCopyrightText: 2026 Saalim Quadri <danascape@gmail.com>
// SPDX-License-Identifier: AGPL-3.0-or-later

package org.prauga.cloud.providers.webdav

import java.io.IOException
import kotlinx.coroutines.CoroutineDispatcher
import okhttp3.HttpUrl
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.prauga.cloud.providers.ProviderResult
import org.prauga.cloud.providers.fetch

class WebDav(
    private val client: OkHttpClient,
    private val authorization: String,
    private val dispatcher: CoroutineDispatcher,
) {
    suspend fun propfind(
        url: HttpUrl,
        depth: Int,
        properties: List<DavProperty>,
    ): ProviderResult<List<DavResource>> =
        send(
            Request.Builder()
                .url(url)
                .header("Depth", depth.toString())
                .method("PROPFIND", propfindBody(properties).toRequestBody(XML))
        )

    suspend fun search(
        url: HttpUrl,
        scope: String,
        contentTypes: List<String>,
        properties: List<DavProperty>,
    ): ProviderResult<List<DavResource>> =
        send(
            Request.Builder()
                .url(url)
                .method("SEARCH", searchBody(scope, contentTypes, properties).toRequestBody(XML))
        )

    private suspend fun send(request: Request.Builder): ProviderResult<List<DavResource>> =
        try {
            client.newCall(request.header("Authorization", authorization).build()).fetch(
                dispatcher
            ) { response ->
                when (response.code) {
                    HTTP_MULTI_STATUS ->
                        Multistatus.parse(response.peekBody(MAX_BYTES).string())?.let {
                            ProviderResult.Success(it)
                        } ?: ProviderResult.Failed(response.code)
                    HTTP_UNAUTHORIZED -> ProviderResult.SignedOut
                    else -> ProviderResult.Failed(response.code)
                }
            }
        } catch (_: IOException) {
            ProviderResult.Unreachable
        }

    private companion object {
        val XML = "application/xml; charset=utf-8".toMediaType()
        const val HTTP_MULTI_STATUS = 207
        const val HTTP_UNAUTHORIZED = 401
        const val MAX_BYTES = 16L * 1024 * 1024
    }
}
