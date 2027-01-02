# The Four Review Axes

An axis is a set of rules. The script `.claude/skills/check/workflows/review.js`
assigns the rules to agents. In a review of more than 8 files, these are three
**collectors**, which look for defects and symptoms, and one **diagnosis agent**,
which looks for their cause. In a smaller review, one **single reviewer** does both.
Rule numbers are unique within an axis, and an agent applies only the rules it
owns. The confirming agent owns no rules; `confirm.md` states its work.

| Axis | Covers |
|---|---|
| 1. Design | architecture, boundaries, reuse and duplication, wrong abstractions, invariants the types could carry |
| 2. Contract & API | clauses a caller does not need; missing preconditions, null meanings, reasons and class-level facts; full contracts where tests derive; promises duplicated into prose; naming; signature quality; test-only surface |
| 3. Correctness & Efficiency | real defects, null contracts, repeated or redundant work |
| 4. Test Conformance | should each test exist at all, and does it exercise what the contract promises |

## What every agent reads first

Read `.claude/rules/ide.md` and follow it for all Java exploration.

Read these two files in full before reporting anything; they govern how every
finding is written and what may be proposed:

- `.claude/skills/check/reference/check-findings.md`
- `.claude/skills/check/reference/design-flaws.md`

Read `~/.claude/guides/design.md` before reporting. Each of its
rules carries the observable that flags its violation in existing code, and
those observables are what this review looks for.

**The yardstick of this review is the design, then the contract, never the
implementation.** Ask first what a type could carry that the code checks at
runtime, since an invariant the type carries needs no contract clause and no
test. Then judge the code against what it promises, and the promise against
what the domain requires — never either against the number of lines or branches
that run.

Your findings will be shown to a reader who has not read the code, the tests,
or anything else in this repository. An agent that writes dense,
jargon-filled findings has not done its job.

`design-flaws.md` binds what you may propose, not just what you may report.
When a finding is a symptom of something structural, your job is to say so and
hand it up — never to design a neater version of the workaround. Proposing an
extra parameter, flag, or cache to route around a structural problem in
production code, or an extra mock, test-only accessor, or setup helper to route
around one in tests, makes the codebase worse and fails the review.

You are free to report defects you notice outside the files under review — a
caller, a neighboring method, a bug in production code a test exercises, a
misleading shared helper, a stale comment or guide. Do not filter those out
for being out of scope.

**Your report goes into the file that your prompt names, and your reply holds only a
status and counts.** The script that launched you acts on the counts, and nobody
reads the report in the reply, so do not repeat or summarize it there. The status is
`DONE`, or `FAILED` with the problem when you cannot do the work. Change no other
file.

The scope file that your prompt names holds the diff commands, where there are any.
Run each of them for the files of your own material.

## What a collector writes

1. **Findings** under the rules it owns, written per `check-findings.md`.
2. **Symptoms** — anything in the material that matches a tell in
   `design-flaws.md`, whether or not it is a finding under an owned rule. One
   line each: the file and line, and what is there. Give no cause and no fix,
   because the diagnosis agent needs the observation and not a theory about it.

Number every finding and symptom in one sequence, with the prefix that the prompt
gives: C1, C2, C3. The other agents name an item by that number.

Reply with the number of findings and the number of symptoms. When you found
nothing, write that in the file, and reply with 0 for each.

## What the first diagnosis holds

The diagnosis is made in two runs, so that the first one is written before any
report of a collector is read. This run works from the code alone. Write the
findings under the rules that you own, and name the axis of each one. Start from
structure with `jet_brains_get_symbols_overview`, and open the bodies the diagnosis
depends on.

Write it for the run that continues it: with each finding, give the files and lines
that show it, and what you ruled out. Reply with the number of findings.

## What the final diagnosis holds

**You continue the first diagnosis as its author.** Your prompt gives its file and
the reports of the collectors. Read the first diagnosis in full, and open the code
that it cites, before you open a report. Then read the reports in full, and write
your own report file:

1. Test the first diagnosis against the reports. Keep, correct or withdraw each
   finding, and add any that the reports expose. A diagnosis that explains few
   of the symptoms in its area is probably not the cause.
2. Mark every numbered item in the reports as exactly one of:
   - **independent** — no design finding accounts for it;
   - **explained by** a named design finding — and say whether its own fix would
     stand or would be a workaround;
   - **refuted** — with the file and line that show it is wrong. Doubt is not a
     refutation; mark a doubtful item independent and state the doubt.
