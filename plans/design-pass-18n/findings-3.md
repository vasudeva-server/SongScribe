# Findings — pass 18n, step 3: unrepresentable states and placement of `layout/stacking`

Paths with no directory are in `src/main/java/songscribe/layout/stacking/`; other paths start at
`src/main/java/songscribe/`.

**Guards retired: 4** (the two early returns of confirmation 1, which one null check replaces; the null check of
confirmation 2; the empty-line test of confirmation 3). **`@Nullable` retired: 4** (two parameters and two return
types, confirmation 1). **Types introduced to carry an invariant: 1** (`BySide`, confirmation 7). One sentinel is
retired (confirmation 4).

## Confirmations

**Decision:** confirmed as written, except the entries that carry their own line.

### 1. One path places an articulation, and no parameter of it is `@Nullable`

`stackStaccatoOnly` and `stackAccentAboveExtents` take a `@Nullable Articulation` and return on null
(`NoteAttachedStacker.java:315-321,341-347`). `findStaccato` and `findAccent` (`:368-374`) exist only to feed them,
and `stackStaccatoColumn` and `stackAccentColumn` (`:297-313`) repeat one another.

The structure: one private `stackArticulation(Articulation, ElementAtColumn<NoteElement>, StackingLayer)` switches
on `articulation.getType()` with no default. `stackArticulations` loops over `ArticulationType.values()`, then over
the columns, and places what `note.findArticulation(type)` answers where it is not null, so every staccato of the
line is still placed before any accent. `computePreviewDecorationLayouts` loops over `note.getArticulations()`,
which is in `ArticulationType` order (`dom/NoteElement.java:318-324`). `findStaccato`, `findAccent`,
`stackStaccatoColumn` and `stackAccentColumn` are deleted.

The other structure was to keep the two methods with non-null parameters. Its con: the line and the preview each
test both lookups for null, four tests of one rule, and the order *staccato first* is written twice, apart from the
enum that states it (`dom/ArticulationType.java`, *Drawn outside of staccato*).

### 2. The tuplet's script obstacles are the articulations of the note

`StructuralStacker.scriptObstacles` (`StructuralStacker.java`) loops over
`List.of(STACCATO, ACCENT)`, which is all of `ArticulationType`, and skips a null lookup. It loops over
`note.getArticulations()`, and the null check is deleted. The comment that excludes the trill and the fermata goes,
because neither is an `Articulation`. `TupletGeometry.java:253-258` takes a minimum over the scripts.

### 3. The right end of the lyric row is total

`VerticalStackingCalculator.java:107-109` tests `lineColumns.columns().isEmpty()` because
`LineColumns.contentRightEdgeXSs` throws on a line with no column (`layout/LineColumns.java:139-141`). The
structure: `LineColumns.rightmostXSs(double atLeastXSs)` answers the greater of `atLeastXSs` and the right edge of
every column, and the calculator passes the line width. `contentRightEdgeXSs` stays for its other caller,
`layout/CautionaryKeySignature.java:223` (`ide_find_references`: these two callers).

The other structure was to keep the test. Its con: the precondition of `contentRightEdgeXSs` stays a thing each
new caller with a possibly empty line has to remember, and a miss throws on an empty line.

### 4. `DynamicGrouper.Cluster` is a list of members, and no cluster holds a sentinel

`Cluster.hairpinEndIndex` starts at `Integer.MIN_VALUE` for a cluster with no hairpin
(`DynamicGrouper.java:208`). Only `clusterHairpins` reads it (`:159`), where each cluster holds a hairpin; the
write in `absorb` (`:231`) is never read. The structure: the end index is a local of `clusterHairpins`, `Cluster`
is deleted, a cluster is a `List<Member>`, and `abuts` is a private static function of that list and an index.

### 5. `DynamicGrouper` is package-private

`ide_find_references` on `DynamicGrouper` and on `DynamicGrouper.Group` answered Java references in
`DynamicGrouper` and `StructuralStacker` only. The class, `Member`, `Group` and their members lose `public`, so no
caller outside the package can construct an empty `Group`, on which `leftIndex()` throws (`:119-121`).

### 6. `articulationDirection` moves to `NoteElement`

