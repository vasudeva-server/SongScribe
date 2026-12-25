# Design Pass 19b — Step 3 Findings: Unrepresentable States and Placement

Paths are relative to `src/main/java/songscribe/`.

- **Guards retired, `@Nullable` among them: 14.** Confirmations 5, 8 and 9 retire one each. Confirmations 15
  and 17 retire three each. Confirmation 16 retires four. Decision 1 retires one. Confirmation 14 adds one.
- **Types introduced to carry an invariant that the code now checks at run time: 0.** `BBox` exists, and the
  type of confirmation 15 carries no check.

## Decisions

### 1. A string or a glyph vector that is not a SMuFL glyph

**Decision:** B. Both are recorded as their outline, in the font of the caller.

`drawString` (`ui/renderer/RecordingGraphics2D.java:212-232`) records any other string as a `GlyphInk` with
the visual bounds of its outline, and logs it once (`LOGGED_UNMEASURABLE`, `:106`, `:204-210`).
`drawGlyphVector` (`:249-252`) records any vector the same way. No recorded path reaches either branch:
`ide_search_text` for `\.drawString\(` over `ui/renderer/**` and `util/**` finds, on the recorded paths, only
one-glyph strings (`StaffElementRenderer.java:129,269,312`, `RestRenderer.java:54`, `GlyphRun.java:105`,
`RenderingUtils.java:168`, `KeySignatureRenderer.java:105`). The calls that draw text
(`DecorationContentRenderer.java:68`, `LyricTextRenderer.java:111`) belong to renderers that no recording
runs, as do the `drawGlyphVector` calls of the lyric connector, ending and tuplet renderers.

**A. Both throw.** `drawString` throws for a string that is no `SMuFLGlyph`, and `drawGlyphVector` throws.

- Pro: `GlyphInk` is one SMuFL glyph, and the log, the set and the fallback are deleted.
- Con: the day a recorded renderer draws text, the preview throws on the EDT during mouse tracking. Text is
  ink, so this also widens the rule of step 2, *an operation that is not ink throws*.

**B. Both are recorded as their outline.** `recordFill(glyphVector.getOutline(x, y))`, which gives a
`ShapeInk`.

- Pro: `GlyphInk` is one SMuFL glyph, the log, the set and the fallback are deleted, and every operation that
  is ink records.
- Con: the replay fills an outline, so the day a recorded renderer draws text, the preview does not use the
  text rasterizer that the line paints that text with.

**C. The present fallback stays.**

- Pro: text is replayed through the text rasterizer.
- Con: `GlyphInk` must keep a free pair of glyph vector and bounds, so confirmation 7 cannot derive them, for
  an input that no caller supplies. The log guard stays for the same input.

Lean: B, because it keeps the rule of step 2 as written and its con is in appearance only, not an exception
on the EDT.

## Confirmations

**Decision:** confirmed as written, except each entry that carries its own line.

### 1. `BBox` is the type of ink bounds

**Decision:** `BBox` goes through to `LineOverlayComponent`: `getInkBoundsSs`, `lastInkBoundsSs` and
`getLastInkBoundsSs` take it, and `InsertionMarkerOverlay` makes one. No overlay converts to a `Rectangle2D`.

**Structure.** `Drawable.boundsSs()` and `DisplayList.inkBoundsSs()` return `smufl/BBox`. The list computes
the union once, in its constructor, with `BBox.union`, and holds `@Nullable BBox`. The overlay converts to a
`Rectangle2D` where `LineOverlayComponent.getInkBoundsSs` takes one, which makes a new rectangle each time.

**Evidence.** `ui/renderer/DisplayList.java:117-132` builds a mutable `Rectangle2D` at each call, and for a
one-item list it returns the object that the item returned.
`ui/component/score/GraceGlissandoPreviewOverlay.java:80` passes it to the base class, which keeps it in
`lastInkBoundsSs` (`LineOverlayComponent.updateBounds`). `BBox` is an immutable box in staff spaces, Y down,
with `union` and `translateXSs` (`smufl/BBox.java:31-74`). `inkBoundsSs` has one reader,
`RecordedInkOverlay.java:91` (`ide_find_references`).

**Ruled out.** *A cached `Rectangle2D` with a copy at each return.* The mutable type stays in the signature,
and every new accessor must remember the copy.

