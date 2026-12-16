#!/usr/bin/env bash
# Ask before an e2e run, unless the user is away from the Mac.
# See "When to ask before an e2e run" in .claude/rules/development.md.

set -u

readonly E2E_RUN='(test|coverage)\.sh([[:blank:]]+[^[:space:];&|]+)*[[:blank:]]+e2e([^[:alnum:]_.-]|$)'

source "$(dirname "${BASH_SOURCE[0]}")/../../scripts/user-is-away.sh"

command=$(jq -r '.tool_input.command // ""')
command=${command//$'\\\n'/ }

if [[ ! "$command" =~ $E2E_RUN ]]; then
  exit 0
fi

if user_is_away; then
  exit 0
fi

jq -n --arg reason "An e2e run takes over the mouse and keyboard. The screen is not locked, and the last input was less than ${MIN_IDLE_MINUTES} minutes ago." \
  '{hookSpecificOutput: {hookEventName: "PreToolUse", permissionDecision: "ask", permissionDecisionReason: $reason}}'
