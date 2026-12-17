# Check Fixes — Design Pass 33, the Load

- **Status:** Fixed
- **Scope:** `/check` with no arguments. The commits of the branch `design-pass-33` against `develop` (`git diff develop...HEAD`, HEAD `26c2b0cc`).
- **Diagnosis agent:** a882f8c6dff74af8d
- **Confirming agent:** a4a0cf13cbad1596b

A class with no path is in `src/main/java/songscribe/dom/`. A test class with no path is in `src/test/java/songscribe/dom/`. A class with the path `io/`, `io/musicxml/`, `layout/` or `ui/` is in that folder of `src/main/java/songscribe/`, and a test class with such a path is in that folder of `src/test/java/songscribe/`.

A *host* is the note after a paired grace note. A *carrier* is the lyric with no text that a note holds when a word or a melisma runs over it.

In the tests of lyrics, `la_` is a syllable that starts a melisma, `la-` is one that continues its word, `~` is a carrier that continues a melisma, `|` is one that ends it, and `""` is no lyric (`LyricNotes.notation`).

## ✅ Fix 1: Move a host's melisma to its grace note with the syllable

**Agent:** opus, medium

**Guides:** `guides/subsystems/lyrics.md`, `guides/concepts/lyrics.md`.

`LyricChain.moveHostSyllableToGrace` closes the melisma of the host's syllable before it moves the syllable to the grace note. `establishPairMelisma` then starts a melisma that ends on the host. Carriers on the notes after the host stay, and no syllable starts their melisma. The editor reaches this through `GraceModeManager.enterGraceNotePaired`, and a load through `LyricLoadPass`.

Change `moveHostSyllableToGrace`:

- When the host's syllable starts a melisma that a carrier after the host carries on, the grace note takes the syllable unchanged, and the host takes a carrier of kind `MELISMA`. `establishPairMelisma` leaves such a pair as it is.
- When no carrier follows, keep the present result.

Add to the contract of `LyricRun.normalizeGracePair`: "A melisma that the host's syllable starts runs from the grace note over the host, to the note that it ended on before."

Add a row to `LyricLoadPassTest.graceHostCases`: an empty paired grace note, a host with "la" that starts a melisma, a `MELISMA` carrier and a `MELISMA_END` carrier. Expect `la_`, `~`, `~`, `|`, the empty entry of the final barline, and an empty report.

**Result:** When a grace note was joined to a note whose syllable was held over the notes after it, the syllable moved to the grace note, but its melisma was cut to end on the joined note. The notes after that one still said that a melisma ran over them, and no syllable started it. Now the whole melisma moves with the syllable: it starts on the grace note, runs over the joined note, and ends on the same note as before. This applies when the user joins a grace note to a note, and when a file that holds such a pair is opened. When no later note carries the melisma on, it still ends on the joined note. The contract states the new promise, and a new case in the load test checks it for an opened file. The test has not been run yet; the final check runs it.

The code differs from the section in one detail. The grace note now takes the syllable unchanged in both cases, not only when a later note carries the melisma on. The step that follows gives the same final lyrics as before in the second case, so closing the melisma first and opening it again had no effect.

## ✅ Fix 2: Report a host's syllable that the load deletes, and end its word

**Agent:** opus, medium

**Guides:** `guides/subsystems/lyrics.md`, `guides/concepts/lyrics.md`, `guides/subsystems/change-report.md`.

When a file has a syllable on a paired grace note and another on its host, the last step of `LyricLoadPass.repair` deletes the host's, and reports nothing. When the grace note's syllable continues its word, the word then runs on into a syllable of another word, or past the end of the song. When the host's syllable starts a melisma, its carriers stay with no syllable.

Keep the grace note's syllable. In `LyricLoadPass`, for each script, before the grace pairs are normalized:

- Delete the host's syllable, and the carriers of a melisma that it starts.
- When the grace note's syllable continues its word, end the word on it. The grace note then holds a melisma over its host.
- Report one `RecordedChange.syllableDropped` entry for each line that lost a host's syllable, in line order. Then report one `RecordedChange.wordEnded` entry for each line on which a word was ended, in line order. `LegacyLyricsImporter` treats a dropped syllable in the same way. Add no string.

Do not use `repairReported` for this step. It would report a syllable that only moves, and a move loses nothing.

Change the contract of `LyricLoadPass.repair`:

- Add an invariant: "afterwards, in each script, a host holds no syllable".
- Add the two entries to the end of its list: "{@link ChangeHeading#LYRICS_REMOVED} with {@link ChangeReason.General#SYLLABLES_NOT_PLACED}: a host's syllable is deleted, because its paired grace note holds one" and "{@link ChangeHeading#WORDS_ENDED} with {@link ChangeReason.General#WORD_CUT}: the word of a paired grace note is ended, because its next syllable was on the host".
- Replace "records nothing for the grace-host repair" with "records nothing for a syllable that moves from a host to its paired grace note".
- Give the place of the new step in the list of reasons for the order.

Add rows to `LyricLoadPassTest.graceHostCases`, each with its report:

- Both notes hold a syllable that ends its word. Delete the row of this case from `GracePairLyricsTest.pairCases`.
- The grace note's syllable continues its word, and another syllable follows the host.
- The grace note's syllable continues its word, and the host is the last note of the song.
- The host's syllable starts a melisma that two later notes carry.

**Result:** Some damaged files have a syllable on a grace note and another on the note that the grace note slides into. Only the grace note can keep its syllable. Before, opening such a file deleted the second syllable and told the user nothing. It could also leave a hyphen that ran on into a different word, or an extender line that no syllable started. Now the deleted syllable takes its hyphens and its melisma with it. A word that the grace note's syllable continued ends on the grace note. The Messages panel says that lyrics were removed, and, when it applies, that a word was ended. Each message names the lines it applies to. The contract states these promises, and the load test has the four cases that the section names. The tests have not been run yet; the final check runs them.

Three things go beyond the section:

- The deleted syllable also takes the hyphens of its own word with it. The section names only the melisma. Without this, the notes after it would hold hyphens that no syllable started. One more case in the load test checks it.
- The new promise "a host holds no syllable" was false for one more kind of damaged file. In that file, a melisma that began earlier runs over the grace note, and a syllable on the host cuts it off. The host kept its syllable. Now the melisma ends on the note before the grace note, and the syllable moves to the grace note. The Messages panel reports this as a shortened melisma, as it already did when the melisma ended on the grace note. The contract names this case, and one more case in the load test checks it.
- The comment at the top of `GracePairLyricsTest` no longer lists the rule about both notes holding a syllable, because its row is gone.

## ✅ Fix 21: Keep the load cases of the grace pair in one class

**Agent:** sonnet, low

Use the result of fix 2. `GracePairLyricsTest.pairCases` holds rows that start with "a load", and none of them compares the report.

- Delete the row "a load moves a host's syllable onto its empty paired grace note". `LyricLoadPassTest.graceHostCases` has the same case.
- Move the rows "a load keeps the stop on the host…" and "a load moves a host's syllable onto its paired grace note inside a word" to `LyricLoadPassTest.graceHostCases`. Each expects an empty report.
- In `GracePairLyricsTest`, delete the rule about a load from the class comment, the method `loaded`, and the interface `Arrange`, because every case that stays is an edit.

**Result:** `GracePairLyricsTest` mixed three load cases in with its edit cases. They now live in `LyricLoadPassTest.graceHostCases`, each expecting an empty report; the duplicate of an existing case is deleted. `GracePairLyricsTest` holds only edit cases: the load rule, `loaded` and `Arrange` are gone, and `PairCase` carries the edit step directly, so the test builds the song and applies the edit itself. Nothing was compiled or run (the final check does that); the test method still declares `throws RefusedSongException`, which may now be unneeded.

## ✅ Fix 22: Name the right source of the cases in `LyricLoadPassTest`

