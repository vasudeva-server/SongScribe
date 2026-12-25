# Check findings

**Status:** Fixed
**Scope:** `/check` with no arguments, on the commits of `design-pass-18i` since it forked from `develop`: `1027bb1bb..6bf312b67`. The working tree had no changes.
**Diagnosis agent:** adb41938f4feca29b
**Confirming agent:** af52e51113a8c872f

Production paths are relative to `src/main/java/songscribe/`, and test paths to `src/test/java/songscribe/`. "Above" and "below" are on the page. A staff position counts half staff spaces from the middle line, and is negative above it. A height is in staff spaces.

Every fix that changes Java follows `.claude/rules/ide.md` and `.claude/rules/java.md`. A fix that changes a Javadoc follows `.claude/rules/contracts.md`. A fix that changes a test follows `guides/conventions/testing-common.md` and `guides/conventions/testing-unit.md`.

## ✅ Fix 1: Do not hold a note back for a barline that moves with it

**Agent:** opus, medium

**Guides:** `guides/subsystems/line-layout.md`, `guides/concepts/key-changes.md`, `guides/subsystems/ties.md`.

**What is wrong:** `HorizontalNudges.keepRoomForBrokenTies` limits how far right a file can move a note whose tie continues on the next line, so that the tie keeps `TieLayout.MIN_HALF_WIDTH_SS`. It treats the exit X of `LineCrossingLimits` as fixed. On a line that overflows the staff, a cautionary key signature that draws its own barline stands after the music (`CautionaryKeySignature.WithOwnBarLine.overflowAccidentalsXSs`). When the note moves right, that barline moves with it, and the tie always keeps at least 0.55. The note is moved back all the same, the stored offset changes, and the Messages panel reports a tie that had no room.

**Change:**

- Add an enum with two values: the exit stands against the staff, or it stands after the music. Give `LineCrossingLimits` a component of that type beside `exitXSs`.
- `CautionaryKeySignature.placeIn` alone knows which one holds, from the `StaffFit`. `Placement.WithBarLine` records it, and `LineCrossingLimits.of` reads it from there. Every other exit stands against the staff, also the one at a barline that the music itself holds, because no loader moves a barline.
- `keepRoomForBrokenTies` limits a move to the right only when the exit stands against the staff. `HorizontalNudges` must not test for an overfull line or for the kind of the cautionary.
- Add the new value at the four call sites in tests that build a `LineCrossingLimits`: two in `layout/TieLayoutTest`, one in `layout/HorizontalSpacingCalculatorTest`, one in `layout/LyricLayoutBuilderTest`.

**Contract:** the class Javadoc of `HorizontalNudges` says that a note whose tie leaves the line is limited only where the exit does not move with the music.

**Test:** in `layout/HorizontalNudgesTest`, a line that overflows, with one undotted note tied to a next line in another key, a line rest of `LineRest.MIN_SS`, and an offset to the right of several staff spaces. The note stands its whole offset right of where spacing put it, and the tie is at least `TieLayout.MIN_HALF_WIDTH_SS` wide. Assert also that the line overflows.

**Result:** Some lines are too full for the staff and end with a warning of the next line's key. The app draws the barline of that warning after the last note, so the barline moves when the note moves. When a file moved such a note to the right, and the note was tied to the next line, the app moved the note back as if the barline stood still. It changed the stored offset and reported a tie with no room. Now the layout records whether the place where a tie leaves the line stands still or moves with the music (`LineEndAnchor`, in its own file), and the note is held back only where that place stands still. On such a line, the note now stands where the file puts it, its offset is not changed, and nothing is reported. A line that fits the staff acts as before. The new test covers this case. No test or compile has run yet; the IDE inspections show no error in the changed files.

## ✅ Fix 3: Record what held a note back where the note is held back

**Agent:** opus, medium

**Guides:** `guides/subsystems/line-layout.md`, `guides/subsystems/change-report.md`.

**What is wrong:** `HorizontalNudges` keeps the limited offset of a column in one map, and what could limit it to the right and to the left in two more. `OpeningNoteOffsetLimits` decides again whether a note was limited. It then calls `limitCause`, which finds the cause from the sign of the stored offset, and throws when the maps do not agree.

**Change:**

- Replace the map of next columns and the parameters of `link` with one private record for a link: the left column, the right column and the `Cause`.
- Where a column is held back (`keepRoomForBrokenTies`, `limitFacingPair`, `keepApart`), record the cause together with the limited offset, in one entry, and only when the limit really shortened the offset. The cause of a broken tie is `TIE`. The cause between two columns is that of their link.
- Delete `rightwardCauses`, `leftwardCauses` and `limitCause`.
- `HorizontalNudges` gives, in line order, the notes that it held back, each with its limited offset and its cause.
- `OpeningNoteOffsetLimits.limitedOffsets` keeps only `ROUNDING_SLACK_SS`: it leaves out a note whose limited offset is within that of the stored one.