### 2. The conversion between `BBox` and `Rectangle2D` goes on `BBox`

**Structure.** `static BBox of(Rectangle2D boundsSs)` and `Rectangle2D.Double toRectangle()`. The ink types
and the overlay use them (confirmation 1), and `SlideLayout.Fall.inkBoundsSs`
(`layout/SlideLayout.java:196-205`) becomes a `toRectangle()` of its translated box. `BBox` owns the meaning
of its four edges. If confirmation 1 is refused, only `toRectangle` is added.

**Evidence.** `SlideLayout.java:199-204` and `RecordingGraphics2D.java:176-180` each write the same
`new Rectangle2D.Double(left, top, width, height)`. `BBox` needs `translateYSs` then `translateXSs` for the
fall, and both exist.

### 3. `DisplayList` is a final class that owns a private copy of its ink

**Structure.** `public final class DisplayList`, with a package-private constructor that applies
`List.copyOf`, a private list, and no accessor. `RecordingGraphics2D.displayList()` passes its live list.

**Evidence.** The canonical constructor of the public record (`DisplayList.java:46`) keeps the list that it
is given, so a caller can change the ink after the bounds are read. `ide_search_text` for `drawables` and
`new DisplayList` finds no user outside the two renderer files, and nothing compares two lists.

**Ruled out.** *A record with a copying compact constructor.* A record publishes its component accessor, so
the ink types cannot then be hidden (confirmation 4).

### 4. The ink types are package-private

**Structure.** `Drawable`, `GlyphInk` and `ShapeInk` stay nested in the class of confirmation 3, without
`public`. No accessor hands out a shape, a glyph vector or an `AffineTransform`, and `GlyphInk` copies the
placement that it takes, so the mutable values never leave the list. If confirmation 3 is refused, the types
stay public.

**Evidence.** `ide_search_text` for `Drawable\b|GlyphInk|ShapeInk` over `src/**` finds no use outside
`ui/renderer/DisplayList.java` and `RecordingGraphics2D.java`.

### 5. The glyph of a string is a lookup of `SMuFLGlyph`

**Structure.** `static @Nullable SMuFLGlyph SMuFLGlyph.ofString(String)` over a map built with
`Collectors.toUnmodifiableMap`, which fails on two constants with one codepoint. `GLYPHS_BY_STRING` and
`glyphsByString()` are deleted. The enum owns the relation between a glyph and `asString()`. The null is a
true miss. Under Decision 1, option A or B, the miss throws or records an outline.

**Evidence.** `RecordingGraphics2D.java:104`, `:129-137`. `putIfAbsent` at `:133` drops a second constant
with the same codepoint in silence. All codepoints of `smufl/SMuFLGlyph.java:29-108` differ, so no input
reaches that branch.

### 6. `GlyphInk` owns the construction of glyph ink

**Decision:** as written, and `drawString` records a glyph only when the current font equals
`BravuraFont.font()` at its size. A SMuFL string in another font is recorded as its outline, by Decision 1.

**Structure.** `static GlyphInk of(SMuFLGlyph glyph, float fontSize, AffineTransform placement)`.
`GLYPH_VECTOR_CACHE`, `GlyphKey`, `glyphVector`, `metadataBoundsSs` and `recordableGlyphVector` move there or
are deleted. The vector is made from `BravuraFont.font().deriveFont(fontSize)` through
`TextMeasurement.glyphVector`, and the box is `SMuFLMetadata.bboxSs(glyph).scale(fontSize /
BravuraFont.SIZE_SS)`. `GlyphInk` owns the agreement of its vector, box and placement. If confirmation 4 is
refused, the factory goes on the public nested record.

**Evidence.** `RecordingGraphics2D.java:97-102`, `:126`, `:172-198`. The cache key is the glyph and the size,
but `:183-187` builds the vector from the current font of the caller, so a SMuFL string drawn in another font
would poison the entry. Every recorded glyph font is `RenderingUtils.MUSIC_FONT`, which is `BravuraFont.font()`,
or a size of it (`ide_search_text` for `setFont\(` over `ui/renderer/**`).

### 7. `GlyphInk` has no free bounds

