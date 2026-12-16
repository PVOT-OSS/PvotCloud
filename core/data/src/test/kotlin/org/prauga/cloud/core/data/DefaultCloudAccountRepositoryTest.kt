// SPDX-FileCopyrightText: 2026 Saalim Quadri <danascape@gmail.com>
// SPDX-License-Identifier: AGPL-3.0-or-later

package org.prauga.cloud.core.data

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import assertk.assertThat
import assertk.assertions.containsExactly
import assertk.assertions.isEmpty
import assertk.assertions.isEqualTo
import assertk.assertions.isInstanceOf
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import mockwebserver3.MockResponse
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.prauga.cloud.core.datastore.CloudAccountsDataSource
import org.prauga.cloud.core.model.CloudAccount
import org.prauga.cloud.core.model.CloudProvider
import org.prauga.cloud.core.model.CloudResult
import org.prauga.cloud.core.model.CloudStorage
import org.prauga.cloud.core.model.RefreshOutcome
import org.prauga.cloud.core.model.SignInOutcome
import org.prauga.cloud.core.model.SignInStart
import org.prauga.cloud.core.model.SignOutOutcome
import org.prauga.cloud.core.model.StorageEntry
import org.prauga.cloud.providers.ServerDiscovery
import org.prauga.cloud.providers.ServerProbe
import org.prauga.cloud.providers.TlsServer
import org.prauga.cloud.providers.nextcloud.NextcloudLoginFlow

@OptIn(ExperimentalCoroutinesApi::class)
class DefaultCloudAccountRepositoryTest {
    @get:Rule val folder = TemporaryFolder()

    private val tls = TlsServer()
    private val secrets = FakeAccountSecretStore()

    @Before
    fun setUp() {
        tls.start()
    }

    @After
    fun tearDown() {
        tls.close()
    }

    @Test
    fun startSignIn_notAnAddress_isInvalid() =
        runTest(UnconfinedTestDispatcher()) {
            assertThat(testSubject().startSignIn("http://plain.example"))
                .isEqualTo(SignInStart.InvalidAddress)
        }

    @Test
    fun startSignIn_nextcloud_opensTheLoginPage() =
        runTest(UnconfinedTestDispatcher()) {
            tls.server.enqueue(json(STATUS))
            tls.server.enqueue(json(start()))

            assertThat(testSubject().startSignIn(tls.address.toString()))
                .isEqualTo(SignInStart.OpenBrowser(tls.url("/login/v2/flow/abc")))
        }

    @Test
    fun startSignIn_plainWebDav_asksForAPassword() =
        runTest(UnconfinedTestDispatcher()) {
            tls.server.enqueue(MockResponse.Builder().code(404).build())

            assertThat(testSubject().startSignIn(tls.address.toString()))
                .isEqualTo(SignInStart.NeedsPassword(tls.server.hostName))
        }

    @Test
    fun signInWithPassword_onWebDav_savesTheAccountAndItsStorage() =
        runTest(UnconfinedTestDispatcher()) {
            val testSubject = testSubject()
            tls.server.enqueue(MockResponse.Builder().code(404).build())
            testSubject.startSignIn(tls.address.toString())
            repeat(2) { tls.server.enqueue(MockResponse.Builder().code(207).body(QUOTA).build()) }

            val outcome = testSubject.signInWithPassword(" john ", "hunter2")

            val account = testSubject.accounts.first().single()
            assertThat(outcome).isEqualTo(SignInOutcome.SignedIn(account))
            assertThat(account)
                .isEqualTo(
                    CloudAccount(
                        account.id,
                        CloudProvider.WEBDAV,
                        tls.address.toString(),
                        "john",
                        null,
                        null,
                        CloudStorage(300, 1000, NOW),
                    )
                )
            assertThat(secrets.secrets).isEqualTo(mapOf(account.id to "hunter2"))
        }

