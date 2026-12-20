# Design Pass — `io/musicxml` writer

Run by `/design-pass 16c` — register row `16c`, *MusicXML writer*.

**Status:** 🔄 in progress

**Target.** Production: `src/main/java/songscribe/io/musicxml/MusicXmlWriter.java`,
`src/main/java/songscribe/io/musicxml/ScorePartwiseBuilder.java`,
`src/main/java/songscribe/io/musicxml/HeaderBuilder.java`,
`src/main/java/songscribe/io/musicxml/MeasureBuilder.java`,
`src/main/java/songscribe/io/musicxml/NoteBuilder.java`,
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
| 4 Contracts | ⏳ | n/a | — | |
| 5 Tests and test-only surface | ⏳ | n/a | — | |
| 6 Coverage and mutation | ⏳ | n/a | — | mutation is opportunistic |
| 7a Suite gate | ⏳ | n/a | — | |
| 7b Visual gate | ⏳ | n/a | — | |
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
  `reference/musicxml-4.0-schema/musicxml.xsd`. A difference between them makes the test accept a
  document the reader refuses, or the reverse. Row 16c decides whether the test uses the jar's
  schema or a test checks that the two agree.

## Findings raised

- **→ Step 2.** Unverified, from the step 1 symbol overview. `MeasureBuilder` is about 627 lines and holds
  six nested types (`ScoreState`, `ElementOutput`, `LineOutput`, `ElementSink`, `KeyTransition`,
  `EndingBracket`) and ending and barline logic. Hairpin writing is split between
  `ScorePartwiseBuilder.applyHairpins` and `insertWedge`, and `DirectionBuilder.buildHairpin*` and
  `buildWedgeDirection`. Song-tempo writing is split between `ScorePartwiseBuilder.addSongTempoDirection`
  and `DirectionBuilder`. (Step 2 answered: not a split; both stay. See `findings-2.md`, confirmation 9.)
- **→ Step 3.** `MeasureBuilder` should own the loop over lines (`ScorePartwiseBuilder.buildLines`), which
  makes `ScoreState`, `newScoreState` and `isAtFirstMeasure` private.
- **→ Step 3.** Song tempo is inserted after the build at index 0 of measure 1
  (`ScorePartwiseBuilder.java:146`); `buildLine` could emit it at the first measure.
- **→ Step 3.** Guards to test: `pmNote == null` returns in `addBeams`, `applyTies`, `addTupletBracket`,
  `applyTrills`, `addSlide`; null returns in `insertWedge` and `positionOf`; `attachBracket` null host;
  `LyricBuilder` `forCarrierKind == null → continue`, `syllabic == null`, redundant `lyrics.isEmpty()`;
  `BuildIndex` constructor check.
- **→ Step 3.** `KeyTransition.previous` is `@Nullable`; `HeaderText.encodingDate` is a `String` that
  `toEncodingDate` parses again; `CreditStyle` is chosen per `CreditType` at one call site, so a
  mismatched pair can be written; `NoteBuilder.buildNote` folds a breath mark as a side effect and
  returns null.
- **→ Step 3.** Duplication: the `relative -> { setRelativeX; setRelativeY }` lambda recurs at ten
  `MusicXmlUnits.writeOffset` call sites; `applyHairpins` holds two maps that could be two loops.
- **→ Step 5.** `MusicXmlWriter.toMusicXml(Song, Clock)` has one production caller, the other overload
  (`MusicXmlWriter.java:48`). Check for test-only surface.
- **→ Step 4.** Javadocs that describe a null return or a silent drop that step 3 removes:
  `MeasureBuilder.buildLine`, `ElementOutput.insertWedge`, `leftBarlineBeforeContent`, `attachBracket`,
  `positionOf`, `NoteBuilder.buildNote`, `foldBreathMark`. `SyllabicSequence.advance` changes its
  contract if decision 3 of `findings-3.md` builds. The `@param notes` clause of `BuildIndex` goes.
- **→ Step 5.** `SyllabicSequenceTest` follows decision 3 of `findings-3.md`. Decision 4 needs a
  round-trip case for a tuplet that ends on a barline. Check that `MusicXmlOutputFormatTest` pins the
  `<a/>` form of empty text. The schema-copy question (`MusicXmlSchemaTest.java:140` against the jar's
  schema) is a test question that step 3 did not settle.
- **→ Pass owning `dom`.** `Beam.Member` could carry "a member alone in a run has a stub"
  (`NoteSpanBuilder.hookValue`'s throwing arm). `Tuplet` allows a non-note end element.
- **→ Step 4.** `BuildContext` Javadoc says it holds nothing that varies per call, but it holds the
  mutable `BuildIndex`.

- **→ Step 7.** Decision 4 of `findings-3.md` turns the tuplet control off for a selection that ends on a
  bar or a breath mark, as the user settled. The three e2e methods that reach tuplets
  (`CheckMarkAfterUndoTest`, `CommandsAfterPlaybackTest` on the run of notes, `CancelKeepsTupletsTest`)
  passed after the change. The whole suite has not run against steps 2 and 3.
- **→ Step 4.** Built differently from `findings-3.md`: `ElementType.requireNoteValue()` replaces
  `Dottable.noteValue()` (the nullable storage is on `ElementType`); `CreditType.Style` stays as the
  parameter object of the style, held by each `CreditType`, so the free pairing is gone;
  `TupletValidator` refuses a span that begins or ends on a bar or a breath mark under both
  strictness modes (`PlacementFault.BAR_OR_BREATH_MARK_AT_END`), so a loaded legacy tuplet cannot
  reach the writer's throwing lookup. `Key.cancels` is documented, and `accidentalsFrom` calls it.

## Domain promises decided

- A tuplet is never offered on a selection that holds a bar or a breath mark, at its end or inside it
  (user, step 3; recorded in the register's *Settled promises*, *Tuplets*).
