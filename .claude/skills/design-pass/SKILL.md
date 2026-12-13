---
name: design-pass
description: Run the design pass over one system by register row
model: opus
effort: medium
disable-model-invocation: true
---

**When to use:** Run the design pass over one system, named by its row number in the design pass register — fix what types can carry, state in Javadoc only what the code cannot, keep only the tests the design cannot enforce

## Design Pass

Take one target from *whatever it is now* to *illegal states unrepresentable,
Javadoc only where the code cannot say it, tests only where the design cannot
enforce the promise*. Committed step by step, resumable across context clears.

**A pass commits at the end of every step from 2 through 9**, on the pass's
branch. Inside a step, it snapshots to the stash. *Things that stay true
throughout* states both rules.

**Three steps are reviewed before they are executed**: class design (step 2),
unrepresentable states and placement (step 3), and close out (step 9). Each
writes what it found to a findings document, opens it for review, and stops —
see *The review gate*. Steps 4 through 7 decide and execute with no review, and
the adversarial review of step 8 reads everything they made.

Paths in this file are relative to `.claude/skills/design-pass/`.

### The yardstick

**The design is the completeness criterion, not the contract and not coverage.**
A target is finished when the invariants it depends on are carried by types
rather than checked at runtime, every Javadoc clause is one the code cannot say,
and every remaining test sits on the floor in `design.md` with a full contract
it derives from.

Steps run in the order of attack: what a type can carry never becomes a contract
clause, and what a contract can state never becomes a test. **Work that arrives
at the test step in volume means the earlier steps were skipped.**

### The review gate

**A gated step — 2, 3 or 9 — writes its findings, opens them for review, and
stops.** Nothing in the tree changes until that review is complete and every
question — the user's and yours — is resolved. A gated step that edits first and
reports afterwards has spent the decision the review exists to make.

**Steps 4 through 7 have no gate.** The types and the placement they build on
passed the gate of step 3, and what they decide past that — the contracts, the
tests, the fixes to test-only surface — is reviewed whole at step 8. The one
thing they record for that review is every domain promise the contracts step
decided, in the record's *Domain promises decided*.

**Unless the user says otherwise.** They can lift the gate — for a step, a class,
a single change, or the rest of the pass — and that is theirs to give, never
yours to assume or to infer from impatience. A lifting covers what they named and
nothing adjacent, and it expires with the thing they named: permission to rename
one method now is not permission to rename its siblings, and permission to skip
step 2's gate says nothing about step 3's. Where you think a gate is not worth its
cost, say so and let them lift it; do not decide it for them.

The documents live in one directory per pass, `plans/design-pass-<pass>/`, where
`<pass>` is the register row the pass took — the number with its suffix, so a
split row `14b` gets `plans/design-pass-14b/`. Inside it, one file per step: a
pass on row 3 writes `plans/design-pass-3/findings-1-2.md`, then
`plans/design-pass-3/findings-3.md`, and so on. The record lives there too, as
`record.md`; step 0 creates the directory.

**Steps 1 and 2 share one document**, because the inventory is what the
class-design argument is made from and neither is reviewable without the other.
Steps 3 and 9 each have their own.

**Steps 4 through 8 have no findings document.** Steps 4 and 5 write contracts
and tests against the types step 3 settled. Steps 6 and 7 run something and
report what it says. Step 8 is itself a review, and its marks come back on the
code rather than on a document.

**A findings document covers its own step's axis and nothing else.** Step 2 asks
what types exist; step 3 asks what they can carry and which of them owns each
operation. A finding that belongs to a later step's axis — what the Javadoc must
state, what surface exists only for tests — is recorded in the record's
*Findings raised* and picked up by that step — never argued early, because the
earlier step's answer changes what the later question even is. This is also why
the gate is per step and not one document up front: the tree step 3 reads is the
tree step 2 left.

Each document states, for its step, two things and no more:

1. **What it found** — the facts the step's own reading produced, with file and
   line.
2. **What needs deciding** — one list holding everything that wants the user's
   confirmation or the user's decision, each item separately decidable, with the
   correct structure stated concretely. Never one coherent proposal the user can
   only agree to.

