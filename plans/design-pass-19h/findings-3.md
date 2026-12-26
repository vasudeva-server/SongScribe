# Design pass 19h — findings of step 3

Paths with no directory are in `src/main/java/songscribe/ui/renderer/`.

**Guards retired: 3**, one of them a `@Nullable` (C1, C6, C7). **Types introduced to carry a runtime
invariant: 0.**

## Decisions

#### D1. `AttachmentRenderer` and `LyricTextRenderer` take the element beside the frame that names it

**Decision:** B, with the lookup on the frame. `ElementFrame.InLine` gets
`public StaffElement element(LineInvariants invariants)`, which answers
`invariants.line().getElement(elementIndex)`. `AttachmentRenderer.render(LineInvariants invariants, ElementFrame.InLine frame, Graphics2D g2)`
and `LyricTextRenderer.render` with the same parameters each read `frame.element(invariants)`. The
`@param element` of `AttachmentRenderer.render` becomes a precondition on the line of the frame.
`LineRenderer.renderAttachmentsOf` keeps its `element` parameter for its `instanceof NoteElement` test and
passes no element to the two entries. `PlacedAttachment.element` is built from the frame. The entries differ
in form from `ArticulationRenderer.render` because that one takes the general `ElementFrame`, which can be
`Preview` and has no index, so it must be given its note; here the frame is the subject, and the parameter
order holds.

`AttachmentRenderer.render(invariants, frame, element, g2)` (`AttachmentRenderer.java:42-47`) and
`LyricTextRenderer.render(invariants, frame, element, g2)` (`LyricTextRenderer.java:43-48`) take a
`StaffElement` and an `ElementFrame.InLine(elementIndex)`. No type states that the element is the one at
that index. `AttachmentRenderer` draws the element's marks and colors them by the index (through
`setPartColor`). `LyricTextRenderer` draws the element's syllable and takes its color from the index
(`LyricTextRenderer.java:67`). Production has one caller of each, `ui/component/score/LineRenderer.java:274,277`,
and it builds both from one `i` (`:255-256`).

- **A. Both entries stay.**
  - Pro: every per-element entry has one form, the one of `ArticulationRenderer.render` at
    `LineRenderer.java:271`: invariants, frame, subject, graphics.
  - Con: a call with the element of one index and the frame of another compiles, and paints the marks or
    the syllable of one element in the color of another. No caller does so.
- **B. The two entries lose the element**: `render(LineInvariants invariants, ElementFrame.InLine frame, Graphics2D g2)`,
  and each reads `invariants.line().getElement(frame.elementIndex())`.
  - Pro: the two cannot disagree.
  - Con: `ArticulationRenderer.render` takes a `NoteElement` that `LineRenderer` has already tested
    (`LineRenderer.java:270-271`), so the three calls in `renderAttachmentsOf` no longer have one form.

## Confirmations

**Decision:** confirmed as written, except the entries that carry their own line.

#### C1. The places of the hyphens in a gap move to `LyricWidths`

`LyricConnectorRenderer.drawHyphens` (`LyricConnectorRenderer.java:113-132`) computes how many hyphens a
gap holds and where each stands, and `drawSingleCenteredHyphen` (`:134-141`) computes the place of one.
Both are functions of a gap and of `LyricWidths`, which owns `hyphenWidthSs` and `hyphenCellWidthSs`
(`layout/LyricWidths.java:34,62`).

Structure: `LyricWidths` gets two public methods, each of which answers the left X of each hyphen's ink:

- `List<Double> spreadHyphenXSs(Footprint gap)`: `count = max(1, floor(gap.widthSs() / hyphenCellWidthSs()))`,
  `offset = (gap.widthSs() - count * cell) / 2`, and for each `i` the value
  `gap.xSs() + offset + (i + 0.5) * cell - hyphenWidthSs / 2`. With a count of 1 this is the center of
  the gap, so the branch `count <= 1` (`:118-121`) goes.
- `double centeredHyphenXSs(Footprint gap)`: `gap.xSs() + (gap.widthSs() - hyphenWidthSs) / 2`. The
  `DANGLING_HYPHEN` without a preview draws exactly one hyphen, however wide its gap.

The renderer only draws `metrics.hyphenGlyphVector()` at each X and at the lyric baseline. The private
record `HyphenSpan` (`:45`) is deleted: its baseline is one value for the line.

