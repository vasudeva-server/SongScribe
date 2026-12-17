# Check Findings — Edit and Load Recording

**Status:** Fixed

**Scope:** `f4426477..79513c6f -- src`. The range ends at commit `79513c6f`. The current files were judged.

**Diagnosis agent:** a9e0043735074f362

**Confirming agent:** a0c041c55d9849e92

Production paths are relative to `src/main/java/songscribe/`, and test paths to `src/test/java/songscribe/`.

Three terms recur:

- An *edit* is one undo step. The code opens a *bracket*, makes its changes, and closes the bracket. The song records each change made inside it.
- A *load* is the opening of a file. Nothing is recorded for undo.
- A *suspension* is a short stretch in which an open song records nothing.

The sections are in the order to make them. These members and types get new names or forms on the way:

- Fix 1 replaces `EditModeManager.previewElementDidChange` with `elementWasPlaced` and `elementWasPlacedProvisionally`.
- Fix 22 renames `ModificationSessionTest` to `EditSessionTest`.
- Fix 7 deletes `SongFactory.arrange`.

## ✅ Fix 1: Say which landing puts an element on the line

**Agent:** opus, medium

In edit mode, the beam, tie, glissando and fall keys act on the element that the user placed last. `EditModeManager` stores a pending place when an element lands, and the next change of the song turns it into the last insertion. A grace note that waits for its host is not recorded, so it must store no pending place. `EditModeManager.replacePreviewElement` tries to tell the two landings apart with `Song.recordsChanges()`, but the suspension is over when it asks, so the answer is always true. After a cancelled grace note, the next change that places nothing, such as Undo, makes the place of the cancelled note the last insertion. The four keys then change whatever element stands there, where the app must beep.

- Replace `previewElementDidChange(Line, int)` with two methods that state what the caller reports:
  - `elementWasPlaced(Line, int)` stores the pending place, renews the preview element and plays the note. As now, all of it waits until the song accepts the edit.
  - `elementWasPlacedProvisionally(Line, int)` renews the preview element and plays the note. It stores no pending place.
- The two share the code that renews the preview element.
- `AcceptedInsertion.land`, `PreviewElementInserter.mergedRepeatInstead` and `PreviewElementInserter.modifyExistingElement` call the first. `AcceptedInsertion.landProvisionally` calls the second.
- Delete the question about `recordsChanges()` and its comment.
- Keep the precondition of `armInsertion`.
- Make `Song.recordsChanges()` package-private, with this Javadoc: `false` in a load and under a suspension of mutation tracking; `true` in an undo and in a redo.
- Delete the stub of `recordsChanges` in `UnitTest.minimalSongMock`. A mock answers false without it, and `UnitTest` is in another package.

Add no test. The caller now states the fact, so nothing is left to compute.

**Result:** Before, a grace note that waited for its host left its place behind as a pending place, even when the user cancelled it. The next change that placed nothing, such as Undo, made that place the last insertion, and the beam, tie, glissando and fall keys changed whatever element stood there. Now the code that puts an element on the line reports which kind of landing it was, and a waiting grace note stores no pending place. After a cancelled grace note and an Undo, the four keys find no last insertion, and the app beeps. Two things differ from the section. The report of a waiting grace note does not wait for an accepted edit, because no edit is open when that note lands. The Javadoc of the public method that adds a drafted line no longer links to `Song.recordsChanges()`, because callers in other packages cannot see that method now; it states the same condition in words.

## ✅ Fix 2: Decide an insertion before the edit opens

**Agent:** opus, medium

In `PreviewElementInserter.handleClick`, the insertion path opens the edit first. Inside it, `EditModeManager.elementWasModified` asks the song to clear the selection on acceptance, then joins two repeat signs when the click does that. After it, `accept` checks the room and shows an alert when there is none. So an insertion that does not fit clears the selection although the score did not change, and the alert handles other events while the edit is open.

- Replace `elementWasModified` with a method that answers the joined repeat that the click would make: the index and the new `REPEAT_LEFT_RIGHT` element, or null when the click joins nothing. It changes nothing and registers nothing. Its Javadoc says what null means. Name it for that answer.
- In the insertion path, ask it first, and run `accept` only when the click joins nothing. Both happen before the bracket opens. A refusal returns with no bracket opened.
- Open the bracket only to join the repeats or to land the element. Inside it, register `scoreActions.clearSelection` through `Song.whenAccepted`.
- The replacement path keeps its order: the fit check, then the question about the starting mark, then the bracket. Inside the bracket, `modifyExistingElement` asks the new method, and joins the repeats or makes the replacement. Register the clearing of the selection there too, for both.
- Keep the index that the joined repeat reports to `elementWasPlaced` (from fix 1), and the Javadoc about that index.
- Write the code that joins the repeats once, for both paths.

**Result:** Before, a click that inserts an element opened an undo step first and checked the room on the line inside it. When there was no room, the selection was lost although the score did not change, and the alert showed while the undo step was open. Now the app decides first whether the click joins two repeat signs, and otherwise whether the element fits. It opens the undo step only to make the change. A click that does not fit shows the alert and leaves the selection as it was. A click that joins two repeat signs shows no room alert, as before. Three things differ from the section. The method that answers the joined repeat is in `PreviewElementInserter`, its only caller, not in `EditModeManager`. One helper there opens the undo step and registers the clearing of the selection for every click, so the clearing is not inside `modifyExistingElement`. The helper asks the score view directly, so `clearSelection` had no caller left in the `ScoreActions` interface and is deleted from it. `modifyExistingElement` also lost the parameter that it never read, which fix 1 found.

## ✅ Fix 5: Give the grace-mode gate the note that its caller has checked

**Agent:** sonnet, medium

`PreviewElementInserter.acceptForGraceMode` answers null when the preview element is not a note. Both callers, in `GraceModeManager`, have already checked that it is one, so no caller reaches that branch.

- `PreviewElementInserter.acceptForGraceMode` and `PreviewElementManager.acceptForGraceMode` take the `LineComponent` and a `NoteElement` to insert. The gate takes only the line and the index from the click.
- Delete the `instanceof` in the gate and the words "or is not a note" in its `@return`. The Javadoc says that the note is the current preview element.
- `GraceModeManager.mousePressed` takes the preview element as a `NoteElement` where it checks for `GRACE_QUAVER`, and passes it to `enterGraceNote`.
- `GraceModeManager.enterGraceNotePaired` passes the `previewNote` that it has already checked.

**Result:** The grace-mode gate used to look at the preview element itself and quietly refuse when it was not a note, although both callers had already checked that it was. Now each caller hands the gate the note it checked, so the gate has no such refusal and its Javadoc no longer mentions one. Nothing changes for the user. In `enterGraceNotePaired` the checked note is held in a nullable local, because it exists only on the host-note path.

## ✅ Fix 4: Keep the state of grace-note entry in one field

**Agent:** opus, medium

`GraceModeManager` holds the state of the entry in `state` and the waiting grace note in the nullable `activeGrace`. The two must agree, and they do not between the writes in `enterGraceNote` and in `resetState`. `getLockedInsertionXSs` answers 0 for "no position", and 0 is also a position.

- `ActiveGrace` holds its phase, one of two: the mouse button is held down, or the grace note waits for its host. A null `activeGrace` is the one statement that no entry is in progress. Delete the `state` field and the public `State` type. Its constants `GRACE_NOTE_PAIRED` and `FINISH` have no use.
- `isInProgress()` answers whether `activeGrace` is present.
- In `enterGraceNote`, assign `activeGrace` where `state` is assigned now. `Actions.clearNoteDecorations` and the selection of `QUARTER_NOTE_ACTION` must still run while `isInProgress()` is false, and `GraceModeStateDidChangeNotification(true)` must be posted while it is true.
- In `resetState`, clear `activeGrace` before `GraceModeStateDidChangeNotification(false)` is posted.
- Each private method that needs the grace note takes the `ActiveGrace` as a parameter from the handler that tested for it. `requireActiveGrace` stays only for public methods whose precondition is that the entry is in progress, such as `getHostInsertionIndex`.
- `getLockedInsertionXSs` answers null when no entry is in progress, or when the layout or the column of the grace note is not available. `LineComponent.getGraceModeLockedXSs` answers the same null.
  - `enterGraceNoteInsert` cancels the entry on null.
  - `PreviewElementManager.trackMouse` handles null where it handles a missing layout: it drops the hover and returns. It leaves `currentMouseXSs` as it was. The check of the staff position still runs before that.
  - `GraceGlissandoPreviewOverlay` and `PreviewElementOverlay` answer null ink bounds, so they draw nothing.
- `PreviewElementOverlay.calculateElementXSs` also answers 0 when there is no layout or no hover. It answers null there too.
- Correct each comment and Javadoc that names the old state.

