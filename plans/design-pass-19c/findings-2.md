# Design Pass 19c — Findings of Step 2: Class design

Paths are relative to `src/main/java/songscribe/`. `R/` is `ui/renderer/`, and `S/` is
`ui/component/score/`. Each reference query is `ide_find_references` on the named member,
over production and test files, unless the entry says otherwise.

This document covers step 2 only. Decision 1 creates a type, and decision 2 renames or
dissolves one, so step 3 runs on its own.

## Decisions

### D1. `LineInvariants` holds two concepts: what a line is drawn with, and which color each item takes

**Decision:** Structure A. `LineHighlights` in `ui/renderer` holds the line, its index, `selectionProvider`, `replacementTarget`, `playing`, `playingTieRange`, `lintReport`, and every member of `R/LineInvariants.java:191-468`, with `ElementLint` and `lintOn` (`LineHighlights.ElementLint`, `LineHighlights.Playing`); `LineInvariants` keeps the line context and the line, holds one `LineHighlights` and gives it with `highlights()`, and `S/LineRenderer.buildInvariants` builds both. `LineHighlights` has no `getSelectionProvider()`: its two readers ask it whether an element is selected (`R/BeamGroupRenderer.java:102,109-110`) and whether the staff line is selected (`S/LineRenderer.java:144-146`), in a query form that step 3 decides. `RenderingUtils.decorationColor` and `getDecorationColor` go to `LineHighlights`, as step 3 places them.

`R/LineInvariants.java` has two groups of fields, and no method reads both groups:

- **The line context**: `song`, `middleLineYSs`, `layoutResult`, `lyricFontMetrics`,
  `viewScale`, `activelyEditedElement`, `activelyEditedScript` (lines 64-77). Each has
  only a getter (lines 135-178).
- **The highlight state**: `selectionProvider`, `replacementTarget`, `playing`,
  `playingTieRange`, `lintReport` (lines 74-84). Every method from line 191 to line 468
  reads only these, with `currentLine` and `lineIndex`: `lintOn`, `isDefaultColor`,
  `getElementColor`, `getLyricColor`, `getLyricConnectorColor`, `colorFor` (two),
  `isElementSelected`, `isElementHovered`, `isElementPlaying`, `isElementInPlayingTie`,
  and the private methods under them.

`currentLine` and `lineIndex` are the only fields that both groups read. The record
`LineInvariants.Playing` (line 61) is highlight state that `ui/playback/PlaybackController.java:174`
creates and `S/LineComponent.java:96` stores, and neither of them draws a line.

**Structure A — split.** A new type `LineHighlights` in `ui/renderer` holds the highlight
state, the line and its index, and every member of the second group. `ColorPriority` is
its vocabulary. `Playing` becomes `LineHighlights.Playing`. `LineInvariants` keeps the
line context, holds one `LineHighlights`, and gives it with `highlights()`.
`S/LineRenderer.buildInvariants` (lines 105-141) builds both. A renderer that asks for a
color asks `invariants.highlights()`. `RenderingUtils.decorationColor` and
`getDecorationColor` (`R/RenderingUtils.java:91-140`) are color decisions, and step 3
places them on `LineHighlights`.

- Pro: each type has one concept. `PlaybackController` and `LineComponent` name the
  highlight type for `Playing`, not the context of a paint.
- Pro: confirmations C4 and C5 get an owner that is only about color.
- Con: no real downside found. Both types hold `currentLine`, which is the same object,
  set at one place (`S/LineRenderer.java:129-130`).

**Structure B — one type.** `LineInvariants` stays as it is, and C4 and C8 name
`LineInvariants` as the owner.

- Pro: a renderer takes one object and asks it everything, as today.
- Con: `PlaybackController.java:174`, `PlaybackController.java:216` and
  `LineComponent.java:96,185,192` keep naming the per-paint context type to hold a
  playback position.

### D2. What `RenderingUtils` is, once each member with an owner has left it

**Decision:** Structure B, all of it built in this pass, with nothing of the glyph part carried forward.

