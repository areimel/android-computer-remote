package com.areimel.couchremote.protocol

import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec

/** The app's half of the pairing handshake in docs/protocol.md. */
object Pairing {
    private const val ALGORITHM = "HmacSHA256"

    /** Uppercase with spaces and dashes removed, however the user typed it. */
    fun canonicalToken(input: String): String =
        input.filterNot { it.isWhitespace() || it == '-' }.uppercase()

    /** Lowercase hex HMAC-SHA256 of [nonce], keyed by the canonical [token]. */
    fun mac(token: String, nonce: String): String = hmacHex(token, "client:$nonce")

    /** A challenge nonce must look like one before it is signed: 16 to 128 hex characters. */
    fun isValidNonce(nonce: String): Boolean =
        nonce.length in 16..128 && nonce.all { it in '0'..'9' || it in 'a'..'f' }

    /** A fresh random nonce for the agent to prove itself against: 32 hex characters. */
    fun newNonce(): String =
        ByteArray(16).also { SecureRandom().nextBytes(it) }.joinToString("") { "%02x".format(it.toInt() and 0xff) }

    /** What a genuine agent puts in `ready.proof`. */
    fun agentProof(token: String, agentNonce: String, clientNonce: String): String =
        hmacHex(token, "agent:$agentNonce:$clientNonce")

    /** True when [proof] is the genuine agent's answer. Compares in constant time. */
    fun verifyAgentProof(token: String, agentNonce: String, clientNonce: String, proof: String): Boolean =
        MessageDigest.isEqual(
            agentProof(token, agentNonce, clientNonce).toByteArray(Charsets.UTF_8),
            proof.toByteArray(Charsets.UTF_8),
        )

    private fun hmacHex(token: String, message: String): String {
        val key = canonicalToken(token).toByteArray(Charsets.UTF_8)
        // SecretKeySpec rejects an empty key. HMAC zero-pads keys, so one zero byte is the same key.
        val spec = SecretKeySpec(if (key.isEmpty()) ByteArray(1) else key, ALGORITHM)
        val digest = Mac.getInstance(ALGORITHM).apply { init(spec) }
            .doFinal(message.toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it.toInt() and 0xff) }
    }
}
