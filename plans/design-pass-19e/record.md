# Design Pass — Element and staff end renderers

Run by `/design-pass 19e` — register row `19e + 19f`, *Element and staff end renderers*.

**Status:** 🔄 in progress

**Target.** Production:

- `src/main/java/songscribe/ui/renderer/StaffElementRenderer.java`
- `src/main/java/songscribe/ui/renderer/NoteRenderer.java`
- `src/main/java/songscribe/ui/renderer/RestRenderer.java`
- `src/main/java/songscribe/ui/renderer/BarRenderer.java`
- `src/main/java/songscribe/ui/renderer/ArticulationRenderer.java`
- `src/main/java/songscribe/ui/renderer/StaffHeaderRenderer.java`
- `src/main/java/songscribe/ui/renderer/KeySignatureRenderer.java`
- `src/main/java/songscribe/shape/AccentShape.java`

Tests: no test class carries the name of a target type. `src/test/java/songscribe/ui/renderer/` holds
`DisplayListTest.java`, `GlyphRunTest.java` and `LineHighlightsTest.java`, and
`src/test/java/songscribe/shape/` holds `BezierBowTest.java`. Their subjects are not in this target.

| Step | Status | Gate | Plan | Notes |
|---|---|---|---|---|
| 1 Map | ✅ | ✅ | — | |
| 2 Class design | ✅ | ✅ | — | |
| 3 Unrepresentable states and placement | ✅ | ✅ | — | |
| 4 Contracts | ⏳ | n/a | — | |
| 5 Tests and test-only surface | ⏳ | n/a | — | |
| 6 Coverage and mutation | ⏳ | n/a | — | mutation is opportunistic |
| 7 Review | ⏳ | n/a | — | |
| 8a Suite gate | ⏳ | n/a | — | |
| 8b Visual gate | ⏳ | n/a | — | |
| 9 Close out | ⏳ | n/a | — | |

*Gate* is the state of the step's document: ⏳ not written · 📝 written, and the
advisor check is not complete · 📖 checked, and a question for the user is open · ✅ resolved ·
n/a the step has no document. Step 1 of a row that is one target, and a map that
names one system and asks nothing, have no document, and the *Gate* goes straight
to ✅. Where steps 2 and 3 share `findings-2.md`, both rows carry the same marks. A
gated step whose *Gate* is not ✅ has made no code change, so a resume reads the
document rather than the tree.

*Plan* links the step's execution plan once it has one, and is where a resume
picks up — take the first phase that plan's dashboard does not mark ✅. `—` means
the step is small enough to hold in one sitting.

*Notes* holds only a fact that a later step or a resume acts on and that no
other file holds, such as where a step with no plan stands — what is done and
what is left, so a new session can start there. An entry that starts *waits for the user* names a
question that is open outside a gate. An entry *built, not checked* names work that the
checking agent has not read. *Notes* never records a decision,
because the step's findings document holds the decision and the tree holds the
result. The one exception is the *Notes* of step 7: they hold the summary that the
review writes, with each decision of the advisor in it, because the file that held
those decisions is deleted when the review ends. It never records progress through a plan, because the plan's dashboard
holds that. When a step completes,
delete every note that no later step acts on. A finding for a later step goes in
*Findings raised*, not here.

## Findings claimed

Items taken at step 0 from `plans/design-pass-register/carry-forward.md`, and what
each turned out to be. Deleted from that file when claimed.

- `Beaming` is passed beside its `NoteElement`. Do not add a type that pairs the
  two, and do not pass `@Nullable Beam` in its place. A caller that holds a note on no line states the answer
  itself (`LayoutHitTester.onHoveredElementXSs`, `layout/LayoutHitTester.java:218`;
  `ui/component/score/GraceGlissandoPreviewOverlay.java:61`; the preview note, for which
  `ElementFrame.Preview.joiningBeamLayout` answers none), so a pair would have to accept any `Beaming` for any note,
  and a wrong pairing would still compile.
- Paint state has two scopes in `util`, by decision of pass 19a. `GraphicsState.save(g2)`
  (`util/GraphicsState.java:53`) restores the paint, font, stroke and transform. It takes no list of
  properties, and gets none. `ClipScope.narrow(g2, shape)` (`util/ClipScope.java:51`) narrows the clip for a
  block, never replaces it, and restores the clip and the transform. A scope that hands its block a
  `g2.create()` child was refused, because a call on the parent still compiles: add none. Neither scope
  restores rendering hints or the composite. A block that must hand those back paints on a copy of the
  graphics, as `LineOverlayComponent.paintComponent` does.
