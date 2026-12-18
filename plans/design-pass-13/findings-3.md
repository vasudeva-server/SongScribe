# Design pass 13, step 3: unrepresentable states and placement in `message/mutation`

Paths are relative to `src/main/java/songscribe/` unless they start with `src/`.

**Counts.**

- **Guards retired: 5** — the `@Nullable` return of `ModificationSession.modifyElement`, the
  null check that reads it, the `requireOpenEdit("modifyElement")` site and the `recordsChanges`
  branch of `EditSession.modifyElement` (C5, as decided), and the two `default` arms over `Mutation` that make a new
  mutation compile with no decision (C6, C7).
- **Types introduced to carry an invariant the code checks at runtime: 0.** D1 (structure A)
  introduces one type, `ElementWrite`, and it carries an obligation that is held only in prose
  today ("`fields` names every field the mutator writes", `dom/Song.java:635-636`), not one that
  any line checks. If D1 is refused, the yield is the three guards alone.

## Decisions

### D1. The form in which a write to an attached element is made

**Decision: A, corrected.** Writes are values: a sealed `ElementWrite<E extends StaffElement>` in
`dom`, one record per way of writing a field, each with `ElementField field()`, a package-private
`applyTo(E)` and a public `E applied(E element)` that writes a clone. The one entry point is a final
`@SafeVarargs <E extends StaffElement> void Line.write(E element, ElementWrite<? super E>... writes)`.
The con of A does not hold: `NoteElement.choose`, `pitchAs` and `adopt` (`dom/NoteElement.java:331-341`)
only assign an intent and read nothing of the note, and `AccidentalAction.java:220` computes the
value from the line before the write. So the accidental writes are two records, `Choose(Accidental)`
and `Adopt()`, and `pitchAs(source)` becomes a factory that answers one of them. The detached
writers outside `dom` use `applied`, which needs no line. `UIAction.ElementModifiable` answers the
writes for an element, and its stand-in clone (`UIAction.java:208-214`) uses `applied`. The
setters of `StaffElement` and its subclasses become package-private in `dom`.
`ElementModification.fields()` is an immutable `Set<ElementField>`, taken from the writes. (B's
second con holds through `ProvisionalPitchShift.java:136-141` only; `MusicEditOperations.java:329`
writes one field.)

Step 2's **Decision** on D2 says the line owns every write to an element on it, so the setters of
`StaffElement` and its subclasses become package-private in `dom`. This item settles what code
outside `dom` calls in their place, for the 16 production sites of `Line.modifyElement`
(`ui/edit/GraceModeManager.java:569`, `ui/action/UIAction.java:240`,
`ui/dialog/AttachmentDialogController.java:86`, `ui/SlideOperations.java:137`,
`dom/KeyEdit.java:230`, `dom/LyricRun.java:175`, `ui/MusicEditOperations.java:329`, `:408`,
`ui/component/ScoreViewController.java:939`, `:967`, `dom/LyricChain.java:1141`, `:1146`,
`dom/MetronomeMarks.java:101`, `dom/AttachmentLoadPass.java:52`,
`dom/ProvisionalPitchShift.java:136`, `dom/LyricPosition.java:184`).

Common to every option:

- `ElementModification.fields()` (`message/mutation/ElementModification.java:78`) is an immutable
  `Set<ElementField>`, not a shared mutable `EnumSet` (callers pass static sets, for example
  `ui/action/AccidentalAction.java:61`, `ui/action/DotAction.java:40`).
- The four detached writers outside `dom` — `io/musicxml/NoteMapper.java:167`,
  `io/StaffElementIO.java:569`, `ui/component/score/PreviewElementInserter.java:265`,
  `ui/component/score/PreviewElementOverlay.java:170` — build an element that no line holds yet.
  The loaders take the value in a constructor or a builder. They cannot use any structure below,
  because there is no line.
- The element type at a write is a compile-time fact today: the lambda captures the `NoteElement`
  that the caller fetched. A form that looks the element up by an `int index` turns that into a
  runtime cast, which is a new guard. Every form below therefore names the element, not the index
  (`Line.getElementIndex(note)` already exists, as `ProvisionalPitchShift.java:136` uses it).

