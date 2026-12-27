package com.areimel.couchremote.connection

import com.areimel.couchremote.protocol.AgentMessage
import com.areimel.couchremote.protocol.CommandJson
import com.areimel.couchremote.protocol.Pairing
import com.areimel.couchremote.protocol.RemoteCommand
import java.io.BufferedReader
import java.io.IOException
import java.io.OutputStream
import java.net.InetSocketAddress
import java.net.Socket
import java.net.SocketTimeoutException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.cancel
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/** Socket timings in milliseconds. The defaults are the ones in docs/protocol.md. */
data class LinkTimeouts(
    val connectMs: Int = 5_000,
    val handshakeMs: Int = 10_000,
    val pingIntervalMs: Long = 5_000,
    val silenceMs: Int = 15_000,
)

/** [RemoteLink] to the PC agent over TCP. [clientName] is shown by the agent. */
class TcpRemoteLink(
    private val clientName: String,
    private val timeouts: LinkTimeouts = LinkTimeouts(),
) : RemoteLink {

    private val _state = MutableStateFlow<LinkState>(LinkState.Disconnected)
    override val state: StateFlow<LinkState> = _state.asStateFlow()

    private val lock = Any()

    /** The attempt or connection that may still change [state]. Guarded by [lock]. */
    private var current: Session? = null

    override suspend fun connect(computer: Computer) {
        val session = Session(computer)
        synchronized(lock) {
            current?.close()
            current = session
            _state.value = LinkState.Connecting(computer)
        }
        val handshake = session.scope.async { session.open() }
        try {
            handshake.await()
        } catch (_: CancellationException) {
            // Either our caller was cancelled, or the session was closed (failed or replaced).
            release(session, LinkState.Disconnected)
            currentCoroutineContext().ensureActive()
        }
    }

    override fun send(command: RemoteCommand) {
        val session = synchronized(lock) { current } ?: return
        if (!session.ready) return
        splitLongText(command).forEach { session.outbox.trySend(it) }
    }

    override suspend fun disconnect() {
        synchronized(lock) {
            current?.close()
            current = null
            _state.value = LinkState.Disconnected
        }
    }

    /** Closes [session], setting [final] unless it had already been replaced or ended. */
    private fun release(session: Session, final: LinkState) {
        synchronized(lock) {
            if (current === session) {
                current = null
                _state.value = final
            }
            session.close()
        }
    }

    /** One socket, from connecting until it is closed. */
    private inner class Session(val computer: Computer) {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        // Unbounded on purpose: dropping a queued key-up or Backspace would leave a key held or
        // the PC's text out of step. A stalled link is closed by the silence timeout instead.
        val outbox = Channel<RemoteCommand>(Channel.UNLIMITED)
        private val socket = Socket()

        @Volatile
        var ready = false

        fun close() {
            ready = false
            outbox.close()
            scope.cancel()
            // Closing the socket is what unblocks a read or write in progress.
            runCatching { socket.close() }
        }

        /** Connects and pairs, then starts the read, write and ping loops. */
        fun open() {
            try {
                socket.tcpNoDelay = true
                socket.connect(InetSocketAddress(computer.host, computer.port), timeouts.connectMs)
                socket.soTimeout = timeouts.handshakeMs
                val reader = socket.getInputStream().bufferedReader(Charsets.UTF_8)
                val output = socket.getOutputStream()

                val challenge = read(reader)
                if (challenge !is AgentMessage.Challenge) return reject("expected a challenge", challenge)
                if (challenge.protocol != CommandJson.PROTOCOL_VERSION) {
                    return fail(LinkError.PROTOCOL, "agent speaks protocol ${challenge.protocol}")
                }
                if (!Pairing.isValidNonce(challenge.nonce)) {
                    return fail(LinkError.PROTOCOL, "malformed challenge")
                }
                val mac = Pairing.mac(computer.token, challenge.nonce)
                val clientNonce = Pairing.newNonce()
                write(output, CommandJson.encodeAuth(mac, clientNonce, clientName))

                val reply = read(reader)
                if (reply !is AgentMessage.Ready) return reject("expected ready", reply)
                // The agent must prove it holds the token too, or anything answering on this
                // address could collect what the user types.
                if (!Pairing.verifyAgentProof(computer.token, challenge.nonce, clientNonce, reply.proof)) {
                    return fail(LinkError.BAD_TOKEN, "the PC did not prove it knows the pairing code")
                }
                socket.soTimeout = timeouts.silenceMs
                synchronized(lock) {
                    if (current !== this) return
                    ready = true
                    _state.value = LinkState.Connected(computer, reply.host, reply.shortcuts)
                }
                scope.launch { readLoop(reader) }
                scope.launch { writeLoop(output) }
                scope.launch { pingLoop(output) }
            } catch (e: Exception) {
                // Includes DNS failures, timeouts, a bad port and a close before pairing finished.
                fail(LinkError.UNREACHABLE, e.message.orEmpty())
            }
        }

        private fun reject(expected: String, got: AgentMessage) {
            if (got is AgentMessage.Error) {
                val error = if (got.code == "bad_token") LinkError.BAD_TOKEN else LinkError.PROTOCOL
                fail(error, got.message)
            } else {
                fail(LinkError.PROTOCOL, expected)
            }
        }

        private fun fail(error: LinkError, detail: String) {
            release(this, LinkState.Failed(computer, error, detail))
        }

        private fun read(reader: BufferedReader): AgentMessage {
            val line = StringBuilder()
            while (true) {
                val next = reader.read()
                if (next == -1) throw IOException("connection closed by the PC")
                if (next == '\n'.code) return CommandJson.decode(line.toString())
                line.append(next.toChar())
                if (line.length > MAX_INCOMING_LINE) return AgentMessage.Unknown
            }
        }

        private fun write(output: OutputStream, line: String) {
            val bytes = (line + "\n").toByteArray(Charsets.UTF_8)
            synchronized(output) {
                output.write(bytes)
                output.flush()
            }
        }

        private fun readLoop(reader: BufferedReader) {
            try {
                // Replies after pairing (pong, non-fatal errors) only prove the link is alive.
                while (scope.isActive) {
                    val message = read(reader)
                    if (message is AgentMessage.Error && message.code == "replaced") {
                        return fail(LinkError.REPLACED, message.message)
                    }
                }
            } catch (e: SocketTimeoutException) {
                fail(LinkError.LOST, "no reply from the PC")
            } catch (e: IOException) {
                fail(LinkError.LOST, e.message.orEmpty())
            }
        }

        private suspend fun writeLoop(output: OutputStream) {
            try {
                for (first in outbox) {
                    val batch = mutableListOf(first)
                    while (batch.size < WRITE_BATCH) {
                        batch.add(outbox.tryReceive().getOrNull() ?: break)
                    }
                    coalesceMoves(batch).forEach { write(output, CommandJson.encode(it)) }
                }
            } catch (e: IOException) {
                fail(LinkError.LOST, e.message.orEmpty())
            }
        }

        private suspend fun pingLoop(output: OutputStream) {
            try {
                while (true) {
                    delay(timeouts.pingIntervalMs)
                    write(output, CommandJson.PING)
                }
            } catch (e: IOException) {
                fail(LinkError.LOST, e.message.orEmpty())
            }
        }
    }

    private companion object {
        const val WRITE_BATCH = 256
        const val MAX_INCOMING_LINE = 8_192
    }
}
