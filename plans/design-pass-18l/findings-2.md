# Findings — Step 2, class design — pass 18l, Skyline

This document covers step 2 only. Items D1, C1 and C3 create or dissolve a type, so step 3 runs on its own.

## Decisions

### D1. One type or two for a straight run: absolute on the line, and relative to an element

**Decision:** two types that share by composition, with no interface (structure B′).

- A new top-level, package-private record in `songscribe.layout`, `LinearRun(double xStart, double xEnd,
  double startValue, double endValue)`: a linear run of any value over an X interval. The four ends are its only
  components. It has `slope()` (the body that `Chord.slopeSs()` has now), `isFlat()` and `valueAt(double x)` (the
  body of the current `LinearRun.valueAt`, with the slope derived). The builder chooses the exact component and
  method names.
- `Chord(double xStartSs, double xEndSs, double yStartSs, double yEndSs)` stays public, and is absolute on the
  line only; its Javadoc loses "or of a profile's edge". `slopeSs()`, `isFlat()` and `valueAt(double xSs)` each
  delegate to a private `LinearRun` built from its four components. It gets no new public accessor.
- `StaffExtents.Profile.Segment` stays nested in `Profile`, as `record Segment(double xStartSs, double xEndSs,
  double yOffsetStartSs, double yOffsetEndSs)`, the relative type, and implements nothing. `isFlat()` and
  `offsetSs(double localXSs)` delegate to a private `LinearRun` in the same way. It builds no `Chord` of offsets.
- `Segment` gains `Chord chordAt(Direction direction, double originXSs, double edgeYSs)`: X is the origin plus
  the segment's X, and Y is the edge Y moved toward the staff by the offset. It does not clamp. `ySetProfile`
  becomes, for each segment, `ySetSloped(direction, segment.chordAt(direction, xSs, edgeYSs))`, and
  `ySetSloped` clamps X to the line. The conversion is correct only for offsets that grow inward (the outer
  edge); the two senses of `Profile` are a step 3 finding in the record, and step 3 may rename or move it.
- The sealed interface `StaffExtents.LinearRun` is deleted. `Contact` is `Contact(Chord building,
  Profile.Segment segment, …)`.

`Chord` (`layout/Chord.java:27`) is a straight run of Y over `[xStartSs, xEndSs]`.
`StaffExtents.Profile.Segment` (`StaffExtents.java:102`) holds the same four numbers, as offsets: X from the
element's left edge, Y from its bounding edge. `StaffExtents.LinearRun` (`StaffExtents.java:61`) is a private
sealed interface that exists so that `Segment` and `Building` share one interpolation, `valueAt`.
`Segment` builds a `Chord` to get its slope (`StaffExtents.java:108`), and `ySetProfile`
(`StaffExtents.java:183-198`) turns each `Segment` into a `Chord` by adding the element's X and edge Y.
`Chord`'s own Javadoc names both roles: "one chord of a sloped reservation, or of a profile's edge".

C1 and C2 hold in both structures: `Building` dissolves into `Chord`, and no record has a slope component.

**Structure A — one type.** `Chord` gains `isFlat()` and `valueAt(double xSs)`, with the body that
`LinearRun.valueAt` has now. `Profile.Segment` and `LinearRun` are deleted. `Profile` is
`record Profile(List<Chord> segments)`. `Contact` is `Contact(Chord building, Chord segment, …)`.
`ShapeProfile.buildProfile` (`ShapeProfile.java:138`) and `Profile.flat` (`StaffExtents.java:132`) construct
`Chord`.

- Pro: one type holds the interpolation, the flatness test and the slope, and no interface exists to share
  them.
- Con: a run of offsets and a run that is absolute on the line have one type. `ySetSloped(direction, chord)`
  (`StaffExtents.java:173`) then compiles with a chord taken from `profile.segments()`, and reserves an offset as
  a position on the line. `new Contact(segment, building, …)` compiles with the two transposed. This is the con
  for which `CollisionRegion` holds no `Footprint` (the record, *Findings claimed*, first entry).

