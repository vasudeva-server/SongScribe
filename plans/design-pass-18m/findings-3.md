# Design pass 18m, step 3 — findings

Paths are relative to `src/main/java/songscribe/` unless they start with `src/`.

**Guards and `@Nullable`s retired: 6.** `getPlain`'s `@Nullable` and the check on it (C1: two), the throw of
`Builder.requireDecorationLayout` (C2), `getDecorationLayout`'s `@Nullable` and the test on it in
`markBoundsSs` (C4: two), and `if (attribution != null)` in `applyUserOffsets` (C6).
**Types introduced to carry an invariant: 0.** D1 also retires the precondition of `tipYSs(Direction)`,
*the stem's own direction*.

## Unrepresentable states and placement

### Decisions

#### D1. The two ends of a stem

**Decision:** neither A nor B. The entry stores the tip alone:
`record StemLayout(double tipYSs, int frenchShorteningLevels)`. The end at the notehead is
`note.getStaffPosition().toSs()` of the note that keys the entry, so the entry does not store it.

- `StemLayout.unbeamed(note)` returns
  `new StemLayout(note.getStaffPosition().toSs() + StemGeometry.unbeamedStemTipYSs(note), 0)`, with no
  `Math.min` or `Math.max`.
- `LayoutEngine.beamLayoutOn` builds `new StemLayout(geometry.beamYSs(), frenchShorteningLevels)`. The locals
  `topYSs` and `bottomYSs` are deleted.
- `topYSs()`, `bottomYSs()` and `tipYSs(Direction)` are deleted, and the record component `tipYSs()` replaces
  them. `ui/renderer/NoteRenderer.java:142`, `src/test/java/songscribe/layout/ElementColumnBuilderTest.java:72`
  and `StemGeometryTest.java:93` call `tipYSs()`.
- `layout/stacking/StructuralStacker.java:141` reads `requireStemLayout(note).tipYSs()`.
- `layout/stacking/NoteAttachedStacker.java:285-288` reserves
  `headBounds(element).union(new NoteBounds(stemLayout.tipYSs(), stemLayout.tipYSs()))`. The head box holds the
  notehead end, and the tip of an inverted stem is reserved too.