It is `note.direction().opposite()` (`NoteAttachedStacker.java:206-208`), a function of the note alone, and
`ui/renderer/ArticulationRenderer.java:51` calls it on a stacker. It becomes
`NoteElement.articulationDirection()`; `ArticulationType`'s Javadoc already states the rule in `dom`.

The other structure was to leave it on the stacker. Its con: a rule of the note that `dom` states can only be
asked of a layout class, which `dom` cannot call.

### 7. The profile of a side is derived from the ink of the articulation

**Decision:** `ArticulationInk.outlineSs(Direction side)` answers the outline drawn on a side, as stated below. The
four constants become two, held not in a `Map` but in a new package-private record in `layout/stacking`,
`BySide<T>(T above, T below)`, with `static <T> BySide<T> of(Function<Direction, T> forSide)` (calls the function
once with `UP` and once with `DOWN`) and `T on(Direction side)`, so the lookup is total and a side and its profile
cannot disagree. `ACCENT_PROFILE = BySide.of(side ->
ShapeProfile.innerEdge(ArticulationType.ACCENT.ink().outlineSs(side), side))` and `STACCATO_RESERVE_PROFILE =
BySide.of(side -> ShapeProfile.outerEdge(ArticulationType.STACCATO.ink().outlineSs(side), side,
STACCATO_OUTLINE_FLATNESS_SS))`; the sites in `stackArticulation` read `.on(direction)`.
`ArticulationInk.Glyphs.on` stays.

`NoteAttachedStacker.java:326-328,352` choose between `ACCENT_PROFILE_ABOVE`/`_BELOW` and between
`STACCATO_RESERVE_PROFILE_ABOVE`/`_BELOW` by `direction.isUp()`, and `:128-134` name the staccato glyphs that
`dom/ArticulationType.java:39` already holds. The structure: `ArticulationInk.outlineSs(Direction side)` answers
the outline drawn on a side (the glyph outline for `Glyphs`, the shape for `Outline`). The four constants become two
`Map<Direction, …>` constants, each built by one function of the side over `Direction.values()`, so a key and its
profile cannot disagree.

The other structure was for `InnerProfile` and `OuterProfile` to hold their side. Its con: `flat(widthSs)`
serves both sides (`Outline.java`, `Outline.flat`, used for an annotation above and below), so the side of a flat
profile would be an arbitrary value or a null.

### 8. The staff clamp moves to `AlignedSide`

`StackingLayer.clampedInnerEdgeYSs` chooses `STAFF_TOP_INK_Y_SS` or `STAFF_BOT_INK_Y_SS` by direction and adds the
signed staff padding (`StackingLayer.java:156-165`), and the trill computes the same value for the top
(`NoteAttachedStacker.java:417-418`). `AlignedSide`, which owns `staffPaddingSs`, gets `staffClampYSs()`:
`direction.ySign() * (Staff.STAFF_HALF_SS + EngravingConstants.STAFF_LINE_HALF_THICKNESS_SS + staffPaddingSs)`.
Both call it, and the two `STAFF_*_INK_Y_SS` constants are deleted.

The other structure was a function of `Direction` on `engraving/Staff` for the ink edge. Its con: `engraving`
imports nothing from `dom` (`ide_search_text` for `import songscribe.dom` there: none), where `Direction` is, and
the two callers would each still add the padding.

### 9. The `AlignedSide` of a script is built once

`NoteAttachedStacker.java:81-82,332-333,359-360` each build an `AlignedSide` from a padding and
`scriptStaffPaddingSs` of the same padding. A private `scriptSide(Direction, paddingSs, horizonPaddingSs)` builds
it; the fermata, the staccato, the accent and the trill clamp of confirmation 8 call it, and
`scriptStaffPaddingSs` is inlined into it.

### 10. The ceiling and floor of an anchor move to `StaffAnchor`

