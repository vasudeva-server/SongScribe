# Design Pass — `ui/component`: toolbars, buttons and status bar

Run by `/design-pass 25j` — register row `25j + 25w + 25x + 25y`, *Toolbars, buttons and status bar*.

**Status:** 🔄 in progress

**Target.** Production:

- `src/main/java/songscribe/ui/component/MainToolbarPanel.java`
- `src/main/java/songscribe/ui/component/Toolbar.java`
- `src/main/java/songscribe/ui/component/ToolbarButton.java`
- `src/main/java/songscribe/ui/component/ToolbarToggleButton.java`
- `src/main/java/songscribe/ui/component/ToolbarSurfacePanel.java`
- `src/main/java/songscribe/ui/component/StatusBar.java`
- `src/main/java/songscribe/ui/component/ZoomStatusBarPanel.java`
- `src/main/java/songscribe/ui/component/BasePopupButton.java`
- `src/main/java/songscribe/ui/component/BarlinePopupButton.java`
- `src/main/java/songscribe/ui/component/StaffAnnotationPopupButton.java`
- `src/main/java/songscribe/ui/component/TupletPopupButton.java`
- `src/main/java/songscribe/ui/component/ModeCycleButton.java`

Tests: no unit test class is named for a type of the target. A unit test of the target goes in
`src/test/java/songscribe/ui/component/`. The e2e
tests whose subjects are in the target, with the untriaged ones that *Findings claimed* names:

- `src/test/java/songscribe/e2e/MenuButtonTest.java`
- `src/test/java/songscribe/e2e/LeafDrawingTest.java`
- `src/test/java/songscribe/e2e/ZoomTest.java`

`src/test/java/songscribe/e2e/PreviewTest.java` and `src/test/java/songscribe/e2e/AppDriver.java` also
name types of the target.

| Step | Status | Gate | Plan | Notes |
|---|---|---|---|---|
| 1 Map | ✅ | ✅ | — | |
| 2 Class design | ✅ | ✅ | — | For the report of step 9: the hover shade of the mode button is now that of the other push buttons of the toolbar (`Button.toolbar`), not that of the toggle buttons beside it |
| 3 Unrepresentable states and placement | ✅ | ✅ | — | |
| 4 Contracts | ✅ | n/a | — | |
| 5 Tests and test-only surface | ✅ | n/a | — | New e2e method, compiled and not run: `MenuButtonTest.testTheBarlineButtonStaysSelectedOverAChosenBarlineWhileItsMenuOpensAndCloses` |
| 6 Coverage and mutation | ✅ | n/a | — | |
| 7 Review | ⏳ | n/a | — | The review is complete, and it leaves no finding open. 21 findings were fixed, and two more that the fix agents found. The advisor declined two (`MainToolbarPanel` stays public, and `MenuButtonTest` keeps its two ways to click), narrowed the one on the name methods of `ElementType`, and approved `hideActionText` in `UIAction.configureButton`. Decisions of the user, all in *Settled promises*: a menu below a button starts at the visible face (the zoom menu moves 2 pixels to the right); a load removes a bar, a repeat, a breath mark, a tempo change and a beat change from the inside of a tuplet and reports each (`TupletContentLoadPass`, `TupletLoadPass`); the own number of a selected tuplet is always available. An edit that deletes only a bar, a breath mark or a key change inside a tuplet now keeps the tuplet. No test ran in the review. For step 8: the tests or helpers of `MenuButtonTest`, `ScoreModeKeysTest`, `PreviewTest` and `AttachmentDialogTest` changed, with `AppDriver` and `ScoreDriver`. |
| 8a Suite gate | ⏳ | n/a | — | |
| 8b Visual gate | ⏳ | n/a | — | |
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

