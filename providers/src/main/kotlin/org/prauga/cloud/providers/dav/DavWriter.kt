// SPDX-FileCopyrightText: 2026 Saalim Quadri <danascape@gmail.com>
// SPDX-License-Identifier: AGPL-3.0-or-later

package org.prauga.cloud.providers.dav

import okhttp3.HttpUrl
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.prauga.cloud.providers.ProviderResult
import org.prauga.cloud.providers.flatMap

sealed interface DavWrite {
    data class Done(val etag: String?) : DavWrite

    data object Conflict : DavWrite
}

class DavWriter(private val session: DavSession) {

    suspend fun put(
        url: HttpUrl,
        data: String,
        contentType: String,
        etag: String?,
    ): ProviderResult<DavWrite> {
        val request =
            Request.Builder().url(url).put(data.toRequestBody(contentType.toMediaType())).apply {
                if (etag == null) header("If-None-Match", "*") else header("If-Match", etag)
            }
        return session.send(request).flatMap { outcome(it.code, it.etag) }
    }

    suspend fun delete(url: HttpUrl, etag: String?): ProviderResult<DavWrite> {
        val request =
            Request.Builder().url(url).delete().apply { etag?.let { header("If-Match", it) } }
        return session.send(request).flatMap {
            outcome(if (it.code == HTTP_NOT_FOUND) HTTP_NO_CONTENT else it.code, null)
        }
    }

    private fun outcome(code: Int, etag: String?): ProviderResult<DavWrite> =
        when (code) {
            in HTTP_SUCCESS -> ProviderResult.Success(DavWrite.Done(etag))
            HTTP_PRECONDITION_FAILED -> ProviderResult.Success(DavWrite.Conflict)
            else -> ProviderResult.Failed(code)
        }

    companion object {
        const val VCARD = "text/vcard; charset=utf-8"
        const val ICALENDAR = "text/calendar; charset=utf-8"
        private const val HTTP_NOT_FOUND = 404
        private const val HTTP_NO_CONTENT = 204
        private const val HTTP_PRECONDITION_FAILED = 412
        private val HTTP_SUCCESS = 200..299
    }
}
