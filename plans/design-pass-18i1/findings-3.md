# Findings, step 3: Tie curve

**Guards retired: 1** (the width guard of `seedTieBounds`, by C1 and Q1). No `@Nullable` retires. The first
answer of Q1 adds one, the return of `TieLayout.of`.

**Types that replace a runtime check: 1.** `BezierBow.Baseline` (C5) carries a width of more than zero.
`BezierBow.SlurShape` (C4) names the three constants of one law. `Direction` and `SpanEnd` (C2, C3) are types that exist already.

## Decisions

None.

## Confirmations

**Decision:** confirmed as written, except the entries that carry their own line.

### C1. A line can make a tie of no width, so the guard moves to the factory

**Decision:** as written. No command of the app moves a note sideways: the offset always comes from a file.
A moved note can also leave no room for a half of a broken tie, and not only for a whole tie.

Spacing alone cannot make one. A nudged note or a line that overflows can.

Spacing alone, on a line that fits:

- A whole tie. Two neighboring columns are at least the right extent of the first, plus 1.0, plus the left
  extent of the second apart (`HorizontalSpacingCalculator.calculateMinimumColumnSpacingSs`,
  `MIN_COLUMN_GAP_SS`). The ends each give up 0.2. The width is 0.6 or more.
- A half that enters. The first note stands at least 2.4 right of the header (`StaffHeader.firstInkXSs`,
  `calculateAnchorXSs`). The half starts 1.0 right of it. The width is more than zero.
- A half that exits. The last column keeps one line rest, at least 1.0, to the end of the staff
  (`glyphTrailingReservationSs`). The width is 0.6 or more. In front of a cautionary it is 0.55 or more.

Two cases break this:

- **A nudge.** `HorizontalNudges.of` applies the stored X offset of an element. It limits only beam members,
  and only against each other. A file gives the offset with no limit (`NoteMapper.java:183`,
  `MusicXmlUnits.offsetSs`). A tied note that is not beamed can stand on or left of the other one.
- **An overflow.** `placeColumnsHorizontally` puts the columns of a line that does not fit on their floors
  (`LayoutEngine.java:207-210`), past the end of the staff. With no cautionary and no flush barline,
  `LineCrossingLimits.lineEndXSs` answers the line width. A last note that stands there, tied to the next
  line, has a start right of the exit.

Today `TieLayout.of` builds that tie. `BezierBow.height` and `indent` get a width of zero or less, and give a
negative height and indent. At a width near -6.8 `indent` divides by zero. `TieRenderer` draws the curve and
`HitRegionBuilder.addTies` registers it. Only `seedTieBounds` skips it (`NoteAttachedStacker.java:318`).

Structure: `TieLayout.of` owns the width, as Q1 settles. The guard of `seedTieBounds` is deleted.
`seedTieArcIntoExtents` loses `spanWidthSs` (`:335`) and reads `arc.endXSs() - arc.startXSs()`, so its two
arguments cannot disagree.

Ruled out: keeping the guard in the stacker. The renderer and the hit region still get the bad curve.

### C2. The side of a tie is a `Direction`

- `Tie.tieArcDirection()` becomes the public `Direction arcDirection()`.
- `Tie.arcSign()` and `Tie.isAbove()` are deleted. The query `ide_find_references` answers these production
  callers: `TieLayout.java:105,171,210` and `NoteAttachedStacker.java:325` for `arcSign`, and
  `NoteSpanBuilder.java:168` for `isAbove`. The last one asks `arcDirection().isUp()`.
- `seedTieBounds` passes `tie.arcDirection()` on. Its conversion `arcSign() > 0 ? DOWN : UP` is deleted.
- `Direction` gets `int ySign()`: 1 for `DOWN` and -1 for `UP`, the sign in coordinates where Y grows
  downward. `Direction.sign()` answers the opposite sign.
- `seatRowHasDot` and `lineAvoidedHeightSs` take the `Direction`. The arithmetic of `TieLayout` reads
  `ySign()`.
- `LayoutEngine.java:343`, which negates `stemDirection.sign()`, reads `ySign()`.

Ruled out: keeping `arcSign()` beside `arcDirection()`, which states one fact twice and keeps a bare `int`
that selects a side. Also `-sign()` at each use, which repeats one conversion at five places.

### C3. The end of a tie is a `SpanEnd`

- `attachedXSs(ElementColumn column, SpanEnd end, Attachment attachment)` replaces the `int dir` of 1 or -1.
  `LEFT` extends to the right. The method reads the X and the notehead width from the column.
- `attachedStartXSs` and `attachedEndXSs` (`TieLayout.java:180-187`) are deleted. They exist only to pass
  the `int` and the type of the element.

