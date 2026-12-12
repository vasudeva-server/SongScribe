# Check findings to fix — design pass 11, tempo and beat

Fix every item on branch `design-pass-11`. The user decided items 1 to 10, 12 and 41 one by one. The user read no separate question on the other items, so if one needs a choice that this document does not make, ask.

This file is not in git yet, and `/check` overwrites it. Do not run `/check` before the items are done.

Paths are relative to the repository root. `dom/`, `io/`, `ui/`, `midi/`, `layout/` and `prefs/` stand for the packages under `src/main/java/songscribe/`. Line numbers are those of commit `d9ae6837`.

## Terms

- A **mark** is a tempo change or a beat change (`MetronomeAttachment`) on an element.
- The **speed** is quarter notes per minute (`QuarterNotesPerMinute`). A song keeps it in 12 to 960.
- An **edit** is a modification bracket (`Song.withModification`). The song **refuses** an edit that leaves the speed out of range: it reverses the edit, and `ScoreViewController.editWasRefused` shows an alert.
- A mark is **redundant** as `TempoMap.redundantMarks` defines it. The song removes a redundant mark and reports it in the Messages panel.

## Rules for this work

- Read first: `.claude/rules/ide.md`, `.claude/rules/java.md`, `~/.claude/guides/design.md`, `guides/conventions/contracts.md`, `guides/subsystems/song-tempo.md`, `guides/subsystems/undo.md`, `guides/subsystems/change-report.md`. Before a string, read `guides/conventions/strings.md`. Before an alert, read `guides/conventions/option-dialogs.md`. Before a dialog controller, read `guides/conventions/dialogs.md`. Before a test, read `guides/conventions/testing-common.md` and `testing-unit.md`, and `testing-e2e.md` for an end-to-end test.
- Make all the production changes, then compile and test once. `./scripts/test.sh <classes>` names only the unit classes that cover the changes.
- Ask the user before you run any end-to-end class.
- Show the user the text of each new or changed string before you finish.
- Do not commit unless the user asks.

## Order of work

1. Item 5 (exact speed), because items 2 and 8 compute with it.
2. Item 8 (one closing step), with items 3 and 4.
3. Item 6 (refused edits), because item 2 reads the answer of an edit.
4. Items 1 and 2.
5. Items 7, 9, 10 and 11.
6. The contract, cleanup and test items.

## Bugs and behavior

### 1. A barline holds only an annotation

**Now:** `StaffElement.convertedFrom` (`dom/StaffElement.java:101`) copies every attachment onto the new element. A click that replaces a note with a barline so leaves the note's tempo change, beat change, fermata and dynamic on the barline. The score draws a mark there and playback obeys it. `MeasureBuilder` (`io/musicxml/MeasureBuilder.java:194-228`) writes only a barline's annotation, so the save loses the rest. A lost mark can take a later beat change out of range, and SongScribe then rejects its own file as damaged.

**Decided:** a barline or repeat can hold an annotation and nothing else. When a conversion or a load takes another attachment from a barline, report it in the Messages panel.

**Do:**

- State the rule once on `ElementType`, as a query that takes an `AttachmentKind`. It replaces `canCarryAnnotation`, which already answers it for annotations:
  - a barline or repeat holds an annotation only;
  - a breath mark and a key change hold nothing;
  - a note, a rest and a grace note hold each kind, as now.
- `applyConversionFrom` copies only what the new type can hold. `SelectionCoordinator.selectionCanCarryAnnotation` asks the new query. The menus need no other change: the tempo and beat commands already need a selected note or rest, and the fermata and dynamic commands a note.
- Report each attachment that a conversion drops, inside the bracket of the edit. `convertedFrom` has no song, so the code that lands the element reports. Its callers are:
  - `PreviewElementInserter.replacementFor`, which runs before the bracket opens; `modifyExistingElement` lands the result;
  - `TerminalMaintainer.terminalElementReplacing`, which an edit and a load both reach;
  - `EditModeManager.elementWasModified`, the merge of two repeats, which has nothing to drop once no barline holds a mark;
  - `ElementTypeAction.createReplacement`, which converts between notes, between rests and between barlines only.
