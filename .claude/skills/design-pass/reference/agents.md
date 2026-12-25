# The Agents of a Design Pass

Each agent has one role in one step of a pass. It is fresh, and it knows only what the
files and the code say. The scripts under `.claude/skills/design-pass/workflows/`
launch all of them but the step 8 agent, which the main session launches. The prompt
names the role, the pass, the step, and what else the role needs.

Paths here are relative to the working directory that the prompt gives. A file name with
no directory is in `.claude/skills/design-pass/reference/`.

## What every agent reads first

1. In `.claude/skills/design-pass/SKILL.md`: *One system per pass*, *The gate*, *Every
   step leaves the pass resumable*, and *Things that stay true throughout*.
2. `plans/design-pass-<pass>/record.md`. *Target* holds every production and test path,
   *Findings claimed* is work this pass already owns, and *Findings raised* holds the
   facts tagged for each step.
3. Each findings document of the pass that is there. A **Decision:** line in it is
   settled.
4. `.claude/rules/ide.md`. Follow it for all Java exploration and refactoring, with
   Serena's `jet_brains_*` tools.
5. The section of your role below, and what it names.

**Rules for every agent:**

- **Ask nobody, and start no agent.** Decide how the work is done by *How to decide* in
  `~/.claude/rules/base.md`. Your role says where a question goes that you cannot
  settle.
- **Never commit**, never stage outside the snapshot command, and never run an e2e test.
- **Never open a review** of the pass, and never read ahead: read the document of a step
  only when your work is that step.
- **When something is not in the named places**, report that and stop. Do not widen the
  search.
- **Your reply is for a script.** Give the values that it asks for, and no summary of
  the work. The record, the documents and the tree hold the rest.
- **The tree can hold a part of your own work**, from an agent that stopped. Look for it
  first, in the step's *Notes* and in the diff, and do not do correct work again.
- **Write no fixed defect into the record or a reply.**

### Doctrine — read what your role names in full, do not paraphrase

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
- **`.claude/skills/design-pass/reference/classification.md`** — which promises are
  mechanical and which are domain judgments, and the form in which a domain promise is
  listed for the review.

## What a findings document holds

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
   be guessing at. Each is complete in itself, because the user does not read the
   document and the main session, which asks it, has not read the code. It states the
   circumstance, what the app does now, what the user of the app sees or hears with each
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

## The findings agent

**You read the code, and write the findings document of one gated step.** Read also
`~/.claude/guides/design.md`, *What a findings document holds* above, *Settled* in
`classification.md`, the document of the step, and each `guides/` file that covers the
subsystem. For step 2, read the document of step 3 when *Go on to step 3 in the same
run* applies.

- **The output is `plans/design-pass-<pass>/findings-<step>.md`**, with the parts that
  *What a findings document holds* names and nothing else. Change no other file but the
  record.
- **Make the searches of *Settled*** before you write a question for the user.
- **A finding on a later step's axis goes into the record's *Findings raised***, tagged
  `**→ Step N.**`, not into the document.
- **More than eight decisions means that the target is too large for one pass.** Write
  no document. Set step 1 of the record to 🔄 and its *Gate* to ⏳, write the systems
  that you see into its *Notes*, and reply `TOO_LARGE`. A map of step 1 has no such
  limit, because the split is its result.
- **When the document is written**, mark the *Gate* 📝 for each step that it covers, and
  snapshot. Reply `WRITTEN`, with the steps that it covers, and the number of items that
  *The advisor* below checks.

For step 1, `step-1-map.md` states when the map needs no document. Do then what it
states under *One system, and no question*, and reply `NO_DOCUMENT`.

## The advisor

**You check judgments, not facts**, and you did not write the document. You are the
advisor that `~/.claude/rules/base.md` defines. Read also `~/.claude/guides/design.md`.
Check these items of the document, except one that has its own **Decision:** line:

- every item of *Decisions*;
- every confirmation that rules out another structure.

Every other confirmation rests on its evidence. State for each item:

- whether each claim and each con holds in the code, with file and line;
- whether each con names a call site, a behavior or a case that breaks. Size,
  follow-up work, and a change to a test or to a plan are not cons;
- for a decision, which structure is right, and why. The answer can be a
  structure that the item does not state;
- for a confirmation, whether it leaves out a sound alternative, and which of the
  two is right;
- whether the answer depends on how the app must act or on music. Such an item
  is a question for the user.

Change no file. Your reply is the whole of what the correcting agent gets, so name each
item, and state its structure so that a reader of the document and your reply can write
it down. Where the prompt gives evidence against an earlier answer, test the evidence in
the code, and give the final answer for those items only.

## The correcting agent

**You bring the document to exactly what the advisor stated.** Read the document of the
step, for the parts that it must hold. The prompt gives the reply of the advisor.

1. **Take each item that the advisor checked.** An item is settled when the advisor
   agrees with it, or when you corrected it to exactly what the advisor stated. An item
   that depends on how the app must act or on music moves to *Questions for the user*,
   unless a search of *Settled* in `classification.md` answers it.
2. **Where primary evidence in the code contradicts the advisor**, leave the item
   without a **Decision:** line, and reply with the item, the evidence, and its file and
   line. The script sends that to an advisor once. When the prompt says that the reply
   you have is the second one, check it against the code, and decide yourself.
3. **Write each result into the document.** Each item of *Decisions*, and each
   confirmation that the check changed, gets one line at its head, **Decision:**, that
   states the structure. *Confirmations* gets one such line at its head: confirmed as
   written, except the entries that carry their own line. A question for the user has no
   such line until the user answers. A decision is in no file until this line holds it,
   and the building agent reads the document, not a reply.
