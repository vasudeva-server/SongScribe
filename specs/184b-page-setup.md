# Page Setup

Move horizontal layout authority from line width to margins. Add a per-document Page Setup (paper size, per-edge margins, mirrored/spread margins) persisted in MusicXML with true `<page-layout>` semantics, a macOS-style Page Setup dialog, and mirrored-margin printing. Line width becomes a derived value.

**Builds on:** pagination (`ScorePages`), page drawing (`PagePainter`) and printing (`ScorePrintable`). This spec changes what feeds `PageModel` and `ScorePages.Input`.

* * *
## Goals
1. **Per-document Page Setup** — paper size, per-edge margins, mirrored (inner/outer) margins with verso-first option; margins authoritative, line width derived; fully undoable; persisted with true MusicXML `<page-layout>` semantics

2. **Page Setup dialog** — new macOS-style dialog, the only UI for paper geometry

3. **Mirrored-margin printing** — inner/outer margin placement by page parity

* * *
## Current State
- The line width of the song (`StoredLayout.lineWidth`, which `Song.getLineWidthSs()` answers) is the canonical horizontal layout value. A song receives it as the constructor parameter `Song(Ss lineWidth)`, and a load receives it on the same route (`SongFileLoader.load`, the reader, `SongLoad.run`, `Song.newInLoad`), which a file that states a width replaces; the song holds the width in its `StoredLayout`, which no edit changes, and `ScoreView.relayoutPage` lays the page out. **There is no UI that writes it.** `SongSettingsDialog`'s Music tab carries only a tempo section; the Line Width section this spec used to describe there is already gone (`ui-dialog-interface.md` Phase 4). This spec is now the *only* route to the line width, not a replacement for an existing one.

- `ScoreView.openFile` rejects a file whose stored line width fails `PageModel.fitsEveryPageSize` (limit `PageModel.MAX_LINE_WIDTH_INCHES`).

- `PageModel` is all-static, reads `PrefsKey.PAGE_SIZE` in `getSize()`, has fixed `VERTICAL_MARGIN_INCHES = 0.5`, and derives horizontal margins by centering the line width in `getHorizontalMargin(size, lineWidth)`. `PageModel.getPrintableMargin()` is the least distance of any ink from each edge of the paper. `PageFooter` holds the copyright line, which stands on every page, and answers the height that a page has for content. `MainPanel.pages()` puts the line width, the page size and the `PageFooter` into `ScorePages.Input`. `ScorePrintable` makes the whole page of its paper imageable and gives `PagePainter` the content origin of each page.

- `<defaults><page-layout><page-width>` is **overloaded** to carry the line width (`HeaderBuilder.buildDefaults`, which sets `pageLayout.setPageWidth(...)` from the model line width; read by `HeaderMapper`, which gives the width to `SongLoad.run` in the `StoredLayout`). `<page-height>` and `<scaling>` are fixed write-forward; `<page-margins>` is never written. SongScribe-specific scalars ride in `<miscellaneous-field>` entries.

* * *
## Design
### 1. Page setup document model

New per-document state on `Song` (all mutation-tracked, see §6):

| Field | Type | Default (new documents) |
|-------|------|------------------------|
| `paperSize` | `PaperSize` enum | from `PrefsKey.PAGE_SIZE` |
| `topMarginInches` | `double` | 0.5 |
| `bottomMarginInches` | `double` | 0.5 |
| `leftMarginInches` (inner when mirrored) | `double` | 0.5 |
| `rightMarginInches` (outer when mirrored) | `double` | 0.5 |
| `mirroredMargins` | `boolean` | false |
| `versoFirst` | `boolean` | false |

- **`PaperSize` must be declared in `songscribe.dom`, not `songscribe.layout`.** `PackageDependencyTest.domMustNotImportLayout` (`src/test/java/songscribe/PackageDependencyTest.java:63`) forbids `dom` → `layout`, and `Song` will hold a `PaperSize` field. `DocumentScale` already lives in `dom` for the same reason, so the inches → px conversion `Song` needs is available there.

- `PaperSize` replaces `PageModel.Size` and offers a curated portrait-only list: **Letter, Legal, Tabloid, A3, A4, A5, B4, B5** (widths/heights in inches, following the existing `Size(double widthInches, double heightInches)` shape).

- Physical units (inches) are the storage unit for paper geometry, matching the existing `*_INCHES` constants; `PageModel` is where physical units convert to document pixels, so conversion to `DocPx`/`Ss` happens there (`LengthUnit.INCHES`, `DocumentScale`).