- Add a load stage that takes those attachments from each barline and reports them. Only old `.mssw` files can hold one, because the MusicXML reader gives marks, fermatas and dynamics to notes and rests only. Run it before the repairs that remove elements.
- Report through `RecordedChange` and `ChangeHeading`. `TEMPO_CHANGES_REMOVED` and `BEAT_CHANGES_REMOVED` exist; a fermata and a dynamic need new headings. The reason is a new string: a barline cannot hold it.
- Correct `plans/design-pass-11/record.md`: decision 3 must say that a barline holds no mark, and the open item on `StaffElement.applyConversionFrom` goes.
- Tests: delete `e2e/RepeatMergeKeepsTempoChangeTest`. Add a conversion test over every attachment kind, with the cases from `dom/AttachmentCase`. Add a load test. In `dom/EditRefusalTest`, replace the case `slowSongWithATempoChangeOnABarline`, whose song can no longer exist.

### 2. The song's first element holds no mark

**Now:** the commands refuse a mark on the first element (`SelectionCoordinator.canChangeTempo`, `canChangeBeat`). A load does not, and an edit that removes the first element can leave a marked element first.

**Decided, on a load:** remove the mark from the song's first element (`Song.firstElement`) and report it. The song tempo does not change.

**Decided, on an edit that would leave a marked element first:** ask the user before the edit:

> This edit will effectively change the song’s starting tempo. Should I remove the tempo change or update the song’s tempo?

For a beat change, the text says "beat change" in place of "tempo change". The buttons are Cancel, Update and Remove.

- **Cancel** makes no change: the song, the selection and the clipboard stay as they were.
- **Remove** makes the edit and removes the mark.
- **Update** makes the edit, sets the song's tempo and removes the mark.
  - For a tempo change, its `Tempo` becomes the song's tempo, with its description.
  - For a beat change, the song takes the new beat and the resulting speed as beats per minute, rounded to the nearest whole number. The song tempo keeps its `TempoMarking`, so its description stays. Below `BeatsPerMinute.MIN` or above `BeatsPerMinute.MAX`, it takes that limit.
- The edit and the answer are one undo step. The range check of item 8 judges the result, so an Update whose rounding takes a later beat change out of range is refused.

**Do:**

- Work out the new first element before the bracket opens, show the prompt, then make the edit and apply the answer in one bracket. `ScoreViewController.deletionStranding` and its `sweep` are the pattern. The prediction must skip the barlines that `SongStartRule` removes after a deletion (`StaffElementRun.leadingBars`).
- An edit rule can also leave a marked element first: `SamePitchRule` deletes a first grace note that has the pitch of its host. No command predicts that. The closing step of item 8 then removes the mark and reports it, as on a load.
- Cover each route that can leave a marked element first: delete, cut and delete line (`ScoreViewController.handleDelete`, `handleCut`), a paste over a selection (`handlePaste`) and a paste at an insertion point (`PasteModeManager.insertionPointChosen`).
- Show the prompt with `OptionDialogs.showChoiceDialog`. It answers `CLOSED_OPTION` when the user closes it or a test suppresses it; treat that as Cancel.
- In `guides/subsystems/song-tempo.md`, replace the first rule, which says to add no first-element guard to the model. The commands stay unavailable on the first element.
- Tests: one load test, and one for the grace note that `SamePitchRule` deletes. Unit tests for Update: a tempo change, a beat change with a whole result, one that rounds (quarter note = 100 and "dotted quarter = quarter" gives 67), and one past each limit. One new end-to-end class for the prompt: each button once, and one undo after Update.

### 3. Correct the repeat condition in `TempoMap.redundantMarks`

