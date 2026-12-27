# Couch Remote

Android app (Kotlin, Jetpack Compose) that controls a Linux PC like a TV remote, plus touchpad and keyboard. A pure-stdlib Python agent on the PC receives commands over TCP (LAN or Tailscale) and injects input through `/dev/uinput`.

Read `PRD.md` first (scope, requirements, skin briefs). Wire format: `docs/protocol.md`. Design: `docs/superpowers/specs/2026-12-27-couch-remote-design.md`.

## Stack

- App: Kotlin 2.5, Jetpack Compose, Material 3, DataStore, coroutines. minSdk 26, targetSdk 36, compileSdk 37.2. JSON is `org.json` (real library added for JVM unit tests). No other libraries without a reason.
- Agent: Python 3.10+, standard library only (asyncio, fcntl, struct, hmac). Tests use the stdlib `unittest` (no pytest needed).
- Versions live in `gradle/libs.versions.toml`.

## Layout

App, under `app/src/main/java/com/areimel/couchremote/`:

- `protocol/`: `RemoteCommand` (what goes on the wire), `Keys` (evdev key names), `CommandJson` (encode/decode), `Pairing` (canonical token, HMAC).
- `connection/`: `RemoteLink` interface; `TcpRemoteLink` (socket, ping); `DemoLink` (no PC); `ConnectionController` (retry and state); `Outbox` (move coalescing, text splitting before commands go out).
- `remote/`: `RemoteAction` (what the user did, plus the `RemoteScope` interface a skin can reach), `ActionMap` (actions → commands; the only place that picks keys).
- `ui/controls/`: shared controls such as `DPad`, `RemoteButton`, `Rocker`, `Touchpad`, `KeyboardSheet`, `KeyboardKeyRow`, `Haptics`. `KeyPress.kt` holds `remoteKeyPress`, the press, release and repeat gesture every key uses. Pure logic, JVM-tested: `DPadGeometry` (which D-pad direction a finger is in), `TouchpadGestures` (tap, drag, scroll and two-finger gestures), `KeyboardTextDiff` (what to send when the keyboard sheet's text changes: Backspaces plus typeable characters). `ControlsPreview.kt` holds throwaway preview styles.
- `skin/`: `RemoteSkin`, `SkinStyle`, `SkinTheme`, `SkinRegistry`, and one file per skin (`SlateSkin.kt`, `GrapeSkin.kt`, `ClassicSkin.kt`).
- `settings/`: saved computers and chosen skin (`SettingsStore`, DataStore), `ComputerJson`, `ConnectScreen`, `ComputerEditor`, `ComputerForm` (the add/edit rules), `ComputerCard`, `ConnectTheme`.
- `ui/`: `AppViewModel` (settings + connection + `ActionMap`), `CouchRemoteRoot` (connect screen or remote screen), `RemoteScreen`, `RemoteTopBar`, `ConnectionStatus`, `SkinPicker`, `SleepDialog`, `DemoLog`. Root: `MainActivity` (phone volume keys), `CouchRemoteApp`, `AppContainer`.
- `skin/SkinPreview.kt`: the shared `@Preview` harness for skins.
- Tests: `app/src/test/` (JVM), mirroring the main packages.

Agent, under `agent/`:

- `couch_remote_agent/`: `protocol.py`, `auth.py` (token format, HMAC), `keymap.py`, `backend.py` (the `InputBackend` interface), `uinput_device.py`, `actions.py` (shortcuts, suspend), `config.py` (load and validate the config; `allow_lan` defaults to `false`), `server.py` (peer check, pairing, dispatch), `__main__.py`.
- `install.sh`, `uninstall.sh`, `couch-remote-agent.service`, `tests/`.
- User-facing setup is in `docs/setup-guide.md`.

## Codebase rules

1. **One command path:** skin/control → `RemoteAction` → `ActionMap` → `RemoteCommand` → `RemoteLink`. Skins and controls never build a `RemoteCommand`, name a key, or touch a socket. One exception: the keyboard sheet (`ui/controls/Keyboard*.kt`) names keys from `Keys` for `RemoteAction.KeyStroke`, because typing a specific key is its job.
2. **`ActionMap` is the only place** that decides which keys an action sends.
3. **Numeric key codes live only in `agent/couch_remote_agent/keymap.py`.** The app sends names from `Keys.kt`.
4. **Protocol changes start in `docs/protocol.md`,** then both sides.
5. **Looks live only in a skin's `SkinStyle`.** Controls read `LocalSkinStyle` (or a `KeyStyle` passed in) and never hard-code a colour, shape or font. A skin file may define extra `KeyStyle`s of its own.
6. **A skin is one file** plus one line in `SkinRegistry` (a second `<Name>SkinSections.kt` is fine when one file would pass the size limit). What every skin needs identically lives once in `skin/` (`SkinActions.kt`, `SkinPreview.kt`). If a skin needs something a control can't do, extend the control for everyone; don't copy it into the skin.
7. **The agent has no pip dependencies.** It must install on a machine we can't debug.
8. **Security:** pairing is mandatory; the app can only name shortcuts, never send commands; the agent validates and clamps every field.
9. **DRY, sensibly:** look for an existing control or helper before writing one; extract on the third real repeat, not before; don't merge things that only look alike. Keep files under roughly 300 to 400 lines and split by responsibility.
10. No brand names or logos of real remotes anywhere in the UI.

## Commands

Run from the repo root.

```bash
./gradlew testDebugUnitTest          # Kotlin unit tests
./gradlew assembleDebug              # app/build/outputs/apk/debug/app-debug.apk
python3 -m unittest discover -s agent/tests -t agent   # agent tests
cd agent && python3 -m couch_remote_agent --dry-run   # agent that logs instead of injecting
cd agent && python3 -m couch_remote_agent --show-token
```

The emulator reaches an agent on the build machine at `10.0.2.2:47600`.

## Verified or not

Do not claim something works on real hardware unless it is listed here as verified.

- Verified in the Android 15 emulator against the agent in `--dry-run` on the build machine (2026-12-27): pairing, wrong-code refusal, every control in all three skins producing the expected agent log lines, touchpad move/tap/tap-drag, keyboard typing with sticky modifiers, shortcuts, sleep confirmation, phone volume keys, skin choice and auto-connect surviving a restart, automatic reconnect after the agent restarts, demo mode, a second client taking over (the app shows "In use on another device" and does not fight back), and tap-then-drag sending movement before the button press.
- Not yet verified: real input injection through `/dev/uinput` (the dry-run backend logs instead), `install.sh`, pop-os, the Pixel 8, behaviour over Tailscale, two-finger touchpad gestures (the emulator test used single touches), touchpad feel and tuning.

## Testing notes

- This machine has 13 GB of RAM: Gradle and the emulator together can freeze it. Build, run `./gradlew --stop`, then start the emulator with `-memory 1536 -cores 2`. Add `-no-snapshot`: the headless emulator (`-no-window -gpu swiftshader_indirect`) segfaults when it loads a saved snapshot.
- Restart a running dry-run agent after changing agent code; a stale agent fails pairing in confusing ways.
