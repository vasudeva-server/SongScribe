Language-neutral principles live in the global rules under `~/.claude/rules/`.
This file holds only project-specific mechanics.

## Development Scripts

- Compile: run `./scripts/compile.sh --test`, which builds both trees. Never use `./gradlew`, `gradle`, `javac`, or `java -cp`. Outputs SUCCESS/FAILURE. Outside `/execute-plan`, compile after each change and fix errors before proceeding. In a phase that `/execute-plan` runs, compile only in the plan's gate phase. Always include `--test`: with the suite dormant, compiling the test tree is the always-on check that nothing still pins a member you deleted or renamed. `clean` is available for a from-scratch build.
- Run: Use `./scripts/run.sh` directly via Bash — flags: `--log-level=debug|info|warn|error|trace`, `--truncate-log`. UI debug features: prefix with `DEBUG=1`. Ask the user before you run it.
- Tests: always `./scripts/test.sh` (never `./gradlew test`). **Name the test classes covering what you just wrote or changed, and no others** — `./scripts/test.sh SomeTest AnotherTest`, or `./scripts/test.sh e2e SomeTest.testFoo`. This holds for e2e classes as for unit classes: never add a class that does not cover the change, for example to look for state that leaks between classes. The whole suite is the user's to start; ask before running it yourself. There is no form that runs both suites, so reaching e2e always takes typing `e2e`. Run unit before e2e. See the usage header in `scripts/test.sh` for targets and flags; it validates them and prints the corrected command when a target is wrong. Do not compile first: `./scripts/test.sh` builds both trees itself, on the same Gradle goal `./scripts/compile.sh --test` uses.
  - **Choosing e2e targets.** An e2e run takes over the user's mouse and keyboard, so run only the tests that are necessary. Decide which they are yourself, and do not ask the user to approve the list. A target is necessary only for one of these reasons:
    - *New or changed*: the test itself changed since its last pass, or a test helper that it calls did.
    - *Failed*: it failed in the last run, and its cause is fixed.
    - *Not run*: the last run stopped before it.
    - *Affected*: production code or a string that its steps reach changed since its last pass. Name the change and the step that reaches it. "It uses the same class" is not a reason.
  - **When to ask before an e2e run.** Run the targets without asking when the screen is locked, when the display is asleep, or when the Mac had no mouse or keyboard input for 7 minutes. At any other time, the user must approve the run. The hook `.claude/hooks/e2e-approval.sh` checks this and shows the prompt, so start the command and do not ask in chat first. The whole suite always needs approval.
  - **Never run an e2e test again after it passed**, unless it is *new or changed* or *affected* by that definition. A run that stopped early is not a reason to repeat what passed in it. Read what passed, failed and was skipped from `build/test-results/e2eTest/*.xml`, before another run overwrites it.
  - Name methods, not classes: `./scripts/test.sh e2e SomeTest.testFoo SomeTest.testBar`. Every e2e method runs correctly alone. Name a class only when every method of it has a reason.
  - E2e methods run in random order, and the run prints its seed. When a test fails only in some orders, repeat the order with `--seed=<number>`, and correct the dependence.
  - Run new and changed e2e tests first, in a run of their own, because they fail most often and the first failure stops the run. Run the *affected* ones after those pass.
  - Run e2e tests only in the main session, never in a subagent. A subagent may write and compile them.
  - Failures: read output for error info/location. Do not rerun with flags. Never assume a failure is pre-existing, and do not stash to check. Fix it before new changes.

## Unused Imports

After you change Java code, run the `intellij-index` tool `ide_optimize_imports` on each Java
file you changed. Never look or grep for unused imports by hand.

## Writing Tests

Before reading, creating, or modifying tests, read the relevant guide (not auto-loaded): [testing-common.md](../../guides/conventions/testing-common.md), [testing-unit.md](../../guides/conventions/testing-unit.md), [testing-e2e.md](../../guides/conventions/testing-e2e.md), [testing-manual.md](../../guides/conventions/testing-manual.md).

A corpus test is the one exception to "a test with no full contract to derive it from is the finding" in `~/.claude/guides/design.md`. It derives from its corpus: see *A corpus test derives from its corpus* in [Contracts](../../guides/conventions/contracts.md).

## Spelling

The file header uses "Sri Chinmoy Centre" with British spelling, but *you* should always use "center" in the American spelling.

When you write to the user, say "eighth note" and "quarter note", never "quaver" and "crotchet", although the code uses those names.
