// SPDX-FileCopyrightText: 2026 Saalim Quadri <danascape@gmail.com>
// SPDX-License-Identifier: AGPL-3.0-or-later

package org.prauga.cloud.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.prauga.pvot.coreui.UiState
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import org.prauga.cloud.core.data.BackupScheduler
import org.prauga.cloud.core.data.BackupStatusRepository
import org.prauga.cloud.core.data.BackupVerification
import org.prauga.cloud.core.data.CloudAccountRepository
import org.prauga.cloud.core.keys.RecoveryPhraseStore
import org.prauga.cloud.core.model.RefreshOutcome

@HiltViewModel
class HomeViewModel
@Inject
constructor(
    private val repository: BackupStatusRepository,
    private val scheduler: BackupScheduler,
    private val accounts: CloudAccountRepository,
    private val verification: BackupVerification,
    private val phraseStore: RecoveryPhraseStore,
) : ViewModel() {
    private val phrase = MutableStateFlow<List<String>?>(null)

    /** The recovery phrase, only while the user has asked to see it. */
    val revealedPhrase: StateFlow<List<String>?> = phrase.asStateFlow()

    private val verify = MutableStateFlow(VerifyState())
    private val attempt = MutableStateFlow(0)
    private val needsSignIn = MutableStateFlow(emptySet<String>())

    @OptIn(ExperimentalCoroutinesApi::class)
    val state: StateFlow<UiState<HomeData>> =
        attempt
            .flatMapLatest {
                combine(
                        repository.overview,
                        scheduler.running,
                        accounts.accounts,
                        needsSignIn,
                        verify,
                    ) { overview, running, signedIn, signedOut, verifying ->
                        HomeData(
                            overview,
                            running,
                            signedIn.map { AccountSummary(it, it.id in signedOut) },
                            verifying,
                        )
                    }
                    .map<HomeData, UiState<HomeData>> { UiState.Success(it) }
                    .catch { emit(UiState.Error(it.message.orEmpty(), it)) }
            }
            .stateIn(
                viewModelScope,
                SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
                UiState.Loading,
            )

    fun onEvent(event: HomeEvent) {
        when (event) {
            HomeEvent.Retry -> attempt.value++
            HomeEvent.BackUpNow ->
                scheduler.backUpNow(
                    needsNetwork =
                        (state.value as? UiState.Success)?.data?.overview?.location?.onNetwork ==
                            true
                )
            HomeEvent.RefreshAccounts -> refreshAccounts()
            HomeEvent.Verify -> verify()
            is HomeEvent.AddFolder -> viewModelScope.launch { repository.addFolder(event.treeUri) }
            is HomeEvent.RemoveFolder ->
                viewModelScope.launch { repository.removeFolder(event.uri) }
            HomeEvent.RevealPhrase -> viewModelScope.launch { phrase.value = phraseStore.load() }
            HomeEvent.HidePhrase -> phrase.value = null
            is HomeEvent.SetSchedule ->
                viewModelScope.launch { repository.setSchedule(event.schedule) }
            is HomeEvent.SetIncluded ->
                viewModelScope.launch { repository.setIncluded(event.category, event.included) }
        }
    }

    private fun verify() {
        if (verify.value.running) return
        verify.value = VerifyState(running = true)
        viewModelScope.launch { verify.value = VerifyState(outcome = verification.verify()) }
    }

    private fun refreshAccounts() {
        viewModelScope.launch {
            accounts.accounts.first().forEach { account ->
                val outcome = accounts.refresh(account.id)
                needsSignIn.update {
                    if (outcome == RefreshOutcome.SIGNED_OUT) it + account.id else it - account.id
                }
            }
        }
    }

    private companion object {
        const val STOP_TIMEOUT_MS = 5_000L
    }
}
