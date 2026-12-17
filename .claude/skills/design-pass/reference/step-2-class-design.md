## Step 2: Class design

**The findings agent writes the class design**, as *The findings agent* in
`SKILL.md` states, with `model: "fable"`.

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

**Stop when the step is committed**, as *The two stops* in `SKILL.md` states.
