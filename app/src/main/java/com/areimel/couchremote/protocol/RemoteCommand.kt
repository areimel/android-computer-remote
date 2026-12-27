package com.areimel.couchremote.protocol

/**
 * One message the app can send to the PC agent after pairing.
 * The wire format for each is defined in docs/protocol.md; [CommandJson] encodes them.
 */
sealed interface RemoteCommand {
    /** A single key. [key] is an evdev name from [Keys], e.g. "KEY_UP". */
    data class KeyPress(val key: String, val action: PressAction = PressAction.TAP) : RemoteCommand

    /** Keys pressed in order and released in reverse, e.g. Alt+Tab. */
    data class Combo(val keys: List<String>) : RemoteCommand

    /** Text typed as keystrokes. US-layout ASCII plus newline and tab only. */
    data class Text(val value: String) : RemoteCommand

    /** Relative pointer movement in pixels. */
    data class Move(val dx: Int, val dy: Int) : RemoteCommand

    data class Button(val button: MouseButton, val action: PressAction = PressAction.TAP) : RemoteCommand

    /** Wheel notches. Positive [dy] scrolls the page down, positive [dx] scrolls right. */
    data class Scroll(val dx: Int, val dy: Int) : RemoteCommand

    /** Runs a named shortcut from the agent's config. The agent ignores unknown names. */
    data class Shortcut(val name: String) : RemoteCommand

    data class Power(val action: PowerAction) : RemoteCommand
}

enum class PressAction(val wire: String) { TAP("tap"), DOWN("down"), UP("up") }

enum class MouseButton(val wire: String) { LEFT("left"), RIGHT("right"), MIDDLE("middle") }

enum class PowerAction(val wire: String) { SUSPEND("suspend") }
