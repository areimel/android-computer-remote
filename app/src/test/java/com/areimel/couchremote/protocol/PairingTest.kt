package com.areimel.couchremote.protocol

import org.junit.Assert.assertEquals
import org.junit.Test

class PairingTest {
    private val nonce = "00112233445566778899aabbccddeeff"

    // python3: hmac.new(b'K7QM2XPD', nonce, hashlib.sha256).hexdigest()
    private val expected = "738cac53c7775bf8819fdef721953c5f05b2528df5d5bb8fb6e38901741849cf"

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