**Result:** Before, two fields said whether a grace note was being entered, and for a short time at the start and at the end they disagreed. Now one field says it: it holds the grace note and its phase, or nothing when no entry is in progress. Before, the app used 0 for "the host note has no position", which is also a real position at the left edge of the line. Now it says plainly that there is no position. The preview note and the glissando to it are then not drawn, where before they could be drawn at the left edge. A user sees no other difference. Three things go beyond the section. The end of an entry clears all its fields before it tells the rest of the app, not only the grace note. The lookup of the grace note's place in the layout, which was written three times, is written once. The preview's stored mouse position now changes only when the mouse is at a valid height and the line has a layout, because it is stored after those checks.

## ✅ Fix 15: Let the title-block setter use the shared helper

**Agent:** sonnet, low

`Song.setMetadata` repeats the compare, open-bracket and record steps of `Song.mutateMetadata`. Make it call `mutateMetadata` with `MetadataField.SONG_METADATA`, as `setTempo` does.

**Result:** Before, changing the title block carried its own copy of the "skip if unchanged, open an edit, record the change" steps that tempo changes already share. Now `Song.setMetadata` hands those steps to `mutateMetadata`, as `setTempo` does. Behavior is the same: an unchanged title block records nothing, and a changed one is one undoable edit.

## ✅ Fix 22: Name the class that tests the edit session for that type

**Agent:** sonnet, low

`dom/ModificationSessionTest` tests the gate in `EditSession.endModification`. `ModificationSession` is abstract and has no gate.

- Rename the class to `EditSessionTest`, and name `EditSession` in its Javadoc.
- In `plans/design-pass-12c/record.md`, change the name in the target list. Keep the old name under *Findings claimed*, which records what was found.
- The rename must change no other document in `plans/`. Restore any that it changes.

**Result:** Before, the test class that checks the gate on edits carried the name of the abstract parent type, which has no gate, so a reader looking for the test of the edit session would not find it. Now the class is `EditSessionTest` and its Javadoc links `EditSession`. The target list in the record of design pass 12c names the new class; the other mentions of the old name in that record and in other plans stay, because they record what was found.

## ✅ Fix 3: Let the session run a change to one element

**Agent:** opus, medium

`Line.modifyElement` runs its mutator, makes a copy of the element from before and one from after, and then calls `applyChange` with an empty action. So outside an edit, the element is already changed when the exception comes. In a load, both copies are made and thrown away.

- Add an operation to `ModificationSession` for this kind of change. It takes the line, the index, the set of `ElementField`s and the mutator, and answers the recorded `ElementModification`, or null when nothing was recorded. Take the parameters as one record if that reads better at the call.
  - `EditSession`, while it records: require the open edit first. Then copy the element, run the mutator, copy it again, store the record and answer it.
  - `EditSession` under a suspension, and `LoadSession`: run the mutator, make no copy, and answer null.
- `Song` gets the package-private method that `Line.modifyElement` calls. It calls the session, then brings the inherited keys up to date, then runs the accidental walk. It shares the code for the walk with `Song.applyChange`. With no record, no walk runs.
- `Line.modifyElement` keeps the span sweep before that call. Delete its comment, its copies and its empty action.
- The key upkeep must run with and without a record, and it needs no copy. In `KeyInheritance.keyMoveOf`, an element modification moves a key when its fields hold `ElementField.KEY`. `KeyEdit.apply` is the only production writer of that field. Give `KeyInheritance` a way to run the upkeep from the line and the fields, so that `keyMoveOf` and this path share that one rule.
- The Javadoc of the new `Song` method states what a caller must know: the mutator rewrites nothing outside the fields, because the spans, the keys and the accidentals are judged by the fields; and an edit must be open, except in a load or under a suspension.
- In `SongMockStubs.runEveryChange`, stub the new method also, so that a mocked song runs the mutator.
- Leave the empty action in `ProvisionalInsertion.commit`. There the note is on the line on purpose before it is recorded.

Add one test to `EditSessionTest`: `modifyElement` outside an edit throws an `IllegalStateException` and leaves the element as it was.

**Result:** Before, a change to one element, such as a new pitch for a note, was made first, and only then did the song check that an edit was open. A caller that forgot to open one got an error, but the note had already changed and undo did not know of it. Now the check comes first, so the note stays as it was, and a new test covers that. Opening a file no longer makes two copies of each element that it changes only to throw them away. Whether such a change moves a key now depends on the fields that the caller names, not on the kind of element, and the Javadoc of `ElementField.KEY` now says that a caller must name it. A user sees no difference. Beyond the section, two Javadocs in `Song` that named `applyChange` as the only way to record a change now name the new method too.

## ✅ Fix 8: State only results in the contract of the recording call

**Agent:** opus, medium

The third paragraph of the Javadoc of `Song.applyChange` names the classes that it calls, the order of its steps and the code that does its own work.

- Keep the first two paragraphs and the `@throws`.
- Replace the third paragraph with: "After a recorded change, the accidental state of every note that the change affects is decided, and undo of the edit restores the states from before it. An undo, a redo, a load and a suspension decide nothing."
- The method that fix 3 adds makes the same promise. State the promise once, and link to it from the other method.

**Result:** Before, the description of the call that records a change explained which classes decide the accidentals after the change, and in which order. That text would become wrong when someone rearranged the code, although nothing changed for a caller. Now it states only what a caller can rely on: after a recorded change the accidentals are decided, undo restores them, and an undo, a redo, a load and a suspension decide nothing. The description of the call that changes one element already linked to this promise from fix 3, so it did not change. No behavior changes, and a user sees no difference.

## ✅ Fix 9: Keep only the reasons in the private Javadocs of the edit session

**Agent:** sonnet, low

In `EditSession`, the Javadocs of `replay`, `endModification` and `deliver` describe steps, conditions and callees. Reduce each to the reason that protects the code from a wrong change:

- `replay`: the bracket closes while replay mode is on, so undo and redo do not judge the song a second time.
- `endModification`: the metronome marks are settled after the rules, because a rule can delete an element that holds a mark, or one that stands before it.
- `deliver`: it runs also when the body or a rule throws, so no change stays in the song without an undo step.

**Result:** The three private Javadocs in `EditSession` described steps, conditions and callees. Each now holds one sentence: the reason that stops a later edit from breaking it. Comments only; no behavior changed.

## ✅ Fix 10: Drop the condition that the note type already gives

**Agent:** sonnet, low

Every note interrupts lyric chains (`ElementType.interruptsLyricChain`), so that condition in two Javadocs of `Line` tells a caller nothing.

- In `insertProvisionally`, delete the `@param note`.
- In `repairNeighborsAfterUntrackedInsertion`, state only three facts: the inserted note is on the run at `insertedIndex`; a modification bracket is open; the repairs are recorded after the insertion that they belong to, because undo runs in reverse order.

**Result:** Two Javadocs in `Line` told a caller that the note "interrupts lyric chains", which every note does. `insertProvisionally` no longer has a `@param note`, and `repairNeighborsAfterUntrackedInsertion` states only the three facts. No behavior changed.

## ✅ Fix 11: State the purpose of the provisional insertion, not its user

**Agent:** sonnet, low

The first paragraph of the class Javadoc of `ProvisionalInsertion` describes it as grace mode's grace note. Replace it with: "A note placed on a line ahead of its undo step. Nothing around it is repaired until the caller commits it." Keep the second paragraph.

**Result:** The class comment of `ProvisionalInsertion` used to say it was grace mode's grace note. It now says it is a note placed on a line ahead of its undo step, with nothing around it repaired until the caller commits it, so it no longer names its one user. The second paragraph is unchanged.

## ✅ Fix 12: Remove test setup from the contract for adding a line

**Agent:** sonnet, low

In the Javadoc of `Song.addLine(int, Line)`, the reason for a skipped terminal transfer is "so test setup can install lines with arbitrary terminals". State instead that the transfer does not happen in a load or under a suspension, nor in a replay, because the replayed batch already holds it. For the load, the reason is that the last line is not known until every line is added. Keep the rest.

**Result:** The Javadoc of `Song.addLine(int, Line)` said the terminal transfer was skipped so test setup could install lines with arbitrary terminals. It now says the transfer does not happen in a load (the last line is unknown until every line is added), under a suspension, or in a replay (the batch already holds it). Only the comment changed.

## ✅ Fix 14: Delete the load case from the contract of the follow-up

**Agent:** sonnet, low

In the Javadoc of `Song.whenAccepted`, delete "or in a load". No caller runs in a load.

**Result:** The Javadoc of `Song.whenAccepted` said a follow-up runs at once "with no bracket open, or in a load". It now says only "with no bracket open", because no caller runs in a load. No behavior changed.

## ✅ Fix 13: State what the tie reach does not answer

**Agent:** sonnet, low

