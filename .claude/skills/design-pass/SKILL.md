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

**A pass covers one system.** Step 1 maps the row, and a row that holds more
than one system is split there, before any design work. *One system per pass*
states the rule.

**A pass commits at the end of every step from 2 through 9**, and at the end of
step 1 when step 1 splits the row, on the pass's branch. Inside a step, it
snapshots to the stash. *Things that stay true throughout* states both rules.

**Four steps are reviewed before they are executed**: the map (step 1), class
design (step 2), unrepresentable states and placement (step 3), and close out
(step 9). Each writes a findings document and stops. A new session has the
advisor check the document and opens it for review — see *The review gate*. Steps
4 through 7 decide and execute with no review, and the adversarial review of step
8 reads everything they made.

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

### One system per pass

**The work of one gate is one system**: a set of types that only make sense
together, as `plans/design-pass-register.md` states under *The unit is a system,
not a package*. A findings document over several systems holds more items than
one review can decide, and its advisor check reads more code than one
conversation can hold.

- **Step 1 maps every row**, marked *(undecomposed)* or not. A map that names
  one system changes nothing. A map that names more than one splits the register
  row at step 1, and the pass goes on as the first system in the map's order.
- **A findings document holds at most eight decisions.** A step that finds more
  has a target that is still more than one system. Stop before you write the
  document, say so, and go back to step 1 to split the row again. Never write
  the longer document.
- **An item that spans two systems belongs to the later one** in the map's
  order. The later pass reads the tree the earlier one left, on the same terms
  as a later step reads the tree of an earlier step.

### The review gate

**A gated step — 1, 2, 3 or 9 — writes its findings and stops. A new session has
the advisor check them, and then opens them for review.** Nothing in the tree
changes until that review is complete and every question — the user's and yours —
is resolved. A gated step that edits first and reports afterwards has spent the
decision the review exists to make.

**The map of step 1 has a gate only when it decides something**: it names more
than one system, or it holds a question about which system owns a piece of
state. A map that names one system and asks nothing is not opened.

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
split row `14b` gets `plans/design-pass-14b/`. Inside it, one file per gated
step: `findings-1.md`, `findings-2.md`, `findings-3.md` and `findings-9.md`. The
record lives there too, as `record.md`; step 0 creates the directory.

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

**Each step takes its facts from the tree it reads, and no document carries
them to a later step.** There is no inventory. A list of guards written before
step 2 names lines that step 2 then moves, so step 3 finds its own guards in the
tree step 2 left.

#### What a findings document holds

**Only what the user decides or confirms, in two parts and no other:**

1. **Decisions** — each fork where two or more structures are sound, and each
   question the code cannot settle: a domain promise you would be guessing at,
   or an answer that changes which structure is right. Each item is separately
   decidable and states each structure concretely, with what each answer makes
   the correct structure. Never one coherent proposal the user can only agree
   to.
2. **Confirmations** — everything else the step will do, and everything it
   found and will leave. Each entry is separately refusable and holds three
   things: the structure, stated concretely; the evidence; and, where another
   structure was possible, the con that rules it out. The kinds are:
   - **a defect**, with its fix;
   - **a dead member or a guard no caller can reach**, with its deletion;
   - **a structure with one sound form**;
   - **what stays** — a guard or a `@Nullable` the step keeps, a thing it
     deliberately did not abstract — with the reason. An absence cannot be
     approved unless it is named.

**A confirmation the review does not mark is approved.** A decision is open
until the user answers it.

**A fact appears only inside the item it supports.** The document has no
account of the current structure, no *What it found* and no summary. The build
reads an item and its **Decision:** line, and a fact that no item uses gives the
user nothing to decide.

**Evidence is a file and line, or a query.** A claim that nothing reads, writes
or reaches a member states the Serena query that shows it and what the query
answered. That is its proof, and the advisor is not asked about it.

**A proposal and the question it turns on are one item.** The question is stated
inside the decision it settles, never in a second list the user has to carry
back to the proposal. What you could not decide, and what you decided but are
not certain of, both belong in *Decisions*: a question you did not ask is a
decision you made silently.

**A defect is a confirmation, and its fix waits for the gate.** This is the one
exception to the rule that a defect is fixed in the pass that finds it: the fix
is still not weighed — it is stated, and it is built with everything else when
the gate opens — but nothing changes ahead of the gate, so the tree the document
describes is the tree the review reads.

#### Running the gate

- **Read `~/.claude/skills/roughdraft/SKILL.md`** before the first gate of a
  pass. It holds the roughdraft flavored markup (rfm) the review comes back in.
- **Stop when the document is written.** The session that writes a findings
  document never asks the advisor about it and never opens it. *The advisor
  check* states how the session ends and what the next one does.
