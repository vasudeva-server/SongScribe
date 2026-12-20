# Design Pass — `io/musicxml` writer

Run by `/design-pass 16c` — register row `16c`, *MusicXML writer*.

**Status:** 🔄 in progress

**Target.** Production: `src/main/java/songscribe/io/musicxml/MusicXmlWriter.java`,
`src/main/java/songscribe/io/musicxml/ScorePartwiseBuilder.java`,
`src/main/java/songscribe/io/musicxml/HeaderBuilder.java`,
`src/main/java/songscribe/io/musicxml/MeasureBuilder.java`,
`src/main/java/songscribe/io/musicxml/NoteBuilder.java`,
`src/main/java/songscribe/io/musicxml/NoteSpanBuilder.java` (made by step 2),
`src/main/java/songscribe/io/musicxml/DirectionBuilder.java`,
`src/main/java/songscribe/io/musicxml/LyricBuilder.java`,
`src/main/java/songscribe/io/musicxml/BuildContext.java`,
`src/main/java/songscribe/io/musicxml/BuildIndex.java`,
`src/main/java/songscribe/io/musicxml/Ticks.java`. Tests:
`src/test/java/songscribe/io/musicxml/MusicXmlSchemaTest.java`,
`src/test/java/songscribe/io/musicxml/MusicXmlBeamTest.java`,
`src/test/java/songscribe/io/musicxml/MusicXmlPositionStandardTest.java`,
`src/test/java/songscribe/io/musicxml/MovedMarkCase.java`,
`src/test/java/songscribe/io/musicxml/MovedElementCase.java`,
`src/test/java/songscribe/io/musicxml/MusicXmlRoundTripSupport.java`,
`src/test/java/songscribe/io/musicxml/VoltaAlignmentFixtureTest.java`.

| Step | Status | Gate | Plan | Notes |
|---|---|---|---|---|
| 1 Map | ✅ | ✅ | — | One system (the write pipeline, driven by `ScorePartwiseBuilder`); no order; no ownership question. |
| 2 Class design | ✅ | ✅ | — | Findings agent ab1e5c0564ea28484 wrote `findings-2.md`. |
| 3 Unrepresentable states and placement | ✅ | ✅ | — | Findings agent a54891e65b9a90bff wrote `findings-3.md`. |
| 4 Contracts | ✅ | n/a | — | |
| 5 Tests and test-only surface | ✅ | n/a | — | |
| 6 Coverage and mutation | ✅ | n/a | — | |
| 7a Suite gate | ✅ | n/a | — | |
| 7b Visual gate | ✅ | n/a | — | |
| 8 Review | ⏳ | n/a | — | complete only when the user says it passed |
| 9 Close out | ⏳ | ⏳ | — | |

*Gate* is the state of the step's document: ⏳ not written · 📝 written, and the
advisor check is not complete · 📖 checked, and a question for the user is open · ✅ resolved ·
n/a the step has no document. A map of step 1 that names one system and asks
nothing has no document, and its *Gate* goes straight to ✅. A gated step whose *Gate* is not ✅ has made no code change, so
a resume reads the document rather than the tree.

*Plan* links the step's execution plan once it has one, and is where a resume
picks up — take the first phase that plan's dashboard does not mark ✅. `—` means
the step is small enough to hold in one sitting.

*Notes* holds only a fact that a later step or a resume acts on and that no
other file holds, such as where a step with no plan stands — what is done and
what is left, so a new session can start there. It never records a decision,
because the step's findings document holds the decision and the tree holds the
result. It never records progress through a plan, because the plan's dashboard
holds that. When a step completes,
delete every note that no later step acts on. A finding for a later step goes in
*Findings raised*, not here.

## Findings claimed

Carry-forward items taken from the register at step 0, and what each turned out
to be. Deleted from the register when claimed.

- `MusicXmlSchemaTest` was added or changed by pass 12b and changed by pass 33,
  which gives each moved mark both distances. `MusicXmlPositionStandardTest`, `MovedMarkCase` and
  `MovedElementCase` were added by pass 33. All four are untriaged: their subject is the schema of
  what is written, and where a written file holds the position of a mark, and which sign it has.
  The two `*Case` classes are tables that the tests share.
- `io/musicxml/Ticks` holds the tick resolution (`DIVISIONS`, the six `*_TICKS`, `Ticks.of`);
  its users are writer classes only. Row 16c decides whether `NoteBuilder.performedTicks`
  (`NoteBuilder.java:433`) joins it.
