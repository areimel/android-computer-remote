"""The TCP server: pairs one client at a time and turns its messages into InputBackend calls.

Logging never includes the token or what was typed.
"""

from __future__ import annotations

import asyncio
import ipaddress
import logging
import socket

from . import actions, auth, keymap, protocol
from .backend import InputBackend
from .config import Config

log = logging.getLogger("couch_remote_agent")

# Peers trusted without "allow_lan": this machine, and Tailscale's address ranges, where
# the tunnel encrypts and authenticates traffic that this protocol leaves in the clear.
TRUSTED_NETWORKS = tuple(
    ipaddress.ip_network(n) for n in ("127.0.0.0/8", "::1/128", "100.64.0.0/10", "fd7a:115c:a1e0::/48")
)


def peer_allowed(host: str, allow_lan: bool) -> bool:
    if allow_lan:
        return True
    try:
        address = ipaddress.ip_address(host.split("%")[0])
    except ValueError:
        return False
    if getattr(address, "ipv4_mapped", None):
        address = address.ipv4_mapped
    return any(address in network for network in TRUSTED_NETWORKS)


AUTH_TIMEOUT_S = 10.0
# The app pings every 5 s. A paired client silent for this long is gone, and whatever it
# left held (a mouse button mid-drag, say) is released.
IDLE_TIMEOUT_S = 20.0
# Connections that have not paired yet. One address cannot hold more than its share, so a
# single misbehaving peer cannot lock the real phone out; the total is capped as well.
MAX_UNPAIRED_PER_HOST = 4
MAX_UNPAIRED = 64
REPLACED_CLOSE_DELAY_S = 1.0
BAD_TOKEN_DELAY_S = 1.0
# Pause between typed characters so a long text cannot overrun the desktop's input buffer.
TEXT_STROKE_DELAY_S = 0.002


