# Design Pass 18k — Lyric placement — Step 3: Unrepresentable states and placement

Paths are relative to `src/main/java/songscribe/`.

**Guards retired: 7** — C2 (1), C3 (2), C4 (2), C5 (1, a `@Nullable`), C7 (1). C1 adds one
honestly partial `@Nullable`.
**Types introduced to carry an invariant: 3** — C3 (the open extender), C5 (the sealed
`LyricPlace`), C6 (the open word).

## Decisions

### D1. Which type says where the text of a lyric stands on the solved line

**Decision:** Structure A, with one definition of the union. `LyricPlace.textLeftXSs()` is implemented by
each case of C5: one column, `textColumn.getNoteheadCenterXSs() - textColumn.getLyricTextWidthSs() / 2`;
pair, `textColumn.getXSs() + graceSyllable(spacedUnionWidthSs()).leftOffsetSs()`. The pair has one
private `unionWidthSs(double graceToHostDistanceSs)`, the host's notehead width plus the distance:
`widestPairReachSs` calls it with `pair.strutSs()` and `pair.naturalGraceHostDistanceSs()`, and
`spacedUnionWidthSs()` calls it with `host.getXSs() - textColumn.getXSs()`. `textLeftXSs()` and the
predicate of C4 state in their Javadoc the precondition that the line is solved. The builder reads
neither `textColumn()` nor `host()` for placement, `graceSyllable(double)` becomes private to the pair,
and `computeLyricBoxLeftXSs` and `syllableSpansPair` are deleted.

`LyricLayoutBuilder.computeLyricBoxLeftXSs` (`layout/LyricLayoutBuilder.java:421-432`) is a function
of one `LyricPlace`, and `spacedUnionWidthSs` (`:446-448`) is the width of that place's union.
`LyricPlace.widestPairReachSs` (`layout/LyricPlace.java:183-185`) states the same union a second
time, as the host's notehead width plus a distance, to reserve room for the box that the builder
places.

**Structure A — `LyricPlace` owns both.** A method `textLeftXSs()` on the place, and a private
`spacedUnionWidthSs()` on the pair. For one column it is the notehead center less half the text
width; for a pair it is the grace note's X plus `GraceSyllable.leftOffsetSs`. The builder calls
`place.textLeftXSs()`. The predicate of C4 goes on the place too.

- Pro: where the text is drawn and the room reserved for it are stated on one type, and the builder
  reads neither `textColumn` nor `host`.
- Con: `LyricPlace` is also built before the solve (`layout/ColumnGap.java:63-68`,
  `layout/StaffHeader.java:115`, `layout/HorizontalSpacingCalculator.java:225`,
  `layout/CautionaryKeySignature.java:85`), and these callers could call a method that is right only
  at the final X positions. It would take a precondition, which the types do not check.

**Structure B — the two stay in the builder**, as a `switch` over the place of C5 (or the `host`
test, if C5 is refused). The predicate of C4 stays in the builder.

- Pro: every method of `LyricPlace` stays usable before and after the solve.
- Con: the union of a pair is defined in two types (`LyricLayoutBuilder.java:446-448`,
  `LyricPlace.java:183-185`), and a change to where it ends in one of them draws the box outside the
  room reserved for it.

## Confirmations

**Decision:** confirmed as written, except the entries that carry their own line.

### C1. An element has one syllable box, not a list

**Structure:** `LyricLayoutBuilder.Result.boxes` is `Map<StaffElement, LyricBoxLayout>`.
`LayoutResult.getLyricBoxes` becomes `@Nullable LyricBoxLayout getLyricBox(StaffElement)`, a lookup
that can miss. The deep copy of the lists in the compact constructor
(`layout/LyricLayoutBuilder.java:116-126`) becomes `Map.copyOf`. `HitRegionBuilder.addLyrics`
(`layout/HitRegionBuilder.java:101`), `LyricTextRenderer` (`ui/renderer/LyricTextRenderer.java:66,98`),
`LayoutResult.getLyricAnchor` and the tests take the one box.

