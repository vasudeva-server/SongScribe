---
name: check
description: Adversarial contract-driven review — design, contracts and API, correctness and efficiency, test conformance. It fixes what it finds and commits. Use only when the user asks for /check.
model: opus
effort: medium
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

Once the review is done and fixes are applied, commit the work, per *Close the
review*, and stop: the user decides what runs next.

### The main session directs, and the agents read

**The main session opens no source file, no test, no diff and no agent report.**
Agents do that work, write the result to a file, and return a short status. The
main session resolves the scope, runs the workflows, reads `plans/check-findings.md`,
talks with the user, and runs e2e tests.

**The review and the fixes run in two workflows.** These instructions are the user's
request to run them: call the `Workflow` tool, and do not ask first.

| Script | Does | Called in |
|---|---|---|
| `workflows/review.js` | collects, diagnoses and confirms, and writes `plans/check-findings.md` | Phase 2 |
| `workflows/fix.js` | makes the fixes, then checks them and runs the unit tests | Phase 4 |

- **Pass the absolute path of the script as `scriptPath`**, in the working tree of
  the review, and `args` as a JSON object, never as a string. Load a deferred tool
  with `ToolSearch`. Where the session has no `Workflow` tool, say so and stop.
- **A script asks nobody.** It returns what the user, the advisor or you must settle,
  and you run it again with the answer in `plans/check-findings.md`.
- **Wait for the completion notification.** Never poll.
- **When an agent of a script ended with no reply, or the script threw**, call the
  script once more in this session, with the same `scriptPath` and `args` and with
  `resumeFromRunId`, which keeps the agents that finished. When that fails too, or
  when an agent itself reports a problem, tell the user which agent failed and why,
  and stop. Never substitute another model.

**Three agents start outside a workflow**, with the `Agent` tool: the advisor, the
confirming agent of Phase 3, and the agent that commits.

- **When you need a fact about the code**, get it from the confirming agent, per
  *Questions about the code*. Never look it up yourself, however small the read.
- **Give an agent the path of a file, never a copy of its content.** This holds
  for rules, reports and findings alike.
- **Launch each one fresh**, with `subagent_type: "general-purpose"`, and give
  it the absolute working directory. Never use a fork: a fork ignores `model` and
  carries this whole conversation.
- **If the advisor cannot start**, decide as *The advisor* in
  `~/.claude/rules/base.md` states. If another one cannot start on its model, tell the
  user and stop.
- **The agent that commits** has `model: "sonnet"` and `effort: "low"`. Its prompt
  gives the absolute working directory and *"Invoke the `commit` skill with the
  argument …, and return the commit hash, or what prevented the commit."* The
  `commit` skill prints the whole diff, so never invoke it in this session.

These files hold the rules. Read one only when this file tells you to. Paths here
are relative to `.claude/skills/check/`.

| File | Who reads it |
|---|---|
| `reference/axes.md` | the collectors, the diagnosis agent, the single reviewer and the confirming agent |
| `reference/confirm.md` | the confirming agent |
| `reference/fix.md` | the fix agents |
| `reference/check-findings.md` | all of them, and you before Phase 3 |
| `reference/design-flaws.md` | all of them, the advisor, and you before Phase 3 |
| `reference/pixels.md` | the confirming agent, the agent of the final check, and you before a comparison |

### Continue an earlier review, or refuse to start over it

Before anything else, check whether `$ARGUMENTS` is `continue`, and whether
`plans/check-findings.md` exists.

**`/check continue`** picks up the review that the file holds. If the file does
not exist, say so and stop. Otherwise skip Phases 1 and 2, read the file, and go
on by its **Status** line.

- **Open questions** — start at Step 1 of Phase 3. A finding that has an
  **Answer:** or a **Decision:** line is settled already.
- **Approved** — start at Phase 4. Every fix in the file is settled.
- **Fixed** — tell the user that every fix in the file is made, and stop.

If the file has no Status line, take the status from its sections: `Open
questions` when no heading is marked ⏳ or ✅, `Fixed` when every one is marked ✅,
and `Approved` otherwise. Write the line.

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

