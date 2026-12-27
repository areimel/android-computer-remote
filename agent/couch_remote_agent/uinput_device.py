"""Input backends: a real virtual device through /dev/uinput, and a logging stand-in."""

from __future__ import annotations

import fcntl
import logging
import os
import struct
import time

from .backend import InputBackend
from .keymap import BUTTON_CODES, KEY_CODES

log = logging.getLogger("couch_remote_agent.input")

UINPUT_PATH = "/dev/uinput"
DEVICE_NAME = b"Couch Remote virtual input"

# linux/input-event-codes.h and linux/input.h
EV_SYN, EV_KEY, EV_REL = 0x00, 0x01, 0x02
SYN_REPORT = 0
REL_X, REL_Y, REL_HWHEEL, REL_WHEEL = 0x00, 0x01, 0x06, 0x08
BUS_VIRTUAL = 0x06
ABS_CNT = 0x40
VENDOR_ID, PRODUCT_ID, VERSION = 0x1209, 0x0001, 1

# struct layouts, native sizes
INPUT_EVENT = struct.Struct("llHHi")  # timeval, type, code, value
UINPUT_SETUP = struct.Struct("HHHH80sI")  # input_id, name, ff_effects_max
UINPUT_USER_DEV = struct.Struct(f"80sHHHHI{4 * ABS_CNT}i")  # legacy setup

# asm-generic/ioctl.h
_IOC_NONE, _IOC_WRITE = 0, 1


def _ioc(direction: int, type_: str, nr: int, size: int) -> int:
    return (direction << 30) | (size << 16) | (ord(type_) << 8) | nr


def _io(type_: str, nr: int) -> int:
    return _ioc(_IOC_NONE, type_, nr, 0)


def _iow(type_: str, nr: int, size: int) -> int:
    return _ioc(_IOC_WRITE, type_, nr, size)


# linux/uinput.h
_INT = struct.calcsize("i")
UI_DEV_CREATE = _io("U", 1)
UI_DEV_DESTROY = _io("U", 2)
UI_DEV_SETUP = _iow("U", 3, UINPUT_SETUP.size)
UI_SET_EVBIT = _iow("U", 100, _INT)
UI_SET_KEYBIT = _iow("U", 101, _INT)
UI_SET_RELBIT = _iow("U", 102, _INT)


class UinputUnavailable(Exception):
    """The virtual input device could not be created."""


def pack_event(type_: int, code: int, value: int) -> bytes:
    """One struct input_event; the kernel fills in the time."""
    return INPUT_EVENT.pack(0, 0, type_, code, value)


def _code_name(code: int) -> str:
    return _CODE_NAMES.get(code, str(code))


_CODE_NAMES = {code: name for name, code in KEY_CODES.items()}
_CODE_NAMES.update({code: f"BTN_{name.upper()}" for name, code in BUTTON_CODES.items()})


class _HeldKeys:
    """Held-key tracking shared by both backends. Subclasses implement key()."""

    def __init__(self) -> None:
        self._held: dict[int, None] = {}  # insertion-ordered set

    def _track(self, code: int, down: bool) -> None:
        if down:
            self._held[code] = None
        else:
            self._held.pop(code, None)

    def release_all(self) -> None:
        """Release held keys, most recently pressed first."""
        for code in reversed(list(self._held)):
            self.key(code, False)


class DryRunBackend(_HeldKeys):
    """InputBackend that logs and records calls instead of injecting them."""

    def __init__(self) -> None:
        super().__init__()
        self.events: list[tuple] = []
        self._closed = False

    def key(self, code: int, down: bool) -> None:
        self._track(code, down)
        self.events.append(("key", code, down))
        log.info("key %s %s", _code_name(code), "down" if down else "up")

    def move(self, dx: int, dy: int) -> None:
        self.events.append(("move", dx, dy))
        log.info("move dx=%d dy=%d", dx, dy)

    def scroll(self, dx: int, dy: int) -> None:
        self.events.append(("scroll", dx, dy))
        log.info("scroll dx=%d dy=%d", dx, dy)

    def release_all(self) -> None:
        super().release_all()
        self.events.append(("release_all",))
        log.info("release_all")

    def close(self) -> None:
        if not self._closed:
            self.release_all()
            self._closed = True


class UinputBackend(_HeldKeys):
    """InputBackend that creates a virtual keyboard and mouse through uinput."""

    SETTLE_SECONDS = 0.3  # lets the compositor pick up the new device

    def __init__(self, path: str = UINPUT_PATH) -> None:
        super().__init__()
        self._fd: int | None = None
        try:
            self._fd = os.open(path, os.O_WRONLY | os.O_NONBLOCK)
            self._create_device()
        except OSError as error:
            if self._fd is not None:
                os.close(self._fd)
                self._fd = None
            raise UinputUnavailable(
                f"Cannot use {path}: {error.strerror or error}. "
                "Run agent/install.sh to install the udev rule that grants access "
                "(then log out and back in), and check the uinput module is loaded "
                "(sudo modprobe uinput). Use --dry-run to run without it."
            ) from error
        time.sleep(self.SETTLE_SECONDS)

    def _create_device(self) -> None:
        for event_type in (EV_SYN, EV_KEY, EV_REL):
            fcntl.ioctl(self._fd, UI_SET_EVBIT, event_type)
        for code in (*KEY_CODES.values(), *BUTTON_CODES.values()):
            fcntl.ioctl(self._fd, UI_SET_KEYBIT, code)
        for axis in (REL_X, REL_Y, REL_WHEEL, REL_HWHEEL):
            fcntl.ioctl(self._fd, UI_SET_RELBIT, axis)

        ids = (BUS_VIRTUAL, VENDOR_ID, PRODUCT_ID, VERSION)
        try:
            fcntl.ioctl(self._fd, UI_DEV_SETUP, UINPUT_SETUP.pack(*ids, DEVICE_NAME, 0))
        except OSError:
            # Kernels older than 4.5 only take the written struct uinput_user_dev.
            abs_ranges = (0,) * (4 * ABS_CNT)
            os.write(self._fd, UINPUT_USER_DEV.pack(DEVICE_NAME, *ids, 0, *abs_ranges))
        fcntl.ioctl(self._fd, UI_DEV_CREATE)

    def _emit(self, *events: tuple[int, int, int]) -> None:
        """Write the events of one logical action, followed by SYN_REPORT."""
        if self._fd is None:
            return
        for event in (*events, (EV_SYN, SYN_REPORT, 0)):
            os.write(self._fd, pack_event(*event))

    def key(self, code: int, down: bool) -> None:
        self._emit((EV_KEY, code, int(down)))
        self._track(code, down)

    def move(self, dx: int, dy: int) -> None:
        self._emit_rel((REL_X, dx), (REL_Y, dy))

    def scroll(self, dx: int, dy: int) -> None:
        # REL_WHEEL is positive when scrolling up, the opposite of our dy.
        self._emit_rel((REL_HWHEEL, dx), (REL_WHEEL, -dy))

    def _emit_rel(self, *axes: tuple[int, int]) -> None:
        events = [(EV_REL, axis, value) for axis, value in axes if value]
        if events:
            self._emit(*events)

    def close(self) -> None:
        if self._fd is None:
            return
        try:
            self.release_all()
            fcntl.ioctl(self._fd, UI_DEV_DESTROY)
        finally:
            os.close(self._fd)
            self._fd = None


def create_backend(dry_run: bool) -> InputBackend:
    """DryRunBackend if dry_run, else a UinputBackend (may raise UinputUnavailable)."""
    return DryRunBackend() if dry_run else UinputBackend()
