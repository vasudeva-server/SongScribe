# Design pass 19d — findings of step 3

Paths are under `src/main/java/songscribe/` unless they start with `src/`, `guides/` or `plans/`. Line
numbers are those of the tree with step 2 built.

**Guards retired: 1**, a `@Nullable` (C16). **Types introduced to carry an invariant checked at runtime: 0.**

## Decisions

### D1. The wavy line of a trill: fitted by `ui/renderer/GlyphRun`, or by `layout/TrillGeometry`

**Decision:** Structure A, in this form.

- `layout/TrillGeometry` gets a nested final class `WavyLine` with a private constructor, and one producer,
  `TrillGeometry.wavyLine(Footprint extent)`. `extent` is the footprint of the trill's layout entry (C9), so a
  user offset is included. It is asked only for a trill over several notes: `TrillRenderer` keeps its
  `if (!trill.isSingleNote())`.
- `wavyLine` computes the start X: `extent.xSs()`, minus the left of the ink box of `ORNAMENT_TRILL`, plus
  the advance of `ORNAMENT_TRILL` (the value of `TrillRenderer.java:60` and `:70`). It computes the tile
  count: the most whole advances of `WIGGLE_TRILL_FASTER` that fit from the start X to `extent.rightXSs()`, at
  least one, with the rounding tolerance of `GlyphRun.java:43-45`, which moves with its comment.
- `WavyLine` exposes `startXSs()` and `tileCount()`. No caller can make one with a count below one.
- `GlyphRun` stays a type and becomes
  `record GlyphRun(ScaledGlyph tile, TrillGeometry.WavyLine line, double baselineYSs)` with `draw` only.
  `startingAt`, `fittingCount`, `WHOLE_GLYPH_TOLERANCE` and the `count` component go. `TrillRenderer` builds it
  from `TrillGeometry.wavyLine(layout.footprint())` and the baseline `ySs`.
- The whole-tile sentence stays in the Javadoc of `TrillGeometry`, on `wavyLine` or `WavyLine`. The fitting
  sentences of the `GlyphRun` Javadoc (`GlyphRun.java:31-33`) go with the code they describe.
- The cases of `src/test/java/songscribe/ui/renderer/GlyphRunTest.java` that test the fit belong to a test of
  `TrillGeometry.wavyLine`.

The Javadoc of `layout/TrillGeometry` (`layout/TrillGeometry.java:29-30`) states that the wavy line fills the
trill's extent with whole tiles, at least one. No member of `layout` computes that:
`GlyphRun.fittingCount` (`ui/renderer/GlyphRun.java:58-60`) counts the tiles, and
`ui/renderer/TrillRenderer.java:68-72` decides where the run starts (one sign advance right of the sign's
origin). `GlyphRun.startingAt` has one production caller, that one. Neither the collision reservation nor the
hit box reads the tile count: both use the footprint that `TrillGeometry.footprint` gives.

- **Structure A — `TrillGeometry` fits the run.** A query on `TrillGeometry` gives the start X and the tile
  count of a multi-note trill's wavy line. `GlyphRun` loses `startingAt` and `fittingCount` and only draws
  `count` tiles. The cases of `src/test/java/songscribe/ui/renderer/GlyphRunTest.java` move to a test of
  `TrillGeometry`.
  - Pro: the rule that `TrillGeometry` states is computed where it is stated, and `layout` can say where the
    ink of the line ends.
  - Con: the count reaches `GlyphRun` as a bare `int` across a package boundary, so
    `new GlyphRun(tile, x, 0, y)` compiles and draws nothing. Today `startingAt` is the one producer and
    holds the floor of one (C11).
- **Structure B — the fit stays on `GlyphRun`.** The tiling is a property of a run of one line-segment glyph.
  - Pro: the count and its floor of one are in the type that draws them (C11).
  - Con: `TrillGeometry`'s promise is kept by code in `ui/renderer`, so a change there breaks it with nothing
    in `layout` that shows it. `guides/subsystems/line-layout.md`, first rule, says that a renderer draws
    only geometry that layout measured.

## Confirmations

**Decision:** confirmed as written, except the entries that carry their own **Decision:** line.

### C1. `LayoutResult.DecorationLayout.Volta` gives the Y of the arm's path

`Volta` gets `armPathYSs()`, which is `ySs + EndingBracketGeometry.HALF_STROKE_SS`.
`ui/renderer/EndingRenderer.java:41-42` calls it, and no renderer adds the half stroke.

- Evidence: `EndingRenderer.java:42` is the one use of `HALF_STROKE_SS` outside `layout`.
  `plans/design-pass-19d/record.md`, *Findings claimed*, *Span ink*, forbids a half stroke in a reader.
