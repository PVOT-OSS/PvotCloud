// SPDX-FileCopyrightText: 2026 Saalim Quadri <danascape@gmail.com>
// SPDX-License-Identifier: AGPL-3.0-or-later

package org.prauga.cloud.providers

import java.io.IOException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.runInterruptible
import kotlinx.serialization.json.Json
import okhttp3.Call
import okhttp3.Response

internal val lenientJson = Json {
    ignoreUnknownKeys = true
    isLenient = true
}

internal suspend fun <T> Call.fetch(dispatcher: CoroutineDispatcher, read: (Response) -> T): T =
    try {
        runInterruptible(dispatcher) { execute().use(read) }
    } catch (e: IOException) {
        currentCoroutineContext().ensureActive()
        throw e
    }