Ruled out: the positions on `LyricConnectorLayout`, computed by `LyricLayoutBuilder`. The span of a
previewed dangling hyphen ends at the element that the open editor holds (`:81-85`), which layout does
not know, so the renderer would still call the computation at paint and discard the stored position.

#### C2. The stroke width of the extender moves to `engraving`

**Decision:** the structure below, and `engraving/LyricMetrics` also holds `MIN_MELISMA_LENGTH_SS = 1.5` with
its Javadoc, which leaves `layout/LyricWidths`. It is the same kind of value, the counterpart of
`HairpinMetrics.MINIMUM_LENGTH_SS`, so the two engraving constants of the extender have one home. Every
production and test reference is re-pointed (`ide_find_references` on `LyricWidths#MIN_MELISMA_LENGTH_SS`).
`HYPHEN_WIDENING_FACTOR` and the word-gap multiplier stay private in `LyricWidths`: they are parts of its own
computations.

`LyricConnectorRenderer.EXTENDER_STROKE_WIDTH_SS` (`LyricConnectorRenderer.java:38`) is an engraving
value. Structure: a new `engraving/LyricMetrics`, final with a private constructor like
`engraving/HairpinMetrics`, holds `public static final double EXTENDER_STROKE_SS = 0.1045`. The
`BasicStroke` stays in the renderer and reads it, as `HairpinRenderer.java:39-43` does.

Ruled out: the constant stays private in the renderer. Engraving constants then have their home in
`engraving/` for beams, hairpins and tuplets, and in a renderer for the extender.

#### C3. The stroke width of the glissando moves to `engraving`

`SlideRenderer.GLISSANDO_STROKE_MULTIPLIER` and `GLISSANDO_STROKE_WIDTH_SS` (`SlideRenderer.java:42-45`)
are the same case as C2. Structure: a new `engraving/SlideMetrics` holds the public
`GLISSANDO_STROKE_SS` and its private multiplier. `SlideRenderer` reads it.

Ruled out: as in C2.

#### C4. `GlyphAttachment` gets no width member

**Decision:** this replaces the text of this entry. `GlyphAttachment` gets `public final BBox boxSs()`, which
answers `SMuFLMetadata.bboxSs(glyph())`, and whose Javadoc states that the mark is reserved by this box.
`intrinsicHeightSs()` answers `boxSs().heightSs()`. `NoteAttachedStacker.stackFermata` reads
`fermata.boxSs().widthSs()`. `DynamicGeometry.inkSs()` returns `dynamic.boxSs()` and keeps its Javadoc on why
the box is not the advance box. No `intrinsicWidthSs()` is added. Three sites derive the reserved box from the
glyph (`layout/DynamicGeometry.java:72-74`, `layout/stacking/NoteAttachedStacker.java:410`,
`dom/GlyphAttachment.java:38-40`), so the rule that the Javadoc of `glyph()` states in prose belongs on the
type. No reader gets a different value.

`NoteAttachedStacker.stackFermata` reads `SMuFLMetadata.bboxSs(fermata.glyph()).widthSs()`
(`layout/stacking/NoteAttachedStacker.java:410`). The glyph, which is the invariant, has its owner in
`GlyphAttachment.glyph()`, so this width cannot differ from the drawn glyph.
`GlyphAttachment.intrinsicHeightSs` exists because `IntrinsicHeight` declares it
(`dom/GlyphAttachment.java:38`, read at `layout/stacking/StackingLayer.java:171,189`).

Ruled out: `GlyphAttachment.intrinsicWidthSs()`. It would have one reader, for one of the two subclasses:
a dynamic takes its width from the ink of its glyph in `layout/DynamicGeometry.java:94`.

#### C5. `SlideRenderer` is a class of static methods

`SlideRenderer` (`SlideRenderer.java:47-54`) has a public `getInstance()`, which
`guides/conventions/singletons.md` forbids, and no instance state. `ide_find_references` on
`SlideRenderer#getInstance` answers three calls: `ui/component/score/LineRenderer.java:195,217` and
`ui/component/score/GraceGlissandoPreviewOverlay.java:63`. No later row of the register owns it
(`plans/design-pass-register/reviewed.md:30`).

Structure: `INSTANCE` and `getInstance()` are deleted, and the entries become static, with the invariants
first and the graphics last:

- `render(LineInvariants invariants, Graphics2D g2)`, the name and form of an entry that draws every mark
  of its kind on a line, in place of `renderSlidesFromLine`;