**Evidence:** `build` visits each column once and adds at most one box there
(`LyricLayoutBuilder.java:179-181`, `:242`).

**Ruled out — keep the list.** Con: two boxes for one element can be written, and
`LayoutResult.getLyricAnchor` then takes the first in silence.

### C2. The walk switches over the sealed `LyricSlot`

**Structure:** `ElementColumn` gets an accessor `lyricSlot()`. `placeColumn` switches over its four
cases: `MeasuredSyllable` places a box, `MissingLyric` places a placeholder, `CarriedLyric` ends an
extender when it is `MELISMA_END`, `NoLyric` does nothing. The test for an entering word at a carrier
(`:282`) reads the same slot. `getLyric()` stays for its other readers
(`layout/LyricPlace.java:123,131,175`; `ide_find_references` on `ElementColumn#getLyric()`).

**Evidence:** `placeColumn` reads the `@Nullable` `getLyric()`, then asks `lyric == null`,
`isLyricMissing` and `instanceof` (`LyricLayoutBuilder.java:193-234`).

**Ruled out — keep `getLyric()` in the walk.** Con: a fifth slot compiles, and the walk treats it as
no lyric.

### C3. An extender is closed at its final end, during the walk

**Decision:** as below, except for the second bound. An extender always ends at the smaller of its own
end and the box's left edge less `LyricWidths.spaceWidthSs`, with no exception for a box that starts
left of the extender's start. The extender that entered the line is always drawn. By the user: "Extend
the melisma into the header". When it would be shorter than `LyricWidths.MIN_MELISMA_LENGTH_SS`, its
start moves left of `entryXSs`, until it has that length. This departs on purpose from the sentence
`the second bound applies, as today, only to a box that starts right of the extender's start` below.

