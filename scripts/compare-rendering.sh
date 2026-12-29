#!/usr/bin/env bash
# Render songs with the code of a base commit and with the code of this tree, and compare the pixels.
# Usage: ./scripts/compare-rendering.sh [--songs=<folder>] <base-ref>
# Examples:
#   ./scripts/compare-rendering.sh develop
#   ./scripts/compare-rendering.sh --songs="$HOME/Music/songs" develop
#
# It renders the MusicXML fixtures of this tree, and each .musicxml file under the folder of
# --songs. Uncommitted changes of this tree are included. Each song is rendered at two zooms, with
# no selection, with a whole line selected and with one element selected. Each page is also painted
# in clipped strips, as Swing repaints a part of it.
#
# It reports each image that differs, with the area of the difference, each strip that paints
# outside its clip, and each song that did not open. The images stay in build/compare-rendering/base
# and build/compare-rendering/current, under the same names.
#
# Only the page is rendered: no overlay, such as the note preview, and no dialog.
#
# Both sides are rendered with the renderer of this tree. When the base does not compile with it, the
# base is rendered with the renderer of its own commit, if it has one. The script says so, because a
# difference can then come from the renderer.
#
# Exit status:
#   0  nothing differs, and no strip of the current code paints outside its clip
#   1  an image differs, or a strip of the current code paints outside its clip
#   2  the comparison did not run

set -euo pipefail

DIFFERENCE_FOUND=1
COULD_NOT_RUN=2

die() {
  printf '%s\n' "$@" >&2
  exit "$COULD_NOT_RUN"
}

trap 'exit "$COULD_NOT_RUN"' ERR

SCRIPT_DIR="$(cd "$(dirname "$0")" && pwd)"
PROJECT_DIR="$(cd "$SCRIPT_DIR/.." && pwd)"
RENDERER_PATH="src/test/java/songscribe/rendering"
OUTPUT_DIR="$PROJECT_DIR/build/compare-rendering"

# The value of DIFFERENCE_FOUND_STATUS in RenderingComparison.
JAVA_DIFFERENCE_FOUND=3

# shellcheck source-path=SCRIPTDIR source=set-java-home.sh
source "$SCRIPT_DIR/set-java-home.sh"

song_folders="$PROJECT_DIR/src/test/resources/fixtures"
base_ref=""

for arg in "$@"; do
  case "$arg" in
    --songs=*)
      songs_folder="${arg#--songs=}"

      if [[ ! -d "$songs_folder" ]]; then
        die "No such folder: $songs_folder"
      fi

      song_folders+=":$(cd "$songs_folder" && pwd)"
      ;;
    -*) die "Unknown option: $arg" ;;
    *) base_ref="$arg" ;;
  esac
done

if [[ -z "$base_ref" ]]; then
  die "Usage: ./scripts/compare-rendering.sh [--songs=<folder>] <base-ref>"
fi

if ! base_commit="$(git -C "$PROJECT_DIR" rev-parse --verify --quiet "$base_ref^{commit}")"; then
  die "No such commit: $base_ref"
fi

temp_dir="$(mktemp -d)"
base_tree="$temp_dir/base"

# A command that fails in an EXIT trap replaces the exit status of the script.
remove_base_tree() {
  git -C "$PROJECT_DIR" worktree remove --force "$base_tree" 2>/dev/null || true
  rm -rf "$temp_dir" || true
}

trap remove_base_tree EXIT

# Render the songs with the code of the tree $1 into the folder $2 of the output.
render() {
  local tree="$1"
  local name="$2"

  if ! RENDER_SONGS_FROM="$song_folders" RENDER_SONGS_TO="$OUTPUT_DIR/$name" \
    "$tree/scripts/test.sh" SongRenderer >"$OUTPUT_DIR/$name.log" 2>&1; then
    printf 'The %s code did not render. See %s\n' "$name" "$OUTPUT_DIR/$name.log" >&2
    return 1
  fi
}

# The exit status of compile.sh is 0 also when the compile fails. Only its last line tells.
# The compile.sh of an older base builds the project of the current directory, not its own.
base_compiles() {
  local log="$OUTPUT_DIR/base-compile.log"

  (cd "$base_tree" && ./scripts/compile.sh --test) >"$log" 2>&1 || true
  [[ "$(tail -n 1 "$log")" == "SUCCESS" ]]
}

base_has_renderer() {
  git -C "$base_tree" cat-file -e "HEAD:$RENDERER_PATH" 2>/dev/null
}

restore_base_renderer() {
  rm -rf "${base_tree:?}/$RENDERER_PATH"
  git -C "$base_tree" checkout --quiet -- "$RENDERER_PATH"
}

rm -rf "$OUTPUT_DIR"
mkdir -p "$OUTPUT_DIR"

git -C "$PROJECT_DIR" worktree add --quiet --detach "$base_tree" "$base_commit"

# The base can lack the renderer or hold another version, and both sides must render alike when they
# can. The renderer of this tree does not compile in a base whose constructors or methods it calls
# take other arguments.
rm -rf "${base_tree:?}/$RENDERER_PATH"
cp -R "$PROJECT_DIR/$RENDERER_PATH" "$base_tree/$RENDERER_PATH"

if ! base_compiles && base_has_renderer; then
  restore_base_renderer
  printf 'The base was rendered with its own renderer, so a difference can come from the renderer.\n'
fi

render "$base_tree" base &
base_job=$!
rendered=true

if ! render "$PROJECT_DIR" current; then
  rendered=false
fi

if ! wait "$base_job"; then
  rendered=false
fi

if [[ "$rendered" == false ]]; then
  exit "$COULD_NOT_RUN"
fi

if [[ ! -d "$OUTPUT_DIR/base" || ! -d "$OUTPUT_DIR/current" ]]; then
  die "A run rendered nothing. See $OUTPUT_DIR/base.log and $OUTPUT_DIR/current.log"
fi

java_status=0
"$JAVA_HOME/bin/java" -Djava.awt.headless=true -cp "$PROJECT_DIR/build/classes/java/test" \
  songscribe.rendering.RenderingComparison "$OUTPUT_DIR/base" "$OUTPUT_DIR/current" || java_status=$?

case "$java_status" in
  0) ;;
  "$JAVA_DIFFERENCE_FOUND") exit "$DIFFERENCE_FOUND" ;;
  *) die "The comparison failed." ;;
esac
