# Design Pass — Credits and dates

Run by `/design-pass 12b` — register row `12b`, *Credits and dates*.

**Status:** 🔄 in progress

**Target.**

Production:

- `src/main/java/songscribe/dom/SongMetadata.java`
- `src/main/java/songscribe/dom/SongNumber.java`
- `src/main/java/songscribe/dom/SongTitle.java`
- `src/main/java/songscribe/dom/SongSubtitle.java`
- `src/main/java/songscribe/dom/Attribution.java`
- `src/main/java/songscribe/dom/AttributionLines.java`
- `src/main/java/songscribe/dom/Person.java`
- `src/main/java/songscribe/dom/PersonYears.java`
- `src/main/java/songscribe/dom/MusicCredit.java`
- `src/main/java/songscribe/dom/WordsCredit.java`
- `src/main/java/songscribe/dom/LyricsSource.java`
- `src/main/java/songscribe/dom/PartialDate.java`
- `src/main/java/songscribe/dom/MonthNames.java`
- `src/main/java/songscribe/dom/FileDate.java`

Tests:

- `src/test/java/songscribe/dom/SongTitleTest.java`
- `src/test/java/songscribe/dom/SongSubtitleTest.java`
- `src/test/java/songscribe/dom/AttributionTest.java`
- `src/test/java/songscribe/dom/PersonTest.java`
- `src/test/java/songscribe/dom/PersonYearsTest.java`
- `src/test/java/songscribe/dom/PartialDateTest.java`
- `src/test/java/songscribe/dom/FileDateTest.java`

| Step | Status | Gate | Plan | Notes |
|---|---|---|---|---|
| 1 Map | ✅ | ✅ | — | Row 12 ran steps 1 and 2 as one pass before it was split. `plans/design-pass-12/findings-1-2.md` holds the **Decision:** lines of step 2 for all five rows, and `plans/design-pass-12/step-2-build.md` is its plan. The last of rows `12a` to `12e` to close deletes `plans/design-pass-12/`. |
| 2 Class design | ✅ | ✅ | [step-2-build.md](../design-pass-12/step-2-build.md) | `.idea/inspectionProfiles/Project_Default.xml` is changed and is not the pass's work: keep it out of every commit. |
| 3 Unrepresentable states and placement | ✅ | ✅ | — | |
| 4 Contracts | ✅ | n/a | — | |
| 5 Tests and test-only surface | ✅ | n/a | — | |
| 6 Coverage and mutation | ✅ | n/a | — | mutation is opportunistic |
| 7a Suite gate | ✅ | n/a | — | |
| 7b Visual gate | ⏳ | n/a | — | |
| 8 Adversarial review | ⏳ | n/a | — | complete only when the user says it passed |
| 9 Close out | ⏳ | ⏳ | — | Carry to the register, tagged `→ Pass 12e`: the decision of item 14 (item 16 puts `fromLyricWords` on `SongTitle`), and the decision of item 10 (item 17 decides what `SongBuild.build` answers). |

*Gate* is the state of the step's document: ⏳ not written · 📝 written, and the
advisor check is not complete · 📖 checked, and open for review · ✅ resolved ·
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

- `Attribution.getUserXOffsetSs` (`dom/Attribution.java`) always answers `0.0`, but
  the setter that it inherits from `LineElement` still stores a value. So `Attribution` is a
  `LineElement` that refuses part of what a `LineElement` promises. Pass 11 removed the same fault
  from the song's tempo mark: it deleted the element type, and `DecorationLayouts` holds the mark
  outside the table that user offsets shift. **Fixed by step 2**: `Attribution` is a record of the
  credits, and no line element has that name.
- Item 9 of step 3 is built: a reason for a changed date is a `ChangeReason.OfDate`, and
  `RecordedChange.dateChanged` is the one factory that takes it. The factory is package-private, so
  the code that judges a date stays in `dom`, and a reader passes a `Consumer<RecordedChange>`. A
  reason holds values only, because a finished `ChangeReport` holds no model object:
  `ChangeReason.DateOutOfRange` takes the `PersonYears`, and not a `Person`. **Items 13 and 19 of
  `findings-3.md` build on it.**

## Findings raised

Anything surfaced that was not this target's to fix, and anything a step turned
up that belongs to a later step's axis — the latter is picked up by that step's
findings document rather than argued where it was found. Harvested to the
register at step 9, before this file is deleted.

