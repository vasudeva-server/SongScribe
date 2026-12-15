# Findings of `/check 4fa21eb5`

- **Status:** Approved
- **Scope:** `4fa21eb5`, the commit 4fa21eb5 ("test: make e2e tests granular and independent"), judged in the working tree
- **Diagnosis agent:** a79abde8a6079fd5b
- **Confirming agent:** a7cf1ac8fa28463c6

The commit rewrote the end-to-end (e2e) tests, which run the real application with a real mouse and keyboard. A *driver* is a helper object that such a test holds and asks to do something: click, open a dialog, read the score. A *fixture* is a saved song file that a test loads. The *event thread* is the one thread on which Swing, the window toolkit, permits work on windows and on the song.

A class with no directory is an e2e test or a driver in `src/test/java/songscribe/e2e/`, or a production class that the IDE finds by its name.

Rules for every fix:

- Make the fixes in the order of this file. A fix names each symbol as it is before the first fix. When a symbol is not there, look for the earlier fix that renamed, moved or deleted it.
- Change an existing contract only where the fix says **Contract change**.
- Do not run an e2e test. Do not compile: the final check does that.
- Read `.claude/rules/ide.md` first. Before a change to a test, read `guides/conventions/testing-common.md`, and `testing-e2e.md` or `testing-unit.md` beside it. Before a change to a Javadoc, read `.claude/rules/contracts.md`.
- After a rename with the IDE, read the changes in `plans/` and `guides/`. Restore each sentence of this file that the rename changed.

## ✅ Fix 22: Delete the finished plan of the test rewrite

**Agent:** sonnet, low

Delete `plans/875-test-improvements.md`. All its phases are complete, its table of driver members becomes false with the fixes below, and a rename would rewrite it. Search `plans/` and `guides/` for a link to it, and remove each one.

**Result:** The finished plan `plans/875-test-improvements.md` is deleted. Nothing in `plans/`, `guides/` or `.claude/` linked to it, so no link needed removal.

## ✅ Fix 1: Build the title of "Take" from words, not from a text

**Agent:** opus, medium

`Song.getLyricsText` writes the lyrics into one text, and `SongMetadata.titleFromLyrics` parses it. The result loses a last digit, keeps or drops closing punctuation by accident, joins the words "me" (a melisma) and "you", and splits a word that crosses a line break.

Replace both methods:

- `Song.lyricWords(Script)` answers the words of the lyrics as a list of texts, in song order. A word joins its syllables across the notes and the line breaks between them. The end of each syllable (`SyllableEnd`) states whether its word continues. A carrier, which is a note with no syllable of its own, adds nothing. A compound is one word and keeps its hyphen: "self-giving".
- `SongMetadata.titleFromLyricWords(List<String> words, int maxWords)` joins the first `maxWords` words with one space. Each word after the first starts with a capital, and so does each part of a compound after its first part: "self-giving love" becomes "self-Giving Love". Then it drops the closing characters that join to what follows or end a plain sentence: comma, semicolon, colon, hyphen, dash, period and ellipsis. It drops all of them at the end, also when no more words follow. It keeps "?", "!", a closing quotation mark or bracket, letters with their accents, and digits. The type `SongTitle` does not exist yet, so the method is on `SongMetadata`.

Change `LyricsContext` to hold the list of words in place of the text. `SongSettingsController.read` fills it. `SongSettingsTitleTab` enables the Take button when there is a word, and `takeTitleFromLyrics` calls the new method. Correct the comment in `takeTitleFromLyrics` about lyrics that are all underscores, because no words are then in the list. Delete `getLyricsText` and `titleFromLyrics`.

**Contract change.** The contract of `titleFromLyrics` goes with the method. `titleFromLyricWords` gets a full contract that states the rules above, that the result is not normalized, and that `maxWords` is at least 1. `lyricWords` gets a full contract that states what one word is. The `text` parameter of `LyricsContext` becomes the words, empty when the song has no lyrics.

**Tests to add.** Unit tests in `songscribe.dom`, from these contracts. For `lyricWords`: one word, a melisma before another word, a word across a line break, a compound, no lyrics. `LyricNotes` arranges the syllables. For `titleFromLyricWords`, in `SongMetadataTest`: fewer and more words than the limit, one word, a compound that counts as one word, no words, and a last word that ends in a letter, a digit, each dropped mark, an ellipsis, and each kept mark.

**The plan of design pass 12e.** In `plans/design-pass-12e/findings-3.md`, change item 16 to state this structure: the owner is `SongMetadata` until item 14 adds `SongTitle`, the closing-character rule is the one above, and a compound is one word. Remove its question about the count. Remove the defect "A title taken from the lyrics joins or splits words" from the list at the end.

Read `guides/subsystems/lyrics.md` and `guides/concepts/lyrics.md`.

**Result:** The Take button in Song Settings makes a title from the first words of the lyrics. Before, the program wrote all the lyrics into one text with marks between the syllables, and then read that text again to find the words. That second step got some words wrong: "me", held over several notes, and "you" became "meyou", and "beloved" across a line break became "be Loved". Now the song gives a list of its words, and the title joins the first ones. "Self-giving" counts as one word. A comma, a period or a similar mark at the end of the title goes, and a question mark, a closing quotation mark or a digit stays. `SongLyricWordsTest` (new) and `SongMetadataTest` check these rules. They are not compiled or run yet, because the final check does that.

Four details go beyond the section. A word that opens with a quotation mark gets its capital on the first letter after the mark, so “love” becomes “Love”. Spaces before or between the dropped marks at the end go with them. Lyrics that hold only dropped marks, such as "…", still give an empty title, so the comment in `takeTitleFromLyrics` now names that case. In `plans/design-pass-12e/record.md`, the list of work that is left no longer names the defect of item 16, because that defect is gone from `findings-3.md`.

## ✅ Fix 32: Assert the exact title that "Take" gives

**Agent:** sonnet, low

`SongSettingsDialogTest.testTakeFillsTheTitleFromTheLyricsAndChangesThePreview` checks only that the title changed, so an empty or wrong title passes. Assert the exact title that the lyrics of the fixture `long-last-syllable` give by the rules of fix 1. Read the syllables from `src/test/resources/fixtures/long-last-syllable.musicxml`. The check of the preview stays.

**Result:** The test only checked that the title changed. It now also requires the title to be exactly "ing", the one syllable of the fixture; the first word of a title keeps its case. The preview check is unchanged. The e2e method `SongSettingsDialogTest.testTakeFillsTheTitleFromTheLyricsAndChangesThePreview` is changed, so the main session must run it.

## ✅ Fix 27: Measure the hold of the mouse button by the time of the mouse events

**Agent:** sonnet, medium

`GraceModeManager` decides between a click and a drag by how long the button was held. It reads the clock when it handles each event. When the application is busy between two events, a quick click with a small movement counts as a drag, and the grace note is removed.

Use the time that each event carries, `MouseEvent.getWhen()`, at all three places: where `enterGraceNote` sets `mouseDownTime`, in `mouseReleased`, and in `mouseDragged`. The same expression decides in the last two, so give it one private method that takes the event. Pass in no clock.

`GraceEntryTest.holdForADrag` stays as it is. Its wait is the gesture: it holds the button as a user does.

**Result:** Before, a quick click could count as a drag if the application was busy between the press and the release, because the hold was measured by the clock when each event was handled, and the grace note was then removed. Now the hold is measured by the time the events carry (`MouseEvent.getWhen()`), through one private method `isHeldForDrag(MouseEvent)` used by `mouseReleased` and `mouseDragged`; `enterGraceNote` records `e.getWhen()`. A delay in handling no longer changes the outcome. No test changed.

## ✅ Fix 52: State the hold time of a drag in the contract

**Agent:** sonnet, low

`GraceModeManager.MIN_DRAG_MILLIS` is public, and `GraceEntryTest.holdForADrag` reads it, but no Javadoc names it. Fix 27 makes the sentence below true.

**Contract change.** Add to the class Javadoc of `GraceModeManager`: "A press held for less than {@value #MIN_DRAG_MILLIS} ms is a click, however far the mouse moves. Only a press held for at least that time can remove or connect the grace note." The constant stays public and gets no Javadoc of its own. The test does not change.

**Result:** The hold time of 500 ms that separates a click from a drag was in the code and the test but in no contract. The class Javadoc of `GraceModeManager` now says that a press shorter than that time is a click however far the mouse moves, and that only a longer press can remove or connect the grace note. The sentence is as the section gives it. No code or test changed.

## ✅ Fix 6: Move the rule for tempo changes and beat changes to the document model

**Agent:** opus, medium

`SelectionCoordinator.canHoldMetronomeMark` holds the whole rule for which note takes a tempo change or a beat change. The rule is a fact about a song and one element, and no unit test can reach it there.

- Give `Line` two questions that take the index of an element: whether it takes a tempo change, and whether it takes a beat change. One private method of `Line` holds the rule that both share.
- `SelectionCoordinator.canChangeTempo` and `canChangeBeat` find the single selected element and ask its line. They answer false when there is none. Delete `canHoldMetronomeMark`.
- `LineSpans.forbidsMetronomeMarkAt` stops being public.
- In `guides/subsystems/song-tempo.md`, the rule that names `LineSpans.forbidsMetronomeMarkAt` names the two new questions. The rule "Add no other first-element guard to the document model" stays as it is: the new methods answer a question of a command and refuse no edit.

**Contract change.** The Javadocs of `canChangeTempo` and `canChangeBeat` move to the two methods of `Line`, with the same promises. On `SelectionCoordinator` nothing is left of them.

**Tests.** Add one parameterized unit test in `songscribe.dom` for the two questions: the song's first element, a bare note, a note that holds a tempo change, a note that holds a beat change, the first note of a tuplet, a later note of a tuplet that holds no mark, and a later note that holds each mark. In `MetronomeCommandsTest`, delete `testTheFirstNoteOfTheSongDisablesBothCommands`, `testATupletEnablesANewMarkOnItsFirstNoteOnlyAndKeepsTheCommandOfAMarkItHolds`, the method `tupletNotes` and each constant and import that only they use. `testAddingOneMarkDisablesTheOthersCommandAtOnceAndUndoEnablesIt` stays. Shorten the class Javadoc to what it proves.

Read `guides/subsystems/song-tempo.md` and `guides/subsystems/span-invalidation.md`.

**Result:** The class that tracks the selection in the window decided which note takes a tempo change or a beat change, so only a test that runs the whole application could check the rule. Now a line of the song decides it. `Line.takesTempoChangeAt` and `Line.takesBeatChangeAt` take the index of an element and answer yes or no, and their Javadocs hold the promises that were on the selection class. That class now finds the one selected element and asks its line, and it answers no when there is no single selected element. The rule itself did not change, so the two commands are available on the same notes as before. The guide to the song tempo names the two new methods.

The new unit test `LineMetronomeMarkTest` checks the eight cases of the section without a window. The two e2e tests that checked them by mouse are deleted. `MetronomeCommandsTest` keeps the one test that a new mark disables the other command at once and that Undo enables it again.

One change is not in the section: three note positions in `AttachmentDialogDriver` (`BARE_TRIPLET_START`, `BEAT_CHANGE_NOTE` and `TEMPO_CHANGE_NOTE`) are now private, because only the deleted tests read them from outside.

## ✅ Fix 5: Open MIDI when the e2e application starts

**Agent:** opus, medium

`AppDriver.initMainFrame` builds the main window and does not open MIDI. Play is then disabled for that reason alone, so what a test sees depends on the class that ran before it.

- In `initMainFrame`, call `MidiController.openMidiAsync()` before the window is built, as `MainFrame.main` does. After the window is built, wait for the result with a time limit, and fail when the time ends or `MidiController.isAvailable()` is false. Move the time limit constant from `PlaybackDriver`.
- Delete `PlaybackDriver.openMidi` and its three calls. In `CommandsAfterPlaybackTest` that deletes `openMidiForPlayback`. The other two are in `PreferencesDialogTest.testTheInstrumentsTabShowsTheStoredInstrumentSelectedAndScrolledIntoView` and `LyricEditorAcrossLineBreakTest.testBothLinesHighlightEachNoteOfAMelismaAcrossTheBreakWhilePlaying`. Remove each driver field and `throws` clause that is then not necessary, and change the class Javadoc of `PlaybackDriver`.
- In `PlayBlockedByLintTest.testBalancedRepeatsGiveThePlayTooltip`, assert also that Play is enabled. Remove from the Javadoc of `playWithRepeats` the claim that the test JVM has no MIDI.

Do not repeat the other steps of `MainFrame.main` in the driver. None of them decides whether a command is enabled.

Read `guides/conventions/singletons.md` only if you change how `MidiController` is reached.

**Result:** The e2e tests started the application without MIDI, the part that plays sound. Play was then disabled until one of three tests opened MIDI, so the order of the tests decided whether Play could be used. Now MIDI opens when the application starts, as it does for a user, and it is open before the first test begins. If it does not open within 30 seconds, the run fails at the start and the message says so. The three tests no longer open it themselves.

The test of a song with balanced repeats now also checks that Play is enabled. Before, it checked only the tooltip, so it passed while Play was disabled. In practice, every e2e test now runs with sound available, so a test that inserts or selects a note can be heard.

Two small things are not in the section. The test of unbalanced repeats reads the state of Play through the same driver method as the new check. The Javadoc of `AppDriver` now says that MIDI is open.

## ✅ Fix 3: Open a dialog from a menu command through one operation

**Agent:** opus, medium

Five callers find a Swing menu item themselves, check it, and pass its click to `DialogDriver`, because a command that opens a blocking dialog returns only when the dialog closes. The copies already report a missing item differently.

- `AppDriver` gets one operation that finds a menu item, fails at once with the description when there is none, and answers the click as a `Runnable` to queue. It has two forms, as `clickMenuItem` has: for an action, and for a description with a test on the item. `clickMenuItem` uses it too.
- `DialogDriver` gets "run this menu command and wait for a dialog of this class" and "run this menu command and wait for the alert". Each has the same two forms. `awaitDialog(Runnable, Class)` and `awaitAlert(Runnable)` stay, for a button in a dialog, a key, and the close of a window.
- Use the new operations in `DialogDriver.openSongSettings`, `AttachmentDialogDriver.openDialog`, `StartingMarkPromptTest.deleteTheFirstNote`, `SaveBlockedByLintTest.confirmationOf` and `SavedPositionTest.testRevertToSavedAfterASaveAndALaterEditBringsBackTheSavedSong`.
- Give `AppDriver` two questions: whether the menu item of an action is checked, for `MessagesPanelToggleTest.assertControlsFollow`, and whether a menu item is enabled, for `SavedPositionTest.canRevert`.
- In `PreferencesDialogTest`, delete `invokeFromTheMenu`. Its one caller runs `Actions.PREFERENCES_ACTION.open()` on the event thread, as `openPreferences` does. On macOS the menu that `AppDriver` searches has no item for that window.
- Delete `findMenuItemForAction`. `findMenuItem` becomes private. Its recursion over the menu elements stays, and its nullable `parent` parameter goes.

Read `guides/conventions/dialogs.md` and `guides/conventions/option-dialogs.md`.

