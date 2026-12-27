package com.areimel.couchremote.ui

import com.areimel.couchremote.connection.Computer
import com.areimel.couchremote.connection.LinkError
import com.areimel.couchremote.connection.LinkState
import org.junit.Assert.assertEquals
import org.junit.Test

class ConnectionStatusTest {
    private val pc = Computer(id = "1", name = "TV", host = "pop-os", token = "T")

    @Test
    fun showsTheHostNameWhenConnected() {
        val status = connectionStatus(LinkState.Connected(pc, "pop-os", emptyList()), isDemo = false)
        assertEquals("pop-os", status.text)
    }

    @Test
    fun onlyFailuresCanBeRetried() {
        assertEquals(false, connectionStatus(LinkState.Connecting(pc), isDemo = false).canRetry)
        assertEquals(true, connectionStatus(LinkState.Failed(pc, LinkError.LOST), false).canRetry)
    }

    @Test
    fun onlyUnfixableFailuresLeaveTheRemote() {
        val leaving = LinkError.entries.filter { returnsToConnectScreen(LinkState.Failed(pc, it)) }
        assertEquals(listOf(LinkError.BAD_TOKEN, LinkError.PROTOCOL), leaving)
    }
}
