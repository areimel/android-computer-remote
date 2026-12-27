# Couch Remote PC agent

A small Python program that runs on the PC in the living room. It listens on TCP port 47600 for commands from the Couch Remote app on your phone and turns them into keyboard, mouse and media key presses. It also starts shortcuts (apps or URLs) from its config file.

It creates a virtual keyboard and mouse through `/dev/uinput`, so it works on both X11 and Wayland and with any app. It uses only the Python standard library.

Protocol details: [../docs/protocol.md](../docs/protocol.md).

## Requirements

- Linux with systemd (Pop!_OS is the target)
- Python 3.10 or newer (`python3 --version`)
- A logged-in desktop session, since the service runs as a user service tied to it
- `sudo`, once, for the `/dev/uinput` permission

## Install

```bash
cd agent
./install.sh
```

Run it as your normal user, not with `sudo`. It:

1. Checks the Python version.
2. Copies the package to `~/.local/share/couch-remote/couch_remote_agent`.
3. Makes `/dev/uinput` writable for your session. This asks for `sudo` and says why before it does. It writes a udev rule and a modules-load file, and loads the `uinput` module. If that is still not enough, it creates a system group called `couch-remote`, adds you to it, and asks you to log out and back in once. It does not use the `input` group, which would let every program you run read all keyboards and mice.
4. Installs `~/.config/systemd/user/couch-remote-agent.service` and enables it. If it did not need a new login in step 3, it starts the service (or restarts it if it is already running, so re-running picks up new code). If you were added to the `couch-remote` group, it does not start the service yet; the service starts at your next login.
5. Prints the pairing token and the addresses to connect to.

The installer is safe to run again. Step-by-step first setup, including how to get the app onto the phone, is in [../docs/setup-guide.md](../docs/setup-guide.md).

## Pairing token

The pairing code is 16 characters, shown in groups of four (`XXXX-XXXX-XXXX-XXXX`). It is created on first run and stored in the config file. To see it again:

```bash
python3 -m couch_remote_agent --show-token
```

If you run that outside the installed copy, set `PYTHONPATH` to the folder that contains the package, for example `PYTHONPATH=~/.local/share/couch-remote`.

Enter the code in the app. The app accepts it with or without the dashes.

## Connect

Use the PC's Tailscale name or IP address. By default the agent refuses anything that is not a Tailscale or local address, because the session is not encrypted by the app itself. To allow plain home-WiFi clients, set `"allow_lan": true` in the config and restart the agent; others on that network could then read keystrokes or take over a session. The port is 47600.

## Config and shortcuts

The config file is `~/.config/couch-remote/config.json`. It is created with mode `0600`.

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

- `name` is the key the app uses. Keep it short and unique.
- `label` is the text the app shows.
- `command` is an argument list. It runs without a shell, so write each argument separately.
- `allow_lan` defaults to `false`. Leave it that way unless you need plain-LAN access (see Connect).
- `token` is the 16-character pairing code without dashes. Change it only if you also update the app.

After editing the file, restart the agent:

```bash
systemctl --user restart couch-remote-agent.service
```

## Running by hand (dry run)

To test without injecting any input, run it in the foreground:

```bash
cd agent
python3 -m couch_remote_agent --dry-run -v
```

In dry-run mode the agent logs each event instead of sending it to the kernel. To run the agent's tests from the repository root, use `python3 -m unittest discover -s agent/tests -t agent`.

Other flags: `--port`, `--bind`, `--config PATH`, `--show-token`. Run `python3 -m couch_remote_agent --help` for the full list.

If the service is already running, stop it first, or the port will be in use: `systemctl --user stop couch-remote-agent.service`.

## Service and logs

```bash
systemctl --user status couch-remote-agent.service     # is it running?
systemctl --user restart couch-remote-agent.service    # after changing config or code
journalctl --user -u couch-remote-agent.service -f     # live logs
```

The service restarts itself after a failure, with a 3 second delay.

## Uninstall

```bash
cd agent
./uninstall.sh
```

This stops and removes the service and the installed copy. It keeps the config file. The script then prints the `sudo` commands that remove the udev rule and the modules-load file, and the `sudo gpasswd` command to leave the `couch-remote` group if you were added to it. It does not run them.

## Troubleshooting

**`Cannot use /dev/uinput: ...` in the log, and the agent exits.** Check the device and your groups:

```bash
ls -l /dev/uinput
id -nG
```

If you were added to the `couch-remote` group, log out and back in. If `/dev/uinput` does not exist, load the module with `sudo modprobe uinput`. Then re-run `./install.sh`.

**Shortcuts do not open apps.** The service needs the desktop's display variables. Check them with:

```bash
systemctl --user show-environment | grep -E 'WAYLAND_DISPLAY|DISPLAY'
```

You should see `WAYLAND_DISPLAY` (on Wayland) or `DISPLAY` (on X11). If neither is listed, the desktop did not import them into the user manager. Run `systemctl --user import-environment DISPLAY WAYLAND_DISPLAY XDG_CURRENT_DESKTOP` from a terminal in your desktop session, then restart the agent. Keys and the mouse still work without these variables. Only the shortcuts need them.

**The app cannot connect.** Work through these checks in order:

1. Is the agent running? `systemctl --user status couch-remote-agent.service`
2. Is it listening on the port? `ss -ltn | grep 47600`. You should see a line for `0.0.0.0:47600` (or your configured bind address).
3. Is the firewall blocking it? If `ufw` is active, allow the port: `sudo ufw allow 47600/tcp`. Traffic over Tailscale normally goes through the `tailscale0` interface and is not blocked by this.
4. Is the phone on the same network, or on Tailscale? Try the PC's Tailscale IP from the phone's browser or a network tool.
5. `connection refused` means nothing is listening on that address and port. A timeout usually means a firewall or the wrong address.
6. If the log says `refused ...: not a Tailscale or local address`, the phone reached the PC over plain WiFi while `allow_lan` is `false`. Turn Tailscale on on the phone, or set `allow_lan` to `true` (see Connect). The agent closes that connection before pairing, so the app will not get as far as the pairing code.

**The app says the pairing code is wrong.** Run `PYTHONPATH=~/.local/share/couch-remote python3 -m couch_remote_agent --show-token` on the PC (or `python3 -m couch_remote_agent --show-token` from the `agent/` folder) and type the code again, including the letters and digits exactly as shown. The agent's own log does not show the code.
