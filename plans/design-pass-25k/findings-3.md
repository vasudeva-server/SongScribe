# Findings — pass 25k, step 3: unrepresentable states and placement

Paths are under `src/main/java/songscribe/`. Line numbers are 1-based.

## Confirmations

**Decision:** confirmed as written, except the entries that carry their own line.

Guards and `@Nullable` retired: **6**. The `targetIndex` annotation and its test (C3), the layout test (C4), the paint test
(C2), two `@Nullable` cache fields that become one (C1, net 1), and the visibility test of `hideOverlay` (C5). Types that
carry an invariant now unchecked: **3**, `Shown` (C1), `MiddleLine` (C6) and `TextLines` (C7).

### C1. The last placement of an overlay is one value

`LineOverlayComponent` (`ui/component/score/LineOverlayComponent.java:76-85`) holds it in `lastLineOriginViewPx`,
`lastViewPxPerSs` (0 for none), `lastPlacedInk` and `lineOriginInComponentViewPx`. `paintComponent` (`:235`) reads the
scale from the line again, so a paint between a zoom change and the next validation draws at the new scale inside bounds
and an origin of the old one. That is a defect.

Structure: a private nested record `Shown(Point lineOriginViewPx, double viewPxPerSs, PlacedInk ink,
Point originInComponentViewPx)` and one field `@Nullable Shown shown`, null while the overlay is hidden. `updateBounds`
writes it whole, its early return tests `shown != null` in place of `isVisible()`, `paintComponent` takes all it needs
from it, the scale included, and `forgetCachedGeometry` is `shown = null`.

Ruled out: four fields. Con: the paint reads a scale that the bounds were not computed with, and nothing ties the fields.

### C2. Dead guard in `paintComponent`

The test at `LineOverlayComponent.java:221` returns when there is no line or no ink. The constructor calls
`setVisible(false)`, only `updateBounds` calls `setVisible(true)`, after it wrote the placement, and both paths that
clear the placement (`showOn` through `updateBounds`, and `hideOverlay`) end hidden or placed in the same call on the
event thread. Swing paints no invisible child.

Structure: `paintComponent` takes `Objects.requireNonNull(shown)` and does not read `targetLine`.

Ruled out: the silent return. Con: an overlay that is visible with no placement draws nothing and reports nothing.

### C3. `InsertionMarkerOverlay.targetIndex` is an `int`

**Decision:** as written below, and the Javadoc of the field loses "null when nothing is tracked".

`InsertionMarkerOverlay` (`ui/component/score/InsertionMarkerOverlay.java:51`) holds a `@Nullable Integer`, and
`placedInk` tests it (`:78`). `placedInk` is called only by `updateBounds`, only with a target line, and only
`setTarget` gives this overlay a line, after it writes the index. `updateBounds` has 2 callers, `showOn` and
`ScoreView.validateTree`.

Structure: `private int targetIndex`; delete the test; `clearTarget` is `showOn(null)` alone. The Javadoc of the field
says already that it is meaningless while there is no target line.

Ruled out: the base class holds a target value of a type that each subclass gives. Con: `RecordedInkOverlay` has no
target but the line, so its type argument would carry nothing.

### C4. Dead layout guard in `InsertionMarkerOverlay.placedInk`

`:82-86` returns null when `getLayoutResult()` is null, and `:93` then calls `getMiddleLineYSs()`, which is
`requireLayoutResult()`. `InsertionPointMode.updateTarget` calls `requireLayoutResult()` before it sets the target.
`requireLayoutResult()` is total: it lays the line out when there is no layout.

Structure: `placedInk` takes `line.requireLayoutResult()`, with no test.

Ruled out: the guard stays. Con: a line whose layout `setEnteringLyricMark` (`LineComponent.java:245`) cleared would hide
the marker of a pending placement, where the call gives the layout.

### C5. The hidden cursor belongs to `PreviewElementOverlay`

**Decision:** as written below. `updateHostCursor` is `getHost().setCursor(isVisible() && hidesCursor ? HIDDEN_CURSOR
: null)`. The constructor of `LineOverlayComponent` calls `setVisible(false)`, so the override runs before the fields of
`PreviewElementOverlay` are initialized: `hidesCursor` is a `boolean` whose start value is the default `false`, and the
override reads no other field of the subclass. Rewrite the constructor comment (`LineOverlayComponent.java:109-114`),
which states the walk that is gone, to the reason that remains: an overlay has no placement until `updateBounds`.

`setHidesCursor` (`LineOverlayComponent.java:152`) has 2 callers, `PreviewCursorHider.java:91` and `:118`, both on the
`PreviewElementOverlay` that `PreviewOverlayRegistry.getOverlay()` answers. So the walk of `updateHostCursor`
(`:268-284`) over all overlays of the host can find that one only, and nothing else in `src/main` calls `setCursor`.

Structure: `HIDDEN_CURSOR` (still `@Nullable`, for headless), `hidesCursor`, `setHidesCursor` and `updateHostCursor`
move to `PreviewElementOverlay`. `updateHostCursor` sets the cursor of `getHost()` from its own `isVisible()` and
`hidesCursor`, with no walk. `PreviewElementOverlay` overrides `setVisible`: super, then `updateHostCursor()`.
`LineOverlayComponent` holds no cursor code, and `hideOverlay` is `shown = null; setVisible(false);` with no visibility
test. `setHidesCursor` keeps its test for an unchanged value, because each mouse move calls it.

Ruled out: the base keeps it. Con: the other two overlays carry a capability that none uses, and the base walks the
children of the host a second time beside `ScoreView.forEachLineOverlay`. Ruled out: `ScoreView` owns it. Con: `ScoreView`
would need a public query on an overlay to find a state that one known overlay holds.