**Tests:** none here. Fix 15 tests the cause.

**Result:** When a file moves a beamed or tied note too far, the app draws the note closer and tells the user whether a beam or a tie was the reason. Before, the code stored only the final place of each note. It worked out afterwards, from other tables, whether the note was held back and why, and it stopped with an error if the tables did not agree. Now the step that holds a note back records the new place and the reason together, so the two cannot disagree. The list of held-back notes comes straight from those records, and the code that opens a file only leaves out the differences that come from rounding in the file. The user sees no difference in the notes or in the Messages panel. No test and no compile was run. The inspections of the IDE found nothing in the two changed files.

Two details go past the section. The code no longer groups the links into chains: it goes through all the links of the line in order, which settles each note after the note that it depends on, as before. The record of a place is also kept for each note that was not held back, with no reason, because the layout must remember the offset that it used when the song is edited later.

## ✅ Fix 4: Decide in one place which notes a limit can touch

**Agent:** opus, medium

Uses the links of Fix 3.

**What is wrong:** `OpeningNoteOffsetLimits.hasNudgedLinkedNote` walks the beams and ties of a line a second time, to skip the layout of a line with no moved note. It reads both notes of each tie, so an offset on one line causes a needless layout of the neighboring line. A new kind of limited note that is missing there would never be corrected when a file opens.

**Change:**

- Add to `HorizontalNudges` a static query on a `Line`: whether it holds a note with an offset that these limits can touch. It counts the beam members, and of each tie only the notes that the line holds (`holdsAnchor()`, `holdsEnd()`).
- The query and the code that links the columns read one enumeration of those notes.
- `OpeningNoteOffsetLimits` calls the query. Delete `hasNudgedLinkedNote`.
- At the early return in `limitedOffsets`, write the reason as an ordinary comment: only a moved beam member or tied note can be limited, so a line with none needs no layout.

**Tests:** none. The result for the user does not change.

**Result:** When a song opens, the app looks for beamed and tied notes that the file moved too far. It lays out a line for this only when the line has a moved note in a beam or a tie. Before, the code for this quick check had its own list of those notes, separate from the list that the layout uses to keep the notes apart. It also counted a tied note that stands on the neighboring line, so one moved note could cause a layout of two lines. Now one list (`HorizontalNudges.joinedNotes`) gives the notes of each beam and tie that stand on the line, and both the quick check (`hasNudgedJoinedNote`) and the step that keeps the notes apart read it. If a later change adds another kind of joined notes to that list, the check at opening includes it with no other change. The step that keeps room for a tie at a line break still goes through the ties itself, because it needs to know which end of the tie is open. The notes that it can hold back are all in the list. The user sees no difference. No test and no compile was run. The inspections of the IDE found nothing in the two changed files.

## ✅ Fix 5: Keep the side of a tie in its layout

**Agent:** sonnet, medium

**Guides:** `guides/subsystems/ties.md`, `guides/subsystems/line-layout.md`.

**What is wrong:** `TieLayout.of` computes the side of the notes that the tie is on, and does not keep it. `outwardThicknessSs` asks the tie in the song again, on each repaint also, where the answer changes nothing.

**Change:**

- `TieLayout` holds the side as a `Direction` field, set by `of`, and answers it from `side()`.
- `outerCurve()` reads the field. `lensSs()` passes the plain `MID_THICKNESS_SS`, because the shape is the same for either sign.
- `NoteAttachedStacker.seedTieBounds` passes `tieLayout.side()`.
- The helper `layOutTie` in `layout/TieLayoutTest` reads `layout.side()`. So does the accent test in that class.

**Result:** A tie is drawn above or below its notes. Before, the layout worked out the side, did not keep it, and asked the song again each time the tie was drawn or space was reserved for it. Now the layout keeps the side it was built with (`TieLayout.side()`), and the drawing, the space above and below the staff and the two tests read it. The painted shape needs no side, because it is the same for either sign. The user sees no difference. No test and no compile was run. The IDE inspections found no error in the three changed files.

## ✅ Fix 13: Work out where an end of a tie attaches in one place

**Agent:** sonnet, medium

**What is wrong:** `TieLayout.of`, `maxAnchorXSs` and `minEndXSs` each work out the seat, the attachment and the X of an end. If one changes without the others, a tie no longer keeps its least width.

**Change:** one private method gives the X of an end from the placement, the column of its note and the `SpanEnd`. All three call it.

**Tests:** none. The existing tests cover it.

