"""The seam between the server and whatever injects input.

Implementations live in uinput_device.py: UinputBackend (real) and DryRunBackend (logs only).
The server only ever talks to this interface, with numeric evdev codes from keymap.py.
"""

from __future__ import annotations

from typing import Protocol


class InputBackend(Protocol):
    def key(self, code: int, down: bool) -> None:
        """Press or release a keyboard key or mouse button by evdev code."""

    def move(self, dx: int, dy: int) -> None:
        """Move the pointer by a relative amount in pixels."""

    def scroll(self, dx: int, dy: int) -> None:
        """Scroll by wheel notches. Positive dy scrolls the page down, positive dx right."""

    def release_all(self) -> None:
        """Release every key and button currently held. Called when a client drops."""

    def close(self) -> None:
        """Release everything and destroy the virtual device."""