**Result:** Before, each test that opened a dialog from a menu searched the menu for the item, checked that the item was there, and queued the click itself. Three of the five did the search inside the queued click, so a missing item failed on the event thread. Now a test names the command and the dialog, with `DialogDriver.awaitDialogFromMenu` or `awaitAlertFromMenu`, and the driver does the rest. When the menu has no such item, the test stops at once, and the failure names the item.

- `AppDriver.menuItemClick` finds the item and answers its click, and `clickMenuItem` uses it. `AppDriver.isMenuItemChecked` and `isMenuItemEnabled` answer the two questions. No test can reach a menu item itself through `AppDriver` any more.
- The form of `awaitDialogFromMenu` that takes a description and a test on the item has no caller yet. It is there because the fix asks for both forms. The two tests that need that form wait for an alert.
- The second opening of Preferences in `PreferencesDialogTest` now runs the action directly. The test did this already on macOS, so it checks the same thing as before.
- Added to the fix: one rule in `guides/conventions/testing-e2e.md`, and one paragraph in the Javadoc of `clickMenuItem`. Both say to run a command that opens a modal dialog through `DialogDriver`, because `clickMenuItem` does not return until the dialog closes.

## ✅ Fix 8: Send a key to a component in one place

**Agent:** opus, medium

`AppDriver.pressKey`, `DialogDriver.dispatchKey` and `LyricEditorDriver.pressEditorKey` each build a key press and a release. `DialogDriver.typeKey` and `LyricEditorDriver.typeNow` each build a typed character. The press methods take the key and its modifiers as two whole numbers, which a call can swap.

- `AppDriver` holds two operations that take the target component: one sends a press and a release of a `KeyStroke`, and one sends a typed character. Both run on the calling thread, which is the event thread. A test queues them when the key opens an alert, because the alert holds the thread until it closes. State this in their Javadoc.
- `pressKey`, `pressEditorKey`, `dispatchKey`, `typeKey` and `typeNow` keep their targets and call these two. The first three take a `KeyStroke`. `pressShortcut` passes the one that it has.
- Change every caller. Add no new type.
- Keep the Javadoc of `pressKey` that gives the reason for the logical key code.

**Result:** Three drivers each built their own keyboard events: one for the score, one for a text field of a dialog and one for the lyric editor. Two of them also took a key and its modifiers (Shift, Command) as two whole numbers, and a call that swapped the two would compile and press the wrong key. Now `AppDriver.sendKey` sends every key press with its release, and `AppDriver.sendCharacter` sends every typed character. The five methods that tests call still choose where the key goes, and they pass it to these two. A test now gives the key as one `KeyStroke`, so no driver method takes the two numbers. The tests make the `KeyStroke` with `KeyStroke.getKeyStroke`, the method of Swing, and that method still takes the key and the modifiers as two whole numbers. The tests press the same keys on the same components as before. The Javadocs of the two new methods say that they run on the event thread, and that a key that opens an alert must be queued.

## ✅ Fix 9: Make a double-click one call

**Agent:** sonnet, low

Add `AppDriver.doubleClickAt(Point)` beside `clickAt`. It clicks twice with the robot and then waits with `pause()`, as `clickAt` does. `DOUBLE_CLICK` becomes private.

Use it in `AttachmentDialogDriver.openSongTempo`, `KeyChangeDriver.doubleClickToOpen`, `AttributionBlockTest.testADoubleClickOnTheBlockOpensTheAttributionTab`, `AnnotationOffsetSurvivesUndoTest.testAHandPlacedAnnotationEditedInTheDialogKeepsItsOffsetAndStaysSelected`, `SongTempoDialogTest.testInEditModeADoubleClickOnTheMarkEntersANoteAndOpensNoDialog`, `MessagesPanelMarksTest.testADoubleClickOnTheMarkOpensTheLyricEditorOnThatNote` and `SongSettingsDialogTest.testDoubleClickingATitleOpensTheTitleTabWithTheCaretInThatTitlesField`. The last one passes the screen position of the center of its component. Remove each wait after a call that the new method makes.

**Result:** Each of the seven double-clicks used to call the robot with the click count `DOUBLE_CLICK` and then wait in its own way, or not at all. Now they call `AppDriver.doubleClickAt(Point)`, which double-clicks and then calls `pause()`, as `clickAt` does. `DOUBLE_CLICK` is private. The waits after the call are gone from `SongTempoDialogTest` (`waitForIdle`) and `MessagesPanelMarksTest` (`pause`). `SongSettingsDialogTest` computes the screen center of its component on the event thread and passes that point. Nothing was compiled or run; the final check does that.

## ✅ Fix 2: End a pending entry before the song is saved or replaced

**Agent:** opus, medium

An open lyric editor, a grace note that waits for its main note, and a placement that waits for a click all survive a change of the song. A syllable that is still in the editor is lost with no save question on New, Open, Open Recent and Quit. A file opened from the Finder, or Quit, during grace entry can write the waiting grace note to the file, or leave most commands disabled on the next song.

Make the end of a pending entry one operation of `ScoreView`, in two forms:

- **Finish** commits the lyric as a loss of focus does, removes a waiting grace note with no undo step, and cancels a waiting placement. It answers whether the entry ended. When the lyric does not fit the line, the editor stays open and shows its alert, as a loss of focus does, and the answer is false.
- **Cancel** discards all three and records nothing.

Where to call them:

- `MainFrame.showSaveDialog`, `save` and `saveAs` call *finish* first, and answer false when it answers false. In `showSaveDialog` the call is before the question whether the song is modified. In `save` and `saveAs` it is before `saveIsAllowed`, because a lyric changes the lint report that it reads.
- `ScoreView.setDocument` calls *cancel* beside `PlaybackController.stop()`, while the old document is still in place, because the removal of the grace note changes the old song.

`LyricEditor` and `GraceModeManager` each get the operation that `ScoreView` needs. In `LyricEditor`, `commitAndDismiss` and `LyricFocusDelegate.focusLost` already repeat one sequence: share it with the new operation, and keep what differs between the two. `InsertionPointMode.cancel` exists. `MainFrame.cancelPendingPlacement` stays for the move to the background.

Delete `ScoreDriver.endPendingEntry`.

**Tests to add**, both e2e:

- In `LyricEditorCommitTest`: on a song with no other change, type a syllable, choose New, and expect the save question. Answer "Don't Save", so that the test leaves no file. Use the operation of fix 3 that waits for an alert.
- In `GraceEntryTest`: place a grace note with no main note, open a file with `AppDriver.openFile`, and expect grace entry to be over and a command that grace entry disables to be enabled on the new song. Answer the save question if one shows, and restore the current file with `AppDriver.forgetCurrentFile`.

Read `guides/subsystems/lyrics.md`, `guides/subsystems/undo.md`, `guides/conventions/messages.md` and `guides/subsystems/score-view.md`.

**Result:** Before, a syllable that was still in the lyric editor was lost without a question on New, Open and Quit, and a grace note that waited for its main note could be saved or could leave commands disabled on the next song. Now New, Open, Open Recent, Quit, Save and Save As first end what the user had started: the syllable is written to the song, the waiting grace note is removed, and a waiting placement is canceled. The question whether to save comes after that, so it counts the syllable. When the syllable does not fit on the line, the user sees the alert, the editor stays open, and the command stops. When the score gets another song in any other way, such as Revert to Saved, all three are discarded.

- The two operations are `ScoreView.finishPendingEntry` and `ScoreView.cancelPendingEntry`. `ScoreDriver.endPendingEntry` is deleted, because `setDocument` now does that work for the application and for the tests.
- Added to the fix: the Enter key in the lyric editor held a third copy of the shared sequence, so it now uses the same operation (`LyricEditor.finish`).
- Changed beyond the fix: the editor watches for a mouse click outside itself. It used to stop watching at the first such click and start again when the lyric did not fit. The click on OK in the alert could stop it for good, so that a later click on the score did not close the editor. Now it watches until the editor closes.
- Comments in `SaveAction`, `QuitAction` and `CloseWindowAction` said that these commands are off during grace entry because a save would write the waiting grace note. That is no longer the reason, so they now say that the command would remove it. The commands are still off.
- The new test in `GraceEntryTest` answers no save question, because a waiting grace note does not make the song modified, so none shows.
- The IDE shows no error in the changed files that it inspected. Nothing was compiled or run; the final check does that.

## ✅ Fix 4: Let the application lay out the lines

**Agent:** opus, medium

The drivers discard a line's layout and force a repaint before each read, because the guide says that nothing else does it. That is false: the application discards the layout of each line that an edit reaches, and `LineComponent.requireLayoutResult()` lays a line out when that is necessary and is never null.

- Every driver and test reads a layout through `requireLayoutResult()`. `ScoreDriver.layoutResultOf` uses it and is never null. This covers `ScoreDriver`, `HitRegionDriver.regionBoundsSsOnEventThread`, `MessagesPanelDriver.markBoundsOnScreen` and `missingLyricScreenPoint`, and `MessagesPanelMarksTest.elementXs` and `barHasColor`.
- Delete `performLayout`, `layOutEveryLine` and `freshLayoutOf`, with every call. A caller of `freshLayoutOf` calls `layoutResultOf`. Where a call was the only wait after a gesture, confirm that the gesture itself waits with `pause()`.
- `insertQuarterRestAt` then does not use its line number. Remove the parameter.
- In `insertionPoint` and `insertionPointBefore`, the position 0 for a missing layout goes.
- One private method of `ScoreDriver` answers the screen point at a horizontal position and a staff position of a line. `insertionPoint`, `staffHeaderPoint` and `insertionPointBefore` use it. `noteScreenPosition` uses the existing `elementHitRectSs`.
- Delete the rule "Force a layout for the affected line" from `guides/conventions/testing-e2e.md`.

Read `guides/subsystems/line-layout.md` and `guides/conventions/spatial-units.md`.

**Result:** Before, the tests threw away the layout of a line and painted the line again after almost every edit, so an edit after which the application itself forgot to do that could pass. Now no test or driver does this. Each one reads the layout through `LineComponent.requireLayoutResult()`, which is what the application does, so a test fails when the application keeps an old layout after an edit. `performLayout`, `layOutEveryLine` and `freshLayoutOf` are gone, and so is the rule in `testing-e2e.md`.

- Each gesture before a deleted call ends with `pause()`, with one exception. In `GraceEntryTest.testAGraceNoteWhoseHostHasNoRoomIsRemovedWithAnAlertAndNoUndoStep`, the click on OK was followed only by `waitForIdle()`, so a `pause()` takes the place of the deleted call.
- `insertionPoint` and `insertionPointBefore` no longer click at position 0 when a layout is missing. They and `staffHeaderPoint` get their point from the new private method `ScoreDriver.screenPointOnLine`. A second private method, `offsetFromElement`, holds the step that the two insertion points shared: a number of pixels to the left or right of an element. The horizontal position has the type `ViewPx`, so that a call cannot exchange it with the staff position.
- `LyricEditorAcrossLineBreakTest.testAMelismaExtendedBackAcrossALineBreakRedrawsTheLineBefore` no longer asserts that the first layout is not null, because it never is.
- `UndoDriver` does not use its `score` field now. The field and the constructor parameter stay, because fix 13 changes that constructor.

Nothing was compiled or run; the final check does that.

## ✅ Fix 15: Reduce the contracts of two setup helpers

**Agent:** sonnet, low

**Contract change.** No test derives from these two contracts, so neither may hold `@effects`.

- `ScoreDriver.newSong()`: "No dialog or alert shows when this is called. Afterwards the score is in edit mode with the quarter note selected, nothing is selected, and there is no undo step."
- `ScoreDriver.selectDuration`: "Nothing is selected on the score when this is called, because a duration chosen then goes to the selected elements. The toolbar button of `action` is enabled."

`loadFixture` and `newSong(File)` keep their reference to the start state of `newSong()`.

**Result:** The Javadocs of `ScoreDriver.newSong()` and `ScoreDriver.selectDuration` carried `@effects` clauses. They now state only the sentences given above, in prose. Nothing else changed. No compile or test was run.

## ✅ Fix 13: Give the undo driver one score, and make driver methods instance methods

**Agent:** sonnet, medium

- The constructor of `UndoDriver` takes the `ScoreDriver` only, and gets the `AppDriver` from it. Change every construction.
- These static methods read the application, so they become instance methods and ask the driver that they hold: in `UndoDriver`, all except `undoLabelOf`; `AppDriver.isEnabled`; `ScoreDriver.deselectSelection`; `MessagesPanelDriver.isMessagesPanelVisible`; `PlaybackDriver.isPlaying` and `awaitPlaying`. `UndoDriver` reaches the history through `ScoreDriver.scoreView()`, not through `MainFrame.getInstance()`.
- A test that now needs a driver object holds it in a `private final` field. A static helper of a test that calls such a method becomes an instance method.
- `assertOneUndoStep` calls `undo()`.

**Result:** `UndoDriver` was built from an `AppDriver` and a `ScoreDriver`, and its readers were static and reached the history through `MainFrame.getInstance()`. It is now built from the `ScoreDriver` alone, takes the application from it, and reads the history through `ScoreDriver.scoreView()`; `canUndo`, `isModified`, `undoLabel`, `title` and `assertUnmodified` are instance methods, and `assertOneUndoStep` calls `undo()`. `AppDriver.isEnabled`, `ScoreDriver.deselectSelection`, `MessagesPanelDriver.isMessagesPanelVisible`, `PlaybackDriver.isPlaying` and `awaitPlaying` are instance methods too. Every call site in the e2e tests now goes through a driver field; six test classes (`GraceEntryTest`, `GraceNoteSamePitchHostTest`, `RedundantTempoChangeTest`, `SaveBlockedByLintTest`, `SpeedRangeTest`, `UnchangedCommitKeepsTupletsTest`) and `UndoLabelTest` gained a `private final UndoDriver undo` field. Nothing was compiled, as the fix rules say; the IDE inspections of the sampled files show no errors.

## ✅ Fix 18: Give the remembered window title its own type

**Agent:** sonnet, medium

`UndoDriver.assertUnmodified(cleanTitle, description)` and `assertOneUndoStep(opKey, cleanTitle)` each take two texts, in unlike order, so a swapped call compiles. Add a small record for the title of the window of an unmodified document. `UndoDriver` answers it in place of the text that `title()` answers when a test remembers the clean title, and both assertions take it. `SavedPositionTest.requireClean` and `requireModified` take it too. Use fix 13's instance methods.

**Result:** The tests remembered the clean window title as a bare `String` and passed it, next to a second `String`, to `UndoDriver.assertUnmodified`, `assertOneUndoStep` and `SavedPositionTest.requireClean` and `requireModified`, so a swapped call compiled and failed only at run time. A new record `CleanTitle` now holds the remembered title. `UndoDriver.cleanTitle()` answers it, and `title()` is private. Both assertions take a `CleanTitle`, and the 17 tests that remembered the title call `cleanTitle()`. `StartingMarkPromptTest.assertUnchanged` takes it too. I added `assertTitleClean` and `assertTitleModified` to `UndoDriver`, so `SavedPositionTest` no longer reads the raw title. Nothing was compiled.

## ✅ Fix 12: Pass a place in the song as one value

**Agent:** opus, medium

