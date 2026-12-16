// SPDX-FileCopyrightText: 2026 Saalim Quadri <danascape@gmail.com>
// SPDX-License-Identifier: AGPL-3.0-or-later

package org.prauga.cloud.providers

import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull

class ServerAddress internal constructor(val url: HttpUrl) {

    fun resolve(path: String): HttpUrl =
        url.newBuilder().addPathSegments(path.trimStart('/')).build()

    override fun equals(other: Any?): Boolean = other is ServerAddress && other.url == url

    override fun hashCode(): Int = url.hashCode()

    override fun toString(): String = url.toString()

    companion object {
        private val entryPoints = listOf("index.php", "remote.php", "status.php", "ocs", "login")

        fun parse(input: String): ServerAddress? {
            val trimmed = input.trim()
            val withScheme = if ("://" in trimmed) trimmed else "https://$trimmed"
            val url =
                withScheme
                    .takeUnless { trimmed.isEmpty() || trimmed.any(Char::isWhitespace) }
                    ?.toHttpUrlOrNull()
                    ?.takeIf { it.isHttps && it.host.isNotEmpty() }
            return url?.let { ServerAddress(base(it)) }
        }

        private fun base(url: HttpUrl): HttpUrl {
            val segments = url.pathSegments.filter(String::isNotEmpty)
            val end =
                segments.indexOfFirst { it in entryPoints }.takeIf { it >= 0 } ?: segments.size
            return url.newBuilder()
                .encodedPath("/")
                .query(null)
                .fragment(null)
                .username("")
                .password("")
                .apply { segments.take(end).forEach(::addPathSegment) }
                .build()
        }
    }
}
