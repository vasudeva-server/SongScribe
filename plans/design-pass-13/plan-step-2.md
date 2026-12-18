# Sub-plan: Step 2 — Class design of `message/mutation`

**Type:** Sub-plan  <br>
**Parent:** plans/design-pass-13/record.md → Step 2  <br>
**Created:** 2026-12-17  <br>
**Status:** In Progress

---

Paths are relative to `src/main/java/songscribe/` unless they start with `src/`, `plans/` or `guides/`.
Java edits go through `Edit`, `ide_refactor_rename` (with `relatedRenamingStrategy: "none"`),
`jet_brains_safe_delete` and `jet_brains_move`; never through Bash. Read `.claude/rules/ide.md`,
`.claude/rules/contracts.md`, `.claude/rules/java.md` and `guides/conventions/comments.md` before the
first edit. Every Javadoc follows `contracts.md`: it states only what a caller must know, and never
history. Every number in logic is a named constant.

## Purpose

Delivers the class design that `plans/design-pass-13/findings-2.md` decides for `message/mutation`:

- the chain walk's restamp is a record of its own, `AccidentalRestamp`;
- `ElementModification` builds its own snapshots through one factory;
- one record per document field, with typed values, under `DocumentMutation`, which is not generic;
- the scope of a mutation is one sealed partition;
- `ElementField.TRILL` is gone;
- the live pitch drag is `ProvisionalPitchShift` in `dom`, and the accidentals stay as they are
  until the mouse is released.

It changes no signature of `Line.modifyElement`, no element setter, and no UI action or dialog
contract. It adds no test and runs no end-to-end test.

## Implementation Approach

### The types

`message.mutation`:

```
Mutation (sealed) permits LineScopedMutation, LineInsertion, LineDeletion, DocumentMutation
├── LineScopedMutation (sealed)  Line line()
│     permits ElementInsertion, ElementDeletion, ElementModification, ElementReplacement,
│             LineKeyChange, SpanAddition, SpanRemoval, TieAddition, TieRemoval, AccidentalRestamp
├── LineInsertion, LineDeletion                         (unchanged)
└── DocumentMutation (sealed)  Object oldValue(); Object newValue(); default boolean changesNothing()
      permits SongMetadataChange, TempoChange, FootnotesChange,
              RowHeightAdjustmentChange, LyricsChange, FontChange
```

- `AccidentalRestamp(Line line, NoteElement note, AccidentalState before, AccidentalState after)`,
  with `AccidentalRestamp inverse()` that swaps `before` and `after`. Replay writes the saved state
  on `note` itself: no clone, no index.
- `ElementModification` is a final class with a private constructor, the accessors `line()`,
  `index()`, `fields()`, `beforeElement()`, `afterElement()`, `inverse()`, and one factory
  `public static ElementModification recording(Line line, int index, EnumSet<ElementField> fields,
  Runnable mutator)`. It clones `line.getElement(index)`, runs `mutator`, clones the same element
  again.
- Document records: `SongMetadataChange(SongMetadata oldValue, SongMetadata newValue)`,
  `TempoChange(Tempo oldValue, Tempo newValue)`, `FootnotesChange(String oldValue, String newValue)`,
  `RowHeightAdjustmentChange(Double oldValue, Double newValue)`, `LyricsChange(LyricsField field,
  String oldValue, String newValue)`, `FontChange(DocumentFonts oldValue, DocumentFonts newValue)`.
  Each record's accessors return its own type, which overrides the `Object` accessor covariantly.
- Deleted: `MetadataChange`, `LayoutChange`, `MetadataField`, `LayoutField`, `FieldTypeValidator`,
  `NoteElement.SavedAccidental`, `NoteElement.saveAccidentalState`, `ChainEdit.isRestamp`,
  `ChainEdit.RESTAMP_FIELDS`, `ElementField.TRILL`, `PitchShifter.moveGroup`,
  `PitchShifter.commitPitchShift`, `PitchShifter.PitchShiftEntry`, `PitchShifter.clampDelta`.

`dom`: `public final class ProvisionalPitchShift`, obtained from
`public static ProvisionalPitchShift of(List<NoteElement> notes)`; each note is in a line of one
song. It records each note's line and starting staff position.

- `int clamp(int delta)`: `delta` limited so every note stays within `StaffPosition.MIN` and
  `StaffPosition.MAX`.
