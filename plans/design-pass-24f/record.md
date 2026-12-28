# Design Pass — dialog, file and window commands of `ui/action`

Run by `/design-pass 24f` — register row `24f + 24g + 24h + 24i`, *Dialog, file and window commands*.

**Status:** ⏳ not started · 🔄 in progress · ✅ complete

**Target.** Production, all in `src/main/java/songscribe/ui/action/`:

- 24f, dialog openers: `DialogOpenAction.java`, `SongSettingsOpenAction.java`, `PreferencesOpenAction.java`,
  `AboutOpenAction.java`, `AnnotationAction.java`, `BeatChangeAction.java`, `TempoChangeAction.java`,
  `KeyChangeAction.java`
- 24g, file commands: `NewAction.java`, `OpenAction.java`, `OpenRecentAction.java`, `ClearRecentsAction.java`,
  `SaveAction.java`, `SaveAsAction.java`, `RevertToSavedAction.java`, `PrintAction.java`
- 24h and 24i, window and zoom commands: `QuitAction.java`, `ZoomAction.java`,
  `ZoomStopAction.java`, `ZoomWindowAction.java`, `MinimizeWindowAction.java`, `FocusScoreAction.java`,
  `ToggleMessagesAction.java`

Tests: one method of `src/test/java/songscribe/e2e/GraceEntryTest.java`
(`testADoubleClickOnTheTitleDuringGraceEntryOpensNoDialog`). No unit test covers a type of the target. The
other e2e tests that perform these actions (`OpenFileTest`, `SaveFileTest`, `SwingFileChooserTest`,
`ZoomTest`) belong to the rows that `carry-forward.md` names for them.

| Step | Status | Gate | Plan | Notes |
|---|---|---|---|---|
| 1 Map | ✅ | ✅ | — | |
| 2 Class design | ✅ | ✅ | — | |
| 3 Unrepresentable states and placement | ✅ | ✅ | — | |
| 4 Contracts | ✅ | n/a | — | |
| 5 Tests and test-only surface | ✅ | n/a | — | |
| 6 Coverage and mutation | ✅ | n/a | — | |
| 7 Review | ✅ | n/a | — | Result of `/check --pass 24f`: one function in `MenuController` gives the folder text of an Open Recent entry, with the new `MenuControllerTest`. Where an entry shows its whole folder path, the path now starts with its drive or first slash, or with `~` for the home folder. `AttachmentOpenAction` is now `MarkDialogOpenAction`, and `Actions.zoomStopAction` returns null for a stop with no shortcut. Decision of the user: Save is dimmed during playback (*Settled promises*). The save that the question about unsaved changes makes still works during playback. Decisions of the advisor: the File menu creates the Quit command itself, because it is the only reader, on systems other than macOS; an Open Recent command has no command identifier, because nothing reads it. Nothing was declined, and no finding is left open. |
| 8a Suite gate | ✅ | n/a | — | |
| 8b Visual gate | ✅ | n/a | — | No drawing package reached, no comparison. Passed: `PlaybackTest.testSaveAndSaveAsAreDisabledWhileASongThatHasAFilePlays`, `SaveFileTest.testCancelOnTheUnsavedChangesQuestionOfCloseWindowKeepsTheSongAndItsModifiedState`. Window > Minimize and Window > Zoom get no e2e test, by a decision of the user: the system controls them. The affected tests passed. |
| 9 Close out | ⏳ | n/a | — | |

*Gate* is the state of the step's document: ⏳ not written · 📝 written, and the
advisor check is not complete · 📖 checked, and a question for the user is open · ✅ resolved ·
n/a the step has no document. Step 1 of a row that is one target, and a map that
names one system and asks nothing, have no document, and the *Gate* goes straight
to ✅. Where steps 2 and 3 share `findings-2.md`, both rows carry the same marks. A
gated step whose *Gate* is not ✅ has made no code change, so a resume reads the
document rather than the tree.

*Plan* links the step's execution plan once it has one, and is where a resume
picks up — take the first phase that plan's dashboard does not mark ✅. `—` means
the step is small enough to hold in one sitting.

*Notes* holds only a fact that a later step or a resume acts on and that no
other file holds, such as where a step with no plan stands — what is done and
what is left, so a new session can start there. An entry that starts *waits for the user* names a
question that is open outside a gate. An entry *built, not checked* names work that the
checking agent has not read. *Notes* never records a decision,
because the step's findings document holds the decision and the tree holds the
result. The one exception is the *Notes* of step 7: they hold the summary that the
review writes, with each decision of the advisor in it, because the file that held
those decisions is deleted when the review ends. It never records progress through a plan, because the plan's dashboard
holds that. When a step completes,
delete every note that no later step acts on. A finding for a later step goes in
*Findings raised*, not here.

