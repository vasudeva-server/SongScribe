#!/usr/bin/env bash
SCRIPT_DIR="$(cd "$(dirname "$0")" && pwd)"
PROJECT_DIR="$(cd "$SCRIPT_DIR/.." && pwd)"
source "$SCRIPT_DIR/set-java-home.sh"

if [[ "$1" == "clean" ]]; then
  "$PROJECT_DIR/gradlew" -p "$PROJECT_DIR" -q clean
fi

if [[ "$1" == "--test" ]]; then
  goal="testClasses"
else
  goal="classes"
fi

if "$PROJECT_DIR/gradlew" -p "$PROJECT_DIR" -q "$goal"; then
  echo "SUCCESS"
else
  echo "FAILURE"
fi