The second bullet of the Javadoc says that no note or rest comes before the repeated section. State the opposite: a note or rest comes before the section, because the song's own tempo mark stands at a section that starts the song. The code (`repeatRestatementSites`) and the test are right and do not change.

### 4. The load checks the speed too early

**Now:** `SongLoader.java:86` and `SongMapper.java:72` call `DocumentValidation.requireSpeedsInRange` before `PlacedLoad.repair` runs. A repair can delete an element that holds a mark, so a song can pass the check and then open out of range. It then refuses almost every edit. A file can also be rejected for a mark that a repair would remove.

**Do:** delete both calls and `requireSpeedsInRange`. The closing step of item 8 judges the load. Refuse the file there with a checked exception that the pipeline throws, as `StrandedKeyChangeException` is thrown, and give the user the same damaged-file result as now. The removal of the first element's mark (item 2) changes the speeds after it, so it can also cause this refusal. That follows from the two rules. Test: a load whose repair removes the mark that kept a later beat change in range is refused. Items 1 and 2 remove marks from barlines and from the first element, so build the case from one of those.

## Approved design changes

### 5. Store the speed as an exact fraction

**Now:** `QuarterNotesPerMinute` holds a `double`. `BeatChange.applyTo` can divide by three, so equal speeds can differ by a tiny amount. The type has a private tolerance, and its Javadoc warns against `equals`.

**Do:**

- Hold a reduced numerator and denominator. Use `BigInteger`, because a chain of beat changes has no limit on its length. `equals` then means the same speed.
- Delete `ROUNDING_TOLERANCE` and `isSameSpeedAs`, and make `isInRange` an exact comparison.
- Convert to a decimal only in `MidiEventFactory.addTempoEvent` and `DirectionBuilder.setSoundTempo`. The MusicXML writer writes at most 6 decimal places, in a named constant, with no trailing zeros.
- Update `TempoMap` (`speedChangesAt`, `changesTempo`, `isSameTempoAs`), `SCALE_TEMPO` in `PreferencesDialog`, and each Javadoc that says "as `isSameSpeedAs` compares speeds": `TempoMap` (two places) and `RedundantMarks`.
- Tests: in `QuarterNotesPerMinuteTest`, delete the chain test and the same-speed test, and reduce the range cases to the two ends and one value outside each. Update `BeatChangeTest` and `MidiSequences`. Add one case for the text that the MusicXML writer gives a speed with no exact decimal.

### 6. Split the edit methods

**Now:** `Song.withModification` answers `EditOutcome`, but an inner bracket always answers `ACCEPTED`, even if the outer one is refused. `Song.withModificationResult` answers `null` for a refused edit, which two callers confuse with "nothing changed".

**Do:**

- `Song.withModification` (both forms) returns nothing. It opens a bracket or joins the open one.
- A new `Song.edit` opens the outermost bracket and answers `EditOutcome`. A second form runs a body that gives a value and answers a sealed result: the value, or refused. It replaces both forms of `withModificationResult`. A `null` label keeps the pending undo name.
- Both throw if a bracket is open. State that precondition in their Javadoc.
- `LoadSession` answers accepted, and loses its two `@Nullable` returns.
- Move these callers to the new methods. No enclosing bracket was found for any of them, but not every bracket body was read. For each one, look up its callers, the tests included, and confirm that none runs inside a bracket:
  - `ScoreViewController.editSelection`, `handleDelete`, `deleteSelectedTarget` and `deleteAttachment`;
  - `MusicEditOperations.toggleTieInRange`;
  - `PasteModeManager.insertionPointChosen`, where the `case null` goes;
  - `AttachmentDialogController.modifyTarget`, the three edits of `KeyChangeDialogController`, `SongTempoController.commit` and `DocumentDialogController.withModification`.
