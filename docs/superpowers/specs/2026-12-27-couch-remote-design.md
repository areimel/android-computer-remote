# Couch Remote: Android remote control for a Linux PC (MVP)

## Context

Alec wants to control the Linux PC behind his living room TV (`pop-os` on his tailnet) from his phone, TV-remote style, plus keyboard input. He uses that PC for browser streaming, a media centre app and general desktop work, so the remote needs a D-pad, media keys, a real touchpad and a keyboard. The front end must be easy to reskin, with 3 skins modelled on popular TV remotes. Target: a working, demo-ready MVP this session, verified in the emulator and then installed on his Pixel 8.

Decisions Alec made: connect through a **helper service on the PC** (not Bluetooth); demo on **emulator, then Pixel 8**; **git init, work on a feature branch**.

Found during exploration: the folder is empty and not a git repo. The sibling `../receipt-printer-android` uses Kotlin + Compose (AGP 9.5.3, Kotlin 2.5.0, compileSdk 37.2, minSdk 26) and its Gradle wrapper and `gradle/libs.versions.toml` are reused here. I cannot SSH to `pop-os`, so Alec runs the installer there himself.

## Design

### Goals, non-goals
- **Goals:** D-pad/OK/back/home, media and volume keys, touchpad (move, tap, right-click, scroll), keyboard typing, app shortcuts, 3 switchable skins, saved computers, works over LAN and Tailscale.
- **Non-goals (this session):** Bluetooth transport, auto-discovery (mDNS), Wake-on-LAN, screen mirroring, non-US keyboard layouts and non-ASCII typing, Play Store release.
- **Anti-goal:** an open port that lets anyone on the network type into the PC. Pairing is mandatory.

### Approaches considered
1. **Bluetooth HID** (phone poses as keyboard/mouse): no PC install, but same-room only, no Tailscale, untestable in the emulator. Rejected by Alec.
2. **PC helper service** (chosen): works anywhere on the tailnet, fully testable today, room for extras.
3. Both: deferred. The app's `RemoteLink` interface leaves the slot for a Bluetooth link later.

### My calls (not asked; correct me if wrong)
- **Name/package:** "Couch Remote", `com.areimel.couchremote`.
- **Agent is pure Python standard library** (3.10+), no pip packages: it writes to `/dev/uinput` directly with `fcntl`/`struct` and serves newline-delimited JSON over TCP (port 47600, `TCP_NODELAY`). Reason: I can't reach pop-os to debug a failed dependency install. uinput works on X11 and Wayland alike.
- **Pairing:** the agent generates a token on first run and prints it. The app proves it knows the token with an HMAC challenge-response, so the token never crosses the network. Traffic is otherwise unencrypted on plain LAN (Tailscale encrypts it); noted in the README.
- **"Profiles"** = the skin picker plus a list of saved computers (name, host, port, token).
- **Skins are Compose functions, not a layout config format.** Each skin is one file that arranges shared controls and supplies a style. The three remotes differ too much in structure for one declarative schema to fit without flags.
- **Phone volume buttons** control PC volume while the remote is open.
- **App shortcuts** (browser, media centre, etc.) are named commands in the agent's config file on the PC; the app can only trigger names on that list, never arbitrary commands.

### Architecture

```
phone app                                   pop-os
skin ──RemoteAction──▶ ActionMap ──RemoteCommand──▶ RemoteLink ══TCP/JSON══▶ agent ──▶ /dev/uinput
(look + layout)        (one place)                  (Tcp | Demo)             (auth, keymap, shortcuts)
```

**Agent** (`agent/couch_remote_agent/`): `protocol.py` (parse/validate messages), `auth.py` (token, HMAC), `keymap.py` (key names → evdev codes, ASCII → key+shift; the only place codes live), `uinput_device.py` (`InputBackend` interface, `UinputBackend`, `DryRunBackend`), `actions.py` (shortcut allowlist, suspend), `config.py`, `server.py` (asyncio), `__main__.py` (`--dry-run`, `--show-token`). Plus `agent/install.sh` (udev rule for `/dev/uinput`, systemd user service, prints token), `agent/tests/` (pytest).