`TieReach.reach` promises every other line in which a mutation can change a tie. For a `LineInsertion` and a `LineDeletion`, it answers no line, although each can move the end of a tie. Add to its Javadoc: "The insertion or deletion of a whole line answers no line, because after one every line must be laid out again." Change no code and add no test.

**Result:** The Javadoc of `TieReach.reach` did not say that a whole-line insertion or deletion answers no line. It now says so, with the reason that every line is laid out again afterward. Readers no longer take the empty answer for an omission. No code changed.

## ✅ Fix 16: Delete a false comment about the undo name of a trill

**Agent:** sonnet, low

In `ScoreViewController.deleteSelectedTarget`, delete the comment above the `HitTarget.Trill` case. It says that an unlabeled removal would show as "Undo Ending", but `UndoHistory.spanOpNameKey` names a trill. Keep the label.

**Result:** A comment above the trill case of the delete code claimed that removing a trill without an explicit label would show "Undo Ending" in the undo menu. A trill is named by its own name key, so the claim was false. The comment is deleted and the label is kept. Nothing the user sees changes.

## ✅ Fix 6: Complete the register entry for the untyped changes

**Agent:** sonnet, low

Row 13 of the design pass owns the types in `message/mutation`. Change no code. In `plans/design-pass-register.md`, the entry that starts "**→ Pass 13.** `MetadataChange`" must also name what goes with the change to typed records:

- `FieldTypeValidator`, `MetadataField` and `LayoutField`.
- The helpers `mutateMetadata` and `mutateLayout` of `dom/Song.java`, whose parameters are nullable or untyped for these records.
- The part of `dom/DeliveredEditTest` that tells the metadata and layout fields apart, because one record type then stands for one value.
- `LyricsChange` holds typed text, so it keeps its field.

**Result:** The register entry for the untyped changes in pass 13 named only the change records and `MutationReplayer.cast`. It now also lists the validator and field enums that go away, the two `Song` helpers that take typed values, the `DeliveredEditTest` part that tells fields apart, and says `LyricsChange` keeps its field. No code changed.

## ✅ Fix 7: Arrange a song outside the model's package with ordinary edits

**Agent:** opus, medium

Read `guides/subsystems/span-invalidation.md`.

`Song.withoutMutationTracking` is private to `dom`, but `SongFactory.arrange` and `SpanFactory.addWithoutTracking` are public test helpers that call it for any test. A suspended song runs none of its rules, so a test can build a song that the application would never keep. `guides/conventions/testing-common.md` allows arrangement only through the public API.

- Delete `SongFactory.arrange`. Change its 13 calls:
  - The setters of `Song` open their own bracket, so call them directly.
  - A tie, a span, a lyric import or several changes together go into `Song.withModification`.
  - `layout/MovedMarkHeightTest.annotation` and `ui/clipboard/PasteSpanReconciliationTest.quaversWithTempoChangeAt` only put an attachment on an element. Delete the wrapper there.
- Add a public method to `SpanFactory` that builds a span and adds it in an edit, with the parameters of `addWithoutTracking`. Its Javadoc says that the line must already be in the song, because an ending is judged against the song's repeat sections.
- Use it in every test outside `dom` that calls `addWithoutTracking`: `FragmentTest`, `PasteSpanReconciliationTest`, `RangeQueriesTest`, `MusicEditOperationsTest`, `MovedMarkHeightTest`, `EndingInkRectTest`, `HairpinEndpointsTest` and `EndingBracketGeometryTest`.
- Use it also in `MidiRepeatTest`, `MidiPlaybackSpeedTest` and `MusicXmlOffsetRoundTripTest`, in place of their span and `arrange`. The last one sets the offset inside the builder that it passes.
- Delete the three comments that say that an ending is placed once its line is in the song. The third is in `VoltaAlignmentFixtureTest`.
- Make `addWithoutTracking` package-private. Tests inside `dom` keep it, because several test a rule and must start from a state that the rule would remove. For the same reason, keep `SongMockStubs.runUntrackedBodies`.
- Where an edit would remove or refuse part of a fixture that only an old file can produce, build that fixture with `SongLoad.run`. Where it removes or refuses anything else, correct the fixture, because the application cannot hold that song.
- Make the recorder of a test after its fixture is complete, so that the fixture's own edits are not in it.

**Result:** Tests outside the model's package built their songs with the song's rules switched off, so a test could pass on a song that the application would never keep. They now change the song as the application does, in an edit that the rules judge. `SongFactory.arrange` is gone, the new `SpanFactory.addInEdit` adds a span in an edit, and only tests inside `dom` can still add a span with the rules off.

One fixture held things that an edit removes: the song with every construct in `MusicXmlSchemaTest`. It is corrected, and it still has every construct that its Javadoc lists:

- The glissando and the paired grace note each led to a note of the same pitch. Each now leads to a different pitch.
- Two of every three tempo changes repeated the tempo in force, and each beat change set a beat equal to itself. Each mark now changes the beat.

No fixture needed a load. The triplets with a tempo change inside them, in `PasteSpanReconciliationTest`, come only from an old file, but the rules at the end of an edit do not remove them. No recorder needed to move.

Three things differ from the section:

- The lyric import in `LegacyLyricsImporterTest` has no edit around it. The importer writes each syllable directly on its note and records nothing, so an edit would be empty.
- In `MusicXmlSchemaTest`, only the marks are added in the edit. The setters are called after it, because two of them record no change.
- A fourth comment about when an ending is placed, in `EndingBracketGeometryTest`, is deleted too. The Javadoc of `addInEdit` now states that fact.

Nothing is compiled or run yet. The inspections find no new error in the changed files. They show two errors in lines of `PasteSpanReconciliationTest` that this fix did not change, where the IDE cannot resolve `containsExactlyInAnyOrder` for an array of classes.

## ✅ Fix 29: Give the two MIDI tests one set of lettered notes

**Agent:** sonnet, medium

`midi/MidiRepeatTest` and `midi/MidiPlaybackSpeedTest` hold the same code: the staff positions and pitches of the letters A, B and C, the change from a pitch to its letter, a first line with no accidentals, and an optional ending on the first line.

- Move it into one test support type in `midi`, beside `MidiSequences`, and delete both copies.
- Place the ending with the public method that fix 7 adds to `SpanFactory`.
- Keep the failure on a pitch that has no letter.

**Result:** The two MIDI tests each carried their own copy of the staff positions of A, B and C, a setup step that read the three pitches from a song, the pitch-to-letter method, the first-line helper and the song builder with an optional ending. They now share one test support type, `midi/MidiLetters`, beside `MidiSequences`; both copies are deleted. The pitches are read once, the first time a letter is asked for, so no test needs a setup step. A pitch with no letter still fails with an `AssertionError`. The ending is placed with `SpanFactory.addInEdit` and `endingOver`, which fix 7 added. Nothing a user sees changes. Neither the build nor the tests were run; the final check does that, and the inspections of the three files show no errors.

## ✅ Fix 30: Use one report recorder

**Agent:** sonnet, low

`ui/clipboard/PasteSpanReconciliationTest` holds a copy of `ReportRecorder`, because the one in `dom/BatchReplay` is visible only in its package.

- Make `BatchReplay`, `BatchReplay.ReportRecorder`, `whileRecording` and `reports` public. Leave the other members package-private.
- Use `whileRecording` in `PasteSpanReconciliationTest.land`. `reports()` holds one list of entries for each non-empty report, so join the lists there.
- Delete the copy.

**Result:** The paste test kept its own second copy of the class that records change reports. It now uses the shared one in `BatchReplay`, which is public along with its `ReportRecorder`, `whileRecording` and `reports`. The test joins the per-report lists into one list. The copy is deleted. Nothing changes for a user of the app.

## ✅ Fix 26: Check an accepted paste once

**Agent:** sonnet, low

In `ui/clipboard/PasteSpanReconciliationTest`, two tests paste each case of `acceptedCases`. Move the check that the span on the line is not the span of the fragment from `testASpanItsFactoryAcceptsIsAddedAsTheOneTheFactoryBuiltNotTheFragments` into `testAnAcceptedSpanIsAddedCarryingItsUserOffsetsAndNothingIsReported`. Rename that test so that it also states that the added span is a new one, and delete the other.

**Result:** Two tests pasted every accepted case and checked different things about the same paste. The check that the added span is not the fragment's own span now sits in the first test, renamed `testAnAcceptedSpanIsAddedAsANewSpanCarryingItsUserOffsetsAndNothingIsReported`, and the second test is deleted. Each case is pasted once; nothing is checked less.

## ✅ Fix 28: Use the one helper that lists the types under a sealed type

**Agent:** sonnet, low

`util/SealedTypes.leavesOf` lists the concrete types under a sealed type. Use it in `dom/DeliveredEditTest`, in `ui/dialog/AttachmentDialogControllerTest` and in `dom/LyricChainTest` (`sealedLeaves`), and delete the three copies. It answers a `Set`, so the last two drop their `toList()`.