**Structure B — two types.** `Chord` is absolute only, and its Javadoc loses "or of a profile's edge".
`Profile.Segment` stays the relative type: `record Segment(double xStartSs, double xEndSs,
double yOffsetStartSs, double yOffsetEndSs)`. `LinearRun` stays, as the one holder of `valueAt`, `isFlat()` and
`slopeSs()`, and becomes a package-private sealed interface of `songscribe.layout` that permits `Chord` and
`StaffExtents.Profile.Segment`. `Segment` gains the conversion that `ySetProfile` does inline:
`Chord chordAt(Direction direction, double originXSs, double edgeYSs)`.

- Pro: an offset cannot be passed where a position on the line is taken, and the one conversion between them has
  a name.
- Con: `LinearRun` computes from accessors, and an interface method is public. `Chord` is a public record, so it
  gets `startValueSs()` and `endValueSs()` as public members that return what `yStartSs()` and `yEndSs()`
  return. `TupletGeometry.BracketExtent.clearanceChord` (`TupletGeometry.java:191`) returns a `Chord` to callers
  outside the skyline, which then see both pairs.

B's con comes from sharing by interface, not from having two types, so B′ does not have it.

## Confirmations

**Decision:** confirmed as written, except the entries that carry their own line.

### C1. `StaffExtents.Building` dissolves into `Chord`

**Decision:** `Building` dissolves into `Chord`. `aboveBuildings` and `belowBuildings` are `List<Chord>`,
`addBuilding` adds the chord it gets, and `heightSs` goes: its readers call `Chord.valueAt`. `Chord` gains
`isFlat()` and `valueAt(double xSs)` by delegation to `LinearRun`, as D1 states. `yGet`, `clearance` and
`Contact` read `Chord`.

`Building` (`StaffExtents.java:37-58`) is built in one place, `addBuilding` (`StaffExtents.java:200-201`), by
`Building(Chord chord)` (`StaffExtents.java:42`), which copies the four components of the chord and stores
`chord.slopeSs()`. `Building.heightSs(xSs)` returns `valueAt(xSs)` and nothing else.

The other structure keeps `Building` as the stored form. It is ruled out because two types then hold the same
four numbers and `StaffExtents` converts one to the other on every write, for a slope that C2 derives.

### C2. No record of the system has a slope component; `slopeSs()` derives it

`Segment`'s canonical constructor takes `slopeSs` and overwrites it (`StaffExtents.java:104-109`), and its
four-argument constructor passes `0.0` for it (`StaffExtents.java:111-115`). `new Segment(0, 1, 0, 1, 5.0)`
compiles, and its slope is 1. `Building` stores the slope as a component too (`StaffExtents.java:38`).

Structure: each run type has the four end values as its only components, and `slopeSs()` computes as
`Chord.slopeSs()` does (`Chord.java:29-37`).

A stored slope is ruled out because a record component is always a constructor argument: either a caller can
supply a slope that contradicts the ends, or the constructor discards what it was given, as it does now.

### C3. `StaffExtents.Profiles` dissolves into `Outline`

Query: `ide_find_references` on `songscribe.layout.StaffExtents.Profiles`. Outside its own declaration it
answered `Outline.java:32,35` and `NoteAttachedStacker.java:392,425`. Each of the two sites in
`NoteAttachedStacker` constructs it inside `new Outline(footprint, new StaffExtents.Profiles(…))`. No method of
`StaffExtents` takes or returns it. Every read is `outline.profiles().inner()` or `outline.profiles().outer()`
(`StackingLayer.java`, in `reserveAtAnchor`, `clampedInnerEdgeYSs`, `placeAtInnerEdge` and `stackAtCenter`).

Structure: `record Outline(Footprint footprint, StaffExtents.Profile inner, StaffExtents.Profile outer)`.
`Outline.flat(footprint)` builds one `Profile.flat(footprint.widthSs())` and passes it as both.
`Profiles.flat` goes with the type. The sentence of the `Profiles` Javadoc that says the two edges are
independent moves to `Outline`.

