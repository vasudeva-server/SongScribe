# Design Pass 18k — Lyric placement — Step 2: Class design

Paths are relative to `src/main/java/songscribe/`. This document covers step 2 only: item D1 and
item C1 each dissolve or rename a type, so step 3 runs on its own afterwards.

## Decisions

### D1. Which type owns the connectors that are open during the walk along a line

**Decision:** Structure A. `build(columns, widths, edges)` keeps its signature and delegates to a private instance of `LyricLayoutBuilder`; `ExtenderState` dissolves. Extract a part of the loop body into a method only where it takes fewer than four of the walk's locals (*Extraction* in `~/.claude/guides/design.md`), and leave the rest in the per-column method.

`LyricLayoutBuilder.ExtenderState` (`layout/LyricLayoutBuilder.java:441-498`) is named for the
extender, and holds three things: the open extender, the pending hyphen and the flag for a hyphen
that enters the line. It has operations only for the extender (`closeExtender`,
`closeExtenderPastHead`, `closeGraceHostExtender`). `build` reads and writes the two hyphen fields
directly (`:169-177`, `:210-223`, `:231`, `:250-265`), assigns `activeExtender` directly (`:235`),
and reads it back after the loop (`:242-246`, `:269`). Each extender operation takes the list of
connectors as a parameter (`:453`, `:464`, `:483`), because `build` owns the list (`:142`). So the
concept "the connectors that are open at this point of the line, and those already closed" has
half a type. Two structures give it one.

**Structure A — the walk is an instance of `LyricLayoutBuilder`.** `ExtenderState` dissolves.
`LyricLayoutBuilder` gets a private constructor `(List<ElementColumn> columns, LyricWidths widths,
LineEdges edges)`. Its fields are the three inputs, the boxes, the placeholders, the connectors,
`activeExtender`, `pendingHyphen` and `hyphenEnters`. `public static Result build(columns, widths,
edges)` keeps its signature and returns `new LyricLayoutBuilder(columns, widths, edges).build()`.
The three extender operations (`closeExtender`, `closeExtenderPastHead`, `closeGraceHostExtender`)
become instance methods with no `connectors` parameter. Parts of the body of `build` become instance
methods, such as the hyphen that enters at a column (`:169-177`) and the end of the line, which
returns the `EnteringMark` (`:242-275`). A method that needs four or more of the walk's locals is
caller-defined: the segment `:210-239` uses `boxXSs`, `widthSs`, `syllable`, `columnIndex`, `place`
and `hyphenEntersHere`, so only what takes fewer than four is extracted from it. `ActiveExtender` and
`PendingHyphen` stay private nested records.

- Pro: the clamp of an extender to the following syllable (`:279`, `:288-316`) reads the boxes and
  rewrites the connectors. Both are fields of the one object, so neither crosses a type boundary.
- Pro: no method takes a list that another type owns.
- Con: no real downside found. The public surface does not change: `LayoutEngine.java:129` is the one
  production caller of `build` (`ide_find_references` on `songscribe.layout.LyricLayoutBuilder`,
  production scope, 18 usages, one of them a call of `build`).

**Structure B — `ExtenderState` becomes `OpenConnectors`, and owns the list of connectors.**
`build` stays a static method that owns the boxes and the placeholders. `OpenConnectors` holds the
connectors, `activeExtender`, `pendingHyphen` and `hyphenEnters`, all private, and has the same
operations as the instance methods of structure A. `build` calls them and reads the connectors from
it at the end.

- Pro: the open connectors have a type of their own, with a name that states the concept.
- Con: `clampExtendersToFollowingSyllable` (`:288-316`) reads the boxes, which `build` owns, and
  replaces entries of the connectors (`:309`), which `OpenConnectors` owns. So the search over the
  boxes (`firstBoxLeftXSsAfter`, `:319-336`) lives in the connector type, or `build` hands that type a
  list that `build` owns.

## Confirmations

**Decision:** Confirmed as written, except the entries that carry their own line.

### C1. `LyricConnectorLayout.Kind.DANGLING_EXTENDER` is deleted

**Decision:** As written: `Kind` is `HYPHEN`, `DANGLING_HYPHEN`, `EXTENDER`. `closeExtender` sets `activeExtender = null` (`LyricLayoutBuilder.java:460`) and `markIntoNextLine` comes from `activeExtender != null` (`:269`), so the end of the line determines `EnteringMark.EXTENDER` before, or from, the close at `exitXSs`. The extender is still added before the pending hyphen's connector (`:245-265`).

`Kind` (`layout/LyricConnectorLayout.java:43-48`) has four values. No production reader tells
`DANGLING_EXTENDER` from `EXTENDER`:

