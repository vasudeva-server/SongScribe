# Design Pass 28b, step 2: class design

Paths are under `src/main/java/songscribe/` unless stated. A line number with no file is in
`util/StringUtils.java`.

## Decisions

### 1. Which type is "the text of a song as the song holds it"?

**Decision:** A. One closed type in `dom` whose three values are the three rules. `ShortA`,
`cleanText`, `processText`, `toTypographic`, `collapseMultipleSpaces` and
`removeUnstorableCharacters` dissolve into it, and so do the four private methods of
`dom/Song.java:731-745`. Each holder stays the owner of "my text is cleaned" and names its rule. No
holder type is added for the six bare `String`s: each is private with one writer, or is cleaned in a
compact constructor, so no uncleaned value can reach a reader, and the six have no invariant beyond
"cleaned". The con of option A below is therefore not a con.

Three rules clean a raw text, and a caller picks one by choosing a method and a mode:

- cleaned only, `cleanText` (`:462`): `dom/TempoMarking.java:45`, `dom/Song.java:736` (Bangla
  lyrics);
- typographic with a short A kept, `processText(…, ShortA.KEEP)`: `dom/CreditedName.java:52`,
  `dom/Attribution.java:127`, `dom/Song.java:740,744`;
- typographic with a short A replaced, `processText(…, ShortA.STRIP)`: `dom/SongTitle.java:63`,
  `dom/SongSubtitle.java:45`, `dom/SyllableText.java:42`, `dom/Song.java:732`.

No type is this concept. The rule is a pair of static methods in `util`, and "this string is
cleaned" is a sentence in the Javadoc of each holder: `dom/SongTitle.java:53`,
`dom/SongSubtitle.java:38`, `dom/CreditedName.java:42`, `dom/Attribution.java:120`,
`dom/TempoMarking.java:28`. `SongTitle`, `SongSubtitle`, `CreditedName` and `SyllableText` each
clean in their constructor or factory, so each is the type of its own text. Six texts are bare
`String`s that a constructor or a setter cleans: the four of `dom/Song.java:328-347`,
`Attribution.place` (`dom/Attribution.java:108`) and the description of a `TempoMarking`
(`dom/TempoMarking.java:54,73`).

Keeping the static methods, in `util` or moved to `dom`, is ruled out in both options:
*Placement* in `design.md` forbids the static bag, and the variation stays divided between a
choice of method and `ShortA`.

**Option A: the rule is the type.** One closed type in `dom` whose three values are the three
rules. `ShortA` dissolves into it, and so do `cleanText`, `processText`, `toTypographic`,
`collapseMultipleSpaces` and `removeUnstorableCharacters`. The four private methods of
`dom/Song.java:731-745` dissolve into the value that each setter names. Each holder stays the
owner of "my text is cleaned", and names its rule.

- Pro: what varies is one closed set, so a text cannot be cleaned by a rule that is not one of
  the three, and each holder's Javadoc links one value.
- Pro: `Attribution.normalizePlace` (`dom/Attribution.java:126`) and
  `TempoMarking.normalizeDescription` (`dom/TempoMarking.java:44`) are public only so that a
  dialog can show what the record will hold. Each becomes the rule's value, which the dialog reads.
- Con: the six bare `String`s stay cleaned by convention. Nothing in the type of
  `Song.underLyrics` says that it went through the setter of `dom/Song.java:328`.

**Option B: the cleaned text is the type.** A value type in `dom` with a private constructor and
a factory for each rule, as `dom/SyllableText.java:31-45` is for one syllable. The six bare
`String`s become that type, and `SyllableText` dissolves into it or wraps it.

- Pro: "this string is cleaned" is a type for all six texts.
- Con: one type does not say which rule cleaned the value. A text cleaned with a short A kept
  could be given to a holder that promises a short A replaced, so the holder cleans again or the
  type becomes three types.
- Con: `SongTitle`, `SongSubtitle` and `CreditedName` add rules of their own (the line budget at
  `dom/SongTitle.java:61-65`, the default name at `dom/CreditedName.java:52`), so each still
  normalizes in its constructor and would wrap a wrapper.

**Proposed: A.**

### 2. Which type owns the line budget, and which owns the row of the caret?

**Decision:** B, with the committed fold package-private in `dom`. The line budget is a type in
`dom` that holds the count and two folds. The committed fold is package-private: its callers are
`dom/SongTitle.java:62` and `dom/SongSubtitle.java:45`. The editing fold is public, and it is the
only fold the filter can reach. `InputUtils.addMaxLinesFilter` takes the budget type (one caller,
`ui/dialog/SongSettingsTitleTab.java:145`). The con of option B below is thus removed.

