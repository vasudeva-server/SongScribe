# Findings — step 2, class design — pass 18h, Staff ends

Paths are relative to `src/main/java/songscribe/` unless they start with `src/` or `guides/`.
"All usages" means `ide_find_references` on the named symbol with `paths: ["src/**"]`.

## Decisions

### D1. Where the header's metrics live

The header has five metrics. Four are public constants of `engraving/StaffHeaderMetrics.java:34-54`.
The fifth is `LayoutEngine.CLEF_X_POSITION_SS` (`layout/LayoutEngine.java:58`).

**A. The clef X becomes a private constant of `StaffHeader`. `StaffHeaderMetrics` keeps its four.**

- Pro: no class but `StaffHeader` can read the clef X.
- Con: the header's metrics are in two classes. The Javadoc of `StaffHeaderMetrics` (`:23-27`) says
  that it holds the header's horizontal metrics, and the clef X is not there.

**B. The clef X moves to `StaffHeaderMetrics` as a fifth public constant, `CLEF_X_SS`.**

- Pro: one class holds every metric of the header. `BeamMetrics`, `StemMetrics`, `HairpinMetrics`,
  `TupletMetrics` and `AttributionMetrics` in `engraving` hold theirs in the same way.
- Con: the five constants stay public, so a class outside `StaffHeader` can restate a header X rule
  from them. After C1 and C3 no production class does. Two test sites do
  (`src/test/java/songscribe/layout/HorizontalSpacingCalculatorTest.java:342,386`).

**C. `StaffHeaderMetrics` dissolves. `StaffHeader` holds all five as private constants.**

- Pro: the header concept has one type, and no class can restate a header X rule.
- No real downside. The Javadoc link at `engraving/EngravingConstants.java:46` to
  `StaffHeaderMetrics#CLEF_GAP_SS` is reworded, so that no file of `engraving` names `layout`.

**Decision:** C. After C1 and C3, `StaffHeader` is the only production reader of the five metrics. The
sibling `*Metrics` classes are public because classes of several packages read them. This one has no
such reader.

### D2. Whether the layout stores the placed cautionary, and which pass does it

Three places derive the cautionary of a committed line: `layout/HorizontalSpacingCalculator.java:437`,
`ui/component/score/LineRenderer.java:327` and `layout/LayoutHitTester.java:73`. Two of them place
it, each with three arguments that it collects itself: `ui/renderer/KeySignatureRenderer.java:76-79`
and `layout/LayoutHitTester.java:80-82`. `guides/subsystems/line-layout.md:33` says that the renderer
draws only geometry that the layout measured.

**A. This pass makes the layout place the cautionary once, and `LayoutResult` holds the placement.**

- `LayoutEngine` calls `CautionaryKeySignature.from(line)` and `placeIn` after it places the columns.
- `LayoutResult` holds a `@Nullable CautionaryKeySignature.Placement` beside `staffHeader`
  (`layout/LayoutResult.java:64`). It is null when the line draws no cautionary.
- `Placement` also answers `accidentals()` and `accidentalsWidthSs()`, so a reader needs the placement
  alone. Step 3 decides its components.
- `LineRenderer.renderKeyChanges` (`:326-334`), `KeySignatureRenderer.renderCautionary` (`:70-91`) and
  `LayoutHitTester.hitTestCautionaryKeyEdit` (`:72-89`) read the stored placement.
- `placeIn` and `CautionaryKeySignature.from(Line)` then have one caller each, the layout.
- `LayoutResult.contentRightEdgeSs()` (`:330`) loses both of its readers (all usages: the two
  `placeIn` calls above). Its computation moves to the call that places the cautionary.
- Pro: the drawn cautionary and its hit test read one stored value, as the guide rule requires.
- Pro: no reader passes `placeIn`'s three arguments.
- Con: `LayoutResult` is row 18m. `SKILL.md`, *One system per pass*, gives an item that spans two
  systems to the later one.

**B. This pass leaves the three derivations. A carry-forward entry gives structure A to pass 18m.**

- Pro: it follows the rule of `SKILL.md` to the letter.
- Con: step 3 of this pass then decides the form of `placeIn`'s parameters (a `boolean` and two
  adjacent `double`s, `layout/CautionaryKeySignature.java:188`) for two outside callers that 18m removes.
- Con: until 18m, either outside caller can pass `lineWidthSs` and `contentRightEdgeSs` in the wrong
  order. It compiles, and the cautionary is then drawn where the hit test does not find it.