Driver methods take a line number, an element number and a staff position as loose whole numbers, and a swapped call compiles. `HitRegionDriver` and `AttachmentDialogDriver` take only an element number and always use the first line. Use the two types that production has: `ElementLocation` (`songscribe.dom`) for a line and an element, and `StaffPosition` (`songscribe.engraving`) for a staff position. Add no new type.

- `ScoreDriver`: `selectNote`, `noteScreenPosition`, `insertionPoint`, `insertionPointBefore`, `midpoint`, `elementBoundsInView`. `MIDDLE_STAFF_LINE` and the staff positions of `buildNotes` become `StaffPosition` values.
- `LyricEditorDriver`: `openLyricEditorOn`, `assertEditorOn`, `notationOn`.
- `KeyChangeDriver`: `openOnKeyChange`, `openAtNewPosition`.
- `HitRegionDriver`: `attachmentTarget`, `articulationTarget` and `slideTarget` take an `ElementLocation`. `selectDecoration`, `screenPointOf` and `regionBoundsSs` take the line of the target. Change the class Javadoc, which limits the driver to the first line.
- `AttachmentDialogDriver`: `openDialog` and `valueAt`.

A method that takes one line number alone keeps it. Change every caller.

Read `guides/conventions/spatial-units.md`.

**Result:** A test told a driver where to click with two or three loose whole numbers, for example "line 0, element 1, staff position 2", and a call with two of them swapped compiled and clicked the wrong place. Each listed driver method now takes an `ElementLocation` for an element and a `StaffPosition` for a height on the staff, so a call that swaps them does not compile. The line and the element can still be swapped where an `ElementLocation` is built, which most tests now do once, in a named constant. The drivers for attachments and for hit regions can now work on any line, not only the first. `midpoint` takes two `ElementLocation` values. I made four changes that the section does not name, because each left the same loose numbers in use. `MessagesPanelDriver.missingLyricScreenPoint` takes an `ElementLocation`. `DialogCase.carrierIndex` and `bareIndex` are now `carrier` and `bare`, both `ElementLocation` values. The constants of the drivers and tests that name one note of a fixture are `ElementLocation` values; those whose name ended in `_INDEX` now end in `_NOTE`, such as `SpeedRangeTest.TEMPO_CHANGE_NOTE`. The private helpers of the tests that took a line and an element take one `ElementLocation`. `KeyChangeDriver` keeps its line and element numbers apart, because tests combine the same element number with more than one line. No test checks anything different. Nothing was compiled; the IDE inspections of every changed file show no errors.

## ✅ Fix 10: Give the fixtures one home

**Agent:** opus, medium

Each e2e class names its fixtures with text constants of its own and describes the song again. Six fixtures are declared in two or three classes, and `MANY_LINES_FIXTURE` means two different songs.

- Add the enum `SongFixture` to the e2e package, with one value for each song that an e2e class loads. Find them through the references of `ScoreDriver.loadFixture`, `Fixtures.load` and `Fixtures.file` in that package. Each value holds its file name and the positions in it that tests use, as `ElementLocation` values (fix 12). Its Javadoc describes the song once.
- `ScoreDriver.loadFixture` takes a `SongFixture`. A call to `Fixtures` in the package passes the file name of the enum value.
- Delete the text constants and their descriptions from `ScoreDriver`, `AttachmentDialogDriver`, `KeyChangeDriver` and the test classes, and each position constant that the enum now holds. Where two classes describe one fixture differently, read the file in `src/test/resources/fixtures/` and write what is true.
- The class Javadoc of `KeyChangeDriver` describes its fixture. Move that text to the enum value.

`Fixtures` stays as it is, because unit tests use it too.

**Result:** Each test class named its songs with its own text constants, described them again, and counted out for itself which note of the song it acts on. Two classes could describe one song differently, and one name could mean two songs. The new enum `SongFixture` holds all 34 songs that the e2e tests load. Each value has one description, checked against the file, and the named places in the song that tests use. A test asks for a place by name, for example `SongFixture.DECORATED_NOTES.at(Place.FERMATA_NOTE)`. If the song has no place of that name, the call fails at once and names the song and the place, so a test can no longer act silently on the wrong note of a song.

- Three old descriptions were wrong or incomplete. `lint-mark-of-each-kind` has two notes after the repeat, not one. The "slow section" of `slow-section-before-doubling` is faster than the start of that song, so the description now says only that the second note has a tempo change. `SpeedRangeTest` called the third note of `halving-beat-change` bare, but that note carries the beat change, and its name now says so.
- Three kinds of number stay outside the enum, because they are not places in the song as it loads: line numbers alone, such as `KeyChangeDriver.SECOND_LINE`; places that exist only after an edit, such as `GraceEntryTest.PAIR_BEHIND_A_NEW_GRACE_NOTE`; and places that a test computes while it runs.
- I added a rule to `guides/conventions/testing-e2e.md`, which the section does not name: a test takes a fixture and its places from `SongFixture`.

No test checks anything different. Nothing was compiled; the IDE inspections of every changed file show no errors.

## ✅ Fix 11: Separate the kind of attachment from the fixture that carries one

**Agent:** opus, medium

`AttachmentDialogDriver.DialogCase` has ten parts: seven describe a kind of mark and its dialog, and three describe one fixture. `StartingMarkPromptTest.MarkCase` wraps it to give it another fixture, so one object names two songs.

- `DialogCase` keeps the kind: its description, its action, its dialog class, how to read the value, how to change a control, and its two undo-label keys as a small record with the parts `add` and `change`.
- A second record states where a fixture carries a kind: the `DialogCase`, the `SongFixture` of fix 10, and the `ElementLocation` of the note that carries it. The note that carries no mark and takes one is a named position of the `SongFixture`, and the record reads it from there. Do not put two positions side by side in the record, because a call could swap them.
- `AttachmentDialogCommitTest`, `UnchangedCommitKeepsTupletsTest`, `NumericSpinnerRangeTest` and the others that load the fixture take the second record. `openDialog` and `valueAt` take the kind and a position. `MarkCase` holds a kind and its own fixture.
- The name of each parameterized case does not change.

**Result:** One object described both a kind of mark, such as a tempo change with its dialog, and one song that holds such a mark. A test that used another song still got the first song and its notes with the kind, and could load one song and click on a note of the other. `DialogCase` now describes only the kind, and its two undo-label keys are the record `UndoLabelKeys`. The new record `CarriedAttachment` joins a kind to a song and to the note in it that holds the mark. It reads the note that holds no mark from the song itself, so no call can swap the two notes. `AttachmentDialogDriver` has one constant of this type for each kind: `CARRIED_ANNOTATION`, `CARRIED_BEAT_CHANGE` and `CARRIED_TEMPO_CHANGE`. `AttachmentDialogCommitTest`, `UnchangedCommitKeepsTupletsTest` and `NumericSpinnerRangeTest` take their song and their note from these constants. The other tests that use a kind name their own song, so they did not change. `StartingMarkPromptTest.MarkCase` did not change either: it already held a kind and a song, and the kind no longer brings a second song. `UnchangedCommitKeepsTupletsTest` now loads the song that its case names, not the same song by a separate name. The names of the cases are the same, and no test checks anything different. Nothing was compiled; the IDE inspections of the changed files show no errors.

## ✅ Fix 7: Read the kind of each Messages row from the row

**Agent:** sonnet, medium

`MessagesPanelDriver` counts the change rows as "all rows minus the number of findings", and computes the index of a lint row from that. Its class Javadoc says that the rows "look alike through public API". That is false: `ReportRow` has the types `ChangeRow` and `LintRow`, and a `LintRow` holds its mark. A wrong row in the panel can pass the tests.

- One private method reads the rows of the list on the event thread. `changeRows()` uses it.
- `changeRowCount()` is the size of `changeRows()`.
- `lintRowOf` answers the index of the first `LintRow` whose mark matches.
- `findingOfRow` takes the mark of the row and answers the finding of the lint report with that mark. It fails when the row is no lint row.
- Delete the second paragraph of the class Javadoc.

Read `guides/subsystems/lint.md` and `guides/subsystems/change-report.md`.

**Result:** `MessagesPanelDriver` used to infer which rows were change rows by subtracting the number of findings from the row count, and to place lint rows by index arithmetic, so a wrong row could pass a test. It now reads each row's own type: `changeRows()`, `changeRowCount()`, `lintRowOf` and `findingOfRow` all work from the rows of the list, and `findingOfRow` fails when the row is not a lint row. The false second paragraph of the class Javadoc is gone. No signature changed, so no caller changed.

## ✅ Fix 19: Rename the driver methods that say less than they do

**Agent:** sonnet, low

| Class | Now | New name |
| --- | --- | --- |
| `ScoreDriver` | `noteScreenPosition` | `elementScreenPoint` |
| `ScoreDriver` | `enableRestMode` | `enterRestMode` |
| `ScoreDriver` | `deselectRestMode` | `leaveRestMode` |
| `ScoreDriver` | `deselectSelection` | `deselectAll` |
| `LyricEditorDriver` | `notationOn` | `lyricNotationOfElement` |
| `LyricEditorDriver` | `notationOf` | `lyricNotationOfLine` |

Replace `PlaybackDriver.awaitPlaying(boolean)` with `awaitPlaybackStart()` and `awaitPlaybackStop()`. Both call one private method.

**Result:** The six driver methods had names that hid what they did (for example `notationOn` and `notationOf` read alike, and `deselectSelection` repeated itself). They now carry the names in the table, with every call site in the e2e tests updated by the IDE rename. `PlaybackDriver.awaitPlaying(boolean)` was a public method that took a flag; it is now private, and tests call `awaitPlaybackStart()` or `awaitPlaybackStop()`, so a call reads as what it waits for. The rename also rewrote the earlier Fix 13 text in this file, and I restored its old name there. Nothing was compiled, as the fix rules say.

## ✅ Fix 23: Stop playback without a click

**Agent:** sonnet, low

`PlaybackDriver.stopPlayback` asks whether the song plays and then clicks Play/Stop. The song can end between the two, and the click then starts it again. Call `PlaybackController.stop()` on the event thread, with no question first. It is safe when nothing plays. Change the Javadoc to the one fact that a caller needs, or delete it.

**Result:** `PlaybackDriver.stopPlayback` used to ask whether the song plays and then click Play/Stop, so a song that ended in between was started again. It now calls `PlaybackController.stop()` on the event thread with no question, which is safe when nothing plays. The Javadoc is deleted. The driver's `app` field became unused, so the field and the constructor parameter are deleted, and `CommandsAfterPlaybackTest` and `LyricEditorAcrossLineBreakTest` build it with no argument.

## ✅ Fix 24: Delete the click that falls back to the menu

**Agent:** sonnet, medium

`AppDriver.clickAction` runs the menu item when the search for the toolbar button fails, so a button that disappears from the toolbar goes unseen. Delete it.

- Use `clickMenuItem` for Undo, Redo, Copy, Paste and Delete, which are only in the Edit menu: `UndoDriver.undo` and `redo`, `SpeedRangeTest.testARefusedPasteAtAnInsertionPointKeepsTheSelectionAndPasteMode`, `SoleLineDeletionTest.deleteTheSoleLine`, `MessagesPanelMarksTest.testABarlineLeftFirstIsRemovedAndOneUndoRestoresIt`, `MessagesPanelToggleTest.deleteTheFirstNote`, and `KeyMoveStrandsKeyChangeTest` in its Delete, `copyRun` and `pasteAt`.
- Use `clickToolbarButton` for the others: Edit Lyric in `LyricEditorDriver.openLyricEditorOn`, the dynamic in `DynamicReplacesDynamicTest`, Key Change in `KeyChangeDriver.openAtNewPosition`, the fermata in `DecorationSelectionRevalidationTest.selectAFermataAddedByTheLastEdit`, Flip Stem in `AnnotationOffsetSurvivesUndoTest`, and Play/Stop in `CommandsAfterPlaybackTest.playAndStop` and `LyricEditorAcrossLineBreakTest`.

For each of the second group, confirm in the `Toolbar` subclasses that the command has a button. Where it has none, use `clickMenuItem`.

**Result:** `AppDriver.clickAction` used to click a toolbar button and, when it found none, silently ran the menu item instead, so a button that vanished from the toolbar went unnoticed. It is deleted, and every caller now names the route it tests: the menu item for Undo, Redo, Copy, Paste and Delete, and the toolbar button for Edit Lyric and Play/Stop. No test clicks Flip Stem any more, because a later fix deleted the method that did. Differing from the section, three commands use `clickMenuItem`:

- The dynamic (`DYNAMIC_P_ACTION`) and the fermata have no toolbar button; only `NotationMenu` uses them. The tests are `DynamicReplacesDynamicTest` and `DecorationSelectionRevalidationTest`.
- Key Change has no button of its own. It is an item in the popup menu of the staff-annotation button, and such an item has no component name, so `clickToolbarButton` opens the popup and then finds nothing to click. The first e2e run stopped on this. The deleted fallback had hidden it, because it always ran the menu item. `KeyChangeDriver.openAtNewPosition` now uses `clickMenuItem`. The command opens no dialog itself: it waits for a click on the score, and that click opens the dialog. So the call does not block, and `DialogDriver` is not necessary for it.

`clickToolbarButton` also had a fallback of its own: when it found no button, it opened the popup that held the action and searched again. Only the barlines needed this. The fallback is deleted, so a missing button now stops the test at once, and the failure names the action. A test chooses a barline with the new `ScoreDriver.selectBarline`, which clicks the barline button of the toolbar and then the barline in its popup (`AppDriver.clickBarlineButton`). `BasePopupButton.hostsAction` and `containsAction` are deleted from the application, because only the fallback used them.

Each action that the tests still pass to `clickToolbarButton` has its own toolbar button: Edit Lyric, Play/Stop, Rest, the quarter note, the grace note and the left-right repeat. The Javadoc of `clickToolbarButton` and the rule in `testing-e2e.md` say which operation each kind of action needs.

## ✅ Fix 26: Fail when a synthetic click hits nothing

**Agent:** sonnet, low

`AppDriver.dispatchSyntheticClick`, which the Shift-click and the Command-click use, returns with no click when no component lies under the point. Fail at once there, with the point in the message. No caller aims at an empty place.

**Result:** Before, a Shift-click or Command-click aimed at a point with no component under it did nothing, and the test went on as if the click had landed. Now `dispatchSyntheticClick` throws an `IllegalStateException` naming the screen point, so a mis-aimed click fails the test at once.

## ✅ Fix 30: Take component names from the actions

**Agent:** sonnet, low

- In `ScoreDriver.clickModeCycleButton`, delete the search for "edit-mode" and "select-mode". Call `AppDriver.findButtonByName` with the action command of `Actions.CYCLE_MODE_ACTION.getCurrentAction()`.
- In `GraceEntryTest`, delete `GRACE_EIGHTH_BUTTON` and `QUARTER_BUTTON`. `isButtonSelected` takes the action, `Actions.GRACE_EIGHTH_NOTE_ACTION` or `Actions.QUARTER_NOTE_ACTION`, and uses its `getActionCommand()`.

**Result:** The tests used to hard-code button names ("edit-mode", "select-mode", "duration-grace-eighth", "duration-quarter"), so a renamed action would silently break them. They now ask the action for its command, so the names follow the code. No test was compiled or run; the final check does that.