- **Empty** → Mode A (everything that no review covered).
- **A commit range** (`<from>..<to>` or `<from>...<to>`) → Mode C, when
  `git rev-parse --verify --quiet "<end>^{commit}"` succeeds for each end. An
  omitted end is `HEAD`. If an end does not resolve, name it and stop.
- **A git commit-ish** → Mode C. Before treating a non-empty token as a package
  or file, test whether it is a commit: run
  `git rev-parse --verify --quiet "<token>^{commit}"`. If that succeeds, and the
  token is not also an existing file or directory path, use Mode C.
- **Anything else** → Mode B (package or file).

Each mode gives a list of changed files and, in Modes A and C, the **diff
commands** that the agents run. Exclude deleted files from every list.

### Mode A: Git Diff (default)

`plans/reviewed-commits` records each commit that a review covered, in a form that
survives a rebase. Only `scripts/reviewed-commits.sh` reads and writes it, and the header
of the script states its format.

- Run `.claude/skills/check/scripts/reviewed-commits.sh unreviewed`, with the path filter
  after `--` where there is one. It prints each commit that no review covered, and the
  diff commands for them and for the uncommitted changes of tracked files. There are
  several commands when a reviewed commit stands between two that are not. List the files
  with each command and `--name-only`, which goes before the `--`.
- **The working tree is what is judged**, as in Mode C.
- **Also collect untracked files**, which `git diff` never shows. Run
  `git status --porcelain --untracked-files=all` and take every path marked `??`
  under `src/` (any extension — production code, tests, and resources alike).
  Mark each one in the scope file as untracked: it has no diff, so the whole
  file is the target.
- **When the script prints nothing and there is no untracked file**, a review covered
  everything. Say so, say that a range reviews a commit again, and stop.
- **When the script fails**, tell the user what it printed, and stop.

### Mode B: Package or File Review

The token can be:

- A **dotted package name** (e.g. `music`, `ui.component.score`, `smufl`) — the
  `songscribe.` prefix is implicit and must not be included. Production code
  lives at `src/main/java/songscribe/<dots-to-slashes>`; tests at
  `src/test/java/songscribe/<dots-to-slashes>`.
- A **file path or class name** (contains `/`, or ends in `.java`, or
  names a class such as `SongTitleTest`) — used as-is.

Convert the token to a path. If the path is a directory, collect all `.java`
files in it recursively. If it is a file, use just that file.

If the production scope or the test scope has more than 8 files, split it into two
equal batches for the collectors in Phase 2, one agent per collector per batch. Two is
the most that keeps the workflow under ten agents. The diagnosis agent is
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
  counterpart** (e.g. `SongTitleTest` → `songscribe.dom.SongTitle`). Find
  the counterpart by its file name. Where the name finds none, write that, and
  the agents find it from the test.
- **Doc scope** — every changed `guides/**/*.md`, plus every file in
  `guides/subsystems/` or `guides/concepts/` that names a type in the production
  scope. Mode B resolves no changed files, so there the scope is the guides that
  name a type alone.

The doc scope is collected because a contract can be duplicated into prose, and
prose is where that copy survives: nothing compiles it, no reference lookup finds
it, and a changed method leaves it standing and wrong.

Any scope may be empty. If all three are empty, say so, do *Record the reviewed commits*
for the commits of Mode A, which hold nothing that a review judges, and stop.

**The file count** is the number of files in the production scope and the test
scope together. A production counterpart that is in neither is not counted. The
count decides the form of Phase 2.

**The reviewers get no path of a plan**, so that their diagnosis is their own and not
the belief of whoever wrote the code. Put no file of `plans/` in a scope. In Mode C, add
the pathspec `':!plans'` to the diff command: after the path filter where there is one,
and otherwise as `-- . ':!plans'`. The commands of Mode A have it already.

**Collect the decision documents for the confirming agent instead**: each changed file
under `plans/` that still exists, and each plan that the user names as the one that the
code was built from. Leave out `plans/check-findings.md` and
`plans/reviewed-commits`, which are this skill's own output, and `plans/open-findings.md`. In Mode B, only a plan that
the user names is one.

**Write into `scope.md` what the review covers**, for *Record the reviewed commits*:

- **Reviewed commits**, in Modes A and C: the full hash of each commit that the script
  printed, or that `git rev-list <range>` prints, or of the one commit. Write `none` with a
  path filter or with `--tests-only`, because the review then reads a part of each commit,
  and in Mode B.
