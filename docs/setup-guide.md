# Setup guide: Couch Remote on your PC and phone

As of 2026-12-27 this guide has not yet been followed end to end on pop-os. Treat it as a first-run checklist and tell the project if a step does not match what you see.

This guide assumes:

- The PC is `pop-os`, running Pop!_OS, plugged into the living-room TV.
- The phone is a Pixel 8.
- The PC and the phone are both on the same Tailscale network.
- You build the app on a separate Linux laptop, from this repository.

The PC runs the agent. The phone runs the app. The laptop only builds the app and installs it on the phone.

## 1. What you need

- **The PC (`pop-os`):** Linux with systemd and Python 3.10 or newer. Pop!_OS 22.04 and later ship a suitable `python3`. Check with `python3 --version`. You need to be logged in to a desktop session on the PC, because the agent runs inside it.
- **The phone:** Tailscale installed, signed in, and switched on.
- **The laptop:** this repository, with the Android SDK and `adb` installed.

## 2. Install the agent on the PC

### Copy the agent folder to the PC

From the laptop, in the repository root:

```bash
scp -r agent pop-os:~/couch-remote-agent
```

This needs SSH access to `pop-os`. If SSH is not set up, either copy the `agent/` folder with a USB stick, or clone the repository on the PC and use its `agent/` folder.

### Run the installer on the PC

Run the installer from a terminal in the PC's desktop session, as your normal user, not with `sudo`:

```bash
cd ~/couch-remote-agent
./install.sh
```

Over SSH this works only if the SSH session can reach your systemd user session. If the installer stops with "Cannot reach your systemd user session", run it from a terminal in the desktop session instead.

The installer runs six steps:

1. **Checks Python.** It stops if `python3` is missing or older than 3.10.
2. **Copies the package** to `~/.local/share/couch-remote/couch_remote_agent`. Re-running the installer replaces this copy.
3. **Makes `/dev/uinput` writable.** The agent creates a virtual keyboard and mouse through `/dev/uinput`, which only root can use by default. This step needs `sudo`, and the installer says so before it starts. It:
   - writes a udev rule to `/etc/udev/rules.d/70-couch-remote-uinput.rules`, so your login session can use `/dev/uinput`;
   - writes `/etc/modules-load.d/couch-remote-uinput.conf`, so the `uinput` module loads at boot;
   - loads the `uinput` module now, and reloads udev.

   If `/dev/uinput` is still not writable for your user, the installer creates a system group called `couch-remote`, adds you to it, and asks you to log out and back in. It uses its own group, not the system `input` group, because `input` would let every program you run read all keyboards and mice. If the installer says to log out and back in, do so. The agent then starts at that login.
4. **Installs the systemd user service** to `~/.config/systemd/user/couch-remote-agent.service`, enables it, and starts it. If the agent is already running, it restarts it so new code is used.
5. **Prints the pairing code** and the addresses to connect to.
6. **Checks the firewall.** If `ufw` is active, it prints the command to open the port. It does not run that command.

The `sudo` prompts appear in step 3 only, and only if the permission is not already in place.

When the installer finishes, it prints "Done."

## 3. Get the pairing code

The installer prints the pairing code. It looks like this:

```
K7QM-2XPD-R4TN-W9HB
```

The code is 16 characters, shown in four groups of four. The app accepts it with or without the dashes.

To show it again, run this on the PC:

```bash
PYTHONPATH=~/.local/share/couch-remote python3 -m couch_remote_agent --show-token
```

The code is stored in `~/.config/couch-remote/config.json`. Treat it like a password. The agent's log does not show it.

## 4. Install the app on the phone

On the phone:

1. Open **Settings → About phone** and tap **Build number** seven times. This turns on Developer options.
2. Open **Settings → System → Developer options** and turn on **USB debugging**.
3. Plug the phone into the laptop with a data cable. Accept the "Allow USB debugging" prompt on the phone.

On the laptop, in the repository root:

