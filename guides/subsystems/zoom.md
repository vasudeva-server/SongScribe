# Zoom

Read `ViewScale` first.

## Membership

- `ViewScale`
- `PixelDistance`
- `ZoomController`
- `ZoomDidChangeNotification`
- `ZoomAction`
- `ZoomLevelAction`
- `ZoomStatusBarPanel`

## Rules

- Keep the zoom factor out of layout, measurement and the document model, because a value that
  carries it inward is scaled twice by the time it is drawn.
- Apply the zoom factor only at the paint transform, and never multiply by it again inside that
  transform.
- Convert a mouse event once, where it enters, with `ViewScale.toSs` for anything that asks
  against layout geometry and `ViewScale.toDocPx` for a consumer that works in document pixels.
- Never route a staff-space destination through `DocPx`, because the zoom magnifies the
  intermediate rounding.
- The factor of `ViewScale` holds the zoom and the main display's physical dpi together, so that a
  score at 100% is life-size. A document pixel is never a screen pixel: put a size on a Swing
  component only through a `ViewScale`.
- Size anything drawn on the screen outside a live view from `ViewScale.NATURAL`, never by dividing a
  zoomed measurement by the factor, because that loses information at the layout clamp.
- Use `DocumentScale`, and no `ViewScale`, for output that is not on the screen, because the factor of
  every `ViewScale` holds the dpi of the main display.
- Convert a view-scaled measurement back to document space before clamping, never after.
