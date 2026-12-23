# Design pass 18e, step 2 — Class design

Paths are relative to `src/main/java/songscribe/` unless they start with `src/` or `guides/`.

## Decisions

1. **Decision:** A. Delete the static ink cache and add nothing in its place. `limitedOffsets` runs on one thread
(`dom/SongLoad.java:230`), and no cost of A breaks a call site or a behavior.

**Where the row's ink is measured once: the static ink cache of `LyricRenderMetrics`.**
   `lyricInkCache` (`layout/LyricRenderMetrics.java:166-174`) is a process-global `HashMap` keyed by
   PostScript name and size. It saves one of the five measurements the constructor makes (`:57-67`): the
   placeholder font load and the three `TextMeasurement.textWidthSs` calls run on every `forFont`.
   The production callers of `forFont` (`ide_find_references`, production scope) are
   `ui/component/ScoreView.java:204,1023` (once for each lyrics font), `ui/dialog/SongSettingsController.java:126-127`
   (two for each fit check) and `layout/OpeningBeamOffsetLimits.java:51` (one for each line with a nudged
   beam member, while a file opens). Only the last repeats one font.
   - **A. Delete the cache, and change nothing else.**
     - Con: `OpeningBeamOffsetLimits.limitedOffsets` (`:45-52`) then measures the reference ink again for
       each such line of a file that opens, beside the four measurements it already repeats there.
   - **B. Delete the cache, and make `OpeningBeamOffsetLimits` keep the metrics of the lyrics font it last
     measured**, in an instance field. One instance lives for one `openFile`
     (`ui/component/ScoreView.java:313`), and a song has one lyrics font, so a file that opens measures
     once. No static state is left.
     - No real downside found. Not verified: that the load calls `limitedOffsets` from one thread. If it
       does not, the field needs the same care that the static map lacks today.
   - **C. Keep the static cache.**
     - Con: the map is mutable, unsynchronized and never cleared, and it gains an entry for each font and
       size that the Song Settings dialog probes (`SongSettingsController.java:126-127`). The file load
       and the event thread both reach it.
     - Con: it leaves the other four measurements repeated at `OpeningBeamOffsetLimits.java:51`, so it
       does not do what it is there for.
   - Lean: B, because it removes the repeated construction at its one source, and the reason for a global
     goes with it.

2. **Decision:** B. Rename `LyricRenderMetrics` to `LyricFontMetrics`.

**The name of `LyricRenderMetrics`.** The type is the lyrics font with everything measured from it. Its
   private constructor takes only a `Font` (`layout/LyricRenderMetrics.java:52`), which is what holds the
   invariant that the renderer draws in the fonts that layout measured (`:84-90`). So it is one concept and
   does not split. Its readers (`ide_find_references` on each accessor): layout reads the widths, the text
   measures and the row (`layout/ElementColumnBuilder.java:99,103,119,133-134`, `layout/LayoutEngine.java:227`,
   `layout/LayoutResult.java:661`); the renderers read the three fonts and the hyphen widths
   (`ui/renderer/LyricTextRenderer.java:100,108`, `ui/renderer/LyricConnectorRenderer.java:75,82,154,162,180`);
   the editor reads two box measures (`ui/component/LyricEditor.java:726,731`).
   - **A. Keep `LyricRenderMetrics`.**
     - Con: the name says rendering, and the class Javadoc says "Lyrics-font-derived values" (`:38`). A
       reader who looks for what measures a syllable for spacing is pointed at the renderer, and
       `LyricMeasurement.metrics()` returns a "render" type to code that renders nothing
       (`layout/ElementColumnBuilder.java:53`).
   - **B. Rename to `LyricFontMetrics`.**
     - Con: `java.awt.FontMetrics` is the type that `font/TextMeasurement` wraps, and this type is not one
       and does not extend it. The name invites that reading.
   - **C. Rename to `LyricsFont`.** The type then states that it is the song's lyrics font, as drawn and as
     measured.
     - Con: `DocumentFonts.getLyricsFont()` returns a `java.awt.Font` under the same words
       (`ui/component/ScoreView.java:1020`), so `lyricsFont.lyricsFont()` (`:75`) would exist, and two
       different types would both be "the lyrics font".
   - Lean: B, because it is the name that the class Javadoc already gives the type.

## Confirmations

**Decision:** confirmed as written.

1. **`LyricLayoutBuilder.Widths` becomes the top-level record `LyricWidths` in `layout`, holds the width of
   the hyphen glyph, and derives the hyphen cell.** Its components are `spaceWidthSs` and `hyphenWidthSs`.
   `hyphenCellWidthSs()` is a method that returns `HYPHEN_WIDENING_FACTOR * hyphenWidthSs`.
   `HYPHEN_WIDENING_FACTOR` and `MIN_MELISMA_LENGTH_SS` (step 1, item 3) are its constants, and a static
   `forFont(Font)` builds it. `LyricRenderMetrics` keeps one accessor, `widths()`, and loses
   `spaceWidthSs()`, `hyphenWidthSs()`, `preferredHyphenCellWidthSs()` and `layoutWidths()`.
   - Evidence: `layout/LyricRenderMetrics.java:101-103,113-115` return components of `layoutWidths`
     (`:105`). `hyphenWidthSs` is a separate field (`:48,60`) though the cell is computed from it
     (`:61-63`). `HYPHEN_WIDENING_FACTOR` (`:42`) is public and has one reader, `:63`
     (`ide_find_references`). The readers of the three widths are `layout/ElementColumnBuilder.java:133-134`,
     `layout/LyricLayoutBuilder.java:274,341` and `ui/renderer/LyricConnectorRenderer.java:154,162,180`.
   - Ruled out: the record as it is, `(spaceWidthSs, hyphenCellWidthSs)`. Its constructor accepts a cell
     that is not the factor times the hyphen, and the hyphen glyph's width stays outside the type that
     holds the room of a hyphen.
   - Ruled out: dissolving the record into `LyricRenderMetrics`. `LyricLayoutBuilder.build`
     (`layout/LyricLayoutBuilder.java:175-178`) would then take the fonts, the row and the text measures,
     and it reads two numbers (`:274,341`).

