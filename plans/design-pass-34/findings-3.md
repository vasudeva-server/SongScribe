# Design Pass 34 — Step 3 findings: types and placement

**Guards retired, `@Nullable` among them: 7.** Three guards (confirmations 2 and 3), and four
`@Nullable` (decision 1, option B; 0 under option A).

**Types introduced to carry an invariant checked at runtime: 3** (decision 1, option B: `LeftRepeat`,
`Bar`, `Unwritten`; 0 under option A).

Lines are of `src/main/java/songscribe/io/musicxml/MeasureBuilder.java` unless a file is named.

## Decisions

### 1. What `ElementOutput` can carry

**Decision:** neither A nor B. `ElementOutput` is a sealed interface with no members, and each variant has only
its own accessors: `NoteContent`; `LeftRepeat` (the left barline); `InnerBar` (the right barline and the measure
after it); `LastBar` (the right barline of a bar that ends the line); and `Complete` (a breath mark, a key
change or a `REPEAT_LEFT_RIGHT`: nothing is written beside its nodes later). `InnerBar` and `LastBar` are two
variants, so `measureAfter` is not `@Nullable`. The field `endsWithBarline` goes, because a `LastBar` says it.
Each `append…` method returns its variant, and the list is built by `add`. `attachEndingAnchor`
and `attachEndingEnd` select with an exhaustive `switch` that has no `default`; the variants that `Ending`
excludes share one arm that throws. `attachEndingSplit` takes an `InnerBar` and refuses every other variant. `NoteContent.of(ElementOutput)` is the one
narrowing for the breath mark and the hairpins. Against B: a throwing default is a method that the variant
cannot honor, and a new variant inherits it with no compile error; and `openingBarline` of a note inserts a
barline, while that of a bar only reads one.

`ElementOutput` (`:155-192`) is built empty for every element (`:103-105`) and filled later by
`appendElement`. Which of its four `@Nullable` fields is set follows the element's kind, and only
`required` (`:185-191`) checks it. Its readers: `attachEndingAnchor`, `attachEndingEnd`,
`attachEndingSplit`, `appendBreathMark` (`:361`) and `NoteSpanBuilder.applyHairpins`
(`NoteSpanBuilder.java:288`, `insertWedge`).

- **A. Stays one mutable class.** Pro: one guard covers every wrong request. Con: the type lets
  `content` and the barlines be read before the element is appended, and from an element of a kind that
  never has them.
- **B. A sealed interface, one immutable variant for each set of parts.** `NoteContent` (note, grace
  note, rest) implements it. `LeftRepeat(Barline leftBarline)`, `Bar(Barline rightBarline, @Nullable
  Measure measureAfter)` and `Unwritten` (breath mark, key change, `REPEAT_LEFT_RIGHT`, none of whose
  parts is read) are new. Each `append…` method returns its variant, and the list is built by `add`.
  The interface has `openingBarline`, `closingBarline`, the split's `rightBarline` and `measureAfter`,
  `content` and `insertWedge`. So the type branches of `attachEndingAnchor` (`:517`) and
  `attachEndingEnd` (`:528-534`) become overrides: opening is before the content of a note or the right
  barline of a bar; closing is after the content of a note, the left barline of a left repeat, or the
  right barline of a bar. `measureAfter` stays `@Nullable`: a bar that ends the line has none. Pro:
  the four `@Nullable` of `:157`, `:159`, `:163` and `:185` go, and no variant can be half filled. Con: a request
  that a variant cannot answer (`openingBarline` of a `LeftRepeat`, `content` of a `Bar`) still throws
  at run time, from a default method.

Lean: B. The kind of the element is a closed set that selects which parts exist, and A records it only
as which fields are null.

## Confirmations

**Decision:** confirmed as written, except 4 and 5, which carry their own line.

### 1. An ending cannot be anchored on a `REPEAT_LEFT`: the two branches of `attachEndingAnchor` are complete

No code changes. The anchor is a duration or a `SINGLE_BARLINE`: `Ending.isAnchorType`
(`src/main/java/songscribe/dom/Ending.java:210-212`, `:363-365`), applied by `illFormedReason`
(`:161`). The end is a duration, a barline or `REPEAT_LEFT` (`:398-400`,
`ElementType.isEndingTerminal`), and the split is a `REPEAT_RIGHT` (`:171`). So the writer's
non-duration anchor is always a single barline, which has a right barline (`:314-317`).

Every way an ending comes to exist or changes its anchor:

- The constructor is private (`Ending.java:71`). Its two callers are `spanning` (`:135`) and
  `createCopy` (`:299`).
- `spanning` judges `illFormedReason` first (`:119-123`). Its production callers are the editor
  (`ui/selection/RangeQueries.java:502`, added by `MusicEditOperations.java:338`), the load
  (`PendingEnding.java:34`, added by `SpanLoadPass.java:91`) and the paste
  (`ui/clipboard/PasteSpanReconciliation.java:250`).
- `createCopy` is reached through `Span.copy` (`ide_find_references Span#copy`, production):
  `LineSpans.java:330`, whose run holds hairpins only, and `Fragment.java:195`, a clipboard copy that
  keeps each element's type and enters a line only through the paste's `spanning` call.
- The endpoint setters have two callers each (`ide_find_references Span#setAnchorElement`,
  `#setEndElement`). `LineSpans.mergeOverlapping` (`:348`, `:352`) runs only for an absorbing
  displacement, and an ending's is `COEXIST` (`Ending.java:402-405`). `LineSpans.repointEndpoints`
  (`:111`, `:115`) runs from `Line.replaceStructurally` (`Line.java:403`), after `spans.sweep`
  (`:390`), which judges the replacement as the new anchor (`Ending.java:440-448`) and removes the
  ending.
