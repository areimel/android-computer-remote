"""Command line entry point: python3 -m couch_remote_agent."""

from __future__ import annotations

import argparse
import asyncio
import logging
import signal
import sys
from pathlib import Path

from . import __version__, auth, config as config_module
from .server import AgentServer
from .uinput_device import UinputUnavailable, create_backend

log = logging.getLogger("couch_remote_agent")


def _port(value: str) -> int:
    port = int(value)
    if not 0 <= port <= 65535:
        raise argparse.ArgumentTypeError("port must be from 0 to 65535")
    return port


def _parse_args(argv: list[str] | None) -> argparse.Namespace:
    parser = argparse.ArgumentParser(prog="couch_remote_agent", description="Couch Remote PC agent")
    parser.add_argument("--dry-run", action="store_true", help="log input instead of injecting it")
    parser.add_argument("--show-token", action="store_true", help="print the pairing token and exit")
    parser.add_argument("--port", type=_port, help="listen on this port instead of the config's")
    parser.add_argument("--bind", help="listen on this address instead of the config's")
    parser.add_argument("--config", type=Path, help="path to config.json")
    parser.add_argument("-v", "--verbose", action="store_true", help="debug logging")
    return parser.parse_args(argv)


async def _run(args: argparse.Namespace, config: config_module.Config, backend) -> None:
    stop = asyncio.Event()
    loop = asyncio.get_running_loop()
    for signum in (signal.SIGINT, signal.SIGTERM):
        loop.add_signal_handler(signum, stop.set)

    server = AgentServer(config, backend, dry_run=args.dry_run)
    bind = config.bind if args.bind is None else args.bind
    port = await server.start(bind, args.port)
    token = auth.format_token(config.token) if sys.stdout.isatty() else "run with --show-token"
    mode = " (dry run)" if args.dry_run else ""
    print(f"Couch Remote agent {__version__}{mode}")
    print(f"listening on {bind}:{port}")
    print(f"token: {token}", flush=True)
    try:
        await stop.wait()
    finally:
        log.info("shutting down")
        await server.stop()


def main(argv: list[str] | None = None) -> int:
    args = _parse_args(argv)
    logging.basicConfig(
        level=logging.DEBUG if args.verbose else logging.INFO,
        format="%(levelname)s %(name)s: %(message)s",
    )
    try:
        config = config_module.load_or_create(args.config)
    except config_module.ConfigError as exc:
        print(exc, file=sys.stderr)
        return 1
    if args.show_token:
        print(auth.format_token(config.token))
        return 0
    try:
        backend = create_backend(args.dry_run)
    except UinputUnavailable as exc:
        print(exc, file=sys.stderr)
        return 2
    try:
        asyncio.run(_run(args, config, backend))
    except OSError as exc:  # most often: port already in use
        print(f"agent stopped: {exc}", file=sys.stderr)
        return 1
    finally:
        backend.close()
    return 0


if __name__ == "__main__":
    sys.exit(main())
