# Sub-plan: Step 3 — Unrepresentable states and placement in `message/mutation`

**Type:** Sub-plan  <br>
**Parent:** plans/design-pass-13/record.md → Step 3  <br>
**Created:** 2026-12-17  <br>
**Status:** Complete

---

Paths are relative to `src/main/java/songscribe/` unless they start with `src/`, `plans/` or `guides/`.
Java edits go through `Edit`, `ide_insert_member`, `ide_refactor_rename` (with
`relatedRenamingStrategy: "none"`), `jet_brains_safe_delete` and `jet_brains_move`; never through Bash.
Read `.claude/rules/ide.md`, `.claude/rules/contracts.md`, `.claude/rules/java.md`,
`guides/conventions/comments.md` and `guides/conventions/null-handling.md` before the first edit. Every
Javadoc follows `contracts.md`: it states only what a caller must know, and never history. Every
number in logic is a named constant. Do not compile before the gate phase (Phase 9); the
tree is not expected to compile between phases.

## Purpose

Delivers the decisions of `plans/design-pass-13/findings-3.md`:

- **D1.** A write to an element is a value, `ElementWrite`. `Line.write` is the one way to write an
  element that is on a line, and it records the change. `ElementWrite.applied`/`appliedAll` is the one
  way to write a detached element or a clone. The setters of `StaffElement` and its subclasses are
  package-private in `dom`.
- **D2.** `List<Mutation> inverse()` on `Mutation`, one replay switch in `MutationReplayer`;
  `applyUndo` goes.
- **C1** `ElementDeletion(Line line, int begin, List<StaffElement> deletedElements)` with a derived
  `range()`. **C2** `RowHeightAdjustmentChange` and the song's row height hold `Ss`. **C3**
  `ElementField.affectsDuration()` replaces `DURATION_AFFECTING`. **C4**
  `ElementField.entersAccidentalChain()` replaces `ChainEdit.WALKED_FIELDS`. **C5** (as amended by
  D1) `Line.write` builds the `ElementModification` before the live write and sends it through
  `Song.applyChange`; `modifyElement` of `ModificationSession`, `EditSession`, `LoadSession`, `Song`
  and `ElementModification.recording` go, and `ElementModification.fields()` is an immutable
  `Set<ElementField>`. **C6**, **C7**: no `default` arm in `Selection.Range.splicedFor` and
  `ScoreViewController.invalidateMetadataViews`.
- **C8–C12 need no change:** `EditSession.requireOpenEdit` stays; `LineKeyChange`'s `@Nullable Key`
  pair stays; the cast in `ChainEdit.modified` stays; the `line` and bare `int` components of the
  records stay; `DocumentMutation`'s "neither value is null" sentence is step 4's.

It adds no new test of its own and runs no end-to-end test. It does not change what the app shows
or does. `NoteElement.untieDetached` stays public: it throws on an element in a line, so it cannot
bypass recording.

## Implementation Approach

### `ElementWrite` (in `dom`)

`public sealed abstract class ElementWrite<E extends StaffElement>`. A class and not an interface of
records, because `applyTo` must be package-private, and an interface method is public: a public
`applyTo` would let any caller write a live element and so bypass `Line.write`. Its subclasses are
nested `public static final` classes, each with a public constructor and no setters. Members:

- `public abstract ElementField field()`
- `abstract void applyTo(E element)` (package-private; writes `element` in place)
- `public final E applied(E element)` — a clone of `element` with this write applied; `element` is
  untouched. `@SuppressWarnings("unchecked")` on the cast: `StaffElement.clone()` answers the
  receiver's own class.
- `public static <E extends StaffElement> E appliedAll(E element, List<? extends ElementWrite<? super E>> writes)`
  — one clone, every write applied to it in order. A `@SafeVarargs` overload takes
  `ElementWrite<? super E>...` and delegates with `List.of`. `applied` delegates to it.
- `public static Set<ElementField> fieldsOf(List<? extends ElementWrite<?>> writes)` — immutable
  (`Collections.unmodifiableSet` of an `EnumSet` filled from the writes).
- `public static ElementWrite<NoteElement> pitchedAs(NoteElement source)` — the write that gives a note
  the intent of `source`: `source.accidentalState().intent() instanceof AccidentalState.Chosen chosen`
  → `new Choose(chosen.sounding())`, otherwise `new Adopt()`.

Nested subclasses, one per way of writing a field (the setter or method each applies is in brackets):

| Subclass | Extends | `field()` | Applies |
|---|---|---|---|
| `SetSlide(Slide)` | `ElementWrite<NoteElement>` | `SLIDE` | `setSlide` |
| `RemoveSlide()` | `ElementWrite<NoteElement>` | `SLIDE` | `removeSlide` |
| `SetStem(Stem)` | `ElementWrite<NoteElement>` | `STEM` | `setStem` |
| `SetStaffPosition(StaffPosition)` | `ElementWrite<NoteElement>` | `PITCH` | `setStaffPosition` |
| `Choose(Accidental)` | `ElementWrite<NoteElement>` | `ACCIDENTAL` | `choose` |
| `Adopt()` | `ElementWrite<NoteElement>` | `ACCIDENTAL` | `adopt` |
| `PutArticulation(Articulation)` | `ElementWrite<NoteElement>` | `ARTICULATION` | `putArticulation` |
| `RemoveArticulation(ArticulationType)` | `ElementWrite<NoteElement>` | `ARTICULATION` | `removeArticulation` |
| `ClearArticulations()` | `ElementWrite<NoteElement>` | `ARTICULATION` | `clearArticulations` |
| `CopyArticulations(NoteElement source)` | `ElementWrite<NoteElement>` | `ARTICULATION` | `copyArticulationsFrom` |
| `SetDots<E extends StaffElement & Dottable>(Dots)` | `ElementWrite<E>` | `DOT_COUNT` | `switch` over the sealed `Dottable`: `NoteElement.setDots`, `RestElement.setDots` |
| `SetKey(Key)` | `ElementWrite<KeyChangeElement>` | `KEY` | `setKey` |
| `SetUserXOffset(double)` | `ElementWrite<StaffElement>` | `USER_X_OFFSET` (new) | `setUserXOffsetSs` |
| `PutAttachment(Attachment)` | `ElementWrite<StaffElement>` | `attachment.kind().field()` | `putAttachment` |
| `RemoveAttachment(AttachmentKind<?>)` | `ElementWrite<StaffElement>` | `kind.field()` | `removeAttachment` |
| `PutLyric(Script, Lyric)` | `ElementWrite<StaffElement>` | `LYRIC` | `putLyric` |
| `RemoveLyric(Script)` | `ElementWrite<StaffElement>` | `LYRIC` | `removeLyricForScript` |

