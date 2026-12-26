# Findings — Step 2, Class design — pass 19e

This document covers step 2 only. Decision 1 offers a structure that creates a type, so step 3
has its own document.

## Decisions

### D1. Where the drawing of a note lives

**Decision:** A. A new type `NoteRenderer` in `ui/renderer`, in the static form of D2 (private
constructor, static `render`, static private helpers, no `INSTANCE`, no `getInstance()`), takes
`renderNote`, `renderNoteHead`, `renderStem`, `renderFlags`, `renderLedgerLines`,
`drawLedgerLine`, `renderAccidental`, `HALF_BEAM_THICKNESS_SS` and `STEM_ARC_RATIO`, with one
entry `render(LineInvariants, ElementFrame, NoteElement, Graphics2D)`. `StaffElementRenderer`
keeps the switch `render` and `renderBreathMark`; the breath mark stays there because its glyph
and seat are on `BreathMarkElement`, so a type for it would own no geometry. The local
`noteRenderer` in `LineRenderer.renderElements` is not renamed: it is deleted, and the loop calls
`StaffElementRenderer.render` statically.

`StaffElementRenderer.render` (`ui/renderer/StaffElementRenderer.java:65-80`) is the switch over
the sealed `StaffElement`. Three of its five arms hand the element to the type that draws that
kind: `RestRenderer` (`:73`), `BarRenderer` (`:75`), `KeySignatureRenderer.renderMidLine` (`:77`).
The other two are drawn by private members of the same class: the note by `renderNote`,
`renderNoteHead`, `renderStem`, `renderFlags`, `renderLedgerLines`, `drawLedgerLine` and
`renderAccidental` with the constants `HALF_BEAM_THICKNESS_SS` and `STEM_ARC_RATIO`
(`:49-54`, `:82-100`, `:119-262`), and the breath mark by `renderBreathMark` (`:102-117`).

- **A. A new type `NoteRenderer` in `ui/renderer`.** It takes the seven note members and the two
  constants, with one entry `render(LineInvariants, ElementFrame, NoteElement, Graphics2D)`, in
  the form of `RestRenderer.render`. `StaffElementRenderer` keeps `render` and
  `renderBreathMark`. The local `noteRenderer` in `LineRenderer.renderElements`
  (`ui/component/score/LineRenderer.java:166`), which holds a `StaffElementRenderer`, is renamed
  `elementRenderer`.
  - Pro: the choice of the renderer for a kind and the geometry of one kind are two types, as
    they are for a rest, a barline and a key change.
  - Con: the breath mark stays the one kind that the dispatcher draws itself
    (`:102-117`, two statements).
- **B. No change.**
  - Pro: no type is added.
  - Con: the type named for every staff element holds the stem, flag, ledger line and accidental
    drawing of one kind, and its caller names it for that kind (`LineRenderer.java:166`,
    `var noteRenderer = StaffElementRenderer.getInstance()`), while the loop at `:177` passes it
    every element.
- **C. Dissolve `RestRenderer` into `StaffElementRenderer`**, so that the class draws every kind
  that no other code draws. Query: `ide_find_references` on `RestRenderer#getInstance` answers
  one use, `StaffElementRenderer.java:73`. `BarRenderer` and `KeySignatureRenderer` stay, because
  `KeySignatureRenderer.renderCautionary` (`:72`) and `StaffHeaderRenderer.render` (`:55`) call
  them.
  - Pro: one rule states where a kind is drawn: in `StaffElementRenderer`, unless a second caller
    draws the same ink.
  - Con: the con of B, with the rest added to it.

Lean: A, because B and C leave the answer to "what varies" (the kind of the element) in two
forms inside one class.

### D2. The six renderers are instances that hold no state

**Decision:** A. Each of the six classes keeps its private constructor, loses `INSTANCE` and
`getInstance()`, and every method is static. The callers change as A lists them. The other
renderers of `ui/renderer` are not converted in this pass: the record's *Findings raised* carries
them to their rows.

Each of `StaffElementRenderer`, `RestRenderer`, `BarRenderer`, `ArticulationRenderer`,
`StaffHeaderRenderer` and `KeySignatureRenderer` has a private constructor, a private static
`INSTANCE`, a public `getInstance()`, and no instance field. `BarRenderer.drawSingleBarLine`
(`BarRenderer.java:66`) and `KeySignatureRenderer.drawRun` (`KeySignatureRenderer.java:83`) are
already static, beside instance methods of the same class.

- **A. Static methods.** Each class keeps its private constructor, loses `INSTANCE` and
  `getInstance()`, and its public methods become static. The callers change:
  `LineRenderer.java:154`, `:166`/`:177`, `:250`, `:281`,
  `PreviewElementOverlay.java:98`, `:101`, and `StaffElementRenderer.java:73`, `:75`, `:77`.
  - Pro: no type of the target has an instance that means nothing, and each class has one form
    of member, not two.
  - Con: the other renderers of `ui/renderer` keep `getInstance()` until their rows are taken
    (`ide_search_text` for `getInstance()` in `ui/renderer` answers 17 other declarations, for
    example `TieRenderer.java:47`, `BeamGroupRenderer.java:64`, and the five calls of
    `AttachmentRenderer.java:60-88`), so `LineRenderer` calls the family in two forms.
    `guides/conventions/singletons.md` says: "Do not retrofit an existing `getInstance()`-style
    singleton unless the task calls for it."
