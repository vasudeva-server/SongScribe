# Classifying a Contract, and the Domain-Promise List

The contracts step writes every clause that `.claude/rules/contracts.md` allows
and the target needs, and every full contract a caller relies on. Most can be
written straight through; some are judgments the pass makes and the adversarial
review must see. This file is how to tell them apart and what to do with the
second kind.

The rule this implements is *Writing order* in `.claude/rules/contracts.md`:

> For a clause of type 5 or a full contract that encodes a judgment about music —
> tuplets, beaming, ties, melisma placement, key changes — propose the promise
> and get it confirmed before you write it. A confident, plausible, wrong promise
> is worse than none, because everything downstream derives from it.

That section makes a design pass the exception: the Javadoc you write is the
proposal, and the adversarial review is the confirmation. A domain promise that never reaches the list below
is therefore one that nobody confirms.

---

## The two tests

Apply both. Either one answering *domain* makes it domain.

**1. Can you state the promise without asserting a fact about music?**

"Returns the elements between `from` and `to`, `from` inclusive and `to`
exclusive" asserts nothing about music. "A tuplet preserves the absolute playback
duration of the passage it encloses" asserts a great deal.

**2. Would two experienced developers who both read this code write the same
contract?**

If they would differ — and differ *defensibly*, each able to argue their reading
— the promise is a judgment, not a fact you are transcribing.

---

## Mechanical — write it and move on

The promise is determinable from something you can point at:

- **the type system** — nullability, sealed hierarchies, what an enum admits;
- **arithmetic** — geometry, spacing, unit conversion
  (`guides/conventions/spatial-units.md` and `guides/subsystems/zoom.md` already
  state the governing rules);
- **an external standard** — MusicXML's schema, SMuFL's glyph registry, the MIDI
  spec. The standard is the authority and it is readable;
- **an existing cross-type rule or convention** — `guides/subsystems/undo.md`,
  `guides/subsystems/lyrics.md`, `guides/conventions/messages.md`,
  `guides/conventions/lifecycle.md`. If the rule already states the arrangement,
  the method contract does not re-decide it;
- **collections, parsing, string handling, serialization round-trips.**

Pointing at the source is the qualifying move. If you cannot name what makes the
promise true, it is not mechanical — you are reading it off the implementation,
which is the failure mode, not the shortcut.

---

## Domain — decide it, and list it for the review

The promise encodes a music-notation judgment. Typical territory:

- what an edit *means* — does deleting a note take its lyric syllable with it,
  its tie, its beam, its tuplet membership;
- rhythm and duration — tuplets, dotted values, what a beat change does to what
  precedes it;
- beaming, ties and slurs — when they form, when they break, where they attach;
- lyrics — melismas, hyphen chains, what a verse index means when verses differ
  in length (`guides/subsystems/lyrics.md` and `guides/concepts/lyrics.md` cover some of
  this; anything past them is domain);
- pitch spelling, key signatures, accidental scope and carry;
- defaults and limits a musician would notice — a stack depth, a spacing minimum,
  what happens at the edge of a line;
- anything the user would call *wrong* rather than *broken*.

**When in doubt, classify as domain.** The costs are not symmetric. A mechanical
contract you get wrong is caught by the test derived from it, usually within the
hour. A domain contract you get wrong becomes the specification everything
downstream is tested against, and the tests will agree with it.

---

## Settled — write it, and never list it

**A promise that was decided before is not a question.** To ask the user again
wastes their time and reopens a decision that the code, the tests and other
passes build on. Before you list a domain promise, search for its decision in all
of these places:

1. *Settled promises* in `plans/design-pass-register.md`;
2. the Javadoc, the guides and the test descriptions **at the commit the pass
   started from**. A domain promise that one of them stated there is settled,
   whoever wrote it, because earlier reviews passed over it. A sentence this pass
   wrote settles nothing;
3. the **Decision:** lines and the answers of the user in the documents of this
   pass and of the row it was split from;
4. the closed passes and the fixes of their reviews:
   `git log -S'<words of the promise>' -- src guides plans` and
   `git log --grep='<subject>'`, with `git show <commit>^:<path>` for a deleted
   record. A commit that made the app act this way on purpose settles the
   promise.

**A found decision ends the matter**: the promise goes into the Javadoc, where a
caller needs it, and not on the list. A promise for which you found no
alternative is not on the list either, because the user has nothing to decide.

A settled promise returns to the user only when **this pass changes how the app
acts**, or when two decisions contradict each other. Then the entry names the
earlier decision and its source, and says what is different now.

---

## The list

Write each domain promise into the Javadoc as your best reading, and in the same
edit add each one that is not settled to the record's *Domain promises decided*, grouped by class. The
contracts step has no review of its own, so that list is what the adversarial
review reads to find every promise nobody confirmed. An
unsettled domain promise that is in the Javadoc and not on the list is a guess the
reviewer cannot tell from a fact.

State each entry as five lines, in plain English rather than Javadoc, so the
reviewer judges the promise and not its wording.

```
`Line.deleteElement(StaffElement)`

  Proposing: deleting a note deletes the lyric syllable attached to it, and a
  hyphen chain the syllable was part of closes up rather than leaving a dangling
  hyphen.

  Today: the syllable is deleted; the hyphen chain is left as-is, so a dangling
  hyphen can survive. So the proposal is a change, not a description.

  Also defensible: the syllable survives and re-attaches to the following note,
  which is what a lyricist re-timing a line would expect. I favor the first
  because the syllable belongs to the note, not to the position, but this is the
  call I cannot make.

  Not settled: no line in *Settled promises*, no Javadoc or test at the start
  commit, and `git log -S'dangling hyphen'` finds only this pass.
```

The five parts and why each is there:

1. **Proposing** — the promise, stated so a caller could rely on it.
2. **Today** — what the implementation actually does. When the proposal and the
   implementation agree, say so explicitly; that is a fact the reviewer needs, and
   it is also your own check that the implementation could in principle violate
   the promise, since a contract the code cannot violate is describing the code.
3. **Also defensible** — the readings you rejected. Omitting these is what makes
   a wrong contract look right.
4. **Not settled** — the searches of *Settled* that you made and what they
   answered. An entry without this line does not go to the user.
5. **Where it came from** — fold into the above, but be explicit when a proposal
   came from reading the method body rather than from the domain. That is not
   disqualifying, and hiding it is.

At the adversarial review the user accepts, corrects or rejects each entry.
Where one is corrected, write what the reviewer said rather than a paraphrase of
it, then amend every test that derived from the old form.

**A promise you cannot state is a finding, not a dead end**, and so is one the
review rejects. The API is probably wrong — surface that in the record's
*Findings raised* rather than writing a weaker contract to have something to
write.