2. **`LyricRowGeometry` holds one `ReferenceInk`, and builds itself from a font.** The record is
   `LyricRowGeometry(ReferenceInk rowInk)`, with a static `forFont(Font)`. `LYRIC_EXTENT_REFERENCE` moves to
   it from `LyricRenderMetrics`. `lyricBoxHeightSs()` becomes a method that returns `rowInk.heightSs()`, and
   `baselineBelowStaffSs` adds `LYRICS_ROW_MARGIN_SS + rowInk.aboveBaselineSs()` (step 1, item 1).
   `LyricRenderMetrics` calls `LyricRowGeometry.forFont(lyricsFont)`. Where the ink is cached follows
   decision 1.
   - Evidence: the one construction passes `lyricInk.heightSs()` and the margin plus
     `lyricInk.aboveBaselineSs()` (`layout/LyricRenderMetrics.java:64-67`), which are the two components
     of `font/ReferenceInk.java:35`. `staffToLyricsGapSs` has no reader outside the record
     (`ide_find_references`: `layout/LyricRowGeometry.java:41` only). The readers of `lyricBoxHeightSs`
     are `layout/LayoutResult.java:306` and `layout/LyricRowGeometry.java:51`.
   - Ruled out: two `double` components. `new LyricRowGeometry(aboveBaselineSs, heightSs)` compiles, and
     the ink of the row, which has a type, travels unpacked.
   - Ruled out: the reference string in `LyricRenderMetrics` (`:164`). The rule that the row is as tall as
     the ink of that string is the row's, and it would be kept apart from the type that models the row
     (`guides/concepts/lyrics.md:33-35`).

3. **`PLACEHOLDER_TEXT` moves to `LyricRenderMetrics`, and the "?" gets no type of its own.** The text,
   `placeholderFont()` and `placeholderWidthSs()` stay three members of the metrics type.
   - Evidence: the text is measured at `layout/LyricRenderMetrics.java:59` and placed at
     `layout/LyricLayoutBuilder.java:240`. The width goes into a column slot
     (`layout/ElementColumnBuilder.java:103`), and the font goes to the renderer
     (`ui/renderer/LyricTextRenderer.java:108`).
   - Ruled out: a record for the mark, with its font and its width. No reader takes both: the width's one
     reader is layout and the font's one reader is the renderer (`ide_find_references` on each), so the
     record would be built only to be taken apart.

4. **`LyricMeasurement` stays a record of the metrics and the script.**
   - Evidence: `layout/ElementColumnBuilder.java:53-54` and `layout/LayoutResult.java:660-661` read both
     components. `layout/EditFitGate.java:132` and `layout/LyricEditFitCalculator.java:64` read the script
     alone. It is passed as one value through 16 production types (`ide_find_references`, production scope).
   - Ruled out: the script as a field of the metrics type. The metrics are then no longer a function of
     the font alone, and `ui/component/ScoreView.java:1022` could not keep one instance across a change of
     the active script.

5. **Nothing in the system gets an interface or a hierarchy.** What varies is the lyrics font and the
   active script, and both are values. There is one way to measure.
   - Evidence: `LyricRenderMetrics` is final (`layout/LyricRenderMetrics.java:40`) and the other two are
     records, so none has a subtype. Every test that needs metrics
     builds them from a real font (`ide_find_references` on `forFont`, test scope:
     `src/test/java/songscribe/layout/LineLayouts.java:66`, `HorizontalSpacingCalculatorTest.java:73`,
     `KeyEditFitCalculatorTest.java:86`, `src/test/java/songscribe/ui/dialog/SongSettingsControllerTest.java:209`).

6. **`LineSpacing.MIN_LINE_HEIGHT_SS` is dead. Delete it.**
   - Evidence: `ide_find_references songscribe.layout.LineSpacing#MIN_LINE_HEIGHT_SS` answers no usage
     (`layout/LineSpacing.java:64`).

7. **`font/LyricBoxMetrics.java:23` imports `songscribe.layout.LyricRenderMetrics` and does not use it.
   Delete the import.** It is the one reference from `font` to this system, and it points from the package
   that `layout` depends on back into `layout`.
   - Evidence: the file is 30 lines, and nothing after the import names the type.
     `ide_find_references songscribe.layout.LyricRenderMetrics` lists the line as an import only.

8. **`LyricRenderMetrics.lyricBoxMetricsSs` and `editorBoxHeightSs` stay on the metrics type**, though
   only `ui/component/LyricEditor.java:726,731` reads them.
   - Evidence: each is a function of the lyrics font alone (`layout/LyricRenderMetrics.java:149-162`).
   - Ruled out: moving them to `LyricEditor`. The editor would measure with `lyricsFont()` by hand, and the
     reason the editor box is not the row's height (`:153-156`) would leave the type that holds both heights.
