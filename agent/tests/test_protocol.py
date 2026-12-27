import json
import unittest

from couch_remote_agent import protocol as p


def parse(**message):
    return p.parse_message(json.dumps(message).encode() + b"\n")


class ParseTest(unittest.TestCase):
    def test_every_command_type(self):
        cases = [
            (dict(type="auth", mac="ab", nonce="cccccccccccccccccccccccccccccccc"), p.Auth("ab", "cccccccccccccccccccccccccccccccc", "")),
            (dict(type="key", name="KEY_UP"), p.Key("KEY_UP", "tap")),
            (dict(type="combo", names=["KEY_LEFTALT", "KEY_TAB"]), p.Combo(("KEY_LEFTALT", "KEY_TAB"))),
            (dict(type="text", value="hi"), p.Text("hi")),
            (dict(type="move", dx=3, dy=-4), p.Move(3, -4)),
            (dict(type="button", name="right", action="down"), p.Button("right", "down")),
            (dict(type="scroll", dx=0, dy=2), p.Scroll(0, 2)),
            (dict(type="shortcut", name="browser"), p.RunShortcut("browser")),
            (dict(type="power", action="suspend"), p.Power("suspend")),
            (dict(type="ping", extra="ignored"), p.Ping()),
        ]
        for message, expected in cases:
            with self.subTest(message=message):
                self.assertEqual(parse(**message), expected)

    def test_clamping(self):
        self.assertEqual(parse(type="move", dx=99999, dy=-(10**30)), p.Move(2000, -2000))
        self.assertEqual(parse(type="scroll", dx=-51, dy=51), p.Scroll(-50, 50))

    def test_limits_are_inclusive(self):
        self.assertEqual(len(parse(type="text", value="a" * 1000).value), 1000)
        self.assertEqual(len(parse(type="combo", names=["KEY_A"] * 6).names), 6)
        line = b'{"type":"ping"}'.ljust(p.MAX_LINE_BYTES)
        self.assertEqual(p.parse_message(line + b"\n"), p.Ping())

    def test_invalid(self):
        bad = [
            b"", b"nonsense", b"[1]", b'"ping"', b"\xff\xfe", b"[" * 5000,
            b'{"type":"ping"}'.ljust(p.MAX_LINE_BYTES + 1),
        ]
        bad += [json.dumps(m).encode() for m in (
            {}, {"type": 1}, {"type": "reboot"},
            {"type": "key"}, {"type": "key", "name": "BTN_LEFT"},
            {"type": "key", "name": "KEY_A", "action": "hold"},
            {"type": "key", "name": "KEY_A", "action": None},
            {"type": "combo", "names": []}, {"type": "combo", "names": ["KEY_A"] * 7},
            {"type": "combo", "names": "KEY_A"}, {"type": "combo", "names": [1]},
            {"type": "text", "value": "a" * 1001}, {"type": "text", "value": 5},
            {"type": "move", "dx": True, "dy": 0}, {"type": "move", "dx": 1.5, "dy": 0},
            {"type": "move", "dx": "1", "dy": 0}, {"type": "move", "dx": 1},
            {"type": "button", "name": "side"}, {"type": "power", "action": "reboot"},
            {"type": "power"}, {"type": "shortcut"}, {"type": "auth"}, {"type": "auth", "mac": "ab"}, {"type": "auth", "mac": "ab", "nonce": "short"},
        )]
        for line in bad:
            with self.subTest(line=line[:60]):
                with self.assertRaises(p.ProtocolError) as caught:
                    p.parse_message(line)
                self.assertEqual(caught.exception.code, "bad_message")

    def test_errors_do_not_echo_text(self):
        with self.assertRaises(p.ProtocolError) as caught:
            parse(type="text", value="hunter2" * 200)
        self.assertNotIn("hunter2", caught.exception.message)


class EncodeTest(unittest.TestCase):
    def test_messages_are_single_lines(self):
        cases = [
            (p.encode_challenge("ff"), {"type": "challenge", "nonce": "ff", "protocol": 1, "agent": "0.1.0"}),
            (p.encode_ready("pop-os", [("a", "A\nB")], "ab"),
             {"type": "ready", "host": "pop-os", "proof": "ab", "shortcuts": [{"name": "a", "label": "A\nB"}]}),
            (p.encode_error("bad_token", "no"), {"type": "error", "code": "bad_token", "message": "no"}),
            (p.encode_pong(), {"type": "pong"}),
        ]
        for data, expected in cases:
            self.assertEqual(data.count(b"\n"), 1)
            self.assertTrue(data.endswith(b"\n"))
            self.assertEqual(json.loads(data), expected)


if __name__ == "__main__":
    unittest.main()