**Agent:** sonnet, low

The class comment says that every case comes from the rule that words and melismas never cross a repeat. Only the repeat rows do. Replace the comment with: the class derives from the contract of `LyricLoadPass#repair`, run through `SongLoad#run`; each expected lyric is in the notation of `LyricNotes#notation(Song)`, and the last line ends in the song's terminal barline.

**Result:** The class comment of `LyricLoadPassTest` said the whole class was a corpus test of the rule that words and melismas never cross a repeat, which only the repeat rows test. It now says the class derives from the contract of `LyricLoadPass#repair`, run through `SongLoad#run`, and keeps the sentence on the notation and the terminal barline. No behavior changed.

## ✅ Fix 25: Test each lyric repair in each script

**Agent:** sonnet, medium

Use the results of fixes 1, 2 and 21. The contract of `LyricLoadPass.repair` promises each repair "in each script". The tables of `LyricLoadPassTest` use only Latin.

- Produce all four tables for each script with `LyricNotes.inEachScript`, as `SplitWordsTest` does, and compare with `LyricNotes.notation(Script, Song)`.
- Keep `testTheWordOfEachScriptEnds`, because a line that changes in two scripts must give one entry.
- Add a row that uses `CONTINUES_COMPOUND` or a `COMPOUND` carrier for each repeat row with a word, and for the row "a host's syllable moves onto a grace note that holds only a word carrier".

**Result:** Before, every table of `LyricLoadPassTest` ran only on Latin lyrics, so a repair that failed in another script would have passed. Now the four tables run once in each script, and each case reads its result back in that script. `testTheWordOfEachScriptEnds` is kept, because it checks that one line changed in two scripts gives a single report entry. Four new rows use a compound join: a compound word across each of the three repeat signs, a compound word that ends on a paired grace note before each repeat sign, and a host's syllable that moves onto a grace note holding only a compound carrier. The expected notation of the compound rows (`a--` kept for the carrier row, `a_ |` for the grace rows) was derived from the contract and has not been run; the final check will show whether it holds. `LyricNotes.melismaStoppingOnAPairedGraceNote` gained a script overload so the paired-grace table can use it in each script.

## ✅ Fix 26: Test a repeat sign at a line break

**Agent:** sonnet, low

`LyricLoadPass.repair` promises an entry on each line whose lyrics a repair changed. Add two rows to `LyricLoadPassTest.repeatCases`:

- A syllable that continues its word ends line 1, and a repeat starts line 2. The entry is on line 1 only.
- A syllable that starts a melisma is on line 1, which ends in a repeat, and its carrier starts line 2. The entries are on both lines.

**Result:** `repeatCases` had no case where a repeat sits at a line break. It now has two, each run in every script: a word that continues at the end of line 1 into a repeat that starts line 2 (entry on line 1 only), and a melisma that starts on line 1, which ends in a repeat, with its carrier on line 2 (entries on both lines). Not compiled or run; the expected notation and entry kinds are my reading of the contract, so the final check may correct them.

## ✅ Fix 27: Test the order of all the lyric entries

**Agent:** sonnet, medium

Use the result of fix 2. Add one case to `LyricLoadPassTest` in which the load makes every kind of entry that the contract of `LyricLoadPass.repair` lists. Expect them in the order of the contract. One line can need a word that is open at the song's end in one script and a melisma that is open there in the other.

**Result:** No test checked the order of the entries when one load makes all six kinds; each table row produced at most two. `LyricLoadPassTest.testALoadReportsEachKindOfEntryInTheOrderOfTheRepairs` now loads a four-line song: a word across a repeat (line 1), a melisma that stops on a paired grace note (line 2), a grace syllable that continues onto its host's deleted syllable (line 3), and a last note whose Latin lyric leaves a word open and whose Bengali lyric leaves a melisma open (line 4). It expects the six entries in the contract's order, which differs from line order: repeat, word at song end, melisma at song end, shortened, syllable removed, word cut. The test is a single method, not a per-script table, because it needs two scripts at once. Not run; the expected order is my reading of the contract, so the final check may correct it. I also restored a missing closing parenthesis in `repeatCases` (left by fix 26) that stopped the file from compiling, and optimized the imports of the file.

## ✅ Fix 28: Test that a filled word gap is not reported

**Agent:** sonnet, low

Add a row to `LyricLoadPassTest`: a syllable that continues its word, two notes with no lyric, and the syllable that ends the word. Expect a hyphen carrier on both empty notes, and an empty report.

**Result:** No test covered a word whose empty notes a later syllable fills. `LyricLoadPassTest` now has a row for it: a continuing syllable, two empty notes, then the syllable that ends the word. It expects a hyphen on both empty notes and an empty report. Not run; the final check runs it.

## ✅ Fix 3: Judge two tuplets that start on one note

**Agent:** opus, medium

**Guides:** `guides/subsystems/span-invalidation.md`.

`TupletLoadPass.run` puts the pending tuplets in a map from the first note to one tuplet. The old-format reader accepts two tuplets on one first note, such as `0,2,3;0,4,5;`. The first then vanishes, and the report does not name it.

- Change the callback `TupletValidator.AnchoredTuplets` so that it answers a list: every tuplet anchored at the element, empty when there is none. `TupletValidator.sitesFrom` gives one site for each. `TupletLoadPass` is the only user.
- In `TupletLoadPass`, keep every pending tuplet of one first note, in the order in which the reader found them.
- In the contract of `run`, delete "of which no two overlap". Add: "Of two pending tuplets that overlap, the one that is later in document order, or later in {@code pendingTuplets} when both start on one note, replaces the other when it can stand, and the one replaced is reported."

Add a case to `TupletLoadPassTest`: two tuplets that start on one note, and both can stand. Expect the second one on the line, and an entry for the first with the reason `ChangeReason.General.REPLACED`.

**Result:** When an old file held two tuplets that start on one note, the load kept only the last one that it read, and the first disappeared without an entry in the Messages panel. If the last one could not stand, the song lost both, although the first could have stood. Now the load judges both, in the order in which the file gives them. The later one replaces the earlier one when it can stand, and the Messages panel reports the one replaced. When the later one cannot stand, the earlier one stays, and the panel reports the later one as removed.

A new test in `TupletLoadPassTest` loads a triplet over three crotchets and a triplet over six crotchets that start on the same note. It expects only the second on the line, and one entry that says the first was replaced. Nothing was compiled or run; the final check does that.

One thing goes beyond the section. The contract of `run` also said that every tuplet that was not dropped is on its line, and that the report is in document order. Neither is true of a tuplet that another replaces. The contract now says that a replaced tuplet is not on the line, and that its entry stands at the place of the tuplet that replaced it.

## ✅ Fix 36: Write and read vertical positions as MusicXML defines them

**Agent:** opus, medium

**Guides:** `guides/subsystems/musicxml.md`, `guides/conventions/spatial-units.md`, `guides/concepts/spatial-units.md`.

MusicXML says "positive y is up, negative y is down" (the attribute group `position` in `reference/musicxml-4.0-schema/musicxml.xsd`). SongScribe holds a vertical distance as positive downward (`UserOffset.ySs`, `StoredLayout.attributionUserYOffsetSs`), and writes and reads it with no change of sign. Another program thus moves the mark the wrong way. This is so for each `relative-y` that SongScribe writes: `<wedge>`, `<words>` of an annotation, `<tuplet>`, `<wavy-line>`, `<ending>` and `<credit-words>` of the attribution.

The only other vertical position that SongScribe writes is `default-y` of a grace note's `<stem>`, in `NoteBuilder.buildStem`. Its sign is right, but it is measured from the middle line of the staff. MusicXML measures it from the top line, so another program draws the stem two staff spaces too long. The reader does not read it.

