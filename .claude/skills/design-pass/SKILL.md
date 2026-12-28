---
name: design-pass
description: Run the design pass over one system by register row. Use only when the user asks for a design pass, or when the first prompt of the session names this skill.
argument-hint: "[row | next [count]] [check-passed]"
model: opus
effort: medium
---

**When to use:** Run the design pass over one target, named by its row number in the design pass register — fix what types can carry, state in Javadoc only what the code cannot, keep only the tests the design cannot enforce

## Design Pass

Take one target from *whatever it is now* to *illegal states unrepresentable,
Javadoc only where the code cannot say it, tests only where the design cannot
enforce the promise*. Resumable at any point, across sessions.

**A pass covers one target: one system, or several small systems of one family.**
A row that holds more is split at step 1, before any design work. *One system per
pass* states the rule.

**A pass commits four times**, on the pass's branch: at the end of steps 3, 6, 8
and 9. Between two commits, it snapshots to the stash. *Things that stay true
throughout* states both rules.

**Three steps are checked before they are executed**: the map (step 1), class
design (step 2), and unrepresentable states and placement (step 3). A fresh agent
writes the findings document of each, and the advisor checks it — see *The gate*.
Steps 4 through 6 decide and execute with no such check, and the review of step 7
reads everything that steps 1 through 6 made.

**The user is asked only how the app must act or look, or a musical question**, as *Who
Decides* in `~/.claude/rules/base.md` states. **No question goes to the user twice**: in every
step, make the searches of *Settled* in `reference/classification.md` before you ask one, and
write each answer into *Settled promises* in
`plans/design-pass-register/settled-promises.md` as soon as you have it. Every question of
structure is settled in the pass. *The advisor* in this skill is the one that `base.md`
defines.

**Between steps, tell the user only what they must act on**, as *Messages to the
user* states.

**The pass runs in one session, and agents in workflows do its work.** *One session*
states what the main session does itself.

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

**The work of one gate is one target.** A target is one system: a set of types that
only make sense together, as `plans/design-pass-register.md` states under *The unit
is a system, not a package*. It can also be several small systems of one family,
which an earlier read grouped in one register row. Everywhere in this skill, *the
system* of a pass is the whole of that group. The advisor check of a findings
document over a larger target reads more code than one agent can hold.

- **Step 1 maps a row whose *Notes* cell says *(undecomposed)***, because nobody
  has read what it holds. A map that names more than one system splits the
  register row, and the pass goes on as the first system in the map's order. Every
  other row is one target by an earlier read, and step 0 marks step 1 ✅ with no
  agent.
- **A findings document holds at most eight decisions.** This limit splits a row
  that is too large, whether it holds one system or a group. A step that finds more
  stops before it writes the document, and the pass goes back to step 1 to split
  the row. Never write the longer document.
- **An item that spans two systems belongs to the later one** in the map's
  order. The later pass reads the tree the earlier one left, on the same terms
  as a later step reads the tree of an earlier step.

### The gate

**A gated step — 1, 2 or 3 — writes its findings, and changes nothing in the
tree until the advisor has checked them and every question is settled.** A gated
step that edits first has spent the decision that the gate exists to test.

**The gate does not stop for the user.** When the document holds no question for
the user, the step goes on as soon as the check is complete. When it holds one,
ask it, and go on when it is answered.

**The map of step 1 has a gate only when it decides something**: it names more
than one system, or it holds a question about which system owns a piece of
state. A map that names one system and asks nothing has no document.

**Steps 2 and 3 share one document and one gate when step 2 changes no type.** The
document is `findings-2.md`. *Go on to step 3 in the same run* in
`reference/step-2-class-design.md` states when they share, and what the document
then holds.

**Steps 4 through 6 have no gate.** The types and the placement they build on
passed the gate of step 3, and what they decide past that — the contracts, the
tests, the fixes to test-only surface — is reviewed whole at step 7. The one
thing they record for that review is every domain promise the contracts step
decided and no earlier decision settles, in the record's *Domain promises decided*.

The documents live in one directory per pass, `plans/design-pass-<pass>/`, where
`<pass>` is the register row the pass took — the number with its suffix, so a
split row `14b` gets `plans/design-pass-14b/`, and the first number of a row that holds
several. Inside it, one file per gate:
`findings-1.md`, `findings-2.md` and `findings-3.md`, each only where the pass has
that gate. The record lives there too, as `record.md`; step 0 creates the
directory.

