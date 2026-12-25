---
name: design-pass
description: Run the design pass over one system by register row
argument-hint: "[row | next] [check-passed]"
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

**Four steps are checked before they are executed**: the map (step 1), class
design (step 2), unrepresentable states and placement (step 3), and close out
(step 9). A fresh agent writes the findings document of each, and the advisor
checks it — see *The gate*. Steps 4 through 7 decide and execute with no check, and the review of step 8 reads everything the pass made.

**The user is asked only how the app must act or look, or a musical question**, as *Who
Decides* in `~/.claude/rules/base.md` states. **No question goes to the user twice**: in every
step, make the searches of *Settled* in `reference/classification.md` before you ask one, and
write each answer into *Settled promises* in `plans/design-pass-register.md`. Every question of structure is
settled in the pass. *The advisor* in this skill is the one that file defines.

**Between steps, tell the user only what they must act on**, as *Messages to the
user* states.

**The pass stops twice, at the end of step 3 and at the end of step 7**, as *The
two stops* states. After each stop, it runs on when the user continues.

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
not a package*. The advisor check of a findings document over several systems
reads more code than one agent can hold.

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

### The gate

**A gated step — 1, 2, 3 or 9 — writes its findings, and changes nothing in the
tree until the advisor has checked them and every question is settled.** A gated
step that edits first has spent the decision that the gate exists to test.

**The gate does not stop for the user.** When the document holds no question for
the user, the step goes on as soon as the check is complete. When it holds one,
ask it, and go on when it is answered.

**The map of step 1 has a gate only when it decides something**: it names more
than one system, or it holds a question about which system owns a piece of
state. A map that names one system and asks nothing has no document.

**Steps 4 through 7 have no gate.** The types and the placement they build on
passed the gate of step 3, and what they decide past that — the contracts, the
tests, the fixes to test-only surface — is reviewed whole at step 8. The one
thing they record for that review is every domain promise the contracts step
decided and no earlier decision settles, in the record's *Domain promises decided*.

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

**Only what someone must settle or check, in three parts and no other:**

1. **Decisions** — each fork where two or more structures are sound and each has
   a real con. The advisor settles them. Each item is separately decidable and
   states each structure concretely, with its pros and cons.
2. **Confirmations** — everything else the step will do, and everything it
   found and will leave. Each entry is separately refusable and holds three
   things: the structure, stated concretely; the evidence; and, where another
   structure was possible, the con that rules it out. The kinds are:
   - **a defect**, with its fix;
   - **a dead member or a guard no caller can reach**, with its deletion;
   - **a structure with one sound form**;
   - **what stays** — a guard or a `@Nullable` the step keeps, a thing it
     deliberately did not abstract — with the reason. An absence cannot be
     checked unless it is named.
3. **Questions for the user** — each question that the code and the guides cannot
   settle about how the app must act or look, or about music: a domain promise you would
   be guessing at. Each states what the user of the app sees or hears with each
   answer, and what structure each answer makes correct. Omit this part when
   there are none.

**A fact appears only inside the item it supports.** The document has no
account of the current structure, no *What it found* and no summary. The build
reads an item and its **Decision:** line, and nothing uses a fact that no item
holds.

**Evidence is a file and line, or a query.** A claim that nothing reads, writes
or reaches a member states the Serena query that shows it and what the query
answered. That is its proof, and the advisor is not asked about it.

**A proposal and the question it turns on are one item.** The question is stated
inside the decision it settles, never in a second list that a reader has to carry
back to the proposal. What you decided but are not certain of belongs in
*Decisions*: a doubt you did not state is one that nobody tests.

**A defect is a confirmation, and its fix waits for the gate.** This is the one
exception to the rule that a defect is fixed in the pass that finds it: the fix
is still not weighed — it is stated, and it is built with everything else when
the gate opens — but nothing changes ahead of the gate, so the tree the document
describes is the tree the advisor reads.

#### The findings agent

**One fresh agent reads the code and writes the findings document of a gated
step.** The main session reads none of the target, so the conversation that builds
the result stays short. Start the agent with the `Agent` tool,
`subagent_type: "general-purpose"`, never as a fork. Set `model` only where the
step's document names one. The prompt gives:

- the absolute working directory;
- `plans/design-pass-<pass>/record.md`, whose *Target* holds every production and
  test path, whose *Findings claimed* is work this pass already owns, and whose
  *Findings raised* holds the facts tagged for this step;
- each earlier findings document of the pass, whose **Decision:** lines are
  settled;
- what to read first: `~/.claude/guides/design.md`,
  `.claude/skills/design-pass/SKILL.md` from *One system per pass* through *What a
  findings document holds*, *Settled* in
  `.claude/skills/design-pass/reference/classification.md`, the step's document under
  `.claude/skills/design-pass/reference/`, and each `guides/` file that covers the
  subsystem;
