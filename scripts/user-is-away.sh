#!/usr/bin/env bash
# Defines user_is_away, which tells whether an e2e run can start with nobody at the Mac.
# See "When to ask before an e2e run" in .claude/rules/development.md.
# Usage: source scripts/user-is-away.sh

readonly MIN_IDLE_MINUTES=7
readonly SECONDS_PER_MINUTE=60
readonly NANOSECONDS_PER_SECOND=1000000000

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
