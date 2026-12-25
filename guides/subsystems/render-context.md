# Render Context

Read `LineInvariants` first. For what a renderer may measure or move, see [Line Layout](line-layout.md).

## Membership

- `LineInvariants`
- `ElementFrame`
- `LineHighlights`
- `ColorPriority`
- `ScoreColors`
- `SelectionProvider`

## Rules

- Ask `LineHighlights` whether an item of a line is selected, playing, hovered or flagged, and never read
  the selection or the playing note in a renderer.
- Define in `ScoreColors` each color that the ink of the score is drawn in, and name no other color in a
  renderer or a score component.
- Change `linesReached` of `LineHighlights.Playing` with each change to what a playing note highlights,
  because a line that it leaves out is not repainted.
