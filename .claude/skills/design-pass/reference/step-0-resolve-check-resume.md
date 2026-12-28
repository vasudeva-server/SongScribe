## Step 0: Resolve, check, resume

`$ARGUMENTS` is `[<row> | next [<count>]] [check-passed]`. Each part is optional.

**`next` only shows rows, and runs no pass.** A number after it is a count, and never
a row. *The `next` argument* below states what it does. Read that section first, and nothing else of the skill applies.

`<row>` is a **row number in the register**, `plans/design-pass-register.md`
— `0`, `7`, `18`, or a suffixed row a split produced, `14a`. Nothing else is a
target: the register decides what a pass covers and in what order, so work that
is not on it gets a row before it gets a pass. `check-passed` is not a target:
*The `check-passed` argument* below states what it does.

**A # cell can hold several numbers**, joined with ` + `, as in
`18i3 + 18i4 + 18i5`. Any number of the cell resolves to that row. The first number
names the pass: it is the `<row>` and the `<pass>` of everything below, of the branch and
of the directory.

**A number whose row has been split is not a target.** If `14` now reads `14a`,
`14b`, `14c`, take the first of them in table order that is 🔄, or otherwise the
first that is ⏳. The table order is a dependency fact, so it decides.

**A number below the register's next free number that is in no # cell, and that no row
splits, is a completed pass.** Say so and stop.

**With no row number, take the work already open, or otherwise the next row**, in
this order:

1. **A row marked 🔄 resumes.** Its record holds the state; open it and continue
   at the first step not marked ✅. Where more than one row is 🔄, take the first
   in table order.
2. **Otherwise the first ⏳ row in table order that is free, starts.** List the
   open passes first, as *Open passes* below states. Then go down the table, and
   pass over each row that is not free. The place in the table is the order, and the
   numbers are not.
3. **⏳ rows are left, and none is free.** Name each open pass with its lane, and
   the first row that each lane holds back, with the rule or the row that it waits for,
   and stop.
4. **No ⏳ row left means the regime is done.** Say so; do not invent a target.

### Open passes

**A pass is open where its record directory exists**, in the tree of a worktree or
on a local branch that `develop` does not hold. Step 0 makes the directory before
any other work, and step 9 deletes it. List the rows:

```bash
git worktree list --porcelain | sed -n 's/^worktree //p' | while IFS= read -r w; do (cd "$w" && ls plans | sed -n "s|^design-pass-\([0-9].*\)|$w \1|p"); done
```

```bash
git for-each-ref --no-merged develop --format='%(refname:short)' refs/heads | while IFS= read -r b; do git ls-tree -d --name-only "$b" plans/ | sed -n "s|^plans/design-pass-\([0-9].*\)|$b \1|p"; done
```

**A worktree on a branch `design-pass-<row>` is an open pass on that row**, also
before its record exists:

```bash
git worktree list --porcelain | sed -n 's|^branch refs/heads/design-pass-||p'
```

Leave out the tree and the branch of this session, and each row that the register
does not hold, which is a completed pass. The *Lane* column gives the lane of each
row that is left.

**A ⏳ row is free when the register's *Lanes* lets it start beside the open
passes.** Apply each rule of that section:

- its *Notes* cell starts with *Independent*. A cell that starts with *After* names the
  rows that it waits for;
- no open pass is in its lane;
- where it is one of the rows that run while no pass of another lane is open, no pass is
  open. Where it is not, no open pass is on such a row.

A row that its *Notes* cell names under *Up the table*, or that it only reads, does not
hold it back, as the register states under *When a row waits*.

**A row number does not override this.** A ⏳ row that the user names and that is
not free does not start: name the rule and the open pass that holds it back, and
stop.

### The `next` argument

**`next <count>` shows the next rows that can run at the same time, and stops.** The
count is 1 when none is given, and 3 at most. For a larger count, use 3 and say so. For
a count that is not a whole number of 1 or more, state the form of the argument, and
stop.

**Find the rows one at a time**, with the open passes listed as *Open passes* states:

1. The first row is the one that an invocation with no row number takes, as *With no
   row number* above states.
2. Count each row that you found as an open pass in its lane. The next row is then the
   first ⏳ row in table order that is free beside all the open passes and that you did
   not find already.
3. Repeat item 2 until you have `count` rows, or no row is free.

The rows that you found can all run at the same time, and beside each pass that is open
now. Show for each one, in the order found:

- the row as the register's table holds it: its number, *System*, *Where*, *Lane*
  and *Notes*;
- whether an invocation resumes it or starts it.

Then show each ⏳ row above the last of them that is not one of them, with the open pass,
the row found or the rule that holds it back. Where fewer than `count` rows were found,
say how many, and name for each remaining lane what holds back its first row.