**Decision:** `StaffAnchor.boundYSs()` as stated below, with the notehead radius as its private constant. The
predicate does not go on `StaffAnchor`: it is an instance method on `dom/Direction`,
`boolean isAtOrBeyondStaffEdge(StaffPosition position)`, answering
`isUp() ? position.isAtOrAboveTopStaffLine() : position.isAtOrBelowBottomStaffLine()`. `StaffAnchor.boundYSs()` and
the staccato placement of confirmation 12 in `NoteAttachedStacker` both call it, and both ternaries of
`StackingLayer.anchoredInnerEdgeYSs` and `stackStaccato` go. (A static on `StaffAnchor` would use neither an anchor
nor its margin, and the staccato placement holds no anchor.)

`StackingLayer.anchoredInnerEdgeYSs` chooses `anchorCeilingSs` or `anchorFloorSs` by the direction of a
`StaffAnchor` (`StackingLayer.java:114-120`), their one reader. `StaffAnchor`, which holds that direction and
position, answers the Y itself (`boundYSs()`), with the notehead radius as its private constant. It also owns a
package-private static `isAtOrBeyondStaffEdge(StaffPosition, Direction)`, which confirmation 12 reads too
(`StackingLayer.java:133-135` makes the same choice).

The other structure was that predicate on `StaffPosition`. Its con: `engraving` would import `dom.Direction`,
which it imports nothing of today, while `dom` reads `StaffPosition`.

### 11. An anchor at the top staff line is a factory of `StaffAnchor`

`SystemStacker.java:110-111,122-125` each pair `Direction.UP` with `StackingUtils.TOP_STAFF_LINE_POSITION`.
`StaffAnchor.aboveTopStaffLine(double marginSs)` answers that anchor, and the position is its private constant.

The other structure was a constant on `StaffPosition`. Its con: each site still pairs it with a direction by hand,
and `Direction.DOWN` with the top line compiles.

### 12. The placement of the staccato moves to `NoteAttachedStacker`, and `stackAtCenter` is deleted

`stackStaccato`, `stackAtCenter` and `quantizeStaccatoCenterSs` (`StackingLayer.java:125-145,185-220,248-262`)
place a staccato only, in the layer type of every tier. `stackAtCenter` records what `stackAtInnerEdge` records
(`:167-180`) for `new InnerEdge(direction, centerYSs - direction.ySign() * heightSs / 2, side.paddingSs())`: the
same band, `Clearance` and reserve edge.

The structure: `NoteAttachedStacker` answers the `InnerEdge` of a staccato. At or beyond the staff edge it is
`clampedInnerEdgeYSs` with the padding; inside the staff it is the quantized center from
`layer.extents().innerEdgeYSs`, less half the height outward. It then calls `layer.stackAtInnerEdge`. The staccato
distances, the quantize zone, `staccatoCenterYSs` and the quantization become private there, with their comments.

The other structures: keep them on `StackingLayer`, with the con that a `StructuralStacker` or `SystemStacker`
layer offers `stackStaccato` for any mark, and that call compiles; or a new staccato class, with the con that the
staccato shares its `AlignedSide` construction (confirmation 9) with the accent, so the class and the stacker would
call each other.

### 13. The drawn span and the notehead footprint move to `ElementAtColumn`

**Decision:** `ElementAtColumn` gets `drawnSpanSs(LayoutResult.@Nullable StemLayout)`, with `headBounds` private,
and `noteheadFootprint()`, and the pairing of the two is written once, there:
`void reserveInto(StaffExtents extents, LayoutResult.@Nullable StemLayout stemLayout)`, which makes the one call of
`reserveBothSides` (confirmation 14). `seedNoteBounds` and the preview call `reserveInto`, and `noteheadFootprint()`
is private if nothing else reads it. `StructuralStacker.columnTopWithoutScriptsYSs` reads
`new ElementAtColumn<>(element, column.getXSs()).drawnSpanSs(builder.getStemLayout(element)).topSs()`. The
`@Nullable` stays.

`headBounds` and `drawnSpanSs` (`NoteAttachedStacker.java:236-256`) are functions of an element and its stem, and
`StructuralStacker.java:125-129` calls the second on the sibling stacker. `seedNoteBounds` and the preview
(`:221,270-271`) each build the footprint `element.getType().getElementWidthSs()` wide. `ElementAtColumn` gets
`drawnSpanSs(LayoutResult.@Nullable StemLayout)`, with `headBounds` private, and `noteheadFootprint()`;
`centeredOverNotehead` stays on it. The `@Nullable` stays: a rest or a whole note has no stem.

