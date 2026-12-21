# Design Pass 18a — Step 3 unrepresentable states and placement

**Guards retired: 1** — the `Math.max(0, …)` of `PageModel.getHorizontalMargin` (`PageModel.java:95`),
confirmation C5. `@Nullable` retired: 0; `PageModel.java` declares none and holds no nullable value
(C11).

**Types introduced to carry an invariant now checked at runtime: 0.** The only runtime check in the
target that a type could carry is the `LineWidth` constructor (`LineWidth.java:29-35`), which is
outside the target and stays (C10). The two invariants that no type carries are in D1 and C9.

## Decisions

### D1. What carries "the default line width fits every page size"

**Decision:** None of A, B and C. `Size.defaultLineWidth()` answers
min(`widthInches − 2 · DEFAULT_HORIZONTAL_MARGIN_INCHES`, `MAX_LINE_WIDTH_INCHES`), so the default fits
every size by construction, and today's widths do not change. A is a guard whose one producer is a
source edit; B is none of the three kinds of the testing floor (`design.md`); C changes what the user
sees only to buy structure. Question 1 is not asked. C3 stands.

Today the invariant holds by arithmetic on constants. `getDefaultLineWidth` (`PageModel.java:98-101`)
answers the preferred size's width less `2 * DEFAULT_HORIZONTAL_MARGIN_INCHES` (0.5): 7.5 in on
Letter (8.5), 7.27 in on A4 (8.27). `fitsEveryPageSize` (`:106-108`) accepts up to
`MAX_LINE_WIDTH_INCHES` (`:44-46`), the narrowest width less `2 * MIN_HORIZONTAL_MARGIN_INCHES`
(0.25): 7.77 in. A size narrower than 8.0 in makes a new song's saved file fail
`ScoreView.openFile` (`ScoreView.java:328`) at the next open. The producer is an edit of `Size`
(`:48-51`), nothing at runtime. `ide_find_references` on `PageModel#getSize()` answers three usages,
all in `PageModel.java` (`:83,87,100`), so no code asks for a default width except the preferred
size's.

Nothing here can make the invariant structural without changing what the user sees (structure C).
A and B are the two ways to leave the invariant a relation between constants, and are the answer only
if the user answers Question 1 "keep".

**Structure A — one check when `PageModel` is initialized.** A static initializer iterates
`Size.values()` and throws when `size.defaultLineWidth()` (C3) exceeds `MAX_LINE_WIDTH_INCHES`,
comparing in inches, so it does not read the dpi.
- Pro: an edit of `Size` that breaks the invariant fails on the first run of the app and of every test
  that reaches `PageModel`; no test exists for it.
- Con: adds one guard. Its one producer is a source edit, and a failure makes `PageModel` unloadable
  for the whole process (`ExceptionInInitializerError`, then `NoClassDefFoundError` at every later
  use, `ScoreView.java:323,848`).

**Structure B — no check; a unit test over `Size.values()` in step 5.** The test states "the default
line width of every size is accepted by `fitsEveryPageSize`" (an invariant spanning the constants,
the testing-floor kind).
- Pro: no guard in production code.
- Con: the test runs only when named. An edit of `Size` that does not run it ships the break, and a
  user's new song is then refused when reopened.

**Structure C — the default width does not depend on the size** (Question 1, answer "same"). The
default is the narrowest size's width less `2 * DEFAULT_HORIZONTAL_MARGIN_INCHES`, so it is at most
the limit by construction (0.5 margin against 0.25 margin, for any set of sizes). `getDefaultLineWidth`
stays on `PageModel`, reads no preference, and C3 does not exist.
- Pro: the invariant is structural; no guard and no test.
- Con: a new song on Letter is 7.27 in wide and not 7.5 in. Existing songs are unchanged, because a
  file states its width (`HeaderMapper.java:151`).

### D2. The type that `getHorizontalMargin` takes

