#!/usr/bin/env bash
# Deny rg/grep searches over Java source. Those are usages queries, and rg
# answers them incompletely. See .claude/rules/ide.md.
#
# Classification is on the search *target*, not the pattern shape: everything we
# want to catch (callers, field usages, symbol overviews, type relationships) is
# a search over .java. A target is Java when it is a .java file, is inside one of
# JAVA_ROOTS, or holds one of them.
#
# Each search in a command is judged on its own, by the files it names. A search at
# the end of a pipe that names no file is judged by what the commands in front of it
# print: `git status | grep foo` passes, and `sed -n 1,9p Foo.java | grep foo` is the
# same search as `grep foo Foo.java`.
#
# Three kinds of query get told apart, and they are gated differently:
#
#   - A search whose pattern is a single bare identifier (PascalCase,
#     camelCase, snake_case, UPPER_SNAKE — one token, no spaces) is a symbol
#     query by shape. PROSE=1 excuses it only when the search ignores case, which
#     asks about a word. Without that flag it must show evidence that a
#     serena symbol tool was actually tried for that identifier recently. A
#     self-declared flag can be typed reflexively; a prior tool call in the
#     transcript cannot be faked the same way. If the identifier is genuinely
#     just an English word that happens to be one token, running find_symbol on
#     it and getting nothing back *is* the required evidence — that is exactly
#     the documented fallback condition in .claude/rules/ide.md ("reach for
#     rg only when a jet_brains_* tool returns no results").
#
#   - A search whose pattern is "new SomeType(" is a constructor call-site
#     query by shape, gated the same way as a bare identifier (evidence, not
#     PROSE=1) against the type name — Java constructors are named after their
#     class, so ide_find_references on the constructor answers it directly. It
#     fails the bare-identifier shape (the space makes it multi-token) but is
#     no less a symbol query, and letting PROSE=1 through here would make every
#     constructor-usage search "add PROSE=1" instead of "use serena".
#
#   - A search whose pattern is neither of the above (a phrase, a regex with
#     alternation/spaces, a quoted sentence) cannot be a symbol query by shape
#     — Java declarations and English phrases don't collide here the way
#     identifiers and constructor calls do — and is gated the old way: it must
#     say PROSE=1.
#
# A PROSE=1 that appears on a command that isn't an rg/grep search at all does
# nothing (see the first check below) and is denied so it doesn't calcify into
# a reflex prefix.
#
# cat on a .java path is denied outright, with no escape hatch: it prints a whole
# file of any size past the Read hook, which sees only the Read tool. cat
# redirected into the file writes it, so this hook does not judge it.
#
# This hook does not judge a command that changes a file, such as sed -i or perl -i.
# no-bash-edit.py does.

set -euo pipefail

# Matched as a standalone word anywhere in the command, not only at the front:
# requiring it to lead means it cannot be written inside a loop or a pipeline, and
# `PROSE=1 bash -c '...'` is a wrapper nobody should have to think of.
readonly ESCAPE_HATCH='(^|[[:space:]])PROSE=1([[:space:]]|$)'

# How many trailing lines of the transcript JSONL to scan for a prior serena
# symbol query. Bounded for hook latency; "recently" is deliberately loose —
# the rule is "tried serena first this session for this name", not "in the
# immediately preceding tool call".
readonly TRANSCRIPT_TAIL=500

# Read stdin once — a second jq invocation against the same pipe would see
# EOF, since the first jq call already consumed it.
hook_input=$(cat)
cmd=$(jq -r '.tool_input.command // ""' <<< "$hook_input")
transcript=$(jq -r '.transcript_path // ""' <<< "$hook_input")