**Steps 4 through 9 have no findings document.** Steps 4 and 5 write contracts
and tests against the types step 3 settled. Steps 6 and 8 run something and
report what it says. Step 7 is itself a review, which keeps its findings in
`plans/check-findings.md`. Step 9 harvests what the other files of the pass
already hold.

**A findings document covers its own step's axis and nothing else.** Step 2 asks
what types exist; step 3 asks what they can carry and which of them owns each
operation. A finding that belongs to a later step's axis — what the Javadoc must
state, what surface exists only for tests — is recorded in the record's
*Findings raised* and picked up by that step — never argued early, because the
earlier step's answer changes what the later question even is. This is also why
step 3 has a gate of its own when step 2 changes a type: the tree step 3 reads is
the tree step 2 left. A step 2 that changes no type leaves step 3 the type set that
both read, so one document then covers the two axes, each under its own heading.

**Each step takes its facts from the tree it reads, and no document carries
them to a later step.** There is no inventory. A list of guards written before
step 2 names lines that step 2 then moves, so step 3 finds its own guards in the
tree step 2 left.

**One agent writes a document, and only the advisor check and the user's answers correct
it.** `reference/agents.md` states what a document holds, and the work of each agent.

#### Run a gated step

1. **Run `workflows/gate.js`.** It writes the document, has a fresh advisor check it,
   corrects it to what the advisor stated, and marks the *Gate*. Act on its `status`:
   - **`SETTLED`** — go to item 3.
   - **`QUESTIONS`** — do item 2 first.
   - **`NO_DOCUMENT`** — the map named one system and asks nothing. The record holds it.
     Go on to step 2.
   - **`TOO_LARGE`** — the record sends the pass back to step 1. Run the gate of step 1.
   - **`STOPPED`** — see *When a script stops*.
2. **Ask the questions for the user inline**, all in one round, with
   AskUserQuestion. Read only the part *Questions for the user* of the document. The user
   does not read it, so each question is complete in itself, per *When you do ask the
   user* in `~/.claude/rules/base.md`: never name the document or an item number. When
   the part does not hold what a question needs, send one fresh agent to the code for it.
   Write each answer at the head of its item as a **Decision:** line that states the
   answer and the structure that the item gives for it, and write it into *Settled
   promises*. Then mark the *Gate* ✅, and snapshot.
3. **Run `workflows/build.js`** with the steps that the document covers, which `covers`
   holds. It builds them, and a fresh agent checks that the diff is that work and nothing
   else, and marks the record. *Run a build* states how to act on its `status`.
4. **Commit where *Things that stay true throughout* says so**: after step 3, and after a
   split of step 1. Then take the next step from the record.

**A run of a script covers one findings document**, so that a workflow stays under ten
agents. A document that steps 2 and 3 share has one gate and one build, and both rows of
the record are marked together.

**The user can ask to review a document.** Then open it after the gate script returns, as
`~/.claude/skills/roughdraft/SKILL.md` states, and do not run the build until the review
returns. Answer each mark that asks or suggests something in the terminal, never in the
document. Write what the review changed into the **Decision:** lines. For a question about
the reason for an item, launch one fresh agent with the path of the document and the
question.

**If the advisor is not available**, the correcting agent settles the items by *How to
decide* in `~/.claude/rules/base.md`, and writes that into the step's *Notes* for the
report of step 9.

The findings documents are working memory on the same terms as the record, and
step 9 deletes them with it.

### Run a build

`workflows/build.js` builds steps 1, 2 and 3, each after its gate, and steps 4 to 6
together, with no gate. Act on its `status`:

- **`DONE`** — the record holds the marks. Commit where a commit is due, and go on.
- **`SPLIT`** — step 1 split the row. `pass` is the row that the pass goes on as. Commit,
  and go on as that pass at the first step that its record does not mark ✅.
- **`QUESTIONS`** — settle each one by *Who Decides* in `~/.claude/rules/base.md`: the
  user or the advisor answers, or you do. Write each answer where the next agent reads it:
  into the **Decision:** line that it changes, or into *Findings raised* of the record,
  tagged for the step. Then run the script again with the same steps, and with
  `corrections` that name each place.
- **`FAULTS`** — the check still finds faults after one correction. Run the script once
  more with the faults as `corrections`. When it returns faults again, tell the user, and
  stop.