`SpanEnd` means "one horizontal end of a drawn span", which is this value.

Ruled out: `Direction`, which is up or down.

### C4. The three constants of the slur law are one type, and `height` and `indent` are its operations

**Decision:** as written, and `heightSs` and `indentSs` are private to `BezierBow`. `BezierBow.slur` is the
one way to reach them, so no width that the law does not cover gets to it.

- New record `BezierBow.SlurShape(double heightLimitSs, double heightRatio, double maxIndentFraction)`, the
  `h_inf`, `r_0` and `max_fraction` of LilyPond `slur_shape`.
- It gets `double heightSs(double widthSs)` and `double indentSs(double widthSs)`. `f01` moves with them.
- `TieLayout` holds one constant of it, in place of `HEIGHT_LIMIT_SS`, `HEIGHT_RATIO` and
  `MAX_INDENT_FRACTION`.

Today `BezierBow.height` and `indent` (`BezierBow.java:48,52`) each take three adjacent `double`s. Their one
caller is `TieLayout.of`.

### C5. A bow is built from a baseline and a slur shape, not from five `double`s

**Decision:** as written, and `Baseline` carries the domain of the slur law, a width of more than zero. Its
compact constructor throws unless `endXSs > startXSs`. Without that check, `Baseline` would only move its
three `double`s to another constructor. The private constructor of `BezierBow` stops a swap of the indent
and the rise.

- New record `BezierBow.Baseline(double startXSs, double endXSs, double ySs)`.
- `BezierBow` becomes a final class with a private constructor. It is built by
  `BezierBow.slur(Baseline baseline, SlurShape shape)`, which derives the indent and the natural rise from
  the width. The natural rise is positive (downward).
- `withRiseSs(double riseSs)` sets the rise, and `withRiseShiftedBy` stays. The accessors stay.
- `TieLayout.of` builds the natural bow, then `natural.withRiseSs(side.ySign() * heightSs)`.

Today the constructor takes five adjacent `double`s (`BezierBow.java:36`). The indent and the rise can be
transposed, and so can the baseline Y and an X.

Ruled out: the record stays, as `BezierBow(Baseline, double indentSs, double riseSs)`. A call site can still
transpose the indent and the rise. No caller builds a bow with an indent that the slur law does not give.

### C6. The line avoidance takes the natural bow

- `lineAvoidedHeightSs(BezierBow natural, Direction side)` reads the baseline Y and the natural height from
  the bow.

Today its two `double`s can be swapped past the `int` between them (`TieLayout`, the signature of
`lineAvoidedHeightSs`). With only C2 they become two `double`s around an enum. This item needs no part of C5:
the bow exists already.

### C7. The half stroke is a constant, not a parameter

- New private constant `OUTLINE_HALF_WIDTH_SS = OUTLINE_THICKNESS_SS / 2`.
- `outerEdgeDistSs(double heightSs)` and `heightForOuterEdgeDistSs(double outerEdgeDistSs)`.

All three calls pass the same local, `halfStrokeSs = OUTLINE_THICKNESS_SS / 2` (`TieLayout.java:275`).

### C8. The cubic evaluation takes one axis, not five `double`s

- New private record in `BezierBow`, `CubicAxis(double start, double startControl, double endControl,
  double end)`, with `at(double t)`. It replaces `cubicAt` (`BezierBow.java:68`), which takes five adjacent
  `double`s.

`xAtSs` and `yAtSs` keep their signatures.

### C9. The path of the lens has no magic number

`new GeneralPath(Path2D.WIND_NON_ZERO, 4)` in `BezierBow.lensSs` becomes
`new GeneralPath(Path2D.WIND_NON_ZERO)`. The 4 is only an initial capacity.

### C10. What stays

- `Line.TiePlacement.openEdge` stays `@Nullable`. Null is the true answer "both notes are here".
- `TieRenderer.endpointColor` stays `@Nullable`. A note in the default color has no color to give.
- `Tie.between`, `startingOn`, `endingOn` and `beamHoldingBoth` stay `@Nullable`. Each is a lookup that can
  miss.
- `LineCrossingLimits.forTies` keeps its `@Nullable` cautionary placement. A line can draw none. The record
  keeps its two `double`s: its one production builder is its own `of` (search of `new LineCrossingLimits(`).
- `seatRowHasDot` keeps its early return for `Dots.NONE`. Without it an undotted note on a line passes the
  test.
- The two tests in `lineAvoidedHeightSs`, past the staff and a flattened height of zero or less, stay. Each
  selects a shape.