- *"Read `.claude/rules/ide.md` and follow it for all Java exploration and
  refactoring."*, with Serena's `jet_brains_*` tools named explicitly;
- the output: `plans/design-pass-<pass>/findings-<step>.md`, with the parts that
  *What a findings document holds* names and nothing else — and no other file
  changed, staged or committed;
- that the agent does not run the gate, starts no agent and asks nobody: a question
  for the user goes into the document;
- that a finding on a later step's axis goes into its report, not into the
  document;
- that more than eight decisions means the target is still more than one system:
  the agent then writes no document, and reports the systems it sees;
- an instruction to report and stop, not to widen the search, when something is
  not in the named places.

**Exactly one agent writes the document, and only the advisor check corrects it.**
When it returns, write its ID into the step's *Notes*, write each later-axis
finding of its report into the record's *Findings raised*, and run the gate.

**The main session builds what the gate settled**, and reads the code that the
build needs. A question about why an item is what it is goes to the agent that wrote
it, with `SendMessage`, by the ID in the step's *Notes*, so the answer comes from the
reasoning that produced the item. Where the agent does not answer, take the answer
from the item and the code, and tell the user that it comes from there.

#### Running the gate

1. **Have the findings agent write the document**, as *The findings agent* states.
   Mark the step's *Gate* 📝 in the record, and snapshot.
2. **Run the advisor check**, in the same session, as *The advisor check* states.
3. **Ask the questions for the user inline**, all in one round, with
   AskUserQuestion. The user does not read the findings document, so each question
   is complete in itself, per *When you do ask the user* in
   `~/.claude/rules/base.md`: never name the document or an item number. Mark the
   *Gate* 📖 while they are open. With no question, skip this.
4. **Write each result into the document.** Each item of *Decisions* and of
   *Questions for the user*, and each confirmation that the check changed, gets
   one line at its head, **Decision:**, that states the structure. *Confirmations*
   gets one such line at its head: confirmed as written, except the entries that
   carry their own line. A decision is in no file until this line holds it, and a
   later step or a new session reads the document, not the conversation.
5. **Mark the *Gate* ✅, execute the step, and commit.**

**The user can ask to review a document.** Then open it after the check, as
`~/.claude/skills/roughdraft/SKILL.md` states, and change nothing in the tree
until the review returns. Answer each mark that asks or suggests something in the
terminal, never in the document. Write what the review changed into the
**Decision:** lines.

The findings documents are working memory on the same terms as the record, and
step 9 deletes them with it.

### The advisor check

**One fresh advisor, with `model: "fable"`, checks the document of every gated
step.** It is never the agent that wrote the
document, because a fault that survived the writing survives a second read by the
same reader. Do not read the target to prepare the check: the advisor reads the
code itself.

**The advisor checks judgments, not facts.** These go to it:

- every item of *Decisions*;
- every confirmation that rules out another structure.

Every other confirmation rests on its evidence, and is not sent.

The prompt gives what *The advisor* in `~/.claude/rules/base.md` lists, the path
of the document, the items to check, and *"Read `.claude/rules/ide.md` and follow
it for all Java exploration and refactoring."* Ask for these, for each item:

- whether each claim and each con holds in the code, with file and line;
- whether each con names a call site, a behavior or a case that breaks. Size,
  follow-up work, and a change to a test or to a plan are not cons;
- for a decision, which structure is right, and why. The answer can be a
  structure that the item does not state;
- for a confirmation, whether it leaves out a sound alternative, and which of the
  two is right;
- whether the answer depends on how the app must act or on music. Such an item
  moves to *Questions for the user*.

Where you disagree with the design of an item, state your structure in the prompt
beside the document's, so that the advisor tests both.

Then correct the document. **An item is checked when the advisor agrees with it,
or when you corrected it to exactly what the advisor stated.** Where you have
primary evidence that contradicts the advisor, send it once with `SendMessage`,
and then decide. Write into the step's *Notes* which items are checked while some
are not, so that a session that stops here resumes at the next one. Delete the
note when all are checked.

**If the advisor is not available**, settle the items yourself by *How to decide*
in `~/.claude/rules/base.md`, and write that into the step's *Notes* for the
report of step 9.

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

### The two stops

**Stop at the end of step 3, and again at the end of step 7.** The step ends
when its work is built and committed and its row is ✅. Then end the turn. Do not
read the next step's document, and do not start its agent.

The message names the step that is complete and the next step, and says that the
user can continue here or run `/design-pass <pass>` in a new session. It also
holds each item that *Messages to the user* permits, and nothing else.

**Only the user starts the next step**, with a reply that says to continue or
with `/design-pass <pass>`. A notification from an agent or a command does not
start it. An invocation that resumes before step 4 stops at the end of step 3.
An invocation that resumes at step 4, 5, 6 or 7 stops at the end of step 7.