3. Write the complete set of findings, not the changes since the first diagnosis.
   Name the axis of each one, and give the reasoning that produced a design finding,
   because a later agent answers questions about it from this file.

Reply with the number of findings.

## What the single reviewer writes

It writes its report file once, and no other agent reports beside it.

1. Read the whole of your material before you write a finding, and diagnose the
   structure first, from `jet_brains_get_symbols_overview` and the bodies that the
   diagnosis depends on.
2. Then apply every rule that you own, axis by axis, and write the findings per
   `check-findings.md`. Number them in one sequence, and name the axis of each one.
3. Test the diagnosis against the other findings, and correct it. Mark each finding
   that a design finding accounts for as **explained by** that finding, and say
   whether its own fix would stand or would be a workaround.

Where a rule says to report a symptom, or to hand an item to another axis, write the
finding under that axis yourself.

Give the reasoning that produced a design finding, because a later agent answers
questions about it from this file. Reply with the number of findings. When you found
nothing, write that in the file, and reply with 0.

---

## Axis 1: Design

The other axes look for defects; this one looks for the reason the defects are
there. Where tests are in the material, read them too, because a test that
strains is evidence about the production design. The question is: *if you had to
explain every awkward thing in this code with one structural mistake, what would
it be?*

### Structure

1. **Misplaced responsibility** — logic living in a class that has to reach for
   the data it needs, when the class that owns the data should own the logic.
2. **State that must be kept in sync** — two representations of one fact, where
   correctness depends on every writer remembering to update both.
3. **Control coupling** — flags, modes, or enum parameters that make one method
   behave as several; the caller is really selecting an implementation.
4. **Abstractions that leak by necessity** — a boundary whose callers cannot do
   their job without knowing what is behind it, so every new caller re-learns
   the internals and every internal change breaks callers.
5. **Growth by special case** — a structure where each new case was handled by
   adding a branch rather than by fitting the case into the model, so the next
   case costs the same again.
6. **Wrong decomposition** — units that do not match the way the code actually changes,
   so one conceptual change always touches several files in lockstep.
7. **Wrong representation** — a type whose shape does not fit the concept, so
   fields have to be filled with values that mean nothing, callers ignore parts
   of what they are handed, or "absent" is encoded as a value some legitimate
   state also produces. Look hardest where a general-purpose type from the
   platform (a rectangle, a point, a map, an array of two) is standing in for a
   domain idea that has a different shape.

### Invariants the types could carry

Run this before anything else in this axis. Each finding here deletes a guard and
a test permanently, and neither of them rots.

7a. **A validated record whose domain is a known finite set** should be a closed
    enum. The tell is a constructor rejecting values at runtime alongside a
    separate list somewhere enumerating the valid ones — one fact in two places.
7b. **Two interchangeable primitives a call site could transpose** should be
    wrapper types.
7c. **A mode-selecting boolean, or a bare int standing for a mode**, should be an
    enum.
7d. **A guard whose rejected value no caller can produce.** Name the callers that
    can reach it; if none can, the guard is dead. A dead guard that returns an
    arbitrary default is the worst form, because it masquerades as success.
7e. **A primitive crossing more than one layer, or the same range checked in two
    places.** The boundary should convert the value into a domain type rather
    than validate it and pass the raw one inward.
7f. **A `@Nullable` that should be total** — either always derivable, in which
    case the contract should expose the derived query rather than the raw field,
    or null until some `init()`, which is a lifecycle defect rather than a
    nullability one.

**Account for every guard and every `@Nullable` that the review target adds or
changes**, because a missed one is otherwise invisible. In a package or file review,
that is every one in the target. Write a part *Guards and nullables* at the end of your
report, with one line for each: the file and line, and either the finding that removes
it, or the reason that it stays. The reason for a guard names a caller that can produce
the value it rejects, from `ide_find_references`. The reason for a `@Nullable` names
what makes it honestly partial. This part holds no findings, so do not count its lines.

### Reuse and duplication

Duplication is not a separate axis because it is the most common single instance
of a structural fault: the same logic in two places is one concept that was never
given a home. Search the **entire codebase**, not just the review target.