- **A. Writes are values.** A sealed `ElementWrite<E extends StaffElement>` in `dom` (one record
  per way of writing a field: `Slide`, `Stem`, `DotCount`, `Pitch`, `Choose`, `Adopt`,
  `PutLyric`, `RemoveLyric`, `PutAttachment`, `RemoveAttachment`, `Key`, …) with
  `ElementField field()`, a package-private `applyTo(E)` and a public `E applied(E detached)`
  that clones its argument and applies the write to the clone. The one entry point is
  `<E extends StaffElement> void Line.write(E element, ElementWrite<? super E>... writes)`. The
  fields of the `ElementModification` and of `ElementChange.Modification` are the `field()`s of
  the writes, so `Line.modifyElement(int, EnumSet, Runnable)` and `ModificationSession.modifyElement`
  lose `fields` and the `Runnable`. `UIAction.ElementModifiable` (six implementers: `DotAction`,
  `NoteOnlyAction`, `ArticulationAction`, `DynamicMarkingAction`, `AccidentalAction`,
  `FermataAction`) replaces `applyToElement` + `modifiedFields()` with one method that answers the
  writes for an element; `UIAction.java:208-214` applies them to a stand-in clone with `applied`.
  - Pro: the fields cannot differ from the writes, and a write cannot happen inside a recorded
    change without being recorded (the `Runnable` is gone).
  - Pro: the stand-in clone of `UIAction.ElementModifiable.plan` (`UIAction.java:208-214`) and the
    previews get a write that provably does not touch the live element, because `applied` clones.
  - Con: a write that reads the element's state when it lands (`NoteElement.choose`, `pitchAs`,
    `adopt` at `NoteElement.java`, used by `AccidentalAction`) is a record whose `applyTo` does the
    reading, so the accidental logic is spread between the write and the note.
- **B. One `Line` operation per write** (`line.setSlide(note, slide)`), as step 2 phrased it.
  - Pro: no new type; carried at compile time for code outside `dom`.
  - Con: `UIAction.java:208-214` applies the action to a detached clone to learn whether the
    selection fits the line, through the same `applyToElement` that later writes the live element.
    A `Line` operation cannot take a clone, so this path needs the public setters back, and the
    invariant is again a convention for six actions.
  - Con: the 16 sites that today write several fields in one recorded change
    (`ui/MusicEditOperations.java:329`, `dom/ProvisionalPitchShift.java:136-141`) become several
    `Line` operations, each recording its own `ElementModification`, unless `Line` adds a bracket
    form, which is `Line.write` again.
- **C. A scoped writer.** `Line.modify(E element, Consumer<ElementWriter<E>> body)`, where
  `ElementWriter<E>` is a public type in `dom` with the setters, records the fields it was asked to
  write, and is valid only inside `body`.
  - Pro: lambdas keep their shape; fields come from what was called.
  - Con: nothing stops `body` from storing the writer and writing after the line closed the
    modification, so "every write is recorded" is a convention again.
  - Con: the clone path of `UIAction.java:208-214` needs a writer over a detached element, which is
    a public constructor of the same type; `new ElementWriter<>(liveElement)` then bypasses the
    line.

I lean to A, because it is the only structure where neither the live writes nor the clone
writes can bypass the line, and it retires the declared `fields`. I am not certain that A's
`Choose` record is the right split of the accidental logic, which is why this is a decision and
not a confirmation.

### D2. Which type owns the undo of a record

**Decision: A.** `List<Mutation> inverse()` on `Mutation`, and one replay switch: undo replays the
inverses of the batch in reverse order through the redo arms, and `applyUndo` goes. Neither con
is real: the one-element list breaks no call site, and under C1 `ElementInsertion.inverse()` is
`new ElementDeletion(line, index, List.of(element))`, with no `ElementRange`. Every one of the 18
undo arms mirrors a redo arm (`dom/MutationReplayer.java:79-134`). A replay that takes a direction
keeps an if/else in the insertion and deletion arms.

`MutationReplayer.applyUndo` (`dom/MutationReplayer.java:79-107`) and `applyRedo` (`:109-134`) are
two mirrored switches over every record. For most records the undo is the redo of the opposite
record, and that fact is written twice, in two arms that nothing ties together.
`ElementModification.inverse()` (`message/mutation/ElementModification.java:90`) and
`AccidentalRestamp.inverse()` (`message/mutation/AccidentalRestamp.java:44`) are the pattern: the
replayer calls `restoreElementState(modification.inverse())` for the undo.

