// SPDX-FileCopyrightText: 2026 Saalim Quadri <danascape@gmail.com>
// SPDX-License-Identifier: AGPL-3.0-or-later

package org.prauga.cloud.account

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import org.prauga.cloud.core.data.CloudAccountRepository
import org.prauga.cloud.core.model.SignInOutcome
import org.prauga.cloud.core.model.SignInStart

@HiltViewModel
class SignInViewModel @Inject constructor(private val repository: CloudAccountRepository) :
    ViewModel() {
    private val _state = MutableStateFlow(SignInUiState())
    val state: StateFlow<SignInUiState> = _state.asStateFlow()

    private val effects = Channel<SignInEffect>(Channel.BUFFERED)
    val effect: Flow<SignInEffect> = effects.receiveAsFlow()

    private var loginUrl: String? = null
    private var work: Job? = null

    fun onEvent(event: SignInEvent) {
        when (event) {
            is SignInEvent.AddressChanged ->
                _state.update { it.copy(address = event.address, error = null) }
            is SignInEvent.UseServer -> {
                _state.update { it.copy(address = event.address, error = null) }
                start()
            }
            SignInEvent.Continue -> start()
            SignInEvent.OpenAgain ->
                loginUrl?.let { url -> effects.trySend(SignInEffect.OpenBrowser(url)) }
            SignInEvent.NoBrowser -> cancel(SignInError.NO_BROWSER)
            SignInEvent.Cancel -> cancel(null)
        }
    }

    override fun onCleared() {
        repository.cancelSignIn()
    }

    private fun start() {
        if (_state.value.phase != SignInPhase.ENTERING) return
        _state.update { it.copy(phase = SignInPhase.CHECKING, error = null) }
        work = viewModelScope.launch {
            when (val started = repository.startSignIn(_state.value.address)) {
                is SignInStart.OpenBrowser -> await(started.url)
                SignInStart.InvalidAddress -> stop(SignInError.INVALID_ADDRESS)
                SignInStart.Unreachable -> stop(SignInError.UNREACHABLE)
                SignInStart.InMaintenance -> stop(SignInError.IN_MAINTENANCE)
                SignInStart.NotSupported -> stop(SignInError.NOT_SUPPORTED)
            }
        }
    }

    private suspend fun await(url: String) {
        loginUrl = url
        _state.update { it.copy(phase = SignInPhase.WAITING) }
        effects.send(SignInEffect.OpenBrowser(url))
        when (repository.finishSignIn()) {
            is SignInOutcome.SignedIn -> effects.send(SignInEffect.SignedIn)
            SignInOutcome.Expired -> stop(SignInError.EXPIRED)
            SignInOutcome.Refused -> stop(SignInError.REFUSED)
        }
    }

    private fun cancel(error: SignInError?) {
        work?.cancel()
        stop(error)
    }

    private fun stop(error: SignInError?) {
        work = null
        loginUrl = null
        repository.cancelSignIn()
        _state.update { it.copy(phase = SignInPhase.ENTERING, error = error) }
    }
}
