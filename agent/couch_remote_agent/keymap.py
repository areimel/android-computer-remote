"""Linux evdev codes and the US-layout text mapping.

This is the only place numeric key codes live. Values come from
linux/input-event-codes.h.
"""

from __future__ import annotations


def _run(first_code: int, names: str) -> dict[str, int]:
    """Name a run of consecutive codes: KEY_<name> for each space-separated name."""
    return {f"KEY_{name}": first_code + i for i, name in enumerate(names.split())}


KEY_CODES: dict[str, int] = {
    # Main block, in the header's (physical keyboard) order.
    **_run(1, "ESC 1 2 3 4 5 6 7 8 9 0 MINUS EQUAL BACKSPACE TAB"),
    **_run(16, "Q W E R T Y U I O P LEFTBRACE RIGHTBRACE ENTER LEFTCTRL"),
    **_run(30, "A S D F G H J K L SEMICOLON APOSTROPHE GRAVE LEFTSHIFT BACKSLASH"),
    **_run(44, "Z X C V B N M COMMA DOT SLASH RIGHTSHIFT"),
    **_run(56, "LEFTALT SPACE CAPSLOCK"),
    **_run(59, "F1 F2 F3 F4 F5 F6 F7 F8 F9 F10"),
    **_run(87, "F11 F12"),
    "KEY_RIGHTCTRL": 97,
    "KEY_RIGHTALT": 100,
    # Navigation.
    **_run(102, "HOME UP PAGEUP LEFT RIGHT END DOWN PAGEDOWN INSERT DELETE"),
    # Media, system and browser keys.
    **_run(113, "MUTE VOLUMEDOWN VOLUMEUP"),
    "KEY_LEFTMETA": 125,
    "KEY_SLEEP": 142,
    **_run(158, "BACK FORWARD"),
    **_run(163, "NEXTSONG PLAYPAUSE PREVIOUSSONG STOPCD"),
    "KEY_REWIND": 168,
    **_run(172, "HOMEPAGE REFRESH"),
    "KEY_FASTFORWARD": 208,
}

BUTTON_CODES: dict[str, int] = {
    "left": 0x110,  # BTN_LEFT
    "right": 0x111,  # BTN_RIGHT
    "middle": 0x112,  # BTN_MIDDLE
}


def key_code(name: str) -> int:
    """Code for an evdev key name such as "KEY_A". Raises KeyError if unknown."""
    return KEY_CODES[name]


def button_code(name: str) -> int:
    """Code for "left", "right" or "middle". Raises KeyError if unknown."""
    return BUTTON_CODES[name]


# (key name suffix, character typed plain, character typed with Shift) on a US keyboard.
_SYMBOL_KEYS = (
    ("1", "1", "!"), ("2", "2", "@"), ("3", "3", "#"), ("4", "4", "$"), ("5", "5", "%"),
    ("6", "6", "^"), ("7", "7", "&"), ("8", "8", "*"), ("9", "9", "("), ("0", "0", ")"),
    ("MINUS", "-", "_"), ("EQUAL", "=", "+"),
    ("LEFTBRACE", "[", "{"), ("RIGHTBRACE", "]", "}"), ("BACKSLASH", "\\", "|"),
    ("SEMICOLON", ";", ":"), ("APOSTROPHE", "'", '"'), ("GRAVE", "`", "~"),
    ("COMMA", ",", "<"), ("DOT", ".", ">"), ("SLASH", "/", "?"),
)


def _build_char_strokes() -> dict[str, tuple[int, bool]]:
    strokes = {
        " ": (KEY_CODES["KEY_SPACE"], False),
        "\n": (KEY_CODES["KEY_ENTER"], False),
        "\t": (KEY_CODES["KEY_TAB"], False),
    }
    for letter in "ABCDEFGHIJKLMNOPQRSTUVWXYZ":
        code = KEY_CODES[f"KEY_{letter}"]
        strokes[letter.lower()] = (code, False)
        strokes[letter] = (code, True)
    for suffix, plain, shifted in _SYMBOL_KEYS:
        code = KEY_CODES[f"KEY_{suffix}"]
        strokes[plain] = (code, False)
        strokes[shifted] = (code, True)
    return strokes


_CHAR_STROKES = _build_char_strokes()


def text_to_strokes(text: str) -> list[tuple[int, bool]]:
    """(key code, needs Shift) per character. Unsupported characters are skipped."""
    return [_CHAR_STROKES[char] for char in text if char in _CHAR_STROKES]