- **A. `List<Mutation> inverse()` on `Mutation`, one replay switch.** Each record states its
  inverse: `ElementReplacement` swaps its elements; `LineKeyChange` swaps its keys;
  `SpanAddition` ↔ `SpanRemoval` and `TieAddition` ↔ `TieRemoval` and
  `LineInsertion` ↔ `LineDeletion` answer each other; each of the six `DocumentMutation` records
  swaps its values; `ElementInsertion` answers an `ElementDeletion` of a range of one;
  `ElementDeletion` answers one `ElementInsertion` per deleted element, in ascending order
  (what `dom/MutationReplayer.java:84-88` loops over now). `undo` is
  `for m in reverse: inverse(m).forEach(redoOne)`, and `redoOne` is the current `applyRedo`.
  `applyUndo` and the second set of 18 arms go.
  - Pro: a new record cannot be given an undo that is not its redo's mirror, and the two arms that
    must agree are one fact on the record.
  - Con: `ElementDeletion` is the only record with more than one inverse (step 2 settled that
    `ElementInsertion` holds one element, C6), so every other `inverse()` answers a one-element
    list for its sake.
  - Con: `ElementInsertion.inverse()` builds an `ElementDeletion` with `ElementRange.single(index)`
    and `List.of(element)`, so `ElementRange` (`dom/StaffElementRun.java`) is used by both
    records' construction.
- **B. The two switches stay.**
  - Pro: no change; each arm is explicit; `DeliveredEditTest.deliveryCases` round-trips every
    record that an edit can make.
  - Con: the pairing of a record's undo and redo arm is checked only by that test, and a record
    that no edit can make today (`LyricsChange`, `FootnotesChange`, `RowHeightAdjustmentChange`,
    which the planned editors will make, `TODOS.md`) has no round-trip case.

I lean to A, because the existing two `inverse()` methods already show the replayer wants the
inverse and not a second arm, and because three records have no test that ties their arms.

## Confirmations

**Decision: confirmed as written, except:**

- **C1:** the pattern of `ElementDeletion` at `dom/MutationReplayer.java:82` and `:112` changes
  with the components; it is not unchanged.
- **C5:** replaced, because D1-A is built. `ModificationSession.modifyElement` and the factory
  `ElementModification.recording`, which runs a mutator, go. `Line.write` builds the
  `ElementModification` before the live write — `beforeElement` a clone of the element,
  `afterElement` the writes `applied` to a clone — and sends it through `Song.applyChange`
  (`dom/Song.java:619-624`), with the live writes as the change it applies. `maintainInvariant`
  already takes it (`dom/KeyInheritance.java:134-135`), and `decideAccidentalsAfter` reads it there.
  This retires the `@Nullable` return, the null check in `Song.modifyElement`, the
  `requireOpenEdit("modifyElement")` site and the `recordsChanges` branch at
  `dom/EditSession.java:305-308`. A load already discards every record in `applyChange`
  (`dom/EditSession.java:290-294`), so a discarded record in a load is no con.

### C1. `ElementDeletion` holds its first index and its elements; the range is derived

`message/mutation/ElementDeletion.java:35` becomes
`ElementDeletion(Line line, int begin, List<StaffElement> deletedElements)` with
`ElementRange range()` answering `new ElementRange(begin, begin + deletedElements.size() - 1)`.
The Javadoc states "`deletedElements` … `range.size()` of them" (`:33`), and the public
constructor accepts any pair. The one producer is `dom/Line.java:549`, which passes
`List.copyOf(getElements(range))` with the same `range`. The readers of the range
(`dom/ChainEdit.java:232`, `dom/TieReach.java:89`, `ui/selection/Selection.java:116`,
`undo/UndoHistory.java:336`, `dom/MutationReplayer.java:82-88`) read `range()` or `begin()`
unchanged. A form that keeps the range and drops the list's count is not possible: the list holds
the elements.

Ruled out: keeping both components and checking the count in the compact constructor, which is a
guard against a producer that does not exist.

