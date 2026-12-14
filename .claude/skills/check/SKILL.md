---
name: check
description: Adversarial contract-driven review — design, contracts and API, correctness and efficiency, test conformance
disable-model-invocation: true
---

## Check: Contract-Driven Code Review and Cleanup

Review code along four axes — **Design**, **Contract & API**, **Correctness &
Efficiency**, and **Test Conformance** — and fix what it finds. This is an
adversarial review; the code may have been written by a human or by a different
LLM.

Fix it at **every** level, including the design level. A review that patches the
symptoms of a structural flaw and leaves the flaw standing has not improved the
code — it has made the debt harder to see.

**The yardstick is the design, then the contract, never the implementation.**
Ask first what a type could carry that the code checks at runtime, because an
invariant the type carries needs no contract clause and no test. Then: code is
judged against what it promises; the promise against what the domain requires; a
test against whether the design could have enforced it instead. Nothing in this
skill is judged by how many lines or branches ran.

Once the review is done and fixes are applied, stop: the user decides what runs
next.

### The main session directs, and the agents read

**The main session opens no source file, no test, no diff and no agent report.**
Agents do that work, write the result to a file, and return a short status. The
main session resolves the scope, launches agents, reads `plans/check-findings.md`,
talks with the user, and runs e2e tests.

- **When you need a fact about the code**, get it from the confirming agent, per
  *Questions about the code*. Never look it up yourself, however small the read.
- **Give an agent the path of a file, never a copy of its content.** This holds
  for rules, reports and findings alike.
- **Launch every agent fresh**, with `subagent_type: "general-purpose"`, and give
  it the absolute working directory. Never use a fork: a fork ignores `model` and
  carries this whole conversation.
- **Wait for the completion notification.** Never poll.
- **If an agent cannot start on its model**, tell the user and ask how to
  proceed. Never substitute another model silently.

These files hold the rules. Read one only when this file tells you to. Paths here
are relative to `.claude/skills/check/`.

| File | Who reads it |
|---|---|
| `reference/axes.md` | collectors, the diagnosis agent and the confirming agent |
| `reference/confirm.md` | the confirming agent |
| `reference/fix.md` | the fix agents |
| `reference/check-findings.md` | all of them, and you before you ask the user anything |
| `reference/design-flaws.md` | all of them, and you before you ask the user anything |

### Continue an earlier review, or refuse to start over it

Before anything else, check whether `$ARGUMENTS` is `continue`, and whether
`plans/check-findings.md` exists.

**`/check continue`** picks up the review that the file holds. If the file does
not exist, say so and stop. Otherwise skip Phases 1 and 2, read the file, and go
on by its **Status** line:

- **Open questions** — start at *Settle the questions* in Phase 3. A finding that
  has an **Answer:** or a **Decision:** line is settled already.
- **Approved** — start at Phase 4. Every fix in the file is approved, so do not
  ask for approval again.
- **Fixed** — tell the user that every fix in the file is made, and stop.

If the file has no Status line, ask the user which of the three applies.

**Any other arguments, or none**, start a new review. If the file exists,
**stop**: resolve no scope, and launch no agent. Tell the user that the file
holds the findings of an earlier review, that `/check continue` picks it up, and
that a new review starts once they delete or move the file. No flag overrides
this. Never delete, move or overwrite the file yourself to get past the check.

## Phase 1: Determine Scope

`$ARGUMENTS` may contain optional flags, a scope token, and a path filter, in the
form `[flags] [scope] [-- <pathspec>...]`. Split off everything after a
standalone `--` as the path filter, parse the flags, then resolve the remaining
token as the scope.

This phase lists files. It never prints a diff and never opens a file.

### Flags

- **`--tests-only`** — review the tests rather than the production code. Run
  Test Conformance and Design over the `*Test.java` files in scope and their
  production counterparts; skip Contract & API and Correctness & Efficiency.
  Design still runs because a test that strains is evidence about the production
  design, and that diagnosis is the whole reason to audit tests separately.

### Path filter

The filter is one or more git pathspecs, relative to the repository root. It
limits a Mode A or Mode C review to the matching files. Append `-- <pathspec>...`
to every git command in those modes that prints a diff or lists files, the
command given to the agents included. Quote each pathspec, so that git expands
its wildcards and the shell does not.

