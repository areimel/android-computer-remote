package com.areimel.couchremote.connection

import com.areimel.couchremote.protocol.Pairing
import com.areimel.couchremote.protocol.RemoteCommand
import java.io.BufferedReader
import java.net.InetAddress
import java.net.ServerSocket
import java.net.Socket
import kotlin.concurrent.thread
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

private const val TOKEN = "K7QM2XPD"
private const val NONCE = "00112233445566778899aabbccddeeff"

class TcpRemoteLinkTest {
    private val server = ServerSocket(0, 1, InetAddress.getLoopbackAddress())
    private val link = TcpRemoteLink("Test phone")

    @After
    fun tearDown() = runBlocking {
        link.disconnect()
        server.close()
    }

    private fun computer(token: String = TOKEN, port: Int = server.localPort) =
        Computer("1", "PC", server.inetAddress.hostAddress!!, port, token)

    private fun Socket.say(line: String) = getOutputStream().write((line + "\n").toByteArray())

    /** Accepts one client, pairs it as docs/protocol.md describes, then runs [then]. */
    private fun fakeAgent(
        proofToken: String = TOKEN,
        then: (Socket, BufferedReader) -> Unit = { _, input -> input.readLine() },
    ) =
        thread(isDaemon = true) {
            runCatching {
                server.accept().use { client ->
                    val input = client.getInputStream().bufferedReader()
                    client.say("""{"type":"challenge","nonce":"$NONCE","protocol":1,"agent":"0.1.0"}""")
                    val auth = JSONObject(input.readLine())
                    if (auth.getString("mac") == Pairing.mac(TOKEN, NONCE)) {
                        val proof = Pairing.agentProof(proofToken, NONCE, auth.getString("nonce"))
                        client.say("""{"type":"ready","host":"pop-os","proof":"$proof","shortcuts":[{"name":"browser","label":"Browser"}]}""")
                        then(client, input)
                    } else {
                        client.say("""{"type":"error","code":"bad_token","message":"Pairing token did not match."}""")
                    }
                }
            }
        }

    private suspend fun failure() =
        withTimeout(5_000) { link.state.first { it is LinkState.Failed } } as LinkState.Failed

    @Test
    fun agentThatCannotProveTheTokenIsRefused() = runBlocking {
        // Accepts any client, as an impostor on the network would.
        fakeAgent(proofToken = "SOMEOTHERTOKEN234")
        link.connect(computer())
        assertEquals(LinkError.BAD_TOKEN, failure().error)
    }

    @Test
    fun pairsAndSendsACommand() = runBlocking {
        var received: String? = null
        val agent = fakeAgent { _, input -> received = input.readLine() }

        link.connect(computer(token = "k7qm-2xpd"))
        val state = link.state.value as LinkState.Connected
        assertEquals("pop-os", state.hostName)
        assertEquals(listOf(ShortcutInfo("browser", "Browser")), state.shortcuts)

        link.send(RemoteCommand.KeyPress("KEY_UP"))
        agent.join(5_000)
        val json = JSONObject(received!!)
        assertEquals("key", json.getString("type"))
        assertEquals("KEY_UP", json.getString("name"))
        assertEquals("tap", json.getString("action"))
    }

    @Test
    fun wrongTokenFailsWithBadToken() = runBlocking {
        fakeAgent()
        link.connect(computer(token = "AAAAAAAA"))
        assertEquals(LinkError.BAD_TOKEN, (link.state.value as LinkState.Failed).error)
    }

    @Test
    fun nothingListeningIsUnreachable() = runBlocking {
        val port = ServerSocket(0).use { it.localPort }
        link.connect(computer(port = port))
        assertEquals(LinkError.UNREACHABLE, (link.state.value as LinkState.Failed).error)
    }

    @Test
    fun malformedHandshakeIsProtocolError() = runBlocking {
        thread(isDaemon = true) {
            server.accept().use { it.say("hello"); it.getInputStream().read() }
        }
        link.connect(computer())
        assertEquals(LinkError.PROTOCOL, (link.state.value as LinkState.Failed).error)
    }

    @Test
    fun serverClosingIsLost() = runBlocking {
        fakeAgent { _, _ -> }
        link.connect(computer())
        assertEquals(LinkError.LOST, failure().error)
    }

    @Test
    fun silenceIsLostAndTheSameLinkCanReconnect() = runBlocking {
        val quick = TcpRemoteLink("Test phone", LinkTimeouts(pingIntervalMs = 50, silenceMs = 300))
        var first: String? = null
        fakeAgent { _, input ->
            first = input.readLine()
            while (input.readLine() != null) Unit
        }
        quick.connect(computer())
        val failed = withTimeout(5_000) { quick.state.first { it is LinkState.Failed } } as LinkState.Failed
        assertEquals(LinkError.LOST, failed.error)
        assertEquals("ping", JSONObject(first!!).getString("type"))

        fakeAgent()
        quick.connect(computer())
        assertTrue(quick.state.value is LinkState.Connected)
        quick.disconnect()
        assertEquals(LinkState.Disconnected, quick.state.value)
    }

    @Test
    fun disconnectDuringConnectStaysDisconnected() = runBlocking {
        val accepted = thread(isDaemon = true) { server.accept().getInputStream().read() }
        val connecting = thread { runBlocking { link.connect(computer()) } }
        withTimeout(5_000) { link.state.first { it is LinkState.Connecting } }
        Thread.sleep(100)
        link.disconnect()
        connecting.join(3_000)
        assertTrue(!connecting.isAlive)
        assertEquals(LinkState.Disconnected, link.state.value)
        accepted.join(3_000)
    }
}