- **→ Step 7b.** The user checks the year range of the song settings dialog: the warning and the
  cleared date after a change of composer or lyricist, with Tab, Enter and a click on OK, and the
  list of days.
- **→ Step 7b.** The user approves the values of these new strings: `attribution.credit.*`,
  `attribution.roles.*`, `date.month.*`, `song.title.numbered` and `translation.header.*`. The user
  also looks at these surfaces:
  - The attribution block on the score (`TextBlock.forAttributionLines`): each line is centered, and
    the gap above the date is larger than the gap between the credits. A regression is a line off
    center, or a date that touches the last credit.
  - The same block with the source "Text", and one person other than Sri Chinmoy for the words and
    the music: "Words from X" and "Music by X", on two lines.
  - The preview on the _Attribution_ tab of the song settings dialog: it shows the same lines as the
    score.
  - The header of a translation, with _Unofficial translation_ off and on: "Sri Chinmoy’s
    translation:" with a curly apostrophe, and "Unofficial translation:".
  - The title with a number, and the subtitle, on the score and in the previews of the _Title_ tab.
- **→ Pass 18.** `TextBlock.forAttributionLines` and `SongSettingsAttributionTab.PreviewState` each
  take two adjacent `Font`s, which a call site can transpose. When item 1 of
  `plans/design-pass-12e/findings-3.md` makes `DocumentFonts` immutable, both can take a
  `DocumentFonts`, which names each font by its `FontKey`.

## Domain promises decided

Every domain promise step 4 wrote without confirmation, grouped by class, in the
four-line form of `reference/classification.md`. Step 8 hands this list to the
adversarial review.

### `Attribution.lines(boolean)`

  Proposing: roles that one person holds under one source of the words share a credit, in the
  order Words, Music, Arrangement, Translation. A credit of both Words and Music puts the name
  below its heading, and any other credit puts it after the heading. Sri Chinmoy is credited with
  the Arrangement when the music states it, and with the Translation when the song has one and it
  is not unofficial. The date line labels two dates "words" and "music", labels a words date that
  stands alone, and shows a music date alone without a label.

  Today: the code does this. The answers to questions A and B of `findings-3.md` (the music is
  always "by", no comma before the last "and") are in it.

  Also defensible: the arrangement and the translation as lines of their own, and a lone music
  date labeled "(music)" like the other two forms. I found this in the code and in the answers to
  A and B, not in a rule of notation.

### `WordsCredit.creditedSource()`

  Proposing: words by Sri Chinmoy alone are always credited "by", whatever source the dialog
  holds.

  Today: the code does this.

  Also defensible: the source shows as chosen. I found the rule in the code.

### `Person.lyricist(String, Person)`

  Proposing: a blank lyricist is the composer, so the words are credited to whoever wrote the
  music.

  Today: the code does this.

  Also defensible: a blank lyricist is Sri Chinmoy, as a blank composer is. I found the rule in
  the code.

### `PersonYears`

  Proposing: a song by Sri Chinmoy alone is from 1940 to 2007, and a song by any other name,
  including one that holds him and another person, may be from any year from 1000 to 9999.

  Today: the code does this.

  Also defensible: a name that holds him and another person takes his range. I found the rule in
  the code.

### `PartialDate.Stated.displayText()`

  Proposing: the score shows "1975", "May, 1975" and "May 4, 1975".

  Today: the code does this, with the patterns of `strings.properties` that step 7b has the user
  approve. The comma after a month with no day is the one to look at.

  Also defensible: "May 1975". I found the rule in the strings.

### `SongTitle.fromLyricWords(List<String>, int)`

  Proposing: a title from lyric words capitalizes each word after the first, and each part of a
  hyphenated word after its first part, and drops a comma, semicolon, colon, hyphen, dash, period
  or ellipsis from its end, keeping a question mark, an exclamation mark and a closing quotation
  mark or bracket.

  Today: the code does this.

  Also defensible: capitalizing the first word as well. I found the rule in the code.

### `FileDate.of(Parts, String)`

  Proposing: a month out of 1 to 12, or a day with no month, leaves the year; a day of zero or
  less leaves the year and the month; a day past the end of the month becomes the last day, with
  a report in each case; a year that is not four digits gives no date.

  Today: the code does this.

  Also defensible: dropping the day when it is past the end of the month, as for a day of zero. I
  found the rule in the code.
