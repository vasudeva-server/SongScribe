# Findings — Step 3, Unrepresentable states and placement — pass 19e

**Guards retired: 3**, of which one is a `@Nullable`: the two `layout == null` skips of an
articulation (C1) and the `next == null` check of the renderer's pen walk, with its `@Nullable`
local (C6). **Types introduced to carry an invariant that code checks at runtime: 0.** The one new
type, `Key.AccidentalRun` (C6), carries an invariant that two parallel loops keep today.

## Decisions

None.

## Confirmations

**Decision:** Confirmed as written, except the entries that carry their own line.

### C1. An articulation of a laid-out note always has a layout — both `null` skips go

`ArticulationRenderer.render` (`ui/renderer/ArticulationRenderer.java:53-57`) and
`HitRegionBuilder.addArticulations` (`layout/HitRegionBuilder.java:166-173`) use
`requireDecorationLayout`. The record asks which callers can produce the `null`: none.

- `KeyedMarks` in `NoteElement.articulations` holds at most one articulation of each
  `ArticulationType`, and the type has two constants.
- A line: `ElementColumnBuilder.columnAt` makes a column for each element, and
  `NoteAttachedStacker.stackArticulations` lays out the staccato and the accent of each note column.
- A preview: `computePreviewDecorationLayouts` lays out both.
- `StructuralStacker.java:171` already calls `requireDecorationLayout` on an articulation.

Keeping the skips is ruled out: a note whose articulation was not stacked would draw nothing and
could not be clicked, with no report.

### C2. The preview layout finds its articulations as the line layout does

`NoteAttachedStacker.computePreviewDecorationLayouts` (`layout/stacking/NoteAttachedStacker.java:238-246`)
collects the staccato and the accent with its own loop and `switch`. It calls `findStaccato(note)`
and `findAccent(note)`, which `stackStaccatoColumn` and `stackAccentColumn` use.

### C3. The color of an articulation is a method of `ElementFrame`

`ElementFrame` gets a method that sets on a `Graphics2D` the color of a selectable part of the
element: `InLine` sets `highlights().decorationColor(target, elementIndex)`, and `Preview` sets
nothing. `ArticulationRenderer.java:63-66` calls it in place of
`frame instanceof ElementFrame.InLine`, the one `instanceof` on the type (text search for
`frame instanceof` and `ElementFrame.InLine`). A third kind of frame then does not compile until it
answers.

An exhaustive `switch` in the renderer also fails to compile for a third kind. It is ruled out by
fit: `ElementFrame` answers each other difference between the two kinds by a method.

### C4. `ArticulationInk` answers the box of what it draws on a side

**Decision:** `ArticulationInk` loses `boundsSs()`, and gets the size with no side (width and
height, in a form that the build chooses) and `BBox boundsSs(Direction side)`. In `Glyphs`, the
compact constructor throws when the boxes of the two glyphs differ in width or height, the size
reads either glyph, and `boundsSs(side)` is the box of `on(side)`. `Outline` answers both from its
shape, and `boundsSs(side)` ignores the side. `NoteAttachedStacker.widthSs` and `ArticulationType`'s
constructor read the size. `ArticulationRenderer` computes the origin once for both kinds of ink,
`layout.xSs() - bounds.leftSs()` and `layoutYToComponentYSs(layout.ySs()) - bounds.topSs()` with
`bounds = ink.boundsSs(side)`, and the `switch` only draws at that origin.

The size with no side is true only while the two glyphs of a `Glyphs` have the same width and
height, and the public canonical constructor of the record accepts any two glyphs.

The Javadoc of `ArticulationInk.boundsSs` says that the two glyphs share the box. They share its
size only: `fonts/bravura_metadata.json` gives `articStaccatoAbove` y from 0 to 0.336, and
`articStaccatoBelow` y from -0.336 to 0. The drawing is right today, because the renderer reads the
box of the glyph that it draws.

`ArticulationInk` gets two queries in place of `boundsSs()`:

- the width and height, which need no side, for `NoteAttachedStacker.widthSs`
  (`NoteAttachedStacker.java:400`) and `ArticulationType`'s `intrinsicHeightSs`;
- `boundsSs(Direction side)`, the box of the ink that is drawn on that side.

`ArticulationRenderer` computes the origin once, from the layout and `boundsSs(side)`, for both
kinds of ink (`:84-90` and `:99-103` today), and the `switch` over `ArticulationInk` only draws.
This is the form of the invariant that `findings-2.md` C6 gives to `ArticulationInk`.

One `boundsSs(Direction)` alone is ruled out: `ArticulationType`'s constructor would have to name a
side for a height that has none. The one `boundsSs()` of today is ruled out: seating the staccato
below the staff by it moves the dot by its own height.

### C5. `LineInvariants` answers the Y of a staff position

`LineInvariants` gets `double staffPositionToComponentYSs(StaffPosition)`. It replaces the four
hand additions that `findings-2.md` C7 names: `NoteRenderer.java:66`,
`StaffElementRenderer.java:65`, `RestRenderer.java:53` and `KeySignatureRenderer.java:88` (the last
after C7 here). `RestRenderer.calculateRestYSs` is deleted: its one caller is `RestRenderer.render`.

