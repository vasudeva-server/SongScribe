#!/usr/bin/env bash
# Run tests via Gradle
# Usage: ./scripts/test.sh [--debug] [--seed=<number>] [--keep-going] [--<gradle-flag>...] [unit|e2e|ClassName|ClassName.method|...]
# Examples:
#   ./scripts/test.sh                                          # Unit tests only (same as `unit`)
#   ./scripts/test.sh e2e                                      # e2e tests only
#   ./scripts/test.sh e2e FontChooserTest                      # Specific e2e class (e2e prefix required)
#   ./scripts/test.sh e2e FontChooserTest.testFoo              # Specific e2e method
#   ./scripts/test.sh unit                                     # Unit tests only
#   ./scripts/test.sh --keep-going                             # Unit tests, continue past failures
#   ./scripts/test.sh --debug e2e                              # e2e tests with debug pausing (e2e only)
#   ./scripts/test.sh --seed=1234 e2e                          # e2e tests, method order of seed 1234 (e2e only)
#   ./scripts/test.sh SMuFLMetadataTest                        # Specific unit class
#   ./scripts/test.sh SMuFLMetadataTest.testNoteHeadWidthSsIsPositiveAndPlausible
#   ./scripts/test.sh 'OuterTest$NestedClass'      # Nested class, placeholder names (single quotes prevent $ expansion)
#   ./scripts/test.sh 'OuterTest$NestedClass.method'
#   ./scripts/test.sh SMuFLMetadataTest SongTitleTest          # Multiple classes
#
# e2e methods run in random order, so that a test that depends on state another test
# leaves behind fails. The run prints `e2e method order seed: <seed>`. --seed=<number>
# repeats that order.
#
# Targets are checked against src/test/java before Gradle runs: an unknown class,
# a pattern, an e2e class without the e2e prefix, a unit/e2e mix, or --debug or --seed
# outside e2e all fail immediately with the command to use instead. So does a target
# that runs no test although its class file exists: an abstract class (the refusal lists
# its concrete subclasses), a class that holds no test, and a nested class or a method
# that the file does not declare (a method must carry a test annotation).
#
# There is deliberately no pattern form. A wildcard names an unbounded set of
# classes, which is the whole suite wearing a filter, and it defeats the check
# above because there is no one class to check it against. Name the classes.
#
# There is deliberately no form that runs both suites. e2e tests drive a real GUI,
# are slow, and take over the mouse and keyboard, so nothing reaches them by
# default — `e2e` has to be typed. Run the two in sequence when you want both.
#
# One e2e run goes at a time across all worktrees of the repository. While another run holds
# the lock, a run waits, and prints one line that names the lock directory.

set -euo pipefail

SCRIPT_DIR="$(cd "$(dirname "$0")" && pwd)"
PROJECT_DIR="$(cd "$SCRIPT_DIR/.." && pwd)"

# Same JDK as compile.sh and run.sh. The build pins a Java 25 toolchain, so this
# does not decide what compiles the code — it decides which JVM the Gradle daemon
# runs on, and a daemon differing from the one compile.sh warmed is a second
# daemon rather than a shared one.
source "$SCRIPT_DIR/set-java-home.sh"
source "$SCRIPT_DIR/user-is-away.sh"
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
SEED_REQUESTED=false
REFUSALS=()
TEST_ANNOTATION_PATTERN='@(Test|ParameterizedTest|RepeatedTest|TestFactory|TestTemplate)([^A-Za-z0-9_]|$)'

# Print each argument on its own line, then abort.
die() {
  printf '%s\n' "$@" >&2
  exit 1
}

readonly MAX_LONG_DIGITS="9223372036854775807"
readonly MIN_LONG_DIGITS="9223372036854775808"

