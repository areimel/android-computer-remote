# Couch Remote: Product Requirements

Version 0.1 (MVP), 2026-12-27. Owner: Alec Reimel.

## 1. Summary

Couch Remote is an Android app that controls a Linux desktop or laptop the way a TV remote controls a TV, with a touchpad and keyboard for the things a TV remote can't do. A small agent on the PC receives commands over the local network or Tailscale and injects them as real keyboard, mouse and media-key input.

## 2. Problem

A Linux PC plugged into a living room TV is a great media box until you sit down. Then you need a wireless keyboard and mouse on the couch, or you get up to press pause. Phone remote apps exist, but most are tied to one media app, need a cloud account, or look like a developer tool. The owner wants something that feels like the remote that came with a TV, works with whatever is on screen, and reaches the PC over the Tailscale network he already uses.

## 3. Users and setting

- **Primary user:** the owner, on the couch, phone in one hand, often in a dim room, controlling `pop-os` (Pop!_OS Linux) on a TV 3 metres away.
- **Secondary:** anyone in the household handed the phone. They should be able to pause, change volume and navigate without instructions.
- **What runs on the PC:** streaming sites in a browser, a media centre app (Kodi, Plex, Jellyfin or similar), and ordinary desktop use.

## 4. Goals

1. Navigate, play, pause, seek and change volume with thumb-sized buttons that can be used without looking.
2. Move the pointer, click, right-click and scroll with a touchpad good enough to use a streaming website.
3. Type on the PC with the phone's keyboard (search boxes, URLs, passwords).
4. Start favourite apps with one tap.
5. Switch between visually distinct remote skins, and make adding a new skin cheap: one file.
6. Work on home WiFi and over Tailscale, with pairing so that only the owner's phone can control the PC.
7. Remember several computers and reconnect to the last one on launch.

## 5. Non-goals (MVP)

- Bluetooth connection (phone as a Bluetooth keyboard). Planned; see Roadmap.
- Finding computers automatically on the network.
- Waking a sleeping or powered-off PC.
- Showing the PC's screen on the phone.
- Keyboard layouts other than US, and typing non-ASCII characters.
- Windows or macOS agents.
- iOS app, Play Store release.
- User-editable layouts or a skin editor inside the app.

## 6. Anti-goals

Things that would make the product a failure even if it works:

- **An open door.** Anyone on the network being able to type into the PC. Pairing is required, always.
- **Arbitrary remote commands.** The app must never be able to send a command line. It can only ask for shortcuts the PC's own config lists.
- **Lag.** A pointer that trails the finger. Input must feel immediate on WiFi.
- **A skin system so abstract that skins all look alike,** or one so loose that each skin re-implements buttons.

## 7. User stories

| # | As the user I want to… | So that… |
|---|---|---|
| U1 | add my PC by name or address and a pairing code | only my phone controls it |
| U2 | open the app and be connected within a couple of seconds | it's as quick as picking up a remote |
| U3 | press up/down/left/right/OK/back | I can move through menus in a media app |
| U4 | play/pause, seek, skip, change volume, mute | I can control playback in any app |
| U5 | use my phone's volume buttons | I can change volume without looking |
| U6 | drag on a touchpad, tap to click, two-finger scroll | I can use a website made for a mouse |
| U7 | type with the phone keyboard and send Enter, Esc, Tab, Backspace | I can search and log in |
| U8 | send shortcuts such as fullscreen, switch app, close window | I can manage windows from the couch |
| U9 | tap a button to open my browser or media app | I don't hunt for icons with a touchpad |
| U10 | pick a skin I like | the remote suits my taste and my hand |
| U11 | see clearly when the PC isn't reachable and retry | I know why nothing is happening |
| U12 | try the app without a PC | I can look at the skins first |
| U13 | put the PC to sleep | I can end the night from the couch |

## 8. Functional requirements

### 8.1 Remote controls
- **R1** D-pad (up, down, left, right) and OK send arrow keys and Enter. Holding a direction repeats (after 400 ms, then every 80 ms).
- **R2** Back sends Escape. Home sends the Super key (opens the launcher/overview). Menu sends the context-menu equivalent used by the action map.
- **R3** Media: play/pause, rewind, fast-forward, previous, next, as media keys.
- **R4** Volume up, volume down and mute as media keys; volume repeats while held. The phone's hardware volume buttons do the same while the remote is on screen.
- **R5** Desktop keys available to skins: Escape, Tab, Enter, Backspace, Delete, Space, Page Up/Down, fullscreen (F11), switch app (Alt+Tab), overview (Super), close window (Alt+F4), browser back/forward, reload, address bar (Ctrl+L), close tab (Ctrl+W).
- **R6** Sleep asks for confirmation, then suspends the PC.
- **R7** Every press gives a short haptic tick (a skin may turn this off).

### 8.2 Touchpad
- **T1** One-finger drag moves the pointer, with mild acceleration for fast swipes.
- **T2** Tap = left click. Two-finger tap = right click. Double-tap-and-drag = drag with the left button held.
- **T3** Two-finger drag scrolls vertically and horizontally, in the "natural" direction (content follows fingers).
- **T4** Movement is sent as it happens, batched to at most about 120 messages per second.

### 8.3 Keyboard
- **K1** A sheet with a text field that uses the phone's own keyboard. Characters are sent as they are typed; deleting sends Backspace.
- **K2** A row of special keys: Esc, Tab, Enter, Backspace, arrows, and sticky modifiers Ctrl, Alt, Shift, Super that apply to the next key.
- **K3** Autocorrect replacing a word works: the app sends the Backspaces and new characters needed.
- **K4** Unsupported characters (non-ASCII) are skipped, and the sheet says so once.

