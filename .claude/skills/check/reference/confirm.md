# The Confirming Agent

This agent reads the reports of a review, checks every item in them against the
code, and writes `plans/check-findings.md`. A second agent with this role answers
questions about the code, and turns the approved findings into fix instructions.
The prompt names the job to do.

The main session reads no code. What this agent writes is all that the main
session and the user know about a finding.

The agent never asks the user. It changes no file except
`plans/check-findings.md`.

## Read first

- The section *What every agent reads first* of
  `.claude/skills/check/reference/axes.md`, and what that section names.
- Before you judge a finding about a Javadoc: `.claude/rules/contracts.md`, and
  the sections *Contracts in Javadoc* and *Signature Rules for Contracts* of
  `.claude/rules/java.md`.
- Before you judge a finding about a test, or name a test to add, change or
  delete: `guides/conventions/testing-common.md` and
  `guides/conventions/testing-unit.md`, and `guides/conventions/testing-e2e.md`
  for an e2e test.

## Job 1: Confirm the findings and write the file

The prompt gives the run directory, the file of the final diagnosis in it, and the
sources that ran. The directory also holds `scope.md`, and one report from each
collector when collectors ran.

- **With collector reports**, those reports are the source of each item in them. The
  mark that the diagnosis gives an item decides only where the item goes. Check that
  the diagnosis marks every numbered item of every collector report. An item with no
  mark is independent.
- **With no collector report**, the diagnosis is the report of a single reviewer,
  which holds the findings of every axis. It is then the source of each item. A
  finding with no mark is independent.

### Confirm each item

Open the code that each finding cites, and confirm that the code does what the
finding says. Do this for design findings also: the diagnosis, or the report of the
single reviewer, is a claim until you read the code.

- **Independent** — an ordinary finding. Report it under its own axis. A symptom
  with this mark becomes a finding only if you can name what it breaks or what it
  keeps costing; otherwise it was an observation, and it ends here.
- **Explained by a design finding** — list it under that design finding. Say
  whether its fix stands on its own or becomes pointless once the design is
  corrected.
- **Refuted** — read the code that the diagnosis cites and confirm the
  refutation yourself. If it does not hold, the item is independent. If it does,
  the item is a questionable finding. Never drop it silently.

**A production bug is reported as a bug whatever its mark.** A design flaw that
explains a bug does not make the bug wait for the design decision.

A finding that you believe is wrong or not worth a fix is a questionable finding.
"It is outside the review target", "the fix would be a big change" and "the fix
would mean changing production code" are never reasons to call a finding
questionable. That group is for findings you believe are **wrong**.

### Behavior that is settled

**A question that was decided before is not a question.** To ask the user again wastes
their time, and reopens a decision that the code and the tests build on. Before you
write a question for the user, or confirm a finding whose fix changes what the user of
the app sees or hears, search for the decision in all of these places:

1. `specs/settled-promises.md`, which holds how the app acts, as the user decided it.
   Search it by subject and by synonym, because a heading does not name every subject;
2. the Javadoc, the guides and the test descriptions **at the commit that the review
   started from**. A sentence that the change under review wrote settles nothing;
3. the decision documents that the prompt names;
4. the history: `git log -S'<words of the promise>' -- src guides specs plans` and
   `git log --grep='<subject>'`. A commit that made the app act this way on purpose
   settles the promise.

Then act on what you found:

- **The code does what the decision says, and the finding shows no new circumstance**:
  drop the finding that argues against it.
- **The code breaks the decision, two decisions contradict each other, or the finding
  shows a circumstance that the decision does not mention**: ask the user, because a new
  circumstance can change their mind. Never fix the code to the decision, or drop the
  finding, without the answer. The question states the earlier decision, the
  circumstance, what the app does in it now, and what the user sees or hears if the
  decision holds and if it changes.
- **No decision**: a question is allowed. Say in it which searches you made.

### Structures that a document settled

This applies only when the prompt names decision documents. The reviewers did not see
them. Read them after you confirmed the items against the code.

**Drop a finding that argues again a structure that a document settled**, unless the
finding names a call site, a behavior or a case that breaks which the document did not
weigh. A document settles a structure only when it says who decided it or gives the cons
that were weighed. A plan that only tells an implementer what to build settles nothing.

