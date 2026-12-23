# Design pass 18f, step 2: class design of Columns

Paths are under `src/main/java/songscribe/layout/` unless they start with another directory. *References* means
`ide_find_references` on the named symbol over the project.

## Decisions

### D1. What gap to the next syllable the column of an element on no line holds

**Decision:** the question does not arise, because no column is built for an element on no line. The one reader that
needs its reach, `LayoutHitTester.onHoveredElementXSs`, reads `ElementColumn.Extents.of(element, Beaming.UNBEAMED)`, which
holds no gap. The preview after the last element takes its column from the projected insertion (step 3, D1).
`LayoutResult` holds the `LyricMeasurement` in place of its `script` and `lyricRowGeometry` fields, because that
insertion needs it.

## Confirmations

**Decision:** confirmed as written, except the entry with its own line.

### C1. One type is the columns of a committed line: its order and its lookup by element

`ColumnsByElement` becomes `LineColumns`: it holds the columns of one `Line` in line order and finds a column by its
element. `columns()` returns them in line order. `ElementColumnBuilder.buildColumns(Line)` returns it, and its
early return of `Collections.emptyList()` for an empty line (`ElementColumnBuilder.java:56-58`) is deleted: the loop
already yields no column. `LineColumns` owns the invariant *one column for each element of the line, in line order*,
which today is the `@param` of `ColumnsByElement.from` (`ColumnsByElement.java:48`); step 3 decides the form.

Evidence. The list and the lookup of one line are passed side by side, and nothing makes them agree:
`LayoutEngine.SpacedLine` (`LayoutEngine.java:165-168`), `HorizontalNudges.of(columns, line, columnsByElement)`
(`LayoutEngine.java:183`), whose Javadoc requires "the columns of `columns`" (`HorizontalNudges.java:69`), and
`verticalCalculator.calculate(columns, line, builder)` (`LayoutEngine.java:208`), whose builder holds the lookup
(`stacking/StackingContext.java:51`). `ColumnsByElement.from` copies into a map and loses the order
(`ColumnsByElement.java:57`, `:81`), so `LayoutHitTester.java:274-278` rebuilds the ordered list one `require` at a
time. References on `ColumnsByElement#from`: `LayoutEngine.java:180` and `src/test/.../HairpinEndpointsTest.java:149`.

Ruled out: two values (today). A caller can pass the list of one line with the lookup of another at each of the three
sites above.

What stays a `List<ElementColumn>`: a sequence that is no committed line, which has no valid lookup by element — the
projected columns of `MeasuredLine.java:46`, where the column of a key change holds a stand-in
(`ElementColumnBuilder.java:82-84`), and the list with a preview column in `LayoutHitTester.java:274-280`. The
spacing and lyric code that reads columns by index (`LyricPlace.java:46-62`, `HorizontalSpacingCalculator`) keeps
taking the list, which `LineColumns.columns()` supplies.

### C2. The columns at the two ends of a span are an operation of `LineColumns`; `TieColumns` dissolves

- `ElementColumn.resolveSpan` and `resolveEndpoints` (`ElementColumn.java:403-412`) become one instance method of
  `LineColumns`, `spanColumns(Span<?>)`, and `SpanColumns` nests in `LineColumns`. They read no state of any column:
  each is two `require` calls on the lookup.
- `SpanColumns` holds the two columns only. Its `anchor` and `end` components repeat `anchorColumn.getElement()` and
  `endColumn.getElement()`, since a column of a committed line holds the element it is found by
  (`ColumnsByElement.java:54`). Readers that change: `TrillGeometry.java:48`, `:55` and
  `stacking/StructuralStacker.java:482` (References on `SpanColumns#anchor` and `#end`).
- `HairpinEndpoints.compute` builds a `SpanColumns` by hand with the same two `require` calls
  (`HairpinEndpoints.java:101-102`, `:124`); `Hairpin` is a `Span` (type hierarchy of `dom/Hairpin`). It calls
  `spanColumns(hairpin)`.
- `ElementColumn.resolveTie`, `TieColumns`, `TieColumns.Whole` and `TieColumns.Half` (`ElementColumn.java:426-450`) are
  deleted. `TieColumns` restates `Line.TiePlacement.openEdge`, which `holdsAnchor()` and `holdsEnd()` already answer
  (`dom/Line.java`, `TiePlacement`). `LayoutEngine.tieLayout` takes the `LineColumns` and reads
  `placement.holdsAnchor() ? tieStartXSs(columns.require(tie.anchor()), …) : openLimits.startXSs() + NOTE_HEAD_GAP_SS`,
  and the mirror with `holdsEnd()` and `tie.end()`, in place of the two switches at `LayoutEngine.java:620-633`.
  References on `TieColumns`: `LayoutEngine.java:44`, `:551`, `:621-629` and `ElementColumn` itself. `Half.attached`
  has no reference at all.

Ruled out: statics on `ElementColumn` (today). `design.md` places an operation on the type whose value it is a function
of, and these are functions of the line's lookup and a span; no column is their receiver.