    @Test
    fun signInWithPassword_wrongPassword_isRefusedAndSavesNothing() =
        runTest(UnconfinedTestDispatcher()) {
            val testSubject = testSubject()
            tls.server.enqueue(MockResponse.Builder().code(404).build())
            testSubject.startSignIn(tls.address.toString())
            tls.server.enqueue(MockResponse.Builder().code(401).build())

            assertThat(testSubject.signInWithPassword("john", "wrong"))
                .isEqualTo(SignInOutcome.Refused)
            assertThat(testSubject.accounts.first()).isEmpty()
            assertThat(secrets.secrets).isEqualTo(emptyMap())
        }

    @Test
    fun finishSignIn_savesTheAccountItsSecretAndItsStorage() =
        runTest(UnconfinedTestDispatcher()) {
            val testSubject = testSubject()
            signIn(testSubject)

            val accounts = testSubject.accounts.first()

            assertThat(accounts).containsExactly(account(accounts.single().id))
            assertThat(secrets.secrets).isEqualTo(mapOf(accounts.single().id to "app-secret"))
        }

    @Test
    fun finishSignIn_sameUserAgain_replacesTheSecretAndRevokesTheOldOne() =
        runTest(UnconfinedTestDispatcher()) {
            val testSubject = testSubject()
            signIn(testSubject)
            val id = testSubject.accounts.first().single().id

            signIn(testSubject, password = "new-secret", expectRevoke = true)

            assertThat(testSubject.accounts.first()).containsExactly(account(id))
            assertThat(secrets.secrets).isEqualTo(mapOf(id to "new-secret"))
        }

    @Test
    fun refresh_revokedPassword_isSignedOut() =
        runTest(UnconfinedTestDispatcher()) {
            val testSubject = testSubject()
            signIn(testSubject)
            tls.server.enqueue(MockResponse.Builder().code(401).build())

            assertThat(testSubject.refresh(testSubject.accounts.first().single().id))
                .isEqualTo(RefreshOutcome.SIGNED_OUT)
        }

    @Test
    fun storageBreakdown_listsTheLargestFirst() =
        runTest(UnconfinedTestDispatcher()) {
            val testSubject = testSubject()
            signIn(testSubject)
            tls.server.enqueue(json(USER))
            tls.server.enqueue(MockResponse.Builder().code(207).body(FOLDERS).build())

            assertThat(testSubject.storageBreakdown(testSubject.accounts.first().single().id))
                .isEqualTo(
                    CloudResult.Loaded(
                        listOf(
                            StorageEntry("Photos", 200, isFolder = true),
                            StorageEntry("a.txt", 50, isFolder = false),
                        )
                    )
                )
        }

    @Test
    fun storageBreakdown_unknownAccount_isSignedOut() =
        runTest(UnconfinedTestDispatcher()) {
            assertThat(testSubject().storageBreakdown("missing")).isEqualTo(CloudResult.SignedOut)
        }

    @Test
    fun signOut_revokesAndForgetsTheAccount() =
        runTest(UnconfinedTestDispatcher()) {
            val testSubject = testSubject()
            signIn(testSubject)
            tls.server.enqueue(json("""{"ocs":{"data":[]}}"""))

            val outcome = testSubject.signOut(testSubject.accounts.first().single().id)

            assertThat(outcome).isEqualTo(SignOutOutcome.REVOKED)
            assertThat(tls.server.takeRequest().method).isEqualTo("DELETE")
            assertThat(testSubject.accounts.first()).isEmpty()
            assertThat(secrets.secrets).isEqualTo(emptyMap())
        }

    @Test
    fun signOut_serverDown_stillForgetsTheAccount() =
        runTest(UnconfinedTestDispatcher()) {
            val testSubject = testSubject()
            signIn(testSubject)
            tls.server.enqueue(MockResponse.Builder().code(503).build())

            assertThat(testSubject.signOut(testSubject.accounts.first().single().id))
                .isEqualTo(SignOutOutcome.NOT_REVOKED)
            assertThat(testSubject.accounts.first()).isEmpty()
        }

