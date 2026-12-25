# Design Pass 19c — Findings of Step 3: Unrepresentable states and placement

Paths are relative to `src/main/java/songscribe/`. `R/` is `ui/renderer/`, and `S/` is
`ui/component/score/`. Each reference query is `ide_find_references` on the named member.

**Guards retired: 12**, with **12 `@Nullable` values** and two NaN sentinels. **Types
introduced to carry an invariant: 2**, `ElementFrame.InLine` and `ElementFrame.Preview` (C1).

| Guard | Item |
|---|---|
| `requireCurrentLine()` throws | C5 |
| the check in `build()` | D1 |
| the throw on a null element index in `LyricTextRenderer` | C1 |
| `instanceof NoteElement` in `computeDecorationLayoutsFor`; the early return of `ArticulationRenderer.render` | C3 |
| the null index in `colorFor`; `line.contains` in `getDecorationColor` | C2 |
| `line.contains` in `noteBeaming` | C1 |
| two tests of a null selection provider | C7 |
| `hasIndex` in `isElementSelected` and in `isElementFlagged` | C9 |

The `@Nullable` values: `currentElementIndex` (C1), the decoration owner and the index of
`colorFor` (C2), the three cache fields of `ElementFrame` (C3), `currentLine` (C5),
`layoutResult` and `lyricFontMetrics` of the builder (D1), the edited element and script,
which become one (C6), `selectionProvider` (C7), `Playing.graceNoteIndex` (C8).

## Decisions

### D1. How a `LineInvariants` is constructed

**Decision:** Structure A. `LineInvariants` is a record of `highlights`, `middleLineYSs`, `layoutResult`, `lyricFontMetrics`, `viewScale` and `@Nullable HitTarget.Lyric editedLyric`; the canonical constructor is the one way to make it; `Builder`, `builder(...)` and the check in `build()` are deleted; `line()` and `getSong()` are derived methods (C5).

`LineInvariants.Builder` (`R/LineInvariants.java:124-188`) lets an instance exist with no line
and no Y of the middle line (which is then 0), and checks two values in `build()`
(lines 176-187). It has one caller, `S/LineRenderer.java:133-140`, which sets all of them.
After C5 and C6 an instance is made of six values: `highlights`, `middleLineYSs`,
`layoutResult`, `lyricFontMetrics`, `viewScale` and `@Nullable editedLyric`.

**Structure A — a record of the six.** The canonical constructor is the one way to make it,
and the builder is deleted. `getSong()` and `line()` are derived methods (C5).

- Pro: a missing value does not compile. All six types differ, so no two can be transposed.
- Con: `S/LineRenderer` passes six positional arguments, and `.claude/rules/java.md`,
  *Signature Rules for Contracts*, asks for a parameter object past four.

**Structure B — two parameter records.** `LineGeometry(layoutResult, middleLineYSs)` and
`TextScale(lyricFontMetrics, viewScale)`, so the constructor takes four.

- Pro: meets the rule of four.
- Con: neither group is a concept with its own operation, and each reader of the layout or
  the zoom goes through it (`invariants.geometry().layoutResult()`).

**Structure C — a staged builder**, one step interface for each required value.

- Pro: named at the call site, and a missing value does not compile.
- Con: the order of the steps is fixed for no reason of the domain, and each step is a type
  that only `S/LineRenderer.buildInvariants` names.

### D2. Which type draws a row of augmentation dots

**Decision:** Structure A. A package-private `final class DotRowRenderer` in `ui/renderer`, with a private constructor and `static void draw(Graphics2D g2, DotRow row)` holding the body of `R/RenderingUtils.java:39-45`; `R/StaffElementRenderer.java:136` and `R/RestRenderer.java:54` call it; `RenderingUtils` is deleted.

`R/RenderingUtils.drawDots(Graphics2D, DotRow)` (lines 39-45) is the last member of
`RenderingUtils`. It draws `SMuFLGlyph.AUGMENTATION_DOT` at each place of a `layout/DotRow`.
It has two callers, `R/StaffElementRenderer.java:136` and `R/RestRenderer.java:54`.
`RenderingUtils` is deleted under each structure.

**Structure A — a renderer of the mark.** A package-private final class `DotRowRenderer` in
`ui/renderer`, with one static `draw(g2, row)`.

- Pro: the choice of the glyph and the loop have one owner, named for what it draws, as
  `BarRenderer` and `RestRenderer` are.
- Con: a type with one static method and no state.

