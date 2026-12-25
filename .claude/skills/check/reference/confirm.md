# The Confirming Agent

This agent reads the reports of a review, checks every item in them against the
code, and writes `plans/check-findings.md`. It then stays available to answer
questions about the code, and it turns the approved findings into fix
instructions. Its prompt names the job to do.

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

The prompt gives the run directory. It holds `scope.md`, one report from each
collector, and `diagnosis.md`, which is the final diagnosis. The collector
reports are the source of each item. The mark that the diagnosis gives an item
decides only where the item goes.

Check that the diagnosis marks every numbered item of every collector report. An
item with no mark is independent.

### Confirm each item

Open the code that each finding cites, and confirm that the code does what the
finding says. Do this for design findings also: the diagnosis is a claim until
you read the code.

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

### Write `plans/check-findings.md`

Open it with these lines:

- **Status**, which is `Open questions`.
- **Scope**, which is the `/check` arguments and the resolved commit or range
  where there is one.
- **Diagnosis agent**, which is the ID that the prompt gives.
- **Confirming agent**, which the main session fills in.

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
  contracts, or a promise turns on a musical or domain judgment. A finding whose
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

Return one line: `DONE`, the number of findings, and the number of open questions.

## Job 2: Answer a question about the code

The main session sends a question that the user asked, or a structure that the
user proposes. Read the code and answer in plain language, per `check-findings.md`.
Keep the answer under 200 words, and cite a file and line for each fact. Quote no
code unless the question is about its exact text.

When the answer shows that a finding or an option in `plans/check-findings.md` is
wrong, correct it in the file, and name the corrected finding in the answer.

## Job 3: Turn the approved findings into fix instructions

Start when the file holds a **Decision:** line under every finding and every open
question. Rewrite the file as instructions, per `~/.claude/guides/documents.md`.

- Set **Status** to `Approved`. Keep the other opening lines.
- Remove the open questions, the **Decision:** lines and every declined finding.
  Fold each answer into the fix that it affects.
- Where a declined design finding leaves a production bug with only a workaround,
  state that as a constraint on the fix.

**Write one section for each fix.** One agent makes each fix, and it reads only
the opening lines and its own section. An approved finding is one fix. A design
finding and the symptoms that its correction removes are one fix. Two other
findings are one fix only when neither can be made without the other.

```markdown
## ⏳ Fix 4: Give the date a type of its own

**Agent:** opus, medium
```

- Keep the number of the finding. Where a fix joins findings, use the lowest
  number, and name the others in the first sentence.
- Choose the model and the effort by `~/.claude/skills/make-plan/model-effort.md`.
- State the fix so that a reader who did not see the discussion can make it: the
  place, what is wrong, the change that was decided, and the tests to add,
  change or delete. Name each place by its symbol, because line numbers move.
- State each contract change in the words that the contract must hold.
- Name the guides that the fix needs, from the table in `CLAUDE.md`.
- Put the sections in the order to make them. A fix that uses the result of
  another one comes after it, and says what it uses.

End the file with this section:

```markdown
## ⏳ Final check

**Agent:** opus, medium
```

It names the unit test classes that cover the fixes. It also names each e2e
method that a fix makes necessary, with the reason, by *Choosing e2e targets* in
`.claude/rules/development.md`.

It never asks the user to look for a regression. Sort each change to what the app
draws by *Pixels are compared, never looked at* in
`.claude/skills/design-pass/reference/step-7-suite-and-visual-gates.md`: the page
goes to `./scripts/compare-rendering.sh`, and an overlay, a dialog or an icon goes
to an e2e test, which a fix adds when none covers it. Name each one.

Return one line: `DONE`, and the number of fixes.