- **Uncommitted changes**: `none` when the tree has none outside `plans/`, `reviewed` in
  Mode A with no path filter and no `--tests-only`, and otherwise `not reviewed`.

Make a new, empty **run directory** in the session's scratchpad. It stays outside
the repository, because a report inside `plans/` would enter the doc scope of the
next review. Write `scope.md` into it: the mode, each diff command,
the three subsets with repo-relative paths, the batches where there are any, the two
lines about what the review covers, and, in Modes A and C, the rule that the working tree is judged. Do not name a decision document
in it.

## Phase 2: Collect, Diagnose, Confirm

**The file count decides who reviews.** `workflows/review.js` takes the count and
launches the agents.

- **Above 8 files**, three **collectors** look for defects and symptoms, and one
  **diagnosis agent** looks for the structural cause behind them. It reads the
  code and diagnoses it before it sees what the collectors found, so that its
  diagnosis is its own and not an arrangement of theirs.
- **At 8 files or fewer**, one **single reviewer** owns every rule of the four
  axes and holds the whole scope. No collector and no diagnosis agent runs.

In both forms, one **confirming agent** then checks every item against the code
and writes the findings file.

| Agent | Model | Rules it owns in `axes.md` | Material | Prefix | Runs when |
|---|---|---|---|---|---|
| Correctness & Efficiency | `opus` | Axis 3 | production scope | C | above 8 files, production scope non-empty, and no `--tests-only` |
| Contract Mechanics | `sonnet` | Axis 2, rules 1–2 and 15–21 | production scope | M | above 8 files, production scope non-empty, and no `--tests-only` |
| Test Conformance | `opus` | Axis 4 | test scope and its production counterparts | T | above 8 files, and test scope non-empty |
| Diagnosis | `fable` | Axis 1, and Axis 2 rules 3–14 | production, test and doc scopes, and the production counterparts | — | above 8 files |
| Single reviewer | `fable` | Axes 1 to 4 | production, test and doc scopes, and the production counterparts | — | 8 files or fewer |
| Confirming | `opus` | — | the reports, and the code they cite | — | after the final diagnosis, or the report of the single reviewer |

With `--tests-only`, the diagnosis agent owns Axis 1 alone, the single reviewer
owns Axes 1 and 4 alone, and neither gets a doc scope.

**The constants of the script are what runs.** The table shows them, so a change to
one is a change to both.

**Each of these agents runs with its `model` from the table and the effort
`medium`.** Both are fixed so that the session's model and settings do not change
what a review finds. The confirming agent removes false findings, but it does not
search for missed ones, so a collector whose rules need judgment does not run on
a smaller model. Root-cause analysis and contract judgment are where a smaller model
returns a plausible-sounding workaround instead of the actual cause, or a
contract paraphrased out of the method body instead of a promise the domain
requires. The confirming agent runs on a different model from the diagnosis
agent and the single reviewer, so that the check does not repeat the mistake it
looks for.

The doc scope goes to the diagnosis agent or the single reviewer, never to a
collector. A promise stated in two places is one finding, and only an agent that
holds both copies can see it — see rule 12 in `reference/axes.md`.

**The diagnosis agent is one reader in two runs.** The first run writes
`first-diagnosis.md` while the collectors work. The second run, on the same model,
reads that file and the code it cites before it opens a report, and writes the final
`diagnosis.md`. The file takes the place of a message to an agent that waits, because
a script cannot send one. When no collector counted a finding or a symptom, the first
diagnosis is the final one.

### Run the review

Call `Workflow` with the absolute path of `workflows/review.js` and these `args`:

| Key | Value |
|---|---|
| `root` | the absolute path of the working tree |
| `runDirectory` | the absolute path of the run directory |
| `checkArguments` | the `/check` arguments |
| `fileCount` | the file count |
| `hasProduction`, `hasTests` | whether that scope holds a file |
| `productionBatches`, `testBatches` | 2 where `scope.md` splits that scope, and otherwise 1 |
| `testsOnly` | whether the flag is given |
| `decisionDocuments` | the absolute path of each decision document, for *Structures that a document settled* in `confirm.md`, or an empty list |

