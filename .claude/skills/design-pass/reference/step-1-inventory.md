## Step 1: Inventory

**Delegatable when the row is a whole package** — one agent, or one per
subpackage if it is large. **A row naming a handful of types is never delegated**;
it is small enough to read directly, and a subagent's summary of it costs more
than the files. An *(undecomposed)* row is where delegation earns the most: the
read has to name the systems the directory holds before one of them can be taken.

Produce:

- **every type in the target and what invariant it currently fails to carry** —
  a validated record whose domain is a known finite set, a primitive that could
  be transposed with a sibling, a mode-selecting boolean, a constructor that can
  build an unusable instance;
- **every `@Nullable`**, with which of the three answers in `design.md` applies;
- **every guard**, with the callers that can actually produce the value it
  rejects;
- **every method whose production callers rely on a promise the design cannot
  enforce**, with those callers, which is what decides whether it has a full
  contract;
- every method a test derives from, for step 5 to triage against its contract;
- which files in `guides/` cover the subsystem this target sits in, since a
  Javadoc does not restate a cross-type rule or a concept they hold;
- every test class, with its case count and what it appears to cover.

Subagent prompts must bound the search surface: absolute working directory,
repo-relative paths for every directory to examine, Serena's `jet_brains_*` tools
named explicitly, and an instruction to report and stop rather than widen the
search. Include *"Read `.claude/rules/ide.md` and follow it for all Java
exploration and refactoring."*

Write the inventory into `plans/design-pass-<pass>/findings-1-2.md` as *What it
found*. It is facts only — a type that fails to carry an invariant is named
here and argued in step 2.

**Then pass the inventory through the advisor**, always, and whether step 1 was
delegated or not. The main session calls it once the inventory is written and
before the snapshot. Step 2's agent and the review argue from the inventory
alone, so a wrong fact in it — a line number, a caller that was missed, a "nothing
reads this" that something contradicts — becomes a wrong design item that nobody
checks against the code again. Ask the advisor to test every claim against the
code: each file and line, each list of producers and consumers, and each claim
that something is never written, read or reached. Correct every claim it shows
wrong in the inventory itself, with file and line, and add every fact it shows
missing. Where you have primary evidence that contradicts the advisor, keep the
claim and call the advisor once more with that evidence. When the advisor is not
available, say so to the user and stop; do not start step 2 on an unreviewed
inventory.

**Snapshot**, and go straight on to step 2; the gate for both steps is at the
end of step 2, since the inventory alone is not a decision anyone can review.