- `DialogController.commit` and `DialogOps` answer whether the dialog can close. A controller that edits the song derives that from the song's answer. `FontDialogController` and `OtherValueController` edit no song, and answer that it can close.
- In `ScoreViewController.deleteSelectedTarget`, the arm for a slide answers "accepted" when the element has no slide, which cannot occur. Throw there, as `guides/conventions/null-handling.md` states.
- Read each remaining call of `Song.withModification` in `ui/` (24 were counted for the form with no label). Where its body changes something outside the song directly, such as the selection, the clipboard or the preview note, send that change through `Song.whenAccepted`. Start with `GraceModeManager.enterGraceNotePaired` and `SelectionActionApplier.apply`, which ignore the answer and continue.
- Test: in `EditRefusalTest`, move the uses of `withModificationResult` to the new form. The nested case keeps the inner `withModification`.

No structure is known that forces a bracket body to use `Song.whenAccepted`. Do not add a helper for it.

### 7. Pass one tempo map along with each tuplet site

`TupletValidator.measure` builds a `TempoMap` of the whole song for each tuplet, although `sitesFrom` already built one. Give `Tuplet.Site` (`dom/Tuplet.java:64`) the `TempoMap` in place of `beat`. `measure` reads the beat and the beat changes from it, `sitesFrom` gives its one map to each site, and `SpanMeasure` no longer takes the beat separately. Correct the Javadocs of `Site` and `TupletValidator`.

### 8. One closing step for marks and speed

**Now:** `RedundantMarkRule` builds a `TempoMap` and removes the redundant marks, then `EditSession.endModification` builds a second one and checks the range. The load has the two steps in two places, in the wrong order (item 4). `TempoMap.redundantMarks` gives only locations, so `RedundantMarks.removeAll` looks each mark up again and ends the program if it finds none.

**Do:**

- Make one step in `dom` that builds one `TempoMap`, removes and reports the redundant marks, and answers whether a speed is out of range. One map is enough, because the class Javadoc of `TempoMap` promises the same beat and speed at every element after the removal.
- `EditSession.endModification` runs it after `ModificationRules`, and refuses the edit. `PlacedLoad.repair` runs it after every stage that removes an element, and the load refuses the file.
- The step first removes and reports a mark on the song's first element (item 2), on an edit and on a load. That removal changes speeds, so it comes before the map is built.
- The alert of a refused edit still has one cause, the speed range, so `EditWasRefusedNotification` needs no reason.
- `redundantMarks` answers each mark with its location. The second lookup and `RuntimeError.exit` go. `MetronomeDialogController.validate` reads only the locations.
- Delete `RedundantMarkRule` and remove it from `ModificationRules`. The definition of a redundant mark stays in `TempoMap`.
- Rename `RedundantMarkRuleTest` after the new step; its cases stay. Update the member list in `guides/subsystems/song-tempo.md`, and decision 4 in `plans/design-pass-11/record.md`.

Do not move the search for redundant marks out of the map build. Its costly part runs only when a tempo change repeats the tempo before it, and a later search would read a song that can be different.

### 9. Report a hidden tempo that the load shows

**Now:** a file can hide the metronome and give no description. `MetronomePrint.marking` then shows the metronome and writes a warning to the `Logger` it is given. Only old files hold this.

**Do:** the conversion answers the marking and whether it repaired the pair, and takes no logger. Both readers (`TempoIO.finishTempo`, `MeasureMapper.buildTempo`) report the repair in the Messages panel, through `ReaderChanges` or `Song.report` as each reader does for its other changes. The entry needs a new heading and a new reason. The song's own tempo stands on the first line, so its entry names that line. In `MetronomePrintTest`, assert the answer in place of the mock logger and the call count.

### 10. Change the inputs of the playback builder

In `midi/LineTrackBuilder.java`, delete the three `addToTrack` overloads that no code calls: the one with four parameters, the one with six that takes a start and an end element, and the one with seven that ends in a `SlideMidiHelper`. In the three that stay, take the line number from `line.index()`, pass the start and end element as one `ElementRange`, and put the other playback inputs in one record. Its one caller class is `MidiSequenceBuilder`.

