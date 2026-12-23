# Design pass 18f, step 3: unrepresentable states and placement in Columns

**Guards retired: 1** (C3; no `@Nullable`). **Types introduced to carry an invariant: 0** (D3 option B or C would add
some).

Paths are under `src/main/java/songscribe/layout/` unless they start with another directory. *References* means
`ide_find_references` on the named symbol over the project.

## Decisions

### D1. Where the preview column after the last element gets its lyric slot (defect)

**Decision:** neither A nor B. The appended and first-element branches of `LayoutHitTester.besideElementsXSs` call
`InsertionSpacingCalculator.calculateInsertion(ProjectedEdit.inserting(line, elementCount, List.of(element)),
layoutResult, lyricMeasurement)` and take `insertedElementXSs`. The fit test reads the inserted column from
`measuredLine`. `firstElementXSs` is deleted, and `buildOffLineColumn` serves only C2.

**The defect.** The preview column is always `NoLyric` (`ElementColumnBuilder.java:124-126`). A committed element with
no lyric that can bear a syllable is `MissingLyric` (`:92-94`, `StaffElementRun.isSyllableMissingAt`). The spacing
reads the two differently (`HorizontalSpacingCalculator.lyricGapRequirementSs`):

- after a column with a "?", a `NoLyric` preview requires 0, and the committed column requires the reach of both marks;
- after a syllable, the committed column also requires `LyricPlace.leftReachSs`, which is positive when the "?" is
  wider than the notehead (a grace note, or a large lyric font).

When such a requirement exceeds the natural rest of the last gap, the preview and the insertion marker stand left of
where the element lands (`LayoutHitTester.java:282-283`). This breaks the invariant at `LayoutHitTester.java:185-186`
and `:208-209`. It is established from the code and was not measured on screen. The fix applies to the appended column
only: the anchor of a first column ignores a "?" (`HorizontalSpacingCalculator.calculateAnchorXSs`), so
`firstElementXSs` (`LayoutHitTester.java:326`) is unaffected.

- **A. The appended column is read from the projection of the insertion.** `besideElementsXSs` builds
  `ProjectedEdit.inserting(line, elementCount, List.of(previewElement)).projectedLine()`, passes it to
  `ElementColumnBuilder.buildColumns(ProjectedLine)`, and takes the column at `elementCount`.
  - Pro: the preview gets its slot from the same code that decides it for a fit check and, through
    `StaffElementRun.isSyllableMissingAt`, for the committed line. No rule is stated twice.
  - Con: each computation of a preview X past the last element builds a `ProjectedSong` and measures a column for
    every element of the line.
- **B. `ElementColumnBuilder` gets `buildAppendedColumn(element, predecessor)`**, whose slot is `MissingLyric` when
  `element.canBearSyllable(predecessor)` and `NoLyric` otherwise.
  - Pro: one column is built.
  - Con: the rule for a missing syllable is stated a second time, without the lyric and tie conditions of
    `isSyllableMissingAt`. A condition added there does not reach the preview.

`buildOffLineColumn` stays under both, for `firstElementXSs` and C2.

### D2. What holds "one column for each element of the line, in line order" (`LineColumns.from`)

**Decision:** `LineColumns.of(Line, ElementColumnBuilder)` loops over the line and calls the package-private
`builder.columnAt(line, i)`. `from(List)` is deleted.

`LineColumns.java:50` states it as a `@param`. References on `LineColumns#from`: `ElementColumnBuilder.java:63`, which
loops over the line, and `src/test/java/songscribe/layout/HairpinEndpointsTest.java:149`.

- **A. `from(List<ElementColumn>)` stays.**
  - Pro: the one production caller holds the invariant by construction.
  - Con: any class of `songscribe.layout` can pass a short or reordered list, and `spanColumns` then throws, or
    `columns()` gives the spacing a wrong sequence.
- **B. `of(Line line, IntFunction<ElementColumn> columnAt)`**, which calls `columnAt` for each index of the line and
  keys each column by `line.getElement(i)`. `buildColumns(Line)` passes its `buildColumn` call.
  - Pro: the count and the order hold by construction.
  - Con: the function can still return the column of another element, so `column.getElement()` can differ from its key.

Not offered: a check in `from` against the line. No production caller can reach it.

### D3. What keeps the five `double`s of `ElementColumn.Extents` from being transposed

