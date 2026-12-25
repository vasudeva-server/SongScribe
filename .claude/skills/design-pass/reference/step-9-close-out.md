## Step 9: Close out

**First do what the register's *Lanes* states for a close out**: the register on
this branch must hold each close out that `develop` holds.

**Harvest, and delete the record** — `plans/design-pass-register.md` states
why under *The record is working memory*. **The main session makes the harvest**,
from the record, the findings documents, and the messages and the file lists of the
commits of the pass, with no findings agent, no document and no gate. It reads the
findings documents whole here, and still no source file. A fact about the code comes from
one fresh agent. Three things leave the record first:

1. **Anything a later pass owns** goes to *Carry-forward findings* in
   `plans/design-pass-register/carry-forward.md`, tagged with the row that owns
   it — `**→ Pass 7.**` — with file and line, and stated so a reader who never saw
   this pass can act on it, because that reader can never ask what it meant. **A
   decision of this pass that a later row's work depends on is such a finding**:
   the row's own findings documents are deleted below, so the outcome a sibling
   row builds on — a type this pass introduced or refused — is carried by the
   register. Where the
   owning row may never be scheduled, tag the track that will actually reach the
   code instead. Nothing speculative, and nothing this pass could have fixed
   itself: a finding inside the pass's own reach is fixed here, by the step 8 agent, while
   the documents still hold the reason for it.
2. **A change to a subsystem's membership, entry point or cross-type rules**
   goes to its file in `guides/subsystems/`, written in this pass rather than
   promised to a later one. Structure goes nowhere: the Serena tools give it.

3. **Each decision of the user about how the app acts**, in any step of the pass,
   goes to *Settled promises* in `plans/design-pass-register/settled-promises.md`,
   one line for each. Confirm that each answer of the user in the record and in the
   findings documents has its line. A decision that is not there is one that a later
   pass asks again.

**Ask the advisor only about a carry-forward item whose owner row is in doubt**, in
one prompt for all such items, as *The advisor* in `~/.claude/rules/base.md` states.
With no such item, ask nothing.

Then move the names in the row's *Where* column, and each type the pass added,
to the *Reviewed* list in `plans/design-pass-register/reviewed.md`, leaving out a
type that no longer exists, and delete the row from
`plans/design-pass-register.md`. In the *Notes* cell of each row that waited only for
this pass, write *Independent*, as the register states under *What a Notes cell
holds*. **Delete `plans/design-pass-<pass>/` entire** — the record and every findings
document go together, they are working memory on the same terms, and everything in
them that outlives the pass has just been harvested. Any execution plan a step took goes with them, from wherever
`/make-plan` put it. **Delete `plans/check-findings.md` too, when it exists.** The
register, the findings and the deletions are one change, and step 9's commit holds them.

### Prepare the merge

**Do this after step 9's commit and before the report**, and again when the session that
started this one says that `develop` changed. The IDE project closes after this, so
everything that can need the IDE is complete here.

1. Delete `plans/check-findings.md` when it exists, and commit the deletion when Git tracks
   the file. Confirm that `git status --porcelain` shows nothing.
2. Run `git rebase develop` in this worktree. When `develop` holds nothing new, it changes
   nothing: go on to the report.
3. **Resolve each conflict, and complete the rebase.** Resolve the register, `reviewed.md`
   and `carry-forward.md` in this session: keep the close out of each pass. For any other
   file, one fresh agent resolves the conflict, and keeps what both sides intend. Ask the
   user only when the two sides disagree about how the app must act. Continue with
   `GIT_EDITOR=true git rebase --continue`. Never skip a commit.
4. Run `./scripts/test.sh unit` on the rebased tree. Have the step 8 agent, or a fresh
   agent in its place, repair a failure, and commit the repair.
5. Repeat from item 1 until `git merge-base --is-ancestor develop HEAD` succeeds.

### Report

Report: what the types now carry that runtime checks used to — with step 3's
two counts as they actually landed — what the contracts turned out to promise,
what the advisor and the review changed about what you proposed, and anything you
carried forward. Report no fixed defect, as *Messages to the user* in `SKILL.md`
states.

**The report ends the pass.** Do not merge the branch of the pass, and do not ask
the user whether to merge it, push it or open a pull request. The session that started
this one merges the pass, as [merge-the-pass.md](merge-the-pass.md) states. Where no
session started this one, end the report with the commands of items 3 and 4 of that
file, for the user to run in this worktree. When this session prepared the merge again,
do not repeat the report: say in one line that the pass is ready to merge.
