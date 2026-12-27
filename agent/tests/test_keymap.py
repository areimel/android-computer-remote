import re
import string
import unittest
from pathlib import Path

from couch_remote_agent import keymap
from couch_remote_agent.keymap import BUTTON_CODES, KEY_CODES, text_to_strokes

HEADER = Path("/usr/include/linux/input-event-codes.h")


def stroke(name, shift=False):
    return (KEY_CODES[name], shift)


class KeyCodeTest(unittest.TestCase):
    def test_sample_values(self):
        expected = {
            "KEY_A": 30, "KEY_Z": 44, "KEY_0": 11, "KEY_1": 2, "KEY_F1": 59,
            "KEY_F10": 68, "KEY_F12": 88, "KEY_ENTER": 28, "KEY_ESC": 1,
            "KEY_UP": 103, "KEY_DOWN": 108, "KEY_INSERT": 110, "KEY_DELETE": 111,
            "KEY_PLAYPAUSE": 164, "KEY_VOLUMEUP": 115, "KEY_LEFTMETA": 125,
            "KEY_FASTFORWARD": 208, "KEY_HOMEPAGE": 172, "KEY_SLEEP": 142,
        }
        for name, code in expected.items():
            self.assertEqual(keymap.key_code(name), code, name)

    def test_required_names_present(self):
        names = [*string.ascii_uppercase, *string.digits, *(f"F{n}" for n in range(1, 13))]
        names += (
            "MINUS EQUAL LEFTBRACE RIGHTBRACE BACKSLASH SEMICOLON APOSTROPHE GRAVE COMMA "
            "DOT SLASH ENTER ESC BACKSPACE DELETE TAB SPACE HOME END PAGEUP PAGEDOWN "
            "INSERT UP DOWN LEFT RIGHT LEFTCTRL RIGHTCTRL LEFTSHIFT RIGHTSHIFT LEFTALT "
            "RIGHTALT LEFTMETA CAPSLOCK PLAYPAUSE NEXTSONG PREVIOUSSONG REWIND "
            "FASTFORWARD STOPCD VOLUMEUP VOLUMEDOWN MUTE BACK FORWARD REFRESH HOMEPAGE SLEEP"
        ).split()
        self.assertEqual({f"KEY_{n}" for n in names} - KEY_CODES.keys(), set())

    @unittest.skipUnless(HEADER.exists(), "kernel headers not installed")
    def test_every_code_matches_the_kernel_header(self):
        defines = dict(
            re.findall(r"^#define\s+((?:KEY|BTN)_\w+)\s+(0x[0-9a-f]+|\d+)",
                       HEADER.read_text(), re.M)
        )
        ours = dict(KEY_CODES)
        ours.update({f"BTN_{k.upper()}": v for k, v in BUTTON_CODES.items()})
        for name, code in ours.items():
            self.assertEqual(code, int(defines[name], 0), name)

    def test_buttons(self):
        self.assertEqual(
            [keymap.button_code(n) for n in ("left", "right", "middle")],
            [0x110, 0x111, 0x112],
        )

    def test_unknown_names_raise(self):
        with self.assertRaises(KeyError):
            keymap.key_code("KEY_NOPE")
        with self.assertRaises(KeyError):
            keymap.button_code("side")


class TextToStrokesTest(unittest.TestCase):
    def test_letters_and_digits(self):
        self.assertEqual(
            text_to_strokes("aZ10"),
            [stroke("KEY_A"), stroke("KEY_Z", True), stroke("KEY_1"), stroke("KEY_0")],
        )

    def test_shifted_symbols(self):
        self.assertEqual(
            text_to_strokes('!?_"~'),
            [stroke(n, True) for n in
             ("KEY_1", "KEY_SLASH", "KEY_MINUS", "KEY_APOSTROPHE", "KEY_GRAVE")],
        )

    def test_whitespace(self):
        self.assertEqual(
            text_to_strokes(" \n\t"),
            [stroke("KEY_SPACE"), stroke("KEY_ENTER"), stroke("KEY_TAB")],
        )

    def test_all_printable_ascii_is_supported_and_distinct(self):
        printable = "".join(map(chr, range(32, 127)))
        self.assertEqual(len(set(text_to_strokes(printable))), 95)

    def test_unsupported_characters_are_skipped(self):
        self.assertEqual(text_to_strokes("é\r€😀\x00a"), [stroke("KEY_A")])
        self.assertEqual(text_to_strokes(""), [])


if __name__ == "__main__":
    unittest.main()
