# Design Pass 26b — Step 3: Unrepresentable states and placement findings

Target: `ViewScale` (`src/main/java/songscribe/ui/ViewScale.java`).

**Guards retired: 2** (the range clamp on the direct set path, C3; a redundant conjunct, C5). No
`@Nullable` is retired, and `ViewScale` holds none.

**Types introduced to carry an invariant: 1** (`ViewScale.ZoomPercent`, C1).

## Decisions

### D1. The type of the font that `ViewScale` returns

**Decision:** A, `Font` in and `Font` out. The parameter name of C9 states the unit.

`zoomedFont` (`ui/ViewScale.java:106`) takes a `Font` in document pixels and returns a `Font` in view
pixels. All its callers pass a document font: `TitleText.java:184`, `LyricTextRenderer.java:95` and `:103`,
`LyricEditor.java:329`, and `ScoreComponent.java:164` for `TranslationComponent`, `LyricsComponent` and
`FootnotesComponent`. The name of the method is C9, whatever this item decides.

**A. `Font` in, `Font` out.** No type is added.

- Pro: every consumer takes a `Font` (`Graphics2D.setFont`, `JTextField.setFont`, `TextMeasurement`).
- Con: a font that is already in view pixels compiles as the argument, so a second scaling compiles. So
  does a view font passed to `LyricFontMetrics.forFont`, which needs document pixels.

**B. The method returns a wrapper `ViewFont` with `awtFont()`, on the pattern of `DocumentScale.SsFont`.**

- Pro: the result cannot be passed back without an explicit unwrap.
- Con: it is unwrapped in the expression that receives it at `LyricTextRenderer.java:95` and `:103`
  (`g2.setFont`), and two lines later at `LyricEditor.java:329-331`. `SsFont` is stored in layout content
  and typed there; no holder of a view font would be. `zoomedFont(font.awtFont())` still compiles.

**C. The method takes a wrapper for a document font, and returns `Font`.**

- Pro: the result can never be the argument.
- Con: `TitleText.Block` gets its font from `JComponent.getFont()` (`TitleComponent.java:64`,
  `TitlePreview.java:59`), and so do `TranslationComponent.java:66` and `FootnotesComponent.java:59`. Each
  would wrap a bare `Font` in place, which checks nothing.

I lean to A: no call site can produce the wrong value today, and neither wrapper closes the path at the
sites that exist.

## Confirmations

**Decision:** confirmed as written, except the entries that carry their own line. The advisor checked D1,
C1, C2, C6 and C10.

### C1. A zoom percent is a type, `ViewScale.ZoomPercent`

**Decision:** the record as written, with these changes. The type also owns the clamp:
`ZoomPercent.nearest(int)` is a static factory that returns the permitted percent nearest to its argument.
The limits are two public constants of the record, `ZoomPercent.MIN` and `ZoomPercent.MAX`, of type
`ZoomPercent`. The raw `int` limits are private in the record, so the throw and the clamp read them in one
place. The stop list, `ZoomAction` and the slider read `MIN` and `MAX`.

**Structure.** A nested `record ViewScale.ZoomPercent(int value)`. Its compact constructor throws
`IllegalArgumentException` outside `ViewScale.MIN_ZOOM_PERCENT` to `ViewScale.MAX_ZOOM_PERCENT`, two
constants that `ViewScale` declares (50 and 800, the values of `ui/ZoomController.java:42-44`).
`ViewScale` holds a `ZoomPercent`, `withZoomPercent` takes one, and `getZoomPercent()` returns one.
`ZoomController` declares neither limit, and its stop list reads them as its first and last stops.
`ZoomAction.java:53` and `:65` and `ZoomStatusBarPanel.java:62` read them from `ViewScale`. The type is
nested so that `ViewScale` declares the limits, as C3 of step 2 decides.

**Evidence.** `withZoomPercent` (`ui/ViewScale.java:69`) accepts any `int`. At 0 the factor is 0, and
`toSs` and `toDocPx` return infinity (`ui/ViewScale.java:93`, `:103`). The range is a continuous 751
values, so no closed type holds it. No production caller reaches the throw: every raw `int` is a stop, a
slider value between the two limits, or a clamped gesture (C3).

**Other structures.**

- A check in the constructor of `ViewScale`, with `int` kept: the unproven `int` still crosses
  `ZoomController`, `ZoomDidChangeNotification` and the public `ScoreView.applyZoomPercent`, and fails far
  from the code that made it.
- A clamp in `ViewScale`: `ScoreView.java:903` computes the anchor ratio from the requested percent, so a
  scale that silently holds another percent scrolls to the wrong place.
- A `ViewScale` as the value that crosses: the stops, the slider limits, the menu items and the shortcuts
  are percents with no scale (`ZoomController.java:40`, `ZoomStatusBarPanel.java:62`, `:91-93`,
  `ZoomLevelAction.java:39-45`), so they stay bare `int`s.