## ✅ Fix 25: Stop the run when a class fails before its first test

**Agent:** opus, medium

`ResultTracker` promises to stop the run after the first failure, but it counts only a failed test method. A failure in a class's setup method, or while the test object is created, is not counted. The creation of the test object builds the main window and opens MIDI (fix 5), so a broken start would repeat for every class.

- In `afterAll`, count a failure when the context holds an execution exception. Do not count a failed test method twice: confirm in JUnit's documentation what the class context holds.
- Implement `InvocationInterceptor`, and in `interceptTestClassConstructor` count an exception and throw it again.
- After a failure in the constructor, `beforeAll` may not run. `afterAll` must then not fail on the missing status window.

**Result:** Before, only a failed test method stopped an e2e run. When the application did not start, or the setup or cleanup of a class failed, the run continued and met the same failure in every class that followed. Now each of these failures counts as a failure too, so the classes that follow are skipped. The run still continues when the user turns off the stop after a failure.

A failed test method counts once. The documentation of JUnit, the test framework, says that the class context holds only failures of the setup and cleanup methods of the class and of class-level extensions, and its source agrees. When the test object cannot be created, JUnit calls neither `beforeAll` nor `afterAll`. The status window can be missing in `afterAll` in one other case, when `beforeAll` itself fails to create it, and `afterAll` now accepts that. The reason that a skipped test shows now says "a previous test or class failed". No run has confirmed this yet: step 7 of the final check does.

## ✅ Fix 31: Place the progress window of a run by the edges of the score

**Agent:** sonnet, low

In `ResultTracker`:

- `StatusOverlay.position` compares the height of the screen with the height of the score view. Compare the bottom edge of the score view with the bottom edge of the screen. When the score view extends below the screen, place the window above the bottom edge of the screen, as now.
- `slowMode` reads the property `e2e.slow`, which nothing sets. Start it with `false`. The debug dialog turns slow mode on.

**Result:** The progress window used to move above the bottom of the screen only when the score view was taller than the screen, so a score view that hung off the bottom of a tall screen hid the window. It now compares the bottom edge of the score view with the bottom edge of the screen and moves the window up whenever the score view reaches past it. Slow mode now starts as `false` instead of reading the unset property `e2e.slow`; the debug dialog still turns it on.

## ✅ Fix 33: Check the drawing of the line before

**Agent:** sonnet, medium

`LyricEditorAcrossLineBreakTest.testAMelismaExtendedBackAcrossALineBreakRedrawsTheLineBefore` compares layout objects, and a line that was never laid out again passes. Assert that the layout of the first line holds the extender line of the melisma, from the last note of that line. `testAnUnderscoreOnTheLastNoteCrossesTheBreakAndIsDrawnFromWhereTheContinuedTieStarts` shows how to find a connector of the kind `EXTENDER`. Before the gesture, assert that the line holds none. Delete the comparison of the two layouts.

**Result:** The test used to compare the first line's layout object before and after the gesture, so a line that was never laid out again passed. It now asserts that the first line holds no extender into the next line from its last note before the underscore, and exactly one after it. The comparison of the two layouts is deleted.

The second e2e run stopped on this test, because the test looked for the wrong kind of connector. An extender that runs off the end of a line has the kind `DANGLING_EXTENDER`. `EXTENDER` is the kind of one that ends on its own line, such as the part of the same melisma on the second line. The section named `EXTENDER`, and the test that it cites reads the second line. The test now looks for `DANGLING_EXTENDER`, in `extendersIntoNextLineFrom`.

The application is correct here. Each lyric that an edit writes is recorded with the line that holds it, and the application lays out again each line that an edit records. It also passes a melisma or a word that leaves a line on to the next line each time it arranges the lines. The edits of one lyric that cross a line break all use this one route.

The Javadoc of `LyricConnectorLayout` said that such an extender stops at the last element that can hold it, and not at the line width. That was false about correct code. It now says that the extender ends at the right margin of the staff, or at the left edge of a closing barline or repeat that stands there.

## ✅ Fix 34: Require that a click changes the Play check box

**Agent:** sonnet, low

`PreferencesDialogTest.testAPlayCheckShowsItsStoredValueAfterReopening` reads the box only after the click, so a box that ignores clicks passes. Read the state before the click, and require the opposite state after the window opens again.

**Result:** The test used to compare the reopened box with the state it read after the click, so a box that ignored clicks passed. It now reads the state before the click, asserts the click flipped it, and requires the reopened box to show the opposite of the original state. Not compiled or run, as the fix rules require.

## ✅ Fix 35: Check that the grace note was there before the drag

**Agent:** sonnet, low

`GraceEntryTest.testAGraceNotePressedAndDraggedAwayIsRemovedOnRelease` passes when the press places nothing. Between `holdForADrag` and the move of the mouse, assert that the line has one more element and that it holds a grace note, as `testEscapeBeforeTheHostRemovesTheGraceNote` does. Share that assertion between the two tests.

**Result:** `testAGraceNotePressedAndDraggedAwayIsRemovedOnRelease` used to pass even when the press placed nothing, because it only compared the line with its start after the release. It now asserts, after the press is held and before the mouse moves, that the line has one more element and that it holds a grace note. The assertion is a private method, `assertAGraceNoteWasPlaced`, which `testEscapeBeforeTheHostRemovesTheGraceNote` also calls.

## ✅ Fix 36: Remove a claim about a selection that does not exist

**Agent:** sonnet, low

`SpeedRangeTest.testARefusedPasteAtAnInsertionPointKeepsTheSelectionAndPasteMode` clears the selection and then checks that "nothing" is kept. Remove the `selected` variable and its assertion. Name the test `testARefusedPasteAtAnInsertionPointKeepsPasteMode`. `testARefusedPasteOverATempoChangeKeepsItTheSelectionAndLeavesNoPasteMode` checks a real selection and does not change.

**Result:** In `SpeedRangeTest`, the refused-paste test at an insertion point cleared the selection and then asserted that the selection was unchanged, which holds trivially for an empty selection. The test no longer has the `selected` variable or that assertion, and is named `testARefusedPasteAtAnInsertionPointKeepsPasteMode`. It still checks paste mode, the unmodified title and the element count.

## ✅ Fix 37: Compare the elements themselves after an Undo

**Agent:** sonnet, medium

`KeyMoveStrandsKeyChangeTest` compares the class names of the elements, through `KeyChangeDriver.describeElements`. An Undo that brings back other pitches, lengths or lyrics passes.

- In `testDeletingALineRemovesTheKeyChangeItStrandsAndOneUndoRestoresBoth` and `testALineKeyThatStrandsItsKeyChangeRemovesItAndOneUndoRestoresIt`, remember the elements with `ScoreDriver.elementsOf` before the edit, and compare them after the Undo, as `SoleLineDeletionTest` does.
- Where a test of the class looks for a key change or a barline, test the type of the element, and the key of a `KeyChangeElement`.
- Delete `describeElements` and `describeKeyChange`, and change their other callers.

**Result:** `KeyMoveStrandsKeyChangeTest` used to compare each line as a list of class names, so an Undo that brought back other pitches, lengths or lyrics passed. The two Undo tests now remember the real elements with `ScoreDriver.elementsOf` before the edit and compare them after the Undo. The other checks test the type of each element, and the key of a `KeyChangeElement`, through a small helper in the test. `KeyChangeDriver.describeElements` and `describeKeyChange` are deleted; no other class called them.

## ✅ Fix 50: Check the Undo of each edit that removes a key change

**Agent:** sonnet, medium

`KeyMoveStrandsKeyChangeTest` says that one Undo restores what the edit removed, but four of its tests never undo: `testAPastedKeyChangeThatRestatesTheRunningKeyIsDroppedWithItsBarline`, `testAPastedKeyChangeThatChangesTheKeyLandsAndRemovesTheOneItStrands`, `testAKeyChangeToTheKeyInFrontOfItIsRemovedAndTheNextLineFollows` and `testANewKeyChangeRemovesTheOneItStrandsFurtherAlongTheLine`. End each one with one Undo, and compare the elements of the line with those before the edit, as fix 37 does. In the first one the pasted key change never lands, so the Undo removes the pasted notes. In the last two, assert also that no undo step is left. Name the Undo in each test name.

Read `guides/subsystems/key-changes.md`.

**Result:** Four tests in `KeyMoveStrandsKeyChangeTest` ran an edit that removes a key change but never undid it, so a broken Undo went unseen. Each now ends with one Undo and compares the elements of the line with those taken before the edit. For the first test the Undo removes the pasted notes, the only thing that landed. For the last two it also asserts that no undo step is left. Each test name now says that one Undo restores it. Nothing differed from the section. No e2e method was run.

## ✅ Fix 53: Place the ghost note again after every song change

**Agent:** opus, medium

In edit mode, a *ghost note* (the preview element) shows what a click would enter. `PreviewElementManager.hover` holds its place: the line, the index, the staff position, and whether the pointer is over an element. After an edit that place is not computed again until the mouse moves, so the ghost stands at a wrong place, and the next click enters or replaces something there. Four causes make this one fault:

- The new preview element is made in a follow-up of the edit, which `EditSession.deliver` runs after the edit closes and before it posts `SongDidChangeNotification`. At that moment `PreviewOverlayRegistry.previewTypeDidChange` finds no open edit, so it places the ghost at once on the old layout, and `applyPendingRestore` finds nothing to do. After a click in a gap, the index becomes the end of the line.
- `restorePreviewElement` gets the pointer from `LineComponent.getMousePosition()`. That is null while the ghost's overlay, which is in front of the line, covers the pointer. The old place then stays.
- An Undo, a Redo and the removal of a lone grace note never place the ghost again.
- A line can move before Swing lays it out. `LineComponent.getMiddleLineYSs()` reads the new layout, but the component keeps its old top until Swing validates the score. When the content above a line below the first grows and the distance between the lines does not, the staff stays where it is on the screen and the component's top moves up. The pointer, measured from the old top, then gets a staff position that is too high by the amount of the growth.

Make these changes:

1. In `PreviewElementManager`, add the public static method `reanchorPreviewElement()`. It validates the scroll pane of the score view (`ScoreView.getScrollPane().validate()`), so that the bounds of every line are final. Then it calls `retargetMouseLineAndRestorePreviewElement()`, because the pointer can now be over another line, and then `PreviewOverlayRegistry.previewDidChange()`.
2. `PreviewElementManager.songDidChange` calls `reanchorPreviewElement()` for each notification. Keep its priority: it must run after `ScoreViewController` invalidates the layout.
3. In `PreviewOverlayRegistry`, delete `pendingRestore`, `applyPendingRestore` and the `isModifying` branch of `previewTypeDidChange`.
4. `restorePreviewElement` gets the pointer from `ScoreView.getMousePosition()` and converts it to the line, as `retargetMouseLine` does. Put that conversion in one private helper that both use. When the pointer is on no part of the line, clear the preview if that line shows it.
5. `restorePreviewElement` must refuse each place where `LineComponent.mouseMoved` refuses the preview, or an Undo with the pointer over the clef or over a lyric shows a ghost there. Extract the test in `mouseMoved` (header column, lyric, "?" of a missing lyric) into one method of `LineComponent`, and call it from both. Also do nothing while `InsertionPointMode` is in progress. Do not route the call through `mouseMoved` itself: that also reports a hover over a lint mark, which hides a callout.
6. `GraceModeManager.resetState` calls `reanchorPreviewElement()` in place of `previewElementDidChange()`. An aborted grace note posts no song change, and after a placed host the ghost still has the locked place of grace mode.
7. In `LineComponent.clicked`, delete the last test of `isWithinHeaderX` and its comment. Its reason, a ghost left in a header that a key change widened, is no longer true.

**Contract change.**

- Class Javadoc of `PreviewElementManager`, add: "After each change of the song, the preview stands where a mouse move to the pointer's present position would put it, or nowhere if the pointer is on no line."
- `reanchorPreviewElement`: "Call after a change of a line that posts no {@link SongDidChangeNotification}. The layout of the line must already be invalidated."
- `previewTypeDidChange`: delete the paragraph about an open modification bracket.
- `AFTER_LAYOUT_INVALIDATION_PRIORITY`: "Runs after {@code ScoreViewController}'s layout-invalidating handler, so the preview is placed on the new layout."
- `LineSelectionHandler.handleEditModePress`: the `hasPreviewElement` test guards only against a layout that changes with no song change. Reword its sentence to say so.
- The Javadoc of `retargetMouseLine` about overlays also explains the shared pointer helper. Keep it once, on the helper.

**Tests.** The promise spans an edit, a layout and a real pointer, so each test is an e2e test. There is no unit test. Add `ScoreDriver.previewHover()`, which returns `PreviewElementManager.hover()` from the event thread. Add the class `PreviewAfterSongChangeTest` with the methods below. No method moves the mouse after the click, and none makes a second click.

- `testAfterAnInsertionInAGapThePreviewStaysInThatGap`: on `THREE_NOTES`, select the single barline, as `AttachmentNotHeldReportTest` does. Click between the first two notes, 4 view pixels right of the first notehead's right edge, where the narrow ghost does not cover the pointer. The hover index is 1, and the pointer is over no element.
- `testAfterAnAppendThePreviewIsOverTheNewNote`: on `THREE_NOTES`, click at `ScoreDriver.insertionPoint` with a quarter note. The hover is over the new element, at its index.
- `testAnUndoPlacesThePreviewAgain`: as the method before, but click 60 view pixels further right, then run Undo from the menu with `AppDriver.clickMenuItem`, which does not move the mouse. The hover index is the number of notes of the fixture.
- `testANoteThatPushesTheStaffDownTakesThePreviewOffTheStaff`: on `THREE_NOTES`, one click on the song's tempo mark in edit mode. The entered note pushes the mark up and the staff down, so there is no hover.
- `testANoteThatRaisesTheTopOfALowerLineLeavesThePreviewOnIt`: on `MANY_LINES`, enter a quarter note at `StaffPosition.MIN` after the last note of the third line, then one on the second line. The first one already makes room for the second, so the second staff does not move. The hover is on the second line, at `StaffPosition.MIN`, over the new note.

Add to `GraceEntryTest` the method `testEscapeBeforeTheHostPlacesThePreviewAgain`: place a grace note after the last note of `THREE_NOTES` and press Escape. The hover index is the number of notes of the fixture.

The places and pixel distances come from a calculation of the layout, not from a run. If a click does not reach its case, correct the point, not the assertion.

Read `guides/subsystems/score-view.md`, `guides/conventions/messages.md` and `guides/conventions/spatial-units.md`.

**Result:** After an edit, an Undo, a Redo or a cancelled grace note, the ghost note stayed at the place it had on the old layout until the mouse moved, and a click there entered or replaced the wrong thing. Now each change of the song first gives every line its final position on the screen, then finds the line under the pointer and places the ghost there. When the pointer is on no line, off the staff's range, in the clef and key column or over a lyric, no ghost shows. A cancelled or completed grace note does the same. A click no longer needs its own test for the clef and key column, so that test is deleted.

