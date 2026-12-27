package com.areimel.couchremote.settings

import com.areimel.couchremote.connection.Computer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ComputerFormTest {

    private val valid = ComputerForm(name = " ", host = " pop-os ", port = "47600", code = "k7qm-2xpd-r4tn-w9hb")

    @Test
    fun cleansFieldsAndDefaultsTheName() {
        assertEquals(
            Computer(id = "1", name = "pop-os", host = "pop-os", token = "K7QM2XPDR4TNW9HB"),
            valid.toComputer("1"),
        )
    }

    @Test
    fun rejectsInvalidFields() {
        listOf(
            valid.copy(host = "  "),
            valid.copy(port = ""),
            valid.copy(port = "0"),
            valid.copy(port = "65536"),
            valid.copy(code = "K7QM-2XPD-R4TN-W9H"),
        ).forEach { assertNull(it.toString(), it.toComputer("1")) }
    }
}
