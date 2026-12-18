# Design Pass — `message/mutation`

Run by `/design-pass 13` — register row `13`, *Mutations*.

**Status:** 🔄 in progress

**Target.** Production: `src/main/java/songscribe/message/mutation/`. Tests: none —
`src/test/java/songscribe/message/mutation/` does not exist.

| Step | Status | Gate | Plan | Notes |
|---|---|---|---|---|
| 1 Map | ✅ | ✅ | — | One system, the mutation vocabulary (23 types in `message/mutation`); no tests of its own, covered by `dom/DeliveredEditTest`, `ChainEditTest`, `BatchReplay`, `InheritanceChainTest`; no ownership question. |
| 2 Class design | ✅ | ✅ | [plan-step-2.md](./plan-step-2.md) | The drag, the arrow key and the undo of a pitch move are covered by `e2e/PitchMoveSignsTest`, which passed. |
| 3 Unrepresentable states and placement | ✅ | ✅ | [plan-step-3.md](./plan-step-3.md) | |
| 4 Contracts | ⏳ | n/a | — | |
| 5 Tests and test-only surface | ⏳ | n/a | — | |
| 6 Coverage and mutation | ⏳ | n/a | — | mutation is opportunistic |
| 7a Suite gate | ⏳ | n/a | — | |
| 7b Visual gate | ⏳ | n/a | — | |
| 8 Adversarial review | ⏳ | n/a | — | complete only when the user says it passed |
| 9 Close out | ⏳ | ⏳ | — | |

*Gate* is the state of the step's document: ⏳ not written · 📝 written, and the
advisor check is not complete · 📖 checked, and a question for the user is open · ✅ resolved ·
n/a the step has no document. A map of step 1 that names one system and asks
nothing has no document, and its *Gate* goes straight to ✅. A gated step whose *Gate* is not ✅ has made no code change, so
a resume reads the document rather than the tree.

*Plan* links the step's execution plan once it has one, and is where a resume
picks up — take the first phase that plan's dashboard does not mark ✅. `—` means
the step is small enough to hold in one sitting.

*Notes* holds only a fact that a later step or a resume acts on and that no
other file holds, such as where a step with no plan stands — what is done and
what is left, so a new session can start there. It never records a decision,
because the step's findings document holds the decision and the tree holds the
result. It never records progress through a plan, because the plan's dashboard
holds that. When a step completes,
delete every note that no later step acts on. A finding for a later step goes in
*Findings raised*, not here.

## Findings claimed

Carry-forward items taken from the register at step 0, and what each turned out
to be. Deleted from the register when claimed.

- `ElementModification` (`message/mutation`) states as prose that
  `beforeElement` and `afterElement` are snapshots of one element, but its public record
  constructor accepts any pair. `EditSession.modifyElement` (`dom/EditSession.java:315`) is the one
  production site that builds one from an element, and it makes both clones itself.
  `ElementModification.inverse` builds one from the two snapshots of another, and
  `ChainEditTest.java:49` builds one by hand. So `ChainEdit.modified` and
  `ChainEdit.isRestamp` keep branches for pairs that no production code records: an
  `after` that is not a note, and `endsInForce(after)` that differs from
  `endsInForce(before)`. They answer such a pair correctly, so they are not defects. The
  correct structure: `ElementModification` becomes a final class with a private
  constructor and one factory that takes the line, the index, the fields and the mutator, and
  makes both clones itself. The session checks that an edit is open before it calls the
  factory, because the factory runs the mutator. `inverse` uses the private constructor. It is
  not a record, for the JLS §8.10.4 reason `ChainedAccidental`'s
  class Javadoc states. `ChainEdit.modified` then reads one element type.
- Recording completeness (the Javadoc of `Song.withModification`)
  is a contract on the modification bracket, and no type enforces it. Every setter on a
  live element is public, for example `NoteElement.setStaffPosition`
  (`NoteElement.java:82`), `choose` (`:331`), `pitchAs` (`:335`) and `adopt` (`:339`).
  A write outside a `Line.modifyElement` mutator (`Line.java:463`, `:490`) is not
  recorded, so undo does not see it, and `Song.applyChange` runs no chain walk for it:
  the note keeps a stale or undecided accidental state, and
  `NoteElement.chainedAccidental()` throws later. No production caller does this by
  mistake today. Two write live notes outside a recorded change on purpose:
  `PitchShifter.moveGroup` (`ui/component/score/PitchShifter.java:105`) moves staff
  positions live during a drag, and `commitPitchShift` puts them back and records the
  move; `ProvisionalInsertion` (`dom/ProvisionalInsertion.java`) is a type for such a change: it
  inserts a note under a suspension and stamps the notes that its landing reaches, and `commit`
  records all of it or `abort` takes it back. Row 13 decides the route by which a
  write to a live element is recorded, and whether the live drag takes the form of
  `ProvisionalInsertion`. The user answers the second question, because it changes what the
  score shows: today every accidental stays as it was until the drag ends, and with that form
  the accidentals would change during the drag. A fix for accidental intent alone is a special case
  of this rule, not a fix.
