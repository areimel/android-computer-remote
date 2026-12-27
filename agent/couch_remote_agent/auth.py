"""Pairing token and HMAC challenge-response (docs/protocol.md)."""

from __future__ import annotations

import hashlib
import hmac
import secrets

TOKEN_ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
# 16 characters of a 32-letter alphabet = 80 bits: too many to brute-force offline from a
# captured nonce and MAC on plain WiFi.
TOKEN_LENGTH = 16


def generate_token() -> str:
    return "".join(secrets.choice(TOKEN_ALPHABET) for _ in range(TOKEN_LENGTH))


def canonical_token(token: str) -> str:
    """Uppercase with spaces and dashes removed: the HMAC key on both sides."""
    return token.replace(" ", "").replace("-", "").upper()


def is_valid_token(token: str) -> bool:
    canonical = canonical_token(token)
    return len(canonical) == TOKEN_LENGTH and all(c in TOKEN_ALPHABET for c in canonical)


def format_token(token: str) -> str:
    canonical = canonical_token(token)
    return "-".join(canonical[i : i + 4] for i in range(0, len(canonical), 4))


def new_nonce() -> str:
    return secrets.token_hex(16)


def expected_mac(token: str, nonce: str) -> str:
    key = canonical_token(token).encode("utf-8")
    # "client:" keeps this apart from agent_proof, so neither side can be used to sign for the other.
    return hmac.new(key, f"client:{nonce}".encode("utf-8"), hashlib.sha256).hexdigest()


def agent_proof(token: str, agent_nonce: str, client_nonce: str) -> str:
    """What the agent sends in `ready` so the client knows the agent holds the token too."""
    key = canonical_token(token).encode("utf-8")
    message = f"agent:{agent_nonce}:{client_nonce}".encode("utf-8")
    return hmac.new(key, message, hashlib.sha256).hexdigest()


def verify(token: str, nonce: str, mac: str) -> bool:
    # Compare bytes: compare_digest raises TypeError on non-ASCII str.
    return hmac.compare_digest(
        expected_mac(token, nonce).encode("ascii"), mac.encode("utf-8", "surrogatepass")
    )