# Abort unless $1 is an optional minus sign and digits that fit a signed 64-bit number.
require_seed() {
  local seed="$1"
  local digits="${seed#-}"
  local limit="$MAX_LONG_DIGITS"

  if [[ "$seed" == -* ]]; then
    limit="$MIN_LONG_DIGITS"
  fi

  if [[ ! "$digits" =~ ^[0-9]+$ ]]; then
    die "Bad seed '$seed'. Run: ./scripts/test.sh --seed=<number> e2e [targets]"
  fi

  digits="${digits#"${digits%%[!0]*}"}"
  digits="${digits:-0}"

  # Equal-length digit strings compare correctly as strings; -gt would overflow at 64 bits.
  # shellcheck disable=SC2071
  if (( ${#digits} > ${#limit} )) || { (( ${#digits} == ${#limit} )) && [[ "$digits" > "$limit" ]]; }; then
    die "Seed '$seed' does not fit a signed 64-bit number. Run: ./scripts/test.sh --seed=<number> e2e [targets]"
  fi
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

# Echo the path of the source file of a test class, or nothing.
class_file() {
  find "$TEST_SRC_DIR" -name "$1.java" -print -quit
}

# Succeed when the class declaration at column 0 of the file has the `abstract` modifier.
is_abstract_class() {
  local file="$1"
  local class="$2"

  grep -Eq "^[a-z -]*abstract[a-z -]* class $class([^A-Za-z0-9_]|$)" "$file"
}

# Succeed when the file holds a JUnit test annotation, matched as a whole name so that
# `@TestInstance` does not count.
has_test_annotation() {
  grep -Eq "$TEST_ANNOTATION_PATTERN" "$1"
}

# Echo the direct subclasses of a class, one on each line.
direct_subclasses() {
  grep -rhE "^[a-z -]*class [A-Za-z0-9_]+[^{]*extends $1([^A-Za-z0-9_]|\$)" "$TEST_SRC_DIR" \
    | sed -E 's/^[a-z -]*class ([A-Za-z0-9_]+).*/\1/' || true
}

# Echo the concrete subclasses of an abstract class, direct and indirect, one on each
# line in alphabetical order. An abstract subclass is followed, not listed.
concrete_subclasses() {
  local pending=("$1")
  local seen=" "
  local current
  local sub
  local sub_file

  while [[ ${#pending[@]} -gt 0 ]]; do
    current="${pending[0]}"
    pending=("${pending[@]:1}")

    for sub in $(direct_subclasses "$current"); do
      if [[ "$seen" == *" $sub "* ]]; then
        continue
      fi

      seen+="$sub "
      sub_file="$(class_file "$sub")"

      if [[ -n "$sub_file" ]] && is_abstract_class "$sub_file" "$sub"; then
        pending+=("$sub")
      else
        echo "$sub"
      fi
    done
  done | LC_ALL=C sort -u
}

# Succeed when the file declares a class of the given name.
declares_class() {
  grep -Eq "class $2([^A-Za-z0-9_]|$)" "$1"
}

# Succeed when the file declares a method of the given name that carries a test
# annotation. The annotation may sit on earlier lines, among other annotations, and may
# span lines. A declaration, `;` or `}` ends what the annotation could belong to.
declares_test_method() {
  local file="$1"
  local method="$2"

  awk -v method="$method" -v annotation="$TEST_ANNOTATION_PATTERN" '
    $0 ~ annotation { annotated = 1 }
    annotated && $0 ~ "[[:space:]]" method "[[:space:]]*\\(" { found = 1; exit }
    /;[[:space:]]*$/ || /\}[[:space:]]*$/ || /\)[[:space:]]*(throws[^{]*)?\{[[:space:]]*$/ \
      || /(class|interface|enum|record) .*\{[[:space:]]*$/ { annotated = 0 }
    END { exit found ? 0 : 1 }
  ' "$file"
}

# Echo the refusal of a target that runs no test although its class file exists, one
# line each, or nothing when the target is runnable.
target_refusal() {
  local target="$1"
  local class
  local file
  local rest
  local nested
  local method=""
  local name

  class="$(outer_class "$target")"
  file="$(class_file "$class")"
  rest="${target#*"$class"}"

  if [[ "$rest" == *.* ]]; then
    method="${rest#*.}"
    rest="${rest%%.*}"
  fi

  if is_abstract_class "$file" "$class"; then
    echo "$class is abstract and runs no test."
    local subclasses
    subclasses="$(concrete_subclasses "$class")"

    if [[ -n "$subclasses" ]]; then
      echo "Name the subclasses that you need:"

      while IFS= read -r name; do
        echo "  $name"
      done <<<"$subclasses"
    fi

    return
  fi

  if ! has_test_annotation "$file"; then
    echo "$class holds no test."
    return
  fi

  IFS='$' read -ra nested <<<"$rest"

  for name in "${nested[@]}"; do
    if [[ -n "$name" ]] && ! declares_class "$file" "$name"; then
      echo "$class does not hold a class named $name."
      return
    fi
  done

  if [[ -n "$method" ]] && ! declares_test_method "$file" "$method"; then
    echo "$class does not hold a test method named $method."
  fi
}

# Add the refusal of every target to REFUSALS.
collect_refusals() {
  local target
  local refusal

  for target in "$@"; do
    refusal="$(target_refusal "$target")"

    if [[ -n "$refusal" ]]; then
      REFUSALS+=("$refusal")
    fi
  done
}

readonly MAX_UNLOCK_WAIT_SECONDS=5
readonly SCREENSAVER_PROCESS=ScreenSaverEngine

# A screensaver that runs when the e2e run starts stays in front of the app, so the tests' clicks
# and dialogs never reach it. caffeinate keeps a new one from starting, but does not stop one that
# already runs. A screensaver that asks for the password leaves the screen locked when it stops,
# which require_unlocked_screen then reports.
stop_screensaver() {
  if pgrep -x "$SCREENSAVER_PROCESS" >/dev/null; then
    killall "$SCREENSAVER_PROCESS" 2>/dev/null || true
  fi
}

# macOS can unlock by itself when the display wakes, but not after the user locked the screen.
# The clicks of the e2e tests then land on the lock screen, and every test fails.
require_unlocked_screen() {
  local waited=0

  while is_screen_locked; do
    if (( waited >= MAX_UNLOCK_WAIT_SECONDS )); then
      die "The screen is locked, so no e2e test ran. Unlock it, then run the same command again."
    fi

    sleep 1
    waited=$(( waited + 1 ))
  done
}

readonly E2E_LOCK_POLL_SECONDS=5

# Echo the lock directory, which every worktree shares.
e2e_lock_dir() {
  echo "$(git -C "$PROJECT_DIR" rev-parse --path-format=absolute --git-common-dir)/e2e-test.lock"
}

# Echo the process id that the lock holds, or nothing.
e2e_lock_owner() {
  cat "$1/pid" 2>/dev/null || true
}

# Succeed when the lock names no run of this script that is still alive. The command is checked,
# because macOS gives the id of a process that ended to a new one.
is_e2e_lock_abandoned() {
  local lock="$1"
  local owner

  owner="$(e2e_lock_owner "$lock")"

  # A run that just made the directory has not written its id yet.
  if [[ -z "$owner" ]]; then
    sleep 1
    owner="$(e2e_lock_owner "$lock")"
  fi

  if [[ -z "$owner" ]]; then
    return 0
  fi

  [[ "$(ps -p "$owner" -o command= 2>/dev/null || true)" != *test.sh* ]]
}

# Make an abandoned lock this run's own. Fail when it is not abandoned, or when another waiting run
# takes it over. The inner directory lets one waiting run at a time check the lock and rewrite it:
# without it, a second run could replace the id of the first.
take_over_e2e_lock() {
  local lock="$1"
  local taken=1

  if ! mkdir "$lock/takeover" 2>/dev/null; then
    return 1
  fi

  if is_e2e_lock_abandoned "$lock" && echo "$$" >"$lock/pid"; then
    taken=0
  fi

  rmdir "$lock/takeover" 2>/dev/null || true
  return "$taken"
}

# Return when this run holds the lock.
acquire_e2e_lock() {
  local lock="$1"
  local announced=false

  while true; do
    if mkdir "$lock" 2>/dev/null; then
      echo "$$" >"$lock/pid"
      return
    fi

    if [[ ! -d "$lock" ]]; then
      # The other run released the lock after the mkdir above, unless its parent is not writable.
      if [[ ! -w "$(dirname "$lock")" ]]; then
        die "Cannot make the e2e lock $lock."
      fi

      continue
    fi

    if is_e2e_lock_abandoned "$lock" && take_over_e2e_lock "$lock"; then
      return
    fi

    if [[ "$announced" == false ]]; then
      echo "Waiting for another e2e run to end (process $(e2e_lock_owner "$lock"), lock $lock)..."
      announced=true
    fi

    sleep "$E2E_LOCK_POLL_SECONDS"
  done
}

# Release the lock when this run holds it. A run that stops while it waits releases nothing.
release_e2e_lock() {
  local lock="$1"

  if [[ "$(e2e_lock_owner "$lock")" == "$$" ]]; then
    rm -rf "$lock"
  fi
}

finish_e2e_run() {
  release_e2e_lock "$E2E_LOCK"

  if [[ "$STARTED_UNATTENDED" == true ]]; then
    record_unattended_run_end
  fi
}

while [[ "${1:-}" == --* ]]; do
  case "$1" in
    --debug)     GRADLE_PROPS+=("-Pe2eDebug"); DEBUG_REQUESTED=true ;;
    --seed=*)     require_seed "${1#--seed=}"; GRADLE_PROPS+=("-Pe2eSeed=${1#--seed=}"); SEED_REQUESTED=true ;;
    --keep-going) GRADLE_FLAGS+=("--continue"); GRADLE_PROPS+=("-PnoFailFast") ;;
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

collect_refusals "$@"

if [[ ${#REFUSALS[@]} -gt 0 ]]; then
  die "${REFUSALS[@]}"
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

if [[ "$SEED_REQUESTED" == true && "$EXPLICIT_TASK" != "e2e" ]]; then
  die "--seed applies to e2e tests only. Run: ./scripts/test.sh --seed=<number> e2e [targets]"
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

# The check comes before the lock, because the clicks of the run that holds it count as input, and
# before caffeinate, which wakes the display. Both make the user seem present.
if [[ "$EXPLICIT_TASK" == "e2e" ]]; then
  STARTED_UNATTENDED=false

  if command -v osascript >/dev/null; then
    if user_is_away || no_input_since_unattended_run; then
      STARTED_UNATTENDED=true
    fi
  fi

  E2E_LOCK="$(e2e_lock_dir)"
  trap finish_e2e_run EXIT
  acquire_e2e_lock "$E2E_LOCK"
fi

# The e2e tests click in real windows, and a click does not land while the display is asleep.
# `-u` wakes the display but holds it for seconds only, so `-d` keeps it on. `-w` releases both
# when this script exits, however it exits. caffeinate is absent outside macOS.
if [[ "$EXPLICIT_TASK" == "e2e" ]] && command -v caffeinate >/dev/null; then
  caffeinate -d -u -w "$$" >/dev/null 2>&1 &
  stop_screensaver
  require_unlocked_screen
fi

echo -n "Running tests..."

"$PROJECT_DIR/gradlew" "${GRADLE_FLAGS[@]}" "${GRADLE_PROPS[@]}" \
  "${TASKS[@]}" "${TEST_FILTERS[@]}" \
  --project-dir "$PROJECT_DIR" \
  2> /dev/null | grep -E -v '^(> Task :|[0-9]+ actionable|Consider enabling configuration cache)'