**Structure.** `GlyphInk` holds the vector, the placement and the glyph box, all set by the factory of
confirmation 6, and `boundsSs()` computes the placed box. No caller can give it bounds. Under Decision 1,
option C, the constructor takes the vector and its local box, and `boundsSs()` still applies the placement.

**Evidence.** `DisplayList.java:66`: `boundsSs` is a free component beside `placement`, and only
`RecordingGraphics2D.recordGlyph` (`:159-166`) keeps them in step.

### 8. The empty-string guard is deleted

**Structure.** `if (str.isEmpty())` leaves `drawString`.

**Evidence.** `RecordingGraphics2D.java:214-216`. Every string on a recorded path is `glyph.asString()`, one
character (the calls in Decision 1).

### 9. A polygon is a `java.awt.Polygon` (a defect)

**Structure.** `drawPolygon` and `fillPolygon` record `new Polygon(xPoints, yPoints, pointCount)`.
`polyline` serves `drawPolyline` only, and loses its `close` parameter and the `pointCount > 0` guard.

**Evidence.** `RecordingGraphics2D.java:329-345` builds a `Path2D.Double`, whose winding rule is non-zero.
`Graphics.fillPolygon` fills by the even-odd rule, so a polygon that crosses itself is recorded with
different ink. `Polygon` fills even-odd, and accepts zero points. No recorded renderer draws a polygon
(`ide_search_text` for `\.(drawPolygon|fillPolygon|drawPolyline)\(`).

### 10. The clip getters say that there is no clip

**Structure.** `getClip()` and `getClipBounds()` are `@Nullable` and return `null`.

**Evidence.** `RecordingGraphics2D.java:572-575`, `:597-600` declare a non-null result and return that of the
delegate, which is null for a graphics with no clip. Step 2 made the recorder refuse every clip.

### 11. The `@Nullable` parameters of the refused operations stay

**Structure.** The `@Nullable` arguments of `drawImage`, `drawRenderedImage`, `drawRenderableImage`,
`setClip(Shape)` and `clip(Shape)` stay.

**Evidence.** `RecordingGraphics2D.java:347-432`, `:577-595`. Each repeats what the overridden AWT method
accepts, and no invariant of this code can make it total.

### 12. The `@Nullable` of the ink bounds stays

**Structure.** `inkBoundsSs()` stays `@Nullable`: a recording can hold no ink.

**Evidence.** `SlideRenderer.renderPreviewGlissandoTo` draws nothing when `glissandoTo` returns null.

### 13. A replay takes its color

**Structure.** `replay(Graphics2D g2, Color color)` saves the graphics state, sets the color and paints the
ink. `Drawable.paint` stays colorless.

**Evidence.** `DisplayList.java:134-138` paints in whatever color is current. Step 2 confirmation 4 puts the
one color on the caller of `replay`, and no type carries that. The two callers that set it are
`RecordedInkOverlay.java:103-104` and `PreviewElementOverlay.java:117-119`.

### 14. Stale ink is the absence of a recording

**Decision:** as written, and `renderOverlay` throws when it holds no recording, because no paint can find
that state.

**Structure.** `RecordedInkOverlay` holds `@Nullable DisplayList recording`. `markInkStale()` sets it to
null, and a recording that cannot be made yet leaves it null. `displayListIsStale`, `inkIsStale()` and
`DisplayList.EMPTY` are deleted.

**Evidence.** `RecordedInkOverlay.java:45-47`, `:76-87`: a list and a flag, so a stale list is still there to
replay, and `PreviewElementOverlay.java:158-160` returns `EMPTY` when there is no hover, which
`setDisplayList` then keeps as current ink. `EMPTY` has those two readers (`ide_find_references`). Each
`markInkStale` is followed at once by `inkDidChange`, which records again or hides the overlay, so no paint
sees a null recording.

**Ruled out.** *`EMPTY` with the flag.* "Not recorded" and "recorded, no ink" stay two fields that a caller
must set together.

### 15. `RecordedInkOverlay` places its ink

**Decision:** `record InkSource(double originXSs, Supplier<DisplayList> recorder)`. The recorder is total. The
base keeps the origin X that it placed the bounds at, and replays there. `renderOverlay` never calls
`inkSource`. `LineOverlayComponent.updateBounds` passes its non-null target line to `getInkBoundsSs(line)`, so
no subclass checks the target line.

