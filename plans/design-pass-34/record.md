# Design Pass — `VoltaAlignmentFixtureTest`

Run by `/design-pass 34` — register row `34`, *MusicXML ending fixture test*.

**Status:** 🔄 in progress

**Target.** Production: none; the row names a test only, and `io/musicxml` is reviewed.
Tests: `src/test/java/songscribe/io/musicxml/VoltaAlignmentFixtureTest.java`, with its fixture
`src/test/resources/fixtures/volta-alignments.musicxml`. The mechanism that rewrites the fixture:
`scripts/test.sh` (`--generate-fixtures`), `build.gradle.kts` (`updateFixtures`), and the golden-file
section of `guides/conventions/testing-unit.md`.

| Step | Status | Gate | Plan | Notes |
|---|---|---|---|---|
| 1 Map | ✅ | ✅ | — | One system: how `MusicXmlWriter` writes an ending. Subject: `MeasureBuilder` and `EndingNumber`, with `dom.Ending` as input. No order to state, and no unclear owner. |
| 2 Class design | ✅ | ✅ | — | No code changed: step 5 builds what the step decided. |
| 3 Unrepresentable states and placement | ⏳ | ⏳ | — | |
| 4 Contracts | ⏳ | n/a | — | |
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

- **→ Step 3.** `VoltaCase` (`:121`), `standardCase` (`:238-241`) and `endingCase` (`:346-347`) take adjacent
  `StaffElement` parameters that a call can swap. `VoltaCase` becomes the row of the table that step 5 writes.
- **→ Step 3.** `MeasureBuilder.attachEndingAnchor` (`MeasureBuilder.java:515-521`) has two branches, a
  duration and `rightBarline()`, but `attachEndingEnd` (`:523-535`) has a third for `REPEAT_LEFT`, whose
  barline is a left one. Not checked: whether an ending can be anchored on a `REPEAT_LEFT`, through the
  editor or a load. If it can, the write is a defect. If it cannot, name what prevents it.
- **→ Step 4.** The comments at `:189-190` and `:199-201` and the Javadocs at `:235-236` and `:261-262` state
  the opening and closing rule of `dom.Ending`, which `MeasureBuilder` does not apply.
- **→ Step 5.** `SongFileLoaderTest:422` opens every file in the fixture directory, so it reads
  `volta-alignments.musicxml`. Decide with this fact whether the file stays.
- **→ Step 5.** No other test in `io/musicxml` compares the written barline and `<ending>` shape with an
  expected value, and none was found that writes and reads back a whole ending. Other tests of the ending
  markup: `MusicXmlPositionStandardTest:83`, `MusicXmlSchemaTest:173`, `MusicXmlOffsetRoundTripTest:75`,
  `MusicXmlBarlineReadTest:55`, `MusicXmlDroppedMarkReadTest:137,152,215`, `MusicXmlUnwrittenMarkReadTest:249`.

## Domain promises decided
