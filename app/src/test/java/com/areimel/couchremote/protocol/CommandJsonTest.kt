package com.areimel.couchremote.protocol

import com.areimel.couchremote.connection.ShortcutInfo
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class CommandJsonTest {

    private fun assertEncodes(command: RemoteCommand, vararg fields: Pair<String, Any>) {
        val line = CommandJson.encode(command)
        assertFalse(line.contains('\n'))
        assertFields(line, *fields)
    }

    private fun assertFields(line: String, vararg fields: Pair<String, Any>) {
        val json = JSONObject(line)
        assertEquals(fields.map { it.first }.toSet(), json.keys().asSequence().toSet())
        for ((name, expected) in fields) {
            val actual = json.get(name)
            assertEquals(name, expected, if (actual is JSONArray) List(actual.length()) { actual.getString(it) } else actual)
        }
    }

    @Test
    fun encodesEveryCommand() {
        assertEncodes(RemoteCommand.KeyPress(Keys.UP), "type" to "key", "name" to "KEY_UP", "action" to "tap")
        assertEncodes(
            RemoteCommand.KeyPress(Keys.SHIFT, PressAction.DOWN),
            "type" to "key", "name" to "KEY_LEFTSHIFT", "action" to "down",
        )
        assertEncodes(
            RemoteCommand.Combo(listOf(Keys.ALT, Keys.TAB)),
            "type" to "combo", "names" to listOf("KEY_LEFTALT", "KEY_TAB"),
        )
        assertEncodes(RemoteCommand.Text("a \"b\"\n\tc"), "type" to "text", "value" to "a \"b\"\n\tc")
        assertEncodes(RemoteCommand.Move(-4, 9), "type" to "move", "dx" to -4, "dy" to 9)
        assertEncodes(
            RemoteCommand.Button(MouseButton.RIGHT, PressAction.UP),
            "type" to "button", "name" to "right", "action" to "up",
        )
        assertEncodes(RemoteCommand.Scroll(1, -2), "type" to "scroll", "dx" to 1, "dy" to -2)
        assertEncodes(RemoteCommand.Shortcut("kodi"), "type" to "shortcut", "name" to "kodi")
        assertEncodes(RemoteCommand.Power(PowerAction.SUSPEND), "type" to "power", "action" to "suspend")
    }

    @Test
    fun encodesAuthAndPing() {
        assertFields(CommandJson.encodeAuth("ab12", "cd34", "Pixel 8"), "type" to "auth", "mac" to "ab12", "nonce" to "cd34", "client" to "Pixel 8")
        assertFields(CommandJson.PING, "type" to "ping")
    }

    @Test
    fun decodesAgentMessages() {
        assertEquals(
            AgentMessage.Challenge("0011", 1),
            CommandJson.decode("""{"type":"challenge","nonce":"0011","protocol":1,"agent":"0.1.0"}"""),
        )
        assertEquals(
            AgentMessage.Ready("pop-os", "beef", listOf(ShortcutInfo("browser", "Browser"))),
            CommandJson.decode("""{"type":"ready","host":"pop-os","proof":"beef","shortcuts":[{"name":"browser","label":"Browser"}]}"""),
        )
        assertEquals(
            AgentMessage.Error("bad_token", "No."),
            CommandJson.decode("""{"type":"error","code":"bad_token","message":"No."}"""),
        )
        assertEquals(AgentMessage.Pong, CommandJson.decode("""{"type":"pong","extra":1}"""))
    }

    @Test
    fun malformedOrUnknownInputIsUnknown() {
        listOf(
            "", "nonsense", "[1]", "{}",
            """{"type":"dance"}""",
            """{"type":"challenge"}""",
            """{"type":"ready","host":"x","shortcuts":[1]}""",
        ).forEach { assertEquals(it, AgentMessage.Unknown, CommandJson.decode(it)) }
    }
}