- Ruled out: moving the zero of `BracketRange`'s Y to the top of the ink. `pathSs` and `labelOriginSs`
  would each carry the half stroke that one query on `Volta` states once.

### C2. A hairpin's lines come from `DecorationLayout.inkRectSs()`

`HairpinRenderer` draws `HairpinShape.lines(layout.inkRectSs(), hairpin.getKind().closedTip())` under a
translation by `LineInvariants.middleLineYSs`. `computeHairpinLines` (`ui/renderer/HairpinRenderer.java:54-66`)
is deleted. `shape/HairpinShape` stays where it is.

- Evidence: `:59-63` builds the box of `inkRectSs()` (`layout/LayoutResult.java:511`) again, field by field,
  with the middle line added to the Y.
- Ruled out: a fifth `DecorationLayout` record that stores the two lines. They are a function of the stored
  box and of `Hairpin.Kind`, which `HairpinShape.lines` already takes, and nothing but the renderer reads
  them.

### C3. The stroke of a hairpin moves to `engraving/HairpinMetrics`

`HairpinMetrics` gets `STROKE_SS = EngravingConstants.LILYPOND_BASE_THICKNESS_SS`. `HAIRPIN_MULTIPLIER`,
which is 1, and `HAIRPIN_SS` (`ui/renderer/HairpinRenderer.java:39-41`) are deleted, and the renderer holds
one `static final BasicStroke` in place of the one that `:79-83` builds for each hairpin.

- Evidence: `ui/renderer/TieRenderer.java:36-40` and `BeamGroupRenderer.java:54-58` hold their strokes in
  this form.

### C4. Defect: the label of an ending is shaped under another context than the one that measures it

**Decision:** `BracketRange.Slot` gets `labelGlyphs()`, which returns a new `GlyphVector` on each call from
`TextMeasurement.glyphVector(label, EndingBracketGeometry.ENDING_FONT)`. `EndingRenderer.drawBracket` calls
`slot.labelGlyphs()`, applies the nudge of the period by one device pixel from the transform of the graphics,
and draws at `bracket.labelOriginSs(slot)`. The comment at `EndingRenderer.java:60-64` goes, and so does
`g2.setFont(EndingBracketGeometry.ENDING_FONT)` (`:46`), because `drawGlyphVector` draws with the font of the
vector. `EndingRenderer` then names neither `ENDING_FONT` nor `slot.label()`. `Slot` already measures the
label with that font (`layout/BracketRange.java:55`), so the label and the font are paired in one type.
`TextMeasurement.glyphVector` makes a new vector on each call, so the nudge touches no shared state.

- Evidence: the box of the label that `layout` reserves comes from `TextMeasurement`
  (`layout/BracketRange.java:55`, `:200-206`). The Javadoc of `font/TextMeasurement` says that text measured
  there and later drawn is also shaped there.
- Ruled out: shaping under the paint context. The pixel nudge needs only the scale of the transform, which
  the renderer still reads.

### C5. `TupletGeometry.BracketFrame` owns the number: its glyphs, its place and its gap

**Decision:** as below, and `BracketFrame.from` keeps the grade and the `Style` of the tuplet in the frame
(`layout/TupletGeometry.java:283-303` keeps neither). The frame returns a new glyph vector on each call.

`BracketFrame` shapes the number with `TextMeasurement.glyphVector`, and gives the renderer the glyph vector
and its origin in layout space. The origin puts the center of the ink at `numberCenterXSs`; the ink top is at
`boxTopYAtSs` of that X for a number alone, and the ink center is on the bracket line for a bracket. The edges
of the gap are the logical width of the same vector, halved, plus `TupletMetrics.NUMBER_GAP_SS` on each side.
The frame also has the box of the number's ink, which the hit region takes in place of
`HitRegionBuilder.tupletNumberRectSs`. `TupletRenderer` draws the vector at the origin and measures nothing.
`TUPLET_NUMBER_GAP_SS` (`ui/renderer/TupletRenderer.java:35`) moves to `engraving/TupletMetrics`.
`numberInkWidthSs` is deleted, and `TUPLET_FONT` and `TUPLET_NUMBER_INK_HEIGHT_SS` become private.

- Evidence: `TupletRenderer.java:57-61` and `:70-89` measure and place the number under the paint context.
  `layout/HitRegionBuilder.java:301-310` places the same number again from `numberInkWidthSs`
  (`layout/TupletGeometry.java:102-104`) and from the height of a "3", whatever the digit.
- Ruled out: leaving the placement in the renderer. The hit box is then a second statement of where the
  number is, against the first rule of `guides/subsystems/line-layout.md`.