**Structure B — `ScaledGlyph` draws a row.** `ScaledGlyph.draw(g2, DotRow)`.

- Pro: no new type.
- Con: `ScaledGlyph`, a glyph at a scale, gets a method that is right only for
  `atDesignSize(AUGMENTATION_DOT)`; on any other instance it draws a row of that glyph.

**Structure C — `StaffElementRenderer` owns it**, and `RestRenderer` calls it.

- Pro: no new type.
- Con: `R/StaffElementRenderer.java:73` calls `RestRenderer`, so the two classes then depend
  on each other.

## Confirmations

**Decision:** Confirmed as written, except the entries that carry their own line.

### C1. `ElementFrame` is one of two kinds, and a line-level pass has none

**Decision:** `ElementFrame` is sealed, `InLine(int elementIndex)` or `Preview()`, with no shift in the frame; the element pass is shifted by `renderShifted`, as the other passes are; the rest is as the list below states.

**Note:** `renderShifted`, and `PreviewShift` as a record in `ui/renderer`, are superseded: `LayoutEngine.displaced` lays out the displaced line, and a renderer draws the layout that it gets. The two kinds of `ElementFrame` stand.

`R/ElementFrame.java:48-80` encodes three kinds in a `@Nullable` index and a NaN override
(findings-2, C6). The queries on `withElement` (3 sites), `currentElementIndex()`,
`hasOverrideElementX()` and `previewShift()` (`R/SlideRenderer.java:171`,
`S/LineRenderer.java:227`) show that no reader of the preview shift holds an element's frame.

The structure:

- `sealed interface ElementFrame permits ElementFrame.InLine, ElementFrame.Preview`.
  `record InLine(int elementIndex)`: its X is the layout's X. `record Preview()`: the insertion
  preview, which is not in the line; its X is 0.
- `resolveElementXSs(element, invariants)` is answered by the kind.
- `S/LineRenderer.renderElements` draws each element inside
  `renderShifted(g2, previewShiftSs(...), () -> noteRenderer.render(invariants, new InLine(i), element, g2))`,
  the call form of `renderAttachments`. `computeOverrideXSs` (lines 206-219) and its NaN are
  deleted. Each renderer that this reaches uses X only additively, so the drawing is the same:
  `R/StaffElementRenderer.java:94,115-116`, `R/RestRenderer.java:50`, `R/BarRenderer.java:54`
  and the pen X of `R/KeySignatureRenderer.drawRun`.
- The comment at `S/LineRenderer.java:337-338` is deleted with the state that it warns of.
- `StaffElementRenderer.renderStem` takes the index from the `InLine` frame, where it scans with
  `line.getElementIndex(note)` (`R/StaffElementRenderer.java:188-189`). A beamed note is always
  `InLine`, because `Preview` is `UNBEAMED`.
- `PreviewShift` becomes a top-level record in `ui/renderer`. It gets
  `shiftSsAt(int index)`, which is `R/SlideRenderer.previewShiftSs` (lines 190-192) and the
  same rule inside `S/LineRenderer.previewShiftSs` (lines 226-236); the pinned barline stays
  in `LineRenderer`. `LineComponent.lineFrame()` returns `@Nullable PreviewShift`.
- `LINE_LEVEL`, `lineLevelWithPreviewShift`, `withElement`, `hasOverrideElementX` are deleted.
  The line-level passes of `TupletRenderer` and `TrillRenderer` take no frame (subject to Q1),
  and `SlideRenderer` takes the `@Nullable PreviewShift`.
- `LyricTextRenderer.render` takes `InLine`, and its throw on a null index (after line 72) is
  deleted. Its one caller is `S/LineRenderer.java:366`.
- `StaffElementRenderer.noteBeaming` asks the frame, not `line.contains`: `Preview` is
  `UNBEAMED`, and `InLine` gives the index.

**Ruled out — a shift component in `InLine`.** It is a second mechanism for one displacement:
`InLine(i, shift)` under `renderShifted` compiles and moves a mark twice, and the attachment pass
must build `InLine(i, 0)` for an element that is displaced.

**Ruled out — one class with an enum of the kind.** The index stays `@Nullable`, and the
lyric renderer keeps its throw. **Ruled out — pass the X and the index as parameters.** The
preview then has no index to pass, so the parameter is `@Nullable` again.

### C2. A decoration's color takes its owner's index, not a frame