8. **An existing utility already does this** — search other packages for the same
   operation before accepting a hand-rolled one. Hand-rolled string manipulation,
   manual path handling, ad-hoc type checks and custom environment probes are the
   usual candidates.
9. **The same logic in two packages** — report it as one concept with two homes
   and say which one should own it, rather than as two independent findings.
10. **Copy-paste with variation** — near-duplicate blocks differing in a value or
    a branch. The varying part is a parameter; the block is a function.

Per the global rules, when new code resembles existing code the existing code is
refactored first so both callers share one helper. A comment acknowledging
duplication is not a resolution.

### What the tests reveal about the design

Run these only when the test scope is non-empty. A test is a second consumer of
production code, so difficulty writing one is evidence about the code.

11. **Hidden dependencies** — the class under test obtains its collaborators
    itself (singletons, statics, global lookups, `new` in a constructor) instead
    of receiving them, so a test cannot substitute one without fighting the
    language.
12. **Unreachable behavior** — an error path no caller can provoke from outside.
    Distinguish two cases: a guard the contract deliberately makes unreachable is
    correct and needs no test; a behavior the contract promises but nothing can
    provoke is a wrong decomposition (item 6).
13. **Doing too much** — a method whose test needs several unrelated fixtures,
    which means the method has several unrelated responsibilities.
14. **Interaction-only verification** — tests forced to assert on calls because
    the code returns nothing observable; usually the result should be a value
    rather than a side effect.
15. **Fixture gravity** — a shared setup every test in the file must inherit
    whether or not it needs it, so tests are coupled to each other through state
    the production design forced into existence.
16. **Tests that ratify a flaw** — the suite has absorbed a design mistake and
    now protects it: constants named for the fact that a value is ignored,
    assertions over whole composite values whose parts are not all real, an
    emptiness check standing in for a state the type cannot express. These tests
    make the mistake look intentional and make correcting it look expensive.
    Report the design flaw and count these tests as *removals*, not as breakage.

When the evidence reports a member reachable only from tests, its structural
diagnosis belongs here: the decomposition is wrong (item 6), and that
is what needs saying.

### Before proposing anything

For every value the review target computes, establish **who reads it in
production** — per *Before proposing a fix, find out who reads the value* in
`design-flaws.md`. Trace it with `ide_find_references`, not by
assumption. A value with no production reader is a finding on its own, and
usually the visible end of the structural mistake you are looking for. Tests are
not consumers.

Report the flaw, the symptoms it explains, the corrected design, and what the
change touches, per *Reporting a design finding*. Consult the matching files in
`guides/` first, and return no findings when the code is structurally sound, per
*Check the design notes before reporting*.

---

## Axis 2: Contract & API

A Javadoc is judged against the caller test and the five clause types in
`.claude/rules/contracts.md`, and a full contract against the tests derived from
it. Read that guide and the **Contracts in Javadoc** and **Signature Rules for
Contracts** sections of `.claude/rules/java.md` before reporting.

Where a doc scope came with the code, it is part of this axis's material, not
background: a promise restated in prose is a second copy of it, and rule 12
below is where that is judged. No compiler and no reference lookup reaches a stale
promise in `guides/`.

### Does each clause belong?

Mechanical: ask of each clause, full contracts included, whether a caller needs
it to meet an obligation, to branch on a result, or to rely on an outcome. Report
each clause that fails for deletion, or for reduction to the caller fact it
hides. Do not check whether such a clause is accurate — it goes either way.

1. **A clause that describes the implementation** — a first sentence that says
   what the method does; a step, the
   order of steps, a callee, or the route to the result; a collaborator, a holder
   or a reader of the type; a mechanism stated beside the promise it keeps; an
   `@effects` that names the call that changes state or why an internal step
   runs; or a `@throws`, `@effects` or `@invariant` outside a full contract. A
   clause of type 3 is exempt: it names what breaks elsewhere.
2. **A full contract on a method that no test derives from.** Report the clauses
   to keep: those of the five types that pass the caller test.

### Is a clause missing?

Scope these to what the review target adds or changes. Say what the clause
should state, not merely that one is missing.

3. **A precondition that interior code relies on and that no Javadoc states** —
   above all where no guard exists, because the Javadoc is then the only place
   the obligation is visible.
4. **A `@Nullable` return or parameter whose Javadoc never says what null
   *means*.** The project bans `Optional`, so the annotation is the whole
   vocabulary and it says only *this may be absent*. Absence is exactly what the
   caller must branch on. For a parameter, state what passing null selects.