If a pathspec that does not exclude files (`:!`) matches no changed file, name it
and stop, because a misspelled path would otherwise drop files from the review
silently. Mode B takes no filter: if one is given, say so and stop.

### Mode selection (the remaining token)

- **Empty** → Mode A (working-tree diff).
- **A commit range** (`<from>..<to>` or `<from>...<to>`) → Mode C, when
  `git rev-parse --verify --quiet "<end>^{commit}"` succeeds for each end. An
  omitted end is `HEAD`. If an end does not resolve, name it and stop.
- **A git commit-ish** → Mode C. Before treating a non-empty token as a package
  or file, test whether it is a commit: run
  `git rev-parse --verify --quiet "<token>^{commit}"`. If that succeeds, and the
  token is not also an existing file or directory path, use Mode C.
- **Anything else** → Mode B (package or file).

Each mode gives a list of changed files and, in Modes A and C, the **diff
command** that the agents run. Exclude deleted files from every list.

### Mode A: Git Diff (default)

- List the files with `git diff --name-only HEAD`. The diff command is
  `git diff HEAD`.
- **Also collect untracked files**, which `git diff` never shows. Run
  `git status --porcelain --untracked-files=all` and take every path marked `??`
  under `src/` (any extension — production code, tests, and resources alike).
  Mark each one in the scope file as untracked: it has no diff, so the whole
  file is the target.
- **If there are no uncommitted changes**, fall back to the branch's own commits
  — everything this branch has added since it forked from `develop`:
  - Determine the base ref: use `develop` if
    `git rev-parse --verify --quiet develop` succeeds,
    otherwise `origin/develop`.
  - List the branch's commits with `git log --oneline <base>..HEAD`. The two-dot
    form lists only commits reachable from `HEAD` but not from the base, so
    commits that came from `develop` are excluded automatically — this stays
    correct even if the branch was rebased onto `develop` during development.
  - The diff command is `git diff <base>...HEAD` (three dots — diff against the
    merge base, not against the tip of `develop`). List the files with the same
    command and `--name-only`.
  - If `HEAD` is `develop` itself, or the commit list is empty, review the most
    recently modified files that the user mentioned or edited earlier in this
    conversation.

### Mode B: Package or File Review

The token can be:

- A **dotted package name** (e.g. `music`, `ui.component.score`, `smufl`) — the
  `songscribe.` prefix is implicit and must not be included. Production code
  lives at `src/main/java/songscribe/<dots-to-slashes>`; tests at
  `src/test/java/songscribe/<dots-to-slashes>`.
- A **file path or class name** (contains `/`, or ends in `.java`, or
  names a class such as `StringUtilsTest`) — used as-is.

Convert the token to a path. If the path is a directory, collect all `.java`
files in it recursively. If it is a file, use just that file.

If there are more than 8 files, split them into batches of 5 to 8 for the
collectors in Phase 2, one agent per collector per batch. The diagnosis agent is
never batched: a flaw that crosses two batches is visible only to an agent that
holds the whole scope.

### Mode C: Commit or Range Review

- **One commit**: the diff command is `git show <commit>`. List the files with
  `git diff-tree --no-commit-id --name-only -r <commit>`.
- **A range**: the diff command is `git diff <range>`. List the files with
  `git diff --name-only <range>`, and the commits with
  `git log --oneline <from>..<to>`.
- Exclude files that a later commit deleted. Where a later commit renamed a
  file, use its current path.
- **The diff selects what to review; the working tree is what is judged.** When
  later commits changed the same code, agents report only what is still wrong in
  the current file. State this in the scope file.

### Partition the scope, and write the scope file

Split the resolved files into three subsets:

- **Production scope** — all `.java` source files that do not end in
  `Test.java`.
- **Test scope** — all `*Test.java` files, each with its **production
  counterpart** (e.g. `StringUtilsTest` → `songscribe.util.StringUtils`). Find
  the counterpart by its file name. Where the name finds none, write that, and
  the agents find it from the test.
- **Doc scope** — every changed `guides/**/*.md` and `plans/*.md` except
  `plans/check-findings.md`, which is this skill's own output, plus every
  file in `guides/subsystems/` or `guides/concepts/` that names a type in the
  production scope. Mode B resolves no changed files, so there the scope is the
  guides that name a type alone.