**A proposal and the question it turns on are one item.** Where an item cannot be
settled from the code — a domain promise you would be guessing at, a fork whose
answer changes which structure is right — the question is stated inside that
item, with what each answer makes the correct structure. It never becomes a
second list the user has to carry back to the proposal it decides. What you
could not decide, and what you decided but are not certain of, both belong here:
a question you did not ask is a decision you made silently.

Then:

- **Read `~/.claude/skills/roughdraft/SKILL.md`** before the first gate of a
  pass. It holds the roughdraft flavored markup (rfm) the review comes back in.
- **Pass the findings through the advisor before you open them**, always, at
  every gate. The main session calls it once the document is written. Ask it to
  test every item of *What needs deciding*, not only the items that hold
  options:
  - whether each claim and each con holds in the code, with file and line;
  - whether each con names a call site, a behavior or a case that breaks. Size,
    follow-up work, and a change to a test or to a plan are not cons;
  - whether an item with options is a real choice, and whether an item with one
    structure leaves out a sound alternative.

  Then correct the document. **An item where exactly one option has no real
  downside is not a choice**: when the advisor agrees, rewrite it as that one
  structure, with the con that ruled out each other option. It stays in the
  document for review. Keep options only where each one has a real con, or where
  two or more have none. Where you have primary evidence that contradicts the
  advisor, call it once more with that evidence. Where it still disagrees, keep
  the options. When the advisor is not available, say so to the user and stop;
  do not open an unreviewed document.
- **Open it.** `roughdraft open "<absolute path to the document>"`. The command
  **blocks until the user closes the review session**, so the waiting is the tool
  call itself, not a turn you end and hope to be woken from. Nothing changes
  while it is open: no production file, no test file, no `guides/` file, no
  register row. **The document you open is plain Markdown**: never write a
  `<span id="rd-…">` or any other review anchor into it yourself — those are
  written by the reviewer's tool when a comment is placed, and an earlier
  findings document that carries them carries the marks of its review, not a
  format to copy.
- **Never restate the document in the terminal.** Do not summarize, list or
  repeat in the terminal what you wrote into a document that is open or going
  to be reviewed. The user reads it in the review.
- **Resolve in the terminal.** When it returns, read the file back from disk.
  The review is rfm — comments, insertions, deletions, substitutions. That one
  review, with the user's marks in it, is the only round the document gets.
  **All discussion after it happens in the terminal, never in the document,
  and the document is not opened again — unless the user says otherwise.** Do
  not write replies into it.
- **Every mark that asks or suggests something gets an answer** in the
  terminal. A suggestion you are applying is answered too; silently taking one
  leaves the user unable to tell agreement from oversight. **A mark that only
  approves — "ok", "agree", "yes" — is answered by executing it, not by a
  reply.**
- **The gate opens when nothing asked is unanswered**, and a review that asked
  nothing opens it at once. A mark you interpreted rather than asked about is
  unanswered. Rounds are cheap; a misread comment is what this whole gate
  exists to prevent.
- **Write the decision into every item, then execute the step**, and
  commit. When the gate opens, each item of *What needs deciding* gets one
  line at its head, **Decision:**, that states the structure the review
  settled — the item as approved, as the user changed it, or refused. A
  decision reached in the terminal is in no file until this line holds it, and
  a later step or a new session reads the document, not the conversation. This
  is not a reply: it is written once, after the round, and the document is not
  opened again.

The findings documents are working memory on the same terms as the record, and
step 9 deletes them with it.

### Every step leaves the pass resumable

**When a step ends, a new session that runs `/design-pass <pass>` can start the
next step from the files alone.** Nothing the next step acts on lives only in
the conversation. It is in one of four places:

- **the tree**, committed — or, at the end of step 1, snapshotted;
- **a findings document**, with a **Decision:** line on every item;
- **the record** — the step's row marked ✅, *Findings raised* tagged
  `**→ Step N.**` for each fact a later step acts on, *Domain promises decided*,
  and a *Notes* entry for any other fact that a later step acts on and no other
  file holds;
- **a plan**, linked from the step's row, where the step has one.

**A step that stops before it ends leaves its row 🔄** and states where it
stands: the first phase its plan does not mark ✅, or, with no plan, a *Notes*
entry that names what is done and what is left. A resume starts there.