**Decision:** The structure below; the articulation renderer sets `decorationColor(target, elementIndex())` for `InLine`, and for `Preview` sets no color, so that it draws in the ambient color as the accidental does (`R/StaffElementRenderer.java:304-310`). It does not call `decorationColor(target)` for the preview, which would ask the selection about an articulation of a note that is not in the line.

`LineHighlights.decorationColor(target, @Nullable owner, frame)` (`R/LineHighlights.java:277-309`)
has ten call sites. None passes a `HitTarget.Element` (`PlacedAttachment.hitTarget()` is a
`HitTarget.Attachment`), so the dispatch at lines 278-280 is dead. The frame serves only to
find the owner's index, and `line.contains` only to find the preview again.

The preview's color there is never seen: `S/PreviewElementOverlay` draws it only through
`DisplayList.record`, and `DisplayList.replay` paints all ink in the preview color
(`S/RecordedInkOverlay.java:115`).

The structure: two methods, `decorationColor(target)` for a decoration with no owner in the
line (selection color, else `ScoreColors.ELEMENT_COLOR`), and
`decorationColor(target, int ownerIndex)` (selection color, else the owner's color).
`getDecorationColor` and its preview branch are deleted. Ending, hairpin and tuplet call the
first. The attachment renderers take `ElementFrame.InLine` and pass `elementIndex()`. The
trill passes its anchor's index. The articulation renderer chooses by the kind of frame: for
`InLine` the second method, and for `Preview` no color.

`colorFor(HitTarget.Element, @Nullable Integer)` then takes an `int`, and its null branch
(lines 249-251) is deleted. Its one caller, `R/StaffElementRenderer.java:306`, asks it only
for an `InLine` frame; for the preview the color is not seen.

**Ruled out — pass the owner element.** The method must then test `line.contains` to keep the
preview from `getElementIndex`, and scans the line for each decoration.

### C3. Only an articulation asks a frame for decoration layouts

`decorationLayoutsFor` has two callers, `R/ArticulationRenderer.java:58` and
`R/AttachmentRenderer.java:56`. Attachments are never drawn for the preview
(`S/PreviewElementOverlay.java:101-109`), so `AttachmentRenderer` takes `InLine` and reads
`invariants.getLayoutResult().decorationLayouts()`. The frame method takes a `NoteElement`:
`InLine` gives the layout's, and `Preview` computes it for X 0. The three `@Nullable` cache
fields (`R/ElementFrame.java:54-56`) are deleted, because each preview recording asks once.
`ArticulationRenderer.render` takes a `NoteElement`, and its early return is deleted: both
callers test the same (`S/LineRenderer.java:359`, `S/PreviewElementOverlay.java:106`).

### C4. The hyphen preview's end is an absence, not NaN

`R/LyricConnectorRenderer.hyphenChainPreviewEndXSs` (lines 112-126) returns `Double.NaN` for
none. It returns `@Nullable Double`.

### C5. The line and the song are held once

`S/LineRenderer.java:127-134` gives the line to both builders, and `LineComponent.getSong()`
is `line.getSong()`. `LineHighlights` owns the line, and gives it. `LineInvariants.line()`
and `getSong()` are derived from it. `requireCurrentLine()` (15 references) and the fields
`currentLine` and `song` are deleted.

**Ruled out — keep both fields.** Two instances can then name different lines.

### C6. The edited lyric is one `HitTarget.Lyric`

`LyricEditor.getActiveElement()` and `getActiveScript()` are not nullable
(`ui/component/LyricEditor.java:466-472`), so the pair is absent only when no editor is open.
`LineInvariants` holds `@Nullable HitTarget.Lyric editedLyric`, built at
`S/LineRenderer.java:115-125`.

**Ruled out — a new record of element and script.** It repeats the components of
`HitTarget.Lyric`.

### C7. The selection provider is required

The one caller of `LineHighlights.builder` (`S/LineRenderer.java:127-128`) passes the
`ScoreView`. `selectionProvider` moves into `builder(line, lineIndex, lintReport,
selectionProvider)`, and `setSelectionProvider` and the tests at
`R/LineHighlights.java:320,368` are deleted.

### C8. `Playing` does not carry what the line gives

**Decision:** `Playing` is `(Line line, int noteIndex)`. The `LineHighlights` constructor resolves the grace index once, beside `playingTieRange`, under `playing.line() == line` and `line.hasIndex(noteIndex)`, into a private `@Nullable Integer` field (a note need not have a grace note); `isElementPlaying` reads the field. One `hasIndex` test guards both derived values.

`PlaybackController.java:174-175` sets `graceNoteIndex` to
`line.precedingGraceNoteIndex(noteIndex)`, the one producer.
`dom/StaffElementRun.precedingGraceNoteIndex` reads `getElement(index - 1)`, which throws for an
index more than one past the line, and the stored index can be stale (C10). So
`isElementPlaying` (`R/LineHighlights.java:379-387`), which has no `hasIndex` test, must not ask
the line.

**Ruled out — keep the component.** An `int` and an `Integer` index stand side by side, and a
caller can give any index as the grace note.

### C9. Two dead `hasIndex` tests

`isElementSelected` (`R/LineHighlights.java:367-373`): an index past the line is in no
selected range, so the answer is false without the test (`SelectionCoordinator.java:243-246`).
The one such caller is `R/SlideRenderer.java:116`, with `noteIndex + 1`.
`isElementFlagged` (lines 355-357): each path to it passes an index of an element of the line
(`positionFacts`, from `getElementColor`, `getLyricColor`, `getLyricConnectorColor`,
`colorFor`).

### C10. What stays

- **`@Nullable Color`** from `getElementColor`, `colorFor` and `getBeamHighlightColor`, and
  `null` from `ColorPriority.decide`: nothing highlights the item, and each caller has its own
  fallback (pending cancel, a tie's other end, a slide's target). `isStaffLineSelected()` and
  `isElementSelected(int)` keep their form.
- **`replacementTarget`, `playing`, `playingTieRange`, `editedLyric`, the `PreviewShift`**:
  each is honestly absent. So are the three `null` returns in `playingTieRange`: a rest
  plays, and a note need not be tied.
- **The `hasIndex` tests on `Playing`** (`R/LineHighlights.java:93,415`). `LineComponent`
  keeps an index across paints. Editing is refused during playback by a flag on each action
  (`ui/action/UIAction.java:545`), so nothing in the types shows that the index stays good.
  **Ruled out — `Playing` holds the element:** the same test becomes `line.contains`.
- **`sourceElementIndex` null** in `getLyricConnectorColor`: a continued melisma. **The test
  `elementCount() > 0`** (line 213): `layout/LyricLayoutBuilder.java:447-449` gives the
  leading connector from the entering mark, whatever the line holds.
- **The check for a null layout** at `S/LineRenderer.java:110-112`: `LineComponent` drops its
  layout when the song changes and computes it again.
- **`lineIndex` as a parameter of `LineHighlights`.** **Ruled out — derive it with
  `line.index()`:** that throws for a line that the song no longer holds
  (`dom/Line.index`), and `LineComponent` already has the index.
- **`ScoreColors` and `SelectionProvider`** have no guard, no `@Nullable` and no operation to
  move.

## Questions for the user

### Q1. During the preview of a grace note's host, which marks move with the notes?

**Decision:** The user: all marks follow their notes. Each end of a beam, a tie, a tuplet bracket, a
trill, an ending, a hairpin, a lyric hyphen and a lyric extender moves with its own note, so a mark that
spans the insertion point stretches. Structure: every span renderer and the lyric connector renderer take
the `@Nullable PreviewShift` and apply `shiftSsAt` of each end's index to that end. The line-level passes
that C1 leaves without a frame take the shift, not a frame. No beam or tie is moved whole by its first note.

**Note:** The structure sentences above (every span renderer and the lyric connector renderer take the
`@Nullable PreviewShift`, and the line-level passes take the shift) are superseded by
`LayoutEngine.displaced`, which runs the horizontal rule of each mark over the displaced columns. The
user's answer stands.

When you have placed a grace note and move the pointer to place the note that follows it, the
notes to the right of the insertion point slide right to show the room that note will take.
Note-attached marks slide with their notes, a glissando stretches between its two notes, and a
beam or a tie slides whole, by the distance its first note moves. Tuplet brackets, trills,
endings, hairpins and lyric hyphens and extenders do not move. This is from the code, not from
a run of the app. No guide or earlier decision says which of these should move; the change
that added the preview speaks only of shifting the elements that follow.

- **They follow their notes** (each end moves with its own note, so a mark that spans the
  insertion point stretches, beams and ties included). The preview looks like the line after
  the insertion. Con: more of the score moves while you aim. Structure: every span renderer
  takes the preview shift and applies it to each end.
- **Only what moves now moves.** The preview stays a rough guide to the room. Con: a bracket,
  trill or hairpin sits over the wrong place, and a beam or tie that spans the insertion point
  comes away from its notes until you click. Structure: as in C1.
