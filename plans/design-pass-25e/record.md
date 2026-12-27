# Design Pass — List cells and key display

Run by `/design-pass 25e` — register row `25e + 26f6`, *List cells and key display*.

**Status:** ⏳ not started · 🔄 in progress · ✅ complete

**Target.** Production: `src/main/java/songscribe/ui/component/BaseLabel.java`,
`src/main/java/songscribe/ui/component/DurationListCellRenderer.java`,
`src/main/java/songscribe/ui/KeyDisplay.java`, `src/main/java/songscribe/ui/KeyCellRenderer.java`.
Tests: no unit test class names a type of the target.
`src/test/java/songscribe/e2e/LeafDrawingTest.java`
(`testTheGlyphsOfTheKeyAndBeatUnitItemsAreNotCutOff`) covers its drawing.

| Step | Status | Gate | Plan | Notes |
|---|---|---|---|---|
| 1 Map | ✅ | ✅ | — | |
| 2 Class design | ✅ | ✅ | — | `findings-2.md` covers steps 2 and 3 |
| 3 Unrepresentable states and placement | ✅ | ✅ | — | `UIUtils.hexRgb` is the one format of a color as `#rrggbb` |
| 4 Contracts | ✅ | n/a | — | |
| 5 Tests and test-only surface | ✅ | n/a | — | No unit test: the names of the keys are a table |
| 6 Coverage and mutation | ✅ | n/a | — | No coverage run: the target has no unit test class. The preferred width of the beat unit cell now holds the widest note, so step 8 looks at the beat unit combos of the tempo and beat change dialogs |
| 7 Review | ✅ | n/a | — | 24 findings, all fixed, none declined, no advisor decision, no workaround. The staff is now at one height in every item of the key list. `DurationListCellRenderer` is `BeatUnitCellRenderer`, and `BaseLabel` is `ListCellLabel`. A beat unit item measures its note once. A failed `preWarmDialogPeer` is logged. The user decided that a beat unit note starts at the center of its row (*Settled promises*, *Lists of notes in dialogs*). `LeafDrawingTest` has five new methods, which are not run: step 8 runs them |
| 8a Suite gate | ✅ | n/a | — | |
| 8b Visual gate | ✅ | n/a | — | No drawing package reached, no comparison |
| 9 Close out | ⏳ | n/a | — | |

## Findings claimed

- `Key.AccidentalRun` (`dom/Key.java:171`) is the one model of a drawn key signature: each sign with its X from the
  left edge of the run, and the width of the run. `KeySignatureExtent` is deleted. Walk no list of signs to add up a
  width or an X, and store no pair of keys to ask for them again.
- Pass 25d added `LeafDrawingTest.testTheGlyphsOfTheKeyAndBeatUnitItemsAreNotCutOff`, an e2e test, which is untriaged.
- `TextMeasurement.inkBounds` answers a `font/InkBounds` (`InkBounds.java:29`), the extent of the ink of one line of
  text, and not a rectangle. `InkBounds.toRectangle()` is for a reader that joins the ink with other geometry.
  `DurationListCellRenderer` and `KeyCellRenderer` read it. The same fact stays in `carry-forward.md` for rows 25r
  and 25s.

## Findings raised

- **→ Step 4.** The class Javadoc of `BaseLabel` gives a mechanism as its
  purpose, a selection background that FlatLaf cannot apply with a non-standard font. The code shows no such limit:
  the class exists to give a self-painted cell the colors of its list.
- **→ Step 4.** `KeyDisplay` (`ui/KeyDisplay.java:35`) has no type Javadoc. The class Javadoc of
  `DurationListCellRenderer` names a caller's route, `createCombo`.
- **→ Step 5.** `LeafDrawingTest.java:70` is the one caller of the constructor of `DurationListCellRenderer` outside
  the class. Production code reaches the renderer only through `createCombo`
  (`ide_find_references songscribe.ui.component.DurationListCellRenderer`).

- **→ Step 4.** `BaseLabel` (`ui/component/BaseLabel.java:31`) is a concrete public class with a public constructor,
  and only its subclasses `NoteLabel` and `KeyLabel` construct it (`rg "new BaseLabel\b\(" src` finds no call).
  Correct structure: `public abstract class BaseLabel` with a `protected` constructor.

## Domain promises decided
