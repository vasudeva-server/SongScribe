# Design Pass — `ElementColumn`, `ElementColumnBuilder`, `ColumnsByElement`

Run by `/design-pass 18f` — register row `18f`, *Columns*.

**Status:** 🔄 in progress

**Target.** Production:

- `src/main/java/songscribe/layout/ElementColumn.java`
- `src/main/java/songscribe/layout/ElementColumnBuilder.java`
- `src/main/java/songscribe/layout/LineColumns.java`

Tests:

- `src/test/java/songscribe/layout/ElementColumnBuilderTest.java`

| Step | Status | Gate | Plan | Notes |
|---|---|---|---|---|
| 1 Map | ✅ | ✅ | — | One system (Columns; test `ElementColumnBuilderTest`), no boundary question. |
| 2 Class design | ✅ | ✅ | — | |
| 3 Unrepresentable states and placement | ⏳ | ⏳ | — | |
| 4 Contracts | ⏳ | n/a | — | |
| 5 Tests and test-only surface | ⏳ | n/a | — | |
| 6 Coverage and mutation | ⏳ | n/a | — | mutation is opportunistic |
| 7a Suite gate | ⏳ | n/a | — | |
| 7b Visual gate | ⏳ | n/a | — | |
| 8 Review | ⏳ | n/a | — | complete only when the user says it passed |
| 9 Close out | ⏳ | ⏳ | — | |

*Gate* is the state of the step's document: ⏳ not written · 📝 written, and the
advisor check is not complete · 📖 checked, and a question for the user is open · ✅ resolved ·
n/a the step has no document. A map of step 1 that names one system and asks
nothing has no document, and its *Gate* goes straight to ✅. A gated step whose *Gate* is not ✅ has made no code change, so
a resume reads the document rather than the tree.

*Plan* links the step's execution plan once it has one, and is where a resume
picks up — take the first phase that plan's dashboard does not mark ✅. `—` means
the step is small enough to hold in one sitting.

*Notes* holds only a fact that a later step or a resume acts on and that no
other file holds, such as where a step with no plan stands — what is done and
what is left, so a new session can start there. It never records a decision,
because the step's findings document holds the decision and the tree holds the
result. It never records progress through a plan, because the plan's dashboard
holds that. When a step completes,
delete every note that no later step acts on. A finding for a later step goes in
*Findings raised*, not here.

## Findings claimed

- `ElementColumnBuilder.calculateLeftExtentSs` and `calculateRightExtentInternal`
  (`ElementColumnBuilder.java:153-217`) read the note-local extent that the `layout` note geometry owns: the
  left edge from `NoteGeometry.inkLeftSs`, the right edge from `ElementType.getElementWidthSs`,
  `DotGeometry.dotsRightExtentSs` and `StemGeometry.flagBBoxLocalSs`. They add only the flag and the
  room for a fall (`SlideLayout.Fall.reservedWidthSs`). Settled at the map of pass 18c.
- `ElementColumn.resolveSpan`, `resolveEndpoints` and `resolveTie` resolve spans and ties
  inside a column. Step 2 decides whether a column owns them.
- A beamed member's column holds a standard-length stem edge on purpose.
  `ElementColumnBuilder.calculateStemTopSs` and `calculateStemBottomSs` choose by the column's
  `Beaming` between `StemGeometry.unbeamedStemTipYSs`, the drawn tip of an unbeamed note, and, for a
  beamed member, `StemGeometry.standardStemTipYSs`, because three readers of the column's stem extent
  run before the beam pass sets the stem: `OpticalSpacing.verticalOverlapSs` (`:101-102`),
  `OpticalSpacing.downstemAfterBarlineCorrectionSs` (`:173`) and `StructuralStacker.rawObstacleTopSs`
  (`layout/stacking/StructuralStacker.java:243`). The drawn ends of a beamed stem are its
  `LayoutResult.StemLayout`, not the column. Do not replace that edge with the notehead edge while
  those readers read it.
- `layout/ElementColumnBuilderTest` was added by pass 18c2 and is untriaged.
- `Beaming` is an enum that is passed beside its `NoteElement`. Do not add a type
  that pairs the two, and do not pass `@Nullable Beam` in its place. Callers that hold a note in no line
  state the answer themselves (`layout/LayoutHitTester.java:233`, `GraceGlissandoPreviewOverlay`, and
  `ElementColumnBuilder.buildOffLineColumn`, which has no beam), so a pair would have to accept any
  `Beaming` for any note, and a wrong pairing would still compile.
- `StemGeometry.computeBaseStem`, `unbeamedStemLengthSs` and `stemCenterXSs`
  require a note whose type has a stem, as `NoteElement.stemmedNotehead()` states. Their guarded callers
  are `ElementColumnBuilder`, `LayoutEngine.calculateUnbeamedStems` and `StaffElementRenderer.renderStem`.
  Do not add a `StemmedNoteElement` subtype to carry the fact: which types have a stem would then be stated
  by the element type and again by the class that its factory builds, and every `isNoteWithStem()` check
  would stay, as an `instanceof`. The register keeps this entry for passes 18q and 19.
- `ElementColumn.LyricSlot` is the one value for what stands under a column in the lyric
  row: a measured syllable, a carrier, a missing lyric with the width of its "?", or nothing. Keep it one sealed type.
  Do not add a nullable field for one of them beside it. `ElementColumnBuilder` decides the slot, from
  `StaffElementRun.isSyllableMissingAt` and the width in `LyricFontMetrics`; the spacing and
  `LyricLayoutBuilder` read the slot and never ask again whether a lyric is missing.
- `ElementColumnBuilder` creates an `ElementColumn` and then sets two of its values: the
  notehead width (`buildInkColumn`), and its gap to the next syllable (`buildColumn`). Make a column
  take both at construction, and remove the two setters. The warning in the Javadoc of
  `buildOffLineColumn` that no column with a lyric can follow it then goes too.

## Findings raised

- **→ Step 3.** `ElementColumnBuilder.buildOffLineColumn` always makes a `NoLyric` column, while the committed column of
  the same element can be `MissingLyric` (`lyricSlotAt`). The Javadoc of `HorizontalSpacingCalculator.buildIdealSprings`
  promises the same spacing for both. Whether the preview X differs from the committed X on screen is not verified.
- **→ Step 3.** The constructor of `ElementColumn` is public, and its Javadoc says to use the builder
  (`ElementColumn.java:58-62`). A constructor that derives the gap from the slot and `LyricWidths` leaves no way to
  state a wrong gap.
- **→ Step 3.** The static extent calculators of `ElementColumnBuilder` are a function of an element and a `Beaming`
  that gives `Extents`. `LayoutHitTester.java:233` calls `calculateRightExtentSs` directly.
  `ElementColumn.getRightExtentFacingSs` (`ElementColumn.java:186`) computes the flag box again.
- **→ Step 3.** `ElementColumn.getStemTopSs`, `getStemBottomSs`, `hasSyllable` and
  `ElementColumnBuilder.calculateRightExtentExcludingAugmentationSs` are public with internal callers only. `Extents` is
  five adjacent `double`s.
- **→ Step 4.** The class Javadoc of `ElementColumn` (`:33-39`) narrates construction and names callers; the field
  comments (`:45-54`) label fields; "only valid after X is set" repeats on five getters (`:208-253`).
- **→ Step 5.** `EndingBracketGeometryTest`, `HairpinEndpointsTest` and `LyricLayoutBuilderTest` build columns from
  synthetic extents. `ElementColumnBuilderTest` has two tests, both on the stem-side edge.

## Domain promises decided
