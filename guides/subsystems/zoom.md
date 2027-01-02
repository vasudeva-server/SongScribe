# Zoom

Read `ViewScale` first.

## Membership

- `ViewScale`
- `PixelDistance`
- `ZoomStop`
- `PinchZoom`
- `PinchGesture`
- `ZoomAnchor`
- `ZoomWillChangeNotification`
- `ZoomAction`
- `ZoomStopAction`
- `FitPageAction`
- `PageSpace`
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
- Put a size on a Swing component only through a `ViewScale`, because a document pixel is never a
  screen pixel.
- Size anything drawn on the screen outside a live view from `ViewScale.NATURAL`, never by a
  division of a zoomed measurement, because that loses information at the layout clamp.
- Draw output that is not on the screen with a `PaperScale`, convert for it with `DocumentScale`, and
  use no `ViewScale`, because a `ViewScale` depends on the main display.
- Convert a view-scaled measurement back to document space before clamping, never after.
- Find where a point of the score view is after a zoom only with `PageStack.placeIn`, because the gaps
  between the pages and the gutter around them do not grow with the zoom.
- Follow a zoom by observing `ScoreView.zoomPercent()`, and handle `ZoomWillChangeNotification`
  only for what must happen before the zoom, because one message for both needs handler
  priorities.
