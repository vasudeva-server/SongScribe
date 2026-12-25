# Design Pass 19b — Step 2 Findings: Class Design

Paths are relative to `src/main/java/songscribe/`.

## Decisions

### 1. What a recorder does with a clip

**Decision:** A. The recorder refuses a clip: `setClip` (both), `clipRect` and `clip` throw. The inherited
`Graphics.create(x, y, w, h)` calls `clipRect`, so it throws too; it has no caller.

`RecordingGraphics2D` passes `setClip`, `clipRect` and `clip` to its delegate
(`ui/renderer/RecordingGraphics2D.java:665-682`), and `recordFill` (`:161-163`) records the unclipped
shape. A renderer that clips under a recorder is therefore replayed with the ink that the clip hides, and
`inkBoundsSs` covers that ink, with no error. No recorded path clips today:
`ide_search_text` for `\.(clip|setClip|clipRect)\(` over `ui/renderer/**`, `util/**` and `font/**` finds
only `util/ClipScope.java:53,61`; `ClipScope.narrow` has one caller, `ui/renderer/BeamGroupRenderer.java:278`;
and `BeamGroupRenderer` has one user, `ui/component/score/LineRenderer.java:286`, which paints a line and
records nothing. The three recorded entry points are `StaffElementRenderer.render`,
`ArticulationRenderer.render` (`ui/component/score/PreviewElementOverlay.java:178,183`) and
`SlideRenderer.renderPreviewGlissandoTo` (`ui/component/score/GraceGlissandoPreviewOverlay.java:79`).

The present behavior is not an option: it returns a plausible wrong picture.

**A. The recorder refuses a clip.** `setClip` (both), `clipRect` and `clip` throw
`UnsupportedOperationException`. `getClip` and `getClipBounds` return null, which is what a graphics with no
clip returns.

- Pro: the display list keeps two kinds of ink and no clip, and a renderer that starts to clip under a
  recorder fails at the first recording instead of painting wrong ink.
- Con: `ClipScope.narrow` on a recorder throws. The day a recorded path reaches a partial beam
  (`BeamGroupRenderer.java:268-280`), the preview throws on the EDT during mouse tracking until option B is
  built. No path does so today.

**B. The recorder records the clipped ink.** `recordFill` intersects the transformed shape with the
delegate's clip, transformed the same way (`java.awt.geom.Area`). `GlyphInk` gains a nullable clip shape:
its bounds are intersected with it, and its `paint` narrows through `ClipScope.narrow`.

- Pro: record and replay agree for every renderer, the partial beam included.
- Con: nothing reaches the clip branch of `recordFill` or of `GlyphInk`, by the queries above, so it is
  code that no caller exercises. `design.md` names such a region a dead-code finding.
- Con: `GlyphInk` bounds come from SMuFL metadata (`RecordingGraphics2D.java:182-191`), not the outline. A
  clipped glyph's bounds are then the metadata box cut by the clip, which is not the bounds of the clipped
  ink.

Lean: A, because B's branches have no caller and A's con names no case that exists.

## Confirmations

**Decision:** confirmed as written, except the entry that carries its own line.

### 1. A recording is one operation, and a recorder serves one recording

**Structure.** `DisplayList.record(Consumer<? super Graphics2D> painter)` is the one way to obtain recorded
ink. It makes a recorder over a new delegate, applies `GraphicUtils.setRenderingHints`, runs the painter,
disposes the delegate, and returns the list. `RecordingGraphics2D` becomes package-private. Its public
constructor, `reset()` (`:146`) and `displayList()` (`:153`) leave the public surface: `reset()` is deleted,
and the list is read once by `DisplayList.record`. `RecordedInkOverlay.recorder`
(`ui/component/score/RecordedInkOverlay.java:46`) is deleted. `PreviewElementOverlay.recordPreviewElement`
(`:159-187`) and `GraceGlissandoPreviewOverlay.getInkBoundsSs` (`:67-82`) each pass their render calls as the
painter. The class Javadoc sentence "Instances are reusable" (`RecordingGraphics2D.java:86-87`) goes with
`reset()`.

**Evidence.** The sequence reset, hints, render, `displayList()` is written by hand at
`PreviewElementOverlay.java:175-186` and `GraceGlissandoPreviewOverlay.java:74-81`.
`ide_find_references` on `RecordedInkOverlay#recorder` returns those nine uses and no other, and on
`RecordingGraphics2D` returns one construction outside the class, `RecordedInkOverlay.java:46`. A new
delegate starts with the default stroke, font, color and hints, the identity transform and no clip, so the
state that `reset()` leaves behind (`:146-150` restores only the list, the transform and the clip) cannot
exist. The hints belong to the operation because `LineOverlayComponent.paintComponent` replays under
`GraphicUtils.setRenderingHints`, and a renderer that builds a glyph vector from `g2.getFontRenderContext()`
(`ui/renderer/TupletRenderer.java:92-93`, `EndingRenderer.java:95-96`) binds it to the recorder's hints.
The delegate is never disposed today; the operation disposes it.

**Ruled out.**
- *A protected `record(painter)` on `RecordedInkOverlay` over the reusable recorder.* `RecordingGraphics2D`
  stays public with `reset()`, so a second user of the recorder can omit the reset or the hints, and the
  stroke and font of one recording still reach the next.
- *The factory on `RecordingGraphics2D`.* No real downside, but the class then stays public for one static
  method, and a caller sees a type that it can do nothing with.
