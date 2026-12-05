Language-neutral principles live in the global rules under `~/.claude/rules/`.
This file holds only project-specific mechanics.

## Development Scripts

- Compile: run `./scripts/compile.sh --test`, which builds both trees. Never use `./gradlew`, `gradle`, `javac`, or `java -cp`. Outputs SUCCESS/FAILURE. Outside `/execute-plan`, compile after each change and fix errors before proceeding. In a phase that `/execute-plan` runs, compile only in the plan's gate phase. Always include `--test`: with the suite dormant, compiling the test tree is the always-on check that nothing still pins a member you deleted or renamed. `clean` is available for a from-scratch build.
- Run: Use `./scripts/run.sh` directly via Bash — flags: `--log-level=debug|info|warn|error|trace`, `--truncate-log`. UI debug features: prefix with `DEBUG=1`. Ask the user before you run it.
- Tests: always `./scripts/test.sh` (never `./gradlew test`). **Name the test classes covering what you just wrote or changed, and no others** — `./scripts/test.sh SomeTest AnotherTest`, or `./scripts/test.sh e2e SomeE2ETest`. This holds for e2e classes as for unit classes: never add a class that does not cover the change, for example to look for state that leaks between classes. The whole suite is the user's to start; ask before running it yourself. There is no form that runs both suites, so reaching e2e always takes typing `e2e`, and any e2e run requires user approval. Run unit before e2e. See the usage header in `scripts/test.sh` for targets and flags; it validates them and prints the corrected command when a target is wrong. Do not compile first: `./scripts/test.sh` builds both trees itself, on the same Gradle goal `./scripts/compile.sh --test` uses.
  - Failures: read output for error info/location. Do not rerun with flags. Never assume a failure is pre-existing, and do not stash to check. Fix it before new changes.

## Unused Imports

Don't hunt for imports left stale by code you deleted, and never grep for them. Nothing
in the build reports one — errorprone runs with `disableAllChecks` and only NullAway
enabled, javac has no unused-import warning, and Checkstyle cannot parse this codebase's
`import module` declarations — but they are harmless, and the IDE clears them all in one
pass. Leave them.

Removing an import you can see is dead while editing the surrounding lines is fine. Going
looking is not.

## Writing Tests

Before reading, creating, or modifying tests, read the relevant guide (not auto-loaded): [testing-common.md](../../guides/conventions/testing-common.md), [testing-unit.md](../../guides/conventions/testing-unit.md), [testing-e2e.md](../../guides/conventions/testing-e2e.md), [testing-manual.md](../../guides/conventions/testing-manual.md).

A corpus test is the one exception to "a test with no full contract to derive it from is the finding" in `~/.claude/guides/design.md`. It derives from its corpus: see *A corpus test derives from its corpus* in [Contracts](../../guides/conventions/contracts.md).

## Spelling

The file header uses "Sri Chinmoy Centre" with British spelling, but *you* should always use "center" in the American spelling.