It returns a `status`, and the number of `findings` and of open `questions`:

- **`DONE` with 0 findings** — the review found nothing. No confirming agent ran, or
  it left none, and `plans/check-findings.md` can be missing. Go to *Close the
  review*.
- **`DONE` with findings** — go to Phase 3.
- **`FAILED`** — *The main session directs, and the agents read* states what to do.

### What does not run here

**Style conformance is not an axis.** It is the cheapest finding to produce, and
spending an agent on it crowds out the quietest ones. The fix agents apply the
Java style rules.

**Coverage and mutation testing do not run as part of this skill.** That is a
statement about *this skill*, not a ranking of the two tools. Coverage fits work
that has just written the contracts of a whole package, where a claim of
completeness can be checked against what actually ran. In a review, a ranked list of
uncovered regions is a to-do list, and it produces the green-chasing that the
contract regime exists to remove. See **Diagnostics: coverage and mutation** in
`guides/conventions/testing-common.md`.

## Phase 3: Settle

Change no code in this phase. Read `plans/check-findings.md`,
`reference/design-flaws.md` and `reference/check-findings.md` first.

**The user decides only the two kinds of question that *Who Decides* in
`~/.claude/rules/base.md` names**: how the app must act or look, and a musical
question. A finding or a fix that turns on one waits for the answer, unless the
answer is obvious. Every other confirmed finding is fixed with no approval.

**Never stop between steps or phases to ask whether to go on.** The findings file
holds the state, so a review that is interrupted continues with `/check continue`.

### Step 1: Settle the questions and the findings

Sort every open question, and every finding whose fix changes what the app does or
what a contract promises:

- **How the app must act or look, or a musical or domain judgment** (tuplets, beaming,
  ties, melisma placement, key signatures) — ask the user, per *When you ask the
  user*.
- **Everything else** — settle it by *How to decide* in `~/.claude/rules/base.md`.
  The agent that wrote the question verified its cons in the code and cites the
  lines. If no option leaves the code in a state you would defend, tell the
  confirming agent why, and ask it for the design.

**The advisor settles these**, in one prompt that names `plans/check-findings.md`,
`.claude/skills/check/reference/design-flaws.md`, and the number of each item:

- each question where every option has a real downside;
- each questionable finding: whether the finding is right. A finding that the
  advisor calls right is fixed, and one that it calls wrong is declined.

Launch a fresh advisor, and keep the same one for the rest of the review.

**Record each answer when you get it**, as an **Answer:** line under its finding
or question, with `Edit`. Say in it whether the user, the advisor or you gave it. An
answer that exists only in the conversation is lost to a new session and to the agent
that writes the fixes.

Then write a **Decision:** line under every finding: approved, or declined with
the reason. A line under *Dropped findings* is settled and needs none. A confirmed finding is declined only when the user's answer makes it
pointless. Size, age, and a place outside the review target are never reasons.

### When you ask the user

Use AskUserQuestion, and put the open questions into one round. The user does not
read the findings file, so each question is complete in itself, per *When you do
ask the user* in `~/.claude/rules/base.md`. Do not give the number of the finding.
Say what the user of the app sees or hears now, what looked wrong, and what they
would see or hear with each answer.

### Questions about the code

The user can ask about a finding, or propose a better structure. When the findings
file does not hold the answer, ask the **confirming agent of this phase**, for Job 2 in
`reference/confirm.md`. It also answers why a design finding is what it is, from the
report that the **Reports** line of the file names.

**Launch it once, when you first need it**, with the `Agent` tool, `model: "opus"` and
`effort: "medium"`. Its prompt gives the absolute working directory, *"Read
`.claude/skills/check/reference/confirm.md` and do Job 2"*, and the question. Write its
ID into the **Confirming agent** line. Send it every later question, and Job 3 of step
2, with `SendMessage`. Launch a new one the same way when it does not answer, for
example because an earlier session launched it.

Give the answer to the user yourself. The agent can correct the findings file, so
read the finding again before you edit it.

### Step 2: Write the fixes

If every finding is declined or dropped, write no fix, and go to *Close the
review*.

Otherwise have the confirming agent of this phase *"do Job 3 in
`.claude/skills/check/reference/confirm.md`"*, by `SendMessage`, or in the prompt of a
new one where none is there, as *Questions about the code* states. Before that, keep
the list of approved findings and answers in view, because the agent removes those
lines from the file.