**Result:** Three test classes each carried their own private method that walks a sealed type down to its concrete types. They now call `SealedTypes.leavesOf`, and the three copies are deleted. The checks compare the same types as before.

## ✅ Fix 17: Make each undo case name the change that it is about

**Agent:** sonnet, medium

`dom/DeliveredEditTest.testTheCasesCoverEveryKindOfChangeAndEveryFieldOfAKind` counts every change that the edits record. Deleting the first line also records a `LineKeyChange`, so the check passes when the case for a line's key is missing.

- Each `DeliveryCase` names the type of `Mutation` that it is about, and the field for `MetadataChange`, `LayoutChange` and `LyricsChange`.
- In the undo and redo test, check that the delivered batch holds a change of that type and field.
- The coverage test compares the named types with `SealedTypes.leavesOf(Mutation.class)` and the named fields with all values of the three field enums. It delivers no edit.

**Result:** Before, the coverage test ran every case and counted the changes that the edits happened to record, so a side effect such as the line-key change that deleting the first line records could hide a missing case. Now each case in `DeliveredEditTest` names the kind of change it is about, and the field for a metadata, layout or lyrics change. The undo and redo test fails when the batch its edit delivered holds no change of that kind and field. The coverage test compares only the named kinds and fields with every kind of change and every field, and delivers no edit. Not run: the final check compiles and runs it.

## ✅ Fix 18: Compare the whole song after an undo

**Agent:** opus, medium

Read `guides/subsystems/undo.md`.

`DeliveredEdit.undo` promises to restore the song to the state it held immediately before the edit. Each case of `dom/DeliveredEditTest` reads only the part that its edit aims at, so an undo that leaves another part wrong passes.

- Add one shared reading of a whole song as test support in the `dom` test package. It holds:
  - the lines, and the elements of each line, compared as the same objects;
  - the own key and the running key of each line;
  - the document that `MusicXmlWriter` writes for the song with `UnitTest.FIXED_CLOCK`.
- Its Javadoc says that the document covers every value that a file keeps, and that the objects are compared because the selection finds an element by its identity.
- Use it in every row of the undo and redo test, and delete the reading of each row.
- Use it in place of `SongState` in `dom/EditRefusalTest` and of `Shape` and `shapeOf` in `dom/MetronomeMarksTest`, and delete those.

If an undo does not restore the song by this reading, that is a production bug. Report it in a **Found:** paragraph, and never make the reading narrower to hide it.

**Result:** Before, each undo test looked only at the part of the song that its edit aimed at, so an undo that put back the deleted note but lost a tie or a line's key passed. Now a new test type, `dom/SongReading`, holds the whole song: its lines and elements as the same objects, the own key and the running key of each line, and the MusicXML document. Every case of the undo and redo test in `DeliveredEditTest` compares the whole song before the edit, after it, after the undo and after the redo. The refused edits in `EditRefusalTest` and the undo in `MetronomeMarksTest` use the same comparison, and their own partial ones are deleted. One change goes beyond the section: the test helper `XmlFixtures.musicXmlDocument`, which already wrote a song as text, dated the document with the real clock. It now uses the fixed test clock, so `SongReading` calls it instead of a second copy of the same code. Not run: the final check compiles and runs these tests, so whether every undo restores the whole song is not known yet. A failure there means that an undo leaves a part of the song wrong, and is a production bug.

## ✅ Fix 19: Check that an undo posts one notification

**Agent:** sonnet, low

`DeliveredEdit.undo` and `redo` each promise one `EditWasReplayedNotification`. `dom/DeliveredEditTest.testAnUndoAndARedoEachDeliverTheChangesTheyMake` reads only the last batch, so a second notification passes. Check also that each undo and each redo adds exactly one batch to `BatchRecorder.batches()`, and that `BatchRecorder.edits()` still holds only the one edit.

**Result:** The test read only the last batch, so an undo that posted its batch twice would have passed. It now counts the batches before the replay and requires exactly one more for an undo and two more for a redo (which undoes first), and requires that the recorder still holds the single original edit. In practice a doubled notification on undo or redo now fails the test.

## ✅ Fix 20: Test the tie reach with the records that the song makes

**Agent:** sonnet, medium

Read `guides/subsystems/ties.md`.

Each case of `dom/TieReachTest` makes an edit and then builds a record of it by hand. The pitch cases change the note without a record. The application passes the records that the edit made.

- Each case makes only its edit, in a bracket. The test takes the batch from `BatchRecorder`, and checks the lines that `TieReach.reach` answers over all mutations of the batch.
- Change a pitch with `LineEdits.move`.
- Delete the hand-built records and the return values of the helpers.
- The removal of a tie needs a tie that the edit did not add, so place it before the recorder is made.
- When a batch holds a second record, work out the expected lines from the contract of `reach`, not from the result.

**Result:** Before, each case of `TieReachTest` made its edit and then built the record of it by hand, and the pitch cases changed the note without any record. Now each case only makes its edit in one bracket; the test collects the batches with `BatchRecorder` and unions the lines `TieReach.reach` names over every mutation of those batches. A pitch change goes through `LineEdits.move`. A case that needs a starting state (the tie to remove, the beam to remove or to change inside) places it in a `before` step ahead of the recorder. Each case's edit touches only the middle or first line, and no ties or spans exist beside it, so the second records that the line primitives post (span and tie sweeps) name the same origin line and the expected lines stay as stated per the contract of `reach`. Not run: the final check compiles and runs it.

## ✅ Fix 21: Test the follow-up of an edit that throws

**Agent:** sonnet, low

`Song.whenAccepted` promises that the follow-up also runs when the body of the edit throws after the call. Add one test to `dom/EditRefusalTest`: an edit registers a follow-up, changes the song and throws. The exception reaches the caller, the follow-up ran once, and the change is in the song. Widen the class Javadoc, which names only refused and accepted edits.

**Result:** `EditRefusalTest` did not test the promise that a follow-up also runs when the body of an edit throws. It now has a test where an edit registers a follow-up, changes the tempo and throws: the exception reaches the caller, the follow-up ran once, and the change stays. The class Javadoc names this case. Not run; the final check runs it.

## ✅ Fix 24: Split the test of the ending rule by its outcome

**Agent:** sonnet, low

`dom/EndingSectionRuleTest.testAnEditThatLeavesTheSplitNoOpenSectionRemovesAndReportsTheEnding` holds five cases that remove the ending and two that keep it. A null `reportedAt` and an `if` tell them apart.

- Make two tests with a table each, one for a removed and reported ending, and one for a kept and unreported ending. The null and the `if` go.
- Write the edit of `replaceOpener` in its one row, and delete the method.

**Result:** One test held seven cases and branched on a null report line to tell removal from keeping. There are now two tests, each with its own table and record: five cases that remove and report the ending, and two that keep it with no report. The branch and the null are gone, and the `replaceOpener` method is written out in its row. The checks are the same as before.

## ✅ Fix 25: Remove the repeated undo check from the same-pitch tests

**Agent:** sonnet, low

`EditSessionTest` tests once, for every rule, that one undo restores the edit and what a rule removed. `dom/SamePitchRuleTest` tests it again for each of its five cases.

- Delete the undo half of the test, its `BatchRecorder`, the words "AndUndoRestoresTheLine" in the name, and the last clause of the class Javadoc.
- In `plans/design-pass-12c/record.md`, delete the entry about this test under *Findings raised*.

**Result:** Each of the five same-pitch cases used to check the edit and then undo it and check that the line came back. It now checks only the edit; undo is covered once for every rule in `EditSessionTest`. The test name, the class Javadoc and the record entry no longer mention undo.

## ✅ Fix 27: Correct the class Javadoc of the hairpin tests

**Agent:** sonnet, low

In the class Javadoc of `dom/HairpinTest`, delete ", and undo puts it back". The class tests no undo.

**Result:** The class Javadoc of `HairpinTest` claimed that undo restores a hairpin removed by a sweep, but the class tests no undo. It now says only that the hairpin is removed and reported.

## ✅ Fix 23: Compare only the music in the volta file test

**Agent:** sonnet, medium

`layout/VoltaAlignmentFixtureTest` pins the markup of an ending, but it compares the whole document, so a change to a default font fails it.

- Compare only the `<part>` element of the written document and of the fixture. Fail when a document has none.
- Delete the replacement of the program version, which is in the header.
- The fixture file stays a whole document, and the option that regenerates it still writes one.
- The class Javadoc says that the header is not compared, and no longer mentions the version.

**Result:** The volta file test used to compare the whole written document with the fixture, after blanking the program version, so a change to a default font in the header failed it. It now compares only the `<part>` element of each document and fails when a document has none. The version replacement is gone, the fixture stays a whole document, the regenerate option still writes one, and the class Javadoc says the header is not compared.

