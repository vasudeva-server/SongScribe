# Check fixes

- **Status:** Fixed
- **Scope:** `/check` with no arguments. The commits of `design-pass-34` since `develop` (`develop...HEAD`, HEAD `e52e4eac2`).
- **Diagnosis agent:** a57a0b129da8ed2df
- **Confirming agent:** a3c01c65a119ee73c

**Terms.** An *ending* is the pair of brackets "1." and "2." over a repeated passage. Its *anchor* is
the element it starts on. Its *split* is the closing repeat between the two brackets. Its *end* is its
last element. Its *end bar* is the bar where the second bracket stops. An *empty barline* is a barline
in a MusicXML file with bar style `none`, which draws nothing. The song's *final bar* is the one the app
keeps at the end of the song. *Non-content* elements are breath marks, grace notes and key changes
(`ElementType.isNonContentElement`).

**For every fix.** Read `.claude/rules/ide.md` and follow it. Before you change a Javadoc, read
`.claude/rules/contracts.md`. Before you change a test, read `guides/conventions/testing-common.md` and
`guides/conventions/testing-unit.md`. Do not compile and do not run tests: the final check does both. Run
`ide_optimize_imports` on each Java file you changed.

## ✅ Fix 1: Give `Ending` the rule for which elements an ending over a selection covers

**Agent:** opus, medium

This joins findings 1 and 2. Read `guides/subsystems/span-invalidation.md` and
`guides/subsystems/selection.md`.

**What is wrong.** `RangeQueries.firstSecondEnding` takes the first and last selected elements as the
anchor and the end, and looks exactly one element ahead for the final bar. So:

- a selection that starts or stops on a non-content element is refused, and the menu command is not
  available. For example, the last note has a breath mark, a single barline follows, and the user drags
  over the breath mark too;
- a selection that stops on a last note with a breath mark before the final bar makes an ending that ends
  on the note. Without the breath mark it ends on the final bar.

**The change in `src/main/java/songscribe/dom/Ending.java`:**

- Add a public static factory `spanningContentOf(Line line, ElementRange selected)` that returns
  `Spanning<Ending>`. It does this:
  1. Narrow `selected` to its first and last element that is not non-content. Use
     `StaffElementRun.firstIndexFrom` and `StaffElementRun.lastIndexBefore`, not new loops, and stay inside
     `selected`.
  2. When `selected` holds only non-content elements, answer `Spanning.Refused` with
     `ChangeReason.General.ENDING_NOT_VALID` and `Spanning.Cause.RANGE`, through the private `refused`.
     Do not make a stand-in range.
  3. Move the start onto the opening bar with the private `openingElementIndex`.
  4. When the end is a note or a rest, and the bar that `endBarIndexOf` finds is the song's final bar
     (`Line.isTerminalAt`), move the end onto that bar.
  5. Delegate to `spanning(Line, ElementRange)`.
- Its contract holds these promises, in these words or closer ones:
  - The ending covers the selection without the breath marks, grace notes and key changes at its two ends.
  - It starts on the single barline in front of the first note or rest, when one stands there.
  - It ends on the song's final bar when nothing but a breath mark stands between that bar and the last
    selected note or rest, because a selection of several elements never reaches the final bar.
  - A selection of only breath marks, grace notes and key changes is refused with `ENDING_NOT_VALID` and
    `Cause.RANGE`. Every other refusal is that of `spanning`.
- Delete the public static `openingElementIndex(Line, int)` with its Javadoc. Its one caller outside
  `Ending` goes away below. `getOpeningElementIndex` calls the private form with the line's elements.
- Rewrite the Javadoc of `getOpeningElementIndex`. Keep only the promise that asking for the opening
  element of the opening element gives the same element. Do not name the editor or the layout.
- The class Javadoc says that `spanning` is the one way to make an ending for a line. Make it true of both
  factories: each ending is judged by `spanning`, also one that `spanningContentOf` makes.

**The change in `src/main/java/songscribe/ui/selection/RangeQueries.java`:** `firstSecondEnding` becomes
one line that delegates to `Ending.spanningContentOf` with the line and range of the selection. Delete its
Javadoc. `MusicEditOperations` does not change.