**Structure:** the builder holds the one extender since the last syllable as a sealed value: open
(start, source), or ended by a `MELISMA_END` (start, end, source). It becomes a connector at the
next syllable box, or at the end of the line. At a syllable box it ends at the smaller of its own end
(the box's left edge when it is still open) and the box's left edge less
`LyricWidths.spaceWidthSs`; the second bound applies, as today, only to a box that starts right of
the extender's start. At the end of the line an open one ends at `exitXSs` and sets
`EnteringMark.EXTENDER`; an ended one keeps its end. A later `MELISMA_END` does not move an ended one.
`clampExtendersToFollowingSyllable` and `firstBoxLeftXSsAfter` (`:324-369`) are deleted, with the
`Double.NaN` sentinel, its guard (`:338`) and the filter on the kind (`:332`).

**Evidence:** only a syllable opens an extender, and it first closes the one that is open (`:253`,
`:262-266`), so at most one waits for the next syllable.

**Ruled out — keep the pass after the walk, with `OptionalDouble`.** Con: it finds the following
syllable a second time, by X over every box of the line for each extender, where the walk meets it in
order, and it rewrites finished connectors by index (`:345`).

### C4. A pair whose syllable hides its melisma opens no extender

**Decision:** as below, with the predicate on `LyricPlace` as one method, `opensExtender()`: one column
answers `leavesMelismaOpen()`; a pair answers
`leavesMelismaOpen() || graceSyllable(spacedUnionWidthSs()).drawsMelisma()`. The test
`LyricPlace.endingAt(columns, columnIndex).isPair()` at the head of `placeColumn` stays (C11).

**Structure:** `GraceSyllable` gets `drawsMelisma()`: the pair's melisma is `CARRIED` and the
syllable does not span the union. `rightInkSs` (`layout/LyricPlace.java:258-266`) reads it. An
extender opens from a place when it `leavesMelismaOpen()`, or when it is a pair whose syllable at the
spaced union `drawsMelisma()`. This predicate is on the type that D1 picks.
`ActiveExtender.syllableSpansGraceHostUnion`, `closeGraceHostExtender`, `syllableSpansPair` and the
test `sourceColumnIndex == hostColumnIndex - 1` (`layout/LyricLayoutBuilder.java:400-411`,
`:435-440`) are deleted. A host column with `MELISMA_END` then does what any other such column does.

**Evidence:** the extender is dropped today when the syllable spans the union and the extender began
on the column before the host. With the host's `MELISMA_END`, that is a `CARRIED` pair
(`dom/GracePairLyrics.java`, `pairMelisma`). The grace syllable closes every earlier extender before
it opens its own (`:253`, `:262`), and nothing reads the extender between the two columns.

**Ruled out — keep the flag and derive it at the host.** Con: an extender that is never drawn is
still opened, and the host has to identify it again by its column index.

### C5. `LyricPlace` is one column or a grace pair, as two types

**Structure:** `sealed interface LyricPlace permits OneColumn, GracePair`, each a record; `GracePair`
holds `textColumn` and a non-null `host`. `graceSyllable`, `widestPairReachSs` and `pairMelisma` are
members of `GracePair`; `leftReachSs`, `rightReachSs` and `leavesMelismaOpen` are implemented by each;
the rest are default methods. `startingAt`, `endingAt` and `isPair` keep their signatures, so no
caller outside the lyric placement changes. If this item is refused, D1 and C4 put the same
operations on the record, with its `host` test.

**Evidence:** `LyricPlace.java:44` has `@Nullable ElementColumn host`, tested at `:83`, `:101` and
`:173`. `graceSyllable` (`:162-169`) is callable on a one-column place and answers for a pair that is
not there; its Javadoc and the callers' own tests are all that prevent it
(`ide_find_references` on `LyricPlace#graceSyllable(double)`: 4 usages).

**Ruled out — keep the nullable.** Con: the call above stays writable.

### C6. The word that waits for its next syllable is one value

**Structure:** the fields `pendingHyphen` and `hyphenEnters`
(`layout/LyricLayoutBuilder.java:78-79`) become one `@Nullable` field of a sealed type: a word that
entered the line and has not reached a note that can bear a syllable, or a hyphen pending from a
start X and a column index. Null means that no word is open. `takeEnteringHyphen` makes the same
transition at the same column as today.

**Evidence:** no path holds both. `hyphenEnters` is set only in the constructor (`:91`) and cleared at
the first column that can bear a syllable (`:275-279`), before any syllable can set `pendingHyphen`.

**Ruled out — keep the two fields.** Con: a pending hyphen beside a word that still waits to enter can
be written, and `endLine` (`:296-311`) reads the two as independent.

### C7. The walk has no branch for a rest

**Decision:** the rest branch of `placeColumn` is deleted, and the switch of C2 handles a rest. What a
load does with a rest that holds a syllable is the question in *Questions for the user*.

**Structure:** the rest branch of `placeColumn` (`layout/LyricLayoutBuilder.java:204-210`) is deleted: a
rest's `MELISMA_END` reaches the `CarriedLyric` case, and a rest cannot bear a syllable
(`dom/StaffElement.java`, `canBearSyllable`), so it takes no entering hyphen and is never a missing
lyric.

**Evidence:** for a rest, the rest of the walk does what the branch does.

### C8. The two questions about a column of the line use the builder's own columns

**Structure:** `columnCanBearSyllable` and `emptySlotAfter` (`layout/LyricLayoutBuilder.java:450-469`)
stay in the builder as instance methods without the `columns` parameter. The rule itself already
belongs to `StaffElement.canBearSyllable`.

**Evidence:** both receive the field `columns` (`:71`) as an argument (`:275`, `:300`).

### C9. What stays: `sourceElementIndex` is a `@Nullable Integer`

`LyricConnectorLayout.sourceElementIndex` (`layout/LyricConnectorLayout.java:38`), the source of the
open extender and the parameter of `LineInvariants.getLyricConnectorColor` keep null for "continued
from the line before". It is honestly absent, the record's Javadoc states it, and the one production
reader branches on it (`ui/renderer/LineInvariants.java`, `leadingContinuationColor`).

**Ruled out — a sealed source type (element index, or previous line).** Con: it retires no check,
because NullAway already makes the one reader handle the absence, and the new type says nothing more
than the null does.

### C10. What stays: the X values of the box and connector records are `double`

**Ruled out — `Ss` components.** Con: the one transposable pair, `startXSs` and `endXSs` of
`LyricConnectorLayout`, would have the same type still.

### C11. What stays: the other guards and `@Nullable`s

- The null test in `closeExtenderPastHead` (`layout/LyricLayoutBuilder.java:383`), in the form that C3
  gives it: a `MELISMA_END` with no open extender is a state a song can hold on a line.
- `emptySlotAfter` returns `@Nullable` (`:459`): a lookup that can miss, and the miss means that the
  word runs off the line.
- The field of the open extender is `@Nullable` (`:77`): no extender is open.
- `ElementColumn.getLyric()` is `@Nullable`: a column can hold no lyric.
- `LyricPlace.leftReachSs` and `rightReachSs` branch on `hasLyricText` (`layout/LyricPlace.java:87`,
  `:111`): a column can have no lyric text.
- **Decision:** the host test `LyricPlace.endingAt(columns, columnIndex).isPair()` at the head of
  `placeColumn` stays, and in it only a `MELISMA_END` acts, through `closeExtenderPastHead`. A host's
  lyric row belongs to the pair's place, which the grace note's column already placed, and spacing
  ignores the host's own slot in the same way (`ColumnGap.requirementOfLyricsSs` reads
  `LyricPlace.endingAt`, whose `textColumn` is the grace note).