- `MusicXmlTags` holds element names and attribute names, whichever classes use them,
  and `MusicXmlUnits` holds the conversion between staff spaces and tenths. A value that is not a name
  and that one builder alone uses (`COPYRIGHT`, the page and scaling values, `MODE_MAJOR`, `PART_ID`,
  `FIRST_MEASURE_NUMBER`, `STAFF_DISTANCE_TENTHS`, the stem and staff-position tenths) lives in that
  builder; do not move one back. `EndingBracket.number` is an `EndingNumber`
  (`io/musicxml/EndingNumber.java`), not a `String`. Mapping classes state only the writing direction
  (`toMusicXml`); the reading direction is a `MusicXmlLookup`. A table that must speak a value outside
  its closed enum keeps its own `@Nullable`/`isRetired` (`AccidentalMapping.java:77`).
- `MetronomeReorderer` (a private class of `MusicXmlSerializer`) moves
  `metronome-relation` before the last `metronome-note` of a `<metronome>`, because the generated
  model marshals the relation after every note. That is correct only when exactly one
  `metronome-note` follows the relation, and its Javadoc states that precondition
  (`MusicXmlSerializer.java:332-339`); `DirectionBuilder.buildMetricModulationDirection` must emit
  exactly that, and 16c's gate checks it.
- `ElementFormatter.characters` returns on empty text (`MusicXmlSerializer.java:285`).
  JAXB calls `characters` for an empty string value, and the return is what writes that element as
  `<a/>` and not `<a></a>`. 16b1 left the guard because a builder may set an empty string; 16c checks
  whether any builder does. If none can, the guard is dead and goes; if one can, the `<a/>` form is
  the file's promise for it.
- The write chain accepts an attribute only without a namespace or in the XML
  namespace (`xml:lang`): `NamespaceFreeHandler.attributeName` (`MusicXmlSerializer.java:161`)
  throws `IllegalStateException` for any other, which stops the save. Today only
  `HeaderBuilder.java:280` and `:389` (`setLang`) produce a namespaced attribute, and no builder uses
  `Link` or `getOtherAttributes`. A builder that sets an `xlink` attribute must change that method
  first. Every namespace declaration is dropped on purpose, because JAXB hoists an unused `xlink`
  declaration onto the root.
- `MusicXmlWriter.toMusicXml(Song)` and `toMusicXml(Song, Clock)` return the bytes of
  the file in UTF-8 and write nothing; they throw an unchecked exception when the song cannot be
  written. The encoding is named in one place, `MusicXmlSerializer.CHARSET` (`:62`), which also writes
  the declaration, so a caller never names a charset. Tests decode with `StandardCharsets.UTF_8`
  (`XmlFixtures.musicXmlDocument`). `MusicXmlOutputFormatTest` pins the exact bytes, and
  `MusicXmlSchemaTest` and the fixture tests pin the output of the builders.
- The MusicXML schema exists twice. The parser compiles the copy inside the
  proxymusic jar (`io/musicxml/MusicXmlParser.java:70`, `MUSICXML_SCHEMA`, with the bundled
  `xml.xsd` and `xlink.xsd` beside it in `src/main/resources/songscribe/io/musicxml/`), and
  `MusicXmlSchemaTest.java:140` validates written documents against the copy in
  `reference/musicxml-4.0-schema/musicxml.xsd`. They differ on purpose: the jar's copy is simplified
  for JAXB (its `metronome` is looser). The test keeps the W3C reference copy, because it is the
  stricter and independent check; no test compares the two.

## Findings raised

- **→ Step 9.** Step 6 deleted the glissando guards of `NoteSpanBuilder.applyGlissandos` (no next
  note, a grace note as the stop), which item 18 of `findings-3.md` kept: `hasGlissandoWithoutSecondNote`
  (`StaffElementRun`) with `isPitchedNote` excludes both, and the load pass and `Line.settleGlissandoOutOf`
  keep it true. The report of step 9 names this departure from the gate.

- **→ Pass owning `dom`.** `Beam.Member` could carry "a member alone in a run has a stub"
  (`NoteSpanBuilder.hookValue`'s throwing arm). `Tuplet` allows a non-note end element.

- **→ Step 8.** `OpenRefusedFileTest.testARefusedFileShowsTheFileErrorAlertAndTheOpenSongStays` failed
  once at step 7b (seed 6242163883215429791): after the OK click, the invalid-MusicXML alert still
  showed (`OpenRefusedFileTest.java:97`). Its steps reach no code this pass changed (it opens a fixture
  file cut in half, which fails before any load pass), so it was not a necessary target. Two more runs
  froze at startup. A thread dump shows the cause: `coreaudiod` does not answer, so the `midi-init`
  thread waits forever inside the static initializer of `libjsound` while it holds the dyld lock; the
  AppKit main thread waits for that lock, and the event thread waits for the main thread in
  `new JFrame`. The test passes no verdict until `coreaudiod` is restarted. Its other method did not run.

## Domain promises decided

- A tuplet is never offered on a selection that holds a bar or a breath mark, at its end or inside it
  (user, step 3; recorded in the register's *Settled promises*, *Tuplets*).
