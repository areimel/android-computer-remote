package com.areimel.couchremote.connection

import com.areimel.couchremote.protocol.RemoteCommand
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

/**
 * Owns the active link and reconnects it when the PC is unreachable or the link drops.
 * Call its functions from the thread [scope] dispatches on (the main thread in the app).
 */
class ConnectionController(
    private val scope: CoroutineScope,
    private val tcpLinkFactory: () -> RemoteLink,
    private val demoLinkFactory: () -> DemoLink,
) {
    private val _state = MutableStateFlow<LinkState>(LinkState.Disconnected)
    val state: StateFlow<LinkState> = _state.asStateFlow()

    private val _demoSent = MutableStateFlow<List<RemoteCommand>>(emptyList())
    val demoSent: StateFlow<List<RemoteCommand>> = _demoSent.asStateFlow()

    private val _isDemo = MutableStateFlow(false)
    val isDemo: StateFlow<Boolean> = _isDemo.asStateFlow()

    private var link: RemoteLink? = null
    private var session: Job? = null
    private val retryRequests = Channel<Unit>(Channel.CONFLATED)

    fun connect(computer: Computer) {
        val tcp = tcpLinkFactory()
        start(tcp, demo = false) { keepConnected(tcp, computer) }
    }

    fun connectDemo() {
        val demo = demoLinkFactory()
        start(demo, demo = true) {
            demo.connect(DemoLink.COMPUTER)
            _state.value = demo.state.value
            demo.sent.collect { _demoSent.value = it }
        }
    }

    fun send(command: RemoteCommand) {
        link?.send(command)
    }

    /** User-initiated: closes the link and stops retrying. */
    fun disconnect() {
        stop()
        _state.value = LinkState.Disconnected
    }

    /** Skips the current back-off wait, or retries after an error that is not retried by itself. */
    fun retryNow() {
        retryRequests.trySend(Unit)
    }

    private fun stop() {
        session?.cancel()
        session = null
        link = null
        _isDemo.value = false
        _demoSent.value = emptyList()
    }

    private fun start(newLink: RemoteLink, demo: Boolean, block: suspend () -> Unit) {
        val previous = session
        stop()
        link = newLink
        _isDemo.value = demo
        session = scope.launch {
            try {
                previous?.join()
                block()
            } finally {
                withContext(NonCancellable) { newLink.disconnect() }
            }
        }
    }

    private suspend fun keepConnected(link: RemoteLink, computer: Computer) {
        var failures = 0
        while (true) {
            _state.value = LinkState.Connecting(computer)
            link.connect(computer)

            var connected = false
            val end = link.state.first {
                _state.value = it
                if (it is LinkState.Connected) connected = true
                it is LinkState.Failed || it is LinkState.Disconnected
            }
            if (end !is LinkState.Failed) return
            // Forget retry taps made before this failure.
            retryRequests.tryReceive()

            // LOST implies it had connected, even if the drop came before we saw Connected.
            if (connected || end.error == LinkError.LOST) failures = 0
            val retried = if (end.error == LinkError.UNREACHABLE || end.error == LinkError.LOST) {
                val wait = BACKOFF_MS[minOf(failures, BACKOFF_MS.lastIndex)]
                failures++
                withTimeoutOrNull(wait) { retryRequests.receive() }
            } else {
                retryRequests.receive()
            }
            if (retried != null) failures = 0
        }
    }

    private companion object {
        val BACKOFF_MS = longArrayOf(1_000, 2_000, 4_000, 8_000, 10_000)
    }
}
