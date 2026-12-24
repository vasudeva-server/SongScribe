# Design Pass 28b, step 1: map

Paths are under `src/main/java/songscribe/` unless stated.

## Decisions

### 1. Does row `28b` split between song text and line wrapping?

**Decision:** B, one row. Row `28b` stays the whole class `StringUtils`. A row splits by types, and
`StringUtils` is one type: which member sets it holds is the finding of step 2, and where each goes
is the finding of step 3. If step 2 or 3 passes eight decisions, *A split after step 1* splits the
row then, between song text and line wrapping.

`StringUtils` holds two sets of members that share no state and no rule. `LF_PATTERN` is used by
`stripLinefeeds` (`:143`), `foldSurplusLineBreaks` (`:179`), `wrapText` (`:279`) and
`dom/SongTitle.java:61`.

- **Song text:** `processText`, `ShortA`, `cleanText`, `visibleLines`, `hasVisibleText`,
  `removeUnstorableCharacters`, `toTypographic`, `collapseMultipleSpaces`,
  `foldSurplusLineBreaks`, `normalizeLineEndings`, `LINE_BREAK_PATTERN`. It changes with what a
  text of a song may hold. Consumers are in `dom`, `io`, `ui/component` and `ui/dialog`.
- **Line wrapping:** `wrapText`, `wrapSegment`, `WordWidths`, `balancedBreaks`. It changes with how
  a title is set. Its one consumer is `ui/component/score/TitleText.java:200`.

**Option A: two rows.** `28b` *Song text*, then `28b1` *Line wrapping*.

- Pro: each row has one set of invariants and one reason to change, which is the test in
  *The unit is a system, not a package*.
- Con: both rows name members of one file and one test class. Step 2 of `28b` decides what
  `StringUtils` is before the wrapping members are designed.

**Option B: one row**, the whole class.

- Pro: the class is one type, so its class design is decided once, with every member in view.
- Con: the map names one system where two sets of members meet the register's test for two.

**Proposed: A.**

## Confirmations

**Decision:** confirmed as written, except the entries that carry their own line.

### The systems and their tests

**Decision:** the row holds one system, the class `StringUtils` and `StringUtilsTest`. The two member
sets below are facts for step 2, not rows.

All test members named here are in `src/test/java/songscribe/util/StringUtilsTest.java`.

- **Song text:** the members listed in decision 1. Tests: `testBlankLines…`, both
  `testFoldSurplusLineBreaks…`, `testOnlyTheCharacters…`, `testTextIsVisible…`,
  `testVisibleLines…`, `testCleanText…` and both `testProcessText…` methods.
- **Line wrapping:** the members listed in decision 1. Tests: both `testWrapText…` methods.

### The order

**Decision:** one row, so there is no order inside it. Row `28c` stays after `28b`, because
`util/FileUtils.java:47,61` reads `StringUtils.INDEX_NOT_FOUND`. If the row splits later, song text
is first, and the row that holds `INDEX_NOT_FOUND` is before `28c`.

Neither member set takes a type from the other.

### The other members are no system

`capitalizeSentence`, `toKebabCase`, `stripDiacritics`, `DIACRITICS_PATTERN`, `stripLinefeeds` and
`INDEX_NOT_FOUND` hold no invariant in common.

**Decision:** no third row, and no member goes to another row at step 1. Step 3 places each member.
`INDEX_NOT_FOUND` cannot go to row `28c`, because `io/LineIO.java:86,165` reads it too. No test has
one of these members as its subject; `StringUtilsTest.java:89` calls `stripLinefeeds` as an oracle
in a `wrapText` test.

Callers: `ui/component/StatusBar.java:152`, `ui/action/ActionPresentation.java:27`,
`ui/component/ScoreView.java:662-663`, `util/FileUtils.java:47,61`, `io/LineIO.java:86,165`.

### No state or operation lacks an owner

The class holds no mutable state. `foldSurplusLineBreaks` is called by the model
(`dom/SongTitle.java:62`, `dom/SongSubtitle.java:45`) and by the field filter
(`ui/component/InputUtils.java:222`), and both take the one rule from it.