```bash
./gradlew assembleDebug
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

`-r` replaces the app if it is already installed and keeps its saved computers. If `adb devices` does not list the phone, check the cable and the USB debugging prompt.

## 5. Connect the app to the PC

1. Make sure Tailscale is **on** on the phone, and that the PC shows as online in Tailscale.
2. Open Couch Remote. On the first run there are no computers, so the screen shows "Set up your PC".
3. Tap **Add computer**. Fill in the form:

   | Field | What to enter |
   |---|---|
   | Name | Any name, for example `Living room`. If you leave it empty, the host is used. |
   | Host | `pop-os` (the Tailscale MagicDNS name), or the PC's Tailscale IP address (`100.x.y.z`). |
   | Port | `47600`. This is the default. |
   | Pairing code | The 16 characters from step 3. |

4. Tap **Save**. Then tap the computer's card to connect.

If Tailscale MagicDNS is off, or `pop-os` does not resolve on the phone, use the PC's `100.x.y.z` address. The installer prints it when Tailscale is running on the PC.

If the form shows an error under a field, fix that field and save again.

## 6. Using the remote

The first screen is the computer list. Once connected, the remote screen opens.

- **Directions and OK:** the D-pad sends arrow keys. The centre button sends Enter. Holding a direction repeats it.
- **Back** sends Escape.
- **Home** sends the Super key, which usually opens the launcher or overview.
- **Menu** sends Shift+F10, the usual context-menu key.
- **Media:** play/pause, rewind, fast-forward, previous and next send media keys.
- **Volume and mute** send the PC's volume keys. The phone's volume buttons are meant to do the same while the remote is on screen. That is planned in the PRD and is not confirmed in the code yet, so check it on your phone.
- **Touchpad:**
  - One finger moves the pointer.
  - Tap clicks the left button.
  - Two-finger tap right-clicks.
  - Two-finger drag scrolls, in the direction the content should move with your fingers.
  - Tap, then press and move again quickly, to drag with the left button held.
- **Keyboard:** the remote opens a keyboard sheet with a text field that uses the phone's own keyboard. Text is sent to the PC as you type it. The row of special keys below the field sends Esc, Tab, Ctrl, Alt, Shift, Super, the arrow keys, Backspace, Delete and Enter. Ctrl, Alt, Shift and Super stay on for the next key you press.
- **Shortcuts:** the buttons for the PC's apps come from the agent's config. The app shows the labels the agent sends. Tapping one starts the app on the PC.
- **Skins:** the app has three skins: Slate, Grape and Classic. The remote screen is where you switch between them. The choice is remembered.
- **Sleep** suspends the PC.
- **Try without a PC:** on the computer list, this opens the remote with no PC attached. It shows what each press would send, without contacting any PC. It is for looking at the skins and the layout.

Some of these controls may change as the app is built out. The remote screen and skin switching are still being built, so check the screen for the current controls.

## 7. Customising shortcuts

Shortcuts live in the agent's config file on the PC:

```
~/.config/couch-remote/config.json
```

The file has this shape. The app can only start shortcuts listed here, by name:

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

- `name`: the key the app uses. Lowercase letters, digits, `_` and `-`, at most 32 characters. Names must be unique.
- `label`: the text the app shows.
- `command`: the program and its arguments, as a list. It runs without a shell, so put each argument in its own string. A URL goes in as one argument, as shown for YouTube.

Leave `token` alone. If you change it, the saved pairing code in the app stops matching, and you must enter the new code there too. A valid token is 16 characters from `ABCDEFGHJKLMNPQRSTUVWXYZ23456789`.

After editing the file, restart the agent:

```bash
systemctl --user restart couch-remote-agent.service
```

If you edit the file and the agent does not start, check the log (see section 9). The agent refuses to start with an invalid config and says which field is wrong.

## 8. Plain home WiFi without Tailscale (optional)

By default the agent accepts connections only from Tailscale addresses and from the PC itself. To let the phone connect over your home WiFi without Tailscale, set `allow_lan` to `true` in the config and restart the agent:

```json
  "allow_lan": true,
