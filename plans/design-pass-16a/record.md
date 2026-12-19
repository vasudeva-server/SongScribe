# Design Pass — MusicXML format vocabulary

Run by `/design-pass 16a` — register row `16a`, *MusicXML format vocabulary*.

**Status:** 🔄 in progress

**Target.** Production, in `src/main/java/songscribe/io/musicxml/`: `AccidentalMapping.java`,
`AnnotationXml.java`, `BarlineStyleMapping.java`, `BeatUnitMapping.java`, `NoteTypeMapping.java`,
`PitchSpelling.java`, `SyllabicMapping.java`, `WedgeTypeMapping.java`, `MusicXmlTags.java`,
`MusicXmlUnits.java`, `XmlToken.java`, `CreatorType.java`, `CreditType.java`,
`MiscellaneousField.java`, `FontFields.java`, `SoftwareProvenance.java`, `SupportedFeature.java`,
and the three exceptions nested in `MusicXmlReader.java` (`ForeignSoftwareException`,
`UnsupportedVersionException`, `InvalidFormatException`; the rest of that file is row 16d's). In
`src/main/java/songscribe/io/`: `DocumentValidation.java`, `LyricNumbers.java`. Tests, in
`src/test/java/songscribe/io/musicxml/`: `BeatUnitMappingTest.java`, `SoftwareProvenanceTest.java`,
`SupportedFeatureTest.java`, `LyricScriptRoundTripTest.java`.

| Step | Status | Gate | Plan | Notes |
|---|---|---|---|---|
| 1 Map | ✅ | ✅ | — | |
| 2 Class design | ✅ | ✅ | — | |
| 3 Unrepresentable states and placement | ✅ | ✅ | — | |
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

- `SyllabicMapping.forExtendType` (`io/musicxml/SyllabicMapping.java:87`) reads a missing `type` as
  `StoredLyric.Extend.START`, "as for a legacy self-closed `<extend/>`". Only SongScribe-authored
  files are read, and nobody confirmed that a SongScribe writer ever wrote `<extend/>` with no
  `type`. If none did, the null branch is dead and the parameter is not `@Nullable`. If one did,
  the Javadoc names that writer.
- `LyricScriptRoundTripTest` and `LegacyLyricScriptTest` were changed by pass 9 and are untriaged:
  their subject is `io/LyricNumbers`, which script a lyric number names. At step 0,
  `LegacyLyricScriptTest` does not exist: commit `93349ac5` deleted it. Only
  `LyricScriptRoundTripTest` is left to triage.
- The other items claimed at step 0 belong to rows 16c, 16d and 16e by the map, and went back to
  the register tagged with those rows.

## Findings raised

- **→ Step 4.** The Javadoc of `MusicXmlReader` says that its three nested exceptions are thrown
  by the mapping classes and not by `MusicXmlReader`. Where the map moves the exceptions, that
  sentence goes with them.
- **→ Pass 16d.** `DocumentValidation.attachUnique` (both overloads) leaves for a type of the reader,
  beside `ReadAnnotation`: it writes the model, and every other member of `DocumentValidation` refuses
  or parses a value. Row 16d designs that type with its decision on how a reader writes an element,
  detached or on a line (`findings-2.md`, D4).
- **→ Pass 16d.** `MusicXmlUnits.parseIntOrThrow` and `parseDoubleOrThrow` trim and call the
  `DocumentValidation` member of the same name. Row 16d decides whether any caller needs the `trim()`,
  then deletes the wrappers or makes them a reader member (`findings-2.md`, C8).
- **→ Pass 16d.** A damaged SongScribe file is refused two ways: an `InvalidFormatException` gives
  `SongLoadResult.InvalidFileFormat` (`NoteMapper.java:152`, `SongFileLoader.java:126`), and
  `DocumentValidation.corrupt` gives `ParseError` (`MeasureMapper.java:898`). Which alert a damaged
  file shows is how the app acts: a question for the user.
- **→ Pass 16c.** Step 2 of pass 16a created `io/musicxml/Ticks` for the tick resolution
  (`DIVISIONS`, the six `*_TICKS`, `Ticks.of`), whose users are writer classes only. Row 16c owns
  it, and decides whether `NoteBuilder.performedTicks` joins it.
- **→ Step 3.** `MusicXmlUnits` mixes `Ss` and bare `double`: `horizontalOffset` returns `Ss`,
  `verticalOffsetSs` a `double`. `writeOffset` and `readOffset` wrap and unwrap `Ss` inside one
  expression (`:127`, `:133`).
- **→ Step 3.** The canonical constructor of `FontFields` accepts any two `MiscellaneousField`s;
  only `from(FontKey)` builds a valid pair.
- **→ Step 3.** `BarlineStyleMapping.forElementType` is `@Nullable` for `REPEAT_LEFT_RIGHT`;
  `MeasureBuilder.java:222` skips silently on null, and `:428` throws (a guard of row 16c).
- **→ Step 3.** `BeatUnitEntry.dotCount` is an `int` built from `unit.dotted() ? 1 : 0`.
- **→ Step 4.** `MusicXmlUnits` and `DocumentValidation` have no type Javadoc. The Javadoc of
  `PitchSpelling` says "to and from" but the type holds one direction. The comment on `NUMBER_1`
  in `MusicXmlTags` names a wedge number that nothing uses it for. The Javadocs of `CreatorType`,
  `CreditType` and `MiscellaneousField` name who writes them.
- **→ Step 5.** Tests build XML from table constants that step 2 can move or retype
  (`NoteTypeMapping.TYPE_*`, `BarlineStyleMapping.BAR_STYLE_*`, `LOCATION_*`, `REPEAT_BACKWARD`,
  `MusicXmlTags.SUPPORTS_BEAM`, `MusicXmlTags.TENTHS_PER_STAFF_SPACE`, `MusicXmlUnits.DIVISIONS`).
  `HeaderRoundTripTest.java:138` uses `FontFields.from`.
- **→ Step 4.** Where `findings-3.md` D2 refuses an unknown style, the Javadoc of
  `MeasureMapper.barlineElementType` (`:541`) says that `null` means only the invisible barline.
- **→ Step 4.** Where `findings-3.md` C1 holds, the comment at `MeasureBuilder:~224` ("passed over
  rather than failing the save") and the matching part of the `buildBarlineFor` Javadoc go.
- **→ Step 4.** The Javadoc of `NoteTypeMapping.noteValueForTypeToken` says "`typeToken` is already
  trimmed" outside a `@param` tag.
- **→ Step 5.** `MusicXmlCrossLineSpanTest:398` uses `MusicXmlTags.NUMBER_1` as a beam number, and
  `:375`, `:381` name `NUMBER_*`; they follow `findings-3.md` C4.
- **→ Step 5.** `HeaderRoundTripTest:138` follows `findings-3.md` C3; `MusicXmlDamagedNumberReadTest`
  follows C2.
- **→ Step 5.** The refusals that `findings-3.md` D1–D3, C4 and C5 add need tests.
- **→ Pass 16d.** `MeasureMapper.buildTempo` skips a `<metronome>` with no `<beat-unit>` or no
  `<per-minute>`, and `buildBeatChange` skips one whose `<metronome-note>` count is not two or whose
  note has no `<metronome-type>`, and drops it with `MarkDamage.UNREADABLE`. The writer emits
  neither. The user settled that a file with a mark SongScribe never writes is refused (register,
  *Settled promises*, *Marks SongScribe never writes*); row 16d applies it to each such reader guard,
  `applyWedges`' skip of a `<wedge>` with no `type` among them.

## Domain promises decided
