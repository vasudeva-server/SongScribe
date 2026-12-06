# Check Findings — branch `design-pass-9` against `develop`

Scope: the 10 commits on `design-pass-9` since `develop`. The lyric design pass is most
of it: lyric words and melismas now cross line breaks, illegal lyric states are
unrepresentable, and lyric operations live on `LyricChain`, `LyricPosition` and
`LyricRun`.

---

## Test Conformance

### Promised cases with no test

#### Finding 34 — `MissingLyricCheckTest` has no paired grace note without a syllable

**Where.** `MissingLyricCheckTest`.

**What is wrong.** A paired grace note takes the syllable, and its host does not. The test checks a paired
grace note with a syllable and an unpaired grace note, but not a paired grace note with no syllable. A wrong
answer there would mark the wrong note as missing a lyric.

**What to do.** Add that row.

Confidence: low to medium. I did not read `MissingLyricCheck` closely.

### Other test findings

#### Finding 35 — `LintSongs` repeats the lyric note builders in `LyricNotes`

**Where.** `src/test/java/songscribe/lint/LintSongs.java`: `pairedGraceNote`, `sung` and `carrier`.

**What is wrong.** `LyricNotes.pairedGrace`, `withLyric`, `syllable` and `carrier` build the same notes.
The only difference is that the `LintSongs` versions take a script.

**What to do.** Give the `LyricNotes` builders a script argument, and delete the `LintSongs` copies.

Confidence: high.

#### Finding 36 — `LyricNotes.lyricAt` is public and only `LyricNotes` reads it

**Where.** `src/test/java/songscribe/dom/LyricNotes.java`, `lyricAt`.

**What to do.** Make it private.

Confidence: high. I confirmed the only reference.

#### Finding 37 — `LyricChainTest` has an interface layer for one three-row table

**Where.** `LyricChainTest`: `WalkCase`, `Walk` and `assertLandsWhereExpected`.

**What is wrong.** The indirection serves only the `coveringLyricSpan` table, which has three rows. A reader
must follow three types to read three cases.

**What to do.** Write the table as direct rows of input and expected position.

Confidence: medium.

#### Finding 38 — Three test names state the setup and not the result

**Where.** `testEachTokenTakesTheNextNote`, `testEachSyllableIsGivenItsPlaceInItsWord` and
`testALyricChainIsReadBackAsWritten`.

**What to do.** Rename each to state the condition and the promised result.

Confidence: medium.
