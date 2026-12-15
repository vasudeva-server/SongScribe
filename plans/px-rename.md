# Rename bare `Px` names

- **Status:** Proposed. Approve each section, or change a row, before the edits start.
- **Rule:** `guides/conventions/spatial-units.md` forbids a bare `Px` suffix, except on the methods of `PixelDistance`. A value typed `DocPx` or `ViewPx` takes no suffix.
- **Regimes used below:**
  - `DocPx` is a pixel at 100% zoom. It comes from `DocumentScale.ssToPx` and `PageModel`.
  - `ViewPx` is a pixel in the zoomed view. It comes from `ViewScale.toViewPx`, from Swing coordinates, from mouse events, and from screen bounds.
- **Search:** the list is complete for names that end in `Px` (camel case) and in `_PX` (constants). It excludes the methods of `PixelDistance` (`positionPx`, `sizePx`) and every name that already ends in `DocPx` or `ViewPx`.

## Decision for the user

The constants in section 7 and the Swing size fields such as `sideViewPx` hold pixels that never scale with zoom: button sizes, dialog gaps, hit slop. Neither regime describes them. The tables propose `ViewPx`, because Swing paints them 1:1 on screen. State your choice before section 7 is edited.

## 1. Conversion methods that return a typed pixel value

| Current | New | Files |
| --- | --- | --- |
| `DocumentScale.ssToPx` | `ssToDocPx` | all callers, 15 |
| `PageModel.inchesToPx` | `inchesToDocPx` | `PageModel` |
| `PageModel.getPageWidthPx`, `getPageHeightPx`, `getTopMarginPx`, `getBottomMarginPx`, `getHorizontalMarginPx` | `getPageWidth`, `getPageHeight`, `getTopMargin`, `getBottomMargin`, `getHorizontalMargin` | `PageModel`, `ScoreView` |
| `InsetsSs.toInsetsPx` | `toDocInsets` | `InsetsSs`, `LyricEditor` |
| `ViewScale.toViewPx`, `toDocPx` | keep | they name their target type |

## 2. Font measurement (document pixels)

| Current | New | Where |
| --- | --- | --- |
| `TextMeasurement.textAdvancePx` | `textAdvanceDocPx` | `TextMeasurement`, `SongSettingsAttributionTab` |
| `TextMeasurement.extraInkAbovePx`, `extraInkBelowPx` | `extraInkAboveViewPx`, `extraInkBelowViewPx` | `TextMeasurement`, `TitleText`, `TextMeasurementTest` |
| `boundsPx` in `ReferenceInk.java:43` | `bounds` | `ReferenceInk` |
| `inkPx` in `TextBlock.java:140` and `TextBlockAttributionTest.java:91` | `ink` | both |

The two `extraInk` methods take `FontMetrics` ascent and descent from a view font. Confirm that regime before the rename.

## 3. Score components (view pixels)

| Current | New | File |
| --- | --- | --- |
| `leadingKeysPosPx` field, `getLeadingKeysPosPx`, `setLeadingKeysPosPx` | `leadingKeysPosViewPx`, `getLeadingKeysPosViewPx`, `setLeadingKeysPosViewPx` | `ScoreView`, `RenderContext` |
| `getSheetWidthPx` | `getSheetWidthViewPx` | `ScoreView` |
| `topMarginPx`, `bottomMarginPx`, `horizontalMarginPx`, `contentHeightPx`, `lineWidthPx` (locals and methods) | same names with `ViewPx` | `ScoreView` |
| `boundsPx` at `:1155` | `bounds` | `ScoreView` |
| `contentXPx` | `contentXViewPx` | `ScoreComponent` |
| `lineWidthPx` | `lineWidthViewPx` | `ScoreComponent`, `FootnotesComponent`, `TextPanel`, `TitleText` |
| `scoreMarginTopPx` | `scoreMarginTopViewPx` | `MainPanel` |
| `minHorizontalPaddingPx`, `minVerticalPaddingPx` | `minHorizontalPaddingViewPx`, `minVerticalPaddingViewPx` | `ScorePanel` |
| `widthPx`, `maxWidthPx`, `blockHeightPx`, `topInkPaddingPx`, `bottomInkPaddingPx`, `topGapPx`, `lineWidthPx` | `...ViewPx` | `TitleText`, `TitleKind` |
| `yPx` | `yViewPx` | `LyricTextRenderer` |

