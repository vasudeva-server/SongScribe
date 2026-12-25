# Design Pass 18j — Findings of Step 2, Class Design

Paths are relative to `src/main/java/songscribe/`. Line numbers are those of the file.

Confirmation 1 dissolves a type, so this document holds step 2 only, and step 3 runs on the tree
that step 2 leaves.

## Decisions

### D1. Which type owns the X of a pinned last column

**Decision:** Structure A, `LineSolution` owns both pins, in this form:

1. `solveLine` classifies the end of the line once, before the solve, from `(line, lastColumn,
   cautionary)`: the bar behind a cautionary (`cautionary instanceof BehindBarLine`), the song's
   terminal (`line.isLast() && lastColumn.getElement().getType().terminalType() != null`), or neither.
   `glyphTrailingReservationSs` reads that classification and does not call `isSongTerminal()`. The
   comment at `layout/HorizontalSpacingCalculator.java:459-461` is deleted.
2. `LineSolution` holds one sealed value in place of `barBeforeCautionaryXSs`, with the cases *the bar
   before the cautionary at an X*, *the song's terminal at an X*, and *no pin*. The supertype has no
   accessor for the X, so a reader must match the case. There is a pin only when the solve is feasible.
   Step 3 decides whether *no pin* is a third case or a null.
3. `solveLine` computes the terminal's X: `type.flushRightXSs(lineWidthSs)`, raised to the X of the
   column before plus the strut of the last spring, from `firstXSs` and the lengths of C3.
4. The placing operation writes the X of either pin to the last column and takes `pinnedElement` from
   it. `positionTerminalFlushRight` and the test at `layout/LayoutEngine.java:245-252` are deleted.
5. `InsertionSpacingCalculator` matches the case of the bar before the cautionary only.

Two bars are placed at the end of the staff whatever the gap before them: the bar that a cautionary
stands behind, and the terminal of the song's last line. They have two owners today.

- The bar before a cautionary: `HorizontalSpacingCalculator.solveLine` computes its X
  (`layout/HorizontalSpacingCalculator.java:506-509`), and `LineSolution.barBeforeCautionaryXSs` hands
  it out. `LayoutEngine.placeColumnsHorizontally` writes it (`layout/LayoutEngine.java:256-262`), and
  `InsertionSpacingCalculator.calculateInsertion` reads it for an inserted element that is that bar
  (`layout/InsertionSpacingCalculator.java:76-81`).
- The terminal: `LayoutEngine.placeColumnsHorizontally` decides that it is pinned, with
  `line.isLast() && lastElement.getType().terminalType() != null` (`layout/LayoutEngine.java:245-252`),
  and `positionTerminalFlushRight` computes its X (`layout/LayoutEngine.java:281-296`). The solve
  decides the same fact a second time, with another expression: `glyphTrailingReservationSs` reserves
  no trailing rest when `lastColumn.getElement().isSongTerminal()`
  (`layout/HorizontalSpacingCalculator.java:462`). Nothing ties the two
  expressions.

Confirmation 1 moves the writing of both into one placing operation. This decision is which type
computes the terminal's X and decides that the terminal is pinned.

**Structure A — `LineSolution` owns both.** `solveLine` decides once whether the last column is
pinned, and where. The trailing reservation reads the same decision.

- Pro: one expression decides that the terminal is pinned, and the solve and the placing cannot
  disagree about it.
- Pro: `LineSolution` states every X that the gaps do not give.
- Con: `InsertionSpacingCalculator.calculateInsertion` takes the pinned X for an inserted element only
  when it is the bar before a cautionary (`layout/InsertionSpacingCalculator.java:76-81`). Its columns
  leave out the terminal (`:69-70`), so the last index there is never the terminal's. With one value, it
  must select the cautionary case, and a read of the terminal's X there puts the inserted element at
  the end of the staff.

**Structure B — the placing operation owns the terminal's pin.** `LineSolution` keeps
`barBeforeCautionaryXSs`. The placing operation of confirmation 1 holds `positionTerminalFlushRight`
and decides that the terminal is pinned. That decision becomes one predicate that
`glyphTrailingReservationSs` also calls.

- Pro: `InsertionSpacingCalculator` reads a value that can only be the bar before a cautionary.
- Con: the X of a pinned column is computed in two types, `LineSolution` for one bar and the placing
  operation for the other.