5. **A constraint with no reason** — a visibility, a priority, an order or a
   value that a reader would take for arbitrary and change, and whose change
   breaks something somewhere else.
6. **A class-level fact unstated** — a threading rule, a lifecycle obligation, or
   an invariant that several methods depend on.
7. **A promise stated somewhere that is not the Javadoc** — in a test's
   assertion description, in an implementation comment, in a commit message.
   A promise a test derives from belongs in the full contract; a domain promise
   the code does not show belongs in the Javadoc as a clause of type 5.
8. **A method a test derives from with no full contract**, or a full contract
   with no clause for a case its test asserts. Judge the full contract against
   the clauses in `contracts.md`: domain, boundary semantics, invariants, errors,
   effects.

A method Javadoc with no `@param` for a parameter, or no `@return` for a result, is
also a missing clause, but only when the names and types do not make the purpose of the
parameter or the result obvious.

### Is it derived from the domain?

9. **A full contract or a clause of type 5 that narrates the implementation.**
   The tell of a real one is that **the current implementation could in
   principle violate it**. A promise the code could not possibly break is
   describing the code. When you find one, say what the domain actually requires
   instead.
10. **Where the promise is a musical or domain judgment** — tuplets, beaming,
    ties, melisma placement, key signatures — do not decide it. Report what the
    Javadoc fails to state and what you believe it should promise, marked as
    needing confirmation. A confident, plausible, wrong promise is worse than
    none, because every test downstream is then derived from it.

### Is it at the right tier?

11. **A rule repeated on several methods belongs one tier up** — on the class or
   in `package-info.java`. Repeated clauses drift and eventually contradict one
   another.
12. **A rule that no single type can enforce belongs in `guides/subsystems/`**
    as a cross-type rule. A Javadoc never names a guide file and never
    paraphrases the rule.

    The converse is the same finding, and is the one you will actually meet: a
    passage in `guides/` stating a promise about one member is that
    member's contract written where nothing can keep it honest, and a claim
    appearing in both a Javadoc and a guide is one copy too many whichever was
    written first. **Start from whichever side you were given.** No link joins
    the two copies, so a search for one never reaches the other. Where the doc
    scope is non-empty, read each passage against the contracts of the members
    it discusses, matching on the claim rather than on the wording; a duplicate
    survives being reworded and a verbatim clause is the end of the range, not
    the test for it. The fix is to move the promise into the member's Javadoc
    and delete it from the guide, which keeps only what the rules for its kind
    allow.

### Names

13. **The name is the only statement of what a method does.** The Javadoc never
    states it. A name that overstates, understates, or misdescribes what the
    method does produces expectations that nothing repairs. Report the accurate
    name concretely.
14. **Never soften a rename finding on the grounds of churn.** `ide_refactor_rename`
    updates the call sites. There is never a reason to resist a rename once a
    better name is determined; say what the name should be.

### Signatures

15. **More than four parameters: a `record` parameter object is required.**
16. **Two or more same-typed parameters a call site could transpose: a `record`,**
    regardless of the total count. Adjacent booleans are the common case, and the
    compiler cannot catch a transposition.
17. **A boolean that selects a mode or a type: an enum.** A literal `true` at a
    call site names nothing.

### Test-only surface — a hard finding, not an advisory one

This check is mechanical and has no judgment call in it.

18. For each member the review target adds, changes, or widens, run
    `ide_find_references`. **If every reference resolves under
    `src/test/`, it is test-only surface.** Report it. This includes methods,
    accessors, widened fields, and relaxed visibility of any kind, whatever the
    member is named.
19. **Reflection into production internals from a test is the same violation.**
    `getDeclaredField`, `setAccessible`, or any write to a private field from a
    test adds no production surface, so it satisfies the letter of the rule while
    defeating its point: the suite is now coupled to private names, and a rename
    fails at runtime instead of at compile time.