No existing file holds a moved mark, so the reader has one way to read the sign. Add no `<supports>` declaration and no `SupportedFeature`.

**The conversion.** The model keeps positive downward. In `io/musicxml/MusicXmlUnits`:

- Replace `shiftTenths` with `horizontalShiftTenths` and `verticalShiftTenths`. The vertical one changes the sign. Both answer `null` for a zero shift.
- Replace `offsetSs` with `horizontalOffsetSs(tenths)` and `verticalOffsetSs(tenths)`, which supply the attribute's name for the error themselves. The vertical one changes the sign. An absent or zero `relative-y` must give `0.0` and not `-0.0`, because a `UserOffset` that holds `-0.0` does not equal `UserOffset.NONE`.
- Contract of `verticalShiftTenths`: "MusicXML states a position as positive upward, and {@code shiftSs} is positive downward, so the sign changes. {@code null} when the shift is zero, which keeps the attribute out of the document."
- Contract of `verticalOffsetSs`: "@return positive downward, the opposite of the document; 0 when the document does not state the position".
- Every write and every read of a `relative-x` or a `relative-y` uses these four. This includes the annotation in `DirectionBuilder.buildElementAnnotationDirection` and the note in `NoteBuilder.buildNote`, which use `ssAsTenths` now, and the note in `NoteMapper.map` and the attribution in `HeaderMapper`, which use `statedSs` now.

**The attribution.** `HeaderBuilder.CreditStyle.atOffset` says that a zero must be written, because the reader cannot tell an omitted attribute from a zero. The reader gives zero for both, so there is no reason to write it. Write it only when it is not zero, hold `CreditStyle.relativeYSs` as a `double` that is 0 for a style with no offset, and delete that comment. In `HeaderMapper`, hold `attributionUserYOffsetSs` as a `double` that starts at 0.

**The stem.** Measure `default-y` from the top line: subtract the distance from the middle line to the top line, as a named constant of two staff spaces in tenths. A grace note on the middle line then gives `15`. Correct the comments on `TENTHS_PER_STAFF_POSITION` and `GRACE_STEM_EXTENSION_TENTHS`.

**Fixtures.** `src/test/resources/fixtures/hand-placed-annotation.musicxml` and `annotation-above-empty-line.musicxml` state `relative-y="32.50"` for an annotation that is drawn 3.25 staff spaces down. Change both to `-32.50`. No other fixture has a vertical offset that is not zero, and no existing test states a raw `relative-y`.

**Tests.** A round trip passes when the writer and the reader are both wrong, so test the written file against the standard. Add `io/musicxml/MusicXmlPositionStandardTest`. Take each expected value from the `position` documentation in the schema, never from the writer:

- One case for each of the six marks above: the mark is 0.25 staff spaces down in the model, and the written element has `relative-y="-2.50"`.
- A hairpin 0.25 staff spaces to the right is written with `relative-x="2.50"`.
- A grace note on the middle line is written with a stem of `default-y="15"`.

The round-trip cases of `MusicXmlOffsetRoundTripTest`, `MusicXmlAnnotationTest` and `HeaderRoundTripTest` then fix the sign of the reader. They stay as they are.

**Result:** When the user moved a mark down, the file said that the mark was moved up. SongScribe read its own file back correctly, because the reader made the same error, but another program moved the mark the wrong way. The file now states each vertical distance as MusicXML defines it, and the reader changes the sign back. This covers hairpins, annotations, tuplets, trills, endings and the attribution. The stem of a grace note is now measured from the top line of the staff, so another program no longer draws it two staff spaces too long.

An annotation or an attribution that the user did not move was written with a distance of zero. It is now written with no distance, as the other marks are, and it reads back the same. The reader takes the distance of the attribution from the last of its credits, and not from the first one that states it. The writer puts the same distance on all of them, so the result is the same.

The two fixtures have the new sign. `MusicXmlPositionStandardTest` is new, and compares the written file with the values that the standard gives, in the eight cases above. No test was run.
## ✅ Fix 4: Save both distances of every moved mark

**Agent:** opus, medium

**Guides:** `guides/subsystems/musicxml.md`, `guides/conventions/spatial-units.md`, `guides/concepts/spatial-units.md`.

Use the result of fix 36: the four conversions of a position in `MusicXmlUnits`, and `MusicXmlPositionStandardTest`.

The MusicXML file holds only a part of how far the user moved some marks, and nothing for others, so a save drops the rest. Also, `LineElement` gives every element a vertical distance, and a staff element has none: layout moves its column sideways only. A staff element holds a horizontal distance only, every other mark holds both, and the file holds each wherever MusicXML has a place for it.

Layout needs no change of behavior. `LayoutEngine.applyHorizontalNudges` moves a staff element, and `DecorationLayouts.Builder.applyUserOffsets` moves every other mark both ways.

**The types in the model.** No code uses `LineElement` as a common type of a staff element and another mark. `LineContent` is that type.

- `StaffElement` does not extend `LineElement`. It holds one `double` with `getUserXOffsetSs` and `setUserXOffsetSs`. `applyConversionFrom` and `copyStateFrom` copy it.
- Then rename `LineElement` to `OffsetMark`, because only marks with a `UserOffset` extend it. Make it `sealed`, with `Attachment`, `Articulation` and `Span` as its subtypes. Use `ide_refactor_rename` with `relatedRenamingStrategy: "none"`. The new name must stand in `plans/design-pass-register.md`. Restore the old name in `plans/design-pass-33/` and in this file if the rename changed them.
- Delete `getUserXOffsetSs` and `getUserYOffsetSs` of `OffsetMark`. Its readers call `getUserOffset()`. Change the Javadocs that link to them in `StaffElement.putAttachment`, `NoteElement.putArticulation` and `TupletLoadPass.run`.
- Delete `UserOffset.horizontal`. Keep `UserOffset.vertical`, which `DecorationLayouts` uses for the attribution.
- `ElementRenderer` imports `LineElement` and does not use it. Delete the import.
- In `specs/spacing-adjustability-constraints.md`, the raw tier is the horizontal part of the `UserOffset` of an `OffsetMark`, and a `Lyric` is neither a `StaffElement` nor an `OffsetMark`.

A barline and a repeat are staff elements, so they hold a horizontal distance. A beam is a span, so it holds both. Nothing in the app moves any of them, and no file can save a move.

**The contracts:**

- `OffsetMark`: "A mark that stands on an element of a line or spans several, with the distance that the user moved it from where layout puts it. Its position itself is in the layout result."
- `OffsetMark.setUserOffset`: "Layout does not move a {@link Beam}, and MusicXML has no position for one, so a save drops its offset."
- `StaffElement.setUserXOffsetSs`: "The user can move a staff element sideways only. MusicXML has no position for a {@link BarElement}, so a save drops the distance of one. @param userXOffsetSs in staff spaces, positive rightward, from where layout puts the element".
- `LineContent`: "Part of one line's content: a staff element, something hung on one, or a span between two." The rest stays.
- The two Javadocs in `Song` that give a new terminal "its hand-placed offsets" say "its horizontal offset".
- `io/LegacySongLoader`, in the class Javadoc: "An {@code .mssw} document can state that the user moved a mark. The distance is ignored, so each mark stands where layout puts it."

**What the writer writes and the reader reads.** Each attribute is in the schema `reference/musicxml-4.0-schema/musicxml.xsd`.