- Con: `positionTerminalFlushRight` computes the floor of the last gap again, with
  `calculateMinimumPairDistanceSs` (`layout/LayoutEngine.java:289-292`), which leaves out the outer
  neighbors of the pair, as the comment at `layout/LayoutEngine.java:236-244` states. The strut of the
  solve's last spring is the full floor, and only structure A has it at hand.

## Confirmations

**Decision:** confirmed as written, except the entries that carry their own line.

### C1. One placing operation, `HorizontalPlacement.of(LineColumns)`, and `LayoutEngine.SpacedLine` dissolves

**Decision:** the structure below. `HorizontalPlacement` is a final class with a private constructor,
`of(LineColumns)` as the only way to make one, and the accessors `nudges()`, `staffFit()`,
`pinnedElement()` and that of the placed cautionary.

**Structure.** `HorizontalPlacement` gets a static factory `of(LineColumns)`. It does what
`LayoutEngine.spaceLine`, `spacedLine`, `placeColumnsHorizontally`, `strutLengthsSs` and
`positionTerminalFlushRight` do today (`layout/LayoutEngine.java:112-296`), and then applies the
nudges. For columns that are not empty it runs `HorizontalSpacingCalculator.solveLine`, writes each
`setSpacedXSs`, pins the last column as D1 settles, computes `HorizontalNudges.of`, and calls
`HorizontalNudges.apply`. For an empty line it does what `spaceLine` does at
`layout/LayoutEngine.java:121-123`: `StaffFit.WITHIN_STAFF`, no pinned element, and
`CautionaryKeySignature.from(line)`.

`HorizontalPlacement` holds `nudges`, `staffFit`, `pinnedElement`, and the placed cautionary
(`CautionaryKeySignature.@Nullable Placement`) of C2. The private record `LayoutEngine.SpacedLine`
(`layout/LayoutEngine.java:110`) is deleted: its `cautionary` existed only so that the engine could
place it after the nudges. `LayoutEngine.layoutHoldingBeamDirections` starts from
`HorizontalPlacement.of(columnBuilder.buildColumns(line))`, and reads the placed cautionary from it.
`LayoutEngine.horizontalNudges` returns `HorizontalPlacement.of(...).nudges()`.
`LayoutResult.builder` takes the placement and no separate cautionary placement
(`layout/LayoutResult.java:424`). `HorizontalNudges.apply` has the one caller, inside the operation.
`HorizontalPlacement` moves from the membership of *Line Layout* to that of *Horizontal Spacing*.

**Evidence.** The four production writes of `ElementColumn.setSpacedXSs` are all in `LayoutEngine`
(`ide_find_references` on `songscribe.layout.ElementColumn#setSpacedXSs`, production scope: lines
218, 231, 259, 295). `HorizontalNudges.apply` has one caller, `LayoutEngine.java:160` (same query on
`HorizontalNudges#apply`). No test constructs a `HorizontalPlacement` (same query on the record, test
scope: no usage). A `SpacedLine` is a placement that is not usable yet: its Javadoc says *whose
nudges are still to be applied*, and every reader of `LayoutResult` gets the placement only after
`apply`. With the operation in one factory, no `HorizontalPlacement` exists whose columns are not at
their final X. The load's caller, `OpeningNoteOffsetLimits.limitedOffsets`
(`layout/OpeningNoteOffsetLimits.java:47`), reads `limitedOffsets()` only, and discards the columns,
so that the nudges are applied there changes nothing that it reads.

**Ruled out.**

- *An instance method `LineSolution.place(LineColumns)`.* `MeasuredLine.solution()`
  (`layout/MeasuredLine.java:58`) hands out the `LineSolution` of projected columns, which are a
  `List<ElementColumn>` with stand-ins and not the columns of a committed line. A `place` on it
  takes columns that the solution did not solve, and nothing rejects the pair. The factory runs the
  solve on the columns that it places.
- *A static method on `HorizontalSpacingCalculator` that returns a placement.* An operation whose
  result is a type goes on that type, not on a class of static methods
  (`~/.claude/guides/design.md`, *Extraction → Placement*).
- *`HorizontalPlacement` stays a record.* The canonical constructor of a record has at least the
  access of the record, so `new HorizontalPlacement(...)` over columns that nothing placed stays
  possible anywhere in `layout`.
- *The operation stays in `LayoutEngine`.* The engine then keeps reading `solution.result()` and
  `solution.springs()` to make the lengths (`layout/LayoutEngine.java:221-228`), which C3 gives to
  `LineSolution`.