**End with the command that runs each row**, each alone in a code block tagged `text`,
so that the user can copy it. Leave out the `/` at its start:

```text
design-pass <row>
```

Where no row is free, or no ⏳ row is left, say what items 3 and 4 of that list
state, and show no command.

**Change nothing.** Make no record, no worktree and no session, claim nothing from
the register, and do not ask whether to start a row. `next` with `check-passed`
ignores `check-passed`.

### The `check-passed` argument

**`check-passed` is the user's statement that the review of step 7 passed.** Do
not ask the user to confirm it, and do not start the review again.

With no row number, it applies to the first 🔄 row in table order whose first
step not marked ✅ is step 7 or later. With no such row, say so and stop: it never
starts a ⏳ row.

Do the numbered items at the end of this document first, as on any resume. Then
read the record:

- **A step from 1 through 6 is not ✅.** Name the step, change nothing, and
  stop. The review read a tree that the pass had not finished.
- **Step 7 is not ✅.** Where an entry of *Domain promises decided* has no answer
  from the user, do what step 7 states for that list first, because step 9 deletes
  it. Then do what `step-7-review.md` states under *When the review is complete*.
- **Step 7 is ✅ already.** Continue at the first step not marked ✅.

### The worktree of the pass

**A pass runs in its own worktree, on the branch `design-pass-<row>`, off
`develop`.** On a base branch, the commits of a pass land in the history that every
other branch builds on. Run
`git rev-parse --abbrev-ref HEAD`.

- **Another branch than `develop` or `main`.** This session runs the pass. Go on
  with *Read the row*.
- **`develop` or `main`, and the row is an open pass.** Name its worktree, and
  stop.
- **`develop` or `main`, and the row starts.** No step of the pass runs in this
  session. Say which row starts, as *Read the row* states. Then make the worktree
  and start a session in it:

  1. **Make the worktree in the user's Terminal panel.** Call
     `mcp__terminal__run_in_terminal` with the root of this checkout as `cwd`, the
     title `design pass <row>`, and this command:

     ```bash
     worktree --base develop create design pass <row>
     ```

     The command asks no question when the checkout is clean. A question that it
     asks shows in that tab: tell the user to answer it there.
  2. **Wait for the worktree.** Call `mcp__terminal__read_terminal` with the
     `tab_id` and `wait_for_output_ms`, again until the tab shows
     `Worktree created:`. The `Path:` line below it is the directory. A tab that
     is back at its prompt without that text made no worktree: say what it
     printed, and stop.
  3. **Start the session.** Call `mcp__ccd_session__start_session` with
     `initiation` `user_asked`, `context` `fresh`, the directory as `cwd`,
     `use_worktree` `false`, the title `Design pass <row>`, and the `model` and
     the `effort` that the frontmatter of `SKILL.md` names. The `prompt` is:
     "Invoke the `design-pass` skill with the arguments `<row>`, and run the pass." The `background` names the register,
     the row, its *System* and its *Lane*.

     Then call `mcp__ccd_session_mgmt__set_session_model` with the id of that session and
     the current id of the model that the frontmatter names. The app ignores a model at
     the start when it is above the model of this session, and the frontmatter applies
     only to the turn that invokes the skill. When the app refuses the change, tell the
     user to set the model of that session.
  4. **Stop.** Name the session that runs the pass. That session owns the whole pass.
     When a `<side-sessions-event>` message continues this one, merge the pass if it is
     ready, as [merge-the-pass.md](merge-the-pass.md) states. Otherwise change nothing,
     and end the turn with one line.

  A tool that is deferred is loaded with `ToolSearch` first. **In a session that
  has none of these tools, or where the app refuses the start**, give the user the
  command above when the worktree is not made, tell them to start a
  session in the new directory with `/design-pass <row>`, and stop.

### Read the row

Say which row you took, and whether you resumed it or started it, before touching
anything. For a row that step 0 chose, name also each row above it that it passed
over, with the open pass or the rule that held that row back.

Read that row. Its *System* column names the pass; its *Where* column names the
target, which is **a set of types, not a directory**. The register's *The unit is
a system, not a package* says why: `dom` is one directory and about ten systems,
so a row reading `dom`: `Ss`, `DocPx`, `ViewPx`, `DocumentScale` is four files in
a package whose other files belong to other passes.

Resolve *Where* into two lists of paths and confirm every one exists before going
further. A bare class name is located with `jet_brains_find_symbol`. Where a row
names a whole package, each list is that one directory.

| Row says | Production | Tests |
|---|---|---|
| `ui/selection` | `src/main/java/songscribe/ui/selection/` | `src/test/java/songscribe/ui/selection/` |
| `dom`: `Key`, `KeySignature` | `…/songscribe/dom/Key.java`, `…/dom/KeySignature.java` | `…/test/…/dom/KeyTest.java`, `…/dom/KeySignatureTest.java` |