**Tests.** Move the record `EndingSelectionCase`, the table `endingSelectionCases` and its test from
`src/test/java/songscribe/ui/selection/RangeQueriesTest.java` to
`src/test/java/songscribe/dom/EndingTest.java`, and call `Ending.spanningContentOf`. A refused row expects
the constant `NOT_VALID` of `EndingTest`, not only the type `Refused`. Leave no copy in `RangeQueriesTest`.
Add these rows. The notation is that of `SongFactory.compactSong`, and the ranges are element indices:

| Case | Line | Selected | Ending |
|---|---|---|---|
| stops on a breath mark before a single barline | `3 :\| 3 B \| 3` | 0–3 | 0–2 |
| stops on a note whose breath mark stands before the final bar | `3 :\| 3 B F` | 0–2 | 0–4 |
| stops on the breath mark before the final bar | `3 :\| 3 B F` | 0–3 | 0–4 |
| stops on a grace note | `3 :\| 3 g4 3` | 0–3 | 0–2 |
| stops on a key change | `3 :\| 3 \| K:ONE_FLAT 3` | 0–4 | 0–3 |
| starts on a grace note | `3 g4 3 :\| 3` | 1–4 | 2–4 |
| starts on a key change behind a single barline | `3 \| K:ONE_FLAT 3 :\| 3` | 2–5 | 1–5 |
| holds only a breath mark | `3 B 3` | 1–1 | refused |
| holds only a grace note | `3 g4 3` | 1–1 | refused |
| holds only a key change | `3 \| K:ONE_FLAT 3` | 2–2 | refused |

The backslashes only escape the table.

**Result:** Before, the command that adds a first and second ending used the first and last selected
elements as they were. When the user dragged over a breath mark, a grace note or a key change at either end
of the passage, the command was not available. Now those marks at the ends of the selection are ignored, and
the ending covers the music between them. Before, a breath mark between the last selected note and the
song's final bar made the ending stop on the note. Now it stops on the final bar, as it does without the
breath mark. A selection of only such marks still cannot make an ending. The rule is in `Ending`
(`spanningContentOf`), and the menu command only passes the selection to it. The cases that test the rule
moved to `EndingTest`, with the ten new ones, and a refused case now also checks the reason. Two things
differ from the section. The code does not check that the end is a note or a rest before it looks for the
final bar, because an end that is a bar is its own end bar and stays where it is. The Javadoc of `spanning`
also said that it is the one way to create an ending for a line, so that sentence is corrected too. Nothing
is compiled or run yet: the final check does that.

## ✅ Fix 3: State why the writer puts empty barlines, in the contract

**Agent:** opus, medium

Read `guides/subsystems/musicxml.md` and `guides/conventions/comments.md`. What is written to the file does
not change.

**What is wrong.** The writer (`src/main/java/songscribe/io/musicxml/MeasureBuilder.java`) puts an empty
right barline at the end of each line that does not end with a bar, and before each `REPEAT_LEFT`. The
comments that give the reason are wrong or vague, and the contract of `buildLines` does not promise these
barlines, although `MusicXmlEndingTest` checks them.

**The change in `MeasureBuilder`:**

- Add an `@invariant` to `buildLines`: a measure that ends at a line break with no bar of the song there,
  or before a `REPEAT_LEFT`, ends in an empty right barline. State both reasons with it:
  - before a `REPEAT_LEFT`, it keeps a `REPEAT_RIGHT` directly in front a separate sign, because the reader
    joins a backward repeat and a forward repeat with no barline between them into one
    `REPEAT_LEFT_RIGHT`;
  - at a line break, it tells other programs that no barline is drawn, because MusicXML lets only a normal
    single barline go unstated.
- Add to the `@invariant` for `number="2"` at the end: when an empty right barline already stands directly
  after the end note or rest, that barline carries the marker.
- Delete the comment in `build` about the invisible right barline at the line break.
- Delete the comment above `appendRepeatLeft`, except the fact that a forward repeat is a left barline and
  so opens a new measure.
- Delete the Javadoc of `NoteContent.ensureRightBarline`. Its reason, that a second right barline would end
  the measure twice, is false: the method writes a second one when a visible bar follows the note.

**The change in `src/main/java/songscribe/io/musicxml/MeasureMapper.java`:** the class Javadoc says that a
line break or a note between a backward and a forward repeat keeps them two signs. Add a barline of bar
style `none` to that list. Its reason, that a combined sign cannot straddle a line, holds for the line
break only, so attach it to that.

