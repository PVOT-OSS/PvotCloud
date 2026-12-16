// SPDX-FileCopyrightText: 2026 Saalim Quadri <danascape@gmail.com>
// SPDX-License-Identifier: AGPL-3.0-or-later

package org.prauga.cloud.account

import app.cash.turbine.test
import assertk.assertThat
import assertk.assertions.isEqualTo
import assertk.assertions.isTrue
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.prauga.cloud.core.data.CloudAccountRepository
import org.prauga.cloud.core.model.CloudAccount
import org.prauga.cloud.core.model.CloudProvider
import org.prauga.cloud.core.model.CloudResult
import org.prauga.cloud.core.model.RefreshOutcome
import org.prauga.cloud.core.model.SignInOutcome
import org.prauga.cloud.core.model.SignInStart
import org.prauga.cloud.core.model.SignOutOutcome

@OptIn(ExperimentalCoroutinesApi::class)
class SignInViewModelTest {

    private class FakeRepository : CloudAccountRepository {
        var start: SignInStart = SignInStart.OpenBrowser(LOGIN_URL)
        val outcome = CompletableDeferred<SignInOutcome>()
        var startedWith: String? = null
        var cancelled = false

        override val accounts: Flow<List<CloudAccount>> = emptyFlow()

        override suspend fun startSignIn(address: String): SignInStart {
            startedWith = address
            return start
        }

        override suspend fun finishSignIn(): SignInOutcome = outcome.await()

        var passwordOutcome: SignInOutcome = SignInOutcome.Refused
        var passwordUsed: Pair<String, String>? = null

        override suspend fun signInWithPassword(
            loginName: String,
            password: String,
        ): SignInOutcome {
            passwordUsed = loginName to password
            return passwordOutcome
        }

        override fun cancelSignIn() {
            cancelled = true
        }

        override suspend fun refresh(accountId: String) = RefreshOutcome.UPDATED

        override suspend fun storageBreakdown(accountId: String) = CloudResult.Failed

        override suspend fun services(accountId: String) = CloudResult.Failed

        override suspend fun setPhotosEnabled(accountId: String, enabled: Boolean) = Unit

        override suspend fun signOut(accountId: String) = SignOutOutcome.REVOKED
    }

    private val repository = FakeRepository()

    @Before
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun continue_withAnEmail_opensTheLoginPageAndWaits() = runTest {
        val testSubject = SignInViewModel(repository)

        testSubject.effect.test {
            enter(testSubject, "squadri@murena.io")

            assertThat(awaitItem()).isEqualTo(SignInEffect.OpenBrowser(LOGIN_URL))
            assertThat(repository.startedWith).isEqualTo("squadri@murena.io")
            assertThat(testSubject.state.value)
                .isEqualTo(
                    SignInUiState(address = "squadri@murena.io", phase = SignInPhase.WAITING)
                )

            repository.outcome.complete(SignInOutcome.SignedIn(ACCOUNT))
            assertThat(awaitItem()).isEqualTo(SignInEffect.SignedIn)
        }
    }

    @Test
    fun openAgain_reopensTheSamePage() = runTest {
        val testSubject = SignInViewModel(repository)

        testSubject.effect.test {
            enter(testSubject, "squadri@murena.io")
            awaitItem()

            testSubject.onEvent(SignInEvent.OpenAgain)

            assertThat(awaitItem()).isEqualTo(SignInEffect.OpenBrowser(LOGIN_URL))
        }
    }

    @Test
    fun unreachableServer_showsTheErrorAndLetsTheUserEditTheAddress() = runTest {
        repository.start = SignInStart.Unreachable
        val testSubject = SignInViewModel(repository)

        testSubject.onEvent(SignInEvent.AddressChanged("cloud.example.org"))
        testSubject.onEvent(SignInEvent.Continue)

        assertThat(testSubject.state.value)
            .isEqualTo(
                SignInUiState("cloud.example.org", SignInPhase.ENTERING, SignInError.UNREACHABLE)
            )
        testSubject.onEvent(SignInEvent.AddressChanged("cloud.example.com"))
        assertThat(testSubject.state.value).isEqualTo(SignInUiState("cloud.example.com"))
    }