### C2. The limits of the ties are computed for the nudges, and the placed cautionary once after them

**Structure.** Inside `HorizontalPlacement.of`, the cautionary is placed and
`LineCrossingLimits.forTies` is computed on the columns at their solved X, for `HorizontalNudges.of`
only. After `apply`, the cautionary is placed once more on the final X, and that
`CautionaryKeySignature.Placement` is the one the placement holds. `LayoutEngine` derives the limits
of the ties and of the lyrics from it, as it does at `layout/LayoutEngine.java:164-166`. This is what
the code does today, in one place.

**Evidence.** On a line that overflows, `CautionaryKeySignature.placeIn` puts the accidentals after
`lineColumns.contentRightEdgeXSs()` (`layout/CautionaryKeySignature.java`, `overflowAccidentalsXSs`),
and its parameter requires the columns *at their final X*. The nudges read the first limits only where
the two computations agree: `HorizontalNudges.keepRoomForBrokenTies` skips the exit when
`exitAnchor() == LineEndAnchor.MUSIC`, the entry X comes from the staff header alone, and each branch
of `LineCrossingLimits.of` with `LineEndAnchor.STAFF` reads the line width or the X of a bar, which no
nudge moves (`layout/LineCrossingLimits.java`, `of` and `lineEndXSs`).

**Ruled out.** *Compute the placed cautionary and the limits once, before the nudges, and give the
same values to `TieLayout` and the lyrics.* On a line that overflows and ends in a cautionary, a
rightward nudge of the last note then leaves the cautionary where the note stood before the nudge,
so the accidentals are drawn on the note.

### C3. `LineSolution` owns the gap lengths that place a line

**Structure.** `LineSolution` answers the lengths of the gaps for every line: the solved lengths on
a line that fits, and the strut of each spring on a line that overflows. The placing operation reads
that answer and `staffFit()`, and reads neither `result()` nor `springs()`. Step 3 decides the form,
and with it the form of `SpringSolveResult`.

**Evidence.** `LayoutEngine.placeColumnsHorizontally` makes this choice outside the type
(`layout/LayoutEngine.java:221-224`), and then guards a null that `staffFit()` already excludes
(`:226-228`). `LineSolution.staffFit()` derives from the same `result`
(`layout/HorizontalSpacingCalculator.java:387`).

**Ruled out.** *`SpringSolveResult` answers the struts when it is infeasible.*
`HorizontalSpacingCalculator.raiseYieldingRoom` also calls `SpringSpacer.solve`
(`layout/HorizontalSpacingCalculator.java:335`), for the gaps of one hairpin against the hairpin's
length. Struts are no answer there, so the rule belongs to the solve of a line and not to the
solver's result.

### C4. Delete `HorizontalSpacingCalculator.restFactorFor`; `LyricLift` reads `Spring.weight()`

**Structure.** `LyricLift.applyLyricLift` scales the lift by `spring.weight()`
(`layout/LyricLift.java:89`). `restFactorFor` is deleted.

**Evidence.** `restFactorFor` returns `GapKind.from(prev, curr).weight()`
(`layout/HorizontalSpacingCalculator.java:636`). `buildSpring` gives the spring that same value
(`:221`), and no `with…` method of `Spring` changes the weight (`layout/Spring.java`). So the call
derives a second time what the spring in hand holds. `ide_find_references` on
`HorizontalSpacingCalculator#restFactorFor` answers one caller, `LyricLift.java:89`.

### C5. Delete `Spring.of(double, double)` and `Spring.of(double, double, double, boolean)`

**Evidence.** `ide_find_references` on `songscribe.layout.Spring#of(double, double)` answers no usage
in production or in tests. The same query on the overload with four parameters answers one caller, the
overload with two (`layout/Spring.java:53`). `HorizontalSpacingCalculator.buildSpring` calls the
overload with five (`layout/HorizontalSpacingCalculator.java:221`), which stays.

### C6. `InsertionSpacingCalculator` reads `LineSolution.firstXSs()`; delete `calculateAnchorXSs(List, Line)`

**Structure.** At `layout/InsertionSpacingCalculator.java:84`, the X of an element inserted at index 0
is `solution.firstXSs()`. `HorizontalSpacingCalculator.calculateAnchorXSs(List, Line)` is deleted, and
`calculateAnchorXSs(List, Key)` becomes private.