- **Pass the findings through the advisor before you open them**, always, at
  every gate, in a new session, as *The advisor check* states.
- **Open it.** Mark the step's *Gate* 📖, then run
  `roughdraft open "<absolute path to the document>"`. The command **blocks
  until the user closes the review session**, so the waiting is the tool call
  itself, not a turn you end and hope to be woken from. Nothing changes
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
- **The gate opens when nothing asked is unanswered** and every decision has
  the user's answer. A mark you interpreted rather than asked about is
  unanswered. Rounds are cheap; a misread comment is what this whole gate
  exists to prevent.
- **Write the decision into the document, then execute the step**, and
  commit. When the gate opens, each item of *Decisions*, and each confirmation
  the review marked, gets one line at its head, **Decision:**, that states the
  structure the review settled — the item as approved, as the user changed it,
  or refused. *Confirmations* gets one such line at its head: approved as
  written, except the entries that carry their own line. A decision reached in
  the terminal is in no file until this line holds it, and a later step or a
  new session reads the document, not the conversation. This is not a reply: it
  is written once, after the round, and the document is not opened again.

The findings documents are working memory on the same terms as the record, and
step 9 deletes them with it.

### The advisor check

**A document is written in one session and checked by the advisor in the next.**
A `/clear` starts the next session: it empties the conversation, and background
work continues.
Each advisor call sends the whole conversation, so what bounds a call is the
length of the conversation, not the length of the question. A session that read
the target, or that ran the agent that did, is long, and a call from it can time
out on every try. A new session holds only the document and the code its items
name.

**The session that writes the document** ends with it:

1. Mark the step's *Gate* 📝 in the record.
2. Snapshot.
3. Tell the user that the document is written, and that `/clear` and then
   `/design-pass <pass>` checks it with the advisor. Then stop, and do not call the
   advisor.

**The advisor checks judgments, not facts.** These go to it:

- every item of *Decisions*;
- every confirmation that rules out another structure.

Every other confirmation rests on its evidence, and is not sent.

**The next session starts with the check.** Do it directly after step 0:

1. Read the document. Read no file of the target as a whole.
2. Take the items that go to the advisor a few at a time. For each group, read
   only the code that its claims name, then call the advisor on that group. The
   advisor sees only the conversation, so a claim whose code is not in it is not
   tested. Ask it:
   - whether each claim and each con holds in the code, with file and line;
   - whether each con names a call site, a behavior or a case that breaks. Size,
     follow-up work, and a change to a test or to a plan are not cons;
   - whether a decision is a real choice, and whether a confirmation leaves out
     a sound alternative.
3. Correct the document after each group. **A decision where exactly one
   structure has no real downside is not a choice**: when the advisor agrees,
   move it to *Confirmations* as that one structure, with the con that ruled out
   each other one. Keep a decision only where each structure has a real con, or
   where two or more have none. Where the advisor shows a sound alternative to a
   confirmation, move it to *Decisions*.
4. Write into the step's *Notes* which items are checked, so that a session that
   stops here resumes at the next one. Delete the note when all are checked.

**An item is checked when the advisor agrees with it, or when you corrected it
to exactly what the advisor stated.** Such a correction does not go to the
advisor again. An item goes once more only when its structure is new: one that
neither the document nor the advisor stated. Where you have primary evidence
that contradicts the advisor, call it once more with that evidence; where it
still disagrees, the item becomes a decision that states both structures.

**When a call times out, do not repeat it.** Snapshot, and tell the user to run
`/clear` and then `/design-pass <pass>`, which starts at the first item that is
not checked. When the first call of a session times out, the length of the
conversation is probably not the cause: say that the advisor is not available, and stop.
Never open a document with an item that the advisor did not check.

When every item is checked, the same session opens the document for review.

### Every step leaves the pass resumable

**When a step ends, a new session that runs `/design-pass <pass>` can start the
next step from the files alone.** Nothing the next step acts on lives only in
the conversation. It is in one of four places:

- **the tree**, committed, or snapshotted inside a step;
- **a findings document**, with its **Decision:** lines written;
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
- the findings documents of steps 1 to 3, where the pass has them, whose
  **Decision:** lines are the design the step builds on;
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

## Step 1: Map the row

See [reference/step-1-map.md](reference/step-1-map.md).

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
  it has changed only its findings document. Step 0 does not commit. Step 1
  commits only when it splits the row, and that commit takes the register and
  the record. Otherwise step 2's commit takes the record, the register lines
  step 0 claimed, and the map. Step 7 commits after each gate, and step 8
  after each round of fixes; a gate or a review round that needs no fix
  commits the record's status change alone. Never amend, and never push.
- **Snapshot inside a step**: when a findings document is written, at the end of each phase of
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
  `/make-plan`, and the record's row for that step links it. A step that turns
  out to touch tens of files is the usual case.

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
