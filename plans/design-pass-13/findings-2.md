# Design pass 13, step 2: class design of `message/mutation`

Paths are relative to `src/main/java/songscribe/` unless they start with `src/`.

## Decisions

### D1. The chain walk's restamp has no type

`ChainEdit.isRestamp` (`dom/ChainEdit.java:277-283`) tells the walk's own restamp from a
notator's accidental edit by inference: fields exactly `{ACCIDENTAL}`, an `after` note that holds a
`ChainedAccidental`, and a `before` note at the same staff position. Both are recorded as an
`ElementModification` with `ElementField.ACCIDENTAL`: the restamp at `dom/Song.java:664` and
`dom/ProvisionalInsertion.java:120-124`, the notator's edit through
`ui/action/AccidentalAction.java:61`. The rule "a restamp does not start a second walk"
(`ChainEdit.from` Javadoc, `dom/ChainEdit.java:211-221`) therefore rests on what the mutator
happened to leave in the clone. `ChainEditTest.java:49` builds the pair by hand to reach it.

- **A. A record of its own.** `AccidentalRestamp(Line line, NoteElement.SavedAccidental before,
  NoteElement.SavedAccidental after)`, a `LineScopedMutation` that `Mutation` permits. `Song`
  records it from `decideAccidentalsAfter`, and `ProvisionalInsertion.commit` records the same
  type. `ChainEdit.from` answers null for it by its type; `isRestamp` and `RESTAMP_FIELDS` are
  deleted. Replay restores the saved state on the note itself, with no clone of the element and
  no index. Every exhaustive switch over `Mutation` classifies it once.
  - Pro: the producer is carried by the type, so no data pattern can be mistaken for a restamp.
  - Pro: a restamp no longer clones a whole element twice to change one state.
  - Con: `UndoHistory.precedenceOf` (`undo/UndoHistory.java:302`) must give it a rank, and a rank
    is only correct while no step consists of restamps alone. Today none does: a restamp follows
    the recorded change that caused the walk (`dom/Song.java:625-630`, `:641-649`).
- **B. A field of its own.** `ElementField.ACCIDENTAL_STAMP` beside `ACCIDENTAL`; the walk and
  `ProvisionalInsertion.commit` name it. `ChainEdit.WALKED_FIELDS` leaves it out, so
  `ofModification` answers null with no `isRestamp`.
  - Pro: no new record, and no consumer switch changes.
  - Con: `Line.modifyElement` is public (`dom/Line.java:463`, `:490`), so any caller can name
    `ACCIDENTAL_STAMP` for a notator's write. The walk then does not run, the note keeps an
    undecided state, and `NoteElement.chainedAccidental()` throws later. The invariant stays a
    convention.
  - Con: two constants name one field of `NoteElement`, told apart by who wrote it, while every
    other constant names a field.

I lean to A, because only code in `dom` can record a mutation (`Line.applyChange` is
package-private, `dom/Line.java:117`), so the type cannot be recorded by a caller that is not the
walk.

**Decision: A, with these corrections.** `AccidentalRestamp` holds one note and two saved
states (not two `SavedAccidental`s that could name two notes). `UndoHistory.precedenceOf` gives it
its own lowest `LabelPrecedence`: a restamp never leads a step, so the con of A is not a con, and
today's rank `ELEMENT` (`undo/UndoHistory.java:305`) above its cause is a defect that A corrects.
`dom/KeyInheritance.java:130` loses its `default -> null`, so the switch classifies the new record
by the compiler. Replay keeps element identity, so a note-bound saved state stays valid.

### D2. Which type owns "every write to an element on a line is recorded"

The Javadoc of `Song.applyChange` and `Song.modifyElement` (`dom/Song.java:609-640`) states the
obligation; no type carries it. Every element setter is public, and
`Line.modifyElement(index, fields, Runnable mutator)` takes a closure over a live element that the
caller fetched. The same call makes the caller declare `fields`, and `Song.modifyElement` says
that "a change to a field that is not named leaves them wrong" (`dom/Song.java:635-636`). The one
production write outside a mutator is `PitchShifter.moveGroup`
(`ui/component/score/PitchShifter.java:108`), on purpose. This decides the owner only; step 3
decides the form. The form of the live drag is the question for the user below, and each
structure here holds for both of its answers.

