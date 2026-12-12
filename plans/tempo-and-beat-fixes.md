# Tempo and beat fixes

Work on branch `design-pass-11`. Paths such as `dom/`, `io/`, `midi/`, `layout/`, `prefs/`, `hit/` and `ui/` are packages under `src/main/java/songscribe/`. Find code by symbol name, because line numbers move between phases.

Rules for every phase:

- First read `.claude/rules/ide.md`, `.claude/rules/java.md`, `.claude/rules/development.md`, `~/.claude/guides/design.md`, `guides/conventions/contracts.md`, `guides/conventions/comments.md`, and the guides that the phase names.
- Do not compile and do not run tests before phase 9. The tree does not compile between phases.
- Do not commit.
- If a task needs a choice that this plan does not make, stop and ask the user.
- Do not run `/check`.

Terms:

- A **mark** is a tempo change or a beat change (`MetronomeAttachment`) on an element.
- The **speed** is quarter notes per minute (`QuarterNotesPerMinute`). A song keeps it in 12 to 960.
- An **edit** is the outermost modification bracket of a song. The song **refuses** an edit that leaves the speed out of range: it reverses the edit, and `ScoreViewController.editWasRefused` shows an alert.
- A mark is **redundant** as `TempoMap.redundantMarks` defines it.

## Status Dashboard

