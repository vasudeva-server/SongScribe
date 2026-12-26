## Step 8: The suite gate and the visual gate

**The gates run once, on the tree that the fixes of the review left.** A fix that a
gate needs is made here and is not reviewed again.

**The main session runs the tests, and the step 8 agent reads and changes the code.**
`agents.md` states the work of that agent under *The step 8 agent*. Launch it when the
first job for it comes, with the `Agent` tool, `subagent_type: "general-purpose"`. Its
prompt gives the absolute worktree path, the pass, *"Read
`.claude/skills/design-pass/reference/agents.md`. Your role is The step 8 agent in it.
Follow its section and What every agent reads first."*, and the job. Send it each later
job with `SendMessage`, and launch a fresh one when it does not answer. The jobs are a
failure, the surfaces, and the report of the comparison. Settle a question in its reply by
*Who Decides* in `~/.claude/rules/base.md`.

**The suite gate (8a) comes first.** Every commit and snapshot in steps 2 through 6
builds and runs the classes it touched, or that state is unverified, and the review
only compiles its fixes. This is the **full-suite gate**, and it is two runs in a
fixed order.

**First run the target's own classes yourself**:
`./scripts/test.sh <the target's test classes>`, which builds both trees
itself. Have the agent fix every failure before you go on: give it the names of the tests
and the paths of their result files, not the output. Then run the failed classes again, so the whole-suite run is not spent
on a failure the target's own tests already show. Skip this run when the *Notes* of
step 5 say that the target has no test class and the review added none.

**Then run the whole unit suite yourself, without asking**:
`./scripts/test.sh unit`. A contract or type change here can break a caller in
another package, which is what the whole suite is for. This gate runs it
whatever the number of affected tests.

Never rerun a failure with extra flags, and never assume a failure is
pre-existing. **A failing test means one of three things — code, test, or
contract** — and weakening a contract to reach green is legitimate only when the
contract was wrong about the domain, stated explicitly, never decided silently.

**Then the visual gate (8b).** A green unit suite says nothing about what the app
does or draws. Give the agent the job of the surfaces. For each member that the pass or
the review moved or changed, it follows the callers, with `ide_find_references`, out to
the surface a person uses, and sorts each surface into one of two kinds.

**Behavior goes to an e2e test, never to the user.** Behavior is what an e2e
test can assert: what an action, a key, a drag or a dialog does to the song,
what undo and redo restore, what a hover selects, what the status bar says,
what a file holds after a load. For each such surface:

- **An e2e test already covers it**: it is *affected* by the definition in
  `.claude/rules/development.md`, and it runs.
- **No e2e test covers it**: the agent writes one, by
  `guides/conventions/testing-e2e.md`, and it runs.

**Only the main session runs e2e tests**, by the e2e rules of
`.claude/rules/development.md`: new tests first, in
a run of their own, then the affected ones. A failure goes to the agent, like one of the
suite. Write the count of revisions for each failed e2e test into the *Notes* of 8b,
because *Stop on an e2e test after two failed revisions* there holds across agents. A surface that no UI reaches yet is
not on either list.

**Only one e2e run goes at a time across all worktrees**: `./scripts/test.sh e2e`
waits while a run in another worktree holds the lock, so run it in the background,
and never start it a second time because it waits.

**Pixels are compared, never looked at.** Whether a pass changed what the app
draws is a computation, so never ask the user to look for a regression.

**The comparison runs only when the caller walk reaches a drawing package**:
`layout`, `engraving`, `shape`, `font` or `ui/renderer`, from a member that the pass
or the review changed. A changed member of one of these packages reaches it.
Otherwise write *no drawing package reached, no comparison* into the *Notes* of 8b,
and skip it. Run it yourself, without asking. It includes the uncommitted changes
of the tree:

```bash
./scripts/compare-rendering.sh "$(git merge-base develop HEAD)"
```

When the fixtures hold none of the marks that the pass changed, the agent adds a fixture
that holds them, or names a folder of songs that does, for `--songs=<folder>`.
The agent judges each line of the report:

- **An image differs, and the pass did not intend it**: it is a regression. The agent
  finds the cause and fixes it.
- **A strip paints outside its clip**: it is a defect, also when the base has it.
- **An image differs because the pass intended it**: it goes to the user, as
  below.

The script renders the page only. For a changed overlay, dialog or icon, an e2e
test paints the component into an image and checks its pixels, as
`guides/conventions/testing-e2e.md` states.

**Only an intended change goes to the user**, as a question about how the app
must look. Show the two images of one song that shows it, from
`build/compare-rendering/base` and `build/compare-rendering/current`, and say
where in them to look and what changed. Wait for the answer. With no intended
change, ask nothing: mark 8b ✅ when the e2e tests pass, and the comparison where it
runs.

Send both images with `SendUserFile` and `display` `render`. Where that tool is
deferred, load it with `ToolSearch`. Where the session does not have it, give both
paths and offer to `open` them. Run `open` only when the user says yes.

**Mark 8a and 8b separately, and snapshot after each.** The visual gate can wait for
an answer of the user, so a resume has to be able to see that the suite is through
and the question is not.

**When both gates are ✅, commit once, and go on to step 9** with no stop.
