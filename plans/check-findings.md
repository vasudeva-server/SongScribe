# Check Findings — branch `design-pass-9` against `develop`

Scope: the 10 commits on `design-pass-9` since `develop`. The lyric design pass is most
of it: lyric words and melismas now cross line breaks, illegal lyric states are
unrepresentable, and lyric operations live on `LyricChain`, `LyricPosition` and
`LyricRun`.

---

## Test Conformance

### Other test findings

#### Finding 38 — Three test names state the setup and not the result

**Where.** `testEachTokenTakesTheNextNote`, `testEachSyllableIsGivenItsPlaceInItsWord` and
`testALyricChainIsReadBackAsWritten`.

**What to do.** Rename each to state the condition and the promised result.

Confidence: medium.