`foldSurplusLineBreaks(text, maxLines)` (`:175`) holds two promises. The model relies on "at most
`maxLines` lines, none blank, the surplus joined onto the last" (`dom/SongTitle.java:62`,
`dom/SongSubtitle.java:45`). The field filter relies also on "a trailing blank line is kept while
the budget has room", which keeps Enter usable (`:158-162`, `:186-188`,
`ui/component/InputUtils.java:222`). The budget is a bare `int` with the precondition "at least 1"
(`:165`, `ui/component/InputUtils.java:78`), declared as `SongTitle.MAX_LINES` and
`SongSubtitle.MAX_LINES`. The behavior is the same in every option.

In every option the concept "line budget" becomes a type in `dom` that holds the count and the
fold, and `SongTitle` and `SongSubtitle` each declare one value of it. Leaving it an `int`
parameter leaves "at least 1" a precondition of two signatures.

**Option A: one fold, with the exception inside it**, as now.

- Pro: one rule decides whether the budget has room, in one place.
- Con: the contract that the model calls has a clause that the model must not keep.
  `dom/SongTitle.java:61` relies on the split dropping the trailing empty line.

**Option B: two operations on the budget type**, the committed fold and the fold of a text that
is being edited, which is the committed fold with the row of the caret kept.

- Pro: the model calls a contract that holds only what the model promises, and the editing
  clause is stated once, for the one caller that needs it.
- Con: a field that calls the committed fold loses Enter at the end of a line, and nothing in the
  types stops that call.

**Option C: the filter owns the row of the caret.** The budget type has only the committed fold,
and `MaxLinesDocumentFilter` adds the trailing break back.

- Pro: the rule of `dom` knows nothing of a caret.
- Con: the filter must count the lines of the folded text to know whether the budget has room,
  which is the budget's own rule, written a second time in `ui/component/InputUtils.java`.

**Proposed: B.**

### 3. Is a line break one definition?

**Decision:** A. One definition, every line terminator of Unicode, owned by the type of decision 1.
Each terminator becomes `\n` before the unstorable characters are removed, in the order of
`:450-452`. Correction to the text below: a form feed and a vertical tab do not stay in a title line
today. `:97` through `:488` deletes them, which joins two words (`"a\fb"` becomes `"ab"`). Only
U+0085, U+2028 and U+2029 stay inside a word (`:56`).

Two definitions are in use. `LINE_BREAK_PATTERN` (`:113`) is every line terminator of Unicode:
`visibleLines` (`:450`) and `dom/Annotation.java:86` use it, so `CreditedName`, `Attribution` and
`Annotation` split at each of them. `normalizeLineEndings` (`:200`) turns only `\r\n` and `\r`
into `\n`, and `foldSurplusLineBreaks` (`:179`), `dom/SongTitle.java:61` and `wrapText` (`:279`)
split only at `\n`. So a title that holds U+2028, U+0085, a form feed or a vertical tab keeps it
inside one line: the title then meets "at most two lines" (`dom/SongTitle.java:51`) only by the
narrow definition, and `WHITESPACE_RUN_PATTERN` (`:56`) does not take U+2028 as a space, so it
stays inside a word when the title is drawn.

**Option A: one definition, every line terminator of Unicode**, owned by the type of decision 1.
`normalizeLineEndings` turns each into `\n`, and `LF_PATTERN` and `FOREIGN_LINE_ENDING_PATTERN`
are no longer two rules beside `LINE_BREAK_PATTERN`.

- Pro: "line" means the same in a title, a name, a place and an annotation, and
  `Annotation.holdsLineBreak` asks the owner in place of applying a public `Pattern`.
- Con: none found in the places read. The doubt is the title field: a pasted U+2028 becomes a
  break that counts against the budget, where today it stays in the line. The settled behavior
  of the other three texts is the reason to take that as the correct result.

**Option B: two definitions stay.**

- Con: the case above: a line terminator inside a line of a title.

**Proposed: A.**

## Confirmations

**Decision:** confirmed as written, except the entries that carry their own line.

### `StringUtils` is not a type and ceases to exist

