package com.areimel.couchremote.settings

import com.areimel.couchremote.connection.Computer
import com.areimel.couchremote.protocol.Pairing

/** Pairing token length in canonical form (docs/protocol.md). */
internal const val TOKEN_LENGTH = 16

/** The token is shown and typed in groups of this many characters. */
internal const val TOKEN_GROUP = 4

/** What is typed into the add / edit form, and the rules for turning it into a [Computer]. */
internal data class ComputerForm(
    val name: String,
    val host: String,
    val port: String,
    val code: String,
) {
    val hostValid: Boolean get() = host.trim().isNotEmpty()
    val portValid: Boolean get() = port.toIntOrNull()?.let { it in PORT_RANGE } == true
    val codeValid: Boolean get() = Pairing.canonicalToken(code).length == TOKEN_LENGTH

    /** The computer to save under [id], or null while any field is invalid. */
    fun toComputer(id: String): Computer? {
        if (!hostValid || !portValid || !codeValid) return null
        val cleanHost = host.trim()
        return Computer(
            id = id,
            name = name.trim().ifEmpty { cleanHost },
            host = cleanHost,
            port = port.toInt(),
            token = Pairing.canonicalToken(code),
        )
    }
}
