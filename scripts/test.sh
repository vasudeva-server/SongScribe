#!/usr/bin/env bash
# Run tests via Gradle
# Usage: ./scripts/test.sh [--debug] [--keep-going] [--generate-fixtures] [--<gradle-flag>...] [unit|e2e|ClassName|ClassName.method|...]
# Examples:
#   ./scripts/test.sh                                          # Unit tests only (same as `unit`)
#   ./scripts/test.sh e2e                                      # e2e tests only
#   ./scripts/test.sh e2e FontChooserTest                      # Specific e2e class (e2e prefix required)
#   ./scripts/test.sh e2e FontChooserTest.testFoo              # Specific e2e method
#   ./scripts/test.sh unit                                     # Unit tests only
#   ./scripts/test.sh --keep-going                             # Unit tests, continue past failures
#   ./scripts/test.sh --debug e2e                              # e2e tests with debug pausing (e2e only)
#   ./scripts/test.sh SMuFLMetadataTest                        # Specific unit class
#   ./scripts/test.sh SMuFLMetadataTest.testNoteHeadWidthSsIsPositiveAndPlausible
#   ./scripts/test.sh 'MessageCenterTest$MessageToString'      # Nested class (single quotes prevent $ expansion)
#   ./scripts/test.sh 'MessageCenterTest$MessageToString.method'
#   ./scripts/test.sh SMuFLMetadataTest MessageCenterTest      # Multiple classes
#   ./scripts/test.sh --generate-fixtures VoltaAlignmentFixtureTest  # Rewrite the class's golden fixture
#
# --generate-fixtures sets the songscribe.updateFixtures system property in the test JVM. A
# golden-file test that reads it writes its fixture from the current output instead of
# comparing against it. Open the rewritten fixture and check it before you commit it.
#
# Targets are checked against src/test/java before Gradle runs: an unknown class,
# a pattern, an e2e class without the e2e prefix, a unit/e2e mix, or --debug
# outside e2e all fail immediately with the command to use instead.
#
# There is deliberately no pattern form. A wildcard names an unbounded set of
# classes, which is the whole suite wearing a filter, and it defeats the check
# above because there is no one class to check it against. Name the classes.
#
# There is deliberately no form that runs both suites. e2e tests drive a real GUI,
# are slow, and need explicit approval before they run, so nothing reaches them by
# default — `e2e` has to be typed. Run the two in sequence when you want both.

set -euo pipefail

SCRIPT_DIR="$(cd "$(dirname "$0")" && pwd)"
PROJECT_DIR="$(cd "$SCRIPT_DIR/.." && pwd)"

# Same JDK as compile.sh and run.sh. The build pins a Java 25 toolchain, so this
# does not decide what compiles the code — it decides which JVM the Gradle daemon
# runs on, and a daemon differing from the one compile.sh warmed is a second
# daemon rather than a shared one.
source "$SCRIPT_DIR/set-java-home.sh"
TEST_SRC_DIR="$PROJECT_DIR/src/test/java"
E2E_SRC_DIR="$TEST_SRC_DIR/songscribe/e2e"

GRADLE_FLAGS=()
GRADLE_PROPS=()
TASKS=()
TEST_FILTERS=()
E2E_TARGETS=()
UNIT_TARGETS=()
UNKNOWN_TARGETS=()
EXPLICIT_TASK=""
DEBUG_REQUESTED=false

# Print each argument on its own line, then abort.
die() {
  printf '%s\n' "$@" >&2
  exit 1
}

# Extract the outer class name from a target such as `Foo`, `Foo.method`,
# `Foo$Nested.method` or `songscribe.e2e.Foo` — the first dot/dollar-separated
# component that starts with an uppercase letter.
outer_class() {
  local part
  local IFS='.$'

  # shellcheck disable=SC2086  # word splitting on IFS is the point
  for part in $1; do
    if [[ "$part" == [A-Z]* ]]; then
      echo "$part"
      return
    fi
  done
}

# Join targets into a runnable argument list, single-quoting the ones holding a
# `$` so the suggested command survives shell expansion.
quote_targets() {
  local target
  local quoted=()

  for target in "$@"; do
    if [[ "$target" == *'$'* ]]; then
      quoted+=("'$target'")
    else
      quoted+=("$target")
    fi
  done

  echo "${quoted[*]}"
}

# Echo `e2e`, `unit`, or nothing if no such test class exists.
classify_target() {
  local class
  class="$(outer_class "$1")"

  if [[ -z "$class" ]]; then
    return
  fi

  if [[ -f "$E2E_SRC_DIR/$class.java" ]]; then
    echo e2e
  elif [[ -n "$(find "$TEST_SRC_DIR" -name "$class.java" -print -quit)" ]]; then
    echo unit
  fi
}

while [[ "${1:-}" == --* ]]; do
  case "$1" in
    --debug)      GRADLE_PROPS+=("-Pe2eDebug"); DEBUG_REQUESTED=true ;;
    --keep-going) GRADLE_FLAGS+=("--continue"); GRADLE_PROPS+=("-PnoFailFast") ;;
    --generate-fixtures) GRADLE_PROPS+=("-PupdateFixtures") ;;
    *)            GRADLE_FLAGS+=("$1") ;;
  esac
  shift
done

