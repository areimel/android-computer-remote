package com.areimel.couchremote.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.areimel.couchremote.AppContainer
import com.areimel.couchremote.CouchRemoteApp
import com.areimel.couchremote.connection.Computer
import com.areimel.couchremote.connection.LinkState
import com.areimel.couchremote.remote.ActionMap
import com.areimel.couchremote.remote.RemoteAction
import com.areimel.couchremote.skin.RemoteSkin
import com.areimel.couchremote.skin.SkinRegistry
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class AppViewModel(private val container: AppContainer) : ViewModel() {
    private val settings = container.settings
    private val controller = container.controller

    val linkState: StateFlow<LinkState> = controller.state
    val isDemo = controller.isDemo
    val demoSent = controller.demoSent

    val computers: StateFlow<List<Computer>> =
        settings.computers.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val skin: StateFlow<RemoteSkin> = settings.skinId
        .map(SkinRegistry::byId)
        .stateIn(viewModelScope, SharingStarted.Eagerly, SkinRegistry.default)

    // The controller outlives the activity, so a session may already be running.
    private val _showRemote = MutableStateFlow(controller.state.value !is LinkState.Disconnected)

    /** Whether the remote screen (rather than the connect screen) is showing. */
    val showRemote: StateFlow<Boolean> = _showRemote.asStateFlow()

    private val _restoring = MutableStateFlow(true)

    /** True until saved settings are read, so the connect screen does not flash on launch. */
    val restoring: StateFlow<Boolean> = _restoring.asStateFlow()

    init {
        viewModelScope.launch {
            // Only emissions move us off the remote, so a stale failure can't undo a new connect.
            controller.state.collect { if (returnsToConnectScreen(it)) _showRemote.value = false }
        }
        viewModelScope.launch {
            if (controller.state.value is LinkState.Disconnected) connectToLastComputer()
            _restoring.value = false
        }
    }

    private suspend fun connectToLastComputer() {
        val id = settings.lastComputerId.first() ?: return
        val computer = settings.computers.first().firstOrNull { it.id == id } ?: return
        if (!_showRemote.value) connect(computer)
    }

    fun connect(computer: Computer) {
        _showRemote.value = true
        controller.connect(computer)
        persist { settings.setLastComputer(computer.id) }
    }

    fun connectDemo() {
        _showRemote.value = true
        controller.connectDemo()
    }

    /** User-initiated, so the app will not reconnect by itself on the next launch. */
    fun disconnect() {
        val wasDemo = isDemo.value
        _showRemote.value = false
        controller.disconnect()
        // Leaving the demo says nothing about the user's real PC.
        if (!wasDemo) persist { settings.setLastComputer(null) }
    }

    fun retryNow() = controller.retryNow()

    fun onForeground() {
        if (_showRemote.value && linkState.value is LinkState.Failed) retryNow()
    }

    fun send(action: RemoteAction) {
        ActionMap.commandsFor(action).forEach(controller::send)
    }

    fun saveComputer(computer: Computer) {
        dropFailedSession(computer.id)
        persist { settings.saveComputer(computer) }
    }

    fun deleteComputer(computer: Computer) {
        dropFailedSession(computer.id)
        persist { settings.deleteComputer(computer.id) }
    }

    fun setSkin(id: String) = persist { settings.setSkin(id) }

    /** An edited or deleted computer must not keep showing, or retrying with, its old details. */
    private fun dropFailedSession(id: String) {
        if ((linkState.value as? LinkState.Failed)?.computer?.id == id) controller.disconnect()
    }

    /** Writes on the app scope so they finish even if the activity goes away. */
    private fun persist(write: suspend () -> Unit) {
        container.scope.launch { write() }
    }

    companion object {
        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer { AppViewModel((this[APPLICATION_KEY] as CouchRemoteApp).container) }
        }
    }
}