- Insertion, deletion and field writes are swept too (`Line.java:332`, `:451`, `:524`), and an
  element's type is `final`. The sweep is skipped only in replay (`LineSpans.java:203`), which restores
  states that were judged.

### 2. `leftBarlineBeforeContent` and `rightBarlineAfterContent` reuse a part that no note has — delete

The `existing != null` returns (`:551-555`, `:570-574`) cannot be taken. Both methods run only on a
note's or rest's output. Only these methods set a barline on such an output, each at most once for an
ending, and no two endings of a line share an element (`Ending.java:125`, `Span.overlapping`;
`Ending.outcomeFor` never widens one). The stores that fed them are read by nothing and go too:
`:562`, `:589`, `:545`, and `:296` and `:299` as stores into the output (the barlines are still added
to the measure). `attachEndingEnd` reads `leftBarline` only for a `REPEAT_LEFT`, and no reader takes a
part of a `REPEAT_LEFT_RIGHT`.

The `next instanceof Barline` branch (`:582-587`) stays: it is taken by an end note that ends its line
(`:261`) or stands before a `REPEAT_LEFT` (`:286`).

### 3. The guard of `attachBracket` — delete

`host.getEnding() != null` (`:602-604`) is reached by no caller. One ending's four brackets go on four
barlines: the opening one, the split's right one, the new left one after the split, and the end's,
which is past a second bracket that holds a note or rest. Two endings share no element
(confirmation 2), so they share no barline; the only barline an ending takes from a neighboring element
is the invisible one of a following `REPEAT_LEFT` (`:582`), and no other ending writes there.
Other structure: keep it. Con: it handles a state that `Ending.spanning` and `outcomeFor` prevent.

### 4. The two barline operations of a note move onto `NoteContent`

**Decision:** the two operations move, with `BuildContext` as a parameter, and their names are verbs, because
they insert. `isInvisibleRightBarline` stays on `MeasureBuilder` beside `buildInvisibleBarline`, which defines
what it recognizes; `buildInvisibleBarline` becomes static.

`leftBarlineBeforeContent` (`:550-564`), `rightBarlineAfterContent` (`:569-591`) and
`isInvisibleRightBarline` (`:593-595`) move to `NoteContent` (`:132-150`), with the `BuildContext` they
need as a parameter. `NoteContent` owns the order of a note's nodes in its measure (`head` is the
earliest), and `insertWedge` already places a node by that order. It exists with or without decision 1,
and under option B these two are its `openingBarline` and `closingBarline`. `attachBracket` stays on
`MeasureBuilder`: it acts on a schema `Barline` with the builder's factory.

### 5. The row of step 5's table: the ending is one `ElementRange`

**Decision:** confirmed, and `elements` is the whole line, a leading left repeat included. Today
`lineBuilderOf` (`VoltaAlignmentFixtureTest.java:220-222`) prepends a left repeat, which would move every index
by one. Step 5 builds the row.

The row is `(String label, List<StaffElement> elements, ElementRange ending, List<…> barlines)`, where
`ending` indexes `elements` and each entry of `barlines` has components of different types (for the
volta, `EndingNumber` and `StartStopDiscontinue`). No two components of the row can be swapped, and
`ElementRange` refuses a begin after its end (`src/main/java/songscribe/dom/StaffElementRun.java`,
`ElementRange`), so swapped indices fail when the row is built. It is what `Ending.spanning` and
`SpanFactory.endingOver` take.

`endingCase` (`VoltaAlignmentFixtureTest.java:346-350`) goes. `standardCase` (`:238-246`) takes only
the label and the closing element: every call passes a single barline to open and a right repeat to
split (`:194`, `:202-203`, `:210`).

Other structure: `Anchor` and `End` wrapper records. Con: each still accepts any element of the line,
and the row then states the range in a form that `endingOver` does not take.

### 6. Guards and `@Nullable` of `MeasureBuilder` that stay

- `required` (`:185-191`): it names a builder defect. Under decision 1 B its throw moves to the default
  methods, and its `@Nullable` goes.
- `positionOf`'s throw (`:620-627`): the end of a search by identity; returning instead would need a
  sentinel.
- `NoteContent.annotation` `@Nullable` (`:133`): a note may carry no annotation.
- `buildBarline`'s `@Nullable repeatDirection` (`:470`): a barline that is no repeat has none.

### 7. `EndingNumber` and `PendingEnding` stay

`EndingNumber` is already the closed set, and `fromMusicXml`'s throw
(`src/main/java/songscribe/io/musicxml/EndingNumber.java:47-49`) is the file boundary's conversion.
`PendingEnding` has no guard and no `@Nullable`.

### 8. Guards and `@Nullable` of `Ending` that stay

Lines are of `src/main/java/songscribe/dom/Ending.java`.

- The refusals of `spanning` and `illFormedReason` (`:121-133`, `:156-193`): the editor, a file and the
  paste each produce such a range.
- `requireBracket` (`:274-280`) and `requireSplitIndex` (`:320-328`): they name a broken invariant. The
  split and the brackets are read from the live line, so no stored type can hold them.
- `@Nullable`, each a lookup that can miss: `illFormedReason` (`:156`) and `illFormedReasonAfter`
  (`:440`), no reason; `precedingContentIndex` and `followingContentIndex` (`:230`, `:234`);
  `firstBracketOf`, `secondBracketOf` and `elementsBetween` (`:242`, `:254`, `:267`), and
  `requireBracket`'s parameter (`:274`); `splitIndexOf` (`:314`); `getEndBar` and `endBarIndexOf`
  (`:370`, `:378`), a second bracket that stops after a note.
