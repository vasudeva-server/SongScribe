# Wavy Glissandos (issue #861)

A glissando is drawn as a row of waves in place of a straight line. Each wave is the outline of
`wiggleVibratoSmallestFast` (U+EAD0) from the font Finale Maestro. The outline is in the code, and the
font is not in the app. A fall does not change.

## Status Dashboard

| Phase | Description | Status | Sub-plan |
|-------|-------------|--------|----------|
| 1 | [Wave Geometry and Layout](#-phase-1-wave-geometry-and-layout) | ✅ Complete | — |
| 2 | [Room for a Glissando Between Moved Notes](#-phase-2-room-for-a-glissando-between-moved-notes) | ✅ Complete | — |
| 3 | [Renderer, Export and Documents](#-phase-3-renderer-export-and-documents) | ✅ Complete | — |
| 4 | [Tests](#-phase-4-tests) | ✅ Complete | — |
| 5 | [Compile and Test Gate](#-phase-5-compile-and-test-gate) | ✅ Complete | — |
| 6 | [Visual Check by the User](#-phase-6-visual-check-by-the-user) | ✅ Complete | — |

## ✅ Phase 1: Wave Geometry and Layout

**Status:** Complete  <br>
**Recommended model/effort:** Opus, medium effort — new types, a contract that callers and tests derive from, and one rule for the gap that the spacing also reads

Read `.claude/rules/contracts.md`, `.claude/rules/java.md`, `.claude/rules/ide.md`,
`guides/subsystems/line-layout.md` and `guides/conventions/spatial-units.md` first. Do not compile in this
phase: `ColumnGap`, `SlideRenderer` and `SlideLayoutTest` do not compile until phases 2, 3 and 4.

### Tasks

1. Create `src/main/java/songscribe/shape/TileAdvance.java`, a public record `TileAdvance(double ss)`: the
   distance from one copy of a repeated shape to the next. Give it `int wholeIn(double lengthSs)`, which
   answers how many whole advances fit in a length, as
   `(int) Math.max(0, Math.floor(lengthSs / ss + WHOLE_TILE_TOLERANCE))`. Move the constant
   `WHOLE_TILE_TOLERANCE` and its comment here from `layout/TrillGeometry`. State in the Javadoc that a length a
   rounding error short of a whole number of advances holds that whole number, and that the result is 0 for a
   length shorter than one advance, a negative length included.
2. In `src/main/java/songscribe/layout/TrillGeometry.java`, make `WavyLine.TILE_ADVANCE_SS` a `TileAdvance` named `TILE_ADVANCE`, and make
   `wavyLine(Footprint)` call `wholeIn`. Keep its `Math.max(1, ...)`, which is the rule of the trill. What a trill
   draws does not change.
3. Create `src/main/java/songscribe/shape/WaveRow.java`, a public final class. An instance is a row of at least
   one wave of a glissando. Use `shape/AccentShape` as the pattern for a path that is built once.
   - The outline of one wave, in font units with Y down, is one closed path with the winding rule
     `WIND_NON_ZERO`:

     ```
     M 20 -37   C 52 -37 59 0 95 0   C 144 0 162 -25 186 -47   L 178 -62
     C 159 -52 155 -52 145 -52   C 119 -52 104 -92 65 -92   C 37 -92 6 -74 -30 -29
     L -17 -20   C -3 -31 5 -37 20 -37   Z
     ```

   - 1000 font units are one em and one em is 4 staff spaces, so 250 font units are one staff space.
   - The advance is 167 font units (0.668 staff space), held as a `TileAdvance`. The ink runs from x = -30 to
     x = 186 (0.864 staff space) and from y = -92 to y = 0 (0.368 staff space).
   - Name each of these numbers as a constant. The coordinates of the path are the one exception, as in
     `AccentShape`. Derive `OVERHANG_SS`, the ink length minus the advance (0.196): how far the ink of a wave runs
     past its advance. The waves are never scaled to fit a length, so offer no scale parameter.
   - `static @Nullable WaveRow longestIn(double lengthSs)`: the row of the most waves whose ink fits in the length,
     and null when not one wave fits. The count is `ADVANCE.wholeIn(lengthSs - OVERHANG_SS)`.
   - `static WaveRow of(int waveCount)`. State in the Javadoc the precondition that `waveCount` is at least 1. Add
     no check, because its callers pass constants.
   - `double lengthSs()`: the length of the ink of the row, `waveCount` advances plus `OVERHANG_SS`.
   - `Path2D.Double outlineSs()`: the outline of the row, whose ink starts at x = 0 and is centered on y = 0.
     Consecutive waves overlap at their ends, so keep `WIND_NON_ZERO` on the result.
   - In the Javadoc of the class, name the source of the outline: Finale Maestro, U+EAD0
     `wiggleVibratoSmallestFast`, Copyright (c) 2021 MakeMusic, Inc., SIL Open Font License 1.1. State that the
     outline stays under that license and not under the license in the header of the file, and that the license
     requires this notice to stay.
   - `static Rectangle2D turnedWaveBoundsSs(double cosine, double sine)`: the bounds of the outline of one wave,
     turned about the start of its ink. The ink of a slanted wave reaches back past its start.
4. In `src/main/java/songscribe/layout/NoteGeometry.java`, add `static List<BBox> ledgerLinesSs(NoteElement note)`: the
   box of each ledger line of the note, from the origin of the note, and an empty list when it has none. Take the X of
   each from `getLedgerLineGeometry(note).extentAtSs(...)`, the Y from `LedgerLine.forEachOffsetSs`, and the height
   from `LedgerLine.THICKNESS_SS`. It is public, because `ui/renderer/NoteRenderer` draws the ledger lines from it.
5. Write the contract of `SlideLayout.NoteAnchors.glissandoTo` and of `SlideLayout.Glissando` in
   `src/main/java/songscribe/layout/SlideLayout.java` before you change their code. It promises:
   - The row lies on the straight line between the right end of the first ink, at its `centerYSs`, and the left end
     of the second ink, at its `centerYSs`, with at least `DRAWN_GAP_SS` left at each end. The waves are never
     stretched or squeezed.
   - No ink of the row is nearer than `LEDGER_CLEARANCE_SS` to a ledger line of either note, as the line is drawn,
     with its round ends. A row at exactly that distance is clear.
   - Where a row that keeps only `DRAWN_GAP_SS` at each end is that clear of the ledger lines, the row is that one: it
     holds as many waves as fit, and its two gaps are equal. Otherwise the gap at a note with ledger lines grows until
     the ink of the row starts `LEDGER_CLEARANCE_SS` to the side of their ends, and the row holds as many waves
     as fit in what is left, centered there.
   - The result is null when the second ink does not start to the right of the end of the first ink, so a row
     never runs backward over the heads. State no precondition that the second note stands to the right: a file can
     hold a note moved left, and the preview of a grace note held over that note then has it on the left.
   - The result is null when not one wave fits. The row holds at least `MIN_WAVES_WHEN_SPACED` waves when the space
     between the two inks is at least what `Glissando.minInkSpaceSs` answers for the two notes.
6. Implement that contract in `SlideLayout`. One rule gives the gap at a note, and the row, the spacing of the line and
   the limit of a moved note all use it:
   - In `Glissando`, set `DRAWN_GAP_SS` to `0.3`, and add `public static final double LEDGER_CLEARANCE_SS = 0.13` and
     `public static final int MIN_WAVES_WHEN_SPACED = 2`. Name them with `{@value}` in the contract of `glissandoTo`.
     Delete `MIN_DRAWN_LENGTH_SS`, `RESERVED_LENGTH_SS`, `MIN_RESERVATION_SS` and the record `EndPoint`.
   - Create `src/main/java/songscribe/layout/LedgerReach.java`, a package-private record
     `LedgerReach(List<Double> pastInkSs)`: how far each ledger line of a note reaches
     past the ink of the note, on the side of the other note. A value is negative where the ink reaches farther, as
     past an accidental or a dot, and the list is empty for a note with no ledger line. Do not add a case for dots or
     accidentals: a negative value leaves the gap at `DRAWN_GAP_SS`.
     - `static LedgerReach rightOf(List<BBox> ledgerLines, double inkRightXSs)` and
       `static LedgerReach leftOf(List<BBox> ledgerLines, double inkLeftXSs)`.
     - `double gapSs(double cosine, double overshootSs)`: the gap along a slope, the largest of `DRAWN_GAP_SS` and, for
       each value, `(value + LEDGER_CLEARANCE_SS + overshootSs) / cosine`.
   - Add `static double minInkSpaceSs(LedgerReach source, LedgerReach target)` to `Glissando`:
     `source.gapSs(1, 0) + WaveRow.of(MIN_WAVES_WHEN_SPACED).lengthSs() + target.gapSs(1, 0)`. It is 2.132 with no
     ledger line, 2.257 with one quarter note that has ledger lines and 2.382 with two, and 2.384 and 2.636 for whole
     notes. Do not add a smaller space for a full line: two waves are always reserved, also when the line then
     does not fit.
   - Give `NoteAnchors` a third component, `List<BBox> ledgerLines`, in layout space. `NoteAnchors.of` fills it from
     `NoteGeometry.ledgerLinesSs`, moved to the origin of the note and to `centerYSs`. Correct the sentence about
     `inkExtent` in its Javadoc: a glissando can meet a ledger line, so the ledger lines are a component of their own.
     The extent leaves out the flag because a glissando never meets it.
   - `Glissando` holds three things and no more: the start of the ink of the row, the unit direction from the first
     attachment point to the second, and the `WaveRow`. Do not hold the end. Derive it as the start plus the
     direction times `lengthSs()` of the row, so that no instance can hold an end that disagrees with its row.
   - Make `between` work in this order:
     1. Return null when the second ink does not start to the right of the end of the first. The distance between
        the two points is then never 0.
     2. Place a row with `DRAWN_GAP_SS` at each end: `WaveRow.longestIn` of the length that is left, centered in it.
        Return null when no wave fits.
     3. Return that row when its outline is clear of every ledger line of both notes. For each line, make a
        `RoundRectangle2D.Double` from its box, grown by `LEDGER_CLEARANCE_SS` on each side, with the arc width and the
        arc height equal to the grown height. The row is clear when the `Area` of its outline and the `Area` of that
        shape have no common part. Do not use the grown box itself: its square corners reach farther than the drawn
        round ends, and they would move the row from middle C up to G, which is clear.
     4. Otherwise place a row again, with `gapSs` of the `LedgerReach` of each note. The overshoot at the first note is
        minus the left edge of `turnedWaveBoundsSs`. At the second note it is the right edge of those bounds minus
        `WaveRow.of(1).lengthSs()` times the cosine. Return null when no wave fits.
   - Delete `startXSs()`, `startYSs()`, `endXSs()` and `endYSs()`. The outline and the strip are all that a caller
     needs.
   - Make `stripSs` use the held direction and the derived end, and not compute a direction from two points. It
     then covers the waves that are drawn.
   - One wave is correct when only one fits. This occurs in the preview of a grace note held over the next
     note, because the notes there do not have the reserved space yet. Do not return null for it.
   - Add `Path2D.Double inkOutlineSs()`: the outline of the row in layout space, made from `outlineSs()` of the
     row, turned to the held direction and moved to the start.
   - In the Javadocs of `SlideLayout.of` and of `LayoutResult.getSlideLayout`, say "when not one wave of its
     glissando fits" in place of "too short to draw" and "too short".
7. In `HitRegionBuilder`, keep `SLIDE_HIT_THICKNESS`, and correct the comments at the constant and in
   `addSlides` so that they speak of a thin slanted row of waves and not of a line.

## ✅ Phase 2: Room for a Glissando Between Moved Notes

**Status:** Complete  <br>
**Recommended model/effort:** Sonnet, medium effort — adds one kind of link to an existing mechanism, with the structure decided here

A stored sideways offset moves a note after the line is spaced. This phase stops such a note where its glissando has
room for two waves, as a tie already does. Read `.claude/rules/contracts.md`, `.claude/rules/java.md`,
`.claude/rules/ide.md`, `guides/subsystems/change-report.md` and `guides/conventions/strings.md` first. Do not compile
in this phase.

### Tasks

1. In `src/main/java/songscribe/layout/ElementColumn.java`, beside `touchingDistanceToSs`, add two package-private
   methods, so that the spacing and the offsets share one rule:
   - `boolean slidesInto(ElementColumn next)`: this column has a glissando and the element of `next` is a pitched
     note. `next` is the column directly after this one. It does not compare pitches, because a drag that holds one
     of the notes on the pitch of the other must not move the notes. Move the comment about a projected line here
     from `ColumnGap.glissandoReservationFloorSs`.
   - `double minGlissandoDistanceToSs(ElementColumn next)`: from origin to origin, `touchingDistanceToSs(next)` plus
     `SlideLayout.Glissando.minInkSpaceSs` of the two notes. Make the two `LedgerReach` values from
     `NoteGeometry.ledgerLinesSs` of each note, against the ink that `touchingDistanceToSs` counts:
     `rightExtentTowardSs(next)` for this column and `next.getLeftExtentSs()` for `next`.

   Make `glissandoReservationFloorSs` in `src/main/java/songscribe/layout/ColumnGap.java` use both, in place of
   `SlideLayout.Glissando.MIN_RESERVATION_SS`, which does not exist.
2. In `src/main/java/songscribe/dom/NoteOffsetLimits.java`, add `GLISSANDO` to `Cause`, and name the glissando in the
   Javadocs of the interface and of `LimitedOffset`.
3. In `src/main/java/songscribe/layout/HorizontalNudges.java`:
   - Add `glissandoLinks()` and put it into `linksInLineOrder`. For each two neighboring columns where the left one
     `slidesInto` the right one, it gives `Link.of(left, right, left.minGlissandoDistanceToSs(right), Cause.GLISSANDO)`.
   - In `melismaLineLinks`, delete the link between a paired grace note and its host, with the local variable
     `melismaEndsHere`. Every paired grace note has a glissando, and the new link keeps the same distance. Then delete
     `LyricPlace.GracePair.minDistanceToHostSs`, which has no other caller.
   - Correct the class Javadoc and the Javadoc of `Link`. State that two notes that a glissando joins stay at
     least the space of two waves apart, that this holds for every paired grace note and its host, and that a beamed
     note with a glissando keeps the larger of the two distances.
4. In `src/main/resources/songscribe/strings.properties`, add this line directly before
   `report.reason.glissando.same.pitch`:
   `report.reason.glissando.no.room = A note was moved to make room for a glissando.`
5. In `src/main/java/songscribe/dom/ChangeReason.java`, add
   `GLISSANDO_NO_ROOM(Strings.REPORT_REASON_GLISSANDO_NO_ROOM)` to `General`, directly before `GLISSANDO_SAME_PITCH`. In
   `RecordedChange.noteMovedBack`, map `Cause.GLISSANDO` to it. `SongLoad.RepairedLoad.limitOffsets` then replaces the
   stored offset, reports the change and leaves the song modified, with no other change.

## ✅ Phase 3: Renderer, Export and Documents

**Status:** Complete  <br>
**Recommended model/effort:** Sonnet, low effort — applies types and text that this plan and phases 1 and 2 decide

Read `.claude/rules/java.md` and `.claude/rules/ide.md` first. Do not compile in this phase.

### Tasks

1. In `src/main/java/songscribe/ui/renderer/SlideRenderer.java`, make `drawGlissando` fill
   `glissando.inkOutlineSs()`. Open `try (var _ = GraphicsState.save(g2))` inside `drawGlissando` itself, because
   `renderPreviewGlissandoTo` calls it with no saved state. Inside it, call
   `invariants.translateToLayoutSpace(g2)` and then fill, as `EndingRenderer.render` does. Do not convert a Y with
   `layoutYToComponentYSs` here. Measure nothing in the renderer.
2. Delete `src/main/java/songscribe/engraving/SlideMetrics.java` with `jet_brains_safe_delete`. Its only user
   was `drawGlissando`.
3. In the class Javadoc of `src/main/java/songscribe/ui/renderer/RecordingGraphics2D.java`, remove "and the preview glissando" from the
   sentence about `RoundStrokes.drawRoundedLine`, because the glissando no longer calls it. Ledger lines still do.
   In `src/main/java/songscribe/ui/renderer/NoteRenderer.java`, make `renderLedgerLines` draw one line for each box of
   `NoteGeometry.ledgerLinesSs(note)`, from its left edge to its right edge at its middle Y, so that the glissando keeps
   clear of the lines that are drawn. What it draws does not change.
4. In `src/main/java/songscribe/io/musicxml/NoteSpanBuilder.java`, make `addSlide` write `LineType.WAVY` in
   place of `LineType.SOLID`, so that another application shows what SongScribe draws. The reader does not read
   this attribute, so do not change the reader.
5. In `THIRD_PARTY_LICENSES.txt`, add a section "SIL OPEN FONT LICENSE 1.1", in the form of the other sections,
   to the contents list and to the body. Get the license text with
   `gh api -H 'Accept: application/vnd.github.raw' repos/eNote-GmbH/Maestro/contents/OFL.txt`. Change the
   first paragraph of the file so that it covers fonts as well as libraries. List these five:
   - Finale Maestro, the outline of one glyph: Copyright (c) 2021 MakeMusic, Inc.
   - Bravura 1.392: Copyright © 2021, Steinberg Media Technologies GmbH, with Reserved Font Name "Bravura"
   - Source Sans 3 3.052: © 2023 Adobe, with Reserved Font Name 'Source'
   - Tiro Bangla 1.52: Copyright 2020 The Indigo Project Authors
   - Emmentaler 2.24.4: Copyright (c) The LilyPond authors (lilypond.org), with Reserved Font Name "Emmentaler"
     and "Feta". LilyPond offers it under the OFL or the GPL with a font exception; state that SongScribe
     elects the OFL.

   Add two more entries, each with its own notice:
   - MusescoreIcon, from MuseScore: GNU General Public License version 3 with a font exception. Copy the notice
     and the exception from the top of
     `gh api -H 'Accept: application/vnd.github.raw' repos/musescore/MuseScore/contents/LICENSE.txt`, and refer
     to the file `LICENSE` of this project for the text of the GPL.
   - C059 Italic: Copyright 2014 by (URW)++ Design & Development, GNU Affero General Public License version 3 with
     an exemption for documents. Copy the exemption from
     `gh api -H 'Accept: application/vnd.github.raw' repos/ArtifexSoftware/urw-base35-fonts/contents/LICENSE`,
     and the license text from `COPYING` in the same repository.

   Delete `src/main/resources/fonts/BravuraText.otf`, which no code loads. Keep `TiroBangla-Italic.ttf`, although
   no code loads it, because the user wants it for future use. After the edit, compare the entries with
   `src/main/resources/fonts`: each font file there has an entry.
6. In `specs/settled-promises.md`:
   - Under **Spacing**, add:
     - A glissando is a row of waves with the shape of Finale Maestro's smallest, fastest vibrato wave, not
       Bravura's. Each wave is 0.67 staff space long and 0.37 high, and the row turns to the slope between its two
       notes. The waves are never stretched or squeezed. As many as fit are drawn, centered between the notes.
     - A glissando stops at least 0.3 staff space from the edge of the notehead, measured at the middle of its height,
       or from the accidental or the last dot. It never touches a ledger line: it stays at least 0.13 staff space from
       each. It keeps the 0.3 gap where that already leaves 0.13, and only otherwise moves away from the ledger line.
     - Two notes that a glissando joins always stand far enough apart for two waves, also on a full line. That is 2.13
       staff spaces from ink to ink, and up to 2.64 where the notes have ledger lines. A line that fitted with the
       straight glissando can then be too long, and the user accepted that. The preview of a grace note held over the
       next note can show one wave, because those notes do not have that space yet. It can show none when the next
       note has an accidental, or when a note has ledger lines on a crowded line.
   - Under **Spacing**, add to the line that starts "Where two stems point the same way": "The space of two waves
     comes first: where a glissando joins the two notes, a lower second note stands no closer than that space, so
     it can stand as far away as a level one. This applies to a grace note and its main note, and to two ordinary
     notes."
   - Under **Marks moved by hand**, add: "A file whose sideways offset would leave the glissando of a note less room
     than two waves is treated in the same two ways as for a tie: the note stops where the glissando has room for two
     waves. The reason is "A note was moved to make room for a glissando." A beamed note that also has a glissando
     stops at that larger distance, with that reason."
7. In `specs/spacing-adjustability-constraints.md`, replace the text under "## Slides", which names types and a
   method that do not exist. State that `Slide` is an enum on the note (`GLISSANDO`, `FALL`), that
   `SlideLayout` places it, that `ColumnGap` reserves the space of a glissando from
   `SlideLayout.Glissando.minInkSpaceSs`, that `HorizontalNudges` keeps that space when a note has a stored
   offset, and that the user cannot move a slide.
8. In `specs/grace-spacing.md`, add a bullet under "## Caveats on the third column", with the heading "**A paired
   grace note has a floor.**": the tables show a grace note with no glissando. A glissando reserves
   `SlideLayout.Glissando.minInkSpaceSs` between the ink of the grace note and the ink of the host: 2.132 staff
   spaces, and more where one of the two has ledger lines. Where that floor is larger than a value in the tables, the gap has the size of the floor.
9. Do not change `src/main/resources/icons/connecting-glissando.svg`. The user makes the new toolbar icon.
10. Run `ide_optimize_imports` on each `.java` file under `src/main` that `git status --porcelain` lists as
    added, modified or untracked.

## ✅ Phase 4: Tests

**Status:** Complete  <br>
**Recommended model/effort:** Sonnet, medium effort — rewrites one test class and adds cases to two, from contracts that phases 1 and 2 state

Read `.claude/rules/java.md`, `.claude/rules/ide.md`, `guides/conventions/testing-common.md` and
`guides/conventions/testing-unit.md` first. Do not compile in this phase.

### Tasks

1. Rewrite `src/test/java/songscribe/layout/SlideLayoutTest.java` to the contract of
   `SlideLayout.NoteAnchors.glissandoTo`. Keep one parameterized test over ink spaces and rises, for
   notes with no ledger line, whose least ink space `LEAST_SPACE_SS` is `Glissando.minInkSpaceSs` of two empty
   `LedgerReach` values. The two points of a case are the right end of the first ink and the left end of the second,
   each at its `centerYSs`. Take the ink spaces from the two limits:
   `WaveRow.of(1).lengthSs() + 2 * DRAWN_GAP_SS` with `LIMIT_MARGIN_SS` on each side,
   and `LEAST_SPACE_SS` with `LIMIT_MARGIN_SS` on each side and also with no margin. Add -0.5, 0, 0.1 and 8.0.
   - The result is null exactly when the ink space is not positive, or the distance between the two points is less than
     `WaveRow.of(1).lengthSs() + 2 * DRAWN_GAP_SS`.
   - For every other placement, take `inkOutlineSs()`, move it by minus the first point, and turn it back by the
     angle of the line from the first point to the second. Assert on the bounds of the result, which show an
     outline that is turned or moved wrongly:
     - The first gap is the left edge of the bounds. The second gap is the distance between the two points minus the
       right edge. The two are equal within `TOLERANCE_SS`.
     - Each gap is at least `DRAWN_GAP_SS - TOLERANCE_SS`, because `TileAdvance` admits a row that is a rounding
       error too long.
     - Each gap is less than `DRAWN_GAP_SS` plus half of the difference between `WaveRow.of(2).lengthSs()` and
       `WaveRow.of(1).lengthSs()`, so one more wave does not fit.
     - The bounds are centered on y = 0, and their height is the height of the bounds of
       `WaveRow.of(1).outlineSs()`.
     - The width is `WaveRow.of(n).lengthSs()` for a whole number `n`, within `TOLERANCE_SS`. `n` is at least
       `MIN_WAVES_WHEN_SPACED` when the ink space that the case gives, not one computed from coordinates, is at
       least `LEAST_SPACE_SS`.

   Add a second test, a sweep over notes with ledger lines. Build the anchors with `NoteAnchors.of` from real notes.
   - Run it once for each pair of a first and a second note: first a quarter note, a whole note, a grace note and a
     dotted quarter note; second a quarter note, a whole note and a quarter note with a flat. For each pair, sweep
     every two positions from `StaffPosition.MIN` to `StaffPosition.MAX` where at least one note
     `needsLedgerLines()`, and nine ink spaces: `Glissando.minInkSpaceSs` of the two notes and steps of 0.15 above it.
     Name the pair, the positions and the ink space in the description of each assertion.
   - Flatten `inkOutlineSs()` and assert that each point is at least `LEDGER_CLEARANCE_SS` minus a named tolerance
     from each ledger line of both notes, as it is drawn. That distance is `Line2D.ptSegDist` from the middle line of
     the box, shortened by half its height at each end, minus half its height. Do not use `Area`, so that the test does
     not repeat the code.
   - In the turned frame of the first test, assert that each gap is at least `DRAWN_GAP_SS`, and that the width is at
     least `WaveRow.of(MIN_WAVES_WHEN_SPACED).lengthSs()`, each within the tolerance.

   Add a third test: a quarter note at position 6 (middle C) and one at position 2 (G), at their least ink space
   (2.257), have a row as wide as `WaveRow.of(3)`, with two equal gaps. It shows that a row that is already clear does not move
   away from the ledger line.
2. Do not add a test for `TileAdvance` or for the coordinates of the wave. `TrillGeometryTest` and the test above
   cover the count.
3. In `src/test/java/songscribe/layout/LayoutEngineTest.java`, correct the comment at `WAITING_GRACE_POSITION`,
   which speaks of a segment long enough to draw, so that it speaks of room for a wave.
4. In `src/test/java/songscribe/layout/HorizontalNudgesTest.java`, add one parameterized test: two notes that a
   glissando joins, moved toward each other by `CROSSING_NUDGE_SS`, stop at the least distance that spacing
   allows, and their row is at least as long as `WaveRow.of(MIN_WAVES_WHEN_SPACED)`. Take the least distance from
   the same notes on a line that overflows, as `PairedEnd.leastPairDistanceSs` does, and measure the row from
   the bounds of its outline, turned back to level.
   - Run every case below with the two notes inside the staff, and again with both on ledger lines.
   - Cases: the first note moved right, the second moved left, and both moved. Run each for two ordinary notes, for
     two notes under one beam, and for a paired grace note and its host. Give the two notes different pitches.
   - Build the songs with `SongFactory.atLayout` and a named `LineRest` of 4.0 staff spaces, as
     `layOutOverfullLineWithBrokenTie` does with another rest. At the default rest of 2.0, spacing already puts the
     notes at the least distance, so a moved note does not move at all.
   - A paired grace note does not use the line rest, so its case does not show movement. Assert only the distance.
   - Name the glissando in the Javadoc of the class. Keep
     `testAPairedGraceNoteAtAnEndOfAMelismaKeepsTheLeastDistanceFromItsHost` as it is: its promise does not change.
5. In `src/test/java/songscribe/io/musicxml/NoteOffsetReadTest.java`, add two cases to `movedNotes()`: the first note of
   a glissando moved right, and the second moved left, each with `ChangeReason.General.GLISSANDO_NO_ROOM`. Their song
   is one line of two crotchets with different pitches, the first with `Slide.GLISSANDO`, built with
   `SongFactory.atLayout` and a `LineRest` of 4.0, so that the small offset of the second test leaves room for two
   waves. Name the glissando in the Javadoc of the class.
6. Run `ide_optimize_imports` on the four test files.

## ✅ Phase 5: Compile and Test Gate

**Status:** Complete  <br>
**Recommended model/effort:** Sonnet, medium effort — runs the gate and corrects what it finds

Read `.claude/rules/java.md` and `.claude/rules/ide.md` first.

### Tasks

1. Run `./scripts/compile.sh --test`. It must report SUCCESS.
2. Run `./scripts/test.sh SlideLayoutTest NoteGeometryTest TrillGeometryTest LayoutEngineTest LayoutHitTesterTest MeasuredLineTest InsertionPlacementTest HorizontalSpacingCalculatorTest HorizontalNudgesTest LineCrossingLimitsTest StaffHeaderTest LyricLiftTest LyricLayoutBuilderTest NoteOffsetReadTest MusicXmlSlideTest MusicXmlSchemaTest PreviewPlacementTest OpticalSpacingTest`.
   All must pass. When a test fails because it holds the old space of a glissando as a number, derive the
   number from `SlideLayout.Glissando.minInkSpaceSs`. Never weaken an assertion.
3. In the main session, read `guides/conventions/testing-e2e.md`, then run the e2e tests whose steps reach the
   change:
   `./scripts/test.sh e2e LineOverlayTest.testTheGlissandoRunsFromTheGraceNoteToTheHost GraceEntryTest.testAGraceNoteHeldOverTheNextNoteShowsTheirGlissando ScoreMarkSelectionTest.testAClickOnAGraceNotesGlissandoWarnsAndSelectsNothing`.
   They check the painted bounds of the preview, the preview of a held grace note, and the hit region.

## ✅ Phase 6: Visual Check by the User

**Status:** Complete  <br>
**Recommended model/effort:** Sonnet, low effort — runs the app and records what the user reports

### Tasks

1. Ask the user before you start the app with `./scripts/run.sh`. Then ask the user to check:
   - Glissandos up, down and between neighboring pitches, at zooms of 100% and 200%.
   - A grace note and its host at the closest spacing: two waves, with a clear gap at each note.
   - A grace note held over a next note with no accidental: the preview shows at least one wave, and it does not
     jump when the button is released, apart from the notes that move apart. When the next note has an accidental,
     the preview can show no wave until the button is released.
   - A glissando from a dotted note, and one to a note with an accidental.
   - A glissando from and to a note on a ledger line, a whole note included: it never touches a ledger line. From
     middle C up to G it has three waves at the closest spacing, and from middle C to D it has two and starts a
     little farther from the head. The ledger lines themselves look as before.
   - The color of a selected glissando and of one that plays, and a click on a glissando.
   - Two ordinary notes with a glissando in a song with the default spacing: they stand a little farther apart than
     two notes with no glissando.
   - ✅ Checked without the user: a crowded line that fitted with straight glissandos and does not fit now opens with
     the alert that lines do not fit, a staff drawn in red and a clipped end. None of the user's own songs that open
     gets a new red staff.
   - A PDF export of a song with glissandos.