When it returns, read the file and check it against that list: every approved
finding has a fix, every answer is in the fix it affects, a declined finding is
only on the **Settled** line, every group has a **Files:** line, and no file is on the lines of two
groups. Send a fault back to the agent. Then go on to Phase 4.

## Phase 4: Fix

**One fresh agent makes every fix of one fix group**, which is one section of the
file. `workflows/fix.js` launches the agents, and it orders them by their **Files:**
lines: groups that share no file run together, and a group that shares one with an
earlier group starts when that group is done.

### Run the fixes

**Before the first run, record the tree that the fixes start from.** When the file has no
**Before the fixes** line, take a snapshot with the command in *Safety* in
`~/.claude/rules/development.md`, and run `git rev-parse stash@{0}` in the same Bash call.
Write the hash into a **Before the fixes** line after the other opening lines. The final
check compares the tree with it, to see the fixes and nothing else.

**Read `plans/check-findings.md`, and call `Workflow`** with the absolute path of
`workflows/fix.js` and these `args`:

| Key | Value |
|---|---|
| `root` | the absolute path of the working tree |
| `groups` | each group marked ⏳, in the order of the file: its `heading` without the ⏳, the `model` and the `effort` of its **Agent:** line, and in `files` the paths of its **Files:** line |
| `finalCheck` | the same `heading`, `model` and `effort` for the section *Final check* |

One run makes at most eight groups, so that a workflow stays under ten agents. It does
the final check only when every group is done, no group is left, and no agent wrote a
**Found:** paragraph. It returns the result of each group, the headings that are
`left`, and the result of the final check, or `null`.

**When it returns, read the file, snapshot, and act.** No fix agent is at work then, so
take the snapshot with the command in *Safety* in `~/.claude/rules/development.md`. When
the final check returned `DONE`, write the hash of `stash@{0}` into an **After the fixes**
line below **Before the fixes**, in place of an earlier one: the review covers the tree up
to that snapshot, and nothing that changes later. Say nothing to the user. Then settle each result:

- **`DONE`** — confirm that the heading of the section is marked ✅ and that the
  section has a **Result:**. If not, mark it ⏳, and the next run finishes it.
- **`DECISION`** — settle it by the rules of Phase 3, and write the answer into the
  section as an **Answer:** line. The next run gives the section to a fresh agent,
  which finds the work that is on disk. When the agent needs a file that another group
  lists, there is nothing to settle: add the file to the **Files:** line of the group
  that needs it, and the next run puts the two groups in order.
- **`FAILED`** — the script started no more agents. Leave the section ⏳. Tell the user
  what prevents the fix, and stop. An agent that ended with no reply is not a failure of
  the fix: the next run starts it again, once.
- **`NOT_RUN`** — the group waited for one that is not done. The next run takes it.
- **A Found: paragraph** — a defect that no section named. Settle it as below, before
  the next run.

**Run the script again until the final check has run**, each time with the groups that
are ⏳ in the file. With no group left, `groups` is empty, and only the final check runs.

**Settle the Found: paragraphs together.** Skip one that another fix already corrected.
Have the confirming agent check each of the others against the code, per Job 2, and
write the confirmed ones as new fix groups, before *Final check* and in the form of Job
3. Settle their open questions by the rules of Phase 3. Then have the agent delete the
**Found:** paragraphs that are settled. Do the same for a **Found:** paragraph that the
final check leaves: set the heading of *Final check* back to ⏳ then, because the new
groups need it again.

### The final check

*Final check* is the last section. **Its agent made none of the fixes, and it is the only
reader of them**: it compares the diff with the sections, corrects what is wrong or
missing, compiles both trees and runs the unit tests.

After it returns `DONE`, run the e2e methods that the section names, by the rules
for e2e runs in `.claude/rules/development.md`. Only the main session runs them, never
an agent. Write each result into the section. A `/check continue` that finds every
section ✅ and no e2e result starts here.