    @Test
    fun expiredSignIn_returnsToTheFormWithTheReason() = runTest {
        val testSubject = SignInViewModel(repository)
        enter(testSubject, "squadri@murena.io")

        repository.outcome.complete(SignInOutcome.Expired)

        assertThat(testSubject.state.value)
            .isEqualTo(
                SignInUiState("squadri@murena.io", SignInPhase.ENTERING, SignInError.EXPIRED)
            )
    }

    @Test
    fun noCloudForTheEmail_saysSo() = runTest {
        repository.start = SignInStart.NotFound
        val testSubject = SignInViewModel(repository)

        enter(testSubject, "jane@example.org")

        assertThat(testSubject.state.value)
            .isEqualTo(
                SignInUiState("jane@example.org", SignInPhase.ENTERING, SignInError.NOT_FOUND)
            )
    }

    @Test
    fun serverWithoutASignInPage_asksForAPasswordWithTheEmailAsUserName() = runTest {
        repository.start = SignInStart.NeedsPassword("dav.example.org")
        val testSubject = SignInViewModel(repository)

        enter(testSubject, "jane@example.org")

        assertThat(testSubject.state.value)
            .isEqualTo(
                SignInUiState(
                    "jane@example.org",
                    SignInPhase.PASSWORD,
                    host = "dav.example.org",
                    login = "jane@example.org",
                )
            )
    }

    @Test
    fun wrongPassword_clearsItAndSaysSo() = runTest {
        repository.start = SignInStart.NeedsPassword("dav.example.org")
        val testSubject = SignInViewModel(repository)
        enter(testSubject, "dav.example.org")
        testSubject.onEvent(SignInEvent.LoginChanged("jane"))
        testSubject.onEvent(SignInEvent.PasswordChanged("wrong"))

        testSubject.onEvent(SignInEvent.SignInWithPassword)

        assertThat(repository.passwordUsed).isEqualTo("jane" to "wrong")
        assertThat(testSubject.state.value)
            .isEqualTo(
                SignInUiState(
                    "dav.example.org",
                    SignInPhase.PASSWORD,
                    SignInError.WRONG_PASSWORD,
                    host = "dav.example.org",
                    login = "jane",
                )
            )
    }

    @Test
    fun rightPassword_signsIn() = runTest {
        repository.start = SignInStart.NeedsPassword("dav.example.org")
        repository.passwordOutcome = SignInOutcome.SignedIn(ACCOUNT)
        val testSubject = SignInViewModel(repository)

        testSubject.effect.test {
            enter(testSubject, "dav.example.org")
            testSubject.onEvent(SignInEvent.LoginChanged("jane"))
            testSubject.onEvent(SignInEvent.PasswordChanged("right"))
            testSubject.onEvent(SignInEvent.SignInWithPassword)

            assertThat(awaitItem()).isEqualTo(SignInEffect.SignedIn)
        }
    }

    @Test
    fun cancel_stopsWaitingAndForgetsThePendingSignIn() = runTest {
        val testSubject = SignInViewModel(repository)
        enter(testSubject, "squadri@murena.io")

        testSubject.onEvent(SignInEvent.Cancel)

        assertThat(repository.cancelled).isTrue()
        assertThat(testSubject.state.value).isEqualTo(SignInUiState("squadri@murena.io"))
    }

    private fun enter(testSubject: SignInViewModel, address: String) {
        testSubject.onEvent(SignInEvent.AddressChanged(address))
        testSubject.onEvent(SignInEvent.Continue)
    }

    private companion object {
        const val LOGIN_URL = "https://murena.io/login/v2/flow/abc"
        val ACCOUNT =
            CloudAccount(
                "id",
                CloudProvider.NEXTCLOUD,
                "https://murena.io/",
                "jane",
                null,
                null,
                null,
            )
    }
}
