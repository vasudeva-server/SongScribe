# Findings — Step 3, unrepresentable states and placement — pass 18l, Skyline

**Guards retired: 5** (C1, C2, C5, C6, C7), none of them a `@Nullable`. **Types introduced to carry an invariant
that the code now states or checks at run time: 2** (C3).

There are no decisions and no questions for the user.

## Confirmations

**Decision:** confirmed as written, except the entries that carry their own line.

### C1. `clearance` takes the Y it folds into, and `Support` is deleted

**Decision:** as written below, with `PlacedProfile(double xSs, InnerProfile profile)`, and with one method of
`Outline` (for example `placedInner()`) that returns `new PlacedProfile(footprint().xSs(), inner())`.
`StackingLayer.clampedInnerEdgeYSs` and `StackingLayer.stackAtCenter` both call it, so that neither writes the
expression.

`StaffExtents.Support(boolean present, double ySs)` (`StaffExtents.java:98`) can hold an absent support with a Y.
All three readers test `present()` and then take the more outward of `ySs()` and a Y they already have:
`StackingLayer.clampedInnerEdgeYSs` (`:157,161`), `StackingLayer.stackAtCenter` (`:246-256`) and
`NoteAttachedStacker.stackSingleTrill` (`:530-534`).

Structure: `double clearance(Direction direction, PlacedProfile element, SupportPadding padding, double limitYSs)`
returns the more outward of `limitYSs` and the padded demand of every reservation under the profile.
`PlacedProfile` is a record nested in `StaffExtents`, `PlacedProfile(double xSs, InnerProfile profile)` (`Profile`
if C3 is refused), because five parameters are past the limit of `.claude/rules/java.md`. `Support`, `NO_SUPPORT`
and the three `present()` tests go. The callers pass `staffInnerYSs`, the uncollided edge of the dot, and the
running edge of the trill. The entry *Support* of `guides/concepts/vertical-stacking.md` no longer names
`StaffExtents.Support`.

Ruled out: an `OptionalDouble` result, because each of the three callers then writes the same fold, with its
choice of `min` or `max` by side.

### C2. `yGet` takes the Y it folds into, and has no value for "nothing reserved"

**Decision:** the signature and the callers as written below. `yGet` stays as the named query for a footprint,
and its body is one call:
`clearance(direction, new PlacedProfile(footprint.xSs(), InnerProfile.flat(footprint.widthSs())), <zero padding>,
limitYSs)`, where `<zero padding>` is a named `SupportPadding` constant of zeros, private in `StaffExtents`. The
loop of `yGet` and `hasOverlap` are deleted. Once C1 and C3 are built, that loop (`StaffExtents.java:153-169`) is
the loop of `clearance` (`:197-229`) for a flat profile with zero padding.

`yGet` returns `0.0` when nothing overlaps (`StaffExtents.java:150`), which is also the middle staff line.

Structure: `yGet(Direction direction, Footprint footprint, double limitYSs)` returns the more outward of
`limitYSs` and every overlapping reservation; `hasOverlap` goes. `StackingLayer.anchoredInnerEdgeYSs` (`:97-98`)
passes its anchor Y, `StackingLayer.reserveAbove` (`:191-193`) passes `anchorSs`, and
`VerticalStackingCalculator.java:114` passes `0.0`. `StackingLayer.expandedExtentYSs` forwards the limit. No
result of the app changes: an anchor Y is on its own side of the middle line, and `contentAboveStaffSs`
(`VerticalStackingCalculator.java:122`) floors at zero.

Ruled out: an `OptionalDouble` result, for the reason of C1.

### C3. `Profile` becomes two types, `InnerProfile` and `OuterProfile`

**Decision:** as written below, and both `Segment` and the accessor of the segment list are package-private.
After C4 nothing outside `songscribe.layout` reads a segment, and a public `Segment` is a raw value with no sense
attached.

One type holds both edges (`StaffExtents.java:45`), with offsets of opposite senses: outward for an inner edge
(`ShapeProfile.java:50`), inward for an outer edge (`ShapeProfile.java:58`). `Outline(footprint, inner, outer)`
(`Outline.java:34`) with the two transposed compiles, and so does an inner edge passed to `ySetProfile`.
`Segment.chordAt` states in prose that its segment must belong to an outer edge (`StaffExtents.java:67-69`).