**Step 1 maps only a row whose *Notes* cell says *(undecomposed)*.** Such a row is a
directory nobody has read yet. Split on the read, never before: step 1 names the
systems the row actually holds, rewrites the register's single row into those
systems, and the pass goes on as the first of them. Splitting from a directory
listing predicts boundaries instead of finding them, which is the error the
register exists to avoid. **Every other row is one target by an earlier read**: when
you make its record, mark step 1 and its *Gate* ✅, start no agent, and go on to
step 2. Step 1 then runs only when step 2 or 3 sends the pass back to it.

Everything below calls the resolved target `<target>`, and everything the pass
writes lives in `plans/design-pass-<pass>/` — the record and the findings
documents together, named by the row rather than by the system, so nothing has
to be translated into a filename to be found again.

1. **Open the record.** `plans/design-pass-<pass>/record.md`. If it exists, read
   it and resume at the first step not marked ✅ — it is the only memory across a
   context clear. If not, create the directory and the record from the template
   at [record-template.md](record-template.md).

   Do the rest of this step first, whatever the state of the record.

   **The *Gate* column decides where a resume of step 1, 2 or 3 lands.** *Run a gated
   step* in `SKILL.md` states each script:

   - ⏳ — the document is not written or not complete. Run `gate.js`.
   - 📝 — the advisor did not finish the check. Run `gate.js` with `from` `advisor`. It
     checks the items that have no **Decision:** line.
   - 📖 — an answer of the user is missing. Ask each item of *Questions for the user* in
     `plans/design-pass-<pass>/findings-<step>.md` that has no **Decision:** line.
   - ✅, and the step is not ✅ — run `build.js`.

   Where steps 2 and 3 carry the same mark, both are in `findings-2.md`. A step whose
   *Gate* is not ✅ has changed nothing in the tree, so there is nothing there to infer
   its state from.

   **Otherwise resume inside the step, not at the top of it.** The step's *Notes*, or
   its *Plan* link where it has one (see *Steps decompose; the record links where*),
   state where it stands. The agent that `build.js` starts reads them and goes on from
   there. An entry *built, not checked* takes `from` `check`. Steps 4 to 6 always resume
   as `"4 to 6"`, and the agent takes the first one that is not ✅.
2. **Claim what the register holds for this pass.** Read *Carry-forward findings*
   in `plans/design-pass-register/carry-forward.md`. Every item
   tagged for this pass **is this pass's work**, established by an earlier pass
   that could not act on it: copy each into the record's *Findings claimed*, and
   **delete the line from that file**. One list owns a finding at a time, so
   neither copy can drift from the other.

   **Which tags are this pass's:**

   - **Any number of the row's # cell.** A pass on `18i3 + 18i4 + 18i5` claims what is
     tagged with any of the three.
   - **The number of a row that was split belongs to its parts.** A pass on `20a` reads
     also what is tagged `20`, and a pass on `14b1` what is tagged `14b` or `14`. It
     claims each finding about its own types, and leaves the others in the file for the
     other parts.

   Do this on a resume too, because a pass that closed after the record was made
   can have tagged an item for this row.

   An item you conclude this pass should not act on goes **back** to that file with
   what you learned, retagged to whatever will actually reach the code. It is
   never dropped.
3. **Confirm the tree holds nothing that is not the pass's.** Between its
   commits, the pass's work is uncommitted, so anything else in the tree
   becomes indistinguishable from it; stop and say so.

   - **A new record** needs a clean tree: `git status`.
   - **A resume** goes on when `git status` is clean, because then the pass's
     last commit holds all its work. Otherwise every uncommitted file must
     match the pass's last snapshot taken on top of `HEAD`. Find it with
     `git stash list --format='%H %P %gs' | grep 'design pass <pass>:'`: the
     first line whose first parent is `git rev-parse HEAD`. Run
     `git diff <sha> -- <each file git status lists>`. A difference is either
     the pass's own work past that snapshot or someone else's, and only the
     user can say which. With no such snapshot, nothing explains the
     uncommitted files, and only the user can say whose they are. What item 2 just
     moved is the pass's own.
   - **A resume at step 7 where `plans/check-findings.md` exists** finds the work of
     a review that is open. Do what *Run the review* in
     [step-7-review.md](step-7-review.md) states for that case.
4. **Write the target into the record's *Target*** before touching anything.
   Skip this on a resume. *Target* lists every resolved production and test
   path, because a new session and every agent read the target from there. Then mark
   the row 🔄 in the register.
5. **Snapshot**, and go on with the first step not marked ✅.
