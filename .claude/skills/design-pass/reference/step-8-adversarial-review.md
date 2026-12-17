## Step 8: Adversarial review

**The pass cannot review itself.** Every step above was decided, executed and
re-read by the same reader, so a fault that survived the writing survives the
reading. This step hands the whole tree to a reviewer that did not write it, and
it is the last thing that happens while the record and the findings documents
still exist to explain what the pass believed.

**The user runs the review. Ask, and wait.** What review, and how, is theirs;
the pass does not choose it and does not stand in for it — a review you perform
yourself is the same reader again, which is the thing this step exists to get
past. State that the pass is at its adversarial review, name what changed and
which packages the change reaches, say that `/design-pass <pass> check-passed`
continues the pass when the review passes, and stop there.

**Before you hand over the list, repeat the searches of *Settled* in
`classification.md` for each entry yourself**, and delete each entry that an
earlier decision settles or that has no alternative. The agent of step 4 searched
once, and the user must never see a question that they already answered. When no
entry is left, do not mention promises.

**Hand over the record's *Domain promises decided* with that statement.** Steps
4 through 7 ran with no review, so every promise on that list is a judgment
about notation that nobody confirmed, and the tests of step 5 already agree with
it. Ask for accept, correct or reject on each entry. A corrected or rejected
promise is a finding like any other below: the Javadoc and the tests derived
from it change in this step. Write each answer into *Settled promises* of
`plans/design-pass-register.md` as soon as the user gives it, with each other
decision about how the app acts that the user makes in the review. Waiting is the whole step;
nothing else in the tree moves while it runs.

**Every finding gets an answer, and the answer lands here.** A finding against
the pass's own work is fixed in this step, while the reason for the design is
still in hand — never carried forward to the register, never left for close out,
never recorded as something a later pass owns. A finding you judge wrong goes to
the advisor with your reason, and the advisor settles it; you do not dismiss one
on your own reading, which is the reading the review exists to check. Tell the
user which findings were refused, and why. A finding that lands
outside the target is still a finding, on the terms in *Things that stay true
throughout*.

**Commit the fixes, and ask for the review again.** A round that changed
code has not been reviewed. Rounds are cheap against a pass that has just
restructured a subsystem.

**The step is complete only when the user says the review passed.** Not when the
findings are fixed, not when you believe they are — when they say so, in a reply
or with the `check-passed` argument, which step 0 states. Until then
step 9 does not begin: it deletes the record and every findings document, and a
review still open is work those documents are the memory of.