### C6. `BracketFrame` gives the arm paths as a list, which is empty for a number alone

`armPathsSs()` returns the left and the right path for `Style.BRACKETED`, and no path for
`Style.NUMBER_ONLY`. It takes no parameter, because the frame knows the gap (C5). It replaces
`leftArmPathSs` and `rightArmPathSs` (`layout/TupletGeometry.java:329-352`). The frame reads the style once,
so `numberCenterXSs` takes no parameter. `TupletRenderer` draws each path and has no branch on the style
(`ui/renderer/TupletRenderer.java:72-86`).

- Evidence: today a frame of a number-only tuplet answers both arm queries with paths that nothing may draw.
  Depends on C5.
- Ruled out: a sealed `BracketFrame` with a bracketed and a number-only subtype. With every arm query private
  (C7), no reader can ask a number-only frame for an arm, so the subtypes carry nothing that a caller can get
  wrong. `plans/design-pass-register/carry-forward.md`, **→ Pass 18m, and 18n**, replaces the construction of
  the frame.

**Decision:** `armPathsSs()` returns two paths for `BRACKETED` and an empty list for `NUMBER_ONLY`, and
`numberCenterXSs` takes no parameter. The ruled-out reason is the one above.

### C7. The outline of a tuplet's ink moves from `HitRegionBuilder` to `BracketFrame`

`BracketFrame` gets a query for the outline of the tuplet's ink: the box of the number alone, or the shape
under the bracket with that box appended (`layout/HitRegionBuilder.java:275-298`, winding comment included).
`HitRegionBuilder.tupletHitShapeSs` is deleted. `leftArmXSs`, `rightArmXSs`, `inkFootprint`, `boxTopYAtSs`,
`bracketLineYAtSs`, `armInkBottomYAtSs` and `numberCenterXSs` become private.

- Evidence: the outline is a function of one `BracketFrame` and nothing else. `ide_find_references` gives
  `frame.inkFootprint()` one caller, `HitRegionBuilder.java:282`, and a text search for `BracketFrame` over
  the project gives `HitRegionBuilder` and `TupletRenderer` as its only users, with no test.
  Depends on C5 and C6.
- Ruled out: the outline stays in `HitRegionBuilder`. The seven queries then stay public for one reader, and
  that reader adds the half stroke of the bracket line itself (`:281`, `:291-292`).

### C8. `BracketFrame.from(tuplet, layout, layoutResult)` stays

`BracketFrame` stays a class with a private constructor, made at read time from the columns. So does
`Sloped.highestYSs`.

- Evidence: `plans/design-pass-register/carry-forward.md`, **→ Pass 18m, and 18n**, holds the structure in
  which the tuplet's layout entry stores its arm edges, this factory goes, and the entry takes its highest Y
  over the ink of the bracket.
- Ruled out: building that entry now. It restructures `DecorationLayout.Sloped`, for which pass 18m still
  has to settle a box type (**→ Pass 18m** in the same file), and the queries of C5 to C7 move onto the
  stored entry unchanged.

### C9. `DecorationLayout` gets `footprint()`

**Decision:** a default method returns `new Footprint(xSs(), widthSs())`. `ui/renderer/TrillRenderer.java:57`
and `BracketFrame.from` (`layout/TupletGeometry.java`) read it. `layout/stacking/DisplacedDecorations.java:169`
stays: it builds a shifted footprint, `layout.xSs() + shiftSs`, which is not the value of `footprint()`.

- Evidence: the two lines build that value from the two queries of a layout.

### C10. `TrillRenderer.TRILL_ADVANCE_WIDTH_SS` is deleted

**Decision:** the constant goes, and `TrillGeometry.wavyLine` reads the advance of `ORNAMENT_TRILL` (D1).

- Evidence: `:36` is `SMuFLMetadata.advanceWidthSs` of the glyph of `ornament` (`:59`) at design size.

### C11. No run of fewer than one glyph can be written

**Decision:** `TrillGeometry.WavyLine` is a final class with a private constructor that only
`TrillGeometry.wavyLine` calls, and `GlyphRun` is a record that holds a `WavyLine` and no count (D1). Its
canonical constructor accepts nothing illegal and needs no private constructor.

- Evidence: `ui/renderer/GlyphRun.java:41` is a record, so its constructor takes any count. A text search for
  `new GlyphRun(` gives `GlyphRun.java:55` alone.
- Ruled out: a check in a compact constructor. It is a runtime guard that no caller reaches.

### C12. `ScaledGlyph` gets no guard and no scale type

