# Findings — step 3, Make illegal states unrepresentable, and place every operation

**Guards retired: 2** (decision 1 retires the highest-at-0 check of `MarkRegions`; decision 2 retires
its empty check), and **2 sentinel seeds** (confirmation 7: `Double.MAX_VALUE` at
`StackingLayer.java:190` and the `0` seed at `StackingLayer.java:217`). `@Nullable` retired: 0, because the
target holds none (confirmation 9).

**Types introduced to carry an invariant that the code checks at runtime: 0.** `MarkRegions` already
exists from step 2. Decision 1, option C, adds one nested result type (`MarkRegions.Aligned`), which
carries a shift and no invariant.

## Decisions

### 1. How a `MarkRegions` gets its highest region at the mark's top edge

**Decision:** D. `MarkRegions` stays a record, and its canonical constructor keeps the check that
throws when the highest region does not start at 0. A factory `MarkRegions.topAligned(List)` returns a
nested `Aligned(MarkRegions regions, double topYSs)`, and only `MetronomeContent.Builder.build` calls
it, shifting its `items` by `topYSs`. C is ruled out: at the two other producers
(`EndingBracketGeometry.computeBracketRegions`, `SystemStacker.stackAttribution`) it is the silent shift
that `findings-2.md`, confirmation 1, rules out — if the arm's Y changes, the regions move and the drawn
bracket does not. The content that must shift lives outside `MarkRegions`, so no closed type is
possible, and the check is the constructor validation of the step's item 5, not a dead guard.

`MarkRegions.java:43-48` throws when the highest region does not start at offset 0. Three producers keep
the fact by hand: `MetronomeContent.Builder.build` computes `topYSs` (`MetronomeContent.java:271-280`) and
shifts the regions and its `items` by it; `EndingBracketGeometry.computeBracketRegions` writes the
literal `0` as the arm's Y (`EndingBracketGeometry.java:215,223,227`); `SystemStacker.stackAttribution`
writes `new CollisionRegion(0, 0, …)` (`SystemStacker.java:127`). The check is a guard that no producer
can reach today: each of the three produces 0 by construction.
`CollisionRegion.translateYSs` has one caller, `MetronomeContent.java:280` (`ide_find_references`). The
minimum Y offset is computed twice, at `MarkRegions.java:43` and `MetronomeContent.java:271-274`.
`findings-2.md`, confirmation 1, rules out a constructor that shifts without a word.

- **A. Keep the validating constructor**, and share the minimum through a static
  `MarkRegions.topYSs(List<CollisionRegion>)` that the constructor and `Builder.build` both call. Pro:
  smallest change to the shape step 2 built. Con: the guard stays, and no producer reaches its throw;
  a fourth producer that forgets to shift fails at runtime, not at compile time.
- **B. Change the frame: a region is offset from the mark's own origin**, which need not be its top edge,
  and `MarkRegions.topSs()` reads where the top is. `stackAboveWithRegions` returns the placement at
  `elementYSs + topSs()`. The highest-at-0 invariant, the check, `translateYSs` and the shift of the
  regions disappear. Con: in `MetronomeContent` the `items` stay relative to the content's top-left
  corner and the regions become relative to the text baseline, so two members of one record are in two
  frames, and the claim "every item starts inside a region" (`MetronomeContent.java:47-48`, tested at
  `MetronomeContentTest.java:171`) needs the shift to be checked.
- **C. A private constructor, and a factory `MarkRegions.topAligned(List<CollisionRegion>)`** that
  shifts the list so its highest region starts at 0 and returns a nested `Aligned(MarkRegions regions,
  double topYSs)`; `topYSs` is how far the input's highest region sat from 0, for a caller to move its
  own content. `Builder.build` shifts its `items` by `aligned.topYSs()`; the other two producers call it
  with their already-aligned lists. `MarkRegions` becomes a final class, because a record's canonical
  constructor cannot be private. Pro: no instance can break the invariant, the check and the second
  minimum are gone, and `translateYSs` stays with its one caller. Con: `Aligned` has one consumer that
  reads `topYSs()`, and the other two producers receive a shift of 0 that they ignore.

Lean: C, because it is the only option that removes the guard without changing the frame of
`MetronomeContent`'s two members.

### 2. Whether `MarkRegions` states that a mark has a region

**Decision:** delete the `isEmpty` branch, but not as C states it. Under decision 1 the constructor's
`min().orElseThrow()` still rejects an empty list at construction, so the invariant stays in the type,
with one check instead of two. B's con holds (`MetronomeContent.java:182`,
`EndingBracketGeometry.java:212`).

