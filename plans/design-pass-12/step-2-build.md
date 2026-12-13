# Build the class design of pass 12

Builds step 2 of the design pass on `Song`. `plans/design-pass-12/findings-1-2.md` holds each approved structure. An *item* below is a numbered heading in its section *What needs deciding*. Where the **Decision:** line of an item and the text below it differ, the **Decision:** line binds.

**Rules for every phase.**

- Read each item that the phase names, in full, before the first edit.
- Read `.claude/rules/ide.md` and follow it for all Java exploration and refactoring. Use the `jet_brains_*` tools of Serena and the `ide_*` tools.
- The line numbers in the findings document are from before phase 1. Find a member by its name.
- Change the tests that name a member you change, so that they express the same case with the new member. Delete a test only when the member that it tests is deleted and has no successor.
- Where an item says "for step 3" or "for step 5", do not build that part. Keep today's form there.
- Read every comment and Javadoc next to a change, and correct each one that is no longer true. Write no new contract: step 4 of the pass writes them.
- Do not compile and do not run a test. The last phase does both.
- Run `ide_optimize_imports` on each Java file you changed.
- At the end of the phase, snapshot the work with one Bash call: `git add -A && git stash store -m "design pass 12: step 2 phase N" "$(git stash create)"`.

## Status Dashboard

