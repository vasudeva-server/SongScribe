---
name: design-run
description: Run several design passes at one time, each in its own worktree and session. Use only when the user asks for a design run or for several design passes.
argument-hint: "[count]"
model: sonnet
effort: medium
---

**When to use:** Keep design passes going in every lane that has a free row, with no start by hand

## Design Run

Direct several design passes, and run none. Each pass runs in its own worktree, in one
session, as `.claude/skills/design-pass/SKILL.md` states. The agents of a pass are in the
workflows of that session, so this session never sees them.

`$ARGUMENTS` is the count of passes that can be at work at one time. With none, the
count is 3.

**Keep this session small.** Read only `plans/design-pass-register.md`, the two files
that the next paragraph names, and the record of each open pass. Never read a source
file, a findings document or a diff.

**The rules are in
`.claude/skills/design-pass/reference/step-0-resolve-check-resume.md`.** Read it
first. *Open passes* there states how to list the open passes and when a row is
free, and *The worktree of the pass* states how a pass starts.
`.claude/skills/design-pass/reference/merge-the-pass.md` states when a pass is ready to
merge, and how this session merges it. Read it when the first pass waits for a merge.

**Run this in the checkout that is on `develop` or `main`.** On another branch, say
so and stop, because the register there is the register of one pass.

### What to report

**Report only what the user must act on, and that no session of a pass tells them.** This
overrides every rule that asks this session to say what it did. Do not report a start, a
merge, a row that waits, or the progress or question of a pass. Never repeat the report of
a pass, except what *Keep what is left* in `merge-the-pass.md` states.

This session reports only these:

- a merge that failed, or that this session cannot run;
- a pass that stopped;
- a start that the app refused;
- the end of the run.

With none of these, the whole message is `Done.`

### Start the free rows

1. List the open passes, and sort them as *Where each pass stands* states. Merge each
   one that waits for a merge and is ready, which frees its lane.
2. Take the first free row in table order. Start its pass exactly as step 0 of
   `/design-pass` starts one: the worktree in the Terminal panel, then the session.
3. Repeat from item 1, because the pass you started now holds its lane, until
   `count` passes are at work or no row is free. A pass whose merge failed holds
   its lane and does not count. Do not try its merge again until its branch or `develop`
   changes.
4. End the turn.

**Where the app refuses a start**, or the session has no such tool, print the two
commands that step 0 gives for each row that you would have started, each in a code
block tagged `text`, and stop.

### Where each pass stands

Read the register and the record in the worktree of the pass, never in this checkout:

| What the worktree shows | The pass |
|---|---|
| its register does not hold the row, and `develop` does not hold its branch | waits for a merge |
| a *Gate* 📖, a *Notes* entry that starts *waits for the user*, or a `plans/check-findings.md` with the status `Open questions` | waits for an answer |
| anything else | is at work |

`mcp__ccd_session_mgmt__list_sessions` with `linked` `true` gives the session of each
pass. A pass whose session has the state `needs_input` waits for an answer. A session
whose turn ended while a workflow runs is at work: the app continues it when the workflow
ends. Where the state of a session does not show which of the two it is, look at the
time of the last snapshot, `git stash list --format='%cr %gs' | grep 'design pass
<row>:'`, and say what you see, not that it stopped. A pass that is at work by the table,
but has no session, stopped: name it, with the command `design-pass <row>` to run in its
worktree, which also goes on with an open review.

### When a session ends

The app continues this session with a `<side-sessions-event>` message when the session of
a pass ends a turn. That is not always the end of the pass: the turn can wait for a
workflow or for an answer. Look at the records and the register again, and merge each pass
that is ready. Then start the next free rows.

**The files hold the whole state**, so `/design-run` in a new session goes on where
this one was.

**Never push, or answer a question for the user**, and never resume a pass
that stopped. The run ends when no row is free and no pass is at work, or when no ⏳ row
is left. Name each merge that the user must repair and each session that waits for an
answer, and stop.
