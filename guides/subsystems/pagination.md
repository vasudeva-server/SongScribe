# Pagination and Printing

Read `ScorePages` first.

## Membership

- `Paginator`
- `ScorePages`
- `ScoreTextBlock`
- `TextBlockKind`
- `MeasuredText`
- `ContentFit`
- `CopyrightFont`
- `PageStack`
- `ScorePagesLayout`
- `TextBlockComponent`
- `MeasuredTextRenderer`
- `PagePainter`
- `PaperScale`
- `ScorePrintable`
- `PrintAction`
- `ShowHideAction`
- `PageNumbering`
- `PrintingWindow`
- `PageStatus`
- `PageStatusTracker`
- `PageStatusBarPanel`
- `PaperSize`
- `PageSide`
- `MarginMirroring`
- `PageMargins`
- `MarginPosition`
- `MarginName`
- `MarginLimits`
- `PageSetupDraft`
- `PageSetup`
- `PageSetupChange`
- `PageGeometry`
- `PageFooter`
- `PageFooterRenderer`
- `PageOutlineRenderer`
- `MarginEntry`
- `MarginField`
- `DisplayLength`
- `PageSetupController`
- `PageSetupDialog`

## Rules

- Measure a text block in `songscribe.layout`, in staff spaces, from its document font, and let an `OutputScale` take part only in drawing it.
- Ask `MainPanel.pages()` about the song and `MainPanel.shownPageStack()` about the screen.
- Take the placements and the blocks of both the screen and paper from a `ScorePages`.
- Break a text below the staves or a footnote text between two rows only when it is taller than a page, and draw all of its parts with one component.
- Draw no component for paper output.
- Keep all ink at least `PageMargins.PRINTABLE_MARGIN` from each edge of the paper, because a printer cuts what is nearer. Give a text that cannot fit there `ContentFit.CUT`.
- Paint the copyright line and never make it a component, because a component would cover the whole page stack, and take the clicks of the titles and the lyrics.
- Give every page of a print the copyright line, and take the place of the footer row only from `PageFooter`.
- Take the printable area and the content area of a page only from `PageGeometry`, with the index of that page, because mirrored margins put the left edge of the content at a different place on facing pages, on the screen as on paper.
- Judge margins and make them legal only through `MarginLimits`.
- Treat an X or a Y in `MainPanel` as one of `PageStack`, and give `ScoreView` no horizontal border, because `ScorePagesLayout` adds the horizontal margin to each X.