- `src/test/java/songscribe/layout/BeamLayoutTest.java:192-197`: the first assertion reads `stem.tipYSs()`, and
  the second (*the stem's root is at the notehead*) is deleted.
- The Javadoc of `StemLayout` states a record that holds the tip.

`LayoutResult.StemLayout(double topYSs, double bottomYSs, int frenchShorteningLevels)`
(`layout/LayoutResult.java:348`) takes two adjacent `double`s. `LayoutEngine.java:306-307,328` puts them in
order by the direction of the beam. `StemLayout.unbeamed` puts them in order with `Math.min` and `Math.max`
(`LayoutResult.java:359`). No other code constructs one. The readers are `tipYSs(Direction)`,
`layout/stacking/NoteAttachedStacker.java:288`, `StructuralStacker.java:141` and
`src/test/java/songscribe/layout/BeamLayoutTest.java:192-196`.

- **A. It stays.**
  - Pro: a stem whose beam lies on the far side of its notehead keeps its tip on the beam, because
    `tipYSs` answers the value that was stored for that end.
  - Con: `new StemLayout(bottomYSs, topYSs, …)` compiles at `LayoutEngine.java:328`, and `tipYSs` then
    answers the notehead end.
- **B. `StemLayout(VerticalBand band, int frenchShorteningLevels)`**, with `topYSs` and `bottomYSs` answered
  from the band, or the readers asking `band()`.
  - Pro: the order is carried by `layout/VerticalBand`, which already carries it for a `Plain`.
  - Con: the compact constructor of `VerticalBand` throws when the top is below the bottom. A beamed stem has
    that form when the beam at its column lies past the notehead
    (`stemLenSs < 0`, `LayoutEngine.java:339`). `BeamScoring` scores stem lengths as demerits
    (`scoreStemLengths`), and I found no proof that it never leaves such a stem. If one exists, the line draws
    it wrong today and would end the app with B.

I am not certain whether the scorer can produce an inverted stem. If it cannot, B has no con.

### Confirmations

**Decision:** confirmed as written, except the entries that carry their own line.

#### C1. `DecorationLayouts.getPlain` is deleted

Its one caller is `layout/stacking/DisplacedDecorations.java:143` (`ide_find_references`: one usage), which
tests for `null`. Every articulation of a committed line has a `Plain`: `HitRegionBuilder.java:173` asks
`requirePlain` for each one of each note, on every committed layout, and `ArticulationRenderer.java:54`
requires one too. `shiftArticulations` calls `requirePlain`, as `shiftAttachments` does for a fermata and a
dynamic (`DisplacedDecorations.java:155,157`).

#### C2. `DecorationLayouts.Builder.requireDecorationLayout` becomes `requirePlain`

Its one caller asks for an articulation (`layout/stacking/StructuralStacker.java:164`). The method searches
five tables in a loop and has its own throw (`DecorationLayouts.java:203-213`). A
`<E extends OffsetMark & IntrinsicHeight> Plain requirePlain(E mark)` on the builder reads the one table that
can hold the mark, through the `require` that the built table uses (`:119`). The loop and the second throw
are deleted.

#### C3. The readers of a fermata, a dynamic and an articulation ask for a `Plain`

`ui/renderer/AttachmentRenderer.java:64,71` and `ArticulationRenderer.java:54` call
`requireDecorationLayout` for a mark whose layout is always a `Plain`. They call `requirePlain`, and
`FermataRenderer.render` and `DynamicMarkingRenderer.render` take a `PlacedAttachment<…, Plain>`, as the
other attachment renderers name the type of their layout. `HitRegionBuilder.java:191` goes on calling
`requireDecorationLayout`, because it asks for an attachment of any kind.

Ruled out: leaving them. The general query drops a type that the table holds.

#### C4. `DecorationLayouts.getDecorationLayout` is deleted

Its one production caller asks for an annotation, which has a typed query
(`ui/component/score/LineSelectionHandler.java:182`). `markBoundsSs` keeps its throw for a flagged element
with no annotation, and then calls `requireAnnotation(annotation).inkRectSs()`. The test of
`annotationLayout` for `null` is deleted. The other callers are tests (text search for
`getDecorationLayout(`): `src/test/java/songscribe/e2e/MessagesPanelDriver.java:312` and
`AttachmentDialogTest.java:302` call `requireAnnotation`, and
`src/test/java/songscribe/layout/DisplacedLayoutTest.java:302` leaves the `Beam` spans out of its marks, which
have no layout, and calls `requireDecorationLayout`. This replaces the call that D3 of `findings-2.md` names
for that test.

Ruled out: keeping it for the tests, which would be production surface that only tests use.

#### C5. `BracketFrame` is placed by its factory, from the obstacles

`TupletGeometry.BracketFrame.of(extent, style, topYSs, riseSs)` takes two adjacent `double`s. Its one caller
(`layout/stacking/StructuralStacker.java:116-119`) derives both from `extent.clearanceChord(obstacles)` and
the style. A factory
`BracketFrame.clearing(BracketExtent extent, Style style, List<ColumnObstacle> obstacles)` does that
arithmetic (`topYSs = yStartSs - style.marginSs() - style.heightSs()`, `riseSs = yEndSs - yStartSs`), and `of`
is deleted. The frame owns the relation of its box to its bracket line.

Ruled out: a factory that takes the `Chord` of the clearance. It accepts a chord of another run.

#### C6. The builder records the attribution block where it stands

`DecorationLayouts.Builder` holds `attributionOffset` beside `attribution` and applies it in
`applyUserOffsets` (`DecorationLayouts.java:166,187-190,226-228`). `DisplacedDecorations.java:185` passes
`UserOffset.NONE.ySs()`, which nothing reads, because a displaced builder never calls `applyUserOffsets`
(its one caller is `VerticalStackingCalculator.java:120`). `SystemStacker.stackAttribution` shifts the block
by `UserOffset.vertical(song.getAttributionUserYOffsetSs())` after it has reserved it, and calls
`putAttribution(Typeset<TextBlock>)`. The field, the parameter and the branch are deleted. Nothing reads the
builder's block between the two points: `stackAttribution` is the last call of `SystemStacker.stack`, and
`applyUserOffsets` is the next use of the table.

Ruled out: a record of the block and its offset. The offset has no use after the block is placed.

#### C7. `StackingLayer` places typeset content

`layout/stacking/SystemStacker.java` does the same two statements four times: it reserves
`content.regions()` at an X, then builds `new DecorationLayout.Typeset<>(xSs, topYSs, content)` with that X
(`:111-115`, `:126-132`, `:184-188`, `:210-214`). Each passes two adjacent `double`s.
`StackingLayer` gets
`<C extends DecorationContent> DecorationLayout.Typeset<C> reserveTypeset(C content, double xSs, StaffAnchor anchor)`,
and the four sites call it. `reserve` stays for the ending, which passes the regions of its brackets
(`StructuralStacker.java:291`).

Ruled out: `reserve` answering a `Typeset`. The brackets of an ending are no `DecorationContent`.

#### C8. The stem and slide entries of a layout are keyed by a note

**Decision:** the four methods take `NoteElement`, and the maps that they write and read are
`Map<NoteElement, …>` too: `Builder.stemLayouts`, `LayoutResult.allStemLayouts`, both `slideLayouts`,
`BeamLayout.stems` (`LayoutResult.java:55,58,380,433,436`) and the local in `beamLayoutOn`
(`LayoutEngine.java:293`). `Builder.getStemLayout` keeps its `StaffElement` parameter.

Every call of `putStemLayout`, `requireStemLayout`, `putSlideLayout` and `getSlideLayout` passes a
`NoteElement` (`LayoutEngine.java:352,384`, `ElementFrame.java:76`, `StructuralStacker.java:141`,
`SlideRenderer.java:69`, `HitRegionBuilder.java:144`), and `beamLayoutOn` keys its stems by the note of each
member. These four take `NoteElement`, which retires half of the precondition of `requireStemLayout`
(`LayoutResult.java:148-149`). The test callers change with them.

Ruled out: narrowing `Builder.getStemLayout` too. `NoteAttachedStacker.java:284` asks it for every element
that has a column.

#### C9. One map answers the stem of an element

The builder searches the stems of each beam and then its own map (`LayoutResult.java:508-518`), and the
constructor merges the same two sources a second way (`:71-77`). `putBeamLayout` puts the stems of the beam
into `stemLayouts`, `getStemLayout` is one `get`, and the constructor copies `builder.stemLayouts`. The two
sources are disjoint, because `calculateUnbeamedStems` skips a beamed column (`LayoutEngine.java:346-350`).

#### C10. The line stores how far it paints below its midline, with no 0 for *no annotation*

**Decision:** as stated below, and the assignment of the field is the last statement of the constructor,
because `belowMidlineSs()` reads `heights` and `lyricMeasurement`.

`lowestSquiggleYSs` is 0 when the line holds no annotation (`LayoutResult.java:61-83`), and only
`paintBelowMidlineSs` reads it (`:224`). The constructor computes the value of `paintBelowMidlineSs` once: it
reduces the squiggle depth of each annotation with `Math::max`, from
`Math.max(belowMidlineSs(), MIN_BELOW_MIDLINE_SS)` as the identity. The field holds that value.

Ruled out: an `OptionalDouble` field. It keeps an absent case that no reader needs.

#### C11. `getLyricAnchor` builds its anchor once

The two branches repeat `new LyricAnchor(new Ss(centerXSs), new Ss(baselineYSs))`
(`LayoutResult.java:296-302`). The branches choose the center X alone. `LyricAnchor` stays a record of two
`Ss`: this method is its one producer, and its reader names each component (`ui/component/LyricEditor.java:752,777`).

#### C12. The other adjacent `double`s stay

- `LineHeights`: one producer, which passes three variables of the same names
  (`layout/stacking/VerticalStackingCalculator.java:133`), and each is at least 0 by construction (`:98-99`,
  `:130`, `:123-131`). A compact constructor that checks would be a guard that no caller reaches.
  Ruled out: a wrapper type for each height. The producer would wrap and `LayoutResult` would unwrap at once,
  so a wrong value could still go into each wrapper.
- `BeamLine(originXSs, originYSs, slope)`: two sites, both in `LayoutEngine` (`:151,278`), each with named
  values. Ruled out: a point type for the origin, whose construction takes the same two `double`s.
- `Volta(ySs, marginSs, brackets)`: one producer (`StructuralStacker.java:291`).
- `Typeset(xSs, ySs, content)`: after C7 it is built only by `reserveTypeset` and by its own `shiftedBy` and
  `movedTo`.

#### C13. The order of `applyUserOffsets` and `build` stays

*Called once, after the last layout* (`DecorationLayouts.java:216`) is kept by one caller
(`VerticalStackingCalculator.java:120`), which needs the shifted layouts for the height of the line before the
table is built. Ruled out: `build` applying the offsets. A displaced layout also builds, and its marks already
stand where the offsets put them (`DisplacedDecorations.java:104,109,114`), so they would be shifted twice.

#### C14. The guards and `@Nullable`s that stay

- **A lookup that can miss:** `getElementColumn` (the edited lyric can be on another line,
  `ui/renderer/LyricConnectorRenderer.java:114`; the layout can be older than the line, `layout/SweepRange.java:82,146`
  and `ui/edit/GraceModeManager.java:110`), `Builder.getStemLayout` (a rest has no stem), `getSlideLayout` (most
  notes own no slide), `getLyricBox` and `getLyricPlaceholder`.
- **A thing that a line draws or does not:** both `cautionaryPlacement()`, `songTempoMark()`, `attribution()`,
  the two builder fields behind them, and the two tests in `DisplacedDecorations.keepSongMarks`.
- **The total query over a keyed table:** the throws of `requireBeamLayout`, of `requireStemLayout` with its
  `@Nullable` parameter, and of `DecorationLayouts.require`. No type can say that a key is in a map.
- `shiftArticulations`' `instanceof NoteElement`: only a note has articulations.
