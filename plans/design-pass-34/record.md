# Design Pass — `VoltaAlignmentFixtureTest`

Run by `/design-pass 34` — register row `34`, *MusicXML ending fixture test*.

**Status:** 🔄 in progress

**Target.** Production: the row names a test only, but step 3 changed
`src/main/java/songscribe/io/musicxml/MeasureBuilder.java` and `NoteSpanBuilder.java` beside it.
Tests: `src/test/java/songscribe/io/musicxml/MusicXmlEndingTest.java`. Step 5 also changed the
contract of `src/main/java/songscribe/dom/Ending.java`, `scripts/test.sh`, `build.gradle.kts` and
`guides/conventions/testing-unit.md`.

| Step | Status | Gate | Plan | Notes |
|---|---|---|---|---|
| 1 Map | ✅ | ✅ | — | One system: how `MusicXmlWriter` writes an ending. Subject: `MeasureBuilder` and `EndingNumber`, with `dom.Ending` as input. No order to state, and no unclear owner. |
| 2 Class design | ✅ | ✅ | — | No code changed: step 5 builds what the step decided. |
| 3 Unrepresentable states and placement | ✅ | ✅ | — | Step 5 builds confirmation 5 of `findings-3.md`, the row of the table. |
| 4 Contracts | ✅ | n/a | — | Step 5 derives the table from the contract of `MeasureBuilder.buildLines`. |
| 5 Tests and test-only surface | ✅ | n/a | — | No test-only surface. |
| 6 Coverage and mutation | ✅ | n/a | — | One row added to the table, for an end bar that music follows. No mutation run. |
| 7a Suite gate | ✅ | n/a | — | |
| 7b Visual gate | ✅ | n/a | — | No checklist and no e2e run: no geometry or rendering changed. The one changed behavior is how a file is read, and `testing-e2e.md` keeps load fidelity in the unit tests; `MusicXmlEndingTest` holds it. |
| 8 Review | ⏳ | n/a | — | complete only when the user says it passed |
| 9 Close out | ⏳ | ⏳ | — | |

## Findings claimed

- `VoltaAlignmentFixtureTest` was changed by pass 12c and is untriaged: it compares only the `<part>`
  element of the document with the fixture `fixtures/volta-alignments.musicxml`.

## Findings raised

The findings agents reported them.


## Domain promises decided

`Ending.getEndBar`, for an end note that carries a breath mark before a double bar

  Proposing: no answer yet. The user decides whether the second bracket reaches the double bar and closes
  with a stroke down, as it does with no breath mark.

  Today: the breath mark stands between the note and the bar, so the bracket stops after the note and stays
  open. The file says `discontinue`.

  Also defensible: today's drawing. The closed bracket is favored, because a breath mark takes no time and the
  music after the note is still the double bar.

  Not settled: no line in *Settled promises*. The Javadoc of `getEndBar` before `331c68884` names the element
  right after the end, and says nothing of a breath mark.