- `renderPreviewGlissando(LineInvariants invariants, int sourceIndex, Graphics2D g2)`;
- `renderPreviewGlissandoTo(LineInvariants invariants, int sourceIndex, SlideLayout.NoteAnchors target, Graphics2D g2)`.

#### C6. The end of the previewed hyphen chain is one nullable answer, computed once

**Decision:** the question of the script is asked once, on `LineInvariants`:
`@Nullable StaffElement editedLyricElement()` answers the element whose syllable of the drawn script the open
editor holds, and `null` when no editor is open or `editedLyric.script() != layoutResult.script()`.
`LyricTextRenderer.render` returns when `invariants.editedLyricElement() == element`.
`LyricConnectorRenderer.hyphenChainPreviewEndXSs` reads `editedLyricElement()`, and answers `null` when it is
`null` or has no column on this line. `render` asks it once, before the loop, and the `DANGLING_HYPHEN` case
tests `previewEndXSs != null && previewEndXSs > startXSs`. `editedScript` and the second `editedLyric` local
go. The `@Nullable Double`, the `> startXSs` test and the `editedColumn == null` test stay, for the reasons
below. The two readers of `editedLyric` (`LyricConnectorRenderer`, `LyricTextRenderer.java:50`) then agree:
`LyricTextRenderer.java:52` tests only the element, so it would hide the syllable of the shown script under an
editor of another script. Nothing the user sees changes, because the scripts cannot differ today; what an open
editor does when the shown script changes stays with pass 25v.

`LyricConnectorRenderer.render` holds `editedScript`, a `@Nullable` local (`LyricConnectorRenderer.java:62`),
only to test `script == editedScript` beside the answer of `hyphenChainPreviewEndXSs` (`:81-83`), which it
asks again for each dangling connector.

Structure: `hyphenChainPreviewEndXSs` answers `null` also when the script of the editor is not
`layoutResult.script()`. `render` asks it once, before the loop. The `DANGLING_HYPHEN` case tests only
`previewEndXSs != null && previewEndXSs > startXSs`. `editedScript`, and the second `editedLyric` local
of `render`, go. The `@Nullable Double` stays: no editor, another script and an editor on another line
are three honest absences. `previewEndXSs > startXSs` stays: the editor can be open on a note left of
the syllable that opened the chain. The test of `editedColumn == null` (`:110`) stays for the same
reason as the third absence.

Ruled out: deleting the script test. No caller of `ScoreView.setActiveScript` exists today
(`ide_find_references`: none), so the two scripts cannot differ now, but the control that changes the
script is planned (`plans/design-pass-register/carry-forward.md`, *Pass 25v*), and the method does not
close an open editor (`ui/component/ScoreView.java:589-603`).

#### C7. The early return on an empty connector list is deleted

`LyricConnectorRenderer.java:55-57` returns when `getLyricConnectors()` is empty. The loop draws nothing
for an empty list, and the statements before it only read fields. It rejects no invalid value.

#### C8. `LyricTextRenderer` keeps its two nullable lookups and its three locals

`LayoutResult.getLyricBox` and `getLyricPlaceholder` are honest partial lookups
(`layout/LayoutResult.java:255-269`), and most elements have neither, so the `return`
(`LyricTextRenderer.java:72-74`) is reached. The compiler already refuses a branch that leaves the box,
the font or the color unset. That the record keeps two lookups is in *Findings claimed*.

Ruled out: a private record of box, font and color with a draw method that each branch calls. It states
nothing that definite assignment does not.

#### C9. The other guards and nullables stay

**Decision:** confirmed, except the first bullet: the guard of `LyricTextRenderer` is
`invariants.editedLyricElement() == element`, as C6 states.

- `LyricTextRenderer.java:50-54`, `editedLyric != null && editedLyric.element() == element`: the open
  editor is reached from `LineRenderer.java:101-104`, and `LineInvariants.editedLyric` is `null` when
  none is open.
- `SongTempoMarkRenderer.java:40` and `AttributionRenderer.java:41`: a line that draws no such mark has
  no typeset (`layout/DecorationLayouts.songTempoMark`, `attribution`).
- `SlideRenderer.java:65`, an element that is not a note; `:71`, a note with no slide; `:95,101`, a note
  that no highlight reaches; `:125`, no pitched note after the source; `:145`, two anchors that give no
  glissando.