| Kind | Element | Attributes | Missing now |
|---|---|---|---|
| Dynamic | `<dynamics>` in `<notations>` | both | both |
| Fermata | `<fermata>` | both | both |
| Accent, staccato | `<accent>`, `<staccato>` | both | both |
| Tempo change, beat change | `<metronome>`, and also the `<words>` of a tempo description; the reader takes it from `<metronome>` | both | both |
| Text annotation | `<words>` | both | `relative-x` |
| Tuplet | `<tuplet>` | both | `relative-x` |
| Trill | `<wavy-line>` | both | `relative-x` |
| Ending | `<ending>` | both | `relative-x` |
| Hairpin | `<wedge>` | both | none |
| Note, grace note, rest | `<note>` | `relative-x` | none |
| Breath mark | `<breath-mark>` | `relative-x` | `relative-x` |
| Key change inside a line | `<key>` | `relative-x` | `relative-x` |
| Barline, repeat | none: `<barline>` permits no position | none | cannot be saved |
| Beam | none: `<beam>` permits no position | none | cannot be saved |

Rules for both sides:

- Write an attribute only when its distance is not zero. Read an absent one as zero.
- On a hairpin, a tuplet and a trill, write both attributes on the start and on the stop. On an ending, write both on all four brackets. An attribute moves only the end or the bracket that has it, so the same values on each move the whole mark. The reader takes them from the start, and for an ending from the start of the first bracket. Change the comments of `DirectionBuilder.hairpinXOffsetTenths`, `MeasureBuilder.attachEndingAnchor` and `MeasureMapper.WedgeStart` to agree, or delete them with their members.
- `relative-x` of a `<note>` stays behind `SupportedFeature.NOTE_RELATIVE_X`. Files of version 2.0.0 from before that declaration hold the layout position of the note there, and eight test fixtures are such files. The other attributes need no declaration, because no version wrote a layout position in them.
- The `<key>` at the start of a line belongs to the line and not to an element, so it has no offset. The first tempo of the first measure belongs to the song, so it has none either. The user decided that it stays so, and that the attribution moves up and down only, as now.
- Add to `MusicXmlUnits` one helper that writes a `UserOffset` to the two attributes of an element, and one that reads a `UserOffset` from them. Both use the conversions of fix 36. A staff element uses the horizontal conversions alone.

**The types of the load:**

- `PendingEnding`, `PendingTrill` and `PendingTuplet` hold a `UserOffset offset` in place of `double yOffsetSs`, and lose the `@param yOffsetSs` line. `ReadAnnotation` holds a `UserOffset` in place of `userYOffsetSs`.
- In `MeasureMapper`, `WedgeStart`, `OpenTrill` and `OpenEnding` hold a `UserOffset`, and each tempo change and beat change that awaits its note holds one. In `NoteMapper`, so do `TupletMarker` and `TrillMarker`. `ProxyMusicAccess.EndingMarker` holds both attributes.
- `NoteMapper.NoteNotations` holds a map from an enum of the marks that move both ways (accent, staccato, fermata) to the `UserOffset` of each one that is present. It holds the dynamic's type and offset as one value, and the fall apart, because a fall has no offset. It holds the horizontal distance of the breath mark, `null` when the note has none.
- `NoteMapper.MappedNote` holds that distance of the breath mark in place of `hasBreathMark`. `MeasureMapper.walkNote` sets it on the breath mark that it appends.
- `MeasureMapper.applyFifths` sets the distance of the `<key>` on the `KeyChangeElement` that it appends.
- The old-format reader gives `UserOffset.NONE` for every mark, so an old file looks as it does now.

**Tests:**

- `io/musicxml/MusicXmlOffsetRoundTripTest`: a table of every class of `SealedTypes.leavesOf(OffsetMark.class)`, with every articulation type. Each keeps both distances, and the beam reads back with none. A second table of every class of `SealedTypes.leavesOf(StaffElement.class)`, and a grace note. Each keeps its horizontal distance, and the bar reads back with none. Assert that both tables cover the leaves. They replace `spanOffsetCases` and its coverage test. Change the class comment to agree.
- `io/musicxml/MusicXmlPositionStandardTest`: one case for each kind in the table above that has `relative-y`, and the sign of `relative-x` for each kind that has it. For a mark that is written in more than one place, each place has the values.
- `io/musicxml/MusicXmlSchemaTest`: give each mark of `fullSong` each distance that the table above lists, add the new attributes to `OPTIONAL_CONSTRUCTS`, and change the class comment.
- `io/musicxml/MusicXmlAnnotationTest`: the offset cases use both distances.
- `io/AnnotationIOTest`: an old annotation that states `<ypos>` or `<useryoffset>` is read with `UserOffset.NONE`. Use `readAnnotationAndOffset`.
- `TupletLoadPassTest`: the offset has both distances.
- The tests that move a note call `setUserXOffsetSs`.
- Every other test that calls a deleted getter of a mark compares `getUserOffset()` as one value. This includes `offset()` in `e2e/AnnotationDialogKeepsOffsetTest`.

**Result:** A saved file held only a part of how far the user moved a mark. A moved dynamic, fermata, accent, staccato, tempo change, beat change, breath mark or key change went back to its normal place when the song was opened again. An annotation, a tuplet, a trill and an ending kept how far they were moved up or down, and lost how far they were moved sideways. Now the file holds both distances for every mark that MusicXML has a place for, and the reader gives them back. A mark that has two ends or several brackets states the distances on each of them, so another program moves the whole mark and does not bend it. A moved barline, repeat or beam still goes back to its normal place, because MusicXML has no place for it. No part of the app can move a mark yet, so a user sees no change now.

In the code, a staff element now holds only a sideways distance, because layout never moves one up or down. The type that the other marks share is now `OffsetMark`, and only those marks can extend it. An old-format file opens as before, with every mark where layout puts it.

The tests differ from the section in one detail. The two tables are in files of their own, `MovedMarkCase` and `MovedElementCase`, because the round-trip test and the test against the standard both use them. Each row states where the file holds the position, so a mark that the writer leaves out of one of its places fails. In addition, `DocumentValidation.attachUnique` has a second form that takes the distance, for the readers that attach a moved mark. The spec now also names the method that really applies the raw tier, because the one that it named does not exist. `X_OFFSET_PX` had no use left in the tests, so it is deleted, and so is its entry in `plans/px-rename.md`. The IDE inspections find no errors in the changed files that were inspected. Nothing was compiled and no test was run.
## ✅ Fix 5: Store the line of an open ending once

**Agent:** sonnet, medium

Use the result of fix 4: the record holds a `UserOffset`. In `io/musicxml/MeasureMapper`, the private record `OpenEnding` holds its anchor, which carries its line, and the line again.

Give `OpenEnding` two cases behind one private sealed interface, and let both hold the offset:

- one that awaits its first note, with the line on which the start was met, `null` before the first line;
- one that has its anchor, an `ElementInLine`, and no other line.

The interface answers the line for a damage report. Change `resolveEndings`, `closeEnding` and `dropOpenEnding` to use the cases. What the reader reports does not change.

**Result:** Before, the reader's record of an open ending held its anchor, which knows its line, and the line again, so the two could disagree. Now an open ending is either `AwaitingNote` (offset and the line the start was met on) or `Anchored` (anchor and offset, with the line read from the anchor). A damaged-ending report names the same line as before. No inspection errors; compile and tests are left to the final check.

## ✅ Fix 6: Give the old-format reader the shape of the MusicXML reader

**Agent:** opus, medium

**Guides:** `guides/conventions/testing-common.md`.

`io/LegacySongLoader.load` takes a file and turns each failure into a `SongLoadResult` itself, and its `read` from text is private. `io/SongFileLoader.loadMusicXml` does the same translation for the MusicXML reader.

- In `LegacySongLoader`, make `read(InputSource, Ss)` public, and add a public `read(File, Ss)` that calls it. Both return `SongLoad.LoadedSong` and throw. `read(File, Ss)` opens the file itself, as `MusicXmlReader.read` does, so that a missing file is an `IOException` and not a parse error.
- Delete `LegacySongLoader.load`. Add a private `loadLegacy` to `SongFileLoader`, beside `loadMusicXml`, with the translation that `load` had.
- In the contract of `SongFileLoader.load`, replace the reference to `LegacySongLoader#load` with the results that the deleted contract lists.