- `smufl/BravuraFont` gets the font at a share of the full size, with its cache (`RenderingUtils.musicFontAt` and `SCALED_MUSIC_FONTS`). It is not on `ScaledGlyph`.
- `ScaledGlyph` gets the origin X for a placed left edge and the origin Y for a placed top edge (both scaled, the Y one in terms of `inkTopYSs()`), and `draw(g2, originSs)`, which sets the font of its scale, draws in the color set on `g2`, and restores the font.
- `drawBravuraGlyph(g2, glyph, origin)` becomes `ScaledGlyph.atDesignSize(glyph).draw(g2, origin)`. The hand-set font and `drawString` at `R/StaffElementRenderer.java:128-129,268-269,311-312`, and the glyph items at `R/DecorationContentRenderer.java:59`, ask a `ScaledGlyph`.
- `GlyphRun.draw` (`R/GlyphRun.java:95-107`) draws each tile through `tile.draw` at `startXSs + i * tile.advanceSs()`.
- `drawLedgerLine` becomes a private method of `StaffElementRenderer`. `layoutYToComponentYSs` and the decoration color go where this item says.
- `drawDots` takes `layout/DotRow`, which cannot draw: step 3 names its owner in the package of its two callers. `RenderingUtils` is deleted once that is placed, and is never renamed to `GlyphInk`.
- The build changes `guides/subsystems/line-layout.md:40` to name the `ScaledGlyph` members in place of `RenderingUtils.glyphOriginXSsFromLayoutLeft` and `glyphOriginYSsFromLayoutTop`.

`R/RenderingUtils.java` is a static bag of four concepts. Three have owners:

- the music font (lines 50-82) — confirmation C2;
- the colors (lines 84-85) — confirmation C3;
- the color of a decoration (lines 91-140) and `layoutYToComponentYSs` (lines 142-148) —
  step 3 places them on the type that D1 settles and on `LineInvariants`.

The fourth has none: **the ink of one music glyph at a placed position.** Its members
are `drawBravuraGlyph` (line 161, 9 references), `drawDots` (line 177, 2 references),
`glyphOriginYSsFromLayoutTop` (line 187, 5 references), `glyphOriginXSsFromLayoutLeft`
(line 196, 5 references), and `musicFontAt` (line 75, 4 references) with its cache.
`drawLedgerLine` (line 150) has one caller, `R/StaffElementRenderer.java:283`, draws no
glyph, and goes to that class as a private method under either structure.

**Structure A — rename.** `RenderingUtils` becomes `GlyphInk`, a final class of static
methods with the five members above.

- Pro: the concept has a name, and `guides/subsystems/line-layout.md:40` names one type
  for the two origin conversions.
- Con: `R/ScaledGlyph.java` is already *a SMuFL glyph drawn at a uniform scale of its
  design size*, and its `inkTopYSs()` (line 43) is the term that
  `glyphOriginYSsFromLayoutTop` subtracts (`RenderingUtils.java:188-189`) for the scale
  1. The concept *a glyph at a scale* then has two types: one holds the metrics, and
  `GlyphInk` holds the font of the scale and the origin.

**Structure B — the glyph owns its ink.** `ScaledGlyph` gets the font of its scale
(`musicFontAt`), the two conversions from a placed left and top to its origin, and
`draw(g2, originSs)`. `drawBravuraGlyph(g2, glyph, origin)` becomes
`ScaledGlyph.atDesignSize(glyph).draw(g2, origin)`. `drawDots` goes to its two callers'
shared owner, which step 3 names. `RenderingUtils` is deleted.

- Pro: one type for a glyph at a scale. `R/GlyphRun.java:96-105` and
  `R/StaffElementRenderer.java:128,268,311` set the font and draw the string by hand, and
  can ask the glyph.
- Con: no real downside. `ScaledGlyph` belongs to register row `19d + 19g`, but nothing in
  that row must be settled first: the type is package-private, its whole use is
  `R/GlyphRun.java:41,64,78,86` and `R/TrillRenderer.java:88`, and B adds members and
  changes neither of its two queries.

## Confirmations

**Decision:** confirmed as written, except the entries that carry their own line.

### C1. `ElementRenderer` is deleted

`R/ElementRenderer.java` is an interface that no code uses as a type. The query on
`songscribe.ui.renderer.ElementRenderer` answers five `implements` clauses and nothing
else in Java: `R/LyricTextRenderer.java:42`, `R/ArticulationRenderer.java:37`,
`R/RestRenderer.java:28`, `R/StaffElementRenderer.java:46`, `R/BarRenderer.java:34`. No
field, parameter, local or method reference has the type. Each caller names its renderer:
`S/LineRenderer.java:190,203` and `S/PreviewElementOverlay.java:102,107`.

The fix deletes the interface, the five `implements` clauses, and the `@Override` on each
`render`.

**Ruled out — keep it, and call the renderers through it.** Nothing varies over it. The
callers choose a renderer by what they draw, not by a value, and
`StaffHeaderRenderer.render(invariants, header, g2)` (`S/LineRenderer.java:176`) and the
span renderers have other parameter lists, so the interface cannot name the set of
renderers either.

### C2. The music font has one owner, `smufl/BravuraFont`

**Decision:** confirmed, and the font at a share of the full size goes to `BravuraFont` too (D2), so `musicFontAt` does not stay in `RenderingUtils`.