Structure: two final classes nested in `StaffExtents`, each holding a `List<Segment>`, each with a
package-private constructor and a public `flat(widthSs)`. `Segment` is nested in `StaffExtents`, and one factory
on it makes the flat segment for both. `ShapeProfile.innerEdge` returns `InnerProfile` and
`ShapeProfile.outerEdge` returns `OuterProfile`. `clearance` takes the inner type and `ySetProfile` the outer.
`Outline` is `(Footprint footprint, InnerProfile inner, OuterProfile outer)`, and `Outline.flat` makes one of
each. The package-private constructor leaves `ShapeProfile` and `flat` as the only sources, so the order of the
segments holds with no check.

Ruled out: one type, with the sense in the Javadoc, because the transpositions above compile. Ruled out: two
records, because a record's public constructor lets any caller of the package's API build an unordered or
empty edge.

### C4. The conversion to chords moves to `OuterProfile`

`Segment.chordAt(Direction, double originXSs, double edgeYSs)` (`StaffExtents.java:74`) is valid only for the
segments of an outer edge, and has two adjacent `double` parameters.

Structure: a package-private method of `OuterProfile` (C3) that returns the chords of the edge on the line, with
the parameters in the order `(double originXSs, Direction direction, double edgeYSs)`, so that no two of one type
are adjacent. `ySetProfile` reserves each chord. `OuterProfile` owns it because it alone knows that the offsets
grow toward the staff. If C3 is refused, the method stays on `Segment` and only the order changes.

Ruled out: a record for the two coordinates, because each call site wraps two bare `double`s in place, so a
transposed argument still compiles.

### C5. The empty-list check of `Profile` is deleted

`StaffExtents.java:48-50`. The only constructions are `Profile.flat`, with one segment, and
`ShapeProfile.buildProfile` (`ShapeProfile.java:140`), with one segment or more for any shape that has a
non-vertical edge (C6).

### C6. The "no non-vertical edge" check of `ShapeProfile` is deleted

`ShapeProfile.java:78-80`. The shapes are four constants: `AccentShape.accent()` and the Bravura glyphs for the
trill and the two staccato dots (`NoteAttachedStacker.java:102-139`; `ide_find_references` on `ShapeProfile`
answers no other caller). Each has non-vertical edges.

Ruled out: keeping it as the one check of a non-empty edge, because no caller can produce the shape that it
rejects.

### C7. The `default` branch of `flattenToEdges` is deleted

`ShapeProfile.java:223-224`. `Shape.getPathIterator(transform, flatness)` yields only `SEG_MOVETO`, `SEG_LINETO`
and `SEG_CLOSE`, as the JDK documents.

### C8. What stays: the `@Nullable` of `governingEdge`, and gaps in an edge

**Decision:** both stay. The comment at `ShapeProfile.java:96` says that a glyph outline is not disjoint across
X, which contradicts this reason for the branch once C6 is built. Correct or delete it in the edit that builds C6.

`ShapeProfile.java:163`. `boundary` takes any `Shape`, and an outline whose parts do not overlap in X has an
interval that no edge spans, so the lookup can miss and `ShapeProfile.java:97-99` skips the interval. Such a gap
is valid in an edge: `clearance` stops early on the order of the segments alone (`StaffExtents.java:212`), and a
gap makes no contact. No type forbids it.

### C9. `ShapeProfile` takes a `Direction`, not a boolean

`innerEdge` and `outerEdge` take `boolean above`; `boundary`, `buildProfile`, `offsetSs` and `governingEdge`
take `boolean lower` (`ShapeProfile.java:53,68,72,120,156,164`).

Structure: the two public methods take the `Direction` side of the staff. The private methods take one
`Direction`, the way the boundary faces: `side.opposite()` for an inner edge and `side` for an outer edge.

### C10. What stays: `ShapeProfile` is the class that derives an edge from a `Shape`

`ShapeProfile.java:37-257`. The derivation is one algorithm with its own private `Run` and `Edge` types, and it
reaches the constructors of C3 from the same package.

Ruled out: factories on `InnerProfile` and `OuterProfile` that hold the derivation, because one algorithm serves
both types and would then sit on one of them or on `StaffExtents`, which reads no `Shape`.

### C11. The directional sums use `Direction.ySign()`