## ✅ Fix 32: Delete a question that nothing asks

**Agent:** sonnet, low

`EditModeManager.isPlayInsertedNote` has no caller in production or in a test. Delete it. Keep the field and `setPlayInsertedNote`: the preference sets the field, and the renewal of the preview element reads it to decide whether a placed note sounds. Add no test.

**Result:** `EditModeManager` had a public static method that reported whether a placed note sounds, and nothing called it. It is deleted. The field and its setter stay, so the preference still controls whether a placed note sounds. The app behaves as before.

## ✅ Fix 33: Keep the annotation of the song's last barline, and test annotations on every bar

**Agent:** opus, medium

Read `guides/subsystems/change-report.md` and `guides/subsystems/musicxml.md`.

Every bar can hold an annotation: the single barline, the double barline, the final double barline and the three repeats. The code already says so in `ElementType.canHold`. The annotation action and its dialog, a change of type, copy and paste, the MusicXML writer and reader, the load, the stacking, the hit regions and the lint check of "Fine" all treat a barline as they treat a repeat. Do not change them. One operation loses the annotation, and few tests cover the rule.

**The operation.** The last element of a song is its terminal: a final double barline or a right repeat. When the user adds a line at the end, `TerminalMaintainer.moveTerminal` removes the terminal from the old last line and puts a new one of the same type on the new line. The new one is bare, so an annotation on the old one is lost, and nothing tells the user.

- Build the terminal of the new line from the outgoing one, with `terminalElementReplacing`, so that its annotation and the hand-placed offsets go with it. `replaceTerminal` already does this when the terminal changes its type.
- When no terminal goes out, the new one stays bare.
- The Javadoc of `Song.addLine(int, Line)` says that the terminal moves with its annotation.
- Row 12e of the design pass will split this method (`plans/design-pass-12e/findings-3.md`, item 4). Add there that `moveTerminal` keeps the annotation.

**The message.** Keep the wording of `report.reason.bar.cannot.hold`, "A barline or repeat cannot hold it." It stays true. Only a fermata, a dynamic, a tempo change and a beat change reach it, because `StaffElement.attachmentsNotHeldBy` leaves out what the new type can hold.

**The tests.**

- `StaffElementAttachmentsTest` takes its expected result from `canHold`, so it passes whatever the rule says. Add a test of `canHold` over every `ElementType` and every `AttachmentKind`, with the rule stated in the test: a note, a grace note and a rest hold every kind; every type whose `isBar()` is true holds an annotation only; a breath mark and a key change hold none.
- `AttachmentLoadPassTest` uses a single barline alone. Run its held and not-held cases over every bar that can stand between two notes. A final double barline cannot.
- `MusicXmlAnnotationTest` reads an annotation back from a note alone. Add one case for each bar type: the bar has an annotation with a hand-placed offset, and the elements around it have none. After a write and a read, the annotation and its offset are on that bar and on nothing else. Use the final double barline as the terminal.
- `AnnotationPlacementTest`: an annotation on each bar type has a place in the layout, the terminal included.
- Add a test of the move in `dom`: the terminal, of each `TerminalType`, has an annotation with an offset. After `Song.insertEmptyLine` at the end, the new line ends in that type with that annotation and offset, and the old line has no terminal. One undo restores the song by `SongReading`.

No e2e test is necessary.

**Result:** When the user added a line at the end of a song, the closing barline or repeat moved to the new line, but a "Fine" on it was lost without a message. The bar now takes its annotation along, where the user had placed it, and one undo puts all of it back. The message about marks that a bar cannot hold is unchanged.

The new class `TerminalMoveTest` checks this move. The rule of which marks each type can hold is now stated in a test, so a wrong change of the rule fails there. The tests of the load, of the write and read of a file, and of the layout now check an annotation on every type of bar that the case allows.

One addition: the list of all bar types was written out by hand in five test classes. It is now one shared helper, `StaffElementFactory.barTypes`, and those classes use it. They check the same cases as before.

## ✅ Fix 34: Replace the clicked element always, and join the repeats that then meet

**Agent:** opus, medium

Read `guides/subsystems/span-invalidation.md`, `guides/subsystems/horizontal-spacing.md`, `guides/subsystems/change-report.md` and `guides/conventions/strings.md`.

In this section, `:|` is a closing repeat, `|:` is an opening repeat, and `:|:` is the one sign that does both. The clicked element is the one that turns light red in edit mode.

**The rule.** A click on an element always replaces that element. If the new repeat then stands directly beside its opposite, with the `:|` in front of the `|:`, the two become one `:|:`.

- A `|:` clicked on the note directly after a `:|` takes the note away and leaves one `:|:`. A `:|` clicked on the note directly before a `|:` does the same.
- A `:|` clicked on a `|:`, and a `|:` clicked on a `:|`, replace the sign. The clicked sign is never joined with the one that replaces it. A `|:` clicked on the second sign of `:| :|` replaces it, and the new sign joins the first `:|`.
- At most one pair joins. `:| note |:` with a `|:` becomes `:|: |:`, and with a `:|` it becomes `:| :|:`.
- "Directly beside" is judged after the click has taken along what goes with the clicked element: a breath mark after it, and a paired grace note in front of it.
- Only signs on one line join, as now. A `:|:` joins nothing.
- A click in a space joins the same pairs as now. The red mark stays as it is.

**One definition.** Put the question on `StaffElementRun`: the index of the repeat that the repeat at an index joins, or null. Both paths ask it of the line as it would stand, which `ProjectedLine` gives: the insertion with the new sign inserted, and the replacement with the clicked element replaced. Delete `PreviewElementInserter.joinedRepeat`.

**The replacement, in `dom`.** Give `dom` one type for an element that is put in the place of another, built from the line, the index and the new element. It owns what `modifyExistingElement` and `startingMarkAfterReplacement` work out apart today, so that the checks judge the edit that the click then makes. It answers two things:

- The `ProjectedEdit`: one range of the line that goes, and one element that stands in its place. The range holds the clicked element, what it takes along, and, for a join, the neighbor. The element is the new one, or the `:|:`.
- The edit itself, made inside an open bracket, which answers the index where that element stands.

The edit makes its changes in this order, all in the one bracket of the click, so one undo restores the line:

1. Report the attachments that the new type cannot hold.
2. Replace the clicked element with `Line.replace`, so that a span that ends on it follows as now.
3. Remove the breath mark, and then the paired grace note, as now.
4. For a join, convert the neighbor to `REPEAT_LEFT_RIGHT` with `Line.setElement`, and delete the new sign with `Line.deleteRange`. Keep the neighbor and not the new sign, because a key change can stand behind it.

**The annotation.** The `:|:` keeps the annotation of the neighbor, the repeat that was already there. When only the new sign has one, from the clicked element, the `:|:` takes it, with its offsets. When both have one, the annotation of the clicked element is removed and reported under `ANNOTATIONS_REMOVED`, with a new `ChangeReason.General.REPEATS_JOINED`. Its string is `report.reason.repeats.joined` with the text "Two repeats became one, which can hold only one annotation." The user approved this text. Do not change it.

**What the checks do.**

- The fit check measures the line that the click leaves, from the `ProjectedEdit`: the one `:|:`, without the clicked element and without what goes with it. The accidental walk uses the same edit. As now, the terminal is not measured, and a line that holds only its terminal fits. A refusal changes nothing.
- A click in a space that joins two repeats still runs no fit check.
- The question about the starting mark reads the same `ProjectedEdit`.
- The check for the start of the song stays in front, as now: no bar may replace the first element of the song, also where it would join.
- The end of the song needs no rule. A click on the terminal goes to `Song.replaceTerminal` as now. An opening repeat is never a terminal, so a join never removes one.

**The placed element.** `EditModeManager.elementWasPlaced` gets the index of the sign that stands after the click: that of the `:|:` after a join, and that of the new element otherwise. This also corrects a defect of the click in a space. With a `|:`, `joinRepeats` reports the element after the sign. So the next note sounds as if it was placed, and the fall key then adds a fall to it. Both joins now report the `:|:`. Delete the Javadoc that calls the old index harmless. After a join, the beam, tie, glissando and fall keys beep.

**The unit tests.**

- `StaffElementRunTest`: for every ordered pair of bar types, the question answers the neighbor from each side for `:|` and then `|:`, and null for every other pair. It answers null at each end of the run.
- A new class for the new type, with a table of the line before, the clicked index, the new type, the line after and the index of the result. Cover each direction with a note, with a note that has a breath mark, and with the host of a paired grace note; a `|:` with a key change behind it as the neighbor; a click on a repeat sign with each repeat; the second sign of `:| :|`; a `:|` and a `|:` on both sides; and a replacement that joins nothing. For every row, check also that the projected line has the types of the line after the edit, that the edit delivers one batch, and that one undo restores the song by `SongReading`.
- In the same class, the annotation: on the neighbor only, on the clicked element only, and on both, with the report of each.