# Drop the body of every quoted heredoc (`<<'EOF'`, `<<"EOF"`), keeping the line
# that opens it. A quoted body is literal data this shell never executes, so a
# command writing a document that happens to name a .java path would otherwise be
# classified as a search over Java source. The opener stays because the real
# command lives on it.
strip_heredoc_bodies() {
  local line out="" delimiter=""

  while IFS= read -r line; do
    if [[ -n "$delimiter" ]]; then
      if [[ "$line" =~ ^[[:space:]]*"$delimiter"[[:space:]]*$ ]]; then
        delimiter=""
      fi

      continue
    fi

    if [[ "$line" =~ \<\<-?[[:space:]]*[\'\"]([A-Za-z_][A-Za-z0-9_]*)[\'\"] ]]; then
      delimiter="${BASH_REMATCH[1]}"
    fi

    out+="$line"$'\n'
  done <<< "$1"

  printf '%s' "$out"
}

# Print one line for each simple command: `pipe` when it reads the output of the
# line before, else `start`, then a tab, then the command. Only a separator outside
# quotes splits, because a pattern or a script can hold `|`, `;` and `&`.
#
# The text of a `sed -i` or `perl -i` command is left out. The .java names in its
# script and its operands would otherwise count as the target of a search beside it.
# Only the perl switches that take no text can stand before the `i`, because the
# module name in `-Mstrict` also holds one.
split_segments() {
  awk '
    function flush(next_link) {
      if (segment ~ sed_edit || segment ~ perl_edit) {
        segment = ""
      }

      gsub(/\n/, " ", segment)
      printf "%s\t%s\n", link, segment
      segment = ""
      link = next_link
    }

    BEGIN {
      link = "start"
      single_quote = sprintf("%c", 39)
      prefix = "^[ \t]*((do|then|else|xargs|[{(]|[A-Za-z_][A-Za-z0-9_]*=[^ \t]*)[ \t]+)*"
      sed_edit = prefix "sed[ \t]+(.*[ \t])?(-[A-Za-z]*i|--in-place)"
      perl_edit = prefix "perl[ \t]+(.*[ \t])?-[acflnpstuwSTUWX0-9]*i"
    }

    { text = text $0 "\n" }

    END {
      for (i = 1; i <= length(text); i++) {
        char = substr(text, i, 1)

        if (char == "\\" && quote != single_quote) {
          segment = segment char substr(text, ++i, 1)
        } else if (quote != "") {
          segment = segment char

          if (char == quote) {
            quote = ""
          }
        } else if (char == "\"" || char == single_quote) {
          quote = char
          segment = segment char
        } else if (char == "&" && (segment ~ /[<>]$/ || substr(text, i + 1, 1) == ">")) {
          # A redirection, such as `2>&1` or `&>file`.
          segment = segment char
        } else if (char == "|" && substr(text, i + 1, 1) != "|") {
          if (substr(text, i + 1, 1) == "&") {
            i++
          }

          flush("pipe")
        } else if (char ~ /[;|&\n]/) {
          if (substr(text, i + 1, 1) == char) {
            i++
          }

          flush("start")
        } else {
          segment = segment char
        }
      }

      flush("start")
    }
  ' <<< "$1"
}

written=$(strip_heredoc_bodies "$cmd")
segments=$(split_segments "$written")
cmd=$(cut -f 2- <<< "$segments")

matches() {
  local pattern="$1"
  grep -qE "$pattern" <<< "$cmd"
}

has_escape_hatch() {
  grep -qE "$ESCAPE_HATCH" <<< "$written"
}

deny() {
  local reason="$1"
  jq -n --arg reason "$reason" \
    '{hookSpecificOutput: {hookEventName: "PreToolUse", permissionDecision: "deny", permissionDecisionReason: $reason}}'
  exit 0
}

# Judged per pipeline segment, so a .java path that is another command's argument
# (`git diff -- Foo.java | head`) does not count against the text tool beside it.
readonly TEXT_TOOL='(^|[[:space:]])cat([[:space:]]|$)'
readonly JAVA_PATH='\.java\b'
readonly CAT_INTO_JAVA='(^|[[:space:]])cat[[:space:]].*>[[:space:]]*[^[:space:]]*\.java\b'

cats_java_source() {
  local segment

  while IFS= read -r segment; do
    if grep -qE "$CAT_INTO_JAVA" <<< "$segment"; then
      continue
    fi

    if grep -qE "$TEXT_TOOL" <<< "$segment" && grep -qE "$JAVA_PATH" <<< "$segment"; then
      return 0
    fi
  done <<< "$cmd"

  return 1
}

if cats_java_source; then
  read -r -d '' reason <<'EOF' || true
This prints Java source through cat, which bypasses the Read hook. See .claude/rules/ide.md.

  find_symbol("Class/member", include_body=true) -> one member's source
  get_symbols_overview(file)                     -> what a class contains
  Read(file, offset, limit)                      -> raw lines at a known place
  sed -n, head, tail                             -> raw lines in Bash
EOF

  deny "$reason"
fi

# Not a text search at all. A stray PROSE=1 here has no effect anywhere below,
# so catch it rather than let it silently pass as a habit.
if ! matches '\b(rg|grep)\b'; then
  if has_escape_hatch; then
    deny 'PROSE=1 has no effect on a command that is not an rg/grep search — it only ever excuses a text search over Java source. Drop it.'
  fi
  exit 0
fi

# --- Split a search into its pattern and its paths (not a shell parser) ---
#
# A quoted argument stays one word. A multi-word phrase that splits gives a first
# word that looks like a symbol name.
readonly SHELL_WORD='("([^"\]|\\.)*"|'\''[^'\'']*'\''|[^[:space:]"'\'']+)+'

query=""
operands=""

# Set `query` to the pattern and `operands` to the paths, one on each line.
parse_search() {
  local word bare next=""
  local -a positionals=()
  query=""
  operands=""

  while IFS= read -r word; do
    bare=${word//[\"\']/}

    case "$next" in
      pattern)
        query="$bare"
        next=""
        continue
        ;;
      skip)
        next=""
        continue
        ;;
    esac

    case "$word" in
      -e | --regexp) next=pattern ;;
      -f | -m | -A | -B | -C | -g | -t | -T | --glob | --type | --type-not | --context | '>' | '>>' | '2>' | '<') next=skip ;;
      -* | *[\<\>]\&* | [0-9]\>* | \>*) ;;
      *) positionals+=("$bare") ;;
    esac
  done <<< "$(grep -oE "$SHELL_WORD" <<< "$1" | tail -n +2)"

  set -- ${positionals[@]+"${positionals[@]}"}

  if [[ -z "$query" && $# -gt 0 ]]; then
    query="$1"
    shift
  fi

  for word in "$@"; do
    word=${word//[\)\`]/}

    if [[ "$word" =~ [A-Za-z.] ]]; then
      operands+="${operands:+$'\n'}$word"
    fi
  done
}

# --- Does a search read Java source? ---

# The directories that hold Java, relative to the repository root.
readonly JAVA_ROOTS=(src/main/java src/test/java checks/src/main/java codegen/src/main/java lookandfeel/src/main/java)

repo_root=$(cd "$(dirname "$0")/../.." && pwd)
readonly repo_root

# The commands that print the content of the files they name. The output of any
# other command, such as `git status` or `find`, is not Java source. `git show` is
# not one: it prints a past revision, which the symbol tools do not index.
readonly CONTENT_PRINTER='(^|[[:space:](])(cat|sed|head|tail|awk|rg|grep)([[:space:]]|$)'

# `rg` or `grep` as a word of its own, which `git log --grep` is not.
readonly SEARCH_COMMAND='(^|[^-A-Za-z0-9_.])((rg|grep)([[:space:]].*)?)$'

readonly JAVA_TYPE_FILTER='(^|[[:space:]])(-t[[:space:]]*|--type[= ])java([[:space:]]|$)'

# A filter that names an extension or a type. `--include=*` names neither.
readonly FILE_FILTER='(^|[[:space:]])((--include=|--glob[= ]|-g[[:space:]]*)[\"'\'']?[^![:space:]]*\.[A-Za-z{]|(--type[= ]|-t[[:space:]]+)[a-z])'
readonly JAVA_EXCLUDED='(--exclude=|--glob[= ]!?|-g[[:space:]]*)[\"'\'']?!?\*\.java([\"'\''[:space:]]|$)'

# The main checkout and each worktree of this repository.
readonly CHECKOUT_PATH='^/.*/SongScribe(-worktrees/[^/]+)?(/(.*))?$'

# The directory that the last `cd` moved to. Empty is the repository root.
base=""

# Print a path relative to the repository root, without quotes. A path outside the
# repository stays absolute.
normalize_path() {
  local path="$1"
  path=${path//[\"\'\)\`]/}
  path=${path/#\~/$HOME}

  if [[ "$path" != /* && "$path" != "~"* && "$path" != "\$"* && -n "$base" ]]; then
    path="$base/$path"
  fi

  if [[ "$path" == "$repo_root" ]]; then
    path=""
  fi

  path=${path#"$repo_root"/}

  if [[ "$path" =~ $CHECKOUT_PATH ]]; then
    path=${BASH_REMATCH[3]}
  fi

  while [[ "$path" == ./* || "$path" == */. ]]; do
    path=${path#./}
    path=${path%/.}
  done

  if [[ "$path" == . ]]; then
    path=""
  fi

  printf '%s' "${path%/}"
}

# A path reads Java when it names a .java file, is inside a Java root, or holds one.
is_java_path() {
  local path root
  path=$(normalize_path "$1")

  if [[ -z "$path" || "$path" == *.java ]]; then
    return 0
  fi

  for root in "${JAVA_ROOTS[@]}"; do
    # The unquoted pattern lets a glob such as src/*/java match a root.
    # shellcheck disable=SC2053
    if [[ "$path" == *"$root"* || "$root" == $path || "$root" == $path/* ]]; then
      return 0
    fi
  done

  return 1
}

# Tell a path from the other words of a command.
is_path() {
  local word="${1//[\"\'\)\`]/}"

  if [[ "$word" == -* || "$word" == *[\<\>]* ]]; then
    return 1
  fi

  [[ "$word" == */* || "$word" =~ \.[A-Za-z]+$ || -e "$repo_root/$(normalize_path "$word")" && "$word" =~ [A-Za-z.] ]]
}

has_java_path() {
  local word
  local -a words
  # The target of a `cd` is where paths start, not a path that is read.
  read -ra words <<< "$(sed -E 's/(^|[[:space:]])cd[[:space:]]+[^[:space:]]+/ /g' <<< "${1//$'\n'/ }")"

  for word in ${words[@]+"${words[@]}"}; do
    if is_path "$word" && is_java_path "${word#*:}"; then
      return 0
    fi
  done

  return 1
}

# Text that names no path reads the working directory.
names_java() {
  local text="$1" word
  local -a words

  if has_java_path "$text"; then
    return 0
  fi

  read -ra words <<< "${text//$'\n'/ }"

  for word in ${words[@]+"${words[@]}"}; do
    if is_path "$word"; then
      return 1
    fi
  done

  is_java_path "."
}

# A variable operand can hold any path, so the whole command decides.
searches_java() {
  local operand

  if [[ -z "$operands" ]]; then
    is_java_path "."
    return
  fi

  while IFS= read -r operand; do
    if [[ "$operand" == *"\$"* ]]; then
      if has_java_path "$cmd" || { [[ -n "$base" ]] && is_java_path "."; }; then
        return 0
      fi
    elif is_java_path "$operand"; then
      return 0
    fi
  done <<< "$operands"

  return 1
}

# $1 is the text in front of rg/grep, which can be `xargs` or a `find` with -exec.
# $3 holds the commands whose output is piped into this one, one on each line.
reads_java() {
  local lead="$1" arguments="$2" upstream="$3"
  local source first_source

  if grep -qE "$JAVA_TYPE_FILTER" <<< "$arguments"; then
    return 0
  fi

  if grep -qE -e "$JAVA_EXCLUDED" <<< "$arguments" && grep -qF '!' <<< "$arguments$cmd"; then
    return 1
  fi

  if grep -qE -e "$FILE_FILTER" <<< "$arguments"; then
    grep -qE '[.{,]java\b' <<< "$arguments"
    return
  fi

  if [[ "$lead" =~ (^|[[:space:]])xargs([[:space:]]|$) ]]; then
    names_java "$upstream $lead $operands"
    return
  fi

  if [[ "$lead" =~ (^|[[:space:]])find([[:space:]]|$) ]]; then
    names_java "$lead"
    return
  fi

  if [[ -z "$upstream" || -n "$operands" ]]; then
    searches_java
    return
  fi

  first_source=${upstream%%$'\n'*}

  if grep -qE "$CONTENT_PRINTER" <<< "$first_source" && names_java "$first_source"; then
    return 0
  fi

  # A later command that names no path only filters what the first one printed.
  while IFS= read -r source; do
    if grep -qE "$CONTENT_PRINTER" <<< "$source" && has_java_path "$source"; then
      return 0
    fi
  done <<< "$upstream"

  return 1
}

# Quoted text is data, not a command, unless a shell runs it.
runs_search() {
  local segment="$1"

  if ! grep -qE '(^|[[:space:]])((ba|z)?sh[[:space:]]+-[a-z]*c|eval)([[:space:]]|$)' <<< "$segment"; then
    segment=$(sed -E -e "s/'[^']*'//g" -e 's/"([^"$`]|\$[^("])*"//g' <<< "$segment")
  fi

  [[ "$segment" =~ $SEARCH_COMMAND ]]
}

# `grep -v` on the output of a pipe only removes lines. It asks nothing.
only_removes_lines() {
  local arguments="$1"

  [[ -z "$operands" ]] &&
    grep -qE '(^|[[:space:]])(-[A-Za-z]*v[A-Za-z]*|--invert-match)([[:space:]]|$)' <<< "$arguments"
}

serena_evidence() {
  local ident="$1"
  [[ -f "$transcript" ]] || return 1
  tail -n "$TRANSCRIPT_TAIL" "$transcript" 2>/dev/null | jq -e -r \
    --arg ident "$ident" \
    'select(.type == "assistant") | .message.content[]?
     | select(.type == "tool_use")
     | select(.name | test("(jet_brains_find_symbol|ide_find_references)$"))
     | (.input | tostring)
     | select(test("\\b" + $ident + "\\b"))' \
    >/dev/null 2>&1
}

readonly IDENT_SHAPE='^[A-Za-z_][A-Za-z0-9_]*$'
readonly JAVA_KEYWORD='^(abstract|assert|boolean|break|case|catch|class|continue|default|do|double|else|enum|extends|final|finally|for|if|implements|import|instanceof|int|interface|new|null|package|permits|private|protected|public|record|return|sealed|static|super|switch|synchronized|this|throw|throws|try|var|void|while|yield)$'

# "new SomeException(" and friends: a constructor call-site search. This is
# multi-token (fails IDENT_SHAPE) but is still a symbol query, not prose — it
# asks where a type is constructed, which ide_find_references answers directly
# for each constructor (Java constructors are named after their class).
# PROSE=1 must not excuse it, or every usages query for a
# constructor becomes "add PROSE=1" instead of "use serena".
readonly CTOR_CALL_SHAPE='^new[[:space:]]+([A-Za-z_][A-Za-z0-9_]*)'

# Deny one search over Java source, or return when it is allowed.
judge_java_search() {
  local arguments="$1" query="$2"
  local class_name reason

  # A search for a constructor declaration passes.
  if grep -qE '\\s\*\\\(' <<< "$arguments"; then
    return 0
  fi

  # Markers only ever appear in comments, and no symbolic tool finds them.
  if grep -qE '\b(TODO|FIXME|XXX|HACK)\b' <<< "$arguments"; then
    return 0
  fi

  # A search that ignores case asks about a word, which no symbol tool answers.
  if has_escape_hatch && grep -qE '(^|[[:space:]])(-[A-Za-z]*i[A-Za-z]*|--ignore-case)([[:space:]]|$)' <<< "$arguments"; then
    return 0
  fi

  # A keyword such as `import` has the shape of an identifier and names no symbol.
  if [[ "$query" =~ $IDENT_SHAPE && ! "$query" =~ $JAVA_KEYWORD ]]; then
    if serena_evidence "$query"; then
      return 0
    fi

    deny "\"$query\" looks like a single symbol name, not prose. PROSE=1 does not excuse this — it only covers phrase/text search, and a bare identifier is a symbol query by shape.

Try serena first:
  find_symbol(\"$query\")
  ide_find_references(language: \"Java\", symbol: \"<package>.Class#$query\")

If \"$query\" is genuinely just a word, not a Java symbol, running find_symbol on it and getting nothing back is itself the evidence this hook looks for — run it, then retry the rg/grep command."
  fi

  if [[ "$query" =~ $CTOR_CALL_SHAPE ]]; then
    class_name="${BASH_REMATCH[1]}"

    if serena_evidence "$class_name"; then
      return 0
    fi

    deny "\"$query\" is a constructor call-site search for $class_name, not prose. PROSE=1 does not excuse this — it only covers phrase/text search, and a constructor call is a symbol query by shape.

Use these first:
  find_symbol(\"$class_name\")
  ide_find_references(language: \"Java\", symbol: \"<package>.$class_name#$class_name(ParamType)\")

If \"$class_name\" is genuinely not a Java type, running find_symbol on it and getting nothing back is itself the evidence this hook looks for — run it, then retry the rg/grep command."
  fi

  # Not identifier-shaped: a real phrase/regex search. This is the case PROSE=1
  # exists for.
  if has_escape_hatch; then
    return 0
  fi

  read -r -d '' reason <<'EOF' || true
This searches Java source, where rg answers incompletely: it searches only the
paths you name, matches text rather than types, and counts comments and string
literals as code.

Use serena:
  find_symbol("Name")                            -> the declaring file (relative_path is optional)
  ide_find_references(language, symbol)          -> every usage
  get_symbols_overview(file)                     -> what a class contains
  type_hierarchy("Class", file)                  -> extends/implements

PROSE=1 is not a way around this rule — it is for the questions serena cannot
answer, because they are about text rather than about symbols:
  - does this literal / comment / Javadoc phrase appear anywhere
  - what does this file's raw text look like at these lines
Put PROSE=1 anywhere in the command as its own word; it need not come first, so
it works inside a loop or a pipeline.

You do not need it for a search that names only paths outside the Java roots
(src/main/java and src/test/java, and src/main/java of checks, codegen and
lookandfeel), or that filters output which is
not Java source (git status | grep ...) — those already pass untouched. A search
naming no path at all reads this whole repo, so it counts as searching Java.
EOF

  deny "$reason"
}

upstream=""

while IFS=$'\t' read -r link segment; do
  if [[ "$link" == start ]]; then
    upstream=""
  fi

  if [[ "$segment" =~ ^[[:space:]\(\{]*cd[[:space:]]+([^[:space:]\)]+) ]]; then
    target=${BASH_REMATCH[1]}
    base=$(normalize_path "$target")
  fi

  if runs_search "$segment"; then
    [[ "$segment" =~ $SEARCH_COMMAND ]]
    arguments=${BASH_REMATCH[2]}
    lead=${segment%"$arguments"}
    parse_search "$arguments"

    if [[ "$link" == pipe ]] && only_removes_lines "$arguments"; then
      :
    elif reads_java "$lead" "$arguments" "$upstream"; then
      judge_java_search "$arguments" "$query"
    fi
  fi

  upstream+="${upstream:+$'\n'}$segment"
done <<< "$segments"