In the first run of the tests, `testANoteThatRaisesTheTopOfALowerLineLeavesThePreviewOnIt` failed because its first click missed the third line. The highest staff position is the top pixel of a line with no high note, and the height of each line rounds up to a whole pixel. On this fixture the second line covers rows 120 to 212 of the staff panel, and the third line starts at row 212, where the click landed. The second line took the click and entered nothing, because the point is below its lowest position. So no room was made, the second note pushed its own staff down by 28 pixels, and the pointer was then above the second line. To show no ghost there is correct. The first click now lands one pixel lower, which is still the highest position, and the test checks that the click enters a note. With that note in place, the second staff stays where it is while the top of its line moves up from row 148 to row 144, so the case of the test does occur. Without the `validate()` call, the ghost would be lost there. These rows come from a layout of the fixture at 100% zoom, not from a run of the corrected test.

Three things differ from the section:

- A pointer over the open lyric editor counts as on no line. The editor takes the mouse events there, so without this each lyric entered with the pointer on the editor would make a ghost appear beside it.
- When `restorePreviewElement` finds no place for the ghost, it now clears the preview completely. Without this, the status bar would still show the pitch of a ghost that is gone.
- `ScoreDriver` also has the new method `insertionPointAfter`, which gives the click point 4 view pixels right of an element, because the conversion to a screen point is private to that driver.

A defect that this fix found is finding 61.

## ✅ Fix 54: Let one gesture enter one note

**Agent:** opus, medium

In edit mode each click of a double-click enters or replaces something, and after fix 53 the second click on the song's tempo mark would open the tempo dialog.

The rule: when the first click of a gesture made an entry at the pointer, each later click of that gesture does nothing. An entry is a note or other element that the preview enters, or a placement in `InsertionPointMode`, such as a paste. A later click enters and replaces nothing, adds no undo step, selects nothing, and opens no dialog and no lyric editor. This holds in both modes, and for a third click and every one after it.

- **The state.** Add the final class `EntryGesture` in `songscribe.ui.component.score`, public because `songscribe.ui.edit` also uses it. It holds one private static boolean and three static methods: `begin()` ends the state of the gesture before, `take()` sets it, and `isTaken()` reads it. The state is not in `PreviewElementManager`, because a placement has no preview. It is not a field of a `LineComponent`: an edit can move another line under the pointer, or build the line components again.
- **What takes the gesture.** Each call of `take()` comes before the edit, because an alert or a dialog of the edit handles events while it is open.
  - `PreviewElementManager.handleClick(LineComponent)`, when `isPreviewClickTarget` is true, even if the edit is then refused.
  - `PreviewElementManager.acceptForGraceMode`, when it accepted a note.
  - `InsertionPointMode.mouseClicked`, after `updateTarget` and before `placeAtTarget`, when `updateTarget` left a tracked point. This covers each client of the mode, a paste and a key change alike. A placement that the client then declines also takes the gesture, so the later clicks do not try it again. A click with no tracked point places nothing and takes nothing. Do not call it from `place()`: the Return key is no click.
- **When it ends.** `begin()` runs at the next press whose click count is 1, before that press is handled, and in `PreviewElementManager.applicationDidEnterBackground`, because `ActivationGate` swallows the press that brings the application back.
- **Where the rule is applied.** In the mouse adapter of `ScoreComponent`, so that it also holds for the title and the texts under the staff, which an edit can move under the pointer. In `mousePressed`, after `takeFocus`, a press with click count 1 calls `begin()`, and a later press of a taken gesture returns. In `mouseClicked`, a later click of a taken gesture returns. The press needs the test too, because a press on a lyric selects it. Do not filter `mouseReleased`.

What the second click does after each kind of first click:

- **A grace note:** nothing. The press of the first click enters the grace note and takes the gesture. The grace note waits for its host, which a new click places.
- **The host of a grace note:** nothing.
- **A key change placement:** nothing. The first click also opens the modal key dialog, and Swing sends no mouse event to a window behind a modal dialog.
- **A paste placement:** nothing. The paste is the only change, and one Undo takes it back.
- **A lyric, a "?", or a place where the first click made no entry:** as now. The double-click opens the lyric editor, or the attribution or tempo dialog.

**Contract change.**

- Javadoc of `LineComponent.editDoubleClickedSongMark`, add: "A double-click whose first click made an entry never gets here; see {@link EntryGesture}."
- The comment in `LineComponent.clicked` before the double-click branch says "a double-click always means 'edit this'". Write that a double-click that gets here means "edit this", because `ScoreComponent` drops the later clicks of a taken `EntryGesture`.
- Javadocs of `ScoreComponent.clicked` and `ScoreComponent.pressed`, add: "Not called for the later clicks of a taken {@link EntryGesture}."
- Class Javadoc of `EntryGesture`: "The clicks at one place that the toolkit counts as one gesture. Once the first click makes an entry, the later ones do nothing, so a double-click never enters twice or opens an editor on what it entered. Event thread only."
- `EntryGesture.begin`: "Call at each press whose click count is 1, before the press is handled."
- `EntryGesture.take`: "Call before the edit, because an alert of the edit handles events while it is open."
- Class Javadoc of `InsertionPointMode`, add: "A click that chooses a point takes the {@link EntryGesture}, whether the client accepts the point or declines it."

**Tests.** E2e only: the promise needs real click counts. Add `AppDriver.tripleClickAt(Point)` beside `doubleClickAt`.

- Add the class `LaterClicksOfAGestureTest` with three methods, each on `THREE_NOTES`:
  - `testATripleClickEntersOneNoteAsOneUndoStep`: after the last note, with a quarter note. The line has one more note, and one Undo makes the document unmodified.
  - `testADoubleClickWithTheGraceNoteEntersOneGraceNoteThatWaitsForItsHost`: one grace note is on the line, grace entry is in progress, and no alert shows. End the entry with Escape.
  - `testADoubleClickThatPlacesAPasteOnlyPastes`: select and copy the first note, deselect all, and enter edit mode. Start Paste from the menu and assert that paste mode is active, as `SpeedRangeTest` does. Double-click at `ScoreDriver.insertionPointBefore` the place `BARE_NOTE`. The line has one more element, paste mode is over, and `UndoDriver.assertOneUndoStep` with `Strings.ACTION_EDIT_OP_PASTE` passes. End a paste mode that is still active with Escape in a `finally`.
- Add to `AttributionBlockTest` the method `testInEditModeADoubleClickOnTheBlockOpensTheAttributionTab`, on `THREE_NOTES`. The center of the block is above the pitch range, so no preview stands there. Make the steps that it shares with the present method one helper.
- `MessagesPanelMarksTest.testADoubleClickOnTheMarkOpensTheLyricEditorOnThatNote` already covers the lyric editor. Do not repeat it.

Read `guides/subsystems/score-view.md` and `guides/subsystems/clipboard.md`.

**Result:** In edit mode, each click of a double-click entered or replaced something, and a double-click that placed a paste also entered a note. Now, when the first click of a double-click or triple-click enters an element or chooses the place of a paste or a key change, the later clicks do nothing: no second entry, no extra undo step, no selection and no dialog. A double-click whose first click enters nothing still opens the lyric editor, or the attribution or tempo dialog. The three methods of `LaterClicksOfAGestureTest` and the new method of `AttributionBlockTest` are written but not run.

Two things go beyond the section:

- The second click of a double-click can become a drag. After a paste in select mode, such a drag could select notes from the point of an earlier click, because the line kept that point ready after the mouse button went up. `LineSelectionHandler.handleRelease` now ends that readiness at each release, so only the press that starts a drag can make it select. No test covers this.
- `ScoreDriver` has the new methods `isGraceEntryInProgress` and `isPlacementPending`. They were private helpers of `GraceEntryTest` and `SpeedRangeTest`, and the new test class needs both.

## ✅ Fix 38: Check which note the click enters

**Agent:** sonnet, medium

`SongTempoDialogTest.testInEditModeADoubleClickOnTheMarkEntersANoteAndOpensNoDialog` checks only that the staff positions changed, so a click that deletes or moves a note passes. It needs fixes 53 and 54: the first click enters one note and the second does nothing.

- Add `ScoreDriver.staffPositionAt(int lineIndex, Point screenPoint)`, the inverse of `screenPointOnLine`. On the event thread, take the vertical distance in pixels from the top of the line component to the point, convert it with `ViewScale.toSs(new ViewPx(…))`, subtract `LineComponent.getMiddleLineYSs()`, and give the result to `StaffPosition.atSs`. Fail with a message when that answers null, which means that the point is off the pitch range.
- In the test, get `var clickedPosition = score.staffPositionAt(ScoreDriver.FIRST_LINE, markPoint)` before the double-click, because the entered note moves the staff.
- The center of the mark is between the second and the third note. Assert with `containsExactly(before.get(0), before.get(1), clickedPosition, before.get(2))`, described as "the first click enters one note at the clicked place, and the second does nothing". Keep the assertion that no dialog opens.

The name of the test and the Javadoc of the class stay as they are.

**Result:** The test used to assert only that the staff positions differed after the double-click, so a click that deleted or moved a note passed. It now reads the clicked staff position first, through the new `ScoreDriver.staffPositionAt`, and requires that the line holds the three old notes plus one new note at the clicked place, between the second and third. The second click must change nothing, and no dialog may open. The driver method fails with a message when the point is off the pitch range. The assertion needs fixes 53 and 54 to pass.

## ✅ Fix 39: Check that the line was out of view before the click

**Agent:** sonnet, low

In `MessagesPanelSelectionTest`, after the scroll and before the click on the row: `testAClickOnARowWhoseLineIsOutOfViewScrollsTheWholeLineIntoView` asserts that the line is wholly out of view, and `testAClickOnARowWhoseLineIsPartlyInViewScrollsTheWholeLineIntoView` asserts that it is partly in view. Compare `ScoreDriver.lineBoundsInView` with `viewRect`.

**Result:** Each of the two tests scrolled and clicked without checking where the line then was, so it could have passed with the line already in view. Each now asserts, before the click, that the line is wholly out of view (the first) or partly in view (the second).

## ✅ Fix 40: Hold three lists of cases to their domain

**Agent:** sonnet, medium

Nothing keeps these lists complete when a value is added.

- `PreferencesDialogTest.testEachAppearanceRadioSelectsOnOneClickAndRetintsTheApplication`: require that the keys of `appearanceRadios()` are exactly `Appearance.values()`, as `clickEachRadio` requires for the other groups.
- `MessagesPanelToggleTest.testTheThreeStatusIconsDiffer`: compare the icons of every pair of `ReportStatus.values()`, and remove "Three" from the name.
- `MessagesPanelMarksTest.testTheMissingLyricAndTheAnnotationMarksAreDrawnInTheLintColor`: in place of the count of 3, require that the kinds of the findings' marks are exactly the permitted subclasses of `LintMark`, each one time.

**Result:** Three tests held a hand-written list of cases, so a value added later would have gone unchecked. The appearance test now fails unless its radios are exactly the `Appearance` values. The status-icon test (renamed `testTheStatusIconsDiffer`) compares every pair of `ReportStatus` values instead of three named ones. The lint-color test now requires that the findings' mark kinds are exactly the permitted subclasses of `LintMark`, one each, instead of counting 3. Nothing was compiled or run; the final check does that.

## ✅ Fix 48: Join the three status-icon tests

**Agent:** sonnet, low

In `MessagesPanelToggleTest`, `testTheIconShowsTheEmptyStatusOnANewSong`, `testTheIconShowsTheFindingsStatusOnASongWithAFinding` and `testTheIconShowsTheChangesStatusAfterTheFirstNoteIsDeleted` differ only in the status. Replace them with one parameterized test over every `ReportStatus`, with the panel shown and hidden. It arranges each status with `showStatus`.

**Result:** Three separate tests each checked the button icon for one status. One parameterized test, `testTheIconShowsTheStatusOfTheSong`, now checks every `ReportStatus` with the panel shown and hidden, arranging each with `showStatus`. The same six cases run, and a new status is covered automatically. Not compiled or run, per the fix rules.

## ✅ Fix 41: Check that the hovered repeat is drawn

**Agent:** sonnet, medium

`MessagesPanelMarksTest.testAHoveredRepeatBarIsNotDrawnInTheLintColor` passes when the repeat is not drawn at all. Assert also that the area of the repeat has painted pixels that differ from the page. The staff lines cross that area and the preview note can be near it, so choose pixels that only the repeat can paint. The hover color is private to the renderer. Do not open it for the test.

**Result:** The test used to pass even if the hovered repeat was not drawn, because it only checked that no lint-colored pixel was there. It now also requires that some column of the repeat's area is painted from top to bottom in a color other than the page's. Staff lines cover only some rows of a column, so only the barline of the repeat can do that. The hover color stays private. The code that finds the repeat's area moved out of `barHasColor` into `barBounds`, which both checks share. The test was not run, as the rules require; it needs the final e2e run.

## ✅ Fix 42: Replace an assertion that cannot fail

**Agent:** sonnet, low

In `MessagesPanelMarksTest.testABarlineLeftFirstIsRemovedAndOneUndoRestoresIt`, the check that no finding marks a barline follows a check that no barline is left. Assert in its place that there are no findings, because the note that is left has a lyric.

**Result:** The test first required that no barline is left, then that no finding marks a barline, which could never fail once no barline was left. It now requires that the panel has no findings at all, because the note that is left has a lyric.

## ✅ Fix 43: Move the beep of the lyric editor to the manual checks

**Agent:** sonnet, medium

`LyricEditorAtRepeatTest` replaces `UIUtils.beep` with a counter. `guides/conventions/testing-common.md` excludes such a test and gives sound to the manual checks.

- Remove `countBeepsOnTheEventThread`, the `beeps` counter and the assertion that uses it. Keep the two results that a user sees: the editor stays on the note, and no lyric changes.
- Remove "Beeps" from the two test names, and the beep from the class Javadoc.
- Add `src/test/manual/songscribe/ui/component/LyricEditor.md`, with an `Exercises:` header and one check for each refused key: each of "-", "_" and "=" on the last note before a repeat, and "_" in an empty editor on the first note after a repeat, beeps one time.
- Add no test hook and no replaceable sound object to production.

Read `guides/conventions/testing-manual.md` and `guides/subsystems/lyrics.md`.

**Result:** `LyricEditorAtRepeatTest` used to replace the beep with a counter and require exactly one beep per refused key. It now checks only what a user sees: the editor stays on the note and no lyric changes. The two test names no longer say "Beeps", and the class Javadoc points to the new checklist. `src/test/manual/songscribe/ui/component/LyricEditor.md` holds four hand checks, one for each refused key ("-", "_", "=" before a repeat, "_" in an empty editor after one), each requiring one beep. Production code is unchanged. No compile or test was run, as the final check does that.

## ✅ Fix 44: Delete the second test of a reverted change

**Agent:** sonnet, low

Delete `UnchangedCommitKeepsTupletsTest.testAnOkAfterAChangeAndItsRevertKeepsEveryTupletAndReportsNoChange`. `AttachmentDialogCommitTest.testAChangedAndRevertedOkWritesNothingAndKeepsTheValue` takes the same path on the same song and requires that nothing is written. Keep `testCancelAfterAChangeKeepsEveryTupletAndReportsNoChange`. Change the class Javadoc to Cancel only, and give the class and its file a name that states that: `CancelKeepsTupletsTest`.

