# Findings — step 3, unrepresentable states and placement — pass 18h, Staff ends

**Guards retired: 2**, and 0 of them are `@Nullable`s. C5 retires one and C7 retires one.

**Types introduced to carry an invariant that the code checks at runtime: 2.** They are
`CautionaryKeySignature.WithBarLine` and `CautionaryKeySignature.AccidentalsOnly` (C2), which carry the
check of C7.

Paths are relative to `src/main/java/songscribe/` unless they start with `src/`.

## Decisions

None.

## Confirmations

**Decision:** Confirmed as written, except the entries that carry their own line.

### C1. `StaffHeader` has one component, its key.

- `record StaffHeader(Key key)` (`layout/StaffHeader.java:36`).
- `clefXSs()` and `keySignatureXSs()` become methods that compute from the constants of the record.
- `of(Key)` (`:65-67`) is deleted. Each caller writes `new StaffHeader(key)`:
  `layout/LayoutEngine.java:187`, `layout/HorizontalSpacingCalculator.java:353` and the test sites.
- Evidence: `of` is the one producer, and both X's it passes are independent of the key (`:66`).
- `clefXSs()` stays a method, because `ui/renderer/StaffHeaderRenderer.java:60` and
  `src/test/java/songscribe/e2e/ScoreDriver.java:416` read it.
- This replaces the sentence of step 2, C1, that `StaffHeader.of(Key)` is the one producer. With one
  component, `of` would be a second name for the constructor.
- Ruled out: a compact constructor that checks the two X's. The check would compare a value with the
  only value it can have.

### C2. A cautionary is one of two classes, and only `from` builds one.

**Decision:** As written, with other names: `WithOwnBarLine` and `BehindBarLine`, so that they differ from
the two placements. `BAR_LINE_TO_ACCIDENTALS_SS` is in `WithOwnBarLine`. `accidentalsWidthSs()` is deleted,
because `extent()` gives the width.

`CautionaryKeySignature` (`layout/CautionaryKeySignature.java:50-55`) becomes a
`sealed abstract class` with a private constructor. It has two nested `final` classes, each with a
private constructor.

| Class | Holds | Members of its own |
|---|---|---|
| `WithBarLine` | `KeySignatureExtent`, `LineRest` | `barLineToStaffEndSs()` |
| `AccidentalsOnly` | `KeySignatureExtent` | none |

- The base class holds the extent, and `accidentalsWidthSs()`, `reservationSs()` and `placeIn`.
- The lead-in (`:211-217`) is one abstract method with one body in each class.
- `BAR_LINE_TO_ACCIDENTALS_SS` (`:57-58`) moves to the class or placement that draws the barline.
- `previousKey()`, `nextKey()`, `drawsBarLine()` and `lineRest()` are deleted. `extent()` (`:139-141`)
  returns the stored value.
- `from` (`:118-122`) chooses the class. `endsAtBarLine` (`:125-128`) only wraps `ElementType.isBar()`,
  and is inlined.
- `layout/HorizontalSpacingCalculator.java:405-406` asks `cautionary instanceof WithBarLine`. The
  comment at `:404` is deleted.
- Evidence: the record accepts equal keys, which give a cautionary with no accidentals. `lineRest` is
  read only where the cautionary draws a barline (`:212-216`).
- Evidence: `barLineToStaffEndSs` (`:163-167`) has a meaning only with a barline, and the solver states
  that in a comment.
- Ruled out: two records under a sealed interface. A nested record has a public constructor, so any
  caller could build equal keys.
- Ruled out: one record with a boolean or an enum. `lineRest` and `barLineToStaffEndSs` would still
  have no meaning in one case.

### C3. A placement holds the cautionary it places, and one X.

- `record WithBarLine(double accidentalsXSs, CautionaryKeySignature.WithBarLine cautionary)`.
- `record AccidentalsOnly(double accidentalsXSs, CautionaryKeySignature.AccidentalsOnly cautionary)`.
- `Placement.extent()` returns the extent of the cautionary.
- `WithBarLine.barLineXSs()` becomes a method: `accidentalsXSs` less `BAR_LINE_TO_ACCIDENTALS_SS`.
- Evidence: today two adjacent `double`s can be swapped (`layout/CautionaryKeySignature.java:76`), and
  one is derived from the other (`:207-208`). The two records accept any extent, an empty one included,
  although `:71` says "never empty".
- With C2, the accidentals are then never empty by construction. A placement with a barline can come
  only from a cautionary with a barline.
- Ruled out: the placement holds the extent, as today. The extent can then be empty.
- If C2 is refused, the records hold `accidentalsXSs` and the extent, and `barLineXSs()` is computed.

### C4. A move: the placement answers its own hit test.

- `Placement.accidentalsContainXSs(double xSs)`, true from the left edge of the accidentals to their
  right edge, both included.
- It moves from `layout/LayoutHitTester.java:79-81`.
- Owner: `Placement` holds the X and the extent, so the range is a function of its value.
  `StaffHeader.containsXSs` is the same kind of operation.

### C5. A move and a dead default: `LineColumns` answers the right edge of its content.

- `LineColumns.contentRightEdgeXSs()`: the greatest `getRightEdgeXSs()` of the columns. The columns
  must not be empty, and the method ends in `orElseThrow()`.
- It moves from `layout/LayoutEngine.java:220-224`.
- Owner: it is a function of the columns alone.
- `orElse(0)` (`:224`) is deleted. Only an overflowing line reads the value, and a line with no column
  never overflows (`:263-265`).