- `PrefsKey.PAGE_SIZE` remains, but now means "paper size for **new** documents" (and legacy loads, §5). The `PreferencesDialog` radio group is unchanged apart from label wording if needed. Margins/mirrored get **no** prefs surface — new documents start from the fixed defaults above.

### 2. Derived line width

The line width ceases to be stored:

```
lineWidthInches = paperWidthInches − leftMarginInches − rightMarginInches
lineWidthSs     = pxToSs(inchesToPx(lineWidthInches))
```

- `Song.getLineWidthSs()` remains (the rendering and layout code reads it) but computes from page setup. The width is no longer a field of `StoredLayout`, and the constructor parameter `Song(Ss lineWidth)` and the width of the load route become the page setup of a new document: the song receives its page setup as a constructor parameter, and a load receives the default page setup on the same route. Page layout refresh is driven by mutations (§6).

- **Validation** (enforced in the Page Setup dialog, §4):

  - every margin ≥ `PageModel.PRINTABLE_MARGIN_INCHES`. A margin equal to it is valid.
  - derived line width ≥ `MIN_LINE_WIDTH_INCHES = 5.0`
  - `MAX_LINE_WIDTH_INCHES` is deleted — the maximum is now implied by paper width minus the margin floors.

**`LayoutField.LINE_WIDTH_SS`, its `MutationReplayer` case and `ScoreView.updatePageLayout` are already removed.** One site remains: the new read path (§5) replaces `mapDefaults` in `io/musicxml/HeaderMapper.java`.

### 3. PageModel rework

`PageModel` stops reading prefs and becomes a view over the active `Song`'s page setup (instance created from a `Song`, or static methods taking one):

- `getPageWidthPx()` / `getPageHeightPx()` — from `paperSize`
- `getTopMarginPx()` / `getBottomMarginPx()` — from the document margins
- `getLeftMarginPx()` / `getRightMarginPx()` — from the document margins; when `mirroredMargins` is set these return the **centered equivalent** `(inner + outer) / 2` for screen layout; the true inner/outer values are exposed separately for print (§7)
- `getPrintableMargin()` — stays as it is: a constant of the app, in no document and in no dialog

`getHorizontalMargin(size, lineWidth)` (centering derivation) is removed.

**The printable margin is a minimum that nothing violates, whatever margins the document has:**

- **The page footer.** Every page has the copyright line, because the user can print any page alone. The page number, on a page that shows one, stands below it, with its lowest ink at the printable margin. `PageFooter` is built from the page setup in place of `PageModel.Size`. The bottom of the copyright line is at the bottom margin, or higher when the bottom margin is too small for the page number below the line. The content ends above the copyright line. A small bottom margin is therefore valid, and moves the copyright line and the content up on every page.
- **Text that is wider than the lines** can extend into the left and the right margin as far as the printable margin, and no farther. The two margins can differ, so `ScorePages.PrintableSpan` takes each side from its own margin. With mirrored margins, both sides take the smaller of the inner and the outer margin, so the text fits on a page of either parity.
- **What does not fit** gets `ContentFit.CUT`: it is drawn in the overflow color, and Print is refused. A page setup that causes this is valid.
- The copyright line and the page number are centered on the content area, not on the paper, so they stay below the music when the left and the right margin differ.

**Screen never zigzags.** Content is placed at the left margin; when `mirroredMargins` is on, the screen uses the centered-equivalent margins. The mirrored shift is print-only.

### 4. Page Setup dialog

New `PageSetupDialog extends StandardDialog`, category `EXCLUSIVE` (precedent: `SongSettingsDialog`, constructor line 108), designed to read like a typical macOS Page Setup dialog:

- Paper size combo (`PaperSize` list, dimensions shown in the active unit)
- Four margin fields with unit label (inch/cm per `PrefsKey.METRIC`, filtered to decimal input)
- "Mirrored margins" checkbox — relabels Left/Right ↔ Inner/Outer
- "First page is left-hand (verso)" checkbox — enabled only when mirrored
- Read-only derived line width display, updating live
- Validation per §2 in `isValidData()`, error alerts via `OptionDialogs` (`alert.*` keys); `setData()` commits (§6)
- String keys under `dialog.page.setup.*` per the strings taxonomy

Follow `StandardDialog`'s lifecycle contract: OK runs `verifyFocusedField()` → `isValidData()` → `setData()` → `repaintScore()`. Set `cancelButton.setVerifyInputWhenFocusTarget(false)` so an invalid margin field cannot block Cancel, mirroring `SongSettingsDialog` line 120.