`R/RenderingUtils.java` gives the font of `BravuraFont.font()` two more names:

- `getMusicFont()` (line 59), whose body is `return BravuraFont.font()`. References:
  `ui/KeyDisplay.java:72`, `ui/component/DurationListCellRenderer.java:44`,
  `util/UIUtils.java:735`, and line 65 of the class itself.
- `MUSIC_FONT` (line 52), set from `getMusicFont()` in a static block (lines 63-69).
  References: `R/KeySignatureRenderer.java:94`, `R/RestRenderer.java:51`,
  `R/StaffElementRenderer.java:94`, `R/GlyphRun.java:100`, and lines 77, 81 and 167 of
  the class itself.
- `FONT_SIZE` (line 50) is `BravuraFont.SIZE_SS`. Its one reference is line 81.

`BravuraFont.font()` returns `Holder.INSTANCE`, so the constant caches nothing that the
owner does not hold already. The fix deletes the three members and the static block, and
each reference names `BravuraFont.font()` or `BravuraFont.SIZE_SS`.

**Ruled out — keep `MUSIC_FONT` as the name that renderers use.** Three classes outside
`ui/renderer` then keep importing a renderer class to get a font that `smufl` owns.

### C3. Every color that the score is drawn in is in `ScoreColors`

**Decision:** confirmed, and `ScoreColors.getLintColor()` returns the new overflow getter, so the key is named once. The pending-cancel red stays a color that `LineRenderer.getElementColor` applies below every fact, and is not a `ColorPriority` fact.

`R/ScoreColors.java` holds four colors. The others are in four more places:

- `RenderingUtils.ELEMENT_COLOR` (line 85, 9 references outside the class) and
  `RenderingUtils.STAFF_LINE_COLOR` (line 84, one reference, `S/LineRenderer.java:158`);
- `LineInvariants.REPLACED_ELEMENT_COLOR` (line 53), also read at
  `R/BeamGroupRenderer.java:131`;
- a bare `Color.BLACK` for an element with no highlight, at `R/LineInvariants.java:382`,
  `S/LineRenderer.java:251` and `R/SlideRenderer.java:121`;
- a bare `Color.RED` for a grace note that the next click cancels, at
  `S/LineRenderer.java:248`;
- `FlatLafKey.SCORE_OVERFLOW_COLOR.get()` at `S/LineRenderer.java:156`, which is the key
  that `ScoreColors.getLintColor()` reads (line 57).

The fix moves each to `ScoreColors` with its value unchanged: constants for the element,
the staff line, the element that an insertion replaces, and the pending cancel, and a
getter for the overflow color. Each site above names it.

**Ruled out — leave the constants that are not theme colors where they are.** The same
black then has three names, and a renderer that falls back to the element color chooses
among them, as `R/SlideRenderer.java:121` and `R/TieRenderer.java:97` do differently.

### C4. *No highlight* is an absence, and the type that D1 settles owns it

**Decision:** confirmed, and the owner is `LineHighlights` (D1).

`LineInvariants.isDefaultColor(Color)` (line 226) tells a caller whether any fact decided
the color, by `color.equals(Color.BLACK)`. Its eight callers are
`R/BeamGroupRenderer.java:98`, `R/SlideRenderer.java:106,112`, `R/TieRenderer.java:93,106`,
`R/RenderingUtils.java:131`, `R/StaffElementRenderer.java:307` and
`S/LineRenderer.java:243`. Each one asks for a color, tests it, and falls back to another
source. `ColorPriority.DEFAULT` (`R/ColorPriority.java:45`) is the same sentinel: it is
not a fact, and no caller puts it into a set (`decide`, line 47, is the one place that
returns it).

The case that breaks: a theme that sets `SCORE_SELECTION_COLOR` or
`SCORE_PLAYING_NOTE_COLOR` to black makes a selected or playing item answer *no
highlight*, so `RenderingUtils.decorationColor` (lines 131-139) gives a selected
decoration the color of its note.

The owner of the invariant is the highlight type of D1: `LineHighlights` under A, and
`LineInvariants` under B. `ColorPriority.DEFAULT` is deleted, and so is
`isDefaultColor`. Step 3 decides the form of the queries. `R/TieRenderer.java:103` and
`R/BeamGroupRenderer.java:95` already return a `@Nullable Color` with this meaning.

**Ruled out — keep the comparison with black.** The case above.

### C5. The color of each fact is asked of its owner, never named by a renderer

**Decision:** confirmed, and the beam's own selection test (`R/BeamGroupRenderer.java:102,109-110`) asks `LineHighlights`, not the selection provider. Both renderers take the color of their fact from the one fact-to-color query on `LineHighlights`.

