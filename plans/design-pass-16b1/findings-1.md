# Findings 1 — map of row 16b

## Decisions

### 1. Is `MusicXmlSerializer` one system or two?

Its static members split by direction. Write side: `OUTPUT_FACTORY`, `marshal`, `marshalToString`,
`IndentingWriter` (with `PendingAttribute`), `MetronomeReorderingWriter` (with `BufferedCall`, `Child`).
Read side: `INPUT_FACTORY` / `newHardenedInputFactory`, `SCHEMA` / `newSchema` / `schemaSource`, the two
`.xsd` resources, `unmarshal` (both overloads), `streamSourceFor`, `refuses`, `ENUMERATION_RULE`,
`parseFailureMessage`, `describeLocation`, `causeOf`, `closeQuietly`, `ParsedDocument`. The two sides share
only `CONTEXT` and `MusicXmlTags` (`MusicXmlSerializer.java:84`, `:188`, `:581`, `:714`). The write side
never touches `SCHEMA` or `INPUT_FACTORY`; the read side never touches `OUTPUT_FACTORY`, `IndentingWriter`
or `MetronomeReorderingWriter`.

- **A. Two systems, taken in the order write then read.** Write: the output pipeline. Read: the parse
  path. Pro: each has its own invariant (the write side keeps the exact text a file carries; the read side
  keeps the refusal policy and the no-fetch guarantee) and its own reason to change (a schema-order fix
  in a writer filter; a parser-hardening or validation change). Each gate then reads one concern. Con: the
  shared `CONTEXT` needs one owner (Decision 2), and `warmUp` serves both sides (Decision 3).
- **B. One system.** Pro: one class, no shared-state question. Con: a gate over it holds two unrelated
  filter classes and the whole of the read policy, about 870 lines of mixed invariants; a step 2 class
  design cannot name a type per invariant without choosing the same cut inside the pass.

**Decision:** A. Two systems: 16b1 write, then 16b2 read, both before 16c. The ground is separate
invariants and separate reasons to change, not size.

### 2. Who owns `CONTEXT`?

`JAXBContext.newInstance(ScorePartwise.class)` (`:84-92`) builds the binding model used by
`marshalToString` (`:322`) and `unmarshal` (`:190`). Nothing else uses it.

- **A. A package-private holder type in `io/musicxml` that both sides read.** Pro: one construction, one
  failure message, the "shared because creation is expensive" fact stated once. Con: a type that holds one
  field.
- **B. The first system in the order (write) owns it and the read side takes it from there.** Pro: no
  extra type. Con: the read side depends on the write side for a fact that is neither's; a change to the
  write side's types reaches the read side.
- **C. Each side builds its own context.** Con: the binding model is built twice, which `warmUp` exists to
  avoid on the event dispatch thread.

**Decision:** A, built in 16b1. The holder owns the JAXB binding and hands out a per-call `Marshaller` and
`Unmarshaller`. It carries the fact at `MusicXmlSerializer.java:80-83`. "Holds one field" is not a con.

### 3. Who owns `warmUp`?

`warmUp()` (`:124`, called once from `SongScribe.java:128`) marshals an empty score. It also forces class
initialization, so `SCHEMA` (compiled "far longer than reading a song", `:107`) and `INPUT_FACTORY` are
built as a side effect of a method whose Javadoc names only saving.

- **A. `warmUp` stays on the type the caller already names and calls both sides' initialization
  explicitly.** Pro: the caller keeps one call. Con: the type that keeps it depends on both systems.
- **B. Each system has its own `warmUp`, and `SongScribe.warmMusicXmlSerializer` calls both.** Pro: each
  system states what it warms. Con: the bootstrap names two types and must remember both.

**Decision:** B. Each system warms itself, and `SongScribe.warmMusicXmlSerializer` (`SongScribe.java:125-128`)
calls both. The compile of `SCHEMA` must still happen at startup, as class initialization does today. The
split of the warm-up is built when 16b2 splits the type; 16b1 keeps the write side's warm-up.

### 4. Whose is `ParsedDocument`?

`ParsedDocument(score, rootElement, version)` is made by `unmarshal` and read by `SongMapper.checkFormat`
and `SongMapper.map` (`SongMapper.java:43`, `:65`); `rootElement` and `version` exist only for
`checkFormat`'s root-element and version gate (`SongMapper.java:64`), which row 16d owns. Provenance is
checked by `HeaderMapper.checkProvenance`, not by `checkFormat`.

