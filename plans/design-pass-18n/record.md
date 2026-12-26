# Design Pass — `layout/stacking`

Run by `/design-pass 18n` — register row `18n`, *Stacking*.

**Status:** 🔄 in progress

**Target.** Production, all in `src/main/java/songscribe/layout/stacking/`: `AlignedSide.java`,
`DisplacedDecorations.java`, `DynamicGrouper.java`, `ElementAtColumn.java`, `InnerEdge.java`, `KeySignExtents.java`,
`NoteAttachedStacker.java`, `Outline.java`, `StackingLayer.java`, `BySide.java`,
`StaffAnchor.java`, `StructuralStacker.java`, `SystemStacker.java`, `VerticalStackingCalculator.java`,
`package-info.java`. Tests, all in `src/test/java/songscribe/layout/`: `AnnotationPlacementTest.java`,
`KeySignatureClearanceTest.java`, `MovedMarkHeightTest.java`, `PreviewArticulationTest.java`, and in
`TieLayoutTest.java` the two methods that *Findings claimed* names. No directory
`src/test/java/songscribe/layout/stacking/` exists.

| Step | Status | Gate | Plan | Notes |
|---|---|---|---|---|
| 1 Map | ✅ | ✅ | — | |
| 2 Class design | ✅ | ✅ | — | |
| 3 Unrepresentable states and placement | ✅ | ✅ | — | |
| 4 Contracts | ⏳ | n/a | — | |
| 5 Tests and test-only surface | ⏳ | n/a | — | |
| 6 Coverage and mutation | ⏳ | n/a | — | mutation is opportunistic |
| 7 Review | ⏳ | n/a | — | |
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

- `Footprint` (`layout/Footprint.java:28`) is absolute on the
  line; `StaffExtents.reserve` and `outermostYSs` take it as it is, also past the end of the line. `CollisionRegion`
  (`layout/CollisionRegion.java:27`) is an offset from its mark's top-left corner;
  `CollisionRegion.footprintAt(markXSs)` converts. `CollisionRegion` holds no `Footprint`, because a
  relative X would then sit in a type that every reader takes as absolute. Do not merge them, and do
  not make `CollisionRegion` a `BBox`: `BBox` is glyph ink about a glyph origin, and a region is a
  reservation that need not be ink, such as a text line box. Settled at pass 18c1.
- The components of `Footprint` and `CollisionRegion` stay bare
  `double`s with the `Ss` suffix. Operations that build one from another value are on the records:
  `Footprint.spanning(leftXSs, rightXSs)`, `expandedBy`, `shiftedBy` and `rightXSs`; `CollisionRegion.footprintAt`,
  `bottomYSs`, `rightXSs` and `translateYSs`. Most sites that remain construct from named locals, accessors or
  constants (for example `ElementAtColumn.noteheadFootprint`, `StaffExtents.reserveInk`,
  `VerticalStackingCalculator.calculate`, `DynamicGeometry.java:93`). A role type for each component
  was refused because each construction site would wrap a bare `double` in place (for example
  the lyric row of `VerticalStackingCalculator.calculate`), so a transposed argument still compiles: the role types prevent nothing.
  Do not reopen it for a call site that transposes two arguments.
- `ElementAtColumn` is package-private in `layout/stacking` and holds `centeredOverNotehead`.
  `getNoteheadCenterXSs` and `centeredOffsetSs` stay in `NoteGeometry`, because `DynamicGeometry` and
  `TrillGeometry` call `centeredOffsetSs`. Settled at the map of pass 18c.
- The Y of an outer staff line is `Staff.STAFF_HALF_SS`; the stacking package names no constant of its own for it.
- `StructuralStacker.stackTuplets` gathers what each column presents
  (`TupletGeometry.ColumnObstacle`) and passes the list to `PlacedMark.clearing`, which places the bracket from
  `BracketExtent.clearanceChord`. That operation owns the slope and the clearance together. Do not split it into two operations: a rise computed from other obstacles or over
  another width would then compile. The list leaves out rests only. A barline, a breath mark or a key change
  inside a loaded tuplet stays in it, because the bracket clears it; the slope reads the notes only. The list
  always holds a note, because `TupletValidator` requires one, so add no guard for an empty list.