| Phase | Description | Status | Sub-plan |
|-------|-------------|--------|----------|
| 1 | [Dead members and one report route](#-phase-1-dead-members-and-one-report-route) | ✅ Complete | — |
| 2 | [The song leaves the message bus](#-phase-2-the-song-leaves-the-message-bus) | ✅ Complete | — |
| 3 | [The recording mode](#-phase-3-the-recording-mode) | ✅ Complete | — |
| 4 | [The song holds its document fonts](#-phase-4-the-song-holds-its-document-fonts) | ✅ Complete | — |
| 5 | [Sessions and replay](#-phase-5-sessions-and-replay) | ✅ Complete | — |
| 6 | [The terminal and the key](#-phase-6-the-terminal-and-the-key) | ✅ Complete | — |
| 7 | [What a line asks of its song](#-phase-7-what-a-line-asks-of-its-song) | ✅ Complete | — |
| 8 | [The line width](#-phase-8-the-line-width) | ✅ Complete | — |
| 9 | [The active script](#-phase-9-the-active-script) | ✅ Complete | — |
| 10 | [The view owns the linter](#-phase-10-the-view-owns-the-linter) | ✅ Complete | — |
| 11 | [The attribution block is a value](#-phase-11-the-attribution-block-is-a-value) | ✅ Complete | — |
| 12 | [The date types](#-phase-12-the-date-types) | ✅ Complete | — |
| 13 | [The song metadata holds the attribution](#-phase-13-the-song-metadata-holds-the-attribution) | ✅ Complete | — |
| 14 | [The metadata getters and the rename](#-phase-14-the-metadata-getters-and-the-rename) | ✅ Complete | — |
| 15 | [The year range of a person](#-phase-15-the-year-range-of-a-person) | ✅ Complete | — |
| 16 | [Compile and test gate](#-phase-16-compile-and-test-gate) | ✅ Complete | — |

## ✅ Phase 1: Dead members and one report route

**Status:** Complete  <br>
**Recommended model/effort:** Sonnet, low effort — deletions and a removed parameter, all decided

### Tasks

1. Build item 1. Before each deletion, confirm with a reference search that no production caller exists. `LayoutDidChangeNotification` goes with its handler `Song.layoutDidChange`.
2. Build item 10. Remove the `ChangeReport.Builder` parameter from `ModificationRule.apply`, from its four implementations (`SamePitchRule`, `SongStartRule`, `TieRule`, `EndingSectionRule`) and from `ModificationRules.apply`. `SamePitchRule` and `TieRule` call `song.report`.

## ✅ Phase 2: The song leaves the message bus

**Status:** Complete  <br>
**Recommended model/effort:** Opus, medium effort — moves the ownership of the modified flag, and message order matters

### Tasks

1. Build item 2. `SongSettingsController.commit` calls `song.setMetadata` inside its present `edit` bracket.
2. Build item 3. `UndoController.isModified()` is the one answer. `MainFrame.writeSong` tells `UndoController` about the save before it posts `DocumentWasSavedNotification`.
3. Build item 5. `EditSession` and `SongDidChangeNotification` hold only the label that the caller gave, and `UndoController.songDidChange` resolves the name.

## ✅ Phase 3: The recording mode

**Status:** Complete  <br>
**Recommended model/effort:** Opus, medium effort — three questions replace five flags, and a replay and a load differ in each

### Tasks

1. Build item 8. `ModificationSession` answers the three questions of the table in item 8, one method for each. Each consumer in the table calls the one question that its row names. `KeyInheritance.repairLineZeroKey` must stay with the first question.
2. Move the auto-maintenance scope into `TerminalMaintainer`, and delete `Song.isInAutoMaintenance`.
3. Give `EditSession.OpenEdit` the depth of its bracket. Delete `modificationDepth` and `suspensionDepth`, and use a `NestingCounter` for the suspension.
4. Delete `withoutMutationTrackingResult` from `Song` and from the sessions. Its callers in the test tree use `withoutMutationTracking`.

## ✅ Phase 4: The song holds its document fonts

**Status:** Complete  <br>
**Recommended model/effort:** Opus, medium effort — moves state from the view to the model, and a load and an edit apply it at different times

### Tasks

1. Read `guides/subsystems/undo.md`. Build item 17, except for the deletion of `Song.replay` and the change of `MutationReplayer` into a type that only `EditSession` runs: phase 5 does those.
2. `DocumentFontManager` applies the fonts when `ScoreView` installs a song, and when the view hears a `FontChange`, before the view lays out the score.
3. Correct the Javadoc of `DocumentFonts.defaultFonts()`: the defaults are built in, and no preference overrides them.
4. Delete the rule in `guides/subsystems/undo.md` that forbids a font change and a speed change in one edit.

## ✅ Phase 5: Sessions and replay

**Status:** Complete  <br>
**Recommended model/effort:** Opus, medium effort — new types carry the end of a load and the replay of an edit

### Tasks

1. Build item 9. `Song.newInLoad` answers the `LoadSession`. `Song.openForEditing()` replaces `Song.endLoad()`. The new type `DeliveredEdit` in `dom` holds the mutations of one kept edit, and only `EditSession.deliver` builds one.
2. Build item 18. Dissolve `Replay` into `MutationReplayer`, which becomes package-private. Only `EditSession` runs it. Delete `Song.replay`.
3. `undo()` and `redo()` take no argument, because the song holds its fonts. `UndoController` calls them on the `DeliveredEdit` of its step, and `UndoController.initialize` takes no supplier.
4. `ModificationSessionTest` replays a part of a batch, which `DeliveredEdit` does not permit. Rewrite that test to undo the whole edit.

## ✅ Phase 6: The terminal and the key

**Status:** Complete  <br>
**Recommended model/effort:** Opus, medium effort — changes the order of two mutations and the result for a sole line

### Tasks

1. Read `guides/subsystems/key-changes.md`. Build item 12. The enum `TerminalType` in `dom` is the one statement of the set. `ElementType` answers its `TerminalType` or that it has none, and `ElementType.isValidSongTerminal()` is deleted. Make `TerminalMaintainer` package-private.
2. Build item 11. `Song.removeLine` on the sole line adds the fresh line after it, and then removes the old line. The fresh line ends in `FINAL_DOUBLE_BARLINE`, also when the old line ended in `REPEAT_RIGHT`. The fresh line takes the own key of the old line, `getKey()`, and no key change later in the old line reaches it. One undo puts the old line back with its key and its terminal.
3. Delete `KeyInheritance.startingKeyBefore` and the parameter that it feeds.
4. Add the case of the sole line to `LineDeletionTest`: a line with an own key that is not the default, a mid-line key change and a right repeat. Assert the key and the terminal of the fresh line, and the song after one undo.

## ✅ Phase 7: What a line asks of its song

**Status:** Complete  <br>
**Recommended model/effort:** Sonnet, low effort — call sites move to owners that exist already

### Tasks

1. Build item 7. `Line` asks the owners through its `Song`. Delete the three public `checkTerminalPolicyFor…` methods of `Song`.

## ✅ Phase 8: The line width

**Status:** Complete  <br>
**Recommended model/effort:** Sonnet, medium effort — a decided parameter and deletions along the load route

### Tasks

1. Build item 6. `new Song(Ss lineWidth)` and the load route carry the width. Delete `Song.defaultLineWidthProvider`, its setter, and the call in `SongScribe.buildMainWindow`. `dom` must not import `layout`: `PackageDependencyTest` forbids it, so the callers pass `PageModel.getDefaultLineWidthSs()`.
2. Build the line width part of item 16. `Song.setLineWidthSs` becomes a load-time write that records nothing. Delete `LayoutField.LINE_WIDTH_SS`, its arm in `MutationReplayer` and `ScoreView.updatePageLayout`. Its two callers call `relayoutPage`. Keep `LayoutChange` and `LayoutField.ROW_HEIGHT_ADJUSTMENT_SS`.
3. Keep the setters of the footnotes, the row height and the three lyric texts, with their records.
4. Correct `specs/184b-page-setup.md`: the song receives its page setup as a constructor parameter, and a load receives the default page setup on the same route. Remove the steps of the spec that this phase makes unnecessary.

## ✅ Phase 9: The active script

**Status:** Complete  <br>
**Recommended model/effort:** Opus, medium effort — moves state from the song to the view, with readers in layout and lint

### Tasks

1. Build the active script part of item 16. `ScoreView` owns the script. Layout, the lyric editor, `MissingLyricCheck` and `Song.getLyricsText` receive it. Keep `ActiveScriptDidChangeNotification`, which the setter of the view posts. The setter has no caller until the planned control exists, and it stays for that control. `MissingLyricCheckTest` passes the script to the check. Correct `guides/concepts/lyrics.md`.

## ✅ Phase 10: The view owns the linter

**Status:** Complete  <br>
**Recommended model/effort:** Opus, medium effort — the report is computed on demand, so when it goes stale is a decision

### Tasks

1. Read `guides/subsystems/lint.md`. Build item 4. `Linter.getReport` lints again when the revision of the song or the active script of the view is not the one of its last report.
2. Rewrite the second rule of `guides/subsystems/lint.md`, as item 4 states.

## ✅ Phase 11: The attribution block is a value

**Status:** Complete  <br>
**Recommended model/effort:** Opus, medium effort — moves a drawn block out of the element hierarchy and its keyed layout

### Tasks

1. Build item 15. Delete the class `dom/Attribution.java`. `Song` holds the Y offset, and its setter records nothing.
2. `DecorationLayouts.Builder.applyUserOffsets` moves the attribution block by the offset of the song. `VerticalStackingCalculator.calculateContentAboveStaffSs` reads the moved layout.

## ✅ Phase 12: The date types

**Status:** Complete  <br>
**Recommended model/effort:** Opus, medium effort — a sealed type over java.time, and a boundary that converts text

### Tasks

1. Build the types of item 13. The records of `PartialDate` hold `java.time.Year`, `java.time.YearMonth` and `java.time.LocalDate`. `isoDate` writes a year with four digits. `parseIsoDate` moves to `PartialDate` and refuses a date that does not exist. Delete `DateUtils`.
2. One map from `java.time.Month` to its string key replaces `AttributionFormatter.MONTH_KEYS` and the twelve month constants of `SongSettingsDateInputRow.MonthChoice`.
3. `SongIO.DocumentReader` converts the text of a year at the file, for the `<year>` element and for `parseLegacyDateLine`. A text that is not a year of four digits gives no date. A day that the month does not have is dropped, and the year and the month stay.
4. `SongIO.DocumentReader` reports each dropped year and each dropped day of the music date in the load, with one new `ChangeHeading`, as `guides/subsystems/change-report.md` states. `SongIO.DocumentReader.parseLyricsDate` keeps its `LoadWarning`.
5. `HeaderMapper.parsedDateOr` still treats a malformed date as absent, and a date that does not exist is now one. A saved file can hold such a date, because the dialog accepted 31 February. So `HeaderMapper` reports each date that it drops, for both fields, under the same `ChangeHeading`.
6. `SongSettingsDateInputRow.getDate` reads the text of the year field while the user types. A text that is not a year of four digits gives `EmptyDate`, so that the preview shows no date until the year is complete.
7. Add a parameterized unit test for the conversion in the legacy reader, with these texts and results: `January 4, 2006` gives the full date, `January 2006` gives the year and the month, `1995` gives the year, `February 31, 1983` gives February 1983 and a report, `Spring, 1971` gives no date and a report.

## ✅ Phase 13: The song metadata holds the attribution

**Status:** Complete  <br>
**Recommended model/effort:** Opus, medium effort — splits a record of eleven components and moves the operations of `Song`

### Tasks

1. Build item 14, except for the rename of `SongAttribution`. `LyricsSource` and `Script` become top-level types in `dom`, and `SRI_CHINMOY` moves to `SongAttribution`.

## ✅ Phase 14: The metadata getters and the rename

**Status:** Complete  <br>
**Recommended model/effort:** Sonnet, low effort — call-site updates and one IDE rename

### Tasks

1. Delete the eleven getters of `Song` that forward to the metadata. Their readers call `song.getMetadata()`.
2. Confirm that no class `songscribe.dom.Attribution` exists. Rename `SongAttribution` to `Attribution` with `ide_refactor_rename` and `relatedRenamingStrategy: "none"`, first with `dryRun: true`. Rename the test class `SongAttributionTest` to `AttributionTest`.
3. The rename also changes Markdown. Run `git add -A` directly before the rename. After it, list the changed files with `git diff --name-only -- plans specs` and restore each one with `git restore -- <path>`, which takes the text from the index. The new name is correct in `guides/`.

## ✅ Phase 15: The year range of a person

**Status:** Complete  <br>
**Recommended model/effort:** Opus, medium effort — one domain rule that follows a name, asked by two readers and a dialog

### Tasks

1. Read `guides/conventions/dialogs.md`, `bindings.md`, `option-dialogs.md` and `strings.md` in `guides/conventions/`, and `guides/subsystems/change-report.md`. Build the year range of item 13.
2. Add one enum in `dom` that states the range of years for a person: 1942 to 2007 when the normalized name equals `Attribution.SRI_CHINMOY`, and 1000 to 9999 for every other name. A name that holds Sri Chinmoy and a second person is another name, as in `Attribution.connectorFor`. It answers its first and its last year, and whether a `PartialDate` is in the range. A date that is absent is in every range. It is the one statement of the rule, and the next tasks ask it.
3. `SongIO.DocumentReader.finishBuild` and `HeaderMapper.applyHeadMetadata` drop a date whose year is out of the range of its person, when both names are known. The composer decides for the music date. The lyricist, as `Attribution.resolveLyricist` answers it, decides for the words date. Each dropped date is reported under the `ChangeHeading` that the readers use for a date that they cannot read. Both readers call one shared function.
4. In `SongSettingsAttributionTab`, the music row takes the range of the composer, and the words row takes the range of the lyricist. The binding that enables the month and the day asks the same range. `NumericTextField` and `NumericRangeVerifier` ask for their `NumericRange` each time they check a text. Their other callers pass a fixed range, as today.
5. A typed year out of range keeps the present warning and keeps the focus in the year field.
6. Give the composer field and the lyricist field an `InputVerifier`. `StandardDialog` asks the verifier of the focused field when OK is clicked and when Enter is pressed, and Cancel does not ask it. The verifier normalizes the text of the field and asks for the range of that name.
7. When the year of that person's date is out of the range, the verifier shows a warning that names the range and says that the date was cleared, and it clears the year, the month and the day of that row. It refuses the focus change only when the target is the default button of the root pane, so that the dialog stays open on OK and on Enter, and Tab moves on. A second OK saves the song with no date.
8. The verifier of the composer also checks the words row when the lyricist is blank, because the lyricist then takes the composer. One change that clears both dates shows one warning.
9. `populate` sets the names before the dates, so that each year is read with the range of its person.
10. The list of days follows the month and the year, so that no day is offered that the month does not have. When the month or the year changes and the chosen day does not exist there, the day becomes empty.
11. Add a unit test for the enum, with one table: `Sri Chinmoy` gives 1942 to 2007. `Swami Vivekananda` and `Sri Chinmoy and Tagore` give 1000 to 9999.
12. Add a unit test for the load, with one table of cases for each reader. Music by Sri Chinmoy from 2015 loses its date and gives one report entry. Words by Swami Vivekananda from 1895 with music by Sri Chinmoy from 1997 keep both dates and give no entry.

## ✅ Phase 16: Compile and test gate

**Status:** Complete  <br>
**Recommended model/effort:** Opus, medium effort — a compile error here can be a call site that the design did not account for

### Tasks

1. Run `./scripts/compile.sh --test`. Correct each error in the direction that the items state. Do not restore a deleted member. When an error shows a case that no item covers, stop and report it.
2. Confirm with a reference search that none of these names exists in either tree: `Replay`, `FontTarget`, `DateUtils`, `SongMetadataDidChangeNotification`, `LayoutDidChangeNotification`, `setDefaultLineWidthProvider`, `startingKeyBefore`, `isValidSongTerminal`, `withoutMutationTrackingResult`, `getLinter` on `Song`.
3. Correct the membership lists and the rules in `guides/subsystems/` that name a type that this plan deleted, renamed or added.
4. Run `./scripts/test.sh` with the unit test classes that cover the changes, and no others. Start from the table *Tests* in `findings-1-2.md`, and add each unit test class that this plan changed (`git diff --name-only HEAD -- src/test`), without the classes under `e2e`. Add `PackageDependencyTest`. Correct each failure.
