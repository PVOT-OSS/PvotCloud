// SPDX-FileCopyrightText: 2026 Saalim Quadri <danascape@gmail.com>
// SPDX-License-Identifier: AGPL-3.0-or-later

package org.prauga.cloud.providers.nextcloud

import assertk.assertThat
import assertk.assertions.isEqualTo
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import mockwebserver3.MockResponse
import okhttp3.Credentials
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.prauga.cloud.providers.AccountCredentials
import org.prauga.cloud.providers.AccountProfile
import org.prauga.cloud.providers.ProviderKind
import org.prauga.cloud.providers.ProviderResult
import org.prauga.cloud.providers.StorageItem
import org.prauga.cloud.providers.StorageUsage
import org.prauga.cloud.providers.TlsServer
import org.prauga.cloud.repo.FileType

class OcsAccountClientTest {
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
    fun profile_readsNameEmailAndQuota() = runTest {
        tls.server.enqueue(
            json(
                user(quota = """{"free":1000,"used":250,"total":1250,"relative":20,"quota":1250}""")
            )
        )

        val result = client().profile()

        assertThat(result)
            .isEqualTo(
                ProviderResult.Success(
                    AccountProfile("Jane Doe", "jane@murena.io", StorageUsage(250, 1250))
                )
            )
        val request = tls.server.takeRequest()
        assertThat(request.url.encodedPath).isEqualTo("/ocs/v2.php/cloud/user")
        assertThat(request.headers["OCS-APIRequest"]).isEqualTo("true")
        assertThat(request.headers["Authorization"])
            .isEqualTo(Credentials.basic("jane", "app-secret"))
    }

    @Test
    fun profile_unlimitedQuota_hasNoTotal() = runTest {
        tls.server.enqueue(
            json(user(quota = """{"free":-3,"used":4096,"total":4093,"relative":0,"quota":-3}"""))
        )

        assertThat(client().profile())
            .isEqualTo(
                ProviderResult.Success(
                    AccountProfile("Jane Doe", "jane@murena.io", StorageUsage(4096, null))
                )
            )
    }

    @Test
    fun profile_blankEmail_isNull() = runTest {
        tls.server.enqueue(json(user(email = "", quota = """{"used":1,"total":2,"quota":2}""")))

        assertThat(client().profile())
            .isEqualTo(ProviderResult.Success(AccountProfile("Jane Doe", null, StorageUsage(1, 2))))
    }

    @Test
    fun profile_revokedPassword_isSignedOut() = runTest {
        tls.server.enqueue(MockResponse.Builder().code(401).build())

        assertThat(client().profile()).isEqualTo(ProviderResult.SignedOut)
    }

    @Test
    fun profile_serverError_isFailed() = runTest {
        tls.server.enqueue(MockResponse.Builder().code(503).build())

        assertThat(client().profile()).isEqualTo(ProviderResult.Failed(503))
    }

    @Test
    fun profile_closedServer_isUnreachable() = runTest {
        val testSubject = client()
        tls.close()

        assertThat(testSubject.profile()).isEqualTo(ProviderResult.Unreachable)
    }

    @Test
    fun storageBreakdown_listsTheTopLevelFoldersAndFilesOfTheUser() = runTest {
        tls.server.enqueue(json(user(quota = "{\"used\":300,\"total\":1000,\"quota\":1000}")))
        tls.server.enqueue(MockResponse.Builder().code(207).body(FOLDERS).build())

        val result = client().storageBreakdown()

        assertThat(result)
            .isEqualTo(
                ProviderResult.Success(
                    listOf(
                        StorageItem("My Photos", 200, isFolder = true),
                        StorageItem("notes.txt", 100, isFolder = false),
                    )
                )
            )
        tls.server.takeRequest()
        val listing = tls.server.takeRequest()
        assertThat(listing.method).isEqualTo("PROPFIND")
        assertThat(listing.url.encodedPath).isEqualTo("/remote.php/dav/files/jane@murena.io/")
    }

    @Test
    fun storageBreakdown_revokedPassword_isSignedOut() = runTest {
        tls.server.enqueue(MockResponse.Builder().code(401).build())

        assertThat(client().storageBreakdown()).isEqualTo(ProviderResult.SignedOut)
    }

    @Test
    fun backupBackend_keepsTheRepositoryInTheUsersFiles() = runTest {
        tls.server.enqueue(json(user(quota = "{\"used\":1}")))
        tls.server.enqueue(MockResponse.Builder().code(404).build())

        val backend = (client().backupBackend("Pvot Cloud") as ProviderResult.Success).value

        assertThat(backend.exists(FileType.CONFIG, "config")).isEqualTo(false)
        tls.server.takeRequest()
        assertThat(tls.server.takeRequest().url.encodedPath)
            .isEqualTo("/remote.php/dav/files/jane@murena.io/Pvot%20Cloud/config")
    }

    @Test
    fun revoke_deletesTheAppPassword() = runTest {
        tls.server.enqueue(json("""{"ocs":{"meta":{"status":"ok"},"data":[]}}"""))

        assertThat(client().revoke()).isEqualTo(ProviderResult.Success(Unit))
        val request = tls.server.takeRequest()
        assertThat(request.method).isEqualTo("DELETE")
        assertThat(request.url.encodedPath).isEqualTo("/ocs/v2.php/core/apppassword")
    }

    private fun TestScope.client() =
        OcsAccountClient(
            AccountCredentials(tls.address, ProviderKind.NEXTCLOUD, "jane", "app-secret"),
            tls.client,
            StandardTestDispatcher(testScheduler),
        )

    private fun user(email: String = "jane@murena.io", quota: String) =
        """{"ocs":{"meta":{"status":"ok","statuscode":200},"data":{"id":"jane@murena.io","displayname":"Jane Doe",""" +
            """"email":"$email","quota":$quota}}}"""

    private fun json(body: String) =
        MockResponse.Builder().addHeader("Content-Type", "application/json").body(body).build()

    private companion object {
        val FOLDERS =
            """
            <d:multistatus xmlns:d="DAV:" xmlns:oc="http://owncloud.org/ns">
              <d:response><d:href>/remote.php/dav/files/jane%40murena.io/</d:href><d:propstat>
                <d:prop><d:resourcetype><d:collection/></d:resourcetype><oc:size>300</oc:size></d:prop>
                <d:status>HTTP/1.1 200 OK</d:status></d:propstat></d:response>
              <d:response><d:href>/remote.php/dav/files/jane%40murena.io/My%20Photos/</d:href><d:propstat>
                <d:prop><d:resourcetype><d:collection/></d:resourcetype><oc:size>200</oc:size></d:prop>
                <d:status>HTTP/1.1 200 OK</d:status></d:propstat></d:response>
              <d:response><d:href>/remote.php/dav/files/jane%40murena.io/notes.txt</d:href><d:propstat>
                <d:prop><d:resourcetype/><d:getcontentlength>100</d:getcontentlength></d:prop>
                <d:status>HTTP/1.1 200 OK</d:status></d:propstat></d:response>
            </d:multistatus>
            """
                .trimIndent()
    }
}