**Test.** Add one to `src/test/java/songscribe/io/musicxml/MusicXmlBarlineReadTest.java`: build a line of a
note, a `REPEAT_RIGHT`, a `REPEAT_LEFT`, a note and a final double barline with `SongFactory.buildSong`,
write it and read it back with `MusicXmlRoundTripSupport.roundTrip`, and expect the same element types in
the same order. Add the case to the class Javadoc.

**Result:** Before, the comments gave wrong or vague reasons for the barlines in the file that draw nothing,
and the contract of the writer did not mention them. A person who trusted the comments could remove one, and
a closing repeat directly before an opening repeat would then come back from the file as one combined repeat
sign. Now the contract of `buildLines` says where these barlines stand and why, and which of them carries the
end of an ending. The wrong comments are gone. The description of the reader now says that such a barline
keeps two repeat signs separate. A new test saves a line with a closing repeat directly before an opening
repeat, opens it again, and expects the same signs in the same order. What the app writes to a file is the
same as before. Nothing is compiled or run yet: the final check does that.

## ✅ Fix 4: Give an ending that started on a bar, with no note met yet, a state of its own

**Agent:** opus, medium

Read `guides/subsystems/musicxml.md` and `guides/subsystems/load.md`.

**What is wrong.** In `src/main/java/songscribe/io/musicxml/SpanPairing.java`, the record `Anchored` holds an
ending whose start is bound and whose stop is awaited. Its component `lastNote` starts as the anchor, which
can be a barline. A damaged file can start an ending on a visible barline and stop it on an empty barline
with no note between. The reader then builds an ending from the barline to itself, and a later check
reports it as not valid. The same damage with a start that belongs to a note is reported at once with
`MarkDamage.UNBOUND`.

**The change:**

- Add a third variant to `OpenEnding`: an ending start bound to a bar, with no `<note>` met since. It holds
  the anchor and the user offset, and no last note.
- `Anchored` always has a last note. A start that belongs to a note makes an `Anchored` whose last note is
  the anchor. The new variant becomes an `Anchored` at the next `<note>`. Remove the constructor that puts
  the anchor in as the last note where the anchor can be a bar, and correct the `@param lastNote` text.
- In `pairEndings`, a `number="2"` stop in the new state does one of two things. On a visible bar, it closes
  the ending there. On an empty barline, it reports `ChangeHeading.ENDINGS_REMOVED` with
  `MarkDamage.UNBOUND` on the line of the ending.
- Do not use `null` or another stand-in for the missing note.

**Test.** `src/test/java/songscribe/io/musicxml/MusicXmlDroppedMarkReadTest.java` has the case "an ending
with no note between its start and its end", whose start is on an empty barline. Add the case for a start on
a visible barline, which expects the same heading and the same damage.

**Result:** Before, when a damaged file started an ending on a visible barline and stopped it on an empty
barline with no note between, the reader made an ending from the barline to itself. A later check removed it
and reported it as not valid. Now the reader does not make that ending. It reports at once that no note
follows to hold the ending, as it already did when the start belonged to a note. In practice, the Messages
panel gives the true reason for the removed ending. An ending that starts on a barline and has a note is read
as before, and so is one that stops on a visible barline. A new test case reads a file with this damage and
expects that reason. Nothing is compiled or run yet: the final check does that.

## ✅ Fix 5: Say exactly when an ending has no end bar

**Agent:** sonnet, low

In `src/main/java/songscribe/dom/Ending.java`, the `@return` of `getEndBar` says that `null` means "when the
second bracket stops after a note". An ending on a note with a bar right behind it also stops after a note,
and there the method answers the bar. Replace that half of the sentence with: `null` when the end is a note
or a rest and no bar follows it, directly or after its breath mark. The code does not change.

**Result:** Before, the description of the method that finds an ending's end bar said that it finds none
when the second bracket stops after a note. That was wrong for a note with a bar behind it, where the method
answers that bar. Now it says that there is no end bar only when the ending ends on a note or a rest and no
bar follows, directly or after its breath mark. The app behaves as before.

## ✅ Fix 6: Delete a wrong sentence about the ending marker on an empty barline

**Agent:** sonnet, low

