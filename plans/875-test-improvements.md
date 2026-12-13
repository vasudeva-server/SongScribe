# Plan: Test improvements (issue 875)

## Status Dashboard

| Phase | Description | Status | Sub-plan |
|-------|-------------|--------|----------|
| 1 | [Target checks and random order](#-phase-1-target-checks-and-random-order) | ✅ Complete | — |
| 2 | [Test rules](#-phase-2-test-rules) | ✅ Complete | — |
| 3 | [Fixtures](#-phase-3-fixtures) | ✅ Complete | — |
| 4 | [Drivers](#-phase-4-drivers) | ✅ Complete | — |
| 5 | [Driver members](#-phase-5-driver-members) | ✅ Complete | — |
| 6 | [Attachment and tempo tests](#-phase-6-attachment-and-tempo-tests) | ✅ Complete | — |
| 7 | [Messages, lint and lyric tests](#-phase-7-messages-lint-and-lyric-tests) | ✅ Complete | — |
| 8 | [Key, settings, grace and playback tests](#-phase-8-key-settings-grace-and-playback-tests) | ✅ Complete | — |
| 9 | [Compile gate and leftovers](#-phase-9-compile-gate-and-leftovers) | ✅ Complete | — |
| 10 | [E2e runs](#-phase-10-e2e-runs) | ✅ Complete | — |

## ✅ Phase 1: Target checks and random order

**Status:** Complete  <br>
**Recommended model/effort:** Sonnet, medium effort — a bounded script change and one Gradle property, with every behavior stated

### Tasks

1. Read `~/.claude/rules/shell.md`. In `scripts/test.sh`, check every target before Gradle runs, after the `UNKNOWN_TARGETS` check and before the unit/e2e checks. `classify_target` accepts any target whose outer class has a source file under `src/test/java`, so three kinds of target run no test and still report success when another target passes. Refuse each kind through `die`:
   - **An abstract class.** The declaration line of the outer class, at column 0, has the `abstract` modifier. Say that the class is abstract and runs no test. List its concrete subclasses, direct and indirect, one on each line in alphabetical order, under "Name the subclasses that you need:". Do not suggest a runnable command that holds all of them, because the caller must select.
   - **A class with no test.** The source file has no `@Test`, `@ParameterizedTest`, `@RepeatedTest`, `@TestFactory` or `@TestTemplate` annotation. Match the whole annotation name, because `@TestInstance` is not a test. Say that the class holds no test. Check for an abstract class first, because an abstract class also has none of these annotations.
   - **A nested class or a method that does not exist.** For `Foo$Nested` and `Foo$Nested.method`, the file must declare `class Nested`. For `Foo.method`, the file must declare a method of that name that carries one of the annotations above. Other annotations, and an annotation that spans lines, can stand between the test annotation and the declaration. A helper method with no test annotation is refused. Say which name the class does not hold.
2. Find the subclasses by a repeated search for `extends <Name>` on class declarations under `src/test/java`. Every `extends` clause there is on the same line as its `class` keyword. Follow an abstract subclass to its own subclasses, and do not list it.
3. Put each check in its own function with one purpose. Collect every refused target, and report all of them in one run.
4. Update the usage header of `scripts/test.sh`: the paragraph "Targets are checked against src/test/java before Gradle runs" must name the three new refusals.
5. In `build.gradle.kts`, in the `e2eTest` task only, set these system properties:
   - `junit.jupiter.testmethod.order.default` = `org.junit.jupiter.api.MethodOrderer$Random`. Escape the `$` for Kotlin.
   - `junit.jupiter.execution.order.random.seed` = the Gradle property `e2eSeed` when it is set, and otherwise a new random `Long`.

   Print `e2e method order seed: <seed>` in the task's `doFirst`, so that a run that fails can be repeated. Generate the seed when the `e2eTest` task is configured, not for other tasks.
6. In `scripts/test.sh`, add the option `--seed=<number>`, which passes `-Pe2eSeed=<number>`. Refuse it outside `e2e`, as the script refuses `--debug`. Add it to the usage header, with the reason: e2e methods run in random order, and the seed repeats one order.
7. Run `shellcheck scripts/test.sh` and correct each new warning.
8. Verify the refusals. None of these commands reaches Gradle, so each must exit with an error immediately:
   - `./scripts/test.sh e2e RedundantTempoChangeTest AttachmentDialogE2ETest` names the concrete subclasses of `AttachmentDialogE2ETest`.
   - `./scripts/test.sh e2e E2ETest` lists only concrete classes, and includes `AttributionBlockTest`, which is an indirect subclass.
   - `./scripts/test.sh PersonYearsTest Fixtures` refuses `Fixtures`.
   - `./scripts/test.sh PersonYearsTest PersonYearsTest.testNoSuchMethod` refuses the method.
   - `./scripts/test.sh 'MessageCenterTest$NoSuchNested'` refuses the nested class.
   - `./scripts/test.sh e2e SpeedRangeTest.setSongTempo` refuses a helper method.
   - `./scripts/test.sh --seed=1 PersonYearsTest` refuses the option.
9. Check the three functions against every class, because a rule that misses a test form refuses a correct target. With a temporary loop in the scratchpad directory that calls them on each class of `src/test/java` except `package-info`, the refused set must be exactly the 6 abstract classes (`UnitTest`, `E2ETest`, `LyricEditorE2ETest`, `MessagesPanelE2ETest`, `AttachmentDialogE2ETest`, `KeyChangeE2ETest`) and these 27 helpers: `Fixtures`, `RequiresDisplay`, `CompactTestReporter`, `UncaughtExceptionTestHelper`, `MockEnvHelper`, `LintSongs`, `SealedTypes`, `MidiSequences`, `XmlFixtures`, `PersonDateCase`, `MusicXmlRoundTripSupport`, `NoOpMessageBus`, `MessageCenterTestHelper`, `SongUndo`, `SongMetadataFactory`, `BatchReplay`, `LineEdits`, `ReportedChanges`, `SpanFactory`, `StaffElementFactory`, `SongMockStubs`, `SongPlace`, `SongFactory`, `AttachmentCase`, `TempoSongs`, `LyricNotes`, `RuntimeErrorTestHelper`.
10. Verify that correct targets still run: `./scripts/test.sh PersonYearsTest 'MessageCenterTest$MessageToString'` must pass.

## ✅ Phase 2: Test rules

**Status:** Complete  <br>
**Recommended model/effort:** Sonnet, low effort — the text of each rule is given

### Tasks

1. Read `guides/conventions/guides.md`, which governs the form of these files.
2. In `guides/conventions/testing-e2e.md`, make these changes:
   - Replace the bullet "Write one e2e test per path, never one per case, …" with these bullets:
     - "Write one e2e test method per behavior, and put a commit and the Undo of that commit in the same method."
     - "Keep a longer sequence in one method only when its order is the promise."
     - "Write no method per case of a computation, because e2e proves wiring and the cases along a connected path are unit-test concerns."
   - Add these bullets:
     - "Make every e2e method pass when it runs alone and in any order, because a run names single methods and the suite orders them at random."
     - "Start a method that reads the score with `ScoreDriver`'s new-song or fixture operation."
     - "Restore in `@AfterEach` every preference or current file that a method changes, because neither ends with the song."
   - Replace the bullet "Insert notes with real clicks to build preconditions, …" with these bullets:
     - "Load a fixture for every edit that the test is not about, such as a note, a line, a mark, a lyric, a tie or a key."
     - "Make an edit through the UI only when the edit, its undo step or the modified state it leaves is part of the behavior."
     - "Never assemble a `Song` directly in an e2e test, because a hand-assembled model skips the reader."
   - Add: "Hide the Messages panel after the fixture loads, never before, because a load shows the panel when the song has a finding or a change and hides it when it has none."
   - Add: "Hold each driver that a test uses in a `private final` field."
   - Add: "Add a helper that a second class needs to the driver of its area, never to `E2ETest` and never through a new abstract test class."
   - Replace the names `E2ETest`'s dialog driver and `E2ETest`'s capture helper with `DialogDriver` and `PixelCapture`. Change "Add no save/load round-trip helper to `E2ETest`" to "Add no save/load round-trip helper to a driver".
3. In `guides/conventions/dialogs.md`, line 11, change "one e2e test per path" to "e2e tests of its behaviors", and keep the link.
4. In `.claude/rules/development.md`, under *Choosing e2e targets*, replace the bullet "When only some tests of an e2e class have a reason, name those methods: …" with: "Name methods, not classes: `./scripts/test.sh e2e SomeTest.testFoo SomeTest.testBar`. Every e2e method runs correctly alone. Name a class only when every method of it has a reason." Add a bullet: "E2e methods run in random order, and the run prints its seed. When a test fails only in some orders, repeat the order with `--seed=<number>`, and correct the dependence."
5. In the *Tests* bullet of the same file, the example `./scripts/test.sh e2e SomeE2ETest` becomes `./scripts/test.sh e2e SomeTest.testFoo`. Replace other `SomeE2ETest` names in that file in the same way, because no concrete class has an `E2ETest` suffix.

## ✅ Phase 3: Fixtures

**Status:** Complete  <br>
**Recommended model/effort:** Sonnet, medium effort — repetitive authoring from an exact table, checked by a load

### Tasks

1. Read `.claude/rules/ide.md`, `guides/subsystems/musicxml.md` and `guides/conventions/testing-common.md` (*Fixtures*).
2. Create the fixtures in the table below in `src/test/resources/fixtures/`, as `.musicxml`. The reader accepts only documents that `MusicXmlWriter` writes, so do not write the files by hand. Write a temporary class `src/test/java/songscribe/io/musicxml/FixtureAuthoringTest.java` that builds each song with `SongFactory` and the other factories in `songscribe.dom`, and writes it with `MusicXmlWriter.writeSong`. `MusicXmlRoundTripSupport.build(Song)`, in the same package, shows how to supply the layout provider.
   - Build the elements with `StaffElementFactory.note(int)` and its sibling factories, and the marks with `TempoSongs.tempo`, `tempoChange`, `beatChange` and `marked`. `TempoSongs.songOfElements(Tempo, lines)` makes the song from the elements of each line.
   - Build a syllable with `LyricNotes.syllable(String, SyllableEnd)`, and the note that stops a melisma with `LyricNotes.carrier`.
   - Add a tie with `SpanFactory.addWithoutTracking` and the `spanning` factory of `Tie`, which `guides/subsystems/ties.md` covers.
   - Set the title, the subtitle and the attribution through the song's `SongMetadata` record.
   - For `annotation-above-empty-line`, load `hand-placed-annotation`, add a line with no element, and write the song.
3. Give every song the line width `SongFactory.TEST_LINE_WIDTH`, the default key `Key.DEFAULT` and the default tempo `Tempo.DEFAULT`, unless the table says otherwise. Notes are quarter notes at staff position 0 (the middle line), with no lyric, unless the table says otherwise. Element indexes start at 0.

   | Fixture | Content |
   | --- | --- |
   | `three-notes` | Three notes |
   | `decorated-notes` | Four notes: 0 has a fermata, 1 an accent, 2 a fall, 3 the dynamic mf |
   | `slowest-tempo` | Three notes; the song's tempo is eighth note = 24 (`BeatsPerMinute.MIN`) |
   | `halving-beat-change` | Three notes; the song's tempo is eighth note = 48; note 2 has `new BeatChange(BeatUnit.MINIM, BeatUnit.CROTCHET)` |
   | `fast-section-in-slow-song` | Three notes; the song's tempo is eighth note = 24; note 1 has a tempo change to eighth note = 48; note 2 has `new BeatChange(BeatUnit.MINIM, BeatUnit.CROTCHET)` |
   | `slow-section-before-doubling` | Four notes; note 1 has a tempo change to whole note = 60; note 2 has `new BeatChange(BeatUnit.QUAVER, BeatUnit.CROTCHET)`; note 3 has a tempo change to whole note = 150 |
   | `tempo-change-on-second-note` | Three notes; note 1 has a tempo change to eighth note = 90 |
   | `beat-change-on-second-note` | Three notes; note 1 has `new BeatChange(BeatUnit.MINIM, BeatUnit.CROTCHET)` |
   | `fermata-and-tempo-change-on-second-note` | Three notes; note 1 has a fermata and a tempo change to quarter note = 60 |
   | `annotation-above-empty-line` | The song of `hand-placed-annotation`, with a second line that has no element |
   | `note-open-repeat-rest` | A note, a `REPEAT_LEFT`, a quarter rest; no right repeat |
   | `open-repeat-above-many-lines` | Line 0 as in `note-open-repeat-rest`, then 23 lines with no element |
   | `barline-between-notes` | A note, a `SINGLE_BARLINE`, a note with the lyric `la` |
   | `middle-note-without-lyric` | Three notes; 0 and 2 have the lyric `la` |
   | `two-tied-notes` | Two notes with a tie between them |
   | `repeat-between-note-pairs` | Two notes, a `REPEAT_LEFT_RIGHT`, two notes; note 1 has the lyric `la` |
   | `rest-and-half-notes` | A quarter rest, then seven half notes at staff positions 0, 1, 2, 0, 1, 2, 0 |
   | `two-lines-of-two-notes` | Two lines of two notes |
   | `tie-across-line-break` | As `two-lines-of-two-notes`, with a tie from the last note of line 0 to the first note of line 1 |
   | `melisma-across-line-break` | As `tie-across-line-break`; the last note of line 0 has the lyric `la`, which starts a melisma that stops on the first note of line 1 |
   | `sole-line-in-c` | One line in `Key.NO_ACCIDENTALS` with two notes |
   | `grace-pair` | A grace eighth note at staff position 0 and its host, a quarter note at staff position 2 |
   | `title-and-subtitle` | Three notes; the title `Rock and roll` and the subtitle `A song of hope` |
   | `date-after-2007` | Three notes; the composer and the lyricist are `Rabindranath Tagore`; the music date is March 14, 2008, and the words have no separate date |

4. In the same temporary class, read each written file with `MusicXmlReader.read(File, SongFactory.TEST_LINE_WIDTH)` and assert that the loaded song has the content in the table, with the change report equal to `ChangeReport.EMPTY`. A change in the report makes the document load as modified, and the e2e tests then start from a modified song. Do not use `Fixtures.load` here, because it reads the copy on the classpath, which the build makes before the run that writes the file. Read the lyrics with `LyricNotes.notation(Song)`.
5. For `barline-between-notes`, `note-open-repeat-rest`, `open-repeat-above-many-lines` and `middle-note-without-lyric`, also assert the findings of `new Linter(song, Script.LATIN).getReport(Script.LATIN)`: one finding on note 0; two findings (note 0 and the repeat); the same two findings; and one finding on note 1.
6. Run `./scripts/test.sh FixtureAuthoringTest`. If a song cannot load with an empty report, stop and report the fixture and the change. Do not change the table.
7. Delete `FixtureAuthoringTest.java` when every fixture passes. The fixtures are the only output of this phase.

## ✅ Phase 4: Drivers

**Status:** Complete  <br>
**Recommended model/effort:** Opus, medium effort — a new class structure, its lifecycle and its contracts

The test tree does not compile from this phase until phase 9. Do not compile, and add no adapter or forwarding method to make it compile.

### Tasks

1. Read `.claude/rules/ide.md`, `~/.claude/guides/design.md`, `guides/conventions/contracts.md`, `guides/conventions/testing-e2e.md` and these sources in `src/test/java/songscribe/e2e/`: `E2ETest`, `LyricEditorE2ETest`, `MessagesPanelE2ETest`, `AttachmentDialogE2ETest` and `KeyChangeE2ETest`.
2. Create the classes below in `songscribe.e2e`, each package-private and final, with the class comment, the constructor that receives the collaborators, and the fields that hold them. Do not move the listed members: phase 5 moves them, and the column states which member each class owns.

   | Class | Collaborators | Members that it owns |
   | --- | --- | --- |
   | `AppDriver` | — | The robot and the window; `pause` and the action delay; `clickAt`, `shiftClickAt`, `menuShortcutClickAt`; `findButtonByName`, `clickToolbarButton`, `clickAction`, `clickMenuItem`, `findMenuItem`, `findMenuItemForAction`; `pressKey`, `pressShortcut`; `isEnabled`; `DOUBLE_CLICK`; `openFile` from `MessagesPanelE2ETest` |
   | `ScoreDriver` | `AppDriver` | `scoreView`, `song`, `lineComponentOf`; `performLayout`, `layoutResultOf`, `freshLayoutOf`, `layOutEveryLine`; `enterEditMode`, `enterSelectMode`, `enableRestMode`, `deselectRestMode`; `selectNote`, `deselectSelection`; `selectDuration`, `actionFor`, `buildNotes`, `insertQuarterRestAt`; `elementCount`; `noteScreenPosition`, `insertionPoint`, `insertionPointBefore`, `staffHeaderPoint`, `midpoint`, `layoutRectInLine`, `layoutCenterOnScreen`; `viewport`, `viewRect`, `scrollViewTo`, `lineBoundsInView`, `elementBoundsInView`; `MIDDLE_STAFF_LINE` |
   | `DialogDriver` | `AppDriver` | `awaitDialog`, `awaitAlert`, `showingAlerts`, `button`, `pressButton`, `selectTab`, `openSongSettings` |
   | `UndoDriver` | `AppDriver`, `ScoreDriver` | `canUndo`, `isModified`, `undoLabel`, `undoLabelOf`, `title`, `assertUnmodified`, `assertOneUndoStep`; `undo` and `redo` from `KeyChangeE2ETest`, which lay out every line |
   | `PlaybackDriver` | `AppDriver` | `openMidi`, `isPlaying`, `stopPlayback`; `awaitPlaying` from `CommandsAfterPlaybackTest` |
   | `HitRegionDriver` | `ScoreDriver` | `attachmentTarget`, `articulationTarget`, `slideTarget`, `selectDecoration`, `screenPointOf`, `regionBoundsSs`, `selectedTarget` |
   | `LyricEditorDriver` | `ScoreDriver` | All remaining members of `LyricEditorE2ETest` |
   | `MessagesPanelDriver` | `ScoreDriver` | All remaining members of `MessagesPanelE2ETest`, except `buildANoteAnOpenRepeatAndARest` and its index constants |
   | `AttachmentDialogDriver` | `ScoreDriver`, `DialogDriver`, `HitRegionDriver` | `DialogCase`, `ANNOTATION`, `BEAT_CHANGE`, `TEMPO_CHANGE`, the fixture and index constants they use, `openDialog`, `fillTempo`, `openSongTempo`, `valueAt`, `modifyLabel`, `selectLongestText`, `changeAlignment`, `changeCombo` |
   | `KeyChangeDriver` | `ScoreDriver`, `DialogDriver` | All remaining members of `KeyChangeE2ETest`, with its fixture and index constants |
   | `PixelCapture` | — (static methods) | `capture` (both forms), `containsColor`, `samePixels` |
   | `ResultTracker` | — | The nested class `E2ETest.ResultTracker`, the status overlay, the pass and fail counts, and the debug dialog |

   `slowMode` is read by `AppDriver`'s pause and by `ResultTracker`, and the debug dialog changes it. Give it one owner, and let the other read it there.
3. Give `E2ETest` its new lifecycle, and leave the members that phase 5 moves where they are: the JUnit annotations, `protected final AppDriver app`, `protected final ScoreDriver score`, and the `@AfterAll` cleanup. The lifecycle is `PER_CLASS`, so JUnit creates the instance after it evaluates the fail-fast condition. Create the main frame, the robot and the window fixture while `app` is constructed. A subclass can then create its drivers in field initializers, such as `private final DialogDriver dialogs = new DialogDriver(app);`.
4. Write the contract of the start operations of `ScoreDriver` first, and then implement them: `newSong()` replaces `resetSong`, and `loadFixture(String)` replaces the current method of that name. Both end in the same state, whatever the previous test left: the song is shown, every line is laid out, the mode is edit mode, rest mode is off, the quarter note is the selected duration, and nothing is selected. For a new song and for a fixture that loads without changes, there is no undo step and the document is unmodified. Neither operation makes an undo step. Both must use one private operation for the shared state.
5. State in the contract of `selectDuration` that the duration is selected when the method returns, and implement it so: do not click the button when the action is already selected, because a click on a selected duration can turn it off. `GraceEntryTest.selectGraceEighth` holds this check now.
6. Write Javadoc only where `guides/conventions/contracts.md` permits a clause. Each driver's class comment states the area it drives.

## ✅ Phase 5: Driver members

**Status:** Complete  <br>
**Recommended model/effort:** Sonnet, medium effort — moves whose target class is already decided

The test tree does not compile until phase 9. Do not compile, and add no adapter or forwarding method.

### Tasks

1. Read `.claude/rules/ide.md`, `guides/conventions/contracts.md`, and the classes in `src/test/java/songscribe/e2e/` that phase 4 created: `AppDriver`, `ScoreDriver`, `DialogDriver`, `UndoDriver`, `PlaybackDriver`, `HitRegionDriver`, `LyricEditorDriver`, `MessagesPanelDriver`, `AttachmentDialogDriver`, `KeyChangeDriver`, `PixelCapture` and `ResultTracker`.
2. Move each member into the class that owns it by the table in phase 4, task 2, from `E2ETest`, `LyricEditorE2ETest`, `MessagesPanelE2ETest`, `AttachmentDialogE2ETest`, `KeyChangeE2ETest` and `CommandsAfterPlaybackTest`. Move the private members that they call, too. Keep the behavior, make a member package-private when a test or another driver calls it, and call the members of another area through the collaborator field. `ScoreDriver.newSong`, `ScoreDriver.loadFixture` and `ScoreDriver.selectDuration` exist already: do not overwrite them.
3. Read each moved member as new code, separately from the move. Correct a name or a Javadoc that names its old class or the fixture-building helpers.
4. Add these shared members, which replace copies in the test classes:
   - `DialogDriver`: `replaceText`, `typeKey` and `dispatchKey` for a text component, from `SongSettingsDialogTest` and `NumericSpinnerRangeTest`; `focusOwner`, from the same two classes; and `messageOf(JOptionPaneFixture)`, which replaces `String.valueOf(GuiActionRunner.execute(() -> alert.target().getMessage()))`.
   - `ScoreDriver`: `elementsOf(int lineIndex)`, which answers the `StaffElement` list of a line, from `GraceEntryTest` and `GraceNoteSamePitchHostTest`; and `songTempo`, from `SongTempoDialogTest` and `StartingMarkPromptTest`. Rename the description list in `KeyChangeE2ETest.elementsOf` to `describeElements` on `KeyChangeDriver`.
   - `AppDriver`: `forgetCurrentFile`, which removes the window's current file from the recent documents and clears it, and does nothing when there is none. It replaces `MessagesPanelE2ETest.forgetTheOpenedFile`, `SavedPositionTest.forgetTheSavedFile` and `SaveBlockedByLintTest.clearTheCurrentFile`. A test calls it in `@AfterEach`.
5. Delete `LyricEditorE2ETest`, `MessagesPanelE2ETest`, `AttachmentDialogE2ETest` and `KeyChangeE2ETest`. Do not move `buildANoteWith`, `buildThreeNotes`, `addTempoChange`, `addLineAtEnd` or `buildANoteAnOpenRepeatAndARest`, because fixtures replace them.
6. Delete the members of `E2ETest` that no class calls: `accidentalActions`, `altClickAt`, `altDrag`, `clickWithoutMovingAt`, `dragNote`, `findMenuContaining`, `isBeamed` and `triggerAction`.
7. Confirm that `E2ETest` holds only the lifecycle: the JUnit annotations, `app`, `score` and the cleanup.

## ✅ Phase 6: Attachment and tempo tests

**Status:** Complete  <br>
**Recommended model/effort:** Sonnet, medium effort — conversion by a table; the drivers and the fixtures exist

Phases 6, 7 and 8 convert separate test classes. The test tree compiles only after all three. Do not compile in this phase.

### Tasks

1. Read `.claude/rules/ide.md`, `guides/conventions/testing-e2e.md`, `guides/conventions/testing-common.md`, and the driver classes in `src/test/java/songscribe/e2e/`: `AppDriver`, `ScoreDriver`, `DialogDriver`, `UndoDriver`, `HitRegionDriver`, `AttachmentDialogDriver` and `MessagesPanelDriver`.
2. Make each class in the table extend `E2ETest`, hold only the drivers it uses in `private final` fields, and call helpers through them. Use `UndoDriver.undo` and `UndoDriver.redo` for every Undo and Redo.
3. Divide and arrange the tests as the table states. Keep every assertion of the current test in one of the new methods, unless the table removes it. Before you write each method, check whether a method beside it has the same shape. If one does, make both of them rows of one parameterized test.
4. Start each method with `score.newSong()` or `score.loadFixture(…)`. Remove a fixture value's UI arrangement and the assertions that only checked that arrangement. Where a constant and a fixture state the same value, such as `BeatsPerMinute.MIN` in `SpeedRangeTest`, assert first that the fixture has the constant's value.

   | Class | Arrangement | Methods after the division |
   | --- | --- | --- |
   | `AttachmentDialogCommitTest` | `dialogCase.fixture()` | Four tests over `dialogCases()`: an unchanged OK writes nothing; a changed and reverted OK writes nothing and keeps the value; a changed OK adds one undo step, which Undo takes back; an Add on an element with none adds one undo step, which Undo takes back |
   | `UnchangedCommitKeepsTupletsTest` | `LENIENT_TUPLETS` | Two tests over `beatDefiningCases()`: Cancel after a change; OK after a change and its revert |
   | `DecorationDeleteUndoTest` | `decorated-notes`; select the fermata on note 0, the accent on note 1, the fall on note 2 | One test, as now. `DeleteCase` holds the fixture's target, not an arrangement that edits |
   | `DecorationSelectionRevalidationTest` | Fermata row: `three-notes`, then add the fermata through the UI, because the Undo of that edit is the behavior. Line row: `annotation-above-empty-line`, then delete line 0 and undo, because the Redo of that deletion is the behavior | One parameterized test, as now |
   | `DynamicReplacesDynamicTest` | `decorated-notes`, with note 3 selected | One test, as now |
   | `AnnotationOffsetSurvivesUndoTest` | `HAND_PLACED_ANNOTATION` | Two tests, as now. The Undo, Redo, Undo sequence stays in one method, because its order is the promise |
   | `BelowStaffAnnotationTest` | `below-staff-annotation` | Two tests, as now |
   | `AttributionBlockTest` | New song | One test, as now. It uses `HitRegionDriver` and `DialogDriver` only |
   | `SongTempoDialogTest` | `three-notes` | Three tests: the dialog opens on the song's tempo with its title; OK writes the tempo as one undo step; in edit mode the double-click enters a note and opens no dialog |
   | `RedundantTempoChangeTest` | `three-notes` | One test, as now. Use `assertUnmodified` in place of the comparison of undo labels |
   | `MetronomeCommandsTest` | `three-notes`; `LENIENT_TUPLETS` for the tuplet test | The added mark and the first-note tests as now. The tuplet test becomes one parameterized test with four rows: the note index, whether Tempo Change is enabled, whether Beat Change is enabled |
   | `StartingMarkPromptTest` | `MarkCase` names its fixture: `tempo-change-on-second-note` or `beat-change-on-second-note` | Three parameterized tests, as now. Remove `MarkCase.fill` and `Before.undoLabel`, and use `assertUnmodified` for "changes nothing" |
   | `AttachmentNotHeldReportTest` | `fermata-and-tempo-change-on-second-note`; the legacy file for the second test | Two tests, as now. Call `app.forgetCurrentFile()` in `@AfterEach` |
   | `SpeedRangeTest` | Beat change refused: `slowest-tempo`. Slower song tempo refused: `halving-beat-change`. Refused Remove, Delete, Cut and Paste over: `fast-section-in-slow-song`. Refused paste at an insertion point: `slow-section-before-doubling` | Seven tests, as now. Remove `setSongTempo`, `addHalvingBeatChange` and both `build…` methods. The check on the alert's owner in `dismissRefusal` stays |

5. In `NumericSpinnerRangeTest`, divide `testATypedValueOutsideTheRangeWarnsAndNeverReachesTheSpinner` into five tests on `WALKED_SPINNER`. Each one opens its own dialog on a new song:
   - Tab on a value above the maximum warns, keeps the focus in the field and does not commit.
   - Enter on a value above the maximum warns, leaves the dialog open and does not commit.
   - The up arrow keeps the value in the range when the field holds a value above the maximum.
   - A letter does not go in.
   - A value in the range whose first digit is below the minimum goes in and commits on Tab with no warning.

   Keep `testOneEnterOnATypedValueInsideTheRangeCommitsItAndAcceptsTheDialog` as it is. Use the typing helpers of `DialogDriver` and delete the local copies.
6. Run `ide_optimize_imports` on each file you changed.

## ✅ Phase 7: Messages, lint and lyric tests

**Status:** Complete  <br>
**Recommended model/effort:** Sonnet, medium effort — conversion by a table; the drivers and the fixtures exist

The test tree compiles only after phase 8. Do not compile in this phase.

### Tasks

1. Read `.claude/rules/ide.md`, `guides/conventions/testing-e2e.md`, `guides/conventions/testing-common.md`, and the driver classes in `src/test/java/songscribe/e2e/`: `AppDriver`, `ScoreDriver`, `DialogDriver`, `UndoDriver`, `PlaybackDriver`, `LyricEditorDriver`, `MessagesPanelDriver` and `PixelCapture`.
2. Make each class in the table extend `E2ETest`, hold only the drivers it uses in `private final` fields, and call helpers through them.
3. Divide and arrange the tests as the table states. Keep every assertion of the current test in one of the new methods, unless the table removes it. Before you write each method, check whether a method beside it has the same shape. If one does, make both of them rows of one parameterized test.
4. Start each method with `score.newSong()` or `score.loadFixture(…)`. Show or hide the Messages panel after that call, because a load shows or hides the panel itself.

   | Class | Arrangement | Methods after the division |
   | --- | --- | --- |
   | `MessagesPanelToggleTest` | New song with the panel hidden for the controls. Icons: new song; `barline-between-notes` | One parameterized test over the three controls (button, menu item, shortcut): the control shows the panel and then hides it, and the other two follow. One test that the three status icons differ. One test for each status, each with the panel shown and hidden: empty on a new song; a finding on the fixture; a change and no finding after the first note is deleted. One test that Undo of that deletion brings the finding icon back. One test that a lyric on the last note without one brings the empty icon back |
   | `MessagesPanelSelectionTest`, selection | `open-repeat-above-many-lines` | One parameterized test over the gestures that select another row (click, Shift-click, Command-click, Down, Up): that row alone is selected and shows its tooltip. Three tests for the scroll: a click on a row whose line is out of view; partly in view; wholly in view, which does not scroll |
   | `MessagesPanelSelectionTest`, zoom | `note-open-repeat-rest` | The test for a mark right of the view, as now |
   | `MessagesPanelSelectionTest`, dismissal | `note-open-repeat-rest` | Five tests: zoom; hide and show; pointer leaves the list; an Undo that keeps the row; an Undo that removes the row. For the Undo that keeps the row, insert a quarter rest at the end of the line, select the repeat's row and undo. For the Undo that removes the row, insert a quarter note at the end of the line, select the row of that note's missing lyric and undo. Undo through the menu item (`app.clickMenuItem(Actions.UNDO_ACTION)`), not through `UndoDriver.undo`: a toolbar click moves the pointer out of the list, which is a dismissal of its own |
   | `MessagesPanelSelectionTest`, change row | `two-tied-notes`, then insert the rest between the notes through the UI, because that edit makes the change row | One test, as now |
   | `MessagesPanelSelectionTest`, hover | `note-open-repeat-rest` | Three tests: the hover tooltip shows the text of the row's tooltip; a zoom hides it; Delete hides it |
   | `MessagesPanelMarksTest` | `middle-note-without-lyric` for the horizontal space; `three-notes` for the double-click; `barline-between-notes` for the barline left first; `note-open-repeat-rest` for the colors | The first four tests as now, with `accidental-load` in the file test. In the barline test, the expected types after the Delete and the number of change rows do not change. The color test becomes three: the lint color; the selection color while selected; no lint color while hovered. Delete the local `DOUBLE_CLICK`. Call `app.forgetCurrentFile()` in `@AfterEach` |
   | `SaveBlockedByLintTest` | New song, then one inserted note, because the unsaved edit is part of the behavior | Four tests: No on Save writes nothing, keeps the current file, the modified state and the rows; Yes on Save writes the file; No on Save As writes nothing and keeps the rows; No on the window close writes nothing and keeps the rows. Call `app.forgetCurrentFile()` in `@AfterEach`. Keep the comment about "Don't Save" |
   | `PlayBlockedByLintTest` | `three-notes`; `note-open-repeat-rest` | Two tests: balanced repeats give the play tooltip; unbalanced repeats disable Play and give the reason. Reset the preference in `@AfterEach` |
   | `LyricEditorCommitTest` | `middle-note-without-lyric`, on note 0 | One test: the paste of a space over the fixture's lyric |
   | `LyricEditorAtRepeatTest` | `repeat-between-note-pairs` | One parameterized test over `CHAIN_KEYS` on the last note before the repeat, and one test for `EXTEND_BACK_KEY` on the first note after it. Open and close the beep counter in each test |
   | `LyricEditorLineFitTest` | `long-last-syllable`; `two-lines-of-two-notes` for the refused syllable | Two tests, as now |
   | `LyricEditorAcrossLineBreakTest`, typing | `two-lines-of-two-notes` for the melisma extended back and for the drawn hyphen; `many-lines` for the scroll; `tie-across-line-break` for the underscore | Four tests: the melisma extended back redraws the line before, as now; a hyphen on a line's last note opens the editor on the next line and scrolls it into view; a word typed across the break draws its hyphen to the line end and in front of the next line's first syllable; an underscore on the last note crosses the break, stops on the next line's first note, and is drawn there from where the continued tie starts |
   | `LyricEditorAcrossLineBreakTest`, playback | `melisma-across-line-break` | One test: both lines highlight each of the two notes. Keep the two notes in one test, because one playback reaches them in order. Call `PlaybackDriver`'s MIDI operation in this test, and remove the `@BeforeAll` |

5. A test that changes the zoom or hides the panel does not restore it in its body when the next `newSong` or `loadFixture` sets it again: `ScoreView.setSong` resets the zoom, and a load sets the panel. Remove such restore code.
6. Run `ide_optimize_imports` on each file you changed.

## ✅ Phase 8: Key, settings, grace and playback tests

**Status:** Complete  <br>
**Recommended model/effort:** Sonnet, medium effort — conversion by a table; the drivers and the fixtures exist

### Tasks

1. Read `.claude/rules/ide.md`, `guides/conventions/testing-e2e.md`, `guides/conventions/testing-common.md`, and the driver classes in `src/test/java/songscribe/e2e/`: `AppDriver`, `ScoreDriver`, `DialogDriver`, `UndoDriver`, `PlaybackDriver`, `KeyChangeDriver` and `PixelCapture`.
2. Make each class in the table extend `E2ETest`, hold only the drivers it uses in `private final` fields, and call helpers through them.
3. Divide and arrange the tests as the table states. Keep every assertion of the current test in one of the new methods, unless the table removes it. Before you write each method, check whether a method beside it has the same shape. If one does, make both of them rows of one parameterized test.
4. Start each method that reads the score with `score.newSong()` or `score.loadFixture(…)`.

   | Class | Arrangement | Methods after the division |
   | --- | --- | --- |
   | `KeyChangeDialogTest` | `redundant-key-changes` | The combo test becomes four: the combo lists every key and its popup fits the screen; it opens on a header's own key; on a mid-line key change's key; on the inherited key at a new position. The commit test becomes three: unchanged OK; changed and reverted OK; changed OK with one undo step. The test of a change in place stays |
   | `KeyMoveStrandsKeyChangeTest` | `redundant-key-changes` | The paste test becomes two: a pasted key change that restates the running key is dropped with its barline; one that changes the key lands and removes the one it strands. The other four tests stay |
   | `SoleLineDeletionTest` | `sole-line-in-c` | Two tests: the deletion shows a fresh line in the same key, and one Undo shows the line again; a click enters a note on the fresh line. The second test deletes the line and then inserts through the UI |
   | `GraceNoteSamePitchHostTest` | New song | One test, as now, because it is about insertion |
   | `GraceEntryTest`, entry with no host | `three-notes`; `full-line` for the last one | Three tests: a press that is dragged away; Escape before the host; a host with no room, with its alert and no undo step |
   | `GraceEntryTest`, pairs | New song for the first; `grace-pair` for the others | Four tests: a placed host forms a pair and the toolbar shows the quarter note; no marker shows in the slot inside a pair, and a marker shows in a slot that accepts a grace note; a press inside the pair inserts nothing; a press in front of the pair forms a second pair. Replace `selectGraceEighth` with `ScoreDriver`'s duration operation |
   | `SavedPositionTest` | New song | Two tests: the mark and Revert to Saved through an edit, a save, an Undo and a Redo, in one method because the order is the promise; Revert to Saved after a save and a later edit. Call `app.forgetCurrentFile()` in `@AfterEach` |
   | `CommandsAfterPlaybackTest` | `rest-and-half-notes` | Two tests: the command states on the run of notes, and on the rest, each before and after playback |
   | `PreferencesDialogTest` | Preferences only | The radio test becomes one parameterized test over the three radio groups. The Play tab test becomes one parameterized test over the checks and one over the sliders. The other tests stay. Reset `WRITTEN_KEYS` in `@AfterEach`, after the window closes, so that each method starts from the default preferences |

5. Divide `SongSettingsDialogTest`. Use `long-last-syllable` unless the list says otherwise, and end each test that does not press OK with Cancel:
   - Take fills the title from the lyrics and changes the preview. On a new song, Take is disabled.
   - The number changes the title preview as it is typed.
   - The title preview shows the normalized title as it is typed, and leaving the field normalizes the text.
   - Choose shows the chosen title font, and Reset shows the default, each in the label and in the preview.
   - The subtitle preview expands and collapses, and the window keeps its height.
   - Leaving the subtitle field normalizes it.
   - The month and the day follow the year and the month, and the attribution preview changes at each step. A cleared year clears them.
   - The days follow the month (`requireDaysFollowTheMonth`).
   - OK commits the title, the number, the subtitle, the place and the date of both tabs, and the score shows the title. Keep the fields in one test, because one OK commits both tabs.
   - A blank title: as now.
   - Cancel discards the edits on both tabs, and a reopening shows the song's values (new song).
   - The dialog reopens where it was closed (new song).
   - A double-click on the title, and on the subtitle, opens the dialog with the caret in that field: one parameterized test on `title-and-subtitle`.
   - A title font reaches the score on OK, and one Undo and a Redo take it out and put it back.
   - File > New shows the default title font.
   - OK on a composer whose years exclude the date, for a click and for Enter: as now, on `date-after-2007`.
   - Leaving the composer field clears the music date with a warning and moves the focus (`date-after-2007`).
   - The words take the years of the lyricist, not of the composer (`date-after-2007`, after the composer changes to Sri Chinmoy and the warning closes).
   - A blank lyricist takes the composer, and clears a words date that the composer's years exclude. The arrangement goes through the dialog, because the words date belongs to the dialog session.
   - Cancel on a composer whose years exclude the date warns of nothing (`date-after-2007`).
   - A composer other than Sri Chinmoy accepts a year after 2007 with no alert (new song).
   - A year outside the composer's years warns and keeps the focus: as now (new song).

   `openOnASongByAnotherPerson` then opens the dialog on the Attribution tab of the fixture and edits nothing. Assert there that the fixture's year is `PersonYears.SRI_CHINMOY.lastYear() + 1`. Use the typing helpers of `DialogDriver` and delete the local copies.
6. Run `ide_optimize_imports` on each file you changed.

## ✅ Phase 9: Compile gate and leftovers

**Status:** Complete  <br>
**Recommended model/effort:** Sonnet, medium effort — compile errors and reference lookups against stated results

### Tasks

1. Read `.claude/rules/ide.md`. Run `./scripts/compile.sh --test` and correct the errors until it reports SUCCESS. Correct a call site, and never add a forwarding method to `E2ETest` or a second abstract test class.
2. Call `ide_sync_files`. With `jet_brains_find_referencing_symbols`, confirm that only these tests still insert through the UI, and convert any other caller to a fixture:
   - `ScoreDriver.buildNotes`: `MessagesPanelSelectionTest` (the Undo that removes a row), `SaveBlockedByLintTest` and `SoleLineDeletionTest` (the note on the fresh line).
   - `ScoreDriver.insertQuarterRestAt`: `MessagesPanelSelectionTest` (the Undo that keeps a row, and the change row).
3. Delete each driver member that has no caller.
4. With `jet_brains_type_hierarchy`, confirm that every subclass of `E2ETest` is concrete and a direct subclass.
5. Confirm that no test class declares its own `MIDDLE_STAFF_LINE`, `DOUBLE_CLICK`, `replaceText`, `dispatchKey`, `typeKey`, `focusOwner`, `songTempo` or `lineElements`.
6. Confirm that each fixture from this plan has a caller, and delete one that has none: `three-notes`, `decorated-notes`, `slowest-tempo`, `halving-beat-change`, `fast-section-in-slow-song`, `slow-section-before-doubling`, `tempo-change-on-second-note`, `beat-change-on-second-note`, `fermata-and-tempo-change-on-second-note`, `annotation-above-empty-line`, `note-open-repeat-rest`, `open-repeat-above-many-lines`, `barline-between-notes`, `middle-note-without-lyric`, `two-tied-notes`, `repeat-between-note-pairs`, `rest-and-half-notes`, `two-lines-of-two-notes`, `tie-across-line-break`, `melisma-across-line-break`, `sole-line-in-c`, `grace-pair`, `title-and-subtitle`, `date-after-2007`.
7. Read the class comment of each converted test class. Correct a sentence that describes the old arrangement or the old division.
8. In `plans/design-pass-register.md`, the rows "→ Pass 25" and "→ Pass 23" name `MessagesPanelE2ETest`, `LyricEditorE2ETest`, `AttachmentDialogE2ETest` and `KeyChangeE2ETest` as bases that a later pass triages. Replace each with the driver that now holds its members: `MessagesPanelDriver`, `LyricEditorDriver`, `AttachmentDialogDriver` and `KeyChangeDriver`. Change "(the base)" to "(the driver)".
9. Run `./scripts/compile.sh --test` again. It must report SUCCESS.
10. Run the issue's command with a deleted class name, `./scripts/test.sh e2e RedundantTempoChangeTest AttachmentDialogE2ETest`. It must refuse the target as unknown. Run `./scripts/test.sh e2e E2ETest`. It must refuse the abstract class and list the concrete classes.

## ✅ Phase 10: E2e runs

**Status:** Complete  <br>
**Recommended model/effort:** Opus, medium effort — diagnosis of GUI failures

Run this phase in the main session, never in a subagent, because an e2e run takes over the mouse and the keyboard. Together the groups below are the whole e2e suite, so ask the user before the first run and wait for a yes.

### Tasks

1. Every e2e class changed, so every method has a reason to run once. Run the groups below one at a time, in this order. Correct each failure before the next group.
   1. `./scripts/test.sh e2e AttachmentDialogCommitTest UnchangedCommitKeepsTupletsTest DecorationDeleteUndoTest DecorationSelectionRevalidationTest DynamicReplacesDynamicTest AnnotationOffsetSurvivesUndoTest BelowStaffAnnotationTest AttributionBlockTest`
   2. `./scripts/test.sh e2e SongTempoDialogTest RedundantTempoChangeTest MetronomeCommandsTest StartingMarkPromptTest AttachmentNotHeldReportTest SpeedRangeTest NumericSpinnerRangeTest`
   3. `./scripts/test.sh e2e MessagesPanelToggleTest MessagesPanelSelectionTest MessagesPanelMarksTest SaveBlockedByLintTest PlayBlockedByLintTest`
   4. `./scripts/test.sh e2e LyricEditorCommitTest LyricEditorAtRepeatTest LyricEditorLineFitTest LyricEditorAcrossLineBreakTest CommandsAfterPlaybackTest`
   5. `./scripts/test.sh e2e KeyChangeDialogTest KeyMoveStrandsKeyChangeTest SoleLineDeletionTest GraceNoteSamePitchHostTest GraceEntryTest SavedPositionTest`
   6. `./scripts/test.sh e2e PreferencesDialogTest SongSettingsDialogTest`
2. Read what passed, failed and was skipped from `build/test-results/e2eTest/*.xml` before the next run overwrites it. After a correction, run only the methods that failed, the methods that did not run, and the methods that the correction affects.
3. When a method fails in a group and passes alone, repeat the group's order with `--seed=<the printed seed>`. Then correct the state that the earlier method left. Do not pin the order.
4. When a test fails because a production behavior is wrong, report it with file and line, and correct the production code with a test at the correct level.