class AgentServer:
    def __init__(self, config: Config, backend: InputBackend, dry_run: bool = False) -> None:
        self.config = config
        self.backend = backend
        self.dry_run = dry_run
        self.auth_timeout = AUTH_TIMEOUT_S
        self.bad_token_delay = BAD_TOKEN_DELAY_S
        self.idle_timeout = IDLE_TIMEOUT_S
        self._shortcuts = {s.name: s for s in config.shortcuts}
        self._active: asyncio.StreamWriter | None = None  # the one paired client
        self._connections: dict[asyncio.StreamWriter, asyncio.Task] = {}
        self._hosts: dict[asyncio.StreamWriter, str] = {}  # peer address of each connection
        self._server: asyncio.AbstractServer | None = None

    async def start(self, host: str | None = None, port: int | None = None) -> int:
        """Listen (config values unless overridden) and return the bound port."""
        self._server = await asyncio.start_server(
            self._handle,
            self.config.bind if host is None else host,
            self.config.port if port is None else port,
            limit=protocol.MAX_LINE_BYTES,
        )
        return self._server.sockets[0].getsockname()[1]

    async def stop(self) -> None:
        if self._server is None:
            return
        self._server.close()
        tasks = list(self._connections.values())
        for writer in list(self._connections):
            writer.transport.abort()
        if tasks:
            await asyncio.wait(tasks)
        await self._server.wait_closed()
        self._server = None

    async def _handle(self, reader: asyncio.StreamReader, writer: asyncio.StreamWriter) -> None:
        self._connections[writer] = asyncio.current_task()
        peer = writer.get_extra_info("peername")
        allowed = bool(peer) and peer_allowed(peer[0], self.config.allow_lan)
        host = peer[0] if peer else ""
        self._hosts[writer] = host
        peer = f"{peer[0]}:{peer[1]}" if peer else "unknown"
        log.info("connection from %s", peer)
        try:
            unpaired = [w for w in self._connections if w is not self._active]
            from_host = sum(1 for w in unpaired if self._hosts.get(w) == host)
            if from_host > MAX_UNPAIRED_PER_HOST or len(unpaired) > MAX_UNPAIRED:
                log.warning("refused %s: too many unpaired connections", peer)
                return
            if not allowed:
                log.warning(
                    "refused %s: not a Tailscale or local address (set \"allow_lan\": true in "
                    "the config to accept plain-LAN clients)", peer,
                )
                return
            _tune_socket(writer.get_extra_info("socket"))
            if await self._pair(reader, writer, peer):
                await self._serve(reader, writer)
        except asyncio.LimitOverrunError:
            log.warning("%s sent an over-long line; closing", peer)
        except (asyncio.IncompleteReadError, ConnectionError, TimeoutError, asyncio.TimeoutError):
            pass  # the client went away
        except Exception as exc:  # e.g. the uinput device failing mid-write
            log.error("connection %s failed: %s: %s", peer, type(exc).__name__, exc)
        finally:
            # A replaced or unpaired connection holds no keys, and must not release the
            # current client's (a replaced client's were released when it was replaced).
            if self._active is writer:
                self._active = None
                self._release_all()
            del self._connections[writer]
            self._hosts.pop(writer, None)
            writer.close()
            log.info("disconnected %s", peer)

    async def _pair(self, reader, writer, peer: str) -> bool:
        nonce = auth.new_nonce()
        await _send(writer, protocol.encode_challenge(nonce))
        try:
            line = await asyncio.wait_for(reader.readuntil(b"\n"), self.auth_timeout)
        except asyncio.TimeoutError:  # not the builtin TimeoutError before 3.11
            log.warning("pairing timed out for %s", peer)
            return False
        try:
            message = protocol.parse_message(line)
        except protocol.ProtocolError:
            message = None
        if not isinstance(message, protocol.Auth):
            log.warning("pairing failed for %s: not paired", peer)
            await _send(writer, protocol.encode_error("not_paired", "Pair before sending commands."))
            return False
        if not auth.verify(self.config.token, nonce, message.mac):
            log.warning("pairing failed for %s: bad token", peer)
            await _send(
                writer, protocol.encode_error("bad_token", "Pairing token did not match.")
            )
            await asyncio.sleep(self.bad_token_delay)
            return False

        previous, self._active = self._active, writer
        if previous is not None:
            log.info("replacing the previous client")
            self._release_all()
            # Say why, so that client does not reconnect and bump this one in turn.
            try:
                previous.write(protocol.encode_error("replaced", "Another device took over."))
                previous.close()
            except Exception:
                pass
            asyncio.get_running_loop().call_later(
                REPLACED_CLOSE_DELAY_S, previous.transport.abort
            )
        log.info("paired with %s (%r)", peer, message.client[:64])
        listed = [(s.name, s.label) for s in self.config.shortcuts]
        proof = auth.agent_proof(self.config.token, nonce, message.nonce)
        await _send(writer, protocol.encode_ready(socket.gethostname(), listed, proof))
        return True

    async def _serve(self, reader, writer) -> None:
        while True:
            line = await asyncio.wait_for(reader.readuntil(b"\n"), self.idle_timeout)
            if self._active is not writer:
                return  # replaced: ignore anything still buffered
            try:
                await self._dispatch(protocol.parse_message(line), writer)
            except protocol.ProtocolError as exc:
                log.warning("rejected message: %s", exc.message)
                await _send(writer, protocol.encode_error(exc.code, exc.message))

    async def _dispatch(self, command: protocol.Command, writer) -> None:
        match command:
            case protocol.Key(name, action):
                self._press(_key_code(name), action)
            case protocol.Button(name, action):
                self._press(keymap.button_code(name), action)
            case protocol.Combo(names):
                codes = [_key_code(n) for n in names]  # all valid before pressing any
                for code in codes:
                    self.backend.key(code, True)
                for code in reversed(codes):
                    self.backend.key(code, False)
            case protocol.Text(value):
                await self._type(value, writer)
            case protocol.Move(dx, dy):
                self.backend.move(dx, dy)
            case protocol.Scroll(dx, dy):
                self.backend.scroll(dx, dy)
            case protocol.RunShortcut(name):
                shortcut = self._shortcuts.get(name)
                if shortcut is None:
                    raise protocol.ProtocolError("unknown_shortcut", "No shortcut by that name.")
                actions.run_shortcut(shortcut, dry_run=self.dry_run)
            case protocol.Power():
                actions.suspend(dry_run=self.dry_run)
            case protocol.Ping():
                await _send(writer, protocol.encode_pong())
            case _:
                raise protocol.ProtocolError("bad_message", "Already paired.")

    def _press(self, code: int, action: str) -> None:
        if action != "up":
            self.backend.key(code, True)
        if action != "down":
            self.backend.key(code, False)

    async def _type(self, value: str, writer) -> None:
        log.info("text (%d chars)", len(value))
        shift = keymap.key_code("KEY_LEFTSHIFT")
        for code, needs_shift in keymap.text_to_strokes(value):
            if self._active is not writer or writer.is_closing():
                return
            if needs_shift:
                self.backend.key(shift, True)
            self._press(code, "tap")
            if needs_shift:
                self.backend.key(shift, False)
            await asyncio.sleep(TEXT_STROKE_DELAY_S)

    def _release_all(self) -> None:
        try:
            self.backend.release_all()
        except OSError as exc:
            log.error("could not release held keys: %s", exc)


def _key_code(name: str) -> int:
    try:
        return keymap.key_code(name)
    except KeyError:
        raise protocol.ProtocolError("bad_message", "unknown key name") from None


async def _send(writer: asyncio.StreamWriter, data: bytes) -> None:
    writer.write(data)
    await writer.drain()


def _tune_socket(sock) -> None:
    """Low latency, and notice a phone that vanished so its held keys get released."""
    sock.setsockopt(socket.IPPROTO_TCP, socket.TCP_NODELAY, 1)
    sock.setsockopt(socket.SOL_SOCKET, socket.SO_KEEPALIVE, 1)
    for option, value in (("TCP_KEEPIDLE", 10), ("TCP_KEEPINTVL", 5), ("TCP_KEEPCNT", 3)):
        if hasattr(socket, option):
            sock.setsockopt(socket.IPPROTO_TCP, getattr(socket, option), value)