`LyricTextRenderer` paints inside the paint transform. Check that its `yPx` is a view value before the rename. If it is a document value, use `yDocPx`.

## 4. Overlays and tooltips (view pixels)

| Current | New | File |
| --- | --- | --- |
| `lineOriginPx`, `lastLineOriginPx`, `lineOriginInComponentPx`, `leftPx`, `topPx`, `rightPx`, `bottomPx` | `...ViewPx` | `LineOverlayComponent` |
| `viewportBoundsPx`, `pillSizePx`, `pillXPx`, `pillYPx` | `...ViewPx` | `InsertionPointOverlay` |
| `arcPx`, `strokeWidthPx`, `halfStrokeWidthPx` | `...ViewPx` | `LineRenderer` |
| `arcPx` at `:120` | `arcViewPx` | `InsertionPointOverlay` |
| `lastMouseScreenXPx`, `lastMouseScreenYPx`, `screenXPx`, `screenYPx` | `...ViewPx` | `PreviewCursorHider` |
| `dragPressScreenYPx`, `deltaYPx` | `dragPressScreenYViewPx`, `deltaYViewPx` | `NoteDragHandler` |
| `mouseXDocPx`, `cancelThresholdPx`, `connectThresholdPx` | `mouseXDocPx` stays; the other two become `...DocPx` | `GraceModeManager` |
| `shiftPx`, `baselineShiftPx` | `shiftViewPx`, `baselineShiftViewPx` | `UIUtils` |
| `cellHeightPx` (parameter and `KeyCellRenderer.cellHeightPx()`) | `cellHeightViewPx` | `UIUtils`, `KeyCellRenderer`, `KeyChangeDialog` |

## 5. Dialog and editor fields

| Current | New | File |
| --- | --- | --- |
| `paddingPx`, `rightPaddingPx`, `roundedAdvancePx`, `trailingCaretRoomPx`, `contentWidthPx`, `contentHeightPx`, `contentLeftPx`, `contentTopPx`, `fieldViewSlopPx`, `xLinePx`, `yLinePx`, `widthPx`, `heightPx` | `...ViewPx`, except `paddingPx`, which holds `DocPx` insets and becomes `paddingDocInsets` | `LyricEditor` |
| `sidePx` | `sideViewPx` | `ChevronMenuButton` |
| `titleRowWidthPx`, `subtitleRowWidthPx`, `lineWidthPx`, `horizontalPaddingPx`, `paddedWidthPx`, `setLineWidthPx` | `...DocPx` | `SongSettingsTitleTab` |

## 6. Test code

| Current | New | File |
| --- | --- | --- |
| `lineTopPx`, `annotationHeightPx` | `...ViewPx` | `BelowStaffAnnotationTest` |
| `scoreLeftMarginPx`, `letterMarginPx` | `...ViewPx` | `PreferencesDialogTest` |
| `leftPx`, `topPx`, `rightPx`, `bottomPx` | `...ViewPx` | `ScoreDriver` |

## 7. Constants (see the decision above)

`ViewPx` is proposed for all. The name changes from `X_PX` to `X_VIEW_PX`.

