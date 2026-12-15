#!/usr/bin/env python3
"""Deny a Bash command that changes the content of a project file.

See "Changing Files" in .claude/rules/development.md.

A project file is a path inside the project that git does not ignore. The hook finds
redirections, `tee`, `sed -i`, `perl -i`, and Python code that writes a file: inline, in a
heredoc, or in a script in a temporary directory. It also reads the shell scripts that
`bash -c` and `bash <temporary file>` run.

A destination that the hook cannot resolve, such as a loop variable, counts as a project
file only when the command or the script names a path in the project.

The hook allows a command that it cannot parse. It does not judge `cp`, `mv`, `git apply`,
`patch`, or languages other than shell and Python.
"""

import ast
import itertools
import json
import os
import re
import subprocess
import sys
import tempfile

PROJECT = os.path.realpath(os.environ.get("CLAUDE_PROJECT_DIR") or os.getcwd())
TEMP_ROOTS = tuple({os.path.realpath(path) for path in ("/tmp", tempfile.gettempdir())})

# Stands for text that is known only when the command runs.
UNKNOWN = "$"
MAX_CANDIDATES = 50
MAX_DEPTH = 3

TOKEN = re.compile(
    r"(?P<redirect>&>>?|\d*>(?:>|\|)?(?!&))"
    r"|(?P<duplicate>\d*[<>]&[\d-]?)"
    r"|(?P<input><<<|<<|<)"
    r"|(?P<separator>\|[|&]?|&&?|;+|\n|[()])"
    r"|(?P<word>(?:\\.|'[^']*'|\"(?:\\.|[^\"\\])*\"|[^\s;&|<>()'\"\\])+)",
    re.DOTALL,
)
QUOTED_PART = re.compile(r"'([^']*)'|\"((?:\\.|[^\"\\])*)\"|\\(.)", re.DOTALL)
HEREDOC = re.compile(r"(?<!<)<<-?[ \t]*(['\"]?)([A-Za-z_]\w*)\1")
ASSIGNMENT = re.compile(r"([A-Za-z_]\w*)=(.*)", re.DOTALL)
VARIABLE = re.compile(r"\$(?:\{(\w+)\}|(\w+))")
PREFIX_WORDS = {"do", "then", "else", "if", "while", "!", "{", "time", "sudo", "env", "command"}
SHELLS = {"bash", "sh", "zsh"}
PYTHON = re.compile(r"python[\d.]*$")
SED_IN_PLACE = re.compile(r"-[A-Za-z]*i|--in-place")
PERL_IN_PLACE = re.compile(r"-[acflnpstuwSTUWX0-9]*i")
PYTHON_WRITE = re.compile(r"write_text|write_bytes|open\([^)]*['\"][wax]b?\+?['\"]")
WRITE_MODE = re.compile(r"[rbt]*[wax+][rbt+]*$")

REASON = """This Bash command changes a project file ({target}). Make the change with a tool instead:

  Edit                          -> exact replacements; send one call for each, all in one message
  replace_in_files              -> the same text or regex in many places (dry_run: true first)
  replace_in_files (regex mode) -> a long block, without a quote of all of it (expected_count: 1)
  Write                         -> a new file, or a full rewrite
  ide_* and jet_brains_* tools  -> Java members, names, signatures, moves and call patterns

Do not write the same change as a different script. See "Changing Files" in
.claude/rules/development.md. If this command writes only outside the project, give the
destination as a literal path."""


class ProjectWrite(Exception):
    """A write to a project file, with the destination as its argument."""


def unquote(word):
    def part(match):
        single, double, escaped = match.groups()

        if single is not None:
            return single

        if double is not None:
            return re.sub(r"\\([\"\\$`])", r"\1", double)

        return escaped

    return QUOTED_PART.sub(part, word)


def literal_prefix(path):
    """Return the part of a path before the first variable or wildcard."""
    return re.split(r"[$*?\[{`]", path, maxsplit=1)[0]


def is_inside(path, root):
    return path == root or path.startswith(root + os.sep)


def is_ignored(path):
    return subprocess.run(["git", "-C", PROJECT, "check-ignore", "-q", path], check=False).returncode == 0


class Scope:
    """The directory, variables and path names that one command or script sees."""

    def __init__(self, cwd, variables=None):
        self.cwd = cwd
        self.variables = dict(variables or {})
        self.names_project = False

    def absolute(self, path):
        # A string literal in a script can hold a null character, which realpath rejects.
        return os.path.realpath(os.path.join(self.cwd, os.path.expanduser(path.replace("\0", ""))))

    def expand(self, text):
        def value(match):
            name = match.group(1) or match.group(2)
            return self.variables.get(name, os.environ.get(name, UNKNOWN))

        return VARIABLE.sub(value, text)

    def note(self, text):
        """Record whether a word or a string literal names an existing project path."""
        prefix = literal_prefix(text)

        if "\n" in text or not prefix:
            return

        path = self.absolute(prefix)

        if prefix != text and not os.path.exists(path):
            path = os.path.dirname(path)

        if path != PROJECT and is_inside(path, PROJECT) and os.path.exists(path):
            self.names_project = True

    def check_write(self, path):
        """Raise ProjectWrite if a write to this path changes a project file."""
        prefix = literal_prefix(path)

        if not prefix:
            if self.names_project:
                raise ProjectWrite("a destination that only the run resolves")

            return

        absolute = self.absolute(prefix)

        if is_inside(absolute, PROJECT) and not is_ignored(absolute):
            raise ProjectWrite(path)


