# Design Pass — MusicXML parse path

Run by `/design-pass 16b2` — register row `16b2`, *MusicXML parse path*.

**Status:** 🔄 in progress

**Target after step 3.** Production: `src/main/java/songscribe/io/musicxml/MusicXmlParser.java`,
`SafeXmlParser.newHardenedStaxFactory` with its constants (`src/main/java/songscribe/io/SafeXmlParser.java`),
`MusicXmlBinding.newUnmarshaller` (`src/main/java/songscribe/io/musicxml/MusicXmlBinding.java`), the
warm-up path (`MusicXmlReader.warmUp`, `MusicXmlWriter.warmUp`, `MusicXmlSerializer.warmUp`,
`SongScribe.warmMusicXml` and `runWarmUp`), and the two `.xsd` resources below. Tests: as below.

**Target at step 0.** Production: the read side of
`src/main/java/songscribe/io/musicxml/MusicXmlSerializer.java` (the block from `LOG` to the end of
the class: `unmarshal`, `INPUT_FACTORY`, `SCHEMA`, `ENUMERATION_RULE`, `ENTITY_EXPANSION_LIMIT`,
`refuses`, `ParsedDocument`), `src/main/resources/songscribe/io/musicxml/xml.xsd`,
`src/main/resources/songscribe/io/musicxml/xlink.xsd`. Tests: the garbled-word cases of
`src/test/java/songscribe/io/musicxml/MusicXmlUnwrittenMarkReadTest.java`.

| Step | Status | Gate | Plan | Notes |
|---|---|---|---|---|
| 1 Map | ✅ | ✅ | — | One system, the MusicXML read pipeline (the read block of `MusicXmlSerializer`, `xml.xsd`, `xlink.xsd`; tests: the garbled-word cases of `MusicXmlUnwrittenMarkReadTest`); it takes `MusicXmlBinding` and ProxyMusic, and its one caller is `MusicXmlReader.java:48` (16d); no unowned state. |
| 2 Class design | ✅ | ✅ | — | |
| 3 Unrepresentable states and placement | ✅ | ✅ | — | |
| 4 Contracts | ✅ | n/a | — | |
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

- **From pass 16b1.** `MusicXmlSerializer` throws `DamagedDocumentException` for each parse failure
  (`:544`, `:552`, `:598`, `:603`), and it compiles the MusicXML schema once at class load (`:502-512`:
  `ENUMERATION_RULE`, the schema paths and `SCHEMA`, with `xml.xsd` and `xlink.xsd` as resources in
  `src/main/resources/songscribe/io/musicxml/`, because the proxymusic jar does not hold them). Its event
  handler refuses only the rule `cvc-enumeration-valid` (a word off its list) and a number that does not
  parse, and tolerates every other schema event: older SongScribe files are not schema-valid, so do not
  refuse every schema-invalid document. The check runs before the provenance and version checks, so a
  foreign file with an off-list word shows "Invalid format" (settled; see *Settled promises*). The
  garbled-word cases of `MusicXmlUnwrittenMarkReadTest` are the only test of the `cvc-enumeration-valid`
  match; they fail if the validator's message text changes. Row 16b2's tests include that class for those
  cases. The JAXB context lives in `io/musicxml/MusicXmlBinding.java`, which hands out a new
  `Unmarshaller` for each call (`MusicXmlSerializer.java:562`); a `Marshaller` or `Unmarshaller` is
  never shared between calls, and nothing else builds a `JAXBContext`. The read side is the block that
  starts at `LOG` (`MusicXmlSerializer.java:492`) and runs to the end of the class; it uses nothing
  from the write block above it, so lifting it is one cut. When it moves, the class Javadoc of
  `MusicXmlSerializer` ("and parses MusicXML into one") and the thread-safety paragraph (which is
  about `marshal`) change with it. `MusicXmlSerializer.warmUp()` (`:90`) marshals an empty score, and
  loading the class is what compiles `SCHEMA` (`:512`) and builds `INPUT_FACTORY` (`:518`) at startup;
  the Javadoc of `warmUp` names only saving. Once the read side is its own type, the write side's
  `warmUp` no longer loads it, so 16b2 gives the read side its own warm-up, keeps the schema compile
  at startup, and has `SongScribe.warmMusicXmlSerializer` (`SongScribe.java:125`, the daemon thread
  that catches `Throwable` because a failed one-time set-up is an `ExceptionInInitializerError`) call
  both; its name and Javadoc change then. `ParsedDocument.rootElement` and `version` cross as raw
  strings and are checked later (`SongMapper.java:64-93`); 16b2 step 3 decides whether they stay
  strings. The read side's `location` capture (`String[1]`, `MusicXmlSerializer.java:569`),
  `ENTITY_EXPANSION_LIMIT` (a string constant, `:496`, read at `:708`) and `LOG` (`:492`) were not
  examined by 16b1: check each. Everything above `LOG` was reviewed by 16b1 (`marshal`, `warmUp`,
  `OUTPUT_FACTORY` and the nested types listed in *Reviewed*); at its close 16b2 adds
  `MusicXmlSerializer` to *Reviewed* and removes the nested parenthesis there.

## Findings raised

Anything surfaced that was not this target's to fix, and anything a step turned
up that belongs to a later step's axis — the latter is picked up by that step's
findings document rather than argued where it was found. Harvested to the
register at step 9, before this file is deleted.

- **→ Step 5.** No case of `MusicXmlUnwrittenMarkReadTest` covers the `NumberFormatException` branch of
  `refuses` (`MusicXmlParser`); `MusicXmlDamagedNumberReadTest` (16d) was not read.
- **→ Pass 16d.** `MusicXmlReader.read(InputSource, Ss)` (`io/musicxml/MusicXmlReader.java:46`) admits
  a source with no stream; its parameter type is the owner of that invariant. It still declares
  `IOException`, which `parse` stops throwing under C4 of step 2.
- **→ Pass 16c.** `MusicXmlSchemaTest.java:140` validates against
  `reference/musicxml-4.0-schema/musicxml.xsd`, not the jar's schema that the parser compiles
  (`MusicXmlParser.MUSICXML_SCHEMA`): there are two schema copies.
- **→ Step 5.** `MusicXmlParser.parse` now promises each refusal (not well-formed, root, missing /
  unparseable / old version, off-list word, unparseable number) and that a stream is never closed;
  `MusicXmlReader.read` (16d) must carry them to its own contract. Cases for the root, version and
  well-formedness refusals and for the never-closed stream have no test yet.
- **→ Step 5.** The garbled-word tests depend on the validator's message prefix
  `cvc-enumeration-valid` (`ENUMERATION_RULE`).

## Domain promises decided

Every domain promise step 4 wrote that no earlier decision settles, grouped by class, in the
five-line form of `reference/classification.md`. Step 8 hands this list to the
review.

None. The step wrote no promise about music: the refusal set of `MusicXmlParser.parse` is app
behavior that the register's *Settled promises* (files that cannot open) and the load guide already
state.
