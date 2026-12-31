# Pagination and Printing

Read `ScorePages` first.

## Membership

- `Paginator`
- `ScorePages`
- `ScoreTextBlock`
- `TextBlockKind`
- `MeasuredText`
- `ContentFit`
- `PageModel`
- `PageFont`
- `PageStack`
- `ScorePagesLayout`
- `TextBlockComponent`
- `MeasuredTextRenderer`
- `PageNumberRenderer`
- `PagePainter`
- `PaperScale`
- `ScorePrintable`
- `PrintAction`
- `ShowHideAction`
- `PageNumbering`
- `PrintableAreaRenderer`
- `PrintingWindow`
- `PageStatus`
- `PageStatusTracker`
- `PageStatusBarPanel`

## Rules

- Measure a text block in `songscribe.layout`, in staff spaces, from its document font, and let an `OutputScale` take part only in drawing it.
- Ask `MainPanel.pages()` about the song and `MainPanel.shownPageStack()` about the screen.
- Take the placements and the blocks of both the screen and paper from a `ScorePages`.
- Break a text below the staves or a footnote text between two rows only when it is taller than a page, and draw all of its parts with one component.
- Draw no component for paper output.
- Keep all ink at least `PageModel.getPrintableMargin()` from each edge of the paper, because a printer cuts what is nearer. Give a text that cannot fit there `ContentFit.CUT`.
- Hide a text on the screen only through the visibility of its component, and keep its block in `ScorePages`, because a print has the text and its pages must be those on the screen.
- Treat an X or a Y in `MainPanel` as one of `PageStack`, and give `ScoreView` no horizontal border, because `ScorePagesLayout` adds the horizontal margin to each X.
