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
#   - Every alternative of the pattern is a symbol name, bare or decorated: `Foo`,
#     `Foo\b`, `bar\(`, `Foo.BAR`, `new Foo\(`. That is a symbol query by shape.
#     PROSE=1 excuses it only when the search ignores case, which asks about a
#     word. Without that flag the transcript must show that a symbol tool was tried
#     for each name. A self-declared flag can be typed reflexively; a prior tool
#     call cannot be faked the same way. A symbol tool that finds nothing is
#     evidence too: that is the fallback condition in .claude/rules/ide.md.
#
#   - Every alternative is a phrase: lowercase words with a space or a hyphen
#     between them, none of them a Java keyword. No symbol has that shape, so the
#     search passes.
#
#   - Anything else, such as a regex or a declaration, can be either. It must say
#     PROSE=1.
#
# PROSE=1 on a command with no rg/grep search does nothing, and is denied so that it
# does not become a reflex prefix.
#
# cat on a .java path is denied outright, with no escape hatch: it prints a whole
# file of any size past the Read hook, which sees only the Read tool. cat
# redirected into the file writes it, so this hook does not judge it. sed, head and
# tail are denied when they print more than MAX_PRINTED_LINES of Java.
#
# Every fault in a command is reported at once, each with the part that caused it.
#
# This hook does not judge a command that changes a file, such as sed -i or perl -i.
# no-bash-edit.py does.

set -euo pipefail

# Matched as a standalone word or statement anywhere in the command, not only at the
# front: requiring it to lead means it cannot be written inside a loop or a pipeline,
# and `PROSE=1 bash -c '...'` is a wrapper nobody should have to think of.
readonly ESCAPE_HATCH='(^|[[:space:]])PROSE=1([[:space:];&]|$)'

# The most lines of Java that one sed, head or tail can print.
readonly MAX_PRINTED_LINES=150

# The most characters of a denied command that the reason repeats.
readonly MAX_QUOTED_LENGTH=100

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

has_escape_hatch() {
  grep -qE "$ESCAPE_HATCH" <<< "$written"
}

reasons=""