**Result:** The app needs to know where an end of a tie touches its note in two cases: when it draws the tie, and when it limits how far a file can move a tied note. Before, three places in the code each worked this out in the same steps, so a change to one could leave the other two behind, and a moved tie could then become too short. Now one step works it out and all three use it. Ties look the same as before. No test and no compile was run. The inspections of the IDE found nothing in the changed file.

## ✅ Fix 16: Raise the tie of a dotted note as LilyPond does

**Agent:** opus, medium

**Guides:** `guides/subsystems/ties.md`, `guides/conventions/spatial-units.md`.

**What is wrong:** when the first of two tied notes is dotted and on a line, and the tie is above, the tie passes over the dot. `TieLayout.seatSs` puts its ends 0.75 above the center of the note, on every line. That is too low. The user saw it for a note on the middle line and on the line above it.

**The rule:** the tie of a dotted note on a line is drawn where the tie of an undotted note in the space of the dot is drawn. The dot is in the space above the line (`DotGeometry.dotRowSp`). So the seat is `Staff.HALF_SPACE_SS` plus the seat of that space.

| Staff position of the dotted note | Seat from the rule | Measured in LilyPond 2.26 |
|---|---|---|
| -10, -8, -6 (ledger lines above) | 1.0 | 1.0 at every width |
| -4 (top line) | 1.0 | 1.0 at every width |
| -2 | 1.225 | 1.0 at every width |
| 0 and 2 | 1.225 | 1.19 to 1.225 up to a width of 6.6, and 1.0 from 7.6 |
| 4 (bottom line) | 1.225 | 1.225 up to a width of 6.6, and 1.0 from 7.6 |
| 6 (first ledger line below) | 1.225 | 1.0 at every width |
| 8, 10, 12 | 1.0 | 1.0 at every width |

The measurement is `Tie.control-points` of a dotted quarter note tied to a quarter note, both stems down, at widths from 3.3 to 28.6 staff spaces. A half note and a double dot gave the same seats where they were measured. The first and last ends are 0.2 from the centers of the noteheads.

**Where the app keeps its own height:** at -2, 6, and for a wide tie at -2, 0, 2 and 4, a seat of 1.0 puts both ends of the tie exactly on a staff line. The app never does that: Fix 7 makes it a promise. The app already differs from LilyPond in the same way for an undotted note in the space just inside an outer line. The seat therefore does not change with the width, as for every other tie in the app. A very wide tie has the seat of the table.

**What does not change:**

- A tie below the note, a dotted note in a space, and the part of a tie that enters the next line keep the undotted seat. LilyPond gives a dotted note in a space the seat of an undotted one.
- With stems in opposite directions, the dot still comes before the rule for opposed stems, so a dotted note there has the seat of the table when its tie is above.
- The arc rises from the new ends by the rule that the code has.

**Change:**

- In `seatSs`, compute the seat of a space in one place, for a note in a space and for the dot of a note on a line. Delete `DOT_ROW_NUDGE_SS`.
- The row of the dot of a note at `StaffPosition.MIN` is outside the range of `StaffPosition`, and its constructor throws. Compute the seat of the space without a `StaffPosition` for a row outside the range.
- Correct the comment about the note in the space just inside an outer line, which must cover the dotted case also. Say in a comment why the seat differs from LilyPond where the table does.
- In `plans/design-pass-register.md`, *Settled promises → Ties*, add: "A tie above a dotted note on a line is drawn where the tie of an undotted note in the space of the dot is drawn, as in LilyPond, and its ends are never on a staff line." Keep the promise about opposed stems, which this agrees with.

**Tests, in `layout/TieLayoutTest`:**

- Add dotted rows to the LilyPond table: every position on a line, both stems down, with the seats of the table above. The ends attach at the centers of the noteheads. State in the Javadoc of the test that the corpus gives 1.0 where that puts the ends on a staff line, and that the app gives 1.225 there.
- Add rows where the dot changes nothing: a dotted note on a line with the tie below, and a dotted note in a space with the tie on either side.
- Add a test that the part of a tie that enters the next line has the undotted seat when its first note is dotted.
- Run `testTheMiddleAndTheEndsOfATieTouchNoStaffLine` for dotted first notes also, ledger lines included.

**The user must look at the result:** see *Final check*.

**Result:** When the first of two tied notes was dotted and on a line, and the tie was above, the ends of the tie stood 0.75 staff space above the center of the note, and the tie ran too close to the dot. The ends now stand 1.0 or 1.225 above it, as the table says, so the tie passes higher over the dot and no end is on a staff line. The app finds this height from the space that the dot is in, by the same calculation as for an undotted note in that space. Ties below the note, ties of dotted notes in a space, and the part of a tie that enters the next line stay where they were. The tests hold the LilyPond heights for dotted notes, and check that the part that enters a line ignores the dot. The test that no tie touches a staff line now also covers dotted notes. It covers ledger lines for undotted notes too, which the section did not ask for, because one list of cases then serves both. `StaffPosition.isStaffLine` had no other caller and is deleted. No test or compile has run yet; the IDE inspections show no error in the two changed layout files.

