# Couch Remote protocol (version 1)

This file is the single source of truth for what the app and the PC agent say to each other. Change it first, then the code: `agent/couch_remote_agent/protocol.py` and `app/.../protocol/CommandJson.kt`.

## Transport

- TCP, default port **47600**, `TCP_NODELAY` on both ends.
- Each message is one JSON object on one line, UTF-8, ended by `\n`.
- A line longer than 8192 bytes is a protocol error; the agent closes the connection.
- Every message has a string field `type`. Unknown fields are ignored.
- The agent serves one paired client at a time. A new client that pairs successfully replaces the old one.

## Pairing token

The agent creates a token on first run: 16 characters from `ABCDEFGHJKLMNPQRSTUVWXYZ23456789` (no `I`, `O`, `0`, `1`), which is 80 bits. It is shown to the user in groups of four: `XXXX-XXXX-XXXX-XXXX`. The length matters: someone who records a handshake on plain WiFi can test guesses offline, so the token must be too long to guess.

**Canonical form:** uppercase, with spaces and dashes removed. Both sides use the canonical form as the HMAC key. The app canonicalises whatever the user types.

## Handshake

1. The client connects. The agent sends:
   ```json
   {"type":"challenge","nonce":"<32 hex chars>","protocol":1,"agent":"0.1.0"}
   ```
2. The client replies within 10 seconds:
   ```json
   {"type":"auth","mac":"<hex>","nonce":"<32 hex chars>","client":"Pixel 8"}
   ```
   - `mac` = lowercase hex of HMAC-SHA256 with key = canonical token (UTF-8 bytes) and message = `client:<agent nonce>` (UTF-8 bytes). The client refuses to sign a challenge whose nonce is not 16 to 128 lowercase hex characters.
   - `nonce` = the client's own fresh random value (16 to 128 letters and digits; the app sends 32 hex characters). Required.
   - `client` is a display name, optional.
3. The agent compares in constant time and answers with one of:
   ```json
   {"type":"ready","host":"pop-os","proof":"<hex>","shortcuts":[{"name":"browser","label":"Browser"}]}
   ```
   ```json
   {"type":"error","code":"bad_token","message":"Pairing token did not match."}
   ```
   After `bad_token` the agent waits 1 second, then closes. Any message other than a valid `auth` before pairing gets `error` code `not_paired` and the connection is closed.
4. The client checks `proof` in constant time before sending anything else: `proof` = lowercase hex of HMAC-SHA256 with key = canonical token and message = `agent:<agent nonce>:<client nonce>`. If it does not match, the peer is not the paired agent; the client disconnects and reports a pairing failure. This stops an impostor that accepts any client from collecting what the user types.

The token never crosses the network. The rest of the session is neither encrypted nor signed: on Tailscale the tunnel does both, but on plain WiFi someone on the same network could read the keystrokes or take over a paired session. For that reason the agent only accepts Tailscale and local peers unless `allow_lan` is set (see Agent config).

## Commands (client → agent, after `ready`)

Commands get no reply unless stated. A command the agent cannot parse gets a non-fatal `{"type":"error","code":"bad_message","message":"..."}` and the connection stays open.

| `type` | Fields | Meaning |
|---|---|---|
| `key` | `name` (string), `action` (`tap`\|`down`\|`up`, default `tap`) | One key. `tap` is down then up. |
| `combo` | `names` (1 to 6 strings) | Press in order, release in reverse. `["KEY_LEFTALT","KEY_TAB"]` is Alt+Tab. |
| `text` | `value` (string, at most 1000 chars) | Type the text. Supported: printable US-layout ASCII, `\n` (Enter), `\t` (Tab). Other characters are skipped. |
| `move` | `dx`, `dy` (ints, each clamped to ±2000) | Relative pointer move in pixels. |
| `button` | `name` (`left`\|`right`\|`middle`), `action` (`tap`\|`down`\|`up`, default `tap`) | Mouse button. |
| `scroll` | `dx`, `dy` (ints, each clamped to ±50) | Wheel notches. Positive `dy` scrolls the page **down**; positive `dx` scrolls right. |
| `shortcut` | `name` (string) | Run the shortcut with this name from the agent's config. Unknown names get `error` code `unknown_shortcut`. |
| `power` | `action` (`suspend`) | Suspend the PC. |
| `ping` | none | Agent replies `{"type":"pong"}`. The app pings every 5 seconds and treats 15 seconds of silence as a lost link. |

If a paired client sends nothing for 20 seconds the agent treats it as gone and closes the connection.

When another client pairs, the agent sends the old one `{"type":"error","code":"replaced","message":"..."}` and closes its connection. A replaced client must not reconnect on its own; it waits for the user.

When a client disconnects for any reason, the agent releases every key and button that client left held.

## Key names

Key names are Linux evdev names. The agent accepts any `KEY_*` name in its table (`keymap.py`, the only place numeric codes live) and answers `bad_message` for others. The app uses these (`app/.../protocol/Keys.kt`):

- Navigation: `KEY_UP` `KEY_DOWN` `KEY_LEFT` `KEY_RIGHT` `KEY_ENTER` `KEY_ESC` `KEY_BACKSPACE` `KEY_DELETE` `KEY_TAB` `KEY_SPACE` `KEY_HOME` `KEY_END` `KEY_PAGEUP` `KEY_PAGEDOWN`
- Modifiers: `KEY_LEFTCTRL` `KEY_LEFTSHIFT` `KEY_LEFTALT` `KEY_LEFTMETA`
- Letters and function keys used in shortcuts: `KEY_F` `KEY_L` `KEY_R` `KEY_W` `KEY_F4` `KEY_F5` `KEY_F10` `KEY_F11` (the agent's table has all of `KEY_A`…`KEY_Z`, `KEY_0`…`KEY_9`, `KEY_F1`…`KEY_F12` and the punctuation keys)
- Media: `KEY_PLAYPAUSE` `KEY_NEXTSONG` `KEY_PREVIOUSSONG` `KEY_REWIND` `KEY_FASTFORWARD` `KEY_VOLUMEUP` `KEY_VOLUMEDOWN` `KEY_MUTE`
- Browser: `KEY_BACK` `KEY_FORWARD`

## Agent config

`~/.config/couch-remote/config.json`, created on first run with mode `0600`:

```json
{
  "port": 47600,
  "bind": "0.0.0.0",
  "token": "K7QM2XPDR4TNW9HB",
  "allow_lan": false,
  "shortcuts": [
    {"name": "browser", "label": "Browser", "command": ["firefox"]},
    {"name": "youtube", "label": "YouTube", "command": ["xdg-open", "https://www.youtube.com"]}
  ]
}
```

`allow_lan` (default `false`): the agent refuses connections unless they come from this machine or from a Tailscale address (`100.64.0.0/10`, `fd7a:115c:a1e0::/48`). A refused connection is closed before the challenge. Set it to `true` to accept clients on the plain local network; see the warning under Handshake first.

`command` is an argument list run without a shell. The app can only ask for a shortcut by `name`; it can never send a command line.