- **(25y)** The action of a zoom stop has one lookup, `Actions.zoomStopAction` (`ui/action/Actions.java:271`),
  which is total: every `ZoomStop` has a command, and a stop with no keyboard shortcut only has no accelerator. `ZoomAction` holds one function that gives the next stop,
  and exits with an error when it is performed at a limit, because it is disabled there. `Toolbar.showAsToolbarButton`
  (`ui/component/toolbar/Toolbar.java:54`) gives a button outside a toolbar its flat look and takes the focus off.
- **(25x)** `MenuWillOpenNotification` is posted by `BasePopupButton.popupMenuWillBecomeVisible`,
  and no handler takes it as its parameter type. Unless a catch-all handler reads it, it is dead.
- **(25x)** The command that makes a tuplet or changes its number is
  `makeTuplet` (`ui/MusicEditOperations.java:346`), and `Actions.tupletActions` lists its six actions. It is not a
  toggle: the number that is already there does nothing. What the menu shows is a `TupletMenuState`, which checks a
  number only when the selection is exactly that tuplet (*Settled promises*, *Tuplets*). `TupletAction` reads its check mark
  from that state again on each change of the selection and of the song, through `SelectionMirroredUIAction`. To get the
  command of one grade, call `Actions.tupletAction` (`ui/action/Actions.java:275`), and do not search the list. Each action
  asks `tupletMenuState()` for itself, by a decision of pass 24d, because `SelectionCoordinator` caches the answer by range.
- **(25x)** `PopupMenuButton.showOnFace` (`ui/component/PopupMenuButton.java:92`) shows the icon, the enabled state and
  the command name of an action on the button, and does not make it the action of the button. It leaves the selected state
  alone, because on this button that state means that its popup is open. `PopupMenuButton` holds no current action: pass 24d
  deleted the field and its reader, which nothing used.
- **(25w, 25x, 25y)** The bus holds a process listener strongly, and a subscription made with
  `MessageSubscription.addProcessListener` cannot be ended (`message/MessageSubscription.java:53-64`).
  A pass that judges one of its callers decides only whether the listener has an owner, not
  whether it stays reachable. The callers in this target:
  `ui/component/StatusBar.java:89`, `ui/component/TupletPopupButton.java:56`,
  `ui/component/ModeCycleButton.java:62`.
- **(25x)** `TupletPopupButton` reads the notifications below.
  `DocumentDidLoadNotification` and `ActiveScriptDidChangeNotification` hold no
  song, and `LintInputsDidChangeNotification` holds no state
  (`message/notification/LintInputsDidChangeNotification.java:26-28`). Pass 14b removed the
  song because no handler of the three read it; the song is on `SongDidChangeNotification`,
  which is posted with the mutations of that song. A handler of a load reaches the new song
  through the view. A pass gives either notification a song only together with a handler that
  reads it.
- **(25y)** `ModeCycleButton` writes no check mark, because each `ModeAction` sets its own. It takes its enabled state from `actions.modeActions.of(Mode.SELECT)`
  (`ui/component/ModeCycleButton.java:60`), and computes none. Do not make it follow `cycleModeAction`, which is off
  while the user edits text, because M is a letter.
- **(25x)** `TupletMenuItems.rebuild` takes a `JPopupMenu`, because a `JMenu` keeps its items in one:
  `TupletPopupButton` passes its popup, and `NotationMenu` passes `getPopupMenu()`. It stays a class of static methods,
  because its two readers own different menus and it holds no state.
- **(25x)** `SelectionMirroredUIAction` sets its check mark again after each click, because Swing clears
  the mark of a checked item before the command runs. `TupletMenuItems.rebuild` lists a command that is enabled or
  checked, and asks nothing else. `CommandUndoTest.testAClickOnTheCheckedTripletItemKeepsItsCheckMarkAndAddsNoUndoStep`
  tests the menu. No test clicks the checked number in the popup of the toolbar.
- **(25w, 25x, 25y)** `ui/component/AttachedPopup` (`AttachedPopup.java:38`) is the one owner of a menu
  that a button opens. It is not a button: `BasePopupButton` (`:44`) and `ZoomStatusBarPanel` (`:52`) each hold one,
  and so does `ChevronMenuButton`. Its `click()` (`:99`) shows the menu, or leaves it closed when the press of the
  same click closed it. It also gives a closed menu the colors of a new theme. Do not ask where the mouse is, and
  do not override `updateUI` for the popup, in a button.