### 8.4 Shortcuts
- **S1** The agent lists its shortcuts (name and label) when the app connects. Skins show them as buttons.
- **S2** Shortcuts are defined only in the agent's config file on the PC, as argument lists run without a shell.

### 8.5 Skins
- **SK1** Three skins ship: Slate, Grape, Classic (briefs in section 9).
- **SK2** The user switches skin from the remote screen; the choice is remembered.
- **SK3** A skin is one Kotlin file: a style (colours, shapes, type) and a layout that arranges shared controls. Adding a skin is that file plus one registry line.
- **SK4** Skins emit remote actions only. They contain no key codes, protocol or networking.
- **SK5** Every skin gives access to: D-pad/OK, back, home, play/pause, volume, mute, touchpad, keyboard, and the PC's shortcuts.
- **SK6** Skins are original designs. No brand names, logos or trademarks from real remotes.

### 8.6 Computers and connection
- **C1** Saved computers: name, host (name or IP), port (default 47600), pairing token. Add, edit, delete.
- **C2** On launch the app connects to the last used computer.
- **C3** If the link drops the app retries with back-off (1, 2, 4, up to 10 seconds) and shows the state.
- **C4** States shown to the user: connecting, connected (with the PC's name), unreachable, wrong pairing code, connection lost.
- **C5** A demo mode needs no PC and shows what each press would send.

### 8.7 PC agent
- **A1** Pure Python standard library, Python 3.10 or newer, no pip packages.
- **A2** Injects input through `/dev/uinput`, so it works on X11 and Wayland and with any desktop.
- **A3** `install.sh` sets up the uinput permission (udev rule), installs a systemd user service that starts with the desktop session, and prints the pairing token.
- **A4** `--dry-run` logs what would be injected instead of injecting it. `--show-token` prints the token.
- **A5** Releases all held keys when a client disconnects.

## 9. Skin briefs

Each takes notes from a family of well-known remotes without copying one.

- **Slate.** Notes from the aluminium Apple TV remote. A slim, tall, brushed-silver body with generous empty space. One large black circular clickpad: its rim is the D-pad, its centre is both OK and a small touchpad. Below, a few identical round black buttons in two columns (back, home, play/pause, mute, keyboard) and a pill-shaped volume rocker. Calm, minimal, nearly monochrome.
- **Grape.** Notes from Roku remotes. A chunky matte-black body with soft corners, a bold purple plus-shaped D-pad, large rounded rubbery keys, a small fabric-tag accent, and a row of big, colourful shortcut buttons at the bottom for the PC's apps. Friendly and obvious.
- **Classic.** Notes from traditional long remotes (Samsung, LG, Sony). A dense dark grid: power at top, VOL and PAGE rockers either side of the D-pad, a transport row, four coloured keys (red, green, yellow, blue) given desktop jobs, and extra keys for desktop use (Esc, Tab, Alt+Tab, Super, fullscreen). For people who want every button at once.

## 10. Security and privacy

- Pairing uses an HMAC challenge-response; the token never crosses the network.
- The agent serves one client at a time and delays after a wrong token.
- Messages are validated and clamped; unknown keys and shortcuts are refused.
- No accounts, analytics or cloud. The app's only network traffic is to the PCs the user adds.
- The agent accepts only Tailscale and local peers by default. Plain-LAN clients need `"allow_lan": true` in the agent's config.
- Known limit: after pairing, the app does not encrypt or sign traffic. Over Tailscale the tunnel does. With `allow_lan` on, someone on the same network could read keystrokes or take over a paired session; encrypting the session is on the roadmap.

## 11. Technical shape

```
phone app                                         PC
skin → RemoteAction → ActionMap → RemoteCommand → RemoteLink ══ TCP, JSON lines ══▶ agent → /dev/uinput
```

- App: Kotlin, Jetpack Compose, Material 3, DataStore. minSdk 26.
- Agent: Python standard library, asyncio, systemd user service.
- Protocol: `docs/protocol.md`.
- Design: `docs/superpowers/specs/2026-12-27-couch-remote-design.md`.

## 12. MVP acceptance criteria

1. Agent unit tests and app unit tests pass; a debug APK builds.
2. With the agent in dry-run mode, every control in every skin produces the expected log line.
3. A wrong pairing code is refused and the app says so.
4. On a real Linux desktop: the pointer moves, clicks land, text typed on the phone appears, volume changes, play/pause works in a browser video.
5. Switching skins takes two taps and survives an app restart.
6. Pulling the network shows "connection lost" and the app recovers on its own when the network returns.

## 13. Known limits

- US keyboard layout only; non-ASCII characters are not typed.
- The PC must be awake and logged in to a desktop session.
- One phone at a time.
- Shortcut apps launch inside the desktop session only if the systemd user environment has the display variables (true for GNOME and COSMIC).

## 14. Roadmap

| When | Item |
|---|---|
| Next | Find agents on the network automatically (mDNS) and pair by QR code |
| Next | Volume level and now-playing shown on the remote (agent reports state) |
| Next | Wake-on-LAN for a sleeping PC |
| Later | Bluetooth link (phone as HID keyboard/mouse) behind the same `RemoteLink` interface |
| Next | Encrypted, signed sessions (TLS or a key exchange from the token) so plain WiFi is safe without Tailscale |
| Later | More skins; per-computer skin choice; tablet and landscape layouts |
| Later | Unicode typing and other keyboard layouts |
| Later | Home-screen widget and lock-screen media controls |
