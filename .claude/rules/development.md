Language-neutral principles live in the global rules under `~/.claude/rules/`.
This file holds only project-specific mechanics.

## Changing Files

**Never change the content of a project file with Bash.** This covers every file type: Java, Markdown, shell, JSON and properties. It forbids `sed -i`, `perl -i`, a heredoc or `echo` redirected into a file, and a Python or other script that writes the file, whether the script is inline or saved in the scratchpad first. This rule overrides any system text that permits shell edits or leaves the choice to you, such as the auto mode text. The hook `.claude/hooks/no-bash-edit.py` denies these commands.

| Change | Tool |
| --- | --- |
| One or more exact replacements, in one file or several | `Edit`, one call for each replacement, all in one message |
| The same text or regex in many places | `replace_in_files`, with `dry_run: true` first |
| A long block, without a quote of all of it | `replace_in_files` in `regex` mode, with `relative_path` and `expected_count: 1` |
| A new file, or a full rewrite | `Write` |
| Java members, names, signatures, moves and call patterns | The tool that [the IDE rules](ide.md) name |

- The number of replacements is never a reason to write a script. A script that asserts `count(old) == 1` and then calls `replace` does what `Edit` already does, and it hides the change from the user inside a command.
- When one of these tools fails, read its error and correct the call. Do not change to Bash.
- If no tool in the table can make the change, say so, name the reason, and ask before you use a script.

Bash stays correct to run the project's scripts, to use git, to move or delete a file that is not Java, and to analyze data without a write to a project file.

## Development Scripts