- `seedTieArcIntoExtents` keeps `arcSide.isDown()`. Only the lower side moves the bottom of the content.
- `seatSs`, the `Attachment` enum and `outwardThicknessSs` stay on `TieLayout`. Each is a rule of the tie.
- `controlHullSs` stays on `BezierBow`. The sampling stays in `NoteAttachedStacker`, which owns the
  reservation.

### C11. The limit of a sideways offset covers a tied note

**Decision:** as written below, with the four changes of the advisor in it.

Q1 makes this structure necessary. `layout.HorizontalNudges` limits the offset of a tied note as it limits the
offset of a beam member, and the load stores and reports the limited offset.

- **Whole tie.** The two notes of each tie of the line stand at least
  `HorizontalSpacingCalculator.calculateMinimumColumnSpacingSs` apart. That leaves the tie 0.6 staff space or
  more.
- **Chains.** A column has at most one linked column on each side: a beam member is linked to the next member, and
  a tied note to the note that its tie ends on. No pair is both, because the app never beams the two notes of a
  tie together, and no grace note is a beam member or carries a tie. `keepMembersApart` runs once for each chain,
  so that a note that ends one beam and is tied to the first note of the next keeps both gaps.
- **Half of a broken tie.** `TieLayout.MIN_HALF_WIDTH_SS` (0.5) is the least width that an offset leaves a half. It
  is less than the 0.55 that spacing leaves. `TieLayout` answers the farthest X of the note, from the same
  attachment that `of` uses. The bound applies before the chains run, and never moves a note past the X that
  spacing solved for it. The limits come from the columns before the offsets are applied. They can differ from
  the later ones on a line that overflows. The `@Nullable` return of `TieLayout.of` covers that line.
- **The cause of a limit** is the link on the side that the offset points to. It is the closed enum
  `NoteOffsetLimits.Cause`, `BEAM` or `TIE`, on `LimitedOffset`. `RecordedChange.noteMovedBack` gives each cause its
  reason.
- **Names.** `dom.BeamOffsetLimits` is `dom.NoteOffsetLimits`, and `layout.OpeningBeamOffsetLimits` is
  `layout.OpeningNoteOffsetLimits`.
- **A new reason** `TIED_NOTE_NO_ROOM`: "The file moved a tied note to where its tie has no room, so it was moved
  back to the smallest gap."

Ruled out: a second limiter for ties beside `HorizontalNudges`. The register
(*Carry-forward findings*, 18j) keeps `HorizontalNudges.of` as the one computation that the layout and the load
read, and two limiters give two places for one note that is both beamed and tied. Also ruled out: `ColumnGap` as
the pair of two linked columns, because it is two neighboring columns with their lyric places.

## Questions for the user

### Q1. What must the app show when the two ends of a tie have no room between them?

**Decision:** the app moves the note back, as it does for a beamed note, and the Messages panel reports it. The
user said that the UI should prevent the case, and that only a file edited by hand can cause it. C11 states the
structure. On a line that a file makes too full, where the note stands past the end of the staff with no
sideways offset, no tie is drawn: `TieLayout.of` returns `@Nullable` for a width of zero or less, and
`calculateTies` adds only a tie that it gets.

This happens in two cases. A file holds a note that was moved sideways onto or past the note it is tied to.
Or a line holds more than the staff can show (the staff is red), and its last note, tied to the next line,
stands past the end of the staff.

Today the app draws a small, reversed curve there, which can be on the wrong side of the notes, and a click
can select it. The space above and below the staff does not make room for it. This is read from the code, and
was not run.

Three similar marks do three different things. A glissando that is too short is not drawn
(`SlideLayout.java:129`). A hairpin is widened to a least length (`HairpinEndpoints.java:91-103`). A beamed
note that a file moves too far is moved back, and the Messages panel reports it (`HorizontalNudges.java:33-41`,
`SongLoad.java:228-234`). No decision exists for a tie: *Settled promises → Ties*
has no line, and `git log -S'spanWidthSs <= 0'` answers only commits that wrote or moved the guard.

- **No curve.** The user sees no tie on that line. The tie stays in the song, plays and is saved. There is
  nothing to click there. Structure: `TieLayout.of` returns `@Nullable` for a width of zero or less, and
  `calculateTies` adds only a tie that it gets.
  - Pro: no false shape.
  - Con: nothing shows that the two notes are tied.
- **A short curve.** The user sees a tie of a fixed least length, centered between the two ends, over the
  noteheads. Past the end of the staff it is clipped with the rest of the line. Structure: `TieLayout.of`
  widens the ends to the least length, a constant of `TieLayout`.
  - Pro: the tie stays visible and can be clicked.
  - Con: it is drawn over the heads of the notes.
