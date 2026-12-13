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
invariant the type carries needs no contract clause and no test — that ordering
is in `~/.claude/guides/design.md`, which every axis reads. Then: code is judged
against what it promises; the promise against what the domain requires; a test
against whether the design could have enforced it instead. Nothing in this skill
is judged by how many lines or branches ran.

Every review also applies the Java style rules in `.claude/rules/java.md`. Once
the review is done and fixes are applied, stop: the user decides what runs next.

### Refuse to run over unfinished findings

Before anything else, check whether `plans/check-findings.md` exists. If it does,
**stop**: read no doctrine, resolve no scope, and launch no agent. Tell the user
that the file holds the findings of an earlier review, and that `/check` runs
again once they delete or move it. No flag overrides this, `--fix` included.
Never delete, move or overwrite the file yourself to get past the check.

### Doctrine (read all three before Phase 2)

These files govern every phase. Read them yourself before launching agents; do
not paraphrase them into prompts.

- **`reference/check-findings.md`** — how findings must be written, and the rule that
  a defect outside the review target is still a defect.
- **`reference/design-flaws.md`** — how to tell a symptom from its cause, what
  may never be proposed, how to report a design finding without arguing against
  it, and the approval rule for design-level findings. This one binds what you
  may *do* and how you may *frame* it, not just what you may report.
- **`reference/axes.md`** — the prompt preamble every agent opens with, the four
  axis briefs, and what the collectors and the diagnosis agent each return.

Paths in this file are relative to `.claude/skills/check/`.

## Phase 1: Determine Scope

`$ARGUMENTS` may contain optional flags, a scope token, and a path filter, in the
form `[flags] [scope] [-- <pathspec>...]`. Split off everything after a
standalone `--` as the path filter, parse the flags, then resolve the remaining
token as the scope.

### Flags

- **`--fix`** — suppress interactive questions and fix every finding, including
  minor and low-confidence ones. Design findings, changes to an existing
  contract, and findings the diagnosis refutes are the exceptions; see Phase 3.
- **`--tests-only`** — review the tests rather than the production code. Run
  Test Conformance and Design over the `*Test.java` files in scope and their
  production counterparts; skip Contract & API and Correctness & Efficiency.
  Design still runs because a test that strains is evidence about the production
  design, and that diagnosis is the whole reason to audit tests separately.

### Path filter

The filter is one or more git pathspecs, relative to the repository root. It
limits a Mode A or Mode C review to the matching files. Append `-- <pathspec>...`
to every git command in those modes that prints a diff or lists files, the
command given to each agent included. Quote each pathspec, so that git expands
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

### Mode A: Git Diff (default)

- Run `git diff` (or `git diff HEAD` if
  there are staged changes) to get the diff.
- **If there are no uncommitted changes**, fall back to the branch's own commits
  — everything this branch has added since it forked from `develop`:
  - Determine the base ref: use `develop` if
    `git rev-parse --verify --quiet develop` succeeds,
    otherwise `origin/develop`.
  - List the branch's commits with
    `git log --oneline <base>..HEAD`. The two-dot form lists
    only commits reachable from `HEAD` but not from the base, so commits that
    came from `develop` are excluded automatically — this stays correct even if
    the branch was rebased onto `develop` during development.
  - Get the cumulative diff with `git diff <base>...HEAD`
    (three dots — diff against the merge base, not against the tip of
    `develop`).
  - Get the list of changed file paths with
    `git diff --name-only <base>...HEAD`. Exclude deleted
    files.
  - If `HEAD` is `develop` itself, or the commit list is empty, review the most
    recently modified files that the user mentioned or edited earlier in this
    conversation.
- **Also collect untracked files.** `git diff` never shows untracked files, so a
  brand-new file the user hasn't `git add`ed yet is otherwise invisible even
  though it is squarely part of "what changed." Run
  `git status --porcelain --untracked-files=all` and take
  every path marked `??` under `src/` (any extension — production code, tests,
  and resources alike). Read each one in full (Serena's
  `jet_brains_get_symbols_overview` / `jet_brains_find_symbol` for `.java`,
  plain `Read` otherwise) and add it to the review target alongside the
  diffed files. For these there is no diff hunk; the whole file is the target.

