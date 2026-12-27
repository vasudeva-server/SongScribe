# Design Pass — `ui/component`: `ActivationGate`, `SongDocument`, `StartingMarkPrompt`

Run by `/design-pass 25g` — register row `25g + 25i + 25m`, *Activation gate, song document and
starting mark prompt*.

**Status:** 🔄 in progress

**Target.** Production:

- `src/main/java/songscribe/ui/component/ActivationGate.java`
- `src/main/java/songscribe/ui/component/SongDocument.java`
- `src/main/java/songscribe/ui/component/StartingMarkPrompt.java`
- `src/main/java/songscribe/message/notification/MouseInputDidBecomeAvailableNotification.java`
- `src/main/java/songscribe/message/notification/ApplicationDidEnterBackgroundNotification.java`

Tests: `src/test/java/songscribe/e2e/StartingMarkPromptTest.java`, and the method of
`src/test/java/songscribe/e2e/ClickGestureTest.java` that *Findings claimed* names. No other test
is named for a type of the target. A unit test of the target goes in
`src/test/java/songscribe/ui/component/`.

| Step | Status | Gate | Plan | Notes |
|---|---|---|---|---|
| 1 Map | ✅ | ✅ | — | |
| 2 Class design | ✅ | ✅ | — | `findings-2.md` holds steps 2 and 3 |
| 3 Unrepresentable states and placement | ✅ | ✅ | — | in `findings-2.md` |
| 4 Contracts | ✅ | n/a | — | |
| 5 Tests and test-only surface | ✅ | n/a | — | `ui/component/ActivationGateTest` added; the e2e tests of *Target* are kept as they are; no test-only surface found. No unit test checks the delay of `ActivationGate` or the cancel of its timer in `appMovedToBackground`, because each needs a real clock; `AppDriver.switchToOtherApplicationAndBack` exercises the plain delayed return |
| 6 Coverage and mutation | ✅ | n/a | — | mutation is opportunistic |
| 7 Review | ✅ | n/a | — | Changed: `ActivationGate` posts `MouseInputDidBecomeAvailableNotification` when nothing holds the mouse back, takes a `JRootPane`, and is package-private where only `MainFrame` calls it. `EntryGesture` forgets an entry through its own listener, and a press on a line first places the preview, so the second click of a double-click acts after a dialog, an alert or About closes. User: the preview at launch stays as it is; the second click always acts. Advisor: the finding against the filter of `ActivationGateTest.casesBeforeInstall` is wrong, because no press reaches a pane that nothing holds. Declined: that one, and a window built on the wrong thread, which `SongScribe.main` already prevents. No workaround |
| 8a Suite gate | ✅ | n/a | — | Step 8 must run these e2e methods. New: `ClickGestureTest.testTheClickThatClosesTheAboutWindowEntersNoNoteAndTheSecondClickOfTheDoubleClickEntersOne`, `ClickGestureTest.testTheSecondClickOfADoubleClickThatClosesADialogEntersANote`, `ClickGestureTest.testTheSecondClickOfADoubleClickThatClosesAnAlertEntersANote`, `PreviewTest.testThePreviewStandsUnderThePointerAfterAKeyClosesTheAboutWindow`, `PreviewTest.testThePreviewStandsUnderThePointerAfterAClickOnTheMainWindowClosesTheAboutWindow`, `PreviewTest.testThePreviewStandsUnderThePointerAfterTheApplicationComesBackWithoutAClick`, `PasteTest.testASwitchToAnotherApplicationCancelsAPasteThatWaitsForItsPlace` and `OpenFileTest.testTheWarningThatALineDoesNotFitShowsOneTimeForASong`. A press on a line now also runs before a grace host and in select mode: `GraceEntryTest.testAPlacedHostFormsAPairAndTheToolbarShowsTheQuarterNote` and `ClickGestureTest.testAShiftPressedAfterTheMouseButtonDoesNotExtendTheSelection`. Their helper changed: `AboutDialogTest.testSelectingAboutInTheApplicationMenuShowsTheAboutDialog`, `AboutDialogTest.testTheAboutItemIsDisabledWhileADialogIsOpen` and `PreviewTest.testThePreviewStandsUnderThePointerAfterADialogCloses` (`DialogDriver.isShowing`). Affected, because `EntryGesture` now forgets the last entry through its own listener and each press places the preview: `ClickGestureTest.testATripleClickEntersOneNoteAsOneUndoStep`, `ClickGestureTest.testADoubleClickWithTheGraceNoteEntersOneGraceNoteThatWaitsForItsHost` and `ClickGestureTest.testADoubleClickThatPlacesAPasteOnlyPastes`. Its click ends the background state through the changed press listener: `ClickGestureTest.testTheClickThatBringsTheApplicationBackEntersNoNoteAndTheNextClickEntersOne`. No test covers a double-click on a button of a native file dialog. The Java robot can set the click count itself, so these tests prove what the app does with a click count of 2, not that the system carries the count from one window to another |
| 8b Visual gate | ✅ | n/a | — | the 17 e2e methods passed; no drawing package reached, no comparison. The e2e methods are in the *Notes* of 8a. `ClickGestureTest.testTheSecondClickOfADoubleClickThatClosesADialogEntersANote` revisions: 1 |
| 9 Close out | ⏳ | n/a | — | |

## Findings claimed

- `SongDocument` (`SongDocument.java:69`) builds the song's one `UndoHistory`. `carry-forward.md`
  keeps this finding for pass 25z, with the handlers of `ModifiedStateDidChangeNotification`: when
  the construction moves, correct it there.
- `e2e/ClickGestureTest.testTheClickThatBringsTheApplicationBackEntersNoNoteAndTheNextClickEntersOne`
  (`src/test/java/songscribe/e2e/ClickGestureTest.java:139`) failed one time during pass 19b (seed
  -3666209204793921821) and passed on the next run. The click reached the application and brought it to
  the front, and then for 10 seconds no component had the focus or the glass pane still blocked clicks:
  the run did not say which. The cause is not known. The timeout message of `AppDriver.awaitReturn`
  (`src/test/java/songscribe/e2e/AppDriver.java:865`) now names the focus owner, the focused window, the
  active window and the state of the glass pane, so read it at the next failure.
- `StartingMarkPrompt` answers its question with an `Optional<StartingMark.Answer>`, which is
  empty for Cancel, by decision of pass 26c: `StartingMark.Answer` holds only what `apply` can do.

## Findings raised

- **→ Step 4.** The class Javadoc of `ActivationGate` (`ui/component/ActivationGate.java:35-44`) states
  which methods post the notifications and that the two reasons are tracked separately, which is the
  implementation. The comment at `:33`, about `MouseEvent`, stands apart from the import that it
  explains.
- **→ Step 4.** The Javadoc of `ApplicationDidBecomeActiveNotification` and of
  `ApplicationDidEnterBackgroundNotification` name their poster. What a handler needs is when each
  arrives: the first one later than the activation of the window, when the mouse position can be read
  again.
- **→ Step 4.** `SongDocument.getLintReport` (`ui/component/SongDocument.java:120`) and
  `ScoreView.getLintReport` (`ui/component/ScoreView.java:549-552`) state the same promise about the
  instance of the report.

## Domain promises decided

None: the pass wrote no promise about music.
