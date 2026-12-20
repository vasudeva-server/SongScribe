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

- `HeaderRoundTripTest`, `MusicXmlDateReadTest` and `io/SongNumberReadTest` (pass 12b) are untriaged.
  Their subject is what the reader takes from a file. `SongNumberReadTest` reads both formats.

## Findings raised

Anything surfaced that was not this target's to fix, and anything a step turned
up that belongs to a later step's axis — the latter is picked up by that step's
findings document rather than argued where it was found. Harvested to the
register at step 9, before this file is deleted.

- **→ Pass 16d2 (from step 3).** `MusicXmlUnits.statedSs` returns null for an absent value; the header
  now requires `<page-width>`, so its null return serves only the offsets.
- **→ Pass of `dom` (`Song`) (from step 3).** The row height adjustment is stored and echoed but no
  production code uses it: only `HeaderBuilder` reads `Song.getRowHeightAdjustmentSs`, and only
  `ScoreHeader.applyTo` and `MutationReplayer` call the setter. `Song` also holds four adjacent `String`
  text fields (`underLyrics`, `banglaLyrics`, `translatedLyrics`, `footnotes`).
- **→ Step 5.** `HeaderRoundTripTest` and `MusicXmlDamagedNumberReadTest` pin the decimal font-size
  path and the line-width path. A guard test is allowed only for the `LineRest` and `LineWidth`
  conversions.
- **→ Step 5.** The contract of `HeaderMapper.read` lists the refusals of a damaged file; a test that
  pins one of them is a guard reached only by corrupt file input and is allowed. A test that a file of
  an older SongScribe (a role with neither `FontFields`) keeps its `<defaults>` or credit font derives
  from the same contract.
- **→ Step 9.** Add the header elements to the parenthesis of *Marks SongScribe never writes* in the
  register (findings 3, decision 1).

## Domain promises decided

Every domain promise step 4 wrote that no earlier decision settles, grouped by class, in the
five-line form of `reference/classification.md`. Step 8 hands this list to the
review.

### `HeaderMapper.read(ScorePartwise)`

All four entries: not settled — *Settled promises* of `plans/design-pass-register.md` holds the
neighbors (*Spacing*: a line width that is not positive and a spacing below one staff space are
refused; *Marks SongScribe never writes*: an absent value that SongScribe always writes is refused, for
body values only), and `git log -S'FontSize'` and the Javadoc at the start commit state none of the
four.

```
`HeaderMapper.read` — a header element SongScribe always writes is absent

  Proposing: a file with no <defaults>, <page-layout>, <page-width>, <miscellaneous>, <word-font> or
  <lyric-font>, a <credit> with no <credit-type> or no <credit-words>, or a font element with no
  font-family or font-size, is refused as damaged ("Invalid format").

  Today: it is refused (step 3 changed it). Before step 3 the reader skipped the element and took the
  caller's line width or the default font; the proposal is a change.

  Also defensible: skip the element as before. A hand-edited file then opens, but the next save writes
  the caller's line width as if the file had stated it, and a credit with no words drops its subtitle
  with no report.

  Not settled: see the searches above. Derived from the settled body promise, extended to the header.
```

```
`HeaderMapper.read` — a font size outside the chooser's range is refused

  Proposing: a font size below FontSize.MIN or above FontSize.MAX (the chooser offers 6 to 128) in
  <defaults>, a credit or a font field is refused as damaged.

  Today: it is refused (step 3). Before, any size opened, and a size of 0 or below measured a title
  box at a height of 0 or below.

  Also defensible: no range, as before.

  Not settled: see the searches above. Taken from findings 3, decision 2.
```

```
`HeaderMapper.read` — a decimal font size is refused

  Proposing: a font-size such as 12.5 is refused as damaged wherever it is stated.

  Today: refused (step 3). Before, <defaults> and a credit rounded it and a font field refused it.

  Also defensible: round it everywhere. SongScribe writes whole sizes only, so nothing it wrote
  would be rounded.

  Not settled: see the searches above. Taken from findings 3, item 5.
```

```
`HeaderMapper.read` — a role states one of its two font fields

  Proposing: a role that states its font-name field without its size field, or the reverse, is
  refused as damaged. A role that states neither keeps the font of <defaults> or a credit, or the
  default font (files of a SongScribe older than the fields).

  Today: refused (step 3). Before, it was read as stating neither.

  Also defensible: read it as stating neither, as before.

  Not settled: see the searches above. Taken from findings 3, item 8.
```
