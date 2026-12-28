# Design Pass — `ui/action`: `Actions`

Run by `/design-pass 24j` — register row `24j`, *Action registry*.

**Status:** ⏳ not started · 🔄 in progress · ✅ complete

**Target.** Production: `src/main/java/songscribe/ui/action/Actions.java`. Tests: none. No unit test covers
`Actions`. The e2e drivers and tests in `src/test/java/songscribe/e2e/` read its fields to name the command that they
perform, and `src/test/java/songscribe/ui/action/MockEnvHelper.java` serves the unit tests of the package.

| Step | Status | Gate | Plan | Notes |
|---|---|---|---|---|
| 1 Map | ✅ | ✅ | — | |
| 2 Class design | ✅ | ✅ | — | |
| 3 Unrepresentable states and placement | ✅ | ✅ | — | |
| 4 Contracts | ✅ | n/a | — | |
| 5 Tests and test-only surface | ✅ | n/a | — | no test class, and no promise that needs one |
| 6 Coverage and mutation | ✅ | n/a | — | no test class, and no promise that needs one |
| 7 Review | ✅ | n/a | — | The review fixed all 42 confirmed findings and one that a fix agent found. The user decided: Windows and Linux show the menus (nobody saw them there, and no test covers them), and an apostrophe inside a pasted lyric word is a part of it. The main session decided that a zero-width joiner or non-joiner after a letter or mark is a part of the word. The advisor declined one object for the two points of `AppDriver.drag`, because it only moves the swap. The review added cases to `TextRuleTest`, and changed `ActionReflectorTest`, `ActionGroupTest` and many e2e classes. None of these ran yet. |
| 8a Suite gate | ✅ | n/a | — | |
| 8b Visual gate | ✅ | n/a | — | no drawing package reached, no comparison |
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

- `Actions` holds about 70 `public static` non-final fields that
  `Actions.initialize(MainFrame)` fills, under four suppressions: `NullAway.Init`,
  `StaticVariableMayNotBeInitialized`, `StaticNonFinalField` and
  `StaticVariableUsedBeforeInitialization`. A field read before `initialize()`
  is null while its type says it cannot be. That is the *constructible before
  usable* lifecycle defect in `design.md`.
- `Actions` is a static sender on the message bus. Decide whether the class is an object; if so, hand it its
  collaborators through its constructor, the `MessageCenter` among them. The bus itself becomes an object in pass 28e,
  whose entry in `carry-forward.md` gives the target: `SongScribe.main` builds one `MessageCenter` and hands it to
  `MainFrame`, which hands it on to what it builds. (Also tagged 25r, 25z and 26f11, which keep their own line.)
- The bus holds a process listener strongly, and a subscription made with `MessageSubscription.addProcessListener`
  cannot be ended (`message/MessageSubscription.java:53-64`). A pass that judges one of its callers decides only whether
  the listener has an owner, not whether it stays reachable. The caller of this target's package:
  `ui/action/ActionReflector.java`, which is reviewed. `Actions` subscribes to nothing.
- The `Actions` constructor needs `EditModeManager.init` to be complete. `ScoreView` calls that in its constructor, after
  the overlay of the preview is installed, because `InsertionPointMode` adds its marker to the view when it is built.
  (Also tagged 25v and 25z, which keep their own line.)
- An action is off when it is built, and the code that builds it calls `updateEnabledState` after the constructor of its
  class returns: the `Actions` constructor, `PlaybackController.initialize`
  (`ui/playback/PlaybackController.java:141-144`), and `MenuController` for the Quit command and each Open Recent command.
  Do not evaluate an action in a constructor, because the rule of a subclass then runs before its fields are set. No e2e
  test sees the enabled state at launch, because the app starts one time in a run. (Also tagged 26f9 and 26f11, which keep
  their own line.)
- The menu is the only reader of the Quit command, which it builds on systems other than macOS, so do not put it into
  `Actions`. The Close command is a second factory of `QuitAction`, because the close of the main window is a quit.
  (Also tagged 26f9, which keeps its own line.)
- The command that makes a tuplet or changes its number is `makeTuplet` (`ui/MusicEditOperations.java:313`), and
  `tupletActions` of `Actions` lists its six actions. It is not a toggle: the number that is already there does nothing.
  What the menu shows is a `TupletMenuState`, which checks a number only when the selection is exactly that tuplet
  (*Settled promises*, *Tuplets*). `TupletAction` reads its check mark from that state again on each change of the
  selection and of the song, through `SelectionMirroredUIAction`. To get the command of one grade, call
  `Actions.tupletAction`, and do not search the list. Each action asks `tupletMenuState()` for itself, by a decision of
  pass 24d, because `SelectionCoordinator` caches the answer by range. (Also tagged 25x and 26f9, which keep their own
  line.)
- `barlineActions` of `Actions` is a `List<BarTypeAction>`, and `FinalDoubleBarlineAction`, which chooses nothing for
  the next click and is no `ElementTypeAction`, is `finalDoubleBarlineAction`. The duration entries are held as `ElementTypeAction`, because
  the grace note entry, `GraceNoteAction`, never acts on a selection and is no `DurationTypeAction`.

## Findings raised

Anything surfaced that was not this target's to fix, and anything a step turned
up that belongs to a later step's axis — the latter is picked up by that step's
findings document rather than argued where it was found. Harvested at step 9 to
`plans/design-pass-register/carry-forward.md`, before this file is deleted.

- **→ Pass 26f11.** `PlaybackController` holds its four commands as `public static` non-final fields
  (`ui/playback/PlaybackController.java:123-126`) that `PlaybackController.initialize` fills, so a read before it gets
  null. Where the commands live follows from whether the class is an object, which that pass decides.

## Domain promises decided

Every domain promise step 4 wrote that no earlier decision settles, grouped by class, in the
five-line form of `reference/classification.md`. Step 7 asks the user about this
list before the review starts.