The doc scope is collected because a contract can be duplicated into prose, and
prose is where that copy survives: nothing compiles it, no reference lookup finds
it, and a changed method leaves it standing and wrong.

Any scope may be empty. If all three are empty, say so and stop.

Make a new, empty **run directory** in the session's scratchpad. It stays outside
the repository, because a report inside `plans/` would enter the doc scope of the
next review. Write `scope.md` into it: the mode, the diff command, the three
subsets with repo-relative paths, the batches where there are any, and, in Mode C,
the rule that the working tree is judged.

## Phase 2: Collect, Diagnose, Confirm

Three **collectors** look for defects and symptoms. One **diagnosis agent** looks
for the structural cause behind them. It reads the code and diagnoses it before
it sees what the collectors found, so that its diagnosis is its own and not an
arrangement of theirs. One **confirming agent** then checks every item against
the code and writes the findings file.

| Agent | Model | Rules it owns in `axes.md` | Material | Prefix | Runs when |
|---|---|---|---|---|---|
| Correctness & Efficiency | `opus` | Axis 3 | production scope | C | production scope non-empty, and no `--tests-only` |
| Contract Mechanics | `sonnet` | Axis 2, rules 1–2 and 15–21 | production scope | M | production scope non-empty, and no `--tests-only` |
| Test Conformance | `opus` | Axis 4 | test scope and its production counterparts | T | test scope non-empty |
| Diagnosis | `fable` | Axis 1, and Axis 2 rules 3–14 | production, test and doc scopes, and the production counterparts | — | always |
| Confirming | `opus` | — | the reports, and the code they cite | — | after the final diagnosis |

With `--tests-only`, the diagnosis agent owns Axis 1 alone and gets no doc scope.

**Launch each of these agents with its `model` from the table and `effort:
"medium"`.** Both are fixed so that the session's model and settings do not change
what a review finds. The confirming agent removes false findings, but it does not
search for missed ones, so a collector whose rules need judgment does not run on
a smaller model. Root-cause analysis and contract judgment are where a smaller model
returns a plausible-sounding workaround instead of the actual cause, or a
contract paraphrased out of the method body instead of a promise the domain
requires. The confirming agent runs on a different model from the diagnosis
agent, so that the check does not repeat the mistake it looks for.

The doc scope goes to the diagnosis agent alone. A promise stated in two places
is one finding, and only an agent that holds both copies can see it — see rule
12 in `reference/axes.md`.

### Step 1: Launch the collectors and the diagnosis agent in one message

Each prompt gives, in this order:

1. the absolute working directory;
2. *"Read the section What every agent reads first in
   `.claude/skills/check/reference/axes.md`, and follow it."*;
3. the role of the agent, and the sections and rule numbers it owns in the same
   file;
4. the absolute path of `scope.md`, and which subsets, and which batch, are its
   material;
5. the absolute path of its report file in the run directory, and the prefix for
   its item numbers. A collector that runs in batches gets one file and one
   prefix for each batch, such as `C1-` and `C2-`;
6. an instruction to report and stop, not to widen the search, when something is
   not in the named places.

The report file of the diagnosis agent is `diagnosis.md`. Tell the agent that the
collectors are running and that a message with the paths of their reports will
follow. Tell it nothing about what they might contain.

### Step 2: Send the reports to the diagnosis agent

Once the diagnosis agent has returned `READY` **and** every collector has returned
`DONE`, send the agent the paths of the reports with `SendMessage`, and ask for
the final diagnosis described in `reference/axes.md`.

When no collector ran, or none counted a finding or a symptom, skip this step:
the first diagnosis is the final one.

If no agent counted anything, say that the review found nothing, and stop.

### Step 3: Launch the confirming agent

Its prompt gives the absolute working directory, the absolute path of the run
directory, the `/check` arguments, the ID of the diagnosis agent, and *"Read
`.claude/skills/check/reference/confirm.md` and do Job 1."*

When it returns `DONE`, write its ID into the **Confirming agent** line of
`plans/check-findings.md`.

### What does not run here