In `src/main/java/songscribe/io/musicxml/WalkedChild.java`, the Javadoc of `BarlineRole.Invisible` says "Its
`<ending>` marker binds to the next note." That is false for a stop marker, which binds to the note before.
Delete the sentence and keep "A barline with no element." The Javadoc of `BarlineRole.endingHost` states the
rule correctly and stays.

**Result:** The code documentation for a barline that draws nothing said that its ending marker always
attaches to the next note. That is wrong for a marker that stops an ending, which attaches to the note
before. The sentence is deleted, and only "A barline with no element." remains. Only documentation changed,
so the app behaves as before.

## ✅ Fix 7: State the purpose of the writer's record of one element

**Agent:** sonnet, low

In `src/main/java/songscribe/io/musicxml/MeasureBuilder.java`, the Javadoc of `ElementOutput` says that each
variant holds only nodes that such an element always has. That is false: `NoteContent` holds an annotation
that most notes do not have. Replace the whole Javadoc with one sentence: the written nodes of one
`StaffElement` that other nodes are placed beside.

**Result:** The code documentation for the writer's record of one element said that it holds only parts that such an element always has. That was wrong for a note, whose record also holds an annotation that most notes do not have. It now says only that the record holds the written parts of one element that other parts are placed beside. Only documentation changed, so the app behaves as before.

## ✅ Fix 8: Remove callers and private steps from the Javadoc of `Ending`

**Agent:** sonnet, medium

This works on `src/main/java/songscribe/dom/Ending.java` as fix 1 leaves it, with the factory
`spanningContentOf`. Read `guides/subsystems/span-invalidation.md`.

The Javadocs name the callers of `spanning`, and they link to the private `illFormedReason`,
`closesOpenSection` and `illFormedReasonAfter`. A caller can use none of this. Change these places:

- **The class Javadoc:** delete the sentence about what `illFormedReason` judges. Keep that every attached
  ending meets all the invariants, and the statement about the two factories. In the invariant about the
  open section, delete the link to `closesOpenSection` and keep the rule.
- **`spanning(Line, ElementRange)`:** delete the list of callers and the paragraph about the private checks.
  Keep that the ending is built and not added to the line, the `@param` tags, the `@throws`, and each refusal
  with its reason and cause. For an ill-formed range, say that the reason is that of the invariant it
  breaks: `ENDING_SPLIT_NOT_RIGHT_REPEAT`, `ENDING_BAR_AFTER_END`, or `ENDING_NOT_VALID` for any other.
- **`outcomeFor`:** delete the links to private methods and to `ElementChange.projectedElements` and
  `ElementChange.projectedEndpointIndexOf`. Keep that the ending is removed exactly when it would not be
  well formed after the change, that a replaced endpoint is read as its replacement, and that the rule about
  the open section is not judged here, because `EndingSectionRule` judges it when the edit is over.

**Result:** The documentation of the ending class listed which parts of the app build an ending and pointed to
internal helper steps that outside code cannot use. It now says only what a caller can act on: the rules every
ending meets, why a selected range is refused, and when an edit removes an ending. No code changed, so the app
behaves as before.

## ✅ Fix 9: Delete two Javadocs that describe the method body

**Agent:** sonnet, low