**Result:** The class ran two routes on each of two beat-defining dialogs: Cancel after a change, and OK after a change that was reverted. The second route is gone, because another test already requires that nothing is written on that path. The class now covers Cancel only, and it is renamed `CancelKeepsTupletsTest` (file renamed with it). Nothing else differs from the section.

## ✅ Fix 45: Delete the test that repeats the unit tests of a copy and an Undo

**Agent:** sonnet, low

Delete `AnnotationOffsetSurvivesUndoTest.testAHandPlacedOffsetSurvivesAnEditUndoRedoAndUndo` and each field and import that only it uses. `AttachmentCopyTest` and `ModificationSessionTest` cover its promise. Keep the other method. The class then proves what an edit in the dialog keeps, so change its Javadoc and name it `AnnotationDialogKeepsOffsetTest`.

**Result:** The e2e class checked two things: that a hand-placed annotation keeps its offset through a stem flip with Undo and Redo, and that it keeps it when its text is changed in the dialog. The first check is now gone, because the unit tests of copy and of the modification session already cover it. The class is renamed `AnnotationDialogKeepsOffsetTest` (the old file is deleted), keeps only the dialog test, and its Javadoc describes only that. The unused `UndoDriver` field and the `Actions` import are removed. The e2e test was not run.

## ✅ Fix 46: Delete the second check of the key list's height

**Agent:** sonnet, low

In `KeyChangeDialogTest.requirePopupFitsTheScreenAndShowsTheKey`, delete the assertion "the popup does not cover the screen" and the variable `screenBounds`. The assertion before it already requires the list to lie inside the usable part of the screen.

**Result:** The test used to check twice that the key list fits the screen: once against the usable screen area, and again that it is shorter than the whole screen. The second check could never fail when the first passed, so it and its `screenBounds` variable are gone. The test checks the same thing as before.

## ✅ Fix 47: Start the page-size test on a new song

**Agent:** sonnet, low

`PreferencesDialogTest.testAPageSizeChangeLaysOutTheOpenScoreAgain` reads the score that the previous test left. Call `score.newSong()` first.

**Result:** The page-size test measured the margin of whatever score the previous test left open. It now starts on a new, empty song, so the margin it compares depends only on the page size it sets. Nothing was compiled or run.

## ✅ Fix 49: Test the rule for the range of a number

**Agent:** sonnet, low

`NumericRange` (`songscribe.ui.component`) has no unit test, and no e2e test types a value below the minimum. Add `NumericRangeTest` in the same package, with one table for both `containsValue` and `acceptsInput`: one below the minimum, the minimum, the maximum, one above it, text that is no number, spaces around a number, and blank text under each `Blank` value. Add no e2e test.

**Result:** `NumericRange` had no unit test. `NumericRangeTest` now checks, in one table, that `containsValue` and `acceptsInput` agree on values below, at and above the bounds, on non-numbers and on padded numbers, and that blank text is never contained but is accepted only under `Blank.ACCEPTED`. Not compiled or run.

## ✅ Fix 51: Correct three descriptions of tests

**Agent:** sonnet, low

- The class Javadoc of `NumericSpinnerRangeTest` says "each integer spinner a dialog shows". Song Settings has another one. Name the three that the class covers: the tempo dialog's spinner on the song's tempo, the same on a tempo change, and the size in the font chooser.
- The class Javadoc of `DynamicReplacesDynamicTest` names `StaffElementAttachmentsTest` for the kept offsets of a replaced mark. Name `KeyedMarksTest`.
- The class Javadoc of `BelowStaffAnnotationTest` and the test `testTwoLinesTypedWithBelowStaffSelectedAreSavedAsTwoLines` say "saved", but the test writes no file. Say that Add keeps them as two lines, and name the test `testTwoLinesTypedWithBelowStaffSelectedAreKeptAsTwoLines`.

**Result:** Three test descriptions were wrong. The spinner test said it covered every integer spinner a dialog shows, and it now says it covers three. The dynamic-replacement test pointed readers at the wrong unit test for kept offsets, and it now points at `KeyedMarksTest`. The below-staff annotation test and its class Javadoc said "saved" although no file is written, and they now say "kept as two lines". The test method was renamed to `testTwoLinesTypedWithBelowStaffSelectedAreKeptAsTwoLines`, and no other file referenced the old name. Nothing was compiled or run, as the fix rules require.

## ✅ Fix 14: Share the small steps of the drivers

**Agent:** sonnet, medium

- About 100 places run a read on the event thread and wrap it in `Objects.requireNonNull(GuiActionRunner.execute(…))` or `Boolean.TRUE.equals(GuiActionRunner.execute(…))`. Add one static function to `AppDriver` that takes the read, runs it on the event thread, and fails with a message when the answer is null. Use it for both forms in the whole e2e package. A read for which null is a real answer, such as `KeyChangeDriver.ownKeyOf`, keeps `GuiActionRunner.execute`.
- In `MessagesPanelDriver`, `showingToolTipText` and `showingToolTipBoundsOnScreen` share one private method that answers the one tooltip that shows.
- `MessagesPanelDriver.showingToolTips` and `DialogDriver.showingAlerts` share one method of `AppDriver` that answers every showing component of a class.

**Result:** About 80 places wrapped an event-thread read in `Objects.requireNonNull(GuiActionRunner.execute(…))` or `Boolean.TRUE.equals(GuiActionRunner.execute(…))`. They now call `AppDriver.readOnEventThread`, which runs the read on the event thread and throws an `AssertionError` when the answer is null. A `Boolean` read that used to turn null into false now fails instead, which is what a null answer means for a test. Reads where null is a real answer, and the reads that feed `assertThat` or return nothing, still use `GuiActionRunner.execute`. `MessagesPanelDriver.showingToolTipText` and `showingToolTipBoundsOnScreen` share a private `theShowingToolTip`. `MessagesPanelDriver.showingToolTips` and `DialogDriver.showingAlerts` share `AppDriver.showingComponentsOf`. Nothing was compiled or run; the final check does that. Unused imports were removed from the 32 changed files.

## ✅ Fix 20: State what a null selection means

**Agent:** sonnet, low

**Contract change.** `HitRegionDriver.selectedTarget` can answer null, and no Javadoc says what that means. State: `null` when nothing is selected, or when the selection is a run of notes.

**Result:** `HitRegionDriver.selectedTarget` had no Javadoc, so a test author could not tell what a null answer meant. It now says it answers null when nothing is selected or the selection is a run of notes. Behavior is unchanged.

## ✅ Fix 16: State once which driver methods need the event thread

**Agent:** sonnet, medium

**Contract change.** A test author cannot tell whether `score.song()` is safe to call directly. In the class Javadoc of each driver that answers a live window component or song object, state the rule: call a method that answers one on the event thread, because the test can otherwise read a half-changed song. Every other method moves to that thread itself.

Check each driver method against the rule, and correct a method that breaks it. Then remove "Call it on the event thread" from the methods that the rule covers. A method that needs the event thread for another reason keeps its own statement with the reason, such as the two key operations of fix 8 and a method that takes a live component.

**Result:** Before, a test author could not tell which driver methods are safe to call directly, and the mode and rest-mode methods of `ScoreDriver` read the toolbar actions' state from the test thread. Now `AppDriver`'s class Javadoc states the rule in full, and the class Javadocs of `ScoreDriver`, `LyricEditorDriver`, `MessagesPanelDriver` and `DialogDriver`, which answer live components, point to it. `enterEditMode`, `enterSelectMode`, the mode cycle button click, `enterRestMode` and `leaveRestMode` now read that state on the event thread, so a test can no longer read a half-changed state there. The bare "Call it on the event thread" is gone from every method. The private helpers that take or read a live line component or menu (`screenPointOnLine`, `offsetFromElement`, `layoutRectInLine`, `layoutCenterOnScreen`, `elementHitRectSs`, `regionBoundsSsOnEventThread`, `findMenuItem`) keep their own statement, now with the reason. `LyricEditorDriver.typeNow` and the two key operations keep theirs as before.

## ✅ Fix 17: Delete the driver Javadocs that repeat the method name

**Agent:** sonnet, medium

**Contract change.** Read every Javadoc on a method or a constant of the drivers, `PixelCapture` and `ResultTracker`. Delete each sentence that only says what the method does, such as "Clicks Undo and lays out every line that the step can change", and the whole comment where nothing is left. Keep each fact that a caller cannot see. These stay:

- why `pressKey` sends a logical key code and not a robot key press;
- why the Shift-click and the Command-click are synthetic;
- why `openPopupHostingAction` throws the original failure again;
- each state that a method requires before the call;
- what a null answer means, and the thread statements of fix 16.

**Result:** Before, most driver methods carried a Javadoc that repeated the method name, such as "Clicks the button labeled text in window" or "Opens Song Settings from the menu". Now those sentences and the comments that held nothing else are gone from `AppDriver`, `ScoreDriver`, `DialogDriver`, `MessagesPanelDriver`, `LyricEditorDriver`, `KeyChangeDriver`, `HitRegionDriver`, `UndoDriver`, `AttachmentDialogDriver`, `AppearanceDriver`, `PixelCapture` and `ResultTracker`. Every precondition, null meaning, unit, thread statement and reason stays: the logical key code of `pressKey`, the synthetic clicks, the rethrow in `openPopupHostingAction`, the 10 s menu wait of `clickMenuItem`, and the alert and dialog queueing. Where a comment held a fact beside a summary, only the fact is left, in a shorter sentence. The reason for the synthetic click is on `shiftClickAt`, and `menuShortcutClickAt` points to it. Unused imports were optimized. No inspection or compile was run, as the fix rules require.

## ✅ Fix 21: Keep each reason once, on the driver member

**Agent:** sonnet, medium

**Contract change.** `guides/conventions/testing-e2e.md` and the drivers give the same reasons for synthetic Shift-clicks, for the queued trigger of a modal dialog, and for the native menu.

- Keep each reason on the driver member. Where two sibling methods repeat it, keep it on one: `shiftClickAt` and `menuShortcutClickAt`; `awaitDialog(Runnable, Class)` and `awaitAlert(Runnable)`.
- In the guide, keep the instructions with no reason that a member states: open a modal dialog through `DialogDriver`, Shift-click through `AppDriver.shiftClickAt`, select an item of the application menu through `AppDriver.selectApplicationMenuItem`. Delete from the section on the native menu bar each rule on how to write what `selectApplicationMenuItem` and `runOsascript` already do.
- Keep the rule on the Accessibility permission, the rule on hiding the Messages panel after the load, and the rule on when a native selection is the right one.
- Change the rule on toolbar buttons and menu items to match fix 24, and the rules on fixtures and drivers where fixes 3 and 10 changed a name.

Read `guides/conventions/guides.md`.

**Result:** Before, the e2e guide and the drivers each explained why a shift-click is synthetic, why a modal dialog's trigger is queued, and how to run the native menu selection, so a change had to be made in two places. Now the guide only tells the reader which driver member to use (`DialogDriver`, `AppDriver.shiftClickAt`, `AppDriver.selectApplicationMenuItem`, `awaitDialogFromMenu` and `awaitAlertFromMenu`), and the reasons live on the members. The rules on how to write an `osascript` selection are deleted from the native menu bar section, because `selectApplicationMenuItem` and `runOsascript` already do it. The Accessibility rule, the Messages panel rule and the rule on when a native selection is right are kept. The toolbar rule now matches fix 24 (`clickToolbarButton` only when a `Toolbar` subclass has the button, otherwise `clickMenuItem`). The fixture rule already names `SongFixture`, so it needed no change. In `DialogDriver.awaitAlert(Runnable)`, the reason for queuing is removed and the Javadoc points to `awaitDialog`, which keeps it; `menuShortcutClickAt` already pointed to `shiftClickAt`.

## ✅ Fix 28: Refuse a wrong `--seed` value

**Agent:** sonnet, low

`scripts/test.sh` passes the text after `--seed=` on unchecked. Gradle cannot read it as a number, and the script discards the error. In the `--seed=*` case, accept an optional minus sign and digits that fit a signed 64-bit number, because a run can print a negative seed. Otherwise stop with `die` and the correct form. Run `shellcheck` on the script, and check the refusal with a wrong value.

**Result:** Before, `--seed=abc` went to Gradle unchecked and the script hid Gradle's error. Now a new `require_seed` function in `scripts/test.sh` accepts an optional minus sign and digits within the signed 64-bit range, and otherwise stops with `die` and the correct form `./scripts/test.sh --seed=<number> e2e [targets]`. In practice a wrong or empty seed, or one that is too large, is refused at once. I checked `abc`, an empty value and `9223372036854775808`, and all three were refused. `shellcheck` is clean, apart from the SC1091 note about the sourced file and one SC2071 false positive that a directive silences with its reason.

## ✅ Fix 29: Correct the header of `test.sh`

**Agent:** sonnet, low

In the header of `scripts/test.sh`:

- Three examples name `MessageCenterTest`, which does not exist. Use an existing unit test class. No test class is nested today, so give the form of a nested target with placeholder names that a reader cannot take for a real class.
- The text promises to refuse "a method that the class does not declare". The check reads only the file. Write "a nested class or a method that the file does not declare".

**Result:** The usage examples in the header of `scripts/test.sh` named `MessageCenterTest`, a class that does not exist. They now use `SongMetadataTest` for the multi-class example, and `OuterTest$NestedClass` with placeholder names for the nested-class form. The header said the script refuses "a method that the class does not declare", but the check reads only the file. It now says "a nested class or a method that the file does not declare".

## ✅ Fix 55: Turn the score's keys on when the lyric editor loses the focus

**Agent:** opus, medium

When the lyric editor gets the focus, the arrow keys and the other keys of the score are turned off. They are turned on again only by a `TextEditingDidChangeNotification(false)`. `LyricEditor.LyricFocusDelegate.focusLost` closes the editor with `commitAndDismiss(false)`, which does not post it. So the keys stay off after Window > Score, and after a switch to another application, until the user edits a text again.

In `LyricEditor`:

- `focusLost` keeps its guard and calls `finish()`.
- Merge `commitAndDismiss` into `finish`, which closes the editor with `dismiss(true)`. Move the comment on `focused = false` with that line. Delete `commitAndDismiss` and its Javadoc. The contract of `finish` does not change.
- `openOrDismiss` is then the only caller of `dismiss(false)`. Keep it: the next editor opens at once. The old editor's late `focusLost` does nothing, because the editor has no parent by then.

A lyric that does not fit the line must still show its alert one time only. Keep the order that gives this: `finish` clears `focused` before it calls `ensureLyricFits`, so the focus that its own alert takes is ignored. When the alert comes from `advanceTo`, `focused` is still true and `focusLost` calls `finish`, but `showingLyricFitAlert` makes `ensureLyricFits` answer false with no second alert. In both cases the editor stays open and nothing is posted.

**Tests:**