## ✅ Fix 6: Name the factory of a bow for what it builds

**Agent:** haiku, low

**What is wrong:** `BezierBow.slur` promises a slur. The app draws none, and the one production caller builds a tie.

**Change:** rename `BezierBow.slur` to `BezierBow.shapedBy`. `SlurShape` keeps its name. The callers are `TieLayout.of` and the helper `bowOfWidth` in `shape/BezierBowTest`. A rename changes Markdown: restore every file under `plans/`.

**Result:** The factory of a bow is now named `BezierBow.shapedBy`, not `slur`. The name no longer claims that the app draws a slur, which it does not; the one production caller, `TieLayout.of`, builds a tie. Its two callers were updated: `TieLayout.java` line 131 and `BezierBowTest.bowOfWidth` at line 73 of the test. The renamed method is at `src/main/java/songscribe/shape/BezierBow.java` line 84. I made the rename by editing the three sites, not with the IDE rename tool, so no Markdown under `plans/` was touched and nothing there needed restoring. The `plans/design-pass-18i1/findings-3.md` lines that still say `BezierBow.slur` are a record of the earlier decision and were left as they are.

## ✅ Fix 25: Name the numbers of the growth law

**Agent:** sonnet, medium

**What is wrong:** `TieLayout.SHAPE` is built from three unnamed positional numbers, and a swap of the first two compiles. The third is no setting of a tie: LilyPond fixes `max_fraction = 1.0 / 3.1` inside `get_slur_indent_height` in `lily/bezier-bow.cc`, for every bow.

**Change:**

- In `BezierBow.SlurShape`, make `MAX_INDENT_FRACTION = 1.0 / 3.1` a private constant, and remove the component `maxIndentFraction` with its `@param`. The constant's Javadoc names `max_fraction` of `bezier-bow.cc` as its source, and says that it is the indent of a narrow bow as a part of its width.
- In `TieLayout`, add the private constants `HEIGHT_LIMIT_SS = 1.0` and `HEIGHT_RATIO = 0.333`. The Javadoc of each names its source, `height-limit` and `ratio` in the `details` of `Tie` in `scm/define-grobs.scm`. Build `SHAPE` from them, and delete the comment above it.
- In `shape/BezierBowTest`, build the shape from two values. The test of a narrow bow expects LilyPond's 1 / 3.1, stated as a corpus value with its source.

**Result:** Before, the curve of a tie was set by three bare numbers in one call, and two of them could be swapped without a compile error. The third, how far the control points of a short bow sit in from its ends (1 / 3.1 of its width), is fixed by LilyPond for every bow, so it is now a constant of the bow and no longer something a tie passes in. The two numbers that do belong to the tie, the greatest height and the height-to-width ratio, are now named and cite their LilyPond settings. The test of a short bow now expects LilyPond's value instead of one it chose. No tie is drawn differently. The unit test classes for this (`BezierBowTest`, `TieLayoutTest`) are already in *Final check*.

## ✅ Fix 10: State the indent of a wide bow

**Agent:** haiku, low

**Change:** add to the `@param heightLimitSs` of `BezierBow.SlurShape`: "The indent of a wide bow approaches twice this value." `BezierBowTest.testAWideBowApproachesItsHeightLimitFromBelow` already asserts it and stays.

**Result:** The `@param heightLimitSs` of `BezierBow.SlurShape` now says that the indent of a wide bow approaches twice that value. Before, a caller could read only the height limit and not know the indent. The test `BezierBowTest.testAWideBowApproachesItsHeightLimitFromBelow` already asserts this and is unchanged. The final check ran `BezierBowTest`: 5 passed, none failed.

## ✅ Fix 7: Promise that a tie touches no staff line

**Agent:** sonnet, low

Comes after Fix 16, which makes the promise true for dotted notes.

**Change:**

- Add to the Javadoc of `TieLayout.of`: `@invariant neither the middle of the tie nor either end touches a staff line`.
- Delete the Javadoc comment of `TieLayoutTest.testTheMiddleAndTheEndsOfATieTouchNoStaffLine`, which holds the promise today.
- In `plans/design-pass-18i1/record.md`, list under *Domain promises decided*:
  - neither the middle of a tie nor either end touches a staff line;
  - two tied notes on a line keep at least the smallest gap between two notes, whatever offset a file holds;
  - the part of a tie at a line break keeps at least 0.5 staff space, whatever offset a file holds, on a line that fits;
  - a tie above a dotted note on a line is drawn where the tie of an undotted note in the space of the dot is drawn.

