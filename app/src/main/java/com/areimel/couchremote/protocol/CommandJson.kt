package com.areimel.couchremote.protocol

import com.areimel.couchremote.connection.ShortcutInfo
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject

/** One message from the agent, as defined in docs/protocol.md. */
sealed interface AgentMessage {
    data class Challenge(val nonce: String, val protocol: Int) : AgentMessage
    data class Ready(val host: String, val proof: String, val shortcuts: List<ShortcutInfo>) : AgentMessage
    data class Error(val code: String, val message: String) : AgentMessage
    data object Pong : AgentMessage

    /** Anything malformed or of a type this app does not know. */
    data object Unknown : AgentMessage
}

/** Encodes and decodes protocol lines. Encoded strings carry no trailing newline. */
object CommandJson {
    const val PROTOCOL_VERSION = 1
    const val PING = """{"type":"ping"}"""

    fun encode(command: RemoteCommand): String = when (command) {
        is RemoteCommand.KeyPress -> message("key")
            .put("name", command.key)
            .put("action", command.action.wire)
        is RemoteCommand.Combo -> message("combo").put("names", JSONArray(command.keys))
        is RemoteCommand.Text -> message("text").put("value", command.value)
        is RemoteCommand.Move -> message("move").put("dx", command.dx).put("dy", command.dy)
        is RemoteCommand.Button -> message("button")
            .put("name", command.button.wire)
            .put("action", command.action.wire)
        is RemoteCommand.Scroll -> message("scroll").put("dx", command.dx).put("dy", command.dy)
        is RemoteCommand.Shortcut -> message("shortcut").put("name", command.name)
        is RemoteCommand.Power -> message("power").put("action", command.action.wire)
    }.toString()

    fun encodeAuth(mac: String, nonce: String, client: String): String =
        message("auth").put("mac", mac).put("nonce", nonce).put("client", client).toString()

    fun decode(line: String): AgentMessage = try {
        val json = JSONObject(line)
        when (json.getString("type")) {
            "challenge" -> AgentMessage.Challenge(json.getString("nonce"), json.getInt("protocol"))
            "ready" -> AgentMessage.Ready(
                json.getString("host"),
                json.getString("proof"),
                shortcuts(json.optJSONArray("shortcuts")),
            )
            "error" -> AgentMessage.Error(json.getString("code"), json.optString("message"))
            "pong" -> AgentMessage.Pong
            else -> AgentMessage.Unknown
        }
    } catch (_: JSONException) {
        AgentMessage.Unknown
    } catch (_: StackOverflowError) {
        // A line of deeply nested brackets from a hostile peer must not crash the app.
        AgentMessage.Unknown
    }

    private fun message(type: String) = JSONObject().put("type", type)

    private fun shortcuts(array: JSONArray?): List<ShortcutInfo> {
        if (array == null) return emptyList()
        return List(array.length()) { index ->
            val item = array.getJSONObject(index)
            val name = item.getString("name")
            ShortcutInfo(name, item.optString("label", name))
        }
    }
}
