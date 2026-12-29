# The Fix Agents

One agent makes every fix of one fix group, which is one section of
`plans/check-findings.md`. Other agents make the fixes of other groups at the same
time, in other files. One more agent does the final check after the last group.
Each one is fresh, and it knows only what the file and the code say.

## Read first

1. `CLAUDE.md`, and `.claude/rules/ide.md`, which governs all Java work.
2. The opening lines of `plans/check-findings.md`, and the one section that your
   prompt names. The section is your task, and every fix in it is yours. Of the
   other groups, read only the headings and the **Files:** lines, unless your section
   is *Final check*.
3. `.claude/rules/java.md`, and the guides that the section names.
4. Before you write or change a Javadoc: `.claude/rules/contracts.md`.
5. Before you write or change a test: `~/.claude/guides/design.md`, for whether
   the behavior earns a test at all, then `guides/conventions/testing-common.md`
   and `guides/conventions/testing-unit.md`. For an e2e test, also
   `guides/conventions/testing-e2e.md`.

## Rules for every agent

- Do only the work of your section. The working tree holds the uncommitted work
  of other groups. It can also hold a part of your own work, from an agent that
  stopped. Look for it first, and do not do correct work again.
- **Edit `plans/check-findings.md` with `Edit` only, and change only your own
  section and *Final check*.** Other agents edit the file at the same time. When
  `Edit` reports that the file changed, read your section again and repeat the
  edit.
- Never commit, stage, stash, reset, check out a file, or run a `clean` build. The
  snapshot at the start of the final check is the one exception.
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
  wrong, and what a user or a caller would see. Your reply gives the
  number of these paragraphs in your section.
- An **Answer:** line in your section settles a decision that an earlier agent
  returned. Follow it.

## Make the fixes of a group

- Make every fix of the section, in the order that the section gives.
- Run no compile and no test. The final check does that once, when every fix is
  made. Use `jet_brains_run_inspections` on the files you changed to find errors.
  An error whose cause is in a file of another group is that group's unfinished
  work: leave it.
- Update every call site, Javadoc, guide and test that a fix makes wrong, in
  the same pass.
- Run `ide_optimize_imports` on each Java file you changed.

**Change only the files on the Files: line of your section.** Another agent can be
at work in any other file. A rename or a move changes files that you did not open,
so do a dry run first, or list the references, and compare the result with the
line. A group that shares a file with an earlier group starts after that group is
done, so a file on your line is yours. When a fix needs a file that the line does not
name, search the **Files:** lines of the other groups that are marked `⏳`:

- **None names it** — add it to your own line, and then change it.
- **One names it** — do not change it. Complete everything that does not need it,
  and then return `DECISION` with the path of the file and the heading of the
  group that names it.

When every fix of the section is complete, edit your section of
`plans/check-findings.md`:

- Change the `⏳` in its heading to `✅`.
- Add a **Result:** paragraph for each fix at its end, for a reader who has not
  read the code. Start it with the number of the fix.
  Say what the code or the test did before, what it does now, and what that means
  in practice, in the language that `check-findings.md` in this directory asks
  for. Say where you did something other than the section states, and why.
- If a fix made another unit test class or e2e method necessary, add it to the
  section *Final check*, with the reason.

## Do the final check

- Before you change anything, snapshot the work of the groups with the command in
  *Safety* in `~/.claude/rules/development.md`. No other agent is at work now.
- **When the section holds a Failure: paragraph with no Result:**, an e2e test failed,
  or a page changed that no fix intended, after an earlier final check. Correct its
  cause, and run only the unit test classes that cover the correction. Skip the next
  two items.
- **Check the fixes before you run anything.** Each **Result:** is a claim of the agent
  that made the fix, and you are the only reader of it. You read every group's section
  for this. Run `git diff <hash>` with the hash of the **Before the fixes** line, after
  your snapshot, which makes new files visible in it. Confirm that:
  - each fix is made as its section states, or the **Result:** gives a sound reason for
    the difference;
  - the diff holds the fixes and what they make necessary, and nothing else;
  - no call site, override, Javadoc, guide or test still states what a fix made wrong,
    by `ide_find_references` for a symbol and a text search for prose;
  - no test and no contract became weaker so that a fix could pass;
  - each new or changed Javadoc holds to `.claude/rules/contracts.md`.

  Correct each fault yourself. A fault that needs a decision that you cannot make is a
  `DECISION`. A defect that the diff did not cause is a **Found:** paragraph.
- Run the unit test classes that the section names, with `./scripts/test.sh`,
  which also builds both trees. If it names none, run
  `./scripts/compile.sh --test`.
- Find the cause of each failure, and correct it, in any file. No other agent is
  at work now. Read the section of the fix that the failure comes from before you
  do. Never weaken a test or a contract to make a test pass.
- Run the failed classes again until all pass, or the compile until it
  succeeds.

Then change the `⏳` in the heading of the section to `✅`, and add a **Result:**
paragraph that names each fault that you found in a fix, what you ran, what failed, and
what you corrected.

## What you return

Your reply is a status, a detail and the number of **Found:** paragraphs. The script
that launched you gives it to the main session. Do not summarize the work in it,
because the **Result:** paragraphs hold the summary. The detail of `DONE` is empty.

- `DONE` — every fix of the section is complete and the section is marked `✅`.
- `DECISION` — then which kind of decision it is, the question with its background, each option with its pros
  and cons by the rules of `~/.claude/rules/base.md`, and the work that is on
  disk. Cite the file and line that show each con. Recommend no option.
- `FAILED` — then what prevents the work, and what is on disk.