- `NoteAttachedStacker` seeds and stacks in two calls, `seedNotesAndTies` and `stackArticulations`, and
  `VerticalStackingCalculator.calculate` copies the layer between them, so that the height of a line counts
  an articulation only where it is drawn. Do not merge the two. The content below the staff holds an
  articulation at its natural place.
- `AnnotationPlacementTest` (an annotation on a bar) was changed by pass 12c, and
  `layout/MovedMarkHeightTest` (the height of a line whose marks stand away from their natural place)
  by pass 12e. Both are untriaged. Pass 18e added rows to the second for a dynamic, a fermata, a tempo
  change, a beat change and each articulation; they are untriaged.
- `StackingLayer.reserve(MarkRegions regions, double xSs, StaffAnchor anchor)` is the one
  way to place a mark made of regions, above or below the staff. It reserves each region separately, so
  that the space beside a shorter region stays open to later marks. It takes the regions of the mark and
  the X of its left edge, and nothing else about its footprint. It answers only the Y of the top edge of the
  mark: the X is `xSs`, and the width and height are `MarkRegions.widthSs()` and `heightSs()`. A caller passes no separate footprint or width beside the regions, because the two could
  disagree. The margin comes in the `StaffAnchor`, so that `xSs` is the only bare number and cannot be
  swapped with it silently.
- `StaffAnchor`, `AlignedSide` and `InnerEdge` (`layout/stacking`) stay three types: a request by staff
  position, a request by paddings, and the resolved Y. Their margins are different values, so do not extract a shared
  type for a direction and a margin. The adjacent `double`s of `AlignedSide`, `SupportPadding` and `InnerEdge` stay bare,
  because each construction site would wrap a named constant in place, and a transposed argument would still compile.
  Do not reopen it. A staccato inside the staff reads no `staffPaddingSs` of its `AlignedSide`, on purpose.
  The margin of zero that `NoteAttachedStacker` gives a trill (`TRILL_LAYOUT_MARGIN_SS`), which becomes the depth of its
  `DecorationLayout.Clearance`, is a true value and not filler: the padding of each note is already in the edge of the
  trill.
- `StackingLayer.expandedExtentYSs` widens the mark, and `StaffExtents.innerEdgeYSs` widens each
  reservation. The two differ over a slope only, and both stay, by a decision of the user (*Settled promises*,
  *Tuplets*). Do not merge them.
- The room for the lyric row in `VerticalStackingCalculator.calculate` reaches to
  `LineColumns.contentRightEdgeXSs` when the notes pass the end of the staff, because `StaffExtents` cuts nothing
  off. `AnnotationPlacementTest` holds a test of it, which pass 18l added and derived from that promise.
- `NoteAttachedStacker.seedTieBounds` reserves the painted ink of a tie, `TieLayout.inkSs()`. A mark over a
  tie stands 0.025 staff space or more farther away than before the pass, so the visual gate covers it, and
  the edge pixels of a tie, which is now filled as one area. State in the contract of `NoteAttachedStacker`
  that a tie reserves its painted ink, outline included, and that a mark clears the tie of its note by its
  padding. Move
  `testAFermataRestsOnTheTieOfItsNote` and `testTheInkOfAnAccentClearsTheTieOfItsNoteByItsPadding`
  (`src/test/java/songscribe/layout/TieLayoutTest.java`), which measure from the edge of the ink, to a new
  `NoteAttachedStackerTest`, and add rows for a staccato and for a trill, which clear a tie by the same
  rule and have no test.
- `DynamicGrouper.Member.OfDynamic` stays a class with a private constructor: a record's
  public constructor would take a geometry and an index of different elements. `StructuralStacker` places a
  dynamics group of any size by one path, `resolvePlacement` and `DynamicPlacement`; add no path for a group
  of one, because a change of a wedge's anchor or of a dynamic's side would then move a lone mark and not a
  grouped one.
- `ArticulationRenderer` takes `layout.xSs()` as the left edge of the ink, which
  is right only while the width of an articulation's layout is `ArticulationInk.widthSs()`. No
  type carries that: a change of the width that the stacker gives an articulation must change the renderer.
  `ArticulationInk` answers its size with no side, and its box, `boundsSs(Direction)`, with one: the two
  staccato glyphs have one size, and boxes at different heights.