`R/LineInvariants.java:376-384` maps each `ColorPriority` to its color.
`R/BeamGroupRenderer.java:123-131` repeats two rows of that map by hand: the selection
color for a selected note, and `LineInvariants.REPLACED_ELEMENT_COLOR` for a hovered one,
in the same order. `R/SlideRenderer.java:116-118` repeats the row of the selection.

The fix gives the owner of C4 one query from a fact to its color, which is the body of
`colorOf` without the default. `BeamGroupRenderer.getBeamHighlightColor` and
`SlideRenderer.determineSlideColor` decide their fact and ask it. The rule of the beam,
which notes count as remaining, stays in `BeamGroupRenderer`.

**Ruled out — move the rule of the beam to the owner too.** It reads
`Beam.requireAnchorElementIndex` and `isBeamable` (`BeamGroupRenderer.java:108-117`),
which is the domain of the beam and of register row `19d + 19g`.

### C6. `ElementFrame` owns the kind of pass that it is built for

`R/ElementFrame.java` encodes three kinds of pass in two fields with special values
(lines 50-51):

- a line-level pass: `currentElementIndex` null, `overrideElementXSs` NaN (`LINE_LEVEL`,
  line 48);
- an element of the line: an index, and an X override or NaN
  (`S/LineRenderer.java:202,341`);
- the preview element, which is not in the line: `currentElementIndex` null, and an
  override of 0 that is set only so that `hasOverrideElementX()` answers true
  (`S/PreviewElementOverlay.java:89-99`).

`RenderingUtils.getDecorationColor` (lines 96-108) finds the third kind again by a null
index and `line.contains(element)`. The owner is `ElementFrame`. Step 3 decides the form.

### C7. `LineInvariants` owns its own completeness

`LineInvariants.Builder` (lines 470-562) lets an instance exist with no line, no line
index and no Y of the middle line, and it checks the layout and the lyric metrics in
`build()` (lines 554-558). The query on `LineInvariants#builder` answers one call,
`S/LineRenderer.java:129`, and that call sets every property (lines 129-140). The owner
of *every property is set* is the construction of `LineInvariants`. Step 3 decides the
form.

### C8. The lyric that is being edited is one value

`activelyEditedElement` and `activelyEditedScript` (`R/LineInvariants.java:72-73`) are
two nullable fields. `S/LineRenderer.java:120-128` states that they mean something only
as a pair, and sets both from one check. `hit/HitTarget.Lyric` already holds an element
and a script (`R/LineInvariants.java:261`). The owner is `LineInvariants`, with one
nullable value of that pair. Step 3 decides the form.

### C9. Dead members are deleted

- `LineInvariants.getCurrentLine()` (line 139): the query answers no reference.
- `LineInvariants.playing()` (line 415): the query on `LineInvariants#playing()` answers
  no reference.
- `ElementFrame.overrideElementXSs()` (line 93): the query answers one reference, line 69
  of the class itself, which reads the field of `LINE_LEVEL`.

### C10. `isElementPlaying` and `isElementInPlayingTie` become private

Both are public (`R/LineInvariants.java:419,432`). The query on each answers one
reference, `isElementOrTiePlaying` at line 393.

### C11. `SelectionProvider` stays

`jet_brains_find_implementations` answers one implementer, `ui/component/ScoreView`. The
interface stays, because it is what keeps `ui/renderer` from naming `ScoreView`: the
renderers ask two questions of the selection (`R/SelectionProvider.java:31,37`), and
`ScoreView` is a Swing component of a package that reads `ui/renderer`.

**Ruled out — delete it, and give `LineInvariants` the `ScoreView`.** `ui/renderer`
would import `ui/component`, which imports `ui/renderer` (`S/LineRenderer.java`).
`ide_search_text` for `import songscribe.ui.component` under `ui/renderer` answers no
match today.

### C12. What is not abstracted

**Decision:** confirmed, except that `ElementLint` is nested in `LineHighlights` (`LineHighlights.ElementLint`), and `ColorPriority` is the vocabulary of `LineHighlights` (D1).

- **No type for the set of renderers.** After C1, a renderer is a class that its caller
  names. Their parameter lists differ, and nothing chooses among them by a value.
- **`ColorPriority` stays an enum whose declaration order is the priority**
  (`R/ColorPriority.java:26-33`), less `DEFAULT` by C4.
- **`LineInvariants` and `ElementFrame` stay two types.** One is built for each paint of
  a line (`S/LineRenderer.java:83`), and the other for each element in it
  (`S/LineRenderer.java:202`).
- **`ElementFrame.PreviewShift` and `LineInvariants.ElementLint` stay nested records.**
  Each has one owner and no reader that does not hold the owner.
