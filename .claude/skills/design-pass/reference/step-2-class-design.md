## Step 2: Class design

**One fresh agent on the Fable model writes the class design.** Start it with
the `Agent` tool, `subagent_type: "general-purpose"` and `model: "fable"`, never
as a fork: everything the design is
argued from is in the inventory, and an agent that works from the document alone
proves the document is enough for the reviewer too. Before you start it, write
into `findings-1-2.md` any fact the design depends on that only this
conversation holds.

The prompt gives:

- the absolute working directory, and the repo-relative path of every production
  and test file in the target;
- `plans/design-pass-<pass>/findings-1-2.md` as the inventory to argue from, and
  the record's *Findings claimed* as work this pass already owns;
- the doctrine to read first: `~/.claude/guides/design.md`,
  `.claude/skills/design-pass/reference/step-2-class-design.md`, and each
  `guides/` file the inventory names for the subsystem;
- *"Read `.claude/rules/ide.md` and follow it for all Java exploration and
  refactoring."*, with Serena's `jet_brains_*` tools named explicitly;
- the output: *What needs deciding*, written into `findings-1-2.md` beneath the
  inventory, in the form *The review gate* in `SKILL.md` states — and no other
  file changed;
- an instruction to report and stop, not to widen the search, when something is
  not in the named places.

**Exactly one agent, and its design is not reworked before the review.** Read
what it wrote against the inventory. A claim the code contradicts is corrected
with file and line; a design you disagree with is added as its own item, with
your structure beside the agent's, so the user decides between them.

The agent answers three questions against step 1's inventory:

1. **Does each concept in the target have exactly one type?** A type that is two
   concepts splits; two types that are one concept dissolve into one; a concept
   with no type at all is named here. Dissolving `KeyChange` into `Key` is the
   pattern, and it deleted the whole of a later step's work rather than adding
   to it.
2. **What varies?** That is what a hierarchy or interface is shaped around. What
   was deliberately *not* abstracted is stated too — an absence cannot be
   approved unless it is named.
3. **Which type owns each invariant step 1 found uncarried?** That answer is
   step 3's input. Making an invariant unrepresentable on the wrong type moves
   the runtime check rather than retiring it.

**Where the answer is "the types are wrong", this is the architecture gate** in
`design.md`: a summary, a diagram sized to the work, and the two or three forks
with what each buys and costs. A single coherent proposal leaves the user
nothing to do but agree. The decision is theirs, and every step below is derived
from the answer — so a change here is made before step 3 begins, not alongside
it.

The three answers and the architecture gate are the agent's *What needs
deciding*. **Then the review gate: open, review, resolve.**
No type is created, split, dissolved or renamed until it is through.

**You resolve the review and you build what it approved.** A mark that asks why
the design is what it is goes to the same agent with `SendMessage`, so the
answer comes from the reasoning that produced the item and not from your
reconstruction of it; you give that answer in the terminal. The agent changes no
production file at any point.