**Between the stops, run with no stop.** When a step is committed, start the
next one in the same turn. When a delegated agent returns, check its work,
commit, and go on. The other stops are the ones that other text requires: a
question for the user, a failure that only the user can settle, and the user's
own review in step 8.

### Messages to the user

**The end of a step gets no summary.** Do not say what the step changed, found,
fixed, recorded, committed or left alone. This overrides every rule elsewhere
that asks for such a report. The commits and the record hold those facts, and the
report of step 9 gives what the user needs from the whole pass.

**Before step 9, a message holds only what the user must act on:**

- a question about how the app must act or look, or about music;
- a decision about the UI or the design that you made and are not completely sure
  of, stated so that the user can confirm it or change it;
- a run, a check or a review that only the user can start;
- a failure or a state of the tree that only the user can settle;
- the message of *The two stops*, at the end of steps 3 and 7.

**When there is none, go on to the next step without a message.** When a turn must
end because an agent or a command is still at work, the message is one line that
names the step in progress. A recap that a tool requires is the same line.

**A fixed defect is not reported.** This overrides every rule elsewhere that asks
for a report of each defect found or fixed. Write no fixed defect into the record,
into a message to the user, or into the report of step 9. The commits hold the
fixes. A defect that is not fixed is still reported.

### Delegated steps

**Steps 4, 5 and 6 each run in one fresh agent**, in that order, one at a time.
Each step reads the tree the one before it left, so two of them never run
together, and the next one starts only when the one before it has returned.
Steps 7 and 8 stay in the main session, because they wait on the user. A gated step
delegates only its findings document, as *The findings agent* states.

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
- that the agent decides how the work is done, by *How to decide* in
  `~/.claude/rules/base.md`, and asks nobody. A question that it cannot settle
  goes to the record — *Domain promises decided* for a promise about music,
  *Findings raised* for anything else — and into the agent's report;
- that before it returns, the agent leaves the record as *Every step leaves the
  pass resumable* states, with no fixed defect in the record, and reports what it
  changed and what it recorded;
- an instruction to report and stop, not to widen the search, when something is
  not in the named places.

**When the agent returns, check its work before you start the next one.** Its
report is a claim, not proof. Confirm that the record's row and lists hold what
the report says, and that the diff since the last commit — `git status` and
`git diff HEAD` — is the step's work and nothing else. Judge each reason the
agent gives for something it left alone. Do not relay the report to the user. A
fault you find is fixed by sending the same agent the correction with
`SendMessage`, so the fix is made with the step's own context. Settle each
question that the agent raised, by *Who Decides* in `~/.claude/rules/base.md`, and send the answer to the same agent. A promise about
music waits for step 8. When the check finds nothing left to fix, commit the step.

### Doctrine — read before step 2, do not paraphrase

- **`~/.claude/guides/design.md`** — the architecture gate and the order of
  attack, class design, types over tests, boundaries, guards, `@Nullable`,
  scoped globals, extraction, what Javadoc states, and the testing floor.
  Everything here serves it.
- **`.claude/rules/contracts.md`** — what a Javadoc may state, and the form of
  a full contract.
- **`guides/conventions/testing-common.md`** — where cases come from, triage,
  diagnostics.
- **`guides/conventions/testing-unit.md`** — parameterized case tables and the
  exhaustiveness assertion.
- **`.claude/rules/java.md`** — Javadoc syntax and the signature rules.
- **`reference/classification.md`** — which promises are mechanical and which
  are domain judgments, and the form in which a domain promise is listed for
  the review.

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

## Step 8: Review

See [reference/step-8-review.md](reference/step-8-review.md).

## Step 9: Close out

See [reference/step-9-close-out.md](reference/step-9-close-out.md).

## Things that stay true throughout

- **No gated step changes anything ahead of its gate, unless the user says otherwise.**
  Not a rename, not a Javadoc line, not a "while I'm here" fix in a neighboring
  file. The advisor checks the document against the tree, and a change made before
  the check makes the document wrong.
- **Findings outside the target are still findings.** A design flaw, a
  duplication, a wrong abstraction or a misleading name in a caller, a neighbor,
  or a shared helper this work merely passes through is an item like any other,
  with file and line references. Never call anything out of scope.
- **The correct structure is proposed whole, never narrowed because it reaches a
  later pass' package.** Where the right shape moves a type, redistributes a
  method, or edits a file that belongs to a target no pass has taken yet, that is
  what gets proposed — not an intermediate state, adapter, or partial version
  sized to stay inside the current target's files. Crossing the boundary is a
  fact about the design, not a reason to design around it. Execute the
  cross-boundary part now. Carry it forward, tagged to the pass that owns that
  package, only when a change now has a real con, such as a structure that the
  later pass must settle first. The same holds for a finding outside the target.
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
