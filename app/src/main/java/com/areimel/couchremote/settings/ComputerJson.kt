package com.areimel.couchremote.settings

import com.areimel.couchremote.connection.Computer
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject

/** The saved computer list as one JSON string. Pure, so it can be tested on the JVM. */
object ComputerJson {

    fun encode(computers: List<Computer>): String {
        val array = JSONArray()
        computers.forEach {
            array.put(
                JSONObject()
                    .put("id", it.id)
                    .put("name", it.name)
                    .put("host", it.host)
                    .put("port", it.port)
                    .put("token", it.token),
            )
        }
        return array.toString()
    }

    /** Never throws: unreadable data gives an empty list and bad entries are skipped. */
    fun decode(json: String?): List<Computer> {
        if (json.isNullOrBlank()) return emptyList()
        val array = try {
            JSONArray(json)
        } catch (_: JSONException) {
            return emptyList()
        }
        return (0 until array.length())
            .mapNotNull { array.optJSONObject(it)?.toComputer() }
            .distinctBy { it.id }
    }

    /** [computers] with [computer] replacing the entry of the same id, or appended. */
    fun upsert(computers: List<Computer>, computer: Computer): List<Computer> =
        if (computers.any { it.id == computer.id }) {
            computers.map { if (it.id == computer.id) computer else it }
        } else {
            computers + computer
        }

    private fun JSONObject.toComputer(): Computer? {
        val id = text("id") ?: return null
        val host = text("host") ?: return null
        val token = text("token") ?: return null
        val port = if (has("port")) optInt("port", -1) else Computer.DEFAULT_PORT
        if (port !in PORT_RANGE) return null
        return Computer(id = id, name = text("name") ?: host, host = host, port = port, token = token)
    }

    /** The string at [key], or null when it is missing, blank or not a string. */
    private fun JSONObject.text(key: String): String? =
        (opt(key) as? String)?.takeIf { it.isNotBlank() }
}

internal val PORT_RANGE = 1..65535
