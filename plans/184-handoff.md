# Handoff: pagination (#184) and page setup (#632)

Read this file first, then `plans/184-pagination.md`, `guides/subsystems/pagination.md` and `specs/184b-page-setup.md`. Delete this file when its content is in those documents and step 5 below is done.

## Next steps, in order

1. Put the user's three replies (next section) into the plan, the design and issue #632. **None of the three has them yet.** The current text of plan Phases 12 to 15, of the design and of the issue is the version before these replies.
2. Ask the user whether to commit the uncommitted work and to rebase `184` onto `develop`. Neither was approved. A commit goes through `/commit`.
3. Ask whether to run plan Phases 12 to 14. The question was put to the user and not answered. `/execute-plan plans/184-pagination.md` runs them, one fresh agent for each phase, and stops before the manual verification.
4. Run the end-to-end tests of the manual verification phase in the main session.
5. Do the rest of the manual verification.

## The user's replies

### 1. The print of page 1 only is a check for the agent, not for the user

The user asked why the agent cannot check that a print of page 1 of a two-page song has the copyright line. It can, for the most part, so take this check and the check of the two-page PDF off the user's list:

- `ScorePrintableTest` can already print each page index alone. That proves that every page has the line.
- To go through the real print system with no dialog, try `PrinterJob.print(PrintRequestAttributeSet)` with `PageRanges(1)` and a `Destination` file, then read the page count, the page size and the text of the PDF. **Not verified**: whether the macOS `PrinterJob` honors both attributes, and whether it needs an installed printer. If it does not work, drive the native dialog as the end-to-end tests drive the native menu bar.
- What stays with the user: the size of the page number and of the copyright line (taste), the approval of strings, and a sheet from a real printer if they want one.

### 2. A new place for the copyright line and the page number

> To preserve vertical space, if a page has no page number, center the copyright just above the printable margin. If there is a page number, put the copyright at the bottom left of the page, just inside the printable margin, and the page number at the bottom right, just inside the printable margin.

