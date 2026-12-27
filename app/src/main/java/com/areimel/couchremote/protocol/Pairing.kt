package com.areimel.couchremote.protocol

import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec

/** The app's half of the pairing handshake in docs/protocol.md. */
object Pairing {
    private const val ALGORITHM = "HmacSHA256"

    /** Uppercase with spaces and dashes removed, however the user typed it. */
    fun canonicalToken(input: String): String =
        input.filterNot { it.isWhitespace() || it == '-' }.uppercase()

    /** Lowercase hex HMAC-SHA256 of [nonce], keyed by the canonical [token]. */
    fun mac(token: String, nonce: String): String {
        val key = canonicalToken(token).toByteArray(Charsets.UTF_8)
        // SecretKeySpec rejects an empty key. HMAC zero-pads keys, so one zero byte is the same key.
        val spec = SecretKeySpec(if (key.isEmpty()) ByteArray(1) else key, ALGORITHM)
        val digest = Mac.getInstance(ALGORITHM).apply { init(spec) }
            .doFinal(nonce.toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it.toInt() and 0xff) }
    }
}
