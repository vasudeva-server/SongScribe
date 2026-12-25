## Step 7: Review

**The pass cannot review itself.** Every agent above read the documents of the pass, and
took its design from them, so a fault in them survives each check. This step hands the
whole tree to reviewers that do not know what the pass believed, while
the record and the findings documents still exist to explain it. It comes before the gates of step 8, so that they run once, on the tree
that the fixes of the review left.

**The review is `/check` in pass mode, and this session runs it.** Its reviewers are fresh
agents in a workflow, and they get none of the documents of the pass. This session has
read none of the code, so it settles the findings with no design of its own to defend.
Never review the tree yourself. The user can run `/check` again at any time.

### Settle the domain promises first

**The checking agent of steps 4 to 6 deleted each entry of the record's *Domain promises
decided* that an earlier decision settles.** When no entry is left, do not mention
promises, and run the review.

**Ask the user about each entry that is left**, in one round, for accept, correct
or reject. Leave the mark first that *Messages to the user* in `SKILL.md` states. Steps
4 through 6 ran with no gate, so every promise on that list is a
judgment about notation that nobody confirmed, and the tests of step 5 already
agree with it. Write each answer into *Settled promises* in
`plans/design-pass-register/settled-promises.md` as soon as the user gives it, and
into the entry, in the words of the user. Then delete the mark, and snapshot.

**A corrected or rejected promise changes the Javadoc and the tests derived from it
before the review reads them.** Run `workflows/build.js` with `steps` `"7"`, and one of
the `corrections` for each such entry, which names it in *Domain promises decided*.

**Commit what the answers changed**, the record and *Settled promises* included. The
review reads commits, and it refuses to start in a tree that is not clean. An answer that
no commit holds is one that a resume builds first.

### Run the review

**The state of the files decides where to start:**

- **The *Notes* of this step hold a result** — do what *When the review is complete*
  states.
- **`plans/check-findings.md` exists** — a review is open. Follow
  `.claude/skills/check/SKILL.md` as below, with `continue` as `$ARGUMENTS`.
- **Otherwise** — start one.

**Read `.claude/skills/check/SKILL.md` and follow it in this session**, with `--pass
<row>` as `$ARGUMENTS`. Where the row holds several numbers, `<row>` is the
first. Write nothing into the record before that, because the review needs a clean tree.

**How its questions reach the user.** No agent of the review asks. The confirming agent
writes each question into `plans/check-findings.md`, and a fix agent returns one as a
`DECISION`. A workflow is then at its end, so this session asks the user itself, with
AskUserQuestion, all in one round, as *When you ask the user* in that skill states. It
waits for the answer, writes it into `plans/check-findings.md` and into *Settled
promises*, and goes on in the same turn with Phase 3, or with the next run of the fixes.
The file is the mark of an open question, so write no *waits for the user* into the
record: its **Status** line says `Open questions` until the fixes are written. A question
in Phase 4 has no such status. Leave the mark in the *Notes* of this step for it.

**Everything else in the review goes on with no stop and no message**, its fixes and its
commit included.

### When the review is complete

The review ends with its commit. The user can also have run `/check --pass <row>` alone,
and then run `/design-pass <row>`, or `/design-pass <row> check-passed`. Confirm three
things:

- `git status` shows a clean tree. Where only the commit of the review is missing, have
  it made;
- `plans/check-findings.md` does not exist;
- the *Notes* of this step hold the result of the review. With `check-passed`, the
  user's statement takes the place of a result that is not there.

**When one of them does not hold, the review is not complete.** Go back to *Run the
review*. When a change in the tree has no explanation, say so in one line, and stop.

**When all hold, go on with no stop:**

1. Read the result. **A finding that it leaves open against the pass's own work is
   fixed here**, with `workflows/build.js`, `steps` `"7"` and the finding as one of the
   `corrections`, while the findings documents still give the reason for the design. It
   is never carried forward to the register, and never recorded as something a later pass
   owns.
2. Confirm that each decision of the user that the result names has its line in
   *Settled promises*.
3. Mark the step ✅, and keep in its *Notes* only what the report of step 9 needs
   from the result. Snapshot. The commit of step 8 holds the mark.
4. Go on to step 8.