- **A. It stays with the read-side system of row 16b.** Pro: the producer owns its result type. Con: the
  fields exist for a consumer's gate, so a change to that gate edits row 16b's type.
- **B. It goes to row 16d beside `SongMapper`, and the read side of row 16b returns it.** Con: row 16b's
  `unmarshal` then names a type from a later row.

By *An item that spans two systems belongs to the later one*, B is the default; state here if A is sound.

**Decision:** A. The producer defines its result type, and 16d takes it: this is the order rule, not a
spanning item. 16b2 step 3 decides whether `rootElement` and `version` cross as raw strings.

### 5. Who owns the refusal policy of `refuses` and the order of the checks?

`refuses` (`:239`) refuses a number that does not parse and a `cvc-enumeration-valid` message, and
tolerates every other schema event; the check runs inside `unmarshal`, before `SongMapper.checkFormat`, so
a foreign file with an off-list word shows "Invalid format" (the record's claimed finding). The only test
of the `cvc-enumeration-valid` match is `MusicXmlUnwrittenMarkReadTest` (row 16d).

- **A. The policy stays in the read-side system of row 16b, and row 16d's gate reads it as a given.** Pro:
  the validator and its message text are here. Con: what a foreign file shows is decided by the order of
  two rows' code.
- **B. The enumeration check moves behind `checkFormat` in row 16d, so a foreign file is refused as foreign
  first.** Con: it needs the schema events to be held until after the gate, so the read side must return
  them rather than refuse, which changes `ParsedDocument` (Decision 4).

This one is a question about how the app must act when a foreign file also holds an off-list word; see
the question below.

**Decision:** A. This is not a question for the user: the register's *Settled promises*
(`plans/design-pass-register.md:715-720`) says a foreign file with a garbled word shows "Invalid format",
and `guides/subsystems/musicxml.md:11-14` forbids the foreign-input question. The policy stays in 16b2.

## Confirmations

**Decision:** Confirmed as written. `MetronomeReorderingWriter` stays on the write side, because the order
comes from the generated model, which no builder controls. The one-note-per-side assumption goes to 16c.

### Systems and order

1. **Write — the output pipeline (first).** Production: `MusicXmlSerializer.marshal`, `marshalToString`,
   `OUTPUT_FACTORY`, `IndentingWriter` (`PendingAttribute`), `MetronomeReorderingWriter` (`BufferedCall`,
   `Child`). Tests whose subject it is: none. Its sole caller is `MusicXmlWriter.writeSong`
   (`MusicXmlWriter.java:42`), row 16c, which consumes it. Position: it takes only `ScorePartwise` from
   ProxyMusic and `MusicXmlTags`, and it comes before the reader because the writer is the only producer
   of what a reader guard rejects, as the register states for row 16c.
2. **Read — the parse path (second).** Production: `unmarshal` (both), `INPUT_FACTORY`,
   `newHardenedInputFactory`, `SCHEMA`, `newSchema`, `schemaSource`, `streamSourceFor`, `refuses`,
   `ENUMERATION_RULE`, `parseFailureMessage`, `describeLocation`, `causeOf`, `closeQuietly`,
   `ParsedDocument` (Decision 4), and `xml.xsd`, `xlink.xsd` in `src/main/resources/songscribe/io/musicxml/`.
   Tests whose subject it is: none; the garbled-word cases of `MusicXmlUnwrittenMarkReadTest` (row 16d)
   cover `refuses`. Its caller is `MusicXmlReader.read` (`MusicXmlReader.java:48`), row 16d. Position:
   after the write side because it shares `CONTEXT` with it and reads its output in the round-trip tests.
3. **`MusicXmlRoundTripSupport.marshal` (`:362`) is a test helper that calls `MusicXmlSerializer.marshal`.**
   It is not a test of either system, so it stays with row 16c.

### What stays

- **`MetronomeReorderingWriter` stays in row 16b.** It repairs the order of the generated model's output,
  which no builder can change, so the builders of row 16c cannot own it. It assumes one `metronome-note`
  on each side of a modulation, which `DirectionBuilder` (row 16c) emits; that assumption is a boundary
  with row 16c, and row 16c's gate reads it.
- **`DamagedDocumentException` stays in `io`, row 16e.** The read side throws it; it is not row 16b's type.