- `MetadataChange` (`message/mutation/MetadataChange.java:25`) holds its old and new
  value as `@Nullable Object`, and its constructor checks each type at runtime through
  `FieldTypeValidator`. A reader of a tempo change must therefore cast to `Tempo`. The correct
  structure gives each metadata field a change with typed values, so a tempo change holds two
  `Tempo`s. `LayoutChange` has the same form and takes the same structure.
  `MutationReplayer.cast` (`dom/MutationReplayer.java`), which throws on a null value that no
  caller records, goes with it.
  Also in this pass:
  - `FieldTypeValidator`, `MetadataField` and `LayoutField` go, because the record types carry
    the value types.
  - Each record that replaces a field of a document answers whether it changes nothing, so the
    private `change` of `dom/Song.java` takes the mutation and the write alone, and not the two
    values as `Object`s.
  - The part of `dom/DeliveredEditTest` that tells the metadata and layout fields apart changes,
    because one record type then stands for one value.
  - `LyricsChange` holds typed text, so it keeps its field.
- No edit makes a `LyricsChange`, a `LayoutChange` or a `MetadataChange` of the
  footnotes. In production, only a load and `MutationReplayer` call `Song.setUnderLyrics`,
  `setBanglaLyrics`, `setTranslatedLyrics`, `setFootnotes` and `setRowHeightAdjustmentSs`. The
  records and the setters are not dead: the user plans an editor for the three lyric texts
  (`TODOS.md`), for the footnotes and for the row height adjustment. The typed records of the
  `MetadataChange` item keep one for the footnotes and one for the row height adjustment.

## Findings raised

- **→ Step 4.** `Mutation.java:23-33` states emission-order rules in prose. `ElementField.java:39-46` has Javadoc on `KEY` and `DURATION_AFFECTING`. Every other type in the package has no Javadoc.
- **→ Step 3.** `MutationReplayer.applyUndo`/`applyRedo` are two mirrored switches; only `ElementModification` has `inverse()`. Placement: an inverse on each record, one replay switch. `ElementInsertion` (one element) vs `ElementDeletion` (range) blocks a total inverse.
- **→ Step 3.** Forms for the invariant owners of C5: `ElementDeletion` range vs list count; `line` of `TieAddition`/`TieRemoval`/`SpanAddition`/`SpanRemoval` derivable at construction; `ElementModification.fields` and `ElementField.DURATION_AFFECTING` are mutable `EnumSet`s; `DURATION_AFFECTING` and the `FERMATA` case of `Tuplet.outcomeForModification` belong as a query on `ElementField`.
- **→ Step 3.** Form of D2-B (the line owns every write to an attached element). The setters of `StaffElement` and its subclasses become package-private in `dom`, and the 80-odd call sites in `io`, `layout`, `ui` and the preview code that write detached elements and clones take the value in a constructor or a builder. One candidate form from the plan agent: a sealed interface `ElementWrite` of records, one per field write, applied through `Line.write(index, ElementWrite...)`, with the fields of the `ElementModification` taken from the writes, so `Line.modifyElement` loses `fields` and its `Runnable`; `appliedTo()` gives a pure clone for previews; `LyricRun.modifyElement`, `UIAction.ElementModifiable.applyToElement`/`modifiedFields()` and `AttachmentDialogController.modifyTarget` take a write. Step 3 weighs it.
- **→ Step 3.** `RowHeightAdjustmentChange` holds a bare `double` in staff spaces (`Ss` exists); `int index`/`int lineIndex` are bare ints where `Cursor` exists.
- **→ Step 3.** `ModificationSession.modifyElement` returns `@Nullable ElementModification` (null when not recording).
- **→ Step 4.** `SongStartRule.java:108-118` and `EndingSectionRule.java:85-96` bind unused pattern variables. Component names differ across records (`oldElement`/`beforeElement`, `line`/`deletedLine`).
- **→ Step 5.** `ChainEditTest.java:49` hand-builds an `ElementModification`; `TupletTest.java:252` names `TRILL`; `DeliveredEditTest.java:244-252` switches on the field enums that C2 deletes.
- **→ Step 4.** `DocumentMutation.java:24-25` ("Neither value is null") is a clause that the `@NullMarked` component types carry (findings-3 C12); keep it only if a caller needs it.
- **→ Step 4.** `Line.addTie` and `Line.removeTie` state "the anchor is on this line" in their Javadoc only; no code checks it.
- **→ Step 5.** `AccidentalChainTest.java:338` and `:371` call `ChainEdit.modified` directly; check them if step 3 changes its signature.
- **→ Step 5.** `DeliveredEditTest.deliveryCases` does not round-trip `LyricsChange`, `FootnotesChange` or `RowHeightAdjustmentChange`, because no edit makes them.
- **→ Step 5.** The package has no test directory of its own. Coverage sits in `dom/DeliveredEditTest`. Check which tests belong with which type.

## Domain promises decided