case "${1:-}" in
  e2e)  EXPLICIT_TASK="e2e";  TASKS=("e2eTest"); shift ;;
  unit) EXPLICIT_TASK="unit"; TASKS=("test");    shift ;;
  # No arguments means the unit suite, never e2e. Reaching the GUI suite always
  # takes typing `e2e`, so no unqualified invocation can start it by accident.
  "")   EXPLICIT_TASK="unit"; TASKS=("test") ;;
esac

for arg in "$@"; do
  if [[ "$arg" == -Dtest=* || "$arg" == *[\*\?]* ]]; then
    die "Patterns are not accepted as targets: $arg" \
        "Name each test class. A pattern matches an unbounded set, so nothing here" \
        "can classify it as unit or e2e or check that it names anything at all."
  fi

  # Gradle matches a filter against the fully qualified name, so a bare class name is
  # anchored at a package boundary: `*.BeamTest` does not also run `MusicXmlBeamTest`.
  if [[ "$arg" == [a-z]* ]]; then
    TEST_FILTERS+=("--tests" "$arg")
  else
    TEST_FILTERS+=("--tests" "*.${arg}")
  fi

  case "$(classify_target "$arg")" in
    e2e)  E2E_TARGETS+=("$arg") ;;
    unit) UNIT_TARGETS+=("$arg") ;;
    *)    UNKNOWN_TARGETS+=("$arg") ;;
  esac
done

if [[ ${#UNKNOWN_TARGETS[@]} -gt 0 ]]; then
  die "No test class found under src/test/java for: ${UNKNOWN_TARGETS[*]}"
fi

# The unit task excludes e2e and the e2e task includes only e2e, so a target on
# the wrong side would silently match nothing.
if [[ "$EXPLICIT_TASK" == "unit" && ${#E2E_TARGETS[@]} -gt 0 ]]; then
  die "e2e tests cannot run under the unit task: ${E2E_TARGETS[*]}" \
      "Run: ./scripts/test.sh e2e $(quote_targets "${E2E_TARGETS[@]}")"
fi

if [[ "$EXPLICIT_TASK" == "e2e" && ${#UNIT_TARGETS[@]} -gt 0 ]]; then
  die "Not e2e tests: ${UNIT_TARGETS[*]}" \
      "Run: ./scripts/test.sh unit $(quote_targets "${UNIT_TARGETS[@]}")"
fi

# Bare names default to the unit task, so e2e classes must say so explicitly.
# Requiring the prefix also keeps e2e runs behind their approval prompt.
if [[ "$EXPLICIT_TASK" == "" && ${#E2E_TARGETS[@]} -gt 0 ]]; then
  if [[ ${#UNIT_TARGETS[@]} -gt 0 ]]; then
    die "Unit and e2e tests must be run separately." \
        "Run: ./scripts/test.sh unit $(quote_targets "${UNIT_TARGETS[@]}")" \
        "Then: ./scripts/test.sh e2e $(quote_targets "${E2E_TARGETS[@]}")"
  fi

  die "e2e tests need the e2e prefix: ${E2E_TARGETS[*]}" \
      "Run: ./scripts/test.sh e2e $(quote_targets "${E2E_TARGETS[@]}")"
fi

if [[ ${#TEST_FILTERS[@]} -gt 0 && ${#TASKS[@]} -eq 0 ]]; then
  TASKS=("test")
fi

if [[ "$DEBUG_REQUESTED" == true && "$EXPLICIT_TASK" != "e2e" ]]; then
  die "--debug applies to e2e tests only. Run: ./scripts/test.sh --debug e2e [targets]"
fi

# Keep the Gradle daemon's display access in sync with this session. Test workers are
# forked by the daemon and inherit its login session, so a daemon born in a headless
# context (SSH / Background) keeps forking headless workers even after you return to a
# GUI session — silently skipping the @RequiresDisplay UI tests. When this shell is in
# a GUI (Aqua) session but the daemon reports headless, it is stale: stop it so the next
# task spawns a fresh, display-capable daemon. On non-macOS, launchctl is absent and the
# guard is a no-op.
if [[ "$(launchctl managername 2>/dev/null || true)" == "Aqua" ]]; then
  DAEMON_HEADLESS="$("$PROJECT_DIR/gradlew" -q daemonHeadless --project-dir "$PROJECT_DIR" 2>/dev/null || true)"

  if [[ "$DAEMON_HEADLESS" == "true" ]]; then
    echo "Restarting stale headless Gradle daemon so UI tests can run..."
    "$PROJECT_DIR/gradlew" --stop >/dev/null 2>&1 || true
  fi
fi

echo "Compiling tests..."

if ! "$PROJECT_DIR/gradlew" -q testClasses --project-dir "$PROJECT_DIR"; then
  echo "Compilation failed."
  exit 1
fi

# The e2e tests click in real windows, and a click does not land while the display is asleep.
# `-u` wakes the display but holds it for seconds only, so `-d` keeps it on. `-w` releases both
# when this script exits, however it exits. caffeinate is absent outside macOS.
if [[ "$EXPLICIT_TASK" == "e2e" ]] && command -v caffeinate >/dev/null; then
  caffeinate -d -u -w "$$" >/dev/null 2>&1 &
fi

echo -n "Running tests..."

"$PROJECT_DIR/gradlew" "${GRADLE_FLAGS[@]}" "${GRADLE_PROPS[@]}" \
  "${TASKS[@]}" "${TEST_FILTERS[@]}" \
  --project-dir "$PROJECT_DIR" \
  2> /dev/null | grep -E -v '^(> Task :|[0-9]+ actionable|Consider enabling configuration cache)'
