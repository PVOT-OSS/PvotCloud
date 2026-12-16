// SPDX-FileCopyrightText: 2026 Saalim Quadri <danascape@gmail.com>
// SPDX-License-Identifier: AGPL-3.0-or-later

package org.prauga.cloud.account

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import org.prauga.cloud.core.data.CloudAccountRepository
import org.prauga.cloud.core.data.PhotoSyncScheduler
import org.prauga.cloud.core.model.CloudServiceSummary
import org.prauga.cloud.core.model.SignOutOutcome
import org.prauga.cloud.core.model.StorageEntry

@HiltViewModel(assistedFactory = AccountViewModel.Factory::class)
class AccountViewModel
@AssistedInject
constructor(
    @Assisted private val accountId: String,
    private val repository: CloudAccountRepository,
    private val photoSync: PhotoSyncScheduler,
) : ViewModel() {
    private val breakdown = MutableStateFlow<Loadable<List<StorageEntry>>>(Loadable.Loading)
    private val services = MutableStateFlow<Loadable<List<CloudServiceSummary>>>(Loadable.Loading)
    private val signingOut = MutableStateFlow(false)

    val state: StateFlow<AccountUiState> =
        combine(repository.accounts, breakdown, services, signingOut) {
                accounts,
                breakdown,
                services,
                signingOut ->
                AccountUiState(
                    accounts.firstOrNull { it.id == accountId },
                    breakdown,
                    services,
                    signingOut,
                )
            }
            .stateIn(
                viewModelScope,
                SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
                AccountUiState(),
            )

    private val effects = Channel<AccountEffect>(Channel.BUFFERED)
    val effect: Flow<AccountEffect> = effects.receiveAsFlow()

    init {
        load()
    }

    fun onEvent(event: AccountEvent) {
        when (event) {
            AccountEvent.Retry -> load()
            AccountEvent.SignOut -> signOut()
            is AccountEvent.SetPhotos -> setPhotos(event.enabled)
        }
    }

    private fun load() {
        breakdown.value = Loadable.Loading
        services.value = Loadable.Loading
        viewModelScope.launch {
            repository.refresh(accountId)
            launch { services.value = repository.services(accountId).toLoadable() }
            breakdown.value = repository.storageBreakdown(accountId).toLoadable()
        }
    }

    private fun setPhotos(enabled: Boolean) {
        viewModelScope.launch {
            repository.setPhotosEnabled(accountId, enabled)
            if (enabled) photoSync.syncNow()
        }
    }

    private fun signOut() {
        if (signingOut.value) return
        signingOut.update { true }
        viewModelScope.launch {
            val outcome = repository.signOut(accountId)
            effects.send(AccountEffect.SignedOut(revoked = outcome == SignOutOutcome.REVOKED))
        }
    }

    @AssistedFactory
    interface Factory {
        fun create(accountId: String): AccountViewModel
    }

    private companion object {
        const val STOP_TIMEOUT_MS = 5_000L
    }
}