- **(25w, 25x, 25y)** Pass 25d added e2e tests, which are untriaged for these rows:
  `MenuButtonTest` (the barline button, 25x; the zoom percentage, 25y),
  and `LeafDrawingTest.testTheStatusBarAndTheToolbarDrawTheirSeparatorLines` (25j, 25w). No e2e test clicks the staff annotation
  button or the tuplet button.
- **(25j)** `UIAction` alone writes and reads the icon of an action, so it also shows itself on a button:
  `configureButton` (`ui/action/UIAction.java:390`), `showFaceOn` (`:406`) for a button that has a tooltip and a
  selected state of its own, and `showPropertyChange` (`:418`), which a button calls from `actionPropertyChanged`.
  `setIcon` (`:369`) keeps an action to one kind of icon, a `FontIcon` or a drawn one. Do not move these to a helper in
  `ui/component`: the keys would become public.
- **(25j)** Every action of `ToolbarButton` and `ToolbarToggleButton` is a `UIAction`, and both cast it with no test.
  A button with no action (`ModeCycleButton`, `BasePopupButton`) calls the constructor of `ToolbarToggleButton` with no
  argument (`ui/component/ToolbarToggleButton.java:36`). `BasePopupButton` takes its `ToolTip` in its constructor
  (`ui/component/BasePopupButton.java:48`), so a refresh of the current action cannot replace it.
- **(25j)** Pass 26f4 added this e2e test, which is untriaged:
  `MenuButtonTest.testAMenuButtonKeepsItsOwnToolTipWhenItShowsAnotherItem`.
- **(25j)** `ui/playback/PlaybackActions` (`:49`) holds the four playback actions in final fields.
  Its constructor builds them and then calls `updateEnabledState` on each, so no action can be read before it is set.
  `PlaybackToolbar` takes it in its constructor (`ui/component/toolbar/PlaybackToolbar.java:29`). `Actions`
  has the same form. `PreferenceToggleAction` is final: a new toggle of a preference is an
  instance of it, and not a subclass.
- **(25x)** `TupletPopupButton`, `ModifyNoteToolbar` and `MainToolbarPanel` take the `MusicEditOperations` of the
  score view in their constructors (`ui/component/MainFrame.java:630`), and none takes the `ScoreViewController`. The
  controller holds only commands, and it has no answer about the selection: ask `MusicEditOperations.tupletMenuState()`.
- **(25j, 25x, 25y)** `SelectionCoordinator` announces each change of the selection or of the
  active line itself, once (`ui/selection/SelectionCoordinator.java:167`). A caller that changes the selection calls
  nothing afterwards. Two explicit calls of `ScoreView.selectionChanged()` are left on purpose, because no change of the
  selection goes with them: `ScoreView.startDocument` and `ScoreViewController.makeTuplet`. `ScoreView` has no forward to
  the selection: ask `getSelectionCoordinator()`.
- **(25y)** `ScoreView.setMode` (`ui/component/ScoreView.java:691`) is the whole change of mode, with the
  preview and the notification. The edit mode belongs to the view: `ScoreView.editMode()` (`:395`) gives the one
  `EditModeManager` of that view, which holds its `EntryState` and its `LastInsertion`. Put no static back.

## Findings raised

Anything surfaced that was not this target's to fix, and anything a step turned
up that belongs to a later step's axis — the latter is picked up by that step's
findings document rather than argued where it was found. Harvested at step 9 to
`plans/design-pass-register/carry-forward.md`, before this file is deleted.


## Domain promises decided

Every domain promise step 4 wrote that no earlier decision settles, grouped by class, in the
five-line form of `reference/classification.md`. Step 7 asks the user about this
list before the review starts.