    private suspend fun signIn(
        testSubject: DefaultCloudAccountRepository,
        password: String = "app-secret",
        expectRevoke: Boolean = false,
    ) {
        tls.server.enqueue(json(STATUS))
        tls.server.enqueue(json(start()))
        tls.server.enqueue(json(grant(password)))
        if (expectRevoke) tls.server.enqueue(json("""{"ocs":{"data":[]}}"""))
        tls.server.enqueue(json(USER))
        testSubject.startSignIn(tls.address.toString())
        assertThat(testSubject.finishSignIn()).isInstanceOf<SignInOutcome.SignedIn>()
        repeat(tls.server.requestCount - consumed) { tls.server.takeRequest() }
        consumed = tls.server.requestCount
    }

    private var consumed = 0

    private fun TestScope.testSubject(): DefaultCloudAccountRepository {
        val io = StandardTestDispatcher(testScheduler)
        val source =
            CloudAccountsDataSource(
                PreferenceDataStoreFactory.create(scope = backgroundScope) {
                    folder.root.resolve("accounts.preferences_pb")
                }
            )
        val factory = AccountClientFactory(tls.client)
        return DefaultCloudAccountRepository(
            source,
            secrets,
            PendingSignIn(
                ServerDiscovery(tls.client, ServerProbe(tls.client, io), io, emptyMap()),
                NextcloudLoginFlow(tls.client, io, pollInterval = 1.seconds),
            ),
            factory,
            AccountClients(source, secrets, factory),
            Clock.fixed(NOW, ZoneOffset.UTC),
        )
    }

    private fun account(id: String) =
        CloudAccount(
            id = id,
            provider = CloudProvider.NEXTCLOUD,
            server = tls.address.toString(),
            loginName = "jane",
            displayName = "Jane Doe",
            email = "jane@murena.io",
            storage = CloudStorage(250, 1250, NOW),
        )

    private fun start() =
        """{"poll":{"token":"t","endpoint":"${tls.url("/login/v2/poll")}"},"login":"${tls.url("/login/v2/flow/abc")}"}"""

    private fun grant(password: String) =
        """{"server":"${tls.address}","loginName":"jane","appPassword":"$password"}"""

    private fun json(body: String) =
        MockResponse.Builder().addHeader("Content-Type", "application/json").body(body).build()

    private companion object {
        val NOW: Instant = Instant.ofEpochSecond(1_800_000_000)
        const val STATUS =
            """{"installed":true,"maintenance":false,"versionstring":"31.0.9","extendedSupport":false}"""
        val FOLDERS =
            """
            <d:multistatus xmlns:d="DAV:" xmlns:oc="http://owncloud.org/ns">
              <d:response><d:href>/remote.php/dav/files/jane/</d:href><d:propstat><d:prop>
                <d:resourcetype><d:collection/></d:resourcetype><oc:size>250</oc:size></d:prop>
                <d:status>HTTP/1.1 200 OK</d:status></d:propstat></d:response>
              <d:response><d:href>/remote.php/dav/files/jane/a.txt</d:href><d:propstat><d:prop>
                <d:resourcetype/><d:getcontentlength>50</d:getcontentlength></d:prop>
                <d:status>HTTP/1.1 200 OK</d:status></d:propstat></d:response>
              <d:response><d:href>/remote.php/dav/files/jane/Photos/</d:href><d:propstat><d:prop>
                <d:resourcetype><d:collection/></d:resourcetype><oc:size>200</oc:size></d:prop>
                <d:status>HTTP/1.1 200 OK</d:status></d:propstat></d:response>
            </d:multistatus>
            """
                .trimIndent()
        const val QUOTA =
            """<d:multistatus xmlns:d="DAV:"><d:response><d:href>/</d:href><d:propstat><d:prop>""" +
                """<d:quota-used-bytes>300</d:quota-used-bytes><d:quota-available-bytes>700</d:quota-available-bytes>""" +
                """</d:prop><d:status>HTTP/1.1 200 OK</d:status></d:propstat></d:response></d:multistatus>"""
        const val USER =
            """{"ocs":{"data":{"id":"jane","displayname":"Jane Doe","email":"jane@murena.io",""" +
                """"quota":{"free":1000,"used":250,"total":1250,"relative":20,"quota":1250}}}}"""
    }
}