### 11. A refused edit cannot reverse a font change

`EditSession.NO_FONTS` throws if a refused edit holds a `FontChange`, because the song does not hold the fonts. Item 4 closes the only known route to this. State in the Javadoc of `Song.withModification` and `Song.edit` that one edit does not change both a document font and a speed. In the last rule of `guides/subsystems/undo.md`, say the same in place of the claim that fonts are safe.

## Contracts and names

12. **Two promises about playback are confirmed.** After a repeat, each note plays at the speed written at its own place. Playback ends where the written length of the last note or rest ends. The Javadoc of `MidiSequenceBuilder` and the code are right. In `plans/design-pass-11/record.md`, mark both as confirmed.
13. **`MetronomeDialogController`:** state the order of refusals: out of range, then redundant, then makes another mark redundant.
14. **`Song.whenAccepted`:** state that the steps also run when the body of the edit throws, because the partial changes stay in the song.
15. **`MidiEventFactory.addTempoEvent`:** state that the event holds the length of one quarter note at the scaled speed, to the nearest microsecond.
16. **One copy of each promise.** "Each redundant mark is removed and reported" stays only on the method of item 8 that does it. The rule on changes outside the song stays in the Javadoc of `Song.whenAccepted`; in `guides/subsystems/undo.md`, keep only which kinds of state need it.
17. **Clauses to delete or rewrite:**
    - `MetronomeDialogController`: the clause that names `TempoMap.withMark`, and the `@return` of `markOf`.
    - `EditWasRefusedNotification`: "has not yet run on". Say that the code that made the edit is still running, so a handler must not show a modal dialog at once.
    - `HitPriority.SONG_TEMPO`: say why it has the same rank as `ATTRIBUTION`.
    - `InputUtils.addIntegerFilter`: state that the component's document is an `AbstractDocument`.
    - `PlacedLoad.repair`: make the reasons for the order a list.
18. **Renames:** `TempoMap.isBarrier` to `beatChangesAt`; `PrefsKey.TEMPO_CHANGE_PERCENT` to `PLAYBACK_TEMPO`, with the stored text `tempoChangePercent` unchanged so that users keep their setting; `PlaybackController.setTempo` to `setPlaybackTempo`; `PlaybackSettings.tempo` to `playbackTempo`.
19. **`Song.withModification` and `Song.edit`:** state that a refused edit gives back the same element objects. The selection finds a selected mark by its element, so it depends on this.

## Cleanup

20. Delete `TempoMap.quarterNotesPerMinuteBefore`, its sentence in the class Javadoc and its three uses in `TempoMapTest`. Delete `DecorationLayouts.getDecorationLayouts`. Neither has a production caller.
21. `NumericSpinner` throws if its `NumericRange` accepts a blank value, and neither caller (`TempoSection`, `SizePane`) passes one. Put the minimum and the maximum in their own record, which `NumericRange` holds beside its `Blank`. The spinner takes that record, and the check goes. Do not pass the two limits as separate `int`s beside the initial value.
22. In `SystemStacker.stackMetronomeAttachment`, the `switch` that gives the content also assigns `marginSs`. Give each its own `switch`.
23. In `PreferencesDialog.PlayTab`, replace `VALID_DURATION_STOPS` and `DURATION_LABELS` with an enum that implements `SliderStep`, as `PlaybackTempo` does. `PlaybackSettings` then holds that enum in place of an `int` percentage, and a test that uses another percentage takes one of the five steps. Each stored percentage (32, 49, 66, 83, 100) must still read back, as `PlaybackTempo.storedValue` does it.
24. Name the numbers 6 and 128 in `SizePane.FONT_SIZE_RANGE`, and 120 in `Tempo.DEFAULT`.
25. Correct out-of-date text: "inert" in `SongTempoMarkRenderer`; "the Music tab" in `SongSettingsTitleTab.java:122`; `SongTempoMark` in `CLAUDE.md:60`; `TempoResolver` and `SongTempoMark` in row 11 of `plans/design-pass-register.md`.
26. Wrap the long lines in `TupletValidator.sitesFrom`, and in the Javadocs of `SongSettingsDialog` and `PasteModeManager.insertionPointChosen`. Remove the double blank line in the imports of `SongTempoMarkRenderer`.

