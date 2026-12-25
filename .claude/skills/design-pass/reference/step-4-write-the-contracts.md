## Step 4: Write the contracts

**The building agent runs this step with steps 5 and 6**, as *The building agent* in
`agents.md` states. A promise about music that the agent guessed reads exactly like one it knew, and
everything downstream then tests against it. *Domain promises decided* is what
tells the two apart, so the agent lists there every such promise that no earlier
decision settles.

**No gate and no findings document.** The step decides and writes, and
the review of step 7 reads the result. That puts the whole weight on
the rules: **read `.claude/rules/contracts.md` in full, carefully, before
the first Javadoc line, and hold every clause to it scrupulously.** Nobody
checks a clause that breaks a rule there before step 5 derives tests
from it.

**A Javadoc states only what a caller must know.** `.claude/rules/contracts.md`
lists the five clause types. A method with none of them has no Javadoc. A full
contract exists only on a method whose callers rely on a promise of one of the
three kinds in *The testing floor*.

**Read each method's production callers before its tests**, with
`ide_find_references`. A clause comes from what a caller relies
on, never from what a test asserts or what the body does. A test case that no
caller needs goes to the record's *Findings raised* for step 5, and is never a
reason to add a clause. If you can name the test case a clause serves but not the
caller that relies on it, the clause is not part of the contract.

**Sort every method of the target before you write**, into three sets:

- **write** — a clause of the five types, or a full contract that a caller
  relies on, is missing;
- **update** — a clause or a full contract exists, but it is wrong or not in the
  form `contracts.md` states;
- **remove** — a Javadoc holds a clause that is none of the five types, or a
  full contract that no caller relies on.

**A domain promise you cannot settle from the code is decided, and listed.**
Classify each promise with `reference/classification.md`. Write a domain promise
as your best reading. **Then make the searches of *Settled* in that file.** When
they find no decision, add the promise to the record's *Domain promises decided*
in the five-line form that file specifies, in the same edit as the Javadoc. When
they find one, the Javadoc states that decision and the promise is not listed. A promise
about notation you guessed at reads exactly like one you knew, and that list is
the only thing that tells the user, at step 7, which is which. Nothing
mechanical goes on it.

Then write, in this order: the method clauses and full contracts, the class
Javadoc — purpose, threading, lifecycle obligations, invariants several of its
methods depend on —
then `package-info.java` for invariants spanning the classes. **A rule that
no single type can enforce goes to `guides/subsystems/`;** if a guide already
states it, the Javadoc does not restate it and does not name the guide.

Two things that are not optional:

- **The signature rules apply as you go** — more than four parameters or two
  transposable same-typed parameters take a `record`; a mode-selecting `boolean`
  takes an enum; a misdescribing name gets renamed via `ide_refactor_rename`. The
  name is the only statement of what a method does.
- **The tell of a real full contract or a clause of type 5 is that the
  implementation could in principle violate it.** If you cannot imagine the code
  breaking the promise, you have described the code.

**Snapshot per class or per coherent group.**
