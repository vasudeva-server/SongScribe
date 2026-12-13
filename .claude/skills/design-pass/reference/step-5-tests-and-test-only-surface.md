## Step 5: Triage the tests, and fix test-only surface

**Read `guides/conventions/contracts.md` in full before you start**, because each
test is judged against the contract case it derives from, and a fix to test-only
surface can write a contract: for a renamed internal API, or for a setter's
restore obligation.

**Runs in one fresh agent**, as *Delegated steps* in `SKILL.md` states. **No
review gate and no findings document**, for the triage and for the surface
alike. Each *Findings raised* item tagged `**→ Step 5.**` is part of this step's
work.

### Triage the tests

**List every test class in the record's *Target***, with each method a test
derives from, before you sort anything. This step makes that list itself, from
the tree step 4 left.

Each existing test resolves against the floor in `design.md`, not
against a clause count:

- **keep** — it exercises a real algorithm, an invariant spanning several calls,
  or behavior with a known-correct corpus, and it can fail.
- **rewrite** — the case is real but the test is wrong about it: wrong level, a
  name that does not name the promise, assertions against mocks, an arrangement
  that does not reach the case, or several tests pinning one case a parameterized
  test states once.
- **discard** — a test of a guard no caller can reach, of a state a type now
  makes unrepresentable, of a private helper's decomposition, of an
  implementation detail the contract promises nothing about, or a duplicate.

Then **add only the cases the floor calls for and nothing asserts.** A clause
with no case is not automatically a gap; ask first whether the design already
enforces it.

**Settle all four dispositions together, then act on them with no review
gate.** A test kept, a test rewritten, a test discarded and a case added are four
dispositions of one list, and a discard and an addition are usually the same case
moving.

**A discard is a test whose kind cannot be named.** It fits none of the three
kinds, which is why it is going. A test you can justify only by naming a branch,
a guard or a private helper is a discard, whatever you meant it to check.

Two traps, both here:

- **Before writing any `@Test`, ask whether it will sit beside a same-shape
  sibling.** If yes, both are rows in one `record` case table from the first case.
  A varying lambda does not disqualify a case; only a varying *assertion* does.
- **Do not claim "enumerated in full" unless something fails when the domain
  grows.** Drive cases from `@EnumSource` / `values()` / a sealed hierarchy, or
  assert that the table's rows are exactly the domain — a hand-listed table can
  carry that claim for domains it never actually checks.

**Snapshot per test class or per coherent group.**

### Fix test-only surface

Read the tree the triage left: a discarded test takes its reason for a
production member with it, so surface that exists only for tests is counted
after the discards, not before.

Each finding is one of four kinds, and the kind decides the fix:

- **Genuinely test-only** — delete it, or restructure the code so that production
  uses it too.
- **A replaceable process-global** — a setter, a probe or a widened field that
  lets a test swap something process-wide. The first architecture to consider is
  a stack of instances plus an `AutoCloseable` scope, per *Scope a global before
  you swap it* in `design.md`, and **naming the production caller that justifies
  it** is what tells a real scope from a test-only injection point in better
  clothes. When the whole set of conditions there does not point at a stack, a
  setter is the answer instead, and it states its restore obligation in its
  contract — `MessageCenter.setErrorHandler` is the worked example: the policy
  is process-wide, has no bounded lifetime, and has no owner to move to.
- **Misnamed internal API** — it takes arguments and returns a value and is
  already a coherent unit. Rename it to its concept and write its contract.
- **Lifecycle** — a class with `initialize()` and no way back has an incomplete
  lifecycle contract, tests or no tests. Follow `guides/conventions/lifecycle.md`
  and the `Disposable` interface.

**Reflection into production internals is the same violation**, not an escape
from it. When a test cannot arrange the state it needs, the answer is a
constructor or factory taking that state, used by production too.

**Name the kind before you make the fix** — the kind is the argument, so a fix
you cannot assign a kind to is not one of these four and is a finding for the
record instead. For a scope, name the production caller that justifies it.

**Snapshot.**