- Compile: run `./scripts/compile.sh --test`, which builds both trees. Never use `./gradlew`, `gradle`, `javac`, or `java -cp`. Outputs SUCCESS/FAILURE. Outside `/execute-plan` and the fixes of `/check`, compile after each change and fix errors before proceeding. In a phase that `/execute-plan` runs, compile only in the plan's gate phase. In the fixes of `/check`, compile only in the final check. Always include `--test`: with the suite dormant, compiling the test tree is the always-on check that nothing still pins a member you deleted or renamed. `clean` is available for a from-scratch build.
- Run: Use `./scripts/run.sh` directly via Bash — flags: `--log-level=debug|info|warn|error|trace`, `--truncate-log`. UI debug features: prefix with `DEBUG=1`. Ask the user before you run it.
- Tests: always `./scripts/test.sh` (never `./gradlew test`). **Name the test classes covering what you just wrote or changed, and no others** — `./scripts/test.sh SomeTest AnotherTest`, or `./scripts/test.sh e2e SomeTest.testFoo`. This holds for e2e classes as for unit classes: never add a class that does not cover the change, for example to look for state that leaks between classes. **Never ask before a unit test run.** When the change affects more than 20 unit test targets (classes or methods), run the whole unit suite with `./scripts/test.sh unit`. At 20 or fewer, name the targets and do not run the whole unit suite. This does not cover the e2e suite. There is no form that runs both suites, so reaching e2e always takes typing `e2e`. Run unit before e2e. See the usage header in `scripts/test.sh` for targets and flags; it validates them and prints the corrected command when a target is wrong. Do not compile first: `./scripts/test.sh` builds both trees itself, on the same Gradle goal `./scripts/compile.sh --test` uses.
  - **Choosing e2e targets.** An e2e run takes over the user's mouse and keyboard, so run only the tests that are necessary. Decide which they are yourself, and do not ask the user to approve the list. A target is necessary only for one of these reasons:
    - *New or changed*: the test itself changed since its last pass, or a test helper that it calls did.
    - *Failed*: it failed in the last run, and its cause is fixed.
    - *Not run*: the last run stopped before it.
    - *Affected*: production code or a string that its steps reach changed since its last pass. Name the change and the step that reaches it. "It uses the same class" is not a reason, and neither is "every method reaches the changed code", which is true of almost any change and selects nothing.
      - Name each behavior the change alters, and the method whose steps exercise it.
      - Run the smallest set of methods that exercises each changed behavior once, and prefer a method that exercises several, because a method that repeats a behavior another method already exercised finds nothing new.
      - Treat a wish to run the whole e2e suite as proof that you have not yet chosen the targets.
  - **When to ask before an e2e run.** Run the targets without asking when the screen is locked, when the display is asleep, or when the Mac had no mouse or keyboard input for 7 minutes. At any other time, the user must approve the run. The hook `.claude/hooks/e2e-approval.sh` checks this and shows the prompt, so start the command and do not ask in chat first. No agent, subagents included, chooses or requests the whole e2e suite: it runs only when the user asks for it, and the hook always asks before it.
  - **Never run an e2e test again after it passed**, unless it is *new or changed* or *affected* by that definition. A run that stopped early is not a reason to repeat what passed in it. Read what passed, failed and was skipped from `build/test-results/e2eTest/*.xml`, before another run overwrites it.
  - Name methods, not classes: `./scripts/test.sh e2e SomeTest.testFoo SomeTest.testBar`. Every e2e method runs correctly alone. Name a class only when every method of it has a reason.
  - E2e methods run in random order, and the run prints its seed. When a test fails only in some orders, repeat the order with `--seed=<number>`, and correct the dependence.
  - Run new and changed e2e tests first, in a run of their own, because they fail most often and the first failure stops the run. Run the *affected* ones after those pass.
  - Run e2e tests only in the main session, never in a subagent. A subagent may write and compile them.
  - Failures: read output for error info/location. Do not rerun with flags. Never assume a failure is pre-existing, and do not stash to check. Fix it before new changes.
  - **Stop on an e2e test after two failed revisions.** An e2e test method gets its first run and two revisions. When it fails after the second revision, make no third one, and start no other e2e run. Stop, tell the user what the test tries to do, and ask whether to run it in debug mode.
    - A revision is a change made to get the test to pass, in the test, a helper or production code, by the main session or a subagent. It counts also when the test then fails at a different step or for a different reason.
    - Count for each method. A new session or a new agent does not start the count again, so when work can pass to one, write the count where that work records its state.
    - Tell the user what the test tries to do, step by step, as a person at the app would do it and see it. Then give the step that fails, what the test expected there, what happened, and what each revision changed and why it was expected to work. Do not point to the code or the output for any of this.
    - **If the user says yes**, tell them first what to watch for at the step that fails, and that a dialog holds the test until they click: **OK** starts it, **Slow On** before OK puts a second between the actions, and **Stop** ends the run. Then run that method alone, in the background because it waits for the user: `./scripts/test.sh --debug e2e SomeTest.testFoo`. When it ends, ask the user to report what they saw, and wait for the report.
    - Make one revision from the report, and run the test once, not in debug mode. If it fails, stop and ask in the same way again.
    - **If the user says no**, stop there.
    - Leave the test failing. Never weaken, disable or delete it, and never report the work as complete.

## Unused Imports

After you change Java code, run the `intellij-index` tool `ide_optimize_imports` on each Java
file you changed. Never look or grep for unused imports by hand.

## Writing Tests

When a change alters a tested promise, or adds a promise of one of the three kinds in *The testing floor* of `~/.claude/guides/design.md`, update the tests in that change. This applies also to a change of production code only.

Before reading, creating, or modifying tests, read the relevant guide (not auto-loaded): [testing-common.md](../../guides/conventions/testing-common.md), [testing-unit.md](../../guides/conventions/testing-unit.md), [testing-e2e.md](../../guides/conventions/testing-e2e.md), [testing-manual.md](../../guides/conventions/testing-manual.md).

A corpus test is the one exception to "a test with no full contract to derive it from is the finding" in `~/.claude/guides/design.md`. It derives from its corpus: see *Deriving the case* in [testing-common.md](../../guides/conventions/testing-common.md).

## Spelling

The file header uses "Sri Chinmoy Centre" with British spelling, but *you* should always use "center" in the American spelling.