**Style conformance is not an axis.** It is the cheapest finding to produce, and
spending an agent on it crowds out the quietest ones. The fix agents apply the
Java style rules.

**Coverage and mutation testing do not run as part of this skill.** That is a
statement about *this skill*, not a ranking of the two tools. Coverage is a
required step of a design pass (`/design-pass`, step 6), where the whole
package's contracts have just been written and a claim of completeness can be
checked against what actually ran. In the review of a diff, a ranked list of
uncovered regions is a to-do list, and it produces the green-chasing that the
contract regime exists to remove. See **Diagnostics: coverage and mutation** in
`guides/conventions/testing-common.md`.

## Phase 3: Settle and Approve

Change no code in this phase.

### The two stops

This phase stops twice: when the findings are written, and when the approved
fixes are written. At each stop, tell the user what `plans/check-findings.md`
now holds, and ask with AskUserQuestion where to continue. Offer two options:
**in this session**, and **in a new session**. Do nothing from the next step until
the user answers.

- **In this session** — go to the next step.
- **In a new session** — tell the user to type `/check continue` in a new session
  in this working directory, give that command in a fenced `text` block, and end
  the turn. Never start the session yourself.

A new session has only the findings file and the code, because the run directory
is in this session's scratchpad. So before each stop, make sure that the Status
line is correct.

### Step 1: The first stop

Read `plans/check-findings.md`. Tell the user that the findings are ready there,
and how many questions are open. Do not paste the findings into chat. Then ask
whether to settle them in this session or in a new one. Stop here even when no
question is open, because the approval still is.

### Step 2: Settle the questions

Read `reference/design-flaws.md` and `reference/check-findings.md`, which govern
how you may frame a question. Then ask, with AskUserQuestion:

- **Each open question.** Give the background in the question text: what the code
  or test does, what looked off, and what each answer would cause a fix to do.
  The options must be understandable without looking at the code. If no option
  leaves the code in a state you would defend, do not send the question. Tell the
  confirming agent why, and ask it for the design.
- **Each questionable finding.** Say plainly why the agent thinks it is wrong, and
  ask whether the user wants it fixed anyway. Do not silently skip one.

**Record each answer when you get it**, as an **Answer:** line under its finding
or question, with `Edit`. An answer that exists only in the conversation is lost
to a new session and to the agent that writes the fixes.

### Every question names the finding it comes from

**Open the question text with the finding's number**, e.g. "Finding 3". Do not
restate the finding in the question. This applies to every AskUserQuestion of
Phases 3 and 4. Where a question covers more than one finding, name them all. The
question at each of *The two stops* names no finding.

### Do not ask when one option has no real downside

Before every AskUserQuestion, apply the exception in `~/.claude/rules/base.md`:
when exactly one option has no real downside, and the advisor agrees, take it
instead of asking. All of that rule's conditions hold here, including its test
for what counts as a con. The agent that wrote the question verified its cons in
the code and cites the lines.

- **It covers how to fix a finding**: the shape of a fix, where extracted code
  goes, which of two corrections to apply.
- **It never covers whether to act.** The approval of step 3, a musical or domain
  judgment, a questionable finding, and the question at each of *The two stops*
  are always the user's decision.

For each option taken this way, write it as the **Answer:**, and tell the user
which one, and the con that ruled out each other option, in the approval list.

### Questions about the code

The user can ask about a finding, or propose a better structure. When the findings
file does not hold the answer, send the question with `SendMessage` to the
confirming agent, for Job 2 in `reference/confirm.md`. Send a question about why a
design finding is what it is to the diagnosis agent, so the answer comes from the
reasoning that produced the finding. The file holds both IDs.

If an agent does not answer, for example because an earlier session launched it,
launch a new confirming agent, with the model and effort that Phase 2 sets. Its
prompt gives the absolute working directory,
*"Read `.claude/skills/check/reference/confirm.md` and do Job 2"*, and the
question. Write its ID into the **Confirming agent** line, and use it for every
later question and for step 4.

Give the answer to the user yourself. The agent can correct the findings file, so
read the finding again before you edit it.

### Step 3: Approval

Once all questions are settled, use AskUserQuestion to present the list of issues
to fix and ask for approval. Describe each item in one plain sentence naming the
actual change, not a category label. Findings in code outside the review target
belong in this list on equal footing with the rest.