20. Classify every hit into one of four categories, because the fix differs:
    - **Genuinely test-only** — delete it, or restructure so production supplies
      what the test needs. When a test cannot arrange the state it needs, the
      answer is a constructor or factory that takes that state, used by
      production too.
    - **A replaceable process-global** — a setter, a probe or a widened field that
      lets a test swap something process-wide. The finding is against the global, by
      *Scope a global before you swap it* in `~/.claude/guides/design.md`: a scope
      needs a named production caller, and a setter that stays states its restore
      obligation in its contract.
    - **A misnamed internal API** — it takes explicit arguments and returns a
      value, so it is already a coherent unit. Rename it to the concept, and
      write the full contract its test derives from.
    - **An incomplete lifecycle contract** — a class with `initialize()` and no
      way back has a missing half, tests or no tests. The fix is to name and
      document the teardown, not to delete the member.
21. **A constant is part of the contract if a Javadoc names it** via
    `{@value #X}` or `{@link Class#X}`; its visibility then follows the member
    whose Javadoc cites it. If no Javadoc names it, it is implementation, and a test that
    needs it is testing implementation — which is the finding. Visibility
    justified in a comment by a test ("package-private so the test can…") is the
    finding stated in the source.

---

## Axis 3: Correctness & Efficiency

Real defects in the production scope. This axis surfaces candidates that the
confirming agent checks against the code, so state confidence plainly.

**A concrete production bug outranks every other finding in this review.** Report
it first and say what a user would see.

### Correctness

1. **Logic errors** — wrong operator, wrong boundary (`<` where `<=` belongs),
   inverted condition, off-by-one, a loop that skips the last element, integer
   division where a rounding rule was intended.
2. **Null contracts** — a `@Nullable` value dereferenced without a check; a
   `@NonNull` parameter that some call site can reach with null; a null return
   the caller treats as a value. Recall that the project bans `Optional` and see
   `guides/conventions/null-handling.md`.
3. **The code disagrees with its own contract** — the Javadoc promises one thing
   and the body does another. Say which of the two is wrong about the domain; if
   it is the contract, that is a contract finding and must be stated explicitly
   rather than resolved by quietly rewriting the promise.
4. **Swallowed failures** — an exception caught and discarded, an error path that
   returns a plausible-looking default, a failure logged where the caller needed
   to know.
5. **Unsafe state** — shared mutable state touched from more than one thread, a
   collection published while still being built, an EDT-only object used off the
   EDT.
6. **Stringly-typed code** — a raw string where a constant or enum already
   exists. A typo in a string is a runtime defect the compiler would have caught.

### Efficiency

7. **Unnecessary work** — redundant computation, repeated file reads, the same
   value derived twice, N+1 patterns.
8. **Hot-path bloat** — new blocking work on startup, or in a per-render or
   per-event path.
9. **Unnecessary existence checks** — pre-checking that a file or resource exists
   before operating on it; operate directly and handle the failure.
10. **Memory and leaks** — unbounded structures, listeners and subscribers never
    removed, caches with no eviction.
11. **Overly broad operations** — reading a whole file when a portion is needed,
    loading every item to find one.
12. **Missed concurrency** — independent operations run sequentially where the
    surrounding code already runs work in parallel.

Redundant *state* — a cached value that could be derived, two fields that must
agree — is a Design finding, not one for this axis. Report it as a symptom and
say so.

---

## Axis 4: Test Conformance

Given the test scope and its production counterparts. Read
`guides/conventions/testing-common.md` in full, and
`guides/conventions/testing-unit.md` for the conventions; both are the source of
truth for what this axis enforces.

**This axis never counts branches, never asks what fraction of a method ran, and
never proposes a test in order to reach a line.** It asks two questions of the
suite, in this order: *should this test exist at all?* and only then *does it
exercise what the contract promises?*

A test earns its place only where the design cannot enforce the promise — a real
algorithm with logic worth checking, an invariant spanning several calls, or
behavior with a known-correct corpus. **A test of a guard no caller can reach, a
test of a state a type could make unrepresentable, and a permanent pin on one
historical bug input are all discard findings**, and the first two are handed up
to Design as the more useful form of the same finding.

If a method's contract is fully exercised and half the method never runs, that is
a question for the contract or a dead-code finding against production — never a
test finding.

### Mapping: does each test assert a contract case?

1. **Name the clause.** For every test in scope, identify the contract clause it
   asserts. A test that maps to no clause is a **discard** finding — including a
   test of a private helper's decomposition, a test pinning an implementation
   detail the contract promises nothing about, and a duplicate of a case already
   asserted elsewhere.
2. **A test whose name does not name its clause** is a rewrite finding. The name
   must state the condition and the promised outcome, not the method called and
   not the setup performed. A test that cannot be triaged later against a changed
   contract is a test nobody will dare delete.

