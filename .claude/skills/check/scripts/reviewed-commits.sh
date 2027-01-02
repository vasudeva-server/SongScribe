#!/usr/bin/env bash
# Keep the record of the commits that /check reviewed, and find the commits that it did not.
# Usage:
#   reviewed-commits.sh unreviewed [-- <pathspec>...]
#   reviewed-commits.sh record <commit>...
#   reviewed-commits.sh stage <snapshot>
#
# unreviewed  Prints one line "commit <hash> <subject>" for each commit of HEAD that no review
#             covered, oldest first. Then prints one line "diff <command>" for each group of them
#             that no reviewed commit separates. The last command includes the uncommitted changes of
#             tracked files. Prints nothing when there is nothing to review. The pathspecs limit the
#             files of the diff commands.
# record      Adds the commits to the record.
# stage       Makes the index the content of <snapshot>, a stash commit made on HEAD, without the
#             findings file. The files of the working tree do not change. Prints one line for each
#             file whose present content differs from the snapshot.
#
# The record is plans/reviewed-commits. The line "base <hash> <subject>" names a commit of develop:
# it and every commit before it count as reviewed. Each other line is the identity of a reviewed
# commit and its subject, which is there for the reader only.
#
# The identity is the patch ID: a hash of the changed lines. A rebase gives a commit a new hash and
# keeps its patch ID. A commit that an amend, a squash or the resolution of a conflict changed gets a
# new one, and counts as not reviewed. Changes in plans/ are not part of it, because no review covers
# that folder.
#
# Exit status: 0 on success, 1 when the command cannot be done.

set -euo pipefail

readonly RECORD="plans/reviewed-commits"
readonly FINDINGS="plans/check-findings.md"
readonly NOT_REVIEWED_FILES=':!plans'

die() {
  printf '%s\n' "$@" >&2
  exit 1
}

# Prints nothing for a commit that changes no file outside plans/.
# No context lines: a change that the base branch made beside them would change the identity.
identity() {
  git diff-tree -p -U0 --full-index "$1^1" "$1" -- . "$NOT_REVIEWED_FILES" |
    git patch-id --stable |
    cut -d ' ' -f 1
}

is_recorded() {
  grep -q "^$1 " "$RECORD"
}

quoted() {
  local argument

  for argument in "$@"; do
    printf " '%s'" "${argument//\'/\'\\\'\'}"
  done
}

print_diff() {
  printf 'diff git diff %s --' "$1"
  quoted "${pathspecs[@]}" "$NOT_REVIEWED_FILES"
  printf '\n'
}

unreviewed() {
  pathspecs=(.)

  if (($# > 0)); then
    [[ "$1" == "--" && $# -gt 1 ]] || die "Write the pathspecs after --."
    pathspecs=("${@:2}")
  fi

  local base
  base=$(awk '$1 == "base" { print $2; exit }' "$RECORD")
  [[ -n "$base" ]] || die "$RECORD has no base line."
  git merge-base --is-ancestor "$base" HEAD ||
    die "The base of $RECORD, $base, is not a commit of this branch."

  local -a diffs=()
  local commit commit_identity commits start='' end=''
  commits=$(git rev-list --reverse --first-parent "$base..HEAD")

  for commit in $commits; do
    commit_identity=$(identity "$commit")

    # It must not split a group, because it has nothing to review.
    if [[ -z "$commit_identity" ]]; then
      continue
    fi

    if is_recorded "$commit_identity"; then
      if [[ -n "$start" ]]; then
        diffs+=("$start^1 $end")
        start=''
      fi

      continue
    fi

    start=${start:-$commit}
    end=$commit
    git log -1 --format='commit %H %s' "$commit"
  done

  if [[ -n "$start" ]]; then
    diffs+=("$start^1")
  elif ! git diff --quiet HEAD -- . "$NOT_REVIEWED_FILES"; then
    diffs+=("HEAD")
  fi

  local range

  for range in ${diffs[@]+"${diffs[@]}"}; do
    print_diff "$range"
  done
}

record() {
  (($# > 0)) || die "Name at least one commit."

  local commit commit_identity

  for commit in "$@"; do
    git rev-parse --verify --quiet "$commit^{commit}" > /dev/null || die "$commit is not a commit."
  done

  for commit in "$@"; do
    commit_identity=$(identity "$commit")

    if [[ -n "$commit_identity" ]] && ! is_recorded "$commit_identity"; then
      printf '%s %s\n' "$commit_identity" "$(git log -1 --format=%s "$commit")" >> "$RECORD"
    fi
  done
}

stage() {
  (($# == 1)) || die "Name one snapshot."

  local snapshot=$1

  # The index would otherwise undo each commit that came after the snapshot.
  [[ "$(git rev-parse "$snapshot^1")" == "$(git rev-parse HEAD)" ]] ||
    die "HEAD moved after the snapshot $snapshot."

  git read-tree "$snapshot"
  git reset --quiet -- "$FINDINGS"
  git status --porcelain --untracked-files=all -- . ":!$FINDINGS" | grep -v '^[^ ?] ' || true
}

cd "$(git rev-parse --show-toplevel)"
[[ -f "$RECORD" ]] || die "$RECORD does not exist."

command=${1:-}
shift || true

case "$command" in
  unreviewed) unreviewed "$@" ;;
  record) record "$@" ;;
  stage) stage "$@" ;;
  *) die "Usage: reviewed-commits.sh unreviewed [-- <pathspec>...] | record <commit>... | stage <snapshot>" ;;
esac
