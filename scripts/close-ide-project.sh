#!/usr/bin/env bash
# Wake the screen, then close an IntelliJ IDEA project. It takes over the screen for a moment.
# Usage: ./scripts/close-ide-project.sh <path of the project directory>

set -euo pipefail

SCRIPT_DIR="$(cd "$(dirname "$0")" && pwd)"

source "$SCRIPT_DIR/user-is-away.sh"
source "$SCRIPT_DIR/wake-screen.sh"

if [[ $# -ne 1 ]]; then
  echo "Usage: ./scripts/close-ide-project.sh <path of the project directory>" >&2
  exit 1
fi

if ! PROJECT_DIR="$(cd "$1" && pwd)"; then
  exit 1
fi

if ! wake_screen; then
  echo "The screen is locked, so the project is not closed. Unlock it, then run the same command again." >&2
  exit 1
fi

osascript "$SCRIPT_DIR/close-ide-project.applescript" "$PROJECT_DIR"