**Evidence.** `solution` there is the solve of the same projected line (`:71`), and
`solveLine` computes `firstXSs` with `calculateAnchorXSs(columns, keys.headerKey())`
(`layout/HorizontalSpacingCalculator.java:499`). The call at `:84` derives the anchor again, from the
running key of the line as it stands and not from the keys of the projection. Its columns differ
from those of the solve only by the terminal (`:69-70`), which is never the first column of an insertion
and never the host of a paired grace note. `ide_find_references` on
`calculateAnchorXSs(List, Line)` answers that one production caller, and on
`calculateAnchorXSs(List, Key)` two callers, both in `HorizontalSpacingCalculator` (`:402`, `:499`).

### C7. What stays: no interface over the passes that build the springs

`buildIdealSprings` runs `buildSprings`, `LyricLift.applyLyricLift`, `OpticalSpacing.applyCorrections`
and `withHairpinRoom` in a fixed order (`layout/HorizontalSpacingCalculator.java:279-299`). Each reads
what the one before it left: the lift reads the rests, the corrections add to the lifted rests, and
the room of a hairpin reads the natural lengths. Nothing selects among them or orders them at run
time, so nothing varies.

### C8. What stays: `StaffFit` and the infeasible `SpringSolveResult` are two concepts

`StaffFit` says whether a line overflows its staff. An infeasible `SpringSolveResult` says that a
chain of springs overflows a span, and `raiseYieldingRoom` solves a chain that is not a line
(`layout/HorizontalSpacingCalculator.java:335`).

### C9. What stays: `HorizontalSpacingCalculator` is not split, and `LyricLift` and `OpticalSpacing` stay types

The rules of one gap (`GapKind`, the strut, the rest, the ink), the building of the springs and the
solve stay in `HorizontalSpacingCalculator`. `LyricPlace.widestPairReachSs` sizes a syllable between
`calculateMinimumPairDistanceSs` and `naturalGraceHostDistanceSs` (`layout/LyricPlace.java:191-194`),
which must change with how the solve spaces that gap. Which type owns each operation on a gap is the
question of step 3.

### C10. `InsertionSpacingCalculator` reads the springs of the solve

**Decision:** `InsertionSpacingCalculator.calculateInsertion` reads `solution.springs()`, or the form of
it that step 3 gives `LineSolution`, and builds no springs. `buildIdealSprings` becomes private, and
the sentence of its Javadoc about a preview moves to what `LineSolution` hands out. The sublist
`columns` at `layout/InsertionSpacingCalculator.java:70` stays, for the index tests at `:77` and `:95`.

**Evidence.** The insertion reads `springs.get(previousIndex)` (`:89`), and `springs.get(insertIndex)`
only when `insertIndex + 1 < columns.size()` (`:95-96`), so it never reads the gap to the terminal.
`solution` (`:71`) is the solve of the same projected line with the same cautionary.
`ide_find_references` on `HorizontalSpacingCalculator#buildIdealSprings` answers two callers, this one
and `solveLine`.

**Ruled out.** *Springs built over the columns without the terminal.* The lyric lift of those springs
differs from that of the committed solve (C12).

### C11. Defect: the projected fit of a last line charges a trailing rest that the layout does not

**Decision:** fixed by the terminal predicate of D1, point 1.

**Evidence.** `glyphTrailingReservationSs` adds no trailing rest only when
`lastColumn.getElement().isSongTerminal()` (`layout/HorizontalSpacingCalculator.java:462`), which is
false for an element that is not in the line (`dom/StaffElement.java`, `isSongTerminal`). An edit that
replaces the terminal of the last line puts a new element in the last slot of the projection
(`dom/ProjectedLine.java`, `setElement`), so `MeasuredLine.solution()` charges the rest, and the
committed layout of that edit pins the bar and charges none.

### C12. Defect: an insertion preview can stand left of where the layout puts the element

**Decision:** fixed by C10.

**Evidence.** `LyricLift.applyLyricLift` takes the largest shortfall of all gaps and adds a share of it
to each spring that is not exempt (`layout/LyricLift.java`, `applyLyricLift`). The gap to the terminal
has a lyric requirement when the last note has a syllable (`lyricGapRequirementSs`). When that gap has
the largest shortfall, the committed solve lifts each gap by it, and the springs built over the columns
without the terminal (`layout/InsertionSpacingCalculator.java:70-72`) do not, against the promise at
`:53-54`.