**The e2e tests.** Add `RepeatJoinClickTest` with two methods, and a fixture with its value in `SongFixture`: a note, a `:|`, a note, a `|:`, and a note.

- `testAnOpeningRepeatClickedOnTheNoteAfterAClosingRepeatLeavesOneSignAndOneUndoRestoresTheNote`: the hovered element is the note. After the click, the line is a note, a `:|:`, a `|:` and a note.
- `testTheFallKeyAfterAJoinInASpaceLeavesTheNextNoteAsItWas`: an opening repeat is clicked in the space between the `:|` and the note, which makes one `:|:`. The fall key then changes nothing.

**Result:** Before, a `|:` clicked on the note after a `:|` changed the `:|` and left the note on the line, although the note was the red one. A `:|` clicked on a `|:` made one `:|:` instead of a replacement. Now a click on an element always takes that element away. If the new repeat then stands directly beside its opposite, the two become one `:|:`, and one Undo restores the line. The `:|:` keeps the annotation that was already on the repeat. If the clicked element had one too, that one is lost, and the Messages panel says so with the approved text.

The check for room and the question about the starting mark now judge the line that the click leaves. Before, the check for room measured a line that still held the breath mark and the grace note that the click takes along, so it could refuse a click that fits. After a join, the app remembers the `:|:` as the last placed element, so the fall key no longer changes the next note.

The new type in `dom` is `ElementSubstitution`, and the question on `StaffElementRun` is `joinedRepeatIndex`. Three things go beyond the section:

- The check for room of a click in a space and of a click on an element were two copies of the same steps. They are now one method, which measures a click in a space as before.
- The check for room has no special case for a line that holds only its terminal. A click on the terminal never reaches this path, so the line always holds the new element.
- `RecordedChange.attachmentsLostTo` is package-private, because only `dom` calls it now.

Nothing is compiled or run yet. `Strings.REPORT_REASON_REPEATS_JOINED` does not resolve in the IDE until a build generates it.

## ✅ Fix 35: Remove only a bar that the app can have added with a restating key change

**Agent:** opus, medium

Read `guides/subsystems/key-changes.md`, `guides/subsystems/clipboard.md` and `guides/subsystems/change-report.md`.

A key change in a line stands behind a bar. When an edit changes the key in front of it to the one that it states, it restates the key in effect, and the edit removes it with the bar in front of it, whatever that bar is. So an edit in another place can remove a repeat sign, a double barline or an annotation that the user placed, and nothing tells the user. Without the repeat sign, the song plays in another order.

**The rule.** Only a bar that the app itself can have added goes with such a key change: a single barline without an annotation. Every other bar stays, and only the key change goes: a double barline, each of the three repeats, and a single barline with an annotation. `KeyEdit.inserting` is the reason: it adds a single barline when a new key change needs a bar, and never another type.

The rule is about a key change that the app removes. When the user selects a key change and deletes it, the bar in front of it is shown as selected too, and both go, as now.

**One definition.** Put the rule on `StaffElementRun`: the range that goes with the restating key change at an index. It is `effectiveRange` of the key change when the bar can be the app's own, and the key change alone otherwise. Two callers ask it:

- `redundantKeyChangeRanges(int, Key)`. Every sweep takes its ranges from it, so `KeyChangeStranding.sweep`, `sweepExcept` and `sweepDeferred` need no change. The same holds for `KeyInheritance`, `ProjectedLine.withoutRestatedKeyChanges`, and the fragment that `Fragment.withoutRedundantKeyChanges` reduces: a pasted repeat sign lands without its key change.
- `KeyEdit`, for an existing key change that the user sets to the key in front of it. `changing` and `walk` both call `effectiveRange` today. Both must use the range of this rule, so that the projected lines, the fit check and the accidental walk see the line that the edit leaves.

`effectiveRange` itself does not change. `canReplaceElementAt`, the selection, the deletion and the copy still see one pair.

Every removal stays inside the bracket of the edit that causes it, so one undo restores the key change. Report nothing: a key change that restates the key in effect loses no information, and neither does a bare single barline.

**The contracts.** The Javadoc of the new rule states the rule and its reason. Correct each contract that says that the bar always goes:

- `StaffElementRun.effectiveBegin`, which says that a barline that the user placed goes with the key that follows it: this holds for a deletion by the user. The reason that a barline added only to host a key must not linger moves to the new rule.
- `StaffElementRun.redundantKeyChangeRanges(int, Key)` and its `@return`, which say that each range is widened to the pair.
- The class Javadoc of `EffectiveRange` and its `@invariant`, which say that the range comes from `effectiveRange` and cuts no pair.
- The class Javadoc of `KeyChangeStranding`, `ProjectedLine.withoutRestatedKeyChanges`, and the paragraph of `Fragment.withoutRedundantKeyChanges` that says that a pasted pair follows the rule of a deleted one.
- In `guides/subsystems/key-changes.md`, the rule "Remove a stranded key change in every edit that moves a key": add that only a single barline without an annotation goes with it, because an edit in another place must not lose what the user wrote.

**The unit tests.**

- `StrandedKeyChangeTest`: one case for each bar type that a key change can stand behind, with and without an annotation. Only the single barline without an annotation is in the range. Take the types from `ElementType.isBar()`, so that a new bar type reaches the test. In a run with two restating key changes, one behind a repeat sign and one behind a bare single barline, each answers its own range.
- `KeyChangeStrandingTest` takes its ranges from a bare single barline, so its cases stay. Correct its Javadoc.
- Add a test of the removal in `dom`, with a row for each edit that calls `sweep`: a line key change that strands a key change on its own line and one on the next line, a key change inserted in front of one, an existing key change set to the key in front of it, and a deleted line. Run each row with a closing repeat, with a double barline and with an annotated single barline in front of the stranded key change. The bar stays as the same object, with its annotation when it has one. The key change is gone, the report is empty, and one undo restores the song by `SongReading`.
- `KeyEditTest`: rows with a closing repeat and with an annotated single barline, so that the projected walk agrees with what the edit leaves. Use an existing key change set to the key in front of it, and a line key change that deletes a later key change on its line.
- `FragmentTest`: a fragment with a restating key change behind a closing repeat keeps the repeat and drops the key change. One behind an annotated single barline does the same, and a span that ends on that barline stays.
- A test of `FragmentPaste`, which is the caller of `sweepExcept` and `sweepDeferred`: a pasted key change strands one behind a closing repeat later on the same line, and one behind a double barline on the next line. Both bars stay, and one undo restores the song.

No new e2e test is necessary.

**Result:** Before, an edit that made a later key change say nothing new removed that key change and the bar in front of it, whatever the bar was. So a change of key on one line could remove a repeat sign, a double barline or a "Fine" on another line, without a message. Now only a single barline without an annotation goes with the key change, because the app itself can have added it. Every other bar stays where it is. This holds for a new or changed key, a deleted line or note, and a paste: a copied repeat sign now lands without its key change. One Undo puts the key change back. When the user selects a key change and deletes it, the bar in front of it still goes too.

The rule is `StaffElementRun.restatingKeyChangeRange`. The checks for room and for accidentals use it too, so they judge the line that the edit leaves.

The test of the paste is not a class of its own. Its two edits are rows in the new class `StrandedKeyChangeRemovalTest`, because they promise the same as the other edits there. Each of the seven edits runs with a closing repeat, a double barline and an annotated single barline. The short notation that tests use for a line has a new sign, `|a`, for a single barline with an annotation.

Nothing is compiled or run yet.

## ✅ Fix 36: Remove the glissando when its second note becomes something else

**Agent:** opus, medium

Read `guides/subsystems/lyrics.md`, `guides/subsystems/horizontal-spacing.md`, `guides/subsystems/span-invalidation.md` and `guides/subsystems/change-report.md`.

A glissando belongs to its first note and leads to the pitched note directly after it. When the user clicks on that second note with a rest, a barline or a repeat, `Line.replace` leaves the glissando on the first note. An insertion and a deletion both remove it. The score draws nothing for such a glissando, because `LayoutEngine.slideTargetContext` finds no note after it, so the user does not see that it is still there. It has these effects:

- It still reserves room on the line, so the notes stand wider and a line can be refused as full.
- It comes back when the user later puts a note in the place of the rest.
- The saved file holds a glissando with no end, or one that ends on a rest. The next time the file opens, the Messages panel reports a damaged glissando that the user never saw.

A repeat that joins its neighbor leaves no such glissando today, because the deletion of the new sign removes it. The first note of a glissando needs no change: another pitched note in its place takes the glissando over, and a rest or a bar has none.

**The rule.** A glissando stays only when a pitched note takes the place directly after its first note. An edit that deletes the second note removes the glissando, also when another note then follows.