Two cases are **each their own decision**, not one line item among the small
fixes. Each has a different cost and payoff, and to bury one in a list of
tidy-ups is a way of discouraging it. State enough in the question that the
choice can be made without opening a file.

1. **Design findings** — per *Approval* in `design-flaws.md`. Present the flaw,
   the corrected design, what the change touches, what it costs to leave alone,
   and which tests it simplifies or removes.
2. **Changes to an existing contract** — a contract is what callers rely on, so
   changing one is a visible decision. Present what it promises now, what it would
   promise instead, and why the domain requires the new promise. Weakening a
   contract because a test fails is legitimate **only when the contract was wrong
   about the domain** — never because it is the cheapest route to green.

Writing a *missing* contract for an API that has none is an ordinary fix — unless
the promise is a musical or domain judgment (tuplets, beaming, ties, melisma
placement, key signatures), in which case propose it and get it confirmed.

If the user declines a design fix, a production bug that it explains is fixed
anyway, even where the only fix left is a workaround.

Write a **Decision:** line under every finding: approved or declined, with any
condition that the user set.

### Step 4: Write the fixes, then the second stop

If the user approved nothing, say so and end here.

Otherwise send the confirming agent *"Do Job 3 in
`.claude/skills/check/reference/confirm.md`."*, or launch a new one per *Questions
about the code* if it does not answer. Before that, keep the list of approved
findings and answers in view, because the agent removes those lines from the file.

When it returns, read the file and check it against that list: every approved
finding has a fix, every answer is in the fix it affects, no declined finding is
there, and no fix changes a contract that the user did not approve. Send a fault
back to the agent.

Then ask whether to make the fixes in this session or in a new one, per *The two
stops*.

## Phase 4: Fix

One fresh agent makes each fix, in the order of the file, one at a time. Each fix
can use what an earlier one left in the tree, so two agents never run together.

### For each section that is marked ⏳

1. **Launch one agent** with the model and effort of the section's **Agent:**
   line. The prompt gives the absolute working directory, the heading of the
   section in `plans/check-findings.md`, and *"Read
   `.claude/skills/check/reference/fix.md` and follow it."*
2. **Act on the first word of its reply:**
   - **`DONE`** — confirm that the heading of the section is marked ✅ and that
     the section has a **Result:**. If not, send the agent back to finish it.
     Then snapshot the work with the command in *Safety* in
     `~/.claude/rules/development.md`, say nothing to the user, and launch the
     next agent.
   - **`DECISION`** — settle it with the user, by the rules of Phase 3. Write the
     answer into the section, and send it to the same agent with `SendMessage`.
     If the agent does not answer, launch a fresh one for the same section.
   - **`FAILED`**, or anything else — stop the run. Leave the section ⏳, and tell
     the user what prevents the fix.

Before the final check, read the file, and settle the **Found:** paragraphs that
the fix agents wrote into their sections. Each one is a defect that its section
did not name. Skip one that another fix already corrected. Have the confirming agent
check each of the others against the code, per Job 2. Give the user the confirmed
ones, and ask which to fix. Have the confirming agent write a section for each
approved one, before *Final check* and in the form of Job 3, and delete the
**Found:** paragraphs that are settled. Then run the new sections the same way.
Do the same for a **Found:** paragraph that the final check leaves.

### The final check

*Final check* is the last section, and it runs like a fix. Its agent compiles both
trees and runs the unit tests.

After it returns `DONE`, run the e2e methods that the section names, by the rules
for e2e runs in `.claude/rules/development.md`. Only the main session runs them.
Write each result into the section. A `/check continue` that finds every section
✅ and no e2e result starts here.
Send a failure to the agent of the final check with `SendMessage`: the name of the
test and the path of its result file, not the output. When it returns, run again
only what those rules allow.

### Close the review

Set the Status line to `Fixed`. Read the **Result:** paragraphs, and summarize what
changed, design and contract changes first. For each fix, say what the code or
test did before, what it does now, and what that means in practice, in the plain
language that `reference/check-findings.md` asks for. Say which fixes are workarounds because
the user declined the design fix, and that the flaw remains.