This replaces three things in the current documents: the copyright line above the page number, the page number centered below it, and (in the design for #632) both centered under the music.

What follows from it:

- **The footer is one row in the bottom margin.** With a page number: copyright at the left printable edge, number at the right printable edge, except on a left-hand page with mirrored margins (below). Without one: copyright centered on the page. The lowest ink is at the printable margin, 0.25 inch from the bottom edge.
- **The copyright line takes no room from the music now.** The footer is about 0.11 inch high (the digits of a 12 point number), so its top is about 0.36 inch from the bottom edge, below the 0.5 inch bottom margin. The content height is again the whole space between the vertical margins. Drop the 2.0 staff spaces above the line and the statement that a full page can lose a line.
- **Phase 12 task 1 (`PageFooter`)** becomes: the content of a page ends at the bottom margin, or higher when the bottom margin is smaller than the printable margin plus the height of the footer row plus a gap (0.1 inch, a named constant). Use one height for all pages of a song: that of the taller of the two texts, by ink. At 0.5 inch this changes nothing, and it holds the rule when a font size changes and when #632 permits a bottom margin of 0.25 inch.
- **The page number can no longer collide with the copyright line from above.** They must not touch side by side. The copyright text is about 3 inches wide at 8 points, so they are far apart on every paper size.
- **Baseline: decided by the agent, not by the user.** Give both texts one baseline, placed so that the lowest ink of the row (the descenders of the copyright text) is at the printable margin. Separate placement of each at the margin would leave the two baselines a point or two apart.
- **Edges by ink.** Place the ink of each text at its printable edge, not its advance width: the left ink of the text at the left, and the right ink of the text at the right.
- **Mirrored margins in #632: the two texts change sides by page parity.** The user asked for this. On a page that shows a number:
  - The number is at the outer printable edge and the copyright line is at the inner one. A right-hand (recto) page has the number at the right and the copyright line at the left. A left-hand (verso) page has the reverse.
  - Parity follows `versoFirst`, as the margins do: without it, odd pages are right-hand pages, and with it, odd pages are left-hand pages.
  - The change of sides applies exactly where the mirrored margins do: in a print of a song of more than one page. On the screen, in a song of one page, and without mirrored margins, the number stays at the right.
  - A page without a number keeps the copyright line centered on the paper.
  - The footer is still placed from the edges of the paper, so the widths of the margins do not move it. This replaces the statement in section 7 of the design that both texts move with the music.
  - #184 has no mirrored margins, so Phase 12 always puts the number at the right. #632 adds the side as an input to the footer placement, and tests it for odd and even pages, with and without `versoFirst`.
- The rest of Phase 12 stays: the copyright line leaves `TextBlockKind` and `MainPanel`, the footnotes become the only pinned block of the `Paginator`, `ContentFit.CUT` for a staff line or a row that is too tall, fit by ink, and the clip in `PagePainter`. Hiding the line on the screen now changes no page division.
- Update the tests in Phase 13 to match: place on a page with and without a number, both page sizes, and `ALWAYS_SHOW_PAGE_NUMBERS` true and false. The assertion "the page number is centered" in `ScorePrintableTest` becomes wrong, and so does the check that the last page has ink at the bottom of its content area, unless the song has footnotes.

### 3. A5 is landscape only

> A5 can only be used in landscape orientation

The design for #632 offers A5 in portrait and requires a line of at least 5 inches. A5 in portrait is about 5.83 inches wide, so the default 0.5 inch margins leave a line of about 4.83 inches, and a new A5 song would break the rule. In landscape, A5 is about 8.27 by 5.83 inches and the line is about 7.27 inches, so the rule holds.

Change in `specs/184b-page-setup.md` and in the issue:

- Section 1 says "a curated portrait-only list". Every size is portrait except A5, which is landscape only. The orientation belongs to the `PaperSize` constant. There is no orientation control in the dialog.
- The non-goal "Landscape orientation" becomes "a choice of orientation".
- The width and the height in the `PaperSize` table, in `<page-width>` and `<page-height>`, and in the match on load are those of the page as the reader holds it: A5 is wider than high.
- `ScorePrintable.getPageFormat` must give the print system a landscape A5 page. Decide between `PageFormat.LANDSCAPE` over a portrait `Paper` and a wide `Paper`, and test which one macOS prints correctly.
- The margins, the footer and mirrored margins use the page in its landscape form.

## Rules that the user set earlier and that still hold

- The printable margin (0.25 inch) is a minimum that nothing violates, on all four sides, measured from the ink.
- Every page has the copyright line, because the user can print only some of the pages. A print has it also when View > Hide Copyright is in effect.
- View menu: Show/Hide Copyright (hidden by default), Show/Hide Printable Area (an outline in `#0ab1f6`), Always Show Page Numbers. Without the last one, page 1 has no number.

Decisions by the agent that the user was told and did not object to: the outline is not filled and never prints; Always Show Page Numbers also numbers page 1 of a longer song and also applies to a print; a text wider than the printable area turns red and Print is refused; a wide footnote moves left when that makes it fit.

## State

- **Worktree:** `/Users/aparajita/Developer/projects/SongScribe-worktrees/184`, branch `184`. The main checkout is on `develop`. Do not work there.
- **Commit:** `af669a93d` holds plan Phases 1 to 11 and the Show/Hide Copyright command, on top of `575febcd2`.
- **Uncommitted:** the printable margin on all sides, Show/Hide Printable Area, Always Show Page Numbers, `ShowHideAction` in place of `ToggleCopyrightAction`, the plan, the design and this file. New files: `PageNumbering.java`, `ShowHideAction.java`, `PrintableAreaRenderer.java`.
- **Backup:** a stash entry named `184: before the footer change` has the uncommitted work. The stash list is shared with the main checkout and other sessions, so never use `git stash pop`.
- **Issue #632** on GitHub was edited today. Its section "Printable margin and page footer" must follow reply 2, and its list of paper sizes reply 3.

### The rebase

`develop` is at `7cbc571da` and has the work of issue 761. A trial merge gave conflicts in four files:

- `guides/subsystems/lyrics.md`
- `src/main/java/songscribe/layout/InsertionPlacement.java`
- `src/main/java/songscribe/ui/component/LyricEditor.java`
- `src/main/java/songscribe/ui/component/score/LineRenderer.java`

Branch `184` moved most of the drawing code of `LineRenderer` to `ui/renderer/LineContentRenderer`. A change that 761 made to that code must go to the new file, and git does not show this. Do the rebase before the manual verification, so that the tests cover the combined code.

### Tests

- The unit suite passed on the uncommitted code: 15809 passed, 1 skipped.
- End-to-end, passed: `testTheViewMenuShowsAndHidesAndNamesWhatItDoesNext`, `testAlwaysShowPageNumbersNumbersASongOfOnePage` and `testPrintOnASongThatDoesNotFitShowsTheRefusal`, all in `PaginationTest`. The last one failed once and has one revision: it did not close the warning that opens with an overfull line.
- **The other eight methods of `PaginationTest` never ran.** Neither did any other end-to-end test after Phases 1 to 11, among them those that Phase 10 changed. The manual verification phase of the plan names them.

## Traps

- **The Serena tools are bound to the main checkout**, not to this worktree. An edit through them, `replace_in_files` included, goes to the wrong tree. Use `Edit`, and the `ide_*` tools with `project_path` set to the worktree.
- `MeasuredText` has no equality but identity, and `ScorePages.areOf` relies on that. A value that holds measured text must be kept and not built again for each ask, or the pages are built again each time.
- One Swing component for a text on every page would cover the whole page stack and take the clicks of the titles and the lyrics. This is why the copyright line must be painted and not be a component.
- The new `PrefsKey` values are app preferences. A test that changes one must store it and put it back.
- Present new user-facing strings to the user for approval. Not yet approved: the copyright notice, the print alerts, `Printing…`, and the page indicator with its menu items.
