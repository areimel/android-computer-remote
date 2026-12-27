package com.areimel.couchremote.protocol

import org.junit.Assert.assertEquals
import org.junit.Test

class PairingTest {
    private val nonce = "00112233445566778899aabbccddeeff"

    // python3: hmac.new(b'K7QM2XPD', b'client:' + nonce, hashlib.sha256).hexdigest()
    private val expected = "d24f18641a19b572d759ef09385670b17b1dadc8e3d047ae0da6844564641362"

    @Test
    fun canonicalisesWhatTheUserTypes() {
        assertEquals("K7QM2XPD", Pairing.canonicalToken(" k7qm-2xpd "))
        assertEquals("K7QM2XPD", Pairing.canonicalToken("K7QM 2XPD"))
    }

    @Test
    fun macMatchesKnownVector() {
        assertEquals(expected, Pairing.mac("K7QM2XPD", nonce))
        assertEquals(expected, Pairing.mac("k7qm-2xpd", nonce))
    }

    @Test
    fun emptyTokenDoesNotThrow() {
        assertEquals(64, Pairing.mac("", nonce).length)
    }
}