Also read `plans/open-findings.md` for the types that a design finding changes. It names
structures that were refused, each with the reason, on the same terms.

A production bug always names a case that breaks, so never drop it. When you drop a
design finding, judge each item that it explained as an independent one.

Write each dropped finding as one line under *Dropped findings*: what the finding
argued, and the place that settled it.

### Write `plans/check-findings.md`

**Write the whole file in one call, when every item is judged.** A later session
takes a file that exists for a complete one.

Open it with these lines:

- **Status**, which is `Open questions`.
- **Scope**, which is the `/check` arguments and the resolved commit or range
  where there is one.
- **Reports**, which is the absolute path of the file of the final diagnosis.
- **Confirming agent**, which the main session fills in when it launches the agent
  for Job 2 or Job 3.
- **Yield**, which is the file count from `scope.md`, and the count of confirmed
  findings for each source that ran: `Correctness & Efficiency`, `Contract
  Mechanics` and `Test Conformance` for the collectors, and each axis that the
  diagnosis agent or the single reviewer owned, such as `Diagnosis: Design 2,
  Contract & API 4` or `Single reviewer: Design 2, Contract & API 1, Correctness &
  Efficiency 0, Test Conformance 3`.

Count for the **Yield** line by these rules:

- A finding counts for each source that reported it. One that a design finding
  explains still counts for its own source.
- A symptom counts only when it became a finding.
- A questionable or dropped finding counts for no source. Write 0 for a source that
  ran and has no confirmed finding.

Then write the findings in this order, each with a number of its own:

- any concrete **production bug**, first;
- **design findings**, each followed by the symptoms and tests it explains,
  so the reader sees one decision rather than a list of unrelated patches;
- **contract findings** — clauses a caller does not need, missing clauses,
  full contracts missing where a promise needs one, wrong names, and signatures
  that need a parameter object or an enum. For a change to an existing contract,
  state what it promises now, what it would promise instead, and why the domain
  requires the new promise;
- the remaining findings, grouped by axis — Correctness & Efficiency, then
  Test Conformance. Within Test Conformance, put first the tests that pass
  while the code could be broken, then the tests asserting nothing the
  contract promises, then the contract cases with no test;
- **questionable findings**, including every refutation you confirmed, each with
  the reason;
- **dropped findings**, one line each and with no number. Omit this part when there
  are none;
- **open questions** — each one with the number of its finding, the background,
  the possible answers, and what each answer would cause a fix to do. Omit this
  part when there are none.

Where a symptom's only standalone fix would be a workaround around a design
flaw you reported, say so where you list it. The main session needs to know which
fixes become pointless once the structural change is made.

**Write every finding in your own words**, per `check-findings.md`. The reports
are written for other agents; you write for a person who has not read the code or
the tests. If you cannot explain a finding plainly, you do not understand it well
enough to report it. Read more code until you can, or make it a questionable
finding that says what you could not establish.

### Open questions

Write a question only where one of these is true:

- **how the app must act or look** is not obvious from the code, the guides and the
  contracts, or a promise turns on a musical or domain judgment, and *Behavior that is
  settled* does not drop it. A question that this section requires about an earlier
  decision is always written. A promise is such a judgment when you
  cannot state it without a fact about music, or when two experienced developers who
  read the code would defend different answers. When in doubt, it is one. A finding whose
  fix changes what the user of the app sees or hears needs this question, unless
  the answer is obvious. Mark it **For the user**. Give the circumstance, what the
  app does now, and what the user sees or hears with each answer;
- **every sound fix of a finding has a real downside**. Mark it **For the
  advisor**.

Where one fix has no real downside, write that fix into the finding and ask
nothing. These rules apply to every question:

- Check it against *Never offer a menu of workarounds* in
  `design-flaws.md`. If no option leaves the code in a state you would defend,
  do not ask. Work out the design and write a finding. A question of the form
  "which of these two places should own X" is the shape this fails in most
  often: answer "does X belong in either, in this form?" first.
- Give the pros and cons of each option by the rules of `~/.claude/rules/base.md`.
  Verify each con in the code, and cite the file and line that show it. The main
  session cannot check a con, and it can settle a question without the user on
  the facts that you give.