- This depends on C6, which reads the value only for an overflowing line. If C6 is refused,
  `placeCautionary` calls the method only when the line overflows.

### C6. `placeIn` takes the columns and an enum.

- A new enum `StaffFit { WITHIN_STAFF, OVERFLOWS }` in `layout`.
- `placeIn(LineColumns columns, StaffFit staffFit)` replaces the three parameters
  (`layout/CautionaryKeySignature.java:193`). It reads the content edge (C5) and the line width from
  `columns`.
- `placeColumnsHorizontally` returns a `StaffFit` (`layout/LayoutEngine.java:260`), and `SpacedLine`
  holds it (`:161`).
- `LayoutResult.Builder.setStaffFit(StaffFit)` replaces `setOverflowsStaffWidth(boolean)`
  (`layout/LayoutResult.java:756`), and the result stores the enum.
- `LayoutResult.overflowsStaffWidth()` (`:379`) stays as the query.
- Evidence: the boolean selects how the cautionary is placed (`CautionaryKeySignature.java:196-201`),
  and two adjacent `double`s can be swapped.
- Ruled out: keep the `boolean`. `.claude/rules/java.md` requires an enum for a mode, and a call reads
  `placeIn(columns, true)`.
- Ruled out: two methods, one for each case. `LayoutEngine` would then hold the rule for where a
  cautionary stands.
- Ruled out: derive the overflow from the content edge. The nudges move columns after the solve
  (`LayoutEngine.java:183`), so a line that fits could then be placed as an overflowing one.

### C7. A dead guard: the melisma floor checks for a barline that the cautionary already states.

- `buildSprings` applies the floor when `cautionaryAfter(...)` is an `AccidentalsOnly`
  (`layout/HorizontalSpacingCalculator.java:270`).
- `melismaExitFloorSs` loses its `isBar()` check (`:287`).
- Evidence: `cautionaryAfter` reads `columns.getLast()` (`:270`), which is `lastGap.curr()`. With C2,
  `AccidentalsOnly` means that this element is a bar.
- This depends on C2.

### C8. `LineCrossingLimits` switches on the placement.

`exitXSs` (`layout/LineCrossingLimits.java:60-86`) has one case for each value of the placement:

| Placement | Exit X |
|---|---|
| `WithBarLine` | `barLineXSs()` |
| `AccidentalsOnly` | the X of the last column |
| `null` | the X of the last column when it is a bar that stands flush, otherwise the line width |

- It reads the last element from `lineColumns.columns()`, not from the line and then `require`.
- Evidence: `AccidentalsOnly` already means that the line ends in a bar, so `:77` checks it again in
  that case.
- This answers "the line ends in a bar is stated three times". `from` chooses the class, and C7 reads
  the class.
- The `null` case asks a different fact, a flush closing bar, and asks `ElementType.isBar()` directly.

### C9. `LineKeys` is a class that only its two factories build.

- `final class LineKeys` with a private constructor, the two `from` factories and the three accessors
  (`layout/LineKeys.java:37-48`).
- Evidence: the Javadoc (`:31-35`) says that the three keys must come from one state of one line. The
  record accepts three keys from any source, in any order.
- `ide_find_references` on `LineKeys` shows the constructor in the two factories and in
  `src/test/java/songscribe/layout/CautionaryKeySignatureTest.java:116,118,227` only.
- Ruled out: a wrapper type for each key. Each factory would wrap in place, so a wrong argument would
  still compile.
- Ruled out: the record as it is. A public record cannot hide its constructor.

### C10. What stays: the `@Nullable`s. All are honestly partial.

- `CautionaryKeySignature.from` returns null, because most lines draw no cautionary
  (`layout/CautionaryKeySignature.java:86,106`).
- The same absence is `@Nullable` where the value travels: `layout/LayoutEngine.java:211`,
  `layout/LayoutResult.java:65,235,409,666,679`, `layout/LineCrossingLimits.java:54,61`, and
  `layout/HorizontalSpacingCalculator.java:294,420`.
- `from` takes a `@Nullable` last element, because a line can hold no element
  (`CautionaryKeySignature.java:108`).
- `LineKeys.nextRunningKey` is null for the last line (`layout/LineKeys.java:37`).
- `LayoutHitTester.hitTestCautionaryKeyEdit` returns null for a miss (`layout/LayoutHitTester.java:72`).
- `hitTestHeaderKeyEdit` also returns null. Its form is already carried to passes 18p and 18m.

### C11. What stays: the guards. Each one has a real caller.

- `from` returns null with no next line or no key change (`layout/CautionaryKeySignature.java:114`).
  This is the domain rule.
- `placeCautionary`, the cautionary hit test and `LineRenderer` check for no cautionary
  (`layout/LayoutEngine.java:217`, `layout/LayoutHitTester.java:75`,
  `ui/component/score/LineRenderer.java:323`).
- `LineCrossingLimits` checks for a line with no element (`layout/LineCrossingLimits.java:71`). A new
  or emptied line is one.
- `buildSprings` checks for no gap (`layout/HorizontalSpacingCalculator.java:270`). A line with one
  column has none.

### C12. What stays: `LineCrossingLimits` is a record with a public constructor.

- Step 2, D3 settled the two components and the constructor (`layout/LineCrossingLimits.java:36`).
- A wrapper type for each X would be built in place in `of` (`:56-57`), so a swap would still compile.