- **`UNFINISHED`** — run it again with the same `args`.
- **`STOPPED`** — see *When a script stops*.

**Judge what a script returns, and never relay it to the user.**

### Every step leaves the pass resumable

**When a step ends, a new session that runs `/design-pass <pass>` can start the
next step from the files alone.** Nothing the next step acts on lives only in
the conversation. It is in one of four places:

- **the tree**, committed or snapshotted;
- **a findings document**, with its **Decision:** lines written;
- **the record** — the step's row marked ✅, *Findings raised* tagged
  `**→ Step N.**` for each fact a later step acts on, *Domain promises decided*,
  and a *Notes* entry for any other fact that a later step acts on and no other
  file holds;
- **a plan**, linked from the step's row, where the step has one.

**A step that stops before it ends leaves its row 🔄** and states where it
stands: the first phase its plan does not mark ✅, or, with no plan, a *Notes*
entry that names what is done and what is left. A resume starts there.

**A step whose work is done and not checked is 🔄, with the *Notes* entry *built, not
checked*.** Resume it with `workflows/build.js` and `from` `check`. For steps 4 to 6, step
6 carries the entry.

**Uncommitted work under a ✅ of step 3, 6 or 8 is checked, and only its commit is
missing.** A resume makes that commit first.

### One session

**One session runs the pass, from step 0 to the report of step 9, and its context stays
small because it reads none of the target.** It opens no source file, no test and no
diff. When its context is cleared or compacted, or the session ends, `/design-pass <row>`
goes on from the record.

| The main session does | Agents do |
|---|---|
| step 0 | steps 1 to 3, in `workflows/gate.js` and `workflows/build.js` |
| the questions for the user, and each question that a script returns | steps 4 to 6, in `workflows/build.js` |
| the settling of the review | the reading and the fixes of the review, in the workflows of `/check` |
| the test runs of step 8 | the fixes, the caller walk and the new tests of step 8, in one agent |
| step 9, the snapshots after its own edits, and the start of each commit | each commit, in an agent of its own |

**These instructions are the user's request to run the workflows**: call the `Workflow`
tool, and do not ask first. Pass the absolute path of the script in this worktree as
`scriptPath`, and `args` as a JSON object, never as a string. Load a deferred tool with
`ToolSearch`. Where the session has no `Workflow` tool, say so and stop.

| Key of `args` | Value |
|---|---|
| `root` | the absolute path of the worktree |
| `pass` | the pass, as the name of its directory holds it |
| `step`, of `gate.js` | `"1"`, `"2"` or `"3"` |
| `from`, of `gate.js` | `"findings"`, or `"advisor"` to resume a step whose *Gate* is 📝 |
| `steps`, of `build.js` | `"1"`, `"2"`, `"3"`, `"2 and 3"` or `"4 to 6"`, or `"7"` for what an answer or an open finding of step 7 changes |
| `from`, of `build.js` | `"build"`, or `"check"` to resume a step whose work is not checked |
| `corrections`, of `build.js` | a list of what to correct, each complete in itself or with the place that holds it. With none, leave it out |

**Wait for the completion notification**, and never poll. Change nothing in the tree while
a script runs.

**Agents outside a workflow** start with the `Agent` tool and `subagent_type:
"general-purpose"`, never as a fork. These are the agent that commits, the step 8 agent, an
advisor for a question that a script returned, and an agent that answers one question
about the code.

**Inside the session, run with no stop.** When a step is complete, start the next one
in the same turn. The only stops are the ones that other text requires: a question for the
user, and a failure that only the user can settle.

#### When a script stops

`agent` names the agent, and `problem` says why. A script that throws stops too.

- **The agent ended with no reply, or the script threw.** Run the script once more in this
  session, with the same `scriptPath` and `args` and with `resumeFromRunId`, which keeps
  the agents that finished. In a new session, start from the record.
- **The agent reported a problem, or the second run stopped too.** Settle it where the
  rules let you, and run the script again. Otherwise tell the user what prevents the work,
  and stop. Never substitute another model.

#### The agent that commits

