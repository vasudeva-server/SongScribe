#!/usr/bin/env bash
# Ask before an e2e run: always for the whole suite, otherwise unless the user is away.
# See "When to ask before an e2e run" in .claude/rules/development.md.

set -euo pipefail

readonly E2E_RUN='(test|coverage)\.sh([[:blank:]]+[^[:space:];&|]+)*[[:blank:]]+e2e([^[:alnum:]_.-]|$)'
readonly E2E_WHOLE_SUITE='(test|coverage)\.sh([[:blank:]]+[^[:space:];&|]+)*[[:blank:]]+e2e([[:blank:]]+--[^[:space:];&|]*)*[[:blank:]]*([;&|]|[[:cntrl:]]|$)'

# shellcheck source-path=SCRIPTDIR source=../../scripts/user-is-away.sh
source "$(dirname "${BASH_SOURCE[0]}")/../../scripts/user-is-away.sh"

ask() {
  local reason=$1

  jq -n --arg reason "$reason" \
    '{hookSpecificOutput: {hookEventName: "PreToolUse", permissionDecision: "ask", permissionDecisionReason: $reason}}'
}

command=$(jq -r '.tool_input.command // ""')
command=${command//$'\\\n'/ }

if [[ ! "$command" =~ $E2E_RUN ]]; then
  exit 0
fi

if [[ "$command" =~ $E2E_WHOLE_SUITE ]]; then
  ask "This command runs the whole e2e suite, which runs only when the user asks for it."
  exit 0
fi

if user_is_away; then
  exit 0
fi

ask "An e2e run takes over the mouse and keyboard. The screen is not locked, and the last input was less than ${MIN_IDLE_MINUTES} minutes ago."
