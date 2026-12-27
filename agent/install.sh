#!/usr/bin/env bash
# Couch Remote PC agent installer. Safe to run again: it replaces the installed
# copy, rewrites the service file, and restarts the agent so new code is used.
#
# Steps: check Python, copy the package, set up /dev/uinput permissions (sudo,
# only when needed), install and start the systemd user service, print the
# pairing token and how to connect.
set -euo pipefail

APP_NAME="couch-remote"
PKG_NAME="couch_remote_agent"
PORT=47600
UNIT_NAME="couch-remote-agent.service"
UDEV_RULE_FILE="/etc/udev/rules.d/70-couch-remote-uinput.rules"
MODULES_FILE="/etc/modules-load.d/couch-remote-uinput.conf"
UDEV_RULE='KERNEL=="uinput", SUBSYSTEM=="misc", TAG+="uaccess", OPTIONS+="static_node=uinput", GROUP="couch-remote", MODE="0660"'
UINPUT_GROUP="couch-remote"

# Resolve paths from this script's location, not from the current directory.
SCRIPT_DIR="$(cd -- "$(dirname -- "${BASH_SOURCE[0]}")" && pwd)"
SRC_DIR="$SCRIPT_DIR/$PKG_NAME"
UNIT_SRC="$SCRIPT_DIR/$UNIT_NAME"
SHARE_DIR="$HOME/.local/share/$APP_NAME"
DEST_DIR="$SHARE_DIR/$PKG_NAME"
UNIT_DIR="$HOME/.config/systemd/user"
CONFIG_FILE="$HOME/.config/$APP_NAME/config.json"

NEEDS_RELOGIN=0

step() { printf '\n==> %s\n' "$*"; }
info() { printf '    %s\n' "$*"; }
warn() { printf 'WARNING: %s\n' "$*" >&2; }
die()  { printf 'ERROR: %s\n' "$*" >&2; exit 1; }

if [ "$(id -u)" -eq 0 ]; then
  die "Run this as your normal user, not as root or with sudo. The agent is a user service. The installer asks for sudo itself when it needs it."
fi

step "1/6 Checking Python"
command -v python3 >/dev/null 2>&1 || die "python3 is not installed. Install it with: sudo apt install python3"
if ! python3 -c 'import sys; sys.exit(0 if sys.version_info >= (3, 10) else 1)'; then
  found="$(python3 -c 'import platform; print(platform.python_version())')"
  die "Python 3.10 or newer is required, but python3 is $found. Pop!_OS 22.04 and later ship a suitable python3."
fi
info "python3 $(python3 -c 'import platform; print(platform.python_version())') is fine."

step "2/6 Copying the agent to $DEST_DIR"
[ -d "$SRC_DIR" ] || die "Package folder not found: $SRC_DIR. Run install.sh from the agent folder."
[ -f "$SRC_DIR/__main__.py" ] || die "$SRC_DIR has no __main__.py, so 'python3 -m $PKG_NAME' cannot run."
[ -f "$UNIT_SRC" ] || die "Service file not found: $UNIT_SRC."
rm -rf "$DEST_DIR"
mkdir -p "$SHARE_DIR"
cp -R "$SRC_DIR" "$SHARE_DIR/"
find "$DEST_DIR" -name __pycache__ -type d -prune -exec rm -rf {} +
info "Copied."

step "3/6 Checking /dev/uinput permissions"
if [ -w /dev/uinput ] && [ -f "$UDEV_RULE_FILE" ]; then
  info "/dev/uinput is already writable and the udev rule is in place. Nothing to do."
