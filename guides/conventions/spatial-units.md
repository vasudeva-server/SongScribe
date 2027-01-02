# Spatial Units

Terms are in [Spatial Units concepts](../concepts/spatial-units.md). Zoom behavior is in
[Zoom](../subsystems/zoom.md).

## Rules

- Give every spatial value (field, parameter, local, method, constant) a unit suffix: `Ss`,
  `DocPx`, `ViewPx` or `Sp`.
- Never use a bare `Px` suffix, except on a method of `PixelDistance`, because it names a unit but
  not the regime, and the two pixel regimes differ by whatever the view is zoomed to.
- Give a value typed `DocPx` or `ViewPx` no suffix.
- Give counts, ratios and indices no suffix.
- Hold and compute spatial values in staff spaces.
- Convert to pixels only when producing a size or position for a Swing component or the print
  system, and when reading pixel input back from the toolkit (mouse points, font metrics).
- Measure text through `TextMeasurement`, never with an instrument of your own.
- Hold the size of a document font as a `FontSize`, take a font to measure with from
  `DocumentFont.resolve()`, and give a font to a Swing component only through a `ViewScale`,
  because the size of a resolved font is in document pixels.
- Never convert to pixels inside a renderer, because the paint transform is already applied and
  the conversion double-scales.
- State a layout element's content dimensions in staff spaces only, with no pixel accessor beside
  them:

  ```java
  public abstract double getContentWidthSs();
  ```

- Convert at the caller's boundary, where the caller chooses the rounding rule.
- Never store a pixel field that duplicates a staff-space field, because the two drift and
  nothing reports it.
- Never use the typed unit records (`Ss`, `DocPx`, `ViewPx`) inside the per-frame paint path, and
  unwrap a typed value from a measurement helper at once there, because the wrapper costs an
  allocation on every frame and buys no correctness.
- Compare a distance with a limit through `Ss.isAtLeast`, because the rounding of a sum or a
  conversion refuses a distance that meets the limit exactly.
- Pass an `Ss` on as it is. Never unwrap one to cross a call and wrap the `double` again on the
  other side, because a `double` in pixels compiles at the same place.
- Type a spatial field of the document model `Ss`, or `double` with the `Ss` suffix, unless it is
  one of the following, and never hold view pixels in it, because zoom is per-view state:
  - a discrete pitch-grid step is a `StaffPosition`;
  - a raw count of half-space steps that is not itself a position, such as a shift delta, takes the
    `Sp` suffix;
  - a whole-pixel offset the document persists as such is an `int` with the `DocPx` suffix.
