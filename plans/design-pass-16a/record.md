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
| 2 Class design | ⏳ | ⏳ | — | |
| 3 Unrepresentable states and placement | ⏳ | ⏳ | — | |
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

## Domain promises decided