**Decision:** Structure A. B converts back from view pixels to document pixels (`ScoreView.java:876-878`).
The difference of at most one pixel is rounding against widths that `sizePx()` rounds up
(`LineComponent.java:374`), not a change in behavior. Correct the comment of `relayoutPage`
(`ScoreView.java:832-833`) in the same change.

`getHorizontalMargin(DocPx lineWidth)` (`PageModel.java:94-96`) has one production caller,
`ScoreView.layoutPage` (`ScoreView.java:876-878`), which builds the `DocPx` from the integer
`lineWidthViewPx` that `relayoutPage` rounded from the song's `Ss`
(`ScoreView.java:834`: `toViewPx(getSong().getLineWidthSs()).positionPx()`, then
`viewScale.toDocPx(new ViewPx(...))`). `ide_find_references` on `ScoreView#layoutPage(int)` answers
one usage, `:834`.

**Structure A — it takes the song's line width as an `Ss`.** The margin is
`inchesToDocPx((size.widthInches - ssToInches(lineWidth)) / 2)` (C4), so no `Ss` is unwrapped.
`layoutPage` takes no parameter and `relayoutPage` calls `layoutPage()`.
- Pro: the margin is a function of the song's width and not of that width rounded to a view pixel
  and converted back (`guides/conventions/spatial-units.md`: hold and compute in staff spaces, convert
  at the caller's boundary). Zoom no longer enters the margin's input.
- Con: the border that `layoutPage` sets can differ by one view pixel from today's at some zoom
  levels, because the line width no longer passes through `positionPx()` before the margin is halved.
  The line components size from `sizePx()` (`LineComponent.java:374`), which rounds up, so neither
  border is exact against them.

**Structure B — it keeps `DocPx`.**
- Pro: the border is the same pixel as today's.
- Con: the margin is computed from a width that is up to half a view pixel off the song's, and a
  `DocPx` is recovered from a `ViewPx` that was rounded from an `Ss` — a conversion back from a
  pixel regime that `spatial-units.md` forbids.

## Confirmations

**Decision:** Confirmed as written, except these. C4: `DocumentScale.inchesToDocPx` converts with the
fixed scale of C14, not with the display dpi. C5: the e2e fixture `ScoreDriver.newDocument`
(`ScoreDriver.java:137`, `SongFactory.TEST_LINE_WIDTH`, 90 Ss) is 6.2 in at the fixed scale of C14, so it
fits every page and needs no change. C7: `MAX_LINE_WIDTH_INCHES` is also read by `Size.defaultLineWidth()`.
C10 stands for a new reason: a file states its own width, and a file wider than the limit is refused
(Q3).

**C14. `DocumentScale` takes a fixed size for a staff space.** Added by the advisor check under Q2.
`DocumentScale` declares `STAFF_SPACE_MILLIMETERS = 1.75` and derives the staff spaces per inch
(about 14.514) and the document pixels per inch (about 116.11) from it. `inchesToSs` and `ssToInches`
(`DocumentScale.java:62,66`) use it and no longer read `GraphicUtils.getDpi()`. The value is the scale
that every file already states: `HeaderBuilder` writes 7 mm per 40 tenths (`SCALING_MILLIMETERS`,
`SCALING_TENTHS`), and `PAGE_HEIGHT_TENTHS` 1596 is 11.0 in at that scale. `HeaderBuilder` derives its
scaling from the same constant, so the fact is stated once.

**C15. `ViewScale.factor()` carries the display.** Added by the advisor check under Q2.
`ViewScale.factor()` (`ViewScale.java:74`) becomes the zoom times the display dpi over the document
pixels per inch of C14, so 100% is life-size. Every production reader goes through it
(`ViewScale.java:80,85,90,95,99`, `LineInvariants.java:169`, `LineComponent.java:210`,
`SongSettingsAttributionTab.java:629`), so the paint transform, hit testing, fonts and the page size
follow. `ViewScale.IDENTITY` carries the display too, so a preview matches the score at 100%. With no
display (headless), the factor is the zoom alone. `SongSettingsAttributionTab.java:605-606` uses a `DocPx`
as a Swing size; it becomes `ViewScale.IDENTITY.toViewPx(...)`, as `SongSettingsTitleTab.java:221` does.
`guides/subsystems/zoom.md` and the Javadoc of `DocPx` (`DocPx.java:5`, "i.e. 100% zoom") are corrected.
No print or export path exists (`PrintAction.java:56`).

**C1. `getPageWidth` moves onto `Size` as `Size.pageWidth()`, and `PageModel.getPageWidth` is
deleted.** The width in document pixels is a function of one `Size` value: `inchesToDocPx(widthInches)`
(`PageModel.java:82-84`). `Size` owns the width, so `Size` owns what is derived from it, and
`widthInches` and `heightInches` need no reader outside `Size` (C7). Its one caller becomes
`PageModel.getSize().pageWidth()` (`ScoreView.java:848`); `ide_find_references` on
`songscribe.layout.PageModel` over production files answers that one usage of `getPageWidth`. If this move is refused, the width stays
on `PageModel`, and `Size.widthInches()` stays public. Keeping a `PageModel.getPageWidth()` that
returns `getSize().pageWidth()` is ruled out: it restates the call it forwards to.

**C2. `getPageHeight` moves onto `Size` as `Size.pageHeight()`, and `PageModel.getPageHeight` is
deleted.** The same reason as C1 (`PageModel.java:86-88`; its one caller is `ScoreView.java:850`).
If refused, the height stays on `PageModel`.

**C3. `getDefaultLineWidth` moves onto `Size` as `Size.defaultLineWidth()`, and
`PageModel.getDefaultLineWidth` is deleted — unless D1 takes structure C.** It is a function of one
`Size` value (`PageModel.java:98-101`), and D1 A and B need it for each size, not only the preferred
one. A static `defaultLineWidth(Size)` on `PageModel` is ruled out: it is a function of one type's
value placed on another. The callers become `PageModel.getSize().defaultLineWidth()`
(`SongDocument.java:74`, `ScoreView.java:323`). If D1 takes structure C, this item does not exist and
`PageModel.getDefaultLineWidth()` stays as it is, without a size.

**C4. `inchesToDocPx` moves from `PageModel` to `DocumentScale`.** `PageModel.inchesToDocPx`
(`PageModel.java:110-112`) converts inches to document pixels through `inchesToSs`, which unwraps the
`Ss` that step 2 made it return to cross into `ssToDocPx(double)`. The mapping of inches to pixels
belongs to `DocumentScale`, which already holds `inchesToSs` and `ssToInches` and reads the dpi
(`DocumentScale.java:61-67`). `DocumentScale.inchesToDocPx(double)` is `new DocPx(inches * dpi)`, and
`inchesToSs` becomes `toSs(inchesToDocPx(inches))`. After it, no call unwraps an `Ss` to cross a call.
`ide_find_references` on `DocumentScale#inchesToSs(double)` answers two production usages,
`PageModel.java:99,111`; the second goes. The moved formula is exact where the old path was
inches→`Ss`→`DocPx`, so a page width differs by at most a floating-point rounding step.

**C5. The `Math.max(0, …)` of `getHorizontalMargin` is deleted.** No production caller can produce a
line wider than the page. The width reaches `layoutPage` only from `getSong().getLineWidthSs()`
(`ScoreView.java:834`); a song's width is final (`Song.storedLayout` is `final`, `StoredLayout` is
immutable, and `ide_find_references` on `StoredLayout#ofNewSong(LineWidth)` answers three usages:
`Song.java:105`, `LegacySongLoader.java:63` and a test fixture) and comes from the default width, which
fits (D1), or from a file that passed `fitsEveryPageSize` at `ScoreView.java:328`.
`ide_find_references` on `SongDocument#SongDocument(Song,ChangeReport,File)` answers two production
usages (`SongDocument.java:74`, `ScoreView.java:333`) and two test usages. A width that fits is at
most the narrowest page's width less 0.25 in, so the margin is at least 0.25 in on every size. The
guard is deleted with no replacement.