### Mode B: Package or File Review

The token can be:

- A **dotted package name** (e.g. `music`, `ui.component.score`, `smufl`) — the
  `songscribe.` prefix is implicit and must not be included. Production code
  lives at `src/main/java/songscribe/<dots-to-slashes>`; tests at
  `src/test/java/songscribe/<dots-to-slashes>`.
- A **file path or class name** (contains `/`, or ends in `.java`, or
  names a class such as `StringUtilsTest`) — used as-is.

Resolution steps:

1. Convert the argument to a filesystem path as described above.
2. If the path is a directory, collect all `.java` source files
   recursively.
3. If the path is a file, use just that file.
4. Read the full content of each file using Serena's
   `jet_brains_get_symbols_overview` (depth=2) for an efficient overview, then
   read specific symbol bodies only as needed.
5. If there are many files, split them into batches of ~5–8 files for the
   collectors in Phase 2, one agent per collector per batch. The diagnosis agent
   is never batched: a flaw that crosses two batches is visible only to an agent
   that holds the whole scope.

### Mode C: Commit or Range Review

- **One commit**: run `git show <commit>` to get the diff, and
  `git diff-tree --no-commit-id --name-only -r <commit>` to get the list of
  changed file paths.
- **A range**: run `git diff <range>` to get the cumulative diff, and
  `git diff --name-only <range>` to get the list of changed file paths. Run
  `git log --oneline <from>..<to>` to list the commits.
- Exclude deleted files, and files that a later commit deleted. Where a later
  commit renamed a file, use its current path.
- **The diff selects what to review; the working tree is what is judged.** When
  later commits changed the same code, report only what is still wrong in the
  current file. Tell every agent this.

### Partitioning the resolved scope

After resolving the scope in any mode, split it into three subsets:

- **Production scope** — all `.java` source files that do not end in
  `Test.java`.
- **Test scope** — all `*Test.java` files.
- **Doc scope** — every changed `guides/**/*.md` and `plans/*.md` except
  `plans/check-findings.md`, which is this skill's own output, plus every
  file in `guides/subsystems/` or `guides/concepts/` that names a type in the
  production scope. Mode B resolves no changed files, so there the scope is the
  guides that name a type alone.

For each test in the test scope, identify its **production counterpart** (e.g.
`StringUtilsTest` → `songscribe.util.StringUtils`) using Serena per
`.claude/rules/ide.md`, and locate that counterpart's contract — the method
Javadoc, the class Javadoc, and any cross-type rule in `guides/subsystems/` that
names the counterpart. The Test
Conformance axis is given the contract, not just the class.

The doc scope is collected because a contract can be duplicated into prose, and
prose is where that copy survives: nothing compiles it, no reference lookup finds
it, and a changed method leaves it standing and wrong. Markdown is otherwise
invisible to this skill — a changed `guides/**/*.md` sits in the diff and belongs to
neither of the other two subsets.

Any scope may be empty. If all three are empty, say so and stop.

## Phase 2: Collect and Diagnose

Three **collectors** look for defects and symptoms. One **diagnosis agent** looks
for the structural cause behind them. It reads the code and diagnoses it before
it sees what the collectors found, so that its diagnosis is its own and not an
arrangement of theirs.

| Agent | Model | Rules it owns in `axes.md` | Material | Runs when |
|---|---|---|---|---|
| Correctness & Efficiency | `opus` | Axis 3 | production scope | production scope non-empty, and no `--tests-only` |
| Contract Mechanics | `sonnet` | Axis 2, rules 1–2 and 15–21 | production scope | production scope non-empty, and no `--tests-only` |
| Test Conformance | `sonnet` | Axis 4 | test scope and its production counterparts | test scope non-empty |
| Diagnosis | `fable` | Axis 1, and Axis 2 rules 3–14 | production, test and doc scopes, and the production counterparts | always |

With `--tests-only`, the diagnosis agent owns Axis 1 alone and gets no doc scope.

