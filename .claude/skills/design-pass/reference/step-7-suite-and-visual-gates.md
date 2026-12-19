## Step 7: The suite gate and the visual gate

Every commit and snapshot in steps 2 through 6 builds and runs the classes it
touched, or that state is unverified. This step is the **full-suite gate**, and
it is two runs in a fixed order.

**First run the target's own classes yourself**:
`./scripts/test.sh <the target's test classes>`, which builds both trees
itself. Fix every failure before you go on, so the whole-suite run is not spent
on a failure the target's own tests already show.

**Then run the whole unit suite yourself, without asking**:
`./scripts/test.sh unit`. A contract or type change here can break a caller in
another package, which is what the whole suite is for. This gate runs it
whatever the number of affected tests.

Never rerun a failure with extra flags, and never assume a failure is
pre-existing. **A failing test means one of three things — code, test, or
contract** — and weakening a contract to reach green is legitimate only when the
contract was wrong about the domain, stated explicitly, never decided silently.

**Then the visual gate.** A green unit suite says nothing about what the app does
or draws. For each member the pass moved or changed, follow its callers, with
`ide_find_references`, out to the surface a person uses, and sort each surface
into one of two kinds.

**Behavior goes to an e2e test, never to the user.** Behavior is what an e2e
test can assert: what an action, a key, a drag or a dialog does to the song,
what undo and redo restore, what a hover selects, what the status bar says,
what a file holds after a load. For each such surface:

- **An e2e test already covers it**: it is *affected* by the definition in
  `.claude/rules/development.md`, and it runs.
- **No e2e test covers it**: write one, by `guides/conventions/testing-e2e.md`,
  and run it.

Run them by the e2e rules of `.claude/rules/development.md`: new tests first, in
a run of their own, then the affected ones. A surface that no UI reaches yet is
not on either list.

**Pixels go to the user.** Only what no test in this repo asserts goes on the
checklist: text shifted by a fraction of a pixel, a box clipped at one edge, a
label that stopped centering. Each line names what to open, what to look at, and
what a regression looks like there. A pass that re-points a glyph-ink query
writes "volta bracket labels — the number sits inside the bracket, not clipped at
its right edge", not "check rendering". A line a person cannot act on without
reading the diff is not on the list, and neither is a line that an e2e test can
assert.

**Ask the user to run the checklist, and wait** — the application is never
launched without their permission. If the pass moved no measurement, geometry or
rendering call site, there is no checklist: mark 7b ✅ when the e2e tests pass.

**Commit after each gate**, and mark 7a and 7b separately. The visual gate can
sit open for a long time — it needs a person at the application — so a resume has
to be able to see that the suite is through and the eyes are not.

**Stop when both gates are committed**, as *The two stops* in `SKILL.md` states.