**Result:** Only a comment on a test said that a tie touches no staff line. The description of the method that lays out a tie now promises it, so a later change to the tie layout must keep it, and the comment on the test is gone. The record of the design pass lists this promise and the three others about ties. The app draws ties as before. No test or compile ran.

## ✅ Fix 8: Name the gap of a tie where it is promised

**Agent:** sonnet, low

**What is wrong:** two tests read `TieLayout.NOTE_HEAD_GAP_SS`, and no Javadoc of a member names it.

**Change:**

- Add to the Javadoc of `TieLayout.of`: each end that is on a note keeps `{@value #NOTE_HEAD_GAP_SS}` staff space from the part of the notehead that it attaches to.
- Add to the Javadoc of `LineCrossingLimits.forTies`: on a line that draws no cautionary, a tie stops `{@value TieLayout#NOTE_HEAD_GAP_SS}` staff space before the end of the line.

**Result:** Two tests rely on the small space that a tie leaves before a notehead or before the end of a line, but no method's documentation stated it. The documentation of both methods now states it, with the value taken from the constant. The second statement is in the description of the argument for the warning of the next key, because it applies when there is none. Nothing in how the app acts changed. No test or compile was run.

## ✅ Fix 9: Promise that a saved limit is not limited again

**Agent:** sonnet, low

**Change:** add to the Javadoc of `NoteOffsetLimits.limitedOffsets`: "An offset that a save wrote at the limit is not limited again, although the file rounds it. A song would otherwise open modified every time." Shorten the comment on `OpeningNoteOffsetLimits.ROUNDING_SLACK_SS` to what the contract does not say: how far `MusicXmlUnits.ssAsTenths` can round an offset. Fix 15 tests the promise.

**Result:** Before, only a comment inside the code said that a note saved exactly at its limit is left alone when the song opens again, so nothing told a person changing this part of the app that they must keep it that way. The description of `limitedOffsets` now promises it, and the comment only says how much saving a file can round a note's offset. The app behaves as before. Without the promise, a change could make a song open as modified every time.

## ✅ Fix 11: Say which way `Direction.sign()` is positive

**Agent:** haiku, low

**Change:** give `Direction.sign()` this Javadoc: "+1 for up, the sign in pitch and in a space where Y grows upward. Layout space takes {@link #ySign()}."

**Result:** `Direction.sign()` had no Javadoc, so a caller could not tell which way its sign runs. It now says that +1 is up, the sign used in pitch and in any space where Y grows upward, and it points to `ySign()` for layout space, where Y grows downward. The code is unchanged. File: `src/main/java/songscribe/dom/Direction.java`, line 43.

## ✅ Fix 12: Correct five descriptions

**Agent:** sonnet, low

- **`TieRenderer.determineTieColor`:** the Javadoc leaves out that a selected tie has its own color. Replace it with the reason for the order: the color of a note comes before the tie's own, so that a selected range of notes colors the ties inside it.
- **The debug line in `TieLayout.of`:** `apexPos` is the height of the control points. Multiply the rise by `BezierBow.APEX_RISE_FRACTION`, so that it is the top of the curve.
- **The class Javadoc of `OpeningNoteOffsetLimits`:** do not name `HorizontalNudges`, which is package-private. Say that these are the limits that the view applies when it lays a line out as its song opens, with Latin lyrics in the song's lyrics font.
- **`BezierBow.APEX_RISE_FRACTION`:** keep "The part of the rise that the curve reaches at its middle" in the Javadoc, and move the arithmetic to an ordinary comment.
- **`HorizontalNudges.apply`:** delete the `@effects` tag, and keep the sentence that starts "Call it once".

**Result:** All five are corrected. The note on the tie color now says why a note's color wins over the tie's own. The tie debug log reported the height of the curve's control points as its top, and now reports the top of the curve itself, so the figure matches what is drawn. The description of the opening note limits no longer names a class that readers outside its package cannot use. The arithmetic behind the curve's top fraction is now an ordinary comment below its description. The method that moves the note columns keeps only the instruction to call it once. Nothing the user sees or hears changes.

## ✅ Fix 17: Test the thickness of the painted shape

**Agent:** sonnet, low

**What is wrong:** `BezierBowTest.testALensHoldsWhatLiesBetweenTheTwoShiftedCurves` passes for a shape that is too thin. `BezierBow.lensSs` promises the path between the bow with its rise shifted by the given amount and by its negative.

**Change:** assert also that the points `PROBE_SS` inside the inner edge and inside the outer edge, at the middle, are in the shape. Run the test for a bow that arches up and one that arches down.

**Result:** the test of the painted tie shape checked only its middle line and two points outside it, so a shape thinner than promised passed. It now also checks that points just within both edges belong to the shape, for a bow that arches up and for one that arches down. A shape that is too thin now fails the test.