# $1 is the part of the command at fault, and $2 is what to do in its place.
add_reason() {
  local culprit advice="$2"
  culprit=$(sed -E 's/^[[:space:]]+//; s/[[:space:]]+$//' <<< "$1")

  if ((${#culprit} > MAX_QUOTED_LENGTH)); then
    culprit="${culprit:0:MAX_QUOTED_LENGTH}..."
  fi

  reasons+="${reasons:+$'\n'}\`$culprit\`: $advice"
}

deny_for_reasons() {
  jq -n --arg reason "$reasons" \
    '{hookSpecificOutput: {hookEventName: "PreToolUse", permissionDecision: "deny", permissionDecisionReason: $reason}}'
}

# Judged per pipeline segment, so a .java path that is another command's argument
# (`git diff -- Foo.java | head`) does not count against the text tool beside it.
readonly TEXT_TOOL='(^|[[:space:]])cat([[:space:]]|$)'
readonly JAVA_PATH='\.java\b'
readonly CAT_INTO_JAVA='(^|[[:space:]])cat[[:space:]].*>[[:space:]]*[^[:space:]]*\.java\b'

cats_java_source() {
  local segment="$1"

  ! grep -qE "$CAT_INTO_JAVA" <<< "$segment" &&
    grep -qE "$TEXT_TOOL" <<< "$segment" &&
    grep -qE "$JAVA_PATH" <<< "$segment"
}

# --- Split a search into its pattern and its paths (not a shell parser) ---
#
# A quoted argument stays one word. A multi-word phrase that splits gives a first
# word that looks like a symbol name.
readonly SHELL_WORD='("([^"\]|\\.)*"|'\''[^'\'']*'\''|[^[:space:]"'\'']+)+'

query=""
operands=""

# Print a shell word without its quotes. A quote inside a quoted word stays, because it
# tells a search for a string literal from a search for a name.
unquote() {
  local word="$1"

  if [[ "$word" =~ ^\'([^\']*)\'$ || "$word" =~ ^\"(([^\"\\]|\\.)*)\"$ ]]; then
    printf '%s' "${BASH_REMATCH[1]}"
  else
    printf '%s' "${word//[\"\']/}"
  fi
}

# Set `query` to the pattern and `operands` to the paths, one on each line.
parse_search() {
  local word bare next=""
  local -a positionals=()
  query=""
  operands=""

  while IFS= read -r word; do
    bare=$(unquote "$word")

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

# --- How many lines of Java does a sed, head or tail print? ---

readonly LINE_PRINTER='^[[:space:]({]*((do|then|else|[A-Za-z_][A-Za-z0-9_]*=[^[:space:]]*)[[:space:]]+)*(sed|head|tail)[[:space:]]+(.*)$'
readonly STDOUT_REDIRECT='(^|[^0-9&])>[^&]'
readonly SED_RANGE='[0-9]+(,(\+?[0-9]+|\$))?p'
readonly DEFAULT_HEAD_LINES=10

# Print the number of lines in a file, or 0 when the name is a glob, a variable or a
# file that does not exist.
line_count() {
  local path
  path=$(normalize_path "$1")

  if [[ "$path" != /* ]]; then
    path="$repo_root/$path"
  fi

  if [[ -f "$path" ]]; then
    wc -l < "$path" | tr -d ' '
  else
    printf '0'
  fi
}

# $1 is the script of a `sed -n`, and $2 the length of its input, or 0 for unknown. A
# range between two patterns counts as nothing, because its length is not known.
sed_printed_lines() {
  local script="$1" input_length="$2"
  local range first last printed=0

  while IFS= read -r range; do
    if [[ -z "$range" ]]; then
      continue
    fi

    range=${range%p}
    first=${range%%,*}
    last=${range#*,}

    case "$last" in
      '$') last="$input_length" ;;
      +*) last=$((first + ${last#+})) ;;
    esac

    if ((input_length > 0 && last > input_length)); then
      last="$input_length"
    fi

    if ((last >= first)); then
      printed=$((printed + last - first + 1))
    fi
  done <<< "$(grep -oE "$SED_RANGE" <<< "$script")"

  printf '%s' "$printed"
}

# $1 is head or tail, $2 its options, and $3 the length of one file, or 0 for unknown.
end_printed_lines() {
  local tool="$1" options="$2" file_length="$3"
  local count="$DEFAULT_HEAD_LINES"

  if [[ "$options" =~ (^|[[:space:]])(-n[[:space:]]*|--lines[=[:space:]]|-)(\+?[0-9]+) ]]; then
    count=${BASH_REMATCH[3]}
  fi

  if [[ "$tool" == tail && "$count" == +* ]]; then
    count=$((file_length - ${count#+} + 1))
  fi

  if ((file_length > 0 && count > file_length)); then
    count="$file_length"
  fi

  printf '%s' "$count"
}

# Print how many lines of .java files a sed, head or tail command puts in its output.
java_lines_printed() {
  local segment="$1"
  local tool arguments word length options="" total=0 printed=0
  local -a lengths=()

  if [[ ! "$segment" =~ $LINE_PRINTER ]]; then
    printf '0'
    return
  fi

  tool=${BASH_REMATCH[3]}
  arguments=${BASH_REMATCH[4]}

  if [[ "$arguments" =~ $STDOUT_REDIRECT ]]; then
    printf '0'
    return
  fi

  while IFS= read -r word; do
    word=${word//[\"\'\)]/}

    if [[ "$word" == *.java ]]; then
      length=$(line_count "$word")
      lengths+=("$length")
      total=$((total + length))
    else
      options+=" $word"
    fi
  done <<< "$(grep -oE "$SHELL_WORD" <<< "$arguments")"

  if ((${#lengths[@]} == 0)); then
    printf '0'
    return
  fi

  if [[ "$tool" != sed ]]; then
    for length in "${lengths[@]}"; do
      printed=$((printed + $(end_printed_lines "$tool" "$options" "$length")))
    done
  elif [[ "$options" =~ (^|[[:space:]])-[A-Za-z]*n ]]; then
    printed=$(sed_printed_lines "$options" "$total")
  else
    printed="$total"
  fi

  printf '%s' "$printed"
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

# Whether a `git grep` names a revision. The symbol tools index only the working tree,
# which the current commit is too close to for its search to be a different question.
searches_old_revision() {
  local lead="$1" operand commit head

  if [[ ! "$lead" =~ (^|[[:space:]])git[[:space:]] || -z "$operands" ]]; then
    return 1
  fi

  head=$(git -C "$repo_root" rev-parse HEAD)

  while IFS= read -r operand; do
    commit=$(git -C "$repo_root" rev-parse --verify --quiet "$operand^{commit}" 2>/dev/null) || continue

    if [[ "$commit" != "$head" ]]; then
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

  if searches_old_revision "$lead"; then
    return 1
  fi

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

# A search for where a type is constructed. ide_find_references answers it, because a
# Java constructor has the name of its class.
readonly CTOR_CALL_SHAPE='^new[[:space:]]+([A-Z][A-Za-z0-9_]*)'

# The parts of a regular expression that match a set of texts, so what holds one is not
# one name.
readonly OPEN_ENDED='[][*+{\]'

readonly PHRASE_SHAPE="^[a-z][a-z',]*( [a-z][a-z',]*)+\$"

# Print the alternatives of a pattern, one on each line.
alternatives_of() {
  sed -E 's/\\\|/|/g' <<< "$1" | tr '|' '\n'
}

# Print the symbol name that an alternative asks for, or nothing when it asks for
# something else. Of a qualified name, that is the last part.
symbol_name() {
  local text="$1" name
  text=$(sed -E -e 's/\\[bB<>]//g' -e 's/\\([().])/\1/g' -e 's/[()^$?]//g' <<< "$text")

  if [[ "$text" =~ $OPEN_ENDED || "$text" == *.java ]]; then
    return
  fi

  if [[ "$text" =~ $CTOR_CALL_SHAPE ]]; then
    printf '%s' "${BASH_REMATCH[1]}"
    return
  fi

  text=${text%.}
  text=${text#.}
  name=${text##*.}

  if [[ "${text//./}" =~ $IDENT_SHAPE && "$name" =~ $IDENT_SHAPE && ! "$name" =~ $JAVA_KEYWORD ]]; then
    printf '%s' "$name"
  fi
}

# Print the names that a pattern asks for, one on each line, or nothing when one of its
# alternatives is not a name.
symbol_names() {
  local alternative name names=""

  while IFS= read -r alternative; do
    name=$(symbol_name "$alternative")

    if [[ -z "$name" ]]; then
      return
    fi

    names+="$name"$'\n'
  done <<< "$(alternatives_of "$1")"

  printf '%s' "$names"
}

is_phrase_search() {
  local alternative word

  while IFS= read -r alternative; do
    alternative=$(sed -E 's/\[[-_ ]+\]|-/ /g' <<< "$alternative")

    if [[ ! "$alternative" =~ $PHRASE_SHAPE ]]; then
      return 1
    fi

    for word in $alternative; do
      if [[ "$word" =~ $JAVA_KEYWORD ]]; then
        return 1
      fi
    done
  done <<< "$(alternatives_of "$1")"
}

# Record a reason when a search over Java source is not allowed.
judge_java_search() {
  local arguments="$1" query="$2"
  local names name untried=""

  if is_phrase_search "$query"; then
    return 0
  fi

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

  names=$(symbol_names "$query")

  if [[ -n "$names" ]]; then
    while IFS= read -r name; do
      if ! serena_evidence "$name"; then
        untried+="${untried:+, }$name"
      fi
    done <<< "$names"

    if [[ -n "$untried" ]]; then
      add_reason "$arguments" "first try ide_find_references or jet_brains_find_symbol for $untried. For an English word, use PROSE=1 with -i."
    fi

    return 0
  fi

  if ! has_escape_hatch; then
    add_reason "$arguments" "searches Java. Use the symbol tools, or PROSE=1 when the question is about text."
  fi
}

upstream=""
has_search=false

while IFS=$'\t' read -r link segment; do
  if [[ "$link" == start ]]; then
    upstream=""
  fi

  if [[ "$segment" =~ ^[[:space:]\(\{]*cd[[:space:]]+([^[:space:]\)]+) ]]; then
    target=${BASH_REMATCH[1]}
    base=$(normalize_path "$target")
  fi

  if cats_java_source "$segment"; then
    add_reason "$segment" "use Read or jet_brains_find_symbol for Java, not cat."
  fi

  printed_lines=$(java_lines_printed "$segment")

  if ((printed_lines > MAX_PRINTED_LINES)); then
    add_reason "$segment" "prints $printed_lines lines of Java, and the limit is $MAX_PRINTED_LINES. Use jet_brains_find_symbol or Read."
  fi

  if runs_search "$segment"; then
    has_search=true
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

if [[ "$has_search" == false ]] && has_escape_hatch; then
  add_reason "PROSE=1" "it affects only an rg or grep search. Remove it."
fi

if [[ -n "$reasons" ]]; then
  deny_for_reasons
fi