## Findings claimed

Items taken at step 0 from `plans/design-pass-register/carry-forward.md`, and what
each turned out to be. Deleted from that file when claimed.

- The action of a zoom stop has one lookup, `Actions.zoomStopAction` (`ui/action/Actions.java:340`). `ZoomAction`
  holds one function that gives the next stop, and exits with an error when it is performed at a limit, because it is
  disabled there. `Toolbar.showAsToolbarButton` (`ui/component/toolbar/Toolbar.java:54`) gives a button outside a
  toolbar its flat look and takes the focus off. (Also tagged 25y, which keeps its own line.)
- Except for the files that the command line names, no code asks whether a file exists before it opens it. The command
  line asks, because which file opens depends on it: `MainFrame` separates the missing files,
  `ScoreView.reportMissingFiles` (`ui/component/ScoreView.java:352`) shows one alert for them, and the first file that
  exists opens. `OpenRecentAction.performAction` (`ui/action/OpenRecentAction.java`) and the `OPEN_MOST_RECENT` case of
  `MainFrame.performStartupAction` (`ui/component/MainFrame.java`) only call `MainFrame.openFile`; `SongFileLoader`
  answers `SongLoadResult.FileNotFound`, `ScoreView.openFile` shows the alert, and `MainFrame.openFileAndUpdateRecents`
  drops the file from the recents. Pass 16e deleted an existence check from each, because a file can vanish between a
  check and the read, and each check showed its own alert. Do not add one back: the *Settled promises* lines on a
  missing file depend on it. (Also tagged 25z, which keeps its own line.)
- `AnnotationAction`, `BeatChangeAction` and `TempoChangeAction` each give `MarkDialogOpenAction`
  (`ui/action/MarkDialogOpenAction.java`) one static opener of `AttachmentDialogController`
  (`editAnnotationOnSelection`, `editBeatChangeOnSelection`, `editTempoChangeOnSelection`). The opener reads
  `SelectionCoordinator.requireSingleSelectedElement`, which stops the app when no single element is selected.
  `MarkDialogOpenAction` holds `SelectionRequirement.SINGLE` and `LineRule.DISABLES` for the three. The openers stay on
  `AttachmentDialogController`: do not move one to the controller of its mark, because the lookup of the selection is
  one rule for the three.
- `SongSettingsOpenAction.openAt` (`ui/action/SongSettingsOpenAction.java`) is the only way in for a double-click on a
  part of the header. It asks the enabled state of the command, opens nothing when that is off, and answers whether it
  opened the dialog. So `ScoreComponent.clicked` and `TitleComponent.openEditor` state no condition, and
  `LineComponent.editDoubleClickedSongMark` (25s) answers what `openAt` answers. Add no condition beside a mouse
  handler. `LineComponent.clicked` keeps its playback check, for the editors, the other dialogs and the insertion. The
  factory of the action (24f) reads the song and the active script and gives them to `SongSettingsController`, which
  holds no `MainFrame`. (Also tagged 25s, which keeps its own line.)
- **→ Step 5.** Pass 23g added `e2e/GraceEntryTest.testADoubleClickOnTheTitleDuringGraceEntryOpensNoDialog`. Step 5
  kept it: its subject is the refusal of `SongSettingsOpenAction.openAt`, which the `@return` of that method states.

## Findings raised

Anything surfaced that was not this target's to fix, and anything a step turned
up that belongs to a later step's axis — the latter is picked up by that step's
findings document rather than argued where it was found. Harvested at step 9 to
`plans/design-pass-register/carry-forward.md`, before this file is deleted.

- **→ Pass 24j, Pass 26f9.** `MenuController.initFileMenu` (`ui/menu/MenuController.java:122` to `:145`) builds
  `NewAction`, `OpenAction`, the Close command, `SaveAction`, `SaveAsAction` and `RevertToSavedAction` itself, with
  `evaluated(...)`, and on systems other than macOS also the Quit command. `Actions.initialize` builds and registers
  every other single action of the row, so `Actions.allActions()` does not hold these seven.

## Domain promises decided

Every domain promise step 4 wrote that no earlier decision settles, grouped by class, in the
five-line form of `reference/classification.md`. Step 7 asks the user about this
list before the review starts.