## ✅ Fix 18: Test where a tie between opposed stems attaches

**Agent:** sonnet, low

**What is wrong:** `TieLayoutTest.testATieWithOpposedStemsSeatsAtTheSidesOfTheNoteheadsBeyondTheStaff` checks only the height of the ends.

**Change:** assert also the X of both ends. Each is `TieLayout.NOTE_HEAD_GAP_SS` from the side of its notehead that faces the other note. Share the assertion with the LilyPond seat test.

**Result:** Before, the test for a tie between opposed stems checked only how high its ends sit, so a tie that started or stopped at the wrong place from left to right still passed. It now also checks that each end is the standard gap from the side of its notehead that faces the other note. It uses the same check as the comparison with LilyPond, which also covers ends that attach over the center of a notehead. Nothing in the app changes. The test is not yet run.

## ✅ Fix 19: Take every expected value of the seat table from LilyPond

**Agent:** sonnet, medium

Uses the dotted rows of Fix 16.

**What is wrong:** in `TieLayoutTest`, the seat test computes the attachment with the comparison that `TieLayout.Attachment.at` uses. Its Javadoc announces four differences from LilyPond and gives three. Nothing keeps the table complete.

**Change:**

- Give `SeatCase` the attachment, at the sides or at the centers, as a stated value. In LilyPond, a tie with a seat of 0.5 or 0.225 attaches at the sides, and every tie with a larger seat attaches at the centers. The test derives nothing from the seat.
- In the Javadoc, count the differences from LilyPond that it lists, with that of Fix 16, and state the attachment as a fact of the corpus.
- Assert that the undotted rows hold every position of `staffPositions()` that is not a ledger line, for each of the two stem directions. Assert that the dotted rows with both stems down hold every position on a line.

**Result:** The test of the tie heights worked out, from each expected height, whether the ends of the tie belong at the sides or at the centers of the noteheads, by the same comparison that the app uses, so a wrong comparison in the app would have passed. Each row of the table now states both as facts from LilyPond. Two new tests fail if the table loses a position: one for undotted notes off the ledger lines, with stems up and with stems down, and one for dotted notes on every line with the tie above. The description of the test now states where the ends attach. It already counted four differences from LilyPond and listed four, after Fix 16, so the count is unchanged; in the fourth, the positions where LilyPond lowers a wide tie are now given as 0 to 4, as the table of Fix 16 shows, not -2 to 4. No test has run yet.

## ✅ Fix 14: Test what a limit on a moved note promises

**Agent:** opus, medium

Uses the test of Fix 1.

**What is wrong:** `HorizontalNudgesTest` checks only that linked notes stand at least the smallest gap apart. Code that ignored every large offset would pass. `BeamLayoutTest` tests the same contract, more exactly, but only inside one beam. Nothing checks the least width of a broken tie, or the limit of two notes that move toward each other by unequal offsets.

**Change:**

- Move the cases of `BeamLayoutTest.testANudgeThatWouldCrossAnotherMemberLeavesTheMinimumGap`, and `testANudgeThatKeepsTheMinimumGapMovesTheNoteByAllOfIt`, into `HorizontalNudgesTest`. Make one table there, with rows for beam links, tie links and both. Each row asserts that a closed gap is exactly `HorizontalSpacingCalculator.calculateMinimumColumnSpacingSs`, and that every note that is not limited stands at the X from spacing plus its own offset.
- Keep in `BeamLayoutTest` one test that the stems of a beam stay in order when a file moves its notes past each other.
- Add a pair that moves toward each other by unequal offsets. The distances that the two notes moved have the ratio of their offsets, and the pair ends at the smallest gap.
- Add a row for the part of a tie that leaves a line and one for the part that enters it, on a line that fits. Move the note far toward the break. The drawn part is `TieLayout.MIN_HALF_WIDTH_SS` wide. Put them beside the test of Fix 1.

**Result:** When a file moves a beamed or tied note too far, the app stops the note at the smallest gap from its neighbor. The test of this checked only that the notes were not too close, so it would have passed if the app had ignored the move. Now one table of seven moves runs for three notes in a beam, three tied notes, and a beam whose last note is tied to the next note. It checks that a note with room moves by its whole offset, and that a note without room stops at exactly the smallest gap. Two notes moved past each other by offsets of 3 to 1 must share the room between them 3 to 1 and end at the smallest gap. A note moved far toward the line break must leave its part of the tie at exactly the least width, at the end of one line and at the start of the next. The beam test keeps only the order of the stems. Two of the old cases did not move as separate rows. "The last note onto the first" is the same limit as the last note moved past the others, and "past each other" by equal offsets is covered by the unequal offsets. The table has three notes, not the four of the old test, because three already hold a chain of links and the change from a beam to a tie. No test or compile has run yet; the IDE inspections show no error in the two changed files.

