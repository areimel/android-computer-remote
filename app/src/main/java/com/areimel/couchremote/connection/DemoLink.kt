package com.areimel.couchremote.connection

import com.areimel.couchremote.protocol.RemoteCommand
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/** A [RemoteLink] with no PC behind it. It remembers recent commands so the UI can show them. */
class DemoLink : RemoteLink {
    private val _state = MutableStateFlow<LinkState>(LinkState.Disconnected)
    override val state: StateFlow<LinkState> = _state.asStateFlow()

    private val _sent = MutableStateFlow<List<RemoteCommand>>(emptyList())

    /** The most recent commands, newest last. */
    val sent: StateFlow<List<RemoteCommand>> = _sent.asStateFlow()

    override suspend fun connect(computer: Computer) {
        _sent.value = emptyList()
        _state.value = LinkState.Connected(computer, HOST_NAME, SHORTCUTS)
    }

    override fun send(command: RemoteCommand) {
        if (_state.value !is LinkState.Connected) return
        _sent.update { (it + command).takeLast(HISTORY) }
    }

    override suspend fun disconnect() {
        _state.value = LinkState.Disconnected
    }

    companion object {
        const val HOST_NAME = "Demo PC"
        const val HISTORY = 20

        /** Stands in for a saved computer while in demo mode. */
        val COMPUTER = Computer(id = "demo", name = HOST_NAME, host = "demo", token = "")

        private val SHORTCUTS = listOf(
            ShortcutInfo("browser", "Browser"),
            ShortcutInfo("youtube", "YouTube"),
            ShortcutInfo("files", "Files"),
            ShortcutInfo("kodi", "Kodi"),
        )
    }
}