- The preview element is drawn by running the real renderers under
  `DisplayList.record` (`ui/renderer/DisplayList.java:162`), by decision of pass 19b: `StaffElementRenderer`
  and `ArticulationRenderer` (with `NoteRenderer` for a note), with the renderers and helpers that they call for a note, a rest, a barline or
  a breath mark (`ui/component/score/PreviewElementOverlay.java:97`). Code on that path must not set a clip,
  so it cannot use `ClipScope.narrow`, and it must not use an image, `clearRect`, `copyArea` or attributed
  text: each throws `UnsupportedOperationException` while the pointer moves over the score
  (`ui/renderer/RecordingGraphics2D.java:470-488` for the clip). The replay paints all ink in the preview
  color, whatever color the renderer set. A SMuFL glyph is recorded as glyph ink only when it is drawn as a
  string of that one glyph in the music font, at any size. Any other string or glyph vector is replayed as
  a filled outline, and its bounds are those of the outline.
- `StaffHeader` and `CautionaryKeySignature` have no common supertype, by decision of pass 18h:
  add none for the two renderers.
  The metrics of the header are private to `StaffHeader`; the renderer reads its positions.
- `StemGeometry.computeBaseStem`, `unbeamedStemLengthSs` and `stemCenterXSs`
  require a note whose type has a stem, as `NoteElement.stemmedNotehead()` states. A note with no stem
  must not reach them: `ElementColumn.Extents`, `LayoutEngine.calculateUnbeamedStems` and
  `NoteRenderer.renderNoteHead` (before `renderStem` and `ElementFrame.stemLayoutOf`) check for a stem,
  `StemGeometry.flagBBoxLocalSs` checks for a flag, and the beam code of `LayoutEngine` and `BeamEnds` passes only
  members of a beam.
  Do not add a `StemmedNoteElement` subtype to carry the fact: which types have a stem would then be stated
  by the element type and again by the class that its factory builds, and every `isNoteWithStem()` check
  would stay, as an `instanceof`.
- `hit/HitTarget` is the one name of a thing on a staff line,
  for a click and for the selection. `Selection.Target` stores its `Selectable` part and the line, and
  `Selectable.isLiveOn` stays on the target. A selected line is the shape `Selection.WholeLine`, and
  `HitTarget.StaffLine` is not `Selectable`. Do not add a second hierarchy in `ui/selection`: each kind
  would repeat the components of a `HitTarget` kind, with a conversion at each boundary. The five span
  kinds (`Hairpin`, `Ending`, `Beam`, `Trill`, `Tuplet`) and the four kinds that name a place on an
  element (`Lyric`, `Slide`, `Articulation`, `Attachment`) have no common supertype below `Selectable`, so
  that a new kind does not compile until each consumer decides what to do with it. What a press, a
  double-click or Delete does stays a switch at the consumer, because `hit` imports no UI type.
  A slide target is made only by `HitTarget.ofSlide(note)`: the constructor of `Slide` is private, and the
  glissando of a grace note is a `GraceGlissando`, which is not `Selectable` and holds no note.
  `HitRegistry.hitTest(Point2D.Double)` is the one point query; the pair of a shape and a target is private
  to the registry, so no caller holds a region. A "?" is the kind `MissingLyric`, not `Selectable`.
  `Slide.requireSlide` and `Attachment.requireAttachment` hold the one throw for a target whose occupant is
  gone; a consumer writes none.
- `ArticulationRenderer` takes `layout.xSs()` as the left edge of the ink, which
  is right only while the width of an articulation's layout is the width of `ArticulationInk.boundsSs`. No
  type carries that: a change of the width that the stacker gives an articulation must change the renderer.
- A renderer draws `LineInvariants.layoutResult()`, which in the
  grace-note preview is the displaced one (`LayoutEngine.displaced`, `ui/component/score/LineRenderer.java:115`).
  So no renderer moves a mark for the preview: add no shift to `ElementFrame` (`ui/renderer/ElementFrame.java:32`,
  sealed: `InLine`, `Preview`), which also answers the stem and the joining beam of the note that is drawn
  (`stemLayoutOf`, `joiningBeamLayout`). The attachment renderers and `LyricTextRenderer` take `InLine` only.