The other structure was to leave the span on `NoteAttachedStacker`. Its con: the preview and the line each pair a
notehead footprint with it by hand, so a change of that footprint at one site makes the preview stand elsewhere
than the line.

### 14. The reservation of a span on both sides moves to `StaffExtents`

`seedNoteBounds`, the preview (`NoteAttachedStacker.java:222-223,272-273`) and `StackingUtils.reserveInk`
(`StackingUtils.java:84-88`) each reserve one footprint above at a top and below at a bottom. `layout/StaffExtents`
gets `reserveBothSides(Footprint, VerticalBand)`, and `reserveInk(BBox)`, which calls it, for `KeySignExtents` and
`VerticalStackingCalculator.seedNoteAccidentals`.

The other structure was a helper in the stacking package. Its con: its first argument is the `StaffExtents` it
writes, and it uses only that type's `reserve`.

### 15. Each horizontal margin moves to its reader, and `StackingUtils` is deleted

`STRUCTURAL_HORIZONTAL_MARGIN_SS` goes to `StackingLayer`, package-private, because `StructuralStacker.java:71`
reads it too. `SCRIPT_HORIZON_PADDING_SS` goes to `NoteAttachedStacker`, its one Java reader, and the Javadoc of
`layout/ShapeProfile.java` that quotes it with `{@value}` names the new home. With confirmations 8, 10, 11, 12 and
14 the class holds nothing.

### 16. `DYNAMIC_PADDING_SS` moves to `StructuralStacker`

Its one reader is `DYNAMIC_SIDE` (`StructuralStacker.java:69-71`; `NoteAttachedStacker.java:84-85`). It becomes a
private constant there, and the *do not collapse* note on `DYNAMIC_TEXT_BASELINE_OFFSET_SS` (`:60-61`) points at
it.

### 17. No type carries the width of an articulation's layout

`ui/renderer/ArticulationRenderer.java:54-62` takes `layout.xSs()` as the left edge of the ink. The structure: the
footprint of both articulations is built at one site in `stackArticulation` (confirmation 1), as
`host.centeredOverNotehead(articulation.getType().ink().widthSs())`, and step 4 writes the clause. The fermata is
drawn from `layout.xSs()` in the same way (`ui/renderer/FermataRenderer.java:51`).

The other structures: the renderer centers the ink on the layout's footprint, with the con that two renderers then
read one field two ways and a footprint of another width leaves the hit region off the ink unseen; or a layout
record that takes its width from the `ArticulationType`, with the con that its X is still a bare value the caller
computes from a width, which is the value the renderer relies on.

### 18. What stays

- **`@Nullable`:** the stem layout of confirmation 13, and `DynamicGrouper.Member.OfDynamic.on`
  (`DynamicGrouper.java:96`), a lookup that can miss.
- **Null checks of lookups that can miss:** the fermata (`NoteAttachedStacker.java:380`), the metronome mark and
  the annotation (`SystemStacker.java:134,145`), the cautionary placement and the accidental bounds
  (`VerticalStackingCalculator.java:154,169`), the song's tempo mark and attribution
  (`DisplacedDecorations.java:168,174`), and the lookup of confirmation 1.
- **The locals of `DynamicGrouper`** that are null before the first cluster or match (`:159,188,196`).
- **Type filters, not guards:** `instanceof NoteElement` and `KeyChangeElement`, the rest filter of the tuplet
  obstacles (`StructuralStacker.java:163`), and the `OfHairpin` test of `abuts`.
- **`orElseThrow` in `StackingLayer.reserve`** (`:84`): the constructor of `MarkRegions` rejects an empty list, so
  it unwraps a value that is there and is no guard of this package.
- **`requirePlain`, `requireAnnotation`, `requireMetronome` and the trill's `require…Index`** assert what an
  earlier tier or the span guarantees; each throws, as a precondition check does.
- **The preconditions of `DisplacedDecorations.place`, of `SystemStacker`'s two extents and of
  `stackOuterScripts`** get no type: each relates the contents of two mutable objects. Step 4 writes what a caller
  needs.