**Lean: A**, because the claimed finding of this pass already edits `LayoutEngine` (18q) and
`HorizontalSpacingCalculator` (18j) on the same ground, and step 3 then sees `placeIn` with its final
caller.

**Decision:** A. The layout places the cautionary after `HorizontalNudges.apply`
(`LayoutEngine.java:187`), when the column X's are final, and before `calculateTies` (`:196`) and
`buildLyricLayout` (`:202`), so that the limits of D3 can read the placement.

### D3. The owner of `LayoutEngine.lineExitLimitXSs`

`lineExitLimitXSs` (`layout/LayoutEngine.java:502-525`) reads only its `LineColumns`. Its two callers
pair it with the header's right edge, in two records with the same two fields:
`LayoutEngine.OpenTieLimits(startXSs, endXSs)` (`:493`, built at `:480-482`) and the `entryXSs` and
`exitLimitXSs` of `LyricLayoutBuilder.LineEdges` (`layout/LyricLayoutBuilder.java:125`, built at
`LayoutEngine.java:211-214`).

**A. `LineColumns.exitLimitXSs()`, with `FLUSH_RIGHT_CLOSER_TOLERANCE_SS` (`LayoutEngine.java:92`).**

- Pro: the value is a function of one `LineColumns`, and both callers hold one.
- Con: one concept keeps two records. The tie geometry type of pass 18i takes `OpenTieLimits` with
  it, `LineEdges` stays with pass 18k, and `LayoutEngine` builds the same pair twice for each layout.

**B. A record `OpenEndLimits(double startXSs, double endXSs)` in `layout`, in this system.**

- `OpenEndLimits.of(StaffHeader, LineColumns)` holds the exit rule and the tolerance. Its start is
  `StaffHeader.rightEdgeXSs()`.
- It replaces `OpenTieLimits`. `LineEdges` becomes `(EnteringMark enteringMark, OpenEndLimits limits)`.
- `LayoutEngine` builds one for each layout and passes it to `calculateTies` and `buildLyricLayout`.
- The record keeps a public constructor, because the lyric layout is a function of any two limits.
  Seven test sites state them directly
  (`src/test/java/songscribe/layout/LyricLayoutBuilderTest.java:154,215,326,342,678`,
  `HorizontalSpacingCalculatorTest.java:589,634`).
- Pro: the two limits of a mark that crosses a line break have one type and one computation.
- Pro: passes 18i and 18k receive the type; neither defines a pair of its own.
- No real downside.

**C. A right-end type beside `StaffHeader`, stored in `LayoutResult`, with the exit limit and the
placed cautionary.**

- Pro: the two ends of the staff have one stored type each.
- Con: nothing reads the exit limit after the layout. A tie stores its own end
  (`LayoutEngine.java:480-486`), and so does a lyric connector (`LyricLayoutBuilder.java:254,271`), so
  `LayoutResult` would hold a value with no reader.
- Con: the exit limit and the cautionary do not depend on each other (`:502-525` reads no key), so the
  type would join two unrelated facts.

**Lean: B**, because A leaves the pair typed twice and built twice. I am not certain that the pair is
a concept of this system and not of its two readers, so this is a decision.

**Decision:** B, with the name `LineCrossingLimits(double entryXSs, double exitXSs)`. The Javadoc at
`LayoutEngine.java:495-500` promises that a tie and a lyric mark stop in the same place, so the pair is a
concept. Each answer to Q1 keeps this structure; the answer decides what the factory `of` takes. The user
then set the distance from the header to a tie or a melisma line that enters a line: 1.0 staff space.
`entryXSs` includes it, and it replaces the 0.2 that the tie and the melisma each added.

## Confirmations

**Decision:** Confirmed as written, except the entries that carry their own line.

### C1. A defect: the header's X rules are outside `StaffHeader`. Each member moves as follows.

`StaffHeader.of(Key)` is the one producer of a header. It computes every X from the key and the
metrics of D1. Step 3 decides whether `clefXSs` and `keySignatureXSs` stay record components.