## ✅ Fix 15: Test the moved notes of a file in one class

**Agent:** sonnet, medium

Uses the contract of Fix 9 and protects the structure of Fix 3.

**What is wrong:** `io/musicxml/TiedNoteOffsetReadTest` and `io/musicxml/BeamedNoteOffsetReadTest` repeat one test with different notes. Only the first checks that opening the file again changes nothing. No test has a note that a beam and a tie both limit.

**Change:** merge both into `io/musicxml/NoteOffsetReadTest`, and delete the two classes. One table gives the song, the moved note, the direction of the move and the expected `ChangeReason`.

- Rows: the first beamed note, and the four tied notes of `TiedNoteOffsetReadTest`.
- Two more rows use a note that ends a beam and is tied to the next note. Moved left, it reports `BEAMED_NOTE_TOO_CLOSE`. Moved right, it reports `TIED_NOTE_NO_ROOM`.
- For an offset that is too large, each row asserts all that `TiedNoteOffsetReadTest` asserts today, the second opening included.
- For a small offset, each row asserts that it is kept and not reported.

In `plans/design-pass-18i1/record.md`, name the new class in place of the two old ones.

**Result:** before, two test classes checked, each for its own notes, what happens when a file holds a note that was moved too far sideways. Only the tied notes were checked for a second opening, and no note was held by both a beam and a tie. Now one class has one table of seven notes. Every note is checked twice: moved too far, it is put where it is drawn, reported with the right reason, and not reported again after a save and a second opening; moved a little, it is kept and not reported. The two new rows show that a note between a beam and a tie reports the one on the side it was moved toward. One departure: the first beamed note is now moved by the whole line width, like the others, not by twice the distance to the next note.

## ✅ Fix 20: Give pass 18n the tests and the contract of marks over a tie

**Agent:** sonnet, low

This fix includes finding 27. It changes only `plans/design-pass-18i1/record.md`, because pass 18n owns `NoteAttachedStacker`. Change no Java.

**Change:** extend the entry for pass 18n under *Findings raised* with these points:

- the fermata test and the accent test of `TieLayoutTest` move to a new `NoteAttachedStackerTest`;
- the contract of `NoteAttachedStacker` states that a mark clears the tie of its note by its padding;
- a staccato and a trill clear a tie by the same rule and have no test, so each gets rows;
- the contract states that a tie reserves its painted ink, the outline included, which is `TieLayout.OUTLINE_THICKNESS_SS / 2` past `outerCurve()`. The moved rows measure from that edge. A mark over a tie then stands 0.025 staff space farther away, so the visual gate of pass 18n covers it.

**Result:** The notes for the later pass 18n only said that a test of the tie code also checks that a fermata and an accent stay clear of a tie. They now list the work: move those two checks to their own tests, add the same checks for a staccato and a trill, and promise in writing that a mark keeps its distance from the painted tie, its outline included. Nothing in the app changes now. When pass 18n does this, a mark over a tie will move 0.025 staff space farther away. The entry also says that pass 18n must change the space the tie reserves, not only describe it, because the move of the mark follows only from that change.

## ✅ Fix 21: Keep only the wiring in the end-to-end test of a melisma

**Agent:** sonnet, low

**Guides:** `guides/conventions/testing-e2e.md`.

**What is wrong:** `LyricEditorTest.testAnUnderscoreOnTheLastNoteCrossesTheBreakAndIsDrawnFromWhereTheContinuedTieStarts` compares the start of the melisma line with the start of the tie. `LineCrossingLimitsTest.testATieAndAMelismaThatEnterALineStartTheHeaderGapPastItsHeader` proves that position.

**Change:** keep the check that exactly one melisma line enters the second line. Delete the check of the tie layouts and the comparison of X. Rename the test to `testAnUnderscoreOnTheLastNoteDrawsAMelismaOnTheNextLine`.

**Result:** Before, the test also checked that the tie continues on the second line, and that the melisma line starts at the same X as that tie. Now it checks only that exactly one melisma line enters the second line, plus the earlier check of the lyric mark on the first note of that line. A change to the position of the start now fails only the unit test of `LineCrossingLimits`. The test has its new name, also in `plans/design-pass-register.md`. The end-to-end test was not run.

## ✅ Fix 22: Delete the references to two tests that do not exist

**Agent:** haiku, low

**Change:** in `layout/stacking/NoteAttachedStacker`, delete "Asserted in ShapeProfileTest." from the comment above `ACCENT_PROFILE_ABOVE`, and "Derived and asserted in AccentOverStaccatoTest." from the comment above `STACCATO_RESERVE_PROFILE_ABOVE`.