- `void moveBy(int delta)`: `delta` is already clamped; sets every note's staff position to its
  starting position plus `delta` with `NoteElement.setStaffPosition`, and nothing else. Not
  recorded; repeatable.
- `List<Line> lines()`: the distinct lines of the notes, in note order.
- `void commit()`: one `song.withModification(Strings.get(Strings.ACTION_EDIT_OP_MOVE_NOTE), …)`
  bracket. It puts every note back to its starting position, remembering where each had landed;
  then, for each note in order, it calls `line.modifyElement(line.getElementIndex(note),
  PITCH_AND_ACCIDENTAL, mutator)`, where `PITCH_AND_ACCIDENTAL` is a private constant
  `EnumSet.of(ElementField.PITCH, ElementField.ACCIDENTAL)` and the mutator sets the landed staff
  position and, when it differs from the starting one, calls `note.adopt()`. This is what
  `PitchShifter.commitPitchShift` does today, so the recorded fields are unchanged.
- No `abort()`: nothing cancels a drag.

### What a restamp does, recorded and replayed

- Recorded (`Song.decideAccidentalsAfter`): the record goes through `Line.applyChange`
  (`dom/Line.java:117`) → `Song.applyChange` (`dom/Song.java:625`). Its `keyInheritance.maintainInvariant`
  asks `KeyInheritance.keyMoveOf` (`dom/KeyInheritance.java:114`), which answers `null` for it, and
  `decideAccidentalsAfter` asks `ChainEdit.from`, which answers `null`, so a restamp starts no
  second walk.
- Today's restamp also runs `Line.modifyElement`'s span sweep (`dom/Line.java:493`) and
  `KeyInheritance.maintainAfterModification` (`dom/Song.java:644`) with the fields `{ACCIDENTAL}`.
  Neither reads that field: the sweep reaches `Beam.outcomeFor` (`dom/Beam.java:227`, keeps every
  modification) and `Tuplet.outcomeForModification` (`dom/Tuplet.java:198-209`, reads only
  `FERMATA` and `DURATION_AFFECTING`, which is `{DOT_COUNT}`); `ElementChange.Modification` has no
  other consumer. `modificationKeyMove` (`dom/KeyInheritance.java:134`) reads only `KEY`. So the
  restamp skips both and no outcome changes.
- Modification rules that read a batch: `TieRule` (line only, `dom/TieRule.java:81`), `TieReach`
  (the element index only, which a restamp answers `null` for because it changes what is written on a
  note and never what it sounds), `SongStartRule` and `EndingSectionRule` (a restamp changes no bar and
  no repeat section, so `false`). The undo label reads the type of the mutation only.
- Replayed (`MutationReplayer`): `line.applyChange(restamp, …)` writes the state on the note; no
  sweep runs in a replay, as for every other record.

### Exhaustive switches over `Mutation`

| Switch | `AccidentalRestamp` | `DocumentMutation` |
|---|---|---|
| `dom/ChainEdit.from` | `null` | `null` |
| `dom/TieRule.touchedLine` | covered by `LineScopedMutation scoped -> scoped.line()` | `null` |
| `dom/TieReach.originOf` | `null` | `null` |
| `dom/SongStartRule.canExposeLeadingBar` | `false` | `false` |
| `dom/EndingSectionRule.canChangeSections` | `false` | `false` |
| `dom/KeyInheritance.keyMoveOf` | `null` | `null` |
| `undo/UndoHistory.precedenceOf` | new weakest `LabelPrecedence.ACCIDENTAL_RESTAMP` | `PROPERTY` |
| `undo/UndoHistory.opName` | with `ElementModification`: `ACTION_EDIT_OP_EDIT_NOTE` | one arm per record |

### Key code touchpoints

- `message/mutation/*`.
- `dom/EditSession.java:302-318`; `dom/ModificationSession.java:73` and `dom/LoadSession.java:105`
  keep their signature.
- `dom/Song.java:283-359` (`setTempo` … `change`), `:609-666` (`applyChange`, `modifyElement`,
  `decideAccidentalsAfter`).
- `dom/ChainEdit.java:157-167`, `:231-283`.
- `dom/MutationReplayer.java`, `dom/ProvisionalInsertion.java:40-125`,
  `dom/NoteElement.java:343-378`, `dom/StaffElement.java:150`.