- Add `testTheScoreKeysWorkAfterTheEditorLosesTheFocus` to `LyricEditorCommitTest`. Load `SongFixture.MIDDLE_NOTE_WITHOUT_LYRIC`, open the editor on `Place.NOTE_WITHOUT_LYRIC` and type a syllable. Choose `Actions.FOCUS_SCORE_ACTION` with `AppDriver.clickMenuItem`, which moves the focus with no click on the score. Expect no active lyric editor, and the syllable on the note. Then select `Place.FIRST_NOTE`, press the Right arrow key with `AppDriver.pressKey`, and expect the next note to be the selection. Add the loss of focus to the class Javadoc.
- Add one operation of general use to `AppDriver`, on top of `runOsascript`, that switches to another application and returns in one script. It waits until a component has the focus again, with a time limit. Add a rule to `guides/conventions/testing-e2e.md` that a test switches applications through them.
- Add `testTheScoreKeysWorkAfterASwitchToAnotherApplicationWithTheEditorOpen` to `LyricEditorCommitTest`: type a syllable that fits, switch to another application and return. Expect the same as after Window > Score.
- Add `testASwitchToAnotherApplicationWithASyllableTheLineCannotHoldShowsOneAlertAndLeavesTheEditorOpen` to `LyricEditorLineFitTest`: with a syllable in the editor that does not fit the line, switch to another application and return. Expect one alert, and after OK the editor still open with its text.

Read `guides/subsystems/lyrics.md`, `guides/conventions/messages.md`, `guides/conventions/testing-common.md` and `guides/conventions/testing-e2e.md`.

**Result:** Before, the lyric editor wrote the syllable and closed when it lost the focus, but it did not tell the rest of the application that the text edit had ended. The arrow keys and the other keys of the score stayed off after Window > Score, and after a switch to another application. Now a loss of focus ends the edit in the same way as Enter and a click outside the editor, so the keys of the score work again at once. When the syllable does not fit on the line, the editor still stays open and the alert is still meant to show one time only.

- A new e2e test types a syllable, moves the focus to the score from the menu, and checks that the editor closed, that the syllable is on the note, and that the Right arrow key then moves the selection.
- Two more e2e tests switch to the Finder and return. In the first, the syllable fits: the editor closes and the keys of the score work, as after Window > Score. In the second, the syllable does not fit: one alert shows, and after OK the editor is still open with its text. No manual check is necessary for the switch.
- The test for Window > Score stays. It moves the focus inside the window, and the new test takes the focus from the whole application. These are two different things that a user does.
- Any e2e test can now leave the application and come back, with `AppDriver.switchToOtherApplicationAndBack`. One script brings the Finder to the front, waits one second and returns. The method then waits until a component has the focus and the application accepts clicks again. The e2e setup shows the window with `MainFrame.showWindow`, as production does, so the tests run with the gate that ignores the first click after a return.
- `AppDriver.selectApplicationMenuItem` now brings the application to the front first. `focusOwner` moved from `DialogDriver` to `AppDriver`, because the focus is not only a matter of dialogs.
- The production code and all the tests compile. The e2e tests were not run; the main session does that.

## ✅ Fix 56: Print a file from the Finder only when it opened

**Agent:** sonnet, medium

In `MainFrame.installDesktopHandlers`, the print handler calls `handleOpenFile` and then always performs `Actions.PRINT_ACTION`. When the user cancels at the save question, or the file cannot be opened, the print command acts on the song that was already open.

- Add a public enum `OpenOutcome` inside `MainFrame`, with the constants `OPENED`, `CANCELED` and `FAILED`.
- `MainFrame.openFileAndUpdateRecents` returns the boolean answer of `ScoreView.openFile`, which it now discards. `handleRevertToSaved` ignores it.
- `MainFrame.handleOpenFile(File)` returns `CANCELED` when `showSaveDialog` answers false. Otherwise it returns `OPENED` or `FAILED`, by the answer of `openFileAndUpdateRecents`. The `@Handler` overload stays void. These callers ignore the outcome: that overload, `handleShowOpenDialog`, the open handler, `MainFrame.main` and `AppDriver.openFile`. Fix 57 changes the open handler and `main`.
- The print handler performs `PRINT_ACTION` only on `OPENED`.

**Contract change.** The type has this Javadoc: "How an attempt to open a file ended." Two constants have one:

- `CANCELED`: "The file was not read, because the user canceled, or because the song that is open could not be saved or its lyric does not fit. The score still shows that song."
- `FAILED`: "The user has seen the reason in an alert. The score still shows the song that it showed before."

`OPENED` and `handleOpenFile(File)` need no Javadoc.

Add no e2e test. macOS gives an event to open or print files only to a process whose application bundle declares a type for those files. The JVM of an e2e test and that of `scripts/run.sh` have no such bundle. Step 8 of the final check sends the real events to a temporary bundle.

Create the manual checklist `src/test/manual/songscribe/ui/component/MainFrame.md`, with an `Exercises:` header that names `MainFrame` and `PrintAction`, and a heading for files that come from the Finder. Add two checks:

- With an unsaved change, printing a song file from the Finder and choosing Cancel at the save question keeps the song and shows no print alert.
- Printing a damaged song file from the Finder shows the alert about the file and no print alert.

Read `.claude/rules/contracts.md`, `guides/conventions/testing-common.md` and `guides/conventions/testing-manual.md`.

**Result:** Before, printing a file from the Finder always sent the print command, even when the user canceled at the save question or the file was damaged, so the song that was already open got printed. Now `MainFrame.handleOpenFile(File)` returns the new `MainFrame.OpenOutcome` (`OPENED`, `CANCELED`, `FAILED`), and the print handler prints only on `OPENED`. The manual checklist `src/test/manual/songscribe/ui/component/MainFrame.md` holds the two checks.

## ✅ Fix 57: Say that only the first of several files was opened

**Agent:** sonnet, medium

This fix uses `MainFrame.OpenOutcome` from fix 56. In `MainFrame.installDesktopHandlers`, the open handler and the print handler both take `event.getFiles().getFirst()`, and `MainFrame.main` takes only `args[0]`. When the Finder or the command line gives several files, the others are ignored with no message.

Add one private method to `MainFrame` that takes the list of files, which is not empty:

1. It opens the first file with `handleOpenFile`.
2. When the list holds more than one file, it then shows the alert below, unless the outcome is `CANCELED`. On `FAILED`, the alert comes after the alert about the first file.
3. It returns the outcome of `handleOpenFile`.

Use it in three places:

- The open handler.
- The print handler, which prints only on `OPENED`. The print command comes after the alert.
- `MainFrame.main`. Make a list of the arguments that name an existing file, in their order, because `scripts/run.sh` can pass other arguments after the file. When the list is not empty, `pendingStartupAction` calls the new method with it. When it is empty, nothing opens, as now when `args[0]` does not exist. Do not call the method in `main` itself: no window shows yet. `reveal` runs `pendingStartupAction` last, when the splash is gone and the main window shows, so the alert can show then. No save question can come before it, because the new song has no change.

Show the alert with `OptionDialogs.showInfoMessage`, with the main window as its parent. Add two strings to `src/main/resources/songscribe/strings.properties`, each in alphabetical position in the `alert` group:

```properties
alert.files.not.opened = SongScribe shows one song at a time, so the other files were not opened.
alert.title.files.not.opened = Files Not Opened
```

The constants are `Strings.ALERT_FILES_NOT_OPENED` and `Strings.ALERT_TITLE_FILES_NOT_OPENED`. Do not edit the generated `Strings` file. The user approved both values, so do not change them.

Add no e2e test: an e2e test cannot receive the events, for the reason that fix 56 gives, and it does not run `MainFrame.main`. Step 8 of the final check sends the real events and starts the application with two files. Add these checks to `src/test/manual/songscribe/ui/component/MainFrame.md`, which fix 56 creates. The last one goes under a heading for the command line:

- Opening two song files together from the Finder shows the first song, and then one alert that the other files were not opened.
- Printing two song files together from the Finder shows the first song, then that alert, and then the print alert.
- Opening a damaged song file and a good one together from the Finder, with the damaged one first, keeps the song, and shows the alert about the file and then that alert.
- Opening two song files together with an unsaved change, and choosing Cancel at the save question, keeps the song and shows no other alert.
- Starting the application with the names of two song files shows the main window with the first song, and then that alert.

Read `guides/conventions/strings.md`, `guides/conventions/option-dialogs.md` and `guides/conventions/testing-manual.md`.

**Result:** Before, opening or printing several files from the Finder, or starting the application with several file names, silently opened only the first. Now a private `MainFrame.openFirstOf(List<File>)` opens the first file and, when more were given and the user did not cancel, shows an information alert that the other files were not opened. The open handler, the print handler (prints only on `OPENED`, after the alert) and `main` (passes every existing argument file through `pendingStartupAction`) use it. The two strings and the five manual checks are added.

## ✅ Fix 59: Declare `.musicxml` as a file type of the application

**Agent:** sonnet, low

`src/main/plist/writer.Info.plist` declares only the extension `mssw`, the old format that SongScribe can read but not write. macOS gives a file to an application only when the application declares its type, so an application built with this file could not open a song that SongScribe saved.

In `CFBundleDocumentTypes`, the one entry is named "SongScribe Writer Document", with the icon `document.icns` and the role `Editor`. Add `<string>musicxml</string>` to the `CFBundleTypeExtensions` of that entry, before `mssw`. Both formats then have the same name, icon and role. Change nothing else in the file, and do not change the three other files in `src/main/plist/`, which belong to other applications.

Check the file with `plutil -lint src/main/plist/writer.Info.plist`. Nothing in the project builds an application bundle from this file today, so no build shows the result. Step 8 of the final check puts the entry into its temporary bundle.

**Result:** The one document type in `writer.Info.plist` listed only `mssw`, so macOS would not give a saved `.musicxml` song to the application. It now lists `musicxml` before `mssw`, with the same name, icon and role. Nothing else changed. `plutil -lint` reports OK; the temporary bundle in step 8 of the final check is what shows the events arriving.

## ✅ Fix 58: Check the hovered repeat without the preview over it

**Agent:** sonnet, medium

`MessagesPanelMarksTest.testAHoveredRepeatBarIsNotDrawnInTheLintColor` can pass when the hovered repeat is not drawn. The test chooses a repeat as the element to place, so the score shows a preview of a repeat, centered on the hovered one. The preview is a full-height bar, so it alone satisfies `barIsDrawn`. It can also cover pixels in the lint color. The preview is an overlay, which is a child of `ScoreView`, and the test captures the whole `ScoreView`.

Change the helpers of the test class:

- Capture `score.lineComponentOf(LINE)` in both `barHasColor` and `barIsDrawn`. It paints the staff and the elements, and no overlay. Get the component on the event thread.
- `barBounds` answers the rectangle in the coordinates of the line component: return the result of `score.layoutRectInLine`, with no `SwingUtilities.convertRectangle`.
- The line component is not opaque, so a pixel that nothing paints is fully transparent, and its ARGB value is 0. In `barIsDrawn`, a pixel is painted when its ARGB value is not 0. Delete the page color that is read at (0, 0).
- Keep the rule that one column of the area is painted from top to bottom. The staff lines cross only some rows, and the bar has the full height of the area.
- Correct the Javadoc of both helpers: `barHasColor` reads the line, not the score view, and `barIsDrawn` does not compare with the color of the page. State that the line is captured because the preview lies over the repeat in the score view.

Change no assertion in the test methods, and keep the capture of the score view in `testTheMissingLyricAndTheAnnotationMarksAreDrawnInTheLintColor`.

Read `guides/conventions/testing-common.md`, `guides/conventions/testing-e2e.md` and `guides/subsystems/score-view.md`.

**Result:** Before, the two helpers captured the whole score view, so the preview of the hovered repeat, a full-height bar over the real one, could make the test pass when the real repeat was not drawn, or put lint-colored pixels in the area. Now `barHasColor` and `barIsDrawn` capture only the line component of the repeat (new helper `repeatLine`, read on the event thread), which holds no overlay. `barBounds` answers the rectangle in line coordinates with no conversion. `barIsDrawn` counts a pixel as painted when its ARGB value is not 0, and no longer reads the page color. Both Javadocs say that the line is captured because the preview lies over the repeat in the score view. No assertion changed. I added no e2e method to the final check beyond `testAHoveredRepeatBarIsNotDrawnInTheLintColor` and `testALintedRepeatBarIsDrawnInTheLintColor`, which use the changed helpers.

## ✅ Fix 60: Delete an unused method of the lyric editor

**Agent:** sonnet, low

`LyricEditor.getActiveLine` (`src/main/java/songscribe/ui/component/LyricEditor.java`) has no caller in the application or in the tests, and no guide names it. A reader can think that another class needs the line of the open editor. Delete it with its Javadoc, and each member that only it uses. `SelectionCoordinator.getActiveLine` is a different method and stays.

**Result:** `LyricEditor.getActiveLine` returned the line of the open editor, and nothing called it. It is deleted. It had no Javadoc, and no other member was used only by it (the `line` field is still read elsewhere in the class). The file reports no inspection warnings.

## ❓ Finding 61: A line's click area covers the top of the next line

**Not approved. This section is not a fix instruction: the user must answer the two questions at its end first.** The figures are calculated from the code. No run has shown the fault. All paths are under `src/main/java/songscribe/`, and 1 staff space is 8 pixels at 100% zoom.

**Where.** `StaffLinesLayout.computeGeometry` and `layoutContainer`, which place the lines of the score, and `LayoutResult` (259-270), which gives the size of each line.

**What the code does now.** Two rules decide where a line goes, and they use different sizes:

- **The area of a line** is the part of the window that takes its mouse events. It always reserves at least 5 staff spaces above the middle staff line and 6 below it, so that the user can point at each permitted pitch.
- **The distance between two staves** follows only what the lines hold: the content below the upper staff, plus 3 staff spaces, plus the content above the lower staff (`StaffLinesLayout`:133-140). The largest result in the song applies to every pair of lines. It ignores the reserve for the pitches.

**What is wrong.** When every pair of lines in a song holds little, the staves are closer than the two reserves need, and the areas overlap. A song of empty lines is the plain case. Swing gives the event to the upper line, because it was added first (`StaffPanel`:70-76).

- In edit mode, when the user points at the highest pitch of any line but the first, a low ghost note shows on the line above, and a click enters that low note there.
- A paste that waits for a click also goes to the line above (`InsertionPointMode`:317-360).
- By calculation, no lyric or other mark lies in the overlap.

| Lyrics font size | Overlap at 100% zoom | Overlap at 200% zoom |
| --- | --- | --- |
| 18 (default) | 3 to 4 pixels | 7 to 8 pixels |
| 12 | 9 to 10 pixels | 19 to 20 pixels |

A second cause gives an overlap of up to 5 pixels: the area also reserves room for the squiggle that marks a lint finding on an annotation, with or without a finding (`LayoutResult`:88-91, 264-269), and the distance does not.

The Javadocs permit an overlap for drawing only (`StaffLinesLayout`:40-45, `StaffPanel`:53-56, `LineSpacing`:52-55). None mentions the mouse.

**What to do instead.** One sound correction was found, in two parts:

1. `StaffLinesLayout.computeGeometry` keeps the staves at least 11 staff spaces apart, which is the sum of the two reserves.
2. The area that takes mouse events ends where the next line starts. `StaffLinesLayout.layoutContainer` sets that limit, and an override of `contains` in `LineComponent` applies it. This also covers the squiggle and one pixel of rounding.

