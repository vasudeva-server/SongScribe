# Design Pass — `layout`: `LayoutResult`, `DecorationLayouts`

Run by `/design-pass 18m` — register row `18m`, *Layout result*.

**Status:** 🔄 in progress

**Target.** Production: `src/main/java/songscribe/layout/LayoutResult.java`,
`src/main/java/songscribe/layout/DecorationLayouts.java`. Tests:
`src/test/java/songscribe/layout/EndingInkRectTest.java`. No test carries the name of a type of the row.

| Step | Status | Gate | Plan | Notes |
|---|---|---|---|---|
| 1 Map | ✅ | ✅ | — | |
| 2 Class design | ✅ | ✅ | — | `findings-2.md` covers step 2 only: its items create, move and delete types |
| 3 Unrepresentable states and placement | ✅ | ✅ | — | |
| 4 Contracts | ✅ | n/a | — | |
| 5 Tests and test-only surface | ✅ | n/a | — | |
| 6 Coverage and mutation | ✅ | n/a | — | |
| 7 Review | ⏳ | n/a | — | Result: every finding is fixed but one, and no fix is a workaround. What the app draws or does changed in three places: the number of a tuplet stands in the center of its gap; the clickable gap of an articulation below its note is on the side of the note; a click finds a note that another note was moved past. New types: `DecorationLayout.Clearance` and `Cleared`, `LintMarkGeometry`, `KeySignExtents`. The advisor decided that `LineComponent.layoutDirty` goes, that `BracketExtent.of` needs no `@param columns`, and that the precondition of `LayoutEngine.layout` states a reason from the domain. Declined: the coverage check of `MovedMarkHeightTest` leaves out `Beam`, because `OffsetMark.setUserOffset` states that layout does not move a beam. The fixes were compiled, and no test was run. |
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

1. Each record of `LayoutResult.DecorationLayout` has a second method beside `shiftedBy`, `movedTo`, which
   keeps the vertical values and takes a new horizontal place. `DisplacedDecorations`
   (`layout/stacking/DisplacedDecorations.java`) is its caller. A type for the box must keep both methods.
2. `layout/EndingInkRectTest` belongs to Layout result: no type of the row carries its name, and it is not a
   test of `EndingBracketGeometry` (18i5).
3. `SlideLayout` and `TieLayout` (`layout/TieLayout.java`) are top-level types, and each is both the computed
   geometry of its mark and the result that `LayoutResult` stores. Do not nest either in `LayoutResult`: the two
   would then depend on each other. Do not move the computation of either to a class of its own. The constructor
   of `SlideLayout.Glissando` is private, and only the factory beside it stops a glissando that is too short to
   draw. The constructor of `TieLayout` is private, and only `TieLayout.of` (`:116`) seats a tie and refuses one
   with no room. A public record `TieLayout` beside a class that computes it was refused: every reader and test
   could then build a tie that no rule seated. `LayoutResult.tieLayouts()` therefore holds no layout for a tie
   that `of` refused.
4. `LayoutResult` (`layout/LayoutResult.java`) owns the floor that makes a line's painted extents reach every
   staff position, as two private constants, and `paintLineHeightSs` is the one line height, which
   `StaffLinesLayout` and `LineComponent` read. Pass 18e refused `engraving/Staff` as the home of the floor,
   because only the painted extents apply it.
5. `LayoutResult` holds the `HorizontalPlacement` (the columns, with their nudges applied, the `StaffHeader`,
   the `StaffFit`, the pinned element and the placed cautionary; `HorizontalPlacement.Placed` hands out the
   nudges). A reader that holds a layout asks it (`staffHeader()`, `cautionaryPlacement()`,
   `isPinnedAtStaffEnd`) and derives none of them.
6. `LayoutResult` delegates to `LayoutHitTester` (`LayoutResult.java:112,133`, seven delegates at `:340-412`).
   Remove the delegation, so that its callers hold a tester: `LineComponent.java:616,623,630`,
   `PreviewElementOverlay.java:82`, `InsertionMarkerOverlay.java:82`, `PreviewElementManager.java:455,456`,
   `InsertionPointMode.java:338`. The tester reads the line from the result; give no method a line of its own
   again. Hit resolution (18p) comes after Layout result. `LayoutResult.elementHitRectSs` (`:190-192`)
   delegates in the same way to `ElementHitGeometry`, a type of Hit resolution. Its callers are
   `HitRegionBuilder.java:95`, `LineSelectionHandler.java:175`, and in the e2e tree `ScoreDriver.java:659`,
   `MessagesPanelTest.java:523` and `MessagesPanelDriver.java:309`. A finding of *Carry-forward findings*
   tagged 18p speaks of the same delegate, and it stays in that file.
