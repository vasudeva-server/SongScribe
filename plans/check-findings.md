# Check findings

- **Status:** Fixed
- **Scope:** `/check` with no arguments. The review covers the commits of `design-pass-18i2` since it left
  `develop` (`git diff develop...HEAD`, head `dcbd7b349`).
- **Diagnosis agent:** a5b00fc7d4654c2f1
- **Confirming agent:** ad49a4da44be6a7c1

Terms: a *wedge* is the drawn shape of a `Hairpin`, and its two ends are its *tips*. A *text dynamic* is a
`DynamicAttachment`, such as *f*. A *column* is an `ElementColumn`. Each tip takes the first rule that applies:

1. a text dynamic on the hairpin's own first or last note;
2. another hairpin that meets this one on that note;
3. a text dynamic on the element just outside the hairpin;
4. the edge of the hairpin's own note.

Production paths are under `src/main/java/songscribe/`, and test paths are under `src/test/java/songscribe/`.

A rename also rewrites the old name in Markdown. After one, restore `plans/design-pass-18i2/findings-2.md`,
`plans/design-pass-18i2/findings-3.md` and this file.

## ✅ Fix 1: Give every wedge its minimum length while the line has room, and let it get shorter when it has not

**Agent:** opus, medium

This joins findings 1, 2, 4, 8, 12, 13 and 17. Read `guides/subsystems/horizontal-spacing.md`,
`guides/concepts/horizontal-spacing.md`, `guides/subsystems/hairpin-editing.md`,
`guides/conventions/guides.md`, `guides/conventions/testing-common.md` and `guides/conventions/testing-unit.md`.

`HorizontalSpacingCalculator.hairpinReservationFloorSs` keeps room for a wedge only over two neighboring notes, and
knows only tip rules 1 and 4. `HairpinEndpoints.compute` obeys all four, then lengthens a short wedge, which can make it
cross the next one. The behavior to build is this:

- While the line has room, every wedge has at least `HairpinMetrics.MINIMUM_LENGTH_SS`, by all four rules and over any
  number of notes.
- On a line without that room, every other gap first goes to its narrowest. Then the wedges get shorter, only as much as
  the line needs.
- A hairpin never makes a line too long, and is never the reason that an edit is refused.
- A wedge that spacing made short is drawn short, between its tips.
- A wedge that the notator made short, by moving notes together by hand, keeps its minimum length. Its right tip then runs
  past its last note, and may cross a hairpin that starts there. A right tip that a text dynamic placed never moves for this,
  so such a wedge gets shorter.
- On a full line whose notes are also moved by hand, the wedge keeps the length that spacing gave it, when that is less than
  the minimum.

**The two places of a column, in `layout/ElementColumn.java`:** the drawing must know where spacing put the columns, and
where the notator moved them. The column holds both, so that no caller passes either in.

- Replace the field `xSs` with the X that spacing solved and the nudge, which is 0 until it is set. `getXSs()` returns their
  sum. Add a getter `getSpacedXSs()`. Rename `setXSs` to `setSpacedXSs`, and add a package-private `setNudgeSs`.
- `HorizontalNudges.apply` sets the nudge of each column, and its Javadoc "Call it once…" goes. Inside `HorizontalNudges`,
  read `getSpacedXSs()` wherever the code means the X that spacing solved, so that the result no longer depends on whether
  `apply` has run.
- `LayoutResult.spacedXSs` returns the column's `getSpacedXSs()`. Delete `HorizontalNudges.limitedNudgeSs(StaffElement)`,
  which then has no caller.

**One statement of the tip rules, in `layout/HairpinEndpoints.java`:**

- Make the one private walk over the four rules take the `Hairpin`, the `Line` and the `SpanEnd`, and not the
  `LineColumns`. It returns the element whose column the tip is measured from, the offset from that column's origin, and the
  `Placer`: a text dynamic or a note. For rule 2 the offset comes from `NoteGeometry.getNoteheadCenterXSs`. For rules 1 and 3 the element is
  `DynamicGeometry.element()`.
