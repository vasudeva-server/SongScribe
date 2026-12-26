# Design Pass — attachment, lyric and attribution renderers

Run by `/design-pass 19h` — register row `19h + 19i + 19j`, *Attachment, lyric and attribution renderers*.

**Status:** ⏳ not started · 🔄 in progress · ✅ complete

**Target.** Production, all in `src/main/java/songscribe/ui/renderer/`: `AttachmentRenderer.java`,
`PlacedAttachment.java`, `DecorationContentRenderer.java`, `AnnotationRenderer.java`, `MetronomeRenderer.java`,
`SongTempoMarkRenderer.java`, `GlyphAttachmentRenderer.java`, `LyricTextRenderer.java`,
`LyricConnectorRenderer.java`, `AttributionRenderer.java`; and `src/main/java/songscribe/dom/GlyphAttachment.java`.
Tests: `src/test/java/songscribe/layout/LyricWidthsTest.java`
(`LyricWidths.spreadHyphenXSs`, which step 3 placed outside the target).

| Step | Status | Gate | Plan | Notes |
|---|---|---|---|---|
| 1 Map | ✅ | ✅ | — | |
| 2 Class design | ✅ | ✅ | — | |
| 3 Unrepresentable states and placement | ✅ | ✅ | — | |
| 4 Contracts | ✅ | n/a | — | |
| 5 Tests and test-only surface | ✅ | n/a | — | |
| 6 Coverage and mutation | ✅ | n/a | — | |
| 7 Review | 🔄 | n/a | — | Review complete: 11 findings fixed, none open, no workaround. By the user's answer, the playing color now wins over the selection color for every mark that lights up with a note; a beam never lights up, so a selected beam keeps the selection color (tell the user in step 9). On a slide or tie, selection now also wins over the insertion preview and lint colors. The advisor declined four findings: a move of the slide's color rule, a second statement of the graphics unit, a pair type for `HorizontalNudges.Link`, and one extent for `addEnteringHyphens`. |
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

- (19h, 19i, 19j) Paint state has two scopes in `util`, by decision of pass 19a. `GraphicsState.save(g2)`
  (`util/GraphicsState.java:53`) restores the paint, font, stroke and transform. It takes no list of
  properties, and gets none. `ClipScope.narrow(g2, shape)` (`util/ClipScope.java:51`) narrows the clip for a
  block, never replaces it, and restores the clip and the transform. A scope that hands its block a
  `g2.create()` child was refused, because a call on the parent still compiles: add none. Neither scope
  restores rendering hints or the composite. A block that must hand those back paints on a copy of the
  graphics, as `LineOverlayComponent.paintComponent` does.
- (19h; also held by 18p, 25q, 25s and 25v in the carry-forward file) `hit/HitTarget` is the one name of a thing
  on a staff line, for a click and for the selection. `Selection.Target` stores its `Selectable` part and the
  line, and `Selectable.isLiveOn` stays on the target. A selected line is the shape `Selection.WholeLine`, and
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
- (19h) `DecorationContentRenderer.draw` is the one loop that draws every `DecorationContent`; it
  switches on `TextItem` and `GlyphItem`. Do not merge the two into one record of a string and a font: the
  `SMuFLGlyph` would become a private-use `String` inside `layout`, and the music font would be a second
  producer of `DocumentScale.SsFont`. Do not merge `TextBlock` and `MetronomeContent`: only a text block has a
  last baseline (`TextBlock.lastBaselineOffsetSs`), which `AnnotationSquiggle.centerline(TextBlock)` reads.
  `AnnotationRenderer` builds the path of the squiggle on each paint, and only for an annotation with a lint
  finding; add no cache.
- (19h) A renderer draws `LineInvariants.layoutResult()`, which in the
  grace-note preview is the displaced one (`LayoutEngine.displaced`, `ui/component/score/LineRenderer.java:115`).
  So no renderer moves a mark for the preview: add no shift to `ElementFrame` (`ui/renderer/ElementFrame.java:35`,
  sealed: `InLine`, `Preview`), which also answers the stem and the joining beam of the note that is drawn
  (`stemLayoutOf`, `joiningBeamLayout`). The attachment renderers and `LyricTextRenderer` take `InLine` only.
- (19h) `ui/renderer/LineHighlights` owns every highlight: `elementHighlight` returns
  `null` for none, and each caller has its own fallback. `decorationColor` takes the index of the owner element
  (`:364`) or none (`:354`). Every ink color of the score is in `ScoreColors`. By decision, the beam and the slide
  decide their own fact: each collects its facts from `LineHighlights.decorationFacts` and asks
  `LineHighlights.colorFor` for the color (`BeamGroupRenderer.java:93,111`, `SlideRenderer.java:84,90`): do not move
  their rules there.
- (19i) `LyricConnectorLayout` (`layout/LyricConnectorLayout.java:29`) is an extent, a kind
  and an `AnchorSyllable`: `OnThisLine(elementIndex)` or `OnEarlierLine`; `between` (`:51`) keeps its width from
  being negative. Pass 19c added `syllableRunningInto` and `nextSyllableOfWord(LyricPosition)` to
  `dom/LyricChain`, and `LineHighlights` reads both. `Kind` has one value for each rule of drawing: `HYPHEN`,
  `DANGLING_HYPHEN` (a hyphen that waits for a syllable on this line) and `EXTENDER`. Add no kind for a mark that
  leaves the line: `LyricLayoutBuilder.Result.markIntoNextLine` states that. The box of a syllable and the box of
  a "?" stay two lookups of `LayoutResult`, `getLyricBox` and `getLyricPlaceholder`, because each reader asks one
  of the two questions.