- **A. The element owns it.** `StaffElement` knows whether it is on a line. Each setter of an
  attached element passes through one `StaffElement` member that names the `ElementField` it
  writes and refuses the write unless a modification of that element, a replay, a load or a
  provisional change is open. The fields of an `ElementModification` are then what the setters
  reported, not what the caller declared, and `Line.modifyElement` loses its `fields` parameter.
  - Pro: the two prose obligations (record every write; name every field) get one owner that
    every write passes through.
  - Con: the check is at runtime, in every setter of every `StaffElement` subclass, and a setter
    that omits it is unguarded. The element types are the target of another register row, so the
    form is settled there or in step 3 of this pass.
- **B. The line owns it.** The element setters become package-private in `dom`, and each write to
  an attached element is a `Line` operation per field (`line.setSlide(index, slide)`).
  - Pro: carried at compile time for code outside `dom`.
  - Con: code outside `dom` builds detached elements with these setters, and stops compiling:
    `io/musicxml/NoteMapper.java:167`, `io/StaffElementIO.java:569`,
    `ui/component/score/PreviewElementInserter.java:265`,
    `ui/component/score/PreviewElementOverlay.java:170`. Each needs a builder or a constructor
    that takes the value.
  - Con: nothing guards a write inside `dom` itself.
- **C. No type owns it; the contract stays prose**, and only the deliberate live writes get a
  type (the question below).
  - Con: a new caller that writes a live note outside a mutator fails nowhere near the write:
    undo misses it and `NoteElement.chainedAccidental()` throws on a later paint.

I lean to A, because the element is the only type that every write reaches, and because it also
retires the declared `fields`.

**Decision: B.** The line owns it. A is a runtime guard with four exemptions and a convention in
every setter, and `design.md` *Guards* says to prevent the producer. B also retires the declared
`fields`, because each `Line` operation names its field. The setters become package-private in
`dom`; the detached-element builders outside `dom` (`io/musicxml/NoteMapper.java:167`,
`io/StaffElementIO.java:569`, `ui/component/score/PreviewElementInserter.java:265`,
`ui/component/score/PreviewElementOverlay.java:170`) take the value in a constructor or a builder.
The form is step 3's, and the element types' row settles what it touches there.

## Confirmations

**Decision: confirmed as written, except:**

- **C1:** `StaffElement.copyStateFrom` (`dom/StaffElement.java:150-152`) is public and copies
  `type`; every caller is in `dom`, so it becomes package-private. Without that, "two elements of
  one class" does not give "the same `ElementType`", and the `endsInForce(after)` operand cannot
  go. The `ChainEdit` lines cited are stale: the code is at `:160-166`.
- **C2 and C3:** `DocumentMutation` is not generic. It holds `Object oldValue()`,
  `Object newValue()` and the default `changesNothing()`, so no use needs `DocumentMutation<?>`;
  each record keeps its own typed pair. `ScoreViewController.invalidatesEveryLine` (`:588`) also
  names `LayoutChange` and changes with it.
- **C6, last entry:** the records of the footnotes, the three lyric texts and the row height stay
  because of the planned editors alone (`TODOS.md`); the document says so and claims no edit makes
  them.

### C1. `ElementModification` builds its own snapshots (claimed)

`ElementModification` becomes a final class with a private constructor, the same accessors, and
one factory:

```java
public static ElementModification recording(Line line, int index, EnumSet<ElementField> fields, Runnable mutator)
```

It clones `line.getElement(index)`, runs `mutator`, and clones the same element again.
`EditSession.modifyElement` (`dom/EditSession.java:302-318`) calls `requireOpenEdit` first and then
the factory. `inverse()` uses the private constructor. `ChainEdit.modified` then takes two
elements of one class, so its branch for an `after` that is not a note
(`dom/ChainEdit.java:146-150`) and the `endsInForce(after)` operand (`:152`) go. A final class,
not a record, because a record's canonical constructor cannot be less accessible than the record
(JLS §8.10.4).