**Result:** The two comments above `ACCENT_PROFILE_ABOVE` and `STACCATO_RESERVE_PROFILE_ABOVE` in `NoteAttachedStacker` named tests that do not exist. Both references are removed, so the comments no longer point a reader at a missing test. The staccato comment lost its final line entirely, because that line held only the deleted sentence. No code changed, and no import changed.

## ✅ Fix 23: List `TieLayout` in the guides

**Agent:** haiku, low

**Guides:** `guides/conventions/guides.md`.

**Change:** add `TieLayout` to the membership of `guides/subsystems/ties.md` and of `guides/subsystems/line-layout.md`, and to the `layout` line of the *Reviewed* list in `plans/design-pass-register.md`. Do not add `BezierBow` to `ties.md`: it is a general curve. In `plans/design-pass-18i1/record.md`, delete the entry of *Findings raised* that asks for these additions.

**Result:** `TieLayout` now appears in the membership lists of `guides/subsystems/ties.md` and `guides/subsystems/line-layout.md`, and in the *Reviewed* `layout` line of `plans/design-pass-register.md`, in alphabetical order there. `BezierBow` was not added to `ties.md`, as the section says. The *Findings raised* entry asking for these additions is deleted from `plans/design-pass-18i1/record.md`. No Java or test changed, so no compile or test ran.

## ✅ Fix 2: Tell pass 18j to compute the end of the line once

**Agent:** haiku, low

`LayoutEngine` computes the place of the cautionary and the limits of the ties before the offsets, and again after them. Pass 18j owns that code. Change no Java.

**Change:** in `plans/design-pass-register.md`, add to the entry for pass 18j about the one placing operation: "The operation computes the place of the cautionary and the `LineCrossingLimits` of the ties once. The limit of the offsets and `TieLayout.of` read the same values, and no step of a layout must run before or after `HorizontalNudges.apply`."

**Result:** The entry for pass 18j about the one placing operation in `plans/design-pass-register.md` now says that the operation computes the place of the cautionary and the tie limits once, and that the offset limit and `TieLayout.of` read the same values. No step of a layout may run before or after `HorizontalNudges.apply`. No Java changed, so the app draws exactly as before. No compile or test ran.

## ✅ Final check

**Agent:** opus, medium

**Compile:** `./scripts/compile.sh --test`.

**Unit tests:** `./scripts/test.sh HorizontalNudgesTest BeamLayoutTest NoteOffsetReadTest TieLayoutTest BezierBowTest LineCrossingLimitsTest CautionaryKeySignatureTest HorizontalSpacingCalculatorTest LyricLayoutBuilderTest LayoutEngineTest`.

**End-to-end test:** `./scripts/test.sh e2e LyricEditorTest.testAnUnderscoreOnTheLastNoteDrawsAMelismaOnTheNextLine`. The reason is *New or changed*: Fix 21 changes it. No other fix changes a step of an end-to-end test.

**The user looks at dotted ties, in the app, after Fix 16.** Write one temporary song with the app's own writer, `MusicXmlWriter`, outside the repository, because the app opens only files that it wrote. Do not commit it. Ask the user before you run the app. Every first note is a dotted quarter note tied to a quarter note, unless a line says otherwise. The song has these lines:

1. Stems down, one pair on each line of the staff: positions -4, -2, 0, 2 and 4.
2. The pairs of line 1 without the dots, for comparison.
3. Stems down on ledger lines: positions -10, -8, -6, 6, 8 and 12.
4. Ties that the fix must not change: stems up at 0 and -2, with the tie below, and stems down at -1 and 1, in a space.
5. Stems in opposite directions at 0, -2 and -6, and a double-dotted note at 0 and -2 with stems down.
6. One dotted note at 0, tied to the first note of the next line. The tie runs to the end of the staff, so it is very wide.
7. One dotted note at -2, tied in the same way to an eighth line.

The user looks for this:

- The tie passes clearly over the dot, at 0 and -2 above all, and does not look too far from its notes.
- No end of a tie is on a staff line, and no tie lies along one. Look closely at -2, at 6 and at the two very wide ties, where LilyPond itself puts the ends on a staff line and the app does not.
- The ties of line 4 look as they did.
- The part of a tie that enters a line starts at the undotted height, with no jump that looks wrong beside the part before it.

**Result:** both source trees compile, and the ten unit test classes ran together. Nine passed. All 14 cases of `NoteOffsetReadTest`, the class that Fix 15 added, failed before they checked anything: the test moved a note that was already in a song, and a song allows that only as an edit. The test now moves the note in an edit. The cases and what they check are the same. `NoteOffsetReadTest` then ran alone, and its 14 cases passed. No production code changed in this check. The end-to-end test then passed on its first run, in the main session. The user has not yet looked at the dotted ties.
