// SPDX-FileCopyrightText: 2026 Saalim Quadri <danascape@gmail.com>
// SPDX-License-Identifier: AGPL-3.0-or-later

package org.prauga.cloud.providers

import java.io.IOException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.serialization.SerializationException
import okhttp3.OkHttpClient
import okhttp3.Request

class ServerProbe(
    private val client: OkHttpClient,
    private val dispatcher: CoroutineDispatcher = Dispatchers.IO,
) {
    suspend fun probe(address: ServerAddress): ProbeResult {
        val request = Request.Builder().url(address.resolve("status.php")).get().build()
        val status =
            try {
                client.newCall(request).fetch(dispatcher) { response ->
                    if (response.isSuccessful)
                        parseStatus(response.peekBody(MAX_STATUS_BYTES).string())
                    else null
                }
            } catch (_: IOException) {
                return ProbeResult.Unreachable
            }
        return when {
            status == null ->
                ProbeResult.Found(ServerInfo(address, ProviderKind.WEBDAV, null, null))
            status.maintenance -> ProbeResult.InMaintenance
            else ->
                ProbeResult.Found(
                    ServerInfo(address, kindOf(status), status.productname, status.versionstring)
                )
        }
    }

    private fun parseStatus(body: String): StatusJson? =
        try {
            lenientJson.decodeFromString<StatusJson>(body).takeIf { it.installed }
        } catch (_: SerializationException) {
            null
        } catch (_: IllegalArgumentException) {
            null
        }

    private fun kindOf(status: StatusJson): ProviderKind =
        if (status.extendedSupport != null) ProviderKind.NEXTCLOUD else ProviderKind.OWNCLOUD

    private companion object {
        const val MAX_STATUS_BYTES = 64L * 1024
    }
}