It holds three sets of members with no common invariant: the text rule of decision 1, line
wrapping, and six members that serve one caller each (`findings-1.md`, *The other members are no
system*). The text rule goes to the type of decision 1, with `visibleLines`, `hasVisibleText` and
the line break of decision 3. Wrapping becomes the type below. Step 3 places each remaining
member, as the record's *Findings raised* lists them, and the class is deleted when the last has
gone. Keeping a `StringUtils` for the remainder is ruled out by *Placement* in `design.md`: a
static bag, where each member is found only by a reader who already knows it is there.

### Balanced wrapping is one type of its own

`wrapText` (`:272`), `wrapSegment` (`:290`), `WordWidths` (`:318`), `balancedBreaks` (`:369`),
`UNREACHABLE` (`:60`) and `WHITESPACE_RUN_PATTERN` (`:56`) form one type, whose contract is that
of `wrapText` (`:230-271`). It shares with the text rule only the split at a line break. Its one
production caller is `ui/component/score/TitleText.java:200`. `WordWidths` stays its private
record. Folding it into `TitleText` is ruled out: the contract is statable without a title
(*Extraction* in `design.md`), and its test would then need a `TitleText` to reach an algorithm.
Step 3 decides its package.

### Visible text is the text rule's predicate, not a type

**Decision:** as written. The predicate has the same answer for all three rule values, so it belongs
to the type and not to a value.

`hasVisibleText` (`:440`) is exactly "the rule gives a text that is not empty": `cleanText`
(`:463`) and `processText` (`:488-492`) return `""` in that case and no other. It goes to the
type of decision 1. No wrapper type for "a string with visible text" is added: `SyllableText`
(`dom/SyllableText.java:39-44`), `TempoMarking.TextOnly` (`dom/TempoMarking.java:71-80`) and
`Annotation` (`dom/Annotation.java:65-70`) each carry it for their own text, and the other callers
(`ui/component/NonBlankGuard.java:59,66`, `io/StaffElementIO.java:486`,
`dom/CreditedName.java:64`) branch on the answer and keep no value.

### What varies, and what is not abstracted

- The rule that cleans a text varies over a closed set of three, which decision 1 shapes. No
  interface is added, because no caller supplies a rule of its own.
- `visibleLines` (`:449`) is not a fourth value of that set. It yields lines, each stripped only
  at its end, and its callers clean the whole afterwards (`dom/CreditedName.java:51-52`) or hold
  the lines as they are (`dom/Annotation.java:66`, `dom/Attribution.java:219`).
- Wrapping has one policy and one consumer. Nothing in it varies, and no interface is added for
  the measurement: `java.awt.FontMetrics` is the one thing it takes from outside.

### Owners of the invariants that no type carries

Step 3 decides each form.

- "At least 1" of `maxLines` (`:165`, `ui/component/InputUtils.java:78`): the budget type of
  decision 2.
- `maxWidth` of `wrapText` is a width in view pixels passed as `int`:
  `ui/component/score/TitleText.java:191` unwraps a `ViewPx` with `sizePx()` for the call at
  `:200`. The owner is the wrapping type, which takes the unit type.
- "Cleaned" for the six bare `String`s of decision 1: the holder that cleans it. The holder enforces
  it: each field is private with one writer, or a compact constructor cleans it.
- "A line holds no line break" (`dom/Attribution.java:71-73`, `dom/Annotation.java:32-34`): the
  owner of the line break of decision 3.

### No member is dead

`ide_find_references` with `language: "Java"` and `symbol: "songscribe.util.StringUtils#<member>"`
was run for each of `INDEX_NOT_FOUND`, `DIACRITICS_PATTERN`, `MULTIPLE_SPACES_PATTERN`,
`LF_PATTERN`, `LINE_BREAK_PATTERN`, `capitalizeSentence`, `toKebabCase`, `stripDiacritics`,
`stripLinefeeds`, `foldSurplusLineBreaks`, `normalizeLineEndings`, `collapseMultipleSpaces`,
`toTypographic`, `wrapText`, `removeUnstorableCharacters`, `hasVisibleText`, `visibleLines`,
`cleanText` and `processText`, and with `symbol: "songscribe.util.StringUtils.ShortA"`. Each
answered with at least one reference in production code. For `DIACRITICS_PATTERN` (`:139`),
`MULTIPLE_SPACES_PATTERN` (`:205`), `toTypographic` (`:494`), `collapseMultipleSpaces` (`:494`) and
`removeUnstorableCharacters` (`:441`, `:452`, `:463`) every production reference is inside
`StringUtils`. Nothing is deleted as dead.
