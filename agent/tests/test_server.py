import asyncio
import json
import unittest
from unittest import mock

from couch_remote_agent import auth, config, keymap
from couch_remote_agent.server import AgentServer
from couch_remote_agent.uinput_device import DryRunBackend

TOKEN = "K7QM2XPDR4TNW9HB"
CONFIG = config.Config(
    47600, "127.0.0.1", TOKEN,
    (config.Shortcut("browser", "Browser", ("secret-browser", "--flag")),),
)


def code(name):
    return keymap.key_code(name)


def down(c):
    return ("key", c, True)


def up(c):
    return ("key", c, False)


class Client:
    def __init__(self, reader, writer):
        self.reader, self.writer = reader, writer

    async def send(self, **message):
        self.writer.write(json.dumps(message).encode() + b"\n")
        await self.writer.drain()

    async def recv(self):
        line = await asyncio.wait_for(self.reader.readline(), 5)
        return json.loads(line) if line else None

    async def closed(self):
        try:
            return await asyncio.wait_for(self.reader.read(), 5) == b""
        except ConnectionError:
            return True

    async def sync(self):
        """Commands have no reply; a pong proves the earlier ones were handled."""
        await self.send(type="ping")
        reply = await self.recv()
        assert reply == {"type": "pong"}, reply