Evidence: `new ElementModification(` has three sites — `dom/EditSession.java:314`,
`message/mutation/ElementModification.java:43` and `src/test/java/songscribe/dom/ChainEditTest.java:49`
(query: `ide_search_text` regex `new (ElementInsertion|…|FontChange)\(`, 18 matches).
`ChainEditTest.testOfAnswersNullForTheWalksOwnRestamp` builds its restamp through a real edit, or
goes with D1.

Ruled out: a two-part form, `ElementModification.begin(line, index, fields)` that returns a
pending object whose `complete()` takes the second clone. The pending object can be completed
after any number of other writes, so the record can hold changes of fields that it does not name;
the factory's window is exactly the mutator.

If D2 settles on A, the `fields` parameter of the factory goes and the factory collects the fields
from the element.

### C2. One record per document field (claimed)

`MetadataChange`, `LayoutChange`, `MetadataField`, `LayoutField` and `FieldTypeValidator` are
deleted. `DocumentMutation` becomes generic and holds the pair:

```java
public sealed interface DocumentMutation<T> extends Mutation
    permits SongMetadataChange, TempoChange, FootnotesChange, RowHeightAdjustmentChange, LyricsChange, FontChange {
    T oldValue();
    T newValue();
    default boolean changesNothing() { return oldValue().equals(newValue()); }
}
```

- `SongMetadataChange(SongMetadata oldValue, SongMetadata newValue)`
- `TempoChange(Tempo oldValue, Tempo newValue)`
- `FootnotesChange(String oldValue, String newValue)`
- `RowHeightAdjustmentChange(Double oldValue, Double newValue)`
- `LyricsChange(LyricsField field, String oldValue, String newValue)` — `oldText` and `newText`
  renamed
- `FontChange(DocumentFonts oldValue, DocumentFonts newValue)` — `oldFonts` and `newFonts`
  renamed

`Song.change` (`dom/Song.java:355-359`) becomes `change(DocumentMutation<?> mutation, Runnable
apply)` and asks `mutation.changesNothing()`; `changeMetadata` (`:340-342`) is deleted.
`MutationReplayer.applyMetadataField`, `applyLayoutField` and `cast`
(`dom/MutationReplayer.java`) are deleted, and each record has its own arm.
`UndoHistory.metadataOpNameKey` (`undo/UndoHistory.java:362`) dissolves into the arms of `opName`,
and the switch of `ScoreViewController.invalidateMetadataViews`
(`ui/component/ScoreViewController.java:604-618`) becomes a switch over the three record types.

Evidence that no value is null: `Song.setTempo`, `setMetadata`, `setFootnotes` and
`setRowHeightAdjustmentSs` (`dom/Song.java:283-338`) take non-null parameters and pass non-null
fields, and they are the only sites of `new MetadataChange(` and `new LayoutChange(` (the query
of C1: `dom/Song.java:335`, `:341`).

Ruled out:

- One generic record with a typed key, `DocumentChange<T>(DocumentField<T> field, T oldValue, T
  newValue)`, where `DocumentField` is a class with typed constants. A switch over such a key is
  not exhaustive, so `UndoHistory.metadataOpNameKey` and
  `ScoreViewController.invalidateMetadataViews` would need a default arm, and a new field would
  compile with no undo label and no view invalidated.
- One record per lyric text. `LyricsChange` already holds typed text, and `LyricsField` is a
  closed enum that `ScoreViewController.java:629-633` and the replayer switch over exhaustively,
  so the split carries nothing more.
- Footnotes as a fourth `LyricsField`. A footnote is not a lyric text: it has its own undo label
  (`undo/UndoHistory.java:366`) and its own component (`ScoreViewController.java:617`).

### C3. The scope of a mutation is one sealed partition

