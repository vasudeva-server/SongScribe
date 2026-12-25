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

**Pixels are compared, never looked at.** Whether a pass changed what the app
draws is a computation, so never ask the user to look for a regression. Commit
the pass's code first, then run this yourself, without asking:

```bash
./scripts/compare-rendering.sh "$(git merge-base develop HEAD)"
```

When the fixtures hold none of the marks that the pass changed, add a fixture
that holds them, or name a folder of songs that does with `--songs=<folder>`.
Judge each line of the report:

- **An image differs, and the pass did not intend it**: it is a regression. Find
  the cause and fix it.
- **A strip paints outside its clip**: it is a defect, also when the base has it.
- **An image differs because the pass intended it**: it goes to the user, as
  below.

The script renders the page only. For a changed overlay, dialog or icon, an e2e
test paints the component into an image and checks its pixels, as
`guides/conventions/testing-e2e.md` states.

**Only an intended change goes to the user**, as a question about how the app
must look. Send the two images of one song that shows it, from
`build/compare-rendering/base` and `build/compare-rendering/current`, and say
where in them to look and what changed. Wait for the answer. With no intended
change, ask nothing: mark 7b ✅ when the comparison and the e2e tests pass.

**Commit after each gate**, and mark 7a and 7b separately. The visual gate can
wait for an answer of the user, so a resume has to be able to see that the suite
is through and the question is not.

**Stop when both gates are committed**, as *The two stops* in `SKILL.md` states.
