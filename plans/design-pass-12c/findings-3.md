# Design pass 12c — Edit and load recording: what types carry, and who owns each operation

Paths are relative to `src/main/java/songscribe/`. Line numbers are those of the tree that step 2 left.

Item numbers are those of the step 3 findings of row 12 before the row was split. An item that this document names and does not hold is in `plans/design-pass-<row>/findings-3.md`: item 9 in `12a`; items 10, 13, 14, 15, 16 and 18 in `12b`; items 5 and 8 in `12c`; items 11, 12b and 12c in `12d`; items 1, 2, 4, 6, 7, 12a and 17 in `12e`. When that row is closed, the register's *Carry-forward findings* holds its decision. "Step 2" names `plans/design-pass-12/findings-1-2.md`.

## The yield

| | Count | What |
|---|---|---|
| Guards retired | 2 | Item 8: `ProvisionalInsertion.soundsPitchOfHostToInsert` and `GraceModeManager.enterGraceNote` |

## Decisions

None.

## Confirmations

**Decision:** confirmed as written.

### 5. `MutationReplayer` is an instance of its session

`MutationReplayer` has static methods over a `Song` and a batch (`dom/MutationReplayer.java:72`, `:86`). `EditSession` passes its own song in all three calls. The contract says "the song the batch was recorded against", and nothing keeps it.

The correct structure: `EditSession` holds one `MutationReplayer`, built with its song. `undo(List<Mutation>)` and `redo(List<Mutation>)` take only the batch.

### 8. A provisional insertion holds a note

Grace mode is the one producer, and it lands a grace note. The type says `StaffElement` (`dom/ProvisionalInsertion.java:46`), so `soundsPitchOfHostToInsert` answers false for an element that is not a note, and `GraceModeManager.enterGraceNote` throws on one.

The correct structure:

- `Line.insertProvisionally` takes a `NoteElement`, and `ProvisionalInsertion.element()` becomes `note()`.
- `AcceptedInsertion` gets a type parameter for its element. `PreviewElementInserter.acceptForGraceMode` answers an `AcceptedInsertion<NoteElement>`, and null when the preview is not a note. Grace mode asks it for the grace note and for the host, and both are notes.
- `landProvisionally` becomes a static method that takes an `AcceptedInsertion<NoteElement>`, because a Java instance method cannot limit the type parameter of its class. Both checks go, and so does the second copy of the note in `GraceModeManager.ActiveGrace`.

That the insertion ends in exactly one of `commit` and `abort` stays a precondition. Java has no type that a caller must use exactly once, and the two calls come from two mouse events, so no scope can hold them. `GraceModeManager` drops its insertion at each end, so no caller makes a second call, and a check has no producer.

### What stays, and the defects

- **Guards that stay.** `EditSession.edit` inside an open bracket (`dom/EditSession.java:257`), and `requireOpenEdit` (`:235`). Whether a bracket is open depends on the action that runs, so no type at the call site can state it. Without the check, the caller gets no answer about a refusal, or the change has no undo step.
- **`@Nullable`s that stay.** The label of `Song.edit` and `editForResult`, and so `OpenEdit.label`, is null when the caller gives none. The undo step then takes the name of the action that runs, or of its main change (`undo/UndoHistory.java:166`). `EditSession.openEdit` is null exactly while no bracket is open, and it is the one storage of that fact.
- **A guard and its `@Nullable`s that stay for row 13.** `MutationReplayer.cast` (`dom/MutationReplayer.java:186`) and the nullable value parameters that reach it. No caller records a null value, but `MetadataChange`, `LayoutChange` and `LineLayoutChange` hold `@Nullable Object`, and `FieldTypeValidator` accepts null. Only a change of those records retires the check, and the register gives all three to row 13.
- **A defect.** The Javadoc of `MutationReplayer.cast` says that the records reject null. That is false, so it is deleted.
