# Reconcile tempo changes and beat changes

Every phase obeys these rules:

- Read `.claude/rules/ide.md` and follow it for all Java exploration and refactoring. Follow
  `.claude/rules/java.md` and `guides/conventions/contracts.md`.
- A **mark** is a `MetronomeAttachment`: a `TempoChangeAttachment` or a `BeatChangeAttachment`.
- A mark is **redundant** when the beat and the speed in force at its element equal the beat and the
  speed in force before it, and it is not a repeat restatement. Its description does not count. Two
  equal beat changes in a row are not redundant when each one changes the speed.
- A **repeat restatement** is a tempo change at the start of a repeated section that repeats the tempo
  before it, in a section whose tempo at the closing repeat is different. It tells the performer which
  tempo to return to on the second pass. The user writes it; the song never adds one.
- Do not compile or run tests before Phase 5. Do not commit.

## Status Dashboard

| Phase | Description | Status | Sub-plan |
|-------|-------------|--------|----------|
| 1 | [Strings, report entries and controller level](#-phase-1-strings-report-entries-and-controller-level) | ✅ Complete | — |
| 2 | [Redundancy in the model](#-phase-2-redundancy-in-the-model) | ✅ Complete | — |
| 3 | [Rule, load, refusal and guides](#-phase-3-rule-load-refusal-and-guides) | ✅ Complete | — |
| 4 | [Tests](#-phase-4-tests) | ✅ Complete | — |
| 5 | [Compile and test gate](#-phase-5-compile-and-test-gate) | ✅ Complete | — |
| 6 | [Text review by the user](#-phase-6-text-review-by-the-user) | ✅ Complete | — |

## ✅ Phase 1: Strings, report entries and controller level

**Status:** Complete  <br>
**Recommended model/effort:** Sonnet, low — table entries and a move with a given shape

### Tasks

1. Read `guides/conventions/strings.md`. Add these keys to
   `src/main/resources/songscribe/strings.properties`, each in alphabetical position in its group:

   | Key | Text |
   |---|---|
   | `alert.title.redundant.mark` | `No Change` |
   | `error.beat.change.redundant` | `This beat change does not change the beat or the tempo.` |
   | `error.mark.makes.another.redundant` | `This would make another tempo change or beat change redundant.` |
   | `error.tempo.change.redundant` | `This tempo is already in effect here.` |
   | `report.beat.changes.removed` | `A beat change was removed` |
   | `report.reason.beat.change.redundant` | `It did not change the beat or the tempo.` |
   | `report.reason.tempo.change.redundant` | `It repeated the tempo already in effect.` |
   | `report.tempo.changes.removed` | `A tempo change was removed` |

2. In `src/main/java/songscribe/dom/ChangeHeading.java`, add
   `BEAT_CHANGES_REMOVED(Strings.REPORT_BEAT_CHANGES_REMOVED)` and
   `TEMPO_CHANGES_REMOVED(Strings.REPORT_TEMPO_CHANGES_REMOVED)` in alphabetical position.
3. In `src/main/java/songscribe/dom/RecordedChange.java`, add
   `redundantMarkRemoved(Line line, MetronomeAttachment mark)`. An exhaustive switch over the sealed
   `MetronomeAttachment` picks the heading of task 2 and the reason,
   `Strings.REPORT_REASON_TEMPO_CHANGE_REDUNDANT` or `Strings.REPORT_REASON_BEAT_CHANGE_REDUNDANT`.
   Each removed mark gets one entry, on `line`.
4. In `src/main/java/songscribe/ui/dialog/`, create
   `MetronomeDialogController<T extends Copyable<T>>`, an abstract sealed class that extends
   `AttachmentDialogController<T>` and permits `TempoChangeController` and `BeatChangeController`.
   `AttachmentDialogController` then permits `AnnotationController` and `MetronomeDialogController`.
5. Move to it `kind()` and `commit`, which the two controllers now write twice. `commit` puts the
   attachment that the new abstract method `markOf(T values)` answers; each controller implements
   `markOf`.

## ✅ Phase 2: Redundancy in the model

**Status:** Complete  <br>
**Recommended model/effort:** Opus, medium — one definition that the edit, the load and the dialogs share

All files are in `src/main/java/songscribe/dom/`. `RecordedChange.redundantMarkRemoved(Line,
MetronomeAttachment)` exists.

### Tasks

1. In `QuarterNotesPerMinute`, write the contract of `isSameSpeedAs(QuarterNotesPerMinute other)`,
   then the method: true when the values differ by no more than `ROUNDING_TOLERANCE`. A chain of beat
   changes that returns to a speed can miss it by a rounding error, so `equals` is not usable here.
2. Add to `TempoMap` the factory `withMark(Song song, ElementLocation location,
   MetronomeAttachment mark)`: the map of `song` as it would be if the element at `location` carried
   `mark` in place of any mark it has. It changes nothing in the song. `of` and `withMark` share one
   walk; do not write the walk twice.
3. Add to `TempoMap` the query `redundantMarks()`: the locations of every redundant mark, in song
   order. Write its full contract first, with these clauses:
   - An element with no mark is never in the list.
   - A mark that changes neither the beat nor the speed in force before it is in the list, unless it
     is a repeat restatement. Speeds are compared with `isSameSpeedAs`.
   - A repeat restatement is a tempo change that stands on an element from the section start to the
     first note or rest (`ElementType.isDuration()`) of a repeated section, both included, where the
     beat or the speed in force at the right repeat differs from the one in force at that element.
   - A repeated section is one for which `RepeatSections.sectionStart` answers a location for a right
     repeat (`ElementType.closesRepeat()`). The section that starts on the song's first element has no
     repeat restatement, because the song's own tempo mark stands there.
   - A beat change is never a repeat restatement.
4. State in `TempoMap`'s class Javadoc that a song without its redundant marks gives the same beat and
   speed at every element. The removal in task 5 relies on it to use one map for its whole run.
5. Create the final class `RedundantMarks` with the package-private static method
   `removeAll(Song song)`. Write its full contract first: afterwards `TempoMap.of(song)` has no
   redundant mark, the beat and the speed at every element are as before, and each removal is reported
   through `Song.report`. It removes each mark with `Line.modifyElement` and
   `ElementField.METRONOME`, so an undo of the edit restores it.

## ✅ Phase 3: Rule, load, refusal and guides

**Status:** Complete  <br>
**Recommended model/effort:** Sonnet, medium — connects finished parts in a given order

In `src/main/java/songscribe/dom/`, these exist: `TempoMap.withMark`, `TempoMap.redundantMarks`,
`QuarterNotesPerMinute.isSameSpeedAs` and `RedundantMarks.removeAll(Song)`. In
`src/main/java/songscribe/ui/dialog/`, `MetronomeDialogController` exists, with `markOf`.

### Tasks

1. In `TempoMap.speedChangesAt`, replace `equals` with `isSameSpeedAs`.
2. Create `dom/RedundantMarkRule implements ModificationRule`, which calls `RedundantMarks.removeAll`.
   Put it last in `ModificationRules`, because the rules before it can delete an element that holds a
   mark. It judges the whole song on every edit, as `SamePitchRule` does, because an edit of a repeat
   bar can also make a mark redundant.
3. In `dom/PlacedLoad.repair`, call `RedundantMarks.removeAll(song)` after `LeadingBarLoadPass.run` and
   before `stampAccidentalsAfterParsing`. State in that method's Javadoc that it follows every stage
   that removes an element, because a removed element can hold a mark.
4. Read `guides/conventions/dialogs.md`. In `MetronomeDialogController`, add the abstract method
   `redundantMessageKey()`, which answers `Strings.ERROR_TEMPO_CHANGE_REDUNDANT` or
   `Strings.ERROR_BEAT_CHANGE_REDUNDANT`. Write `validate` there once, over the map that
   `TempoMap.withMark` answers for the target's location, and delete `BeatChangeController.validate`.
   It refuses in this order:
   1. The speed at the target is out of range: the title and text that
      `BeatChangeController.validate` uses now.
   2. The mark at the target is redundant: `Strings.ALERT_TITLE_REDUNDANT_MARK` and
      `redundantMessageKey()`.
   3. Any other mark is redundant: `Strings.ALERT_TITLE_REDUNDANT_MARK` and
      `Strings.ERROR_MARK_MAKES_ANOTHER_REDUNDANT`. An open song holds no redundant mark, so the
      proposed mark is the cause.
5. Correct the class Javadocs of `TempoChangeController` (it states that `validate` keeps its default)
   and `BeatChangeController`.
6. Add no `validate` to `SongTempoController`. A song tempo that makes a mark redundant is accepted,
   and `RedundantMarkRule` removes and reports that mark in the same edit. Paste, cut, delete and the
   Remove button take the same route and need no code.
7. Correct the Javadocs of `ui/renderer/SongTempoMarkRenderer` and `TempoChangeRenderer.render`. Both
   state that the song tempo mark has no hit target, but `HitTarget.SongTempo` exists: a double-click
   opens the tempo dialog. The mark still cannot be selected.
8. In `guides/subsystems/song-tempo.md`, add `RedundantMarks`, `RedundantMarkRule` and
   `MetronomeDialogController` to the membership. Add this rule: ask `TempoMap` whether a mark is
   redundant, and never compare a mark with the mark before it, because a beat change is relative to
   the speed before it.
9. In `guides/subsystems/change-report.md`, extend the rule on removals that lose no information: a
   redundant tempo change or beat change is reported, because the score no longer shows a mark that
   the user wrote.
10. In `plans/design-pass-11/record.md`, add item 4 to *Decisions at the visual gate*: state the rule
    for redundant marks and repeat restatements, and link this file. Add the new production and test
    files to *Target*.
11. Run `ide_optimize_imports` on every Java file that `git status` lists.

## ✅ Phase 4: Tests

**Status:** Complete  <br>
**Recommended model/effort:** Sonnet, medium — cases come from written contracts

Read `guides/conventions/testing-common.md` and `guides/conventions/testing-unit.md` first. Build songs
with `src/test/java/songscribe/dom/TempoSongs.java`. Before each test method, check whether it sits
beside a test of the same shape; if it does, make both rows of one parameterized test.

### Tasks

1. `dom/QuarterNotesPerMinuteTest`: `isSameSpeedAs` after a chain of beat changes that returns to its
   first speed, and for two speeds that differ.
2. `dom/TempoMapTest`, `redundantMarks`:
   - redundant: a tempo change that repeats the song's tempo, one that repeats it with another
     description, one that repeats the result of a beat change, and a beat change with no effect;
   - not redundant: a tempo change that returns after a beat change, and each of two equal beat changes
     that change the speed;
   - repeats: a repeat restatement is not redundant; it is redundant when the section ends at its first
     tempo, when it stands after the first note of the section, and when the section has no closing
     repeat. Include a section that crosses a line break and one whose tempo changes in a first ending.
3. `dom/TempoMapTest`, `withMark`: its answers equal those of `of` on a song that has the mark, and the
   song is unchanged.
4. New `dom/RedundantMarkRuleTest`, each edit through `Song.withModification`:
   - the removal of a tempo change, the removal of a beat change, the deletion of a note, the deletion
     of a line, and a change of the song's tempo, each of which makes a later mark redundant;
   - an inserted element with a redundant mark;
   - the deletion of the closing repeat of a section that holds a repeat restatement.

   Assert that the mark is gone, that the report has one entry with the correct heading and line, and
   that one undo restores the song.
5. `dom/SongLoadTest`: a loaded song with a redundant tempo change and a redundant beat change loses
   both, and the report names both.
6. `ui/dialog/AttachmentDialogControllerTest`: for both metronome controllers, `validate` refuses a
   mark that is redundant and a mark that makes another one redundant, with the correct message, and
   accepts a mark that changes the tempo and a repeat restatement.
7. Find existing tests whose songs hold or add a redundant mark, because the rule now removes it and the
   dialog refuses it. Start from the references of `TempoSongs`, `TempoChangeAttachment` and
   `BeatChangeAttachment` under `src/test/java`. Read `e2e/MetronomeCommandsTest`,
   `e2e/AttachmentDialogE2ETest`, `e2e/RepeatMergeKeepsTempoChangeTest` and `e2e/SpeedRangeTest` too. The
   Tempo Change dialog opens on `Tempo.DEFAULT`, so OK without a change is refused in a song at that
   tempo. Check `src/test/resources/fixtures/lenient-tuplets.musicxml`, the one fixture file with a mark
   other than the song's tempo. Change the fixture, not the assertion, where the contract of the test
   did not change.
8. New `e2e/RedundantTempoChangeTest`, one path: OK on a redundant tempo change keeps the dialog open
   and the song unchanged. Read `guides/conventions/testing-e2e.md` first.

## ✅ Phase 5: Compile and test gate

**Status:** Complete  <br>
**Recommended model/effort:** Sonnet, medium — run the gate and fix what it finds

### Tasks

1. Run `./scripts/compile.sh --test`. It must report SUCCESS.
2. Run `./scripts/test.sh` with the unit classes that Phase 4 wrote or changed, and with
   `EditRefusalTest`, `MidiPlaybackSpeedTest`, `MusicXmlTempoReadTest` and each class that loads
   `lenient-tuplets.musicxml`. All must pass. A failure is not pre-existing; fix its cause.
3. Ask the user for approval, then run `./scripts/test.sh e2e RedundantTempoChangeTest
   MetronomeCommandsTest RepeatMergeKeepsTempoChangeTest SpeedRangeTest SongTempoDialogTest
   AttachmentDialogCommitTest UnchangedCommitKeepsTupletsTest NumericSpinnerRangeTest GraceEntryTest`.

## ✅ Phase 6: Text review by the user

**Status:** Complete  <br>
**Recommended model/effort:** Sonnet, low — record the answers of the user

### Tasks

1. Ask the user whether these texts of `strings.properties` read clearly, and change each one that
   does not. The behavior behind them has unit and e2e tests and needs no manual check.

   | Key | Where the user sees it |
   |---|---|
   | `alert.title.redundant.mark` | Title of each alert below |
   | `error.tempo.change.redundant` | Alert of the Tempo Change dialog |
   | `error.beat.change.redundant` | Alert of the Beat Change dialog |
   | `error.mark.makes.another.redundant` | Alert of both dialogs |
   | `report.tempo.changes.removed`, `report.reason.tempo.change.redundant` | Messages panel |
   | `report.beat.changes.removed`, `report.reason.beat.change.redundant` | Messages panel |
