// SPDX-FileCopyrightText: 2026 Saalim Quadri <danascape@gmail.com>
// SPDX-License-Identifier: AGPL-3.0-or-later

package org.prauga.cloud.providers.notes

import assertk.assertThat
import assertk.assertions.isEqualTo
import assertk.assertions.isInstanceOf
import assertk.assertions.isNull
import assertk.assertions.prop
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import mockwebserver3.MockResponse
import okhttp3.Credentials
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.prauga.cloud.providers.AccountCredentials
import org.prauga.cloud.providers.ProviderKind
import org.prauga.cloud.providers.ProviderResult
import org.prauga.cloud.providers.TlsServer

class NotesClientTest {
    private val tls = TlsServer()

    @Before
    fun setUp() {
        tls.start()
    }

    @After
    fun tearDown() {
        tls.close()
    }

    @Test
    fun list_excludesContentAndDecodesMetadata() = runTest {
        tls.server.enqueue(json("[$NOTE_WITHOUT_CONTENT]"))

        val result = client().list()

        assertThat(result).isEqualTo(ProviderResult.Success(listOf(NOTE.copy(content = null))))
        val request = tls.server.takeRequest()
        assertThat(request.url.encodedPath).isEqualTo(NOTES_PATH)
        assertThat(request.url.queryParameter("exclude")).isEqualTo("content")
        assertThat(request.headers["Authorization"]).isEqualTo(Credentials.basic("jane", "secret"))
    }

    @Test
    fun list_withContent_sendsNoExclude() = runTest {
        tls.server.enqueue(json("[$NOTE_JSON]"))

        assertThat(client().list(withContent = true))
            .isEqualTo(ProviderResult.Success(listOf(NOTE)))
        assertThat(tls.server.takeRequest().url.queryParameter("exclude")).isNull()
    }

    @Test
    fun get_returnsNoteWithContent() = runTest {
        tls.server.enqueue(json(NOTE_JSON))

        assertThat(client().get(7)).isEqualTo(ProviderResult.Success(NOTE))
        assertThat(tls.server.takeRequest().url.encodedPath).isEqualTo("$NOTES_PATH/7")
    }

    @Test
    fun create_postsDraft() = runTest {
        tls.server.enqueue(json(NOTE_JSON))

        assertThat(client().create(DRAFT)).isEqualTo(ProviderResult.Success(NOTE))
        val request = tls.server.takeRequest()
        assertThat(request.method).isEqualTo("POST")
        assertThat(request.body?.utf8())
            .isEqualTo(
                """{"content":"Milk","title":"Shopping","category":"Home","favorite":true}"""
            )
    }

    @Test
    fun update_sendsIfMatchAndReturnsSaved() = runTest {
        tls.server.enqueue(json(NOTE_JSON))

        assertThat(client().update(7, "abc", DRAFT))
            .isEqualTo(ProviderResult.Success(NoteUpdate.Saved(NOTE)))
        val request = tls.server.takeRequest()
        assertThat(request.method).isEqualTo("PUT")
        assertThat(request.headers["If-Match"]).isEqualTo("\"abc\"")
    }

    @Test
    fun update_preconditionFailed_isConflictWithServerNote() = runTest {
        tls.server.enqueue(json(NOTE_JSON, code = 412))

        assertThat(client().update(7, "old", DRAFT))
            .isInstanceOf<ProviderResult.Success<NoteUpdate>>()
            .prop(ProviderResult.Success<NoteUpdate>::value)
            .isEqualTo(NoteUpdate.Conflict(NOTE))
    }

    @Test
    fun delete_sendsDelete() = runTest {
        tls.server.enqueue(MockResponse.Builder().code(200).build())

        assertThat(client().delete(7)).isEqualTo(ProviderResult.Success(Unit))
        assertThat(tls.server.takeRequest().method).isEqualTo("DELETE")
    }

    @Test
    fun unauthorized_isSignedOut() = runTest {
        tls.server.enqueue(MockResponse.Builder().code(401).build())

        assertThat(client().get(7)).isEqualTo(ProviderResult.SignedOut)
    }

    @Test
    fun notFound_isFailed() = runTest {
        tls.server.enqueue(MockResponse.Builder().code(404).build())

        assertThat(client().delete(7)).isEqualTo(ProviderResult.Failed(404))
    }

    @Test
    fun malformedBody_isFailed() = runTest {
        tls.server.enqueue(json("not json"))

        assertThat(client().get(7)).isEqualTo(ProviderResult.Failed(200))
    }

    private fun TestScope.client() =
        NotesClient(
            AccountCredentials(tls.address, ProviderKind.NEXTCLOUD, "jane", "secret"),
            tls.client,
            StandardTestDispatcher(testScheduler),
        )

    private fun json(body: String, code: Int = 200) =
        MockResponse.Builder()
            .code(code)
            .addHeader("Content-Type", "application/json")
            .body(body)
            .build()

    private companion object {
        const val NOTES_PATH = "/index.php/apps/notes/api/v1/notes"
        const val NOTE_WITHOUT_CONTENT =
            """{"id":7,"etag":"abc","readonly":false,"modified":1700000000,""" +
                """"title":"Shopping","category":"Home","favorite":true,"error":false}"""
        const val NOTE_JSON =
            """{"id":7,"etag":"abc","readonly":false,"modified":1700000000,"content":"Milk",""" +
                """"title":"Shopping","category":"Home","favorite":true}"""
        val NOTE =
            Note(
                id = 7,
                etag = "abc",
                title = "Shopping",
                category = "Home",
                favorite = true,
                modified = 1_700_000_000,
                content = "Milk",
            )
        val DRAFT =
            NoteDraft(content = "Milk", title = "Shopping", category = "Home", favorite = true)
    }
}