- **B. No change.**
  - Pro: the 25 renderers of the package have one form.
  - Con: the public `getInstance()` of six types is the form that
    `guides/conventions/singletons.md` forbids for a singleton ("Never expose a public
    `getInstance()`, and never make the public API instance methods"), and the guide's reason for
    an instance, state that the instance owns, does not hold for any of the six.

Lean: A, because the class design of these six types is the task of this pass, which is the
case that the guide's last rule excepts, and each later renderer row then does the same.

## Confirmations

**Decision:** confirmed as written, except the entries that carry their own line.

### C1. No common interface for the renderers — stays

The six types share no supertype, and get none. Their entries take different subjects
(`StaffElement`, `RestElement`, `BarElement`, `NoteElement`, `StaffHeader`,
`CautionaryKeySignature.Placement`, `KeyChangeElement`), and no caller holds one as a value of a
common type: `ide_find_references` on each `getInstance` answers only direct calls
(`LineRenderer.java:154`, `:166`, `:250`, `:281`, `PreviewElementOverlay.java:98`, `:101`,
`StaffElementRenderer.java:73`, `:75`, `:77`). An interface `Renderer<T>` is ruled out: no code
would call through it, and `renderCautionary`, `renderMidLine` and `StaffHeaderRenderer.render`
do not take an `ElementFrame`.

### C2. What varies is carried by three sealed types, each read by an exhaustive switch — stays

**Decision:** stays. `ElementFrame` is read by its methods, and by one `instanceof`
(`ArticulationRenderer.java:69`, the color) that step 3 takes.

- The kind of element: the switch over `StaffElement` at `StaffElementRenderer.java:71-79`.
- Whether the element is in the line or the preview: `ElementFrame` (`ElementFrame.java`,
  sealed: `InLine`, `Preview`), by its four methods.
- The ink of an articulation: the switch over `ArticulationInk` at
  `ArticulationRenderer.java:74-79`.

A `draw` method on the `dom` types in place of the two switches is ruled out: `StaffElement` and
`ArticulationInk` are in `dom`, and the drawing takes `LineInvariants`, `ElementFrame` and
`ScaledGlyph` of `ui/renderer`.

### C3. `KeySignatureRenderer` is one concept — stays one type

It draws a run of key signature accidentals in three places: the mid-line key change
(`renderMidLine`, `:54`), the cautionary at the end of a line (`renderCautionary`, `:63`), and
the header's run, through `drawRun` (`:83`, called from `StaffHeaderRenderer.java:55`). A split
into a mid-line and a cautionary renderer is ruled out: both would call the same `drawRun`, which
would then need a third type to live in. `StaffHeaderRenderer` stays apart, because it also draws
the clef, and by the claimed decision of pass 18h `StaffHeader` and `CautionaryKeySignature` have
no common supertype.

### C4. `BarRenderer` stays the one type that draws barline strokes

`drawSingleBarLine` (`BarRenderer.java:66`) and `render` (`:45`) share `drawStrokes` (`:70`).
Query: `ide_find_references` on `BarRenderer#drawSingleBarLine` answers one use,
`KeySignatureRenderer.java:72`. Moving the cautionary barline's strokes into
`KeySignatureRenderer` is ruled out: the stroke widths and the staff height would be drawn from
two places.

### C5. `AccentShape` stays one type in `shape`

It holds one concept, the outline of the accent, beside `EndingBracketShape`, `HairpinShape` and
`TupletBracketShape`. Query: `ide_find_references` on `AccentShape#accent` answers
`dom/ArticulationType.java:44` (the ink of `ACCENT`), `layout/stacking/NoteAttachedStacker.java:103`
and `:106` (the skyline profiles), and one test. Moving the path into `ArticulationType` is ruled
out: `NoteAttachedStacker` would then read the outline through an `instanceof
ArticulationInk.Outline` on the ink of `ACCENT`.

### C6. Owner of the invariant "the X of an articulation's layout is the left edge of its ink": `ArticulationInk`

The claimed finding states that no type carries it. The stacker takes the width of an
articulation from `ArticulationInk.boundsSs()` (`NoteAttachedStacker.widthSs`,
`NoteAttachedStacker.java:401`; `ide_find_references` on `ArticulationInk#boundsSs` answers that
use and `ArticulationType.java:58`). The renderer does not read `boundsSs()`: it seats a glyph by
the glyph's own box (`ArticulationRenderer.java:91-93`) and an outline by
`outline.getBounds2D()` (`:103-107`), a second measurement of the same box. The owner is
`ArticulationInk`, whose `boundsSs()` is the box that both sides must use. Step 3 decides the
form. `LayoutResult.DecorationLayout` is ruled out as the owner:
`DecorationLayouts.getDecorationLayout(OffsetMark)` (`layout/DecorationLayouts.java`) holds the
layout of every offset mark, and a layout holds no ink.

### C7. Owner of the invariant "the Y of a staff position on this line": `LineInvariants`

Four sites add a staff position to `middleLineYSs`, each by hand:
`StaffElementRenderer.java:92` and `:113`, `RestRenderer.java:59`, and
`KeySignatureRenderer.java:94`, which multiplies an `int` by `Staff.HALF_SPACE_SS` where the
others call `toSs()`. `LineInvariants` holds `middleLineYSs` (record component) and already owns
`layoutYToComponentYSs`. Step 3 decides the form.

### C8. No dead member

Every member of the seven types has a production caller. Queries, all `ide_find_references`:
`RestRenderer#calculateRestYSs` — one use, `RestRenderer.java:47`;
`BarRenderer#drawSingleBarLine` — `KeySignatureRenderer.java:72`;
`Key.DrawnAccidental#advanceSs` and `#staffPositionSp` — `KeySignatureRenderer.java:99` and `:94`;
`AccentShape#accent` — as in C5; `StaffElementRenderer#render` — `LineRenderer.java:177` and
`PreviewElementOverlay.java:98`; the five other `getInstance` — as in C1, which also shows a
caller of `renderMidLine`, `renderCautionary`, `ArticulationRenderer.render` and
`StaffHeaderRenderer.render`.
