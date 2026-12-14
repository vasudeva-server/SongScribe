Use the `serena` `jet_brains_*` tools and the `intellij-index` `ide_*` tools for all Java exploration and refactoring. `rg`, `grep`, `Read` and `Glob` are the fallbacks — reach for them only when no tool below can answer, the file is not Java, or the IDE connection is unavailable.

Never put a text search over Java in a Bash command with other work. The search hook blocks the whole command, and the other work is lost with it. When a text search over Java is necessary, send it as its own Bash call.

## Which tool

| Task | Tool |
| --- | --- |
| Find a symbol, or read a member | `jet_brains_find_symbol` |
| List what a file holds | `jet_brains_get_symbols_overview` |
| Find where a symbol is used | `jet_brains_find_referencing_symbols` |
| Resolve a reference to its declaration | `jet_brains_find_declaration` |
| Find implementations | `jet_brains_find_implementations` |
| Find supertypes and subtypes | `jet_brains_type_hierarchy` |
| Run inspections | `jet_brains_run_inspections` |
| Read a constructor | `ide_find_definition` with `fullElementPreview: true` |
| Find the callers of a constructor | `ide_find_references` |
| Show what a method overrides | `ide_find_super_methods`, with a file position |
| Search only comments or only string literals | `ide_search_text` with `context` |
| Replace a whole member or constructor, with its Javadoc | `ide_edit_member` |
| Replace only the body of a method or constructor | `ide_replace_member` |
| Add a member | `ide_insert_member` |
| Change code inside a member | `Edit` |
| Replace a code pattern, on one line or across lines | `ide_structural_search_replace` |
| Replace text in many files | `replace_in_files` |
| Rename a symbol or a file | `ide_refactor_rename` |
| Delete a symbol or a file | `ide_refactor_safe_delete` |
| Add, remove or reorder parameters, or change a return type | `ide_change_signature` |
| Move a symbol or a file | `jet_brains_move` |
| Remove unused imports | `ide_optimize_imports` |

## Rules for `ide_*` tools

- Pass the root of the working tree as `project_path` on every call.
- After you change a file outside the IDE (`Edit`, `Write`, Bash or git), call `ide_sync_files` before the next `ide_*` call other than `ide_optimize_imports`. A stale index gives an empty result and reports `stale: false`.
- Name a constructor with `language: "Java"` and `symbol: "<package>.ClassName#ClassName(ParamType)"`, because the `jet_brains_*` tools cannot address a constructor. `#ClassName()` selects the one with no parameters, and a name with no parentheses works only when the class has one constructor.
- Give `ide_structural_search_replace` a `paths` list. It has no dry run, so run it without `replacePattern` first.

## Changing code

**Never change a Java file with Bash**: no `sed -i`, no `perl -i`, no heredoc, and no Python script. The table above names the tool for each change. For many changes, send many tool calls in one message.

To get exact text for an edit, read it with `jet_brains_find_symbol` and `include_body=true`. If `Edit` then reports that the file is not read, `Read` only the lines of that member.

Before a bulk find-and-replace across many files, preview the matches. With `replace_in_files`, run `dry_run: true` first. Use `ide_structural_search_replace` when the pattern is a Java expression, such as a call that gets a new form at each call site.

Rename with `relatedRenamingStrategy: "none"`, because the default also renames variables and other related names. Run the rename with `dryRun: true` first to see which files it changes.

**A rename changes Markdown.** It rewrites the old name in Markdown files, which silently destroys a sentence that names both the old and the new name — a plan or decision record states what was found and decided, so rewriting the name there turns it into a tautology rather than updating it. After every rename, read the prose diff (`git status --porcelain | grep -v '\.java$'`) and restore what records history; a spec or register row naming a type that must exist today is the only kind that should keep the new name.

A Javadoc does not state structure. Get what a type holds from `jet_brains_get_symbols_overview`, and what uses it from `jet_brains_find_referencing_symbols`.

For the tool defects and the capabilities that the tool schemas do not make clear: [Serena](../../guides/tool-references/serena.md).