- `ui/component/score/PitchShifter.java`, `ui/component/score/NoteDragHandler.java:69-268`.
- `ui/component/ScoreViewController.java:557-636`, `undo/UndoHistory.java:294-368`,
  `message/notification/SongDidChangeNotification.java:61-99`.
- Tests: `src/test/java/songscribe/dom/ChainEditTest.java:49`, `TupletTest.java:252`,
  `DeliveredEditTest.java:161-181`, `:231-256`.

## Plan

### Status Dashboard

| Phase | Description | Status |
|-------|-------------|--------|
| 1 | [Mutation vocabulary](#-phase-1-mutation-vocabulary) | ⏳ Pending |
| 2 | [The provisional pitch shift](#-phase-2-the-provisional-pitch-shift) | ⏳ Pending |
| 3 | [Switches over Mutation](#-phase-3-switches-over-mutation) | ⏳ Pending |
| 4 | [Recorders and readers of mutations](#-phase-4-recorders-and-readers-of-mutations) | ⏳ Pending |
| 5 | [Pitch shift call sites](#-phase-5-pitch-shift-call-sites) | ⏳ Pending |
| 6 | [Existing tests](#-phase-6-existing-tests) | ⏳ Pending |
| 7 | [Gate](#-phase-7-gate) | ⏳ Pending |
| 8 | [Manual check](#-phase-8-manual-check) | ⏳ Pending |

## ⏳ Phase 1: Mutation vocabulary

**Status:** Pending  <br>
**Recommended model/effort:** Opus, medium — new public types and their contracts; a wrong signature cascades into every later phase

### Tasks
1. Read `message/mutation/Mutation.java`, `LineScopedMutation.java`, `DocumentMutation.java`,
   `ElementModification.java`, `ElementField.java`, and the nine records that implement
   `LineScopedMutation` (`ElementInsertion`, `ElementDeletion`, `ElementModification`,
   `ElementReplacement`, `LineKeyChange`, `SpanAddition`, `SpanRemoval`, `TieAddition`,
   `TieRemoval`).
2. `LineScopedMutation`: `public sealed interface LineScopedMutation extends Mutation` permitting the
   ten records of *The types*; the method is `Line line()`; delete `@FunctionalInterface`. In the
   nine existing records delete the `getLine()` override and change `implements Mutation,
   LineScopedMutation` to `implements LineScopedMutation`.
3. `Mutation`: `permits LineScopedMutation, LineInsertion, LineDeletion, DocumentMutation`.
4. Write `message/mutation/AccidentalRestamp.java` as in *The types*, with its Javadoc: the type is
   the chain walk's own restamp and the only record of one; `before` and `after` are states of
   `note`; it changes what is written on the note, never what it sounds; replay restores a state on
   `note` itself so the identity of the note stays valid; recording one runs no span sweep and no key
   maintenance (state it as the facts of *What a restamp does*).
5. Rewrite `ElementModification` as in *The types*. Javadoc of the class: `beforeElement` and
   `afterElement` are clones of one element, taken around the mutator; replay restores them in place
   and preserves element identity; it is a class and not a record because a record's canonical
   constructor cannot be less accessible than the record (JLS §8.10.4). Javadoc of `recording`:
   the caller owns the precondition that an edit is open, because the factory runs `mutator`;
   `mutator` rewrites nothing outside `fields`.
6. `DocumentMutation` as in *The types*, not generic, with `Object oldValue()`, `Object newValue()` and
   `default boolean changesNothing() { return oldValue().equals(newValue()); }`. Javadoc: a change to
   the document as a whole that touches no line and no element; no value is null.
7. Create `SongMetadataChange`, `TempoChange`, `FootnotesChange`, `RowHeightAdjustmentChange` as
   records implementing `DocumentMutation`. In `LyricsChange` and `FontChange` rename the
   components to `oldValue` and `newValue` and implement `DocumentMutation`. Javadoc of `LyricsChange`, `FootnotesChange` and
   `RowHeightAdjustmentChange`: the planned editors make them (`TODOS.md`) and the replayer replays
   them.
8. `ElementField`: delete `TRILL`.
9. Delete `MetadataChange`, `LayoutChange`, `MetadataField`, `LayoutField`, `FieldTypeValidator` with
   `jet_brains_safe_delete` (`delete_even_if_used: true`; later phases repair the uses).
10. Snapshot: `git add -A && git stash store -m "design pass 13: step 2" "$(git stash create)"`.

## ⏳ Phase 2: The provisional pitch shift

**Status:** Pending  <br>
**Recommended model/effort:** Opus, medium — a new public type with a recording contract

### Tasks
1. Read `dom/ProvisionalInsertion.java`, `dom/Line.java:456-496` (`modifyElement`),
   `ui/component/score/PitchShifter.java:105-203` and `NoteDragHandler.java:161-199`, `:232-268`.
2. Create `dom/ProvisionalPitchShift.java` as in *The types*; constructor private, `of` the one
   entry. Javadoc: a pitch change that a drag shows before it is recorded; staff positions move on
   the notes at once and accidental states stay as they are until `commit`, where the song decides
   them; it ends in `commit`; `moveBy` records nothing; `commit` is one undo step across every line of
   the group. `clamp` and `moveBy` take a count of half spaces, as `StaffPosition.value()` counts.
3. Snapshot: `git add -A && git stash store -m "design pass 13: step 2" "$(git stash create)"`.

## ⏳ Phase 3: Switches over Mutation

**Status:** Pending  <br>
**Recommended model/effort:** Sonnet, low — applies the table of *Exhaustive switches over `Mutation`* to each switch

### Tasks
1. `dom/ChainEdit.java`:
   - `from` (`:231-249`): the `SpanAddition _, SpanRemoval _, TieAddition _, TieRemoval _,
     MetadataChange _, …` arm becomes `SpanAddition _, SpanRemoval _, TieAddition _, TieRemoval _,
     AccidentalRestamp _, DocumentMutation _ -> null`. Rewrite the `from` Javadoc: delete the
     sentences about "the walk's own restamp" (its fields, its after element, its before element) and
     state that an `AccidentalRestamp` answers `null`; the `@return` names it.
   - `ofModification` (`:256-271`): delete the `isRestamp` branch. Delete `isRestamp` and
     `RESTAMP_FIELDS`.
   - `modified` (`:157-167`): `after` is the same class as `before`, which
     `ElementModification.recording` guarantees. `vacated` gets `before`'s position when `before` is
     a `NoteElement` whose staff position differs from that of `(NoteElement) after`; the reach is
     `Reach.of(endsInForce(before))`. Update its Javadoc: `after` is `before` after the change, an
     element of the same class and the same `ElementType`.
2. `dom/MutationReplayer.java`:
   - `applyUndo`/`applyRedo`: replace the four `MetadataChange`/`LayoutChange`/`LyricsChange`/
     `FontChange` arms with one arm per record of the six document records, calling
     `song.setMetadata`, `song.setTempo`, `song.setFootnotes`, `song.setRowHeightAdjustmentSs`
     (unboxing the `Double`), the existing `applyLyricsField` with `oldValue`/`newValue`, and
     `song.setFonts`. Delete `applyMetadataField`, `applyLayoutField`, `cast` and their imports.
   - Add the `AccidentalRestamp` arms: undo `restoreAccidentalState(restamp.inverse())`, redo
     `restoreAccidentalState(restamp)`, where the new private static method
     `restoreAccidentalState(AccidentalRestamp restamp)` is
     `restamp.line().applyChange(restamp, () -> restamp.note().restoreAccidentalState(restamp.after()))`.
     The undo call passes the inverse, as `restoreElementState(modification.inverse())` does.
3. `dom/TieRule.java:81-87` `touchedLine`: `case LineScopedMutation scoped -> scoped.line();
   case LineInsertion insertion -> insertion.line(); case LineDeletion _, DocumentMutation _ -> null`.
4. `dom/TieReach.java:87-100` `originOf`: replace `MetadataChange _, FontChange _, LayoutChange _,
   LyricsChange _` in the `null` arm with `AccidentalRestamp _, DocumentMutation _`.
5. `dom/SongStartRule.java:102-120` and `dom/EndingSectionRule.java:80-98`: replace the four document
   arms with `case DocumentMutation change -> false;` and add `case AccidentalRestamp restamp ->
   false;`, in the arm style of the file.
6. `dom/KeyInheritance.java:114-132` `keyMoveOf`: delete `default -> null`; add one arm
   `case SpanAddition _, SpanRemoval _, TieAddition _, TieRemoval _, AccidentalRestamp _,
   DocumentMutation _ -> null`. Update the method Javadoc if it names the default.
7. `undo/UndoHistory.java`:
   - `LabelPrecedence` (`:295`): add `ACCIDENTAL_RESTAMP` as the first constant (the enum is declared
     weakest first).
   - `precedenceOf`: `case AccidentalRestamp _ -> LabelPrecedence.ACCIDENTAL_RESTAMP`; the `PROPERTY`
     arm becomes `LineKeyChange _, DocumentMutation _`.
   - `opName`: `case ElementModification _, AccidentalRestamp _ -> …ACTION_EDIT_OP_EDIT_NOTE`; add one
     arm per document record: `SongMetadataChange` → `ACTION_EDIT_OP_CHANGE_ATTRIBUTION`,
     `TempoChange` → `ACTION_EDIT_OP_CHANGE_TEMPO`, `FootnotesChange` →
     `ACTION_EDIT_OP_CHANGE_FOOTNOTES`, `RowHeightAdjustmentChange` →
     `ACTION_EDIT_OP_CHANGE_LAYOUT`, `FontChange` → `ACTION_EDIT_OP_CHANGE_FONTS`, `LyricsChange` →
     `ACTION_EDIT_OP_EDIT_LYRICS`. Delete `metadataOpNameKey`.
8. Snapshot: `git add -A && git stash store -m "design pass 13: step 2" "$(git stash create)"`.

## ⏳ Phase 4: Recorders and readers of mutations

**Status:** Pending  <br>
**Recommended model/effort:** Sonnet, low — applies the types of Phase 1 at each place that records or reads a mutation

### Tasks
1. `dom/StaffElement.java:150`: `copyStateFrom` becomes package-private (`final void`). Query
   `ide_find_references` on `songscribe.dom.StaffElement#copyStateFrom(songscribe.dom.StaffElement)`
   must list only files in `src/main/java/songscribe/dom` and `src/test/java/songscribe/dom`; if
   another file calls it, route that call through a `dom` method and report it.
2. `dom/EditSession.java:302-318` `modifyElement`: after `requireOpenEdit("modifyElement")`, call
   `var modification = ElementModification.recording(line, index, fields, mutator)`, add it to
   `edit.batch`, return it; delete the two clones and `new ElementModification(`.
3. `dom/NoteElement.java`: delete `SavedAccidental` and `saveAccidentalState`; add package-private
   `void restoreAccidentalState(AccidentalState state)` that assigns `accidentalState`. Fix the
   `stamp` Javadoc if it names a deleted member.
4. `dom/Song.java`:
   - `decideAccidentalsAfter` (`:651-666`): for each restamp of `AccidentalChain.walk(this, edit)`:
     `var note = restamp.note(); var before = note.accidentalState();
     restamp.line().applyChange(new AccidentalRestamp(restamp.line(), note, before, restamp.state()),
     restamp::stamp);`.
   - Document setters (`:283-348`): `setTempo` → `change(new TempoChange(this.tempo, tempo), …)`;
     `setMetadata` → `SongMetadataChange`; `setFootnotes` → `FootnotesChange`;
     `setRowHeightAdjustmentSs` → `RowHeightAdjustmentChange` (boxed `Double`); `setFonts` →
     `FontChange`; `changeLyrics` keeps its bracket and builds `LyricsChange`. Each record holds the
     value that the field held and the new value.
   - `change` (`:355`) becomes `private void change(DocumentMutation mutation, Runnable apply)`
     and asks `mutation.changesNothing()`; delete `changeMetadata`. Its Javadoc: an equal value
     records nothing.
   - Javadoc of `applyChange` (`:609-630`): add that a restamp goes through it.
5. `dom/ProvisionalInsertion.java`: `SavedState` becomes `(Line line, NoteElement note,
   AccidentalState before)`; the constructor saves `restamp.note().accidentalState()` before
   `restamp.stamp()`. `commit` (`:106-128`): for each saved state `var decided =
   note.accidentalState(); note.restoreAccidentalState(before);
   line.applyChange(new AccidentalRestamp(line, note, before, decided), () ->
   note.restoreAccidentalState(decided));`, `line` being the saved line; delete the
   `modifyElement` call and the imports it leaves unused; fix the comments that name the old route.
6. `message/notification/SongDidChangeNotification.java:75` and `:93`: `getLine()` → `line()`.
7. `ui/component/ScoreViewController.java`:
   - `:558`: `lineScoped.getLine()` → `lineScoped.line()`.
   - `invalidatesEveryLine` (`:586-594`): `mutation instanceof FontChange || mutation instanceof
     RowHeightAdjustmentChange`.
   - `invalidateMetadataViews` (`:600-624`): replace the `MetadataChange` loop with a `switch` over
     `mutation`: `case SongMetadataChange _ -> { firstLineAffected = true; invalidate(title);
     invalidate(subtitle); } case TempoChange _ -> firstLineAffected = true; case FootnotesChange _ ->
     invalidate(footnotes); default -> { }`; the `default` stands for the mutations this method
     does not read; say so in its Javadoc.
   - `:628-633` `lyricsChange.field()` is unchanged.
8. Queries that must come back empty of deleted members: `ide_find_references` on
   `songscribe.message.mutation.LineScopedMutation#line()` (no `getLine` caller remains) and a
   search of `src/main` for `MetadataChange`, `LayoutChange`, `SavedAccidental`.
9. Snapshot: `git add -A && git stash store -m "design pass 13: step 2" "$(git stash create)"`.

## ⏳ Phase 5: Pitch shift call sites

**Status:** Pending  <br>
**Recommended model/effort:** Sonnet, medium — restructures the drag handler around a type whose API Phase 2 fixed

### Tasks
1. `ui/component/score/PitchShifter.java`: delete `PitchShiftEntry`, `moveGroup`, `clampDelta`,
   `commitPitchShift` and the imports they leave unused. `buildPitchShiftGroup` returns
   `List<NoteElement>` (the `LinkedHashSet` content as a list; delete the entry mapping).
   `shiftPitch(Line line, ElementRange range, int deltaSp)`: `var notes =
   buildPitchShiftGroup(line, range)`; return when empty; `var shift = ProvisionalPitchShift.of(notes)`;
   `var clampedDelta = shift.clamp(deltaSp)`; return when 0; `shift.moveBy(clampedDelta);
   shift.commit();`. The anchor is `notes.getFirst()`: the note played afterwards is
   `anchor.getPitch()`, and `scheduleAnchorNoteOff` takes the anchor's own line
   (`anchor.requireParentLine()`) and index (`getElementIndex(anchor)`), so a group that starts on the
   partner line of a cross-line tie plays its own anchor. Rewrite the class Javadoc: it names
   `ProvisionalPitchShift` as the one definition of moving a selection's pitch, shared by the drag and
   the arrow key.
2. `ui/component/score/NoteDragHandler.java`:
   - replace the field `dragGroup` (`:69`) with `private @Nullable ProvisionalPitchShift dragShift`.
   - `handlePress` (`:144-146`): `dragShift = ProvisionalPitchShift.of(PitchShifter.buildPitchShiftGroup(line,
     dragRange))`; `resolveForeignLineComponents` iterates `dragShift.lines()` and keeps its
     own-line and `seen` checks.
   - `handleDrag` (`:185-193`): `var clampedDelta = dragShift.clamp(deltaSp)` and
     `dragShift.moveBy(clampedDelta)`; read `dragShift` into a local after the `isDragActive()` guard,
     following `guides/conventions/null-handling.md`.
   - `handleRelease` (`:248-260`): `dragShift.commit()` in place of `PitchShifter.commitPitchShift`;
     the comment at `:249-252` says that `commit` records the moves and that the song decides the
     accidentals then. Set `dragShift` to `null` where `dragGroup.clear()` was.
3. `ide_find_references` on `songscribe.ui.component.score.PitchShifter` with `scope:
   project_test_files`; update any test that names a deleted member, keeping its assertions.
4. Snapshot: `git add -A && git stash store -m "design pass 13: step 2" "$(git stash create)"`.

## ⏳ Phase 6: Existing tests

**Status:** Pending  <br>
**Recommended model/effort:** Sonnet, low — edits three existing tests that name deleted members; adds no test

### Tasks
1. `src/test/java/songscribe/dom/ChainEditTest.java:44-52`: `testOfAnswersNullForTheWalksOwnRestamp`
   builds `new AccidentalRestamp(line, note, note.accidentalState(), note.accidentalState())` and
   asserts `ChainEdit.from(restamp)` is null. Delete the `EnumSet`, `ElementField` and
   `ElementModification` imports it leaves unused; the class Javadoc names `AccidentalRestamp`.
2. `src/test/java/songscribe/dom/TupletTest.java:252`: delete `TRILL` from the `case` list.
3. `src/test/java/songscribe/dom/DeliveredEditTest.java`:
   - cases `:161-174`: metadata → `SongMetadataChange.class`, tempo → `TempoChange.class`,
     footnotes → `FootnotesChange.class`, row height → `RowHeightAdjustmentChange.class`, each with
     the three-argument `caseOf` (no field).
   - add the case `caseOf("an accidental restamped by the chain walk", AccidentalRestamp.class, song ->
     () -> move(song.getLine(FIRST_LINE), FIRST_ELEMENT, OTHER))`; open `LineEdits.move` and the
     `deliver` flow and confirm that the move leaves an `AccidentalRestamp` in the batch (the moved
     note starts `Adopting` or `Chosen` and the walk stamps it); if it does not, arrange the case on
     an edit whose walk restamps a note, using `LineEdits.choose`.
   - `fieldOf` (`:242-249`): only `LyricsChange change -> Stream.of(change.field())`;
     `allFields` (`:251-256`): `LyricsField.values()` alone; delete the imports of `MetadataChange`,
     `MetadataField`, `LayoutChange`, `LayoutField`.
4. Query `ide_find_references` with `scope: project_test_files` on the constructor of
   `ElementModification`, on `MetadataChange`, `LayoutChange`, `ElementField#TRILL` and on
   `LineScopedMutation#getLine`; each must come back empty; fix any hit.
5. Snapshot: `git add -A && git stash store -m "design pass 13: step 2" "$(git stash create)"`.

## ⏳ Phase 7: Gate

**Status:** Pending  <br>
**Recommended model/effort:** Sonnet, low — runs the project's commands and reads their results

### Tasks
1. Remove unused imports: list the changed Java files with `git status --porcelain | grep '\.java$'`
   and run `ide_optimize_imports` on each existing one.
2. Search the Markdown for the deleted names, as its own call: `PROSE=1 grep -rnE
   "MetadataChange|LayoutChange|MetadataField|LayoutField|FieldTypeValidator|isRestamp|moveGroup|commitPitchShift|PitchShiftEntry|SavedAccidental"
   guides .claude plans/design-pass-register.md`; rewrite each hit in `guides/` and `.claude/` to
   state the present design. Do not edit `plans/design-pass-13/`.
3. Run `./scripts/compile.sh --test`. It must report SUCCESS; fix every error at its cause, then run
   it again.
4. Run `jet_brains_run_inspections` on `message/mutation/ElementModification.java`,
   `dom/ProvisionalPitchShift.java`, `dom/MutationReplayer.java`, `dom/Song.java`,
   `ui/component/score/NoteDragHandler.java` with `min_severity: "WARNING"`; fix each finding.
5. Run `./scripts/test.sh unit` (the change reaches undo, the chain walk, the rules and the drag;
   more than 20 targets). Every test must pass; read each failure's output and fix it at its cause,
   never by weakening the test.
6. Snapshot: `git add -A && git stash store -m "design pass 13: step 2" "$(git stash create)"`.

## ⏳ Phase 8: Manual check

**Status:** Pending  <br>
**Recommended model/effort:** Not applicable — the user runs this phase

### Tasks
1. The user: run the app with `./scripts/run.sh`. In a song with a line of notes, drag a single note up
   and down and release; drag a selection of several notes up and down and release; select a note
   and press the up and down arrow keys. Confirm that accidental signs behave as before: during a
   drag the notes move and no sign appears or goes anywhere; at the release the signs appear or go
   once; an arrow key shows the result at once; one undo takes back the whole move, and redo makes
   it again.

## Verification (whole sub-plan)

- `./scripts/compile.sh --test` reports SUCCESS and `./scripts/test.sh unit` is green.
- `Mutation` permits exactly `LineScopedMutation`, `LineInsertion`, `LineDeletion`,
  `DocumentMutation`; `DeliveredEditTest.testTheCasesCoverEveryKindOfChangeAndEveryFieldOfAKind`
  passes with the new leaves.
- No type or member named in *The types* under "Deleted" exists.
- The user's manual check of Phase 8 passes.
