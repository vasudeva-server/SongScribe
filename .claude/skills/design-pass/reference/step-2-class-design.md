## Step 2: Class design

**One fresh agent on the Fable model writes the class design.** Start it with
the `Agent` tool, `subagent_type: "general-purpose"` and `model: "fable"`, never
as a fork: the agent reads the system itself, and the main session reads none of
it, so the conversation that builds the design stays short.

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
- the output: `plans/design-pass-<pass>/findings-2.md`, with the parts that *What
  a findings document holds* names and nothing else — and no other file changed;
- that a finding on a later step's axis goes into its report, not into the
  document;
- that more than eight decisions means the system is still more than one: the
  agent then writes no document, and reports the systems it sees;
- an instruction to report and stop, not to widen the search, when something is
  not in the named places.

**Exactly one agent writes the design, and only the advisor check corrects it.**
When it returns, write its ID into the step's *Notes*, write each later-axis
finding of its report into the record's *Findings raised*, and run the gate. The
advisor of the check is a different agent from the one that wrote the design.

The agent reads every type of the system, and answers three questions:

1. **Does each concept in the system have exactly one type?** A type that is two
   concepts splits; two types that are one concept dissolve into one; a concept
   with no type at all is named here. Dissolving `KeyChange` into `Key` is the
   pattern, and it deleted the whole of a later step's work rather than adding
   to it.
2. **What varies?** That is what a hierarchy or interface is shaped around. What
   was deliberately *not* abstracted is a confirmation — an absence cannot be
   checked unless it is named.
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
one. Never invent a fork. Each item is decided on its own, and every step below is
derived from the answer — so a change here is made before step 3 begins, not
alongside it.

**Then the gate**, as *Running the gate* in `SKILL.md` states. No type is created,
split, dissolved or renamed until it is through.

**You build what the gate settled.** A question of the user about why the design
is what it is goes to the agent that wrote it, with `SendMessage`, by the ID in
the step's *Notes*, so the answer comes from the reasoning that produced the item
and not from your reconstruction of it. Where the agent does not answer, take the
answer from the item and the code, and tell the user that it comes from there. The
agent changes no production file at any point.

**Stop when the step is committed**, as *The two stops* in `SKILL.md` states.
