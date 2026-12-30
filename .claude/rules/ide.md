Use the `serena` `jet_brains_*` tools and the `intellij-index` `ide_*` tools for all Java exploration and refactoring. `rg`, `grep`, `Read` and `Glob` are the fallbacks — reach for them only when no tool below can answer, the file is not Java, or the IDE connection is unavailable.

Never put a text search over Java in a Bash command with other work. The search hook blocks the whole command, and the other work is lost with it. When a text search over Java is necessary, send it as its own Bash call.

The hook judges a text search over Java by its pattern:

- **Symbol names**, also with `\b`, `\(`, a qualifier or `|` between them: denied until `jet_brains_find_symbol` or `ide_find_references` was tried for each name.
- **A phrase**, such as `lyric editor`: passes.
- **Any other text**, such as a string literal, a comment or a regular expression: passes with `PROSE=1` in front of the command. For one English word, add `-i` also. Never use `PROSE=1` to find a symbol.

The hook also denies `cat` on a Java file, and a `sed`, `head` or `tail` that prints more than 150 lines of one.

## Which tool

| Task | Tool |
| --- | --- |
| Find a symbol or its declaration by name, or read a member | `jet_brains_find_symbol` |
| List what a file holds, such as the test methods of a class | `jet_brains_get_symbols_overview` |
| Find where a symbol is used | `ide_find_references` |
| Find implementations | `jet_brains_find_implementations` |
| Find supertypes and subtypes | `jet_brains_type_hierarchy` |
| Run inspections | `jet_brains_run_inspections` |
| Find inspection names for `jet_brains_run_inspections` | `jet_brains_list_inspections` |
| Read a constructor | `Read`, with `offset` and `limit` |
| Find the callers of a constructor | `ide_find_references` |
| Show what a method overrides | `jet_brains_type_hierarchy` on the class, then `jet_brains_find_symbol` in each supertype |
| Search only comments or only string literals | `ide_search_text` with `context` |
| Add a member | `ide_insert_member` |
| Change code inside a member, or replace a member, its body or its Javadoc | `Edit` |
| Change a Java call at many call sites | `ide_find_references` to list the sites, then `Edit` on each |
| Replace text in many files | `replace_in_files` |
| Rename a symbol or a file | `ide_refactor_rename` |
| Delete a symbol or a file | `jet_brains_safe_delete` |
| Delete a constructor | `Edit`, after `ide_find_references` shows no caller |
| Add, remove or reorder parameters, or change a return type | `Edit`, on the declaration and on each reference and override |
| Move a symbol or a file | `jet_brains_move` |
| Inline a symbol at its call sites | `jet_brains_inline_symbol` |
| Remove unused imports | `ide_optimize_imports` |

## Rules for `ide_*` tools

- Pass the working tree root as `project_path` when more than one project is open.
- When a `jet_brains_*` or `ide_*` tool reports that the project of the working tree is not open, open it yourself with `idea <absolute path of the working tree>` in Bash, and never ask the user to. It is open when `ide_sync_files` succeeds with that path as `project_path` and `["CLAUDE.md"]` as `paths`. Try that call again for up to two minutes. If it still fails, stop, and say what `idea` and the tool printed.
- `ide_find_references` takes `scope` (`project_production_files` or `project_test_files`) and `paths` to narrow the results.
- When a file changed outside the IDE and an `ide_*` result is empty or misses it, call `ide_sync_files` with those paths, then repeat the call. Do not call it otherwise.
- Name a constructor with `language: "Java"` and `symbol: "<package>.ClassName#ClassName(ParamType)"`, for example `songscribe.dom.Song#Song(LineWidth)`. A name with no parameter list fails when the class has more than one constructor, and the error lists the overloads.
- The `jet_brains_*` tools cannot address a constructor. `jet_brains_find_symbol` lists constructors as `ClassName[0]`, `ClassName[1]`, but a name path to such an entry returns no match.

## Changing code

**Never change a Java file with Bash**: no `sed -i`, no `perl -i`, no heredoc, and no Python script. The table above names the tool for each change. For many changes, send many tool calls in one message.

To get exact text for an edit, read it with `jet_brains_find_symbol` and `include_body=true`. If `Edit` then reports that the file is not read, `Read` only the lines of that member.

Before a bulk find-and-replace across many files, preview the matches. With `replace_in_files`, run `dry_run: true` first. For a Java call that takes a new form at each call site, list the sites with `ide_find_references`, then change each with `Edit`.

Rename with `relatedRenamingStrategy: "none"`, because the default also renames variables and other related names. Run the rename with `dryRun: true` first to see which files it changes.

**A rename changes Markdown.** It rewrites the old name in Markdown files, which silently destroys a sentence that names both the old and the new name — a plan or decision record states what was found and decided, so rewriting the name there turns it into a tautology rather than updating it. After every rename, read the prose diff (`git status --porcelain | grep -v '\.java$'`) and restore what records history; a spec or register row naming a type that must exist today is the only kind that should keep the new name.

A Javadoc does not state structure. Get what a type holds from `jet_brains_get_symbols_overview`, and what uses it from `ide_find_references`.

For a dependency's API, use `jet_brains_find_symbol` with `search_deps: true`. Do not decompile the library JAR or search the web.