**Never invoke the `commit` skill in the main session**, because it prints the whole diff.
Launch a fresh agent with `model: "sonnet"` and `effort: "low"`. Its prompt gives the
absolute worktree path, the pass and the steps, that every changed and untracked file
belongs to the commit, and *"Invoke the `commit` skill with these instructions, and return
the commit hash, or what prevented the commit."* Then confirm with `git status
--porcelain` that the tree is clean.

### Messages to the user

**The end of a step gets no summary.** Do not say what the step changed, found,
fixed, recorded, committed or left alone. This overrides every rule elsewhere
that asks for such a report. The commits and the record hold those facts, and the
report of step 9 gives what the user needs from the whole pass.

**Before step 9, a message holds only what the user must act on:**

- a question about how the app must act or look, or about music;
- a decision about the UI or the design that you made and are not completely sure
  of, stated so that the user can confirm it or change it;
- a run that only the user can start, because the app refused it;
- a failure or a state of the tree that only the user can settle.

**When there is none, go on to the next step without a message.** When a turn must
end because a workflow, an agent or a command is at work, the message is one
line that names the step in progress. A recap that a tool requires
is the same line.

**A question outside a gate leaves a mark in the record.** Before you ask it, write
*waits for the user* and the question into the step's *Notes*, and snapshot. Delete
the note when the answer is written down.

**A fixed defect is not reported.** This overrides every rule elsewhere that asks
for a report of each defect found or fixed. Write no fixed defect into the record,
into a message to the user, or into the report of step 9. The commits hold the
fixes. A defect that is not fixed is still reported.

### Reading the steps

**The main session reads the documents of steps 0, 7, 8 and 9 only**, one at a time.
Read the step 0 document at invocation, and each other one when the record names that
step as the next step to run. The agents read the documents of steps 1 to 6, where the
work of those steps is stated. Never read ahead.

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

## Step 7: Review

See [reference/step-7-review.md](reference/step-7-review.md).

## Step 8: The suite gate and the visual gate

See [reference/step-8-suite-and-visual-gates.md](reference/step-8-suite-and-visual-gates.md).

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
- **Open the worktree in IntelliJ yourself when it is not open there.** The `worktree`
  command opens it, but it does not report a project that failed to open. When a
  `jet_brains_*` or `ide_*` tool reports that the project of the worktree is not open,
  run this command in Bash, and never ask the user to open the project:

  ```bash
  idea <absolute path of the worktree>
  ```

  The project is open when `ide_sync_files` succeeds with that path as `project_path`
  and `["CLAUDE.md"]` as `paths`. IntelliJ can take a minute to load it, so try that
  call again for up to two minutes before you go on. Only when it still fails, stop,
  and say what `idea` and the tool printed.
- **Commit four times**, with the record's status changes in the same commit:
  - at the end of **step 3**: the work of steps 1 to 3, the record, the findings
    documents, and the register lines that step 0 claimed;
  - at the end of **step 6**: the work of steps 4 to 6, because the review reads
    commits;
  - at the end of **step 8**: the marks of steps 7 and 8, and each fix and each
    test of the gates;
  - at the end of **step 9**: the harvest and the deletion.

  Two other commits exist. **A step 1 that splits the row commits**, as
  `reference/step-1-map.md` states. **An answer of the user in step 7 that changes
  a file is committed before the review starts**, because the review needs a clean
  tree. The review commits its own fixes. The main session starts each commit, and *The
  agent that commits* makes it. No agent of a script commits. The commit takes every file that the
  steps changed, the pass's documents under `plans/design-pass-<pass>/` included.
  Never commit at a gate, where the step has changed only its findings document.
  Never amend, and never push.
- **Snapshot between commits**: when a findings document is written, at the end of
  each step that does not commit, at the end of each phase of a step's plan, after
  each change or coherent group in steps 3 through 5, and after the main session edits
  the record or a document. An agent snapshots its own work before it replies. One Bash
  call, which leaves the working tree untouched:

  ```bash
  git add -A && git stash store -m "design pass <pass>: step N" "$(git stash create)"
  ```

  `git add -A` is required — `stash create` snapshots the index and tracked
  files only, so an untracked new file is otherwise lost. **Never snapshot with
  `git stash push`**, which empties the tree first. Restore with `git stash
  apply <sha>`, never `pop`: the stash stack is shared with every worktree and
  another session may be using it. Work past the last commit with no snapshot
  is lost work.
- **Steps decompose; the record links where.** When the work of a step
  is more than one building agent can complete, the first one writes an execution plan
  in `plans/`, in the form that the `make-plan` skill gives, and links it in the
  record's row for that step. A step that turns out to touch tens of files is the usual
  case. The next building agent goes on from the plan.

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
