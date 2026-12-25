## Step 2: Class design

**The findings agent writes the class design**, as *The findings agent* in
`agents.md` states. `workflows/gate.js` runs it on `fable`.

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

### Go on to step 3 in the same run

**When no item creates, splits, dissolves or renames a type, the agent goes on and
answers the questions of step 3**, as
[step-3-unrepresentable-states-and-placement.md](step-3-unrepresentable-states-and-placement.md)
states. A decision or a question for the user counts by each structure that it
offers: where one of them changes a type in that way, the agent stops after
step 2.

- The answers go into the same file, `findings-2.md`. The document has two
  headings, *Class design* and *Unrepresentable states and placement*, and each
  one holds the parts that *What a findings document holds* in `agents.md` names.
- The limit of eight decisions covers the whole document.
- There is no `findings-3.md`. The document has one gate and one build, as
  *Run a gated step* in `SKILL.md` states, and steps 2 and 3 are marked ✅ together.

**When the gate settles an item with a structure that changes a type after all**, the
second heading rests on a type set that no longer holds. This can come from the advisor
or from an answer of the user, so the building agent looks for it before it builds. It
deletes that heading and what it holds from the document, sets the *Gate* of step 3 back
to ⏳, and builds step 2 alone. Step 3 then runs on its own.

### The gate

**Then the gate**, as *Run a gated step* in `SKILL.md` states. No type is created,
split, dissolved or renamed until it is through.

**When the step is built, the building agent snapshots.** The pass goes on with no stop
and no message: to step 3, or, where the document holds both steps, to the commit of step
3.
