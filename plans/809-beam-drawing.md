# Beam Thickness, Placement and Corners (issue 809)

Every beam has LilyPond's thickness of 0.48 staff space at any zoom, with no thickening for its slope. The beams of
a group are stacked at LilyPond's distance, and a partial beam has LilyPond's length. LilyPond's round pen rounds all
four corners of each beam, the free end of a partial beam included.

## Status Dashboard

| Phase | Description | Status | Sub-plan |
|-------|-------------|--------|----------|
| 1 | [Beam Runs and Beam Outlines](#-phase-1-beam-runs-and-beam-outlines) | ✅ Complete | — |
| 2 | [Callers and Deletions](#-phase-2-callers-and-deletions) | ✅ Complete | — |
| 3 | [Unit Tests](#-phase-3-unit-tests) | ✅ Complete | — |
| 4 | [Write the End-to-End Tests](#-phase-4-write-the-end-to-end-tests) | ✅ Complete | — |
| 5 | [Compile, Test and Compare](#-phase-5-compile-test-and-compare) | ✅ Complete | — |
| 6 | [Run the End-to-End Tests](#-phase-6-run-the-end-to-end-tests) | ✅ Complete | — |

## ✅ Phase 1: Beam Runs and Beam Outlines

**Status:** Complete  <br>
**Recommended model/effort:** Opus, medium — reshapes two types, writes their contracts, and decides the geometry that every caller draws

Read `.claude/rules/ide.md`, `.claude/rules/contracts.md`, `guides/conventions/comments.md`,
`guides/conventions/spatial-units.md` and `guides/subsystems/line-layout.md` first. Do not compile in this
phase: the callers do not build until phase 2, and the tests until phase 3.

### Tasks

1. In `src/main/java/songscribe/dom/Beam.java`, replace the record `MemberRun` and the enum `Stub` with a
   closed type, so that a member alone in a run always has a side:

   ```java
   public sealed interface MemberRun {
       BeamLevel level();

       final class Shared implements MemberRun { public List<Member> members() }
       final class Stub implements MemberRun { public Member member(); public StubSide side() }
   }

   public enum StubSide { LEFT, RIGHT }
   ```

   `Shared` is a run of two or more adjacent members, in line order, and its list is unmodifiable. `Stub` is the
   partial beam of a member that is alone at its level. Give each class a private constructor, as `Beam.Member`
   has, so that only `Beam` makes a run: a record would let any caller make a `Shared` of one member.
2. Add `public List<MemberRun> runs()` to `Beam`, and write its contract before its body. It states:
   - the list holds every run of the group, the outermost level first and from left to right within a level, and is
     unmodifiable. The order of the `<beam>` elements in a written file comes from this order;
   - at each level, every member that carries the level is in exactly one run, and no other member is in any;
   - a member whose neighbor carries the level is in a `Shared` run with it, and any other member that carries
     the level is a `Stub`. A grace note is not a member, so it does not separate two neighbors;
   - the first run is a `Shared` run of every member, at `BeamLevel.EIGHTH`;
   - the side of a stub, moved here from the Javadoc of `Member.stub()`: the first member of the group → right;
     the last → left; any other → toward the neighbor with more beams, and right when both have the same number;
   - every stub of one member points the same way, at any level.
3. Implement `runs` to that contract. Call `members()` once, and put the side in a private method of `Member` that
   takes no level. Delete `Member.runAt`, `Member.stub()`, `Member.hasStub()` and `Member.carries`, and
   `Member.memberCarries` if nothing then uses it. Do not add a query for one level or one member: each caller draws
   or writes every run of the group, and would have to repeat the walk.
4. In `src/main/java/songscribe/layout/BeamLayout.java`, remove the thickening of beams. LilyPond adds none, at any
   slope, and it moves the inner beams off LilyPond's positions.
   - Delete `THICKENING_BASE_SS`, `MIN_BEAM_THICKENING_FACTOR`, `MAX_BEAM_THICKENING_FACTOR` and `thickeningSsAt`.
   - Delete the record `BeamStack`. `BeamLayout` holds the `BeamLine` and the `Direction`, and `beamLayoutOn` takes
     both, with the `Beam` and the `LineColumns`. The drawn inset of a stem is
     `HALF_BEAM_THICKNESS_SS + levelsIn * BeamMetrics.BEAM_TRANSLATION_SS`.
   - Use `BeamMetrics.BEAM_TRANSLATION_SS` in `outerEdgeYSs`, and `BeamMetrics.BEAM_THICKNESS_SS` in `depthSs`.
   - In the Javadoc of `moved`, keep the reason why the Y of the two ends stays, and delete the sentence about the
     thickening.
5. In `src/main/java/songscribe/engraving/BeamMetrics.java`, replace `BEAM_STUB_SS` with
   `public static final double STUB_LENGTH_SS = 1.1`. Its Javadoc states:
   - it is the distance from the center of the stem to the free end of a partial beam, from LilyPond's
     `beamlet-default-length`;
   - LilyPond also limits a partial beam to 0.75 of the distance to the next stem of the beam on that side, its
     `beamlet-max-length-proportion`. That limit has no effect while two neighboring stems of a beam stand at least
     `STUB_LENGTH_SS / 0.75` apart, which the least gap between two notes guarantees. A change that lets them stand
     closer needs that limit.

   Do not write code for the limit: it would never run. The least distance is a notehead of 1.18 staff spaces and the
   1.0 of `GapKind.minimumInkGapSs`, 2.18 in all, and the limit starts below 1.47. A stored offset cannot bring two
   members of a beam closer (`HorizontalNudges.beamLinks`), and a grace note between them only puts them farther apart.
6. Add the drawn beams to `BeamLayout`, because a renderer draws only geometry that layout measured. Write the
   contract of `public List<Shape> beamsSs()` first. It states:
   - the list holds one closed outline for each run of `Beam.runs()`, in the same order, in layout space, to fill
     and never to stroke;
   - the long edges of an outline lie on the outer and the inner edge of the beam at its level, which are
     `BeamMetrics.BEAM_THICKNESS_SS` apart, measured vertically. A level outline does not pass them. On a slope, the
     round pen passes each one by at most `(1 / cos(angle) - 1) * BEAM_BLOT_DIAMETER_SS / 2`, as LilyPond's does;
   - a shared beam goes from the outer edge of its first stem to the outer edge of its last stem;
   - a stub ends `BeamMetrics.STUB_LENGTH_SS` from the center of its stem, on its side, and covers the width of the
     stem: a right stub starts at the left edge of the stem, and a left stub ends at the right edge. It is parallel to
     the shared beam;
   - every call returns the same shapes, so the caller must not change them.

   Do not increase the inset of the corners to make a sloped outline exactly `BEAM_THICKNESS_SS` thick: it would then
   be thinner than LilyPond's.

   Add `public Rectangle2D boundsSs()` beside it: the box of the ink of every beam of the group, a new rectangle for
   each call. The hit region of the beam reads it, so that it comes from the numbers that are drawn. Start the
   union from the bounds of the first outline, because an empty `Rectangle2D.Double` is the point (0, 0), and the
   union would then reach to the origin of the line. The list is never empty.
7. Add `src/main/java/songscribe/layout/RoundPen.java`, a package-private final class, because
   `TieLayout`'s constructor (`TieLayout.java:120-123`) already unites a shape with its outline by a round pen,
   and the beams need the same operation.
   - `RoundPen(double diameterSs)` holds a `BasicStroke` of that width with `CAP_ROUND` and `JOIN_ROUND`.
   - `Shape inkOf(Shape interior)` answers `new Area(interior)` united with
     `new Area(stroke.createStrokedShape(interior))`.
   - The Javadoc of the class states its purpose and this reason for the union: `RenderingQuality.apply` sets
     `VALUE_STROKE_NORMALIZE`, and Java2D then moves a stroked path to the device pixel grid but not a filled
     one, so a shape that is filled and then stroked changes its thickness with its position on the screen.
   - In `TieLayout`, replace `OUTLINE_STROKE` with a `RoundPen` of `OUTLINE_THICKNESS_SS`, and make the
     constructor call `inkOf(lens)`. Keep the comment about LilyPond's round pen on the constant.
   - Add `RoundPen` to the membership list of `guides/subsystems/line-layout.md`.
8. Build the outlines one time, in `beamLayoutOn`, so that `scored` and `moved` both have them. Measure them from
   the `LineColumns` that `beamLayoutOn` gets, never from the committed layout: `moved` gets the displaced columns,
   and the beams must follow the stems. `beamLayoutOn` reads `beam.members()` for the stems.
   - Make one outline for each run of `beam.runs()`. Switch on `MemberRun` with no `default`, so that a new kind of
     run fails to compile.
   - The X span of a `Shared` run is
     `new BeamEnds(first.note(), last.note()).inkFootprint(direction, lineColumns)`, from the first and the last
     of its members.
   - The X span of a `Stub` comes from the footprint `stem` of its own stem,
     `new BeamEnds(note, note).inkFootprint(direction, lineColumns)`, and the center `centerXSs` of that stem,
     `lineColumns.stemCenterXSs(note, direction)`. `RIGHT` is
     `Footprint.spanning(stem.xSs(), centerXSs + BeamMetrics.STUB_LENGTH_SS)`. `LEFT` is
     `Footprint.spanning(centerXSs - BeamMetrics.STUB_LENGTH_SS, stem.rightXSs())`.
   - The outline is `BLOT_PEN.inkOf(quadrilateral)`, where `BLOT_PEN` is a `RoundPen` of
     `BeamMetrics.BEAM_BLOT_DIAMETER_SS`, and the quadrilateral has each corner moved toward the interior by half
     of that diameter in X and in Y. Read the Y of each edge at the moved X. One private method makes the outline of
     a shared beam and of a stub from the X span and the level.
   - Write a comment on that method in place of the one in `BeamGroupRenderer.beamShape`, which describes other
     code. It states that the inset and the pen come from LilyPond's `Lookup::beam`, and that the Y is read at the
     moved X, unlike there, because LilyPond's rule makes a beam as short as a stub steeper than the shared beam.

## ✅ Phase 2: Callers and Deletions

**Status:** Complete  <br>
**Recommended model/effort:** Sonnet, low — applies the types and signatures that phase 1 made

Read `.claude/rules/ide.md`, `.claude/rules/contracts.md` and `guides/conventions/comments.md` first. Do not
compile in this phase; phase 5 does.

### Tasks

1. In `src/main/java/songscribe/ui/renderer/BeamGroupRenderer.java`, reduce `renderBeam` to this: save the graphics
   state, call `invariants.translateToLayoutSpace(g2)`, set the color from `beamColor`, and fill each shape of
   `layoutResult.requireBeamLayout(beam).beamsSs()`. Delete the record `BeamDrawing`, `BLOT_STROKE`,
   `CLIP_SLOP_SS` and `BEAM_SHAPE_CORNERS`. Keep `beamColor` and `MIN_REMAINING_BEAMED_NOTES` as they are.
2. In `src/main/java/songscribe/io/musicxml/NoteSpanBuilder.java`, make `applyBeams` write each beam from its
   runs. For each run of `beam.runs()`, in that order, switch on the `Beam.MemberRun` with no `default`:
   - `Shared` adds `BeamValue.BEGIN` to the note of its first member, `BeamValue.END` to the note of its last,
     and `BeamValue.CONTINUE` to each note between;
   - `Stub` adds `hookValue(stub.side())` to the note of its member. `hookValue` takes a `Beam.StubSide` and has
     only the arms `LEFT` and `RIGHT`.

   `Beam.runs()` gives the outermost level first, so each note gets its `<beam>` elements in the order of their
   numbers, and the written XML does not change. Delete `beamValues`, `runValue` and the `EnumMap`. Replace
   `addBeams` with `addBeam`, which adds one beam of one level to one note. Delete `Beam.Member.position()`, whose
   only caller was `beamValues`.
3. In `src/main/java/songscribe/layout/HitRegionBuilder.java`, make `addBeams` add
   `layoutResult.requireBeamLayout(beam).boundsSs()` as the region of each beam, and delete `beamGroupRectSs`, which
   measures the beams a second time and has no other caller. The region is then the box of the drawn beams. It does
   not reach to the innermost level at an end of the group where no beam of that level is drawn.
4. In `src/main/java/songscribe/engraving/BeamMetrics.java`, delete `beamTranslationSs(double)`. Move its reason to
   the Javadoc of `BEAM_TRANSLATION_SS`: the inner beams and the French-beam stems must step by this same distance,
   or the stem tip lands off its beam. In the Javadoc of `beamStackHeightSs`, delete "for unthickened beams".
5. In the Javadoc of `LayoutResult.StemLayout` (`src/main/java/songscribe/layout/LayoutResult.java`), delete
   ", at any thickening".
6. Make these package-private, because only their own package now uses them: the record `BeamEnds` and its public
   `inkFootprint`; `BeamLayout.direction`, `stems`, `outerEdgeYSs` and `innerEdgeYSs`; and `Beam.innermostLevel`,
   which `Beam.graceStemTouchesBeamAbove` and `BeamTest` use.
7. In `src/main/java/songscribe/dom/BeamLevel.java`, delete `next()` and the array `LEVELS`, which have no caller
   after tasks 1 and 2. In the class Javadoc, keep the sentence that the constants are declared outermost first, and
   name `values()` and `number()` as what relies on it.
8. Delete `songscribe.util.ClipScope` and `src/test/java/songscribe/util/ClipScopeTest.java`: `BeamGroupRenderer` was
   the only user. In `src/main/java/songscribe/util/GraphicsState.java`, move the body of `restoreTransform` into
   `close()`, with its comment about `SunGraphics2D.setTransform`, and delete the method, which was static only for
   `ClipScope`. Correct the class Javadoc so that it does not name `ClipScope`: the scope restores no clip and no
   rendering hint, and both need a copy of the graphics.
9. In `plans/open-findings.md`, delete the entry "Any work that changes `dom/Beam`".
10. Run `ide_optimize_imports` on each Java file that `git status` shows as added or modified.

## ✅ Phase 3: Unit Tests

**Status:** Complete  <br>
**Recommended model/effort:** Sonnet, medium — derives geometric assertions from the contracts of phase 1

Read `.claude/rules/ide.md`, `guides/conventions/testing-common.md` and `guides/conventions/testing-unit.md` first, and
the Javadoc of `Beam.runs` and `BeamLayout.beamsSs`. Do not compile in this phase; phase 5 does.

### Tasks

1. Rename the class `BeamStubTest` (`src/test/java/songscribe/dom/BeamStubTest.java`) to `BeamRunsTest` with
   `ide_refactor_rename`, and make it test the contract of `Beam.runs()`. A test cannot make a `MemberRun`, so give
   the class two private records for what a row expects, both of one sealed interface: a shared run as its
   `BeamLevel` and the positions of all its members, and a stub as its `BeamLevel`, the position of its member and
   its `Beam.StubSide`. A position is the place of the note in the row's list of notes, grace notes included. A row
   has a description, its notes and every run that it expects, in order. One test method turns `beam.runs()` into the
   same form and compares the two lists. Name it for the contract of `runs`.

   Every row expects first a shared run of all its members at `EIGHTH`. The rows, with what each one expects after
   that, are:
   - semiquaver, quaver, quaver: a right stub on the first note at `SIXTEENTH`;
   - quaver, quaver, semiquaver: a left stub on the last note at `SIXTEENTH`;
   - quaver, demisemiquaver, semiquaver: a shared run of the last two at `SIXTEENTH`, then a right stub on the second
     at `THIRTY_SECOND`;
   - semiquaver, demisemiquaver, quaver: a shared run of the first two at `SIXTEENTH`, then a left stub on the second
     at `THIRTY_SECOND`;
   - quaver, semiquaver, quaver: a right stub on the second note at `SIXTEENTH`;
   - semiquaver, semiquaver, quaver: a shared run of the first two at `SIXTEENTH`;
   - three quavers: nothing more;
   - semiquaver, quaver, semiquaver: at `SIXTEENTH`, a right stub on the first note, then a left stub on the last;
   - semiquaver, semiquaver, quaver, semiquaver, semiquaver: at `SIXTEENTH`, a shared run of the first two, then one
     of the last two;
   - semiquaver, grace quaver, semiquaver: a shared run of the two semiquavers at `SIXTEENTH`. The grace note is in no
     run.

   Rename `testCasesCoverEveryStub` to `testCasesCoverEveryStubSide`, and compare the sides of the expected stubs with
   `Beam.StubSide.values()`. Rewrite the class Javadoc to match.
2. In `src/test/java/songscribe/layout/BeamLayoutTest.java`, add two rows to `flatGroupCases()`, so that the place of a
   stack of three beams comes from LilyPond too. LilyPond 2.26 reports these values of `Beam.positions`:
   - "thirty-seconds just below the middle line, stems up": three `demiSemiquaver(1, Stem.AUTO)`, 2.81;
   - "thirty-seconds just above the middle line, stems down": three `demiSemiquaver(-1, Stem.AUTO)`, -2.81.

   Then add the parameterized test `testEachBeamIsARoundedOutlineOfItsRunAtLilyPondsThicknessAndDistance`, of the
   contract of `BeamLayout.beamsSs()`. It walks `beam.runs()` and `beamsSs()` together, and asserts that they have the same size.
   `LaidOutGroup` must then also hold the `Beam`. For each outline it asserts:
   - from `getBounds2D()`, only the left and the right edge, which are those that the contract gives for the run: the
     outer edges of the first and the last stem, or, for a stub, the edge of its stem and the point
     `BeamMetrics.STUB_LENGTH_SS` from the center of that stem. Take the edges of a stem from `stemCenterXSs` and
     `StemMetrics.halfWidthSs()`;
   - at an X one `BEAM_BLOT_DIAMETER_SS` inside each end, that the outline contains the point just inside each long
     edge, and does not contain the point just outside it. The outer edge that the test expects is
     `outerEdgeYSs(BeamLevel.EIGHTH, x)`, moved toward the noteheads by one `BeamMetrics.BEAM_TRANSLATION_SS` for each
     level from `EIGHTH` in to the level of the run. The inner edge is `BeamMetrics.BEAM_THICKNESS_SS` further. Do not
     take them from `innerEdgeYSs`, or from `outerEdgeYSs` of the inner level: a wrong thickness or distance would then
     pass. "Just" is a named constant of 0.01 staff space, which is more than the round pen passes an edge on the
     slopes of these rows;
   - that each of the four corners is round, the free end of a stub included: the outline does not contain the point
     that is a named constant of 0.002 staff space inside the end in X and inside the long edge in Y. An outline with
     square corners contains that point.

   Each row gives its notes, the direction of the stems and whether the beam slopes, and the test asserts the last
   two before it looks at the outlines. The rows, each one with stems up and with stems down, are:
   - three demisemiquavers on one pitch;
   - semiquaver, quaver, semiquaver on one pitch;
   - semiquaver, quaver, semiquaver on the staff positions of `SlopedTrioCase`, so that the beam slopes. On a level
     beam, a stub whose Y is read at a wrong X passes, so do not leave these rows out.

   Write no test of `boundsSs()` here: `HitRegionBuilderTest` and task 3 cover it.

   Add also the test `testLilyPondsLimitOnAPartialBeamHasNoEffectAtTheTightestSpacing`, whose promise the Javadoc of
   `BeamMetrics.STUB_LENGTH_SS` relies on. Lay out a beamed semiquaver, quaver and semiquaver with no accidental,
   dot or lyric. For each two neighboring columns, assert that `ColumnGap.isolated(left, right).strutSs()`, the least
   distance that spacing allows, is at least `BeamMetrics.STUB_LENGTH_SS` divided by a test constant for LilyPond's
   proportion of 0.75. The stems are as far apart as the columns, because every stem of a beam is on the same side of
   its notehead.
3. In `src/test/java/songscribe/layout/DisplacedLayoutTest.java`:
   - In `testABeamKeepsItsYAtItsTwoEnds`, assert also that the left and the right edge of `displacedBeam.boundsSs()`
     are those of `displacedFootprint`, and that the tip of the stem of each member, from `displacedBeam.stems()`, lies
     on `displacedBeam.outerEdgeYSs(BeamLevel.EIGHTH, x)` at the center of that stem in `displaced.lineColumns()`.
     Rename the method to `testAMovedBeamKeepsItsYAtItsTwoEndsAndStaysOnItsStems`.
   - Delete `testABeamKeepsItsThickening`, `beamedPair`, `depthSs` and `LEVELING_SHIFT_SS`.
   - Inline `displacementOf(LayoutResult, double)` into `displacementOf(LayoutResult)`, which is then its only caller.
4. In `src/test/java/songscribe/io/musicxml/MusicXmlBeamTest.java`, make the test able to see the order of the
   `<beam>` elements, which its class Javadoc promises. `beamValuesByNote` puts them into a `TreeMap`, which sorts
   them and hides a level that is written twice. Compare for each note a list with one entry of number and value for
   each `<beam>`, in document order, and make `levels(...)` build the same list. The rows do not change.
5. Run `ide_optimize_imports` on each Java file that this phase changed.

## ✅ Phase 4: Write the End-to-End Tests

**Status:** Complete  <br>
**Recommended model/effort:** Sonnet, medium — writes two tests that measure captured pixels, and a fixture

Read `.claude/rules/ide.md`, `guides/conventions/testing-common.md` and `guides/conventions/testing-e2e.md` first, and
the Javadoc of `RoundPen` and `BeamLayout.beamsSs`. Do not compile in this phase; phase 5 does. Do not run an e2e test;
the main session does that in phase 6.

### Tasks

1. Add the fixture `src/test/resources/fixtures/beams-above-the-staff.musicxml`, in the form of `beam-stubs.musicxml`,
   in the key of C (`<fifths>0</fifths>`), with two lines of one measure. Each line holds one beamed pair of eighth
   notes with `<stem>up</stem>` on each note, so that the beam is above the staff and no staff line crosses it. The
   higher note comes first, so that no notehead is beside the beam between the stems:
   - line 1: C6 and A5;
   - line 2, an octave, so that the beam is steeper: E6 and E5.

   Add its value `BEAMS_ABOVE_THE_STAFF` to `src/test/java/songscribe/e2e/SongFixture.java`, with a Javadoc of the song
   and the places `FIRST_NOTE` and `FIRST_NOTE_OF_SECOND_LINE`.
2. Add two helpers:
   - in `src/test/java/songscribe/e2e/HitRegionDriver.java`, `Rectangle beamBoundsInLine(ElementLocation noteLocation)`,
     the box in which the layout draws the beam of a note, in the pixels of its line component. It has the form of
     `fallBoundsInLine`, and takes the box from `requireLayoutResult().requireBeamLayout(beam).boundsSs()`;
   - in `src/test/java/songscribe/e2e/PixelCapture.java`, `static double inkAmount(BufferedImage image, Rectangle area)`,
     the painted area of `area` in pixels: the sum of the alpha of its pixels, divided by 255. A pixel that the ink
     covers in part counts in part. It is for a component that is not opaque, as a line component is.
3. Add `src/test/java/songscribe/e2e/BeamDrawingTest.java`, which extends `E2ETest`, with the test
   `testABeamIsDrawnAtItsThicknessAtEachZoom`. The promise is that of `RoundPen` and `BeamLayout.beamsSs()`: a beam has
   one thickness, whatever its slope and its place on the pixel grid. A scroll moves a line by whole pixels, so a change
   of zoom is what moves a beam on that grid.
   - **Setup:** load `SongFixture.BEAMS_ABOVE_THE_STAFF`, and enter the select mode, so that no preview is drawn.
   - **Action:** for each `ZoomStop` that has a keyboard shortcut (`NATURAL`, `PERCENT_200`, `PERCENT_300`,
     `PERCENT_400` and `HIGHEST`), call `score.zoomTo` and `app.pause()`. Then capture the line component of each of
     the two lines with `PixelCapture.capture`.
   - **Expected result:** take the box from `beamBoundsInLine`, half a staff space less at the left and at the right, so
     that it holds no stem, and 2 pixels more at the top and at the bottom, so that it holds the anti-aliased edges.
     `inkAmount` of that box, divided by its width in pixels, is the mean thickness of the beam in pixels. The expected
     value is `BeamMetrics.BEAM_THICKNESS_SS + BeamMetrics.BEAM_BLOT_DIAMETER_SS * (Math.hypot(1, slope) - 1)`,
     times `ScoreDriver.scoreView().getViewScale().viewPxPerSs()` read on the event thread, within a named tolerance
     of 2 percent. The second term is what the round pen adds to a sloped beam between its corners; without it a
     correct steep beam can miss by more than the tolerance. `slope` is
     `(bounds.getHeight() - BEAM_THICKNESS_SS) / (bounds.getWidth() - BEAM_BLOT_DIAMETER_SS)`, from the `boundsSs()` of
     the beam. Make
     one assertion for each beam at each zoom, with the line and the zoom in its description. A beam that is filled and then stroked misses by 3 to 10 percent at some places on the grid.
4. In `src/test/java/songscribe/e2e/GraceEntryTest.java`, add the test
   `testABeamStretchesWithItsNotesWhileTheHostIsPreviewed`, beside
   `testAnEndingFollowsItsNotesWhileTheHostIsPreviewed`, whose form it follows. The promise is that of
   `LineComponent.drawnLayoutResult`: the preview draws the displaced layout, so the beam reaches the note that moves.
   - **Setup:** load `SongFixture.BEAMS_ABOVE_THE_STAFF`, and scroll its first line into view.
   - **Action:** choose the grace note tool with `score.selectDuration(AppDriver.graceEighthNoteAction())`. Click at
     `score.insertionPointAfter(firstNote, ScoreDriver.MIDDLE_STAFF_LINE)`, between the two beamed notes, and call
     `score.awaitHostCanBePlaced()`. Read `beamBoundsInLine` of the first note, which is the box in the committed layout.
     Move the mouse to `score.insertionPointAfter(firstNote, HOST_STAFF_POSITION)`, call `app.pause()`, and read the
     shift as the test of the ending does. Then capture the line component.
   - **Expected result:** the shift is more than one staff space. The gap that the move opens is filled by the beam:
     in the rows of the committed box, from its right edge to half a staff space short of its right edge plus the shift,
     each column of pixels has ink. The half staff space leaves out the stem that moved, which would otherwise pass for
     the beam. The rows are above the staff, so neither the grace note nor the preview of its host is in them.
5. Run `ide_optimize_imports` on each Java file that this phase changed.

## ✅ Phase 5: Compile, Test and Compare

**Status:** Complete  <br>
**Recommended model/effort:** Sonnet, medium — runs the gate and corrects what it finds

### Tasks

1. Run `./scripts/compile.sh --test`. It must report SUCCESS.
2. Run `./scripts/test.sh BeamLayoutTest DisplacedLayoutTest HitRegionBuilderTest BeamRunsTest BeamTest BeamMetricsTest MusicXmlBeamTest TieLayoutTest GraphicsStateTest PackageDependencyTest`.
   It must be green.
3. Run `./scripts/compare-rendering.sh HEAD`, which compares the uncommitted work with the last commit. If this work
   is already committed, name the commit before it instead. Exit status 1 is expected, because beams change.
   Judge the report that the script prints, not the look of the images:
   - No image of a fixture without a beam may differ. `grep -rL --include='*.musicxml' 'beam number'
     src/test/resources/fixtures` lists those fixtures, and the name of an image holds the name of its fixture. A
     difference there, such as in a tie, is a defect: find its cause and correct it.
   - No image may change its size, every song that opened in the base must open now, and no strip may paint outside its
     clip.

## ✅ Phase 6: Run the End-to-End Tests

**Status:** Complete  <br>
**Recommended model/effort:** Sonnet, low — runs three e2e tests

Only the main session runs this phase, after phase 5 is complete. A subagent may not run an e2e test, so
`/execute-plan` stops here and launches no agent for it. Keep the ⏸️ status until the main session has run the tests,
and then record the phase as complete. Read *Development Scripts* in `.claude/rules/development.md` first: it states
when a run needs the approval of the user, and when to stop after a failure.

### Tasks

1. Run the new tests:
   `./scripts/test.sh e2e BeamDrawingTest.testABeamIsDrawnAtItsThicknessAtEachZoom GraceEntryTest.testABeamStretchesWithItsNotesWhileTheHostIsPreviewed`.
   They must pass.
2. Then run the test that this work affects:
   `./scripts/test.sh e2e ScoreMarkSelectionTest.testAClickOnAMarkThatSpansNotesSelectsItAndDrawsItSelected`. One of
   its rows clicks a beam and checks that the beam is selected and drawn in the selection color, so its steps reach the
   new hit region and the new drawing. It must pass.
