# Design Pass — `layout`: `LayoutEngine`

Run by `/design-pass 18q` — register row `18q`, *Layout engine*.

**Status:** 🔄 in progress

**Target.** Production: `src/main/java/songscribe/layout/LayoutEngine.java`,
`src/main/java/songscribe/layout/BeamLayout.java`. Tests:
`src/test/java/songscribe/layout/LayoutEngineTest.java`,
`src/test/java/songscribe/layout/BeamLayoutTest.java`,
`src/test/java/songscribe/layout/DisplacedLayoutTest.java`,
`src/test/java/songscribe/layout/LineLayouts.java` (test helper).

| Step | Status | Gate | Plan | Notes |
|---|---|---|---|---|
| 1 Map | ✅ | ✅ | — | |
| 2 Class design | ✅ | ✅ | — | `findings-2.md` covers step 2 only. |
| 3 Unrepresentable states and placement | ✅ | ✅ | — | |
| 4 Contracts | ✅ | n/a | — | |
| 5 Tests and test-only surface | ✅ | n/a | — | |
| 6 Coverage and mutation | ✅ | n/a | — | |
| 7 Review | 🔄 | n/a | — | Review complete. `StemLayout` stores the drawn inset of a stem (`drawnInsetSs`) in place of a level count, and the renderers ask only for a `Beaming`. The line of a `BeamLayout` is private. `HorizontalPlacement` answers its own tie limits and lyric edges. Three uncalled methods of `LayoutResult.Builder` are deleted, and the beam and displaced-layout tests are stronger. The advisor declined one finding: the limits of ties and lyrics are not calculated twice, because one pair stands before the nudges and the other after. The user kept the thickness of a level beam as it is; the question gave the plain thickness wrongly as 0.5 staff space (it is 0.48), and the user was told. The changed tests have not run since the fixes. |
| 8a Suite gate | ⏳ | n/a | — | |
| 8b Visual gate | ⏳ | n/a | — | |
| 9 Close out | ⏳ | n/a | — | |

*Gate* is the state of the step's document: ⏳ not written · 📝 written, and the
advisor check is not complete · 📖 checked, and a question for the user is open · ✅ resolved ·
n/a the step has no document. Step 1 of a row that is one target, and a map that
names one system and asks nothing, have no document, and the *Gate* goes straight
to ✅. Where steps 2 and 3 share `findings-2.md`, both rows carry the same marks. A
gated step whose *Gate* is not ✅ has made no code change, so a resume reads the
document rather than the tree.

*Plan* links the step's execution plan once it has one, and is where a resume
picks up — take the first phase that plan's dashboard does not mark ✅. `—` means
the step is small enough to hold in one sitting.

*Notes* holds only a fact that a later step or a resume acts on and that no
other file holds, such as where a step with no plan stands — what is done and
what is left, so a new session can start there. An entry that starts *waits for the user* names a
question that is open outside a gate. An entry *built, not checked* names work that the
checking agent has not read. *Notes* never records a decision,
because the step's findings document holds the decision and the tree holds the
result. The one exception is the *Notes* of step 7: they hold the summary that the
review writes, with each decision of the advisor in it, because the file that held
those decisions is deleted when the review ends. It never records progress through a plan, because the plan's dashboard
holds that. When a step completes,
delete every note that no later step acts on. A finding for a later step goes in
*Findings raised*, not here.

## Findings claimed

Items taken at step 0 from `plans/design-pass-register/carry-forward.md`, and what
each turned out to be. Deleted from that file when claimed.

- `LineColumns.displacedBy` constructs copies from placed columns, and is not a writer of a
  column's X. Keep it a construction, outside the placing operation `HorizontalPlacement.of`. The shift is in
  the spaced X, because `HairpinEndpoints.footprint` compares the spaced X with the drawn one.
- `StemGeometry.computeBaseStem`, `unbeamedStemLengthSs` and `stemCenterXSs`
  require a note whose type has a stem, as `NoteElement.stemmedNotehead()` states. A note with no stem
  must not reach them: `ElementColumn.Extents`, `LayoutEngine.calculateUnbeamedStems` and
  `NoteRenderer.renderNoteHead` (before `renderStem` and `ElementFrame.stemLayoutOf`) check for a stem,
  `StemGeometry.flagBBoxLocalSs` checks for a flag, and the beam code of `BeamLayout` and `BeamEnds` passes only
  members of a beam.
  Do not add a `StemmedNoteElement` subtype to carry the fact: which types have a stem would then be stated
  by the element type and again by the class that its factory builds, and every `isNoteWithStem()` check
  would stay, as an `instanceof`.
- `LayoutEngine` holds beam, stem and slide work together. The placing work is in
  `HorizontalPlacement.of`, the one operation that solves, pins and nudges the columns of a line; no other production code writes
  `ElementColumn.setSpacedXSs`. Inside it, the cautionary is placed twice on purpose: the first place only gives the
  nudges the limits of the ties, and the second stands on the final X. With one place, before the nudges, a last note
  that is nudged right on a line that is too full would be under the accidentals. The computation of a tie is
  `TieLayout.of`, and `calculateTies` keeps only the loop.