**Menu/action**: `Actions.PAGE_SETUP_ACTION` — a `DialogOpenAction<>` opening `PageSetupDialog`, accelerator ⇧⌘P, flags `DISABLE_WHEN_PLAYING` + `OPENS_DIALOG`, inserted in the `FileMenu` constructor directly above `actions.printAction` (macOS convention).

### 5. MusicXML persistence

**New format** (written by `HeaderBuilder.buildDefaults`, read by `HeaderMapper.mapDefaults`):

```xml
<defaults>
  <scaling>…</scaling>                          <!-- unchanged, fixed -->
  <page-layout>
    <page-height>…</page-height>                <!-- real paper height, tenths -->
    <page-width>…</page-width>                  <!-- real paper width, tenths -->
    <page-margins type="both">                  <!-- non-mirrored -->
      <left-margin>…</left-margin> <right-margin>…</right-margin>
      <top-margin>…</top-margin> <bottom-margin>…</bottom-margin>
    </page-margins>
  </page-layout>
  …
</defaults>
```

- Mirrored margins write two `<page-margins>` elements with `type="odd"` and `type="even"` instead of one `type="both"`.
- All values in tenths via `MusicXmlUnits.ssAsTenths`. `paperSize` is recovered on read by matching width/height against the `PaperSize` table (nearest match).
- `versoFirst` has no native MusicXML slot → `<miscellaneous-field name="verso-first">` (written only when true), following the `MISC_SUB_ATTRIBUTION_FONT` pattern in `writeMiscellaneousFields` (lines 158-222) and `applyMiscField` (lines 548-597).
- Line width is **no longer stored** — it is derived on load from page width minus margins.
- The fixed copyright constant is written into `<identification><rights>` (currently write-forward anyway); the reader continues to ignore it.
- `<credit page>` attributes remain `1` — credits are display-only and re-derived from head data on read.
- Every emitted document must still pass `MusicXmlSchemaValidator`. The MusicXML 4.0 `page-layout` content model is `((page-height, page-width)?, page-margins*)`, so `<page-margins>` follows the height/width pair as written above.

**Legacy load** (both `.musicxml` without `<page-margins>` and `.mssw`):

- Detected by the **absence of** `<page-margins>` — no version marker.
- Old semantics apply: `<page-width>` is the line width. Recover:
  - `paperSize` ← `PrefsKey.PAGE_SIZE`
  - left = right = `(paperWidthInches − lineWidthInches) / 2`
  - top = bottom = 0.5″, mirrored/versoFirst off
- Rendering is pixel-identical to today (the same centering math). The file upgrades to the new format on next save.
- The line-width limit of `ScoreView.openFile` is kept, now checking the legacy line width against `paperWidthInches − 2 × PRINTABLE_MARGIN_INCHES`.

### 6. Undo / mutations

New `LayoutField` entries: `PAPER_SIZE(PaperSize.class)`, `TOP_MARGIN_INCHES(Double.class)`, `BOTTOM_MARGIN_INCHES(Double.class)`, `LEFT_MARGIN_INCHES(Double.class)`, `RIGHT_MARGIN_INCHES(Double.class)`, `MIRRORED_MARGINS(Boolean.class)`, `VERSO_FIRST(Boolean.class)`.

`FieldTypeValidator` rejects primitive expected types, so all seven must use boxed classes. Add the matching cases to `MutationReplayer.applyLayoutField` (`undo/MutationReplayer.java:199`).

`PageSetupDialog.setData()` wraps all changed fields in **one** `Song.withModification(label, …)` bracket — one `SongDidChangeNotification`, one undo step reverting the whole Page Setup commit. `ScorePages.Input` carries the page setup, so after a commit, an undo or a redo, `MainPanel.pages()` builds new `ScorePages`.

### 7. Mirrored-margin printing

**Mirrored margins apply in print only.** With `mirroredMargins` and more than one page: for each page, the content block is placed at the inner or outer margin according to page parity; `versoFirst` flips which parity is the left-hand (verso) page. A single-page document prints centered (the §3 centered-equivalent margins), matching the screen.

```
  versoFirst = false                 versoFirst = true
  ─────────────────                  ─────────────────
  p1 recto  [ inner │ content │ outer ]   p1 verso  [ outer │ content │ inner ]
  p2 verso  [ outer │ content │ inner ]   p2 recto  [ inner │ content │ outer ]
  p3 recto  [ inner │ content │ outer ]   p3 verso  [ outer │ content │ inner ]
```

Mirrored margins are a change of the content origin that `ScorePrintable` gives to `PagePainter`: its X follows the parity of the page. `PagePainter` centers the copyright line and the page number on the content area at that origin, so they move with the music. `ScorePages` and the paper of `ScorePrintable` do not change for mirrored margins.

