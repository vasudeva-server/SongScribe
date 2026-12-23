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
| 3 Unrepresentable states and placement | ⏳ | ⏳ | — | |
| 4 Contracts | ⏳ | n/a | — | |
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

- **→ Step 3.** Items 7 and 8 of `findings-2.md` name an owner and leave the form to step 3: the
  agreement of the items of a `MetronomeContent` or a `TextBlock` with its box, and the type of the font
  that `DocumentScale.fontSizedInSs` returns. The form of the `scale` component of `GlyphItem` is step 3's too.
- **→ Pass 18n.** The annotation reserves `content.heightSs()` and `content.widthSs()` through
  `StackingLayer.reserveAtAnchor` (`SystemStacker.java:180`), and `Typeset.of` takes its box from the content.
  Only the caller makes the reserved box and the content's box the same.
- **→ Step 3.** `TextBlock` can be built with no lines. `forAttributionLines` relies on `orElseThrow()`
  (`TextBlock.java:108`), and `lastBaselineOffsetSs()` on `getLast()` (`TextBlock.java:132`).
- **→ Step 3.** The frame of the annotation squiggle is composed in `ui/renderer/AnnotationRenderer.java:74-75`,
  and `layout/LayoutResult.java:94-95` approximates it from the bottom of the box. No operation owns it.
  `AnnotationSquiggle.centerline` also builds a `Path2D` on each paint.
- **→ Step 3.** `TextBlock.forAttribution(Song)` (`TextBlock.java:88-92`) is a wrapper with one caller that
  reaches into `Song`.
- **→ Step 3.** `metronomeGlyphFor(BeatUnit)` (`MetronomeContent.java:75-82`) is a function of `BeatUnit` alone.
- **→ Step 3.** Two preconditions are not checked: `appendText` "must not be empty"
  (`MetronomeContent.java:250`; whether `TextOnly` at `:121` reaches it is open) and `LineStack.addGap`
  "not negative" (`LineStack.java:49`).
- **→ Step 4.** Javadoc that describes the mechanism: `DecorationContent.java:24-28`,
  `MetronomeContent.java:40-42`. A broken line wrap: `AnnotationSquiggle.java:78-81`.
- **→ Pass 18m.** `DecorationLayouts.requireTypeset` (`:132-146`) keeps a class token and an unchecked cast.

## Domain promises decided

Every domain promise step 4 wrote that no earlier decision settles, grouped by class, in the
five-line form of `reference/classification.md`. Step 8 hands this list to the
review.