def extract_heredocs(command):
    """Return the command without its heredoc bodies, and the bodies by placeholder name."""
    bodies = {}
    output = []
    lines = command.split("\n")
    index = 0

    while index < len(lines):
        line = lines[index]
        index += 1

        for match in list(HEREDOC.finditer(line)):
            end = next((i for i in range(index, len(lines)) if lines[i].strip() == match.group(2)), None)

            if end is None:
                continue

            name = f"__heredoc_{len(bodies)}__"
            bodies[name] = "\n".join(lines[index:end])
            line = line.replace(match.group(0), f"<< {name}", 1)
            index = end + 1

        if not line.lstrip().startswith("#"):
            output.append(line)

    return "\n".join(output), bodies


def split_commands(command):
    """Yield the words, the redirection targets and the heredoc name of each simple command."""
    words, targets, heredoc, pending = [], [], None, None

    for match in TOKEN.finditer(command.replace("\\\n", " ")):
        kind = match.lastgroup

        if kind == "separator":
            yield words, targets, heredoc
            words, targets, heredoc, pending = [], [], None, None
        elif kind == "word":
            word = unquote(match.group())

            if pending == "redirect":
                targets.append(word)
            elif pending == "input":
                heredoc = word
            else:
                words.append(word)

            pending = None
        elif kind != "duplicate":
            pending = kind

    yield words, targets, heredoc


class PythonWrites(ast.NodeVisitor):
    """Checks each file write in Python code."""

    def __init__(self, scope, arguments):
        self.scope = scope
        self.arguments = arguments
        self.values = {}

    def check(self, tree):
        for node in ast.walk(tree):
            if isinstance(node, ast.Constant) and isinstance(node.value, str):
                self.scope.note(node.value)
            elif isinstance(node, ast.Assign):
                for target in node.targets:
                    if isinstance(target, ast.Name):
                        self.values.setdefault(target.id, []).append(node.value)

        self.visit(tree)

    def resolve(self, node, depth=0):
        """Return the strings that an expression can give, with UNKNOWN for each unknown part."""
        if depth > MAX_CANDIDATES:
            return [UNKNOWN]

        def combine(nodes, separator):
            choices = [self.resolve(each, depth + 1) for each in nodes]
            joined = (separator.join(parts) for parts in itertools.product(*choices))
            return list(itertools.islice(joined, MAX_CANDIDATES)) or [UNKNOWN]

        if isinstance(node, ast.Constant):
            return [str(node.value)]

        if isinstance(node, ast.Name) and node.id in self.values:
            return [text for value in self.values[node.id] for text in self.resolve(value, depth + 1)][:MAX_CANDIDATES]

        if isinstance(node, ast.BinOp) and isinstance(node.op, (ast.Add, ast.Div)):
            return combine([node.left, node.right], "/" if isinstance(node.op, ast.Div) else "")

        if isinstance(node, ast.JoinedStr):
            return combine(node.values, "")

        if isinstance(node, ast.FormattedValue):
            return self.resolve(node.value, depth + 1)

        if isinstance(node, ast.Call) and node.args:
            name = getattr(node.func, "attr", getattr(node.func, "id", ""))

            if name in {"Path", "str", "join", "expanduser", "abspath"}:
                return combine(node.args, "/")

        if isinstance(node, ast.Subscript) and getattr(node.value, "attr", "") == "argv":
            position = getattr(node.slice, "value", None)
            position = getattr(position, "value", position)

            if isinstance(position, int) and 0 <= position < len(self.arguments):
                return [self.arguments[position]]

        return [UNKNOWN]

    def visit_Call(self, node):
        self.generic_visit(node)
        destination = self.destination(node)

        if destination is not None:
            for path in self.resolve(destination):
                self.scope.check_write(path)

    @staticmethod
    def destination(node):
        """Return the expression that names the file a call writes, or None."""
        function = node.func
        is_method = isinstance(function, ast.Attribute)
        name = function.attr if is_method else getattr(function, "id", "")

        if is_method and name in {"write_text", "write_bytes"}:
            return function.value

        if name != "open":
            return None

        is_path_method = is_method and getattr(function.value, "id", "") not in {"io", "codecs", "os"}
        mode_position = 0 if is_path_method else 1
        modes = [keyword.value for keyword in node.keywords if keyword.arg == "mode"]
        modes += node.args[mode_position:mode_position + 1]
        writes = any(
            isinstance(mode, ast.Constant) and isinstance(mode.value, str) and WRITE_MODE.match(mode.value)
            for mode in modes
        )

        if not writes:
            return None

        if is_path_method:
            return function.value

        return node.args[0] if node.args else None