Ruled out: moving `TieColumns` to `LineColumns` with `SpanColumns`. Its `Whole` and `Half` are the three values of
`TiePlacement.openEdge` stated a second time, and its one reader, `tieLayout`, already holds the placement
(`LayoutEngine.java:550`).

Pass 18i moves `calculateTies` and `tieLayout` into the tie geometry type (register, *Carry-forward findings*). This
change alters only how `tieLayout` reaches its columns, and settles nothing that 18i decides.

### C3. A column is complete when it is constructed, apart from its X

**Decision:** the gap is as written. The notehead width is not stored, and `getNoteheadWidthSs()` returns
`element.getGlyphWidthSs()` with no branch: that is the type width for a note, and the augmentation-excluded right
extent for every other element.

- **The gap to the next syllable** is a constructor value, the field is final, and `setMinGapToNextSyllableSs`
  (`ElementColumn.java:347`) is deleted. References: one caller, `ElementColumnBuilder.java:114`. `ElementColumn` owns
  the invariant that the gap is the one its lyric slot implies (`ElementColumnBuilder.java:111-113`); step 3 decides the
  form.
- **The notehead width** is not stored. `getNoteheadWidthSs()` returns the element type's width for a note
  (`elementType.isNote()`, `getElementWidthSs()`), and `extents.rightExcludingAugmentationSs()` otherwise, which is the
  rule that the constructor default (`ElementColumn.java:69`) and `ElementColumnBuilder.java:146-148` state together.
  The field and `setNoteheadWidthSs` (`ElementColumn.java:55`, `:227`) are deleted. References on the setter: one
  caller, `ElementColumnBuilder.java:147`. `buildColumn` and `buildInkColumn` then set nothing after construction.

  Ruled out: a component of `Extents`, or a constructor parameter. The value is a function of the element that the
  column already holds, and a stored copy can disagree with it: a caller of the public constructor, as
  `src/test/.../LyricLayoutBuilderTest.java:728` is, can give a note a notehead width wider than its
  `rightExcludingAugmentationSs`, and `getFlagExtentSs()` (`ElementColumn.java:164`) is then negative.

### C4. Dead members

- `ElementColumn.getWidthSs()` (`ElementColumn.java:204`): References with scope `project_production_files` answers
  none; the three references are `src/test/.../MeasuredLineTest.java:80`, `:82`, `:86`. Delete it; the test reads
  `getLeftExtentSs()` and `getRightExtentSs()`.
- `ElementColumn.TieColumns.Half.attached`: References answers none. It goes with C2.

### C5. What stays

- **`xSs` and `setXSs`** (`ElementColumn.java:49`, `:368`), and with them a column that exists before it has an X. The
  register gives the one placing operation that writes X to pass 18j, which must settle it first.
- **`@Nullable Beam beam`** beside `beaming()`. The beam is honestly absent for an unbeamed element, and
  `sharesBeamGroupWith` (`ElementColumn.java:356`) needs its identity. No type pairs a note with its `Beaming`
  (*Findings claimed*).
- **`LyricSlot`** stays one sealed type of four records, with no nullable field beside it (*Findings claimed*).
- **`Extents`** stays one record that `ElementColumn` holds, and its stem edges stay the standard-length ones for a
  beamed member (*Findings claimed*). Step 3 decides what keeps its measures from being transposed (D3).
- **The left and right extent calculations** are in `ElementColumn.Extents`, whose factory `of(element, beaming)` derives
  every extent, and they still read `NoteGeometry`, `DotGeometry`, `StemGeometry` and `SlideLayout.Fall` (*Findings
  claimed*).
- **The two `buildColumns` overloads** are not merged over `StaffElementRun`. They differ in where the beam comes from
  (`line.spanRegistry().findBeamJoining(i)` against `ProjectedLine.beamJoining(i)`, which is `null` for an inserted
  element) and in the key-change stand-in, and `StaffElementRun` has neither query (symbols overview of
  `dom/StaffElementRun`).
- **No hierarchy or interface over `ElementColumn`.** The one thing that varies by column is what stands in the lyric
  row, and `LyricSlot` carries it. `isRest`, `isBarline`, `isGraceNote` and `isKeyChange` are queries of the element's
  type, each with a production caller (`LyricLayoutBuilder.java:170`, `OpticalSpacing.java:168`,
  `HorizontalSpacingCalculator.java:177`).
- **`find`** (`ColumnsByElement.java:77`) stays beside `require`. Its one caller is `LayoutResult.getElementColumn`
  (`LayoutResult.java:159`), which four callers use for an element that may not be laid out (`SweepRange.java:82`,
  `:147`, `ui/edit/GraceModeManager.java:110`, `ui/renderer/LyricConnectorRenderer.java:122`). The lookup can honestly
  miss.
- **`stemDirection()` and `getLyric()`** stay `@Nullable`: an element with no stem, and a slot with no lyric, are
  honest absences.