### Derivation: was this written from the contract or from the code?

This is a distinct fault from the one above. A test can be aimed at a real
contract case and still assert a detail its author took from the method body. The
mechanical form of the check:

3. **Does every assertion correspond to a clause of the contract?** An assertion
   with no clause is one of two things: a promise missing from the contract, or a
   test written from the code. Say which you believe it is. See *Write from the
   contract, not from the code* in `guides/conventions/testing-common.md`.
4. **Tells of a test written from the body** — it pins an ordering, a format, a
   collection type, or an intermediate value the contract never mentions; it
   asserts the exact number of times a collaborator was called; it breaks on a
   pure refactor that changed no promise; it reproduces the implementation's
   arithmetic rather than the promised relationship.
5. **Tells in the arrangement** — the test reaches past the declaring class's
   public API to set up: reflection, a widened member, a package-private
   constructor that exists for it. Reaching past the public API to arrange is the
   same violation as writing the test from the body, and it is where the pressure
   actually comes from. Hand it to Design and to Contract & API rather than
   proposing a tidier accessor.

### Completeness: which promised cases have no test?

Judged against the contract's clauses, never against the implementation.

6. **A finite domain sampled instead of enumerated** — an enum, a small set of
   states, a pair of flags. All of them, via `@ParameterizedTest` with
   `@MethodSource` or `@EnumSource`, costs what picking two costs, and picking
   two is what leaves the third one broken.
6a. **A claimed enumeration nothing keeps true.** Distinct from 6, and invisible
    to it: the table is complete today, so nothing looks sampled, but the rows are
    hand-written literals, so adding a constant leaves the domain uncovered and
    the suite green. Wherever a test treats a domain as complete, the cases must
    come from `@EnumSource` / `values()` / a sealed hierarchy's permitted
    subclasses, or a separate assertion must pin the table's rows to the domain.
    Neither present is a finding against the test, not the contract. Where the
    domain is private, widening it is test-only surface and not the fix.
7. **A missing input class or extreme** — the contract names classes of behavior
   and their boundaries; each needs a representative, and the extremes need one
   each. Volume past that is cost without safety, so absence of a *third* example
   of the same class is not a finding.
8. **An invariant pinned as a table** — where the contract promises a property
   ("the outputs sum to the requested total", "every result is positive"), the
   test should assert the property across many representative inputs, not one
   expected output per input.
9. **A clause with no test is not automatically a gap.** Ask first whether the
   design already enforces it and whether any caller can reach it. Report it as
   missing only when the answer to both is no.

### Trustworthiness

10. **It can fail** — no assertions, assertions only against mocks, a tautology,
    `isNotNull()` on a value that cannot be null, or an assertion on a stubbed
    return value all pass regardless of the production code. A misconfigured
    fixture does the same thing more quietly: check that the arrangement actually
    reaches the case the test claims.
11. **No flakiness** — no dependence on timing, execution order, shared mutable
    state, the real clock, or the real filesystem.
12. **No order dependence**, except a class that shares one cumulative fixture
    and pins its order explicitly.
13. **Diagnostics** — a bare boolean assertion where an AssertJ matcher would
    localize the failure.
14. **MBassador subscribers** — a test that registers a non-persistent subscriber
    must unsubscribe it in an `@AfterEach` or a finally block, not at the end of
    a happy path. Weak references make the leak intermittent, which is worse.

### Level

15. **Wrong level** — the rubric is in `testing-common.md`. E2E proves *wiring*,
    one test per path, never per case; a behavior that can be asserted with the
    singleton mocked is not an e2e case. A trivial getter, a pure data holder, or
    pure display wiring is **none**.
16. This axis audits unit tests and never runs the e2e suite.

### Constants

17. **A production constant's literal redeclared in test code** is a finding. The
    question it raises is whether the contract should name the constant — not
    whether the field should be widened. See the constants rule in Axis 2.

### When a test strains

The honest finding is often about the production design, not the test. When a
test needs six mocks, or reaches into internals to arrange a scenario, or asserts
an intermediate value because the real outcome is unreachable, report it and hand
it up to Design. Never propose one more mock, one more accessor, or one more
setup helper.

And when the contract does not answer the question the test is trying to ask,
**the finding is against the contract** — not a licence to open the body.