```

**Read this before you turn it on.** The app does not encrypt or sign the connection. Tailscale does that for you. On plain WiFi, anyone else on the same network could:

- read what you type, including passwords;
- take over a session that is already paired.

Only turn this on for a network you trust. Never expose port 47600 to the internet.

## 9. Troubleshooting

| Symptom | Likely cause | Fix |
|---|---|---|
| The app cannot reach `pop-os` | The PC is asleep or off. The PC is not logged in to a desktop session. | Wake the PC and log in. The agent runs only inside the desktop session. |
| The app cannot reach `pop-os` | The agent is not running. | Run `systemctl --user status couch-remote-agent.service`. If it is not active, restart it with `systemctl --user restart couch-remote-agent.service` and check the log. |
| The app cannot reach `pop-os` | Tailscale is off on the phone, or the PC is not on Tailscale. | Switch Tailscale on on the phone. Check that the PC is online in Tailscale. |
| The app fails to connect ("connection refused" in the error, and the agent log says `refused ...: not a Tailscale or local address`) | The phone is on plain home WiFi and `allow_lan` is `false`. The agent closes the connection before pairing. | Turn Tailscale on for the phone. Or set `allow_lan` to `true` (see section 8). |
| The app cannot reach `pop-os`, and the connection times out | A firewall is blocking port 47600, or the address is wrong. | If `ufw` is active, run `sudo ufw allow 47600/tcp`. Check the address. Tailscale traffic normally goes through `tailscale0` and is not blocked by this. |
| The app says the pairing code is wrong | The code was typed wrong, or it is from a different PC. | Run the `--show-token` command from section 3 and enter the code again. |
| The agent does not start, and the log says `Cannot use /dev/uinput` | The agent cannot open `/dev/uinput`, so it exits before it listens. The app cannot connect. | Read the log (`journalctl --user -u couch-remote-agent.service -e`). Re-run `./install.sh`, then log out and back in if it asks you to. Check `ls -l /dev/uinput` and `id -nG`. |
| Connected, but buttons do nothing | The agent is running, but the input does not reach the app on the PC, or the wrong window has focus. | Make sure the PC's own window accepts input (click into it with the touchpad first). Check the log for errors. The agent does not log each key in normal mode. To see which keys each press sends, run the agent in the foreground with `--dry-run -v` (see "Reading the logs" below). |
| Shortcuts do not open apps | The service does not have the desktop's display variables. | Run `systemctl --user show-environment \| grep -E 'WAYLAND_DISPLAY\|DISPLAY'`. You should see one of them. If neither appears, run `systemctl --user import-environment DISPLAY WAYLAND_DISPLAY XDG_CURRENT_DESKTOP` from a terminal in the desktop session, then restart the agent. Keys and the mouse still work without this. |
| Typed text comes out wrong (wrong symbols, letters in the wrong place) | The PC uses a non-US keyboard layout. Only the US layout is supported. | Switch the PC's input source to US English while you use the app. Non-ASCII characters are skipped. |
| The agent does not start after a reboot | The agent starts with the graphical session, and the PC is not logged in. | Log in on the PC. For a TV PC, turn on automatic login in the system settings, so the desktop session starts after a reboot. |
| The installer says `Agent is not running` | The service failed to start. | Run `systemctl --user status couch-remote-agent.service` and `journalctl --user -u couch-remote-agent.service -e`. Fix the cause, then `systemctl --user restart couch-remote-agent.service`. |

### Reading the logs

Follow the agent's log live:

```bash
journalctl --user -u couch-remote-agent.service -f
```

Show the last lines:

```bash
journalctl --user -u couch-remote-agent.service -e
```

To see more detail, stop the service and run the agent in the foreground with `-v`:

```bash
systemctl --user stop couch-remote-agent.service
cd ~/.local/share/couch-remote && PYTHONPATH=. python3 -m couch_remote_agent -v
```

Stop it with Ctrl+C, then start the service again with `systemctl --user start couch-remote-agent.service`.

The agent never logs the pairing code or what you type. It logs the length of each typed text.

## 10. Uninstall

On the PC:

```bash
cd ~/couch-remote-agent
./uninstall.sh
```

This stops and removes the service and the installed copy. It keeps your config file, so your token and shortcuts survive a reinstall. Delete `~/.config/couch-remote/config.json` yourself if you no longer want it.

The script then prints two commands that need `sudo`. It does not run them. Run them yourself if you want to remove the system changes from step 2:

```bash
sudo rm -f /etc/udev/rules.d/70-couch-remote-uinput.rules /etc/modules-load.d/couch-remote-uinput.conf
sudo udevadm control --reload-rules
```

If the installer added you to the `couch-remote` group, the script also prints the `sudo gpasswd` command to remove you from it.

On the phone, uninstall the app from the app list, or with `adb uninstall` for its package name.
