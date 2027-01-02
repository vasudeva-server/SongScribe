# Wrapped footnotes, and the blocks that move for them (#887)

## Status Dashboard

| Phase | Description | Status | Sub-plan |
|-------|-------------|--------|----------|
| 1 | [Room for the footnotes](#-phase-1-room-for-the-footnotes) | ✅ Complete | — |
| 2 | [The footnote wrap](#-phase-2-the-footnote-wrap) | ✅ Complete | — |
| 3 | [One centering rule, and the preview](#-phase-3-one-centering-rule-and-the-preview) | ✅ Complete | — |
| 4 | [Tests](#-phase-4-tests) | ✅ Complete | — |
| 5 | [Gate](#-phase-5-gate) | ✅ Complete | — |

Only Phase 5 compiles and runs tests. The test tree does not compile between Phase 2 and Phase 4.

## ✅ Phase 1: Room for the footnotes

**Status:** Complete  <br>
**Recommended model/effort:** Opus, medium — rewrites the algorithm and the contract that place every block on its page

### Tasks

1. Read `.claude/rules/ide.md`, `.claude/rules/java.md`, `.claude/rules/contracts.md`, `.claude/rules/development.md`, `guides/conventions/comments.md` and `guides/subsystems/pagination.md`. All work of this phase is in `src/main/java/songscribe/layout/Paginator.java`. The *pinned block* is the footnotes. It always stands at the bottom of the last page.
2. Rewrite the contract of `Paginator.paginate` before its body. The last two `@invariant` clauses, and the clause that starts "the parts of a broken block are on consecutive pages", must state these rules:
   - When the pinned block and its space above fit below the other items on the last page, it stands there, and no item moves.
   - Otherwise, only the last item before it moves to a further page, and the pinned block stands on that page with it. This happens only when the last item is not alone on its page, and when the item and the pinned block with its space above fit on one page.
   - When the last item is the last part of a broken block, its last row that is not blank moves, and not the whole part. This needs a second row that is not blank in that part. The part that stays ends with its last row that is not blank.
   - Otherwise, the pinned block has pages of its own, and every other item is where it is without a pinned block.
   - The bottom of the pinned block stays at the bottom of the content area of the last page, with the exception that the contract has now.

   To move more than one item never helps, because each further item only takes more of the room on the page of the pinned block. State that reason in the contract, because it stops a later change that reserves room on the page that the items leave.
3. Change the body to match:
   - Delete the second pass, its block comment, and the `IntToDoubleFunction` capacity of `PageFiller` and `fillContent`. Every page has the full content height. `PageFiller.capacitySs` goes, and its callers use `contentHeightSs`.
   - Fill the pages one time. Then choose between the three places of the pinned block in the order of task 2. Compare heights only through the existing `fits`, which absorbs rounding.
   - An item that moves gets the top 0 on the page `pageCount`, and the fit `ContentFit.FITS`. For a staff line, the top is the top of its paint extent. The item that moves is the last part of the last flow block, or the last staff line when there is no flow block.
   - A row that moves becomes a new `Part` after the part that it leaves. That part keeps its page and its top, and gets a shorter `RowRange`.
   - Keep `withPinnedOnOwnPages` for the last place.
4. Add no guard for a state that `Input` cannot hold. `Input.staffSpacing` always has a line, and each block has a row that is not blank.
5. Run `ide_optimize_imports` on the file. Do not compile.

## ✅ Phase 2: The footnote wrap

**Status:** Complete  <br>
**Recommended model/effort:** Opus, medium — a second wrap that shares its parts with the balanced one, and the contracts of both

### Tasks

1. Read `.claude/rules/ide.md`, `.claude/rules/java.md`, `.claude/rules/contracts.md`, `.claude/rules/development.md`, `guides/conventions/comments.md` and `guides/conventions/spatial-units.md`.
2. Rename the class `src/main/java/songscribe/layout/BalancedWrap.java` to `LineWrap` with `ide_refactor_rename` (`relatedRenamingStrategy: "none"`, `dryRun: true` first), and its method `wrap` to `balanced`. The rename also rewrites Markdown: put the old name back in `plans/887-footnotes.md` with `Edit`. Change the class Javadoc: the type holds the two wraps of a text into lines, one for a centered title and one for a paragraph with a left edge.
3. Write the contract of `static List<String> greedy(String text, Function<String, Ss> widthOf, Ss maxWidth)` in `LineWrap`, and then its body. A *typed line* is a part of `text` between two line feeds. The words and gaps are those that the contract of `balanced` defines; move the shared definitions to the class Javadoc. The promises:
   - Each typed line gives one or more lines of its own, in order. No line holds text of two typed lines.
   - A typed line with no visible text, as `TextRule.hasVisibleText` defines it, gives one line with no visible text.
   - White space at the start of a typed line stays at the start of its first line, because it can be an indent. White space at the end of a typed line is in no line.
   - Each line holds as many words as `maxWidth` allows.
   - A line is wider than `maxWidth` only when it holds a single word that is too wide. Such a word is not split.
   - A gap inside a line is as in `balanced`. The gap at a break is in no line. No word is dropped, duplicated or reordered.
4. Share code between the two wraps, and duplicate none of it:
   - `Segment.of` takes the typed line as it is: `balanced` passes it stripped at both ends, and `greedy` stripped at its end only. Rename its parameter to match. `Segment.of` already puts what stands before the first word into that word.
   - Extract the inner loop of `candidateLines` into a method that gives the lines that start at one word.
   - State the greedy walk one time, as a method that takes the number of words and a function from a word index to the lines that start there, and gives the last line at each step. `greedyLineCount` becomes the size of its result. `greedy` gives it the extracted method directly, so that it measures only the lines that start at a break.
5. In `src/main/java/songscribe/layout/MeasuredText.java`, add the public static factory `paragraphs(String text, Font font, Ss wrapWidth)`, which sets the lines of `LineWrap.greedy` with one left edge:
   - Extract from `of` a private method that measures a list of lines. `of` gives it the typed lines, and `paragraphs` gives it the wrapped lines. Text with no visible text gives `EMPTY` in both.
   - Measure a line for the wrap with `TextMeasurement.textWidthSs`, as `wrapped` does.
   - The width of the result is the advance of its widest line, and not the wrap width. State this in the Javadoc, because the caller centers that width.
6. In `src/main/java/songscribe/layout/TextBlockKind.java`:
   - Add `public static final int MAX_FOOTNOTE_WIDTH_EMS = 30`, and the public static method `footnotes(String text, Font font, Ss lineWidth)`, which gives `MeasuredText.paragraphs` at the smaller of that width and `lineWidth`. An em is the size of `font`, which is in document pixels: convert it with `DocumentScale.pxToSs`.
   - Its contract: the font is sized in document pixels; the lines share one left edge; the text is at most `{@value #MAX_FOOTNOTE_WIDTH_EMS}` ems wide and never wider than the line, except for a single word that is too wide, which is not split.
   - The constant `FOOTNOTES` measures through this method, with `song.getLineWidthSs()`.
7. In `src/main/java/songscribe/ui/component/score/MainPanel.java`, change nothing. A change of the page setup or of a font already measures the footnotes again, through `allTextsDidChange`.
8. Run `ide_optimize_imports` on each changed file. Do not compile.

## ✅ Phase 3: One centering rule, and the preview

**Status:** Complete  <br>
**Recommended model/effort:** Sonnet, low — deletes one enum and applies the method of Phase 2 in the dialog

### Tasks

1. Read `.claude/rules/ide.md`, `.claude/rules/java.md`, `.claude/rules/contracts.md`, `.claude/rules/development.md`, `guides/conventions/bindings.md`, `guides/conventions/dialogs.md` and `guides/conventions/strings.md`.
2. Delete the enum `ScoreTextBlock.Centering` and the component `centering` of `ScoreTextBlock`. Every text now centers its whole width between the margins. Footnotes never need a limit of two thirds of the line, because they are never wider than the line:
   - In `src/main/java/songscribe/layout/ScorePages.java`, add a private static method that gives the left edge `(lineWidth - textWidth) / 2` as an `Ss`. `leftOf` and `placeFlowBlocks` call it.
   - In `placeFlowBlocks`, all blocks now have the same left edge. Compute it one time, before the loop.
   - Keep `PrintableSpan.movedInside` at both places, because a single word can still be wider than the line.
   - Remove the argument from `TextBlockKind` (each constant, the field and the constructor), from `ui/component/score/TitleKind.java`, and from `centeredText` in `src/test/java/songscribe/layout/ScorePagesTest.java`.
   - Correct the Javadoc of `ScoreTextBlock` if it names the deleted part.
3. The preview on the tab Footnotes of Song Settings must wrap as the score does. In `src/main/java/songscribe/ui/dialog/SongSettingsTextFontTab.java`:
   - Add to `Sample` a component that says how to set the text: a functional interface, nested in the tab, that takes the text, a `java.awt.Font` and the line width as an `Ss`, and gives a `MeasuredText`.
   - Give `Sample` a static factory for a text that keeps its typed lines, which uses `MeasuredText.of`. The tabs Annotation, Lyrics and Text blocks use it.
   - In the constructor, make the text with `bindings().computed(...)` from `font()` and `lineWidthSs()`, and bind `preview::setText` to it. `SongSettingsTitleTab` does the same for its title preview. Do not add a listener.
4. In `src/main/java/songscribe/ui/dialog/SongSettingsDialog.java`, give the sample of the tab Footnotes the method `TextBlockKind::footnotes` from Phase 2. Use the new factory for the other three samples.
5. In `src/main/resources/songscribe/strings.properties`, replace each of the three `\n` in `dialog.song.settings.preview.footnotes` with one space. Change no word.
6. In `src/test/resources/fixtures/text-blocks.musicxml`, the third footnote describes an edge that centering limits. Replace that line of the `footnotes` credit with: `The third footnote is long enough to pass the width that footnotes can have, so the score wraps it onto a second line at the same left edge as the first`.
7. Run `ide_optimize_imports` on each changed Java file. Do not compile.

## ✅ Phase 4: Tests

**Status:** Complete  <br>
**Recommended model/effort:** Sonnet, medium — writes cases from the contracts of Phases 1 and 2, with some local judgment

### Tasks

1. Read `.claude/rules/ide.md`, `.claude/rules/java.md`, `.claude/rules/development.md`, `guides/conventions/testing-common.md`, `guides/conventions/testing-unit.md` and `guides/conventions/testing-e2e.md`. Take each case from the contract, and not from the body. Before you write each test method, check whether it will sit beside a method with the same shape. If it will, make both rows of one table.
2. In `src/test/java/songscribe/layout/PaginatorTest.java`, add these cases to `songs()` and to `pagesCases()`. A page is `PAGE_ROWS` (10) rows, and the staff line takes one:

   | Case | Flow blocks | Pinned block | Staff lines | Flow pages | Pinned pages |
   |---|---|---|---|---|---|
   | only the last block moves, although the page that it leaves still has no room for the footnotes | 3 rows, 2 rows | 7 rows | 0 | 0; 1 | 1 |
   | the last staff line moves with the footnotes, on a page that the three staff lines fill exactly (`PageHeight.THE_STAFF_LINES`) | none | 1 row | 0, 0, 1 | none | 1 |
   | the last row of a broken block moves with the footnotes | `2 * PAGE_ROWS - 1` rows | `SHORT_BLOCK_ROWS` | 0 | 1, 2, 3 | 3 |

   `songs()` already has the third case. Make it a constant that both use. Name each new number as a constant.
3. Correct each comment in `pagesCases()` that says that room is reserved. Correct each existing test whose promise the contract of `Paginator.paginate` changed. An expected page changes only when the contract gives the new one.
4. Rename `src/test/java/songscribe/layout/BalancedWrapTest.java` to `LineWrapTest` with `ide_refactor_rename`. Its tests of the balanced wrap stay. Add tests of `LineWrap.greedy`, with the same `widthSs` and `searchedTexts`:
   - Over every searched text and the four widths of the existing test: the lines hold the words in order, each line fits or is a single word, and no line has room for the first word of the next line.
   - A table of text, width and expected lines: two typed lines that both fit; a typed line that wraps before one that does not; a blank line between two typed lines; an indent on a typed line that wraps; a word wider than the limit between two short words; a no-break space that holds two words together.
5. In `src/test/java/songscribe/layout/ScorePagesTest.java`:
   - `testAFootnoteStaysWithinTheReachUnlessItIsWiderThanTheReach`: text of several words now wraps. Make the footnote a single word that grows: `"word".repeat(count)`. Both values of `ContentFit` must still occur.
   - Add a parameterized test over each size in {built-in, greatest} of `FontKey.FOOTNOTE`, and each line width in {that of `PageSetup.ofNewSong(PaperSize.A4)`, `MarginLimits.LEAST_LINE_WIDTH`}. For 1 to `MOST_WORDS` words, the width of the placement is at most the smaller of `TextBlockKind.MAX_FOOTNOTE_WIDTH_EMS` times the font size and the line width. The space left of the placement equals the space right of it. Every line has the X 0. Assert also that the steps reach a footnote of one line and one of several lines. Set the font with `DocumentFonts.withFonts`.
6. In `src/test/java/songscribe/ui/ScorePrintableTest.java`, the case "two pages, a footnote wider than the paper" must be cut. Make its footnote a single word, `"word".repeat(...)`, and rename the constant `MOST_FOOTNOTE_WORDS` to match.
7. In `src/test/java/songscribe/e2e/SongSettingsDialogTest.java`, `testALargeFootnoteFontKeepsTheWidthOfTheDialogAndThePreviewNeedsNoScrollBar`:
   - Replace the assertion that the preview is wider than the line of the song. The preview must be narrower than the sample set on one line, in the font of the greatest size. Measure that line with `TextMeasurement.textWidthSs`, and convert it with `ViewScale.NATURAL`. Keep the other assertions.
   - In the class Javadoc, "with no scroll bar for a wide footnote" becomes "with no scroll bar for a footnote that wraps".
8. Run `ide_optimize_imports` on each changed Java file. Do not compile.

## ✅ Phase 5: Gate

**Status:** Complete  <br>
**Recommended model/effort:** Sonnet, medium — runs the project's commands and corrects what they find

### Tasks

1. Read `.claude/rules/development.md` and `.claude/rules/ide.md`. Run `./scripts/compile.sh --test`. It must report SUCCESS. A key in `strings.properties` with no reader fails the build.
2. Run `./scripts/test.sh PaginatorTest LineWrapTest ScorePagesTest ScorePrintableTest`. All must pass. When a test fails, compare it with the contract first. Correct the code when the contract is right.
3. Search `src/`, `guides/` and `plans/open-findings.md` for `BalancedWrap`, `Centering` and `AT_MOST_TWO_THIRDS_OF_LINE`. Correct each place that still names one.
4. Run the e2e test only in the main session, and never in a subagent. A phase agent returns this task to the session that launched it: `./scripts/test.sh e2e SongSettingsDialogTest.testALargeFootnoteFontKeepsTheWidthOfTheDialogAndThePreviewNeedsNoScrollBar`.
5. Show the user the new value of `dialog.song.settings.preview.footnotes` for approval. Its words are the same, and its line breaks are spaces.