### Delegated steps

**Steps 4, 5 and 6 each run in one fresh agent**, in that order, one at a time.
Each step reads the tree the one before it left, so two of them never run
together, and the next one starts only when the one before it has returned.
Steps 7, 8 and 9 stay in the main session, because each one waits on the user.

Start the agent with the `Agent` tool, `subagent_type: "general-purpose"`, never
as a fork: what the step acts on is in the files that *Every step leaves the
pass resumable* names, and an agent that works from them alone proves that a new
session can too. The prompt gives:

- the absolute working directory;
- `plans/design-pass-<pass>/record.md`, whose *Target* holds every production
  and test path, and the step's document under `reference/`, by its path from
  the working directory;
- the findings documents of steps 1 to 3, whose **Decision:** lines are the
  design the step builds on;
- the doctrine below, which the agent reads itself rather than receiving a
  summary of;
- *"Read `.claude/rules/ide.md` and follow it for all Java exploration and
  refactoring."*, with Serena's `jet_brains_*` tools named explicitly;
- the snapshot command, and that the agent never commits, never stages outside
  the snapshot command, and never opens a review — the main session commits
  the step after its check;
- that a question for the user is not asked: it goes to the record —
  *Domain promises decided* for a promise about music, *Findings raised* for
  anything else — and into the agent's report;
- that before it returns, the agent leaves the record as *Every step leaves the
  pass resumable* states, and reports what it changed and what it recorded;
- an instruction to report and stop, not to widen the search, when something is
  not in the named places.

**When the agent returns, check its work before you start the next one.** Its
report is a claim, not proof. Confirm that the record's row and lists hold what
the report says, and that the diff since the last commit — `git status` and
`git diff HEAD` — is the step's work and nothing else. Relay to the user what the
step itself says the user must hear — the coverage step's reasons for a region
it left alone, for example. A fault you find is fixed by sending the same agent
the correction with `SendMessage`, so the fix is made with the step's own
context. When the check finds nothing left to fix, commit the step.

### The stop before step 7

**When step 6 is committed, stop.** Do not start step 7a. The user may want to
continue in a new session, and steps 7 through 9 wait on the user. Tell the user
that step 6 is committed, and that `/design-pass <pass>` resumes at step 7a in
this session or a new one. Continue in this session only when the user says so.

### Doctrine — read before step 2, do not paraphrase

- **`~/.claude/guides/design.md`** — the architecture gate and the order of
  attack, class design, types over tests, boundaries, guards, `@Nullable`,
  scoped globals, extraction, what Javadoc states, and the testing floor.
  Everything here serves it.
- **`guides/conventions/contracts.md`** — what a Javadoc may state, and the form of
  a full contract.
- **`guides/conventions/testing-common.md`** — where cases come from, triage,
  diagnostics.
- **`guides/conventions/testing-unit.md`** — parameterized case tables and the
  exhaustiveness assertion.
- **`.claude/rules/java.md`** — Javadoc syntax and the signature rules.
- **`reference/classification.md`** — which promises are mechanical and which
  are domain judgments, and the form in which a domain promise is listed for
  the adversarial review.
- **`~/.claude/skills/roughdraft/SKILL.md`** — the review tool every gate runs
  through: how to open a document, that the command blocks until the user closes
  it, and the CriticMarkup both sides write in.

### Reading the steps

**Read step documents one at a time.** Read the step 0 document at invocation.
Read any other step's document only when the record names that step as the next
step to run. Never read ahead: each step reads the tree that the step before it
left.

## Step 0: Resolve, check, resume

See [reference/step-0-resolve-check-resume.md](reference/step-0-resolve-check-resume.md).

## Step 1: Inventory

See [reference/step-1-inventory.md](reference/step-1-inventory.md).

## Step 2: Class design

See [reference/step-2-class-design.md](reference/step-2-class-design.md).

## Step 3: Make illegal states unrepresentable, and place every operation

See [reference/step-3-unrepresentable-states-and-placement.md](reference/step-3-unrepresentable-states-and-placement.md).

## Step 4: Write the contracts

See [reference/step-4-write-the-contracts.md](reference/step-4-write-the-contracts.md).