```
Mutation (sealed)
├── LineScopedMutation (sealed)   Line line()
│     ElementInsertion, ElementDeletion, ElementModification, ElementReplacement,
│     LineKeyChange, SpanAddition, SpanRemoval, TieAddition, TieRemoval  [+ AccidentalRestamp, D1 A]
├── LineInsertion, LineDeletion
└── DocumentMutation<T> (sealed)  the six records of C2
```

- `LineScopedMutation` becomes `sealed interface LineScopedMutation extends Mutation`, with the
  permits list above, and its method becomes `Line line()`, which each record's accessor already
  implements. The nine `getLine()` overrides are deleted, and so is `@FunctionalInterface`: every
  implementation is a record (query: `jet_brains_find_implementations` on `LineScopedMutation`
  answered the nine records and nothing else). The four callers of `getLine()` change to `line()`
  (query: `ide_find_references` on `LineScopedMutation#getLine()` answered `dom/TieRule.java:83`,
  `message/notification/SongDidChangeNotification.java:75` and `:93`,
  `ui/component/ScoreViewController.java:558`).
- `Mutation` permits `LineScopedMutation`, `LineInsertion`, `LineDeletion` and
  `DocumentMutation`.
- `DocumentMutation` has no reader today (query: `ide_find_references` on `DocumentMutation`,
  excluding the package, answered 0). It is not deleted: the switches that give every document
  change one answer match it in place of the list of its records — `dom/TieRule.java:85`,
  `dom/TieReach.java:97-98`, `dom/ChainEdit.java:247`, `dom/SongStartRule.java:115-118`,
  `dom/EndingSectionRule.java:93-96`, and `undo/UndoHistory.java:308-309`. A new document record
  then needs no arm there, which is correct by the definition of the type: it "touches no line
  and no element" (`message/mutation/DocumentMutation.java:4`).

Ruled out: leaving `LineScopedMutation` open and unrelated to `Mutation`. A class that is not a
mutation can then implement it, and `SongDidChangeNotification.getLine` cannot be written as an
exhaustive switch.

### C4. `ElementField.TRILL` is dead

Query: `ide_find_references` on `ElementField#TRILL` answered one usage, the test switch at
`src/test/java/songscribe/dom/TupletTest.java:252`. No production code names it; a trill is a
`Span`, recorded as a `SpanAddition` (`undo/UndoHistory.java`, `spanOpNameKey`). Delete the
constant and its label in that test.

### C5. Owners of invariants that no type carries (the form is step 3's)

- `ElementDeletion` owns "`deletedElements` holds `range.size()` elements". The Javadoc states it
  (`message/mutation/ElementDeletion.java:13`) and the public constructor accepts any pair;
  `undo/UndoHistory.java:332` reads the count from the range and `dom/MutationReplayer.java`
  from the list.
- `TieAddition` and `TieRemoval` own "`line` is `anchor`'s line when the record is made"
  (`TieAddition.java:10`, `TieRemoval.java:10`); `dom/Line.java:735` and `:749` pass `this`.
- `SpanAddition` and `SpanRemoval` own "`line` was the line of the span's anchor";
  `dom/LineSpans.java:120` and `:133` pass their own line.
- `ElementModification` owns "`fields` does not change after the record is made". The component
  is a mutable `EnumSet`, and callers pass shared static sets, such as
  `ui/action/AccidentalAction.java:61`.
- `ElementField` owns which fields affect duration. `ElementField.DURATION_AFFECTING`
  (`ElementField.java:27`) is a public mutable `EnumSet`.

### C6. What stays

- **`ElementInsertion` holds one element and `ElementDeletion` a range.** The primitives differ
  the same way: `Line.addElement` (`dom/Line.java:333`) places one element and `Line.removeRange`
  (`:537`) removes a range, each with one record.
- **`ElementReplacement` is not a deletion and an insertion.** `Line.replaceStructurally`
  (`dom/Line.java:418-429`) swaps in place and re-points the spans of the old element to the new
  one, which a deletion would remove.
- **`TieAddition` and `TieRemoval` are not `SpanAddition` and `SpanRemoval`.** A tie is a state
  of its anchor note with a derived end (`TieAddition.java:7-8`), not an entry in a line's span
  registry, and `guides/subsystems/span-invalidation.md` judges it in a `ModificationRule`.
