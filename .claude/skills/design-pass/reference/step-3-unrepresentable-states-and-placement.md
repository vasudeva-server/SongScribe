## Step 3: Make illegal states unrepresentable, and place every operation

**The findings agent writes the findings**, as *The findings agent* in `agents.md`
states, and the building agent builds what the gate settled. **Where step 2
changes no type, the agent of step 2 does this step in the same run**, as *Go on to
step 3 in the same run* in
[step-2-class-design.md](step-2-class-design.md) states, and its answers are in
`findings-2.md`. The tree and the **Decision:** lines of step 2 that this document
names are then the tree that the agent reads and the items that it wrote. A member
that an item of step 2 deletes counts as deleted.

**This comes before any contract is written**, because every invariant a type
carries is a contract clause that never has to be written and a test that never
has to exist.

The step asks two questions of the type set step 2 settled — what each type can
carry, and which type owns each operation — and both go to one gate, because
both are answered from the same type set and an operation is often placed on a
type the first question introduces.

### What the step reads

**Read every type of the system in the tree step 2 left**, and find there:

- **every guard**, with the callers that can actually produce the value it
  rejects, from `ide_find_references`;
- **every `@Nullable`**, with which of the three answers in `design.md` applies;
- **every invariant that no type carries**, on the owner that step 2's
  **Decision:** lines name.

No earlier document lists these. Step 2 moved the code, so the tree is the one
place that holds them as they are.

### What a type can carry

In this order:

1. **Closed enums** where the domain is a known finite set currently guarded by a
   validating constructor.
2. **Wrapper types** for interchangeable primitives a call site could transpose.
3. **Enums** replacing mode-selecting booleans and bare ints.
4. **Boundary conversions** — a file, network or UI edge that validates and then
   passes a raw value inward converts instead, so no layer below can hold an
   unproven one.
5. **Constructor validation** only where a closed type is not possible.

### Which type owns each operation

Domain-defined operations move onto the type that owns them — statable without
naming any caller, named as a verb on its arguments. A `*Utils` or `*Helper`
static bag in the target is a finding: its contents are redistributed to the
types owning the invariants, and anything left that names no owner **goes back
to step 2** — a concept with no type is a class-design decision, not something
this step can place, so it is a decision, asking which
type the concept wants, rather than a move you invent an owner for.

### The findings document

`plans/design-pass-<pass>/findings-3.md`, or the second heading of `findings-2.md`,
in the form *What a findings document holds* in `agents.md` states. Each type change and each move is a design change,
so every one of them is **its own item**: a decision where every sound structure
has a real con, and a confirmation otherwise.
A type change states file and line and the correct structure concretely. A move
states what moves, to which type, and the invariant that type owns which makes
it the owner. Never bundle two items, because the advisor can then refuse one
only together with the other.

**Every guard and every `@Nullable` the step found is in the document once**: in
the item that retires it, or as a confirmation that it stays, with the reason.
A guard no production caller can reach is a confirmation that deletes it.

**A move onto a type that this document itself proposes names that item.** The
move is then decidable only together with the type, and the item says where the
operation goes if the type is refused. A move with no such answer is the
ownerless case above.

**The findings of this step lead with two counts.** How many guards the proposal retires —
`@Nullable` among them — and how many types it introduces to carry an invariant
the code currently checks at runtime. That pair is the yield of the proposal:
every guard retired is a runtime check the compiler now makes instead, and a
proposal that introduces types without retiring guards has added structure
without moving anything. Each count names the items it comes from.

**Then the gate**, as *Run a gated step* in `SKILL.md` states. Nothing is created
and nothing moves before it. Only what survives it is built, **types first, then
moves** — and then the guards the types retired are deleted, with the tests that
were pinned to them.

**This is the last check until the review of step 7.** Steps 4
through 6 decide and execute on their own, so a type or placement question left
open here is not asked again before the whole tree is reviewed.

**Snapshot per change or per coherent group.**

**When the step is built and checked, the main session has steps 1 to 3 committed
together**, and goes on to step 4 in the same turn.