| Member today | Where it goes |
|---|---|
| `LayoutEngine.CLEF_X_POSITION_SS` (`layout/LayoutEngine.java:58`) | As D1 decides. |
| `LayoutEngine.createStaffHeader(Line)` (`:826-831`) | Deleted. `LayoutEngine.java:191` calls `StaffHeader.of(line.getRunningKey())`. |
| `HorizontalSpacingCalculator.calculateKeySignatureXSs()` (`layout/HorizontalSpacingCalculator.java:97-101`) | Inside `StaffHeader`, behind `keySignatureXSs()`. |
| `calculateFirstInkXSs(Key)` (`:86-94`) | `StaffHeader.firstInkXSs()`. |
| `calculateFirstInkXSs(Line)` (`:77-79`) | Deleted; see C4. |
| `calculateHeaderRightEdgeSs(Key)` (`:107-115`) | `StaffHeader.rightEdgeXSs()`. |
| `calculateHeaderRightEdgeSs(Line)` (`:103-105`) | Deleted; see C2. |
| `isWithinHeaderXSs(double, Line)` (`:121-123`) | `StaffHeader.containsXSs(double)`. |
| `LayoutEngine.lineExitLimitXSs` (`layout/LayoutEngine.java:502-525`) | As D3 decides. |

- Evidence: `HorizontalSpacingCalculator` reads `LayoutEngine.CLEF_X_POSITION_SS` at `:88`, `:98` and
  `:111` (all usages), and `LayoutEngine` calls the solver. After the move the dependency runs one way.
- The solver has no layout result, and it also solves for a key that the song does not hold. So
  `calculateAnchorXSs(List, Key)` (`:374-382`) builds its header with `StaffHeader.of(headerKey)`.
- `layout/StaffHeader.java:25-26` imports `KeyChangeElement` and `StaffHeaderMetrics` and uses neither.
  `ide_optimize_imports` settles both when the file changes.
- Ruled out: a static method per rule on `StaffHeader` that takes a `Key`. A caller would then pass
  the key again for each X, and `LayoutResult.staffHeader()` would not be the value that answers.

### C2. A structure with one sound form: a reader that holds a layout reads the layout's header.

`LayoutResult` already stores the header (`layout/LayoutResult.java:64,227`). `LayoutResult.Builder`
gets a `staffHeader()` accessor; it has none today (`jet_brains_find_symbol` on
`LayoutResult/Builder`, depth 1).

| Reader today | What it reads then |
|---|---|
| `layout/HitRegionBuilder.java:261` | `rightEdgeXSs()` of the header of the result that `build` receives. |
| `layout/SweepRange.java:97` | `layoutResult.staffHeader().rightEdgeXSs()`. |
| `layout/stacking/SystemStacker.java:105` | `builder.staffHeader().rightEdgeXSs()`. |
| `layout/LayoutEngine.java:213` and `:481` | The header of the builder, through D3. |
| `layout/LayoutHitTester.java:59` | `layoutResult.staffHeader().containsXSs(mouseXSs)`. |
| `ui/edit/InsertionPointMode.java:330` | `layoutResult.staffHeader().containsXSs(mouseXSs)`; the result is not null there (`:322-324`). |
| `ui/component/score/LineSelectionHandler.java:480-482` | `lc.requireLayoutResult().staffHeader().containsXSs(xSs)`. |

- Evidence: these are all production usages of `calculateHeaderRightEdgeSs(Line)` and of
  `isWithinHeaderXSs`.
- Evidence for the last row: its two callers are `ui/component/score/LineComponent.java:432` and
  `:440-441`. Each one needs a hit test result first, and `hitTestViewPoint` requires the layout
  (`LineSelectionHandler.java:117`).
- Ruled out: each reader builds `StaffHeader.of(line.getRunningKey())`. A reader that holds the result
  would then derive a second header. After a key edit and before the next layout, the second header
  differs from the one that is painted and from the staff-line hit region (`HitRegionBuilder.java:260-268`).

### C3. A structure with one sound form: the first syllable's limit is a header X rule.

- `HorizontalSpacingCalculator.calculateAnchorXSs` adds `StaffHeaderMetrics.FIRST_SYLLABLE_CLEARANCE_SS`
  to the header's right edge (`layout/HorizontalSpacingCalculator.java:377-378`). The claimed finding
  does not name this rule.
- It becomes `StaffHeader.firstSyllableLimitXSs()`, beside `firstInkXSs()`. The solver then reads no
  constant of `StaffHeaderMetrics`.
- Ruled out: it stays in the solver. The solver would then be the one class outside `StaffHeader`
  that computes a header X.

### C4. A dead member: `HorizontalSpacingCalculator.calculateFirstInkXSs(Line)`.

- `layout/HorizontalSpacingCalculator.java:77-79`. All usages of `…#calculateFirstInkXSs(Line)`: three,
  all in tests (`HorizontalSpacingCalculatorTest.java:330,399`, `InsertionSpacingCalculatorTest.java:91`).
- It is deleted. The three sites read `firstInkXSs()` of a header.