Keeping `Profiles` is ruled out because it is a type of `layout` that no member of `layout` reads, and every
site wraps it and unwraps it in one expression. It does not prevent a transposed inner and outer edge either: it
has the same two adjacent components of one type that `Outline` gets.

### C4. `ShapeProfile.outerEdge(Shape, boolean)` is dead, and is deleted

Query: `ide_find_references` on `songscribe.layout.ShapeProfile#outerEdge(java.awt.Shape, boolean)`. It
answered no usage. Both callers of `outerEdge` (`NoteAttachedStacker.java:134,138`) use the overload that takes
`flatnessSs`.

### C5. The unused import in `InnerEdge` is deleted

`layout/stacking/InnerEdge.java:24` imports `LayoutResult`. The record declaration names only `Direction` and
`double`, and its Javadoc links nothing.

### C6. What stays: `AlignedSide` holds its three paddings flat, and `SupportPadding` stays the parameter of `clearance`

`AlignedSide` (`AlignedSide.java:33-39`) holds `paddingSs` and `horizonPaddingSs`, and `supportPadding()` builds
a `SupportPadding` from them for the two calls of `clearance` in `StackingLayer` (`:147`, `:235`). A third call
builds a `SupportPadding` with no `AlignedSide` (`NoteAttachedStacker.java:527`), so `SupportPadding` is not a
part of `AlignedSide` only.

The other structure is `AlignedSide(Direction, SupportPadding, double staffPaddingSs)`. Neither has a real
downside, and the flat form fits the code around it: `paddingSs` is read on its own as the margin of an
`InnerEdge` (`StackingLayer.java:138`, `StructuralStacker.java:258`) and of a placement
(`StackingLayer.stackAtCenter`), and the record's Javadoc names the inputs of LilyPond's `aligned_side`, which
are these four.

### C7. What stays: `StaffAnchor`, `InnerEdge` and `AlignedSide` are three types

Each holds a `Direction` and a margin. `StaffAnchor` is a request by staff position, `AlignedSide` is a request
by paddings, and `InnerEdge` is the resolved Y. `StackingLayer.anchoredInnerEdge` (`StackingLayer.java:87-90`)
makes an `InnerEdge` from a `StaffAnchor`, and `placeAndReserveClamped` (`StackingLayer.java:135-141`) makes one
from an `AlignedSide`. `InnerEdge` is also built with a Y that neither request gave: the shared line of a
dynamics group (`StructuralStacker.java:279-282`) and a trill's span (`NoteAttachedStacker.java:542`).

A shared type for the direction and the margin is ruled out because the margin is not one value: it is
`anchor.marginSs()` in one conversion and `side.paddingSs()` in the other.

### C8. What stays: `Profile` and `Support` are nested in `StaffExtents`

**Decision:** both stay nested in `StaffExtents`; `Segment` stays nested in `Profile`.

`Profile` is the parameter type of `ySetProfile` (`StaffExtents.java:183`) and of `clearance`
(`StaffExtents.java:256-257`), and `Support` is the result of `clearance`. Every `Profile` that is built is
passed to one of those two methods, and a top-level type changes only the qualified name. Neither placement has
a real downside, and nesting is what the code around it has.

### C9. What stays: no type for one side of the staff

`StaffExtents` holds `aboveBuildings` and `belowBuildings` (`StaffExtents.java:160-161`) and selects by
`Direction` in `buildingsOn` and `addBuilding`. A type for one side would hold its `Direction` and make the same
choices of `min` or `max` and of sign from it. `copyTopFrom` (`StaffExtents.java:366`), the one member that
treats a side as a unit, has three callers (`VerticalStackingCalculator.java:64,70,107`) and all copy the side
above.

### C10. What stays: the name `Chord`

Query: `jet_brains_find_symbol`, pattern `*Chord*`, in `src/main/java`. It answered `songscribe.layout.Chord`
and `TupletGeometry.BracketExtent.clearanceChord` only, so no type or member of the app models a chord of
notes, and the name has one meaning in the code.
