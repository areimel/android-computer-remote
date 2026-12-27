package com.areimel.couchremote.connection

import com.areimel.couchremote.protocol.RemoteCommand
import kotlinx.coroutines.flow.StateFlow

/** A PC the user has saved. [token] is the pairing token the agent printed. */
data class Computer(
    val id: String,
    val name: String,
    val host: String,
    val port: Int = DEFAULT_PORT,
    val token: String,
) {
    companion object {
        const val DEFAULT_PORT = 47600
    }
}

/** A shortcut the connected agent offers, e.g. name "browser", label "Browser". */
data class ShortcutInfo(val name: String, val label: String)

sealed interface LinkState {
    data object Disconnected : LinkState
    data class Connecting(val computer: Computer) : LinkState
    data class Connected(
        val computer: Computer,
        val hostName: String,
        val shortcuts: List<ShortcutInfo>,
    ) : LinkState

    data class Failed(val computer: Computer, val error: LinkError, val detail: String = "") : LinkState
}

enum class LinkError {
    UNREACHABLE,
    BAD_TOKEN,
    PROTOCOL,
    LOST,

    /** Another device paired with the PC and took over. Not retried automatically. */
    REPLACED,
}

/**
 * A transport to one PC. Implementations: TcpRemoteLink (the agent) and DemoLink (no PC).
 * A Bluetooth link can be added later without touching skins or controls.
 */
interface RemoteLink {
    val state: StateFlow<LinkState>

    /** Connects and pairs. Returns once [state] is Connected or Failed. */
    suspend fun connect(computer: Computer)

    /** Queues a command. Never blocks or throws; dropped when not connected. */
    fun send(command: RemoteCommand)

    suspend fun disconnect()
}
