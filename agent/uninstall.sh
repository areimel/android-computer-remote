#!/usr/bin/env bash
# Couch Remote PC agent uninstaller. Stops and removes the user service and the
# installed copy of the agent. Leaves the config file alone. The udev rule and
# modules-load file need sudo, so this script prints the commands instead of
# running them.
set -euo pipefail

APP_NAME="couch-remote"
UNIT_NAME="couch-remote-agent.service"
UNIT_FILE="$HOME/.config/systemd/user/$UNIT_NAME"
SHARE_DIR="$HOME/.local/share/$APP_NAME"
CONFIG_FILE="$HOME/.config/$APP_NAME/config.json"

step() { printf '\n==> %s\n' "$*"; }
info() { printf '    %s\n' "$*"; }
warn() { printf 'WARNING: %s\n' "$*" >&2; }
die()  { printf 'ERROR: %s\n' "$*" >&2; exit 1; }

if [ "$(id -u)" -eq 0 ]; then
  die "Run this as your normal user, not as root or with sudo."
fi

step "Stopping and disabling the service"
if command -v systemctl >/dev/null 2>&1 && systemctl --user show-environment >/dev/null 2>&1; then
  systemctl --user disable --now "$UNIT_NAME" 2>/dev/null || info "Service was not enabled or running."
else
  warn "No systemd user session reachable. Skipping stop and disable."
fi

step "Removing the service file and installed agent"
rm -f "$UNIT_FILE"
if command -v systemctl >/dev/null 2>&1 && systemctl --user show-environment >/dev/null 2>&1; then
  systemctl --user daemon-reload
fi
rm -rf -- "$SHARE_DIR"
info "Removed $UNIT_FILE and $SHARE_DIR."

step "Left in place"
info "Config file (your shortcuts and pairing token): $CONFIG_FILE"
info "Delete it yourself if you no longer want it."

step "System files to remove (needs sudo, run these yourself)"
info "sudo rm -f /etc/udev/rules.d/70-couch-remote-uinput.rules /etc/modules-load.d/couch-remote-uinput.conf"
info "sudo udevadm control --reload-rules"
if id -nG | tr ' ' '\n' | grep -qx couch-remote; then
  info "If the installer added you to the 'couch-remote' group and you want that undone:"
  info "  sudo gpasswd -d $(id -un) couch-remote"
fi

printf '\nDone.\n'
