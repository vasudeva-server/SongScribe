## Step 1: Map the row

**Name the systems the row holds, and nothing else.** A system is a set of types
that only make sense together: its types have their own invariants and their own
reason to change, as `plans/design-pass-register.md` states under *The unit is a
system, not a package*. The map is what keeps every later gate to one system, so
it is written for every row, marked *(undecomposed)* or not.

**Delegatable when the row is a whole package** — one agent, or one per
subpackage if it is large. **A row naming a handful of types is never delegated**;
it is small enough to read directly, and a subagent's summary of it costs more
than the files. A subagent prompt must bound the search surface: absolute working
directory, repo-relative paths for every directory to examine, Serena's
`jet_brains_*` tools named explicitly, and an instruction to report and stop
rather than widen the search. Include *"Read `.claude/rules/ide.md` and follow it
for all Java exploration and refactoring."*

The read answers three questions:

1. **Which systems does the row hold?** For each: a name, its production types,
   and the test classes whose subject is one of them.
2. **In what order are they taken?** Each system after whatever it takes its
   types from, and before whatever consumes it — the rule the register states
   for rows.
3. **Which state or operation has no clear owner among them?** A field one
   system holds and another writes, a rule two systems each keep half of. Each
   is a question about a boundary, and no pass over one system can see it.

**The map records no other fact.** A guard, a `@Nullable`, a type that fails to
carry an invariant — each belongs to the step that acts on it, and that step
finds it in the tree it reads. A fact noted here is stale by then.

### One system, and no question

Write the three answers into the step's *Notes* in one line, mark the step and
its *Gate* ✅, and go on to step 2. There is no document and no review.

### More than one system, or a question

Write `plans/design-pass-<pass>/findings-1.md`, in the form *What a findings
document holds* in `SKILL.md` states:

- **Decisions** — each ownership question of the third answer, and each
  boundary between two systems where more than one cut is sound.
- **Confirmations** — the systems, each with its types and tests, and their
  order, with the dependency that fixes each position.

**Then the review gate: stop, advisor check in a new session, open, review,
resolve.** The boundaries are the first decision of every pass the row becomes,
so nothing is split before the review settles them.

### After the gate: split the row

Where the map names more than one system:

1. **Rewrite the register row** as one row per system, in the map's order, with
   the *Where* column of each naming its types. Mark the first one 🔄 and the
   rest ⏳. **A split suffixes; it never renumbers**: row `14` becomes `14a`,
   `14b`, `14c`, and a suffixed row that splits again suffixes again, `14b1`,
   `14b2`. A row number is permanent identity — carry-forward findings are
   tagged with it by passes that are over and cannot be asked what they meant.
2. **Move each decision a later row acts on** to the register's *Carry-forward
   findings*, tagged with that row — `**→ Pass 14c.**` — and stated so a reader
   who never saw this map can act on it. A claimed finding in the record that
   belongs to a later row goes back to the register the same way.
3. **This pass becomes the first row.** Rename `plans/design-pass-<pass>/` to
   the suffixed row, and rewrite the record's heading and *Target* to that one
   system.
4. Mark the step and its *Gate* ✅, and **commit**: the register, the record and
   the map together.

A decision that this pass's own system acts on stays in `findings-1.md`, where
steps 2 and 3 read its **Decision:** line.

### A split after step 1

**Step 2 or 3 can send the pass back here.** A step that finds more than eight
decisions stops before it writes its document. Map the target again, with its
gate, and split it as above. Where the step is 2, nothing more applies: no
decision of the pass covers more than the map.

**Where the step is 3, step 2 is committed for the whole target**, and its
decisions cover every new row:

- Each new row gets its own directory and record, with steps 1 and 2 marked ✅.
  It starts at step 3.
- The parent's directory stays, with `findings-1.md`, `findings-2.md` and the
  plan of step 2. Each new record's step 1 *Notes* names it, and the register
  note of each new row names it. The last of the new rows to close deletes it.
- Nothing of the parent's goes to *Carry-forward findings*: every new row reads
  the parent's documents where they are.