The models are fixed so that the session's model does not change what a review
finds. A missed bug has no second check, because the orchestrator can validate
only what an agent reported. Root-cause analysis and contract judgment are where
a smaller model returns a plausible-sounding workaround instead of the actual
cause, or a contract paraphrased out of the method body instead of a promise the
domain requires.

The doc scope goes to the diagnosis agent alone. A promise stated in two places
is one finding, and only an agent that holds both copies can see it — see rule
12 in `reference/axes.md`.

### Step 1: Launch every agent in one message

Start each agent with the Agent tool, `subagent_type: "general-purpose"` and the
`model` from the table. **Never use a fork: a fork ignores `model`.**

Each prompt gives, in this order:

1. the preamble in `reference/axes.md`, reproduced as written;
2. the absolute working directory;
3. the sections and rule numbers the agent owns, to be read from
   `reference/axes.md`, and its return format from the same file;
4. the repo-relative path of every file in its material, and the git command
   that prints the diff in Modes A and C;
5. an instruction to report and stop, not to widen the search, when something is
   not in the named places.

Tell the diagnosis agent that the collectors are running and that their findings
will follow in a message. Tell it nothing about what they might contain.

If the `fable` agent cannot start, tell the user and ask how to proceed. Never
substitute another model silently.

### Step 2: Write the evidence file

When every collector has returned, write their reports to one file **outside the
repository**, in the session's scratchpad directory. Inside `plans/` it would
enter the doc scope of the next review. Copy each report as it was returned, and
number every finding and symptom once across the whole file (E1, E2, …).
Collectors never write this file themselves.

### Step 3: Send the evidence to the diagnosis agent

Once the diagnosis agent has returned its first diagnosis **and** the evidence
file is complete, send the agent the file's absolute path with `SendMessage`, and
ask for the final diagnosis described in `reference/axes.md`.

When no collector ran, or none returned a finding or a symptom, skip this step:
the first diagnosis is the final one.

**Style conformance is not an axis.** It is the cheapest finding to produce, and
spending an agent on it crowds out the quietest ones. Apply the Java style rules
yourself while fixing.

## Diagnostics are not phases

Coverage and mutation testing do not run as part of this skill. That is a
statement about *this skill*, not a ranking of the two tools — coverage is a
required step of a design pass (`/design-pass`, step 6),
where the whole package's contracts have just been written and a claim of
completeness can be checked against what actually ran. A review of a diff is not
that situation: there is no finished body of contracts to check the claim against,
and the ranked list of uncovered regions arrives with nothing to weigh it against
but the diff.

Both are invoked deliberately and scoped to something specific you are
investigating:

- `./scripts/coverage.sh` answers *did this code run?* Of each unexecuted region
  it asks exactly one question — does this correspond to a contract case that is
  missing, or to implementation the contract promises nothing about? You never
  write a test to turn a region green.
- `./scripts/mutation-test.sh` answers *does anything observe what this code
  produces?* Under contract testing a high surviving-mutant count is the
  expected, healthy state, because contract tests deliberately leave the
  implementation free to change. The score is never reported as a grade.

See **Diagnostics: coverage and mutation** in
`guides/conventions/testing-common.md`. A ranked list of uncovered regions handed to
an agent told to fix what it finds is a to-do list, and it structurally produces
the green-chasing the contract regime exists to remove — which is why neither one
runs here automatically.

## Phase 3: Report, Approve, Fix

Start when the final diagnosis is in. Choose the path based on whether `--fix`
was in `$ARGUMENTS`.

### What the marks in the final diagnosis decide

The final diagnosis marks every numbered item in the evidence file. The evidence
file stays the source of each item; the mark decides only where it goes.

- **Independent** — an ordinary finding. Report it under its own axis. A symptom
  with this mark becomes a finding only if you can name what it breaks or what it
  keeps costing; otherwise it was an observation, and it ends here.
- **Explained by a design finding** — list it under that design finding. Say
  whether its fix stands on its own or becomes pointless once the design is
  corrected.
- **Refuted** — read the code the agent cites and confirm the refutation
  yourself. If it does not hold, the item is independent. If it does, the item is
  a questionable finding. Never drop it silently.

**A production bug is reported as a bug whatever its mark.** A design flaw that
explains a bug does not make the bug wait for the design decision. If the user
declines the design fix, fix the bug anyway, even where the only fix left is a
workaround, and say in the summary that the flaw remains.