**One definition, in `Line`.** Replace `removeGlissandoInto` and `removeGlissandoOrphanedByInsertion` with one private method, `settleGlissandoInto(int index, @Nullable ElementType secondNote)`. It removes the glissando of the note in front of `index`, through `removeSlide`, unless `secondNote` is a pitched note. Null means that the edit puts nothing in the place of the second note. Four callers share it:

- `insertRun` and `repairNeighborsAfterUntrackedInsertion` pass the type of the first inserted element, after the insertion, as now.
- `deleteRange` passes null, before the removal, as now.
- `replace` passes the type of each new element, after `replaceStructurally` and the repair of the lyric chains. `replaceStructurally` itself stays without it, because undo and redo use it, and the replayed batch already holds the removal.

Keep the reason that the first element of the run decides, and that a barline breaks a glissando although a word can run over it. Move it to the Javadoc of the new method. Add to the contract of `replace`: a glissando into a replaced element stays only when the new element is a pitched note.

**The paired grace note.** `ElementSubstitution.make` replaces the host first, and deletes the paired grace note after it. With the new rule, the replacement would separate the two, and `removeSlide` would then end the word at the syllable of the grace note. A word that runs over the pair would break, where it closes up now. So when the substitution takes the grace note along, delete the grace note first, then replace the host, then delete the breath mark. Find each element by identity after the first deletion, because its index moves. This corrects the order that fix 34 states.

**The check for room.** `HorizontalSpacingCalculator.glissandoReservationFloorSs` reserves room behind every note with a glissando. The projected line of an insertion or a replacement still holds the glissando that the edit will remove, so the check can refuse a click that fits. Reserve the room only when the element of `curr` is a pitched note.

**The report.** Report nothing. An insertion and a deletion remove a glissando without an entry, and a replacement does the same. The removal is inside the bracket of the click, so one undo restores the glissando with the note.

The load path needs no change. `MeasureMapper.resolveSlides` already drops and reports a glissando that has no end or ends on a rest, which covers a file that an older version saved.

**The unit tests.**

- `LineTest`: add rows to `followerEdits`, the table of edits that change the element after a note with a slide. The second note is replaced with a rest, with a single barline, with a repeat, and with another pitched note. Only the pitched note keeps the glissando, and a fall always stays. Name the replacement in the class Javadoc, which names the insertion and the deletion.
- `ElementSubstitutionTest`: a note with a glissando in front of the clicked note, with a rest, a single barline, a repeat that joins nothing, a repeat that joins its neighbor, and a quaver. Only the quaver leaves the glissando. For every row, the edit is one batch, the report is empty, and one undo restores the song by `SongReading`. Add a row where the first note is the clicked one: a quaver in its place holds the glissando, and a rest does not.
- `ElementSubstitutionTest`: a word that runs over a paired grace note and its host. The grace note holds a middle syllable, and a rest takes the place of the host. The word closes up over the rest, and one undo restores the lyrics.
- `InsertionSpacingCalculatorTest`: a rest in the place of the second note of a glissando is accepted at exactly the line widths where the line that the click leaves fits. Use the form of `testANoteIsAcceptedOnALineWithLyricsExactlyWhereTheLineItLeavesFits`, with the `ProjectedEdit` of an `ElementSubstitution` and `MeasuredLine.of`.

No new e2e test is necessary.

**Result:** Before, a click with a rest, a barline or a repeat on the second note of a glissando left the glissando on the first note, where nobody could see it. It kept room on the line, came back when a note took the place again, and caused a message the next time the file opened. Now the glissando goes with its second note, and one Undo puts both back. Another note in the place keeps the glissando. Nothing is reported. The check for room also no longer counts a glissando that the click removes, so it accepts every click that leaves a line that fits.

When the clicked note has a grace note that slides into it, a rest or a bar takes both away, and a word that runs over them closes up, as before.

The load did need a change, other than this section states. An old `.mssw` file marks a glissando only on its first note, so an ordinary note with a rest, a barline or the line's end after it loaded with the invisible glissando. A MusicXML file could do the same with a glissando that starts on the last note of one line and ends on the next line. The load checked only a grace note at the end of a line. Now it removes every glissando that has no pitched note directly after its first note, and the Messages panel reports it. For an ordinary note, the panel gives the existing reason "The file places it where no note follows to hold it." A grace note keeps its own message. A grace note in front of a rest, a bar or another grace note now also loses its glissando, with that message. The class is now `GlissandoLoadPass`, because it covers every note, and its test is `GlissandoLoadPassTest`.

Nothing is compiled or run yet.

## ✅ Fix 37: Copy a glissando only with its second note

**Agent:** sonnet, medium

Read `guides/subsystems/clipboard.md` and `guides/subsystems/lyrics.md`.

`Fragment.capture` keeps the glissando of a copied note when the note that it leads to is not copied. Pasted in front of a note, it makes a glissando into that note, which the user never wrote. Pasted in front of a rest or a bar, or at the end of a line, it leaves the invisible glissando that fix 36 removes everywhere else. `Line.insertRun` does not catch it, because it judges only the glissando in front of the pasted run.

**The rule.** A copied note keeps its glissando only when the note that it leads to is copied too. Everything else that reaches out of the copied range already follows this rule: a tie, each span, a hyphenated word and a melisma, and a paired grace note, which is dropped without its host. A fall leads to no note, so it always stays. The source line does not change on a copy. A cut uses the same capture.

**One definition.** Three places now ask whether a glissando has its second note: `Line.settleGlissandoInto`, `GlissandoLoadPass.isPitchedNoteAt`, and the capture. Put the question on `StaffElementRun` as `hasGlissandoWithoutSecondNote(int index)`: the element at `index` is a note with a glissando, and no pitched note stands directly after it in the run. An index outside the run answers false.

- `GlissandoLoadPass` asks it, and `isPitchedNoteAt` goes.
- In `Line`, `insertRun`, `repairNeighborsAfterUntrackedInsertion` and `replace` ask it for the place in front of the new element, because that element already stands on the line. `deleteRange` removes the glissando without the question, because the second note goes although another note can follow. So `settleGlissandoInto` needs no type parameter. Split it into the removal and the question, and keep the reasons in its Javadoc.
- Add a method to `DetachedRun`, beside `endDanglingChains`, that removes the glissando of the last element when the question answers true. Use `removeSlide` of the run. `Fragment.capture` calls it after it drops the grace note without a host and unties the clipped ties. A paired grace note is never last at that point, so `removeSlide` changes no lyric.

Do not change `HorizontalSpacingCalculator.glissandoReservationFloorSs`. It judges two columns, not a run.

**The contract.** Add to the Javadoc of `Fragment.capture`, after the paragraph about ties: a copied note keeps its glissando only when the note that it leads to is copied too, so a paste never makes a glissando into the note it lands in front of.

**The report.** Report nothing, on the copy and on the paste. A copy drops a tie and a span without an entry too.

**The unit tests.**

- `FragmentTest`: a table like `tieCases`, on a line of three notes where the first has a slide. With a glissando: the copy of the first two notes keeps it, and the copy of the first note alone does not. With a fall, the copy of the first note alone keeps it. For every row, the slide of the source note is unchanged. Add a row for a paired grace note copied with its host, which keeps its glissando. Name the glissando in the class Javadoc, beside the tie.
- `StaffElementRunTest`: the new question, for a note with a glissando in front of each element type. It answers false only for a pitched note. Take the types from `ElementType.values()`, so that a new type reaches the test. It answers true at the end of the run, and false for a note with a fall, for a note with no slide, and for an index outside the run.

The cases of `LineTest`, `ElementSubstitutionTest` and `GlissandoLoadPassTest` stay as they are.

No new e2e test is necessary.

**Result:** Copying or cutting a note with a glissando used to keep the glissando even when the note it slid to was left out, so pasting it in front of any note made a glissando into that note, and pasting it before a rest, a bar or at a line's end left an invisible glissando. Now a copied note keeps its glissando only when the note it leads to is copied too (a fall always stays), and the source line is untouched. One question, `StaffElementRun.hasGlissandoWithoutSecondNote`, now serves the load pass, the line's insert and replace repairs, and the copy; `DetachedRun.removeGlissandoOutOfEnd` applies it to the copied clones. `Line.settleGlissandoInto` is split into `settleGlissandoOutOf` (insertions and replacements) and `removeGlissandoInto` (deletion). Tests added in `FragmentTest` and `StaffElementRunTest`. Nothing was compiled or run; the final check does that.

## ✅ Final check

**Agent:** opus, medium

Run the whole unit suite with `./scripts/test.sh unit`, because the fixes affect more than 20 unit test targets. It needs no permission. When a class fails, this list shows the fix to read:

