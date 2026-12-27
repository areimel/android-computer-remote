# Couch Remote

Control a Linux PC from your Android phone like a TV remote, with a touchpad and keyboard for everything a TV remote can't do. Built for a PC that lives behind a living room TV.

- D-pad, OK, back, home, play/pause, seek, volume
- Touchpad: move, tap to click, two-finger scroll and right-click
- Type with your phone's keyboard
- One-tap shortcuts to your apps
- Three skins (Slate, Grape, Classic), and a new skin is one file
- Works over Tailscale (plain home WiFi is opt-in); paired with a code so only your phone gets in

| Slate | Grape | Classic |
|---|---|---|
| ![Slate skin](docs/screenshots/slate.png) | ![Grape skin](docs/screenshots/grape.png) | ![Classic skin](docs/screenshots/classic.png) |

> **Status: MVP.** Tested in the Android emulator against the agent's dry-run mode, which logs input instead of injecting it. Real input on a PC and use on a real phone are **not yet verified**.

## How it works

```
phone app                                         PC
skin → RemoteAction → ActionMap → RemoteCommand → RemoteLink ══ TCP, JSON lines ══▶ agent → /dev/uinput
```

A small Python agent on the PC creates a virtual keyboard and mouse. The app connects to it on port 47600, proves it knows the pairing token, and sends commands. Because the agent injects input at the kernel level, it works on X11 and Wayland and with any app. Details: [docs/protocol.md](docs/protocol.md). Requirements: [PRD.md](PRD.md).

## Quick start

For a step-by-step first setup (PC, pairing, phone, troubleshooting), see [docs/setup-guide.md](docs/setup-guide.md). The short version:

### 1. On the PC

Needs Linux with systemd and Python 3.10 or newer. No pip packages.

```bash
# copy the agent folder to the PC, then on the PC:
cd agent
./install.sh
```

The installer asks for `sudo` once (to let your user write to `/dev/uinput`), starts the agent as a user service, and prints a 16-character pairing code such as `K7QM-2XPD-R4TN-W9HB`. To see it again, run `PYTHONPATH=~/.local/share/couch-remote python3 -m couch_remote_agent --show-token` on the PC.

### 2. On the phone

```bash
./gradlew assembleDebug
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

Open Couch Remote, add a computer (its Tailscale name or IP address, port 47600, and the pairing code), and connect.

## Development

```bash
./gradlew testDebugUnitTest
python3 -m unittest discover -s agent/tests -t agent
cd agent && python3 -m couch_remote_agent --dry-run   # logs events instead of injecting them
```

In the Android emulator, the build machine is `10.0.2.2`.

## Add a skin

1. Copy one of `app/src/main/java/com/areimel/couchremote/skin/*Skin.kt`.
2. Change its `SkinStyle` (colours, shapes, type) and rearrange the shared controls from `ui/controls/`.
3. Add it to `SkinRegistry`.

Skins only emit `RemoteAction`s, so a new skin can't break the connection or key handling.

## Shortcuts

Edit `~/.config/couch-remote/config.json` on the PC and restart the agent (`systemctl --user restart couch-remote-agent`). Each shortcut has a name, a label and a command as an argument list. The app can only ask for shortcuts by name.

## Security

Pairing is an HMAC challenge-response, so the token is never sent. After pairing, the app itself does not encrypt or sign traffic; Tailscale does. So by default the agent only accepts connections from Tailscale addresses and from the PC itself.

To use it on plain home WiFi without Tailscale, set `"allow_lan": true` in the PC's config and restart the agent. Know the trade-off first: anyone on that network could read what you type (including passwords) or take over a paired session. Never expose port 47600 to the internet.

## Licence

MIT. See [LICENSE](LICENSE).