When the user asks why a design finding is what it is, send the question to the
diagnosis agent with `SendMessage`, so the answer comes from the reasoning that
produced the finding. Give the answer to the user yourself.

**Before checking any Javadocs**, read `guides/conventions/contracts.md`
and the **Contracts in Javadoc** section of `.claude/rules/java.md` in full —
once, not once per Javadoc.

**Before writing or editing any test**, read `~/.claude/guides/design.md` for
whether the behavior earns a test at all, then `guides/conventions/testing-common.md`
and `guides/conventions/testing-unit.md` in full — once, not once per test. Writing
tests requires the whole guide's conventions: derivation from the contract,
naming, structure, fixtures, and assertion style. **If any test being written or edited is an e2e test** (extends
`E2ETest`, lives under `src/test/java/songscribe/e2e/`), also read
`guides/conventions/testing-e2e.md` in full — on top of, not instead of, the two
guides above.

### Every question names the finding it comes from

**Open the question text with the finding's number from
`plans/check-findings.md`**, e.g. "Finding 3". Do not restate the finding
in the question. This applies to every AskUserQuestion this phase sends: 
clarifying questions, questionable findings, and the approval list alike.

Where a question covers more than one finding, name them all. Where it covers
none — a genuine ambiguity the review raised no finding about — say that instead
of inventing a number.

### Do not ask when one option has no real downside

Before every AskUserQuestion, apply the exception in `~/.claude/rules/base.md`:
when exactly one option has no real downside, and the advisor agrees, take it
instead of asking. All of that rule's conditions hold here, including its test
for what counts as a con.

- **It covers how to fix a finding**: the shape of a fix, where extracted code
  goes, which of two corrections to apply.
- **It never covers whether to act.** The approval cases below, a musical or
  domain judgment, a questionable finding, and the final approval in Path B are
  always the user's decision.

For each option taken this way, tell the user which one, and the con that ruled
out each other option. In Path B, put this with the finding in the approval list;
in Path A, put it in the summary.

### Two kinds of finding require explicit approval, in both paths

1. **Design findings** — per *Approval* in `design-flaws.md`. Present the flaw,
   the corrected design, what the change touches, what it costs to leave alone,
   and which tests it simplifies or removes.
2. **Changes to an existing contract** — a contract is what callers rely on, so
   changing one is a visible decision, stated explicitly and agreed, never made
   silently in the middle of a fix. Present what it promises now, what it would
   promise instead, and why the domain requires the new promise. Weakening a
   contract because a test fails is legitimate **only when the contract was wrong
   about the domain** — never because it is the cheapest route to green.

Writing a *missing* contract for an API that has none is an ordinary fix, not an
approval case — unless the promise is a musical or domain judgment (tuplets,
beaming, ties, melisma placement, key signatures), in which case propose it and
get it confirmed before writing it.

### Path A: `--fix` mode

1. **Present the approval cases above** via AskUserQuestion before changing any
   code. `--fix` means "don't pester me about ordinary fixes"; it does not
   authorize restructuring the user's architecture or altering what the code
   promises its callers unattended. If there are none, skip to step 2.
2. **Fix every remaining finding immediately** — every finding from every axis
   except those whose refutation you confirmed, which go in the summary with the
   reason. This includes minor and low-confidence findings, **and findings in
   code outside the review target** (see *Findings Outside the Review Target* in
   `check-findings.md`). Do not ask any questions about these. Apply approved design
   and contract changes here too, along with the test changes they enable.
3. **Do not paper over a declined finding.** If the user declined the structural
   fix, apply only the fixes that stand on their own. Where the only available
   fix would have been a workaround around the declined flaw — another parameter
   or cache in production code, another mock or test-only accessor in a test —
   leave it and say so in the summary rather than adding debt. A production bug
   is the exception: fix it, as *What the marks in the final diagnosis decide*
   states.
4. **Compile and test.** After any change under `src/main/` or `src/test/`, run
   the relevant `./scripts/test.sh <target>` (unit only), which builds both trees
   itself. Where no test class covers the change, run `./scripts/compile.sh --test`.
