#!/usr/bin/env bash
# Ask before an e2e run, unless the user is away from the Mac.
# See "When to ask before an e2e run" in .claude/rules/development.md.

set -u

readonly MIN_IDLE_MINUTES=7
readonly SECONDS_PER_MINUTE=60
readonly NANOSECONDS_PER_SECOND=1000000000
readonly E2E_RUN='(test|coverage)\.sh([[:blank:]]+[^[:space:];&|]+)*[[:blank:]]+e2e([^[:alnum:]_.-]|$)'

is_screen_locked() {
  ioreg -n Root -d1 | grep -q '"IOConsoleLocked" = Yes'
}

# A Mac with the screen lock off stays unlocked while its display sleeps.
is_display_asleep() {
  [[ "$(osascript -l JavaScript -e 'ObjC.import("CoreGraphics"); $.CGDisplayIsAsleep($.CGMainDisplayID())' 2>/dev/null)" == 1 ]]
}

# HIDIdleTime is the time since the last mouse or keyboard event, in nanoseconds.
idle_seconds() {
  local nanoseconds
  nanoseconds=$(ioreg -c IOHIDSystem -d 4 -r -k HIDIdleTime | awk '/"HIDIdleTime"/ { print $NF; exit }')

  # No reading counts as no idle time, so that a failure asks.
  if [[ ! "$nanoseconds" =~ ^[0-9]+$ ]]; then
    nanoseconds=0
  fi

  echo $(( nanoseconds / NANOSECONDS_PER_SECOND ))
}

command=$(jq -r '.tool_input.command // ""')
command=${command//$'\\\n'/ }

if [[ ! "$command" =~ $E2E_RUN ]]; then
  exit 0
fi

if is_screen_locked || is_display_asleep || (( $(idle_seconds) >= MIN_IDLE_MINUTES * SECONDS_PER_MINUTE )); then
  exit 0
fi

jq -n --arg reason "An e2e run takes over the mouse and keyboard. The screen is not locked, and the last input was less than ${MIN_IDLE_MINUTES} minutes ago." \
  '{hookSpecificOutput: {hookEventName: "PreToolUse", permissionDecision: "ask", permissionDecisionReason: $reason}}'