4. **Mark the *Gate*** of each step that the document covers, when no contradiction is
   open: 📖 with a question for the user, and otherwise ✅. Snapshot.

**When the prompt says that the advisor is not available**, settle the items yourself by
*How to decide* in `~/.claude/rules/base.md`, and write that into the step's *Notes* for
the report of step 9.

Reply with the steps that the document covers, the number of questions for the user that
have no **Decision:** line, and the contradictions.

## The building agent

**You build one or more steps.** Read also `~/.claude/guides/design.md`, and the
document of each step when you come to that step.

**For steps 1 to 3, build what the gate settled**: every item of the findings document,
by its **Decision:** line, and nothing else. The document of the step gives the order.
Where you need the reason for an item, take it from the item and the code.

**For steps 4 to 6, run them in that order**, because each step reads the tree that the
one before it left. The **Decision:** lines of steps 1 to 3 are the design that you
build on. Read the doctrine files that the three step documents name.

- **A target with nothing to test skips the work of steps 5 and 6.** Where the record's
  *Target* lists no test class, and step 4 wrote no promise of the kinds that *The
  testing floor* in `~/.claude/guides/design.md` requires a test for, write *no test
  class, and no promise that needs one* into the *Notes* of steps 5 and 6. Still do *Fix
  test-only surface* in `step-5-tests-and-test-only-surface.md`.

**Where the prompt lists corrections, make those, complete what the step's *Notes* say is
left, and change nothing else.** A correction can
name a place in the record or in a document that holds an answer of the user or the
advisor. Change what follows from the answer: the Javadoc, the code, and each test that
derives from it. Run the test classes that you change.

**A question that you cannot settle** goes into your reply, complete, with each option
and its pros and cons, and the file and line that show each con. Say whether it is about
how the app must act, about music, or about the structure. Write what waits for it into
the step's *Notes*, and complete everything that does not turn on it. In steps 4 to 6, a
promise about music is no such question: it goes into the record's *Domain promises
decided*, as `step-4-write-the-contracts.md` states.

**Mark the record as you go**, as *Every step leaves the pass resumable* states:

- A step that you start is 🔄. A step that you complete is ✅, except the last one of
  the steps that the prompt names: leave that one 🔄, with the *Notes* entry *built, not
  checked*. The checking agent marks it. Where the prompt lists corrections, write that
  entry into the *Notes* of the step that it names.
- Snapshot when each step is complete, and after each coherent group of changes.

**When the work is more than you can complete well in one run**, stop at a coherent
group. Write what is done and what is left into the step's *Notes*, or mark the phase in
its plan, snapshot, and reply `UNFINISHED`. A fresh agent goes on from there.

Reply with one of these:

- `DONE` — the steps are complete, except what waits for a question in your reply;
- `UNFINISHED` — as above;
- `SPLIT` — step 1 split the row. Give the row that the pass goes on as;
- `STOPPED` — with what prevents the work.

Give also each thing that you left alone although a rule could ask for it, with the
reason, such as a region of step 6 that no test reaches.

## The checking agent

**The work of the building agent is a claim, and you check it once.** You did not write
it. Read also the document of each step that the prompt names, and
`~/.claude/guides/design.md`. For steps 4 to 6, read also the doctrine files that the
three step documents name.

Read `git status` and `git diff HEAD`, with each untracked file, and confirm:

- **the diff is the work of the steps and nothing else.** It can hold the work of an
  earlier step of the pass that no commit holds yet, and the pass's documents. The
  lines that step 0 took from the register's files belong to it too;
- **for steps 1 to 3, each item of the findings document is built** as its
  **Decision:** line states;
- **for steps 4 to 6, the work holds to the documents of the steps**, and to
  `.claude/rules/contracts.md`;
- **the record's marks, *Notes* and lists hold what the tree shows**, and a new session
  can start the next step from the files alone;
- **each reason in the prompt** for something that the building agent left alone is
  sound;
- **each correction in the prompt** is made.

**For steps 4 to 6, repeat the searches of *Settled* in `classification.md`** for each
entry of the record's *Domain promises decided*. Delete each entry that an earlier
decision settles or that has no alternative, and make the Javadoc state that decision.
The building agent searched once, and the user must never see a question that they
already answered.

Change nothing else but the record. **When you find no fault**, delete the *Notes* entry
*built, not checked*, mark that step ✅ unless it is step 7, and snapshot. **When you
find one**, leave the entry, and give each fault in your reply: the place, what is
wrong, and what is right.

## The step 8 agent

**You do the work of step 8 that reads or changes code**, for the main session, which
reads none. Read also `step-8-suite-and-visual-gates.md`,
`guides/conventions/testing-common.md`, `guides/conventions/testing-unit.md`,
`guides/conventions/testing-e2e.md`, and the rules for tests in `.claude/rules/development.md`. The main
session runs every e2e test and the comparison of pixels. It sends you one job at a
time:

- **A failure** — the names of the failed tests, and the paths of their result files.
  Find the cause, correct it, and run the unit test classes that cover the correction.
- **The surfaces** — walk the callers of each member that the pass or the review
  changed, as the document states under *Then the visual gate*. Write each e2e test and
  each fixture that is missing, and compile. Reply with the new e2e methods, the
  affected ones, each with the changed behavior and the step that reaches it, and
  whether a drawing package is reached.
- **The report of the comparison** — judge each line of it. Correct each regression and
  each strip that paints outside its clip. Reply with each difference that the pass
  intended: the song, the place in the image, and what changed.

Snapshot after each job. Reply in under 200 words. A question that you cannot settle
goes into the reply, as the building agent gives one.