- `LayoutEngine` has two entry points, `layout` and `displaced`, that share the tie, slide,
  unbeamed stem and lyric passes and the operation that makes a `BeamLayout` from a `BeamLine`. Keep them
  shared when the class is divided. `horizontalNudges`, which limits the sideways offsets of a file at the load,
  uses the same lyric pass (`buildLyricLayout`), because the limit of a melisma needs the mark that the line
  before hands on, and the lyrics of a line alone do not always say that a melisma enters it.
- The test helper `LineLayouts` drives `LayoutEngine` through `layOut` and `layOutInSong` for the test
  classes of `layout` that need a laid-out line. Pass 18h
  added `ClosedLine`, `linesClosedByABar`, `atOverfullWidth` and `barTypesBeforeTheSongsEnd` to the test
  helpers; every list of bar types stays in `dom/StaffElementFactory`. Its
  `narrowestSongToFit`, `committedLineFits` and `assertAcceptedExactlyWhereTheLineLeftFits` drive no
  engine: they serve the fit tests (`CautionaryKeySignatureTest`, `EditFitGateTest`, `InsertionPlacementTest`,
  `KeyEditFitCalculatorTest`, `LyricEditFitCalculatorTest`, `MeasuredLineTest`, `PreviewPlacementTest`,
  `KeyChangeDialogControllerTest`, `SongSettingsControllerTest`).
- `layout/MeasuredLine` measures and solves a line as an edit will leave it, without `LayoutEngine`.
  A change in `LayoutEngine` of where a column stands must reach `MeasuredLine` and `layout/InsertionPlacement` too,
  or an edit that the fit check accepts overfills its line, and a preview stands where its element does not land.
  `InsertionPlacement` promises the place of the inserted element only while the elements in front of it stay
  where they are. A hairpin between dynamics can move them: with *mf* on the first note of a two-note crescendo and
  *ff* on the note after it, a crotchet in front of the *ff* lands 0.73 staff space right of its preview.
- `Key.AccidentalRun` (`dom/Key.java:171`) is the one model of a drawn key
  signature: each sign with its X from the left edge of the run, and the width of the run. `KeySignatureExtent` is
  deleted. Walk no list of signs to add up a width or an X, and store no pair of keys to ask for them again.
  (The same line stays in the carry-forward file for pass 25e.)
- `DecorationLayouts.Builder.applyUserOffsets` stays a call apart from `build`.
  `VerticalStackingCalculator.calculate` needs the shifted layouts for the height of the line before the table is
  built, and the marks of a displaced line already stand where their offsets put them, so a `build` that applied the
  offsets would shift them twice. `VerticalStackingCalculator.calculate` returns the heights of the line as one
  `LayoutResult.LineHeights`, which `LayoutResult.Builder.build` takes. Add no setter for a height to the builder.
- `LayoutResult.Builder` stays the one object that the passes of a layout write and that later passes
  read. Pass 18m introduced no type for the result of each pass, because the order of the passes belongs to
  `LayoutEngine`. Decide there whether the order needs a type.
- `LayoutResult.StemLayout` stores the tip of the stem and no end at the notehead, which is the
  staff position of the note. Nobody proved that `BeamScoring` never leaves a beam past the notehead of a member, so
  do not store the two ends in a `VerticalBand`, which refuses that order.
- Pass 19d changed `layout/BeamLayoutTest` and `layout/DisplacedLayoutTest`.
  `BeamLayoutTest` also tests `BeamLayout.stemInsetSs`. Both are untriaged.
- Pass 18m changed `layout/DisplacedLayoutTest` and `layout/BeamLayoutTest`. Both are untriaged.
- `VerticalStackingCalculator` is the only class that runs the tiers of the stacking, and its `calculate` owns
  their order: the stackers, their constructors and their steps are package-private in `layout/stacking`. Its one caller is
  `LayoutEngine.layoutHoldingBeamDirections` (`layout/LayoutEngine.java:140`). `StackingContext` is deleted: each stacker
  takes the `LayoutResult.Builder`, reads its columns, stem layouts, tie layouts and staff header, and writes its decoration
  layouts. So the builder must hold the staff header, the stems and the ties before `calculate` runs. Pass 18n refused a
  context that hides the builder, because it would hand out the same mutable table and refuse no wrong call.

## Findings raised

Anything surfaced that was not this target's to fix, and anything a step turned
up that belongs to a later step's axis — the latter is picked up by that step's
findings document rather than argued where it was found. Harvested at step 9 to
`plans/design-pass-register/carry-forward.md`, before this file is deleted.

## Domain promises decided

Every domain promise step 4 wrote that no earlier decision settles, grouped by class, in the
five-line form of `reference/classification.md`. Step 7 asks the user about this
list before the review starts.
