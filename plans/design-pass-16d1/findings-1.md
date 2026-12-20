# Findings 1 — Map of row 16d, the MusicXML reader

## Decisions

### 1. Where `ProxyMusicAccess` sits

**Decision:** A. Every member except `jaxbValues` (`HeaderMapper.java:243-244`) and `supports`
(`SongMapper.java:43`) is body vocabulary, so the class belongs to `16d2`.

`ProxyMusicAccess` is called by both halves: `HeaderMapper.java:243-244` (`jaxbValues`) and 33 sites in
`MeasureMapper` and `NoteMapper` (`ide_find_references` on the class).

- **A. It belongs to the body system (`16d2`).** The header takes one member of it, and the later row in
  the map's order owns an item that spans two. No real downside.
- **B. It is a third system, taken first.** Con: its members are the body's vocabulary. `pitch`,
  `barStyle`, `endingMarker` and `wedgeType` keep a rule (they throw for an absent value), but each is a
  rule of a body element, and a pass over the class alone judges it without the body that calls it.

### 2. Whether the span pairing of `MeasureMapper` is a third system

**Decision:** A. Step 2 of `16d2` decides whether the pairing becomes its own type.

`MeasureMapper` holds the walk of the measures into lines (`walk`, `mapAttributes`, `walkBarline`,
`walkNote`) and the pairing of marks into pending spans (`resolveEndings`, `resolveHairpins`,
`resolveBeams`, `resolveTies`, `resolveTuplets`, `resolveTrills`, `Open*` records at `:195`). Both write
the same `Song` draft and the same `changes` report, and `walkNote` feeds the pairing with `NoteSite`.

- **A. One system, `16d2`.** The pairing reads the `NoteSite`s the walk builds, and shares `changes`
  and the `pending*` fields with it. No real downside.
- **B. Two systems, walk then pairing.** Con: the pairing has no type of its own to detach from. It
  is nested records and `resolve*` methods on `MeasureMapper`, reading its instance fields, so a pass
  over it alone would have to choose the type that does not exist yet. That choice is step 2's axis.

### 3. Where `SongMapper` and `MusicXmlReader` sit

**Decision:** A.

They only order the two halves: `HeaderMapper.read`, `SongLoad.run`, `applyTo`, `MeasureMapper.map`
(`SongMapper.java:37-45`). They consume both.

- **A. With `16d2`, the last system.** It takes its inputs from both, so it is last. No real downside.
- **B. A third system.** Con: `SongMapper`'s one rule — the stored layout before the song, `applyTo`
  before the measures (`SongMapper.java:38-43`) — is stated in terms of both halves' members. It spans
  two systems, so it belongs to the later one, and a third system would own no rule of its own.

## Confirmations

**Decision:** confirmed as corrected below, by the advisor check. The split into two systems stands over
the alternative of one system: the halves share no state — `HeaderMapper` reaches the song only through
setters in `applyTo`, and `MeasureMapper`'s fields (`song`, `currentDraft`, `changes`, `pending*`) hold
nothing of the header — and one caller (`SongMapper.java:38`) is consumption, not membership.

- **`16d1` — Reader header.** Production: `HeaderMapper`. Tests: `HeaderRoundTripTest`,
  `MusicXmlDateReadTest`, `MusicSourceReadTest`, `io/SongNumberReadTest` (reads both formats; its
  MusicXML half is the header's). Evidence: the class reads `movement-*`, `identification`, `defaults`
  and `credit`, and gives `storedLayout` and `applyTo`; it never calls `MeasureMapper` or `NoteMapper`
  (`ide_find_references` on `HeaderMapper`: only `SongMapper.java:38`). Reason to change: the header
  vocabulary of the file. It depends on nothing of the body, so it comes first.
- **`16d2` — Reader body.** Production: `ProxyMusicAccess`, `NoteMapper`, `MeasureMapper`,
  `ReadAnnotation`, `SongMapper`, `MusicXmlReader`. Tests: `ReaderCase`, `FileWithNoLineReadTest`,
  `GraceGlissandoReadTest`, `MusicXmlTempoReadTest`, `UnknownLyricNumberReadTest`,
  `MusicXmlNoteBoundsTest`, `MusicXmlLyricChainTest`, `MusicXmlDroppedMarkReadTest`,
  `MusicXmlUnwrittenMarkReadTest`, `ProxyMusicAccessSupportsTest`, `MusicXmlAnnotationTest`,
  `MusicXmlTieTest`, `MusicXmlOffsetRoundTripTest`, `MusicXmlDamagedNumberReadTest`,
  `UnstorableCharacterRoundTripTest`. Evidence: `NoteMapper` is called only by `MeasureMapper`
  (`ide_find_references`: lines 577-1169 of `MeasureMapper`); `ReadAnnotation` is used by
  `MeasureMapper:688,720,736` and by the legacy `AnnotationIO:107,148,154`, and the header never uses it.
- **Shared tests.** `MusicXmlDamagedNumberReadTest` holds header cases (page width, line rest, row
  height adjustment) and a note offset. `UnstorableCharacterRoundTripTest`'s `textCases` holds a title
  and Bengali lyrics (header) and an annotation and two tempo cases (body). Both belong to `16d2`, the
  later system.
- **Shared member.** `MusicXmlUnits.parseIntOrThrow` / `parseDoubleOrThrow` are called by both halves
  (`HeaderMapper.java:232, 345, 384, 396`, `MeasureMapper.java:875`). They belong to the later system,
  `16d2`.
- **Order:** `16d1` → `16d2`. `16d2` consumes `HeaderMapper` through `SongMapper`; nothing in `16d1`
  takes a type of `16d2`.
- **No ownership question** about a field one system holds and the other writes: the header reaches the
  body only through `StoredLayout` and `Song` setters (`SongMapper.java:40-43`).