### C2. `RowHeightAdjustmentChange` holds `Ss`

`message/mutation/RowHeightAdjustmentChange.java:26` holds `Double oldValue, Double newValue`, and
`dom/Song.java:332` takes a bare `double` stored in a field named `rowHeightAdjustmentSs`
(`Song.java`, `getRowHeightAdjustmentSs` at `:273`). `Ss` (`dom/Ss.java`) is a record, so
`DocumentMutation.changesNothing` (`DocumentMutation.java:34`) compares it by `equals`. The field,
the getter, `Song.setRowHeightAdjustmentSs` and the record take `Ss`; the file boundary converts
once: `io/musicxml/HeaderMapper.java:142` (reads the file) makes the `Ss`, and
`io/musicxml/HeaderBuilder.java:189` (the only other production reader) reads `.value()`.
`MutationReplayer.java:106` and `:131` pass the record's `Ss` through.

### C3. `ElementField.affectsDuration()` replaces `DURATION_AFFECTING`

`message/mutation/ElementField.java:46` is a public mutable `EnumSet`, read at one site,
`dom/Tuplet.java:209`. It becomes a method on the enum, answered by an exhaustive switch, so a new
field cannot be added without saying whether it changes duration. `Tuplet.outcomeForModification`
then asks `fields.stream().anyMatch(ElementField::affectsDuration)`.

What stays in `Tuplet`: the `FERMATA` case (`dom/Tuplet.java:205`). That a fermata on an interior
note removes a tuplet is the tuplet's own rule, with its own reason
(`TupletValidator.Reason.FERMATA`), not a property of the field; stated without naming `Tuplet`
there is no domain sentence for it.

### C4. `ElementField.entersAccidentalChain()` replaces `ChainEdit.WALKED_FIELDS`

`dom/ChainEdit.java:247-248` holds `EnumSet.of(PITCH, ACCIDENTAL, KEY)` as the fields that the walk
reads. The sentence "a change to this field can change which accidental is in force" is
domain-defined, so it is a method on `ElementField` answered by an exhaustive switch, and
`ChainEdit.ofModification` asks it. `KeyInheritance.modificationKeyMove`
(`dom/KeyInheritance.java:142`) keeps `fields.contains(ElementField.KEY)`: it asks about one
specific field and no set.

### C5. `ModificationSession.modifyElement` returns nothing; the walk's input comes by a callback

`dom/ModificationSession.java` (`abstract @Nullable ElementModification modifyElement`) is
`@Nullable` honestly in no case: it answers null exactly when the session does not record
(`dom/LoadSession.java` always, `dom/EditSession.java:313-316` under a suspension), and
`Song.modifyElement` (`dom/Song.java:636-641`) reads the null only to skip
`decideAccidentalsAfter`, which already returns at its first line when `repairsItself()` is false
(`Song.java:648`), and a load and a suspension both answer false. So the answer is always derivable
from the session. The method becomes `void modifyElement(Line, int, …, Consumer<ElementModification> recorded)`:
the session calls `recorded` with the record when it recorded one, and `Song` passes
`this::decideAccidentalsAfter`. The null check and the `@Nullable` go. (Under D1 the parameters
other than the callback change as D1 settles.)

Ruled out: an `Optional` return, which is the same absence in a wrapper; making `LoadSession`
build a record that it discards, which clones the element twice in every load for a value that no
one reads.

### C6. `Selection.Range.splicedFor` has no `default` arm

`ui/selection/Selection.java:107-118` ends in `default -> this`. A new mutation that moves element
indices therefore leaves a selection untouched with no compile error. The switch lists every other
mutation with `-> this` (`ElementReplacement`, `ElementModification`, `LineInsertion`,
`LineDeletion`, `LineKeyChange`, `SpanAddition`, `SpanRemoval`, `TieAddition`, `TieRemoval`,
`AccidentalRestamp`, `DocumentMutation`), and the two guarded arms get an unguarded second arm for
the other lines, as `dom/SongStartRule.java:98-118` lists them. The sealed partition of step 2
makes the last group one arm, `DocumentMutation`.

### C7. `ScoreViewController.invalidateMetadataViews` has no `default` arm