- `src/main/java/songscribe/io/musicxml/SpanPairing.java`: delete the Javadoc of `pairEndings` ("An ending is
  built on its `number="2"` stop.").
- `src/main/java/songscribe/io/musicxml/MeasureBuilder.java`: delete the Javadoc of `buildKeyChange` ("The
  `<cancel>` follows `Key#cancels` …").

**Result:** Two internal methods, the one that reads endings from a file and the one that writes a key change, had documentation that only repeated what their code does. Both comments are deleted. Only documentation changed, so the app behaves as before.

## ✅ Fix 10: Test that only a breath mark is passed over to the end bar, and test an end rest

**Agent:** sonnet, low

In `src/test/java/songscribe/dom/EndingTest.java`, the rows `endBarCases` of
`testTheEndBarOfAnEndNoteIsTheBarThatOnlyABreathMarkMaySeparateFromIt` always end the ending on a note, and
none puts a grace note before the bar. The contract of `Ending.getEndBar` names a note and a rest, and lets
only a breath mark stand between.

- Add a row with a grace note and then a double barline after the end note, whose end bar is `null`.
- Give `EndBarCase` the end element. Run the two rows that find a bar ("a bar after the end note" and "a bar
  after the end note's breath mark") for a crotchet and for a crotchet rest.
- Adapt the test name and the record's Javadoc, which speak of an end note only.

**Result:** The test of where an ending's second bracket stops only used endings that finish on a note,
and never put a grace note before the bar. It now checks both cases that find a bar with a crotchet and
with a crotchet rest, and checks that a grace note before the double barline means there is no end bar.
So a change that skipped over grace notes, or that lost the bar after a rest, would now fail a test. The
test name and the description of its case record now speak of a note or a rest. The test has not been
run yet.

## ✅ Fix 11: Test the refusals for a key change as well as a grace note

**Agent:** sonnet, low

In `EndingTest.refusedCases` (`src/test/java/songscribe/dom/EndingTest.java`), three rows use a grace note
where the class contract of `Ending` makes the same promise for a key change:

- "a grace note between a DOUBLE_BARLINE and a note anchor does not hide the bar";
- "a bracket that holds only a grace note holds no content";
- "a bar after the end bar, past a grace note, is refused".

Make each of the three from a stream of the two elements, a grace note and a key change
(`StaffElementFactory.keyChange`), with the element in the description. The expected refusals stay. Add no
rows for a breath mark, because it cannot stand in these places without a note in front of it.

**Result:** Three refusals of an ending were tested with a grace note only, although the promise also covers a
key change. Each of the three is now tested with both, and the test name says which one. The expected refusals
are unchanged, so a change that made a key change hide a bar or count as bracket content would now fail a
test. The tests have not been run yet; the final check runs `EndingTest`.

## ✅ Fix 12: Test that the second bracket opens at the head of its measure

**Agent:** sonnet, low

The contract of `MeasureBuilder.buildLines` puts the `number="2" type="start"` marker on an empty left barline
at the head of the measure after the split. In
`src/test/java/songscribe/io/musicxml/MusicXmlEndingTest.java`, no row of `endingCases` has anything between
that barline and the note, so a barline put directly before the note would pass.

Add a row: a crotchet, a right repeat, `annotated(crotchet())` and a single barline, with the ending over all
four. Expect `NOTE_START`, note, `SPLIT_STOP`, new measure, `SPLIT_START`, direction, note, `SINGLE_OPEN`.

**Result:** No test had anything between the barline that opens the second bracket and the first note under it,
so saving a file with that barline after the note's text would have passed. A new case puts an annotated note
right after the split and expects the second bracket to open before the annotation. In practice, a change that
moved the start of the second bracket past the note's markings would now fail a test. The tests have not been
run yet; the final check runs `MusicXmlEndingTest`.

## ✅ Fix 13: Test two endings on one line

**Agent:** sonnet, medium

The contract of `MeasureBuilder.buildLines` covers each ending of a line, and `SpanPairing` carries its state
from one ending to the next. Each row of `MusicXmlEndingTest`
(`src/test/java/songscribe/io/musicxml/MusicXmlEndingTest.java`) has one ending.

- Let `EndingCase` hold a list of ending ranges in line order. `song()` adds each one. The read-back test
  expects all of them. `testTheCasesCoverEveryKindOfAnchorAndEnd` reads the anchors and ends of all of them.
- Add a row with two endings and a left repeat between them: a crotchet, a right repeat, a crotchet, a left
  repeat, a crotchet, a crotchet, a right repeat, a crotchet and a single barline. The first ending is over
  elements 0–2, and the second over 5–8. The left repeat gives the second split an open section. The first
  ending is closed at the left repeat, so its last marker is `NOTE_CLOSED`.
- Correct the class Javadoc, which says that each case is one line with one ending.

**Result:** Every test of how endings are saved and opened used a line with a single ending, so a fault that
appears only with a second ending on the same line would have passed. A new case has two endings on one line
with an opening repeat between them. It checks where the file marks each bracket, and that both endings come
back over the same music. It does not require a particular order of the two endings when the file is read,
because the app promises none. The tests have not been run yet; the final check runs `MusicXmlEndingTest`.

## ✅ Fix 14: Remove three duplicate rows from `EndingTest`

**Agent:** sonnet, low

In `src/test/java/songscribe/dom/EndingTest.java`:

- delete the refused row "a note anchor after a REPEAT_LEFT_RIGHT is refused". The generated `barsInFront`
  rows include it;
- delete the accepted row "an end bar that is the last element of its line is accepted". The generated
  `terminalEnds` rows include it;
- merge the accepted rows "a note anchor at the start of the line is accepted" and "a note end is the second
  bracket's content" into one, because both build a note, a right repeat, a note and a note. Its description
  names both facts.

**Result:** The test of which ranges can become an ending listed three cases twice: a note that follows the
combined repeat sign is refused, an ending bar that is the last thing on its line is accepted, and an ending
that starts at the first note of a line and ends on a note is accepted. Each is now listed once, and the
merged case's name states both facts. The same situations are still tested. The tests have not been run yet;
the final check runs `EndingTest`.

## ✅ Fix 15: Do not put an ending back that nothing reads again

**Agent:** sonnet, low

In `src/test/java/songscribe/dom/EndingTest.java`, the test
`testAnEditThatLeavesTheEndingWellFormedKeepsItUnreportedAndSpanningStillAcceptsItsRange` ends with a call
that adds the ending to the line again. Each case builds its own song, so nothing reads it. Delete that
statement, and delete "and goes back afterwards" from the comment above. Keep the removal before the
question, because `Ending.spanning` refuses a range that already has an ending.

**Result:** The test for edits that keep an ending removed the ending, asked whether an ending could be made
over the same range, and then put the ending back, although nothing looked at it again. It now stops after
the question, and the comment no longer says that the ending goes back. What the test checks is unchanged,
and the app is not affected.

## ✅ Fix 16: Correct two test Javadocs

**Agent:** sonnet, low

- `src/test/java/songscribe/dom/EndingTest.java`, the class Javadoc: add the two rules that it leaves out,
  which bar is an ending's end bar (`Ending.getEndBar`), and which elements an ending over a selection covers
  (`Ending.spanningContentOf`, which fix 1 adds).
- `src/test/java/songscribe/layout/EndingBracketGeometryTest.java`, the Javadoc of `runOnAlignments`: it links
  to the private `Ending.isValidEnd`. Say instead that the end element is a note, which the class contract of
  `Ending` allows as an end.

**Result:** The description at the top of the ending tests did not mention two of the rules that those tests
cover: which bar is an ending's end bar, and which elements an ending made over a selection covers. It now
names both. A comment in the bracket geometry tests pointed at a private method of `Ending`; it now says that
the end element is a note, which the contract of `Ending` allows as an end. Only comments changed, so no test
behaves differently.

## ✅ Fix 17: Delete an unused constant from `EndingTest`

**Agent:** sonnet, low

In `src/test/java/songscribe/dom/EndingTest.java`, nothing uses the constant `TWICE_FRONTED_ANCHOR_INDEX`, the
index of an anchor with two elements in front of it. Delete it with its Javadoc. No test row is missing: the
row that deletes the only note between a `REPEAT_LEFT` and a note anchor has three elements in front of the
anchor and uses `THRICE_FRONTED_ANCHOR_INDEX`. Keep that constant and `FRONTED_ANCHOR_INDEX`, which are both
used.

**Result:** The ending test declared a number for "an anchor with two elements in front of it" that no test
used. It is now deleted, with its comment. What the tests check is unchanged.

## ✅ Final check

**Agent:** opus, medium

Run the unit tests of the classes that cover the fixes. The script compiles both trees:

`./scripts/test.sh EndingTest RangeQueriesTest EndingSectionRuleTest EndingBracketGeometryTest MusicXmlEndingTest MusicXmlBarlineReadTest MusicXmlDroppedMarkReadTest`

Correct each failure in the fix that caused it, by the contract that the fix states. Never weaken a test.

No e2e method is necessary. Fix 1 changes the ending command only for a selection that starts or stops on a
breath mark, a grace note or a key change, or whose last note has a breath mark before the final bar. The one
e2e method that uses the command, `SpanEditTest.testMakeFirstSecondEndingAddsTheEndingOverTheSelectionAndOneUndoRemovesIt`,
selects a note, a right repeat and a note, so no step of it exercises that change. The other fixes change
damaged files, comments and tests only.

**Result:** The seven unit test classes named above ran once, with the command above. Both trees compiled,
and all 244 tests passed. Nothing failed, so nothing was corrected. No e2e test ran.
