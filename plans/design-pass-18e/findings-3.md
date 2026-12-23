# Design pass 18e, step 3 — Unrepresentable states and placement

Paths are relative to `src/main/java/songscribe/` unless they start with `src/`, `guides/` or `plans/`.

**Guards retired, `@Nullable` among them: 8.** Confirmation 1 retires three, confirmation 2 one,
confirmation 3 one, and confirmation 4 three.

**Types introduced to carry an invariant: 0.** Confirmation 1 uses the existing `SyllableText`,
confirmation 2 completes an existing record, and confirmation 4 returns an existing type.

## Confirmations

**Decision:** confirmed as written, except the entries that carry their own line.

2. **Decision:** `ElementColumn.LyricSlot` splits the measured case. A syllable slot holds
`(Lyric.Syllable lyric, widthSs, firstGraphemeWidthSs)`. A carrier slot holds `(Lyric.Carrier lyric)`, and the
accessors answer 0 for it, as for `NoLyric`. The mutable field and its setter go. The builder's switch on the
kind of lyric replaces `textOf`. The type stays one sealed type.

12. **Decision:** `ensureLyricFits` keeps its own `LyricMeasurement`: the fit must measure the script of the
editor's `lyricChain`, which the edit changes.

1. **`LyricFontMetrics.lyricBoxWidthSs` and `firstGraphemeWidthSs` take a `SyllableText`.** Both
   `isEmpty` returns and the `BreakIterator.DONE` branch are deleted. `ElementColumnBuilder` tests once
   for `Lyric.Syllable`, measures its text, and gives a carrier the width 0. `textOf` is deleted.
   - Evidence: `dom/SyllableText.java` refuses blank text (`from` returns `null`), and
     `font/TextMeasurement.textWidthSs` requires text that is not empty. The empty string arrives only
     from `textOf`, which stands for "a carrier" (`layout/ElementColumnBuilder.java:99,107-110,119`;
     `ide_find_references` on both accessors, production scope). For text that is not empty, the first
     `BreakIterator.next()` answers a boundary above 0, so no text reaches
     `layout/LyricFontMetrics.java:114-116`.
   - Ruled out: the `String` parameters. Each needs the empty guard, and accepts blank text that is no
     syllable.
   - Ruled out: a `Lyric` parameter. The metrics would then answer for a carrier, which has nothing to
     measure, while the column slot is what states that a carrier takes no width
     (`layout/ElementColumn.java:108`).

2. **`ElementColumn.MeasuredLyric` holds both widths: `(lyric, widthSs, firstGraphemeWidthSs)`.**
   `ElementColumn` derives `getLyricTextFirstGraphemeWidthSs()` from the slot: the second width of a
   `MeasuredLyric`, the "?" width of a `MissingLyric`, 0 for `NoLyric`, as today. Delete the mutable
   field, its setter and the `if (lyric != null)` in `buildColumn`. The `lyric != null` of `lyricSlotAt`
   stays, because an element can have no lyric.
   - Evidence: the field starts as the full width (`layout/ElementColumn.java:81`) and is overwritten
     after construction (`layout/ElementColumnBuilder.java:116-120`, setter
     `layout/ElementColumn.java:340`, its one caller). A column with a measured lyric and the wrong first
     width can exist. Readers: `layout/LyricLayoutBuilder.java:215,246` and
     `layout/HorizontalSpacingCalculator.java:790`.
   - Ruled out: leaving it to row 18f, which owns `ElementColumn`. No structure of that row has to be
     settled first.

3. **The clamp is dead. Delete `LineSpacing.interLineGapSs` and `MIN_INTER_LINE_GAP_SS`.**
   - Evidence: `ide_find_references songscribe.layout.LineSpacing` answers one call,
     `ui/component/score/StaffLinesLayout.java:125`, which passes `DEFAULT_INTER_LINE_GAP_SS` (3.0, above
     the minimum 2.0). The minimum has no other reader (`layout/LineSpacing.java:32,52`).

4. **`StaffPanel.ensureAllLineLayouts` returns the `LayoutResult` of each line, and `StaffLinesLayout`
   computes from that list.** Delete `layoutResultOf`: its `@Nullable`, its `instanceof LinePanel` test,
   and the `result == null` branch that reserves the minimum surround.
   - Evidence: the one `add` to a `StaffPanel` adds a `LinePanel` that is also in `linePanels`
     (`ui/component/score/StaffPanel.java:54-68`). `computeGeometry` first calls
     `ensureAllLineLayouts` (`ui/component/score/StaffLinesLayout.java:95`), which takes
     `requireLayoutResult()` from every one (`ui/component/score/StaffPanel.java:104-112`), and that
     throws rather than answer null. So `StaffLinesLayout.java:103-112,133-141` is unreachable.