Tests:

- `io/LegacySongLoaderTest` asserts which failure gives which result, so it calls `SongFileLoader.load`. Change its class comment.
- `io/LegacyDamagedMarkTest`, `io/LegacyMusicDateTest`, `io/OriginalVersionReadTest` and `ReaderCase.readLegacy` in `io/musicxml/` pass text to `read(InputSource, Ss)`, and lose the temporary file, the check for success and the cast.
- `io/LegacyLyricsImporterTest` and `Fixtures.load` call `read(File, Ss)`.
- `ReaderCase.Read` takes no directory, because no reader needs one. Remove the `@TempDir` parameters that only supplied it.

**Result:** Before, the reader of old `.mssw` files decided itself which message a failure gives, while for MusicXML files the class that opens both formats decided it. A test could give the old reader only a file on disk. Now both readers work the same way: each takes a file or text, returns the song, and throws when it cannot. `SongFileLoader` alone turns a failure into the result that the user sees. Every `.mssw` file should give the same result as before, a missing file included. The contract of `SongFileLoader.load` now lists those results. The tests that hold a document as text pass it directly to the reader, with no temporary file.

Three things go further than the section states, so that no code is there twice:

- Both readers opened a file with the same statements, so these are now in a new class, `io/FileInputSource`.
- The results that both formats share (a damaged file, a file that cannot be read, a refused song) are decided once in `SongFileLoader.load`. `loadLegacy` and `loadMusicXml` decide only the results of their own format.
- Four test classes read old-format text, so they share `XmlFixtures.readLegacy`.

The inspections show no error. Nothing is compiled or run yet; the final check does that.

## ✅ Fix 7: Use one type for a pair of positions in the old-format reader

**Agent:** sonnet, medium

In `io/LineIO.LineReader`, endings hold the first and last position as an `int[]`, and `TrillPair`, `HairpinEntry` and `BeamPair` are three records with the same two fields. `endsIn` takes the two positions as loose numbers.

- Add one private record for the pair, and use it for endings, trills, hairpins and beams. Delete the three records and the array.
- `TupletSegment` holds its number beside such a pair.
- `endsIn(Line, pair, String)` takes the pair.
- `forEachIndexPair` passes the pair to its consumer.

Do not use `ElementRange` for the pair. Its constructor throws for a reversed pair, and the positions are unchecked until `endsIn` runs `DocumentValidation.requireIndexInRange`.

**Result:** The old-format line reader kept the first and last position of a mark in four different shapes: a bare two-number array for endings and three identical records for trills, hairpins and beams. It now has one private record, `IndexPair`, for all of them. Tuplets hold it beside their number, `endsIn` takes it, and `forEachIndexPair` hands it to its consumer. Nothing a user sees changes; a corrupt position is still rejected at the same point. No compile or test was run, as the fix rules say; IDE inspections found no errors.

## ✅ Fix 8: State the promises about endings on the method that places them

**Agent:** opus, medium

**Guides:** `guides/subsystems/span-invalidation.md`.

The contract of `SpanLoadPass.run` speaks for endings, which only `runEndings` takes. It also says that of two endings that "sit back to back" the later is dropped. That is false when a repeat opens between them (see the class comment of `Ending`).

In the contract of `run`, delete the link to `PendingEnding#spanning` and the clause about two pending endings.

Give `runEndings` this contract in place of "As `run`":