- (19h, 19i, 19j) The renderers of these rows are stateless
  singletons with a public `getInstance()`, a form that `guides/conventions/singletons.md` forbids. Pass 19e made
  its renderers classes of static methods with a private constructor, `NoteRenderer` for example. Give each
  renderer that the class design of the row keeps the same form. The renderers get no common interface: no code
  would call through it, and their entries take different subjects. An entry takes its parameters in the order
  invariants, frame, subject, graphics. The rule on color is stated once, in `ui/renderer/package-info.java`, and
  the rule on recording once, on `ElementFrame.Preview`: do not repeat either on a renderer.
- (19h, 19i) `LineInvariants.staffPositionToComponentYSs(StaffPosition)`
  (`ui/renderer/LineInvariants.java:66`) is the one conversion of a staff position to a Y of the component. A
  renderer adds no position to `middleLineYSs` by hand. `ElementFrame.setPartColor` (`ui/renderer/ElementFrame.java:59`)
  sets the color of a part of an element, and does nothing in the preview: write no `instanceof` on the frame.
- (19h, 19i, 19j) The entry of a renderer that draws every mark of its kind on a line is
  `static void render(LineInvariants invariants, Graphics2D g2)`, and `LineRenderer` makes one call for each kind. A
  renderer of layout geometry moves the graphics once with `LineInvariants.translateToLayoutSpace`, inside
  `GraphicsState.save`, and converts no Y. `ui/renderer/package-info.java` states that a graphics is scaled to staff
  spaces: do not repeat it on a member. `ScaledGlyph` gets no guard and no scale type, because each production
  scale is a constant.
- (19h, 19i, 19j; also held by 25r and 25s in the carry-forward file) Measure the ink of text with
  `TextMeasurement.visualBounds` or `requireVisualBounds`, never with `getVisualBounds` of a glyph vector, which
  rounds to 1/64 of a unit. `RecordingGraphics2D.drawGlyphVector` records the rounded outline. That is correct only
  while a preview records no text but Bravura glyphs.

## Findings raised

Anything surfaced that was not this target's to fix, and anything a step turned
up that belongs to a later step's axis — the latter is picked up by that step's
findings document rather than argued where it was found. Harvested at step 9 to
`plans/design-pass-register/carry-forward.md`, before this file is deleted.

- **→ Step 3.** `LyricConnectorRenderer.drawHyphens` (`ui/renderer/LyricConnectorRenderer.java:113-132`)
  computes how many hyphens a gap holds and where each stands, from `LyricWidths.hyphenCellWidthSs`.
  `guides/subsystems/line-layout.md` says that a renderer draws only geometry that layout measured. Place the
  operation.
- **→ Step 3.** `LyricConnectorRenderer.hyphenChainPreviewEndXSs` returns a `@Nullable Double`
  (`:101-111`), and the `DANGLING_HYPHEN` case tests it with `script == editedScript` and
  `previewEndXSs > startXSs` (`:83`). The private record `HyphenSpan` (`:45`) carries a baseline that is the
  same for every connector of the line.
- **→ Step 3.** `LyricConnectorRenderer.EXTENDER_STROKE_WIDTH_SS` (`:38`) is an engraving constant that is
  defined in a renderer.
- **→ Step 3.** `LyricTextRenderer.render` (`ui/renderer/LyricTextRenderer.java:56-74`) fills three locals,
  a box, a font and a color, from two nullable lookups, `getLyricBox` and `getLyricPlaceholder`, and returns
  when both are null. The guard on `editedLyric` is at `:50-54`.
- **→ Step 3.** `SongTempoMarkRenderer.render` (`ui/renderer/SongTempoMarkRenderer.java:40-42`) and
  `AttributionRenderer.render` (`ui/renderer/AttributionRenderer.java:41-43`) each return on a `null` typeset
  of `DecorationLayouts.songTempoMark()` and `attribution()`.
- **→ Step 3.** `GlyphAttachment.glyph()` owns the glyph of a fermata and of a dynamic, and
  `GlyphAttachment` derives the reserved height from it. The reserved width of a fermata is read from that
  glyph in `NoteAttachedStacker.stackFermata`: decide whether the box width is also a member of
  `GlyphAttachment`.
- **→ Step 3.** `SlideRenderer` (`ui/renderer/SlideRenderer.java`) holds only constants besides its `INSTANCE`, and
  is reached through a public `getInstance()` from `LineRenderer.renderSlides`,
  `LineRenderer.renderPendingConnectGlissando` and `ui/component/score/GraceGlissandoPreviewOverlay.java:63`.
  `guides/conventions/singletons.md` forbids that form in a new class. It is not in the target.

## Domain promises decided

Every domain promise step 4 wrote that no earlier decision settles, grouped by class, in the
five-line form of `reference/classification.md`. Step 7 asks the user about this
list before the review starts.
