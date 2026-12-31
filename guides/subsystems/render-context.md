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

- Ask `LineHighlights` whether an item of a line is selected, playing, hovered, flagged or a grace note
  pending removal, and never read the selection, the playing note or the pending grace note from
  elsewhere in a renderer.
- Collect every fact that holds for a mark before you ask `LineHighlights.colorFor` for its color, and never
  return a color on the first fact, because a fact that outranks it is then lost.
- Define in `ScoreColors` each color that the ink of the score is drawn in, and name no other color in a
  renderer or a score component.
- Change `linesReached` of `LineHighlights.Playing` with each change to what a playing note highlights,
  because a line that it leaves out is not repainted.