| Phase | Description | Status | Sub-plan |
|-------|-------------|--------|----------|
| 1 | [Exact speed and the closing step](#-phase-1-exact-speed-and-the-closing-step) | ✅ Complete | — |
| 2 | [Edit methods of the song](#-phase-2-edit-methods-of-the-song) | ✅ Complete | — |
| 3 | [Move the callers to the edit methods](#-phase-3-move-the-callers-to-the-edit-methods) | ✅ Complete | — |
| 4 | [What an element type can hold](#-phase-4-what-an-element-type-can-hold) | ✅ Complete | — |
| 5 | [Ask before a marked element becomes first](#-phase-5-ask-before-a-marked-element-becomes-first) | ✅ Complete | — |
| 6 | [Hidden tempo, tuplet sites, playback inputs, cleanup](#-phase-6-hidden-tempo-tuplet-sites-playback-inputs-cleanup) | ✅ Complete | — |
| 7 | [Contract text and project documents](#-phase-7-contract-text-and-project-documents) | ✅ Complete | — |
| 8 | [Unit tests](#-phase-8-unit-tests) | ✅ Complete | — |
| 9 | [Compile and unit test gate](#-phase-9-compile-and-unit-test-gate) | ✅ Complete | — |
| 10 | [End-to-end tests](#-phase-10-end-to-end-tests) | ✅ Complete | — |
| 11 | [User verification](#-phase-11-user-verification) | ✅ Complete | — |

## ✅ Phase 1: Exact speed and the closing step

**Status:** Complete  <br>
**Recommended model/effort:** Opus, medium — new types, contracts and the order of load and edit checks

### Tasks

1. Read `guides/subsystems/song-tempo.md`, `guides/subsystems/undo.md`, `guides/subsystems/change-report.md`, `guides/conventions/strings.md`.
2. Change `dom/QuarterNotesPerMinute` to a record of a numerator and a denominator, both `BigInteger` and positive, which the compact constructor reduces by their greatest common divisor. `BigInteger` is necessary because a chain of beat changes has no limit on its length. `equals` then means the same speed.
   - Delete `ROUNDING_TOLERANCE` and `isSameSpeedAs`. Make the type `Comparable`, and make `isInRange` an exact comparison with `MIN` and `MAX`.
   - `of(BeatsPerMinute, BeatUnit)` stays. Add a method that scales a speed by a ratio of two `int`s, and use it in `BeatChange.applyTo`.
   - Add a method that gives the speed in whole beats of a `BeatUnit` per minute, as a `BeatsPerMinute`. It rounds to the nearest whole number, a half up, and then limits the result to `BeatsPerMinute.MIN` and `BeatsPerMinute.MAX`. Write its full contract first.
3. Convert a speed to a decimal in two places only:
   - `MidiEventFactory.addTempoEvent` computes the microseconds of one quarter note from the numerator and the denominator and rounds once, to the nearest microsecond.
   - `DirectionBuilder.setSoundTempo` (`io/musicxml/`) writes at most 6 decimal places, in a named constant, with no trailing zeros.
4. Change `SCALE_TEMPO` in `ui/dialog/PreferencesDialog.java` to `QuarterNotesPerMinute.of(new BeatsPerMinute(…), BeatUnit.CROTCHET)`.
5. In `dom/TempoMap`:
   - Compare speeds with `equals` in `speedChangesAt`, `changesTempo` and `isSameTempoAs`. Correct the two Javadocs that name `isSameSpeedAs`.
   - Rename `isBarrier` to `beatChangesAt`, and the `InForce` component with it.
   - Delete `quarterNotesPerMinuteBefore` and its sentence in the class Javadoc.
   - `redundantMarks` answers a list of records, each with the `ElementLocation` and the `MetronomeAttachment`. The definition of a redundant mark stays here. Do not move the search out of the map build: its costly part runs only when a tempo change repeats the tempo before it, and a later search would read a song that can be different.
   - In the Javadoc of `redundantMarks`, the second bullet must say that a note or rest comes before the repeated section. The reason it gives is that the song's own tempo mark stands at a section that starts the song. The code is right and does not change.
6. Replace `dom/RedundantMarks` with one closing step, `MetronomeMarks.settle(Song)`. Delete `RedundantMarkRule` and remove it from `ModificationRules`. The step does this, in this order:
   1. It removes the mark from `Song.firstElement`, if that element has one, and reports it. The song's tempo does not change. This removal comes before the map is built, because it changes speeds.
   2. It builds one `TempoMap`.
   3. It removes and reports each mark that the map answers as redundant. It uses the location and the mark from the map, so there is no second lookup and no `RuntimeError.exit`.
   4. It answers `TempoMap.firstOutOfRange`, which is `null` when every speed is in range. One map is enough, because the class Javadoc of `TempoMap` promises the same beat and speed at every element after the removal.
   Its Javadoc holds the only copy of the promise that each redundant mark is removed and reported.
7. In `dom/RecordedChange`, let one factory record the removal of a mark from a `Line`, with the heading by the mark's type (`TEMPO_CHANGES_REMOVED`, `BEAT_CHANGES_REMOVED`) and the reason as a parameter. Add this string for the first element:
   - `report.reason.mark.first.element = It stood on the first element of the song, where the song’s own tempo applies.`
8. `EditSession.endModification` calls the step after `ModificationRules.apply`, under the same conditions as the rules, and refuses the edit when the answer is not `null`. `EditWasRefusedNotification` gets no reason, because the speed range stays the one cause.
9. Refuse a load in the same way:
   - Delete `DocumentValidation.requireSpeedsInRange` and its two calls, in `io/SongLoader` and `io/musicxml/SongMapper`. They run before the repairs, so they judge marks that a repair removes.
   - `PlacedLoad.repair` calls the step after every stage that removes an element and before the last accidental stamp. It throws a new checked `SpeedOutOfRangeException` that names the location.
   - Give `SpeedOutOfRangeException` and `StrandedKeyChangeException` one sealed checked superclass in `dom`. `SongLoad.run` and everything above it declare the superclass.
   - Map the superclass to a `SongLoadResult` in one method of `SongLoadResult`, by an exhaustive `switch`: a stranded key change gives `StrandedKeyChange`, and a speed out of range gives `ParseError`, which the user sees as a damaged file. `SongLoader.load` and `SongFileLoader.loadMusicXml` both call it. Log the location at error level, as `DocumentValidation.corrupt` does.
   - Make the reasons for the order in the Javadoc of `PlacedLoad.repair` a list, and correct it for the new step.
10. `MetronomeDialogController.validate` reads only the locations from `TempoMap.redundantMarks`.

## ✅ Phase 2: Edit methods of the song

**Status:** Complete  <br>
**Recommended model/effort:** Opus, medium — decides the promise of each edit method

### Tasks

1. Read `guides/subsystems/undo.md`.
2. Change the methods of `dom/Song`, `ModificationSession`, `EditSession` and `LoadSession` to these. Write the Javadocs first.
   - `withModification(Runnable)` and `withModification(String, Runnable)` return nothing. They open a bracket or join the open one.
   - `edit(@Nullable String label, Runnable body)` opens the outermost bracket and answers `EditOutcome`. A `null` label keeps the pending undo name of `UndoController`.
   - `editForResult(@Nullable String label, Supplier<T> body)` does the same and answers a new sealed type in `dom`: the value of the body, or refused. Do not name the type `EditResult`, because `ui` has an `EditResult`. Do not overload `edit` with it, because an expression lambda fits both forms.
   - Both edit methods throw `IllegalStateException` if a bracket is open. Their Javadocs state that precondition.
   - Delete both forms of `withModificationResult`.
   - In `LoadSession`, an edit runs its body and is accepted. Its two `@Nullable` returns go.
3. State these facts in the Javadocs:
   - On `withModification` and `edit`: a refused edit gives back the same element objects. The selection finds a selected mark by its element, so it depends on this.
   - On `withModification` and `edit`: one edit does not change both a document font and a speed. The song does not hold the fonts, so it cannot reverse a font change (`EditSession.NO_FONTS` throws).
   - On `whenAccepted`: the steps also run when the body of the edit throws, because the partial changes stay in the song.
4. In `guides/subsystems/undo.md`:
   - In the last rule, replace the claim that the document fonts are safe with the rule that one edit does not change both a document font and a speed.
   - Keep only which kinds of state need `Song.whenAccepted`. The rule itself stays in its Javadoc.
   - Correct each name that this phase and `dom/MetronomeMarks` changed.

## ✅ Phase 3: Move the callers to the edit methods

**Status:** Complete  <br>
**Recommended model/effort:** Sonnet, medium — the signatures are decided; the work is at call sites

### Tasks

1. Read `guides/conventions/dialogs.md` and `guides/conventions/null-handling.md`. Read the Javadocs of `Song.edit`, `Song.editForResult`, `Song.withModification` and `Song.whenAccepted`.
2. Before you move a caller, look up its own callers, tests included, and confirm that none runs inside a bracket. If one does, stop and report it.
3. Move these to `Song.edit` or `Song.editForResult`:
   - `ScoreViewController` (`ui/component/`): `editSelection`, `handleDelete` (the line branch), `deleteSelectedTarget`, `deleteAttachment`;
   - `MusicEditOperations.toggleTieInRange` (`ui/`);
   - `PasteModeManager.insertionPointChosen` (`ui/edit/`), where the `case null` goes;
   - in `ui/dialog/`: `AttachmentDialogController.modifyTarget`, `SongTempoController.commit`, `DocumentDialogController.withModification`, and the three edits of `KeyChangeDialogController`.
4. Replace `EditOutcome` in `DialogController.commit`, `DialogController.removal`, `DialogOps` and `StandardDialog` with an enum in `ui/dialog/` that says whether the dialog closes or stays open. Give it a conversion from `EditOutcome`. `FontDialogController` and `OtherValueController` edit no song and always answer that the dialog closes.
5. In the slide arm of `ScoreViewController.deleteSelectedTarget`, throw when the element has no slide, as `null-handling.md` states. That state cannot occur.
6. Read the body of each remaining call of `Song.withModification` in `ui/`. Send each change to state outside the song, such as the selection, the clipboard or the preview note, through `Song.whenAccepted`. Two calls need care:
   - `GraceModeManager.enterGraceNotePaired` ends grace mode after the bracket whatever the answer is. Keep that: the reversal of a refused edit also removes the grace note, so grace mode must end.
   - `SelectionActionApplier.apply`: read each `plan.mutation()` that an action builds, because that code runs inside the bracket.
   Do not add a helper for `whenAccepted`.

## ✅ Phase 4: What an element type can hold

**Status:** Complete  <br>
**Recommended model/effort:** Opus, medium — one rule that a conversion, a load and the commands share

### Tasks

1. Read `guides/subsystems/change-report.md` and `guides/conventions/strings.md`.
2. Replace `ElementType.canCarryAnnotation` with `canHold(AttachmentKind<?>)`, with an exhaustive `switch` over `ElementType.Kind`:
   - a note, a rest and a grace note hold each kind;
   - a barline and a repeat hold an annotation only, because the file format has no place for another kind on them;
   - a breath mark and a key change hold nothing.
   `SelectionCoordinator.selectionCanCarryAnnotation` asks it. The menus need no other change.
3. Add one query on `StaffElement` that answers the attachments of the element that a given `ElementType` cannot hold. `StaffElement.applyConversionFrom` copies every attachment except those. Correct the Javadoc of `convertedFrom`.
4. Report each attachment that a conversion drops, inside the bracket of the edit. `PreviewElementInserter.modifyExistingElement` (`ui/component/score/`) is the one place where a conversion can drop one: there a note or rest becomes a barline. Report just before `line.replace`, and not when a repeat is merged instead. The other callers of `convertedFrom` drop nothing:
   - `TerminalMaintainer.terminalElementReplacing` and `EditModeManager.elementWasModified` convert a barline to a barline;
   - `ElementTypeAction.createReplacement` converts between notes, between rests and between barlines.
   Confirm that this is still true before you rely on it.
5. Add a load stage that takes from each element the attachments that its own type cannot hold, and reports each. Run it as the first stage of `PlacedLoad.repair`, before any stage that removes or replaces an element. Only an old `.mssw` file can hold such an attachment. `StaffElementIO` and `SongIO` attach marks, fermatas and dynamics to any element, breath marks included.
6. Add the headings to `ChangeHeading` in alphabetical order, and the strings. The heading follows the attachment type, by an exhaustive `switch` over the sealed `Attachment`:
   - `report.annotations.removed = An annotation was removed`
   - `report.dynamics.removed = A dynamic was removed`
   - `report.fermatas.removed = A fermata was removed`
   - `report.reason.bar.cannot.hold = A barline or repeat cannot hold it.`
   For a breath mark or a key change, the reason is the existing `report.reason.damaged.wrong.element`.

## ✅ Phase 5: Ask before a marked element becomes first

**Status:** Complete  <br>
**Recommended model/effort:** Opus, medium — a prediction over several edit routes, and a paste split in two

### Tasks

1. Read `guides/conventions/option-dialogs.md`, `guides/conventions/strings.md`, `guides/subsystems/clipboard.md` and `guides/subsystems/song-tempo.md`.
2. Add a type in `dom`, `StartingMark`, for a mark that an edit would leave on the song's first element. It holds the element and the mark. Write its contract first.
   - It predicts from a `ProjectedEdit` of one line, or from the deletion of one line, and answers `null` when the new first element has no mark. An emptied line passes the start of the song to the next line that has elements.
   - It skips the barlines that `SongStartRule` removes after a deletion, with the key changes behind them (`StaffElementRun.leadingBars`).
   - It applies the user's answer in the open bracket, after the edit. Both answers remove the mark from its element through `Line.modifyElement` and report nothing. Resolve the element's index at that time, because the edit moves it.
     - **Remove** does nothing more.
     - **Update** also sets the song's tempo. For a tempo change, its `Tempo` becomes the song's tempo, with its description. For a beat change, the song takes the new beat and the resulting speed (`BeatChange.applyTo` of the song's speed) as whole beats per minute, through the method of `QuarterNotesPerMinute` that rounds and limits. The song keeps its `TempoMarking`. At quarter note = 100, "dotted quarter = quarter" gives 67.
3. Add one class in `ui/component/` that shows the prompt with `OptionDialogs.showChoiceDialog`. The buttons are Cancel, Update and Remove, in this order, and Cancel is the default. Treat `CLOSED_OPTION` as Cancel. Strings:
   - `confirm.title.starting.tempo = Starting Tempo`
   - `confirm.starting.tempo = This edit will effectively change the song’s starting tempo. Should I remove the {0} change or update the song’s tempo?`
   - `confirm.starting.tempo.beat = beat` and `confirm.starting.tempo.tempo = tempo`, for the placeholder
   - `button.update = Update`; use the existing `button.cancel` and `label.button.remove`.
4. Split `ScoreViewController.tryInsertFragment` into two parts. The first part runs before any bracket opens: it makes every check, shows every alert and prompt, and answers either the paste to land or the reason there is none. The second part lands it in a bracket. Both callers, `handlePaste` and `PasteModeManager.insertionPointChosen`, use both parts. The starting-mark prompt comes last, after the fit gate. The elements that the prediction reads are the same objects that land. `editSelection` then takes a body that always changes the song.
5. Show the prompt before the bracket opens, and make the edit and apply the answer in one bracket, on each of these routes:
   - delete and cut of a range, and delete of a line (`handleDelete`, `handleCut`);
   - a paste over a selection and a paste at an insertion point, also when the fragment reduces to nothing and only the deletion is left;
   - a click that replaces the host of a paired grace note with a rest at the start of the song (`PreviewElementInserter.handleClick`), because `modifyExistingElement` then deletes the grace note.
   Cancel changes nothing: the song, the selection and the clipboard stay as they were. In paste mode, Cancel gives `FragmentInsertOutcome.CANCELLED`, which ends the mode.
6. No command predicts the deletion that `SamePitchRule` makes. `MetronomeMarks.settle` removes and reports the mark there.
7. In `guides/subsystems/song-tempo.md`, replace the first rule. It must say that the commands stay unavailable on the first element, that an edit asks first through `StartingMark`, and that `MetronomeMarks.settle` removes any mark that is left there. Update the member list for `MetronomeMarks`, `StartingMark`, `RedundantMarks` and `RedundantMarkRule`.

## ✅ Phase 6: Hidden tempo, tuplet sites, playback inputs, cleanup

**Status:** Complete  <br>
**Recommended model/effort:** Sonnet, medium — every shape is decided here

### Tasks

1. Read `guides/conventions/strings.md`, `guides/conventions/prefs.md` and `guides/conventions/bindings.md`.
2. Report a hidden tempo that a load shows. A file can hide the metronome and give no description; `MetronomePrint.marking` then shows the metronome.
   - `marking` takes no `Logger`. It answers a record with the `TempoMarking` and whether it repaired the pair.
   - `ReaderChanges` collects each repair and reports it after its other changes, with one entry for each line, in song order. The entry for the song's own tempo names the first line. `SongIO` adds the lines after it reads the song's tempo, so find the first line in `reportTo`. If the song has no line, the entry has no place.
   - Both readers record it: `TempoIO.finishTempo` through its callers in `SongIO` and `StaffElementIO`, and `MeasureMapper.buildTempo`. In `MeasureMapper`, record a repaired tempo change only when it is bound to a note, with the line of that note.
   - Add the heading `HIDDEN_TEMPOS_SHOWN`. Strings: `report.hidden.tempos.shown = A hidden tempo was shown` and `report.reason.hidden.tempo.no.description = It was hidden and had no description, so nothing would show.`
3. In `Tuplet.Site`, replace `beat` with the `TempoMap`. `TupletValidator.measure` reads the beat and the beat changes from it and builds no map. `sitesFrom` gives its one map to each site. `SpanMeasure` does not take the beat separately. Correct the Javadocs of `Site` and `TupletValidator`, and the test helper `SpanFactory` (`src/test/java/songscribe/dom/`).
4. In `midi/LineTrackBuilder`, delete the three `addToTrack` overloads that no code calls: the one with four parameters, the one with six that takes a start and an end element, and the one with seven that ends in a `SlideMidiHelper`. In the three that stay, take the line number from `line.index()`, pass the start and end element as one `ElementRange`, and put the other playback inputs in one record. `MidiSequenceBuilder` is the one caller. An `ElementRange` cannot be empty, so confirm how `MidiSequenceBuilder` treats a line with no playable element.
5. Delete `DecorationLayouts.getDecorationLayouts`.
6. Put the minimum and the maximum of `ui/component/NumericRange` in their own record, which `NumericRange` holds beside its `Blank`. `NumericSpinner` takes that record, and its check for a blank value goes. Callers are `TempoSection` and `SizePane`.
7. In `SystemStacker.stackMetronomeAttachment`, the `switch` that gives the content also assigns `marginSs`. Give each its own `switch`.
8. In `PreferencesDialog.PlayTab`, replace `VALID_DURATION_STOPS` and `DURATION_LABELS` with an enum in `midi/` that implements `SliderStep`, as `PlaybackTempo` does. The steps are 32, 49, 66, 83 and 100 percent, and the labels are the same strings as now. `storedValue` gives the percentage, so each stored percentage still reads back.
   - `PlaybackSettings`, `PlaybackController.noteDurationPercent` and the read in `ScoreView` hold the enum in place of an `int`. Bind the slider as the tempo slider is bound.
   - `PrefsUpgrade` can import another percentage from an old file. `Prefs.getChoice` then gives the default, which is the wanted result.
9. Name the numbers 6 and 128 in `SizePane.FONT_SIZE_RANGE`, and 120 in `Tempo.DEFAULT`.
10. Rename, with the IDE rename tools:
    - `PrefsKey.TEMPO_CHANGE_PERCENT` to `PLAYBACK_TEMPO`; the stored text `tempoChangePercent` does not change, so that users keep their setting;
    - `PlaybackController.setTempo` to `setPlaybackTempo`;
    - `PlaybackSettings.tempo` to `playbackTempo`.
11. Wrap the long lines in `TupletValidator.sitesFrom` and in the Javadocs of `SongSettingsDialog` and `PasteModeManager.insertionPointChosen`. Remove the double blank line in the imports of `SongTempoMarkRenderer`.

## ✅ Phase 7: Contract text and project documents

**Status:** Complete  <br>
**Recommended model/effort:** Opus, low — contract wording, with the facts given here

### Tasks

1. `MetronomeDialogController`: state the order of the refusals: out of range, then redundant, then makes another mark redundant. Delete the clause that names `TempoMap.withMark` and the `@return` of `markOf`.
2. `MidiEventFactory.addTempoEvent`: state that the event holds the length of one quarter note at the scaled speed, to the nearest microsecond.
3. `EditWasRefusedNotification`: replace "has not yet run on". Say that the code that made the edit is still running, so a handler must not show a modal dialog at once.
4. `HitPriority.SONG_TEMPO`: say why it has the same rank as `ATTRIBUTION`.
5. `InputUtils.addIntegerFilter`: state that the component's document is an `AbstractDocument`.
6. Search for a second copy of the promise that each redundant mark is removed and reported. It stays only on `MetronomeMarks.settle`.
7. Correct out-of-date text: "inert" in `SongTempoMarkRenderer`; "the Music tab" in `SongSettingsTitleTab`; `SongTempoMark` in the *Song tempo* row of `CLAUDE.md`; `TempoResolver` and `SongTempoMark` in row 11 of `plans/design-pass-register.md`.
8. In `plans/design-pass-11/record.md`:
   - decision 3 says that a barline holds no mark;
   - decision 4 names `MetronomeMarks.settle` in place of `RedundantMarkRule`;
   - the open item on `StaffElement.applyConversionFrom` goes;
   - the two `→ Step 8` items, on the rounding of `<sound tempo>` and on `SizePane`, go;
   - mark both playback promises as confirmed: after a repeat, each note plays at the speed written at its own place, and playback ends where the written length of the last note or rest ends;
   - the files in *Target* are current;
   - the findings for rows 13 and 23 stay.

## ✅ Phase 8: Unit tests

**Status:** Complete  <br>
**Recommended model/effort:** Sonnet, medium — the cases are listed; the contracts exist

### Tasks

Paths are under `src/test/java/songscribe/`. Before you write a test method, check whether it will sit beside a test of the same shape. If it will, both are rows of one table.

1. Read `guides/conventions/testing-common.md` and `guides/conventions/testing-unit.md`.
2. Move every test that calls a changed member to the new form. Find them by references:
   - `withModificationResult`, and each use of the answer of `withModification`;
   - `throws StrandedKeyChangeException`, which becomes the sealed superclass where the call goes through `SongLoad.run`;
   - `isBarrier`, `quarterNotesPerMinuteBefore`, `redundantMarks`, `QuarterNotesPerMinute.value`, `PlaybackSettings`, `NumericRange`, `MetronomePrint.marking`.
   In `prefs/PrefsTest`, `PLAYBACK_NOTE_DURATION` serves as the example of an `int` preference with the values 60 and 90. Use another `int` key there.
   A fixture that puts a mark on the first element of a song, and then edits or loads that song, loses the mark. Move the mark to a later element.
3. Speed:
   - `dom/QuarterNotesPerMinuteTest`: delete the chain test and the same-speed test. Reduce the range cases to the two ends and one value outside each. Add the cases of the method that rounds to whole beats: a whole result, one that rounds, and one past each limit.
   - `dom/BeatChangeTest` and `midi/MidiSequences`: compare exact speeds.
   - Add one case for the text that the MusicXML writer gives a speed with no exact decimal.
4. `dom/TempoMapTest`:
   - take the song's speed, and the values computed from it, from `Tempo.DEFAULT`;
   - add a repeated section where only the beat differs at the closing repeat, and a closing repeat with no opening repeat;
   - rename `testABeatChangeThatRestatesTheSpeedChangesNothingWhateverTheSpeed`, because the beat varies and not the speed.
5. Rename `dom/RedundantMarkRuleTest` to `MetronomeMarksTest`; its cases stay.
   - Take the speeds from `Tempo.DEFAULT`. Rename `SLOWEST_BPM`, which is not the slowest.
   - Add an edit that makes two marks redundant, on two lines. Assert both reports in song order.
   - Add an edit after which `SamePitchRule` deletes the first grace note and leaves its marked host first. The mark is removed and reported.
6. `dom/EditRefusalTest`:
   - use `Song.edit` and `Song.editForResult`; the nested case keeps the inner `withModification`;
   - replace the case `slowSongWithATempoChangeOnABarline`, whose song cannot exist;
   - add: several `whenAccepted` steps run in the order of the calls, and a step with no open edit runs at once.
7. `dom/SongLoadTest`:
   - a mark on the first element is removed and reported, and the song's tempo does not change;
   - one row of the order table: a load stage takes a mark that made a later mark necessary, and the later mark is then removed and reported;
   - a load whose repair takes the mark that kept a later beat change in range is refused. Build it with a mark on a barline or on the first element;
   - an attachment that its element cannot hold is taken and reported, for a barline and for a breath mark.
8. Conversions: for each case of `dom/AttachmentCase` and each kind of target element, a conversion keeps exactly what `ElementType.canHold` allows.
9. `StartingMark`: the prediction for a range, an emptied first line, a deleted line, a leading barline that goes too, and a replacement. Update for a tempo change, and for a beat change that keeps the song's `TempoMarking`.
10. `ui/dialog/AttachmentDialogControllerTest`:
    - take the speeds from `Tempo.DEFAULT`; `BPM` and `SLOWER_BPM` are both 100, so keep one;
    - make the helpers of `dom/TempoSongs` public and use them in place of the local copies;
    - add a beat change that is out of range, and a mark with two faults that shows the order of the refusals.
11. `midi/MidiEventFactoryTest`: delete the check that the event holds three bytes, which cannot fail, and correct the test's name.
12. `midi/MidiPlaybackSpeedTest`: add a song that ends in a rest. `testThePlaybackTempoScalesTheSpeed` uses one playback tempo other than 100%. A test that uses another note duration takes one of the five steps.
13. `midi/MidiSequences.noteSpeeds`: fail when a note comes before a tempo event, in place of the value -1.
14. `io/MetronomePrintTest`: assert the answer in place of the mock logger and the call count. In the hidden-tempo tests of `io/TempoIOTest` and `io/musicxml/MusicXmlTempoReadTest`, drop the check of the marking and keep the check of the beat and the number. In `io/ReaderChangesTest`, add the new entry and its place in the order.

## ✅ Phase 9: Compile and unit test gate

**Status:** Complete  <br>
**Recommended model/effort:** Opus, medium — a failure here is information about the design

### Tasks

1. Run `ide_optimize_imports` on each changed Java file.
2. Run `./scripts/compile.sh --test`. Fix each error at its cause until it reports SUCCESS.
3. Find the unit classes that cover the changes by references. Run `./scripts/test.sh` with those names only. Ask the user before you run the whole suite.
4. Fix each failure, then run the failed classes again until they are green. Never assume that a failure was there before.
5. Search `src/`, `guides/`, `CLAUDE.md` and `plans/design-pass-11/record.md` for names that no longer exist: `isSameSpeedAs`, `RedundantMarkRule`, `RedundantMarks`, `requireSpeedsInRange`, `withModificationResult`, `canCarryAnnotation`, `isBarrier`, `quarterNotesPerMinuteBefore`, `TEMPO_CHANGE_PERCENT`.

## ✅ Phase 10: End-to-end tests

**Status:** Complete  <br>
**Recommended model/effort:** Sonnet, medium — existing fixtures and patterns apply

### Tasks

Paths are under `src/test/java/songscribe/e2e/`.

1. Read `guides/conventions/testing-common.md` and `guides/conventions/testing-e2e.md`.
2. Delete `RepeatMergeKeepsTempoChangeTest`, because a barline holds no mark. Remove it from *Target* in `plans/design-pass-11/record.md`.
3. Add one class for the starting-mark prompt, for a tempo change and for a beat change: the text of the prompt, each button once, and one undo after Update that restores the song in one step. `SpeedRangeTest` shows how to build the song and answer an alert.
4. In `SpeedRangeTest`, add a refused paste. The paste takes a later beat change out of range. One alert shows, and the selection and the paste mode stay as they were.
5. `NumericSpinnerRangeTest`: run the full walk for one dialog only. Keep the Enter check for all three.
6. `PreferencesDialogTest`: take the expected slider labels from `PlaybackTempo` and from the note-duration enum.
7. Add the tests that read the Messages panel:
   - a note that has a fermata and a tempo change becomes a barline: the panel lists both, and one undo restores them;
   - an old `.mssw` file with a mark on a barline and an attachment on a breath mark opens: the panel lists what the load took.
8. In `midi/MidiPlaybackSpeedTest`, a unit class, add one case for each `PlaybackNoteDuration`: a note sounds for that share of its written length.
9. Run `./scripts/compile.sh --test` until it reports SUCCESS.
10. Find the end-to-end tests that the changes make necessary, as *Choosing e2e targets* in `.claude/rules/development.md` defines. Expect at least: `SpeedRangeTest`, `SongTempoDialogTest`, `RedundantTempoChangeTest`, `MetronomeCommandsTest`, the new class, `AttachmentDialogCommitTest`, `SongSettingsDialogTest`, `KeyChangeDialogTest`, `NumericSpinnerRangeTest`, `PreferencesDialogTest`, `DecorationDeleteUndoTest`, `KeyMoveStrandsKeyChangeTest`, `UnchangedCommitKeepsTupletsTest`, `CommandsAfterPlaybackTest`.
11. Run them with `./scripts/test.sh e2e` and the names. Fix each failure until they are green.

## ✅ Phase 11: User verification

**Status:** Complete  <br>
**Recommended model/effort:** Sonnet, low — collects the strings for the user

### Tasks

1. Show the user the text of each new or changed string, and ask for approval of the wording.