## Step 5: Triage the tests, and fix test-only surface

See [reference/step-5-tests-and-test-only-surface.md](reference/step-5-tests-and-test-only-surface.md).

## Step 6: Coverage and mutation

See [reference/step-6-coverage-and-mutation.md](reference/step-6-coverage-and-mutation.md).

## Step 7: The suite gate and the visual gate

See [reference/step-7-suite-and-visual-gates.md](reference/step-7-suite-and-visual-gates.md).

## Step 8: Adversarial review

See [reference/step-8-adversarial-review.md](reference/step-8-adversarial-review.md).

## Step 9: Close out

See [reference/step-9-close-out.md](reference/step-9-close-out.md).

## Things that stay true throughout

- **No gated step changes anything ahead of its gate, unless the user says otherwise.**
  Not a rename, not a Javadoc line, not a "while I'm here" fix in a neighbouring
  file. The gate is what makes the pass's decisions the user's, and a change made
  before it has already taken one. Only they lift it, on the terms in *The review
  gate*.
- **Findings outside the target are still findings.** A design flaw, a
  duplication, a wrong abstraction or a misleading name in a caller, a neighbor,
  or a shared helper this work merely passes through gets raised with file and
  line references. Never call anything out of scope.
- **The correct structure is proposed whole, never narrowed because it reaches a
  later pass' package.** Where the right shape moves a type, redistributes a
  method, or edits a file that belongs to a target no pass has taken yet, that is
  what gets proposed — not an intermediate state, adapter, or partial version
  sized to stay inside the current target's files. Crossing the boundary is a
  fact about the design, not a reason to design around it. Whether to execute the
  cross-boundary part now or carry it forward, tagged to the pass that owns that
  package, is the user's call at the gate — the same choice *Findings outside the
  target are still findings* already gives them, applied to a change instead of
  an observation.
- **No production surface exists solely for tests** — no method, no accessor, no
  widened field, no relaxed visibility, no reflection.
- **Serena's `jet_brains_*` tools for all Java exploration and refactoring**, per
  `.claude/rules/ide.md`.
- **Commit at the end of every step from 2 through 9**, with the record's
  status change in the same commit. Invoke `/commit`, and name the pass and the
  step in its instructions. The commit takes every file the step changed, the
  pass's documents under `plans/design-pass-<pass>/` included. A gated step
  commits once, when its work after the gate is done — never at the gate, where
  it has changed only its findings document. Steps 0 and 1 do not commit:
  step 2's commit takes the record, the register lines step 0 claimed, and the
  findings document of step 1. Step 7 commits after each gate, and step 8
  after each round of fixes; a gate or a review round that needs no fix
  commits the record's status change alone. Never amend, and never push.
- **Snapshot inside a step**: at the end of step 1, at the end of each phase of
  a step's plan, after each change or coherent group in steps 3 through 5, and
  at the end of a delegated agent's work. One Bash call, which leaves the
  working tree untouched:

  ```bash
  git add -A && git stash store -m "design pass <pass>: step N" "$(git stash create)"
  ```

  `git add -A` is required — `stash create` snapshots the index and tracked
  files only, so an untracked new file is otherwise lost. **Never snapshot with
  `git stash push`**, which empties the tree first. Restore with `git stash
  apply <sha>`, never `pop`: the stash stack is shared with every worktree and
  another session may be using it. Work past the last commit with no snapshot
  is lost work.
- **Steps decompose; the record links where.** A step whose approved work spans
  more than one sitting gets an execution plan in `plans/` via
  `/make-plan`, and the record's row for that step links it. Step 3 over a
  package, and any step that turns out to touch tens of files, are the usual
  cases.

  The step's findings document holds *what was decided*; the plan holds *what is
  left to do*, one phase at a time, with a dashboard the implementer ticks; the
  record holds where each step stands and links to both. None restates another —
  a plan that re-argues a decision drifts from the findings document, and a
  record that copies a decision or tracks progress drifts from both.

  **The plan is deleted with the record at step 9.** It is working memory on the
  same terms, and `plans/design-pass-register.md` states why under *The record is
  working memory*.

## The record template

Read only when step 0 creates a new record: [reference/record-template.md](reference/record-template.md).