- `EditSessionTest`, `DeliveredEditTest`, `EditRefusalTest`, `MetronomeMarksTest`, `ProvisionalInsertionTest`, `ChangeReportDeliveryTest` and `UndoHistoryTest`: fixes 3, 15, 17, 18, 19, 21 and 22
- `SongAccidentalWalkTest`, `ChainEditTest`, `AccidentalChainTest`, `InheritanceChainTest`, `InheritedKeyPropagationTest`, `KeyInheritanceLoadTest`, `KeyEditTest`, `KeyChangeStrandingTest`, `LineTest`, `LyricRunTest`, `LyricChainTest`, `LineSpansTest`, `TupletTest` and `SongLoadTest`: fixes 3 and 28
- `SamePitchRuleTest`, `HairpinTest`, `EndingSectionRuleTest`, `TieRuleTest` and `TieReachTest`: fixes 3, 20, 24 and 25
- `FragmentTest`, `PasteSpanReconciliationTest`, `RangeQueriesTest`, `MusicEditOperationsTest`, `MovedMarkHeightTest`, `EndingInkRectTest`, `HairpinEndpointsTest`, `EndingBracketGeometryTest`, `SongSettingsControllerTest`, `LegacyLyricsImporterTest`, `MissingLyricCheckTest`, `HeaderRoundTripTest`, `MusicXmlOffsetRoundTripTest` and `MusicXmlSchemaTest`: fixes 7, 26 and 30
- `MidiRepeatTest` and `MidiPlaybackSpeedTest`: fixes 7 and 29
- `VoltaAlignmentFixtureTest`: fixes 7 and 23
- `AttachmentDialogControllerTest`: fixes 3 and 28
- `StaffElementAttachmentsTest`, `AttachmentLoadPassTest`, `MusicXmlAnnotationTest`, `AnnotationPlacementTest` and `TerminalMoveTest`: fix 33, and for `AttachmentLoadPassTest` also fix 3
- `BarAppearanceTest`, `EndingTest`, `HairpinTest`, `StaffElementRunTest` and `EndingBracketGeometryTest`: fix 33, because they take the bar types from the new shared helper
- `StaffElementRunTest`, `ProjectedEditTest`, `StartingMarkTest`, `LineReplacementTest` and `ElementSubstitutionTest`: fix 34
- `StrandedKeyChangeTest` and `StrandedKeyChangeRemovalTest`, which also covers the paste: fix 35. `KeyChangeStrandingTest`, `KeyEditTest` and `FragmentTest` also cover it
- `LineTest`, `ElementSubstitutionTest` and `InsertionSpacingCalculatorTest`: fix 36. `LineDeletionTest`, `LineReplacementTest`, `ProvisionalInsertionTest`, `GracePairLyricsTest` and `HorizontalSpacingCalculatorTest` also cover it. `GlissandoLoadPassTest`, `GraceGlissandoReadTest`, `MusicXmlLyricChainTest` and `LegacyLyricsImporterTest` cover its change to the load
- `FragmentTest` and `StaffElementRunTest`: fix 37. `LineTest`, `LineDeletionTest`, `ElementSubstitutionTest`, `ProvisionalInsertionTest`, `GlissandoLoadPassTest` and `PasteSpanReconciliationTest` also cover it

These e2e methods are necessary. Only the main session runs them, the new ones first:

- New: the two methods of `RepeatJoinClickTest` (fix 34).
- Changed: `MessagesPanelMarksTest.testAHoveredRepeatBarIsNotDrawnInTheLintColor`. It chooses its repeat with the new `ScoreDriver.selectRepeat`, which revision 1 under **E2e:** below adds.
- Affected: every method of `GraceEntryTest`. Each one presses with the grace note or moves its preview over the score. That reaches `GraceModeManager.mousePressed` (fixes 4 and 5) or `PreviewElementManager.trackMouse` and the preview overlay (fix 4). The ones that place a grace note also reach the provisional landing (fix 1).
- Affected: `GraceNoteSamePitchHostTest.testABareHostOnTheGraceNotesPitchIsRefusedWithTheSamePitchErrorAndLeavesNoStep`. It places a grace note and a refused host (fixes 1, 4 and 5).
- Affected: `LaterClicksOfAGestureTest.testATripleClickEntersOneNoteAsOneUndoStep`. Its click inserts a note (fixes 1, 2 and 34).
- Affected: `LaterClicksOfAGestureTest.testADoubleClickWithTheGraceNoteEntersOneGraceNoteThatWaitsForItsHost`. It places a grace note (fixes 1, 4 and 5).
- Affected: `AttachmentNotHeldReportTest.testANoteThatBecomesABarlineLosesItsMarksAndOneUndoRestoresThem`. Its click replaces a note with a barline, the path that fixes 2, 34 and 36 change.
- Affected: `PreviewAfterSongChangeTest.testAfterAnInsertionInAGapThePreviewStaysInThatGap`, `testAfterAnAppendThePreviewIsOverTheNewNote`, `testANoteThatPushesTheStaffDownTakesThePreviewOffTheStaff` and `testANoteThatRaisesTheTopOfALowerLineLeavesThePreviewOnIt`. Each inserts a note by a click (fixes 1, 2 and 34) and reads the preview, which `trackMouse` places (fix 4).
- Affected: `PreviewAfterSongChangeTest.testAnUndoPlacesThePreviewAgain`. `trackMouse` places the preview again after the undo (fix 4).
- Affected: every method of `KeyMoveStrandsKeyChangeTest`. Each one makes an edit that removes a restating key change with its barline, by the range that fix 35 changes.

**Result:** `./scripts/compile.sh --test` built both trees, the e2e tests included, with no error. `./scripts/test.sh unit` then ran the whole unit suite once: 3438 tests passed, none failed and none was skipped. The result files show that every unit test class named above ran. Nothing needed a correction, so no code changed. The whole-song comparison of fix 18 found no part of a song that an undo, a redo or a refused edit leaves wrong, in the cases that its tests hold. The e2e tests were only compiled in this check; their runs are below.

**E2e:**

- **Run 1**, the two methods of `RepeatJoinClickTest`: `testAnOpeningRepeatClickedOnTheNoteAfterAClosingRepeatLeavesOneSignAndOneUndoRestoresTheNote` failed before its first click on the score. `testTheFallKeyAfterAJoinInASpaceLeavesTheNextNoteAsItWas` was skipped, so it has no run yet.
- **Cause**, in the test: it chose the opening repeat with `ScoreDriver.selectBarline`, which looks only in the popup of the barline button. The three repeats have toolbar buttons of their own, so the driver found no action for the repeat. The app did nothing wrong. The second method had the same error.
- **Revision 1 of 2** for the method that failed: the driver has a new `ScoreDriver.selectRepeat`, which clicks the toolbar button of a repeat, and both methods use it. `MessagesPanelMarksTest` chose a repeat through `selectDuration`, and now uses `selectRepeat` too. The method that was skipped has no failed run, so its count is 0.
- **The later steps**, read in the code and not run: the repeat buttons are enabled in edit mode; the click on the note is over the note; the click in the space lands 4 pixels after the closing repeat, and the space there is at least 8 pixels wide at 100% zoom; the preview does not catch the click; and the fall key reaches the command for the last placed element, which refuses a repeat.
- **Run 2**: both methods of `RepeatJoinClickTest` and `MessagesPanelMarksTest.testAHoveredRepeatBarIsNotDrawnInTheLintColor` passed.
- **Run 3**: `AttachmentNotHeldReportTest.testANoteThatBecomesABarlineLosesItsMarksAndOneUndoRestoresThem` failed at its first click, "No toolbar button found for action Single Barline". The 23 other methods were skipped.
- **Cause**, in the helper `AppDriver.clickBarlineButton`: it clicked the barline button, which opens a popup, and then looked for the single barline in that popup once, without a wait. The popup was not there. The list of components in the failure shows the barline button not pressed and no popup window. The code and the failure do not show why: the click can have arrived late, because the test had just opened the app, or the app was not in front and did not take the click. `selectRepeat` is not the cause: `selectBarline` and `clickBarlineButton` were the same as before this check. The button always shows the same icon and opens the same popup, so no earlier test and no preference can change it.
- **Revision 1 of 2** for this method: `clickBarlineButton` now brings the app to the front when it is not there, and waits up to 5 seconds until the popup shows the button. If the popup does not open, the failure says whether the app was in front and took clicks, so a second failure shows which of the two causes it was.
- **The later steps**, read in the code and not run: the note is the second one, so no question about the starting tempo opens; the fermata and the tempo change are each reported before the barline takes the place of the note; and one undo restores the line.
- **Necessary after this revision**: the method that failed, and `PreviewAfterSongChangeTest.testAfterAnInsertionInAGapThePreviewStaysInThatGap`, the only other method that chooses a barline. Both are in the list above. No method that passed uses the changed helper.
- **Run 4**: all 24 affected methods passed, these two included. Every e2e method in the list above has now passed.