**Structure.** The base makes `getInkBoundsSs` and `renderOverlay` final. A subclass implements
`@Nullable InkSource inkSource(LineComponent line)`, where
`record InkSource(double originXSs, Supplier<@Nullable DisplayList> recorder)`. Null hides the overlay. The
base asks at each call, runs the recorder only while it holds no recording, translates the bounds by
`originXSs` with `BBox.translateXSs`, and replays at that offset. `PreviewElementOverlay` returns the element
X, and `GraceGlissandoPreviewOverlay` returns 0. `elementXSs`, the override of `renderOverlay`,
`setDisplayList`, `getDisplayListInkSs` and `replayInk` are deleted. The base owns the recording, so it owns
where the recording is painted.

**Evidence.** `PreviewElementOverlay.java:56`, `:108-121` applies the X by hand to the bounds and to the
paint, and repeats `RecordedInkOverlay.java:99-106`. Both subclasses repeat the null check of the target line
and the stale check. `ide_find_references` on `RecordedInkOverlay` gives these two subclasses and
`PreviewOverlayRegistry.java:75`, which uses none of the deleted members.

**Ruled out.** *`DisplayList.translated(dx)`.* A move would build a new list, and the X would still be applied
in each subclass. *A positioned value beside the list, with each subclass still overriding the two methods.*
The duplicate stays.

### 16. The invariants of a preview are total

**Decision:** as written, but `calculateElementXSs` takes the layout from the `ShownPreview` of confirmation 17.
`requireLayoutResult()` calls `ensureLayout()`, which can run a layout inside `validateTree`.

**Structure.** `LineComponent.previewInvariants()` returns a non-null `LineInvariants`, with the
precondition that the line has a layout. The two `invariants == null` checks go.
`PreviewElementOverlay.calculateElementXSs` takes `line.requireLayoutResult()`.

**Evidence.** `LineComponent.java:922`. Its two callers are `PreviewElementOverlay.java:155` and
`GraceGlissandoPreviewOverlay.java:68` (`ide_find_references`). Both run only after
`PreviewElementManager.shouldShowPreviewOn(line)`, directly or through `graceHostPreviewSourceIndexOn`, and
it is false for a line with no layout (`activePreviewElementOn`). The same gate makes `layoutResult == null`
at `PreviewElementOverlay.java:139` unreachable.

### 17. The gate of the preview returns the element

**Decision:** the gate returns `@Nullable ShownPreview(StaffElement element, PreviewHover hover, LayoutResult
layoutResult)`. It replaces `shouldShowPreviewOn` and `activePreviewElementOn`. The hover is never null past the
gate, so both `hover == null` checks of `PreviewElementOverlay` go.

**Structure.** `PreviewElementManager.shownPreviewElementOn(line)` returns the `@Nullable StaffElement` that
is shown there. `PreviewElementOverlay` asks it once, and `shouldShowPreviewOn` is that it is not null.

**Evidence.** `PreviewElementOverlay.java:80-88` asks the boolean and then reads and checks the element. The
boolean is true only if that same read is not null (`activePreviewElementOn`), so the second check cannot
fire. `shouldShowPreviewOn` has one other caller, `graceHostPreviewSourceIndexOn`.

### 18. The guards and `@Nullable`s of the overlays that stay

**Decision:** the first and the last entry stay. `calculateElementXSs` stays `@Nullable` only for grace mode
with no locked X. The check of the target line goes (confirmation 15), and the recorder of the preview element
returns no null (confirmation 17).

**Structure.** These stay:

- `previewDidChange` and `previewDidMove` take a `@Nullable LineComponent`: null hides the overlay.
- The target line can be null. The base of confirmation 15 checks it, one time.
- `calculateElementXSs` returns `@Nullable Double`: there can be no hover, or no locked X in grace mode.
- The recorder of the preview element returns null when there is no hover. Grace mode takes its X without the
  hover, and `PreviewElementManager` drops the hover when a host cannot be placed.
- `GraceGlissandoPreviewOverlay` keeps `graceIndex == null`, `lockedXSs == null` and the `NoteElement` test.
  Each is a true state in which there is no glissando.

**Evidence.** `RecordedInkOverlay.java:57`, `PreviewElementOverlay.java:65`, `:131-147`, `:156-160`,
`GraceGlissandoPreviewOverlay.java:51-63`.
