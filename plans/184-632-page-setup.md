# Page footer and page setup (#184, #632)

The work is in the worktree `/Users/aparajita/Developer/projects/SongScribe-worktrees/184`, on branch `184`. Do not work in the main checkout. The Serena `jet_brains_*` tools and `replace_in_files` are bound to the main checkout: read with them, but edit only with `Edit`, and give the `ide_*` tools `project_path` set to the worktree.

## Status Dashboard

| Phase | Description | Status | Sub-plan |
|-------|-------------|--------|----------|
| 1 | [Page setup in the document model](#-phase-1-page-setup-in-the-document-model) | ✅ Complete | — |
| 2 | [Page geometry, footer and pagination](#-phase-2-page-geometry-footer-and-pagination) | ✅ Complete | — |
| 3 | [MusicXML and the load](#-phase-3-musicxml-and-the-load) | ✅ Complete | — |
| 4 | [Drawing, screen and print](#-phase-4-drawing-screen-and-print) | ✅ Complete | — |
| 5 | [Page Setup dialog](#-phase-5-page-setup-dialog) | ✅ Complete | — |
| 6 | [Call sites and test support](#-phase-6-call-sites-and-test-support) | ✅ Complete | — |
| 7 | [Unit tests](#-phase-7-unit-tests) | ✅ Complete | — |
| 8 | [End-to-end tests](#-phase-8-end-to-end-tests) | ✅ Complete | — |
| 9 | [Gate](#-phase-9-gate) | ✅ Complete | — |
| 10 | [Guides](#-phase-10-guides) | ✅ Complete | — |
| 11 | [Verification](#-phase-11-verification) | ✅ Complete | — |

## The page, as every phase must build it

All lengths are from the edge of the paper. The domain unit is `Ss` (staff spaces); inches appear only in named constants and in the dialog.

- **Paper size.** Letter (8.5 by 11 inches) or A4 (210 by 297 mm), portrait. It is a property of each song and is saved in its file. `PrefsKey.PAGE_SIZE` is the paper of a new song and of a file that states no page setup. It never changes an open song.
- **Printable margin.** 0.25 inch on all four sides. No ink on paper is nearer to an edge. It is a constant of the app.
- **Footer row.** One row of text whose lowest ink is at the bottom printable margin. Both texts, the copyright line (`font/CopyrightFont`, 9 points) and the page number, have one baseline. The page number has the lyrics font of the song until it gets a font of its own. The height of the row is the greatest rise of the ink of either above the baseline plus the greatest depth of the ink of either below it.
  - Each page of a song of more than one page shows its number. The page of a song of one page shows it only while Always Show Page Number is on.
  - A page that shows no number: the copyright line is centered between the left and the right page margin.
  - A page that shows a number: the ink of the copyright line is at the inside page margin, and the ink of the number is at the outside page margin. With no mirrored margins, the inside margin is the left one.
  - Every page of a print has the copyright line, because the user can print any page alone. `PrefsKey.SHOW_COPYRIGHT` hides it on the screen only. The number has the same place while it is hidden.
- **Footer zone.** The printable margin, the footer row, and 0.25 inch of space above the row, for a page number in the built-in lyrics font. It has the same height on every page of every song: `PageFooter.marginLimits()` is static. A number in a larger font takes the space above the row.
- **Page margins.** Top, left and right are at least the printable margin. The bottom margin is at least the footer zone. The defaults are 0.5 inch for top, left and right, and 0.75 inch for bottom. The top margin is where the title starts. Left and right give the line width: paper width minus both. The content of a page ends at the bottom margin.
- **Mirrored margins.** The stored left margin is the inner one and the stored right margin is the outer one. A right-hand page has the inner margin at the left, and a left-hand page has it at the right, on the screen and in a print, also in a song of one page. Page 1 is a right-hand page unless the song says that the first page is a left-hand page.
- **What does not fit** is drawn in the overflow color and gets `ContentFit.CUT`, and Print is refused. A page setup that causes this is valid: the Page Setup dialog does not refuse it.
- **View menu.** Show/Hide Margins draws two outlines on each page: that of the printable area and that of the content area, in colors from `FlatLaf.properties`. Show/Hide Copyright shows the copyright line on the screen. Always Show Page Number numbers the page of a song of one page also. The two outlines are not filled, are hidden by default, and never print.
- **Editing marks.** A print has no mark of a line start: neither the stroke in the lyric row nor the icons above and below the bar.
- **Legal margins.** Each margin is at least its least value, the line width is at least 5 inches, and the height between the top margin and the bottom margin is at least 2 inches, which is the room of a title and one line of music with tempo, attribution and lyrics. Margins that give exactly a limit are legal. `dom/MarginLimits` is the one owner of these rules and of the way to make margins legal.
  - A margin below its least value becomes its least value.
  - When the line is then too short, the left and the right margin become smaller by the same amount, until the line is exactly 5 inches. When the height is too small, the top and the bottom margin do the same, until it is exactly 2 inches. No margin goes below its least value: when one of the two reaches it, the other gives the rest. Example: a left margin of 1.00 inch and a right margin of 2.50 inches leave 5 inches on Letter, and become 0.88 and 2.38 inches on A4, which is 0.23 inch narrower.
- **Margins on load.** Margins that a file states and that are not legal are made legal, and the change report has an entry for each change. The song is then modified until it is saved, as after every other change that a load reports. Margins that a file states incompletely or in contradiction become the default margins, with an entry in the change report and an alert after the song is open.
- **Older files** state a line width and no margins, and the line is centered on the paper. The margins that this gives are then made legal: a line that is too wide for the paper becomes the widest line that fits, and a line shorter than 5 inches becomes 5 inches. The change report has one entry for it. The margins of every open song are thus legal.
- **A change of the paper size in the Page Setup dialog** makes the margins that the fields show legal for the new paper at once, and the fields show the new values.
- **The text of a margin field** is a number and an optional unit: `in`, `"`, `cm` or `mm`, with at most one space before it. A number with no unit is in the unit of `PrefsKey.UNITS`. When the focus leaves the field, it shows the length in that unit, with at most two decimal places, and the margin keeps the exact length. The size of the paper does not change the unit.
- **A margin that the user types too small.** In the Page Setup dialog, OK stays available. When the user leaves the field or clicks OK, an alert names the margin and its least value, and the cursor stays in the field, as in the other number fields of the app. The least value is rounded up in the unit of the dialog, so that the shown number is accepted when it is typed. Cancel shows no alert.
- **A margin that leaves too short a line or too low a content** is refused in the same way, when the user leaves the field or clicks OK. The margin is judged with the last accepted margins of the other fields.
- **The line width label** is below a separator. It always shows a width, and changes only when the focus leaves a margin field with an accepted text, or when the user chooses another paper size.

This section is the current specification. Where the tasks of a completed phase differ from it, this section is correct.

## ✅ Phase 1: Page setup in the document model

**Status:** Complete  <br>
**Recommended model/effort:** Opus, medium — new value types whose constructors carry the invariants, and a change of what `Song` is built from

### Tasks
1. Read `.claude/rules/ide.md`, `.claude/rules/contracts.md`, `~/.claude/guides/design.md`, `guides/subsystems/undo.md` and `guides/conventions/null-handling.md`. Follow `ide.md` for all Java exploration and refactoring.
2. Add `dom/PaperSize`: an enum with `LETTER` (8.5 by 11.0 inches, stored value `letter`) and `A4` (210 by 297 mm, converted with `LengthUnit.MILLIMETERS_PER_INCH`, stored value `a4`). It implements `PrefsValue` and answers `Ss width()`, `Ss height()`, `double widthInches()` and `double heightInches()`. It replaces `layout/PageModel.Size`, which Phase 2 deletes. It is in `dom` because `PackageDependencyTest` forbids `dom` to import `layout`, and `Song` holds a paper size.
3. Add `dom/PageSide`: an enum `UNPAIRED`, `RIGHT_HAND`, `LEFT_HAND`. `UNPAIRED` is a page that is not one of a pair: every page on the screen, every page of a song with no mirrored margins, and the page of a song of one page.
4. Add `dom/MarginMirroring`: an enum `NONE`, `FIRST_PAGE_RIGHT`, `FIRST_PAGE_LEFT`, with `PageSide sideOf(int pageIndex, int pageCount)`. `NONE` and a page count of 1 give `UNPAIRED`. Otherwise an even index gives the side of the first page, and an odd index the other side. Page indexes count from 0.
5. Add `boolean isAtLeast(Ss other)` to `dom/Ss`: true when this distance is greater than `other`, equal to it, or less by no more than a named tolerance of 1e-6 staff spaces. State in its Javadoc that the tolerance absorbs the rounding of a sum or a conversion, so that a distance that meets a limit exactly is never refused. It is the only tolerant comparison of a distance with a limit. Make `Paginator.fits` and `ScorePages.PrintableSpan.fitOf` call it, and delete `FIT_TOLERANCE_SS` from both classes.
   Add `dom/PageMargins`: a record `(Ss top, Ss bottom, Ss left, Ss right)`, with the public constant `PRINTABLE_MARGIN` (an `Ss` made from 0.25 inch with `DocumentScale.inchesToSs`) and `PageMargins.DEFAULT` (0.5, 0.75, 0.5 and 0.5 inch, each from a named constant).
   - The constructor throws `IllegalArgumentException` for a margin that is not finite, and for nothing else. State in the Javadoc of the type that the margins can be ones that no page may have, even negative, because a file can state such margins: `MarginLimits` judges them.
   - `static PageMargins centering(PaperSize, LineWidth)`: the default top and bottom, and left and right each half of the paper width minus the line width, which can be below the least value or negative. Its contract promises that `widthLeftOn` is the given width within the rounding of a sum, not that the two are equal.
   - `Ss widthLeftOn(PaperSize)`: the paper width minus the sum of left and right. `Ss heightLeftOn(PaperSize)`: the paper height minus the sum of top and bottom. State in the Javadoc of each that the result is zero or negative when the margins leave nothing.
   - State in the Javadoc of the type that `left` is the inner margin and `right` the outer one when the margins are mirrored.
   Add `dom/MarginName`: an enum `TOP`, `BOTTOM`, `LEFT`, `RIGHT`, `INSIDE`, `OUTSIDE`. `INSIDE` and `OUTSIDE` are what the user calls the left and the right margin of mirrored margins.
   Add `dom/MarginLimits`: a record `(Ss leastBottom)`, the one owner of what makes margins legal. `leastBottom` comes from the footer, which `dom` cannot measure. Write its contract before its body. The 5 inches of the least line width and the 2 inches of the least content height are named constants here and nowhere else.
   - `Ss least(MarginName)`: `leastBottom` for `BOTTOM`, and `PageMargins.PRINTABLE_MARGIN` for each other name.
   - `static boolean leaveWideLine(PaperSize, PageMargins)` and `static boolean leaveTallContent(PaperSize, PageMargins)`. They are static because the two limits do not depend on the footer. Both use `Ss.isAtLeast`, and the Javadoc of each says that the exact limit is accepted.
   - `PageMargins legal(PaperSize, PageMargins)`: the margins made legal, by the rules of *Legal margins* in the section *The page, as every phase must build it*. Give it a full contract: every margin of the result is at least its least value; the result leaves a wide line and tall content; legal margins come back equal to themselves; and the left and right margin do not depend on the top and bottom margin, nor these on them. Both papers have room for this with every footer of less than 1 inch.
6. Add `dom/PageSetupDraft`: a record `(PaperSize paper, PageMargins margins, MarginMirroring mirroring)` that implements `Copyable<PageSetupDraft>` (`songscribe.util.Copyable`; it is immutable, so a copy is the same instance), with `static PageSetupDraft of(PageSetup)` and `PageSetup toPageSetup()`. It is a page setup that nothing has judged yet: what a file states, or what the controls of the Page Setup dialog say. State in its Javadoc that `toPageSetup` needs legal margins.
   Add `dom/PageSetup`: a record of the same three components.
   - The constructor throws `IllegalArgumentException` when a margin is not at least `PageMargins.PRINTABLE_MARGIN`, or when `MarginLimits.leaveWideLine` or `MarginLimits.leaveTallContent` is false for the margins. It cannot judge the bottom margin by the footer, which `dom` cannot measure: state in the Javadoc that the bottom margin of the page setup of a song is at least that of the `MarginLimits`, because every page setup of a song is a default, or went through `MarginLimits.legal` or the Page Setup dialog.
   - `static PageSetup ofFile(PageSetupDraft stated, MarginLimits, Consumer<RecordedChange> report)`, in the form of `SongTitle.ofFileText`: the page setup with the margins that `legal` gives, and one report for each reason: `ChangeReason.MarginTooSmall` for each margin that is below its least value (with `INSIDE` and `OUTSIDE` when the margins are mirrored), and `ChangeReason.General.MARGINS_LEAVE_SHORT_LINE` or `MARGINS_LEAVE_LOW_CONTENT` when the line or the height is still too small after that. It reports nothing for legal margins.
   - `Ss lineWidth()`: `margins.widthLeftOn(paper)`.
   - `Ss leftMargin(PageSide)` and `Ss rightMargin(PageSide)`. With `MarginMirroring.NONE`, they are the stored values for every side. With mirrored margins: `RIGHT_HAND` gives left = stored left and right = stored right; `LEFT_HAND` gives them exchanged; `UNPAIRED` gives the mean of the two for both.
   - `static PageSetup ofNewSong(PaperSize)`: `PageMargins.DEFAULT` and `MarginMirroring.NONE`.
   Add the changes that it reports, with no place in the song, in the form of the change of the song title:
   - `ChangeHeading.PAGE_MARGINS_CHANGED`, with `Strings.REPORT_PAGE_MARGINS_CHANGED`.
   - `ChangeReason.MarginTooSmall`: a record `(MarginName name)`, added to the `permits` list of `ChangeReason`, whose text is one string for each name.
   - In `ChangeReason.General`: `MARGINS_LEAVE_SHORT_LINE`, `MARGINS_LEAVE_LOW_CONTENT`, `LINE_TOO_SHORT`, `LINE_TOO_WIDE_FOR_PAGE` and `PAGE_MARGINS_UNUSABLE`.
   - `public static RecordedChange pageMarginsChanged(ChangeReason reason)` in `RecordedChange`, whose constructor is package-private: `io/musicxml/HeaderMapper` calls it.
   - These strings in `src/main/resources/songscribe/strings.properties`, by `guides/conventions/strings.md`. The user approves them in Phase 11.

     ```
     report.page.margins.changed = A page margin was changed
     report.reason.line.too.short = The lines in the file were too short, so they were made longer.
     report.reason.line.too.wide.for.page = The lines in the file were too wide for the page, so they were made shorter.
     report.reason.margin.too.small.bottom = The bottom margin in the file was too small, so it was made larger.
     report.reason.margin.too.small.inside = The inside margin in the file was too small, so it was made larger.
     report.reason.margin.too.small.left = The left margin in the file was too small, so it was made larger.
     report.reason.margin.too.small.outside = The outside margin in the file was too small, so it was made larger.
     report.reason.margin.too.small.right = The right margin in the file was too small, so it was made larger.
     report.reason.margin.too.small.top = The top margin in the file was too small, so it was made larger.
     report.reason.margins.leave.low.content = The top and bottom margins in the file left too little room for the music, so they were changed.
     report.reason.margins.leave.short.line = The left and right margins in the file left too little room for a line, so they were changed.
     report.reason.page.margins.unusable = The page margins in the file are incomplete or contradictory, so the default margins are used.
     ```
   - Write the Javadoc of the type and of each of these members by `.claude/rules/contracts.md`. `leftMargin` and `rightMargin` are a promise that callers rely on and the design cannot enforce: give them a full contract.
7. Add `message/mutation/PageSetupChange`: a record `(PageSetup oldValue, PageSetup newValue)` that implements `DocumentMutation`, in the form of `message/mutation/FontChange`. Add it to the `permits` list of `DocumentMutation`.
8. In `dom/Song`:
   - Hold a `PageSetup`. Add `getPageSetup()` and `setPageSetup(PageSetup)`, which records a `PageSetupChange` as `setFonts` records a `FontChange`.
   - `getLineWidthSs()` answers `pageSetup.lineWidth()`.
   - The public constructor becomes `Song(PageSetup, EditListener)`, and `newInLoad` takes the `PageSetup` beside the `StoredLayout`.
   - Remove `lineWidth` from `dom/StoredLayout`, and the parameter of `StoredLayout.ofNewSong`. Delete `Song.getLineWidth()` when `ide_find_references` shows no caller.
9. Add the `PageSetupChange` case to each switch over `Mutation` or `DocumentMutation`. None has a `default` arm, so find them with `ide_find_references` on `FontChange` in production code: `dom/MutationReplayer.replay` (call `song.setPageSetup(newValue)`), `undo/OpNames.changeName` (`OpName.of(Strings.ACTION_EDIT_OP_PAGE_SETUP)`; Phase 5 adds the string), and `ui/component/ScoreViewRefresh` (Phase 5 writes that case; add nothing there).
10. `dom/SongLoad.run` takes the `PageSetup` as its first parameter, before the `StoredLayout`, and passes both to `Song.newInLoad`. Delete `SongLoad.LoadedSong.lineWidth()`. `LineWidth` stays: `PageMargins.centering` and `io/musicxml/HeaderMapper` use it.
11. In `prefs/PrefsKey`, `PAGE_SIZE` becomes a `PrefsKey<PaperSize>` with the default `PaperSize.LETTER` and the same stored name and values. In `ui/dialog/PreferencesDialog`, the radio group switches over `PaperSize`.

## ✅ Phase 2: Page geometry, footer and pagination

**Status:** Complete  <br>
**Recommended model/effort:** Opus, medium — a change of the `Paginator` contract, and two new types that the screen and the paper both depend on

### Tasks
1. Read `.claude/rules/ide.md`, `.claude/rules/contracts.md`, `~/.claude/guides/design.md`, `guides/subsystems/pagination.md`, `guides/conventions/spatial-units.md` and the section *The page, as every phase must build it* at the top of this plan. Follow `ide.md` for all Java exploration and refactoring. Phase 1 added `dom/PaperSize`, `dom/PageSide`, `dom/MarginMirroring`, `dom/PageMargins`, `dom/MarginLimits` and `dom/PageSetup`.
2. Add the left and the right of the ink to `layout/MeasuredText`, as `Ss` from the left of the text, for the whole text and for one line. The ink of a letter can reach past either end of its advance width.
3. Give `font/InkBounds` `equals` and `hashCode` by its extent. Then add `layout/PageFooter`: a record of what it measured, with the equality of a record. It is made only from constants of the app (`Strings.SONG_COPYRIGHT_NOTICE` and the two `PageFont`s), so two footers are equal, and `ScorePages.areOf` compares a `PageGeometry` by value whoever built its footer. It holds no `MeasuredText`, which has only identity equality: its components are the text of the copyright line, the `InkBounds` of that text, and the `InkBounds` of the digits. Write its contract before its body.
   - `static PageFooter create()` measures the copyright line (`Strings.SONG_COPYRIGHT_NOTICE` in `PageFont.COPYRIGHT`) and one text of the digits 0 to 9 in `PageFont.PAGE_NUMBER`, with `TextMeasurement.inkBounds`.
   - `Ss rowHeight()`: the greater `aboveBaseline()` of the two ink bounds plus the greater `belowBaseline()` of the two. The digits serve only this height. Each method that places a number measures that number with `TextMeasurement.inkBounds`, because the ink of 10 does not follow from that of its digits.
   - `Ss zoneHeight()`: `PageMargins.PRINTABLE_MARGIN` plus `rowHeight()` plus a space of 0.25 inch, which is a named constant.
   - `MarginLimits marginLimits()`: `new MarginLimits(zoneHeight())`. The load and the Page Setup dialog take their limits only from here. `ui/component/score/MainPanel` holds one `PageFooter` from `create()` for the life of the panel, so that the text is measured once, and answers it as `pageFooter()`.
   - `Row placeNumberAlone(PaperSize, int pageNumber)`: the ink of the number is centered on the paper width, at the baseline that the other rows have. Only the screen asks for it, while the copyright line is hidden there.
   - `Row placeWithoutNumber(PaperSize)` and `Row placeWithNumber(PaperSize, PageSide, int pageNumber)`. A `Row` is a record `(List<Label> labels, Ss baseline)` of what to draw and where, in `Ss` from the top left of the paper. A page with nothing to draw has an empty list. A `Label` is a record `(String text, PageFont font, Ss originX)`, where `originX` is the X of the drawing origin of the text; its `PageFont` says whether it is the copyright line or the number.
   - The baseline is one for every row: the greater `belowBaseline()` of the two ink bounds ends at `PRINTABLE_MARGIN` above the bottom edge.
   - Without a number, the ink of the copyright line is centered on the paper width.
   - With a number, on `UNPAIRED` and `RIGHT_HAND`: the left ink of the copyright line is at `PRINTABLE_MARGIN` from the left edge, and the right ink of the number is at `PRINTABLE_MARGIN` from the right edge. On `LEFT_HAND`: the left ink of the number is at the left printable margin, and the right ink of the copyright line is at the right one.
   - The copyright line is no text block and no Swing component. One component for a text on every page would cover the whole page stack and take the clicks of the titles and the lyrics. State this in the Javadoc of the type.
4. Add `layout/PageGeometry`: a record `(PageSetup setup, PageFooter footer)`. Write its contract before its body. Its precondition is that the bottom margin of the setup is at least the zone height of the footer, which every page setup of a song meets.
   - `Ss contentTop()`: the top margin.
   - `Ss contentHeight()`: `margins.heightLeftOn(paper)` of the setup, which is at least 2 inches.
   - `Ss contentLeft(PageSide)`: `setup.leftMargin(side)`.
   - `Ss lineWidth()`, and `PaperSize paper()`.
   - `Ss reachPastContent()`: how far a text that is wider than the line can extend past each end of the content area. It is the smaller of `leftMargin(RIGHT_HAND)` and `rightMargin(RIGHT_HAND)`, minus `PRINTABLE_MARGIN`, for both ends when the margins are mirrored, so that the text fits on a page of either side. With `MarginMirroring.NONE`, each end has its own value: answer the two as one small record.
   - `Area printableArea()`: the paper made smaller by `PageMargins.PRINTABLE_MARGIN` on each side. `Area contentArea(PageSide)`: `contentLeft(side)`, `contentTop()`, `lineWidth()` and `contentHeight()`. `Area` is a nested record `(Ss left, Ss top, Ss width, Ss height)` from the top left of the paper. No other code computes either rectangle.
   - `PageSide printSideOf(int pageIndex, int pageCount)`: `setup.mirroring().sideOf(pageIndex, pageCount)`.
   - `PageFooter.Row footerRow(int pageIndex, int pageCount, PageNumbering)`: the row of the page in a print. It is `footer.placeWithNumber` with the side of `printSideOf` and the number of `PageNumbering.numberOf` when `PageNumbering.isShownOn` says so, and `footer.placeWithoutNumber` otherwise.
   - `PageFooter.Row numberAloneRow(int pageIndex, PageNumbering)`: `footer.placeNumberAlone` on a page that shows a number, and a row with no label on any other page.
5. Move what `layout/PageModel` still answers, then delete `PageModel`:
   - `getPageNumbering()` becomes `PageNumbering.fromPreference()`, and `pageNumber(int)` becomes `PageNumbering.numberOf(int pageIndex)`.
   - `getPrintableMargin()` becomes `PageMargins.PRINTABLE_MARGIN`. A caller that needs `DocPx` converts with `DocumentScale`.
   - `Size`, `getSize()`, `getVerticalMargin()`, `getHorizontalMargin`, `fitsEveryPageSize`, `Size.contentHeight()` and `Size.defaultLineWidth()` have no successor: `PaperSize`, `PageSetup` and `PageGeometry` answer what their callers need. Phases 4 to 6 change those callers.
6. In `layout/ScorePages`:
   - `Input` holds a `PageGeometry` in place of `Ss lineWidth` and `PageModel.Size pageSize`. `ScorePages` answers `geometry()`, `PageSide printSideOf(int pageIndex)` and `PageFooter.Row footerRowOn(int pageIndex)`, the last two from its geometry with its own page count and page numbering. Delete `pageSize()` and `lineWidth()`.
   - The content height that the `Paginator` gets is `geometry.contentHeight()`.
   - `PrintableSpan` takes its two sides from `geometry.reachPastContent()`, and judges and moves a text by its ink (task 2), not by its advance width.
   - `Paginator.LinePlacement` and `Paginator.Part` each get a `ContentFit fit`, which is `CUT` exactly when the item passes the bottom of the content area. `Paginator` alone judges this, with `fits`; `ScorePages` never compares a bottom. State it in the contract of `paginate`, in the invariant that says which items can pass the bottom.
   - Give `Content.StaffLine` a `ContentFit`, as `Content.Text` has. It is `CUT` when `LayoutResult.overflowsStaffWidth()` is true or the fit of its `LinePlacement` is `CUT`.
   - The fit of a `Content.Text` is also `CUT` when the fit of any part of its block is `CUT`.
   - `contentFit()` then reads only the placements. Add to the Javadoc of `ContentFit.CUT` that a staff line or a row of text passes the bottom of the content area.
7. Delete `TextBlockKind.COPYRIGHT`. The footnotes are then the only pinned block. In `layout/Paginator`, replace `Input.pinnedBlocks` with one `@Nullable Block pinnedBlock`, and `Pagination.pinnedBlocks` with its parts. Remove `followingSs`, the stacking of more than one pinned block, and the contract clauses about a block after a broken pinned block. The two passes stay. Its parts are an empty list when there is no pinned block. Rewrite the contract first.
8. Take the overflow color of a staff line from the `ContentFit` of its `Content.StaffLine`, on the screen as on paper:
   - `ui/renderer/LineInvariants` gets a component `ContentFit staffLineFit`, and `LineContentRenderer.staffLineColor` reads it in place of `overflowsStaffWidth()`.
   - `PagePainter` gives it the fit of the placement.
   - `ui/component/score/LineComponent` holds the fit, `FITS` at first, with a setter that repaints when the fit changes. `ScorePagesLayout.layOutLines` gives each component the fit of its placement where it sets the bounds, and `LineRenderer.buildInvariants` passes the held fit. Never ask `MainPanel.pages()` for it during a paint: that lays out the lines.
   - The alert that `LineComponent` shows on its own stays for a line wider than the staff only.

## ✅ Phase 3: MusicXML and the load

**Status:** Complete  <br>
**Recommended model/effort:** Opus, medium — a file format change with a legacy form, and margins that a load corrects and reports

### Tasks
1. Read `.claude/rules/ide.md`, `.claude/rules/contracts.md`, `guides/subsystems/musicxml.md`, `guides/subsystems/load.md`, `guides/subsystems/song-files.md`, `guides/subsystems/change-report.md`, `guides/conventions/option-dialogs.md`, `guides/conventions/strings.md` and the section *The page, as every phase must build it* at the top of this plan. Follow `ide.md` for all Java exploration and refactoring. Phase 1 added `dom/PageSetup` with `ofNewSong(PaperSize)` and `ofFile(PageSetupDraft, MarginLimits, Consumer<RecordedChange>)`, `dom/PageSetupDraft`, `dom/MarginLimits` with `legal(PaperSize, PageMargins)`, `PageMargins.DEFAULT`, `PageMargins.centering(PaperSize, LineWidth)`, and `ChangeHeading.PAGE_MARGINS_CHANGED` with its reasons and `RecordedChange.pageMarginsChanged(ChangeReason)`. It made `Song.newInLoad` take a `PageSetup`. Phase 2 added `PageFooter.marginLimits()` and `MainPanel.pageFooter()`.
2. In `io/musicxml/HeaderBuilder.buildDefaults`, write the page setup of the song:

   ```xml
   <page-layout>
     <page-height>…</page-height>   <!-- the paper height -->
     <page-width>…</page-width>     <!-- the paper width -->
     <page-margins type="both">
       <left-margin>…</left-margin> <right-margin>…</right-margin>
       <top-margin>…</top-margin> <bottom-margin>…</bottom-margin>
     </page-margins>
   </page-layout>
   ```

   - With mirrored margins, write two `<page-margins>` elements, `type="odd"` then `type="even"`, in place of the one. Each states the left and the right margin of its pages as `PageSetup.leftMargin` and `rightMargin` give them for the side of those pages: the odd pages have the side of the first page.
   - `MarginMirroring.FIRST_PAGE_LEFT` also writes `<miscellaneous-field name="verso-first">true</miscellaneous-field>`, in the way `writeMiscellaneousFields` writes the other fields. No other mirroring writes the field.
   - Write each value in tenths, not rounded, because a rounded margin moves on every open and save. Add `MusicXmlUnits.ssAsExactTenths(Ss)`: `BigDecimal.valueOf(ss.value())` multiplied by `TENTHS_PER_STAFF_SPACE` as a `BigDecimal`. Change `MusicXmlUnits.statedSs` to divide the stated `BigDecimal` by the same constant before it converts to `double`. A product or a quotient of doubles changes the last bit of some margins, and the reopened `PageSetup` is then not equal to the saved one. State in the contract of the two that a distance written by the first and read by the second is equal to itself. Delete the constant `PAGE_HEIGHT_TENTHS`.
   - The MusicXML 4.0 content model is `((page-height, page-width)?, page-margins*)`. Every written document must still be valid by the schema that `MusicXmlSchemaTest` checks.
3. In `io/musicxml/HeaderMapper`, read the page setup. `HeaderMapper.read` takes the `PaperSize` of a file that states no page setup, and the `MarginLimits`. Its caller `io/musicxml/SongMapper.map` and both overloads of `io/musicxml/MusicXmlReader.read` take both too and pass them on. Each change goes into the `changes` of the `ScoreHeader`, as the change of the song title does. `SongMapper` gives the `PageSetup` of the `ScoreHeader` to `SongLoad.run`, whose first parameter it is.
   - **With `<page-margins>`:** the paper is the `PaperSize` whose width and height the file states, within a named tolerance of 0.01 staff spaces; another size throws `DamagedDocumentException`. One element of `type="both"` gives `MarginMirroring.NONE`. An element of `type="odd"` gives mirrored margins: `FIRST_PAGE_LEFT` when the `verso-first` field is `true`, otherwise `FIRST_PAGE_RIGHT`; the stored left and right margin come from the odd element by the inverse of what the writer does. The draft of these values goes through `PageSetup.ofFile`. A margin that is too small, zero or negative is thus made legal and reported.
   - **Margins that are incomplete or contradictory** become `PageMargins.DEFAULT` with `MarginMirroring.NONE` on the paper that the file states, and one change with the reason `PAGE_MARGINS_UNUSABLE` is reported. These are such margins: any `<page-margins>` elements other than exactly one of `type="both"`, or exactly one of `type="odd"` with exactly one of `type="even"`; an `even` element that is not the `odd` one with its left and its right margin exchanged; one of the four margins that is absent; and a `verso-first` field whose text is not `true`, or one beside `type="both"`, because the field is a part of what the file states about its margins.
   - A margin that is not a number, or is out of the range of a `double`, is refused as in every other element: `MusicXmlParser` refuses the first before the mapper runs, and `MusicXmlUnits.statedSs` the second. Add no rule for either.
   - A `<page-layout>` with `<page-margins>` that lacks `<page-height>` or `<page-width>` throws `DamagedDocumentException` (`ProxyMusicAccess.require`, which names the element): without them the paper is not known, and every SongScribe writes them.
   - **Without `<page-margins>`:** `<page-width>` is the line width, as it is in every file before this change. The margins are `PageMargins.centering(paper, lineWidth)` on the given paper, with `MarginMirroring.NONE`, made legal with `MarginLimits.legal`. When a side margin was below its least value, report one change with the reason `LINE_TOO_WIDE_FOR_PAGE`; when `MarginLimits.leaveWideLine` was false, report one with `LINE_TOO_SHORT`. Report no reason that names a margin, because the file states none.
   - Update the Javadoc of `read`: its first sentence about the line width, what it promises about margins that it changes, and its `@throws` list.
   - `ScoreHeader` carries the `PageSetup`. `StoredLayout` no longer has a line width.
4. Both overloads of `io/LegacySongLoader.read` take a `PaperSize` in place of the `LineWidth`: a `.mssw` document states no width, so its page setup is `PageSetup.ofNewSong(paper)`, which goes to `SongLoad.run` with a `StoredLayout.ofNewSong()`.
5. `io/SongFileLoader.load` takes a `PaperSize` and a `MarginLimits` in place of the `LineWidth`. It gives the paper to both readers and the limits to `MusicXmlReader`. Update the `@param` clauses of its Javadoc.
6. In `ui/component/ScoreView.openFile`:
   - Pass `Prefs.get(PrefsKey.PAGE_SIZE)` and `mainPanel.pageFooter().marginLimits()` to `SongFileLoader.load`.
   - Remove the check of `PageModel.fitsEveryPageSize` from the `Success` case, and delete the string `error.line.width.too.large`: no file is refused for its line width. Remove the `@effects` sentence that names `PageModel#fitsEveryPageSize`.
   - After `setDocument`, when the report of the load has a change with the reason `ChangeReason.General.PAGE_MARGINS_UNUSABLE`, show a warning through `OptionDialogs.showWarningMessage`, as a deferred alert (task 7). The report is the only signal: add no result of the load for it. State the alert in an `@effects` clause of `openFile`. The change is in the report also, so that the song is modified until it is saved.
   - Add the strings `alert.page.margins.unusable = The page margins in this file are incomplete or contradictory, so the default margins are used.` and `alert.title.page.margins = Page Margins`.
7. `ui/component/score/LineComponent.warnLineOverflows` shows its alert with `SwingUtilities.invokeLater`, so it can open on top of another alert, which `ui/component/DeferredAlerts` promises never happens, and default margins can bring both alerts at one open. Give `ScoreView` the public method `showDeferredAlert(Runnable alert)`, which passes the alert to its `DeferredAlerts`, and call it from `warnLineOverflows`.

## ✅ Phase 4: Drawing, screen and print

**Status:** Complete  <br>
**Recommended model/effort:** Sonnet, medium — applies the placements that Phase 2 computes; each place of a mark is already decided

### Tasks
1. Read `.claude/rules/ide.md`, `.claude/rules/contracts.md`, `guides/subsystems/pagination.md`, `guides/subsystems/score-view.md`, `guides/subsystems/zoom.md` and the section *The page, as every phase must build it* at the top of this plan. Follow `ide.md` for all Java exploration and refactoring. Phase 2 added `layout/PageFooter` (`create()`, `Row`, `Label`) and `layout/PageGeometry` (`printableArea()`, `contentArea(PageSide)`, `printSideOf`, `footerRow`, `numberAloneRow`), put the geometry into `ScorePages.Input`, made `ScorePages.geometry()` replace `pageSize()` and `lineWidth()`, added `ScorePages.printSideOf(int)` and `footerRowOn(int)`, deleted `PageModel` and `TextBlockKind.COPYRIGHT`, and added `PageNumbering.fromPreference()` and `numberOf(int)`.
2. Replace `ui/renderer/PageNumberRenderer` with `ui/renderer/PageFooterRenderer`, which draws one `PageFooter.Row`: `static void render(PageFooter.Row row, Rectangle2D page, Graphics2D g2, OutputScale scale)`. It draws each `Label` of the row in one loop: the text of the label in the font of its `PageFont`, at its `originX` and the baseline of the row, in `ScoreColors.ELEMENT_COLOR`. It decides nothing about what a page shows.
3. In `ui/renderer/PagePainter.paint`: remove the content origin parameter, so that the signature is `paint(Graphics2D g2, ScorePages pages, int pageIndex)`. The origin of the content is the left and the top of `pages.geometry().contentArea(pages.printSideOf(pageIndex))`. Draw `pages.footerRowOn(pageIndex)` on every page, and read no preference for it. Keep the clip to the page rectangle and add no clip to the printable area: `ScorePages` promises that all ink is in the printable area or the song has `ContentFit.CUT`, and a clip there would hide a break of that promise from `ScorePrintableTest`.
4. In `ui/ScorePrintable`: the `PageFormat` has the size of `pages.geometry().paper()`. Delete `contentOrigin()`.
5. In `ui/component/score/MainPanel`:
   - Build the `PageGeometry` of `pages()` from `scoreView.getSong().getPageSetup()` and the footer that the panel holds (`pageFooter()`).
   - Delete the component of `TextBlockKind.COPYRIGHT` and `setCopyrightVisible`.
   - The first `PageStack`, and `pageStack()`, take the geometry of the song.
6. `ui/component/score/PageStack` takes a `PageGeometry` in place of `PageModel.Size`, and answers it as `geometry()`: the page size from its paper, and the top of the content from `contentTop()`. `ui/component/score/ScorePagesLayout.PanelSpace` takes `contentX` from `geometry.contentLeft(PageSide.UNPAIRED)`. The screen never uses another side for the music.
7. In `ui/component/ScoreView`:
   - Remove the binding of `PrefsKey.PAGE_SIZE` to `relayoutPage` and the binding of `PrefsKey.SHOW_COPYRIGHT` to `mainPanel::setCopyrightVisible`. Repaint on a change of `SHOW_COPYRIGHT`.
   - `paintComponent` draws the footer row of each shown page with `PageFooterRenderer`, from the geometry and the page count of the shown `PageStack` and `PageNumbering.fromPreference()`. While `PrefsKey.SHOW_COPYRIGHT` is true, it is `geometry.footerRow(pageIndex, pageCount, numbering)`, which is the row that a print of that page has. While it is false, it is `geometry.numberAloneRow(pageIndex, numbering)`. `ScoreView` computes no side and no place.
8. Replace `ui/renderer/PrintableAreaRenderer` with `ui/renderer/PageOutlineRenderer`, which draws the outline of one `PageGeometry.Area` of a page in one color, one pixel wide, outside the rectangle. `ScoreView.paintComponent` calls it for each shown page:
   - while `PrefsKey.SHOW_PRINTABLE_AREA` is true, for `geometry.printableArea()`, in `ScoreColors.PRINTABLE_AREA_COLOR`, whose value becomes `#900003`;
   - while `PrefsKey.SHOW_PAGE_MARGINS` is true, for `geometry.contentArea(PageSide.UNPAIRED)`, in `ScoreColors.PAGE_MARGINS_COLOR` (`#118EFF`).
9. Make the View menu match:
   - Add `PrefsKey.SHOW_PAGE_MARGINS`, stored as `showPageMargins`, default false, with the Javadoc that `SHOW_PRINTABLE_AREA` has. Read `guides/conventions/prefs.md` first.
   - Add `ScoreColors.PAGE_MARGINS_COLOR`.
   - In `strings.properties`, add `action.view.page.margins.hide = Hide Page Margins` and `action.view.page.margins.show = Show Page Margins`, and change `action.view.page.numbers.always` to `Always Show Page Number`. The texts of Show/Hide Printable Area and Show/Hide Copyright stay. Read `guides/conventions/strings.md` first.
   - In `ui/action/Actions` and `ui/menu/ViewMenu`, add a `ShowHideAction` for the page margins directly below that of the printable area. `ScoreView` repaints on a change of the preference.
10. A print has no mark of a line start. `ui/renderer/LineInvariants` states whether the editing marks of a line are drawn, as an enum and not a boolean. `PagePainter` builds its invariants with the marks hidden, and every screen path (`LineRenderer.buildInvariants`, and `ui/component/LyricEditor`, which calls `drawLineStartMark`) with them shown. `LyricTextRenderer.render` calls `drawLineStartMark`, which always draws, only when the marks are shown. `LyricLineBarIconRenderer.render` draws nothing when they are hidden. Read `guides/subsystems/lyric-layout.md` first.
11. State in the Javadoc of `PrefsKey.SHOW_COPYRIGHT` that a print has the line on every page, because the user can print any one of them alone.

## ✅ Phase 5: Page Setup dialog

**Status:** Complete  <br>
**Recommended model/effort:** Sonnet, medium — a dialog and its controller on the existing framework; every rule and string is given here

### Tasks
1. Read `.claude/rules/ide.md`, `.claude/rules/contracts.md`, `guides/conventions/dialogs.md`, `guides/conventions/bindings.md`, `guides/conventions/option-dialogs.md`, `guides/conventions/strings.md`, `guides/conventions/prefs.md` and `guides/conventions/flatlaf-props.md`. Follow `ide.md` for all Java exploration and refactoring. Phase 1 added `dom/PageSetup`, `dom/PageMargins`, `dom/MarginMirroring`, `dom/PaperSize`, `Song.getPageSetup()`, `Song.setPageSetup`, `Ss.isAtLeast(Ss)`, `PageMargins.widthLeftOn(PaperSize)`, `dom/MarginName`, `dom/PageSetupDraft` (`of(PageSetup)`, `toPageSetup()`), and `dom/MarginLimits` with `least(MarginName)`, `leaveWideLine`, `leaveTallContent` and `legal`, each of the last three from a `PaperSize` and a `PageMargins`. `PageMargins` holds every finite margin; the constructor of `PageSetup` refuses margins that leave no line or less than 2 inches of height. Phase 2 added `PageFooter.marginLimits()` and `MainPanel.pageFooter()`.
2. Add these strings to `src/main/resources/songscribe/strings.properties`, each in alphabetical position in its group. Change no wording: the user approves the strings in Phase 11.

   ```
   action.edit.op.page.setup = Page Setup
   action.file.page.setup = Page Setup…
   alert.page.setup.content.too.short = The top and bottom margins must leave at least {0,number,0.00} {1} between them.
   alert.page.setup.line.too.short = The left and right margins must leave a line of at least {0,number,0.00} {1}.
   alert.page.setup.margin.bottom = The bottom margin must be at least {0,number,0.00} {1}.
   alert.page.setup.margin.inside = The inside margin must be at least {0,number,0.00} {1}.
   alert.page.setup.margin.left = The left margin must be at least {0,number,0.00} {1}.
   alert.page.setup.margin.outside = The outside margin must be at least {0,number,0.00} {1}.
   alert.page.setup.margin.right = The right margin must be at least {0,number,0.00} {1}.
   alert.page.setup.margin.top = The top margin must be at least {0,number,0.00} {1}.
   alert.title.page.setup = Page Setup
   dialog.page.setup.bottom = Bottom:
   dialog.page.setup.first.page.left = First page is a left-hand page
   dialog.page.setup.facing.pages = Facing pages
   dialog.page.setup.inside = Inside:
   dialog.page.setup.left = Left:
   dialog.page.setup.line.width = Line width: {0,number,0.00} {1}
   dialog.page.setup.margins = Margins
   dialog.page.setup.outside = Outside:
   dialog.page.setup.paper.size = Paper Size
   dialog.page.setup.right = Right:
   dialog.page.setup.title = Page Setup
   dialog.page.setup.top = Top:
   dialog.page.setup.unit.centimeters = centimeters
   dialog.page.setup.unit.inches = inches
   ```

   Change `label.prefs.section.page.size` to `Page Size for New Songs`. The names of the paper sizes are the existing `label.prefs.page.size.letter` and `label.prefs.page.size.a4`. Each `{0}` is a number in the unit of `PrefsKey.UNITS`, and each `{1}` is the name of that unit. `label.prefs.units.inches` and `label.prefs.units.centimeters` stay for Preferences: they start with a capital and do not fit inside a sentence.
3. Add `ui/dialog/DisplayLength`: a record `(LengthUnit unit)` with `static DisplayLength ofPreference()` (the unit of `PrefsKey.UNITS`). It is the one place that converts between an `Ss` and what the user reads and types: `double inUnit(Ss)` (not rounded), `double limitInUnit(Ss)`, `String format(Ss)` (the text of a margin field: two decimal places in either unit, with a period), `String unitName()`, and `@Nullable Ss parse(String)`.
   - `parse` accepts the digits 0 to 9, at least one, with at most one separator, a period or a comma. It answers `null` for all other text, and for a number that is not finite as a `double`. State in its contract that the result is finite.
   - `limitInUnit` gives the number to show for a least value: the smallest number with two decimal places whose length `isAtLeast` the given one. Do not round up the converted number itself, because the rounding of a conversion would turn 0.25 into 0.26. State in its contract that the shown number, when it is typed, meets the limit.
   - The margin fields and the line width label go through it, and the `{0}` of every alert is a `limitInUnit`; neither the dialog nor the controller calls `LengthUnit` or `DocumentScale` for a length.
4. Add `ui/dialog/PageSetupController`, which extends `SingleValueController<PageSetupDraft>`. Its constructor takes the `Song`. The value is a draft, because the margins that the user types can leave no line and no height, which a `PageSetup` cannot hold, and `StandardDialog.gather` must answer for every state of the controls.
   - `read()` answers `PageSetupDraft.of(song.getPageSetup())`.
   - When `MarginLimits.leaveWideLine(values.paper(), values.margins())` is false, `validate(values)` answers a `ValidationFailure` with `Strings.ALERT_TITLE_PAGE_SETUP` and `Strings.ALERT_PAGE_SETUP_LINE_TOO_SHORT`, also when the margins leave no line at all. Otherwise, when `MarginLimits.leaveTallContent` is false, it answers one with `Strings.ALERT_PAGE_SETUP_CONTENT_TOO_SHORT`. It refuses nothing else: a setup that makes a line of music too full is valid.
   - `commit(values)` is `AfterCommit.from(song.edit(OpName.of(Strings.ACTION_EDIT_OP_PAGE_SETUP), () -> song.setPageSetup(values.toPageSetup())))`, in the form of `SongSettingsController.commit`.
   - Write the contract of `validate` and of `commit`, as `SongSettingsController` has them. That of `validate` states that margins which break both limits get the refusal of the line, and that margins at exactly a limit are accepted.
5. Let the check of the number fields serve a rule that is not a range of integers. All of this is in `ui/component`:
   - Add the public interface `EntryRule`: `boolean acceptsInput(String text)`, and the title key and the `LocalizedMessage` of the alert that tells the user why a text is refused.
   - `NumericRange` implements it, with `Strings.ALERT_TITLE_NUMBER_OUT_OF_RANGE` and `Strings.ALERT_NUMBER_OUT_OF_RANGE`, which `NumericRangeVerifier` names now.
   - Rename `NumericRangeVerifier` to `EntryVerifier`. It takes a `Supplier<? extends EntryRule>` and shows the alert of the rule. `NumericTextField` and `NumericSpinner` act as before.
   - Add `DecimalTextField`, which extends `BaseTextField` and takes a `Supplier<? extends EntryRule>`. It installs an `EntryVerifier` and a new `DecimalFilter`, a sibling of `DigitsFilter` that extends `EditFilter`: an edit goes in only when the whole text after it is digits 0 to 9 with at most one period or comma, and is refused with a beep otherwise. A text that is no number thus cannot be typed, as in the other number fields. An empty text, or a separator alone, is refused by the rule, with the same alert as a value that is too small.
6. Add the margin fields, in `ui/dialog`:
   - `MarginEntry`: a record `(MarginName name, Ss least, Ss populated, DisplayLength display)` that implements `EntryRule`. One switch over `MarginName` gives the key of the label (`dialog.page.setup.…`), and one gives that of the alert (`alert.page.setup.margin.…`). `String shownText()` is `display.format(populated)`. `@Nullable Ss marginOf(String text)` is `populated` when the text equals `shownText()`, because the shown text is rounded; otherwise it is `display.parse(text)` when that `isAtLeast(least)`, and `null` when it is not or when the text is no length. `acceptsInput` is true exactly when `marginOf` is not `null`. Its alert has the title `Strings.ALERT_TITLE_PAGE_SETUP`, and `display.limitInUnit(least)` and `display.unitName()` as its arguments. Its precondition is that `populated` is at least `least`, which every margin of a song and every margin from `MarginLimits.legal` is. Write the contract of `marginOf`: a text that the user did not change gives the populated length itself and not the rounded one, so that a margin at its least value is accepted although its text can be rounded below it, and an OK on an untouched dialog writes nothing.
   - `MarginField`: owns a `DecimalTextField`, the label of the name, the label of the unit, and the current `MarginEntry`, which it gives to the text field through the supplier. It starts with an entry whose `populated` is the least margin. It answers two things:
     - `@Nullable Ss typedMargin()`, which is `marginOf` of its text, as a value that a binding can follow. Only the line width label reads it.
     - `Ss margin()`, which is never `null`: `typedMargin()`, or the committed margin while the rule refuses the text. The committed margin is that of the last population, or of the last accepted text with which the focus left the field. A refused text is thus no value, as in `NumericSpinner`, whose `committedValue()` keeps the last accepted number. State this in the Javadoc, and also why it is needed: the verifier does not stop every way to change another control. An accessibility client, such as VoiceOver, clicks a radio button through `AbstractButton.doClick`, which asks for no focus.
7. Add `ui/dialog/PageSetupDialog`, which extends `StandardDialog` and populates and gathers a `PageSetupDraft`, with the value types of the `DialogOps` that `PageSetupController.ops()` answers. Its constructor takes `MainFrame`, the `DialogOps`, and the `MarginLimits`, which are constant for the life of the app.
   - A section `dialog.page.setup.paper.size` with one radio button for each `PaperSize`, through `Controls.radioGroup`, as `PreferencesDialog` has for the page size.
   - When the user chooses another paper, the dialog gives `margin()` of the four fields to `limits.legal` with the new paper, and populates each field whose margin changed with the new one. A field that holds a refused text and whose margin did not change keeps the text, and its alert shows when the user leaves it or clicks OK. The population of the dialog when it opens is no such choice and changes no margin. A choice of the earlier paper again starts from the margins that the fields then show, and does not bring back earlier ones.
   - A section `dialog.page.setup.margins` with four `MarginField`s, each with the least value that `limits.least` gives for its name.
   - The dialog states no `requireValid`, so OK is always available. `StandardDialog` already runs the verifier of the focused field before OK gathers, and exempts Cancel from it. The alert of a margin thus always comes before the alert of the line or of the height, and never together with it.
   - A checkbox `dialog.page.setup.facing.pages`. While it is selected, the names of the left and the right field are `MarginName.INSIDE` and `MarginName.OUTSIDE`, in the labels and in the alerts. It is what the user sees of mirrored margins.
   - A checkbox `dialog.page.setup.first.page.left`, enabled only while the first checkbox is selected. The two checkboxes give the `MarginMirroring`.
   - A read-only label `dialog.page.setup.line.width` that follows the paper size and the two side fields while the user types, from `PageMargins.widthLeftOn`. It shows nothing while `typedMargin()` of one of those fields is `null`, or while the margins leave no line.
   - Give each control a component name as a public `String` constant, in lower-case words joined by hyphens.
8. In `ui/action/Actions`, add `pageSetupAction`: a `DialogOpenAction` that constructs a `PageSetupController` from the song, and opens the dialog with `controller.ops()` and the limits. The limits are `frame.getScoreView().getMainPanel().pageFooter().marginLimits()`. Its text is `Strings.ACTION_FILE_PAGE_SETUP`, its key is Shift-Command-P, and it is unavailable during playback, as the action of the song settings is. Put it in `ui/menu/FileMenu` directly above `actions.printAction`.
9. In `ui/component/ScoreViewRefresh`, handle `PageSetupChange`. After one, every line is laid out again, and the titles and the text blocks are measured again, because each is centered or wrapped in the line width. A `FontChange` needs the same, so both take one route:
   - Rename `MainPanel.fontsDidChange()` to `allTextsDidChange()`, and the local `changesFonts` in `songDidChange` to `changesEveryLine`, true for a `FontChange` or a `PageSetupChange`. Correct the comment above the chain, which names fonts, and the class Javadoc of `MainPanel`.
   - For a `PageSetupChange`, also call `score.repaint()` at once. `ScoreView` itself paints the outlines and the footer, and `repaintDebounce` alone would leave them at the old place for 300 ms after the music moves.
   - Add `PageSetupChange` to the arm of `invalidateMetadataViews` that does nothing.
10. `ui/component/SongDocument.blank` builds its song from `PageSetup.ofNewSong(Prefs.get(PrefsKey.PAGE_SIZE))`, and the private constructor of `SongDocument` takes that `PageSetup` in place of the `LineWidth`.
11. Correct the Javadoc of `util/LengthUnit`, which says that nothing reads the choice of the user yet.

## ✅ Phase 6: Call sites and test support

**Status:** Complete  <br>
**Recommended model/effort:** Sonnet, low — applies signatures that Phases 1 to 5 decided, at the call sites that still use the old ones

### Tasks
1. Read `.claude/rules/ide.md` and follow it for all Java exploration and refactoring. Do not compile: Phase 9 does.
2. Find each remaining use of a removed member with `ide_find_references` or, for a deleted type, `ide_search_text`, in production and test code: `PageModel`, `PageModel.Size`, `StoredLayout.lineWidth`, `StoredLayout.ofNewSong(LineWidth)`, `Song(LineWidth, EditListener)`, `SongFileLoader.load(File, LineWidth, …)`, `LegacySongLoader.read(…, LineWidth, …)`, `ScorePages.pageSize()`, `ScorePages.lineWidth()`, `ScorePages.Input` with a line width and a page size, `PageNumberRenderer`, `TextBlockKind.COPYRIGHT`, `MainPanel.setCopyrightVisible`, `MainPanel.fontsDidChange`, `Paginator.Input.pinnedBlocks`, `Pagination.pinnedBlocks`, `SongLoad.run`, `Song.newInLoad`, `SongLoad.LoadedSong.lineWidth()`, `Song.getLineWidth()`, `MusicXmlReader.read`, `PagePainter.paint` and the constructor of `PageStack`.
3. Change each to the new form:
   - `PageModel.Size.X` becomes `PaperSize.X`. `PageModel.pageNumber(i)` becomes `PageNumbering.numberOf(i)` (in `ui/component/PageStatus`), `PageModel.getPageNumbering()` becomes `PageNumbering.fromPreference()`, and `PageModel.getPrintableMargin()` becomes `PageMargins.PRINTABLE_MARGIN`, converted with `DocumentScale` where `DocPx` is needed.
   - A test that constructs a `PageStack` gives it `new PageGeometry(PageSetup.ofNewSong(paper), PageFooter.create())`.
   - `dom/SongFactory` holds a scoped `PageSetup` beside its scoped `StoredLayout`, and answers it as `testPageSetup()`, in the form of `testLayout()`. Outside a scope it is the page setup of `TEST_LINE_WIDTH`. `atLineWidth` replaces the scoped `PageSetup`, and `atLineRest` and `atLayout` the scoped `StoredLayout`.
   - A test that calls `Song.newInLoad` or `SongLoad.run` (`dom/SongFactory`, `dom/LineTest`, `dom/SongLoadTest`, `dom/SpanAttachmentRuleTest`) gives `SongFactory.testPageSetup()` with its `StoredLayout`. A test that constructs a `StoredLayout` (`HeaderRoundTripTest`, `MusicXmlPositionStandardTest`, `MusicXmlSchemaTest`, `layout/MovedMarkHeightTest`) drops the line width from it, and states a width that it needs with `atLineWidth`.
   - `Fixtures.load` gives `SongFileLoader.load` the paper `Prefs.get(PrefsKey.PAGE_SIZE)`. `io/musicxml/MusicXmlRoundTripSupport`, `io/XmlFixtures` and `io/LegacyLyricsImporterTest` give their readers `PaperSize.LETTER`. Each caller that also needs `MarginLimits` gives `PageFooter.create().marginLimits()`.
   - A test or a factory that builds a song from a `LineWidth` (`dom/SongFactory`, `dom/EditRelay.blankSong` and their callers, in `src/test/java`) builds it from a new method of `dom/SongFactory`, `static PageSetup pageSetupOf(LineWidth)`: `new PageSetup(PaperSize.LETTER, PageMargins.centering(PaperSize.LETTER, lineWidth), MarginMirroring.NONE)`. Keep the `LineWidth` parameters of the test factories.
   - `SongFactory.atLineWidth` takes widths that no page setup can have: the layout tests make a line of a few notes too full with widths from 0.02 to 200 staff spaces, and the least line width is about 72.6 staff spaces. Keep these widths, and do not weaken `PageSetup` for them. For a width that a page setup on Letter can have, the factory uses `pageSetupOf`. For any other, it uses `mock(PageSetup.class, withSettings().stubOnly())` whose `lineWidth()` answers the width, as `UnitTest.minimalSongMock` stubs the width of its song. Mockito 5 mocks a record with its default mock maker. Stub the `PageSetup` and not the song, because these tests need a real song. Use no spy: the other members of the mock answer `null`, so a test that paginates or saves such a song fails at once, and does not get margins that contradict its line. State in the Javadoc of `atLineWidth` that such a song is only for tests of the layout of a line, or of an edit that a full line refuses: its page setup has only a line width, so it is not for a test that saves, loads or paginates it. The tests that use such widths, directly or through `layout/LineLayouts`, are `EditFitGateTest`, `HorizontalSpacingCalculatorTest`, `KeyEditFitCalculatorTest`, `KeySignatureClearanceTest`, `LineCrossingLimitsTest`, `LyricFitCalculatorTest`, `PreviewPlacementTest`, `TieLayoutTest`, `ui/action/LineStartActionTest`, `ui/dialog/KeyChangeDialogControllerTest` and `ui/MusicEditOperationsTest`, and every other caller of `LineLayouts.narrowestSongToFit`, `fittedLines` and `atOverfullWidth`. None of their widths or expected values changes.
   - In `src/test/resources/fixtures/hairpins.musicxml`, change `<page-width>` from `321.00` to `900.00`. It is the only fixture with a line shorter than 5 inches, and a load would make its line longer, add an entry to the Messages panel and mark the song as modified. `ChangeReportTest` and `ScoreMarkSelectionTest` use it and keep their expected values.
   - A test that sets `PrefsKey.PAGE_SIZE` to choose the paper of a song that it then opens from a fixture keeps doing so: every fixture states only a line width, so its paper is that of the preference.
   - A test that changes `PrefsKey.PAGE_SIZE` to change the paper of a song that is already open calls `song.edit` with `song.setPageSetup` in place of that.
4. Leave these uses, which later phases rewrite or delete: in `layout/PaginatorTest`, the pinned blocks; in `ui/ScorePrintableTest`, the margins of `PageModel`; in `e2e/ScoreDriver.copyrightLine` and its callers in `e2e/PaginationTest`, `TextBlockKind.COPYRIGHT`; in `e2e/OpenFileTest`, the string of the line that is too wide.
5. Report each other use that fits none of these forms. Do not invent a form for it.

## ✅ Phase 7: Unit tests

**Status:** Complete  <br>
**Recommended model/effort:** Sonnet, medium — tests derived from written contracts and from the page rules of this plan

### Tasks
1. Read `.claude/rules/ide.md`, `guides/conventions/testing-common.md`, `guides/conventions/testing-unit.md`, *The testing floor* in `~/.claude/guides/design.md`, and the section *The page, as every phase must build it* at the top of this plan. Derive each test from the contract of the member, not from its body. Before you write a test method, check whether it will stand beside a sibling of the same shape: if so, both are rows of one table. Write no test of a constructor that only refuses a value. Store and restore each preference that a test changes.
2. Add `src/test/java/songscribe/dom/PageSetupTest.java`:
   - `MarginMirroring.sideOf` as one table over the three constants, page counts 1 to 4 and each page index.
   - `leftMargin` and `rightMargin` over each mirroring and each `PageSide`, with different left and right margins; the sum of the two is the same for every side.
   - `PageMargins.centering` leaves the line width that it was given, within a named tolerance, for each `PaperSize`.
   Add `src/test/java/songscribe/dom/MarginLimitsTest.java`:
   - `legal` as one table over each `PaperSize`: legal margins, margins at each exact limit, each margin below its least value, a negative margin, side margins that leave a short line and none, top and bottom margins that leave a low height and none, a pair of which one margin reaches its least value and the other gives the rest, and all of these at once. Each row states the margins that it expects, by the rules of *Legal margins* at the top of this plan. For every row, the result is legal, and `legal` of the result is equal to it.
   - `PageSetup.ofFile` reports the reasons that its contract states, for a row of each reason, with the names `INSIDE` and `OUTSIDE` for mirrored margins, and nothing for legal margins.
   Add a `PageSetupChange` to the delivery cases of `src/test/java/songscribe/dom/DeliveredEditTest.java` and to `representatives()` in `src/test/java/songscribe/undo/OpNamesTest.java`: each class asserts that its rows cover every kind of `Mutation`.
3. Add `src/test/java/songscribe/layout/PageFooterTest.java`, over every `PaperSize`:
   - the lowest ink of a row is at the printable margin, with and without a number;
   - without a number, the ink of the copyright line is centered on the paper, and the ink of a number alone is centered on the paper;
   - with a number, for each `PageSide`, each text has its ink at the printable edge of its side, and the two do not touch, for the numbers 1, 10 and 100;
   - the highest ink of a row, with and without a number, is not above the top of the row that `rowHeight()` gives;
   - `PageMargins.DEFAULT` is legal by `marginLimits()`: `legal` gives it back equal to itself. A larger font of the footer can break this.
4. Add `src/test/java/songscribe/layout/PageGeometryTest.java`: `reachPastContent` with and without mirrored margins.
5. In `src/test/java/songscribe/layout/PaginatorTest.java`, change the table to one pinned block, and remove the rows and the assertions about a block after the footnotes. Where the test checks which items pass the bottom, check also that exactly those have the fit `CUT`.
6. In `src/test/java/songscribe/ui/ScorePrintableTest.java`, one table over every `PaperSize`. Its rows are the fixture `two-pages` with each of these page setups: the default; each margin at its minimum; different left and right margins; mirrored margins with each first side; and the fixtures `footnotes-and-bangla` (one page) and `lyrics-taller-than-page` with the default only. Each row states the `ContentFit` that it expects, and the table asserts that its rows reach both values:
   - `contentFit()` is the expected one, and in a row that fits, all the ink of every page is in the printable area;
   - every page, printed alone by its index, has the ink of the copyright line at the place that `PageFooter` gives for its side;
   - the content of a page is at the left margin of its side: a left-hand and a right-hand page of a song with different inner and outer margins differ by the difference of the two.
   Beside the table:
   - `testTheFirstPageHasANumberOnlyWhenPageNumbersAlwaysShow` stays, and looks for the number at the right of the footer row;
   - `testAFootnoteIsInThePrintableAreaUnlessItIsWiderThanTheArea` judges the ink of the footnote and not its advance width;
   - a staff line that passes the bottom of the content height gives `ContentFit.CUT`: use a page setup with 2 inches between the margins, and a title of two lines in `FontSize.MAX`;
   - a print of the fixture `lyric-line-marks` has no pixel in the color of `ScoreColors.getLineStartMarkColor()`.
   Remove the assertion that the page number is centered, and the assertion that the last page has ink at the bottom of its content area.
7. In `src/test/java/songscribe/io/musicxml/`, with the helpers of `MusicXmlRoundTripSupport`:
   - In `HeaderRoundTripTest`, a page setup is equal after a save and a reopen, as one table: each `PaperSize`, each `MarginMirroring`, margins at the minimum, and margins that differ on each side and are not whole hundredths of an inch.
   - In `HeaderRoundTripTest`, a document with no `<page-margins>` gives a line of its `<page-width>`, within a named tolerance, centered on the given paper, with an empty report. Saved and opened again, it has the same page setup and an empty report.
   - Add `PageMarginsReadTest`, with one table of documents, each with the page setup and the reasons of the report that it expects:
     - a margin below its least value, a margin of zero and a negative one, and margins that leave no line or too little height, are made legal, with the reasons of `PageSetup.ofFile`;
     - only an even element, only an odd element, `both` with `odd`, an element with no type, an even element that is not the odd one exchanged, an element that lacks a margin, `verso-first` with a text other than `true`, and `verso-first` with `both`, each give the default margins on the stated paper with the one reason `PAGE_MARGINS_UNUSABLE`;
     - a document with no `<page-margins>` whose line is wider than 8 inches on Letter (about 1161.1 tenths) gives a line of 8 inches with the one reason `LINE_TOO_WIDE_FOR_PAGE`, and one of exactly 8 inches gives an empty report;
     - a document with no `<page-margins>` whose line is shorter than 5 inches (about 725.7 tenths) gives a line of 5 inches, centered, with the one reason `LINE_TOO_SHORT`, and one of exactly 5 inches gives an empty report.
   - In `MusicXmlSchemaTest`, a song with each `MarginMirroring` is written as a valid document.
   - In `MusicXmlDamagedDocumentReadTest`, add rows for a document with `<page-margins>` and a paper of no known size, and for one with no `<page-height>`.
   Correct `HeaderRoundTripTest.testTheLayoutValuesOfAFileSurviveASaveAndAReopen` and `MusicXmlDamagedDocumentReadTest`, which read the line width from `<page-width>`.
8. Add `src/test/java/songscribe/ui/dialog/PageSetupControllerTest.java`:
   - `validate` as one table on Letter, each row with the message that it expects or none: a line below 5 inches; side margins of 4.5 inches each, which leave no line; a height below 2 inches; both limits broken, which gives the message of the line; side margins of 1.75 inches each, which leave exactly 5 inches and are accepted; top and bottom margins of 4.5 inches each, which leave exactly 2 inches and are accepted; and a setup that makes a line of the song too full, which is accepted.
   - A commit is one undo step that restores the whole page setup and the line width.
9. Add `src/test/java/songscribe/ui/dialog/DisplayLengthTest.java`: `parse` as one table of accepted and refused texts, with a period, a comma, two separators, a separator alone, an empty text, a sign, an exponent, `NaN`, `Infinity` and `1d`; `parse` of `format` gives the length within half of the last decimal place, for each `LengthUnit`; and the number that `limitInUnit` gives for `PageMargins.PRINTABLE_MARGIN` and for `PageFooter.zoneHeight()`, written with two decimal places, meets the limit when it is parsed, and one step of the last decimal place less does not, for each `LengthUnit`.
10. Add `src/test/java/songscribe/ui/dialog/MarginEntryTest.java`: `marginOf` as one table: the unchanged text gives the populated length itself, also when it is the least value and its text is rounded below it; a changed text at the least value and one above it give their length; a changed text below it, an empty text and a separator alone give `null`.
   Add `src/test/java/songscribe/ui/dialog/MarginFieldTest.java`: after a population, and after an accepted text with which the focus left the field, `margin()` with a refused text is the committed margin, and `typedMargin()` is `null`; with an accepted text, both are its margin.
11. In `src/test/java/songscribe/ui/component/NumericTextFieldTest.java`, give the table of writes the field that each row writes to, and add rows for a `DecimalTextField`: digits with a period and with a comma go in; a second separator, a letter, a sign and a space are refused with a beep.

## ✅ Phase 8: End-to-end tests

**Status:** Complete  <br>
**Recommended model/effort:** Sonnet, medium — end-to-end tests of a dialog and of the changed page, written and compiled but not run

### Tasks
1. Read `.claude/rules/ide.md`, `guides/conventions/testing-common.md`, `guides/conventions/testing-e2e.md`, `guides/conventions/dialogs.md` and the section *The page, as every phase must build it* at the top of this plan. Write the tests and do not run them: an end-to-end run happens only in the main session, in Phase 11.
2. Add `src/test/java/songscribe/e2e/PageSetupDialogTest.java`, driven through the component names of `PageSetupDialog`:
   - File > Page Setup…, and Shift-Command-P, open the dialog, and it shows the page setup of the song;
   - a choice of A4 and OK changes the size of each page on the screen, and Undo restores it;
   - with a left margin of 1.00 inch and a right margin of 2.50 inches on Letter, a choice of A4 shows 0.88 and 2.38 at once, the line width label shows 5.00 inches, and OK is accepted with no alert; with the default margins, a choice of A4 changes no field;
   - a larger left margin and OK moves the staff to the right and makes it shorter;
   - a bottom margin of 0.5 inch, and OK, show the alert that names the bottom margin and its least value; after it, the dialog is open and the bottom field has the focus; Tab out of the field shows the alert again; Cancel then closes the dialog with no alert and the song is as it was;
   - the selection of Facing pages changes the two labels to Inside and Outside, and enables the checkbox of the first page;
   - side margins of 4.5 inches each on Letter, which leave no line, and OK, show the alert of the line, and the dialog stays open;
   - OK on an untouched dialog, for a song whose margins are not whole hundredths of an inch, leaves the document unmodified;
   - on the fixture `full-line`, margins that make the line too short for its notes are accepted, and the dialog closes. The alert *Lines Do Not Fit* then shows, which `LineComponent` shows once for each document: dismiss it. The staff line is drawn in the overflow color;
   - the line width label follows the side fields while the user types;
   - on the fixture `two-pages`, with the copyright line shown and Always Show Page Number on: after Facing pages and OK, the number of page 1 is at the right and that of page 2 at the left; with the first page a left-hand page, the two are exchanged; the staff of both pages keeps one left edge.
3. In `src/test/java/songscribe/e2e/PaginationTest.java`:
   - `testAChangeOfThePageSizeResizesThePagesAndKeepsEveryLineOnItsPage` changes the paper through the Page Setup dialog. Delete `setPageSize` when it has no caller.
   - `testAnOpenLyricEditorStaysOnItsLineWhenANewPageSizeMovesTheLine`: read the availability rules of `pageSetupAction`. If Page Setup can open while the lyric editor is open, drive the dialog. If it cannot, delete the test, and report that.
   - Make the copyright row of `showHideCases` load `SongFixture.TWO_PAGES` and look for the ink at the place of the copyright line on both pages. Delete `ScoreDriver.copyrightLine`.
   - In `showHideCases`, the row of the printable area looks for the new color, the row of the copyright line also checks that the number of a page is centered while the line is hidden and at the right while it shows, and a new row covers the page margins: the outline of the content area shows in `ScoreColors.PAGE_MARGINS_COLOR` and hides again. The menu item of the page numbers is `Always Show Page Number`.
   - Add: a double-click on the title of a song of two pages opens the song settings while the copyright line shows.
   - Add: a change of the page size in Preferences leaves the pages of the open song as they are, and File > New then gives a song of the new size.
   - Add: a file with contradictory margins (a new fixture, `contradictory-margins`, with an odd and no even element) opens, one alert says that the default margins are used, the Messages panel has the entry, and the document is modified.
4. In `src/test/java/songscribe/e2e/OpenFileTest.java`, delete `testAFileWiderThanThePageShowsTheLineWidthAlertAndTheOpenSongStays` with the constants that only it uses: such a file opens, and `PageMarginsReadTest` covers its line and its report.
5. In `src/test/java/songscribe/e2e/PreferencesDialogTest.java`, the page size radios map `PaperSize` values. Delete `testAPageSizeChangeLaysOutTheOpenScoreAgain`, because the preference does not change an open song, and delete `scoreLeftMarginViewPx` when it has no caller.

## ✅ Phase 9: Gate

**Status:** Complete  <br>
**Recommended model/effort:** Opus, medium — a failure can come from the model, the pagination contract, the file format or the paint path

### Tasks
1. Read `.claude/rules/ide.md` and `.claude/rules/development.md`.
2. Run `./scripts/compile.sh --test` until it reports SUCCESS. Correct each error at its cause. A member that Phases 1 to 5 removed is never put back.
3. Run `ide_optimize_imports` on each changed Java file.
4. Run `./scripts/test.sh unit`. It must pass. A failure is information about the design: find its cause before you change a test.
5. Run `./scripts/compare-rendering.sh 98462439d`, the last commit before this plan (`develop` has no pages, so a comparison with it shows the differences of pagination itself), and explain each difference in a song of one page. The expected ones are: the content of a page ends higher, at the 0.75 inch bottom margin; footnotes stand higher for the same reason; the copyright line is in the footer row and not below the content; text is shifted by a pixel or less; a song whose lines were shorter than 5 inches has lines of 5 inches. A song whose last line no longer fits on its page has one more page.

## ✅ Phase 10: Guides

**Status:** Complete  <br>
**Recommended model/effort:** Sonnet, medium — documents the built design by the rules of the guides

### Tasks
1. Read `guides/conventions/guides.md` and `~/.claude/guides/documents.md`.
2. In `guides/subsystems/pagination.md`:
   - Membership: add `PaperSize`, `PageSide`, `MarginMirroring`, `PageMargins`, `MarginName`, `MarginLimits`, `PageSetupDraft`, `PageSetup`, `PageSetupChange`, `PageGeometry`, `PageFooter`, `PageFooterRenderer`, `PageOutlineRenderer`, `MarginEntry`, `MarginField`, `DisplayLength`, `PageSetupController` and `PageSetupDialog`; remove `PageModel`, `PageNumberRenderer` and `PrintableAreaRenderer`.
   - Replace the rule about hiding a text through its component with: paint the copyright line and never make it a component; give every page of a print the footer row; take the place of the footer row only from `PageFooter`.
   - Replace `PageModel.getPrintableMargin()` in the rule about the printable margin with `PageMargins.PRINTABLE_MARGIN`.
   - Add: take every margin from `PageGeometry` with a `PageSide`, and use `PageSide.UNPAIRED` for the music on the screen; take the printable area and the content area of a page only from `PageGeometry`.
   - Add: judge margins and make them legal only through `MarginLimits`, and take the limits from `PageFooter.marginLimits()`, because the least bottom margin depends on the footer.
   In `guides/subsystems/change-report.md`, add the second exception to the rule against an alert: margins that a file states incompletely or in contradiction give an alert and an entry in the report, because the whole page setup of the song is lost.
3. In `guides/subsystems/musicxml.md`, correct each statement that `<page-width>` is the line width: it is the paper width in a file with `<page-margins>`, and the line width in a file without.
   In `guides/conventions/spatial-units.md`, add the rule: compare a distance with a limit through `Ss.isAtLeast`, because the rounding of a sum or a conversion refuses a distance that meets the limit exactly.
   In `guides/conventions/dialogs.md`, limit the rule about `requireValid` to a rule whose breach the user can see in the control, such as an empty field, and add beside it: give a number field that has a limit an `EntryRule`, not a `requireValid`, because its alert names the limit, which a dimmed OK does not show.
4. In `CLAUDE.md`, add the page setup, the margins and `PaperSize` to the line *Pagination and printing* of *Required Reading by Task*.
5. Search `guides/`, `plans/open-findings.md` and `src/test/manual/` for `PageModel`, `PageNumberRenderer` and `TextBlockKind.COPYRIGHT`, and correct each sentence that names one. `src/test/manual/songscribe/ui/dialog/Preferences.md` names `PageModel`.

## ✅ Phase 11: Verification

**Status:** Complete  <br>
**Recommended model/effort:** Sonnet, medium — what only the user can judge

The main session does this phase itself, because it asks the user.

### Tasks
1. Ask the user to judge the size of the copyright line on a printed PDF, and change the constant in `font/CopyrightFont` to the size that they name. The size is a matter of taste, which no test can judge. After a change, run `PageFooterTest` and `ScorePrintableTest`. The font does not change the least bottom margin, which is the constant `PageMargins.LEAST_BOTTOM_MARGIN`. When `PageFooterTest` says that the margin leaves too little space above the footer, make the constant larger, and the default bottom margin also when it is then below the constant. A song saved with a smaller margin gets the larger one at its next load, with an entry in the change report.
2. Present each new and changed string to the user for approval, as `guides/conventions/strings.md` requires: the change report strings of Phase 1, the alert of Phase 3, the strings of Phase 5, the View menu strings of Phase 4, the copyright notice (`song.copyright.notice`), the two print alerts (`alert.print.content.does.not.fit`, `alert.print.failed`), `dialog.print.progress`, and the page indicator with its menu items.