- `ui/renderer/LyricConnectorRenderer.java:99` draws both with the same call.
- `layout/LyricLayoutBuilder.java:296` skips every kind but `EXTENDER` in the clamp. For a dangling
  extender the skip changes nothing: an extender is still open at the end of the line only when no
  syllable follows its start on the line, because every syllable closes the open extender (`:225`).
  So `firstBoxLeftXSsAfter` (`:319-336`) finds no box for it, and `:302-304` skips it anyway.
- `ide_find_references` on `songscribe.layout.LyricConnectorLayout.Kind`, with
  `LyricLayoutBuilder.java` excluded, answers 25 usages. The production ones are the declaration of
  the component (`LyricConnectorLayout.java:39`) and a Javadoc link in
  `LyricConnectorRenderer.java:109`. Every other one is in a test.

The fact that a melisma runs off the line already has its one owner: `Result.markIntoNextLine`
(`LyricLayoutBuilder.java:91`), which `LayoutResult.getLyricMarkIntoNextLine` hands on. The word
"dangling" also means two opposite things in the enum. A `DANGLING_HYPHEN` waits for a syllable on
this line (`:256-260`), and a `DANGLING_EXTENDER` leaves the line (`:385-394`). A hyphen that leaves
the line has no kind of its own: it is `HYPHEN` (`:262`).

**The structure:** `Kind` is `HYPHEN`, `DANGLING_HYPHEN`, `EXTENDER`. Each is one rule of drawing,
which is what the one production reader branches on. An extender that is open at the end of the line
is an `EXTENDER` that ends at `LineCrossingLimits.exitXSs`. `danglingExtender` (`:385-394`) is
deleted, and the end of the line closes the open extender at the exit X with the operation that
closes every other one (`closeExtender`, `:453-462`). The kind test in the clamp (`:296-298`) is
deleted, because every remaining extender is one that it applies to. The sentence about a dangling
extender leaves the Javadoc of `LyricConnectorLayout` (`:26-28`) and of `LyricLayoutBuilder`
(`:62-66`, `:285-286`). The tests that filter on the kind (`e2e/LyricEditorTest.java:158`,
`layout/HorizontalSpacingCalculatorTest.java:130,154`, `layout/LyricLayoutBuilderTest.java:325`)
find the extender by `markIntoNextLine` and its end at the exit X.

**Ruled out — a fourth and fifth kind for symmetry** (`HYPHEN_INTO_NEXT_LINE` beside an extender
into the next line). Con: it adds a value that only tests read, beside the one that only tests read
today, and it states a second time what `markIntoNextLine` states.