- Evidence: a text search for `new ScaledGlyph(` gives `NoteRenderer.java:74`, `:160`, `:188`,
  `DecorationContentRenderer.java:62`, `ScaledGlyph.java:39` and one test. Each production scale is a
  constant of the glyph's note part or of its typeset item.
- Ruled out: a positive-scale check or a wrapper type. No caller computes a scale that could be wrong or
  confused with a second `double` of the constructor, which has one.

### C13. A beam is drawn under a translation to the middle line

`renderBeam` translates the graphics by `LineInvariants.middleLineYSs` inside a `GraphicsState.save` scope.
`BeamDrawing` loses `middleLineYSs`, and its geometry is in layout space, as that of the tie and the tuplet.

- Evidence: `ui/renderer/BeamGroupRenderer.java:203` and `:207` add `middleLineYSs` to a layout Y by hand.
- Ruled out: `layoutYToComponentYSs` at those two lines. It keeps a layout record in component space, where
  `TieRenderer.java:54` and `TupletRenderer.java:67` draw in layout space.

### C14. `LayoutResult.BeamLayout` owns where each beam level lies

**Decision:** as below, and the comment in `BeamLayout.stemInsetSs` that names `BeamGroupRenderer`
(`layout/LayoutResult.java:471`) is corrected when the queries move.

`BeamLayout` gets two queries: the Y of the outer edge of a `BeamLevel` at an X, and the signed depth from
that edge to the inner one. `BeamGroupRenderer.beamShape` keeps the blot inset and the path, and computes
neither the level's offset nor the depth (`ui/renderer/BeamGroupRenderer.java:194-208`).

- Evidence: both are functions of `BeamLayout.line`, `direction`, `thickeningSs` and the level. The same
  record already states how far a stem stops short of them (`BeamLayout.stemInsetSs`).
- Ruled out: the arithmetic stays in the renderer. The place of the innermost beam is then stated in the
  renderer for its ink and in `stemInsetSs` for the French stem that must land on it.

### C15. The length of a beam stub moves to `engraving/BeamMetrics`

`BEAM_STUB_SS` (`ui/renderer/BeamGroupRenderer.java:45`) becomes `BeamMetrics.BEAM_STUB_SS`.
`CLIP_SLOP_SS` stays in the renderer, because it is a fact about the clip.

- Evidence: `BeamMetrics` holds the thickness, the translation and the blot diameter of a beam.

### C16. The color of a beam is total

`getBeamHighlightColor` (`ui/renderer/BeamGroupRenderer.java:89-126`) becomes `beamColor`, which returns
`ScoreColors.ELEMENT_COLOR` where it returns `null` today. The ternary at `:79` goes, and the target has no
`@Nullable`.

- Evidence: `:70` and `:79`, the one caller, replaces `null` with that color.

### C17. The color of a tie moves to `LineHighlights`

`TieRenderer.determineTieColor` (`ui/renderer/TieRenderer.java:67-94`) becomes
`LineHighlights.tieColor(Line.TiePlacement)`, with its Javadoc reason.

- Evidence: it is a function of one `LineHighlights` and the placement. `ui/renderer/LineHighlights` owns
  every highlight, and only the beam and the slide decide their own fact (record, *Findings claimed*).
- Ruled out: it stays in the renderer. The order of highlights of a tie is then the one such order, beside
  the two excepted, that `LineHighlights` does not state.

### C18. The guard `case NONE -> throw` stays

`ui/renderer/BeamGroupRenderer.java:181`.

- Evidence: `plans/design-pass-register/carry-forward.md`, **→ Any pass that changes `dom/Beam`**, holds its
  retirement, and `io/musicxml/NoteSpanBuilder` has the same arm.
- Ruled out: the type that retires it, now. It is a type of `dom/Beam`, and C11 of `findings-2.md` settled
  that this pass changes nothing there.

### C19. The two partial answers that `BeamDrawing.drawRun` reads stay

`BeamLevel.next()` and `Beam.Member.runAt` answer `null` for a level or a run that does not exist
(`ui/renderer/BeamGroupRenderer.java:148-159`). Both are honestly partial.

### C20. `BracketRange` keeps its two `double` components

- Evidence: `layout/BracketRange.java:37`. `x1Ss` and `x2Ss` are the X of the two legs' paths, and each is
  named at the queries that read it.
- Ruled out: a `Footprint` component. `Footprint.spanning` takes the same two adjacent `double` values, so
  each producer (`layout/EndingBracketGeometry.java:122`, `:144-145`, `BracketRange.shiftedBy`) can still
  transpose them, and `Footprint` refuses no negative width.

**Decision:** `BracketRange` keeps its two `double` components, for the reason above.
