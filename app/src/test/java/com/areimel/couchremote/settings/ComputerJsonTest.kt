package com.areimel.couchremote.settings

import com.areimel.couchremote.connection.Computer
import org.junit.Assert.assertEquals
import org.junit.Test

class ComputerJsonTest {

    private val tv = Computer(id = "a", name = "TV", host = "pop-os", port = 5000, token = "K7QM2XPD")
    private val desk = Computer(id = "b", name = "Desk", host = "192.168.1.20", token = "ABCDEFGH")

    @Test
    fun roundTripKeepsOrder() {
        assertEquals(listOf(tv, desk), ComputerJson.decode(ComputerJson.encode(listOf(tv, desk))))
    }

    @Test
    fun missingOrGarbledDataGivesAnEmptyList() {
        listOf(null, "", "   ", "not json", "{\"id\":\"a\"}", "[1,2,").forEach {
            assertEquals("input: $it", emptyList<Computer>(), ComputerJson.decode(it))
        }
    }

    @Test
    fun badEntriesAreSkipped() {
        val json = """[
            5, null, "x", {},
            {"id":"n","host":"h"},
            {"id":"p","host":"h","token":"ABCDEFGH","port":70000},
            {"id":"q","host":"h","token":"ABCDEFGH","port":"abc"},
            {"id":7,"host":"h","token":"ABCDEFGH"},
            {"id":"ok","host":"pop-os","token":"ABCDEFGH"}
        ]"""
        assertEquals(
            listOf(Computer(id = "ok", name = "pop-os", host = "pop-os", token = "ABCDEFGH")),
            ComputerJson.decode(json),
        )
    }

    @Test
    fun upsertReplacesInPlaceOrAppends() {
        val renamed = tv.copy(name = "Living room")
        assertEquals(listOf(renamed, desk), ComputerJson.upsert(listOf(tv, desk), renamed))
        assertEquals(listOf(tv, desk), ComputerJson.upsert(listOf(tv), desk))
    }
}