### C6. A type for the middle line of a line component

**Decision:** as written below. The test callers of `getMiddleLineYSs()` follow too, each with the conversion it states:
`e2e/HitRegionDriver.java:217` and `e2e/ScoreDriver.java:405`, `:428`, `:475`, `:477`.

`InsertionMarkerOverlay.java:93-96` adds `StaffPosition.toSs()` to `LineComponent.getMiddleLineYSs()` by hand.
`LineInvariants.staffPositionToComponentYSs` and `layoutYToComponentYSs` (`ui/renderer/LineInvariants.java`) state the
same conversion, and `PreviewElementManager.java:503` and `LineSelectionHandler.java:124` state its inverse. A
`LineInvariants` needs the highlights and the lyric state of a paint, so an overlay cannot make one.

Structure: a record `MiddleLine(double ySs)` in `ui/renderer` with `toComponentYSs(double layoutYSs)`,
`toComponentYSs(StaffPosition)` and `toLayoutYSs(double componentYSs)`. `LineComponent.getMiddleLine()` replaces
`getMiddleLineYSs()`, `LineInvariants` holds a `MiddleLine` in place of `middleLineYSs`, and every conversion above
calls it. A reader of the bare value takes `ySs()`.

Ruled out: the addition stays in the overlay. Con: the conversion is written in two classes and its inverse in two more.
Ruled out: a method on `LineComponent` alone. Con: `LineInvariants` keeps its own copy of the conversion.

### C7. A block of text lines is a value

**Decision:** as written below, and each of `LyricsComponent`, `FootnotesComponent` and `TranslationComponent` builds its
`TextLines` in one private method that its width query, `render` and `getPreferredSize` all call. The parameter of `draw`
stays the first baseline, and the header line of `TranslationComponent` stays as it is.

`ScoreComponent.drawTextLines` and `textLinesHeightViewPx` (`ui/component/score/ScoreComponent.java:119`, `:132`) are
static functions of a text and a font. The draw takes the font from the graphics, and that the height matches only for
the same text and font is Javadoc (`:114`). The width of the same text is `TextMeasurement.widestLineAdvance(font, text)`
(`LyricsComponent.java:59`, `FootnotesComponent.java:64`, `TranslationComponent.java:69`).

Structure: a record `TextLines(String text, Font font)` in `ui/component/score`, with `widthViewPx()` (through
`TextMeasurement.widestLineAdvance`), `heightViewPx()` and `draw(Point2D.Float firstBaselineViewPx, Graphics2D g2)`,
which sets its own font. `FootnotesComponent`, `LyricsComponent` and `TranslationComponent` use it, and the two static
methods are deleted. The line pitch stays `getHeight()` for each line, so no layout changes.

Ruled out: the statics stay. Con: a caller can measure with one font and draw with another. Ruled out: the statics move
to `TextMeasurement`. Con: the font and the text stay two values that each call pairs again, and a measuring class draws.

### C8. `EntryGesture` answers which clicks it swallows

`isLaterClickOfTakenGesture` (`ScoreComponent.java:67-69`) is a function of the gesture and a mouse event, and is the one
caller of `EntryGesture.isTaken`.

Structure: `static boolean swallows(MouseEvent e)` on `EntryGesture`, true for a click count above 1 while the gesture is
taken. The adapter of `ScoreComponent` calls it, and `isTaken` is deleted.

Ruled out: the adapter keeps the method. Con: half of the rule that the Javadoc of `EntryGesture` states, "the later
ones do nothing", is in another class.

### C9. The banner puts itself up and takes itself down

`InsertionPointMode.preparePlacement` makes the listener that keeps the bounds of the banner, `PendingPlacement` holds it,
and `raiseBanner` and `dropBanner` pair it with the add, the first bounds and the remove.

Structure: `InsertionPointBanner` has `raise()` and `drop()`, which hold the layered pane of `MainFrame`, the listener,
the first bounds, the layer, `revalidate` and `repaint`. The constructor still puts nothing on the screen.
`InsertionPointMode` calls `raise()` after the target sync and `drop()` on exit; `raiseBanner`, `dropBanner`,
`preparePlacement`'s listener and `PendingPlacement.bannerBoundsListener` are deleted.

Ruled out: the mode keeps it. Con: a banner that is added without the listener and the first bounds has a size of zero and
shows nothing. Ruled out: `addNotify` and `removeNotify` hold the listener. Con: the add and its layer stay with the mode,
so the placement of the banner stays in two classes.

### C10. What stays: `GraceEntry.mousePressed` returns `@Nullable PressOwner`

Null means that the press is not for the entry (`ui/edit/GraceEntry.java:269-300`), which is an honest miss, and
`LineComponent.pressed` then goes on to the other owners.

Ruled out: a second enum of `GRACE_NOTE` and `HOST` only. Con: `LineComponent.pressed` would map each of its constants to
the `PressOwner` of the same name.

### C11. What stays: the other guards and nullables

- `LineOverlayComponent.targetLine`, `showOn(@Nullable LineComponent)` and `getTargetLine()`: null is no line, and
  `RecordedInkOverlay.retarget` and `previewDidChange` pass what `getCurrentInsertionLine()` answers.
- The test of `updateBounds` for no line or a line that is not in the host (`:175`): a layout rebuild leaves such a line.
- `placedInk` returns `@Nullable PlacedInk` and `updateBounds` tests it: there can be nothing to show on a line.
- The tests of the mouse button in the adapter of `ScoreComponent` and of the events in
  `EntryGesture.beginIfPreviousEnds`: the toolkit delivers the other events.