`Dottable.setDots` is removed from the interface (an interface method is public); `NoteElement.setDots`
and `RestElement.setDots` become package-private, and `SetDots` applies through the `switch`.

### `Line.write`

`@SafeVarargs public final <E extends StaffElement> void write(E element, ElementWrite<? super E>... writes)`,
`element` on this line, at least one write. In this order: `index = getElementIndex(element)`; the
span sweep `spans.sweep(new ElementChange.Modification(this, index, ElementWrite.fieldsOf(list)))`
(before the clones, because a sweep that removes a tie rewrites the anchor note); `modification =
ElementModification.from(this, index, element, list)`;
`song.applyChange(modification, () -> list.forEach(write -> write.applyTo(element)))`. `Song.applyChange`
already runs `keyInheritance.maintainInvariant` (which asks `keyMoveOf`, which answers
`modificationKeyMove` for an `ElementModification`) and `decideAccidentalsAfter`, so
`KeyInheritance.maintainAfterModification` and `Song.modifyElement` have no remaining caller.
`LyricRun` declares `<E extends StaffElement> void write(E element, ElementWrite<? super E>... writes)`
(`@SuppressWarnings("unchecked")` on the abstract declaration); `Line` implements it with the method
above and `DetachedRun` with `@SafeVarargs public final`, applying each write directly.

### `ElementModification`

Keeps its private constructor. `recording` is replaced by
`public static <E extends StaffElement> ElementModification from(Line line, int index, E element, List<? extends ElementWrite<? super E>> writes)`:
`beforeElement = element.clone()`, `afterElement = ElementWrite.appliedAll(element, writes)`,
`fields = ElementWrite.fieldsOf(writes)`. The two clones are of one element and of one class by
construction. `fields()` answers `Set<ElementField>`. `inverse()` answers `List<Mutation>` (D2).

### `Mutation.inverse`

`List<Mutation> inverse()` on `Mutation`. Replaying every element of the list through the redo arm, in
list order, takes back the record. Per record:

| Record | `inverse()` |
|---|---|
| `ElementInsertion(line, index, element)` | `ElementDeletion(line, index, List.of(element))` |
| `ElementDeletion(line, begin, deletedElements)` | one `ElementInsertion(line, begin + i, deletedElements.get(i))` per element, ascending `i` |
| `ElementReplacement(line, index, oldElement, newElement)` | the same with the two elements swapped |
| `ElementModification` | the same with `beforeElement` and `afterElement` swapped |
| `LineKeyChange(line, oldKey, newKey)` | keys swapped |
| `SpanAddition(line, span)` ↔ `SpanRemoval(line, span)`; `TieAddition(line, anchor)` ↔ `TieRemoval(line, anchor)` | each answers the other |
| `LineInsertion(lineIndex, line)` ↔ `LineDeletion(lineIndex, deletedLine)` | each answers the other |
| `AccidentalRestamp` | `before` and `after` swapped |
| `SongMetadataChange`, `TempoChange`, `FootnotesChange`, `RowHeightAdjustmentChange`, `LyricsChange`, `FontChange` | `oldValue` and `newValue` swapped |

`MutationReplayer.undo` is: for `i` from the last record to the first, replay each of
`mutations.get(i).inverse()` with the one switch; `redo` replays each record with the same switch. The
one switch is the current `applyRedo`.

### Key code touchpoints

- `message/mutation/ElementField.java`, `ElementModification.java`, `ElementDeletion.java`,
  `Mutation.java`, `RowHeightAdjustmentChange.java`, and the other 17 records.
- `dom/Line.java` (the two `modifyElement` overloads, `applyChange`, `:549`),
  `dom/Song.java` (`modifyElement`, `applyChange`, `decideAccidentalsAfter`, row height at `:84`,
  `:273`, `:332`), `dom/ModificationSession.java`, `dom/EditSession.java` (`modifyElement`),
  `dom/LoadSession.java:105`, `dom/KeyInheritance.java` (`maintainAfterModification`,
  `modificationKeyMove`, `keyMoveOf`), `dom/ChainEdit.java:247-255`, `dom/Tuplet.java:198-209`,
  `dom/MutationReplayer.java`, `dom/LyricRun.java:44`, `dom/LyricPosition.java:183`,
  `dom/LyricChain.java:1141`, `:1146`, `dom/DetachedRun.java`.
- The detached writers and previews of Phase 5.
- Tests: Phase 8.

## Plan

### Status Dashboard

