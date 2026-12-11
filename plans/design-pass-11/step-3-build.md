# Design pass 11 — step 3 build: one metronome slot, a speed range, and the file conversions

Working directory: `/Users/aparajita/Developer/projects/SongScribe-worktrees/design-pass-11`.
Paths are relative to `src/main/java/songscribe/` unless they start with `src/`, `plans/` or `guides/`.

Every phase: read `.claude/rules/ide.md` and follow it for all Java exploration and refactoring,
with Serena's `jet_brains_*` tools. Never compile outside the gate phase. Never commit. Add no
test: step 5 of the pass writes the tests. At the end of each phase, snapshot with one Bash call:

```bash
git add -A && git stash store -m "design pass 11: step 3 build phase N" "$(git stash create)"
```

The decisions this plan builds are the **Decision:** lines in
`plans/design-pass-11/findings-3.md`. Where a task and a Decision line disagree, the Decision line
binds; stop and report.

## Status Dashboard

| Phase | Description | Status | Sub-plan |
|-------|-------------|--------|----------|
| 1 | [Speed type, metronome slot and range rule](#-phase-1-speed-type-metronome-slot-and-range-rule) | ✅ Complete | — |
| 2 | [Metronome slot call sites and commands](#-phase-2-metronome-slot-call-sites-and-commands) | ✅ Complete | — |
| 3 | [Playback percentage as an enum](#-phase-3-playback-percentage-as-an-enum) | ✅ Complete | — |
| 4 | [File conversions](#-phase-4-file-conversions) | ✅ Complete | — |
| 5 | [Gate](#-phase-5-gate) | ✅ Complete | — |
| 6 | [Manual check](#-phase-6-manual-check) | ✅ Complete | — |

## ✅ Phase 1: Speed type, metronome slot and range rule

**Status:** ✅ Complete  <br>
**Recommended model/effort:** Opus, medium — new types, the range contract and a rule that edits the song

### Tasks

1. Read `~/.claude/guides/design.md`, `guides/conventions/contracts.md`,
   `guides/conventions/strings.md`, `.claude/rules/java.md`, `guides/subsystems/undo.md`,
   `guides/subsystems/change-report.md` and `guides/subsystems/song-tempo.md`.
2. Create `dom/QuarterNotesPerMinute.java`, `record QuarterNotesPerMinute(double value)`: a speed
   that does not depend on a beat unit. It holds `MIN` and `MAX`, the slowest and the fastest speed
   that a `Tempo` can state: `BeatsPerMinute.MIN` of the shortest `BeatUnit` and
   `BeatsPerMinute.MAX` of the longest, taken from `BeatUnit.values()` by `ticks()`, so a new unit
   moves the range. Today they are 12 and 960. `boolean isInRange()` allows a named rounding
   tolerance, because a chain of beat changes can return to a range end with a rounding error.
   The constructor refuses nothing. The Javadoc states that a song holds no speed outside the
   range, and that a speed outside it exists only until an edit or a load judges it.
   Give one method the conversion from `BeatsPerMinute` and `BeatUnit`, and use it for `MIN`, for
   `MAX` and for `Tempo.quarterNotesPerMinute()`.
3. `dom/Tempo.java`: `quarterNotesPerMinute()` answers `QuarterNotesPerMinute`. Replace
   `DEFAULT_BPM`, `DEFAULT_BEAT`, `DEFAULT_MARKING` and the no-argument constructor with one
   constant `Tempo.DEFAULT` (crotchet, 120, `Metronome("Moderate")`); keep the comment that says
   why the description is not localized. Delete `haveSameBeat`; its one caller,
   `ui/component/ScoreViewController.redefinesBeat`, compares `oldTempo.beat()` with
   `newTempo.beat()`.
4. `dom/BeatChange.java`: `applyTo` takes and answers `QuarterNotesPerMinute`.
5. One metronome slot: in `dom/AttachmentKind.java` replace `TEMPO_CHANGE` and `BEAT_CHANGE` with
   `AttachmentKind<MetronomeAttachment> METRONOME`; in `message/mutation/ElementField.java` replace
   the two fields with `METRONOME`. Declare `kind()` once, on `dom/MetronomeAttachment.java`, and
   delete it from the two subclasses. State in `MetronomeAttachment`'s Javadoc that the two share
   one kind, so one element never holds both.
6. `dom/TempoMap.java`:
   - Speeds are `QuarterNotesPerMinute`. Delete `MIN_QUARTER_NOTES_PER_MINUTE`, its comment and the
     `songscribe.midi` imports.
   - `of` reads the one slot and switches exhaustively over `MetronomeAttachment`.
   - Add `quarterNotesPerMinuteBefore(ElementLocation)`: the speed in force before the element's
     own mark.
   - Add `@Nullable ElementLocation firstOutOfRange()`: the first element whose own mark takes the
     speed out of range, `null` when every speed is in range. That mark is always a beat change,
     because every `Tempo` is in range.
7. Create `dom/SpeedRangeRule.java`, a `ModificationRule`, and add it last in
   `dom/ModificationRules.java`. While `TempoMap.of(song).firstOutOfRange()` answers a location, it
   removes the beat change there with `Line.modifyElement(index, ElementField.METRONOME, ...)`, so
   undo restores it, and records one change for each beat change removed. Read `SamePitchRule` and
   `TieRule` for the form. State the contract before the body: afterwards, every speed in the song
   is in range.
8. Report: add `ChangeHeading.BEAT_CHANGES_REMOVED` in the enum's alphabetical order, a factory on
   `dom/RecordedChange.java` beside `samePitchGraceNoteRemoved`, and the `Strings` keys
   `report.beat.changes.removed` ("A beat change was removed") and
   `report.reason.beat.change.out.of.range` ("It would make the music slower or faster than any
   tempo can be."). Add the two keys as `guides/conventions/strings.md` says.

## ✅ Phase 2: Metronome slot call sites and commands

**Status:** ✅ Complete  <br>
**Recommended model/effort:** Sonnet, medium — call sites and command rules whose shape phase 1 decided

### Tasks

`AttachmentKind.METRONOME` is the one kind of `TempoChangeAttachment` and `BeatChangeAttachment`;
`ElementField.METRONOME` is its field; `TempoMap` and `QuarterNotesPerMinute` are in `dom`.

1. Read `guides/conventions/dialogs.md`, `guides/conventions/option-dialogs.md`,
   `guides/conventions/strings.md` and `guides/conventions/messages.md`.
2. `layout/stacking/SystemStacker.java`: replace `stackTempo` and `stackBeatChange` with one method
   that reads the slot. The margin (`TEMPO_MARGIN_SS` or `BEAT_CHANGE_MARGIN_SS`) joins the switch
   that `stackMetronomeAttachment` already has over the subclass.
3. `io/musicxml/DirectionBuilder.java`: `buildElementTempoDirection` and
   `buildElementMetricModulationDirection` become one method that switches over the slot, called
   once from `io/musicxml/MeasureBuilder.appendElementContent`. `<sound tempo>` is
   `QuarterNotesPerMinute.value()`.
4. `ui/dialog/TempoChangeController.java` and `ui/dialog/BeatChangeController.java`: `kind()`
   answers `METRONOME`, and `read()` answers the value only when the slot holds the controller's
   own class.
5. `BeatChangeController.validate` refuses a beat change whose `applyTo` of
   `TempoMap.quarterNotesPerMinuteBefore` at the target is not in range. Follow
   `KeyChangeDialogController.refusalUnless` for the `ValidationFailure`, and add its strings.
   Correct the class Javadoc, which says that nothing is refused.
6. Commands. `ui/selection/SelectionCoordinator.canChangeTempo` also refuses an element whose slot
   holds a `BeatChangeAttachment`. Add `canChangeBeat` beside it: it refuses the song's first
   element and an element whose slot holds a `TempoChangeAttachment`. Share the common part in one
   private method. Pass `canChangeBeat` through `ui/MusicEditOperations.java` and
   `ui/component/ScoreViewController.java` as `canChangeTempo` is passed.
7. `ui/action/BeatChangeAction.java` gets the `musicSelectionDidChange` handler that
   `TempoChangeAction` has, with `canChangeBeat`. Both actions also recompute when the song changes
   and the selection does not: after the dialog adds a tempo change to the selected note, the
   beat-change command must be disabled at once, and after undo it must be enabled again. Read how
   `UIAction` and its subclasses handle `SongDidChangeNotification` first, and use that route.
8. Update `src/test/java/songscribe/dom/TupletTest.java` (`modificationReasonKey`),
   `src/test/java/songscribe/e2e/AttachmentDialogE2ETest.java`, and
   `src/test/java/songscribe/dom/SongFactory.java` and `AttachmentCase.java` (`Tempo.DEFAULT`).
9. Update the remaining production readers of the members that no longer exist:
   `dom/Song.java` and `ui/dialog/TempoChangeDialog.java` use `Tempo.DEFAULT`, and
   `ui/dialog/TempoSection.java` uses `Tempo.DEFAULT.beatsPerMinute().value()`.

## ✅ Phase 3: Playback percentage as an enum

**Status:** ✅ Complete  <br>
**Recommended model/effort:** Sonnet, medium — follows the existing `PlaybackVolume` pattern

### Tasks

`dom/QuarterNotesPerMinute` is `record QuarterNotesPerMinute(double value)`, the type of every speed
that `TempoMap` and `Tempo` answer. Its range is 12 to 960.

1. Read `guides/conventions/prefs.md`, `guides/conventions/bindings.md` and
   `ui/playback/PlaybackVolume.java`.
2. Create `midi/PlaybackTempo.java`, an enum that implements `PrefsValue`: `PERCENT_50`,
   `PERCENT_75`, `PERCENT_100`, `PERCENT_125`, `PERCENT_150`. Its stored value is the number as
   text, as `PlaybackVolume` stores it, so the key `tempoChangePercent` in existing preference files
   and the `100` in `src/main/resources/conf/user-defaults.json` still read. Share the slider
   positions and labels with `PlaybackVolume` through one helper; do not copy them.
3. `midi/PlaybackSettings.java` holds a `PlaybackTempo` in place of `int tempoChangePercent`, and
   `SLOWEST_TEMPO_PERCENT` is deleted. `ui/playback/PlaybackController.java` holds and sets a
   `PlaybackTempo`; `ui/component/ScoreView.java` reads it with `Prefs.getChoice`.
4. `midi/MidiEventFactory.addTempoEvent` takes `QuarterNotesPerMinute` and `PlaybackTempo`. Delete
   `MAX_MICROSECONDS_PER_QUARTER`, and make `PERCENT` and `MICROSECONDS_PER_MINUTE` private when
   nothing outside reads them. Its Javadoc states the precondition that the speed is in range, and
   why: MIDI holds a tempo in three bytes. Update `midi/MidiSequenceBuilder.java` and
   `midi/LineTrackBuilder.java`.
5. `ui/dialog/PreferencesDialog.java`: the tempo slider takes its positions and labels from
   `PlaybackTempo` and binds through `Prefs.choiceProperty`, as the volume slider does. Delete
   `VALID_TEMPO_STOPS` and `TEMPO_LABELS`. The scale preview passes a `QuarterNotesPerMinute` and
   `PlaybackTempo.PERCENT_100`.
6. Update `src/test/java/songscribe/midi/MidiSequences.java` and
   `src/test/java/songscribe/e2e/PreferencesDialogTest.java` where the change breaks them, the
   second also where it reads a slider value that is now a position.

## ✅ Phase 4: File conversions

**Status:** Complete  <br>
**Recommended model/effort:** Sonnet, medium — conversions at the file boundary whose shape is decided

### Tasks

`dom/TempoMap.firstOutOfRange()` answers the first element whose mark takes the speed out of range,
or `null`. `Tempo.DEFAULT` is the one default tempo. `DocumentValidation.corrupt(Logger, ...)`
returns the `SAXException` to throw.

1. `dom/BeatsPerMinute.java`: replace `isInRange(int)` with `static @Nullable BeatsPerMinute
   of(int)`, `null` outside `MIN` to `MAX`. The constructor keeps its check.
   `io/musicxml/MeasureMapper.buildTempo` and `io/TempoIO.TempoReader` each convert once and fail
   the load as corrupt on `null`. `TempoReader`'s speed field becomes a `BeatsPerMinute`, and its
   defaults come from `Tempo.DEFAULT`.
2. Create `io/MetronomePrint.java`, `public enum MetronomePrint { SHOWN, HIDDEN }`: whether a file
   prints the metronome of a tempo. It owns the conversion that `TempoMarking.fromFile` makes
   today, as a method that takes the description and the reader's `Logger` and answers a
   `TempoMarking`: `SHOWN` is a `Metronome`; `HIDDEN` is a `TextOnly`, or, when the description is
   blank, a `Metronome` with one warning logged. Move the contract there from `fromFile`.
3. `MeasureMapper.buildTempo` maps `print-object` to a `MetronomePrint`, and `TempoReader`'s
   `hideMetronome` becomes one. Delete `TempoMarking.fromFile` and `TempoMarking.FromFile`, and the
   cases of `src/test/java/songscribe/dom/TempoMarkingTest.java` that call them. Correct the
   `{@link TempoMarking#fromFile}` in `MeasureMapper`.
4. Move `BeatChange.fromLegacyName` to `io/StaffElementIO.java` as a private map from legacy name to
   `BeatChange`, with its comments on the misspellings, as `TempoIO.LEGACY_TEMPO_DURATION_NAMES`
   is. A name the map does not hold fails the load as corrupt. Delete the `catch
   (IllegalArgumentException)` around the old call.
5. Add to `io/DocumentValidation.java` a method that fails the load as corrupt when
   `TempoMap.of(song).firstOutOfRange()` is not `null`. Call it at the end of both load closures:
   `io/SongLoader.java` after `reader.finishBuild()`, and `io/musicxml/SongMapper.map` after
   `MeasureMapper.map`.

## ✅ Phase 5: Gate

**Status:** Complete  <br>
**Recommended model/effort:** Sonnet, low — runs commands and fixes what they report

### Tasks

1. Run `ide_optimize_imports` on every Java file that `git status` lists as changed.
2. Run `./scripts/compile.sh --test`. It must report SUCCESS. Fix each error at its cause.
3. Run `./scripts/test.sh TempoMarkingTest TupletTest TupletValidatorTest TempoSectionTest
   AttachmentDialogControllerTest SongSettingsControllerTest TempoIOTest MusicXmlTempoReadTest
   MidiTieTest MidiRepeatTest`. It must be green. Fix each failure at its cause.
4. Snapshot. Set step 3's *Notes* cell in `plans/design-pass-11/record.md` to "Build done to the
   gate; phase 6 is the user's manual check."

## ✅ Phase 6: Manual check

**Status:** Complete  <br>
**Recommended model/effort:** Haiku, low — asks the user and records the answer

### Tasks

1. Run the e2e classes `MetronomeCommandsTest`, `SpeedRangeTest`, `CommandsAfterPlaybackTest` and
   `PreferencesDialogTest`, with the user's approval. They check the two mark commands, the refusal
   and the removal of a beat change out of range, the commands after playback, and the playback
   tempo slider. `src/test/manual/songscribe/ui/dialog/Preferences.md` covers a restart.
2. Record each check that fails in `plans/design-pass-11/record.md`, step 3's *Notes* cell, and
   stop. When all pass, mark step 3's row ✅ and empty its *Notes* cell.
3. Commit step 3 with `/commit`, naming design pass 11 and step 3. The commit takes every file the
   step changed, `plans/design-pass-11/` included.