- `StaffExtents` has no line span and clamps no X, so a reservation left of 0 or past
  the end of the staff stands where it is. `reserveAll` (`layout/StaffExtents.java`) appends the reservations of another
  instance, and `without` answers a copy less them. `without` is exact only because the class keeps a
  list of reservations and computes the extreme at each query. A change to a stored extreme breaks it.
- The signs of a key change inside a line and of a cautionary reserve room for marks only, by a
  decision of the user (*Settled promises*, *Spacing*). `VerticalStackingCalculator`
  (`layout/stacking/VerticalStackingCalculator.java:67-68,90-92`) collects them apart, in a `KeySignExtents`, adds them to the layers of
  the marks after it takes the content that sets the height of the line, takes them out again for the content below
  the staff (`:102-103`), and `SystemStacker` (`layout/stacking/SystemStacker.java:122`) leaves them out for the
  credits. Do not merge them into the content of
  the notes, as the accidentals of notes are. `layout/KeySignatureClearanceTest` and `layout/PreviewArticulationTest`
  were added by pass 19e and are untriaged. `src/test/resources/fixtures/marks-over-key-changes.musicxml` is the
  only fixture whose marks stand over key signs, so `scripts/compare-rendering.sh` sees them only there.
- `StackingLayer.reserveTypeset` reserves typeset content and answers its layout entry, for the four
  sites of `SystemStacker`. `StackingLayer.reserve` stays beside it and answers only the top Y, because the brackets
  of an ending are no `DecorationContent`. The `DecorationLayout.Clearance` of a mark that
  is `DecorationLayout.Cleared` holds the side on which its gap lies, which is the opposite of the direction in which
  the mark is stacked, and `clearedRectSs` reads it.
- `KeySignExtents` (`layout/stacking`) is the type of the room that only the key signs reserve, so that
  a call of `SystemStacker` cannot swap it with the room of every mark. Do not make a record of the two: its own
  constructor could be called with the two swapped.
- (Also tagged 18q, and left there for it.) `DecorationLayouts.Builder.applyUserOffsets` stays a call apart from `build`.
  `VerticalStackingCalculator.calculate` needs the shifted layouts for the height of the line before the table is
  built, and the marks of a displaced line already stand where their offsets put them, so a `build` that applied the
  offsets would shift them twice. `VerticalStackingCalculator.calculate` returns the heights of the line as one
  `LayoutResult.LineHeights`, which `LayoutResult.Builder.build` takes. Add no setter for a height to the builder.
- (Also tagged 18q, and left there for it.) `LayoutResult.StemLayout` stores the tip of the stem and no end at the notehead, which is the
  staff position of the note. Nobody proved that `BeamScoring` never leaves a beam past the notehead of a member, so
  do not store the two ends in a `VerticalBand`, which refuses that order.
- Pass 19d changed `layout/MovedMarkHeightTest`. Pass 18m changed `layout/PreviewArticulationTest` and
  `layout/MovedMarkHeightTest`. Both are untriaged.

## Findings raised

Anything surfaced that was not this target's to fix, and anything a step turned
up that belongs to a later step's axis — the latter is picked up by that step's
findings document rather than argued where it was found. Harvested at step 9 to
`plans/design-pass-register/carry-forward.md`, before this file is deleted.

- **→ Step 4.** The `@param outerExtents` of `NoteAttachedStacker.stackOuterScripts` (`NoteAttachedStacker.java:205-206`)
  names a second case, *this stacker's own layer where no bracket exists*; the one caller,
  `VerticalStackingCalculator.java:85`, passes the structural layer.
- **→ Step 4.** `NoteAttachedStacker.SCRIPT_HORIZON_PADDING_SS` is `public` and has no Java reference outside
  the package; the Javadoc of `layout/ShapeProfile.java:49` names it with `{@value}`. The other `public` constants
  of `NoteAttachedStacker`, except `FERMATA_PADDING_SS` and `ACCENT_PADDING_SS`, which `TieLayoutTest` reads, and
  the `public` constants of `StructuralStacker` have none either.
- **→ Step 4.** Write on `ArticulationRenderer`'s side of the contract of `NoteAttachedStacker` that the width of
  an articulation's layout is that of its ink, which `ArticulationRenderer.render` relies on. No type carries it.

## Domain promises decided

Every domain promise step 4 wrote that no earlier decision settles, grouped by class, in the
five-line form of `reference/classification.md`. Step 7 asks the user about this
list before the review starts.
