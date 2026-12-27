# Findings — Step 3: Unrepresentable states and placement — `LayoutEngine`

**Guards retired, `@Nullable` among them: 0.** **Types introduced to carry an invariant that the code
checks at runtime: 0.** Item 2 makes a type carry an invariant that nothing checks, and item 8
retires a precondition that nothing checks.

## Confirmations

**Decision:** confirmed as written, except the entries that carry their own line.

### 1. `BeamLayout` and `BeamLine` move to `layout/BeamLayout.java`

`LayoutResult.BeamLayout` (`LayoutResult.java:428-467`) becomes the top-level `BeamLayout`, and
`LayoutResult.BeamLine` (`:476-481`) is nested in it. It is the owner of both makings of a beam's
layout, with their constants and trace log, as `TieLayout` and `SlideLayout` own theirs in their own
files. `StemLayout` stays in `LayoutResult`.

Ruled out: *`BeamLayout` stays nested in `LayoutResult`.* Java gives the enclosing class access to the
private constructor of a nested class, so the invariant of item 2 would be only a convention in
`LayoutResult` and its `Builder`.

### 2. `BeamLayout` is a final class with a private constructor

*Each member's stem ends on the line of its beam* (`LayoutResult.java:470-471`) is true only of what
`LayoutEngine.beamLayoutOn` builds. `BeamLayout` is a record, so any caller can construct one whose
`stems` do not lie on `line`, and `Builder.putBeamLayout` (`:548`) accepts it. `stems` is also the
caller's `HashMap` (`LayoutEngine.java:290`, `:322`), which `stems()` hands out writable from an
immutable result.

Structure: a final class with a private constructor, the accessors `line()`, `direction()`,
`thickeningSs()` and `stems()`, and `stems` copied with `Map.copyOf`. Its only makers are the two
factories of items 3 and 4. `ide_find_references` on the record finds one construction outside
`LayoutEngine`, `BeamLayoutTest.java:173`.

Ruled out: *it stays a record.* The canonical constructor of a record cannot be less accessible than
the record.

### 3. The scored making is `BeamLayout.scored(Beam beam, LineColumns lineColumns)`

The body of the loop of `calculateBeams` (`LayoutEngine.java:222-277`), with its trace logs, moves to
this package-private factory. It and the factory of item 4 share `beamLayoutOn` (`:285-323`), which
becomes a private static method of `BeamLayout`. The thickening of a slope (`:271-274`) becomes a
private static method there, which only `scored` calls, with `BEAM_DEPTH_SS`,
`MIN_BEAM_THICKENING_FACTOR` and `MAX_BEAM_THICKENING_FACTOR`. `calculateBeams` keeps the loop:
`builder.putBeamLayout(beam, BeamLayout.scored(beam, lineColumns))`.

Ruled out: *a factory that takes a `BeamLine` and a thickening, callable from the engine.* A caller
could then give a line that no scoring and no committed layout made, or the thickening of another
slope.

### 4. The moved making is `BeamLayout.moved(Beam beam, LayoutResult committed, LineColumns displaced)`

The body of the loop of `moveBeams` (`LayoutEngine.java:136-148`) moves to this package-private
factory, with the Javadoc of `moveBeams` (`:132`). It reads `committed.requireBeamLayout(beam)`
itself. `moveBeams` keeps the loop.

Ruled out:

- *`committedLayout.movedTo(Beam, LineColumns committed, LineColumns displaced)`.* The two
  `LineColumns` can be transposed, which takes the slope from the wrong span.
- *`committedLayout.movedTo(Beam, LayoutResult committed, LineColumns displaced)`.* The receiver and
  `committed.requireBeamLayout(beam)` are two sources of the same layout, which can differ.

### 5. `BeamLine.outerEdgeOf(BeamScoring.SolvedBeam, Direction)` converts a solved beam

A package-private static factory on `BeamLine` holds the flip of the axis and the half beam thickness
(`LayoutEngine.java:263-266`, `:275`). `BeamLine` owns the convention that the result obeys: the
outer edge, Y down.

Ruled out: *a method on `SolvedBeam`.* It puts the drawn beam thickness and the flip into
`BeamScoring.java`, whose numbers are LilyPond's, Y up and at the center of the beam.

### 6. A `BeamLine` is carried to another span through a type for its two end heights

`moveBeams` reads the Y of the committed line at the two ends of the committed footprint, and makes a
line through those two Y over the displaced footprint (`LayoutEngine.java:141-146`).