**Protocol** (`docs/protocol.md` is the single source of truth): `hello`/`challenge`/`auth`/`ready`, then `key {name, action: tap|down|up}`, `combo {names[]}`, `text {value}`, `move {dx,dy}`, `button {name, action}`, `scroll {dx,dy}`, `shortcut {name}`, `ping`. The app sends key *names* (`KEY_UP`); only the agent knows numeric codes.

**App** (`app/src/main/java/com/areimel/couchremote/`):
- `protocol/`: `RemoteCommand` sealed class, `Key` names, JSON encoding, HMAC.
- `connection/`: `RemoteLink` interface + `LinkState`, `TcpRemoteLink`, `DemoLink` (records commands; used for previews and a "try without a PC" mode), `ConnectionController` (connect, reconnect with backoff, ping).
- `remote/`: `RemoteAction` (semantic: `DpadUp`, `Ok`, `Back`, `Home`, `PlayPause`, `VolumeUp`, `Shortcut(name)`, …) and `ActionMap` (the one place actions become commands). Skins never see keys or sockets.
- `ui/controls/`: `DPad`, `RemoteButton`, `Rocker`, `Touchpad` (+ pure gesture math), `KeyboardSheet` (+ pure text-diff logic). All read `LocalSkinStyle`.
- `skin/`: `RemoteSkin(id, name, style, content)`, `SkinStyle` (colours, shapes, type, button look, haptics), `SkinRegistry`, and one file per skin.
- `settings/`: DataStore for saved computers and chosen skin; `ConnectScreen`.
- `ui/`: `RemoteScreen` (status bar, skin picker, keyboard/touchpad toggles, hosts the active skin), app shell, `MainActivity`, `AppContainer`.

**Skins** (original designs that take notes from well-known remotes; no logos or brand names):
- **Slate** (Apple TV remote notes): slim brushed-aluminium body, one black circular clickpad whose centre is the touchpad and whose rim is the D-pad, a handful of round buttons in two columns, pill volume rocker.
- **Grape** (Roku notes): chunky matte black, bold purple plus-shaped D-pad, friendly rounded keys, a row of big colourful shortcut buttons at the bottom.
- **Classic** (traditional Samsung/LG/Sony long remote notes): dense dark grid, VOL and page rockers, red/green/yellow/blue keys, extra desktop keys (Esc, Tab, Alt+Tab, Super, fullscreen).

Adding a skin later = one new file in `skin/` plus one line in `SkinRegistry`.

## Execution

