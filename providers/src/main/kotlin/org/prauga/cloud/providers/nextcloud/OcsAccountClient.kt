// SPDX-FileCopyrightText: 2026 Saalim Quadri <danascape@gmail.com>
// SPDX-License-Identifier: AGPL-3.0-or-later

package org.prauga.cloud.providers.nextcloud

import java.io.IOException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.serialization.SerializationException
import okhttp3.Credentials
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import org.prauga.cloud.providers.AccountClient
import org.prauga.cloud.providers.AccountCredentials
import org.prauga.cloud.providers.AccountProfile
import org.prauga.cloud.providers.ProviderResult
import org.prauga.cloud.providers.StorageUsage
import org.prauga.cloud.providers.fetch
import org.prauga.cloud.providers.lenientJson

class OcsAccountClient(
    private val credentials: AccountCredentials,
    private val client: OkHttpClient,
    private val dispatcher: CoroutineDispatcher = Dispatchers.IO,
) : AccountClient {

    override suspend fun profile(): ProviderResult<AccountProfile> =
        call(request("ocs/v2.php/cloud/user").get()) { response ->
            val user = decodeUser(response.body.string())
            if (user == null) ProviderResult.Failed(response.code)
            else ProviderResult.Success(user.toProfile())
        }

    override suspend fun revoke(): ProviderResult<Unit> =
        call(request("ocs/v2.php/core/apppassword").delete()) {
            ProviderResult.Success(Unit)
        }

    private fun request(path: String): Request.Builder =
        Request.Builder()
            .url(
                credentials.server
                    .resolve(path)
                    .newBuilder()
                    .addQueryParameter("format", "json")
                    .build()
            )
            .header("OCS-APIRequest", "true")
            .header("Accept", "application/json")
            .header(
                "Authorization",
                Credentials.basic(credentials.loginName, credentials.secret, Charsets.UTF_8),
            )

    private suspend fun <T> call(
        request: Request.Builder,
        onSuccess: (Response) -> ProviderResult<T>,
    ): ProviderResult<T> =
        try {
            client.newCall(request.build()).fetch(dispatcher) { response ->
                when {
                    response.code == HTTP_UNAUTHORIZED -> ProviderResult.SignedOut
                    response.isSuccessful -> onSuccess(response)
                    else -> ProviderResult.Failed(response.code)
                }
            }
        } catch (_: IOException) {
            ProviderResult.Unreachable
        }

    private fun decodeUser(body: String): OcsUserJson? =
        try {
            lenientJson.decodeFromString<OcsEnvelope<OcsUserJson>>(body).ocs.data
        } catch (_: SerializationException) {
            null
        } catch (_: IllegalArgumentException) {
            null
        }

    private fun OcsUserJson.toProfile(): AccountProfile {
        val limited = quota?.quota?.let { it >= 0 } ?: false
        return AccountProfile(
            displayName = displayname?.takeIf(String::isNotBlank),
            email = email?.takeIf(String::isNotBlank),
            storage =
                StorageUsage(
                    usedBytes = quota?.used ?: 0,
                    totalBytes = quota?.total?.takeIf { limited },
                ),
        )
    }

    private companion object {
        const val HTTP_UNAUTHORIZED = 401
    }
}
