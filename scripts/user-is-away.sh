#!/usr/bin/env bash
# Defines user_is_away and no_input_since_unattended_run, which tell whether an e2e run can start
# with nobody at the Mac. See "When to ask before an e2e run" in .claude/rules/development.md.
# Usage: source scripts/user-is-away.sh

readonly MIN_IDLE_MINUTES=7
readonly SECONDS_PER_MINUTE=60
readonly NANOSECONDS_PER_SECOND=1000000000

# The time at which the last e2e run that started with nobody at the Mac ended, in epoch seconds.
UNATTENDED_RUN_END_FILE="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)/build/e2e-unattended-run-end"
readonly UNATTENDED_RUN_END_FILE

is_screen_locked() {
  [[ "$(ioreg -n Root -d1)" == *'"IOConsoleLocked" = Yes'* ]]
}

# A Mac with the screen lock off stays unlocked while its display sleeps.
is_display_asleep() {
  [[ "$(osascript -l JavaScript -e 'ObjC.import("CoreGraphics"); $.CGDisplayIsAsleep($.CGMainDisplayID())' 2>/dev/null)" == 1 ]]
}

# HIDIdleTime is the time since the last mouse or keyboard event, in nanoseconds.
idle_seconds() {
  local nanoseconds
  nanoseconds=$(ioreg -c IOHIDSystem -d 4 -r -k HIDIdleTime | awk '/"HIDIdleTime"/ { print $NF; exit }')

  # No reading counts as no idle time, so that a failure treats the user as present.
  if [[ ! "$nanoseconds" =~ ^[0-9]+$ ]]; then
    nanoseconds=0
  fi

  echo $(( nanoseconds / NANOSECONDS_PER_SECOND ))
}

user_is_away() {
  is_screen_locked || is_display_asleep || (( $(idle_seconds) >= MIN_IDLE_MINUTES * SECONDS_PER_MINUTE ))
}

record_unattended_run_end() {
  mkdir -p "$(dirname "$UNATTENDED_RUN_END_FILE")"
  date +%s >"$UNATTENDED_RUN_END_FILE"
}

# macOS counts the clicks and keys of the e2e tests as input, so user_is_away answers no for
# minutes after a run. Succeed when there was no input after the last unattended run ended: that
# input was the run's own, and the user is still away.
no_input_since_unattended_run() {
  # Both times are in whole seconds, so their difference can be one second too large.
  local rounding_seconds=1
  local run_end
  local last_input

  if [[ ! -f "$UNATTENDED_RUN_END_FILE" ]]; then
    return 1
  fi

  run_end="$(<"$UNATTENDED_RUN_END_FILE")"
  last_input=$(( $(date +%s) - $(idle_seconds) ))
  (( last_input <= run_end + rounding_seconds ))
}
