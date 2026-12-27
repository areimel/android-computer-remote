package com.areimel.couchremote.protocol

/**
 * Key names the app sends. They are Linux evdev names; the agent's keymap.py owns the
 * numeric codes. Every name here must be listed in docs/protocol.md.
 */
object Keys {
    const val UP = "KEY_UP"
    const val DOWN = "KEY_DOWN"
    const val LEFT = "KEY_LEFT"
    const val RIGHT = "KEY_RIGHT"
    const val ENTER = "KEY_ENTER"
    const val ESC = "KEY_ESC"
    const val BACKSPACE = "KEY_BACKSPACE"
    const val DELETE = "KEY_DELETE"
    const val TAB = "KEY_TAB"
    const val SPACE = "KEY_SPACE"
    const val HOME = "KEY_HOME"
    const val END = "KEY_END"
    const val PAGE_UP = "KEY_PAGEUP"
    const val PAGE_DOWN = "KEY_PAGEDOWN"

    const val CTRL = "KEY_LEFTCTRL"
    const val SHIFT = "KEY_LEFTSHIFT"
    const val ALT = "KEY_LEFTALT"
    const val SUPER = "KEY_LEFTMETA"

    const val F = "KEY_F"
    const val L = "KEY_L"
    const val R = "KEY_R"
    const val W = "KEY_W"
    const val F4 = "KEY_F4"
    const val F5 = "KEY_F5"
    const val F10 = "KEY_F10"
    const val F11 = "KEY_F11"

    const val PLAY_PAUSE = "KEY_PLAYPAUSE"
    const val NEXT_TRACK = "KEY_NEXTSONG"
    const val PREVIOUS_TRACK = "KEY_PREVIOUSSONG"
    const val REWIND = "KEY_REWIND"
    const val FAST_FORWARD = "KEY_FASTFORWARD"
    const val VOLUME_UP = "KEY_VOLUMEUP"
    const val VOLUME_DOWN = "KEY_VOLUMEDOWN"
    const val MUTE = "KEY_MUTE"
    const val BROWSER_BACK = "KEY_BACK"
    const val BROWSER_FORWARD = "KEY_FORWARD"
}