## Questions for the user

### Q1. A file in which a rest holds a syllable of lyric text

**Decision:** Answer 2, by the user: "there can be a melisma or a hyphen on a rest, but not an actual
syllable", and the file opens without the syllable. `LyricLoadPass.repair` makes a reported repair ahead
of `fillWordGaps`, with a new `RecordedChange`, one Messages panel entry for each line that lost a
syllable. No new exception. Only the syllable goes: a melisma or a word that runs past the rest stays, so
a carrier on a rest stays legal. The change is in `dom` and not in `NoteMapper`, because that covers both
readers. The user answered for a rest only: where the load treats another element that bears no
syllable text in a different way, that treatment does not change. The text of the entry
(`report.syllables.rest.detail`), by the user: "One or more syllables were on rests and were removed."

The current app cannot make such a file. A SongScribe from before 4 December 2026 kept the syllable when
a note with a lyric was changed into a rest, and saved it. No file in the song collection (79 `.musicxml`
and 32 `.mssw` files) has one.

Today the file opens. The syllable is not drawn and cannot be selected or edited, the notes beside the
rest stand farther apart as if it were drawn, and a save writes it back.

What should happen when such a file opens?

1. **The file does not open.** The "Invalid format" alert shows ("Damaged" for an old `.mssw` file).
   - Pro: nothing is dropped from the file.
   - Con: the song cannot be opened in the app at all, because of text that the score never showed.
2. **The file opens without the syllable.** The spacing closes up, and the Messages panel has one entry
   for each line that lost one.
   - Pro: the song opens, and the user is told what was removed.
   - Con: a save writes the song without that text.
3. **The syllable is drawn under the rest and can be edited.**
   - Pro: the song opens with all its text, visible.
   - Con: a rest then takes a syllable like a note, also when the user types lyrics, so a rest is no longer
     passed over there.

What each answer makes correct:

- **1:** `LyricLoadPass.repair` refuses the file beside `refuseConflictingHostSyllables`, with a
  `RefusedSongException` subtype that names line and element, on the predicate
  `!element.getType().bearsSyllableText()` and not `isRest`. Carriers on a rest stay legal.
- **2:** a reported repair in `LyricLoadPass.repair`, ahead of `fillWordGaps`, with a new
  `RecordedChange`. No new exception.
- **3:** a rest bears syllable text, which reverses `ElementType.bearsSyllableText`,
  `StaffElement.canBearSyllable` and `guides/concepts/lyrics.md:29`.

For 1 and 2 the change is in `dom` and not in `NoteMapper`, because that covers both readers.