`ui/component/ScoreViewController.java:604-618` ends in `default -> { }`. It becomes an exhaustive
switch whose last arm lists the mutations that no metadata view shows, so a new `DocumentMutation`
record compiles only after it is classified. The Javadoc sentence about the `default` arm
(`:598-601`) goes with it.

### C8. `EditSession.requireOpenEdit` stays

`dom/EditSession.java:213-221` throws `IllegalStateException` when `applyChange`, `modifyElement` or
`report` runs outside a bracket. Producers: every public mutator of `Line` and `Song` called by
code that is not inside `Song.edit` or `Song.withModification`; the production callers all pass
through a bracket (query: `ide_find_references` on `Song#withModification` and `Song#edit`), and
tests do not. A type that carried the fact would be a token that every mutator takes. It cannot be
had: `withModification` joins an outer bracket from code that does not know whether one is open
(`Song.change` at `dom/Song.java:347-351`, `Song.insertEmptyLine`, the rules at
`dom/EditSession.java:135-139`), so the token would be `song.currentEdit()`, which is the same
runtime check. The guard throws and has no test, by *Guards* in `design.md`.

### C9. `LineKeyChange`'s `@Nullable Key` pair stays

`message/mutation/LineKeyChange.java:35`. Honestly partial: null is the stored value "this line
inherits" that `Line.getKey()` gives, and `Line.writeKey(@Nullable Key)` (`dom/Line.java:160`)
writes it back. Settled by step 2 (C6).

### C10. The cast in `ChainEdit.modified` stays

`dom/ChainEdit.java:160-166` casts `after` to `NoteElement` when `before` is one. The two elements
are the clones that `ElementModification.recording` takes of one element, so they have one class;
the one production caller is `ChainEdit.ofModification` (`:255`), and the other callers are
`src/test/java/songscribe/dom/AccidentalChainTest.java:338`, `:371`. A type for it is
`ElementModification<E extends StaffElement>`, and no producer can supply `E`: `Line.modifyElement`
looks the element up at run time. Under D1-A `Line.write(E element, …)` does know `E`, but the
record is read through `Mutation` patterns, where it is `ElementModification<?>` again.

### C11. The `line` and the bare `int` components of the records stay

- `TieAddition(Line line, NoteElement anchor)` and `TieRemoval` (`message/mutation/TieAddition.java:32`,
  `TieRemoval.java:32`): `line` is the line of the anchor when the record is made, but it is held
  as data because the record is read after the anchor left the line. The two producers are
  `dom/Line.java:735`, `:749`, which pass the receiver. No type that derives it from the anchor
  can be used at the replay, where `Line.addTie(anchor)` names the line that the record held
  (`dom/MutationReplayer.java:101`, `:125`).
- `SpanAddition`, `SpanRemoval`: `dom/LineSpans.java:120`, `:133` pass the registry's own line;
  the anchor may have left the line when a modification rule records the removal
  (`SpanRemoval.java:30-31`), so it cannot be derived from the span at all.
- `AccidentalRestamp(Line, NoteElement, …)`: `dom/Song.java:661` and
  `dom/ProvisionalInsertion.java:120` pass the walk's own line for that note.
- `LineInsertion(int lineIndex, Line line)`, `LineDeletion`: `dom/Song.java:395`, `:404` pass the
  index that the line is put at or taken from. The index is not the line's own at construction of
  an insertion (the line is not in the list yet).
- `int index` of `ElementInsertion`, `ElementReplacement`, `ElementModification`: one `int` in
  each record, so no sibling transposes with it.

In none of them can a production caller produce a mismatch: the only constructors run inside `dom`
with the owner's own values (query: `ide_search_text` on `new (ElementInsertion|…|AccidentalRestamp)\(`
over `src/main`, 20 matches, all in `dom`). `Cursor` is not used for `line` + `index`: it holds a
line *index*, which is not stable after the line leaves the song.

### C12. `DocumentMutation`'s "neither value is null" is carried, not checked

`message/mutation/DocumentMutation.java:24-25`. Every component type is non-null under
`@NullMarked` (`String`, `Tempo`, `SongMetadata`, `DocumentFonts`, `Ss` after C2), so
`changesNothing()` has no null path and no guard exists to retire. The Javadoc sentence is a
step-4 matter.
