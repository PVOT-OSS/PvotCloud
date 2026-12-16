// SPDX-FileCopyrightText: 2026 Saalim Quadri <danascape@gmail.com>
// SPDX-License-Identifier: AGPL-3.0-or-later

package org.prauga.cloud.providers.nextcloud

import java.io.IOException
import kotlin.time.Duration
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.serialization.SerializationException
import okhttp3.FormBody
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import org.prauga.cloud.providers.AccountCredentials
import org.prauga.cloud.providers.ProviderKind
import org.prauga.cloud.providers.ServerAddress
import org.prauga.cloud.providers.fetch
import org.prauga.cloud.providers.lenientJson

class NextcloudLoginFlow(
    private val client: OkHttpClient,
    private val dispatcher: CoroutineDispatcher = Dispatchers.IO,
    private val pollInterval: Duration = 2.seconds,
    private val timeout: Duration = 20.minutes,
) {
    suspend fun start(server: ServerAddress): LoginFlowStart {
        val request =
            Request.Builder()
                .url(server.resolve("index.php/login/v2"))
                .post(FormBody.Builder().build())
                .build()
        return try {
            client.newCall(request).fetch(dispatcher) { response ->
                if (response.isSuccessful) session(server, response.body.string())
                else LoginFlowStart.NotSupported
            }
        } catch (_: IOException) {
            LoginFlowStart.Unreachable
        }
    }

    suspend fun await(session: LoginFlowSession): LoginFlowResult {
        var waited = Duration.ZERO
        while (waited < timeout) {
            when (val result = poll(session)) {
                PollOutcome.Pending -> Unit
                is PollOutcome.Done -> return result.result
            }
            delay(pollInterval)
            waited += pollInterval
        }
        return LoginFlowResult.Expired
    }

    private suspend fun poll(session: LoginFlowSession): PollOutcome {
        val request =
            Request.Builder()
                .url(session.pollUrl)
                .post(FormBody.Builder().add("token", session.token).build())
                .build()
        return try {
            client.newCall(request).fetch(dispatcher) { response ->
                when {
                    response.code == HTTP_NOT_FOUND -> PollOutcome.Pending
                    response.isSuccessful -> PollOutcome.Done(grant(response.body.string()))
                    else -> PollOutcome.Pending
                }
            }
        } catch (_: IOException) {
            PollOutcome.Pending
        }
    }

    private fun session(server: ServerAddress, body: String): LoginFlowStart {
        val json = decode<LoginFlowStartJson>(body) ?: return LoginFlowStart.NotSupported
        val login = json.login.httpsUrl()
        val poll = json.poll.endpoint.httpsUrl()
        return if (login == null || poll == null || json.poll.token.isEmpty()) {
            LoginFlowStart.NotSupported
        } else {
            LoginFlowStart.Started(LoginFlowSession(server, login, poll, json.poll.token))
        }
    }

    private fun grant(body: String): LoginFlowResult {
        val json =
            decode<LoginFlowGrantJson>(body)?.takeIf {
                it.loginName.isNotEmpty() && it.appPassword.isNotEmpty()
            }
        val server = json?.server?.let(ServerAddress::parse)
        return if (json == null || server == null) {
            LoginFlowResult.Refused
        } else {
            LoginFlowResult.Granted(
                AccountCredentials(server, ProviderKind.NEXTCLOUD, json.loginName, json.appPassword)
            )
        }
    }

    private inline fun <reified T> decode(body: String): T? =
        try {
            lenientJson.decodeFromString<T>(body)
        } catch (_: SerializationException) {
            null
        } catch (_: IllegalArgumentException) {
            null
        }

    private fun String.httpsUrl(): HttpUrl? = toHttpUrlOrNull()?.takeIf { it.isHttps }

    private sealed interface PollOutcome {
        data object Pending : PollOutcome

        data class Done(val result: LoginFlowResult) : PollOutcome
    }

    private companion object {
        const val HTTP_NOT_FOUND = 404
    }
}
