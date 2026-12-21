# Design Pass 18a — Step 2 class design

## Decisions

### D1. Whether the inch has a type

**Decision:** Structure A. `DocumentScale.inchesToSs` returns an `Ss`, and `ssToInches` takes an `Ss`.
A's con is confined to the two callers at `PageModel.java:103,115`; B's cons hold at `:45-46` and `:104`.

Every length in inches is a bare `double`: the two dimensions of `PageModel.Size`
(`PageModel.java:52-53`), the four `*_INCHES` constants (`:38-46`), and the parameter and the result
of the two inch conversions, `DocumentScale.inchesToSs(double)` and `DocumentScale.ssToInches(double)`.
`ide_find_references` on `DocumentScale#inchesToSs(double)` answers two usages, `PageModel.java:103`
and `:115`; on `DocumentScale#ssToInches(double)` it answers one, `PageModel.java:111`. On
`PageModel.Size#widthInches()` it answers three and on `Size#heightInches()` one, all inside
`PageModel.java`. So no value in inches leaves `PageModel` except into those two conversions.

**Structure A — no inch type; the conversions are typed on the staff-space side.** Inches stay
`double` with the `Inches` suffix, and stay inside `PageModel`. `DocumentScale.inchesToSs` returns
an `Ss` and `ssToInches` takes an `Ss`, so `PageModel.java:103` stops wrapping a `double`, `:111`
stops unwrapping `lineWidth.value()`, and `:115` passes an `Ss` on.
- Pro: every value that crosses from `PageModel` to another type is `Ss`, `DocPx` or `LineWidth`;
  `guides/conventions/spatial-units.md` ("Pass an `Ss` on as it is") holds at `:111`.
- Con: `DocumentScale.inchesToSs(double)` still accepts a `double` in any unit. Its two callers
  (`PageModel.java:103,115`) pass only expressions over `*_INCHES` constants and `Size.widthInches()`.

**Structure B — an `Inches` record in `dom`, beside `Ss` and `DocPx`.** `Size` holds two `Inches`,
the four constants are `Inches`, and `DocumentScale` converts `Inches` to `Ss` and back.
- Pro: a `double` in staff spaces or pixels does not compile at the inch conversion.
- Con: all inch arithmetic is subtraction and scaling inside one expression (`PageModel.java:45-46`:
  the smallest width less twice the least margin; `:104`: the width less twice the default margin).
  `Inches` then either gains `minus` and `times` for these two expressions, or is unwrapped and
  wrapped again inside each of them, which leaves the unit a convention at the only two places
  that compute with it. `Size(Inches, Inches)` is as transposable as `Size(double, double)`
  (confirmation 6), so the record removes no check there.

Lean: A, because the queries above show that no inch value is held or passed outside
`PageModel.java`, so the one boundary an `Inches` type would guard is `PageModel`'s own constants.

## Confirmations

**Decision:** Confirmed as written, except 1 and 4, which carry their own line.

**1. `PageModel` stays one static type over the page-size preference; no page instance and no
interface.**

**Decision:** `PageModel` stays static, with no interface. The ruling against geometry for each `Size`
is withdrawn: giving the enum methods does not change `storedValue` (`PageModel.java:49-50`), so the
stated con is not a con. Step 3 decides where the per-size geometry sits (record, *Findings raised*),
and confirmation 6 needs the default width for each `Size` to check its invariant.
 What varies is the paper size, and it varies as data: `Size` has two constants and no
behavior of its own beyond three accessors (`PageModel.java:48-74`). The preference is read in one
place, `getSize()` (`:79`), and is process-wide: `ScoreViewController.prefsDidChange` relays a
change of `PrefsKey.PAGE_SIZE` to `relayoutPage` (`ScoreViewController.java:328`), and
`ide_find_references` on `PrefsKey#PAGE_SIZE` over `src/main` answers three usages
(`PageModel.java:79`, `PreferencesDialog.java:206`, `ScoreViewController.java:328`). No caller asks
for the geometry of a size other than the preferred one: `ide_find_references` on
`PageModel#getSize()` answers three usages, all in `PageModel.java` (`:83,87,104`). The structure
ruled out is one type, the enum, that also holds the margins, the line-width limit and its own
preference read: a value stored in the preferences file and shown as two radio buttons
(`PreferencesDialog.java:202-206`) would then change whenever the margin policy changes.

**2. `Size` stays nested in `PageModel`.** Outside `PageModel.java` it is used only as an opaque
preference choice: `PreferencesDialog.java:202-206`, and the tests `PrefsTest` and
`PreferencesDialogTest` (the reference query on `songscribe.layout.PageModel`, 67 usages, shows no
other). Its dimensions are read only by `PageModel` (the queries of D1). The paper size and the page
geometry are two concepts with one type each; the nesting states that the second is the only reader
of the first.