### C2. `ZoomPercent` is what crosses the controller, the notification, the view and the binding

**Decision:** confirmed, without `clampZoomPercent`, which C1 deletes. `SongRenderer` changes its zoom with
`ZoomController.zoomByMagnification` and not with a `ZoomPercent`, because `scripts/compare-rendering.sh`
also compiles it against code that does not have the type. `ScoreView.applyZoomPercent` then has no caller
outside its class, and becomes private.

**Structure.** Depends on C1. If C1 is refused, all of these keep `int`.

- `ZoomController`: `ZOOM_LEVEL_PERCENTS` is a `List<ViewScale.ZoomPercent>`; `DEFAULT_ZOOM_PERCENT`,
  `getZoomPercent`, `setZoomPercent`, `applyZoom`, `clampZoomPercent` (result), `nextLevelAbove` and
  `nextLevelBelow` use the type. The arithmetic of the two gestures reads `value()`.
- `ZoomDidChangeNotification`: the field and the getter of the new zoom.
- `ScoreView`: `applyZoomPercent`, `applyZoomPercentAndRelayout`, `applyZoomPercentAndReanchor`, and the
  `zoomPercent` property and accessor, which become `ValueProperty<ViewScale.ZoomPercent>` and
  `ObservableValue<ViewScale.ZoomPercent>`. The ratio at `ScoreView.java:903` reads `value()`.
- `ZoomStatusBarPanel`: `updateState`, the `levelItems` keys, and `new ViewScale.ZoomPercent(...)` of the
  slider value, which is the conversion at the UI edge.
- `ZoomLevelAction`: the shortcut record and `getZoomPercent()`. Its static check stays, because a percent
  in range need not be a stop.
- `ZoomAction`: the `IntPredicate` becomes a `Predicate<ViewScale.ZoomPercent>`.
- Tests: `ViewScaleTest` and `SongRenderer.java:173`.

**Evidence.** These are the holders of the value: `ide_find_references` on `ViewScale#getZoomPercent()`,
`ScoreView#applyZoomPercent`, `ScoreView#zoomPercent()`, `ZoomController#setZoomPercent` and
`ZOOM_LEVEL_PERCENTS`. `design.md` names a primitive that crosses more than one layer as the fault.

**Other structure.** Unwrap to `int` at the boundary of `ViewScale`: each layer above holds an unproven
value, which is the state C1 removes.

### C3. The clamp applies to the two gestures only

**Decision:** confirmed, but `clampZoomPercent` is deleted, and both gestures call `ZoomPercent.nearest` of C1.

**Structure.** `setZoomPercent(ScoreView, ViewScale.ZoomPercent)` does not clamp. The overload
`setZoomPercent(ScoreView, int, Point)` is deleted: `zoomByWheel` calls
`applyZoom(scoreView, clampZoomPercent(newPercent), viewAnchorPoint)`, as `zoomByMagnification` does, and
the comment at `ZoomController.java:108-110` goes. `clampZoomPercent` stays in `ZoomController`.

**Evidence.** `ide_find_references` on `setZoomPercent(ScoreView, int)` gives `ZoomLevelAction.java:90`
(a checked stop), `ZoomStatusBarPanel.java:76` (the slider, built with the two limits at `:62`) and `:93`
(a stop). None can be out of range. `ide_find_references` on `setZoomPercent(ScoreView, int, Point)` gives
`ZoomController.java:95` as its one caller. The wheel and the pinch multiply the current percent, so both
can pass a limit, and their clamp stays.

### C4. `ZoomDidChangeNotification` loses the old percent

**Structure.** `getOldZoomPercent()`, its field and its constructor argument are deleted
(`ZoomController.java:150` passes the new percent and the anchor).

**Evidence.** `ide_find_references` on
`songscribe.message.notification.ZoomDidChangeNotification#getOldZoomPercent()` gives no usage.
`ScoreView` reads the old percent from its own scale (`ScoreView.java:898`). The deletion also removes two
adjacent arguments of one type that a caller can transpose.

### C5. `zoomByWheel` loses a conjunct that changes nothing

**Structure.** The condition at `ZoomController.java:91` becomes `newPercent == currentPercent`.

**Evidence.** At a rotation of 0, `(int) Math.signum(preciseWheelRotation)` is 0, so the body subtracts
nothing. The result is the same with and without `preciseWheelRotation != 0`.

### C6. View pixels per staff space is an operation of `ViewScale`

