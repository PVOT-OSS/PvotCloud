// SPDX-FileCopyrightText: 2026 Saalim Quadri <danascape@gmail.com>
// SPDX-License-Identifier: AGPL-3.0-or-later

package org.prauga.cloud.restore

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import org.prauga.cloud.core.data.RestoreRepository
import org.prauga.cloud.core.model.RestoreOpen

@HiltViewModel
class RestoreViewModel @Inject constructor(private val repository: RestoreRepository) :
    ViewModel() {
    private val mutableState = MutableStateFlow(RestoreUiState())
    val state: StateFlow<RestoreUiState> = mutableState.asStateFlow()
    private val effects = Channel<RestoreEffect>(Channel.BUFFERED)
    val effect: Flow<RestoreEffect> = effects.receiveAsFlow()

    init {
        open()
    }

    fun onEvent(event: RestoreEvent) {
        when (event) {
            RestoreEvent.Retry -> open()
            is RestoreEvent.OpenSnapshot -> openSnapshot(event.id)
            is RestoreEvent.OpenFolder -> browse(event.path)
            RestoreEvent.Back -> back()
            is RestoreEvent.Toggle ->
                mutableState.update {
                    it.copy(
                        selected =
                            if (event.path in it.selected) it.selected - event.path
                            else it.selected + event.path
                    )
                }
            is RestoreEvent.RestoreTo -> restoreTo(event.treeUri, mutableState.value.selected)
            is RestoreEvent.RestoreAllTo -> restoreTo(event.treeUri, everyFile())
            is RestoreEvent.Import -> import(event.path)
            RestoreEvent.DismissSummary ->
                mutableState.update { it.copy(summary = null, selected = emptySet()) }
        }
    }

    override fun onCleared() {
        repository.close()
    }

    private fun open() {
        mutableState.value = RestoreUiState()
        viewModelScope.launch {
            val opened = repository.open()
            mutableState.value =
                if (opened == RestoreOpen.OPENED) {
                    RestoreUiState(loading = false, snapshots = repository.snapshots())
                } else {
                    RestoreUiState(loading = false, failure = opened)
                }
        }
    }

    private fun openSnapshot(id: String) {
        val snapshot = mutableState.value.snapshots.firstOrNull { it.id == id } ?: return
        mutableState.update { it.copy(snapshot = snapshot, selected = emptySet()) }
        browse("")
        viewModelScope.launch {
            val importable =
                PERSONAL.flatMap { folder -> repository.children(id, folder) }
                    .filter { !it.isDirectory }
            val apps = repository.hasAppData(id)
            mutableState.update { it.copy(importable = importable, hasAppData = apps) }
        }
    }

    private fun everyFile(): Set<String> =
        mutableState.value.items.map { it.path }.filterNot { it in PERSONAL }.toSet()

    private fun browse(path: String) {
        val snapshot = mutableState.value.snapshot ?: return
        mutableState.update { it.copy(loading = true, path = path) }
        viewModelScope.launch {
            val items = repository.children(snapshot.id, path)
            mutableState.update { it.copy(loading = false, items = items) }
        }
    }

    private fun import(path: String) {
        val snapshot = mutableState.value.snapshot ?: return
        viewModelScope.launch {
            val file = repository.extract(snapshot.id, path)
            effects.send(if (file == null) RestoreEffect.ImportFailed else RestoreEffect.Open(file))
        }
    }

    private fun back() {
        val current = mutableState.value
        when {
            current.restoring || current.snapshot == null -> Unit
            current.path.isEmpty() ->
                mutableState.update { it.copy(snapshot = null, items = emptyList()) }
            else -> browse(current.path.substringBeforeLast('/', ""))
        }
    }

    private fun restoreTo(treeUri: String, paths: Set<String>) {
        val current = mutableState.value
        val snapshot = current.snapshot ?: return
        if (paths.isEmpty() || current.restoring) return
        mutableState.update { it.copy(restoring = true, restored = 0) }
        viewModelScope.launch {
            val summary =
                repository.restore(snapshot.id, paths, treeUri) { restored ->
                    mutableState.update { it.copy(restored = restored) }
                }
            mutableState.update { it.copy(restoring = false, summary = summary) }
        }
    }

    private companion object {
        /** Folders whose files are imported by other apps rather than copied. */
        val PERSONAL = listOf("contacts", "calendars")
    }
}