- "A pending ending is well formed when {@link Ending#spanning} accepts its range, judged against the endings already added."
- "Of two that share an element, the later in {@code pendingEndings} is dropped. An ending whose split closes no open repeat section is dropped too, such as the later of two back-to-back endings with no repeat opened between them."
- `@param pendingEndings`: the endings the reader found in {@code song}.
- `@effects`: adds an ending to its anchor's line for every pending ending not dropped; records to the load's report, in the order of {@code pendingEndings}, every one dropped, as {@link Spanning.Refused#entryAt} states it on its line.

Keep `run` and `runEndings` as two methods.

**Result:** Two methods place marks when a song loads: `run` for hairpins, beams and trills, and `runEndings` for first and second endings. The description of `run` made promises about endings, which it never receives, and said that the later of two endings side by side is always dropped. That is wrong: both stay when a new repeat opens between them. The description of `run` now covers only its own marks. `runEndings` has its own, which says when an ending is dropped and that each dropped one is reported. It also has an opening sentence and a line for the `song` parameter, in the form that `run` uses. Only descriptions changed, so every song loads as before. No compile or test was run, as the fix rules say; IDE inspections found no errors.

## ✅ Fix 32: Test two endings in one song

**Agent:** sonnet, medium

Use the contract of `SpanLoadPass.runEndings` from fix 8. Every load test places at most one ending. Add a test class `EndingLoadPassTest` with three cases:

- Two endings that share an element. The first stays. The second is reported with `ChangeReason.General.ENDING_OVERLAP`.
- Two back-to-back endings with no repeat opened between them. The first stays. The second is reported with `ChangeReason.General.ENDING_NO_OPEN_SECTION`.
- Two endings in two repeated sections. Both stay, and the report is empty.

**Result:** Before, every test of the load placed at most one ending, so nothing checked how the load judges a second ending against the first. Now `EndingLoadPassTest` loads one song with two endings in each of three cases: two that share a note (the second is dropped and reported as an overlap), two back to back with no repeat opened between them (the second is dropped and reported as having no open section), and two in two repeated sections (both stay, nothing is reported). In practice a file with such endings keeps the first and tells the user what happened to the second. To build these songs I added `SongFactory.loadCompactSongWithEndings`, which takes a list of ending ranges; `loadCompactSongWithEnding` now calls it. I ran no compile and no test, as the fix rules say, so the cases' element indices are checked only against the code by reading.

## ✅ Fix 9: State that only a load makes a `LoadedSong`

**Agent:** sonnet, low

Replace the Javadoc of `SongLoad.LoadedSong` with: "A loaded song, open for editing, with the report of what the load changed. Only {@link SongLoad#run} makes one, so the song has passed every load stage, and the report is the report of that load."

**Result:** The comment on `LoadedSong` only said what the type held. It now also says that only a load makes one, so a reader can rely on the song having passed every load stage and on the report being that load's report. No behavior changed.

## ✅ Fix 35: State only the phase invariant on the load phases

**Agent:** haiku, low

In `SongLoad`, replace the Javadoc of each private record. Keep the comments on their methods.

- `RawLoad`: "A load whose song is as its reader built it, with the marks the reader left for the load to place."
- `KeyedLoad`: "A load in which every inherited key is settled, and the marks are not yet placed."
- `StampedLoad`: "A load in which every note holds a stamped accidental, and the marks are not yet placed."
- `PlacedLoad`: "A load in which every mark the file carried is placed or reported, and the repairs that remove and replace elements have not run."

**Result:** The four private records of `SongLoad` each opened with a description of their phase ("The first phase of a load: ..."). Each Javadoc now states only the invariant that the phase holds, as the section gives it. The method comments are unchanged. Behavior is unchanged; this is a documentation-only edit. The inspection run on `SongLoad.java` reported no errors. No tests were run, because the final check runs them once all fixes are made.

## ✅ Fix 10: Rename `LineJudgedSpan`

**Agent:** sonnet, low

Rename the interface `LineJudgedSpan` to `LineJudgedPendingSpan`, because it is a pending span and not a span. Use `ide_refactor_rename` with `relatedRenamingStrategy: "none"`. The new name must stand in `guides/subsystems/span-invalidation.md` and in the target list of `plans/design-pass-33/record.md`. Restore the old name in `plans/design-pass-33/findings-3.md` and in this file if the rename changed them.

**Result:** The interface `LineJudgedSpan` is now `LineJudgedPendingSpan` in the code, so its name says it is a pending span. The guide `span-invalidation.md` and the target list in `record.md` use the new name. The IDE rename did not touch Markdown, so `findings-3.md` and this file keep the old name.

## ✅ Fix 14: Take the consumer out of the comment on `PendingSpan`

**Agent:** haiku, low

In the Javadoc of `PendingSpan`, delete the sentence "A reader records what the file said here, and {@link SpanLoadPass} turns each pending span into a span on its anchor's line or drops it." Keep the sentence that a pending span is not a span and that nothing outside the load path sees one.

**Result:** The Javadoc of `PendingSpan` no longer names `SpanLoadPass` or describes what the load does with a pending span. It now says only that a pending span is not a span and that nothing outside the load path sees one. No code changed.

## ✅ Fix 11: Name the facts that the note mapper returns

**Agent:** sonnet, medium

Use the result of fix 4, which already changed these records in `io/musicxml/NoteMapper`. Adjacent booleans can be swapped and still compile.

- `MappedNote` has "used a retired accidental" and "dropped a lyric" side by side. Give it an `EnumSet` of an enum with those two facts. `map` adds a fact to the set, and `MeasureMapper.walkNote` asks the set.
- `TupletMarker` and `TrillMarker` each have `start` and `stop` side by side. Give both a set of one shared enum with the two ends, because one note can hold both. Change `resolveTuplets` and `resolveTrills` in `MeasureMapper`.

**Result:** The note mapper used to return its facts as adjacent booleans (`usedLegacyAccidental` and `droppedLyric` on a mapped note, `start` and `stop` on a tuplet marker and a trill marker), which could be swapped without a compile error. A mapped note now holds a set of `NoteMapper.NoteFact` values, and each marker holds a set of the shared `NoteMapper.SpanEnd` (`START`, `STOP`), so a note can hold both ends. `MeasureMapper` asks the sets. Behavior is unchanged. Nothing was compiled; the final check does that.

## ✅ Fix 12: Say that a song starts with no barline or repeat

**Agent:** sonnet, medium

`SongStartRule` and `StaffElementRun.leadingBars` remove every barline and every repeat at the start of a song. Their Javadocs say "barline", which in `ElementType` excludes a repeat. The message to the user says "a barline or a repeat".

- Say "barline or repeat" for every such use in the Javadocs of `SongStartRule`, `SongStartRule.removeLeadingBars`, `StaffElementRun.leadingBars` and `Line.removeLeadingBars`, and in the class comment of `LeadingBarLoadTest`. Leave "barline" where it means the song's terminal. Rename no method.
- Add a case to `LeadingBarLoadTest` for each type of `StaffElementFactory.barTypes()` but the final double barline: a bar of that type, then two notes. The bar is removed and reported.

**Result:** The Javadocs of the start rule, its removal method, the run's leading-bars method and `Line.removeLeadingBars` said "barline" although the code also removes repeats. They now say "barline or repeat"; the terminal stays "terminal". `LeadingBarLoadTest` had no case with a repeat at the start. It now has one case for each bar type but the final double barline (a bar, then two notes): the bar is gone, the two notes and the terminal remain, and one removal is reported on the first line. Not run; the final check runs it.

## ✅ Fix 13: Delete the comment on `LyricRun.endChainsAround`

**Agent:** haiku, low

Delete the Javadoc of `LyricRun.endChainsAround`. It repeats the name.

**Result:** The method `LyricRun.endChainsAround` had a Javadoc that restated its name. It now has no Javadoc. Its behavior is unchanged, and no call site, test or guide needed a change. Import optimization reported no other change in `LyricRun.java`, and the IDE inspections found no errors.

## ✅ Fix 17: Check the notes, number and ratio of a loaded tuplet

**Agent:** sonnet, low

Use the result of fix 4. `TupletLoadPassTest.testAPendingTupletIsAddedWithItsRatioAndOffset` checks neither the range nor the number of the tuplet, and checks the whole ratio only when the file states one. In both rows, assert that `range()` is `SPAN`, the grade is a triplet and the ratio is `TWO_CROTCHETS`. Remove the `if`, and the check of the normal notes that the ratio covers.

**Result:** The test checked the tuplet's normal-note count, and checked the whole ratio only when the file stated one. It now checks, in both rows, that the tuplet covers the three notes, is a triplet, has the ratio of two crotchets and carries the stated offset. A tuplet that loads over the wrong notes or with the wrong ratio now fails the test, whether the file stated the ratio or the load derived it.

## ✅ Fix 31: Test a tuplet ratio that another beat gives

**Agent:** sonnet, medium

**Guides:** `guides/subsystems/song-tempo.md`.

`TupletLoadPass.run` derives an absent ratio "at the beat in effect at the tuplet's anchor". Both rows of `TupletLoadPassTest.addedCases` use the default beat. Add a case in which a tempo change to `SongFactory.DOTTED_BEAT_TEMPO` stands in front of a tuplet with no stated ratio. Use notes whose derived ratio under the dotted beat differs from the ratio under the default beat. Expect the ratio of the dotted beat on the tuplet and in the report.

**Result:** Both derived-ratio rows of `TupletLoadPassTest` used the default beat, so nothing showed that the pass reads the beat at the tuplet's first note. A new test, `testAnAbsentRatioIsDerivedAtTheBeatThatAnotherTempoGives`, loads five crotchets with a quintuplet that states no ratio and a tempo change to the dotted-crotchet beat on the first note. Under the default beat that quintuplet would be five in the time of four crotchets. The test expects five in the time of three, on the tuplet and in the report entry. It is a separate test, not a row of `addedCases`, because that test fixes the grade at a triplet; `pendingOver` gained a grade parameter, with the old form kept for the triplet callers. Not run: the final check compiles and runs it, and the derived 5:3 comes from reading the validator's span rules, not from a run.

## ✅ Fix 18: Assert only the type of the refusal for a bad speed

**Agent:** sonnet, low

`SongLoadTest.testALoadWhoseRepairTakesTheMarkThatKeptALaterBeatChangeInRangeIsRefused` compares text in the exception's message, which `SongLoad.run` does not promise. Assert only that the exception is a `SpeedOutOfRangeException`. Remove `offender` from `RefusedLoadCase` and its rows. Add no test of the place, because `TempoMapTest` covers `TempoMap.firstOutOfRange`.

**Result:** The test used to check that the refusal's message named the line and element of the offending mark, which the load does not promise. It now checks only that the load is refused with a `SpeedOutOfRangeException`. The `offender` field and its two row values are gone from the test's case record.

## ✅ Fix 30: Test that a bad speed on a removed mark does not refuse the file

**Agent:** sonnet, medium

**Guides:** `guides/subsystems/song-tempo.md`.

`SongLoad.run` judges the speeds "once the load stages have removed every mark that the song cannot keep". `SongLoadTest` has only songs that are refused. Add a parameterized test with two songs, each with a beat change that takes the speed out of range: one on a barline, and one on the first element. The song loads, the mark is gone, and the report names its removal.

**Result:** `SongLoadTest` had only songs the load refuses. It now also has a parameterized test with two slow songs whose beat change takes the speed out of range, one on the first element and one on a barline. Each song must load, the beat change must be gone, and the report must name its removal. Not run: the final check runs it.

## ✅ Fix 29: Test that slides are judged before final barlines are removed

**Agent:** sonnet, low

`SongLoad.PlacedLoad.repair` runs the glissando stage before the terminal stage, because the removal of a final barline can put a note behind a glissando that led to the barline. Add a row to `SongLoadTest.orderCases`: a note with a glissando, a final double barline and a note. Expect no glissando on the first note, and the entry `GLISSANDOS_REMOVED` before `FINAL_BARLINES_REMOVED`.

**Result:** `SongLoadTest.orderCases` has a new row. A song of a glissando note, a final double barline and a note now has a test that expects the first note to lose its glissando and the report to list the glissando removal before the final barline removal. Before, nothing pinned that order of the two stages. Imports of `SongLoadTest` are optimized; the inspections show no error. Nothing was compiled or run.

## ✅ Fix 19: Delete two tests of an empty song

**Agent:** haiku, low

`io/musicxml/FileWithNoLineReadTest` covers the promise for a song with no line. Delete `SongLoadTest.testALoadWhoseBuildAddsNoLineGivesASongOfOneLineAndNoReportEntry`, and the last row of `LeadingBarLoadTest.loadCases`, "a song built with no element loads holding only its terminal and reports nothing".

**Result:** Two tests that repeated the empty-song promise are gone. `SongLoadTest` no longer has the test that loads a song whose build adds no line, and `LeadingBarLoadTest.loadCases` no longer has its last row for a song built with no element. The promise is still covered by `FileWithNoLineReadTest`. Imports were optimized in both files. Nothing was compiled or run, because the final check runs once after every fix.

## ✅ Fix 20: Delete the tie rules that the MusicXML test repeats

**Agent:** sonnet, low

**Guides:** `guides/subsystems/ties.md`.

`SongLoadTest` covers a beam over two tied notes, and `TieLoadPassTest` covers a tie on a rest or a grace note. In `io/musicxml/MusicXmlTieTest`, delete `testAFileThatBeamsTheTwoNotesOfATieLoadsWithTheTieAndWithoutTheBeam` and `testOnlyANoteCarryingATieStartIsTied`, with the helpers that only they use. Reduce the class comment to its first sentence.

**Result:** `MusicXmlTieTest` used to also check a beam over two tied notes and a tie start on a rest or grace note, which `SongLoadTest` and `TieLoadPassTest` already cover. It now holds only the write-and-read round trip and the writer markers. The two tests, the beam and marker-case helpers, the start-marker constant and the unused imports are gone, and the class comment is one sentence. `MusicXmlTieTest` was run and passed.

## ✅ Fix 23: Name the old-format tuplet test for both of its outcomes

**Agent:** sonnet, low

Use the result of fix 6. In `io/LegacyDamagedMarkTest`:

- Rename `testATupletNumberThatTheFileStatesWronglyIsReported` to `testATupletTakesTheNumberTheFileStatesAndANumberNoTupletHasIsReported`.
- Change the class comment: the class covers a tuplet number that the file states, states wrongly or leaves out, and a dynamic that it states wrongly.
- Add a row for a valid number other than three that the load accepts for the notes of the line, with no entry.

**Result:** The old-format tuplet test was named for failures only and had no row for a number the file states correctly. It is now named for both outcomes, the class comment says it covers a number that is stated, stated wrongly or left out, and a new row shows that a stated 6 gives a sextuplet with nothing reported. I used 6, not 5: the load drops a tuplet of three quavers under 5 as not notatable, so 6 is the valid number other than three. Ran `LegacyDamagedMarkTest`: 6 passed.

## ✅ Fix 24: Use `Hairpin.Kind.opposite()` in the paste test

**Agent:** haiku, low

In `PasteSpanReconciliationTest.destinationGoesFragmentStaysCases`, in `ui/clipboard/`, replace the nested stream and its filter with one case for each `Hairpin.Kind`. The fragment's kind is `destinationKind.opposite()`.

**Result:** The paste test that checks a straddled hairpin is removed while the fragment's hairpin is kept used a nested stream that paired every kind with every other kind and filtered out the same-kind pairs. It now makes one case per kind, and the fragment's hairpin is the opposite kind, so the cases are the same two-kind pairs, with less code. Not compiled or run here; the final check does that.

## ✅ Fix 33: State and test what a breath mark can follow

**Agent:** sonnet, medium

In the contract of `BreathMarkLoadPass.run`, change the invariant to: "afterwards every breath mark in {@code song} stands immediately after a pitched note or a rest; a grace note is not a pitched note".

Add a parameterized test to `BreathMarkLoadPassTest` with one row for each `ElementType.Kind` in front of a breath mark. The breath mark stays after `NOTE` and `REST`. After every other kind it is removed and reported. Derive the rows from `ElementType.Kind.values()`, so that a new kind reaches the test. A key change needs a barline in front of it.

**Result:** The contract of `BreathMarkLoadPass.run` now says that a grace note is not a pitched note, so a breath mark after a grace note is removed. `BreathMarkLoadPassTest` has a new test with one row for each element kind, built from `Kind.values()`. Its helper switches over the kind with no default, so a new kind stops the test from compiling until it gets a row. Before a breath mark, a pitched note or a rest keeps it. Every other kind (grace note, barline, repeat, another breath mark, key change) removes it and reports the line. Not compiled or run, as the rules for a fix require.

## ✅ Fix 15: List the musical promises for the adversarial review

**Agent:** opus, medium

**Guides:** `guides/concepts/lyrics.md`.

Use the results of fixes 1 and 2. The section *Domain promises decided* of `plans/design-pass-33/record.md` is empty. Add these promises, in the five-line form that `.claude/skills/design-pass/reference/classification.md` shows, grouped by class:

- `LyricLoadPass.repair`: after a load, each note and each grace note that can bear a syllable, and that stands between two syllables of one word, holds the word's carrier. This holds also when the load removed a glissando there.
- `LyricRun.normalizeGracePair`: a syllable that moves from a host to its grace note keeps its melisma, to the note that the melisma ended on.
- `LyricLoadPass.repair`: when a paired grace note and its host both hold a syllable, the load keeps the grace note's. A word that the grace note's syllable continued ends on it. The melisma that the deleted syllable started goes with it.

**Result:** The list of musical promises in the record was empty, so the adversarial review had nothing to confirm. It now holds four entries: the three above, and one that Fix 2 added. That one says that a melisma that runs over a grace note into a syllable on the host ends before the grace note. Each entry gives the promise, what the app does now and did before this pass, the other readings that a musician could defend, and the search for an earlier decision. The search found that two parts were decided before this pass, and the entries say so: a note between two syllables of a word holds the word's carrier, and a load keeps the grace note's syllable when both notes hold one.
## ✅ Fix 16: Correct the register row of the load

**Agent:** haiku, low

Use the result of fix 10. In `plans/design-pass-register.md`, in the row of system 33, remove `RawLoad`, `KeyedLoad`, `StampedLoad`, `PlacedLoad` and `LeadingBarLoadPass` from the list of types. Add `ElementInLine`, `MarkEnds`, `LyricLoadPass` and `LineJudgedPendingSpan`.

**Result:** The row of system 33 in the register listed five types that no longer exist in the source: `RawLoad`, `KeyedLoad`, `StampedLoad`, `PlacedLoad` and `LeadingBarLoadPass`. Those five are removed. The four types that the load now uses, `ElementInLine`, `MarkEnds`, `LyricLoadPass` and `LineJudgedPendingSpan`, are added at the end of the list. All four exist as source files under `src/main/java/songscribe/dom/`. No other text of the row changed.

## ✅ Fix 37: Delete the dead code of the MusicXML writer

**Agent:** sonnet, low

Three places in `io/musicxml` hold code that has no effect. The written file does not change, so no test changes.

- `MusicXmlUnits.formatSsAsTenths` has no caller. Delete it. The Javadoc of `ssAsTenths` and the comment on `POSITION_DECIMAL_PLACES` say that the number of decimals makes an attribute agree with the text that this method gives, and the program writes no such text. Change the Javadoc of `ssAsTenths` to: "Rounds to {@value #POSITION_DECIMAL_PLACES} decimal places." Change the comment to: "MusicXML tenths are decimal. Two places is enough precision for every position value that SongScribe writes." Only `ssAsTenths` uses the constant and `ssToTenths`. Make the constant private, and put the body of `ssToTenths` into `ssAsTenths`. `specs/184b-page-setup.md` names `formatSsAsTenths` for the text of an element. Change that line to name `ssAsTenths` alone, because the generated classes take a `BigDecimal` for an element as well as for an attribute, as `HeaderBuilder` does for the page width.
- `ScorePartwiseBuilder.addSongTempoDirection` adds the tempo direction only when it is not `null`. `DirectionBuilder.buildTempoDirection` never returns `null`, because a song always has a tempo. Remove the check, and always add the direction.
- `NoteBuilder.buildNote` sets the variable `isRest` and never reads it. Delete the variable.

**Result:** The MusicXML writer held a text-formatting method with no caller, a check for a missing tempo direction that can never be missing, and an unused variable in the note builder. All three are gone, and `ssToTenths` is folded into `ssAsTenths`. The Javadoc and comment about attribute and text forms agreeing now say only that positions round to two decimals. The constant is private. `specs/184b-page-setup.md` names `ssAsTenths` alone. The written file is the same as before. Nothing differs from the section. Nothing was compiled, as the final check does that.

## ✅ Fix 38: State what a host's deleted syllable takes with it

**Agent:** sonnet, medium

**Guides:** `guides/concepts/lyrics.md`, `guides/conventions/testing-common.md`, `guides/conventions/testing-unit.md`.

When a paired grace note and its host both hold a syllable, `LyricLoadPass.repair` deletes the host's. The carriers that follow it go too, whether they continue its word or its melisma (`LyricChain.eraseWithCarriers`). Two cases of `LyricLoadPassTest.graceHostCases` check this, and the contract does not state it. The contract also says that each line whose lyrics a repair changed gets an entry. That is not so here: the carriers can run on to the next line, and only the line of the syllable gets one. The code is right, so change no production code but this Javadoc.

In the contract of `LyricLoadPass.repair`, replace the text of the {@link ChangeHeading#LYRICS_REMOVED} entry after its colon with: "a host's syllable is deleted, because its paired grace note holds one. The carriers that follow the syllable, of its word or of its melisma, are deleted with it. The entry is on the line of the syllable, and a line that loses only such carriers has none;"

Add a case to `LyricLoadPassTest.graceHostCasesIn`. The first line holds a paired grace note with the word-final "la", and a host with "ta" that starts a melisma. The second line holds a `MELISMA` carrier and a `MELISMA_END` carrier. Expect `la_`, `|` on the first line, only empty entries on the second, and one `syllableDroppedEntry`, for the first line.

In the section *Domain promises decided* of `plans/design-pass-33/record.md`, change the entry "a syllable on both notes of a pair":

- In *Proposing*, replace "The melisma that the deleted syllable started goes with it. The change report names each line that lost a syllable, and each line on which a word was ended." with: "The hyphens and the melisma that the deleted syllable started go with it. The change report names each line that lost a syllable, and each line on which a word was ended. It does not name a line that lost only hyphens or a part of the melisma."
- In *Today*, delete the sentence "The hyphens that the deleted syllable started go with it too, which the contract does not state." Replace "the notes of the deleted syllable's melisma kept their carriers" with "the notes after the deleted syllable kept the carriers of its word and of its melisma".
- In *Not settled*, replace "It says nothing about the word, the melisma or the report." with "It says nothing about the word, the hyphens, the melisma or the report."

**Result:** The contract of `LyricLoadPass.repair` did not say that a host's deleted syllable takes the carriers of its word and melisma with it, or that the report names only the syllable's own line. It now says both. A new case in `LyricLoadPassTest.graceHostCasesIn` checks the second: a melisma whose carriers run onto the next line gives one entry, for the first line. The record's entry for this promise now includes the hyphens and the partial-melisma lines. No production code changed. Not run: tests, per the fix rules.

## ✅ Final check

**Agent:** opus, medium

More than 20 test classes cover the fixes, so run the whole unit suite: `./scripts/test.sh unit`.

These classes cover the fixes:

- in `dom`: `LyricLoadPassTest`, `GracePairLyricsTest`, `LyricChainTest`, `TupletLoadPassTest`, `TupletValidatorTest`, `HairpinLoadPassTest`, `EndingLoadPassTest`, `SongLoadTest`, `LeadingBarLoadTest`, `StaffElementRunTest`, `BreathMarkLoadPassTest`, `TieLoadPassTest`, `KeyedMarksTest`, `AttachmentCopyTest`, `SpanCopyTest`, `ElementCopyIsDeepTest`, `ElementSubstitutionTest`, `LineSpansTest`, and `TerminalMoveTest` and `TerminalReplacementTest`, because fix 4 changes the assertion that they share;
- in `io`: `LegacySongLoaderTest`, `SongFileLoaderTest`, `LegacyDamagedMarkTest`, `LegacyMusicDateTest`, `OriginalVersionReadTest`, `LegacyLyricsImporterTest`, `AnnotationIOTest`;
- in `io/musicxml`: `MusicXmlPositionStandardTest`, `MusicXmlOffsetRoundTripTest`, `HeaderRoundTripTest`, `MusicXmlSchemaTest`, `MusicXmlAnnotationTest`, `MusicXmlDamagedNumberReadTest`, `MusicXmlTieTest`, `FileWithNoLineReadTest`, `SupportedFeatureTest`, and `UnknownLyricNumberReadTest` and `GraceGlissandoReadTest`, because fix 6 changes the `ReaderCase` that they use;
- in `layout`: `MovedMarkHeightTest`;
- in `ui`: `PasteSpanReconciliationTest` in `clipboard`, `AnnotationControllerTest` in `dialog`.

E2e: `AnnotationDialogKeepsOffsetTest.testAHandPlacedAnnotationEditedInTheDialogKeepsItsOffsetAndStaysSelected`. Fix 4 changes its helper `offset()`. Fix 36 changes the sign in its fixture, and the reader that gives the annotation its offset when the test opens that fixture.

**Result:** The whole unit suite ran: 3664 tests passed and 2 failed. Both failures were one case of `LyricLoadPassTest`, once in each script: the case from fix 38, where a deleted melisma runs onto the next line. The test was wrong, not the app. It expected a third, empty entry on the first line, for a final barline, but only the last line of a song has one. Fix 38 itself asks for two entries on that line. The case now expects those two. After the correction, `LyricLoadPassTest` and `LineSpansTest` ran again, and all 133 tests passed. The whole suite did not run again, because only that test changed. Every other expected value that a fix agent had taken only from reading passed unchanged, so each "not run" in the results above is now settled for the unit tests. The imports of all 94 changed Java files were optimized, which removed one unused import, from `LineSpansTest`. 

**E2e result:** `AnnotationDialogKeepsOffsetTest.testAHandPlacedAnnotationEditedInTheDialogKeepsItsOffsetAndStaysSelected` failed in its first run. The annotation dialog did not open. The cause is the Mac's lock screen, and not the app or the test, so nothing was changed. Revisions made: 0.

- The system log shows that the screen was locked at 10:11:40 and was still locked when the run ended at 11:21:52. The run woke the display at 11:21:37, and macOS showed the password field. The unlock did not complete.
- The test's first action is a click on the mode button, to enter Select mode. At the timeout the app was still in Edit mode, nothing was selected, and Undo was not available. So that click did not reach the app, and no later click shows any effect.
- Earlier unattended runs started with a locked screen too, but macOS unlocked it by itself when the run woke the display. Those locks came from the display going dim. This one was a direct lock, which needs the password.
- The annotation is where the test clicks. A temporary unit test, now deleted, read the fixture: the annotation is 3.25 staff spaces below its natural place, the same as before fix 36, and the center of its click area belongs to the annotation.

`scripts/test.sh` now stops an e2e run with a message when the screen stays locked for 5 seconds after the display wakes. A run with the screen still locked showed this message. The test then ran with the screen unlocked, and passed.
