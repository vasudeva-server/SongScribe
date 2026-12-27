# Design Pass — Leaf widgets and title text

Run by `/design-pass 25d` — register row `25d + 25f`, *Leaf widgets and title text*.

**Status:** ⏳ not started · 🔄 in progress · ✅ complete

**Target.** Production:

- `src/main/java/songscribe/ui/component/ChevronMenuButton.java`
- `src/main/java/songscribe/ui/component/TickSlider.java`
- `src/main/java/songscribe/ui/component/ThemeAwareMatteBorder.java`
- `src/main/java/songscribe/ui/component/score/TitleKind.java`
- `src/main/java/songscribe/ui/component/score/TitleText.java`
- `src/main/java/songscribe/ui/component/score/TitlePreview.java`
- `src/main/java/songscribe/font/TextMeasurement.java`
- `src/main/java/songscribe/ui/component/score/BalancedWrap.java`

Tests:

- `src/test/java/songscribe/font/TextMeasurementTest.java`
- `src/test/java/songscribe/ui/component/score/BalancedWrapTest.java`

| Step | Status | Gate | Plan | Notes |
|---|---|---|---|---|
| 1 Map | ✅ | ✅ | — | |
| 2 Class design | ✅ | ✅ | — | |
| 3 Unrepresentable states and placement | ✅ | ✅ | — | |
| 4 Contracts | ✅ | n/a | — | |
| 5 Tests and test-only surface | ✅ | n/a | — | |
| 6 Coverage and mutation | ✅ | n/a | — | |
| 7 Review | ✅ | n/a | — | One text measurement with kerning serves the wrap, the ink and the painting; `EndingBracketGeometry.ENDING_FONT` turns kerning off, so that the ending labels keep the settled gap of the period. New types with no register row: `font/InkBounds` (the ink extent of a line of text), `ui/component/AttachedPopup` (the menu attached to a button, for the toolbar popup buttons, the chevron and the zoom percentage). The user decided that a title breaks at a wide space and otherwise keeps its width (*Settled promises*). The advisor decided that the `inkBounds` Javadoc holds no reason against `getPixelBounds`. No finding was declined. No unit or e2e test ran in the review; `e2e/MenuButtonTest` (5 methods) is new. |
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

- Pass 26a gave `ui/component/ThemeAwareMatteBorder` one constructor (`:48`), which
  takes a set of `Side` (`:38`) and a `FlatLafKey<Color>`. It refused an `Insets` parameter, because
  its four `int`s can still be transposed, and a constructor that takes the name of a stock FlatLaf
  color, because that color has a custom key in `FlatLaf.properties` instead.
- Pass 26a refused a unit type on `FlatLafKey`. Every numeric theme value but one is a
  pixel count that goes to a Swing `int` parameter, and `TitleKind`
  (`ui/component/score/TitleKind.java:90`) wraps that one, `SCORE_SUBTITLE_GAP`, in `Ss`.

## Findings raised

Anything surfaced that was not this target's to fix, and anything a step turned
up that belongs to a later step's axis — the latter is picked up by that step's
findings document rather than argued where it was found. Harvested at step 9 to
`plans/design-pass-register/carry-forward.md`, before this file is deleted.

## Domain promises decided

Every domain promise step 4 wrote that no earlier decision settles, grouped by class, in the
five-line form of `reference/classification.md`. Step 7 asks the user about this
list before the review starts.

None.