* * *
## What Is Removed
- the stored width in `StoredLayout` (`Song.getLineWidthSs` stays, derived)
- `PageModel.Size` (replaced by `PaperSize`), `MAX_LINE_WIDTH_INCHES`, `getHorizontalMargin`, pref-reading singleton behavior
- Legacy `<page-width> = line width` **write** semantics (read path kept for legacy files)

* * *
## New / Modified Files
| File | Change |
|------|--------|
| `dom/PaperSize.java` | **New** — curated paper-size enum (in `dom`, not `layout` — see §1) |
| `dom/Song.java` | **Modified** — page-setup fields, derived line width, mutation plumbing |
| `layout/PageModel.java` | **Modified** — sourced from Song page setup; centered-equivalent margins |
| `layout/PageFooter.java` | **Modified** — built from the page setup |
| `layout/ScorePages.java` | **Modified** — page setup in `Input`; `PrintableSpan` with a margin for each side |
| `ui/renderer/PagePainter.java`, `CopyrightRenderer.java`, `PageNumberRenderer.java` | **Modified** — footer centered on the content area |
| `ui/component/score/ScorePagesLayout.java`, `PageStack.java` | **Modified** — left and top margin from the page setup |
| `ui/dialog/PageSetupDialog.java` | **New** — macOS-style page setup (StandardDialog, EXCLUSIVE) |
| `ui/action/Actions.java`, `ui/menu/FileMenu.java` | **Modified** — `PAGE_SETUP_ACTION` in File menu |
| `ui/ScorePrintable.java` | **Modified** — content origin by page parity under mirrored margins |
| `message/mutation/LayoutField.java` | **Modified** — seven new fields |
| `dom/MutationReplayer.java` | **Modified** — `applyLayoutField` cases for the seven new fields |
| `io/musicxml/HeaderBuilder.java` / `HeaderMapper.java` / `MusicXmlTags.java` | **Modified** — real page-layout write/read, legacy fallback, verso-first misc-field |
| `io/LegacySongLoader.java` (`.mssw` path) | **Modified** — center-derive margins on legacy import |
| `resources/songscribe/strings.properties` | **Modified** — dialog keys added; dead line-width keys removed |

* * *
## Testing

Unit tests only. Extend `MusicXmlDefaultsRoundTripTest`, which already covers the `<page-width>` line-width round trip and the write-forward-values-ignored-on-read case; its write/read plumbing comes from the static helpers in `MusicXmlRoundTripSupport`.

### Derivation math
- line width from paper size + margins, per `PaperSize` entry
- centered-equivalent margins under mirrored
- print parity placement with and without `versoFirst`
- single-page centered rule

### Validation
- margin floor (`PRINTABLE_MARGIN_INCHES`) on each of the four edges independently
- minimum derived line width rejected below `MIN_LINE_WIDTH_INCHES`
- per-unit (inch/cm) round-trips of the dialog values, both `PrefsKey.METRIC` states

### Printable margin
Extend `PageFooterTest` and `ScorePrintableTest` over every `PaperSize`, with each margin at the printable margin and at its default, with different left and right margins, and with mirrored margins on pages of both parities:

- all the ink of every page is in the printable area, or the song has `ContentFit.CUT`
- every page has the copyright line, and the page number is below it and does not touch it
- the copyright line and the page number are centered on the content area

### MusicXML round-trip
- `<page-layout>`/`<page-margins>` in both `type="both"` and `type="odd"`/`type="even"` forms
- verso-first misc-field written only when true, absent when false
- nearest-`PaperSize` recovery, including a width/height pair that matches no entry exactly
- emitted documents pass `MusicXmlSchemaValidator`

### Legacy load
- old `.musicxml` (no `<page-margins>`) and `.mssw`: center-derived margins reproduce the stored line width **exactly**
- the line-width limit of `ScoreView.openFile` against the new bound (`paperWidthInches − 2 × PRINTABLE_MARGIN_INCHES`)
- a legacy file re-saved emits the new format

### Mutations
- a Page Setup commit produces exactly one bracket and one `SongDidChangeNotification`
- undo restores all seven fields and the derived line width
- `FieldTypeValidator` coverage for the new `LayoutField` entries, including that `PAPER_SIZE` rejects a non-`PaperSize` value

* * *
## Non-Goals
- Preferences UI for default margins or default mirrored state
- Facing-pages (side-by-side spread) screen view
- Landscape orientation
- Third-party MusicXML import of page layout
- PDF, image, and SVG export
