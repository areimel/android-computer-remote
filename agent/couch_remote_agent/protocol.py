"""Wire format (docs/protocol.md): parse client lines, encode agent messages. No I/O.

Error messages never echo field values: a `text` command may carry a password.
"""

from __future__ import annotations

import json
from dataclasses import dataclass
from typing import Any, Iterable, Union

from . import PROTOCOL_VERSION, __version__

MAX_LINE_BYTES = 8192  # not counting the newline
MAX_COMBO_NAMES = 6
MAX_TEXT_CHARS = 1000
MOVE_LIMIT = 2000
SCROLL_LIMIT = 50
PRESS_ACTIONS = ("tap", "down", "up")
BUTTON_NAMES = ("left", "right", "middle")
POWER_ACTIONS = ("suspend",)


class ProtocolError(Exception):
    def __init__(self, code: str, message: str) -> None:
        super().__init__(message)
        self.code = code
        self.message = message


@dataclass(frozen=True)
class Auth:
    mac: str
    nonce: str  # the client's own nonce, answered by `proof` in `ready`
    client: str = ""


@dataclass(frozen=True)
class Key:
    name: str
    action: str


@dataclass(frozen=True)
class Combo:
    names: tuple[str, ...]


@dataclass(frozen=True)
class Text:
    value: str


@dataclass(frozen=True)
class Move:
    dx: int
    dy: int


@dataclass(frozen=True)
class Button:
    name: str
    action: str


@dataclass(frozen=True)
class Scroll:
    dx: int
    dy: int


@dataclass(frozen=True)
class RunShortcut:
    name: str


@dataclass(frozen=True)
class Power:
    action: str


@dataclass(frozen=True)
class Ping:
    pass


Command = Union[Auth, Key, Combo, Text, Move, Button, Scroll, RunShortcut, Power, Ping]


def _bad(message: str) -> ProtocolError:
    return ProtocolError("bad_message", message)


def _client_nonce(obj: dict) -> str:
    value = _string(obj, "nonce")
    if not 16 <= len(value) <= 128 or not value.isascii() or not value.isalnum():
        raise _bad("'nonce' must be 16 to 128 letters and digits")
    return value


def _string(obj: dict, field: str) -> str:
    value = obj.get(field)
    if not isinstance(value, str):
        raise _bad(f"'{field}' must be a string")
    return value


def _choice(obj: dict, field: str, allowed: tuple[str, ...], default: str | None = None) -> str:
    value = obj.get(field, default)
    if not isinstance(value, str) or value not in allowed:
        raise _bad(f"'{field}' must be one of: {', '.join(allowed)}")
    return value


def _clamped(obj: dict, field: str, limit: int) -> int:
    value = obj.get(field)
    if type(value) is not int:  # rejects bool, float and str
        raise _bad(f"'{field}' must be an integer")
    return max(-limit, min(limit, value))


def _key_name(value: Any) -> str:
    if not isinstance(value, str) or not value.startswith("KEY_"):
        raise _bad("key names must be strings starting with KEY_")
    return value


def _combo(obj: dict) -> Combo:
    names = obj.get("names")
    if not isinstance(names, list) or not 1 <= len(names) <= MAX_COMBO_NAMES:
        raise _bad(f"'names' must be a list of 1 to {MAX_COMBO_NAMES} key names")
    return Combo(tuple(_key_name(n) for n in names))


def _text(obj: dict) -> Text:
    value = _string(obj, "value")
    if len(value) > MAX_TEXT_CHARS:
        raise _bad(f"'value' must be at most {MAX_TEXT_CHARS} characters")
    return Text(value)


_PARSERS = {
    "auth": lambda o: Auth(
        _string(o, "mac"), _client_nonce(o), _string(o, "client") if "client" in o else ""
    ),
    "key": lambda o: Key(_key_name(o.get("name")), _choice(o, "action", PRESS_ACTIONS, "tap")),
    "combo": _combo,
    "text": _text,
    "move": lambda o: Move(_clamped(o, "dx", MOVE_LIMIT), _clamped(o, "dy", MOVE_LIMIT)),
    "button": lambda o: Button(
        _choice(o, "name", BUTTON_NAMES), _choice(o, "action", PRESS_ACTIONS, "tap")
    ),
    "scroll": lambda o: Scroll(_clamped(o, "dx", SCROLL_LIMIT), _clamped(o, "dy", SCROLL_LIMIT)),
    "shortcut": lambda o: RunShortcut(_string(o, "name")),
    "power": lambda o: Power(_choice(o, "action", POWER_ACTIONS)),
    "ping": lambda o: Ping(),
}


def parse_message(line: bytes | str) -> Command:
    """Parse one line (newline optional). Raises ProtocolError for anything invalid."""
    raw = line.encode("utf-8", "surrogatepass") if isinstance(line, str) else line
    raw = raw.removesuffix(b"\n")
    if len(raw) > MAX_LINE_BYTES:
        raise _bad("line too long")
    try:
        obj = json.loads(raw.decode("utf-8"))
    except (ValueError, RecursionError):
        raise _bad("not a valid UTF-8 JSON line") from None
    if not isinstance(obj, dict):
        raise _bad("message must be a JSON object")
    parser = _PARSERS.get(_string(obj, "type"))
    if parser is None:
        raise _bad("unknown message type")
    return parser(obj)


def _encode(message: dict) -> bytes:
    return json.dumps(message, separators=(",", ":")).encode("utf-8") + b"\n"


def encode_challenge(nonce: str) -> bytes:
    return _encode(
        {"type": "challenge", "nonce": nonce, "protocol": PROTOCOL_VERSION, "agent": __version__}
    )


def encode_ready(host: str, shortcuts: Iterable[tuple[str, str]], proof: str) -> bytes:
    """`shortcuts` is (name, label) pairs; commands are deliberately not part of this."""
    listed = [{"name": name, "label": label} for name, label in shortcuts]
    return _encode({"type": "ready", "host": host, "proof": proof, "shortcuts": listed})


def encode_error(code: str, message: str) -> bytes:
    return _encode({"type": "error", "code": code, "message": message})


def encode_pong() -> bytes:
    return _encode({"type": "pong"})