`MarkRegions.java:39-41` throws on an empty list. Callers that can produce an empty list: none.
`MetronomeContent.forTempo` and `forBeatChange` always append at least one note or text
(`MetronomeContent.java:95-97,114-120,121`); `computeCollisionRegions` always returns four or three
regions for each of its two brackets (`EndingBracketGeometry.java:214-235`); `stackAttribution` passes
one. The readers of `all()` are `StackingLayer.stackAboveWithRegions` and tests.

- **A. Keep the check** in the constructor (or in decision 1's factory). Pro: the invariant is stated in
  one place in code. Con: the throw is reached by no producer, so readers must reason about a branch
  that cannot happen (`design.md`, *Guards*).
- **B. A type that holds a first region and the rest**: `MarkRegions(CollisionRegion first,
  List<CollisionRegion> rest)`. Pro: an empty mark does not compile. Con: `MetronomeContent.Builder`
  collects a `List`; it would have to split it with `regions.getFirst()`, which throws on an empty
  builder, so the guard moves into the one producer whose list the type cannot prove non-empty.
- **C. No check.** The reader folds the regions with `min`/`max` and `orElseThrow()`, so an empty list
  fails loudly at the reader and never returns a placement. Pro: no dead branch, and no silent
  default (confirmation 7 removes the seeds that would have produced one). Con: nothing in `MarkRegions`
  rejects the empty list at construction; the failure is a `NoSuchElementException` in
  `StackingLayer` for a producer that does not exist today.

Lean: C, for the dead-guard rule; B's con is the same guard in a worse place.

### 3. Whether the role of each number in `Footprint` and `CollisionRegion` gets a type

**Decision:** A, for another reason than the item gives. B's stated con does not hold: confirmations 1
and 5 move the sums of `StaffExtents.java:172,221` and `StackingLayer.java:196,211` into the records, so
no round trip is left. B's real con: every construction site wraps a bare `double` in place (for
example `SystemStacker.java:128`), so a transposed `new X(widthSs)` still compiles, and the role types
prevent nothing.

`new Footprint(double, double)` has 16 production sites and `new CollisionRegion(double, double, double,
double)` has 7 (`ide_find_references`). Each takes lengths of one unit that a call site can transpose
without a compile error: x with width, x offset with Y offset, width with height. `Ss` (`dom/Ss.java`)
separates units, not roles. `findings-2.md`, confirmations 2 and 3, leave the form to this step. The
construction sites read their arguments from named locals or constants, for example
`EndingBracketGeometry.java:214-216`.

- **A. The components stay `double` with the `Ss` suffix**, which `guides/conventions/spatial-units.md`
  permits for a layout value, and the operations of confirmations 1 to 6 remove the sites that build
  one from another value (confirmations 1 and 4 remove 4 of the 16 `Footprint` sites, and confirmation 8 removes
  1 of the 7 `CollisionRegion` sites). Con: the remaining 12 `Footprint` sites and 6
  `CollisionRegion` sites can still transpose two of their arguments.
- **B. A role type for each component** (an x position, a width, a Y offset, a height). Pro: a
  transposed call does not compile. Con: `StaffExtents.ySet` and `yGet` add `xSs + widthSs` and pass the
  result to `clampToLine(double)`, and `StackingLayer` adds `xSs + region.xOffsetSs()`, so each of
  these sums unwraps a role type to a `double` and wraps it again, which the spatial-units guide
  forbids for `Ss` (*Pass an `Ss` on as it is*); and four role types serve two records.

Lean: A, because B's cons name the forbidden round trip at three arithmetic sites and A leaves the
remaining sites on the project's accepted form for a layout value.

## Confirmations

**Decision:** confirmed as written, except confirmations 2 and 7, which carry their own line.

### 1. `CollisionRegion.footprintAt(markXSs)` (record, *Findings raised*, first `→ Step 3`)

`new Footprint(xSs + region.xOffsetSs(), region.widthSs())` is written twice
(`StackingLayer.java:196,213`). It moves onto `CollisionRegion` as
`Footprint footprintAt(double markXSs)`. `CollisionRegion` owns the fact that its X is an offset from the
mark's left edge (`findings-2.md`, confirmation 4), so a function of its value belongs on it, and
`Footprint` stays free of any region concept. The Javadoc of the new method states that the result is
absolute on the line (a step-4 clause). No other type to hold it: `MarkRegions` holds a list, not one
region's value.

### 2. `MarkRegions.heightSs()` (record, *Findings raised*, second `→ Step 3`)

**Decision:** confirmed, because `MarkRegions` owns the list and its invariant. The "computed again"
reason below has no evidence and is not the reason.

