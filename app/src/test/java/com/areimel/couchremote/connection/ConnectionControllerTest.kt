package com.areimel.couchremote.connection

import com.areimel.couchremote.protocol.RemoteCommand
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class ConnectionControllerTest {
    private val computer = Computer("1", "PC", "pc", token = "K7QM2XPD")

    /** Each connect() takes the next outcome: null succeeds, otherwise it fails with that error. */
    private class FakeLink(private val now: () -> Long) : RemoteLink {
        override val state = MutableStateFlow<LinkState>(LinkState.Disconnected)
        val outcomes = ArrayDeque<LinkError?>()
        var fallback: LinkError? = LinkError.UNREACHABLE
        val attempts = mutableListOf<Long>()
        val sent = mutableListOf<RemoteCommand>()

        override suspend fun connect(computer: Computer) {
            attempts.add(now())
            val error = if (outcomes.isEmpty()) fallback else outcomes.removeFirst()
            state.value = if (error == null) {
                LinkState.Connected(computer, "pop-os", emptyList())
            } else {
                LinkState.Failed(computer, error)
            }
        }

        override fun send(command: RemoteCommand) {
            sent.add(command)
        }

        override suspend fun disconnect() {
            state.value = LinkState.Disconnected
        }

        fun drop(computer: Computer) {
            state.value = LinkState.Failed(computer, LinkError.LOST)
        }
    }

    private fun TestScope.fake() = FakeLink { testScheduler.currentTime }

    private fun TestScope.controller(link: RemoteLink) =
        ConnectionController(backgroundScope, { link }, ::DemoLink)

    @Test
    fun backsOffThenResetsAfterConnecting() = runTest {
        val link = fake()
        repeat(7) { link.outcomes.add(LinkError.UNREACHABLE) }
        link.outcomes.add(null)
        val controller = controller(link)

        controller.connect(computer)
        advanceTimeBy(35_001)
        assertEquals(listOf(0L, 1_000, 3_000, 7_000, 15_000, 25_000, 35_000), link.attempts)
        assertTrue(controller.state.value is LinkState.Failed)
        advanceTimeBy(10_000)
        assertTrue(controller.state.value is LinkState.Connected)

        link.drop(computer)
        runCurrent()
        assertEquals(LinkError.LOST, (controller.state.value as LinkState.Failed).error)
        val droppedAt = testScheduler.currentTime
        advanceTimeBy(1_001)
        assertEquals(droppedAt + 1_000, link.attempts.last())
    }

    @Test
    fun badTokenAndProtocolAreNotRetriedUntilAsked() = runTest {
        for (error in listOf(LinkError.BAD_TOKEN, LinkError.PROTOCOL)) {
            val link = fake().apply { fallback = error }
            val controller = controller(link)
            controller.connect(computer)
            advanceTimeBy(60_000)
            assertEquals(1, link.attempts.size)
            assertEquals(error, (controller.state.value as LinkState.Failed).error)

            controller.retryNow()
            runCurrent()
            assertEquals(2, link.attempts.size)
            controller.disconnect()
        }
    }

    @Test
    fun retryNowSkipsTheWait() = runTest {
        val link = fake()
        val controller = controller(link)
        controller.connect(computer)
        advanceTimeBy(3_500)
        assertEquals(3, link.attempts.size)
        controller.retryNow()
        runCurrent()
        assertEquals(3_500L, link.attempts.last())
    }

    @Test
    fun disconnectStopsRetrying() = runTest {
        val link = fake()
        val controller = controller(link)
        controller.connect(computer)
        advanceTimeBy(1_500)
        controller.disconnect()
        advanceTimeBy(60_000)
        assertEquals(2, link.attempts.size)
        assertEquals(LinkState.Disconnected, controller.state.value)
    }

    @Test
    fun demoModeRecordsRecentCommands() = runTest {
        val real = fake().apply { fallback = null }
        val controller = controller(real)
        controller.connectDemo()
        runCurrent()
        assertTrue(controller.isDemo.value)
        val connected = controller.state.value as LinkState.Connected
        assertEquals("Demo PC", connected.hostName)
        assertEquals(listOf("browser", "youtube", "files", "kodi"), connected.shortcuts.map { it.name })

        repeat(25) { controller.send(RemoteCommand.Move(it, 0)) }
        runCurrent()
        assertEquals(DemoLink.HISTORY, controller.demoSent.value.size)
        assertEquals(RemoteCommand.Move(24, 0), controller.demoSent.value.last())

        controller.connect(computer)
        runCurrent()
        assertTrue(!controller.isDemo.value)
        assertTrue(controller.demoSent.value.isEmpty())
        controller.send(RemoteCommand.Move(1, 1))
        assertEquals(listOf<RemoteCommand>(RemoteCommand.Move(1, 1)), real.sent)
    }
}