**A related gap.** The area of a line ends at the middle of its highest and its lowest pitch (`StaffPosition.atSs`:107). Those two pitches have half the click height of the others, on every line of every song. The correction above does not change that.

**Tests.**

- No test covers the overlap, and no unit test names `StaffLinesLayout`. The correction needs an e2e test that enters the highest pitch on the second line of a song of empty lines.
- `PreviewAfterSongChangeTest.testANoteThatRaisesTheTopOfALowerLineLeavesThePreviewOnIt` clicks one pixel lower to avoid the line above. Part 2 makes that unnecessary.
- `BelowStaffAnnotationTest.testABelowStaffAnnotationMovesTheNextLineDown` can fail if its song starts with a distance below 11 staff spaces. That was not checked.

**Question 1: what must happen with the overlap?**

- **Make the correction.** Each pitch can be clicked on each line. Con: the look of a song with little content changes. The distance between its lines grows by about 4 pixels at 100% zoom with the default lyrics font, and by about 10 pixels with size 12. The page grows only when its content no longer fits (`ScoreView`:881-888). Con: it reverses the documented rule that the reserves never change the spacing, so those Javadocs change.
- **Change the clicks only.** The distance stays, and the overlap is divided between the two lines. Con: at 100% zoom, the lowest pitch of the upper line and the highest pitch of the lower line each keep a click height of less than 1 pixel.
- **Record it in `plans/design-pass-register.md`.** Con: the fault stays until a later pass corrects it.

**Question 2: must the area include the full height of the two outermost pitches?**

- **Yes.** Each pitch has the same click height. Con: with the correction of question 1, the distance between the lines of a song with little content grows a little more.
- **No.** Con: the highest and the lowest pitch stay harder to click than the others.

## ✅ Fix 62: Test that a switch to another application hides a row's tooltip

**Agent:** sonnet, medium

Check 9 of `src/test/manual/songscribe/ui/component/MessagesPanel.md` is done by hand: with the tooltip of a row of the Messages panel showing, a switch to another application hides the tooltip, and on return the row is deselected. An e2e test can do it with `AppDriver.switchToOtherApplicationAndBack`.

- Add one e2e method to `MessagesPanelSelectionTest`, or to the class of the Messages panel whose Javadoc fits better. Load a song whose panel lists a lint row, and make the tooltip of the row show, with the steps that `MessagesPanelDriver` has.
- Assert first that the tooltip shows and that the row is selected, so that the test cannot pass when neither happened.
- Switch to the other application and back, and assert that no tooltip shows and that no row is selected. Keep the pointer in the list until the end, because the selection also clears when the pointer leaves the list.
- In `MessagesPanel.md`, delete check 9 and its heading "Hiding the tooltip" with the paragraph below it. Change the heading "The song for checks 9 and 14" to name check 14 only, and change "These checks start" to match. Remove from the `Exercises:` header each class that no remaining check exercises.
- Add the new method to step 5 of the final check.

Read `guides/conventions/testing-common.md`, `guides/conventions/testing-e2e.md`, `guides/conventions/testing-manual.md` and `guides/subsystems/lint.md`.

**Result:** An e2e test now selects a row of the Messages panel, switches to the Finder and back, and checks that the tooltip is hidden and that no row is selected. Check 9 of the manual checklist is deleted.

- `ReturnClickTest` checks that the click that brings the application back enters no note, and that the next click at the same point enters one. It uses `AppDriver.returnFromOtherApplicationWithClickAt`, which fails with a message when a Finder window covers the point.

## ✅ Final check

**Agent:** opus, medium

1. Run `ide_optimize_imports` on each changed Java file.
2. Compile with `./scripts/compile.sh --test`, and correct each error.
3. Search the e2e package, `guides/` and `src/test/manual/` for each name that a fix deleted or renamed.
4. Run the unit test classes that cover the fixes: `SongMetadataTest`, `SongLyricWordsTest` (fix 1), `LineMetronomeMarkTest` (fix 6), `LineSpansTest`, `SongSettingsControllerTest` and `NumericRangeTest` (fix 49). Fixes 55 to 59 add and change no unit test.
5. The main session runs the e2e tests, in this order. First, in one run, the methods that are new or whose assertions changed:
   - `LyricEditorCommitTest.testNewAsksToSaveASyllableThatIsStillInTheEditor` and `GraceEntryTest.testAFileOpenedBeforeTheHostEndsGraceEntryAndEnablesTheCommandsThatItDisables` (fix 2). `GraceEntryTest.testAGraceNotePressedAndDraggedAwayIsRemovedOnRelease` (fixes 27 and 35).
   - `SongSettingsDialogTest.testTakeFillsTheTitleFromTheLyricsAndChangesThePreview` (fixes 1 and 32).
   - `PlayBlockedByLintTest.testBalancedRepeatsGiveThePlayTooltip` and `testUnbalancedRepeatsDisablePlayAndItsTooltipGivesTheReason` (fix 5).
   - `MetronomeCommandsTest.testAddingOneMarkDisablesTheOthersCommandAtOnceAndUndoEnablesIt` (fix 6).
   - `LyricEditorAcrossLineBreakTest.testAMelismaExtendedBackAcrossALineBreakRedrawsTheLineBefore` (fix 33).
   - `PreferencesDialogTest`: `testInvokingPreferencesWhileTheWindowIsOpenShowsNoSecondWindow` (fix 3), `testAPlayCheckShowsItsStoredValueAfterReopening` (fix 34), `testEachAppearanceRadioSelectsOnOneClickAndRetintsTheApplication` (fix 40) and `testAPageSizeChangeLaysOutTheOpenScoreAgain` (fix 47).
   - `SpeedRangeTest.testARefusedPasteAtAnInsertionPointKeepsPasteMode` (fix 36).
   - `KeyMoveStrandsKeyChangeTest`, every method (fixes 37 and 50).
   - `GraceEntryTest.testAPlacedHostFormsAPairAndTheToolbarShowsTheQuarterNote` (fix 54). It makes two quick clicks at different points. If the second does nothing, the robot counts clicks at different points as one gesture. Correct that in `AppDriver.clickAt`, not in the application.
   - `PreviewAfterSongChangeTest`, every method, and `GraceEntryTest.testEscapeBeforeTheHostPlacesThePreviewAgain` (fix 53).
   - `LaterClicksOfAGestureTest`: `testATripleClickEntersOneNoteAsOneUndoStep`, `testADoubleClickWithTheGraceNoteEntersOneGraceNoteThatWaitsForItsHost` and `testADoubleClickThatPlacesAPasteOnlyPastes`. `AttributionBlockTest`: `testADoubleClickOnTheBlockOpensTheAttributionTab` and `testInEditModeADoubleClickOnTheBlockOpensTheAttributionTab` (fix 54).
   - `SongTempoDialogTest.testInEditModeADoubleClickOnTheMarkEntersANoteAndOpensNoDialog` (fixes 38, 53 and 54).
   - `MessagesPanelSelectionTest`: `testAClickOnARowWhoseLineIsOutOfViewScrollsTheWholeLineIntoView` and `testAClickOnARowWhoseLineIsPartlyInViewScrollsTheWholeLineIntoView` (fix 39).
   - `MessagesPanelToggleTest`: `testTheStatusIconsDiffer` (fix 40) and `testTheIconShowsTheStatusOfTheSong` (fix 48). `MessagesPanelMarksTest`: `testTheMissingLyricAndTheAnnotationMarksAreDrawnInTheLintColor` (fix 40), `testAHoveredRepeatBarIsNotDrawnInTheLintColor` (fix 41) and `testABarlineLeftFirstIsRemovedAndOneUndoRestoresIt` (fix 42).
   - `LyricEditorCommitTest.testTheScoreKeysWorkAfterTheEditorLosesTheFocus`, which is new (fix 55).
   - `MessagesPanelMarksTest`: `testALintedRepeatBarIsDrawnInTheLintColor`, `testASelectedRepeatBarIsDrawnInTheSelectionColor` and `testAHoveredRepeatBarIsNotDrawnInTheLintColor`, because the helpers that they call changed (fix 58).
   - `MessagesPanelSelectionTest.testASwitchToAnotherApplicationClearsTheSelectionAndHidesTheToolTip` (fix 62) and `ReturnClickTest`.
   - `LyricEditorAtRepeatTest`, every method (fix 43).
   - `CommandsAfterPlaybackTest`, every method (fixes 5 and 23).
6. Then every e2e method that did not run in step 5. The reason is *new or changed*: each one calls `AppDriver`, and almost all call `ScoreDriver` and `loadFixture` or `newSong`, which fixes 2, 4, 5, 10 and 14 change. Fixes 53 and 54 also change what each click and each Undo in edit mode does. This is the whole suite, so ask the user before the run.
7. For fix 25, ask the user before this check: add a temporary failure to the setup method of one e2e class, run that class and one other, and confirm that the second does not run. Then do the same with a failure in a field of the class. Remove the temporary code.
8. For fixes 56, 57 and 59, the main session sends real open and print events to a temporary application bundle. Ask the user before you start the application, because the user enters a note and closes the alerts. Run the commands in one `bash` session, from the project directory, after the compile of step 2.

   Build the bundle outside the project. `./gradlew -q printClasspath` is the command that `scripts/run.sh` uses. The bundle has preferences of its own, so it does not touch the user's recent files. It takes its file types from `writer.Info.plist`, so the events arrive only when fix 59 is correct.

   ```bash
   source scripts/set-java-home.sh
   check_dir="$(mktemp -d)"
   mkdir "$check_dir/input" "$check_dir/prefs"
   IFS=: read -r -a entries <<< "$(./gradlew -q printClasspath)"
   jar_args=()

   for entry in "${entries[@]}"; do
     if [[ -d "$entry" ]]; then
       jar_args+=(-C "$entry" .)
     elif [[ -f "$entry" ]]; then
       cp "$entry" "$check_dir/input/"
     fi
   done

   "$JAVA_HOME/bin/jar" --create --file "$check_dir/input/SongScribe.jar" "${jar_args[@]}"
   "$JAVA_HOME/bin/jpackage" --type app-image --name SongScribeCheck \
     --mac-package-identifier org.songscribe.check \
     --input "$check_dir/input" --main-jar SongScribe.jar --main-class songscribe.SongScribe \
     --java-options "--enable-native-access=ALL-UNNAMED" \
     --java-options "--add-opens=java.desktop/com.apple.eawt.event=ALL-UNNAMED" \
     --java-options "-Dsongscribe.prefsDir=$check_dir/prefs" \
     --dest "$check_dir"
   app="$check_dir/SongScribeCheck.app"
   plutil -insert CFBundleDocumentTypes -json \
     "$(plutil -extract CFBundleDocumentTypes json -o - src/main/plist/writer.Info.plist)" \
     "$app/Contents/Info.plist"
   codesign --force --sign - "$app"
   cp src/test/resources/fixtures/{three-notes,grace-pair}.musicxml "$check_dir/"
   echo "not a song" > "$check_dir/damaged.musicxml"
   ```

   Write this script to `$check_dir/send.js`:

   ```javascript
   ObjC.import('Foundation');

   function code(text) {
     return text.split('').reduce((value, letter) => value * 256 + letter.charCodeAt(0), 0);
   }

   // Arguments: the process id, "odoc" (open) or "pdoc" (print), and the absolute file paths.
   function run([pid, eventId, ...paths]) {
     const Descriptor = $.NSAppleEventDescriptor;
     const files = Descriptor.listDescriptor;
     paths.forEach((path, index) => files.insertDescriptorAtIndex(
       Descriptor.descriptorWithFileURL($.NSURL.fileURLWithPath($(path))), index + 1));
     const event = Descriptor.appleEventWithEventClassEventIDTargetDescriptorReturnIDTransactionID(
       code('aevt'), code(eventId), Descriptor.descriptorWithProcessIdentifier(Number(pid)), -1, 0);
     event.setParamDescriptorForKeyword(files, code('----'));
     // 0x1: do not wait for a reply.
     event.sendEventWithOptionsTimeoutError(0x1, 5, $());
   }
   ```

   Start the application with two files:

   ```bash
   "$app/Contents/MacOS/SongScribeCheck" "$check_dir/grace-pair.musicxml" "$check_dir/three-notes.musicxml" &
   pid=$!
   send() { osascript -l JavaScript "$check_dir/send.js" "$pid" "$@"; }
   ```

   The splash goes, and the main window shows `grace-pair`. Then one alert says that the other files were not opened. Close it. Then send each event below, and close every alert before the next one. "The print alert" is "Printing is not yet implemented.", or the alert that the song has errors.

   | Command | Expected result |
   | --- | --- |
   | `send odoc "$check_dir/three-notes.musicxml" "$check_dir/grace-pair.musicxml"` | `three-notes` shows, then one alert that the other files were not opened. |
   | `send pdoc "$check_dir/grace-pair.musicxml" "$check_dir/three-notes.musicxml"` | `grace-pair` shows, then the alert about the other files, then the print alert. |
   | `send pdoc "$check_dir/damaged.musicxml"` | An alert about the file shows. `grace-pair` stays, and no print alert shows. |
   | `send odoc "$check_dir/damaged.musicxml" "$check_dir/three-notes.musicxml"` | An alert about the file shows, then the alert about the other files. `grace-pair` stays. |
   | The user enters a note. Then `send pdoc "$check_dir/three-notes.musicxml"`, and Cancel at the save question. | `grace-pair` stays with the new note, and no print alert shows. |
   | `send odoc "$check_dir/three-notes.musicxml" "$check_dir/damaged.musicxml"`, and Cancel at the save question. | `grace-pair` stays with the new note, and no other alert shows. |

   Quit the application with "Don't Save". Then delete `$check_dir`. When no event arrives, check first that the bundle's `Info.plist` holds `CFBundleDocumentTypes`.
9. No other manual check is open: step 8 covers the checks in `MainFrame.md`.

**Result:** Steps 1 to 4 are complete. Step 5 is complete, except for the methods of fix 55 that it marks as still open: each other method that it names passed. Steps 6 to 8, fix 62 and finding 61 are open.

- The import cleanup ran on each changed Java file and changed none of them.
- `./scripts/test.sh` built the production code and all the tests, the e2e tests included, with no error. It ran the six unit test classes of step 4: 121 tests passed and none failed, so nothing needed a correction.
- No guide, manual checklist or e2e comment uses a name that a fix deleted or renamed.
- The field `line` of `LyricEditor` is still necessary after fix 60. The editor reads it to check that a lyric fits, to commit the lyric, to state its position and to write its log.
- Step 5 now gives the exact name of each method that it named only by its fix. Each test that the section names is in the code.
- Step 5 ran in four runs. Three methods failed first, each through a fault in the test code, and passed after the correction: the click on Key Change (fix 24), the kind of extender (fix 33), and a click point that was one pixel wrong (fix 53). `AttachmentNotHeldReportTest.testANoteThatBecomesABarlineLosesItsMarksAndOneUndoRestoresThem` also passed, because it uses the new barline helper of fix 24.
- The change of `AppDriver.clickToolbarButton` in fix 24 came after the pass of the `GraceEntryTest` and `CommandsAfterPlaybackTest` methods of step 5, of two `LaterClicksOfAGestureTest` methods and of the melisma method of `LyricEditorAcrossLineBreakTest`. Run these again in step 6.
