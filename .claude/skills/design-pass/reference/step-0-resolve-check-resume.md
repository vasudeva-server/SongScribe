## Step 0: Resolve, check, resume

`$ARGUMENTS` is `[<row> | next] [check-passed]`. Both parts are optional.

**`next` only shows a row, and runs no pass.** *The `next` argument* below states
what it does. Read that section first, and nothing else of the skill applies.

`<row>` is a **row number in the register**, `plans/design-pass-register.md`
— `0`, `7`, `18`, or a suffixed row a split produced, `14a`. Nothing else is a
target: the register decides what a pass covers and in what order, so work that
is not on it gets a row before it gets a pass. `check-passed` is not a target:
*The `check-passed` argument* below states what it does.

**A number whose row has been split is not a target.** If `14` now reads `14a`,
`14b`, `14c`, take the first of them in table order that is 🔄, or otherwise the
first that is ⏳. The table order is a dependency fact, so it decides.

**A number below the register's next free number that has no row is a completed
pass.** Say so and stop.

**With no row number, take the work already open, or otherwise the next row**, in
this order:

1. **A row marked 🔄 resumes.** Its record holds the state; open it and continue
   at the first step not marked ✅. Where more than one row is 🔄, take the first
   in table order.
2. **Otherwise the first ⏳ row in table order that is free, starts.** List the
   open passes first, as *Open passes* below states. Then go down the table, and
   pass over each row that is not free. Suffixed rows sort inside their number —
   `14a`, `14b`, then `15`.
3. **⏳ rows are left, and none is free.** Name each open pass with its lane, and
   the first row that each lane holds back, and stop.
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

- the row carries the *Independent* mark;
- no open pass is in its lane;
- no open pass is on a row that its *Notes* cell names *Up the table*, and no open
  pass names it so;
- it is not one of the rows that run alone while a pass is open, and no open pass
  is on such a row.

**A row number does not override this.** A ⏳ row that the user names and that is
not free does not start: name the rule and the open pass that holds it back, and
stop.

### The `next` argument

**`next` shows the row that an invocation with no row number takes, and stops.**
Find the row as *With no row number* above states, with the open passes listed as
*Open passes* states. Then show:

- the row as the register's table holds it: its number, *System*, *Where*, *Lane*
  and *Notes*;
- whether an invocation resumes it or starts it;
- each row above it that is not free, with the open pass or the rule that holds
  that row back.

**End with the command that runs the row**, alone in a code block tagged `text`,
so that the user can copy it. Leave out the `/` at its start:

```text
design-pass <row>
```

Where no row is free, or no ⏳ row is left, say what items 3 and 4 of that list
state, and show no command.

**Change nothing.** Make no record, no worktree and no session, claim nothing from
the register, and do not ask whether to start the row. `next` with `check-passed`
ignores `check-passed`.

### The `check-passed` argument

**`check-passed` is the user's statement that the review of step 8 passed.** Do
not ask the user to confirm it, and do not ask for the review again.

With no row number, it applies to the first 🔄 row in table order whose first
step not marked ✅ is step 8 or step 9. With no such row, say so and stop: it never
starts a ⏳ row.

Do the numbered items at the end of this document first, as on any resume. Then
read the record:

- **A step from 1 through 7b is not ✅.** Name the step, change nothing, and
  stop. The review read a tree that the pass had not finished.
- **Step 8 is not ✅.** Where an entry of *Domain promises decided* has no answer
  from the user, do what step 8 states for that list first, because step 9 deletes
  it. Then mark step 8 ✅, delete each of its notes that step 9 does not act on,
  and commit, as step 8 does for a round that needs no fix. Continue with step 9.
- **Step 8 is ✅ already.** Continue with step 9, from where its row stands.

### The worktree of the pass

**A pass runs in its own worktree, on the branch `design-pass-<row>`, off
`develop`.** A pass commits at every step, and on a base branch those commits land
in the history every other branch builds on. Run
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
     "Read `.claude/skills/design-pass/SKILL.md` and run the design pass that it
     states, with `<row>` as `$ARGUMENTS`." The `background` names the register,
     the row, its *System* and its *Lane*.
  4. **Stop.** Name the session that runs the pass.

  A tool that is deferred is loaded with `ToolSearch` first. **In a session that
  has none of these tools**, give the user the command above, tell them to start a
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

**Step 1 maps every row, and splits one that holds more than one system.** A
row marked *(undecomposed)* is a directory nobody has read yet, and any other row
can still turn out to be several systems. Split on the read, never before: step
1 names the systems the row actually holds, rewrites the register's single row
into those systems, and the pass goes on as the first of them. Splitting from a
directory listing predicts boundaries instead of finding them, which is the
error the register exists to avoid.

Everything below calls the resolved target `<target>`, and everything the pass
writes lives in `plans/design-pass-<pass>/` — the record and the findings
documents together, named by the row rather than by the system, so nothing has
to be translated into a filename to be found again.

1. **Open the record.** `plans/design-pass-<pass>/record.md`. If it exists, read
   it and resume at the first step not marked ✅ — it is the only memory across a
   context clear. If not, create the directory and the record from the template
   at [record-template.md](record-template.md).

   **The *Gate* column decides where a resume lands.** A step marked 📝 has a
   document that the advisor did not finish checking: do the rest of this step,
   then start with *The advisor check* in `SKILL.md`, at the first item the
   step's *Notes* does not name as checked. A step marked 📖 waits for an answer
   of the user: read `plans/design-pass-<pass>/findings-<step>.md`, and ask each
   item of *Questions for the user* that has no **Decision:** line. The step has changed nothing in the
   tree, so there is nothing there to infer its state from.

   **Otherwise resume inside the step, not at the top of it.** A step's row
   carries a *Plan* link once the step has one (see *Steps decompose; the record links
   where*). Open that plan and take the first phase its dashboard does not mark
   ✅; with no plan, the row's *Notes* states where the step stands. Restarting
   a step whose first three phases are already done redoes work the tree
   already holds, and the redo is invisible until it conflicts.

   **A delegated step resumes in a fresh agent** (see *Delegated steps*), and
   the prompt names where the step stands.
2. **Claim what the register holds for this pass.** Open
   `plans/design-pass-register.md` and read *Carry-forward findings*. Every item
   tagged for this pass **is this pass's work**, established by an earlier pass
   that could not act on it: copy each into the record's *Findings claimed*, and
   **delete the line from the register**. One list owns a finding at a time, so
   neither copy can drift from the other.

   Do this on a resume too, because a pass that closed after the record was made
   can have tagged an item for this row.

   An item you conclude this pass should not act on goes **back** to the register
   with what you learned, retagged to whatever will actually reach the code. It is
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
     uncommitted files, and only the user can say whose they are.
4. **Write the target into the record's *Target*** before touching anything.
   Skip this on a resume. *Target* lists every resolved production and test
   path, because a new session and every delegated agent read the target from
   there.
