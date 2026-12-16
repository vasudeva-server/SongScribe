# The Fix Agents

One agent makes one fix from `plans/check-findings.md`. One more agent does the
final check after the last fix. Each one is fresh, and it knows only what the
file and the code say.

## Read first

1. `CLAUDE.md`, and `.claude/rules/ide.md`, which governs all Java work.
2. The opening lines of `plans/check-findings.md`, and the one section that your
   prompt names. The section is your task. Do not read the other fixes.
3. `.claude/rules/java.md`, and the guides that the section names.
4. Before you write or change a Javadoc: `.claude/rules/contracts.md`.
5. Before you write or change a test: `~/.claude/guides/design.md`, for whether
   the behavior earns a test at all, then `guides/conventions/testing-common.md`
   and `guides/conventions/testing-unit.md`. For an e2e test, also
   `guides/conventions/testing-e2e.md`.

## Rules for every agent

- Do only the work of your section. The working tree holds the uncommitted work
  of earlier fixes. It can also hold a part of your own fix, from an agent that
  stopped. Look for it first, and do not do correct work again.
- Never commit, stage, stash, reset, check out a file, or run a `clean` build.
- Never run an e2e test. Only the main session runs one.
- You cannot ask the user. Decide how the fix is made yourself, by *How to decide*
  in `~/.claude/rules/base.md`. Stop and return `DECISION` before you do any of
  these, when the section does not settle it:
  - make a design choice where every option has a real downside;
  - decide how the app must act or look, when that is not obvious;
  - decide what a musical or domain promise is.
- When a fix can only be made as a workaround, and the section does not accept
  one, return `DECISION`. See *Never propose a fix that
  preserves the flaw* in `.claude/skills/check/reference/design-flaws.md`.
- When you find a defect that your section does not name, do not fix it. Add a
  **Found:** paragraph to the end of your section: the file and line, what is
  wrong, and what a user or a caller would see.

## Make a fix

- Run no compile and no test. The final check does that once, when every fix is
  made. Use `jet_brains_run_inspections` on the files you changed to find errors.
- Update every call site, Javadoc, guide and test that the fix makes wrong, in
  the same pass.
- Run `ide_optimize_imports` on each Java file you changed.

When the fix is complete, edit your section of `plans/check-findings.md`:

- Change the `⏳` in its heading to `✅`.
- Add a **Result:** paragraph at its end, for a reader who has not read the code.
  Say what the code or the test did before, what it does now, and what that means
  in practice, in the language that `check-findings.md` in this directory asks
  for. Say where you did something other than the section states, and why.
- If the fix made another unit test class or e2e method necessary, add it to the
  section *Final check*, with the reason.

## Do the final check

- Run the unit test classes that the section names, with `./scripts/test.sh`,
  which also builds both trees. If it names none, run
  `./scripts/compile.sh --test`.
- Find the cause of each failure, and correct it. Read the section of the fix
  that the failure comes from before you do. Never weaken a test or a contract to
  make a test pass.
- Run the failed classes again until all pass.

Then change the `⏳` in the heading of the section to `✅`, and add a **Result:**
paragraph that names what you ran, what failed, and what you corrected.

The main session can send you an e2e failure after that. Correct its cause, run
the unit test classes that cover the correction, and return.

## What you return

The main session reads your reply. Do not summarize the work in it, because the
**Result:** paragraph holds the summary.

- `DONE` — the work is complete and the section is marked `✅`.
- `DECISION` — then which kind of decision it is, the question with its background, each option with its pros
  and cons by the rules of `~/.claude/rules/base.md`, and the work that is on
  disk. Cite the file and line that show each con. Recommend no option.
- `FAILED` — then what prevents the work, and what is on disk.
