# Design Pass — `TypesetItem`, `TextBlock`, `LineStack`, `MetronomeContent`, `AnnotationSquiggle`

Run by `/design-pass 18g` — register row `18g`, *Typeset content*.

**Status:** 🔄 in progress

**Target.** Production:

- `src/main/java/songscribe/layout/TypesetItem.java`
- `src/main/java/songscribe/layout/TextItem.java`
- `src/main/java/songscribe/layout/GlyphItem.java`
- `src/main/java/songscribe/layout/TextBlock.java`
- `src/main/java/songscribe/layout/LineStack.java`
- `src/main/java/songscribe/layout/MetronomeContent.java`
- `src/main/java/songscribe/layout/DecorationContent.java`
- `src/main/java/songscribe/layout/AnnotationSquiggle.java`

Tests:

- `src/test/java/songscribe/layout/AnnotationSquiggleTest.java`
- `src/test/java/songscribe/layout/LineStackTest.java`
- `src/test/java/songscribe/layout/MetronomeContentTest.java`
- `src/test/java/songscribe/layout/TextBlockAnnotationTest.java`
- `src/test/java/songscribe/layout/TextBlockAttributionTest.java`

| Step | Status | Gate | Plan | Notes |
|---|---|---|---|---|
| 1 Map | ✅ | ✅ | — | One system (Typeset content; the five tests of *Target*), no boundary question. `AnnotationSquiggle` stays in it: it is drawn from the width and the last baseline of an annotation block. |
| 2 Class design | ✅ | ✅ | — | Findings agent: `af25c26f2ef381445`. |
| 3 Unrepresentable states and placement | ✅ | ✅ | — | Findings agent: `acb64dad45856162f`. |
| 4 Contracts | ✅ | n/a | — | |
| 5 Tests and test-only surface | ⏳ | n/a | — | |
| 6 Coverage and mutation | ⏳ | n/a | — | mutation is opportunistic |
| 7a Suite gate | ⏳ | n/a | — | |
| 7b Visual gate | ⏳ | n/a | — | |
| 8 Review | ⏳ | n/a | — | complete only when the user says it passed |
| 9 Close out | ⏳ | ⏳ | — | |

*Gate* is the state of the step's document: ⏳ not written · 📝 written, and the
advisor check is not complete · 📖 checked, and a question for the user is open · ✅ resolved ·
n/a the step has no document. A map of step 1 that names one system and asks
nothing has no document, and its *Gate* goes straight to ✅. A gated step whose *Gate* is not ✅ has made no code change, so
a resume reads the document rather than the tree.

*Plan* links the step's execution plan once it has one, and is where a resume
picks up — take the first phase that plan's dashboard does not mark ✅. `—` means
the step is small enough to hold in one sitting.

*Notes* holds only a fact that a later step or a resume acts on and that no
other file holds, such as where a step with no plan stands — what is done and
what is left, so a new session can start there. It never records a decision,
because the step's findings document holds the decision and the tree holds the
result. It never records progress through a plan, because the plan's dashboard
holds that. When a step completes,
delete every note that no later step acts on. A finding for a later step goes in
*Findings raised*, not here.

## Findings claimed

- `Footprint` (`layout/Footprint.java:28`) is absolute on the line; `StaffExtents.ySet` and `yGet`
  clamp it to the line as it is. `CollisionRegion` (`layout/CollisionRegion.java:27`) is an offset from
  its mark's top-left corner; `CollisionRegion.footprintAt(markXSs)` converts. `CollisionRegion` holds no
  `Footprint`, because a relative X would then sit in a type that every reader takes as absolute. Do not
  merge them, and do not make `CollisionRegion` a `BBox`: `BBox` is glyph ink about a glyph origin, and a
  region is a reservation that need not be ink, such as a text line box. Settled at pass 18c1. The
  register keeps this entry for passes 18i, 18l and 18n.
- The components of `Footprint` and `CollisionRegion` stay bare `double`s with the `Ss` suffix.
  Operations that build one from another value are on the records: `Footprint.spanning(leftXSs, rightXSs)`,
  `expandedBy` and `rightXSs`; `CollisionRegion.footprintAt`, `bottomYSs`, `rightXSs` and `translateYSs`. A
  role type for each component was refused, because each construction site would wrap a bare `double` in
  place, so a transposed argument still compiles. Do not reopen it for a call site that transposes two
  arguments. The register keeps this entry for passes 18i, 18l and 18n.
- `layout/TextBlockAttributionTest` was rewritten by pass 12b and is untriaged: its subject is the layout
  of the attribution block. **→ Step 5.**
- `layout/TextBlockAnnotationTest` belongs to this row: its subject is `TextBlock`. **→ Step 5.**
- `MetronomeContent.regions` is a `MarkRegions` (`MetronomeContent.java:56`).
  `MetronomeContent.Builder.build` calls `MarkRegions.topAligned(regions)` (`MetronomeContent.java:271`)
  and moves its own `items` by `Aligned.topYSs()`, so that the drawn items stay in the frame of the
  regions: the placed Y is the top edge of the reservation, and the items are drawn from it. Keep that
  shift; a shift of the regions alone separates the ink from the reservation. `TextBlock.regions()`
  (`TextBlock.java:124`) is the one-box mark. `MetronomeContent` has no `widthSs` of its own; the width is
  `regions.widthSs()`. `MarkRegions` has no test of its own; `MetronomeContentTest` is the only test of the
  `topAligned` shift.

## Findings raised

Anything surfaced that was not this target's to fix, and anything a step turned
up that belongs to a later step's axis — the latter is picked up by that step's
findings document rather than argued where it was found. Harvested to the
register at step 9, before this file is deleted.

- **→ Pass 18n.** The annotation reserves `content.heightSs()` and `content.widthSs()` through
  `StackingLayer.reserveAtAnchor` (`SystemStacker.java:180`), and `Typeset.of` takes its box from the content.
  Only the caller makes the reserved box and the content's box the same.
- **→ Pass 18m.** `DecorationLayouts.requireTypeset` (`:132-146`) keeps a class token and an unchecked cast.
- **→ Step 5.** Test cases that no caller needs, and no contract states:
  `MetronomeContentTest.testRegionsRunLeftToRightWithEveryItemInsideOne` asserts that the regions run
  left to right without overlap; only "every item starts inside a region" is a clause.
  `AnnotationSquiggleTest` asserts that the ink reaches `depthBelowBaselineSs` exactly; the clause is that
  it is never deeper.
- **→ Step 5.** No contract states the order of `MetronomeContent.items` or of its regions, and
  `MetronomeContentTest` picks the equals sign, the description and their regions by position
  (`textItems().getFirst`, `getLast`, `regions.get(size - 2)`).
- **→ Step 5.** `AnnotationSquiggleTest` and `TextBlockAttributionTest` were rewritten in step 3 for the new
  signatures, and are untriaged.

## Domain promises decided

Every domain promise step 4 wrote that no earlier decision settles, grouped by class, in the
five-line form of `reference/classification.md`. Step 8 hands this list to the
review.