**A failure goes back through the script.** Add a **Failure:** paragraph to the
section, with the name of the test and the path of its result file, not the output. Set
its heading to ⏳, and run `workflows/fix.js` with no groups. When it returns, run again
only what those rules allow. Each correction is a revision under *Stop on an e2e
test after two failed revisions* in the same file. Write the count for each test
into the section, and stop as that rule states.

When the section names a pixel comparison, read `reference/pixels.md`, and run and judge
it as that file states. A regression goes back through the script, as an e2e failure
does. Only an intended change goes to the user, with its two images.

### Close the review

Every review ends here, one that found nothing or declined every finding included.

1. **Ask whether to close the related issue**, as *The related issue* states, when the
   review made a fix.
2. **Set the Status line to `Fixed`**, when `plans/check-findings.md` exists.
3. **Commit, and report**, as *Commit and report* states. The commit that it names is
   the user's standing request, so do not ask whether to make it. Do
   *Record the reviewed commits* after the commit and before the report.

#### The related issue

Get the candidate numbers from these two places:

- **The branch**: a number in the name that `git branch --show-current` prints.
- **An uncommitted plan**: each file that
  `git status --porcelain --untracked-files=all -- plans/` lists, except
  `plans/check-findings.md` and `plans/open-findings.md`. The number is at the start of
  the file name, or after `#` in the first heading. Read only that heading, and use
  `git show HEAD:<path>` for a deleted plan.

Run `gh issue view <N> --json number,title,state,url` for each different number. Drop a
number that is not an open issue: `gh` prints `Could not resolve` for it, or its `state` is
not `OPEN`, or its `url` contains `/pull/`. When `gh` fails for another reason, such as no
network, keep the number, and say in the question that you could not read the issue.

With no number left, ask nothing. Otherwise ask with AskUserQuestion, one question for
each issue: whether the commit closes it. Give its number and title, and say in one
sentence what of the review is not done or fails, if anything. Wait for the answer. It
goes into the argument of the commit.

#### Commit and report

When the review made no fix, commit nothing but the record: the other changes in the
tree are the user's own work, which the review did not touch. Say that the review found
nothing, or say in one sentence for each finding why it was declined, and stop.

Otherwise commit every change in the working tree except `plans/check-findings.md`, which
is this skill's working state: a new review refuses to start while it exists. **What changed
after the review gets a commit of its own**, because no review covered it. An example is a
change that the user asked for while the review was open.

1. Run `.claude/skills/check/scripts/reviewed-commits.sh stage <hash>`, with the hash of the
   **After the fixes** line. It stages the reviewed tree, and prints each file that changed
   after it.
2. Start the agent that commits, with the argument *"Commit exactly what is staged. Stage
   nothing, and leave every other change as it is."* This is the **reviewed commit**.
3. When the script printed a file, start the agent again after that, with the argument
   *"Commit every changed and untracked file except `plans/check-findings.md`."*

When the script fails because `HEAD` moved, commit everything with the argument of step 3
instead. There is no reviewed commit then.

For each issue that the user was asked about, add a sentence to the argument of the last of
these commits: *"The
user said to close issue #N: end the body with `Closes #N`."* after a yes, and
*"Reference issue #N with `refs #N`, and do not close it."* after a no.

After the commit, read the **Settled** line and the **Result:** paragraphs, and summarize what
changed, design and contract changes first. For each fix, say what the code or
test did before, what it does now, and what that means in practice, in the plain
language that `reference/check-findings.md` asks for. Name each decision that the
advisor made, with its reason in one sentence, and each declined finding. Where a
fix is a workaround, say that the flaw remains. This report is needed, because the
user has not seen the findings.

#### Record the reviewed commits

Run `.claude/skills/check/scripts/reviewed-commits.sh record <commit>...` with these commits:

- each hash of the **Reviewed commits** line;
- the reviewed commit of *Commit and report*, unless the **Uncommitted changes** line says
  `not reviewed`. That commit then also holds changes that no review covered.

The two lines are in `plans/check-findings.md`, or in `scope.md` when that file does not
exist. Record no other commit, such as one that the user made during the review: the next
review must find it. With no commit to record, do not run the script.

When the script changed `plans/reviewed-commits`, start the agent that commits, with the
argument *"Commit only `plans/reviewed-commits`. Give `git commit` the pathspec
`-- plans/reviewed-commits`, so that other staged files stay out of the commit."*
