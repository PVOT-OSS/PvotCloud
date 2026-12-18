// SPDX-FileCopyrightText: 2026 Saalim Quadri <danascape@gmail.com>
// SPDX-License-Identifier: AGPL-3.0-or-later

package org.prauga.cloud.providers.notes

import java.io.IOException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.serialization.SerializationException
import okhttp3.Credentials
import okhttp3.HttpUrl
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import org.prauga.cloud.providers.AccountCredentials
import org.prauga.cloud.providers.ProviderResult
import org.prauga.cloud.providers.fetch
import org.prauga.cloud.providers.lenientJson
import org.prauga.cloud.providers.map

class NotesClient(
    credentials: AccountCredentials,
    private val client: OkHttpClient,
    private val dispatcher: CoroutineDispatcher = Dispatchers.IO,
) {
    private val authorization =
        Credentials.basic(credentials.loginName, credentials.secret, Charsets.UTF_8)

    private val notes: HttpUrl = credentials.server.resolve(NOTES_PATH)

    suspend fun list(withContent: Boolean = false): ProviderResult<List<Note>> {
        val url =
            notes.newBuilder().apply { if (!withContent) addQueryParameter("exclude", "content") }
        return call(request(url.build()).get()) { response ->
            decode { lenientJson.decodeFromString<List<Note>>(response.body.string()) }
        }
    }

    suspend fun get(id: Long): ProviderResult<Note> =
        call(request(note(id)).get()) { response -> decodeNote(response) }

    suspend fun create(draft: NoteDraft): ProviderResult<Note> =
        call(request(notes).post(draft.toBody())) { response -> decodeNote(response) }

    suspend fun update(id: Long, etag: String, draft: NoteDraft): ProviderResult<NoteUpdate> =
        call(
            request(note(id)).put(draft.toBody()).header("If-Match", quoted(etag)),
            onConflict = { response -> decodeNote(response).map(NoteUpdate::Conflict) },
        ) { response ->
            decodeNote(response).map(NoteUpdate::Saved)
        }

    suspend fun delete(id: Long): ProviderResult<Unit> =
        call(request(note(id)).delete()) { ProviderResult.Success(Unit) }

    private fun note(id: Long): HttpUrl = notes.newBuilder().addPathSegment(id.toString()).build()

    private fun request(url: HttpUrl): Request.Builder =
        Request.Builder()
            .url(url)
            .header("Accept", "application/json")
            .header("Authorization", authorization)

    private fun NoteDraft.toBody() =
        lenientJson.encodeToString(NoteDraft.serializer(), this).toRequestBody(JSON)

    private fun decodeNote(response: Response): ProviderResult<Note> = decode {
        lenientJson.decodeFromString<Note>(response.body.string())
    }

    private inline fun <T> decode(read: () -> T): ProviderResult<T> =
        try {
            ProviderResult.Success(read())
        } catch (_: SerializationException) {
            ProviderResult.Failed(HTTP_OK)
        } catch (_: IllegalArgumentException) {
            ProviderResult.Failed(HTTP_OK)
        }

    private suspend fun <T> call(
        request: Request.Builder,
        onConflict: ((Response) -> ProviderResult<T>)? = null,
        onSuccess: (Response) -> ProviderResult<T>,
    ): ProviderResult<T> =
        try {
            client.newCall(request.build()).fetch(dispatcher) { response ->
                when {
                    response.code == HTTP_UNAUTHORIZED -> ProviderResult.SignedOut
                    response.code == HTTP_PRECONDITION_FAILED && onConflict != null ->
                        onConflict(response)
                    response.isSuccessful -> onSuccess(response)
                    else -> ProviderResult.Failed(response.code)
                }
            }
        } catch (_: IOException) {
            ProviderResult.Unreachable
        }

    private companion object {
        const val NOTES_PATH = "index.php/apps/notes/api/v1/notes"
        const val HTTP_OK = 200
        const val HTTP_UNAUTHORIZED = 401
        const val HTTP_PRECONDITION_FAILED = 412
        val JSON = "application/json; charset=utf-8".toMediaType()

        fun quoted(etag: String): String =
            if (etag.startsWith("\"") || etag.startsWith("W/")) etag else "\"$etag\""
    }
}
