#!/usr/bin/env bash
# Defines wake_screen, which makes the screen ready for a script that sends clicks.
# Usage: source scripts/user-is-away.sh, then source scripts/wake-screen.sh

readonly MAX_UNLOCK_WAIT_SECONDS=5
readonly SCREENSAVER_PROCESS=ScreenSaverEngine

# A screensaver that runs stays in front of the app, so clicks and dialogs never reach it.
# caffeinate keeps a new one from starting, but does not stop one that already runs. A screensaver
# that asks for the password leaves the screen locked when it stops, which wait_for_unlocked_screen
# then reports.
stop_screensaver() {
  if pgrep -x "$SCREENSAVER_PROCESS" >/dev/null; then
    killall "$SCREENSAVER_PROCESS" 2>/dev/null || true
  fi
}

# macOS can unlock by itself when the display wakes, but not after the user locked the screen.
wait_for_unlocked_screen() {
  local waited=0

  while is_screen_locked; do
    if (( waited >= MAX_UNLOCK_WAIT_SECONDS )); then
      return 1
    fi

    sleep 1
    waited=$(( waited + 1 ))
  done
}

# Fail when the screen stays locked. A click does not land while the display is asleep. `-u` wakes
# the display but holds it for seconds only, so `-d` keeps it on. `-w` releases both when the
# calling script exits, however it exits. caffeinate is absent outside macOS.
wake_screen() {
  if ! command -v caffeinate >/dev/null; then
    return 0
  fi

  caffeinate -d -u -w "$$" >/dev/null 2>&1 &
  stop_screensaver
  wait_for_unlocked_screen
}