**Decision:** `viewPxPerSs()` as written, and it is the one product `PIXELS_PER_STAFF_SPACE * factor()`.
`LineComponent.getViewPixelsPerStaffSpace` is deleted too, because it is the same pass-through as the one of
`LineInvariants`. Its callers (`LineComponent.java:309`, `LineOverlayComponent.java:204` and `:264`,
`HitRegionDriver.java:134`) call `getViewScale().viewPxPerSs()`. The driver takes the scale from the score
view, because `ScoreComponent.getViewScale` is protected.

**Structure.** `public double viewPxPerSs()` on `ViewScale`, the factor of a paint transform.
`LineInvariants.getViewPixelsPerStaffSpace` is deleted, and its one caller
(`LyricTextRenderer.java:80`) asks `invariants.getViewScale()`, which it already reads at `:94`.
`LineComponent.getViewPixelsPerStaffSpace` (`:190`) returns `getViewScale().viewPxPerSs()`.
`SongSettingsAttributionTab.java:597-598` uses `ViewScale.NATURAL.viewPxPerSs()`.

**Evidence.** The product `PIXELS_PER_STAFF_SPACE * factor()` is written at `LineInvariants.java:161`,
`LineComponent.java:191`, `SongSettingsAttributionTab.java:598`, and twice in `ViewScale.java:88` and
`:93`. Its value depends on the `ViewScale` alone.

**Other structure.** `toViewPx(new Ss(1)).value()` at each site: it states a ratio as a distance, and
repeats the expression.

### C7. `factor()` becomes private

**Structure.** `factor()` stays, as C6 of step 2 decides, with private visibility.

**Evidence.** `ide_find_references` on `songscribe.ui.ViewScale#factor()` gives, outside `ViewScale`, only
the three sites that C6 moves to `viewPxPerSs()`. Depends on C6; if C6 is refused, `factor()` stays public.

### C8. The `Ss` conversions compose `DocumentScale`

**Decision:** refused. The two `Ss` conversions multiply and divide by `viewPxPerSs()` of C6. With the
composition, `viewPxPerSs()` would be the distance of one staff space, which is the form that C6 rejects.

**Structure.** `toViewPx(Ss)` is `toViewPx(DocumentScale.ssToDocPx(ss.value()))`, and `toSs(ViewPx)` is
`DocumentScale.toSs(toDocPx(viewPx))`. `viewPxPerSs()` of C6 reads the same pair, so `ViewScale` no longer
names `PIXELS_PER_STAFF_SPACE`.

**Evidence.** `ViewScale.java:88` and `:93` repeat `DocumentScale.ssToDocPx` and `pxToSs`
(`dom/DocumentScale.java:53-63`). Neither rounds, and the staff space is 8 document pixels, a power of
two, so the results are the same numbers. The rule of `guides/subsystems/zoom.md` against a route through
`DocPx` concerns rounding, and there is none.

### C9. `zoomedFont` is renamed `toViewFont`, with the parameter `documentFont`

**Structure.** `ViewScale.toViewFont(Font documentFont)`, beside `toViewPx`. `ScoreComponent.zoomedFont`
(`ScoreComponent.java:163`) takes the same name.

**Evidence.** The factor holds the dpi of the display as well as the zoom (`ViewScale.java:78`), so the
result differs from the argument at 100% zoom. The names `zoomedFont` and `baseFont` state neither unit.

### C10. A consumer at document scale uses `DocumentScale`, and no `ViewScale`

**Structure.** No member is added. `specs/184-pagination.md:256` says that a page is painted for print at
document scale: in document pixels, `DocumentScale.PIXELS_PER_INCH` to the inch, with no `ViewScale` in
the mapping to paper, and drops "(`ViewScale.NATURAL`)". It states that the score components take their
scale from their view, so the work of #184 must give them a way to paint at document scale. `:51` says
that `ViewScale.NATURAL` serves a consumer with no view that draws on the screen.
`guides/subsystems/zoom.md:28` gets the same limit: size anything drawn **on the screen** outside a live
view from `ViewScale.NATURAL`.

**Evidence.** The factor of `NATURAL` is the dpi of the main display over `PIXELS_PER_INCH`
(`ViewScale.java:81-84`), so a page painted with it has a size that depends on the display.
`ide_find_references` and a text search for `ViewScale.NATURAL` show only on-screen consumers
(`TitlePreview.java:59`, `SongSettingsTitleTab.java:220`, `SongSettingsAttributionTab.java:574-598`).

**Other structure.** A constant `ViewScale.DOCUMENT` with a factor of 1: it has no caller until #184, and
it is not a view's scale.

### C11. What stays: the factor of 1 with no display

**Structure.** `displayFactor()` (`ViewScale.java:81-84`) keeps its fallback.

**Evidence.** `GraphicUtils.physicalDpi()` is empty in a headless process, which tests are. There no
display exists to be life-size on, and a view pixel as a document pixel is the stated result
(`ViewScale.java:75`). It is the only guard of `ViewScale`.
