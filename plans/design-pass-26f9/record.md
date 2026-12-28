# Design Pass — `ui/menu` and `MacNativeMenuController`

Run by `/design-pass 26f9` — register row `26f9`, *Menus*.

**Status:** 🔄 in progress

**Target.** Production, under `src/main/java/songscribe/`: `ui/menu/MainMenuBar.java`,
`ui/menu/FileMenu.java`, `ui/menu/OpenRecentMenu.java`, `ui/menu/EditMenu.java`,
`ui/menu/NotationMenu.java`, `ui/menu/WindowMenu.java`, `ui/menu/TupletMenuItems.java`,
`ui/menu/package-info.java`,
`ui/menu/PlaceholderMenuItem.java`, `prefs/RecentDocuments.java`,
`ui/platform/mac/MacNativeMenuController.java`. Tests, under `src/test/java/songscribe/`:
`prefs/RecentDocumentsTest.java`, `ui/menu/package-info.java`, and the untriaged e2e methods that
*Findings claimed* names in `e2e/OpenFileTest.java` and `e2e/AboutDialogTest.java`.

| Step | Status | Gate | Plan | Notes |
|---|---|---|---|---|
| 1 Map | ✅ | ✅ | — | |
| 2 Class design | ✅ | ✅ | — | |
| 3 Unrepresentable states and placement | ✅ | ✅ | — | |
| 4 Contracts | ✅ | n/a | — | |
| 5 Tests and test-only surface | ✅ | n/a | — | |
| 6 Coverage and mutation | ✅ | n/a | — | |
| 7 Review | ✅ | n/a | — | Result: Windows and Linux had no way to open About, so a Help menu that holds it comes last there (the user's decision in GitHub issue #227). A stored recent file with a path that is not absolute is left out. The rules of the recent-files list are contracts of `RecentDocuments`, tested there, and `RecentDocumentsManagerTest` is deleted. `MacNativeMenuController` asks the JDK object with `respondsToSelector:` before each private message, and no run of the app confirmed this yet. The advisor moved the name of the title label to `ComponentNames`, and confirmed three declined findings: the place of the rule in `NotationMenu`, the public `RecentDocuments.MAX_SIZE`, and no precondition on `MacNativeMenuController.install`. No fix is a workaround, and no finding is open. The new and changed tests did not run yet. |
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

- `Actions` builds the File menu commands and the three Insert Line commands.
  `FileMenu` builds only Quit (outside macOS), `OpenRecentMenu` builds the Open Recent commands, and each calls `updateEnabledState` itself. The
  menu is the only reader of the Quit command, so do not put it into `Actions`. The Close command is a second factory of
  `QuitAction`, because the close of the main window is a quit.
- `RecentDocuments.labels` gives the text of each Open Recent entry, and `RecentDocumentsTest` covers it.
  The constructor of `RecentDocuments` makes the paths absolute, with none twice, for any list that the preferences
  file holds.
- Shared with pass 25x. The command that makes a tuplet or changes its number is
  `makeTuplet` (`ui/MusicEditOperations.java:313`), and `Actions.tupletActions` lists its six actions. It is not a
  toggle: the number that is already there does nothing. What the menu shows is a `TupletMenuState`, which checks a
  number only when the selection is exactly that tuplet (*Settled promises*, *Tuplets*). `TupletAction` reads its check mark
  from that state again on each change of the selection and of the song, through `SelectionMirroredUIAction`. To get the
  command of one grade, call `Actions.tupletAction` (`ui/action/Actions.java:277`), and do not search the list. Each action
  asks `tupletMenuState()` for itself, by a decision of pass 24d, because `SelectionCoordinator` caches the answer by range.
- The bus holds a process listener strongly, and a subscription made with
  `MessageSubscription.addProcessListener` cannot be ended (`message/MessageSubscription.java:53-64`).
  A pass that judges its caller decides only whether the listener has an owner, not whether it stays
  reachable. The caller: `ui/platform/mac/MacNativeMenuController.java:64`.
- Shared with pass 25v. Pass 28a made the property of a preference the only report of its
  change, so no notification on the bus names a preference. `OpenRecentMenu` follows
  `RecentDocumentsManager.recents()` (`ui/menu/OpenRecentMenu.java:52`) through a process `Bindings` of its own.
- Untriaged e2e test of pass 28a:
  `OpenFileTest.testAnOpenedFileIsListedInOpenRecentAndOpensAgainFromThere`. Triaged: keep.
- Untriaged e2e tests of pass 23a: the five methods of `OpenFileTest`
  whose names start with `testASongRequested` or `testTwoSongsRequested`. Triaged: keep.
- Each action of the Notation menu states in its own rules that a selected line turns it off, with
  `AvailabilityRules.onSelectedLine(LineRule.DISABLES)` (`ui/action/AvailabilityRules.java:45`). `NotationMenu` sets nothing on an
  action, by a decision of pass 24a, because the rule then does not depend on whether the menu was built. An action that a
  later change adds to the menu must state the rule itself.
- Shared with pass 25z. The menu bar is in the main window on every system, by a decision of the user. On Windows and
  Linux nobody saw the menus, and no test covers them, because the suite runs on macOS. `KeyboardManager` of the JDK gives
  a shortcut to the menu bar only when no binding of the root pane consumed it, so a command runs once. Keep both the
  binding and the accelerator.
- Shared with pass 25x. `SelectionMirroredUIAction` sets its check mark again after each click, because Swing clears
  the mark of a checked item before the command runs. `TupletMenuItems.rebuild` lists a command that is enabled or
  checked, and asks nothing else. `CommandUndoTest.testAClickOnTheCheckedTripletItemKeepsItsCheckMarkAndAddsNoUndoStep`
  tests the menu. No test clicks the checked number in the popup of the toolbar.
- Every message to an AppKit object goes through `ObjC.onMainThread`
  (`ui/platform/mac/ObjC.java:496`), because the event thread is not the main thread of macOS.
  `MacNativeMenuController` discovers and changes the
  native items on the main thread (`ui/platform/mac/MacNativeMenuController.java:63`, `:71`). `onMainThread`
  waits for its work, through a list of run loop modes that holds `AWTRunLoopMode`: without that mode, the call and
  `LWCToolkit.invokeAndWait` block each other. Pass 26f2 refused a form that queues work and does not wait,
  because the title of the window would show in the wrong place at every start, and an exception would need its own path.
  The rule that a type of the package is for macOS only is stated once, in `package-info.java`.
- Untriaged e2e test of pass 26f2: `AboutDialogTest.testTheAboutItemIsDisabledWhileADialogIsOpen`.
  Triaged: keep.
- Untriaged e2e test of pass 26f4:
  `AboutDialogTest.testSelectingAboutInTheApplicationMenuShowsTheAboutDialog`. Triaged: keep.
- An action is off when it is built, and the code that builds it calls
  `updateEnabledState` after the constructor of its class returns: `register` of `Actions`, which its constructor calls (`ui/action/Actions.java:268`),
  the constructor of `PlaybackActions` (`ui/playback/PlaybackActions.java:77-80`), `FileMenu` for Quit
  (`ui/menu/FileMenu.java:59`) and `OpenRecentMenu` for each of its commands (`ui/menu/OpenRecentMenu.java:71`). Do not evaluate an action in a constructor, because the rule of a subclass then runs
  before its fields are set. No e2e test sees the enabled state at launch, because the app starts one time in a run.

## Findings raised

Anything surfaced that was not this target's to fix, and anything a step turned
up that belongs to a later step's axis — the latter is picked up by that step's
findings document rather than argued where it was found. Harvested at step 9 to
`plans/design-pass-register/carry-forward.md`, before this file is deleted.

- Not established: whether the About and Settings items of the macOS application menu can be used while a
  `JOptionPane` alert is up. Only a `BaseDialog` posts `DialogVisibilityDidChangeNotification`
  (`ui/dialog/VisibleDialogs.java:71`, `:93`), and `MainFrame.performFromApplicationMenu` checks only those.
  A run of the app shows it.

## Domain promises decided

Every domain promise step 4 wrote that no earlier decision settles, grouped by class, in the
five-line form of `reference/classification.md`. Step 7 asks the user about this
list before the review starts.