- **`ElementChange` (`dom/ElementChange.java`) is not dissolved into the element records.** It is
  the change before it lands, which spans judge against a projection; a `Mutation` is the change
  after it landed, with what undo needs. `ElementChange.Replacement` covers several indices and
  becomes several `ElementReplacement` records (`dom/Line.java:418`).
- **The `@Nullable` keys of `LineKeyChange` stay.** Null is the stored meaning "this line
  inherits", as `Line.getKey()` gives it (`LineKeyChange.java:11-13`), and replay writes it back
  with `Line.writeKey`.
- **`LineKeyChange` is not a `DocumentMutation`**, though it holds an old and a new value: it is
  line-scoped, and `Line.setKey` settles its own no-op.
- **The records stay in `message.mutation` with public constructors**, except
  `ElementModification` (C1). A record that no edit made reaches no batch: only `dom` records one,
  through the package-private `Line.applyChange` and `Song.applyChange`.
- **`LyricsChange`, the footnotes record and the row height record have no edit that makes them**
  (claimed): the planned editors will, and the replayer already replays them.

## Questions for the user

### Q1. What the score shows while a note is dragged up or down

When the user drags a note, or a selection of notes, to another pitch, the notes follow the mouse.
Today nothing else changes until the mouse is released: a dragged note keeps the accidental sign
that it had where it started, or stays bare, and the notes after it keep their signs. At the
release the song decides the accidentals once: the moved note takes what is in force at its new
place, and later notes on the old and the new staff position can gain or lose a sign. So the score
can change at the release in places that the user was not watching. An arrow-key move has no drag,
and shows the result at once in both answers.

- **The accidentals stay as they are until the release (today).** During the drag the user sees
  only the notes move. A dragged note can show a sign that it will not have, or lack one that it
  will have, and the line does not get wider or narrower under the mouse. The final signs appear
  at the release.
  - Pro: nothing but the dragged notes moves during the drag.
  - Con: what the user sees during the drag is not what the release gives.
- **The accidentals change during the drag.** At each step of the drag the user sees the signs
  that the release would give: on the dragged notes, and on the later notes that the move
  affects. The spacing of the line can shift during the drag when a sign appears or goes. The
  release changes nothing more.
  - Pro: the score during the drag is the score after it.
  - Con: signs on other notes appear and go, and the line can shift, while the mouse moves.

**Decision: the accidentals stay as they are until the release (today).** The user answered. Per
D2-B, the live move still leaves the UI: `ProvisionalPitchShift` in `dom` holds the group and its
starting positions, with `clamp(delta)`, `moveBy(delta)` and `commit()`; it has no `abort()`,
because nothing cancels a drag. `moveBy` writes staff positions only, and `commit` puts them back
and records each move.

Searches for an earlier decision: *Settled promises* in the register has no line on a drag. The
behavior of today was written in commit `4e33d208` (design pass 5), in the Javadoc of
`PitchShifter.moveGroup`; the register item that this pass claimed says the user decides it.

Structure that each answer makes correct. In both, the live move leaves the UI: a type in `dom`,
`ProvisionalPitchShift`, holds the group and its starting positions, with `moveBy(delta)`,
`commit()` and `abort()`, as `ProvisionalInsertion` does for a note placed ahead of its undo step.
`PitchShifter.moveGroup` and the put-back in `commitPitchShift`
(`ui/component/score/PitchShifter.java:105-109`, `:176-182`) go, and the arrow-key move records
its change directly in one bracket.

- *Stay until the release:* `moveBy` writes staff positions only, and `commit` puts them back and
  records each move, as `commitPitchShift` does now.
- *Change during the drag:* `moveBy` also runs the chain walk and stamps the notes that it
  reaches, keeping what each held, and `commit` records those stamps — the saved-state handling
  of `ProvisionalInsertion` (`dom/ProvisionalInsertion.java:52-58`, `:112-125`), which the two
  types then share as one type for a provisional change.