## Tests

27. `MidiEventFactoryTest`: delete the check that the event holds three bytes, which cannot fail, and correct the test's name.
28. `TempoMapTest`, `RedundantMarkRuleTest`, `AttachmentDialogControllerTest`: take the song's speed, and the values computed from it, from `Tempo.DEFAULT`, as `SongLoadTest` does.
29. `SongLoadTest`: add one case to the order table. A repair removes an element whose mark made a later mark necessary, and the later mark is then removed and reported.
30. `RedundantMarkRuleTest`: add one edit that makes two marks redundant, on two lines. Assert both reports in song order.
31. `TempoMapTest`: add a repeated section where only the beat differs at the closing repeat, and a closing repeat with no opening repeat.
32. `EditRefusalTest`: several `whenAccepted` steps run in the order of the calls, and a step with no open edit runs at once.
33. `AttachmentDialogControllerTest`: add a beat change that is out of range, and a mark with two faults that shows the order of item 13.
34. `MidiPlaybackSpeedTest`: add a song that ends in a rest.
35. `TempoMapTest.testABeatChangeThatRestatesTheSpeedChangesNothingWhateverTheSpeed`: the beat varies, not the speed. Rename it.
36. `NumericSpinnerRangeTest`: run the full walk for one dialog only. Keep the Enter check for all three.
37. `MidiPlaybackSpeedTest.testThePlaybackTempoScalesTheSpeed`: use one playback tempo other than 100%, because `MidiEventFactoryTest` covers each one.
38. `PreferencesDialogTest`: take the expected slider labels from `PlaybackTempo`.
39. `TempoIOTest`, `MusicXmlTempoReadTest`: in the hidden-tempo tests, drop the check of the marking, which `MetronomePrintTest` owns. Keep the check of the beat and the number.
40. Small corrections:
    - `AttachmentDialogControllerTest`: `BPM` and `SLOWER_BPM` are both 100; keep one. Use the helpers of `TempoSongs`, made public, in place of the local copies.
    - `RedundantMarkRuleTest`: `SLOWEST_BPM` is not the slowest; rename it.
    - `MidiSequences.noteSpeeds`: fail when a note comes before a tempo event, in place of the value -1.
41. Add one end-to-end test of a refused paste: one alert shows, and the selection and the paste mode stay as they were. The song needs a beat change that the paste takes out of range. `SpeedRangeTest` has the fixtures.

## After the fixes

- Run the unit classes that the changes cover.
- Work out the end-to-end classes from the references of what changed, and ask the user before you run them. Expect at least:
  - tempo and beat: `SpeedRangeTest`, `SongTempoDialogTest`, `RedundantTempoChangeTest`, `MetronomeCommandsTest` and the new class of item 2;
  - dialogs (item 6): `AttachmentDialogCommitTest`, `SongSettingsDialogTest`, `KeyChangeDialogTest`, `NumericSpinnerRangeTest`, `PreferencesDialogTest`;
  - delete (item 6): `DecorationDeleteUndoTest`, `KeyMoveStrandsKeyChangeTest`;
  - tuplets (item 7): `UnchangedCommitKeepsTupletsTest`;
  - playback (item 10): `CommandsAfterPlaybackTest`.
- `plans/design-pass-11/record.md` already holds two related findings for other passes: the untyped values of `MetadataChange` (row 13) and `TempoSectionTest` (row 23). Leave them there.
- In the same file, the two `→ Step 8` items go: item 5 settles the rounding of `<sound tempo>`, and item 24 names the numbers of `SizePane`.
