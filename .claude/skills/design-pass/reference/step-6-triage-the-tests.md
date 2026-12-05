## Step 6: Triage the tests

**Read `guides/conventions/contracts.md` in full before you start**, because each
test is judged against the contract case it derives from.

**Inline.** Each existing test resolves against the floor in `design.md`, not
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
