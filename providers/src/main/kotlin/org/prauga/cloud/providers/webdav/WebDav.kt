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
                .method("PROPFIND", body(properties).toRequestBody(XML))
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

    private fun searchBody(
        scope: String,
        contentTypes: List<String>,
        properties: List<DavProperty>,
    ): String {
        val prefixes = prefixes(properties)
        val dav = prefixes.getValue(DavProperty.DAV)
        val likes =
            contentTypes.joinToString("") {
                "<$dav:like><$dav:prop><$dav:getcontenttype/></$dav:prop><$dav:literal>${escape(it)}</$dav:literal></$dav:like>"
            }
        val where = if (contentTypes.size > 1) "<$dav:or>$likes</$dav:or>" else likes
        return "<?xml version=\"1.0\" encoding=\"utf-8\"?><$dav:searchrequest ${declarations(prefixes)}><$dav:basicsearch>" +
            "<$dav:select><$dav:prop>${props(properties, prefixes)}</$dav:prop></$dav:select>" +
            "<$dav:from><$dav:scope><$dav:href>${escape(scope)}</$dav:href><$dav:depth>infinity</$dav:depth></$dav:scope></$dav:from>" +
            "<$dav:where>$where</$dav:where><$dav:orderby/></$dav:basicsearch></$dav:searchrequest>"
    }

    private fun prefixes(properties: List<DavProperty>): Map<String, String> =
        (properties.map { it.namespace } + DavProperty.DAV).distinct().withIndex().associate {
            (index, namespace) ->
            namespace to "n$index"
        }

    private fun declarations(prefixes: Map<String, String>): String =
        prefixes.entries.joinToString(" ") { (namespace, prefix) -> "xmlns:$prefix=\"$namespace\"" }

    private fun props(properties: List<DavProperty>, prefixes: Map<String, String>): String =
        properties.joinToString("") { "<${prefixes.getValue(it.namespace)}:${it.name}/>" }

    private fun escape(text: String): String =
        text.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")

    private fun body(properties: List<DavProperty>): String {
        val prefixes = prefixes(properties)
        val dav = prefixes.getValue(DavProperty.DAV)
        return "<?xml version=\"1.0\" encoding=\"utf-8\"?><$dav:propfind ${declarations(prefixes)}>" +
            "<$dav:prop>${props(properties, prefixes)}</$dav:prop></$dav:propfind>"
    }

    private companion object {
        val XML = "application/xml; charset=utf-8".toMediaType()
        const val HTTP_MULTI_STATUS = 207
        const val HTTP_UNAUTHORIZED = 401
        const val MAX_BYTES = 16L * 1024 * 1024
    }
}
