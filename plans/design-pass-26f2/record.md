# Design Pass — macOS bridge and appearance

Run by `/design-pass 26f2` — register row `26f2 + 26f3`, *macOS bridge and appearance*.

**Status:** 🔄 in progress

**Target.** Production:

- `src/main/java/songscribe/ui/platform/mac/ObjC.java`
- `src/main/java/songscribe/ui/platform/mac/MacCursor.java`
- `src/main/java/songscribe/ui/platform/mac/MacWindowControls.java`
- `src/main/java/songscribe/ui/Appearance.java`
- `src/main/java/songscribe/ui/AppearanceManager.java`
- `src/main/java/songscribe/ui/SystemShadeDetector.java`
- `src/main/java/songscribe/ui/platform/mac/MacSystemShade.java`
- `lookandfeel/src/main/java/songscribe/lookandfeel/AppLookAndFeel.java`

Tests:

- `src/test/java/songscribe/e2e/SystemAppearanceTest.java`
- `src/test/java/songscribe/e2e/AppearanceDriver.java`

`ui/platform/mac/MacNativeMenuController` is row 26f9, and `ui/platform/mac/PinchZoomGesture` is row 26f8.

| Step | Status | Gate | Plan | Notes |
|---|---|---|---|---|
| 1 Map | ✅ | ✅ | — | |
| 2 Class design | ✅ | ✅ | — | |
| 3 Unrepresentable states and placement | ✅ | ✅ | — | |
| 4 Contracts | ✅ | n/a | — | |
| 5 Tests and test-only surface | ✅ | n/a | — | |
| 6 Coverage and mutation | ✅ | n/a | — | |
| 7 Review | ✅ | n/a | — | Every confirmed finding is fixed, and no fix is a workaround. **Changed:** AppKit is used only on the macOS main thread (`ObjC.onMainThread`); `SystemShadeDetector.watch()` joins the start and the read; the window title has one trigger for each event; missing command-line files and the real preferences folder get alerts; a name with `<` shows as it is; the window icon loads on Windows and Linux; the e2e appearance driver uses `Shade`. **User:** both alerts, and their texts. **Advisor:** main-thread work waits for its answer, through the run loop mode that FlatLaf also depends on. **Declined:** 26, a dead poll thread (only a broken precondition leads there); 27 and 28, test-only `OptionDialogs.setSuppressDialogs` and `SongScribe.logBanner` (row 30 owns them); 29, the mock song (no defect). |
| 8a Suite gate | ✅ | n/a | — | |
| 8b Visual gate | ✅ | n/a | — | No drawing package reached, no comparison. |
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

- `prefs/PrefsKey` imports each value type from the package that owns it, so `Appearance` stays in `ui`.
  A move of the type into `prefs` was refused, because `MidiProgram` cannot move with it, and so was a key
  declared beside its type, because the store then has no list of keys and cannot write each default.
- Pass 26a rewrote `ui/AppearanceManager` and `util/SystemShadeDetector` in its check,
  without a review of them as a system. It refused a recovery when a theme change fails
  (`AppearanceManager.applyShade`, `:92`): a write of the old preference left the preference and the windows
  in disagreement, so the failure goes to the handler for uncaught exceptions. It wrote no unit test for the
  order of registration and read (`trackPreferredShade`, `:74`) or for a failed native read
  (`SystemShadeDetector.readShade`, `:140`), because neither can be arranged through the public API.
  `e2e/SystemAppearanceTest` and its driver `e2e/AppearanceDriver` were changed by pass 26a and are untriaged.

## Findings raised

Anything surfaced that was not this target's to fix, and anything a step turned
up that belongs to a later step's axis — the latter is picked up by that step's
findings document rather than argued where it was found. Harvested at step 9 to
`plans/design-pass-register/carry-forward.md`, before this file is deleted.

## Domain promises decided

Every domain promise step 4 wrote that no earlier decision settles, grouped by class, in the
five-line form of `reference/classification.md`. Step 7 asks the user about this
list before the review starts.