`layoutYToComponentYSs(position.toSs())` at each site is ruled out: each site would still do the
conversion of the position by hand, and `KeySignatureRenderer` could again multiply a number by
`HALF_SPACE_SS`.

### C6. The walk of the pen along a key signature is written once, on `Key`

`Key.widthSsFrom` (`dom/Key.java:316-328`) and `KeySignatureRenderer.drawRun`
(`ui/renderer/KeySignatureRenderer.java:77-95`) each add `leadingGapSs` and `advanceSs(next)` over
the list. The width that layout reserves and the ink that is drawn agree only because the two loops
do.

`Key.accidentalsFrom` and `signatureAccidentals` return a record `Key.AccidentalRun`: the
accidentals, each with its X from the left edge of the run, and the width of the run.
`widthSsFrom` reads that width. `DrawnAccidental` holds the X in place of `leadingGapSs`, and the
advance and the kerning are private to `Key`. `KeyChangeElement.drawnAccidentals`,
`KeySignatureExtent.accidentals` and `drawRun` pass the run on, and `drawRun` draws each accidental
at its X. `inkWidthSs` stays public, because `ElementType.java:532` uses it.

A method on `Key` that walks the list and calls back with each X is ruled out: `leadingGapSs` and
`advanceSs` stay readable on the list, so a second walk still compiles.

### C7. A drawn accidental holds a `StaffPosition`

`Key.DrawnAccidental.staffPositionSp` (`dom/Key.java:160`), an `int`, becomes a `StaffPosition`.
`Key.groupOf` constructs it, and the natural kerning reads `value()`. Keeping the `int` is ruled
out: it is the one staff position that a renderer converts to staff spaces by itself.

### C8. The seat of the clef is a `StaffPosition`

`StaffHeaderRenderer.G_LINE_BELOW_MIDDLE_SS` (`:37`, `1.0`) becomes a named `StaffPosition`
constant of value 2, and `:43` uses the method of C5.

### C9. The pull-back of a beamed stem is an operation of `LayoutResult.BeamLayout`

`NoteRenderer.renderStem` (`ui/renderer/NoteRenderer.java:139-146`) computes, from the thickening of
the beam and the French shortening of the stem, how far the drawn stem stops short of its tip.
`BeamLayout` gets `stemInsetSs(StemLayout)`, and `HALF_BEAM_THICKNESS_SS` moves to it from
`NoteRenderer`. `BeamMetrics` as the owner is ruled out: the two inputs are values of the two layout
records, and `BeamMetrics` holds neither. `STEM_ARC_RATIO` stays, because it is the shape of the
drawn stem.

### C10. The entries take their parameters in one order

The order is the invariants, the frame, the subject, the graphics. It changes
`KeySignatureRenderer.renderCautionary` and `drawRun`, `StaffElementRenderer.renderBreathMark` and
`NoteRenderer.renderNoteHead`. The private helpers that take no invariants keep the graphics first.

### C11. The X of a flag is derived once, on `StemGeometry`, and `renderStem` returns nothing

**Decision:** `StemGeometry` gets `flagOriginXSs(NoteElement note)`, which answers
`flagOriginXSs(note.getType(), computeBaseStem(note).stemLeftXSs())`. `flagBBoxLocalSs` and
`NoteRenderer.renderFlags` call it, and the two-argument form becomes private when nothing else
calls it (`ide_find_references`). `NoteRenderer.renderStem` returns nothing. The Y of the tip from
the note's origin, `stemLayout.tipYSs(note.direction()) - note.getStaffPosition().toSs()`, is one
private method of `NoteRenderer`, which `renderStem` and `renderFlags` call. `renderFlags` takes the
graphics, the note and the `StemLayout`, and no point. It builds the `Point2D.Double` origin that
`ScaledGlyph.draw` takes.

`renderStem` returns the left edge of the stem (`ui/renderer/NoteRenderer.java:122`, `:164`), and
`renderFlags` hands it to `StemGeometry.flagOriginXSs` (`:183`). `StemGeometry.flagBBoxLocalSs`
writes the same derivation (`layout/StemGeometry.java:148`), and its Javadoc requires the drawn flag
to lie in that box. A record for the returned point is ruled out: it would hold the same two
coordinates.

### C12. `AccentShape.accent()` returns the shared outline — stays

It is declared as `java.awt.Shape` (`shape/AccentShape.java:35-41`), which has no method that
changes it. A copy for each call is ruled out: no caller casts the result
(`ArticulationType.java:44`, `NoteAttachedStacker.java:103` and `:106`, `TieLayoutTest.java:489`).

### C13. The other guards and `@Nullable` values of the target — stay

Each is reached, or is honestly partial:

- `beamLayout`, from `ElementFrame.joiningBeamLayout`: most notes are in no beam, and a preview is
  in none.
- `flagGlyph == null` (`NoteRenderer.renderFlags`): an unbeamed half note has a stem and no flag.
- `placed == null` (`NoteRenderer.renderAccidental`): a note can have no accidental.
- `isNoteWithStem()` (`NoteRenderer.renderNoteHead`): a whole note reaches it. The claimed finding
  in the record settles that no subtype carries it.
- `needsLedgerLines()` (`NoteRenderer.renderLedgerLines`): a note on the staff reaches it.
