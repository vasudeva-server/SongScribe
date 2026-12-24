# Design Pass — `VoltaAlignmentFixtureTest`

Run by `/design-pass 34` — register row `34`, *MusicXML ending fixture test*.

**Status:** 🔄 in progress

**Target.** Production: the row names a test only, but step 3 changed
`src/main/java/songscribe/io/musicxml/MeasureBuilder.java` and `NoteSpanBuilder.java` beside it.
Tests: `src/test/java/songscribe/io/musicxml/VoltaAlignmentFixtureTest.java`, with its fixture
`src/test/resources/fixtures/volta-alignments.musicxml`. The mechanism that rewrites the fixture:
`scripts/test.sh` (`--generate-fixtures`), `build.gradle.kts` (`updateFixtures`), and the golden-file
section of `guides/conventions/testing-unit.md`.

| Step | Status | Gate | Plan | Notes |
|---|---|---|---|---|
| 1 Map | ✅ | ✅ | — | One system: how `MusicXmlWriter` writes an ending. Subject: `MeasureBuilder` and `EndingNumber`, with `dom.Ending` as input. No order to state, and no unclear owner. |
| 2 Class design | ✅ | ✅ | — | No code changed: step 5 builds what the step decided. |
| 3 Unrepresentable states and placement | ✅ | ✅ | — | Step 5 builds confirmation 5 of `findings-3.md`, the row of the table. |
| 4 Contracts | ✅ | n/a | — | Step 5 derives the table from the contract of `MeasureBuilder.buildLines`. |
| 5 Tests and test-only surface | ⏳ | n/a | — | |
| 6 Coverage and mutation | ⏳ | n/a | — | mutation is opportunistic |
| 7a Suite gate | ⏳ | n/a | — | |
| 7b Visual gate | ⏳ | n/a | — | |
| 8 Review | ⏳ | n/a | — | complete only when the user says it passed |
| 9 Close out | ⏳ | ⏳ | — | |

## Findings claimed

- `VoltaAlignmentFixtureTest` was changed by pass 12c and is untriaged: it compares only the `<part>`
  element of the document with the fixture `fixtures/volta-alignments.musicxml`.

## Findings raised

Lines are of `VoltaAlignmentFixtureTest.java` unless a file is named. The findings agents reported them.

- **→ Step 5.** No test writes and reads back an ending whose end note carries a breath mark. The reader
  must give the ending the note as its end (`SpanPairing.pairEndings`), not the breath mark.
- **→ Step 8.** An end note, then a breath mark, then a double bar: `Ending.getEndBar` answers `null`,
  because it reads only the next element, so the second bracket is drawn open and written
  `discontinue`. Whether the breath mark should open the bracket is a question for the user.
- **→ Step 5.** `SongFileLoaderTest:422` opens every file in the fixture directory, so it reads
  `volta-alignments.musicxml`. Decide with this fact whether the file stays.
- **→ Step 5.** No other test in `io/musicxml` compares the written barline and `<ending>` shape with an
  expected value, and none was found that writes and reads back a whole ending. Other tests of the ending
  markup: `MusicXmlPositionStandardTest:83`, `MusicXmlSchemaTest:173`, `MusicXmlOffsetRoundTripTest:75`,
  `MusicXmlBarlineReadTest:55`, `MusicXmlDroppedMarkReadTest:137,152,215`, `MusicXmlUnwrittenMarkReadTest:249`.

## Domain promises decided