Structure, both on `BeamLine`: `EndHeights endHeights(Footprint span)`, and
`static BeamLine through(Footprint span, EndHeights heights)`, with
`record EndHeights(double leftYSs, double rightYSs)`. `BeamLayout.moved` is the caller of both.

Ruled out: *`movedTo(Footprint from, Footprint to)` or
`through(Footprint, double leftYSs, double rightYSs)`.* Each has two adjacent parameters of one type,
which a call can transpose (`.claude/rules/java.md`, *Signature Rules for Contracts*).

### 7. `SlideLayout.of(LineColumns columns, int noteIndex)`

The `IntToDoubleFunction` of `SlideLayout.of` stands for the columns that its one caller holds
(`LayoutEngine.java:362-363`; `ide_find_references` on `SlideLayout#of`: one use). The method takes
the `LineColumns`, and reads the line and each X from it.

Ruled out: *the line and the function stay.* A caller can pass a function that is not the X of that
line's elements, such as one over another line's columns or over `getSpacedXSs`, and the slide is
drawn away from its notes.

### 8. `HorizontalPlacement` holds the entering mark, and `displaced` takes none

**Decision:** `HorizontalPlacement` gets the component `LyricLayoutBuilder.EnteringMark
enteringLyricMark`, the mark that the line was placed with. `of` stores its parameter, and
`displacedBy` carries it over. `LayoutEngine.buildLyricLayout(HorizontalPlacement placement,
LyricMeasurement lyricMeasurement)` reads `placement.enteringLyricMark()`;
`layOutMarks(HorizontalPlacement, LyricMeasurement,
Function<LayoutResult.Builder, LayoutResult.LineHeights>)` and
`LayoutEngine.displaced(LayoutResult committed, ColumnDisplacement displacement)` take no mark.
`horizontalNudges` calls `buildLyricLayout(placed.placement(), lyricMeasurement)`.
`LyricLayoutBuilder.Result` is not changed, and `LayoutResult` gets no `enteringLyricMark()`
accessor, because it owns the mark through its `placement`.

The mark is an input of the placement (`HorizontalPlacement.java:68-79`, where the nudges limit a
melisma by it), and `LayoutEngine` passes the same mark a second time to the lyric layout
(`LayoutEngine.java:91-92`, `:170-172`, `:200`). The `@param enteringLyricMark` precondition of
`displaced` (`LayoutEngine.java:100`) is deleted, and its callers, `LineComponent.java:869` and
`DisplacedLayoutTest.java:331`, lose the argument. `HorizontalPlacement` is package-private, and only
its own `of` and `displacedBy` construct it (`HorizontalPlacement.java:84`, `:96`).

Ruled out:

- *`LayoutResult.builder` takes the mark as well.* The builder's mark and the mark given to
  `buildLyricLayout` would be two copies that can differ.
- *`LyricLayoutBuilder.Result` holds the mark.* The placement and the lyric layout would still take
  the mark as two arguments in `LayoutEngine`, which agree only by convention.

### 9. What stays: the two `@Nullable` results that `LayoutEngine` reads

`TieLayout.of` answers null when the two ends of a tie have no room between them, and
`SlideLayout.of` when the note has no slide or its glissando cannot be drawn. Both are honestly
partial, and the null checks in `calculateTies` and `calculateSlides` stay.

### 10. What stays: the throw of `requireBeamLayout`

`LayoutResult.requireBeamLayout` (`LayoutResult.java:139-147`) throws when the map has no entry. It
is the narrowing of a map lookup, which `guides/conventions/null-handling.md` requires to fail.

### 11. What stays: the filters of `calculateUnbeamedStems` and `calculateSlides`

`calculateUnbeamedStems` keeps its three conditions (`LayoutEngine.java:328-330`): a column that is
not a note or has no stem must not reach `StemLayout.unbeamed`, and a beamed note gets its stem from
its beam. `calculateSlides` keeps `instanceof NoteElement` (`:358`), because
`Builder.putSlideLayout` takes a `NoteElement`.

Ruled out: *a `StemmedNoteElement` subtype.* Which types have a stem would be stated by the element
type and again by the class that its factory builds, and every `isNoteWithStem()` check would stay,
as an `instanceof`.

### 12. What stays: no type for the preconditions of `layout` and `displaced`

`layout` needs a line that is in its song (`LayoutEngine.java:67-69`), and `displaced` needs a
`committed` result whose line still holds the elements that it laid out (`:99`). Both stay clauses.

Ruled out: *a type that carries either.* `Line` is mutable, and a line can leave its song or lose an
element after such a value is made, so the type would state what is no longer true.