- Look up the outside dynamic only when rules 1 and 2 did not apply.
- Delete `ownTipOffsetSs`, `dynamicTipXSs`, and `Bound` with its eager outside dynamic.
- Add a package-private query for spacing. For a hairpin and its line it returns a record of the element that the left tip
  is measured from, the element that the right tip is measured from, and the least distance between the origins of their
  columns at which the wedge has its minimum length. That distance is `MINIMUM_LENGTH_SS`, plus the left tip's offset, less
  the right tip's offset.
- `compute` keeps its signature. It adds the X of each reference column to the offset. The least length of the wedge is 0 when
  a text dynamic placed the right tip. Otherwise it is the smaller of `MINIMUM_LENGTH_SS` and the length between the same two
  tips with each column at `getSpacedXSs()`, and never below 0. The right tip moves right until the wedge has its least length.
  With no nudge, the two lengths are equal and nothing is lengthened, so a full line needs no case of its own.
- Delete both comments in the two present branches. Write one in their place, on the least length: LilyPond's
  `Hairpin::print` collapses a wedge that is too short, and this keeps one visible between notes that were moved by hand.
  Do not write that lengthening is safe or that it never collides.
- In the contract of `compute`, replace the paragraphs *Minimum length* and *A dynamic-placed right tip* with: "**Notes moved
  by hand.** When the notator's nudges make a wedge shorter, its right tip moves right until the wedge has
  {@link HairpinMetrics#MINIMUM_LENGTH_SS}, or the length that spacing gave it when that is less. It can then pass the end note
  and cross a hairpin that starts there. A wedge that spacing itself left short stays short. A right tip that a text dynamic
  placed does not move for this, because it would go back under the glyph that it clears. **Zero width.** A right tip left of
  the left tip moves onto it." Keep the rest of the contract.

**Room that yields, in `layout/Spring.java` and `layout/SpringSpacer.java`:**

- Give `Spring` a component for room that the gap keeps only while the line has it, measured from origin to origin like the
  strut, and 0 for none. Add a method that returns the larger of the strut and this room, and a `with…AtLeastSs` method that
  raises the room. Every other `with…` method keeps the room. `naturalLengthSs` is the largest of the rest, the strut and the
  room, so the insertion preview counts it. `strutSs` stays the hard floor.
- In `SpringSpacer.solve`, there are three cases when the natural lengths do not fit:
  - the span holds the sum of the larger floors: compress as now, with the larger floor in place of the strut;
  - the span holds only the sum of the struts: each gap gets its strut plus the same fraction of the difference between its
    larger floor and its strut, with the fraction that fills the span exactly. Return these lengths directly;
  - the span does not hold the sum of the struts: infeasible, as now.
- `LayoutEngine.strutLengthsSs` keeps its use of `strutSs`, so a line that is too long for its notes is not made longer by
  a hairpin. `MeasuredLine.fits` and `EditFitGate` need no change, because only struts make a solve infeasible. Do not
  spread the yielding rule into them, and do not solve a line twice.

**Spacing, in `layout/HorizontalSpacingCalculator.java`:**

- Delete `hairpinReservationFloorSs`, and its use in `buildSpring`.
- As the last step of `buildIdealSprings`, after the optical corrections, take each hairpin of the line from left to right
  and ask `HairpinEndpoints` for its two elements and its distance. Find both columns by element identity in `columns`. When
  one is absent, as for a stand-in in a projection, skip the hairpin.
- Raise the room of the gaps between the two columns until their larger floors add up to the distance:
  - they already do: change nothing;
  - the natural lengths of these gaps add up to at least the distance: `SpringSpacer.solve` over only these gaps, with the
    distance as the span, gives the room of each gap;
  - otherwise: each gap gets its natural length, plus its share by weight of what is missing. A gap that is `liftExempt` gets
    no share. The range always holds another gap, because a hairpin holds two pitched notes.
- A paired grace note's gap must never get more room than its natural length, because `naturalGraceHostDistanceSs` promises
  the farthest distance of the pair.
- Add the room to the line that `logLineSolve` writes for each gap.
- Add to the contract of `solveLine(List, Line)`: "A solve that fits gives each hairpin of `line` the room for a wedge of
  `HairpinMetrics.MINIMUM_LENGTH_SS`. When the line has no such room with every other gap at its narrowest, the wedges get
  shorter, and only as much as the line needs. A hairpin is never the reason that a line does not fit."

**The other statements of the promise:**

- Reduce the Javadoc of `HairpinMetrics.MINIMUM_LENGTH_SS` to: "LilyPond's `Hairpin.minimum-length`."
- Add a `## Rules` section to `guides/subsystems/horizontal-spacing.md` with two rules: take the place of a hairpin's tip
  only from `HairpinEndpoints`; and give a hairpin its room as room that yields, never as a strut, because a hairpin must
  never make a line too long or cause an edit to be refused.

**Tests in `layout/HairpinEndpointsTest.java`:**

- Delete `testAShortWedgeIsExtendedRightwardToTheMinimumLength`, `arrangementsWithANotePlacedRightTip`, and the
  compressed-line test with `AdjacentLine`, `AdjacentCase`, `WedgedLine`, `adjacentCases` and `wedgedLine`.
- Replace `testARightTipPlacedByADynamicKeepsItsPlaceOnAShortWedge` with a test that both tips stay in their places on a
  wedge shorter than the minimum. Run it for each of the four rules at the left tip with each of the four rules at the right
  tip, the dynamic before the first note included. Measure each tip from the column of the element that places it, and compare
  the distance with the one on a wide line. Choose the pitch for each row so that the wedge is three quarters of the
  minimum length, because a bare wedge can never be as short as half of it.
  Here spacing itself puts the columns close together (`setSpacedXSs`), with no nudge.
- Add a test that notes moved together by hand leave the wedge at its minimum length. The columns stand at the wide pitch, and
  `setNudgeSs` brings them to a pitch at which the wedge is too short. Run it for each of the four rules at the left tip, with
  each of the two rules by which a note places the right tip. The left tip keeps its distance from the column of the element
  that places it, and the width is `MINIMUM_LENGTH_SS`.
- Add a test that a wedge which spacing left short, and whose notes are then moved closer together, keeps the length that
  spacing gave it. Use the same rows, and nudge the columns to half of the pitch.
- Add a test that a right tip placed by a text dynamic, on the last note or just after it, keeps its distance from that
  dynamic's column when the notes are moved together by hand, so the wedge is shorter than the minimum.
- Keep the collapse test, and rename it for its contract case: a right tip left of the left tip moves onto it.

**Tests in `layout/HorizontalSpacingCalculatorTest.java`**, from the new clause of `solveLine`. The arrangements are: two
neighboring notes with no dynamic, a dynamic on the first, on the last, and on each; three notes with *mf* on the first and
*ff* on the third; *f* on the first of two notes with a diminuendo that starts on the second; and *f* on the first of two
notes with *mf* on the note after the second. Each line also holds notes outside the hairpin.

- On a line with room to spare, every wedge in the layout has at least the minimum length, and the two meeting wedges do not
  overlap.
- At every line width where the line fits and a wedge is shorter than the minimum, each gap outside the reach of the hairpins
  is as narrow as on a line that is far too full (`LineLayouts.atOverfullWidth`). Assert that the sweep of *mf*–*ff* over three
  notes reaches this case, so that the test cannot pass empty. As the line gets wider, no wedge gets shorter.
- At every line width, the line fits with its hairpins exactly when it fits without them. On a line that is far too full, the
  notes stand in the same places with and without them.

**Test in `layout/InsertionSpacingCalculatorTest.java`:** a note inserted between the two notes of a crescendo with *mf* on
its first note and *ff* on its last lands where the committed layout puts it.

**Fixture:** no file in `src/test/resources/fixtures` holds a hairpin, so the comparison of rendered pages cannot see this
fix. Add `hairpins.musicxml`, in the form that `MusicXmlWriter` writes, with one line for each of these: a hairpin with room
and no dynamics; a two-note hairpin with no dynamics on a line with room, whose two notes were moved together by hand until
the space between its tips is less than the minimum; *f* on the first note of a crescendo that a diminuendo meets, with room;
the *mf*–*ff* crescendo over three notes on a line that is full; and a two-note hairpin with a dynamic on each note on a line
that is full.

**Result:** Before, the app kept room for a hairpin only when it covered two neighboring notes, and that room could push a
full line past the right margin or make the app refuse an edit. A longer hairpin got no room and could shrink to a vertical
stroke. A short hairpin between notes was drawn longer than its space, so it could cross the next hairpin.

Now every hairpin gets room for its minimum length, whatever places its two ends and however many notes it covers. When a line
is full, every other gap first goes to its narrowest, and then the hairpins get shorter, only as much as the line needs. A
hairpin can no longer make a line too long or cause a refusal. A hairpin that is short because the notator moved its notes
together keeps its minimum length, unless a letter such as *f* stands at its right end. The preview of an inserted note counts
the same room. Nothing was compiled or run, as the rules for a fix agent state. The IDE reports no error in the files whose
code changed, except in five test files where only the renamed method call changed, and which were not inspected.

Three things go further than the section states:

- `SpringSpacer` has one method that adds up the lengths of gaps, and `HorizontalSpacingCalculator` uses it too. Two ways to
  round the same sum could disagree on whether a hairpin fits, and the layout would then stop with an error.
- The test of short wedges on a full line asserts for every arrangement with a dynamic, not only for *mf*–*ff*, that the sweep
  reaches a short wedge.
- `guides/concepts/horizontal-spacing.md` defines the new term *yielding room*, and its definition of a frozen gap is
  corrected, because a gap with yielding room can be wider than its narrowest length.

The fixture is written by hand in the form of the other fixtures, on a page 321 tenths wide, so that eleven notes fill a line.

## ✅ Fix 3: Make a group member for a text dynamic derive its geometry from its index

**Agent:** sonnet, medium

In `layout/stacking/DynamicGrouper.java`, the record `Member.OfDynamic` holds a `DynamicGeometry` and, apart from it, the
index of the element, so the two can name different elements. Make it a final class like its sibling `Member.OfHairpin`, with
a private constructor. Give it one static factory that takes the `Line` and the element index, builds the geometry with
`DynamicGeometry.on`, and returns null when the element has no text dynamic. State that null in its `@return`. `addDynamics`
calls the factory and no longer calls `DynamicGeometry.on`. Keep the public accessor `geometry()`, which
`StructuralStacker.resolvePlacement` reads, and `leftIndex()`. No test changes.

**Result:** Before, the code that sorts a line's dynamics and hairpins into groups could build an entry for a text dynamic
from the geometry of one note and the position of another. Now the entry is built from the line and one position only, and
takes its geometry from the note at that position, so the two cannot disagree. Nothing changes in the drawing.

## ✅ Fix 5: Remove the description of another class from `DynamicGrouper`

**Agent:** sonnet, low

In the class Javadoc of `layout/stacking/DynamicGrouper.java`, delete the paragraph that says that this class only decides
which marks belong together and that `StructuralStacker` computes the shared Y and places them. Keep the first paragraph and
the rule list. Remove an import that then has no use.

**Result:** The description of `DynamicGrouper` also said what another class does with its groups: that
`StructuralStacker` computes their shared height and places them. That paragraph is gone. The statement of what
`DynamicGrouper` does and the grouping rules are unchanged, and no import lost its use. The app behaves as before; a
change to `StructuralStacker` can no longer make this description false.

## ✅ Fix 7: Name the extent of a wedge `footprint`

**Agent:** sonnet, low

Rename `HairpinEndpoints.compute` in `layout/HairpinEndpoints.java` to `footprint`, the name that `DynamicGeometry` has for
the same question. Use `ide_refactor_rename` with `relatedRenamingStrategy: "none"`. The new name must also stand in the note
to pass 18i5 in `plans/design-pass-register.md` that names the method.

**Result:** The method that gives the horizontal extent of a wedge was named `compute`. It is now named `footprint`, the same
name that a text dynamic uses for the same question. The note to pass 18i5 has the new name. The app acts as before.

## ✅ Fix 9: Cite LilyPond by its code and not by line numbers

**Agent:** sonnet, low

Read `guides/conventions/comments.md`. In the walk over the tip rules in `layout/HairpinEndpoints.java`, two comments cite
line numbers of LilyPond's `hairpin.cc`, which are wrong for the copy at `~/Developer/projects/lilypond/lily/`.

- In the comment on why the hairpin's own dynamic comes first, cite "`Hairpin::print`, which tests the bound for
  `Text_interface` before it scans `adjacent-spanners`". Keep the warning not to change the order.
- In the comment on the padding beside a meeting hairpin, cite "the back-to-back case of `Hairpin::print`". Keep the formula.

**Result:** Two comments in the code that places the tips of a wedge pointed to line numbers in LilyPond's source that were
wrong. They now name the LilyPond function and the step in it, so a reader can find the code in any version of LilyPond.
The warning not to change the order of the rules and the padding formula are unchanged. The app acts as before.

## ✅ Fix 10: Correct the planning notes

**Agent:** sonnet, medium

Read `~/.claude/guides/documents.md`. Write each note as it is true after fixes 1 and 7, and name members without line numbers
where you change one.

In `plans/design-pass-register.md`:

- The note to pass 18i4 that starts "`SpanEnd` stays one type": the three users are `HairpinEndpoints`, the tuplet's
  `StructuralStacker.boundEdgeXSs`, and `TieLayout.attachedXSs`. `SpanEnd` also has `inwardSign()`, which the first and the
  last use.
- Delete the note to pass 18j that `hairpinReservationFloorSs` ignores a meeting hairpin and the dynamic of a neighbor column.
- The note to pass 18j that says that `HorizontalSpacingCalculator` holds "the solve and the hairpin and glissando floors
  together": it holds the solve, the room for hairpins and the glissando floor. Add that a hairpin's room yields and is not a
  strut, and that it never widens the gap of a paired grace note past its natural length.
- The note to pass 18j on one placing operation that writes a column's X: `ElementColumn` holds the X that spacing solved and
  the nudge apart. Spacing writes the first with `setSpacedXSs`, and `HorizontalNudges.apply` writes the second with
  `setNudgeSs`. State that `HairpinEndpoints` and `LayoutResult.spacedXSs` read the first, so the placing operation must keep
  the two apart.
- The note to pass 18j that lists the methods which take a `ColumnGap`: remove `hairpinReservationFloorSs`. Also remove
  `calculateMinimumColumnSpacingSs`, and what it passes its two columns to: `rightExtentFacingSs`, `GapKind.from`,
  `isBeamInternalGap`, `isTightBeamGap` and `bothShorterThanEighth`. State the reason: `HorizontalNudges.Link` calls it with
  two columns that need not be neighbors, and a `ColumnGap` is always two neighbors.

In `plans/design-pass-18i2/record.md`:

- Under *Findings claimed*, correct the entry on `SpanEnd` as above. In the entry on the offset of a wedge tip, state that
  `HairpinEndpoints` owns the reference element and the offset of a tip for all four rules, and that spacing asks it for the
  least distance between the two reference columns.
- Under *Domain promises decided*, add: a wedge keeps its minimum length while the line has room, and gets shorter on a line
  that would otherwise run past the margin. This applies to every hairpin. A hairpin never makes a line too long and never
  causes an edit to be refused. A wedge between notes that the notator moved together keeps its minimum length, or the length
  that spacing gave it on a full line, even when it then passes its last note and crosses the next hairpin. Only a right tip
  that a text dynamic placed stays in its place there.

**Result:** The plans for later work described the code as it was before the hairpin corrections: methods that are
gone, three out-of-date statements about how hairpin room is kept and where a note's position is stored, and line numbers
that had moved. The notes now describe the current code, and the record of this pass states the promised behavior of a
hairpin on a full line and between notes moved by hand. No code changed, so the app acts as before. One thing goes further
than the section states: line numbers are also gone from the other entries of each note that was rewritten.

## ✅ Fix 20: Split the test's list of neighbors into dynamics and hairpins

**Agent:** sonnet, medium

Read `guides/conventions/testing-common.md` and `guides/conventions/testing-unit.md`. In `layout/HairpinEndpointsTest.java`,
the enum `Neighbor` holds both text dynamics and hairpins, so `dynamicIndex` needs a throw that nothing reaches. Make
`Neighbor` a sealed interface with two enums: `DynamicNeighbor`, whose constants carry the index of their element, and
`HairpinNeighbor`, whose constants carry their `ElementRange`. Delete `DYNAMIC_INDICES`, `dynamicIndex` and the two `if`
blocks for hairpins in `fixtureOf`, which then adds each neighbor from what it carries. Give the components of `TipRules` and
`DynamicPair`, and the parameters of the tests, the narrow types.

**Result:** The test kept text dynamics and hairpins that can stand beside the wedge in one list. It needed a separate table
to say which element carried each dynamic, and an error for a hairpin that asked that table. Now there are two lists, and each
entry states its own place: a dynamic its element, a hairpin its first and last element. The compiler now rejects a hairpin
where a dynamic is expected. The test still arranges the same cases, and nothing changes in the app.

## ✅ Fix 15: Read the direction into the wedge from `SpanEnd` in the test

**Agent:** sonnet, low

In `layout/HairpinEndpointsTest.java`, the record `TipRules` has a component `towardWedge` that each row fills with 1 or -1.
Replace it with a `SpanEnd`, and read `inwardSign()` where the test uses it. Correct the `@param` to match.

**Result:** For each tip of the wedge, the test wrote down by hand whether "toward the wedge" means right or left, as 1 or
-1. It now names the end, left or right, and asks the app's own type for the direction. The test checks the same distances,
and nothing changes in the app.

## ✅ Fix 11: Check the gap between a letter and a wedge on each side alone

**Agent:** opus, medium

Read `guides/conventions/testing-common.md` and `guides/conventions/testing-unit.md`. In `layout/HairpinEndpointsTest.java`,
`testTheTipsClearADynamicByTheBoundPaddingOnBothSidesOfItsAdvanceWidth` checks only the sum of the gaps on the two sides, so
it passes when the letter's advance box is in the wrong place. The contract of `HairpinEndpoints.footprint` promises each gap.

Rewrite it to check each tip alone. The point that the letter is drawn from is the left edge that
`DynamicGeometry.footprint` gives, less the left edge of `DynamicGeometry.inkSs`. The left tip is `BOUND_PADDING_SS` right of
that point plus the letter's advance width (`SMuFLMetadata.advanceWidthSs`). The right tip is `BOUND_PADDING_SS` left of that
point. Run it for a dynamic on the hairpin's own note and one just outside, for every value of `DynamicAttachment.DynamicType`,
with the rows derived from `values()`. The fixture takes the type of the dynamic. Add no production code.

**Result:** The test added the gap on the left of a letter such as *f* to the gap on its right, and checked only the total. If
the app measured from a point too far to one side, one gap grew, the other shrank by the same amount, and the test still
passed. It now measures each gap alone, from the point where the app draws the letter, so that error fails the test. It also
ran for *f* only. It now runs for every dynamic that the app has, on the hairpin's own note and on the note just outside, and
a dynamic added later is included without a change to the test. The test is now named
`testTheTipClearsTheAdvanceBoxOfADynamicByTheBoundPadding`. Nothing changes in the app.

## ✅ Fix 14: Remove the copy of the contract from the test class's Javadoc

**Agent:** sonnet, low

In the class Javadoc of `layout/HairpinEndpointsTest.java`, replace the first paragraph, which repeats the contract, with
"The contract of `HairpinEndpoints.footprint`" as a link. Keep the second paragraph, on how an expectation is measured. Make
its last sentence say that `BOUND_PADDING_SS` is checked as a distance from the letter's advance box on each side.

**Result:** The description at the top of the hairpin endpoint test class repeated the rules for where each tip of a
hairpin goes. It now only links to the documentation of the method under test, so the rules are written in one place and
cannot drift apart. The note on how the tests measure is kept, and now says that the space beside a dynamic is checked
from the edge of the letter on each side. No test changed.

## ✅ Fix 18: Draw an articulation at the left edge of its layout

**Agent:** sonnet, low

In `ui/renderer/ArticulationRenderer.java`, `centeredInkLeftXSs` always adds zero. The width of an articulation's layout is
the width of `ArticulationInk.boundsSs` on every path that places one, and the staccato symbols above and below have the
same width in the font's metadata. Delete the method and its Javadoc. In `drawArticulationGlyph` and `drawOutline`, use
`layout.xSs()` as the left edge of the ink. Remove an import that then has no use. The drawing must not change.

**Result:** The articulation drawing code computed a centering adjustment inside the space reserved for each mark, but the
space is always exactly as wide as the mark, so the adjustment was always zero. The adjustment is gone, and staccatos and
accents are drawn at the left edge of their space. They appear exactly where they did before.

## ✅ Fix 6: Put the unit in the names of two render helpers

**Agent:** sonnet, low

Read `guides/conventions/spatial-units.md`. In `ui/renderer/RenderingUtils.java`, rename `glyphOriginYFromLayoutTop` to
`glyphOriginYSsFromLayoutTop`, and `glyphOriginXFromLayoutLeft` to `glyphOriginXSsFromLayoutLeft`. Use `ide_refactor_rename`
with `relatedRenamingStrategy: "none"`.

**Result:** The two helpers that place a music symbol on the score had names that did not say their unit. The names
now say that both return staff spaces. The app looks and acts the same.

## ✅ Fix 19: State the relation of a dynamics placement to its group's line once

**Agent:** sonnet, medium

In `layout/stacking/StructuralStacker.java`, `resolveHairpinPlacement` and `resolveDynamicPlacement` each compute
`innerEdgeYSs - innerEdgeOffsetSs`, and `stackDynamicsGroup` inverts it. Put both directions on the private record
`DynamicPlacement`:

- Its components are the element, the footprint, the `InnerEdge` that the member would have if it were alone, and
  `innerEdgeOffsetSs`. The `InnerEdge` holds the margin, so `marginSs` and `referenceYSs` are no longer components.
- One method returns the reference line that the member demands: the Y of that edge, less the offset.
- One method takes the group's reference Y and returns the member's `InnerEdge` for it, with the direction and the margin of
  the edge that the member would have alone.

The two `resolve…` methods build the record from the edge, and `stackDynamicsGroup` calls the two methods. Correct the `@param`
lines. Keep the comment on why dynamics share a baseline. The drawing must not change.

**Result:** Hairpins and text dynamics that stand side by side share one reference line. Before, the rule that links each
mark's staff-facing edge to that line was written out in three places: once each way it was computed for a hairpin and for a
text dynamic, and once reversed when the marks were placed. Now the record of one mark's placement holds the edge that the
mark would have alone, and it alone converts that edge to a line and the shared line back to an edge. The placed edge also
takes its side of the staff from the lone edge, where it was fixed to "above" before; every member is above, so the drawing
is the same. No compile or test ran; the final check does that.

## ✅ Final check

**Agent:** opus, medium

- Run `./scripts/test.sh HairpinEndpointsTest HorizontalSpacingCalculatorTest InsertionSpacingCalculatorTest MeasuredLineTest
  EditFitGateTest KeyEditFitCalculatorTest LyricEditFitCalculatorTest LayoutEngineTest HorizontalNudgesTest
  CautionaryKeySignatureTest LyricLayoutBuilderTest MovedMarkHeightTest BeamLayoutTest LayoutHitTesterTest TieLayoutTest
  EndingBracketGeometryTest LineCrossingLimitsTest ElementColumnTest SongFileLoaderTest`. `ElementColumnTest` is here because
  fix 1 splits the X of a column in two, and `SongFileLoaderTest` because it opens every fixture, the new one included.
- Run no e2e test. Fix 1 changes where the insertion preview stands, and `InsertionSpacingCalculatorTest` checks that. No e2e
  test reads the length of a wedge or the place of a note beside a hairpin.
- Run `./scripts/compare-rendering.sh "$(git merge-base develop HEAD)"`. It must report the new fixture `hairpins.musicxml`,
  because fix 1 changes its last three lines: the two meeting hairpins, and the two hairpins on full lines. No other fixture
  holds a hairpin, so any other image that differs is a regression, fixes 18 and 19 included. The first two lines of the new
  fixture must not change either: the hairpin with room and no dynamics, and the hairpin whose notes were moved by hand.
- Send the user the base and the current image of `hairpins.musicxml`, because this change of the drawing is intended.

**Result:** Both trees compiled with no correction. All 19 test classes ran: 5440 tests passed and 3 failed, all in
`HairpinEndpointsTest` and all from the tests of fix 1. The three failures had one cause, in the test's own line of notes and
not in the app. The row in which another hairpin meets the wedge at each end put two diminuendos on neighboring notes, with
the crescendo between them. The app merges hairpins of one kind that stand on neighboring notes, so such a line cannot exist,
and the test could not build it.

The wedge of the test now covers three notes instead of two, so a hairpin can meet it at each end. No row was removed and no
assertion changed. `HairpinEndpointsTest` then passed, 71 tests. The other 18 classes had passed, and no code outside
that test class changed after that, so they did not run again. The comparison of rendered pages is the work of the main
session, and this result does not cover it.