5. **The gap between lines moves to `StaffLinesLayout`, as the private constant `INTER_LINE_GAP_SS`.**
   That class alone owns the distance between lines. The name loses "default", because nothing overrides
   the value.
   - Evidence: the one reader of `DEFAULT_INTER_LINE_GAP_SS` is
     `ui/component/score/StaffLinesLayout.java:125`, and no other code holds a line gap
     (`ide_search_text interLineGap`).

6. **`BELOW_LYRICS_ANNOTATION_MARGIN_SS` moves to `SystemStacker`, private, beside
   `ANNOTATION_MARGIN_SS`.** That class places an annotation and so owns its clearance (step 1, item 1).
   - Evidence: the one production reader is `layout/stacking/SystemStacker.java:173`
     (`ide_find_references`).

7. **`MIN_ABOVE_MIDLINE_SS` and `MIN_BELOW_MIDLINE_SS` move to `LayoutResult`, private.** `LayoutResult`
   owns the rule that a line's painted extents reach every staff position. With items 3, 5 and 6,
   `LineSpacing` then has no member: delete it, and its line in `guides/subsystems/line-layout.md`.
   - Evidence: the readers are `layout/LayoutResult.java:244,253` and the branch that item 4 deletes
     (`ide_find_references`). If item 4 is refused, the two stay readable from `StaffLinesLayout`, as
     constants of `LayoutResult`.
   - Ruled out: `engraving/Staff`. The values are sums of its constants, but the floor is applied only by
     the painted extents.

8. **Delete `InsetsSs`. `LyricEditor` holds two private `Ss` constants, the vertical padding (0.25) and
   the horizontal padding (0.5).** An editor padding that differs from side to side can then not be
   written.
   - Evidence: the one use of the record is `ui/component/LyricEditor.java:133`, and the four reads of
     `EDITOR_PADDING_SS` are `:327-330` (`ide_find_references` on both). Top equals bottom and left
     equals right, and the frame is centered on the text only while left equals right (the Javadoc at
     `:129-132`).
   - Ruled out: the record, moved beside the editor. It keeps four values of one type that a
     construction can transpose, for two facts.

9. **`lyricBoxMetricsSs(String)` keeps its `String`, and the empty guard of
   `TextMeasurement.lyricBoxMetricsSs` stays.**
   - Evidence: its one caller passes the text of the editor as typed, which is empty when the editor
     opens on no syllable (`ui/component/LyricEditor.java:725-726`; `font/TextMeasurement.java:133-135`).

10. **The `contentBelowStaffSs > 0.0` branch of `LyricRowGeometry` stays, and no type carries "never
    negative".**
    - Evidence: the branch is the rule for a line with nothing below its staff, not a guard
      (`layout/LyricRowGeometry.java:46-52,74-80`). The one producer floors the value at 0
      (`layout/stacking/VerticalStackingCalculator.java:98-100`).

11. **The distances of the system stay `double` with the `Ss` suffix, and `editorBoxHeightSs` stays
    `Ss`.**
    - Evidence: `guides/conventions/spatial-units.md` asks for no unit record in the paint path, where
      the renderers read the widths (`ui/renderer/LyricConnectorRenderer.java:74`). The values are all
      staff spaces, so an `Ss` type would not stop one distance passed for another.

12. **`LyricEditor.ensureLyricFits` keeps building its own `LyricMeasurement`.**
    - Evidence: it measures the script that the editor edits, fixed when the editor opens
      (`ui/component/LyricEditor.java:273,786`), and the renderer lays the line out for that script
      (`ui/component/score/LineRenderer.java:131`). `ScoreView.getLyricMeasurement()` answers the script
      that the document shows (`ui/component/ScoreView.java:1030-1032`), which nothing holds equal to it.

13. **`StaffLinesLayout.computeGeometry` stays `@Nullable`.**
    - Evidence: a `StaffPanel` has no child until `rebuildLayout`
      (`ui/component/score/StaffPanel.java:43-72`), so there is honestly no geometry
      (`ui/component/score/StaffLinesLayout.java:91-93`).

14. **`LyricMeasurement` gets no forwarding method for `metrics().rowGeometry()`.**
    - Evidence: `layout/LayoutResult.java:661` and `layout/LayoutEngine.java:227` read through the
      record. A forwarder would be a second name for one value of the metrics.