- *One delegate kept for all recordings.* It needs the full state reset that a new delegate gives for
  nothing. A recording already builds a `LineInvariants`
  (`GraceGlissandoPreviewOverlay.java:65-68`), so a 1×1 image for each is not a measurable part of it.

### 2. The recorder and the list stay two types, and the ink stays two kinds

**Structure.** `RecordingGraphics2D` (the capture), `DisplayList` (the value), and `Drawable` with
`GlyphInk` and `ShapeInk`. What varies is how a piece of ink is measured and painted, and the sealed
interface is shaped around that.

**Evidence.** `DisplayList.java:48-90`. `GlyphInk` takes its bounds from SMuFL metadata
(`RecordingGraphics2D.java:178-191`) and paints with `drawGlyphVector`; `ShapeInk` takes them from the
shape and fills.

**Ruled out.** *`GlyphInk` dissolved into a `ShapeInk` of the glyph outline.* The bounds then come from the
outline, which disagrees with the layout that the overlay sits in (`RecordingGraphics2D.java:179-180`), and
the glyph is filled as a path instead of drawn as text, so it loses the text rasterizer that the line
itself paints with. *A third kind for a stroked shape.* A stroke is recorded as its outline
(`recordDraw`, `:165-167`), so the stroke is not state that replay needs.

### 3. State stays on a delegate graphics

**Structure.** Every state method of `RecordingGraphics2D` forwards to the `Graphics2D` of a 1×1
`BufferedImage`, and every drawing method reads the transform, stroke and font back from it.
`create()` (`:522-524`) stays: `Graphics` declares it abstract, and a child that shares the list is the
only body that loses no ink.

**Evidence.** `RecordingGraphics2D.java:534-722`. `GraphicUtils.drawRoundedLine` rotates the transform
around one `fill` (class Javadoc, `:73-76`).

**Ruled out.** *Fields for the transform, stroke, font and hints.* `getFontMetrics`,
`getFontRenderContext` and `getDeviceConfiguration` (`:650-656`, `:720-722`) need a real graphics in any
case, so the fields would be a second copy of state that the delegate also holds.

### 4. Ink carries no paint

**Structure.** `Drawable` has no color. The recorder accepts `setColor`, `setPaint`, `setComposite` and
`setXORMode` as state and records none of it; the caller of `replay` sets the one color.

**Evidence.** The recorded renderers do set colors: `ui/renderer/StaffElementRenderer.java:308`,
`ArticulationRenderer.java:75`, `SlideRenderer.java:215,238` (`ide_search_text` for
`\.(setColor|setPaint)\(` over `ui/renderer/**`). The preview is one color because the recorder drops
them, not because the renderers set none.

**Ruled out.** *A color on each `Drawable`.* The preview would then show the accidental and decoration
colors of the real element, and the overlay could no longer apply the preview color once.

### 5. Operations that are not ink throw

**Structure.** The image overloads (`drawImage` ×7, `drawRenderedImage`, `drawRenderableImage`, `:368-475`),
`clearRect` (`:299-303`), `copyArea` (`:529-532`) and the two `drawString(AttributedCharacterIterator, …)`
overloads (`:249-257`) throw `UnsupportedOperationException` through one private method. `recordImage`,
`imageRect`, `destinationRect` and `iteratorText` are deleted with their only callers.

**Evidence.** `Graphics2D` declares these abstract, so each needs a body, and no production caller reaches
one: `ide_search_text` for
`\.(drawImage|clearRect|copyArea|drawRenderedImage|drawRenderableImage)\(` and for
`Attributed(String|CharacterIterator)` over `ui/renderer/**`, `util/**` and `font/**`, without
`RecordingGraphics2D.java`, finds no call on a graphics (the one `AttributedString` is the parameter of
`font/TextMeasurement.textLayout`, `:105`).

**Ruled out.** *The present bodies.* An image is recorded as a filled rectangle and `clearRect` as a fill,
so replay paints a solid block in the preview color where the renderer drew a picture or erased; an
attributed string loses its attributes. Each is a plausible wrong picture with no error. *An image kind of
ink.* It has no caller, and an image has its own colors, against confirmation 4.

The `int` shape methods (`drawLine`, `drawRect`, `fillOval`, `drawPolygon`, …, `:284-348`) stay as they
are: each is a shape, and each records the ink that it would paint.

### 6. `DisplayList` owns its ink bounds

**Decision:** `DisplayList` owns the bounds, and the cache in the overlay is deleted. The bounds never become a
record component, because a caller could then supply bounds that disagree with the list. While `DisplayList` is
a record, `inkBoundsSs()` computes them at each call. Step 3 decides the final form, and whether the mutable
`Rectangle2D` can leave the type (`GraceGlissandoPreviewOverlay.java:84` returns it).

**Structure.** A `DisplayList` computes its bounds once, when it is made, and `inkBoundsSs()` returns them.
`RecordedInkOverlay.displayListInkSs` (`ui/component/score/RecordedInkOverlay.java:50-51`) is deleted, and
`getDisplayListInkSs()` (`:97-99`, two callers: `PreviewElementOverlay.java:104`,
`GraceGlissandoPreviewOverlay.java:84`) returns the bounds of the held list. Step 3 decides the form.

**Evidence.** `DisplayList.inkBoundsSs()` (`DisplayList.java:96-110`) builds the union at each call, and
`setDisplayList` (`RecordedInkOverlay.java:90-94`) keeps the result in a second nullable field of a type
that does not own the list. The list does not change after `List.copyOf`
(`RecordingGraphics2D.java:154`).

**Ruled out.** *The cache in the overlay.* Each holder of a list needs its own copy of a value that is a
function of the list alone.