- `ResultTracker`: `MESSAGE_PADDING_PX`, `DIALOG_SIDE_PADDING_PX`, `BUTTON_GAP_PX`, `ARC_PX`, `SCORE_MARGIN_PX`, `SCREEN_MARGIN_PX`, `VERTICAL_PADDING_PX`, `HORIZONTAL_PADDING_PX`
- `SongSettingsDialogTest`: `MOVE_OFFSET_PX`
- `ZoomStatusBarPanel`: `BUTTON_SIZE_PX`, `CONTROL_GAP_PX`
- `GraceModeManager`: `GRACE_SLOP_PX` (document pixels, so `GRACE_SLOP_DOC_PX`)
- `KeyCellRenderer`: `CELL_PADDING_Y_PX`, `GLYPH_BOX_WIDTH_PX`, `GLYPH_BOX_HEIGHT_PX`, `LABEL_GAP_PX`, `LABEL_WIDTH_PX`
- `PopupToolbarButton`: `POPUP_GAP_PX`, `POPUP_BORDER_CORNER_RADIUS_PX`, `TOOLBAR_PADDING_X_PX`, `TOOLBAR_PADDING_Y_PX`
- `DurationListCellRenderer`: `VERTICAL_PADDING_PX`, `BASELINE_Y_PX`
- `UIUtils`: `SCREEN_MARGIN_PX`, `PREWARM_DIALOG_WIDTH_PX`, `PREWARM_DIALOG_HEIGHT_PX`, `OFFSCREEN_COORDINATE_PX`
- `BarlinePopupButton`: `ICON_SIZE_PX`
- `LineRenderer`: `SELECTION_RECT_STROKE_WIDTH_PX`, `SELECTION_RECT_ARC_PX`, `MIN_BAND_WIDTH_PX`
- `LineOverlayComponent`: `INK_PAD_PX`
- `ElementHitGeometry`: `MIN_HIT_SIZE_PX`
- `HitRegionBuilder`: `SLIDE_HIT_THICKNESS_PX`, `INCLUSIVE_EDGE_MARGIN_PX`
- `InsertionPointOverlay`: `TOP_MARGIN_PX`, `HORIZONTAL_PADDING_PX`, `VERTICAL_PADDING_PX`, `LINE_GAP_PX`
- `SweepRange`: `HEADER_GAP_PX`
- `MusicXmlRoundTripSupport`: `X_OFFSET_PX` (document pixels, so `X_OFFSET_DOC_PX`), and its import in `MusicXmlOffsetRoundTripTest`
- `KeyDisplay`: `LETTER_GLYPH_GAP_PX`
- `LyricEditor`: `LINE_BORDER_WIDTH_PX`, `EXTRA_VERTICAL_PADDING_PX`, `TEXT_FIELD_RESERVED_TRAILING_PX`, `MIN_TRAILING_CARET_ROOM_PX`, `LEADING_PAINT_SLACK_PX`, `TRAILING_PAINT_SLACK_PX`
- Test font sizes: `StringUtilsTest.CHARACTER_WIDTH_PX`, `TextBlockAnnotationTest.ANNOTATION_FONT_SIZE_PX`, `MetronomeContentTest.ANNOTATION_FONT_SIZE_PX`, `TextBlockAttributionTest.ATTRIBUTION_FONT_SIZE_PX`, `SUB_ATTRIBUTION_FONT_SIZE_PX`

A font size in pixels is a font point size, not a spatial distance. Name those `..._FONT_SIZE` with no unit, or leave them out of the rule. State your choice.

## Execution

1. Rename with `ide_refactor_rename`, `relatedRenamingStrategy: "none"`, one name at a time. A name that occurs in two classes needs one call for each declaration.
2. After the renames, read `git status --porcelain | grep -v '\.java$'` and restore any Markdown sentence that records history.
3. Run `ide_optimize_imports` on each changed file, then `./scripts/compile.sh --test`.
4. Run the unit tests for `ViewScaleTest`, `TextMeasurementTest`, `TextBlockAttributionTest` and `MetronomeContentTest`. Run each changed e2e test only when its file changed: `BelowStaffAnnotationTest`, `PreferencesDialogTest`, `SongSettingsDialogTest`.