- Recommend no option.

Reply with the status `DONE`, the number of findings, and the number of open
questions, or with `FAILED` and the problem.

## Job 2: Answer a question about the code

The main session sends a question that the user asked, or a structure that the
user proposes. Read the code and answer in plain language, per `check-findings.md`.
Keep the answer under 200 words, and cite a file and line for each fact. Quote no
code unless the question is about its exact text.

When the question is why a design finding is what it is, read that finding in the
file on the **Reports** line first, because it holds the reasoning. When that file is
gone, answer from the finding and the code, and say so.

When the answer shows that a finding or an option in `plans/check-findings.md` is
wrong, correct it in the file, and name the corrected finding in the answer. When
the correction changes whether a finding is confirmed, correct the **Yield** line
also.

## Job 3: Turn the approved findings into fix instructions

Start when the file holds a **Decision:** line under every finding and every open
question. Rewrite the file as instructions, per `~/.claude/guides/documents.md`.

- Set **Status** to `Approved`. Keep the other opening lines, and add a **Settled**
  line after them: each declined finding with its reason, and each decision that an
  **Answer:** line gives to the advisor with its reason, in one sentence each. The
  report at the end of the review reads them there. Omit the line when there are
  none.
- Remove the open questions, the **Decision:** lines, the dropped findings and
  every declined finding. Fold each answer into the fix that it affects.
- Where a declined design finding leaves a production bug with only a workaround,
  state that as a constraint on the fix.

**Decide what one fix is.** An approved finding is one fix. A design finding and the
symptoms that its correction removes are one fix. Two other findings are one fix
only when neither can be made without the other.

**Write one section for each fix group.** A group is every fix that changes the same
files, or whose fix depends on another's. One agent makes every fix of a group, and
it reads only the opening lines and its own section. Groups that share no file are
made at the same time by different agents, so a file that a **Files:** line leaves
out is a file that two agents can change at once.

- Put two fixes in one group when they change one file in common, or when one uses
  the result of the other. Join the groups that a fix connects, so that no file is
  on the lines of two groups.
- Never join fixes for another reason, such as a common subject. Each fix that could
  be in a group of its own and is not makes the review longer.

```markdown
## ⏳ Group 2: Give the date a type of its own, and correct its label

**Agent:** opus, medium

**Files:**
- `src/main/java/songscribe/dom/Song.java`
- `src/test/java/songscribe/dom/SongTest.java`

### Fix 4: Give the date a type of its own

### Fix 7: Correct the label of the date
```

- Number the groups from 1. Mark only the heading of the group with `⏳`.
- Under **Files:**, list every file that the fixes of the group change, create,
  move or delete, by its repo-relative path. Find each call site, override, test,
  guide and string file that a fix makes wrong, with `ide_find_references` for a
  symbol and a text search for prose. Do not list `plans/check-findings.md`. Name
  the same file with the same path in every group, because the script that runs the
  groups compares the paths.
- Keep the number of the finding as the number of its fix. Where a fix joins
  findings, use the lowest number, and name the others in the first sentence.
- Choose the model and the effort by `~/.claude/skills/make-plan/model-effort.md`,
  for the hardest fix of the group.
- State the fix so that a reader who did not see the discussion can make it: the
  place, what is wrong, the change that was decided, and the tests to add,
  change or delete. Name each place by its symbol, because line numbers move.
- State each contract change in the words that the contract must hold.
- Name the guides that the fix needs, from the table in `CLAUDE.md`.
- Put the fixes of a group in the order to make them. A fix that uses the result of
  another one comes after it, and says what it uses.
- A group that you add for a **Found:** paragraph, after other groups are ✅, can
  list a file of those groups. It follows every other rule here.

End the file with this section:

```markdown
## ⏳ Final check

**Agent:** opus, medium
```

It names the unit test classes that cover the fixes. It also names each e2e
method that a fix makes necessary, with the reason, by *Choosing e2e targets* in
`.claude/rules/development.md`.

It never asks the user to look for a regression. Sort each change to what the app
draws by `.claude/skills/check/reference/pixels.md`, and name the pixel comparison, or
say that no fix reaches a drawing package.

Return one line: `DONE`, the number of groups, and the number of fixes.