**C6. `DocumentScale.ssToDocPx(double)` stays a `double` parameter.** `ide_find_references` answers
four production callers outside `DocumentScale`, and each holds a `double` in staff spaces, as the
layout system does (`GraceModeManager.java:653,665` over a column's X and a right edge,
`SongSettingsAttributionTab.java:605-606` over `content.widthSs()`/`heightSs()`). Typing it `Ss` makes
each of the four wrap a `new Ss(...)` that the method unwraps at once, which is the pattern
`spatial-units.md` forbids ("never unwrap one to cross a call and wrap the double again on the other
side"). After C4 and D2 A, `PageModel` calls it nowhere, so no `Ss` is unwrapped to reach it; the one
unwrap left is `DocumentScale.ssToInches` (`DocumentScale.java:66`), inside the type that owns the
scale.

**C7. Visibility follows use.** After C1–C3, `Size.heightInches()` has no reader and is deleted;
`Size.widthInches()` (`PageModel.java:62`) is read only by `PageModel` for the limit (`:45`) and the
margin (D2 A), and loses `public`; `DEFAULT_HORIZONTAL_MARGIN_INCHES` (`:40`) is read only by
`Size.defaultLineWidth()` and loses package visibility (`ide_find_references` answers one usage,
`PageModel.java:100`). `getSize()` (`:78`) is now read outside `PageModel`
(`ScoreView.java:323,848,850`, `SongDocument.java:74`) and stays public.

**C8. `fitsEveryPageSize` keeps its `Ss` parameter.** The predicate asks of a width in staff spaces
whether it is at most a limit; `LineWidth`'s own invariant (positive, finite) is no part of the
answer, and a `LineWidth` argument would need a new `Song` accessor, because `Song.getLineWidthSs()`
(`Song.java:282`) answers the `Ss` that all 23 production callers read (`ide_find_references`
answered 23). `ScoreView.java:326-328` passes that `Ss` as it is. The limit stays behind the
predicate and private (`MAX_LINE_WIDTH_INCHES`, `:44`), as step 2's confirmation 5 decided.

**C9. `Size(double, double, String)` keeps two adjacent `double`s; no check and no wrapper.** The
transposition (`PageModel.java:56`) could be written only at the two constant declarations
(`:49-50`), both in this file, with the width and the height named in the field list. A check that
the width is less than the height is a guard whose producer is a literal read by the person who
writes it; it is dead in the sense of `design.md` and never gets a test. A wrapper per dimension is
the `Inches` type that step 2's D1 ruled out, and a second pair of wrapper types for width and height
alone would hold two values in one file.

**C10. The guard that stays: `fitsEveryPageSize` at `ScoreView.java:328`.** A caller can produce the
rejected value: a song file states its own width in staff spaces, and the physical dpi that converts it
to inches is read from the running machine (`GraphicUtils.java:94-96`), so a file written on another
display can exceed the limit. `LineWidth`'s constructor guard (`LineWidth.java:32`) stays for the same
reason: `HeaderMapper.java:151` converts a file's number through it.

**C11. `.orElseThrow()` at `PageModel.java:45` stays, and there is no `@Nullable` in the target.**
`DoubleStream.min()` answers an `OptionalDouble`, and the only way to remove the unwrap is a
sentinel (`Double.POSITIVE_INFINITY` as the identity of a `reduce`) that would make an empty `Size`
a limit of infinity, which `design.md` forbids. No caller can produce the empty case, since `Size`
has two constants; it is the unwrap of a total query, not a handling branch. `getSize()` reads
`Prefs.getChoice`, which answers a constant for a stored value that names none
(`PrefsTest.testStoredValueNamingNoConstantReadsAsTheDefault`), so no caller handles absence.

**C12. `ScoreView.pageHeightForContent` takes one parameter.** The method takes three adjacent
parameters of one type (`ScoreView.java:857-863`: `pageHeight`, `contentHeight`, `verticalMargin`,
each a whole number of view pixels held as a `double`), so a call can transpose them, and the one call
(`:849-853`) casts the result back to `int`. The structure is
`private int pageHeightViewPx(int contentHeightViewPx)`, which reads
`viewScale.toViewPx(PageModel.getSize().pageHeight()).sizePx()` and `verticalMarginViewPx()` itself
and returns the `int`: the other two inputs are the view's own state, and the one remaining argument
cannot be transposed. A record parameter object is ruled out: it would name three values to carry a
single call. `ide_find_references` on `ScoreView#pageHeightForContent(double,double,double)` answers
one usage.

**C13. `getVerticalMargin` and `getHorizontalMargin` stay on `PageModel`.** The vertical margin is
one constant that no `Size` varies (`PageModel.java:38,90-92`). The horizontal margin is a function of
the preferred size and a line width, the one operation of `PageModel` that needs two domain values,
and `PageModel` owns the margin policy that its constants state (`:40-46`). Neither moves to `Size`:
the policy would then be spread over two types that each hold only a part of it.

## Questions for the user

**Q2. A song opened with a different main display.** Added by the advisor check.

**Decision:** The user chose life-size: at 100% zoom the page and the notes together are life-size on
every display, and a page holds the same number of staff spaces on every display (*Settled promises*,
*Page and display*). C14 and C15 state the structure.

The inch conversions of `DocumentScale` (`DocumentScale.java:62,66`) are the only readers of
`GraphicUtils.getDpi()`, the main display's physical dpi, fixed at class load
(`GraphicUtils.java:92-118`). A line width is stored in staff spaces (`HeaderBuilder.java:246`), so the
page limit, the default width and the margins in staff spaces differ by display. A Letter default of
7.5 in is about 119 Ss at 127 dpi and about 86 Ss at 92 dpi; the 127-dpi file reads as 10.3 in at
92 dpi and is refused at `ScoreView.java:328`. This contradicts the class Javadoc of `DocumentScale`
(`:28-30`) and the fixed scaling that `HeaderBuilder` writes into the file.

**Q3. A song saved before the fixed scale, on a dense display.** Added by the advisor check after Q2.

**Decision:** The app has no rule for such a file: a file wider than the limit is refused, as C10
states. Every existing MusicXML song was made during development, and it is converted outside the app
to the fixed scale. The fixtures in the repository need no conversion: their widths are 900 to
1057.5 tenths, at most 7.29 in at the fixed scale.

Under Q2, `DocumentScale` takes 1.75 mm per staff space, the scale `HeaderBuilder` already writes, and
`ViewScale.factor()` (`ViewScale.java:74`) multiplies the zoom by the display dpi over about 116.11
document pixels per inch. No file holds a scale of its own (`HeaderMapper.java:144-151` reads only
`<page-width>`), so each existing file's width is the default at the dpi of the display that made it.
A Letter song made at about 127 dpi holds 119 staff spaces, which is 8.2 in at the fixed scale, over
the 7.77 in limit. The options: refuse it; open it at its stored width; open it at the new default
width.

**Q1. The line width of a new song on Letter paper.** Not asked: the advisor check rejected D1 A,
B and C, and the structure it took keeps today's widths. A new song takes its line width from the page
size chosen in Preferences: the page width less one inch of margin, which is 7.5 in on Letter and
about 7.27 in on A4. A file that states its own width keeps it. Every file the app opens is checked
against a limit set by the narrowest page, 7.77 in, and refused when its line is wider, so a new
song's default must never exceed that limit on any size. With two sizes it holds, only because
Letter and A4 differ by less than half an inch.
- **Same width on both sizes.** A new song on Letter is about 7.27 in wide, like A4: the staff is
  0.23 in shorter and the white margin each side is about 0.12 in wider. A4 is unchanged. The
  structure is D1 C: the default no longer reads the preference, and no check or test is needed for
  the limit.
- **Width follows the page.** A new song on Letter stays 7.5 in wide. The structure is D1 A or B, and
  a third paper size narrower than 8.0 in would need its default corrected by hand.
