## Merge a completed pass

**The session that started the pass merges it**, in the checkout that is on `develop`.
The session of the pass never does, because the merge removes the directory that it
runs in.

**A pass is ready to merge when all of these are true:**

- the register in its worktree does not hold the row, and `plans/design-pass-<row>/` does
  not exist there;
- `plans/check-findings.md` does not exist in its worktree;
- `git status --porcelain` in its worktree shows nothing;
- its session is not at work: `mcp__ccd_session_mgmt__list_sessions` with `linked` `true`
  shows it with neither the state `working` nor `needs_input`;
- its branch holds all of `develop`: `git merge-base --is-ancestor develop
  design-pass-<row>` succeeds.

**Never close the IDE project before all of them are true.** When only the last one, or
`plans/check-findings.md`, prevents the merge, send the session of the pass this message
with `SendMessage`, and go on with other work or end the turn: "Do *Prepare the merge* in
`.claude/skills/design-pass/reference/step-9-close-out.md` again." The app continues this
session when that one is done. Where the pass has no session, give the user the same
instruction to use in a new session in its worktree.

Merge one pass at a time, and check the list again before each one, because each merge
changes `develop`. Load a deferred tool with `ToolSearch` first.

1. **Keep what is left.** Item 5 can delete the session that holds the report of step 9.
   From that report, give the user only what they must still act on after the session is
   gone, and that no file in the repository records. With nothing of that kind, say
   nothing.
2. **Go to the worktree in the user's Terminal panel.** Call
   `mcp__terminal__run_in_terminal` with the root of this checkout as `cwd`, the title
   `merge pass <row>`, and the command `cd <path of the worktree>`. Send the
   commands of item 3 and item 4 that start with `./scripts` or `worktree` to the same
   tab, with its `tab_id`, each when the tab is back at its prompt.
3. **Close the IDE project.** The script takes over the screen and the mouse for a
   moment. **Always ask the user for permission before you run it, and wait for the
   answer.** This applies to each run, also a second run after an error and a run that tests
   the script. The permission is for this close only. When the user says no, stop, and leave
   the worktree and the session as they are.

   Before you ask, find out if the screen is locked or the display is asleep. Run this
   command with `Bash`, in the root of this checkout:

   ```bash
   bash -c 'source scripts/user-is-away.sh; if is_screen_locked || is_display_asleep; then echo away; else echo present; fi'
   ```

   When it prints `away`, say in the question that a locked screen needs the user to
   unlock it first, because no script here can unlock it.

   The argument of the script is the directory of the worktree, which is the current directory
   of the tab:

   ```bash
   ./scripts/close-ide-project.sh .
   ```

   The script brings IntelliJ IDEA to the front for a moment, and opens the project first when it
   is not open. When it prints an error, the project is possibly still open: say what it printed,
   and stop.
4. **Merge.**

   ```bash
   worktree --ide-closed merge
   ```

   The command runs the unit suite, merges, and removes the worktree, the branch and its stashes. Call
   `mcp__terminal__read_terminal` with the `tab_id` and `wait_for_output_ms`, again
   until the tab shows `Worktree merged successfully:` or is back at its prompt.

   **A tab that is back at its prompt without that text merged nothing, or did not
   complete the merge.** Say what it printed, leave the worktree and the session as they
   are, and do not run item 5. Never resolve a conflict or repair a test in this session.
5. **Delete the session of the pass.** Confirm first that `git worktree list` does not
   show the worktree. Then call `mcp__ccd_session_mgmt__delete_session` with the id of
   that session, and the `reason` `Design pass <row> is merged into develop`. The app
   asks the user to approve it. When the user declines, or the app skips the session,
   leave it, and do not ask again. Never pass `force_worktree_cleanup`.

**Never push.**

**In a session that has no Terminal tools, or where the app refuses a command**, give the
user the `close-ide-project.sh` command of item 3 and the command of item 4, to run
in the worktree, and stop.
