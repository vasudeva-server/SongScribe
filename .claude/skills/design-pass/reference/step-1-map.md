## Step 1: Map the row

**Name the systems the row holds, and nothing else.** A system is a set of types
that only make sense together: its types have their own invariants and their own
reason to change, as `plans/design-pass-register.md` states under *The unit is a
system, not a package*.

**The step runs in two cases only**: the row's *Notes* cell says *(undecomposed)*,
or step 2 or 3 sent the pass back here because it found more than eight decisions.
For every other row, step 0 marks the step ✅.

**The findings agent makes the map**, as *The findings agent* in `agents.md` states,
whatever the size of the row. Whether the map needs a document is known only after
the read, so the agent decides it by the two cases below: it writes
`findings-1.md`, or it writes no file and reports the three answers.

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

There is no document and no check. The findings agent writes the three answers into the
step's *Notes* in one line, marks the step and its *Gate* ✅, and snapshots. The pass
goes on to step 2. **Never take this case when step 2 or 3 sent the pass back**: the map
then splits the row, as *A split after step 1* states.

### More than one system, or a question

The agent writes `plans/design-pass-<pass>/findings-1.md`, in the form *What a
findings document holds* in `agents.md` states:

- **Decisions** — each ownership question of the third answer, and each
  boundary between two systems where more than one cut is sound.
- **Confirmations** — the systems, each with its types and tests, and their
  order, with the dependency that fixes each position.

**Then the gate**, as *Run a gated step* in `SKILL.md` states. The boundaries are
the first decision of every pass the row becomes, so nothing is split before the
gate settles them.

### After the gate: split the row

The building agent does this. Where the map names one system, and had only a question,
there is nothing to build but the marks. Where it names more than one system:

1. **Rewrite the register row** as one row per system, in the map's order, with
   the *Where* column of each naming its types. Mark the first one 🔄 and the
   rest ⏳. **A split suffixes; it never renumbers**: row `14` becomes `14a`,
   `14b`, `14c`, and a suffixed row that splits again suffixes again, `14b1`,
   `14b2`. A row number is permanent identity — carry-forward findings are
   tagged with it by passes that are over and cannot be asked what they meant. **A row
   whose # cell holds several numbers deals them out to the new rows**, and a number
   takes a suffix only where its own system splits.
2. **Move each decision a later row acts on** to *Carry-forward findings* in
   `plans/design-pass-register/carry-forward.md`, tagged with that row —
   `**→ Pass 14c.**` — and stated so a reader who never saw this map can act on it.
   A claimed finding in the record that belongs to a later row goes back to that
   file the same way.
3. **This pass becomes the first row.** Rename `plans/design-pass-<pass>/` to
   the suffixed row, and rewrite the record's heading and *Target* to that one
   system.
4. Mark the *Gate* ✅, and reply `SPLIT` with the row that the pass goes on as. The
   checking agent marks the step. The main session then has the split **committed**: the
   register, the record and the map together, with the work of step 2 where step 3 sent
   the pass back.

A decision that this pass's own system acts on stays in `findings-1.md`, where
steps 2 and 3 read its **Decision:** line.

### A split after step 1

**Step 2 or 3 can send the pass back here.** A step that finds more than eight
decisions stops before it writes its document, and its agent sets the row of step 1 back
to 🔄 and its *Gate* to ⏳. Map the target, with its gate, and split it as above. A map that
names one system then splits it at the cut that leaves each part the fewest
decisions about the other: that cut is a decision of the map.

**Where the findings agent of step 2 stopped, nothing more applies**, also when it
had gone on to the questions of step 3: the pass has built nothing, and no decision
of the pass covers more than the map.

**Where step 3 ran on its own, step 2 is built for the whole target**, and its
decisions cover every new row:

- Each new row gets its own directory and record, with steps 1 and 2 marked ✅.
  It starts at step 3.
- The parent's directory stays, with `findings-1.md`, `findings-2.md` and the
  plan of step 2. Each new record's step 1 *Notes* names it, and the register
  note of each new row names it. The last of the new rows to close deletes it.
- Nothing of the parent's goes to *Carry-forward findings*: every new row reads
  the parent's documents where they are.