The mark's overall height, the maximum of `yOffsetSs + heightSs`, is the last loop of
`StackingLayer.stackAboveWithRegions` (`StackingLayer.java:217-222`). It moves onto `MarkRegions`
as `double heightSs()`, returning `bottomYSs()` (confirmation 3) of the lowest region, because the
highest region starts at 0 (decision 1, options A and C). Under decision 1, option B, it subtracts
`topSs()`. `MarkRegions` owns the list and its invariant, so the whole-mark measure is its function.
Ruled out: keeping it in `StackingLayer`, since `MetronomeContent` and tests that need the height of a
mark would compute it again.

### 3. `CollisionRegion.bottomYSs()`

`yOffsetSs() + heightSs()` appears at `StackingLayer.java:201-202` (as `- region.yOffsetSs() -
region.heightSs()`) and `StackingLayer.java:221`. It moves onto `CollisionRegion` as `bottomYSs()`: a
function of one region's value, statable without a caller.

### 4. `Footprint.spanning(leftXSs, rightXSs)`

`StructuralStacker.hairpinFootprint` (`StructuralStacker.java:483`) and `NoteAttachedStacker.stackSingleTrill`
(`NoteAttachedStacker.java:599`) subtract a right edge from a left edge through
`Endpoints.widthSs()` and `InkExtent.widthSs()`, then pair the result with the left edge. A static
factory `Footprint.spanning(double leftXSs, double rightXSs)` replaces both pairings, so the left/right
form reaches the constructor in one place. It has no guard: `HairpinEndpoints.compute` states
`x2Ss >= x1Ss` as an invariant and keeps it (`HairpinEndpoints.java:117,124`), and
`TrillGeometry.inkExtentSs` returns a right edge that is the left edge plus the glyph width, or the end
column's right edge (`TrillGeometry.java:58,61-62`). After the move, `InkExtent.widthSs()` has no
caller (`ide_find_references` returns only `NoteAttachedStacker.java:599`), and
`Endpoints.widthSs()` has only `HairpinEndpointsTest.java:248,261`; both deletions belong to Span
geometry (18i), which already owns the `InkExtent`/`Footprint` question (*Findings raised*).

### 5. `Footprint.rightXSs()`

`xSs + widthSs` is written in `StaffExtents.ySet` (`StaffExtents.java:172`) and `yGet`
(`StaffExtents.java:221`), both for the right edge. It moves onto `Footprint` as `rightXSs()`, and
`spanning` (confirmation 4) is its inverse.

### 6. `Footprint.expandedBy(marginSs)`

`StackingLayer.expandedExtentYSs` builds a footprint grown by the same margin on each side
(`StackingLayer.java:324-325`: `x - margin`, `width + 2 * margin`). It moves onto `Footprint` as
`expandedBy(double marginSs)`: the result is a function of one footprint's value, and `2 *` is the
reason a caller should not write it. The constant `STRUCTURAL_HORIZONTAL_MARGIN_SS` stays in
`StackingLayer`, because it is that tier's policy.

### 7. The two seeds of `stackAboveWithRegions` are replaced by folds

**Decision:** confirmed. With decisions 1 and 2, the `min` fold never sees an empty list, because
`MarkRegions` rejects one at construction.

`elementYSs = Double.MAX_VALUE` (`StackingLayer.java:190`) and `overallHeightSs = 0`
(`StackingLayer.java:217`) are values that an empty list would return as a plausible placement. With
confirmation 2 the second disappears. The first becomes a `min` over the regions, with `orElseThrow()`
(decision 2, option C), or the same through the type under options A and B of decision 2.

### 8. `MarkRegions.ofBox(widthSs, heightSs)`

`SystemStacker.stackAttribution` builds a one-region mark by hand, writing the `0, 0` that is the
highest-at-0 fact (`SystemStacker.java:127`). The regions of a mark that is a single rectangle is a
domain-defined construction, statable without the attribution. It moves onto `MarkRegions` as a static
factory, and the literals leave the stacker. If decision 1 takes option C, `ofBox` returns the same type
through the private constructor. It has one caller today; the factory exists to hold the invariant, not
for reuse.

### 9. What stays

- **No `@Nullable` in the target.** `Footprint`, `CollisionRegion`, `MarkRegions` and `ElementAtColumn`
  hold none (read in full; `ElementAtColumn` is two record components).
- **No `*Utils` or `*Helper` bag** in the target.
- **`ElementAtColumn` is unchanged.** It moves in 18n (`findings-1.md`, decision 2).
- **`Footprint.widthSs` and `xSs`, `CollisionRegion.xOffsetSs`, `yOffsetSs`, `widthSs`, `heightSs`** stay
  as record components: every one has a reader (`ide_find_references`).
- **`MetronomeContent.Builder.build`'s shift of `items`** stays: the items are drawn at the placed Y.
- **`StaffExtents.yGet` returns `0.0` for "nothing reserved"** (`StaffExtents.yGet`); that is
  Skyline (18l), not this target.
