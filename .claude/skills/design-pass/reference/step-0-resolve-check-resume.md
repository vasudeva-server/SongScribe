## Step 0: Resolve, check, resume

`$ARGUMENTS` is a **row number in the register**, `plans/design-pass-register.md`
— `0`, `7`, `18`, or a suffixed row a split produced, `14a`. Nothing else is a
target: the register decides what a pass covers and in what order, so work that
is not on it gets a row before it gets a pass.

**A number whose row has been split is not a target.** If `14` now reads `14a`,
`14b`, `14c`, take the first of them in table order that is 🔄, or otherwise the
first that is ⏳. The table order is a dependency fact, so it decides.

**A number below the register's next free number that has no row is a completed
pass.** Say so and stop.

**With no argument, take the work already open**, in this order:

1. **A row marked 🔄 resumes.** Its record holds the state; open it and continue
   at the first step not marked ✅. Where more than one row is 🔄, take the first
   in table order.
2. **Otherwise the first ⏳ row in table order starts.** The ordering is a
   dependency fact, not a preference, so nothing further down is ready before it.
   Suffixed rows sort inside their number — `14a`, `14b`, then `15`.
3. **No ⏳ row left means the regime is done.** Say so; do not invent a target.

Say which row you took, and whether you resumed it or started it, before touching
anything.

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
4. **Verify the branch, and stop if it is a base branch.** A pass runs on its
   own branch, off `develop`. If `git rev-parse --abbrev-ref HEAD` says
   `develop` or `main`, **say so and stop** — do not offer to branch, and do not
   proceed while waiting for an answer. A pass commits at every step, and on a
   base branch those commits land in the history every other branch builds
   on.
5. **Write the target into the record's *Target*** before touching anything.
   Skip this on a resume. *Target* lists every resolved production and test
   path, because a new session and every delegated agent read the target from
   there.