`above ? y + offset : y - offset`, or its reverse, is written in `Segment.chordAt` (`StaffExtents.java:77-78`),
`Contact` (`:247-249,283`), `clearance` (`:237`), `StackingLayer.anchoredInnerEdgeYSs` (`:101`),
`clampedInnerEdgeYSs` (`:156,160`) and `stackAtCenter` (`:244,250,252,258`).

Structure: each writes `y + direction.ySign() * distance`, with the sign reversed for a step toward the staff,
and the `above` branches that then hold the same code merge. No new method: "the more outward of two Ys" is left
only in `StaffExtents` once C1 and C2 are built, where `outermost(Direction)` is its one form.

Ruled out: a `Direction.outward(ySs, distanceSs)` method, because it has two adjacent `double` parameters and
its body is the one product that `ySign()` already gives.

### C12. A staff position is a `StaffPosition`, not an `int`

`StaffAnchor.staffPosition` is an `int` (`StaffAnchor.java:29`), unwrapped at `StructuralStacker.java:242` and
`SystemStacker.java:154`.

Structure: `StaffAnchor` holds a `StaffPosition`. So do the parameters that receive the same value:
`StackingLayer.reserveAbove` and `stackStaccato`, and `StackingUtils.anchorCeilingSs`, `anchorFloorSs`,
`staccatoAnchorCeilingSs`, `staccatoAnchorFloorSs` and each method that they pass it to.
`TOP_STAFF_LINE_POSITION` and `BOTTOM_STAFF_LINE_POSITION` are `StaffPosition`s.

### C13. Defect: a sloped reservation that crosses an end of the line changes its slope

`ySetSloped` (`StaffExtents.java:115-118`) clamps both X values to the line and keeps both Y values. A chord
from `(-1, 0)` to `(1, 2)` is stored from `(0, 0)` to `(1, 2)`, although its Y at `x = 0` is `1`. A tie arc or a
sloped outline that overhangs an end of the line reserves the wrong heights.

Fix: the stored ends are `(clampedStart, chord.valueAt(clampedStart))` and
`(clampedEnd, chord.valueAt(clampedEnd))`. A chord wholly off the line then holds the Y of its nearer end.

### C14. What stays: no constructor check on `Chord` or `LinearRun`

**Decision:** no constructor check. `LinearRun.slopeSs` (`LinearRun.java:32`) tests `spanSs == 0.0` in place of
`spanSs <= 0.0`: a span of zero is the one special case that a caller reaches, and the `<` half is a default for
a span that no caller can make.

`LinearRun.slopeSs` returns `0.0` for a span `<= 0` (`LinearRun.java:32`). A span of zero is reached: `ySet` and
`ySetSloped` clamp a chord that lies off the line to one point. A negative span is not: each `new Chord` takes
ordered ends (`StaffExtents.java:80,111,116`, `TupletGeometry.java:195`, `StructuralStacker.java:133` from a
footprint, and `NoteAttachedStacker.java:328` from successive points of a tie arc, left to right). The clamp
keeps the order.

Ruled out: a check that `xStartSs <= xEndSs`, because no caller can fail it.

### C15. What stays: the adjacent `double`s of `AlignedSide` and `SupportPadding`

`AlignedSide.java:33-34`, `SupportPadding.java:27`. `AlignedSide` has four construction sites, each with named
constants. `StackingLayer.stackAtCenter` reads no `staffPaddingSs` of the side it takes, and its `@param` says
so (`StackingLayer.java:217`).

Ruled out: a role type for each padding, because each construction site wraps a bare `double` in place, so a
transposed argument still compiles.

### C16. What stays: `InnerEdge(Direction, double ySs, double marginSs)`

`InnerEdge.java:29`. Each of its construction sites passes a computed Y and a named margin
(`StackingLayer.java:88,137`, `StructuralStacker.java:234,256,280`, `NoteAttachedStacker.java:542`). The reason
of C15 rules out a role type.

### C17. What stays: `Outline` does not check that its edges are as wide as its footprint

`Outline.java:34`. `clearance` and `ySetProfile` read only the segments of an edge and the X of its left end, so
no result depends on the two widths being equal. `StaffExtents` also takes `lineWidthSs` as a bare `double`
(`StaffExtents.java:106`), because the note preview passes a width that is no song's line width
(`NoteAttachedStacker.java:226`).

### C18. The bare `1.0` of the preview's line width gets a name

`NoteAttachedStacker.java:226`: `xSs + noteheadWidthSs + 1.0`.

Structure: a named constant for the room that the preview's extents keep to the right of the notehead.
