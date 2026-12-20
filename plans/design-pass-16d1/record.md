# Design Pass — Reader header

Run by `/design-pass 16d1` — register row `16d1`, *Reader header*.

**Status:** 🔄 in progress

**Target.** Production: `src/main/java/songscribe/io/musicxml/HeaderMapper.java`. Tests:
`src/test/java/songscribe/io/musicxml/HeaderRoundTripTest.java`,
`src/test/java/songscribe/io/musicxml/MusicXmlDateReadTest.java`,
`src/test/java/songscribe/io/musicxml/MusicSourceReadTest.java`,
`src/test/java/songscribe/io/SongNumberReadTest.java`.

| Step | Status | Gate | Plan | Notes |
|---|---|---|---|---|
| 1 Map | ✅ | ✅ | — | |
| 2 Class design | ✅ | ✅ | — | |
| 3 Unrepresentable states and placement | ✅ | ✅ | — | `HeaderMapper.FontAttributes` keeps its two `@Nullable` components: they hold the attributes as the graph gives them, and `applyFont` refuses an absent one. The `lineWidth` parameter is gone from the MusicXML route (`SongFileLoader.loadMusicXml` to `HeaderMapper.read`), not only unused. |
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

- Pass 16c moved one promise into `HeaderMapper.mapDefaults`'s Javadoc
  (`io/musicxml/HeaderMapper.java`): `<page-width>` is the only source of the line width. The writer's
  `HeaderBuilder.buildDefaults` states nothing about the reader. The contracts step of 16d1 keeps or
  restates that sentence with the rest of the class's contract.
- `HeaderRoundTripTest`, `MusicXmlDateReadTest` and `io/SongNumberReadTest` (pass 12b) are untriaged.
  Their subject is what the reader takes from a file. `SongNumberReadTest` reads both formats.
- `HeaderMapper` (`io/musicxml/HeaderMapper.java`) holds eleven `head*` fields and
  `subtitle` as scratch state: `mapMovement`, `mapIdentification` and `mapCredit` fill them, and
  `metadata` folds them into one `SongMetadata`. The comment banner over the group
  (`HeaderMapper.java:85`) is the sign of a missing type: an accumulator that the mapping methods write
  into and that builds the record once. `fontFieldTexts` is scratch state of the same kind for the
  fonts. Since pass 12e, one instance is the whole header that a file states: `read` gives it,
  `storedLayout` answers the values that the load needs before it has a song, and `applyTo` writes the
  rest. Its name still says that it maps.

## Findings raised

Anything surfaced that was not this target's to fix, and anything a step turned
up that belongs to a later step's axis — the latter is picked up by that step's
findings document rather than argued where it was found. Harvested to the
register at step 9, before this file is deleted.

Line numbers below are those of `HeaderMapper.java` before step 2.

- **→ Step 3.** The guards `identification == null` (`:168`), `defaults == null` (`:193`),
  `pageLayout == null` (`:199`), `lineWidthSs != null` (`:202`), `creditTypes.isEmpty()` (`:246`) and
  `lastCreditWords` null (`:293`). The writer of today always writes these elements; check each against
  the files of older versions.
- **→ Step 3, spans 16d2.** The fallback `lineWidth` parameter of `read`. The writer sets
  `<page-width>` since the first header writer (`843bd09a3`), and the parameter threads through
  `SongMapper.map` and `MusicXmlReader.read`.
- **→ Step 3.** The four texts under the score are adjacent `String`s (now the components of
  `ScoreHeader`), so a pair can be transposed.
- **→ Step 3.** The IDE flags `:394`: "Condition 'name != null' covered by subsequent condition". Not
  examined.
- **→ Step 3.** The font size from `(int) Math.round` (`:384`) and from `parseIntOrThrow` (`:396`)
  reaches `DocumentFonts.withFont` with no range check.
- **→ Step 4.** The IDE flags `throws SAXException` as too broad at `:220`, `:230`, `:323`, `:441`; it
  masks `DamagedDocumentException`.
- **→ Step 4.** The Javadoc of `applyTo` (`@param song in a load`, `:134-136`) and of `read` move with
  the split of step 2.
- **→ Step 4.** The comments at `:78-79`, `:92-93`, `:97`, `:103` and `:109-111` label fields.
- **→ Pass 16d2 (from step 3).** `MusicXmlUnits.statedSs` returns null for an absent value; the header
  now requires `<page-width>`, so its null return serves only the offsets.
- **→ Pass of `dom` (`Song`) (from step 3).** The row height adjustment is stored and echoed but no
  production code uses it: only `HeaderBuilder` reads `Song.getRowHeightAdjustmentSs`, and only
  `ScoreHeader.applyTo` and `MutationReplayer` call the setter. `Song` also holds four adjacent `String`
  text fields (`underLyrics`, `banglaLyrics`, `translatedLyrics`, `footnotes`).
- **→ Step 5.** `HeaderRoundTripTest` and `MusicXmlDamagedNumberReadTest` pin the decimal font-size
  path and the line-width path. A guard test is allowed only for the `LineRest` and `LineWidth`
  conversions.
- **→ Step 4.** The new promises of step 3 go into *Domain promises decided*: the reader refuses a file
  that lacks a header element SongScribe always writes, a font size outside `FontSize.MIN`..`MAX`, a
  decimal font size, and a role that states one of its two `FontFields` without the other.
  `throws SAXException` of the walk's methods narrows where it can.
- **→ Step 9.** Add the header elements to the parenthesis of *Marks SongScribe never writes* in the
  register (findings 3, decision 1).

## Domain promises decided

Every domain promise step 4 wrote that no earlier decision settles, grouped by class, in the
five-line form of `reference/classification.md`. Step 8 hands this list to the
review.