| Phase | Description | Status |
|-------|-------------|--------|
| 1 | [Types](#-phase-1-types) | ✅ Complete |
| 2 | [The recorded route](#-phase-2-the-recorded-route) | ✅ Complete |
| 3 | [Writes inside dom](#-phase-3-writes-inside-dom) | ✅ Complete |
| 4 | [Writes on live elements outside dom](#-phase-4-writes-on-live-elements-outside-dom) | ✅ Complete |
| 5 | [Writes on detached elements and clones](#-phase-5-writes-on-detached-elements-and-clones) | ✅ Complete |
| 6 | [Readers of the new types](#-phase-6-readers-of-the-new-types) | ✅ Complete |
| 7 | [Delete what the types retire](#-phase-7-delete-what-the-types-retire) | ✅ Complete |
| 8 | [Tests](#-phase-8-tests) | ✅ Complete |
| 9 | [Gate](#-phase-9-gate) | ✅ Complete |

## ✅ Phase 1: Types

**Status:** Complete  <br>
**Recommended model/effort:** Opus, medium — new public types with full contracts; a wrong signature cascades into every later phase

### Tasks
1. Read `message/mutation/ElementField.java`, `ElementModification.java`, `ElementDeletion.java`,
   `Mutation.java`, `RowHeightAdjustmentChange.java`, `AccidentalRestamp.java`, and
   `dom/StaffElement.java`, `NoteElement.java`, `RestElement.java`, `KeyChangeElement.java`,
   `Dottable.java`, `AttachmentKind.java`.
2. `ElementField`: add the constant `USER_X_OFFSET` (the sideways offset the user gave an element).
   Add `public boolean affectsDuration()` (true for `DOT_COUNT` only) and
   `public boolean entersAccidentalChain()` (true for `PITCH`, `ACCIDENTAL`, `KEY`), each an exhaustive
   `switch (this)` with every constant named and no `default`. Javadoc of each: the domain sentence
   ("a modification of this field changes how long the element sounds"; "a change to this field can
   change which accidental is in force"), and that a new field must be classified. Do not delete
   `DURATION_AFFECTING` yet (Phase 7).
3. Write the contract of `ElementWrite` before its code. Class Javadoc: a write to one element as a
   value; `Line.write` records it on an element that is on a line; `applied` and `appliedAll` write a
   detached element or a clone without touching the original; it is an abstract class and not an
   interface of records so that `applyTo` stays package-private, which keeps every in-place write
   behind `Line.write` (why: a public `applyTo` bypasses the recorded change and undo then misses the
   write). Full contract on `appliedAll`: `@invariant` the argument is unchanged and the result is a
   clone of it; `@invariant` the writes apply in list order; precondition: every write fits the
   element (the type parameter carries it). Contract of `fieldsOf`: the fields the writes name, immutable.
   Contract of `pitchedAs`: the result gives a note the intent that `source` holds.
4. Create `dom/ElementWrite.java` from *`ElementWrite`* in the approach, with every nested subclass
   of the table. `SetDots.applyTo` is a `switch (element)` over `Dottable` with a `NoteElement` arm and
   a `RestElement` arm, no `default`. `PutAttachment.field()` is `attachment.kind().field()`.
5. `ElementModification`: replace `recording` with `from` (signature in the approach); `fields` is a
   `Set<ElementField>` field and accessor; Javadoc of `from`: `beforeElement` and `afterElement` are
   clones of `element` taken around `writes`, the original element is untouched, and `writes` is not
   empty. Update the class Javadoc: it no longer says "only {@link #recording} may take the clones".
   `inverse()` answers `List<Mutation>` (task 7).
6. `ElementDeletion` (C1): `public record ElementDeletion(Line line, int begin, List<StaffElement> deletedElements)
   implements LineScopedMutation`, with the compact constructor `deletedElements = List.copyOf(deletedElements)`
   and `public ElementRange range()` answering `new ElementRange(begin, begin + deletedElements.size() - 1)`.
   Javadoc: the removed elements, in order, starting at `begin`; the range is derived from them.
7. Write the contract of `Mutation.inverse` before its code, as a full contract: `@invariant`
   replaying the inverses through the redo arm, in list order, takes back the record's effect; the
   inverse of each element of the result takes back that element; a record names its own inverse, so
   a new record cannot compile without one. Add `List<Mutation> inverse();` to `Mutation`. Implement it
   on every record per *`Mutation.inverse`* in the approach (23 types; `LineScopedMutation` and
   `DocumentMutation` stay abstract). `ElementModification` and `AccidentalRestamp` change their
   existing `inverse()` to answer `List<Mutation>` (`List.of(swapped)`). `ElementModification` builds
   its swap with its private constructor. `ElementRange` is no longer built by `ElementInsertion`.
8. `RowHeightAdjustmentChange` (C2): `record RowHeightAdjustmentChange(Ss oldValue, Ss newValue)
   implements DocumentMutation`. `DocumentMutation.changesNothing` compares by `equals` and needs no
   change.
9. Snapshot: `git add -A && git stash store -m "design pass 13: step 3" "$(git stash create)"`.

## ✅ Phase 2: The recorded route

**Status:** Complete  <br>
**Recommended model/effort:** Opus, medium — the ordering of sweep, clone and write decides what undo restores; the replay switch merges two mirrored switches

### Tasks
1. Read `dom/Line.java` (both `modifyElement` overloads and `applyChange`), `dom/Song.java`
   (`modifyElement`, `applyChange`, `decideAccidentalsAfter`), `dom/EditSession.java`,
   `dom/LoadSession.java`, `dom/ModificationSession.java`, `dom/KeyInheritance.java`,
   `dom/LyricRun.java`, `dom/DetachedRun.java`, `dom/MutationReplayer.java`.
2. Write the contract of `Line.write` before its code, as a full contract: `@effects` afterwards the
   element holds the writes in order, and the song's edit holds exactly one `ElementModification` of
   it, so undo restores the element in place and keeps its identity; `@effects` the spans, the key
   invariant and the accidental states are judged by the fields of the writes, as for every recorded
   change; preconditions: `element` is on this line, `writes` is not empty, and an edit is open
   unless the song is loading or recording is suspended (then the write lands and nothing is
   recorded); why `write` is the only route (a write outside it is invisible to undo and the chain walk).
3. `dom/Line.java`: replace both `modifyElement` overloads with `write` as in *`Line.write`*; delete
   the `@Override` of `LyricRun.modifyElement`.
4. `dom/LyricRun.java`: replace the abstract `modifyElement(int, ElementField, Runnable)` (`:44`)
   with the varargs `write`; its class Javadoc (`:37`) names `write` instead of `modifyElement`. In
   `removeSlide(int index)` (`:166-180`): `write(note, new ElementWrite.RemoveSlide())`.
   `dom/DetachedRun.java`: `public final` `@SafeVarargs write` applying `write.applyTo(element)` for
   each write.
5. `dom/MutationReplayer.java`: `undo` replays `mutations.get(i).inverse()` for `i` from last to first;
   `redo` replays each record; both through one private `replay(Mutation)` that is the current
   `applyRedo` body. Delete `applyUndo`. The `ElementDeletion` arm is
   `case ElementDeletion deletion -> deletion.line().removeRange(deletion.range())`.
   `restoreElementState`, `restoreAccidentalState` and `applyLyricsField` stay. Update the class
   Javadoc if it names two switches.
6. `dom/Song.java`: `applyChange` Javadoc says the key invariant is brought up to date by this method
   alone (delete "or {@link #modifyElement}"). The `withModification` Javadoc that states recording
   completeness names `Line.write`.
7. Snapshot: `git add -A && git stash store -m "design pass 13: step 3" "$(git stash create)"`.

## ✅ Phase 3: Writes inside dom

**Status:** Complete  <br>
**Recommended model/effort:** Sonnet, low — applies `ElementWrite` and `Line.write` of Phases 1–2 at seven sites inside `dom`

### Tasks
1. `dom/KeyEdit.java:230` (`commit`): `line().write(keyChange, new ElementWrite.SetKey(key))`.
2. `dom/LyricPosition.java:183`: replace `modifyElement(ElementField, Runnable)` with
   `void write(ElementWrite<StaffElement> write) { run.write(element(), write); }`.
3. `dom/LyricChain.java:1141`, `:1146`: `replaceLyric` → `position.write(new ElementWrite.PutLyric(script, lyric))`;
   `eraseLyric` → `position.write(new ElementWrite.RemoveLyric(script))`; drop the unused local `element`.
4. `dom/MetronomeMarks.java:101` (`removeUnreported`): `line.write(element, new ElementWrite.RemoveAttachment(AttachmentKind.METRONOME))`.
5. `dom/AttachmentLoadPass.java:52`: `line.write(element, new ElementWrite.RemoveAttachment(kind))`.
6. `dom/ProvisionalPitchShift.java:136-141` (`commit`): replace the `PITCH_AND_ACCIDENTAL` constant and the
   `modifyElement` call by `line.write(note, new ElementWrite.SetStaffPosition(landedPosition))` when
   the note did not move and `line.write(note, new ElementWrite.SetStaffPosition(landedPosition), new ElementWrite.Adopt())`
   when it moved (`moved` stays). The first loop that puts each note back with the package-private
   `setStaffPosition` stays: it is the deliberate live write that the class Javadoc describes. Delete
   the constant and its imports.
7. Query `ide_find_references` on `songscribe.dom.Line#modifyElement` with `scope: project_production_files`;
   the only remaining hits must be in Phases 4–5 files. Comments naming `modifyElement` in `dom`
   (query `ide_search_text` `modifyElement` with `context: comments`) now name `Line.write`.
8. Snapshot: `git add -A && git stash store -m "design pass 13: step 3" "$(git stash create)"`.

## ✅ Phase 4: Writes on live elements outside dom

**Status:** Complete  <br>
**Recommended model/effort:** Sonnet, medium — each site writes a live element and reads the result of its own preceding call; local judgment on the parameters that disappear

### Tasks
1. `ui/action/UIAction.java:194-253` (`ElementModifiable`): delete `applyToElement` and
   `modifiedFields()`; add `ElementWrite<? super E> writeFor(Line line, int index, E element, Toggle toggle)`
   (`line` and `index` locate the element for an action that reads the line). In `plan`: for each admitted
   element `var write = writeFor(line, index, admitted, toggle); var standIn = write.applied(admitted);`
   then `admit(standIn)` as now, and `changes.add(new PendingChange(index, standIn))`; delete the comment
   that says "Safe on a detached clone". In `modifyAll`: `var admitted = admit(line.getElement(index));
   if (admitted != null) { line.write(admitted, writeFor(line, index, admitted, toggle)); }`.
2. The six implementers each replace `applyToElement` + `modifiedFields` + the `MODIFIED_FIELDS` constant
   with `writeFor`:
   - `ui/action/DotAction.java:122` → `new ElementWrite.SetDots<E>(toggle == Toggle.APPLY ? dots : Dots.NONE)`.
   - `ui/action/AccidentalAction.java:219` → `new ElementWrite.Choose(toggle == Toggle.APPLY ? accidental : keyAlterationAt(line, index, element))`.
   - `ui/action/ArticulationAction.java:108` → `toggle == Toggle.REMOVE ? new ElementWrite.RemoveArticulation(articulationType) : new ElementWrite.PutArticulation(new Articulation(articulationType))` (a single ternary of two `ElementWrite<NoteElement>`).
   - `ui/action/DynamicMarkingAction.java:102` → `RemoveAttachment(AttachmentKind.DYNAMIC)` for `REMOVE`, else `PutAttachment(new DynamicAttachment(dynamicType))`.
   - `ui/action/FermataAction.java:67` → `PutAttachment(new FermataAttachment())` for `APPLY`, else `RemoveAttachment(AttachmentKind.FERMATA)`.
   - `ui/action/NoteOnlyAction.java` declares only `implements UIAction.ElementModifiable<NoteElement>`; change nothing there beyond what the compiler asks.
3. `ui/dialog/AttachmentDialogController.java:80-87` `modifyTarget`: signature
   `protected final AfterCommit modifyTarget(AttachmentOp op, ElementWrite<StaffElement>... writes)` with
   `@SafeVarargs`; body `line.getSong().edit(opLabel(op), () -> line.write(target.element(), writes))`;
   delete the `elementIndex` and `field` locals and the Javadoc sentence about the resolved index.
   Callers: `:115` `removal()` → `modifyTarget(AttachmentOp.REMOVE, new ElementWrite.RemoveAttachment(kind()))`;
   `ui/dialog/AnnotationController.java:60-79` `commit` → writes `RemoveAttachment(kind())` first when
   `placementChanged`, then `PutAttachment(new AnnotationAttachment(change))`, built into one varargs call
   (use `placementChanged ? modifyTarget(op, remove, put) : modifyTarget(op, put)`);
   `ui/dialog/MetronomeDialogController.java:91` → `modifyTarget(commitOp(), new ElementWrite.PutAttachment(markOf(values)))`.
   Check the other `modifyTarget` callers with `ide_find_references` and convert each the same way.
4. `ui/MusicEditOperations.java`: `:329-332` `stripInteriorPointDynamics` → `line.write(element, new ElementWrite.RemoveAttachment(AttachmentKind.DYNAMIC))`;
   its Javadoc (`:316-319`) says removal goes through `Line#write`. `:385-409` `applyStemChange`: delete the
   `stemFields` parameter and `line.write(note, new ElementWrite.SetStem(stem))`; delete the `stemFields`
   local and argument at each caller (`modifyStemDirection` and the beam-group loop) and the unused imports.
5. `ui/SlideOperations.java:137`: `line.write(element, new ElementWrite.SetSlide(slide))`.
6. `ui/edit/GraceModeManager.java:569`: `line.write(note, new ElementWrite.SetSlide(Slide.GLISSANDO))`.
7. `ui/component/ScoreViewController.java`: `:939` → `line.write(note, new ElementWrite.RemoveArticulation(type))`;
   `:967` → `line.write(element, new ElementWrite.RemoveAttachment(kind))`; delete the `elementIndex`
   locals in `deleteAttachment` and the articulation arm when they have no other reader.
8. Query `ide_find_references` on `songscribe.dom.Line#modifyElement`: the only remaining hits are in tests.
9. Snapshot: `git add -A && git stash store -m "design pass 13: step 3" "$(git stash create)"`.

## ✅ Phase 5: Writes on detached elements and clones

**Status:** Complete  <br>
**Recommended model/effort:** Opus, medium — the writes change from in-place to "answer the written clone"; each site's holder of the element must adopt the result, and a site that reads the old object's identity is a design question

### Tasks
Rule for every site: an element that is on a line is written with `line.write`; an element in no line is
replaced by `ElementWrite.appliedAll(element, writes)` or `applied`, and the holder keeps the returned
clone. A loader that sets fields one tag at a time collects the writes in a local `List` and applies
them once at the end of the element. Decide a site's case by `getParentLine()` at that point of the
code. Where an object's identity is read afterwards (a cache, a map key, a field), report it in the
final message instead of working around it.

1. Loaders:
   - `io/musicxml/NoteMapper.java:167` (`SetStaffPosition`), `:182`, `:185` (`SetStem`), `:190`
     (`SetDots<>`), `:196` (`SetUserXOffset`), `:232` (`Choose`), `:377` (`SetSlide(Slide.FALL)`), `:406`
     (`PutArticulation`), `:539` (`PutLyric`).
   - `io/musicxml/MeasureMapper.java:438` (`SetUserXOffset`, on the key change), `:591` (`SetUserXOffset`, on
     the breath mark element), `:1086` (`SetSlide(Slide.GLISSANDO)`).
   - `io/StaffElementIO.java:485` (`PutLyric`), `:508` (`SetStem`), `:530` (`SetDots`), `:569`
     (`SetStaffPosition`), `:585` (`Choose`), `:589`, `:591`, `:593` (`PutArticulation`), `:598`, `:600` (`SetSlide`).
   - `io/FormatMigrator.java:59`, `:62` (`RemoveAttachment`, `PutAttachment`), `io/DocumentValidation.java:57`
     (`attachUnique`: `PutAttachment`), `io/LegacyLyricsImporter.java:272`, `:288`, `:308`, `:325`, `:327` (`PutLyric`).
     `attachUnique`'s callers pass the element, so it takes the element's line when it has one and
     otherwise answers the written clone; read the callers (`ide_find_references`) and keep their
     contract coherent.
2. Previews and measurement:
   - `ui/edit/EditModeManager.java:213-245` `decorateElement(StaffElement)` becomes
     `static StaffElement decorated(StaffElement element)`, answering `ElementWrite.appliedAll` of
     `SetDots<>(…)` (a `Dottable`), then for a note `Choose`/`Adopt`, `ClearArticulations`, and
     `PutArticulation` for each selected articulation action. Its caller `makePreviewElement` returns
     `decorated(type.newInstance())`; convert every other caller (`ide_find_references`).
   - `ui/component/score/PreviewElementManager.java:733` `applyStaffPosition` becomes
     `static StaffElement withStaffPosition(StaffElement element, StaffPosition position)` answering
     `appliedAll(note, new SetStaffPosition(position))` for a note and `element` for any other; each
     caller (`ide_find_references`) adopts the result.
   - `ui/component/ScoreView.java:503` (`replacePreviewElement`): `EditModeManager.setPreviewElement` receives
     `appliedAll(note, new SetStaffPosition(currentNote.getStaffPosition()))` for a note.
   - `ui/component/score/PreviewElementOverlay.java:170` (`recordPreviewElement`): render the element that
     `withStaffPosition(previewElement, hover.staffPosition())` answers; it does not write the shared preview.
   - `ui/component/score/PreviewElementInserter.java:244-268` `replacementFor`: collect `SetDots<>`,
     `ElementWrite.pitchedAs(previewNote)`, `CopyArticulations(previewNote)`, `SetStaffPosition(hoverStaffPosition)`,
     `SetStem(previewNote.stem())` and apply them with `appliedAll` to the replacement note; the
     `Dottable` write applies to the replacement for both a note and a rest. Update the Javadoc line that says
     `existing` is left untouched.
   - `layout/LyricEditFitCalculator.java:57-81` `lyricEditFits`: replace the write-and-restore on the live
     element by `fitsInPlace(line, Map.of(candidate.index(), ElementWrite.appliedAll(element, lyric == null ? RemoveLyric : PutLyric)), lyricMeasurement)`
     (the existing `fitsInPlace` takes stand-ins); delete `applyLyric`, the `try/finally` and the Javadoc sentence
     about restoring.
   - `layout/InsertionSpacingCalculator.java:131-133` `hasRoomForSlides`: `ElementWrite.appliedAll(sourceElement, new SetSlide(slide))`
     in place of the clone and setter (`sourceElement` is a `NoteElement`).
3. `ElementWrite.pitchedAs` and `CopyArticulations` are used by `PreviewElementInserter` only; keep both.
4. Query `ide_find_references` on each public setter of Phase 7 task 2 with `scope: project_production_files`
   and `paths: ["!src/main/java/songscribe/dom/**"]`; each must come back empty.
5. Snapshot: `git add -A && git stash store -m "design pass 13: step 3" "$(git stash create)"`.

## ✅ Phase 6: Readers of the new types

**Status:** Complete  <br>
**Recommended model/effort:** Sonnet, low — applies the types of Phase 1 at each reader

### Tasks
1. C2, `dom/Song.java`: field `rowHeightAdjustmentSs` (`:84`) is `Ss`, initialized `new Ss(0)`;
   `getRowHeightAdjustmentSs()` answers `Ss`; `setRowHeightAdjustmentSs(Ss)` builds
   `new RowHeightAdjustmentChange(rowHeightAdjustmentSs, rowHeightAdjustment)`.
   `dom/MutationReplayer.java`: the two row-height arms pass the record's `Ss`.
   `io/musicxml/HeaderMapper.java:74`, `:142`, `:355`: the field keeps the parsed `double` and `:142` passes
   `new Ss(rowHeightAdjustmentSs)`. `io/musicxml/HeaderBuilder.java:189-192`: reads `.value()` for the
   zero test and the string.
2. C3, `dom/Tuplet.java:209`: `interiorChangedWhen(fields.stream().anyMatch(ElementField::affectsDuration))`;
   keep the `FERMATA` arm at `:205`; delete the `Collections` import if unused.
3. C4, `dom/ChainEdit.java:247-255` `ofModification`: `if (modification.fields().stream().noneMatch(ElementField::entersAccidentalChain)) { return null; }`;
   delete `WALKED_FIELDS`.
4. `dom/KeyInheritance.java:142` `modificationKeyMove(Line line, Set<ElementField> fields)`; delete
   `maintainAfterModification` (`:~100`) with its Javadoc.
5. C6, `ui/selection/Selection.java:106-119` `splicedFor`: delete `default -> this`; after the two
   guarded arms add `case ElementInsertion _, ElementDeletion _ -> this;` then
   `case ElementReplacement _, ElementModification _, LineInsertion _, LineDeletion _, LineKeyChange _,
   SpanAddition _, SpanRemoval _, TieAddition _, TieRemoval _, AccidentalRestamp _, DocumentMutation _ -> this;`.
   The guarded arms read `deletion.range()` unchanged. Update the Javadoc: the switch has no default arm,
   so a new mutation does not compile until it is decided here.
6. C7, `ui/component/ScoreViewController.java:604-618` `invalidateMetadataViews`: replace `default -> { }` by one arm listing every
   other `Mutation` record: `ElementInsertion _, ElementDeletion _, ElementReplacement _, ElementModification _,
   LineInsertion _, LineDeletion _, LineKeyChange _, SpanAddition _, SpanRemoval _, TieAddition _, TieRemoval _,
   AccidentalRestamp _, RowHeightAdjustmentChange _, LyricsChange _, FontChange _ -> { }`. Replace the
   Javadoc sentence about the `default` arm (`:598-601`) with: the last arm lists the mutations that no
   metadata view shows, so a new `DocumentMutation` record compiles only after it is classified. Add the
   imports it needs.
7. Readers of `ElementDeletion.range()` need no change (`range()` is derived): `dom/ChainEdit.java:232`,
   `dom/TieReach.java:89`, `dom/Tuplet.java:184`, `:233`, `ui/selection/Selection.java:116`,
   `undo/UndoHistory.java:336`. The one producer `dom/Line.java:549` becomes
   `new ElementDeletion(this, range.begin(), List.copyOf(getElements(range)))`.
8. Snapshot: `git add -A && git stash store -m "design pass 13: step 3" "$(git stash create)"`.

## ✅ Phase 7: Delete what the types retire

**Status:** Complete  <br>
**Recommended model/effort:** Sonnet, low — removes members whose callers Phases 2–6 moved

### Tasks
1. Delete with `jet_brains_safe_delete` (no `delete_even_if_used`; a remaining usage is a missed
   caller to fix at its cause): `ModificationSession.modifyElement`, `EditSession.modifyElement`,
   `LoadSession.modifyElement`, `Song.modifyElement`, `ElementModification.recording` (if still present),
   `MutationReplayer.applyUndo` (if still present), `ElementField.DURATION_AFFECTING`. In
   `EditSession` and `LoadSession` this retires the `recordsChanges` branch, the
   `requireOpenEdit("modifyElement")` site and the `@Nullable ElementModification` return. Fix the
   `ModificationSession` and `EditSession` Javadocs and the `requireOpenEdit` Javadoc
   (`dom/EditSession.java:213-221`) that name `modifyElement`.
2. Make package-private (`Edit`, removing `public`) every public setter that no caller outside `dom`
   remains for: `StaffElement.setUserXOffsetSs`, `putAttachment`, `removeAttachment`, `putLyric`,
   `removeLyricForScript`; `NoteElement.setStaffPosition`, `setStem`, `setDots`, `setSlide`,
   `putArticulation`, `removeArticulation`, `clearArticulations`, `copyArticulationsFrom`, `choose`, `adopt`;
   `RestElement.setDots`; `KeyChangeElement.setKey`. Delete `NoteElement.pitchAs` (its use is
   `ElementWrite.pitchedAs`). Delete `Dottable.setDots`; a `dom` caller that wrote through a `Dottable`
   switches over the sealed type or calls the leaf. Each setter's Javadoc keeps only what a caller in
   `dom` needs (it is no longer a public API). Query `ide_find_references` on each with
   `paths: ["!src/main/java/songscribe/dom/**"]` before the change; a hit is a missed Phase 4–5 site.
3. Comments that name a deleted member: `ide_search_text` `modifyElement|applyUndo|DURATION_AFFECTING|WALKED_FIELDS|recording|applyToElement|modifiedFields` with `context: comments` over
   `src/main` and `src/test`; rewrite each to state the present route.
4. Snapshot: `git add -A && git stash store -m "design pass 13: step 3" "$(git stash create)"`.

## ✅ Phase 8: Tests

**Status:** Complete  <br>
**Recommended model/effort:** Sonnet, medium — rewrites the sites of existing tests that name a deleted or changed member; adds no test

### Tasks
1. Create `src/test/java/songscribe/dom/ElementFixtures.java`: `public final class ElementFixtures` with a private
   constructor and public static methods that write an element in place, for fixtures that build an element
   outside `dom` (the test tree is in `songscribe.dom`, so it reaches the package-private setters):
   `putAttachment(StaffElement, Attachment)`, `removeAttachment(StaffElement, AttachmentKind<?>)`,
   `putArticulation(NoteElement, Articulation)`, `removeArticulation(NoteElement, ArticulationType)`,
   `setSlide(NoteElement, Slide)`, `putLyric(StaffElement, Script, Lyric)`, `removeLyric(StaffElement, Script)`,
   `setStaffPosition(NoteElement, StaffPosition)`, `setUserXOffsetSs(StaffElement, double)`. Class Javadoc: it
   writes without recording, for building a fixture; a test of recording uses `Line.write`.
2. Tests outside `dom` that call a setter (each call becomes the `ElementFixtures` method of the same name
   unless the element is detached and the test keeps the result, then `ElementWrite.appliedAll`):
   `io/musicxml/MovedElementCase.java:78`; `MusicXmlSchemaTest.java:337`, `:392`, `:393`, `:396`, `:400`, `:415`,
   `:477`, `:484`; `MovedMarkCase.java:149`, `:163`; `MusicXmlAnnotationTest.java:113`, `:139`;
   `UnstorableCharacterRoundTripTest.java:89`; `MusicXmlOffsetRoundTripTest.java:114`;
   `MusicXmlDamagedNumberReadTest.java:164`; `ui/dialog/AnnotationControllerTest.java:76`;
   `AttachmentDialogControllerTest.java:130`, `:140`, `:150`; `ui/clipboard/FragmentTest.java:262`, `:304`;
   `PasteSpanReconciliationTest.java:378`; `hit/HitTargetLivenessTest.java:105`, `:110`, `:130`, `:135`, `:155`,
   `:180`, `:185`; `lint/LintSongs.java:152`; `CompleteLyricsCheckTest.java:136`, `:235`;
   `midi/MidiPlaybackSpeedTest.java:332`; `layout/AnnotationPlacementTest.java:148`, `MovedMarkHeightTest.java:234`,
   `HairpinEndpointsTest.java:152`, `VoltaAlignmentFixtureTest.java:371`, `LyricLayoutBuilderTest.java:437`,
   `InsertionSpacingCalculatorTest.java:249`, `HorizontalSpacingCalculatorTest.java:123`, `:261`;
   `src/test/java/songscribe/UnitTest.java:307`.
3. Tests that call `modifyElement` (rewrite each to `line.write` with the write named, keeping every assertion):
   `dom/BeamTest.java:182` (`SetDots<>(Dots.ONE)` on the interior note); `dom/LineEdits.java:39` (`Choose(accidental)`),
   `:50` (`SetStaffPosition(new StaffPosition(staffPosition))`); `dom/EditRefusalTest.java:166`
   (`RemoveAttachment(AttachmentKind.METRONOME)`); `dom/MetronomeMarksTest.java:239` (`SetStaffPosition(graceStaffPosition)`
   and `Adopt()`), `:301` (`RemoveAttachment(AttachmentKind.METRONOME)`); `dom/SamePitchRuleTest.java:157`
   (`SetStaffPosition(target)`, `Adopt()`), `:165` (`Choose(Accidental.NATURAL)`); `dom/SongAccidentalWalkTest.java:139`
   (`Adopt()`), `:224` (`SetKey(Key.ONE_FLAT)`); `dom/InheritanceChainTest.java:253` and
   `dom/InheritedKeyPropagationTest.java:215`, `:273` (`SetKey(...)`); `hit/HitTargetLivenessTest.java:78`
   (`SetStaffPosition`).
4. `dom/TupletTest.java:232-289`: `fermataRemoval` writes `line.write(line.getElement(index), new ElementWrite.PutAttachment(new FermataAttachment()))`.
   Delete `modificationReason`, `fieldRemovals`, `fieldKeeps` and `modifying`: `ElementField.affectsDuration()` is an
   exhaustive switch, so the design enforces which fields remove a tuplet. Add one `RemovalCase`
   ("a change to the dot count on a member", reason `ChangeReason.General.TUPLET_INTERIOR_CHANGED`, edit
   `SetDots<>(Dots.ONE)` on the note at `INTERIOR_INDEX`) and one `KeptCase` ("a change to the stem on a member",
   `SetStem(new Stem.Forced(Direction.UP))`), in the lists that took the per-field cases; delete the imports left unused.
5. `dom/SongMockStubs.java:48-53`: delete the `modifyElement` stub and the `EnumSet`, `ElementField`, `anyInt`
   imports; `applyChange` stays.
6. C2 sites: `io/musicxml/MusicXmlSchemaTest.java:287`, `HeaderRoundTripTest.java:99`, `:106`,
   `MusicXmlDamagedNumberReadTest.java:133` (the method reference compares an `Ss`),
   `ui/component/ReportPanelStatusTest.java:78`, `dom/DeliveredEditTest.java:178`,
   `undo/UndoHistoryTest.java:65`, `:78`, `:85`, `:139`, `:160`, `:166`: wrap and unwrap with `new Ss(...)` and
   `.value()`; keep every assertion's meaning.
7. `dom/DeliveredEditTest.java`: the deletion case (`:132`) and the replay round trips still hold; confirm
   that `ElementDeletion` is built only by `Line.removeRange`. No case is added.
8. `ide_find_references` with `scope: project_test_files` on `Line#modifyElement`, `ElementModification#recording`,
   `ElementField#DURATION_AFFECTING` and on each public setter named in Phase 7 task 2 outside `songscribe.dom`
   each comes back empty.
9. Snapshot: `git add -A && git stash store -m "design pass 13: step 3" "$(git stash create)"`.

## ✅ Phase 9: Gate

**Status:** Complete  <br>
**Recommended model/effort:** Sonnet, low — runs the project's commands and reads their results

### Tasks
1. Remove unused imports: list the changed Java files with `git status --porcelain | grep '\.java$'` and run
   `ide_optimize_imports` on each existing one.
2. Search the Markdown for the deleted names, as its own call: `PROSE=1 grep -rnE
   "modifyElement|ElementModification\.recording|applyUndo|DURATION_AFFECTING|WALKED_FIELDS|applyToElement|modifiedFields|maintainAfterModification|pitchAs"
   guides .claude`; rewrite each hit in `guides/` and `.claude/` to state the present design. Do not edit `plans/design-pass-13/`.
3. Run `./scripts/compile.sh --test`. It must report SUCCESS; fix every error at its cause, then run it again.
4. Run `jet_brains_run_inspections` with `min_severity: "WARNING"` on `dom/ElementWrite.java`, `dom/Line.java`,
   `dom/Song.java`, `dom/MutationReplayer.java`, `message/mutation/ElementModification.java`,
   `message/mutation/Mutation.java`, `ui/action/UIAction.java`, `ui/component/score/PreviewElementInserter.java`; fix each finding.
5. Run `./scripts/test.sh unit` (the change reaches undo, the chain walk, the spans, the loaders and the previews;
   more than 20 targets). Every test must pass; read each failure's output and fix it at its cause, never by
   weakening the test.
6. Snapshot: `git add -A && git stash store -m "design pass 13: step 3" "$(git stash create)"`.

## Verification (whole sub-plan)

- `./scripts/compile.sh --test` reports SUCCESS and `./scripts/test.sh unit` is green.
- `ide_find_references` on every setter of `StaffElement`, `NoteElement`, `RestElement` and `KeyChangeElement` that
  Phase 7 task 2 names finds no use outside `songscribe.dom`, in `src/main` and `src/test`.
- No member named in Phase 7 task 1 exists. `ElementModification.fields()` answers a `Set<ElementField>`;
  `ElementDeletion` has no `range` component.
- `Mutation` declares `inverse()`; `MutationReplayer` has one switch over the records and no default arm; `Selection.Range.splicedFor`
  and `ScoreViewController.invalidateMetadataViews` have no `default` arm.
- `ElementField.affectsDuration` and `entersAccidentalChain` are switches that name every constant; no `default`.