**Decision:** B, reshaped. `Extents` holds `leftSs`, a `RightExtents(fullSs, excludingAugmentationSs)` that rejects
`excludingAugmentationSs > fullSs`, and a vertical band record (`topSs`, `bottomSs`) that rejects `topSs > bottomSs`.
`ElementColumn.getRightExtentFacingSs` takes that band, and `OpticalSpacing` and `HorizontalSpacingCalculator` pass it.

`ElementColumn.java:76-81`. The one production construction is `ElementColumnBuilder.java:109-114`. Three tests
construct it (References on `Extents`).

- **A. The record stays flat.** It is the parameter object, and each argument of the production site is a call that is
  named for its component.
  - Pro: each reader gets a plain staff-space value.
  - Con: two arguments swapped at a construction site compile.
- **B. Two nested records**, `RightExtents(fullSs, excludingAugmentationSs)` and `StemEdges(topSs, bottomSs)`.
  - Pro: a horizontal value cannot take a vertical place.
  - Con: the two values inside each record can still be swapped.
- **C. One wrapper type for each of the five measures.**
  - Pro: no transposition compiles.
  - Con: `ElementColumn` unwraps each value in its accessor, so the types protect the construction only.

## Confirmations

**Decision:** confirmed as written.

### C1. A column derives its gap, and only `layout` constructs one

The constructor of `ElementColumn` (`ElementColumn.java:53-58`) takes `LyricWidths` in place of
`double minGapToNextSyllableSs`, and derives the gap from the slot: `gapAfterSyllableSs(end)` for a
`MeasuredSyllable`, `wordGapSs()` otherwise. The expression moves from `ElementColumnBuilder.java:101-106`.
`ElementColumn` owns the invariant that the gap is the one its slot implies. The constructor and `Extents` become
package-private: References on each answers only `songscribe.layout` (the builder and three tests).

Ruled out: the gap on `LyricSlot`. Three of its four records would each store the same word gap.

### C2. The extent calculators are private to the builder

`calculateRightExtentSs`, `calculateRightExtentExcludingAugmentationSs`, `calculateStemTopSs` and
`calculateStemBottomSs` (`ElementColumnBuilder.java:134-222`) become private. The one outside caller is
`LayoutHitTester.java:233`, which reads `offLineColumn(previewElement).getRightExtentSs()` instead: the same value,
since that column is built with no beam. References on each of the other three answers only the builder and Javadoc.

### C3. A redundant condition of `getRightExtentFacingSs` is deleted

Delete `getFlagExtentSs() <= 0 ||` (`ElementColumn.java:172`). With no flag past the notehead, the method returns the
full extent with or without it: augmentation is caught by the next condition, and otherwise the notehead width that
the flag branch returns is the right extent.

### C4. Accessors with no caller outside the class

- `getStemTopSs` and `getStemBottomSs` (`ElementColumn.java:239-245`): deleted. References answers only
  `getAbsoluteTopYSs` and `getAbsoluteBottomYSs`, which read `extents`.
- `hasSyllable` (`:275`): folded into `hasLyricText`, its one caller by References.

### C5. The `@Nullable`s stay

Each is an honest absence.

- `beam`: the field and the constructor parameter (`ElementColumn.java:44`, `:57`) and the parameter of
  `ElementColumnBuilder.buildColumn` (`:99`). An element can be in no beam, and `sharesBeamGroupWith` needs the
  identity of the beam.
- `stemDirection()` (`ElementColumn.java:134`): a rest or a barline has no stem.
- `getLyric()` (`:318`): two of the four slots hold no lyric.
- `LineColumns.find` (`LineColumns.java:79`): a lookup that can miss.

### C6. The other checks stay

- The throw of `LineColumns.require` (`LineColumns.java:68-70`): it is the form that
  `guides/conventions/null-handling.md` requires for a value that must be there.
- `flagBoundsSs == null` and `element instanceof NoteElement` in `getRightExtentFacingSs` (`ElementColumn.java:174`,
  `:180`): `flagBBoxLocalSs` takes a note and answers `null` for one with no flag. The same applies to
  `flagBBox == null` at `ElementColumnBuilder.java:177`. The flag box is one function called from two places, and no
  column stores it.
- The type dispatches of `ElementColumnBuilder` (`:76`, `:129`, `:157`, `:161`, `:203`, `:217`), `case null` in
  `lyricSlotAt` (`:92`), `stemDirection` (`ElementColumn.java:135`) and `hasGlissando` (`:341`): each selects a value,
  and rejects nothing.