7. (Tagged also 18n.) The tuplet's layout entry stores its arm edges, as `LayoutResult.DecorationLayout.Volta`
   holds `BracketRange.Pair` (`LayoutResult.java:629`), and `TupletGeometry.BracketFrame.from(…, LayoutResult)`
   goes. Until then `BracketFrame` is a class with a private constructor, because its extent and its layout both
   state the anchor X and the width. `TupletGeometry.BracketExtent`, with its producer `of(…)`, stays in Tuplet
   geometry (reviewed) and is the type that the layout entry stores. It is a class with a private constructor
   too: a record would accept a run narrower than the least width, by which `clearanceChord` and
   `Sloped.topYAtSs` divide. The stacker (18n) writes the edges when it places the tuplet, and the renderer and
   the hit region read them. The entry takes its highest Y over the ink of the bracket
   (`BracketExtent.inkFootprint`). `LayoutResult.DecorationLayout.Sloped.highestYSs` reads the height only over
   the run, so for a steep rising bracket the height of the line's content misses the top of the right arm by
   about 0.25 staff spaces.
8. The constructor of `LayoutResult` uses `HitRegistry.EMPTY` (`layout/LayoutResult.java:111`) as a placeholder
   until `withHitRegistry` (`:136`) attaches the registry of the line. A built line always has the region of its
   staff line, so nothing else needs an empty registry. Without the placeholder, `HitRegistry.EMPTY` has no
   reader: delete it.
9. `LayoutResult.DecorationLayout.Plain` (`LayoutResult.java:526`) and `Sloped` (`:585`) need a type for the
   box. `Typeset` stores no width or height: it answers both from `content.regions()`, so that the box of a
   typeset decoration is the box of its content. A box type must not give `Typeset` stored dimensions. The
   constructors of `Plain` and `Sloped` pass the limit of four parameters (`.claude/rules/java.md`), and the
   review of pass 18k left them to this row for that reason.
10. `LayoutResult` holds the lyric layout of the line whole, as one `LyricLayoutBuilder.Result`, and its builder
    takes that `Result` as a parameter of `build`. Add no lyric field, setter or default to the builder: a call
    that leaves one out compiles, and the line then silently has no lyrics.
11. `LayoutResult` reserves `AnnotationSquiggle.depthBelowBaselineSs()` below the bottom of the box of every
    annotation (`LayoutResult.java:91`). That is an upper bound: the squiggle hangs from the last baseline,
    which is higher. Do not tighten it as a cleanup. `paintBelowMidlineSs` returns the value, and it sets the
    spacing between staff lines (`ui/component/score/StaffLinesLayout.java:100`), so a change alters how songs
    are laid out and is a question for the user.
12. `LayoutResult.BeamLayout.stemInsetSs` (`layout/LayoutResult.java:467`) answers how far short of its tip the
    stem of a member of a beam is drawn. It reads only the two layout records, so it stays there and not on
    `BeamMetrics`. A reader computes no inset of its own.
13. (Tagged also 18o, 18q and 25e, and it stays in the file for them.) `Key.AccidentalRun` (`dom/Key.java:171`)
    is the one model of a drawn key signature: each sign with its X from the left edge of the run, and the width
    of the run. `KeySignatureExtent` is deleted. Walk no list of signs to add up a width or an X, and store no
    pair of keys to ask for them again.

## Findings raised

Anything surfaced that was not this target's to fix, and anything a step turned
up that belongs to a later step's axis — the latter is picked up by that step's
findings document rather than argued where it was found. Harvested at step 9 to
`plans/design-pass-register/carry-forward.md`, before this file is deleted.

## Domain promises decided

Every domain promise step 4 wrote that no earlier decision settles, grouped by class, in the
five-line form of `reference/classification.md`. Step 7 asks the user about this
list before the review starts.
