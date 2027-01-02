# Document fonts in points, and editable page number and footnote fonts (#633)

**Status:** Complete

## Status Dashboard

| Phase | Description | Status | Sub-plan |
|-------|-------------|--------|----------|
| 1 | [Font sizes in points](#-phase-1-font-sizes-in-points) | ✅ Complete | — |
| 2 | [Font dialog](#-phase-2-font-dialog) | ✅ Complete | — |
| 3 | [Page number font in the song and its file](#-phase-3-page-number-font-in-the-song-and-its-file) | ✅ Complete | — |
| 4 | [Song Settings](#-phase-4-song-settings) | ✅ Complete | — |
| 5 | [Unit tests and fixture](#-phase-5-unit-tests-and-fixture) | ✅ Complete | — |
| 6 | [Compile and unit test gate](#-phase-6-compile-and-unit-test-gate) | ✅ Complete | — |
| 7 | [End-to-end tests](#-phase-7-end-to-end-tests) | ✅ Complete | — |
| 8 | [Guides](#-phase-8-guides) | ✅ Complete | — |
| 9 | [Rendering and strings](#-phase-9-rendering-and-strings) | ✅ Complete | — |

## The fonts, as every phase must build them

- **A font size is in points on paper**, a whole number, 1/72 inch each. `DocumentScale.pointsToDocPx` gives the document pixels that layout and drawing use. An AWT `Font` that `DocumentFont.resolve()` returns stays sized in document pixels, and that size is not a whole number.
- **Built-in fonts and ranges.** Every face but that of Bangla is one of Source Sans 3.

| `FontKey` | Built-in face | Built-in size | Least | Greatest |
|---|---|---|---|---|
| `TITLE` | SemiBold | 20 | 12 | 36 |
| `SUBTITLE` | Medium | 16 | 10 | 28 |
| `LYRICS` | Regular | 12 | 9 | 16 |
| `BLOCK_TEXT` (new) | Regular | 12 | 9 | 18 |
| `ATTRIBUTION` | Medium | 11 | 8 | 16 |
| `SUB_ATTRIBUTION` | Medium Italic | 11 | 8 | 16 |
| `ANNOTATION` | Medium | 11 | 8 | 16 |
| `BANGLA` | Tiro Bangla | 11 | 9 | 18 |
| `FOOTNOTE` | Medium Italic | 11 | 8 | 16 |
| `PAGE_NUMBER` (new) | Medium | 10 | 8 | 14 |

- **`LYRICS` is the font of the syllables under the staves, and `BLOCK_TEXT` that of the lyrics below the staves and the translation.** A file that states no block text font gives that role its lyrics font.
- **The tabs of Song Settings**, in order: Title, Attribution, Annotation, Lyrics, Text blocks, Footnotes, Page number, Reset. This replaces the tabs that Phase 4 names.

- **The font of the copyright line is fixed.** `font/CopyrightFont` gives it. No `FontKey`, file field or dialog row exists for it.
- **Files.** A MusicXML file that SongScribe writes declares `<supports type="yes" element="word-font" attribute="font-size"/>`. In a file with this declaration, every font size is in points. In a file without it, and in every `.mssw` file, every font size is in document pixels. The reader gives each font the nearest whole point, and adds nothing to the change report for that. A size whose nearest whole point is outside the range of its role becomes the nearest limit of the range, and the change report gets one entry for the role. A size that is not greater than 0 or not finite makes a MusicXML file a damaged document, and an `.mssw` file ignores it. A file that states no page number font gets the built-in one.
- **Bangla** gets no row in any dialog.
- Phases 1 to 5 leave the tree uncompiled between them. Add no adapter, overload or default to keep it compiling. Phase 6 compiles.

## ✅ Phase 1: Font sizes in points

**Status:** Complete  <br>
**Recommended model/effort:** Opus, medium — the unit change crosses the model, two file formats and every later phase

### Tasks

1. Read `.claude/rules/ide.md`, `.claude/rules/contracts.md`, `.claude/rules/java.md`, `guides/conventions/spatial-units.md`, `guides/subsystems/musicxml.md` and the section *The fonts, as every phase must build them* above. Follow `ide.md` for all Java exploration and refactoring.
2. In `src/main/java/songscribe/dom/DocumentScale.java`, add `static double docPxToPoints(DocPx)`, the inverse of `pointsToDocPx`. In the Javadoc of `pointsToDocPx`, delete the contrast with the size of a document font, which is no longer true.
3. In `src/main/java/songscribe/font/FontSize.java`:
   - State in the Javadoc of `points` that it is a size on paper, greater than 0. The constructor checks nothing, because the range belongs to the role.
   - Add `DocPx docPx()`.
4. Add `src/main/java/songscribe/font/FontSizeRange.java`: a record `(FontSize least, FontSize greatest)`. It has no method that checks or converts a size.
   - Add `src/main/java/songscribe/font/StatedFontSize.java`: a record `(double points)`, the size of a font as a file states it, before it is held to a range. Its constructor throws `IllegalArgumentException` for a size that is not greater than 0. A static factory takes a `DocPx`.
   - Write a full contract for, then add, `FontSize nearestIn(FontKey role, Consumer<? super RecordedChange> report)` on it. It gives the nearest whole point, where a half rounds up. When that is outside `role.sizes()`, it gives the nearest limit, and `report` gets one entry with the role and the limit. Clamp the rounded `long`, because a cast wraps a very large size.
   - This method is the only conversion of a number in a file to a `FontSize`.
   - Write a full contract for, then add, `List<FontSize> offeredSizes()` on `FontSizeRange`, the sizes that a list of this range offers: ascending, the first is `least` and the last is `greatest`, whatever the two are. Between them, the sizes are the whole sizes up to 14, every second one up to 28, and every fourth one above that. For 8 to 14 that is 8, 9, 10, 11, 12, 13 and 14. Name the numbers with constants.
   - Add the entry of the report: `ChangeHeading.FONT_SIZES_CHANGED`, `RecordedChange.fontSizeChanged` and `ChangeReason.FontSizeLimited`, with the strings `report.font.*` and `report.reason.font.size.*`.
5. In `src/main/java/songscribe/font/FontKey.java`, set the sizes and the ranges of the table above, add `PAGE_NUMBER`, and add `FontSizeRange sizes()`. Name each limit with a constant. `BLOCK_TEXT` and `BANGLA` share one range, and the four roles from 8 to 16 share another. Set the range before the built-in font, because the font reads the range of its role. State in the Javadoc of `sizes()` that the range of `BLOCK_TEXT` must hold that of `LYRICS`, because text blocks take the font of the lyrics in a file that states none for them, and that a page number of the greatest size and three digits fits beside the copyright line on the narrowest line.
6. In `src/main/java/songscribe/font/DocumentFonts.java`, `withFonts` and `stating` take a `Collection<DocumentFont>`, with at most one font for a role. `withFonts` gives one new instance with the fonts of those roles replaced, so that a change of several roles resolves each font once. `stating` gives `BLOCK_TEXT` the stated font of `LYRICS`, through `forRole`, when the file states none for it.
7. In `src/main/java/songscribe/font/DocumentFont.java`:
   - Its components are `(FontKey role, String psName, FontSize size)`. The constructor throws `IllegalArgumentException` for a size outside `role.sizes()`. This is the only check of the range. Add `withName`, `withSize` and `forRole`.
   - `resolve()` creates the font at `size.docPx()`. State in its Javadoc that the result is sized in document pixels.
   - Delete `of(Font)`. An AWT font does not say whether its size is in points.
8. In `src/main/java/songscribe/font/FontDescription.java`, change `full(Font)` to `full(DocumentFont)`. The family and the style come from `resolve()`, and the size from `size().points()`.
9. In `src/main/java/songscribe/io/musicxml/SupportedFeature.java`, add `FONT_SIZE(MusicXmlTags.WORD_FONT, MusicXmlTags.ATTR_FONT_SIZE)`. Its Javadoc says that a document that declares it states every font size in points, those of the font fields included, and that a document without it stated document pixels. `HeaderBuilder.buildEncoding` writes every constant, so it needs no change.
10. In `src/main/java/songscribe/io/musicxml/HeaderMapper.java`:
    - `read` takes a third parameter, `Set<SupportedFeature> features`. `SongMapper.map` computes `SupportedFeature.declaredIn(...)` once and gives it to both `HeaderMapper.read` and `MeasureMapper.map`.
    - `fontSize` makes a `StatedFontSize` inside `DocumentValidation.convert`, from points when `features` contains `FONT_SIZE` and from a `DocPx` otherwise. The mapper keeps the stated name and size of each role. `header` makes one `DocumentFont` for each role with `nearestIn`, after the whole head is read, so that a size that two elements state is reported once, and a size that a font field replaces is not reported.
    - Correct the contract of `read`: the unit of a font size, the refusal of a size that is not a finite number greater than 0, and the nearest limit and the report for a size outside the range of its role.
11. In `src/main/java/songscribe/io/ViewIO.java`, keep each stated size as a `StatedFontSize` of a `DocPx`. `getDocumentFonts(Consumer<? super RecordedChange> report)` makes each font once. Ignore a size that is not a whole number greater than 0, with an entry in the log. `LegacyBodyReader.fonts` takes the same consumer, and `SongIO` gives it `song::report`.
12. In `src/main/java/songscribe/io/musicxml/HeaderBuilder.java`, replace the literal of `MUSIC_FONT_SIZE`, which is four staff spaces in document pixels, with the same height in points, computed from four staff spaces through `DocumentScale`. Name the count of staff spaces.
13. Never call `getSize()` on a font that comes from a `DocumentFont` or a `DocumentFonts`, because it rounds a size that is not a whole number. Use `getSize2D()`. The production code has two such calls, `DocumentFont.of` and `FontDescription.full`, and tasks 7 and 8 remove both. The other calls of `Font.getSize()` are in `ui/dialog/fontchooser`, which is Phase 2.

## ✅ Phase 2: Font dialog

**Status:** Complete  <br>
**Recommended model/effort:** Sonnet, medium — the font chooser takes a typed font and a range, with a shape that is decided here

### Tasks

1. Read `.claude/rules/ide.md`, `.claude/rules/contracts.md`, `.claude/rules/java.md`, `guides/conventions/dialogs.md`, `guides/conventions/bindings.md` and the section *The fonts, as every phase must build them* above. Phase 1 made `FontSize` a size in points, added `FontSizeRange(FontSize least, FontSize greatest)` with `offeredSizes()`, `FontKey.sizes()` and `FontSize.docPx()`, changed `FontDescription.full` to take a `DocumentFont`, and deleted `DocumentFont.of(Font)`.
2. In `src/main/java/songscribe/ui/dialog/fontchooser/`, the chosen font is a `DocumentFont` everywhere. No AWT `Font` there has a size in points: an AWT font serves only to name a face or to draw the preview.
   - `FontChooser` holds the chosen `DocumentFont` in a field. There is no selection model. `setSelectedFont` sets the field before it changes a list, because the listener of a list does nothing when the selection names the current font.
   - `FontContainer.getSelectedFont()` and `setSelectedFont` take and give a `DocumentFont`, and `getSelectedSize()` gives a `FontSize`.
   - `FamilyListSelectionListener` takes the PostScript name of the face that `InstalledFonts.nearestFaceOf` gives: the one of the selected family that is nearest in style to the old one. `StyleListSelectionListener` takes the PostScript name of the font of the selected `StyleEntry`. Each keeps the selected size.
   - A change of the size alone keeps the stated PostScript name, also when no installed font has it.
   - `StylePane` still compares AWT fonts by their PostScript names: give it the font of `resolve()`.
3. In `panes/SizePane.java`, take a `FontSizeRange` in the constructor. The spinner takes its limits from it and starts at its least size, and the list holds its `offeredSizes()`. Delete `FONT_SIZE_BOUNDS`, `DEFAULT_FONT_SIZE`, `LAST_SIZE_AT_STEP_ONE` and the calculation in `initSizeListModel`.
4. Correct a defect of `SizePane`: after a typed size that is not in the list, a second such size has no effect, because the chooser observes only the selection of the list, which is then already empty. The spinner becomes the one holder of the size:
   - `setSelectedSize(FontSize)` writes the spinner, and `getSelectedSize()` reads it. The selection of the list follows the spinner, and a selection in the list writes the spinner.
   - `SizePane` offers the `NumericSpinner.committedValue()` of its spinner for observation. `FontChooser` changes the size of the chosen font through `bindings.onNotify` on it. Delete `SizeListSelectionListener`, and the two list-listener methods of `SizePane`.
5. In `FontChooser.java`, keep one constructor, `(MessageCenter, Bindings, DocumentFont)`, because `FontDialog` is the only caller. It starts with that font, and creates `sizePane` from `font.role().sizes()`.
6. `panes/PreviewPane.setPreviewFont` takes a `DocumentFont` and shows `ViewScale.NATURAL.toOutputFont(font.resolve())`, so that the preview has the size that the text has in the score at 100% zoom. A size in document pixels alone is wrong there, because a view pixel is not a document pixel on most displays.
7. Give `src/main/java/songscribe/ui/dialog/FontDialog.java` and `FontDialogController` a `DocumentFont` as the value that goes in and the value that comes out: they become `StandardDialog<DocumentFont, DocumentFont>` and `DialogController<DocumentFont, DocumentFont>`.
   - Make `DocumentFont` implement `songscribe.util.Copyable<DocumentFont>`, with a `copy()` that returns `this`, as `dom/Key` does. Delete `FontChoice` with `jet_brains_safe_delete`.
   - `populate` gives the font to the chooser, and `gather` returns that of the chooser. Neither converts or compares anything. State the promise in the class Javadoc of `FontDialog`: the font comes back with its stated name unless the user chooses another family or style, also when no installed font has that name.
   - The signatures are `FontDialog(MainFrame, MessageCenter, DocumentFont initialFont, DialogOps<DocumentFont, DocumentFont>)` and `static DocumentFont showDialog(MainFrame, MessageCenter, DocumentFont initialFont)`. The font states its role.
8. In `src/main/java/songscribe/ui/dialog/FontSettingRow.java`, the body of `choose` is `font.set(FontDialog.showDialog(mainFrame, messageCenter, font.get()))`. Delete its comment and its comparison. `describe` becomes `FontDescription::full`. In the class Javadoc, a font keeps its stated name until the user chooses another family or style, or the built-in font.
9. In `plans/open-findings.md`, delete the entry *Any work that changes the font chooser*, which this phase settles.

## ✅ Phase 3: Page number font in the song and its file

**Status:** Complete  <br>
**Recommended model/effort:** Opus, medium — one record becomes a class, with an equality that the layout compares and a full contract to write

### Tasks

1. Read `.claude/rules/ide.md`, `.claude/rules/contracts.md`, `.claude/rules/java.md`, `guides/subsystems/pagination.md` and the section *The fonts, as every phase must build them* above. Phase 1 added `FontKey.PAGE_NUMBER`.
2. In `src/main/java/songscribe/io/musicxml/MiscellaneousField.java`, add `PAGE_NUMBER_FONT("page-number-font")` and `PAGE_NUMBER_FONT_SIZE("page-number-font-size")` after the footnote fields. Add the case to the switch of `FontFields.from`, and the two fields to the font case of `HeaderMapper.applyMiscField`. Each switch has no `default`, so the compiler finds a case that is left out. `HeaderBuilder.buildMiscellaneous` writes every `FontKey` and needs no change. In the class Javadoc of `HeaderMapper`, add the page number to the roles that no credit and no element of `<defaults>` states.
3. In `src/main/java/songscribe/layout/PageFooter.java`:
   - Make `PageFooter` a final class with a private constructor. Its only factory stays `static PageFooter withNumbersIn(Font numberFont)`. It measures all ink itself, so that no instance holds ink that is not that of its fonts.
   - It holds the copyright line as one `MeasuredLabel` in the font of `CopyrightFont`. `MeasuredLabel` stays private and gets one factory, `of(String text, Font font)`, that measures the ink. The number of a page uses the same factory. Delete the accessors of the old record.
   - Two footers are equal when their number fonts are equal, as the class Javadoc says: write `equals` and `hashCode`, because `MainPanel` compares the `PageGeometry` that holds a footer.
   - Write a full contract for, then add, `public Row placeAcross(Ss width, int pageIndex)` and `public Ss inkHeight()`, which the footer preview of Phase 4 draws from. `placeAcross` gives the row of a strip that is `width` wide and `inkHeight()` high: the ink of the copyright line starts at the left edge of the strip, the ink of the number of the page `pageIndex` ends at its right edge, and the baseline is measured down from the top of the strip, which the highest ink of the copyright line and of the digits touches. `inkHeight()` is the distance from that highest ink to the lowest ink of the two. Build the row from the private `Span` and `MeasuredLabel`, as `placeWithNumber` does. Add no second placement of a label by its ink.
4. In `src/main/java/songscribe/ui/component/score/MainPanel.java`, `measureFooter` gives `PageFooter.withNumbersIn` the font of `FontKey.PAGE_NUMBER` in place of that of `FontKey.LYRICS`. Delete its Javadoc, which says that the song states no font for the number. A `FontChange` already reaches `measureFooter` through `allTextsDidChange`.
5. In `src/main/java/songscribe/dom/PageMargins.java`, correct the Javadoc of `LEAST_BOTTOM_MARGIN`: it is the room of a footer with a page number in its built-in font, and it is the same for every song, although a song states the font of its page numbers, because a change of a font must not make a margin illegal. The value does not change.

## ✅ Phase 4: Song Settings

**Status:** Complete  <br>
**Recommended model/effort:** Opus, medium — the layout of every dialog, the order of the bindings, and one tab that becomes four over a shared base class

### Tasks

1. Read `.claude/rules/ide.md`, `.claude/rules/contracts.md`, `.claude/rules/java.md`, `guides/conventions/dialogs.md`, `guides/conventions/bindings.md`, `guides/conventions/strings.md` and `guides/conventions/flatlaf-props.md`. Phase 1 added `FontKey.PAGE_NUMBER` and `DocumentFonts.withFonts(Collection<DocumentFont>)`. `FontSettingRow` edits the font of one role. `PageFooter.withNumbersIn(Font)` makes a footer, and Phase 3 added `PageFooter.placeAcross(Ss width, int pageIndex)` and `PageFooter.inkHeight()`.
2. The dialog has six tabs, in this order: Title, Attribution, Lyrics & Translation, Annotation, Footnotes, Footer. The last four replace the tab *Text*. Each of the four has the two sections that the Attribution tab ends with: *Fonts*, with one row, and *Preview*. On every tab, the window is never higher than the usable area of the screen: when the content does not fit, the preview gets a vertical scroll bar, and OK and Cancel stay on the screen.
3. In `src/main/resources/songscribe/strings.properties`, each key in alphabetical position:
   - Rename `dialog.song.settings.section.lyrics.translation` to `dialog.song.settings.tab.lyrics.translation`, and `dialog.song.settings.section.annotation` to `dialog.song.settings.tab.annotation`. The values stay.
   - Delete `dialog.song.settings.tab.fonts`.
   - Add `dialog.song.settings.tab.footer = Footer` and `dialog.song.settings.tab.footnotes = Footnotes`.
   - Add `dialog.song.settings.page.number = Page number:`.
   - Add `dialog.song.settings.preview.footnotes`, one value with `\n` between these lines:

     ```text
     The 53 pages of music in this book comprise a single, very long song. Sri Chinmoy originally
     wrote the words of the poem in 1945 as a birthday tribute to Sri Aurobindo. Fifty years later,
     on July 8, 1995, he set the poem to music. To date, this is Sri Chinmoy’s longest song. It was
     performed by many international singing groups in August 1995.
     ```

4. In `src/main/java/songscribe/ui/dialog/SongSettingsDialog.java`, add the component names of two rows in the form of the existing ones: `FOOTNOTES_FONT_LABEL` (`footnotes-font-label`), `FOOTNOTES_FONT_CHOOSE_BUTTON`, `FOOTNOTES_FONT_RESET_BUTTON`, and the same three for `PAGE_NUMBER_FONT_`. Add `FOOTNOTES_PREVIEW` (`footnotes-preview`), `FOOTER_PREVIEW` (`footer-preview`), `LYRICS_PREVIEW` (`lyrics-preview`) and `ANNOTATION_PREVIEW` (`annotation-preview`).
5. Add `src/main/java/songscribe/ui/dialog/FontSettingRows.java`: the font rows of one tab or of the whole dialog, an immutable list of `FontSettingRow` in the order of the rows. It has `void show(DocumentFonts fonts)`, which shows the fonts in every row, `DocumentFonts applyTo(DocumentFonts fonts)`, which gives `fonts` with the font of every row, `void onChange(Bindings bindings, Runnable action)`, which registers `action` with `Bindings.onNotify` on the font of every row, and a static factory that joins several `FontSettingRows` into one. All six tabs use it:
   - `applyTo` calls `DocumentFonts.withFonts` once with the fonts of its rows. Delete `FontSettingRow.applyTo`.
   - Each tab holds its rows as one `FontSettingRows` and answers it from `fontRows()`. Declare `fontRows()` in a package-private interface, `FontRowsTab`, that the six tabs implement.
   - Delete `withChosenFonts` from `SongSettingsTitleTab`, `SongSettingsAttributionTab` and `SongSettingsSingleFontTab`, and the two calls of `FontSettingRow.show` from the `populate` of each.
   - `SongSettingsDialog` joins the `fontRows()` of its six tabs, in tab order, into one `FontSettingRows`. `populate` calls its `show`, and `gatherFonts` returns its `applyTo(shownFonts)`. No tab shows or gathers a font itself.
   - The constructor of `SongSettingsDialog` calls `onChange(bindings(), this::repackToContent)` on the joined rows. The size of the window is fixed when it opens, so without this a larger font cuts off the preview. `repackToContent` resizes the window once, after the current event, so no order of registration matters. No tab packs again for a font. The Attribution tab keeps its own effect, because its preview also follows the text.
6. Keep every dialog on the screen, and let the preview of a tab scroll when it does not fit:
   - In `src/main/java/songscribe/ui/dialog/BaseDialog.java`, `pinSizeToPreferred` takes a `UsableArea` and makes the window no higher than it, after it adds the extra height. `repackToContent` gives it `UsableArea.ofScreenOf(dialog)`. `open` gives it the area at the stored location of the dialog, or that of the main window when none is stored, so it loads the `DialogGeometry` first. The button row keeps its height, because it is at the bottom of a `BorderLayout`.
   - `repackToContent` puts the window back at its old location, so a window that grows can put its buttons below the screen. Then move it with `UsableArea.clamp`, only as far as needed. State both promises in its Javadoc: the window lies on the screen, and it is no higher than the screen.
   - Give `BaseDialog.Tab` a `BorderLayout`. At the top is a panel with the `GridBagLayout` that the tab has now, to which `add` and `addSectionGap` add, so each control keeps its preferred height. The glue that `build` adds goes. Add `protected final void addYielding(JComponent component)`, which puts one component below that panel, in the center. It has at most its preferred height, and it alone gets lower when the tab is lower than its content. State that in its Javadoc. Put the component in a panel with a vertical `BoxLayout`, which obeys its maximum height.
   - `SongSettingsPreviewSection` puts its `SongSettingsPreviewPadding` into a `JScrollPane` with no border, a vertical scroll bar as needed and no horizontal one. Its maximum height is always its current preferred height. Set a unit increment of the vertical scroll bar with a named constant, because the default is one pixel. The Title tab, the Attribution tab and `SongSettingsSingleFontTab` add their `SongSettingsPreviewSection` with `addYielding`. The scroll bar covers only the empty right end of a `FixedWidthPreviewRow`.
   - In `guides/conventions/dialogs.md`, under *Tabs*, replace "declare at most one expanding component per tab" with the rule to add a component that can be higher than the screen with `addYielding`, one for each tab.
7. Add `src/main/java/songscribe/ui/dialog/SongSettingsFontsSection.java` beside `SongSettingsPreviewSection`: the titled section *Fonts* over a `FontSettingRows`, with the layout that `SongSettingsAttributionTab.createFontsSection` has. Delete `createFontsSection`, and have the Attribution tab add a `SongSettingsFontsSection`.
8. Give the previews of the font tabs the size that the page has, and the width of the line of the song:
   - Extract `src/main/java/songscribe/ui/component/score/MeasuredTextPreview.java` from `TitlePreview`: a public final component, with a public constructor and a public `setText`, that holds a `MeasuredText`, draws it with `MeasuredTextRenderer` at `ViewScale.NATURAL`, and has its padded size as preferred size. `setText(MeasuredText)` calls `revalidate()` and `repaint()`. Delete `TitlePreview`. `SongSettingsTitleTab` binds two `MeasuredTextPreview` objects to the text that the public method `TitleKind.wrapped` gives.
   - Delete `ScoreTextPreview`. Its font is in document pixels and it draws with no `ViewScale`, so its text does not have the size that it has in the score at 100% zoom, and it has its own line spacing.
   - Move `FixedWidthPreviewRow` from `SongSettingsTitleTab` to its own package-private file, and let its `setLineWidth` take an `Ss` and convert it with `ViewScale.NATURAL`, in place of `SongSettingsTitleTab.lineWidth`. Give it and its base class `SongSettingsPreviewRow` a parameter for the place of the preview in the row, an enum with the values centered and at the left. A text sample is at the left, because `FlowLayout` cuts a centered sample that is wider than the row at both ends. Every other preview is centered. In the Javadoc of `FixedWidthPreviewRow`, state that it keeps a wide sample from making the dialog wider, and cuts that sample at the right.
   - Add `src/main/java/songscribe/ui/component/score/FooterPreview.java`, a `JComponent` beside `MeasuredTextPreview`. Its one value is a record `Content(PageFooter footer, Ss lineWidth)`. `setContent` computes the row once, `footer.placeAcross(lineWidth, PAGE_INDEX)`, holds it, and calls `revalidate()` and `repaint()`. `PAGE_INDEX` is a named constant, the index of the page whose number is 12. Its preferred size is that of `PaddedBounds.of` over `lineWidth` by `footer.inkHeight()` at `ViewScale.NATURAL`. `paintComponent` applies `RenderingQuality`, then calls `PageFooterRenderer.render` with `ViewScale.NATURAL`, that strip at the origin of the padded bounds as the page, and a `PageFooterRenderer.Footer` of the held row with `CopyrightLine.SHOWN`. It measures, places and draws no text itself.
9. Make `SongSettingsSingleFontTab` an abstract tab with one font row, which it makes from a record that it is given: the title of the tab and a `FontSettingRow.Spec`. It answers that row from `fontRows()`. A subclass answers its preview from an abstract `preview()`, because it can build one only after the constructor of the tab has run. `initContents`, which runs later, builds the two sections: a `SongSettingsFontsSection`, and a `SongSettingsPreviewSection` over the `FixedWidthPreviewRow` of the preview.
   - It holds the line width of the song as a `ValueProperty<Ss>`, which its `populate(SongSettingsInput)` sets and to which it binds the width of the row. `SongSettingsDialog.populate` calls it for each of the four tabs, as it does for the Title and Attribution tabs.
   - It keeps the padding `FlatLafKey.DIALOG_SONG_SETTINGS_FONT_PADDING`. Its preview has the padding of `SongSettingsPreviewSection`, as on the other two tabs. Delete `SongScribe.dialog.song.settings.font.preview.padding` and its comment from `src/main/resources/songscribe/FlatLaf.properties`, because nothing uses it then.
   - Add the subclass `SongSettingsTextFontTab`: its row has the caption of `Spec.captionedFont`, and its preview is a `MeasuredTextPreview` bound to `MeasuredText.of(sample, font.resolve())` for the font of the row. It is also given the name of the preview and the sample text. The tabs Lyrics & Translation (`LYRICS`), Annotation (`ANNOTATION`) and Footnotes (`FOOTNOTE`) are three instances of it.
   - Add the subclass `SongSettingsFooterTab`: its row is that of `FontKey.PAGE_NUMBER`, with the caption `dialog.song.settings.page.number`, and its preview is a `FooterPreview` with the name `SongSettingsDialog.FOOTER_PREVIEW`. The preview shows the copyright line also, as the page does. Bind its content to a value computed from `PageFooter.withNumbersIn` with the resolved font of the row, and the line width.

## ✅ Phase 5: Unit tests and fixture

**Status:** Complete  <br>
**Recommended model/effort:** Sonnet, medium — tests derived from contracts that phases 1 to 3 wrote

### Tasks

1. Read `.claude/rules/ide.md`, `~/.claude/guides/design.md` (*The testing floor*), `guides/conventions/testing-common.md`, `guides/conventions/testing-unit.md` and the section *The fonts, as every phase must build them* above. Before you write a test method, check whether a method of the same shape exists beside it. If it does, make both rows of one table.
2. Add two test classes in `src/test/java/songscribe/font/`:
   - `StatedFontSizeTest`, over every `FontKey`: both limits give themselves, and half a point below the least gives the least, each with no report. One point below the least, one above the greatest and half a point above the greatest give the limit and one entry. A half rounds up. Each whole size in document pixels whose size in points is in the range of `TITLE` gives a size that is within half a point of it.
   - `FontSizeRangeTest`, over each different `sizes()` of `FontKey` and a range from 13 to 35, whose ends are at no step above 14: the offered sizes ascend from `least` to `greatest`, and they are the two ends and the sizes between them that the three rules of `offeredSizes` allow.
3. In `src/test/java/songscribe/io/musicxml/MusicXmlRoundTripSupport.java`, add the `<supports>` entry of `SupportedFeature.FONT_SIZE` to `SOFTWARE_ENCODING`, because the hand-built files state their sizes in points.
4. In `src/test/java/songscribe/io/musicxml/MusicXmlDamagedDocumentReadTest.java`, in `ANumberTheSongCannotHold`:
   - Read a size from `DocumentFonts.get(key).size().points()` in place of `getFont(key).getSize()`.
   - Add a test over every `FontSizePlace`: a file without the `<supports>` entry of `FONT_SIZE` that states 24 gives 15 points. `FontSizePlace` has a constant for `<word-font>`, `<lyric-font>`, a credit and a font field.
   - Add a damaged file for a font size of zero, a negative one, one that is no number and one that is not finite.
   - Add a test over each `FontKey`: a size one below the least of `key.sizes()` and one above the greatest, in the font fields of the role, open with that limit and give exactly one entry in the report. In `validFileCases`, each limit is accepted as it is. Correct the corpus in the Javadoc of the class.
   - Add a test: a title size that is too large in a credit and in a font field is reported once.
5. In `src/test/java/songscribe/io/musicxml/HeaderRoundTripTest.java`:
   - `fontsOwnedBy` gives each role a size that is in its range, is not its built-in size, and is the size of no other role, because a role that reads the size field of another is found only by its size. Derive them: go through the roles in ascending order of their greatest size, and give each the least free size.
   - `testAFileWithNoFontFieldsTakesTheFontsThatItsCreditsState` excludes `PAGE_NUMBER` also, because no credit states it.
   - Correct "the eight roles" in the class Javadoc. `ALL_ROLES` takes the new role from the enum, so the full round trip covers it.
6. In `src/test/java/songscribe/layout/PageFooterTest.java`, build each footer with the font of `FontKey.PAGE_NUMBER`, and take the text of the copyright line from `Strings.SONG_COPYRIGHT_NOTICE`:
   - `footers()` gives a footer with the built-in number font and one with the greatest size of `FontKey.PAGE_NUMBER.sizes()` in the same face.
   - The test of the 0.25 inch above the footer keeps the built-in font. Correct its Javadoc, which names the built-in lyrics font.
   - Add: in the built-in face, at the greatest size, a page number of three digits does not meet the copyright line on a line of `MarginLimits.LEAST_LINE_WIDTH`, and no ink of the row is above the bottom of the content when the bottom margin is `PageMargins.LEAST_BOTTOM_MARGIN`.
   - Add, over `footers()`: in the row of `placeAcross`, the ink of the copyright line starts at 0, the ink of the number ends at the width, and the baseline and `inkHeight()` are as the contract states them.
7. In the other callers of `PageFooter.withNumbersIn`, `layout/PageGeometryTest`, `layout/ScorePagesTest` and `ui/component/score/PageStackTest`, give it the font of `FontKey.PAGE_NUMBER` in place of the lyrics font.
8. In `src/test/java/songscribe/layout/LineLayouts.java`, the narrower lyrics font has the least size of `FontKey.LYRICS.sizes()`, and the wider one has the greatest.
9. Change `src/test/resources/fixtures/every-header-part.musicxml` to state points: add the `<supports>` entry, and give the sizes title 17, subtitle 12, lyrics 13, every attribution credit 9, sub-attribution 8, annotation 9, Bangla 12 and footnote 9. Add the two fields of the page number, with the size 12 and the face `SourceSans3SongScribe-Medium`. Each size differs from the built-in size of its role. Correct the Javadoc of `SongFixture.EVERY_HEADER_PART`. In `lyrics-taller-than-page.musicxml`, an older file, state 18 document pixels for `<lyric-font>` and 29 for the `underlyrics` credit, which are 11 and 18 points, and give the text 40 lines, so that it is higher than a page of each paper size. Change no other fixture: the others are older files, which the reader converts. In the Javadoc of `SongFixture.TEXT_BLOCKS`, replace "The lyrics font has size 18" with "The lyrics font is larger than the least size".
10. Add `src/test/java/songscribe/io/ViewIOTest.java`: give a `ViewIO.ViewReader` the elements `titlefontsize` with 32 and `lyricsfontsize` with 18, through `startElement11`, `characters` and `endElement11`. `getDocumentFonts` states 20 and 11 points, and reports nothing. Add a table for the lyrics: a size above and one below the range give the limit, the same size for the text blocks, and one entry; the texts `0`, `-5` and `large` give the built-in size and no entry. Without this test, a reader that takes the numbers as points gives every text of an `.mssw` song 1.6 times its size, with no error.
11. In `src/test/java/songscribe/e2e/SongSettingsDialogTest.java`, remove each use of what Phases 1 to 4 deleted, so that the test tree compiles. Run no e2e test.
    - `testChooseShowsTheChosenTitleFontAndResetShowsTheDefault`: give `FontDescription.full` the built-in `DocumentFont`, `FontKey.TITLE.builtInFont()`.
    - `testResetOnEachFontRowShowsAndCommitsTheBuiltInFontOfItsRole`: in place of `Strings.DIALOG_SONG_SETTINGS_TAB_FONTS`, the `LYRICS` row takes `Strings.DIALOG_SONG_SETTINGS_TAB_LYRICS_TRANSLATION` and the `ANNOTATION` row takes `Strings.DIALOG_SONG_SETTINGS_TAB_ANNOTATION`.
    - `testALyricsFontReachesTheTextBelowTheStavesOnOkAndLeavesItOnOneUndo`: select the tab with `Strings.DIALOG_SONG_SETTINGS_TAB_LYRICS_TRANSLATION`.

## ✅ Phase 6: Compile and unit test gate

**Status:** Complete  <br>
**Recommended model/effort:** Sonnet, medium — failures here can be real defects of the unit change

### Tasks

1. Read `.claude/rules/ide.md` and `.claude/rules/development.md`.
2. Run `ide_optimize_imports` on each Java file that `git status` lists as changed.
3. Run `./scripts/compile.sh --test`. It must report SUCCESS. Fix each error at its cause.
4. Run `./scripts/test.sh unit`, because the built-in font sizes reach more than 20 test classes. It must pass. When a test states a size or a length that came from a font size in document pixels, derive the new value from the contract of what it tests, and never copy the value that the code now gives.

## ✅ Phase 7: End-to-end tests

**Status:** Complete  <br>
**Recommended model/effort:** Sonnet, medium — real events, and captures of the footer

The main session runs the tests. A subagent can write them.

### Tasks

1. Read `.claude/rules/ide.md`, `.claude/rules/development.md` (*Choosing e2e targets* and *When to ask before an e2e run*), `guides/conventions/testing-common.md` and `guides/conventions/testing-e2e.md`. Search `plans/open-findings.md` for `SongSettingsDialogTest` and for `NumericSpinnerRangeTest`.
2. In `src/test/java/songscribe/e2e/SongSettingsDialogTest.java`:
   - `testResetOnEachFontRowShowsAndCommitsTheBuiltInFontOfItsRole`: the row of each font is on the tab of that font, by its `Strings.DIALOG_SONG_SETTINGS_TAB_` constant. Add rows for `FOOTNOTE` on the tab Footnotes, and for `PAGE_NUMBER` on the tab Footer. `BANGLA` is then the only role with no row. Correct the class Javadoc, which names two.
   - `testChoosingASizeInTheFontDialogResizesThePreview`: the preview font has the size that `ViewScale.NATURAL.toOutputFont` gives for the chosen `DocumentFont`. Compare with `getSize2D()` and a tolerance. Then type two sizes in the spinner, one after the other, that the list does not offer, 17 and 19: the preview takes each.
   - Add a test on `SongFixture.TITLE_FONT_NOT_INSTALLED`: after another size alone and OK in both dialogs, the song states the new size and the same name.
   - Add a test on `SongFixture.TWO_PAGES`: the font dialog of the page number lists sizes whose first and last are those of `FontKey.PAGE_NUMBER.sizes()`. After the least size and OK, the ink of the number, in the right quarter of the footer row, is less high, and the ink of the copyright line, in the left half, is as before. One Undo gives the footer its first pixels again. Use `ScoreDriver.footerRow` and `ScoreDriver.footerInk`.
   - Add a test that the footer preview changes when the page number font gets another size, with `capturePreview` and `requirePreviewChanged`.
   - Add a test on the tab Footnotes: after the greatest size of `FontKey.FOOTNOTE`, the preview is higher than before and wider than the line of the song, the dialog is as wide as before, and the scroll pane of the preview shows all of it with no scroll bar. Do not assert that the dialog gets higher, because the highest tab sets its height.
   - Add a test on the tabs Title, Attribution and Text blocks, one row for each: after the greatest size of the role, the preview is higher than before, the window and its OK button lie in the usable area of the screen, and the vertical scroll bar of the preview shows exactly when the preview is higher than its viewport. Do not assert that it shows, because that depends on the height of the screen.
   - Add a test of a preview that is higher than every screen: on `SongFixture.LONG_LAST_SYLLABLE`, a lyricist of so many lines that the preview of the attribution is higher than the usable area. The scroll bar shows, the window has the full usable height, and OK is on the screen.
   - Add a test on the tab Title of `SongFixture.LONG_LAST_SYLLABLE`, after *Reset all*, the greatest size of `FontKey.TITLE` and a subtitle: a title that wraps makes the preview higher, and the window keeps its height, which is less than that of the usable area, with no scroll bar.
3. In `src/test/java/songscribe/e2e/NumericSpinnerRangeTest.java`, correct the Javadoc of `INSIDE_VALUE`: it is inside the range of the walked spinner, and not of the font size of a title, whose greatest value is 36.
4. Find the e2e methods that load `SongFixture.FULL_LINE`, `FULL_TO_FINAL_BARLINE`, `OVERFULL_LINE` or `LONG_LAST_SYLLABLE`. The lyrics of an older file are now 1.5% narrower, or of another width, so a line that was just full can have room. For each fixture, choose one method that depends on how full the line is. When the line is no longer as its description in `SongFixture` says, change the syllables of the fixture.
5. Compile with `./scripts/compile.sh --test`. Run the new and changed methods first. Then run the methods of task 4, `SongSettingsDialogTest.testChooseShowsTheChosenTitleFontAndResetShowsTheDefault`, `SongSettingsDialogTest.testALyricsFontReachesTheTextBelowTheStavesOnOkAndLeavesItOnOneUndo`, `SongSettingsDialogTest.testAcceptingTheFontDialogUnchangedKeepsTheStatedNameOfATitleFontThatIsNotInstalled`, `SongSettingsDialogTest.testOkOnASongWithEveryPartOfItsHeaderOtherThanTheDefaultChangesNothing` and the `FONT_SIZE` case of `NumericSpinnerRangeTest.testOneEnterOnATypedValueInsideTheRangeCommitsItAndAcceptsTheDialog`. All must pass.

## ✅ Phase 8: Guides

**Status:** Complete  <br>
**Recommended model/effort:** Sonnet, low — the facts are stated here

### Tasks

1. Read `guides/conventions/guides.md`.
2. In `guides/concepts/spatial-units.md`, add the term *Point*: the unit of a font size that a user chooses or a file states, 1/72 inch on paper. Modeled by `FontSize`.
3. In `guides/conventions/spatial-units.md`, add the rule: take a font to measure with from `DocumentFont.resolve()`.
4. Search `guides/` and `src/test/manual/` for a page number in the lyrics font and for a font size in document pixels, and correct each sentence that is no longer true. Do not change `plans/184-632-page-setup.md`.

## ✅ Phase 9: Rendering and strings

**Status:** Complete  <br>
**Recommended model/effort:** Sonnet, medium — judgment of differences, and questions to the user

The main session does this phase itself, because it asks the user.

### Tasks

1. Run `./scripts/compare-rendering.sh HEAD`, or the last commit before this plan when its work is committed. Explain each difference. The expected ones are: text that is up to 8% larger or smaller, where the nearest whole point differs from the old size; the shifts of notes and blocks that follow from it; and a page number in its built-in font where the song has another lyrics font. An older song that now has a line that is too full is expected only where its lyrics got larger. Report each such song to the user.
2. Present the values of `dialog.song.settings.tab.footer`, `dialog.song.settings.tab.footnotes`, `dialog.song.settings.page.number` and `dialog.song.settings.preview.footnotes` in `src/main/resources/songscribe/strings.properties` to the user for approval, as `guides/conventions/strings.md` requires.