- `ui/renderer/LineHighlights` owns every highlight: `null` means
  none, and each caller has its own fallback. `decorationColor` takes the index of the owner element (`:345`) or
  none (`:334`). Every ink color of the score is in `ScoreColors`. By decision, the beam and the slide decide their
  own fact and ask `LineHighlights.colorOf` for its color (`BeamGroupRenderer.java:117,121`,
  `SlideRenderer.java:106`): do not move their rules there.

## Findings raised

Anything surfaced that was not this target's to fix, and anything a step turned
up that belongs to a later step's axis — the latter is picked up by that step's
findings document rather than argued where it was found. Harvested at step 9 to
`plans/design-pass-register/carry-forward.md`, before this file is deleted.

Line numbers are those of the tree before step 2 is built.

- **→ Step 3.** `ArticulationRenderer.java:61` skips an articulation whose layout is `null`.
  `DecorationLayouts.getDecorationLayout` is `@Nullable` ("Null if not computed"), and the stacker
  lays out a staccato and an accent only (`NoteAttachedStacker.stackArticulations`,
  `computePreviewDecorationLayouts`). Name the callers that can produce the `null`.
- **→ Step 3.** `ArticulationRenderer.java:69` sets the color under `frame instanceof
  ElementFrame.InLine`, not through a method of the sealed `ElementFrame`, so a third kind of frame
  compiles and gets no color.
- **→ Step 3.** The form of the two invariants whose owners `findings-2.md` names (C6, C7): the ink
  box of an articulation on `ArticulationInk`, and the Y of a staff position on `LineInvariants`.
  `RestRenderer.calculateRestYSs` (`:58`) is package-private, and its one caller is its own class.
- **→ Step 3.** For C6: `ArticulationInk.Glyphs.boundsSs()` is the box of the `above` glyph, and
  `ArticulationRenderer` seats `glyphs.on(side)` by that glyph's own box, so below the staff the
  two measurements are of different glyphs. The Javadoc of `ArticulationInk.boundsSs` states that
  the two glyphs share the box.
- The 17 other renderers of `ui/renderer` are stateless `getInstance()` singletons: make them
  static-method classes, as pass 19e does for its six. For register rows `19d + 19g` and
  `19h + 19i + 19j`, after the class design of each row settles which types exist.
- **→ Step 3.** `Key.DrawnAccidental.staffPositionSp` (`dom/Key.java:160`) is an `int`, and
  `KeySignatureRenderer.java:94` converts it by `* Staff.HALF_SPACE_SS`, where a note and a rest hold
  a type with `toSs()`.
- **→ Step 3.** `NoteRenderer.renderStem` returns a `Point2D.Double` whose x is the
  left edge of the stem and whose y is the tip, and `NoteRenderer.renderFlags` takes it back.
- **→ Step 3.** The `@Nullable` values of the target: `beamLayout` (`NoteRenderer.renderStem`,
  from `ElementFrame.joiningBeamLayout`), `getFlagGlyph` (`NoteRenderer.renderFlags`), `placedAccidental`
  (`NoteRenderer.renderAccidental`), and `next` in `KeySignatureRenderer.drawRun`.
- **→ Step 3.** `AccentShape.accent()` (`shape/AccentShape.java:39`) hands every caller the one
  shared `Path2D`, which a caller can change.
- **→ Step 3.** The order of parameters differs among the entries: `render(invariants, frame,
  element, g2)`, `renderCautionary(g2, placement, invariants)` (`KeySignatureRenderer.java:63`), and
  the private `(element, g2, invariants, frame)` of `StaffElementRenderer.renderBreathMark` and
  `(g2, note, invariants, frame)` of `NoteRenderer.renderNoteHead`.
- **→ Step 4.** `StaffElementRenderer`, `RestRenderer`, `BarRenderer` and `ArticulationRenderer`
  have no type Javadoc.
- **→ Step 5.** `Key.signatureHeightSs` (`dom/Key.java:288`) has no caller: `ide_find_references`
  answers none.

## Domain promises decided

Every domain promise step 4 wrote that no earlier decision settles, grouped by class, in the
five-line form of `reference/classification.md`. Step 7 asks the user about this
list before the review starts.
