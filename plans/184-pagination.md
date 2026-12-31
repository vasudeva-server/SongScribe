# Pagination support (vasudeva-server/SongScribe#184)

The score shows as separate pages on screen, prints as separate pages, and carries page numbers and a copyright line on every page.

## Status Dashboard

| Phase | Description | Status | Sub-plan |
|-------|-------------|--------|----------|
| 1 | [Paginator](#-phase-1-paginator) | ✅ Complete | — |
| 2 | [Output scale](#-phase-2-output-scale) | ✅ Complete | — |
| 3 | [Line drawing without the score view](#-phase-3-line-drawing-without-the-score-view) | ✅ Complete | — |
| 4 | [Text blocks measured in layout](#-phase-4-text-blocks-measured-in-layout) | ✅ Complete | — |
| 5 | [Paged score on screen](#-phase-5-paged-score-on-screen) | ✅ Complete | — |
| 6 | [Page painter and printable](#-phase-6-page-painter-and-printable) | ✅ Complete | — |
| 7 | [Print command](#-phase-7-print-command) | ✅ Complete | — |
| 8 | [Page indicator](#-phase-8-page-indicator) | ✅ Complete | — |
| 9 | [Tests](#-phase-9-tests) | ✅ Complete | — |
| 10 | [Gate](#-phase-10-gate) | ✅ Complete | — |
| 11 | [Guides and specs](#-phase-11-guides-and-specs) | ✅ Complete | — |
| 12 | [Page footer and printable margin](#-phase-12-page-footer-and-printable-margin) | ⏳ Pending | — |
| 13 | [Footer tests](#-phase-13-footer-tests) | ⏳ Pending | — |
| 14 | [Footer gate](#-phase-14-footer-gate) | ⏳ Pending | — |
| 15 | [Manual verification](#-phase-15-manual-verification) | ⏳ Pending | — |

All Java paths below are under `src/main/java/songscribe/` unless a path says otherwise. `songscribe.layout` must not import `songscribe.ui`; `PackageDependencyTest` checks this.

These rules hold in every phase. Where the text of a completed phase differs from them or from the code, the rules and the code are right:

- **The printable margin is a minimum that nothing violates.** No ink on paper is nearer to any edge than `PageModel.getPrintableMargin()` (0.25 inch). What cannot fit inside it is never cut without a word: it is drawn in the overflow color, and Print is refused.
- **Every printed page has the copyright line**, also when the user prints only some of the pages, and also when `PrefsKey.SHOW_COPYRIGHT` hides it on the screen.
- The page number, on a page that shows one, stands below the copyright line. The lowest ink of a page, which is that of the page number or of the copyright line, is inside the printable margin.

## ✅ Phase 1: Paginator

**Status:** Complete  <br>
**Recommended model/effort:** Opus, medium — new algorithm and its contract

### Tasks
1. Write the full contract of a new `layout/Paginator` before its body. Read `.claude/rules/contracts.md` first. All heights and positions are `Ss`.
2. Input, as one record: the page content height; the header height (title, subtitle and the gap above the staff; page 1 only); the lines, as the `StaffSpacing` of the song (task 6), which gives one midline pitch for the whole song and each line's paint extent above and below its midline, for at least one line; the flow blocks that follow the lines, and the pinned blocks, each list in order from the top. A block is a record `Paginator.Block`: the space above it, and its rows from the top, each with its top and bottom below the top of the block and whether it is blank. "Staff line" below means a line of music, and "row" a line of text.
3. Result: the page count; for each staff line its page index and its top within that page's content area; and for each block its parts, in order, at least one. A part is a page index, a top within that page's content area, and the range of rows that stands there. A block that is not broken has one part with all of its rows.
4. Algorithm:
   - Greedy fill. The first staff line on a page starts at the top of the free area: its midline is its above-extent below that top. Each later staff line on the same page has its midline one pitch below the previous midline. A staff line is never split.
   - An item is a staff line or a block. An item fits when its bottom is at most the capacity of the page plus a named tolerance constant, because the bottom is a sum of doubles.
   - The space above a block separates it from what is above it, so it is dropped for the first item on a page.
   - The first item on a page is always placed there, so no page is blank. Any other item that does not fit moves whole to the next page. A staff line that is first on its page and does not fit overflows the bottom of the page.
   - On page 1 the first staff line counts as the first item: it is always directly below the header, so no page holds a header alone.
   - **A block breaks only when its rows are taller than the full content height of a page.** A reduced capacity in pass 2 makes no other block breakable. Such a block moves to the top of the next page as any other block does, and then breaks between two rows: each page takes the rows that fit, at least one, and the rest continues at the top of the next page. The next item follows below the last part. Blank rows at a break belong to no part, so a continued page never starts with an empty row. A header row stays in the first part and is not repeated; it always has rows below it, because the first part starts at the top of a page.
   - Pinned blocks stack in order, with the bottom of the last one at the bottom of the last page's content area.
   - Run exactly two passes over the header, the staff lines and the flow blocks. Pass 1 fills with the full capacity. Pass 2 reduces the capacity of pass 1's last page by the pinned total and fills again. If content moves to a further page, that page has the full capacity, is the last page and takes the pinned blocks. The last part of a broken block gives its last rows to that page in the same way. Never run a third pass.
   - If the pinned blocks do not fit below the content of the last page after pass 2, take the placement of pass 1 and put the pinned blocks on pages of their own after it. On these pages they fill from the top as flow blocks do: a block that does not fit moves whole, and footnotes taller than a page break between two rows. What is on the last of these pages stands at the bottom of it.
   - When broken footnotes are followed by another pinned block, the last page always holds at least one row of the footnotes above that block, so the copyright line never stands on a page without the end of the footnotes.
5. Put the two-pass diagram in a comment in `Paginator`: content that exactly fills page N, reservation pushes a block to N+1, and a third pass would push it back.
6. In `layout/StaffSpacing`, expose the midline pitch, the line count and each line's paint extents above and below its midline. The `Paginator` reads the lines from a `StaffSpacing` and from no other type, so the pitch is computed in one place and no second record repeats these values. Keep `lineTop`, `lineHeight` and `totalHeight`: `ui/component/score/StaffLinesLayout` still calls them.
7. In `layout/PageModel`, add the content height for a `PageModel.Size` (page height minus both vertical margins) as `Ss`, the paper width and height of a `Size` in inches, and a form of `getHorizontalMargin` that takes the `Size`. The existing form calls it with `getSize()`.

## ✅ Phase 2: Output scale

**Status:** Complete  <br>
**Recommended model/effort:** Sonnet, medium — a decided interface applied to known call sites

### Tasks
1. Add the interface `ui/OutputScale`: `double pxPerSs()`, `Font toOutputFont(Font documentFont)`, `double textPosition(Ss ss)`. `ui/renderer/LyricTextRenderer.render` performs the three conversions with `ViewScale` today; the interface gives it the types that those conversions need.
2. Make `ui/ViewScale` implement it. Rename `viewPxPerSs` to `pxPerSs` and `toViewFont` to `toOutputFont`, so that each conversion has one name. The rename tool also rewrites those names in this plan file, which git does not track: restore this task's sentence after it. `textPosition` rounds to the nearest whole pixel, as `ViewPx.positionPx` does.
3. Add `ui/PaperScale`, a stateless implementation at document scale: `pxPerSs` is `DocumentScale.PIXELS_PER_STAFF_SPACE`, the font is returned unchanged, and positions are not rounded. It reads no display dpi and no zoom.
4. Replace `ViewScale viewScale` in `ui/renderer/LineInvariants` with `OutputScale scale`, and update each reader found with `ide_find_references`.

## ✅ Phase 3: Line drawing without the score view

**Status:** Complete  <br>
**Recommended model/effort:** Opus, medium — moves two reads into the highlight priority

Paper output draws a line with no Swing component. This phase separates that drawing from `ScoreView` and `LineComponent`.

### Tasks
1. Move the drawing of a line out of `ui/component/score/LineRenderer` into a new `ui/renderer/LineContentRenderer` with `static void render(LineInvariants invariants, Graphics2D g2)`: every method that `LineRenderer.render` calls after `buildInvariants`. It reads no `LineComponent` and no `ScoreView`. `LineRenderer` keeps the selection band and `buildInvariants`, and calls it. Correct the Javadoc of both.
2. Add `PENDING_CANCEL` as the last constant of `ui/renderer/ColorPriority`, with `ScoreColors.PENDING_CANCEL_COLOR`, and collect that fact in `LineHighlights.elementHighlight` only, so that no mark attached to the grace note changes its color. The order of precedence stays as it is: every other fact outranks it. Delete the sentence "Does not include grace-cancel coloring" from the contract of `elementHighlight`. The element color in the line drawing is then `elementHighlight`, or `ScoreColors.ELEMENT_COLOR` when that is null.
3. A pending cancel and a pending connect are two outcomes of one held button (`GraceEntry.DragOutcome`), so they are one value. Add to `LineHighlights` a sealed type `PendingGrace` with the cases `Cancel` and `Connect`, each with its grace note, and one nullable builder field for it. Replace `GraceEntry.isPendingCancel` and `GraceEntry.pendingConnectNoteOn` with one query that answers the `PendingGrace` of a line, or null. The preview glissando is drawn from `Connect`.
4. Add `LintReport.EMPTY` (public) and `SelectionProvider.NONE`, and `LineHighlights.none(Line)`, which builds from them with no optional field set. Each default of the builder means that nothing is highlighted.
5. Add a static factory `MiddleLine.of(LayoutResult)` in `ui/renderer` that holds the rule now in `LineComponent.getMiddleLine` (the middle line is the layout's `paintAboveMidlineSs` below the top), with that method's comment. `LineComponent.getMiddleLine` calls it.

## ✅ Phase 4: Text blocks measured in layout

**Status:** Complete  <br>
**Recommended model/effort:** Opus, medium — changes text block measurement from view pixels to staff spaces and moves it across a package boundary

A text block (title, subtitle, lyrics below the staves, footnotes, copyright) is measured once, in `songscribe.layout`, in staff spaces, from its document font. Its wrap, its line count and its height are then the same at every zoom and on paper, so one measurement serves pagination, the screen and the printer. A renderer in `ui/renderer` draws the measured geometry at an `OutputScale`.

### Tasks
1. Add `layout/MeasuredText`: an immutable value that holds lines, each with its text, its document font (sized in document pixels), and the `Ss` X and baseline of its drawing origin from the top left of the text. It answers `lines()`, `Ss width()`, `Ss height()` and whether lines were left out. For a text that breaks across pages it also answers the top and bottom of each line and whether the line is blank, and `part(first, end)`: a `MeasuredText` of those lines with the top of the first one at 0 and every X unchanged. Text with no visible text has no lines and size zero. It is a type of its own beside `layout/TextBlock`, because `TextBlock` holds fonts sized in staff spaces, which are drawn inside the staff-space transform, and this text is drawn at whole pixels outside it. Say so in its Javadoc.
   - Measure with `font/TextMeasurement` on the document font and convert with `DocumentScale.pxToSs`. Take ascent, descent and leading from the font's `LineMetrics`, as `TextMeasurement.fontAscentSs` does, and never from `FontMetrics`: its whole document pixels are a coarse unit at a high zoom. Add the missing query to `TextMeasurement`.
   - `MeasuredText.of(String text, Font font)` sets one line for each line of the text, left-aligned, as `TextLines` does.
   - `MeasuredText.headed(MeasuredText header, Ss gap, MeasuredText body)` puts the body below the header with one left edge, as `HeadedTextLines` does. The rows of the result are those of both.
   - `MeasuredText.wrapped(...)` takes one record: the text, the document font, the wrap width, the most lines, and the rule for the first baseline. It holds the wrap, the ink-to-ink line distance, the centering by ink and the extra room for deep descenders that `ui/component/score/TitleText` has. The rule for the first baseline is a sealed type with two cases: the ink of the first line starts at the top; or a gap in `Ss`, then the greater of the font's ascent and the first line's ink.
2. Move `BalancedWrap` to `songscribe.layout`, and its test `src/test/java/songscribe/ui/component/score/BalancedWrapTest.java` to `src/test/java/songscribe/layout/`. `wrap` takes a `Function<String, Ss>` and an `Ss` maximum, and compares unrounded widths. Change its two unit clauses to match. Two splits are equally balanced when their costs differ by at most a named tolerance; state that in the clause about equal splits. Rewrite `BalancedWrapTest` to the changed contract.
3. Add `layout/ScoreTextBlock`: a `MeasuredText`, the `Ss` space above it, and its centering, an enum with two values: the whole width of the text centers in the line, or at most two thirds of the line does (the rule of `FootnotesComponent.centeredWidthViewPx`). The centering enum answers `Ss left(Ss lineWidth, Ss textWidth)`, and it is the only place that computes the X of a text block. `ScoreTextBlock` also gives itself as a `Paginator.Block`.
4. Add the enum `layout/TextBlockKind` with `UNDER_LYRICS`, `BANGLA`, `TRANSLATION`, `FOOTNOTES` and `COPYRIGHT`, in their order down the score. Each constant takes in its constructor where it goes, an enum `FLOW` (after the lines) or `PINNED_TO_LAST_PAGE`: the first three flow and the other two are pinned. The lyrics, the Bangla lyrics and the translation are three blocks and never one stack, because a page can break between them. Each constant has `@Nullable ScoreTextBlock block(Song song)`, null when the song has no text for it. Move the builders of `LyricBlocksComponent` and `FootnotesComponent` into the constants, with the margins of today: none above the lyrics, 2.0 staff spaces above the Bangla lyrics and above the translation, 5.0 above the footnotes. The translation is there when `Song.hasTranslation()`. It is `MeasuredText.headed` of the header (`Strings.TRANSLATION_HEADER_UNOFFICIAL` or `TRANSLATION_HEADER_OFFICIAL`, chosen by `song.getMetadata().attribution().unofficialTranslation()`, in the bold form of the lyrics font) and of `Song.getTranslatedLyrics()` in the lyrics font, with a gap of a quarter of the lyrics font size (a named constant, as `HEADER_GAP_FONT_SIZE_DIVISOR` in `ui/component/score/HeadedTextLines`), converted with `DocumentScale.pxToSs`. Delete `LyricsKind`, whose two constants these replace.
5. Add the enum `font/PageFont` with `PAGE_NUMBER` and `COPYRIGHT`, both SourceSans3 medium (`font/SourceSans3Font.PS_MEDIUM`, a face that resolves by its PostScript name). Their sizes are real points on paper, 12 for the page number and 8 for the copyright line, each one named constant in `PageFont` and used nowhere else, so that a size changes in one line. A size of a `DocumentFont` is in document pixels, which are smaller than points, so these are not `DocumentFont`s: each constant answers the resolved `Font` at its exact, fractional size in document pixels. Add `POINTS_PER_INCH` and `pointsToDocPx(double points)` to `dom/DocumentScale` for that conversion. Do not add these fonts to `FontKey`: `io/musicxml/HeaderBuilder.buildMiscellaneous` writes every `FontKey` value into the file, and these two fonts are not stored in a document.
6. `TextBlockKind.COPYRIGHT` builds the copyright block: font `PageFont.COPYRIGHT`, centered on the line width, the space above it a named constant of 2.0 staff spaces. Read `guides/conventions/strings.md` first. New key `song.copyright.notice`: `© Sri Chinmoy Songs. All rights reserved under CC BY-NC-ND 4.0`.
7. `TitleKind` stays in `ui/component/score`, because it names a dialog section and reads `FlatLafKey.SCORE_SUBTITLE_GAP`. Replace `firstBaselineViewPx` with a method that builds the `ScoreTextBlock` of the kind from a text, a document font and a wrap width: it gives `MeasuredText.wrapped` the line budget and the first-baseline rule, with the gap of the subtitle as an `Ss`. The block has no space above it and centers its whole width.
8. Add `ui/renderer/MeasuredTextRenderer.render(MeasuredText text, Graphics2D g2, Point2D.Double topLeft, OutputScale scale)`. `topLeft` is in output pixels and `g2` has no staff-space transform. For each line it sets `scale.toOutputFont(font)` and draws at the unrounded X and at `scale.textPosition` of the baseline below `topLeft`. It never adds up a line height in pixels, because a rounded pixel height times the line count departs from the measured height. The color is `ScoreColors.getOverflowColor()` when lines were left out, and otherwise `ScoreColors.ELEMENT_COLOR`.
9. Extract from `LineOverlayComponent.placementAt` the rectangle that holds ink given in fractional view pixels: rounded outward, one view pixel wider on each side, with the position of the ink's origin within it. Make it a record `PaddedBounds` in `ui/component/score`, with `INK_PAD_VIEW_PX` and its comment. The overlays, the text block components of the score and `TitlePreview` use it. Without the pad, a baseline that rounds up by half a pixel puts the top row of a title's ink outside its component.
10. In `ui/component/score/TitlePreview`, put the document font into `Content`, beside the text and the wrap width, and give the first `Content` to the constructor. The preview holds the measured block and measures again only in `setContent`. Its preferred size is that of the `PaddedBounds` at `ViewScale.NATURAL`, and zero for text with no visible text. In `ui/dialog/SongSettingsTitleTab`, compute the font in the binding of each `Content` (`DocumentFont.resolve` of the font row), and delete the two bindings through `Widgets.font`.
11. Delete `TitleText`, `TextBlockContent`, `TextLines`, `HeadedTextLines` and `TextBlockStack`. Delete `InkBounds.extraAbove` and `extraBelow`, with their cases in `src/test/java/songscribe/font/InkBoundsTest.java`, when `ide_find_references` shows no other caller. `TextBlockComponent`, `TitleComponent`, `LyricBlocksComponent` and `FootnotesComponent` in `ui/component/score` still use the deleted types: leave them as they are, not compiling. The work on the paged screen layout rewrites or deletes them.

## ✅ Phase 5: Paged score on screen

**Status:** Complete  <br>
**Recommended model/effort:** Opus, medium — layout ownership, overlay geometry and hit testing change together

Keep one component tree: `ScorePanel` → `ScoreView` → `MainPanel`, with the overlays as children of `ScoreView`. There are no page components, no reparenting and no repagination triggers: the layout manager paginates on each validation.

Two questions stay apart. `MainPanel.pages()` answers for the song as it is now: the preferred size, the next layout and printing read it. `MainPanel.shownPageStack()` answers for what is on the screen: painting, hit testing, the overlays and the page indicator read it. Between an edit and the validation the two differ, and the components still have the bounds of the shown one.

### Tasks
1. Add `layout/ScorePages`: an immutable value built from one record of inputs: the line `LayoutResult`s, the `LyricFontMetrics` that they were laid out with, the measured text (the `ScoreTextBlock` of the title and of the subtitle, and one for each `TextBlockKind` that the song has text for), the line width and the `PageModel.Size`. It measures no text and reads no preference and no scale. It divides the blocks by iterating `TextBlockKind.values()`, runs the `Paginator`, and answers:
   - the page count, the `Size` and the `LyricFontMetrics`, so that whatever draws or prints these pages takes both from here;
   - the placements of the title, the subtitle, each line and each `TextBlockKind`: the page, the left, top, width and height in `Ss` within the content area, and the content, which is a sealed type with two cases, a line's `LayoutResult` or a `MeasuredText`. Text that the song does not have has no placement. A block that breaks has one placement for each part, in page order, with the `MeasuredText.part` that stands there; anything else has one.
   - `ContentFit contentFit()`: a new enum `layout/ContentFit` with `FITS` and `CUT`. It is `CUT` when a line overflows the staff width (`LayoutResult.overflowsStaffWidth`) or when lines were left out of the title or the subtitle. The text below the staves and the footnotes never make it `CUT`, because they break across pages.
   The blocks that flow share one left edge: the centering takes the width of the widest of them, also when they stand on different pages. A block that breaks keeps that left edge on every page.
   The header height is the two title blocks and the space above the staff, a named constant of 1.5 staff spaces here.
2. Make each `LineComponent` a direct child of `MainPanel`. Move the line list, `rebuildLineComponents`, the invalidation methods, `findLineComponent`, `setPlayingNote` and `layOutLines` (which threads `LyricLayoutBuilder.EnteringMark` across lines in order) out of `StaffPanel` into a new non-component class `LineComponents` in `ui/component/score`, which takes the `MainPanel` as the container that it adds the line components to and removes them from. `MainPanel` holds one and delegates to it. Delete `StaffPanel`, `StaffLinesLayout` and the `ScoreMarginStrut` class.
3. Make `TextBlockComponent` concrete: it holds the placed parts that the layout last gave it, each a `MeasuredText` and its position in the component, and draws each with `MeasuredTextRenderer` at the view's `ViewScale`. One component draws all the parts of a block that breaks, so the number of components never depends on the layout. It builds and measures nothing. `TitleComponent` extends it and adds only `openEditor`. Delete `FootnotesComponent` and `LyricBlocksComponent`; there is no `CopyrightComponent`. `MainPanel` creates one component for each `TitleKind` and each `TextBlockKind`. `ComponentNames` gets a name for each `TextBlockKind`, in the form of `ComponentNames.title`, in place of `LYRIC_BLOCKS`. Delete `ScoreComponent.toViewFont` and `ScoreComponent.getMaximumSize`.
4. Keep the lines above the text components in the Z order of `MainPanel`, also after `rebuildLineComponents`, because the pad of a text component can reach a pixel or two into a line, and the line must take the mouse there. `MainPanel.isOptimizedDrawingEnabled` answers false, because its children overlap.
5. `MainPanel` holds the measured text of the song. `titlesDidChange`, `lyricsDidChange`, `footnotesDidChange`, `fontsDidChange` and `songDidChange` each measure the blocks that they name again, from the song as it is then, and revalidate. Nothing else measures them, so an edit of a note, a drag step and a zoom measure no text. `ScoreViewRefresh.invalidateMetadataViews` is an exhaustive `switch` over the mutations, so a new kind of change cannot be left out.
6. Add `PageStack` in `ui/component/score`: the one place that knows where the pages are on the screen. It is an immutable value built from a page count, a `PageModel.Size` and a `ViewScale`, and all its answers are whole view pixels in the coordinates of `ScoreView`:
   - the size of one page, and the size of the whole stack (`pages × page height + (pages − 1) × gap`);
   - the rectangle of page `i`;
   - the Y of a staff-space position within the content area of page `i` (the top of the page, plus the top margin, plus the position, rounded to nearest);
   - the page whose rectangle holds a point, none in a gap;
   - the page nearest to a Y, which is always a page: a Y in a gap gives the page above it, a Y above the stack the first page and a Y below it the last page;
   - a rectangle cut to page `i`, which is empty when they do not meet.

   It rounds the page height and the gap to whole pixels once, and derives every page top from those two integers, so no two answers can differ by a rounding. The gap between pages is a named `DocPx` constant of 16 in this class, so zoom scales the whole stack uniformly. No other class multiplies a page index by a page height.
7. Give `MainPanel` a paginating `LayoutManager2`, `ScorePagesLayout` in `ui/component/score`. The left border of `ScoreView` puts `MainPanel` at the horizontal margin, with no top inset: a Y of the `PageStack` is a Y in `MainPanel`, and an X in `MainPanel` is the X in `ScoreView` less `MainPanel.getX()`. A child's X is measured from the left edge of the content area. `layoutContainer` takes `pages()`, builds the `PageStack` at the view's current `ViewScale`, gives every child its bounds, and stores that `PageStack` as the shown one. Before the first layout the shown one has one page, so `shownPageStack()` is never null.
   - A line's bounds are its paint extents. Keep the `StaffLinesLayout` rule that the bounds of two lines never overlap, its reason, and its rounding (positions to nearest, sizes up).
   - A text component's bounds are the union of the `PaddedBounds` of its placements. For a block that breaks they reach over the gaps between its parts, and cover no other item: nothing stands between the top of its first part and the bottom of its last. `ScoreView.contains` keeps the gaps out of the mouse's reach.
   - Cut the bounds of each placement to its page with the `PageStack`, before the union. A pad then never paints in a gap, and a staff line taller than a page never covers the next page or takes its clicks.
   - A child with no placement gets empty bounds, so removed text leaves no hit area.
8. `MainPanel.pages()` calls `LineComponents.layOutLines()` on each ask, and answers the `ScorePages` that it holds when every input is the same: each `LayoutResult` and each `ScoreTextBlock` the same instance, and an equal `PageModel.getSize()`. Otherwise it builds and holds a new one. Do not tie the held value to `invalidateLayout`: a Swing container that is already invalid gets no further `invalidateLayout` call, so a value built between two edits would stay. State this in a comment at the comparison. A committed `LayoutResult` is replaced and never mutated, so identity is sound. Nothing else constructs a `ScorePages`.
9. In `ScoreView`: `getPreferredSize` is the size of the `PageStack` of `MainPanel.pages()` at the current scale. `relayoutPage` sets only horizontal margins as border, and invalidates `MainPanel` as well as itself, because a change of `PrefsKey.PAGE_SIZE` can move lines without a change of the panel's own size. `paintComponent` paints the rectangle of each shown page and leaves the gaps unpainted (the component is not opaque). `contains` is false where the shown `PageStack` has no page, so a click in a gap acts as a click on the surround. Update the class Javadoc, and the Javadoc of `invalidateTree`, which names `StaffPanel`.
10. Add `ui/renderer/PageNumberRenderer` with one static method that takes the page index, the page as a `Rectangle2D` in output pixels and an `OutputScale`. It draws the page number with `PageFont.PAGE_NUMBER`, centered horizontally on the page and vertically in the bottom margin, and nothing for the first page. `ScoreView.paintComponent` calls it for each page.
11. `ScorePanel.getPreferredScrollableViewportSize` returns the size of one page of the `PageStack` of `MainPanel.pages()` at the current scale, not of the stack, and without the padding of `ScorePanel`. `ScoreView` gives that size.
12. In `LineOverlayComponent.placementAt`, cut the bounds to the shown page that holds the top of the target line's component. Hide the overlay when nothing is left. The origin within the component stays derived from the final bounds.
13. `ScoreView.validateTree` also makes the open `LyricEditor` follow its line, beside `followTargetLine`. Nothing calls `LyricEditor.recomputeBounds` when a line moves. As `LineOverlayComponent.followTargetLine` does, it changes the bounds only when the line's position or the scale changed, and does nothing when the line component is no longer in the view.
14. Remove `StaffSpacing.lineTop`, `lineHeight` and `totalHeight`, with their contract clauses. In `src/test/java/songscribe/layout/StaffSpacingTest.java`, rewrite the two tests of the pitch to read the pitch and the extents, and delete only `testLinesSpanTheirPaintExtentsFromTheTopOfTheFirstToTheBottomOfTheLast`. Rewrite `testTheBoundsOfTwoLinesNeverOverlapAtAnyZoomStop` in `src/test/java/songscribe/e2e/ZoomTest.java` to take the tops and heights from the line placements of `MainPanel.pages()`; it is the only test of the no-overlap rule.
15. Update `src/test/java/songscribe/e2e/ScoreDriver.java` (`textBlock` walks the children of `MainPanel`) for the new tree. `lyricBlocks` answers the component of `TextBlockKind.UNDER_LYRICS`; its caller, `SongSettingsDialogTest.testALyricsFontReachesTheTextBelowTheStavesOnOkAndLeavesItOnOneUndo`, checks the lyrics font. In `src/test/java/songscribe/rendering/SongRenderer.java`, paint the `ScoreView` in place of its main panel, as one image of the whole stack. The view of a one-page song has the same size before and after this work, so the two sides of `scripts/compare-rendering.sh` stay comparable, and the class still compiles against the base commit.

## ✅ Phase 6: Page painter and printable

**Status:** Complete  <br>
**Recommended model/effort:** Opus, medium — the paper path, which no component draws

### Tasks
1. Add `ui/renderer/PagePainter.paint(Graphics2D g2, ScorePages pages, int pageIndex, Point2D.Double contentOrigin)`. `g2` is in document pixels from the corner of the paper. It clips to the page, draws the page number with `PageNumberRenderer`, translates to `contentOrigin`, and draws, at `PaperScale`, each placement of that page: a line with `LineContentRenderer`, a text block with `MeasuredTextRenderer`. It paints no component, and builds and measures no block.
2. Lines use `LineHighlights.none(line)`, the committed layout (never a preview displacement), `MiddleLine.of` that layout, the `LyricFontMetrics` of the `ScorePages`, and a null edited lyric. Apply `RenderingQuality`, and scale `g2` by `PaperScale.pxPerSs` once for each line.
3. Check each color that the paper path uses. None may depend on the look and feel theme. The overflow color and the lint color cannot reach paper, because the Print command refuses to print a song that shows either.
4. Add `ui/ScorePrintable`, over a `ScorePages`, which implements `Pageable` and `Printable`. It takes the points in an inch from `DocumentScale.POINTS_PER_INCH`.
   - `getNumberOfPages` is the page count. `getPageFormat` has a `Paper` of the `Size` of the `ScorePages` in points, with an imageable area equal to the whole paper. `getPrintable` is the object itself.
   - `print` answers `NO_SUCH_PAGE` for an index at or past the page count. Otherwise it scales by the points in an inch over `DocumentScale.PIXELS_PER_INCH`, and calls `PagePainter` with the content origin that the paper margins of `PageModel` give for that `Size`.
   - It has no access to `ScoreView`, and it never calls `PageModel.getSize()`.
5. Give `ScoreView` a `pages()` method that returns `MainPanel.pages()`. Printing takes its pages from there and builds none.

## ✅ Phase 7: Print command

**Status:** Complete  <br>
**Recommended model/effort:** Sonnet, medium — wiring with a new refusal

### Tasks
1. Printing is refused while `ScorePages.contentFit()` is `CUT`. The refusal belongs to `ui/Output`, behind `ScoreView.confirmOutput`, so that the promise of `confirmOutput` stays true for a print (false when the output must not be made, and the user was already told why) and `PrintAction` holds no check of its own. `Output.confirm` takes the `ContentFit` as well as the `LintReport`, and asks about both in that order: a song with lint findings shows only the lint alert. Each constant states in its constructor whether cut content blocks it: it blocks `PRINT` and not `SAVE`. There is no second public question. `ScoreView.confirmOutput` passes `pages().contentFit()`, read after `finishPendingEntry`, which can change the song. Update the Javadoc of `Output` and of `confirmOutput` to state both refusals.
2. Read `guides/conventions/strings.md` and `guides/conventions/option-dialogs.md`. Add the alert text `alert.print.content.does.not.fit`: `This song cannot be printed until all of it fits. What does not fit is drawn in red.`, with the title `alert.title.print`.
3. In `ui/action/PrintAction`, replace the "not implemented" message: after `confirmOutput` returns true, make a `ScorePrintable` of `ScoreView.pages()` and a `PrinterJob`, set the job name to the song title (`getScoreView().getDocument().displayName()` when the title is empty), call `setPageable`, show `printDialog()`, and call `print()` through the window of task 4 when the user accepts. A cancel of the print dialog shows no window. `PrintAction` builds no paper.
4. Add `ui/dialog/PrintingWindow`: a small application-modal `JDialog`, centered on the main window, that shows the text `Printing…` (new key `dialog.print.progress`) while a job runs. One static method takes the owner and the job, which can throw a `PrinterException`, and returns or throws when the window has closed.
   - The window always shows, and the user cannot close it: it has no button, and its close box and Escape do nothing. It closes by itself when the job has ended and it has been on screen for at least the time of one named constant, 2 seconds, also when the job fails. Wait for the rest of that time with a Swing `Timer`, never with a sleep, which would leave the window unpainted.
   - Start the job from the window's own event loop, after the window is painted, and keep it on the event thread, because the renderers and `TextMeasurement` belong to it. On macOS, `print()` on the event thread runs a secondary event loop, and draws each page between the events of that loop, from the live song: an edit between two pages would print a song that differs from its layout. The modal window is what stops an edit and a command until the last page is drawn. State this in its Javadoc.
   - It is not a `BaseDialog`: it has no input, no result and no controller.
5. A `PrinterException` shows an error alert, after the window has closed, with the title `alert.title.print` and a new key `alert.print.failed`: `The song could not be printed.` Log the exception.
6. Delete the key `alert.print.not.implemented` and the class Javadoc sentence that says printing is not implemented.

## ✅ Phase 8: Page indicator

**Status:** Complete  <br>
**Recommended model/effort:** Sonnet, medium — follows the zoom panel pattern

### Tasks
1. Read `guides/conventions/bindings.md`. Add a record `PageStatus` in `ui/component`: the index of the current page and the page count, with one method that gives the page number of an index. Expose it on `ScoreView` as an observable view, as `zoomPercent` is exposed. The current page is the page nearest to the center of the viewport, as `MainPanel.shownPageStack()` answers it.
2. A layout and a scroll of the viewport only request a notification. One coalesced `SwingUtilities.invokeLater` reads the status, compares it with the last one, and notifies when it differs. Never notify from inside a validation: the button's `revalidate` would be lost when the status bar is in the same validation, and a zoom restores the scroll position only after it validates.
3. Extract the menu button of `ui/component/ZoomStatusBarPanel` into a class of its own in `ui/component`, `StatusBarMenuButton`: a `JButton` shown with `Toolbar.showAsToolbarButton`, whose text ends in the drop-down arrow (`DROP_DOWN_ARROW` moves there), with its `AttachedPopup.below` and the click that opens it. It offers a setter for the text without the arrow, and its popup menu. `ZoomStatusBarPanel` uses it for `percentButton` and `percentPopup`.
4. Add `ui/component/PageStatusBarPanel`: a `StatusBarMenuButton` bound to the page status with a `Bindings`, as `ZoomStatusBarPanel` binds `zoomPercent`. It shows `Page N of M`, also `Page 1 of 1`. Give the button a name in `ComponentNames`.
5. A click opens a popup menu of pages 1 to M. A choice scrolls the top of that page's `PageStack` rectangle to the top of the viewport.
6. In `ui/component/StatusBar`, put the panel in a center cell, horizontally centered between the note preview and the zoom controls.
7. Read `guides/conventions/strings.md` and add the indicator and menu item keys.

## ✅ Phase 9: Tests

**Status:** Complete  <br>
**Recommended model/effort:** Sonnet, medium — tests derived from a written contract and from UI promises

### Tasks
1. Read `guides/conventions/testing-common.md` and `testing-unit.md`. Before you write each test method, check whether it will sit beside a same-shape sibling; if so, both are rows of one table.
2. Add `src/test/java/songscribe/layout/PaginatorTest.java`, derived from the `Paginator` contract. Use one table of songs, and assert each invariant over every row: the items keep their order; no two items on a page overlap; every page has an item; only a staff line that is first on its page, or first below the header, passes the bottom of its page; the midlines on a page are one pitch apart; the last pinned block ends at the bottom of the last page; a block has more than one part only when it is taller than a page; the parts of a block hold every row that is not blank once and in order, on consecutive pages, and each part starts with a row that is not blank.
   - Include rows for: an exact fit; a staff line taller than a page; each flow block and the footnotes taller than a page, and taller than two; a break that falls on blank rows; a block that follows the last part of a broken one; three flow blocks that fit a page alone but not together; a block that fits a page but not the page less the pinned blocks, alone on the last page; a broken block whose last part leaves no room for the pinned blocks; pinned blocks that cannot share the last page; footnotes that fit a page but not with the copyright line; broken footnotes whose last part leaves no room for the copyright line; a header that leaves no room for the first line.
   - The input is a `StaffSpacing`, which only laid-out lines can build (see how `src/test/java/songscribe/layout/StaffSpacingTest.java` builds them), so an exact fit takes the page height from the measured extents.
   - Assert expected pages separately for the two-pass case (content that fills page N without the pinned blocks moves to N+1 and stays there), for the case that falls back to pass 1, and for the last page of broken footnotes, which holds at least one row of them above the copyright line.
3. Add `src/test/java/songscribe/ui/component/score/PageStackTest.java`, over every `PageModel.Size`, every `ZoomStop` and several page counts: the page rectangles do not overlap and are one gap apart; the last one ends at the height of the stack; a point in a page finds that page, and a point in a gap finds none; the nearest page to a Y above, in and below the stack.
4. Add `src/test/java/songscribe/ui/ScorePrintableTest.java`. It takes its `ScorePages` from `ScoreView.pages()`, with a `ScoreView` that is built and opens a fixture on the event thread as `src/test/java/songscribe/rendering/SongRenderer.java` does. It prints a song of two pages into the graphics of a `BufferedImage`, for each `PageModel.Size`: the `PageFormat` has the size of the paper; the ink of the staves is inside the margins; the bottom margin has ink on page 2, centered, and none on page 1; the last page has ink at the bottom of its content area and the page before it has none there; the page count as an index gives `NO_SUCH_PAGE`. A second song has lyrics below the staves that are taller than a page: every page that they reach has ink inside the margins and none outside, except for the page number.
5. Read `guides/conventions/testing-e2e.md`. Add `src/test/java/songscribe/e2e/PaginationTest.java`, written here, compiled with the rest of the work, and run only by the main session. Use `SongFixture.MANY_LINES` when it has exactly two pages at Letter size, and otherwise add a fixture.
   - A click on a note on page 2 selects it.
   - A click in the gap between two pages acts as a click on the surround: it does not clear the selection and inserts nothing.
   - The status bar reads `Page 1 of 2`, and a choice of page 2 in its menu scrolls there and changes the text.
   - A change of `PrefsKey.PAGE_SIZE` changes the size of the pages and places every line within its page.
   - The note preview near the bottom edge of a page does not paint in the gap.
   - An open lyric editor stays on its line when a change of the page size moves that line.
   - Print on a song with a line that does not fit, and on one with a title that does not fit, shows the refusal alert.
   - `PrintingWindow` with a job that ends at once shows its text, is still on screen just before 2 seconds, and then closes by itself; with a job that fails, it closes and passes the exception on. The native print dialog is out of the reach of a test, so the test gives the window a job of its own.

## ✅ Phase 10: Gate

**Status:** Complete  <br>
**Recommended model/effort:** Opus, medium — the first compile and run of a restructuring across layout and UI, where a fix can cross boundaries

### Tasks
1. Run `./scripts/compile.sh --test` until it reports SUCCESS.
2. Run `ide_optimize_imports` on each changed Java file.
3. Run `./scripts/test.sh unit`. It must pass.
4. Run `./scripts/compare-rendering.sh develop`, and explain each difference in a song of one page. The expected ones are the copyright line and shifts of text by a pixel or less from the measurement in staff spaces. A song of more pages has an image of another size.

## ✅ Phase 11: Guides and specs

**Status:** Complete  <br>
**Recommended model/effort:** Sonnet, medium — documents the built design

### Tasks
1. Read `guides/conventions/guides.md` and `~/.claude/guides/documents.md`. Add `guides/subsystems/pagination.md`: entry point, member types, and these rules: a text block is measured in layout, in staff spaces, from its document font, and an `OutputScale` takes part only in drawing; ask `MainPanel.pages()` about the song and `MainPanel.shownPageStack()` about the screen; screen and paper take placements and blocks from a `ScorePages`; a text below the staves or a footnote text breaks between two rows only when it is taller than a page, and one component draws all of its parts; paper output draws no component. The built design differs from Phase 5, tasks 7 and 9: `ScoreView` has no horizontal border, `MainPanel` covers the whole page stack, and `ScorePagesLayout` adds the horizontal margin to each X, so X and Y in `MainPanel` are those of `PageStack`.
2. Add its line to *Required Reading by Task* in `CLAUDE.md`.
3. Correct `guides/subsystems/score-view.md`, `guides/subsystems/line-layout.md` and `guides/subsystems/zoom.md` where they name a type or a member that this work removed or renamed, or the `ViewScale` in `LineInvariants`. Add `MeasuredText` and `ScoreTextBlock` to the membership list of `line-layout.md`, and replace `LyricBlocksComponent` in that of `guides/subsystems/lyrics.md` with `TextBlockKind`. Check `guides/subsystems/render-context.md` against the pending grace note of `LineHighlights`.
4. Delete `specs/184-pagination.md`.
5. In `specs/184b-page-setup.md`, replace each reference to the deleted spec, to `MainFrame.print` and to `paintPage` with the built types (`ScorePages`, `PagePainter`, `ScorePrintable`), and describe mirrored margins as a change of the content origin that `ScorePrintable` gives to `PagePainter`.

## ⏳ Phase 12: Page footer and printable margin

**Status:** Pending  <br>
**Recommended model/effort:** Opus, medium — changes the `Paginator` contract and moves the copyright line out of the text blocks

The copyright line belongs to the page and not to the song, so it is no text block and no Swing component. One component for the line on every page would cover the whole stack and take the clicks of the titles and the lyrics.

### Tasks
1. Add `layout/PageFooter`: an immutable value for one `PageModel.Size`, the same for every page of a song. It holds the copyright line as a `MeasuredText` (moved from `TextBlockKind.COPYRIGHT`) and answers, as `Ss`, the top of that line from the top of the page, and the content height: from the top margin to the space above the line. The space stays 2.0 staff spaces.
   - The bottom of the copyright line is at the bottom margin, or higher when the page number needs the room. Its distance from the bottom of the page is the greater of the bottom margin and the sum of the printable margin, the ink height of the tallest digit in `PageFont.PAGE_NUMBER`, and a gap of 0.1 inch (a named constant). The two then never touch, whatever sizes `PageFont` has.
   - Every page keeps this room, also a page that shows no number, so the copyright line is at one height on all pages.
2. Delete `TextBlockKind.COPYRIGHT`, its component in `MainPanel`, and `MainPanel.setCopyrightVisible`. Delete `PageModel.Size.contentHeight` when `ide_find_references` shows no other caller than the ones that take the height of `PageFooter`.
3. Put the `PageFooter` into `ScorePages.Input`, and give its content height to the `Paginator`. `MainPanel` holds the footer and builds a new one only when `PageModel.getSize()` differs from that of the held one, because `ScorePages.areOf` compares measured text by identity. `ScorePages` answers `footer()`. Every page has less room for content than the space between its vertical margins, whether the copyright line shows on the screen or not, so the pages on the screen are those on paper.
4. In `layout/Paginator`, the footnotes are now the only pinned block. Replace `Input.pinnedBlocks` with one `@Nullable Block pinnedBlock`, and `Pagination.pinnedBlocks` with its parts. Remove `followingSs`, `stackPinned` for more than one block, and the contract clauses about blocks after a broken pinned block. Read `.claude/rules/contracts.md` first. The two passes stay.
5. Add `ui/renderer/CopyrightRenderer` with `static void render(PageFooter footer, Rectangle2D page, Graphics2D g2, OutputScale scale)`. It centers the line on the page and draws it with `MeasuredTextRenderer`. `PageNumberRenderer` keeps its place: the bottom of its ink is at the printable margin.
   - `PagePainter` calls it for every page and reads no preference.
   - `ScoreView.paintComponent` calls it for each shown page while `PrefsKey.SHOW_COPYRIGHT` is true, and repaints on a change of that preference. `MainPanel` stores the footer of the shown pages together with the shown `PageStack`.
   - State in the Javadoc of `PrefsKey.SHOW_COPYRIGHT` that a print has the line on every page, because the user can print any one of them alone.
6. Close the cases that still pass the printable margin:
   - A staff line, or a text row that is alone in its part, that passes the bottom of the content height gives `ContentFit.CUT`. Give `ScorePages.Content.StaffLine` a `ContentFit`, as `Content.Text` has, set for this case and for `LayoutResult.overflowsStaffWidth`. `LineContentRenderer` takes the overflow color from it, on the screen as on paper. `ScorePages.contentFit()` then reads only the placements. The alert that `LineComponent` shows on its own stays for a line wider than the staff only.
   - `ScorePages.PrintableSpan` judges and moves a text by its ink, not by its advance width, because the ink of a letter can reach past either end. Add the left and the right of the ink to `MeasuredText`.
   - `PagePainter` clips everything that it draws to the printable area of the page.
7. Update `guides/subsystems/pagination.md`: replace the rule about hiding a text through its component with the two rules at the top of this plan, and add `PageFooter` and `CopyrightRenderer` to the membership list.

## ⏳ Phase 13: Footer tests

**Status:** Pending  <br>
**Recommended model/effort:** Sonnet, medium — tests derived from a written contract and from promises to the user

### Tasks
1. Read `guides/conventions/testing-common.md` and `testing-unit.md`.
2. In `src/test/java/songscribe/layout/PaginatorTest.java`, change the table to one pinned block, and remove the rows and the assertions about a block after the footnotes.
3. Add `src/test/java/songscribe/layout/PageFooterTest.java`, over every `PageModel.Size`: the copyright line ends at or above the bottom margin; the space between it and the ink of the tallest digit is at least the gap; the content height ends above the line by the space.
4. In `src/test/java/songscribe/ui/ScorePrintableTest.java`, over every `PageModel.Size`, for a song of one page, a song of two pages and the song with lyrics taller than a page:
   - every page has the ink of the copyright line at the place that `PageFooter` gives, with `PrefsKey.SHOW_COPYRIGHT` true and false. Assert it for each page that is printed alone, as a print of a subset does;
   - all the ink of every page is in the printable area, with `PrefsKey.ALWAYS_SHOW_PAGE_NUMBERS` true and false;
   - the ink of the page number is below that of the copyright line, and no content is below the content height.
   Store and restore each preference that a test changes.
5. In the same class, assert that a staff line that passes the bottom of the content height gives `ContentFit.CUT`.
6. In `src/test/java/songscribe/e2e/PaginationTest.java`, make the copyright row of `showHideCases` load `SongFixture.TWO_PAGES` and look for the ink at the place of the line on both pages. Delete `ScoreDriver.copyrightLine`. Add: a double-click on the title of a song of two pages opens the song settings while the copyright line shows.

## ⏳ Phase 14: Footer gate

**Status:** Pending  <br>
**Recommended model/effort:** Opus, medium — a failure can come from the changed `Paginator` contract or from the paint path

### Tasks
1. Run `./scripts/compile.sh --test` until it reports SUCCESS.
2. Run `ide_optimize_imports` on each changed Java file.
3. Run `./scripts/test.sh unit`. It must pass.
4. Run `./scripts/compare-rendering.sh develop`, and explain each difference in a song of one page. The expected ones are footnotes that stand higher, above the room of the copyright line, and shifts of text by the rounding of each row. A song whose last line no longer fits on its page has one more page.

## ⏳ Phase 15: Manual verification

**Status:** Pending  <br>
**Recommended model/effort:** Sonnet, medium — end-to-end runs with their failures, then a checklist for the user

The main session does this phase itself, because an end-to-end run cannot be done in a subagent.

### Tasks
1. Run the methods of `PaginationTest` with `./scripts/test.sh e2e`, and `ZoomTest.testTheBoundsOfTwoLinesNeverOverlapAtAnyZoomStop`. Then choose and run the affected e2e methods by the rules in `.claude/rules/development.md`: drag selection, preview placement, the pending cancel and connect of a grace note, lyric editor, zoom, line overlays, score scrolling, the lyrics font below the staves and the title previews of the song settings reach the changed code. Run also `LyricEditorTest.testPrintJudgesTheSongWithTheEditThatIsStillInTheEditor` and the methods of `PreferencesDialogTest` that call `scoreLeftMarginViewPx`, because Phase 10 changed them.
2. Ask the user to print a two-page song to PDF from the macOS print dialog, and to check two promises: the PDF has two pages of the chosen paper size, with the content at the same size and position on the paper as `ScorePrintableTest` checks in its image; and a second print, with only page 1 chosen in the dialog, has one page with the copyright line. The native print dialog and the macOS print system are outside the reach of unit, e2e and screen-capture tests.
3. Ask the user to judge the size of the page number and of the copyright line on that PDF, and change the two constants in `font/PageFont` to the sizes that they name. The sizes are a matter of taste, which no test can judge. After a change, run `PageFooterTest` and `ScorePrintableTest`.
4. Present each new string to the user for approval, as `guides/conventions/strings.md` requires: the copyright notice, the two print alerts, the text of the printing window, and the page indicator and its menu items.