5. **Summarize** what was fixed, leading with the design and contract changes if
   any were approved, then grouped by axis. Write the summary in plain language
   per `check-findings.md` — for each fix, say what the code or test did before, what
   it does now, and what that means in practice.

### Path B: Interactive mode (default)

1. **Write findings** to `plans/check-findings.md`,
   in a single organized document, in this order:

   - any concrete **production bug**, first;
   - **design findings**, each followed by the symptoms and tests it explains,
     so the reader sees one decision rather than a list of unrelated patches;
   - **contract findings** — clauses a caller does not need, missing clauses,
     full contracts missing where a promise needs one, wrong names, and signatures
     that need a parameter object or an enum. Put a proposed change to an existing contract at the top of this
     group, since it is an approval case;
   - the remaining findings, grouped by axis — Correctness & Efficiency, then
     Test Conformance. Within Test Conformance, put first the tests that pass
     while the code could be broken, then the tests asserting nothing the
     contract promises, then the contract cases with no test.

   Where a symptom's only standalone fix would be a workaround around a design
   flaw you reported, say so where you list it. The reader needs to know which
   fixes become pointless if they approve the structural change, and which of
   them add debt if they don't.

   Rewrite every agent finding in your own words before writing it. Do not pass
   an agent's text through untouched — the agents write for other agents; you
   write for a person who has not read the code or the tests. Apply
   `check-findings.md` to each one: where it is, what the code does now, what's wrong
   in plain terms, and what you would change. If you cannot explain a finding
   plainly, you do not understand it well enough to report it — either dig in
   until you can, or drop it.

   Once the file is written, tell the user it's ready at `plans/check-findings.md`
   and move straight into clarifying questions below — do not also paste the
   findings into chat.

2. **Clarifying questions.** If any finding needs clarification — ambiguous code
   intent, unclear whether something is intentional, a promise that turns on a
   musical judgment you should not make alone — ask via AskUserQuestion. Give the
   background in the question text itself: what the code or test does, what
   looked off, and what each answer would cause you to do. The options must be
   understandable without looking at the code.

   **Check every question against *Never offer a menu of workarounds* in
   `design-flaws.md` before you send it.** If you cannot point to one option
   that leaves the code in a state you would defend, do not ask — go work out
   the design and come back with a finding. A question of the form "which of
   these two places should own X" is the shape this fails in most often: answer
   "does X belong in either, in this form?" first.

3. **Questionable findings.** For any finding you believe is a false positive or
   not worth addressing, including every refutation you confirmed, present it
   via AskUserQuestion and ask whether the user wants it fixed anyway, saying plainly why you think it is not worth acting
   on. Do not silently skip findings. **"It's outside the review target" is not
   a reason to put a finding here** — see *Findings Outside the Review Target* —
   and neither is **"the fix would be a big change"** or **"the fix would mean
   changing production code"**; see `design-flaws.md`. This step is for findings
   you believe are **wrong**, not for real defects you'd rather not touch.

4. **Approval.** Once all questions are resolved, use AskUserQuestion to present
   the final list of issues to fix and ask for approval to proceed (or for
   further discussion). Describe each item in one plain sentence naming the
   actual change, not a category label. Findings in code outside the review
   target belong in this list on equal footing with the rest.

   **Put each design finding and each existing-contract change as its own
   decision**, not as one line item among the small fixes — each has a different
   cost and a different payoff, and burying it in a list of tidy-ups is a way of
   discouraging it. State the corrected design or the new promise, what the
   change touches, and which tests it removes in the question, so the choice can
   be made without reopening the files.

5. **Fix.** After approval, fix the approved issues, following the guides read at
   the start of this phase for any contract or test work. If a design fix was
   declined, apply only the fixes that stand on their own and say which ones you
   left undone because their only fix would have been a workaround. A production
   bug is the exception, as in Path A step 3. After any change under `src/main/`
   or `src/test/`, run the relevant `./scripts/test.sh <target>` (unit only),
   which builds both trees itself.
   Where no test class covers the change, run `./scripts/compile.sh --test`.
   Briefly summarize what changed, in the same plain language.