### Step 0: me, before any subagent
1. `git init`; initial commit on `main` with `.gitignore`; create `feature/mvp-remote`. Get the commit tag from `claude-session-name`.
2. Save this design as `docs/superpowers/specs/2026-12-27-couch-remote-design.md`.
3. Scaffold the Gradle project (wrapper, version catalog and `local.properties` pattern copied from `../receipt-printer-android`, minus Chaquopy), confirm `./gradlew assembleDebug` builds an empty app.
4. Write the contracts every agent codes against: `docs/protocol.md`, Kotlin `RemoteCommand`, `RemoteLink`, `RemoteAction`, `RemoteSkin`/`SkinStyle`, and Python `InputBackend`.
5. Write the three guiding docs (Alec's addition) before dispatching anyone, and point every subagent brief at them:
   - `PRD.md`: comprehensive. Problem and users, goals/non-goals/anti-goals, user stories, full feature requirements (remote controls, touchpad, keyboard, shortcuts, skins, saved computers, pairing), the three skin briefs, connection and security requirements, protocol summary, MVP acceptance criteria, known limits, and a roadmap (Bluetooth link, discovery, Wake-on-LAN, more layouts).
   - `README.md`: what it is, how it works (diagram), quick start for the PC agent and the app, build/test commands, how to add a skin, security note.
   - `CLAUDE.md`: stack and versions, folder map, codebase rules (one command path: skin → `RemoteAction` → `ActionMap` → `RemoteLink`; key codes only in `keymap.py`; style only in `SkinStyle`; protocol changes start in `docs/protocol.md`; DRY and file-size rules), commands, and what is and isn't verified on real hardware.

### Team: large, 14 subagents (Fable session → Opus, Sonnet, Haiku), 3 waves
No Opus section leads: the design and contracts above already do that job, so Opus is used once, for review. Each agent owns distinct files and does not commit; I commit the checkpoints.

| # | Wave | Model | Assignment | Owns |
|---|---|---|---|---|
| 1 | 1 | Sonnet | uinput backend, keymap, dry-run backend + tests | `agent/…/uinput_device.py`, `keymap.py` |
| 2 | 1 | Sonnet | Agent server, auth, protocol, config, shortcuts, CLI + tests | rest of `agent/couch_remote_agent/` |
| 3 | 1 | Haiku | `install.sh`, systemd unit, agent README | `agent/install.sh`, `agent/*.service`, `agent/README.md` |
| 4 | 1 | Sonnet | JSON encoding, HMAC, `TcpRemoteLink`, `DemoLink`, `ConnectionController` + tests | `protocol/`, `connection/` |
| 5 | 1 | Sonnet | `ActionMap` + tests; settings store; `ConnectScreen` and view model | `remote/ActionMap.kt`, `settings/` |
| 6 | 1 | Sonnet | `DPad`, `RemoteButton`, `Rocker` with previews | `ui/controls/` (those files) |
| 7 | 1 | Sonnet | `Touchpad` + gesture math tests | `ui/controls/Touchpad*.kt` |
| 8 | 1 | Sonnet | `KeyboardSheet` + text-diff tests | `ui/controls/Keyboard*.kt` |
| 9 | 2 | Sonnet | `RemoteScreen`, app shell, navigation, skin picker, volume keys, wiring | `ui/`, `MainActivity`, `AppContainer` |
| 10 | 2 | Sonnet | Slate skin | `skin/SlateSkin.kt` |
| 11 | 2 | Sonnet | Grape skin | `skin/GrapeSkin.kt` |
| 12 | 2 | Sonnet | Classic skin | `skin/ClassicSkin.kt` |
| 13 | 2 | Haiku | `docs/setup-guide.md` (step-by-step pop-os and phone setup, troubleshooting); refresh `README.md`/`CLAUDE.md`/`PRD.md` where the built code differs from what Step 0 wrote | docs only |
| 14 | 3 | Opus | Review: agent security (auth, input validation, shortcut allowlist), app correctness, DRY | read-only, returns findings |

Fixes from the review go to a Sonnet agent only if they are more than I can apply directly.

### Commit checkpoints (large: 5 to 10+), on `feature/mvp-remote`
1. Design spec + Gradle scaffold
2. Protocol doc, shared contracts, `PRD.md`, `README.md`, `CLAUDE.md`
3. PC agent with tests and installer
4. App protocol, connection and settings
5. Shared controls (D-pad, buttons, rocker, touchpad, keyboard)
6. Remote screen, app shell and wiring
7. Three skins
8. Setup guide and doc refresh
9. Review fixes and end-to-end verification fixes

DRY rules for all agents: search for an existing control/helper before adding one; key codes live only in `keymap.py`; action→command mapping only in `ActionMap`; colours/shapes only in a skin's `SkinStyle`; files stay under roughly 300 to 400 lines.

## Verification
1. `python3 -m pytest agent/tests` and `./gradlew testDebugUnitTest assembleDebug` pass.
2. **Emulator, end to end:** run the agent on this laptop with `--dry-run` (logs each event it would inject), start the Android 35 emulator, connect the app to `10.0.2.2:47600`, then press D-pad/media keys, drag the touchpad and type text in each skin; check the agent log shows the matching events and that a wrong token is refused. Screenshot all three skins.
3. **Real input:** if Alec approves the `sudo` step for the udev rule on this laptop, repeat once with the real uinput backend; otherwise this is first proven on pop-os.
4. **Pixel 8 + pop-os:** Alec copies `agent/` to pop-os and runs `install.sh` (prints the token); plugs in the phone; I `adb install` the APK; he adds `pop-os` with the token and drives the TV.
5. Finish with the checkpoint log, then ask about pushing and a pull request (there is no remote yet).
