## Step 2: Class design

**One fresh agent on the Fable model writes the class design.** Start it with
the `Agent` tool, `subagent_type: "general-purpose"` and `model: "fable"`, never
as a fork: the agent reads the system itself, and the main session reads none of
it, so the conversation that later resolves the review stays short.

The prompt gives:

- the absolute working directory, and the repo-relative path of every production
  and test file in the record's *Target*;
- `plans/design-pass-<pass>/findings-1.md`, where the pass has one, whose
  **Decision:** lines settle what this system owns, and the record's *Findings
  claimed* as work this pass already owns;
- the doctrine to read first: `~/.claude/guides/design.md`,
  `.claude/skills/design-pass/SKILL.md` from *One system per pass* through *What
  a findings document holds*,
  `.claude/skills/design-pass/reference/step-2-class-design.md`, and each
  `guides/` file that covers the subsystem;
- *"Read `.claude/rules/ide.md` and follow it for all Java exploration and
  refactoring."*, with Serena's `jet_brains_*` tools named explicitly;
- the output: `plans/design-pass-<pass>/findings-2.md`, with *Decisions* and
  *Confirmations* and nothing else — and no other file changed;
- that a finding on a later step's axis goes into its report, not into the
  document;
- that more than eight decisions means the system is still more than one: the
  agent then writes no document, and reports the systems it sees;
- an instruction to report and stop, not to widen the search, when something is
  not in the named places.

**Exactly one agent, and its design is not reworked before the review**, except
for what the advisor check corrects. When it returns, write its ID into the
step's *Notes*, write each later-axis finding of its report into the record's
*Findings raised*, and end the session as *The advisor check* in `SKILL.md`
states. Do not read the target to test the document: the check session reads the
code each item names, and it is the one that has room to.

**A design you disagree with is added to its item** during the advisor check,
with your structure beside the agent's, so the advisor tests both and the user
decides where both are sound.

The agent reads every type of the system, and answers three questions:

1. **Does each concept in the system have exactly one type?** A type that is two
   concepts splits; two types that are one concept dissolve into one; a concept
   with no type at all is named here. Dissolving `KeyChange` into `Key` is the
   pattern, and it deleted the whole of a later step's work rather than adding
   to it.
2. **What varies?** That is what a hierarchy or interface is shaped around. What
   was deliberately *not* abstracted is a confirmation — an absence cannot be
   approved unless it is named.
3. **Which type owns each invariant that no type carries today?** A validated
   record whose domain is a known finite set, a primitive that could be
   transposed with a sibling, a mode-selecting boolean, a constructor that can
   build an unusable instance. The answer names the owner only: step 3 decides
   the form. Making an invariant unrepresentable on the wrong type moves the
   runtime check rather than retiring it.

It also names **every dead member** it meets — state nothing reads, a member
with no production caller — as a confirmation, with the query that shows it.

**Where the answer is "the types are wrong", this is the architecture gate** in
`design.md`: a diagram sized to the work, and the forks where more than one
structure is sound, with what each buys and costs. Each fork is a decision. A
fork where only one structure has no real downside is not a fork: it is a
confirmation that states that structure, and the con that rules out each other
one. Never invent a fork to give the user something to choose. Each item is
decided on its own, so the user can still refuse or change any of them. The
decision is theirs, and every step below is derived from the answer — so a change
here is made before step 3 begins, not alongside it.

**Then the review gate: stop, advisor check in a new session, open, review,
resolve.** No type is created, split, dissolved or renamed until it is through.

**You resolve the review and you build what it approved.** A mark that asks why
the design is what it is goes to the same agent with `SendMessage`, by the ID in
the step's *Notes*, so the answer comes from the reasoning that produced the item
and not from your reconstruction of it; you give that answer in the terminal.
Where the agent does not answer, take the answer from the item and the code, and
tell the user that it comes from there. The agent changes no production file at
any point.