**3. The page geometry and the line-width rules are one concept and stay one type.**
`getDefaultLineWidth` (`:102`), `fitsEveryPageSize` (`:110`) and `getHorizontalMargin` (`:98`) each
state where a line sits across the page: with the default margin, with the least margin, and with
the margin the line's own width leaves. All three read `Size.widthInches()` and the margin
constants of `:40-46`. A second type for them would hold three methods and take every one of its
inputs from `PageModel`.

**4. The vertical margin is one concept with two accessors; it becomes one.**

**Decision:** Merge, as written, and also in `ScoreView.layoutPage` (`ScoreView.java:880-881`). The
model states one value, `VERTICAL_MARGIN_INCHES` (`PageModel.java:38`), and no caller separates top
from bottom (`ScoreView.java:864,887,889`), so the user sees no change.
 `getTopMargin`
(`PageModel.java:90-92`) and `getBottomMargin` (`:94-96`) have the same body over the one constant
`VERTICAL_MARGIN_INCHES` (`:38`), while the horizontal margin has one accessor used for both sides
(`ScoreView.java:884,886-891`). The duplication repeats in the caller: `ScoreView.topMarginViewPx`
(`:867-869`) and `bottomMarginViewPx` (`:871-873`) have the same body, and both values go to
`pageHeightForContent` only to be added (`:852-853,864`). The structure is one
`PageModel.getVerticalMargin()`, one `ScoreView.verticalMarginViewPx()`, and
`pageHeightForContent` taking the one margin. Keeping two accessors has this con: the two bodies at
`PageModel.java:91` and `:95` are one statement written twice, and so are `ScoreView.java:868` and
`:872`.

**5. The limit of a line's width stays behind `PageModel.fitsEveryPageSize`, and `LineWidth` does
not take it.** `MAX_LINE_WIDTH_INCHES` (`:44-46`) is private and has one reader (`:111`);
`ide_find_references` on `PageModel#fitsEveryPageSize(Ss)` answers one usage, `ScoreView.java:328`.
`Song` has no member that changes its line width (`jet_brains_find_symbol` `Song/*LineWidth*`
answers `getLineWidthSs` only), so every line width comes from `getDefaultLineWidth`
(`SongDocument.java:74`, `ScoreView.java:323`) or from a file (`HeaderMapper.java:151`), and the
one check at `ScoreView.java:328` covers the file. Moving the limit into the constructor of
`LineWidth` is ruled out twice: `dom` may not import `layout`, where the paper sizes are
(`PackageDependencyTest.domMustNotImportLayout`), and a failure of `LineWidth::new` at
`HeaderMapper.java:151` is converted to a damaged-file refusal by `DocumentValidation.convert`,
while a line too wide has its own alert (`ScoreView.java:330`, `Strings.ERROR_LINE_WIDTH_TOO_LARGE`).
Pass 16e rejected a load-result variant for the same case (`plans/design-pass-register.md:585-588`).

**6. Two invariants that no type carries, and their owners.** Step 3 decides the form of each.
- *The default line width fits every page size.* `getDefaultLineWidth` (`:102-105`) takes the
  preferred size's width less twice `DEFAULT_HORIZONTAL_MARGIN_INCHES` (0.5); the limit (`:44-46`)
  is the narrowest size's width less twice `MIN_HORIZONTAL_MARGIN_INCHES` (0.25). The widest default
  is 8.5 − 1.0 = 7.5 in and the limit is 8.27 − 0.5 = 7.77 in, so the invariant holds only because
  the two widths in `Size` differ by less than 0.5 in. A third size narrower than 8.0 in breaks it:
  a new song made at Letter is then refused at `ScoreView.java:328` when its saved file is opened.
  Owner: `PageModel`, which declares both margins and reads `Size.values()`.
- *A size's width and height are not transposed.* `Size(double widthInches, double heightInches)`
  (`:56`) takes two adjacent `double`s at `:49-50`. Owner: `Size`.

**7. No dead member.** The reference query on `songscribe.layout.PageModel` (67 usages) shows a
production caller for each public member: `getDefaultLineWidth` (`SongDocument.java:74`,
`ScoreView.java:323`), `fitsEveryPageSize` (`ScoreView.java:328`), `getPageWidth` (`:848`),
`getPageHeight` (`:850`), `getTopMargin` (`:868`), `getBottomMargin` (`:872`),
`getHorizontalMargin` (`:884`), `Size` (`PreferencesDialog.java:202-206`). `getSize`,
`Size.widthInches`, `Size.heightInches` and `DEFAULT_HORIZONTAL_MARGIN_INCHES` are read inside
`PageModel.java` (the queries of D1 and confirmation 1; `ide_find_references` on
`PageModel#DEFAULT_HORIZONTAL_MARGIN_INCHES` answers one usage, `:104`). `Size.storedValue` is
read through `PrefsValue` (`Prefs.getChoice`, `PageModel.java:79`).