### C5. Owner of an invariant: `CautionaryKeySignature` owns the facts that its record form leaves open.

- `nextKey` never equals `previousKey` (`layout/CautionaryKeySignature.java:47`), and `accidentals()` is
  never empty for that reason (`:128-133`). The public constructor (`:52-57`) accepts equal keys.
- `lineRest` is read only where `drawsBarLine` is true (`:207-215`).
- `drawsBarLine` and the variant of `Placement` state one fact twice (`:186`).
- `placeIn` reads `contentRightEdgeSs` only where `overflowsStaffWidth` is true (`:191-196`).
- No class outside the record reads `previousKey()`, `nextKey()` or `lineRest()`, and only
  `CautionaryKeySignatureTest.java:127,199` reads `drawsBarLine()` (all usages of each component).
- Step 3 decides the form.

### C6. Owner of an invariant: `LineKeys` owns the order of its three keys.

- `LineKeys(Key headerKey, Key keyAtEndOfLine, Key nextRunningKey)` (`layout/LineKeys.java:37`) takes
  three adjacent values of one type. Production builds it only in its two factories (`:40`, `:44`).
- Step 3 decides the form.

### C7. Owner of an invariant: `StaffHeader` owns the two X's that the record accepts from any caller.

- This is the fact that the record's *Findings raised* holds for step 3 (`layout/StaffHeader.java:36`).
  With C1, `StaffHeader.of(Key)` is the owner.

### C8. What stays: `LineKeys` is one type.

- Its three keys serve two readers: the solver reads `headerKey` (`HorizontalSpacingCalculator.java:477`),
  and `CautionaryKeySignature.from` reads the other two (`CautionaryKeySignature.java:109-110`).
- It is not split, because one edit moves all three (`LineKeys.java:30-33`), and `MeasuredLine` holds
  them as one value (`layout/MeasuredLine.java:34`).

### C9. What stays: the header and the cautionary have no common supertype.

- What varies in the header is its key alone. What varies in a cautionary is whether it draws its own
  barline, and the sealed `Placement` (`CautionaryKeySignature.java:64-78`) is shaped around that.
- No reader handles both ends through one type: `ui/renderer/StaffHeaderRenderer.java:49-64` draws the
  header, and `KeySignatureRenderer.renderCautionary` (`:70-91`) draws the cautionary.

### C10. What stays: two `@Nullable`s.

- `CautionaryKeySignature.from` returns null (`:84`, `:104`), because most lines draw no cautionary.
- `LineKeys.nextRunningKey` is null (`LineKeys.java:35`), because the last line has no line after it.
- Both are honestly partial.

### C11. What stays: `StaffHeader` carries no Y.

- The renderer places the clef on the G line (`StaffHeaderRenderer.java:38,56`). No other reader needs
  that Y: the header's hit region is the staff-line rectangle (`HitRegionBuilder.java:260-268`).

### C12. What stays: two right-end rules that are not the exit limit.

- `SweepRange.rightLimitSs` (`layout/SweepRange.java:139-149`) stops a drag at the song's terminal,
  flush or not. It belongs to pass 18p.
- `InsertionPointMode` refuses an X past the line width (`ui/edit/InsertionPointMode.java:331`).
- `LayoutEngine.positionTerminalFlushRight` (`:299-320`) writes a column's X. The register gives it to
  the placing operation of pass 18j.

## Questions for the user

### Q1. Where a tie, a hyphen and a melisma line that continue on the next line stop, when the line ends in a cautionary

- Today all stop at the right margin. The tie half is drawn across the cautionary's barline and
  accidentals, because `lineExitLimitXSs` (`layout/LayoutEngine.java:502-525`) reads no key. A closing
  barline of the music before a cautionary is not flush, so it does not stop them either.
- The Javadoc (`layout/LayoutEngine.java:495-500`) states "the staff's right margin otherwise". Commit
  `a5e58716b` wrote that for a barline short of the staff end. Neither names the cautionary.
- Answer 1: all go on to the margin. `LineCrossingLimits.of` takes the header and the columns.
- Answer 2: all stop at the barline before the accidentals. `LineCrossingLimits.of` takes the placed
  cautionary of D2 also.
- Answer 3: the tie stops at that barline, and the lyric marks go on to the margin. The tie and the
  lyric layout each get their own limits.

**Decision:** Answer 2. All stop 0.25 staff space left of the barline before the accidentals: the one that
the cautionary draws, or the barline or repeat that ends the music. A tie and a lyric mark keep different
gaps at the end of any other line, so `forTies` and `forLyrics` each build the limits.