class ServerTest(unittest.IsolatedAsyncioTestCase):
    async def asyncSetUp(self):
        self.backend = DryRunBackend()
        self.server = AgentServer(CONFIG, self.backend, dry_run=True)
        self.server.bad_token_delay = 0.05
        self.port = await self.server.start(port=0)
        self.addAsyncCleanup(self.server.stop)

    async def connect(self):
        client = Client(*await asyncio.open_connection("127.0.0.1", self.port))
        self.addCleanup(client.writer.close)
        challenge = await client.recv()
        self.assertEqual(challenge["type"], "challenge")
        client.nonce = challenge["nonce"]
        return client

    async def pair(self):
        client = await self.connect()
        client_nonce = "c" * 32
        await client.send(
            type="auth", mac=auth.expected_mac(TOKEN, client.nonce), nonce=client_nonce, client="test"
        )
        client.ready = await client.recv()
        self.assertEqual(client.ready["type"], "ready")
        self.assertEqual(
            client.ready["proof"], auth.agent_proof(TOKEN, client.nonce, client_nonce)
        )
        return client

    async def events_for(self, client, **message):
        self.backend.events.clear()
        await client.send(**message)
        await client.sync()
        return list(self.backend.events)

    async def test_ready_lists_names_and_labels_only(self):
        client = await self.pair()
        self.assertEqual(client.ready["shortcuts"], [{"name": "browser", "label": "Browser"}])
        self.assertTrue(client.ready["host"])

    async def test_bad_token(self):
        client = await self.connect()
        await client.send(type="auth", mac=auth.expected_mac("AAAAAAAA", client.nonce), nonce="cccccccccccccccccccccccccccccccc")
        self.assertEqual((await client.recv())["code"], "bad_token")
        self.assertTrue(await client.closed())

    async def test_command_before_auth(self):
        client = await self.connect()
        await client.send(type="key", name="KEY_A")
        self.assertEqual((await client.recv())["code"], "not_paired")
        self.assertTrue(await client.closed())
        self.assertEqual(self.backend.events, [])

    async def test_auth_timeout(self):
        self.server.auth_timeout = 0.05
        client = await self.connect()
        self.assertTrue(await client.closed())

    async def test_keys_buttons_and_combo(self):
        client = await self.pair()
        a, alt, tab = code("KEY_A"), code("KEY_LEFTALT"), code("KEY_TAB")
        left = keymap.button_code("left")
        cases = [
            (dict(type="key", name="KEY_A"), [down(a), up(a)]),
            (dict(type="key", name="KEY_A", action="down"), [down(a)]),
            (dict(type="key", name="KEY_A", action="up"), [up(a)]),
            (dict(type="button", name="left"), [down(left), up(left)]),
            (dict(type="combo", names=["KEY_LEFTALT", "KEY_TAB"]),
             [down(alt), down(tab), up(tab), up(alt)]),
        ]
        for message, expected in cases:
            with self.subTest(message=message):
                self.assertEqual(await self.events_for(client, **message), expected)

    async def test_text_is_typed_but_never_logged(self):
        client = await self.pair()
        shift, a, b = code("KEY_LEFTSHIFT"), code("KEY_A"), code("KEY_B")
        with self.assertLogs("couch_remote_agent", "DEBUG") as logs:
            events = await self.events_for(client, type="text", value="Ab")
        self.assertEqual(events, [down(shift), down(a), up(a), up(shift), down(b), up(b)])
        self.assertIn("text (2 chars)", "\n".join(logs.output))
        self.assertNotIn("'Ab'", "\n".join(logs.output))

    async def test_move_and_scroll_clamped(self):
        client = await self.pair()
        self.assertEqual(await self.events_for(client, type="move", dx=5, dy=-9999), [("move", 5, -2000)])
        self.assertEqual(await self.events_for(client, type="scroll", dx=999, dy=1), [("scroll", 50, 1)])

    async def test_shortcut_and_power_only_log_in_dry_run(self):
        client = await self.pair()
        with mock.patch("subprocess.Popen") as popen, self.assertLogs("couch_remote_agent") as logs:
            await client.send(type="shortcut", name="browser")
            await client.send(type="power", action="suspend")
            await client.sync()
        popen.assert_not_called()
        self.assertIn(
            "INFO:couch_remote_agent:shortcut browser -> ['secret-browser', '--flag']", logs.output
        )
        self.assertIn("INFO:couch_remote_agent:power suspend", logs.output)

    async def test_unknown_shortcut(self):
        client = await self.pair()
        await client.send(type="shortcut", name="rm")
        self.assertEqual((await client.recv())["code"], "unknown_shortcut")
        await client.sync()

    async def test_bad_messages_are_not_fatal(self):
        client = await self.pair()
        for line in (b"junk\n", b'{"type":"nope"}\n', b'{"type":"key","name":"KEY_NOPE"}\n',
                     b'{"type":"combo","names":["KEY_A","KEY_NOPE"]}\n',
                     b'{"type":"auth","mac":"00"}\n'):
            with self.subTest(line=line):
                client.writer.write(line)
                self.assertEqual((await client.recv())["code"], "bad_message")
        await client.sync()
        self.assertEqual(self.backend.events, [])

    async def test_over_long_line_closes(self):
        client = await self.pair()
        client.writer.write(b"x" * 9000 + b"\n")
        self.assertTrue(await client.closed())

    async def test_second_client_replaces_first(self):
        first = await self.pair()
        await first.send(type="key", name="KEY_A", action="down")
        await first.sync()
        second = await self.pair()
        # The first client is told why before its connection closes.
        self.assertEqual((await first.recv())["code"], "replaced")
        self.assertTrue(await first.closed())
        self.assertIn(("release_all",), self.backend.events)
        # The old connection finishing must not release the new client's keys.
        self.backend.events.clear()
        await second.send(type="key", name="KEY_B", action="down")
        await second.sync()
        await asyncio.sleep(0.05)
        self.assertNotIn(("release_all",), self.backend.events)

    async def test_unpaired_connection_does_not_release_keys(self):
        client = await self.pair()
        await client.send(type="key", name="KEY_A", action="down")
        stranger = await self.connect()
        await stranger.send(type="ping")
        self.assertEqual((await stranger.recv())["code"], "not_paired")
        self.assertTrue(await stranger.closed())
        await client.sync()
        self.assertNotIn(("release_all",), self.backend.events)

    async def test_disconnect_releases_held_keys(self):
        client = await self.pair()
        await client.send(type="key", name="KEY_A", action="down")
        await client.sync()
        client.writer.close()
        for _ in range(100):
            if ("release_all",) in self.backend.events:
                break
            await asyncio.sleep(0.01)
        self.assertEqual(self.backend.events[-1], ("release_all",))

    async def test_stop_with_client_connected(self):
        client = await self.pair()
        await asyncio.wait_for(self.server.stop(), 5)
        self.assertTrue(await client.closed())

    async def test_one_host_cannot_hold_many_unpaired_connections(self):
        held = [await self.connect() for _ in range(4)]
        extra = Client(*await asyncio.open_connection("127.0.0.1", self.port))
        self.addCleanup(extra.writer.close)
        self.assertTrue(await extra.closed())  # refused before any challenge
        # A paired client does not count against the limit, and pairing still works after.
        for client in held:
            client.writer.close()
        await asyncio.sleep(0.1)
        await self.pair()

    async def test_silent_client_is_dropped_and_its_keys_released(self):
        self.server.idle_timeout = 0.2
        client = await self.pair()
        await client.send(type="button", name="left", action="down")
        await client.sync()
        self.backend.events.clear()
        self.assertTrue(await client.closed())
        self.assertIn(("release_all",), self.backend.events)


class PeerAllowedTest(unittest.TestCase):
    def test_default_allows_only_loopback_and_tailscale(self):
        from couch_remote_agent.server import peer_allowed

        for host in ("127.0.0.1", "::1", "100.100.100.100", "fd7a:115c:a1e0::1", "::ffff:127.0.0.1"):
            self.assertTrue(peer_allowed(host, False), host)
        for host in ("192.168.1.20", "10.0.0.5", "8.8.8.8", "100.128.0.1", "fe80::1%eth0", "junk"):
            self.assertFalse(peer_allowed(host, False), host)

    def test_allow_lan_accepts_everything(self):
        from couch_remote_agent.server import peer_allowed

        self.assertTrue(peer_allowed("192.168.1.20", True))


if __name__ == "__main__":
    unittest.main()