**Ruled out — two fields, a mark (hyphen or extender) and an end (at a syllable, waiting, at the
line's exit).** Con: an extender that waits for a syllable is then a value that can be written, and
no such connector exists.

### C2. `LayoutResult` holds the `LyricLayoutBuilder.Result` whole

**Decision:** `LayoutResult` holds one `LyricLayoutBuilder.Result` in place of the four fields. `LayoutResult.Builder` holds no lyric field, setter or default: it takes the `Result` as the parameter of `build(Result)`.

"The lyric layout of a line" has a type, `LyricLayoutBuilder.Result` (`layout/LyricLayoutBuilder.java:87-92`),
and `LayoutResult` holds the same four values a second time as four fields
(`layout/LayoutResult.java:68-71`). `LayoutEngine.buildLyricLayout` (`layout/LayoutEngine.java:128-149`)
takes the `Result` apart with three loops and four calls. `LayoutResult.Builder` has four members
that only this transfer calls: `addLyricBox` (`LayoutResult.java:677`), `addLyricPlaceholder`
(`:682`), `addLyricConnector` (`:687`) and `setLyricMarkIntoNextLine` (`:692`).
`ide_find_references` on each answers one usage, in `LayoutEngine.buildLyricLayout`
(`LayoutEngine.java:136`, `:141`, `:145`, `:148`). The constructor then copies the four values
(`LayoutResult.java:97-106`), and the copying constructor names all four again (`:125-128`).

**The structure:**

- `Result` makes its two maps and its list, and each list of `boxes`, unmodifiable in a compact
  constructor, as `LayoutResult.java:97-105` does today, so that a `Result` can be held as it is.
- `LayoutResult` has one field of type `LyricLayoutBuilder.Result` in place of the four.
  `LayoutResult.Builder` has no lyric field, no lyric setter and no default: the four members above
  and the four builder fields (`LayoutResult.java:625-628`, `:638-640`) are deleted.
  `Builder.build` takes the `Result` as its parameter, and the private constructor receives it.
- `LayoutEngine.buildLyricLayout` returns the `Result` of `LyricLayoutBuilder.build(...)` with no
  loop, and `buildLayoutResult` passes it to `builder.build(result)` (`LayoutEngine.java:123-158`).
- `LayoutResult.getLyricBoxes`, `getLyricPlaceholder`, `getLyricConnectors` and
  `getLyricMarkIntoNextLine` (`:296`, `:305`, `:359`, `:363`) keep their signatures and read from
  the held `Result`, so no reader of a `LayoutResult` changes. The copying constructor (`:112-133`)
  copies the one field.
- `Result` stays nested in `LyricLayoutBuilder` under its name.

A default in the builder is never the final value. `LayoutResult.builder(` has one call
(`LayoutEngine.java:113`) and `build()` one (`:154`), the lyric layout is always built (`:123`), and
nothing reads the builder's lyric state between.

**Ruled out — a builder field that starts as the `Result` of a line with no lyrics, with a setter.**
Con: it compiles when the setter is not called, and the line then silently has no lyrics.

**Ruled out — leave the four fields.** Con: a fifth value of the lyric layout needs a field in
`Result`, a field and a member in `LayoutResult.Builder`, a field in `LayoutResult`, a line in each
of its two constructors, and a line in `LayoutEngine.buildLyricLayout`; one that is left out of the
last of these compiles, and the value is silently its default in every `LayoutResult`.

`LayoutResult` is the target of pass 18m. This change settles nothing that 18m has to decide: the
carry-forward entries for 18m (`plans/design-pass-register/carry-forward.md:484-494`) are about the
beam, stem, slide and tie layouts.

### C3. What stays: `EnteringMark` is the type of both ends of a line break, nested in `LyricLayoutBuilder`

`Result.markIntoNextLine` (`layout/LyricLayoutBuilder.java:91`) and `LineEdges.enteringMark`
(`:116`) have the one type `EnteringMark` (`:97-109`), and
`ui/component/score/StaffPanel.java:110-116` hands the first to the next line as the second with no
conversion.

**Ruled out — a second enum for the mark that leaves a line.** Con: it has the same three values,
and `StaffPanel.java:115` then needs a conversion that can map one of them wrongly.

### C4. What stays: `LyricBoxLayout` is the box of a syllable and of a "?", in two maps

**Decision:** The two maps stay, because no reader depends on the invariant that one map of a sealed box type would carry.

`Result.boxes` and `Result.placeholders` (`layout/LyricLayoutBuilder.java:88-89`) both hold
`LyricBoxLayout`. The two are not put into one map or under one sealed type.

**Ruled out — one map of a sealed box type.** Con: the one thing it would carry is that an element
has a syllable box or a placeholder, never both (true by `layout/LyricLayoutBuilder.java:181-192`
against `:207-208`), and no reader depends on that. Each reader asks one of two separate questions
(`getLyricBoxes`, `getLyricPlaceholder`) and is correct whatever the other answers
(`ui/renderer/LyricTextRenderer.java:66-67,97-106`, `layout/HitRegionBuilder.java:99-110`,
`layout/LayoutResult.java:345-356`).

### C5. What stays: `LyricConnectorLayout` is one record with a `Kind`, not a sealed hierarchy

**Decision:** One record with a `Kind` stays; the nullability of `sourceElementIndex` is left to step 3.

**Ruled out — a record for each kind under a sealed interface.** Con: no reader needs a component
that one kind has and another lacks (`layout/LyricConnectorLayout.java:36-41`), and the switch of the
one reader (`ui/renderer/LyricConnectorRenderer.java:80-100`) is exhaustive over the enum already.
`sourceElementIndex` is null only for an extender (`layout/LyricLayoutBuilder.java:434`, `:438`), so a
hierarchy could carry "a hyphen always has a source". That nullable is step 3's, in the record's
*Findings raised*, and its one reader (`ui/renderer/LineInvariants.java:275-277`) does not branch on
the kind. Step 3 decides it before any hierarchy can be justified by it.

### C6. No other dead member

`ide_find_references` on `songscribe.layout.LyricLayoutBuilder`, on
`songscribe.layout.LyricBoxLayout` and on `songscribe.layout.LyricConnectorLayout`, production
scope, answer 18, 20 and 32 usages. Every component of `Result`, `LineEdges`, `LyricBoxLayout` and
`LyricConnectorLayout`, and every value of `EnteringMark`, has a production reader among them:
`LayoutEngine.java:123-148`, `LayoutResult.java:296-364`, `StaffPanel.java:110-116`,
`LyricTextRenderer.java:110-112`, `LyricConnectorRenderer.java:47-49,77-100`. Every private member
of `LyricLayoutBuilder` is called from `build` or from a member that `build` calls.