else
  info "The agent writes to /dev/uinput, the kernel device that acts as a virtual keyboard and mouse."
  info "Making that device writable needs sudo, for these system changes:"
  info "  - $UDEV_RULE_FILE (gives your login session access to /dev/uinput)"
  info "  - $MODULES_FILE (loads the uinput module at boot)"
  info "  - loading the uinput module now and reloading udev"
  info "sudo may ask for your password now."

  sudo groupadd -f --system "$UINPUT_GROUP"
  printf '%s\n' "$UDEV_RULE" | sudo tee "$UDEV_RULE_FILE" >/dev/null
  printf 'uinput\n' | sudo tee "$MODULES_FILE" >/dev/null
  sudo modprobe uinput || warn "Could not load the uinput module now. A reboot should load it."
  sudo udevadm control --reload-rules
  sudo udevadm trigger --name-match=uinput || warn "udevadm trigger reported a problem. The rule still applies after a reboot."

  if [ -w /dev/uinput ]; then
    info "/dev/uinput is writable now."
  else
    info "/dev/uinput is still not writable for your user."
    # A group of our own that owns only /dev/uinput. The system 'input' group would also
    # let every program you run read all keyboards and mice.
    if id -nG | tr ' ' '\n' | grep -qx "$UINPUT_GROUP"; then
      info "You are already in the '$UINPUT_GROUP' group."
    else
      info "Adding $(id -un) to the '$UINPUT_GROUP' group as a fallback (sudo again)."
      sudo usermod -aG "$UINPUT_GROUP" "$(id -un)"
    fi
    NEEDS_RELOGIN=1
    warn "Log out of your desktop session and log back in once. Group changes only apply to new sessions. The agent will start at that login."
  fi
fi

step "4/6 Installing the systemd user service"
command -v systemctl >/dev/null 2>&1 || die "systemctl not found. This agent needs systemd."
systemctl --user show-environment >/dev/null 2>&1 \
  || die "Cannot reach your systemd user session. Run the installer from a logged-in desktop session, not from a bare root shell or a session without a user bus."
mkdir -p "$UNIT_DIR"
install -m 0644 "$UNIT_SRC" "$UNIT_DIR/$UNIT_NAME"
systemctl --user daemon-reload
systemctl --user enable "$UNIT_NAME" >/dev/null
info "Service file installed at $UNIT_DIR/$UNIT_NAME and enabled."

if [ "$NEEDS_RELOGIN" -eq 1 ]; then
  info "Not starting the service yet. It will start at your next login."
elif systemctl --user is-active --quiet "$UNIT_NAME"; then
  info "Agent already running. Restarting it to load the new code."
  systemctl --user restart "$UNIT_NAME"
else
  info "Starting the agent."
  systemctl --user start "$UNIT_NAME"
fi

if [ "$NEEDS_RELOGIN" -eq 0 ]; then
  sleep 1
  if systemctl --user is-active --quiet "$UNIT_NAME"; then
    info "Agent is running."
  else
    warn "Agent is not running. Check: systemctl --user status $UNIT_NAME, and journalctl --user -u $UNIT_NAME -e"
  fi
fi

step "5/6 Pairing token and connection details"
info "Pairing token (enter it in the app, dashes optional):"
if ! PYTHONPATH="$SHARE_DIR" python3 -m "$PKG_NAME" --show-token; then
  warn "Could not print the token. Try again later with: PYTHONPATH=$SHARE_DIR python3 -m $PKG_NAME --show-token"
fi

host_name="$(hostname)"
lan_ip="$(hostname -I 2>/dev/null | awk '{print $1}' || true)"
ts_ip=""
if command -v tailscale >/dev/null 2>&1; then
  ts_ip="$(tailscale ip -4 2>/dev/null | head -n 1 || true)"
fi

info ""
info "Connect the app to one of these (Tailscale is preferred, it encrypts traffic):"
if [ -n "$ts_ip" ]; then
  info "  Tailscale IP:     $ts_ip   (or the Tailscale name, if MagicDNS is on: $host_name)"
else
  info "  Tailscale:        not installed or not connected (name: $host_name)"
fi
[ -n "$lan_ip" ] && info "  Home WiFi (LAN):  $lan_ip  (refused unless \"allow_lan\": true is set in $CONFIG_FILE; traffic is then unencrypted)"
info "  Port:             $PORT"
info ""
info "Useful commands:"
info "  status:    systemctl --user status $UNIT_NAME"
info "  logs:      journalctl --user -u $UNIT_NAME -f"
info "  restart:   systemctl --user restart $UNIT_NAME"
info "  config:    $CONFIG_FILE (shortcuts; restart the agent after editing)"
info "  uninstall: $SCRIPT_DIR/uninstall.sh"

step "6/6 Firewall"
if [ -r /etc/ufw/ufw.conf ] && grep -qs '^ENABLED=yes' /etc/ufw/ufw.conf; then
  info "ufw is active. If the phone cannot reach the PC, allow the port (this script does not do it):"
  info "  sudo ufw allow ${PORT}/tcp"
else
  info "ufw is not active, nothing to change."
fi

printf '\nDone.\n'