def add_imported_modules(tree, directory, scope, written, seen):
    """Put the code of each module that stands beside a temporary script into its tree."""
    names = []

    for node in ast.walk(tree):
        if isinstance(node, ast.Import):
            names += [alias.name for alias in node.names]
        elif isinstance(node, ast.ImportFrom) and node.module:
            names.append(node.module)

    for name in names:
        path = os.path.join(directory, name.replace(".", os.sep) + ".py")

        if path in seen:
            continue

        seen.add(path)
        code = read_temporary_script(path, scope, written)

        if code is not None:
            module = ast.parse(code)
            add_imported_modules(module, directory, scope, written, seen)
            tree.body = module.body + tree.body


def check_python(code, arguments, scope, written):
    try:
        tree = ast.parse(code)
        add_imported_modules(tree, os.path.dirname(scope.absolute(arguments[0])), scope, written, set())
    except (SyntaxError, ValueError):
        # An unquoted heredoc can hold shell variables, which are not Python.
        if PYTHON_WRITE.search(code):
            for literal in re.findall(r"['\"]([^'\"\n]+)['\"]", code):
                scope.note(literal)

            scope.check_write(UNKNOWN)

        return

    PythonWrites(scope, arguments).check(tree)


def read_temporary_script(path, scope, written):
    """Return the text of a script in a temporary directory, or None for any other script."""
    absolute = scope.absolute(path)

    if absolute in written:
        return written[absolute]

    in_temporary = any(is_inside(absolute, root) for root in TEMP_ROOTS)

    if not in_temporary or is_inside(absolute, PROJECT) or not os.path.isfile(absolute):
        return None

    with open(absolute, encoding="utf-8", errors="replace") as script:
        return script.read()


def check_interpreter(program, words, stdin, scope, written, depth):
    """Check the code that a Python or shell command runs."""
    code, arguments = stdin, ["-"]

    for index, word in enumerate(words):
        if word.startswith("-") and word.endswith("c") and index + 1 < len(words):
            code, arguments = words[index + 1], ["-c"] + words[index + 2:]
            break

        if word == "-":
            arguments = words[index:]
            break

        if not word.startswith("-"):
            code, arguments = read_temporary_script(word, scope, written), words[index:]
            break

    if code is None:
        return

    if PYTHON.match(program):
        check_python(code, arguments, scope, written)
    else:
        check_shell(code, scope, depth + 1)


def check_in_place(words, scope):
    """Check a `sed -i` or `perl -i`, alone or run by `xargs` or `find -exec`."""
    runner = os.path.basename(words[0])
    editors = {"sed": SED_IN_PLACE, "gsed": SED_IN_PLACE, "perl": PERL_IN_PLACE}
    start = next((i for i, word in enumerate(words) if os.path.basename(word) in editors), None)

    if start is None or (start > 0 and runner not in {"xargs", "find"}):
        return

    flag = editors[os.path.basename(words[start])]

    if any(flag.match(word) for word in words[start + 1:]):
        # The files come last. With `xargs` or `find` they are not in the command.
        scope.check_write(words[-1] if start == 0 else UNKNOWN)


def check_shell(command, scope, depth=0):
    if depth > MAX_DEPTH:
        return

    text, bodies = extract_heredocs(command)
    commands = list(split_commands(text))
    written = {}

    for words, targets, heredoc in commands:
        while words and (words[0] in PREFIX_WORDS or ASSIGNMENT.match(words[0])):
            assignment = ASSIGNMENT.match(words.pop(0))

            if assignment:
                value = scope.expand(assignment.group(2))
                scope.variables[assignment.group(1)] = value
                scope.note(value)

        words = [scope.expand(word) for word in words]
        targets = [scope.expand(target) for target in targets]
        stdin = bodies.get(heredoc)

        for word in words:
            scope.note(word)

        for target in targets:
            # A number is the operand of a comparison, as in `(( count > 3 ))`.
            if not target.isdigit():
                scope.check_write(target)

                if stdin is not None:
                    written[scope.absolute(target)] = stdin

        if not words:
            continue

        program = os.path.basename(words[0])

        if program == "cd" and len(words) > 1 and UNKNOWN not in words[1]:
            scope.cwd = scope.absolute(words[1])
        elif program == "tee":
            for word in words[1:]:
                if not word.startswith("-"):
                    scope.check_write(word)
        elif PYTHON.match(program) or program in SHELLS:
            check_interpreter(program, words[1:], stdin, scope, written, depth)
        else:
            check_in_place(words, scope)


def main():
    payload = json.load(sys.stdin)
    command = payload.get("tool_input", {}).get("command", "")

    try:
        check_shell(command, Scope(payload.get("cwd") or PROJECT))
    except ProjectWrite as write:
        print(json.dumps({
            "hookSpecificOutput": {
                "hookEventName": "PreToolUse",
                "permissionDecision": "deny",
                "permissionDecisionReason": REASON.format(target=write),
            }
        }))


if __name__ == "__main__":
    main()
