# Design pass 16c, step 2: class design

Paths are under `src/main/java/songscribe/io/musicxml/` unless they say otherwise.

## Decisions

### 1. Where the span passes live

**Decision:** A, with the type named `NoteSpanBuilder`, because all six passes anchor to a `<note>`. It
reads `LineOutput.line()/emitted()/elements()` and `MeasureBuilder.positionOf` as well as the
`BuildIndex` and `ElementOutput` accessors the lean lists. `insertWedge` placement moves to the type of
confirmation 7 (see there).

`ScorePartwiseBuilder` holds two concepts. One is the assembly of the score: `build`, `buildPart`,
`buildLines` (`ScorePartwiseBuilder.java:127`) and `addSongTempoDirection` (`:146`). The other is
the six passes that write a span onto finished nodes, from `runAdjustmentPasses` (`:158`) to
`insertWedge` (`:461`), with every helper between them. The seventh span, the ending, is written by
`MeasureBuilder.attachEndings` (`MeasureBuilder.java:459`), and the Javadoc of
`runAdjustmentPasses` says so (`ScorePartwiseBuilder.java:155`).

```
now                                   A                                     B
ScorePartwiseBuilder                  ScorePartwiseBuilder                  ScorePartwiseBuilder
  header, part, lines                   header, part, lines                   header, part, lines
  beams ties tuplets trills           SpanBuilder                           SpanBuilder
  glissandos hairpins                   beams ties tuplets trills             beams ties tuplets trills
MeasureBuilder                          glissandos hairpins                   glissandos hairpins endings
  measures, barlines, endings         MeasureBuilder                        MeasureBuilder
                                        measures, barlines, endings           measures, barlines
```

- **A. A new `SpanBuilder` takes the six passes; the endings stay in `MeasureBuilder`.**
  `SpanBuilder.attach(context, lineOutputs)` is the one entry, and `ScorePartwiseBuilder` keeps the
  assembly. The types divide by host: `SpanBuilder` writes what hangs on a `<note>` or goes before
  one, and `MeasureBuilder` writes the `<ending>`, which is a child of a `<barline>` and whose
  attachment creates barlines (`attachEndingSplit`, `leftBarlineBeforeContent`,
  `rightBarlineAfterContent`).
  - Pro: each of the three types holds one concept, and `MeasureBuilder` stays the only class that
    creates a `<barline>` or writes `ElementOutput.leftBarline` and `rightBarline`.
  - Con: `Ending` is a span of the model (`line.spanRegistry().findEndings()`), and it is the one
    span that `SpanBuilder` does not write. A reader who looks for it there does not find it.
- **B. `SpanBuilder` takes all seven.**
  - Pro: every span of the model is written by one type.
  - Con: `leftBarlineBeforeContent`, `rightBarlineAfterContent` and `attachEndingSplit` call
    `buildInvisibleBarline` and assign `output.leftBarline` and `output.rightBarline`. In
    `SpanBuilder` they create barlines from a second class and write `ElementOutput`'s barline
    fields from outside the class that fills the rest of them, so "which barlines does this measure
    hold" has two answering classes.
- **C. Nothing moves.**
  - Con: `ScorePartwiseBuilder` stays two concepts, which is the first question of this step.

Lean: A, because the host decides what a pass must read and write: the six passes need only
`BuildIndex.notes` and `ElementOutput.measure()`/`wedgeAnchor()`, and the endings need every
barline field.

### 2. The line that is being written has no type

**Decision:** B. The instance fields hold `measures`, the current measure, `outputs`, `emitted` and
`lineEndsWithBarline` (the last is a field or the result of the barline method).

`MeasureBuilder.buildLine` (`MeasureBuilder.java:171`) holds the state of a line in progress as
locals: `measures`, the current `measure`, `outputs`, `emitted`, `lineEndsWithBarline`. The one
branch that was extracted, `appendElementContent` (`:376`), takes `context`, `measure`,
`elementIndex` and an `ElementSink` (`:164`) that bundles `line`, `output` and `syllabics`: six of
the caller's locals, which `design.md` (*Extraction*) calls caller-defined. The three barline
branches are not extracted, because each reassigns the local `measure`.

