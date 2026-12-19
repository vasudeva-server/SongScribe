# Design Pass — `io/musicxml`: the write side of `MusicXmlSerializer`

Run by `/design-pass 16b1` — register row `16b1`, *MusicXML output pipeline*. Split from row `16b` by step 1.

**Status:** 🔄 in progress

**Target.** Production: the write side of `src/main/java/songscribe/io/musicxml/MusicXmlSerializer.java`
(`marshal`, `marshalToString`, `OUTPUT_FACTORY`, `IndentingWriter` with `PendingAttribute`,
`MetronomeReorderingWriter` with `BufferedCall` and `Child`), and the new holder of the shared `JAXBContext`.
The read side belongs to row 16b2 and stays in the file until 16b2 takes it. Tests: no test class has the
write side as its subject; `MusicXmlRoundTripSupport.marshal` is a helper of row 16c.

| Step | Status | Gate | Plan | Notes |
|---|---|---|---|---|
| 1 Map | ✅ | ✅ | — | Findings agent a0ee055abff6877bc did not read `design.md`, `classification.md` or the two subsystem guides; the advisor (Fable) checked every item against them. |
| 2 Class design | ✅ | ✅ | — | Built: `MusicXmlBinding`, `ElementStream`, `NamespaceFreeWriter`; the file is a write block then a read block. Compile and 91 unit tests pass. |
| 3 Unrepresentable states and placement | ✅ | ✅ | — | Built: `byte[] marshal`, `StartTag`, `Attribute`, `Recording`; `MusicXmlWriter.writeSong` and `SongFileWriter` changed. Compile and 4101 unit tests pass. |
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

- **From the register, claimed at step 0 and returned to the register as `→ Pass 16b2` and `→ Pass 16c` by
  step 1, because the read side and the writer assumption belong to those rows.** `MusicXmlSerializer` throws `DamagedDocumentException` for each parse failure
  (`:172`, `:180`, `:226`, `:231`), and it compiles the MusicXML schema once at class load (`:98-108`:
  `ENUMERATION_RULE`, the schema paths and `SCHEMA`, with `xml.xsd` and `xlink.xsd` as resources in
  `src/main/resources/songscribe/io/musicxml/`, because the proxymusic jar does not hold them). Its event
  handler refuses only the rule `cvc-enumeration-valid` (a word off its list) and a number that does not
  parse, and tolerates every other schema event: older SongScribe files are not schema-valid, so do not
  refuse every schema-invalid document. The check runs before the provenance and version checks, so a
  foreign file with an off-list word shows "Invalid format". The garbled-word cases of
  `MusicXmlUnwrittenMarkReadTest` are the only test of the `cvc-enumeration-valid` match; they fail if
  the validator's message text changes. Row 16b's tests include that class for those cases.

## Findings raised

Anything surfaced that was not this target's to fix, and anything a step turned
up that belongs to a later step's axis — the latter is picked up by that step's
findings document rather than argued where it was found. Harvested to the
register at step 9, before this file is deleted.

- **→ Step 2.** `MusicXmlSerializer` is 871 lines with two nested filter classes and a record.
- **→ Step 3.** `indexOfChild` and `lastIndexOfChild` return `Integer`, and `null` means "not found".
  (`location`, a `String[1]` used as a mutable capture, is on the read side: check it and, if so, carry it to 16b2.)
- **→ Step 4.** The comment around `writeStartElement` in `IndentingWriter` carries contract text.
  (`ENTITY_EXPANSION_LIMIT` as a string constant is on the read side: carry it to 16b2 if so.)
- **→ Step 3.** `marshal(score, pw)` could return the `String`, which makes "`pw` untouched on failure"
  structural. `IndentingWriter.attribute` with `pendingElement == null` looks like an unreachable guard.
  `pendingAttributes.clear()` in `startElement` and `depth = 0` in the reorderer's `startElement` look
  redundant. `NamespaceFreeWriter.getProperty`, `flush` and `close`: check which calls JAXB makes. `depth` is derivable from `hasChildElements.size()`.
  `pendingElement` with `pendingAttributes` is one "pending element" value. "UTF-8" is written twice
  (`XML_DECLARATION`, `ENCODING`); whether `JAXB_ENCODING` has any effect is unverified.
- **→ Step 4.** The class Javadoc (`:56-62`) says "converts between"; its second paragraph is write-side
  only. The holder's Javadoc takes the fact at `:80-83`.
- **→ Pass 16b2.** `LOG`, `ENTITY_EXPANSION_LIMIT*` and `location` (`:197`) are read-side.
  `SongScribe.warmMusicXmlSerializer`'s name and Javadoc change when the warm-up splits.
- **→ Step 4 (from step 3).** The `marshal` Javadoc changes with step 3 Decision 1. The `flush` Javadoc and
  the "Dropped: see the class contract" comments go with Confirmations 2 and 3. The `NamespaceFreeWriter`
  class Javadoc must match the forms that remain. The reorderer's `null when no <metronome> is open` moves
  to the `Recording` field. The `INDENT` Javadoc moves with the constant.
- **→ Step 5 (from step 3).** Under Decision 1, three test helpers change shape:
  `MusicXmlRoundTripSupport.marshal`, `XmlFixtures.musicXmlDocument`,
  `VoltaAlignmentFixtureTest.writeVoltaAlignments`.
- **→ Pass 16c (from step 3).** Whether any builder emits an empty text value (the `characters("")` guard).
- **→ Step 5.** Nothing tests `marshal`, `IndentingWriter` or `MetronomeReorderingWriter` directly; round
  trips reach them only.

## Domain promises decided

Every domain promise step 4 wrote that no earlier decision settles, grouped by class, in the
five-line form of `reference/classification.md`. Step 8 hands this list to the
review.
