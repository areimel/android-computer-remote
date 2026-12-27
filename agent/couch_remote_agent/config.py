"""The agent's config file: created on first run, never silently rewritten afterwards."""

from __future__ import annotations

import json
import os
import re
import shutil
import tempfile
from dataclasses import dataclass
from pathlib import Path

from . import auth

DEFAULT_PORT = 47600
DEFAULT_BIND = "0.0.0.0"
_NAME_RE = re.compile(r"[a-z0-9_-]{1,32}")
_BROWSERS = ("firefox", "google-chrome", "chromium", "chromium-browser", "brave-browser")


class ConfigError(Exception):
    pass


@dataclass(frozen=True)
class Shortcut:
    name: str
    label: str
    command: tuple[str, ...]


@dataclass(frozen=True)
class Config:
    port: int
    bind: str
    token: str  # canonical form
    shortcuts: tuple[Shortcut, ...]
    # False: only loopback and Tailscale peers may connect. The session is not encrypted,
    # so plain-LAN use (where others on the network could read or hijack it) is opt-in.
    allow_lan: bool = False


def default_path() -> Path:
    base = os.environ.get("XDG_CONFIG_HOME", "")
    root = Path(base) if os.path.isabs(base) else Path.home() / ".config"
    return root / "couch-remote" / "config.json"


def default_shortcuts() -> list[dict]:
    browser = next((b for b in _BROWSERS if shutil.which(b)), None)
    shortcuts = [
        ("browser", "Browser", [browser] if browser else ["xdg-open", "https://duckduckgo.com"]),
        ("youtube", "YouTube", ["xdg-open", "https://www.youtube.com"]),
        ("files", "Files", ["xdg-open", str(Path.home())]),
    ]
    if shutil.which("kodi"):
        shortcuts.append(("kodi", "Kodi", ["kodi"]))
    return [{"name": n, "label": lbl, "command": cmd} for n, lbl, cmd in shortcuts]


def load_or_create(path: Path | str | None = None) -> Config:
    path = Path(path) if path is not None else default_path()
    try:
        if not path.exists():
            _create(path)
        text = path.read_text(encoding="utf-8")
        _restrict(path)
    except (OSError, UnicodeDecodeError) as exc:
        raise ConfigError(f"cannot use config {path}: {exc}") from None
    try:
        return _validate(json.loads(text))
    except (ValueError, RecursionError, ConfigError) as exc:  # JSONDecodeError is a ValueError
        raise ConfigError(f"invalid config {path}: {exc}") from None


def _create(path: Path) -> None:
    if not path.parent.exists():
        path.parent.mkdir(parents=True, mode=0o700, exist_ok=True)
        path.parent.chmod(0o700)
    data = {
        "port": DEFAULT_PORT,
        "bind": DEFAULT_BIND,
        "token": auth.generate_token(),
        "allow_lan": False,
        "shortcuts": default_shortcuts(),
    }
    # Write aside, then link into place: no half-written file, and if another
    # process created the config meanwhile, its token wins.
    fd, tmp = tempfile.mkstemp(dir=path.parent, prefix=".config-")  # mode 0600
    try:
        with os.fdopen(fd, "w", encoding="utf-8") as handle:
            json.dump(data, handle, indent=2)
            handle.write("\n")
        try:
            os.link(tmp, path)
        except FileExistsError:
            pass
    finally:
        os.unlink(tmp)


def _restrict(path: Path) -> None:
    """The file holds the token: tighten it if a hand edit left it readable."""
    try:
        if path.stat().st_mode & 0o077:
            path.chmod(0o600)
    except OSError:
        pass  # not ours to change; reading it already worked


def _require(condition: object, message: str) -> None:
    if not condition:
        raise ConfigError(message)


def _validate(data: object) -> Config:
    _require(isinstance(data, dict), "top level must be a JSON object")
    port = data.get("port", DEFAULT_PORT)
    _require(type(port) is int and 1 <= port <= 65535, "'port' must be an integer from 1 to 65535")
    bind = data.get("bind", DEFAULT_BIND)
    _require(isinstance(bind, str) and bind, "'bind' must be a non-empty string")
    token = data.get("token")
    _require(
        isinstance(token, str) and auth.is_valid_token(token),
        f"'token' must be {auth.TOKEN_LENGTH} characters from {auth.TOKEN_ALPHABET}",
    )
    raw = data.get("shortcuts", [])
    _require(isinstance(raw, list), "'shortcuts' must be a list")
    shortcuts = tuple(_shortcut(i, item) for i, item in enumerate(raw))
    _require(len({s.name for s in shortcuts}) == len(shortcuts), "shortcut names must be unique")
    allow_lan = data.get("allow_lan", False)
    _require(type(allow_lan) is bool, "'allow_lan' must be true or false")
    return Config(port, bind, auth.canonical_token(token), shortcuts, allow_lan)


def _shortcut(index: int, item: object) -> Shortcut:
    where = f"shortcuts[{index}]"
    _require(isinstance(item, dict), f"{where} must be an object")
    name, label, command = item.get("name"), item.get("label"), item.get("command")
    _require(
        isinstance(name, str) and _NAME_RE.fullmatch(name),
        f"{where}.name must match [a-z0-9_-], 1 to 32 characters",
    )
    _require(isinstance(label, str) and label, f"{where}.label must be a non-empty string")
    _require(
        isinstance(command, list) and command and all(isinstance(a, str) for a in command),
        f"{where}.command must be a non-empty list of strings",
    )
    return Shortcut(name, label, tuple(command))