- **A. `MeasureBuilder` stays static, and `ElementSink` stays.**
  - Con: `ElementSink` models nothing. Its Javadoc defines it by its caller ("what writing one
    element of a line needs besides its measure and index"), and each further fact that
    `appendElementContent` needs widens it.
- **B. One instance per line holds that state.** `MeasureBuilder` gets a private constructor over
  `(context, state, line)` and instance fields for `measures`, the current measure, `outputs` and
  `emitted`; the static `buildLine` creates one and returns its `LineOutput`. `ElementSink` is
  deleted, each branch of the loop becomes a method, and `attachEndings` reads the fields.
  - No real downside found. It is here, not under *Confirmations*, because the five sibling
    builders are static and I am not certain that the one instance class is the better fit.
- **C. One instance per part**, which also absorbs `ScoreState`, with the per-line fields reset by
  each `buildLine`.
  - Con: the fields of one line outlive it, so a method that runs between two lines reads the
    previous line's `outputs` and `measure`.

Lean: B.

## Confirmations

**Decision:** Confirmed as written, except confirmation 7 and confirmation 9, which carry their own
**Decision:** lines. The advisor leads on confirmation 3 (the null return in `addSlide`, `:409`, may be
dead) and confirmation 6 (`Ticks.of` may become private) go to step 3 as guards to check.

### Dead members

1. **`LineOutput.lineIndex` and the `lineIndex` parameter of `buildLine` are deleted.**
   `ide_find_references` on `songscribe.io.musicxml.MeasureBuilder.LineOutput#lineIndex` answered
   0 usages. The parameter (`MeasureBuilder.java:171`) only fills that component; the one caller is
   `ScorePartwiseBuilder.java:133`. The line's index is `line.index()`, which
   `appendElementContent` already uses.
2. **The write `output.measure = measure` in the key-change branch (`MeasureBuilder.java:257`) is
   deleted.** `ide_find_references` on `MeasureBuilder.ElementOutput#measure` answered five usages:
   the two writes (`:257`, `:402`), and three reads (`:134` in `measure()`, `:531`, `:561`). Each
   read is followed by a return unless `wedgeAnchor()`, `head` or `note` is non-null
   (`ScorePartwiseBuilder.insertWedge`, `leftBarlineBeforeContent`, `rightBarlineAfterContent`),
   and the key-change branch sets none of the three.

No other member of the ten production types is dead: `MusicXmlWriter.warmUp` has one caller
(`SongScribe.java:131`), `LineOutput.measures` one (`ScorePartwiseBuilder.java:135`), and
`BuildIndex.notes` eight (query on `songscribe.io.musicxml.BuildIndex#notes`).

### Types that dissolve

3. **`GlissandoSite` (`ScorePartwiseBuilder.java:479`) and `glissandoSites` (`:167`) dissolve into
   one loop.** `applyGlissandos` walks each `LineOutput.emitted()` itself, and for index `i` whose
   element is a `NoteElement` with a glissando it writes the stop on `emitted.get(i + 1)` and then
   the start on `emitted.get(i)`, as now. The record exists only to carry two values between two
   methods that `runAdjustmentPasses` calls in one expression (`:163`). The order of the `<slide>`
   elements does not change, because the walk visits the sites in the order the list holds them.
4. **`SINGLE_SPAN_NUMBER` (`ScorePartwiseBuilder.java:73`) and `WEDGE_NUMBER`
   (`DirectionBuilder.java:61`) are one constant.** Both state that the model has one span level,
   and both are 1. The constant lives with the span passes (the type that decision 1 names), and
   `DirectionBuilder.buildWedgeDirection` reads it.

### The owner of each invariant that no type carries

Step 3 decides the form of each.

5. **`BuildIndex` owns "a note is found by the identity of its element".** Today its constructor
   takes any `Map` and rejects a wrong one at runtime (`BuildIndex.java:40`), and its one caller
   must know to pass an `IdentityHashMap` (`ScorePartwiseBuilder.java:84`, with a comment that says
   so).
6. **`Ticks` owns "every performed duration is a whole number of ticks", so
   `NoteBuilder.performedTicks` (`NoteBuilder.java:433`) joins it.** Its contract names no caller:
   the ticks of a note value, its dots and its tuplet. Its one failure reports that
   `Ticks.DIVISIONS` is wrong, and the comment on `DIVISIONS` is the derivation of exactly that
   promise. Left in `NoteBuilder`, the promise and the check that it holds are in two classes.
7. **Decision:** the type holds four values: measure, head, note and `annotation`, which
   `appendElementContent` sets in the same block (`MeasureBuilder.java:402-407`). `wedgeAnchor()` becomes
   a total query on it. This needs confirmation 2 (the write at `:257`) first.

   **A type inside `ElementOutput` owns "an element that wrote a note has a measure, a head and a
   note".** `appendElementContent` sets the three together (`MeasureBuilder.java:402-406`), and
   they are three separate `@Nullable` fields, so `leftBarlineBeforeContent` and
   `rightBarlineAfterContent` each test two of them. The barline fields are a different matter and
   stay separate: an ending adds a barline to the output of a note (`rightBarlineAfterContent`).

### What stays

8. **`BuildIndex.notes` and `ElementOutput.note` both stay**, though both record which `Note` an
   element wrote (`NoteBuilder.java:179`, `MeasureBuilder.java:406`). They answer different
   questions: the first by element, for `applyBeams` and `applyTrills`, which hold a
   `StaffElement` and no index, and for `NoteBuilder.foldBreathMark` (`NoteBuilder.java:310`); the
   second by position in the line, as the anchor of a wedge and of an invisible barline. Without
   `BuildIndex`, each beam member and each trill end searches the line for its index. Without
   `ElementOutput.note`, `ElementOutput` must hold its element and reach the `BuildContext` to
   answer `wedgeAnchor()`.
9. **Decision:** the split of build and place stays, and song tempo placement stays. `insertWedge`
   (`ScorePartwiseBuilder.java:461-477`) is a function of one element's nodes, so it moves onto the
   type of confirmation 7, beside insert-before-head and insert-after-note (`MeasureBuilder.java:531-548`,
   `:561-586`). `NoteSpanBuilder` keeps the choice of element and the order of stop before start.
   `measure()`, `wedgeAnchor()` and `positionOf` become private.

   **`DirectionBuilder` builds the wedge and the tempo `<direction>`, and its callers place them**
   (`ScorePartwiseBuilder.applyHairpins`/`insertWedge`, `addSongTempoDirection`). This is one
   concept on each side, not a split one: `DirectionBuilder` is the `<direction>` node, and where a
   node goes belongs to the code that holds the measure. The same division holds for the annotation
   and the metronome directions, which `MeasureBuilder.appendElementContent` places.
10. **No interface and no hierarchy over the builders.** Nothing varies: one format, one part, one
    voice, one span level. Each builder is a set of static functions over `BuildContext`, except
    as decision 2 settles for `MeasureBuilder`.
11. **`BuildContext`, `HeaderBuilder` with `HeaderText`, `CreditEntry` and `CreditStyle`,
    `NoteBuilder`, `LyricBuilder`, `MusicXmlWriter`, `ScoreState`, `LineOutput`, `KeyTransition`
    and `EndingBracket` stay as they are**: each holds one concept, and no other type holds the
    same one.
