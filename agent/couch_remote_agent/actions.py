"""Things the agent does besides input: run a configured shortcut, suspend the PC.

Commands come only from the config file, run without a shell. Failures are logged, never raised.
"""

from __future__ import annotations

import logging
import subprocess
import threading
from typing import Sequence

from .config import Shortcut

log = logging.getLogger("couch_remote_agent")


def run_shortcut(shortcut: Shortcut, dry_run: bool = False) -> None:
    if dry_run:
        log.info("shortcut %s -> %s", shortcut.name, list(shortcut.command))
        return
    log.info("running shortcut %s", shortcut.name)
    _spawn(shortcut.command, f"shortcut {shortcut.name}")


def suspend(dry_run: bool = False) -> None:
    log.info("power suspend")
    if not dry_run:
        _spawn(("systemctl", "suspend"), "suspend")


def _spawn(argv: Sequence[str], what: str) -> None:
    try:
        process = subprocess.Popen(
            list(argv),
            stdin=subprocess.DEVNULL,
            stdout=subprocess.DEVNULL,
            stderr=subprocess.DEVNULL,
            start_new_session=True,
        )
    except (OSError, ValueError, subprocess.SubprocessError) as exc:
        log.error("%s failed to start: %s", what, exc)
        return
    # Reap the child so it does not linger as a zombie, and report failures.
    threading.Thread(target=_reap, args=(process, what), daemon=True).start()


def _reap(process: subprocess.Popen, what: str) -> None:
    status = process.wait()
    if status != 0:
        log.warning("%s exited with status %d", what, status)
