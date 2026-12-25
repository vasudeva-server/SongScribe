# Design Pass — Render context

Run by `/design-pass 19c` — register row `19c`, *Render context*.

**Status:** 🔄 in progress

**Target.** Production:

- `src/main/java/songscribe/ui/renderer/LineInvariants.java`
- `src/main/java/songscribe/ui/renderer/ElementFrame.java`
- `src/main/java/songscribe/ui/renderer/ColorPriority.java`
- `src/main/java/songscribe/ui/renderer/ScoreColors.java`
- `src/main/java/songscribe/ui/renderer/SelectionProvider.java`
- `src/main/java/songscribe/ui/renderer/LineHighlights.java`
- `src/main/java/songscribe/ui/renderer/DotRowRenderer.java`
- `src/main/java/songscribe/layout/ColumnDisplacement.java`
- `src/main/java/songscribe/layout/stacking/DisplacedDecorations.java`

Tests: `src/test/java/songscribe/layout/DisplacedLayoutTest.java`, on `LayoutEngine.displaced`;
`src/test/java/songscribe/ui/renderer/LineHighlightsTest.java`, on `LineHighlights.elementHighlight`, `LineHighlights.getLyricColor`, `LineHighlights.getLyricConnectorColor` and `LineHighlights.Playing.linesReached`.

| Step | Status | Gate | Plan | Notes |
|---|---|---|---|---|
| 1 Map | ✅ | ✅ | — | |
| 2 Class design | ✅ | ✅ | — | `findings-2.md` covers step 2 only. |
| 3 Unrepresentable states and placement | ✅ | ✅ | — | |
| 4 Contracts | ✅ | n/a | — | |
| 5 Tests and test-only surface | ✅ | n/a | — | |
| 6 Coverage and mutation | ✅ | n/a | — | |
| 7 Review | ⏳ | n/a | — | Result: no finding is open. The advisor decided that the layout makes the displaced line of the grace-note preview (`LayoutEngine.displaced`): horizontal rules run again over displaced columns, vertical results are held, and `PreviewShift`, `SpanStretch` and `ElementPass` are deleted. The user decided that the hyphen that enters a line follows the syllable on the line above. Stem and beam lookups are total. The advisor declined three findings as wrong: a merge of `ReachedLines` with `LineRange`, a column index used as an element index, and two definitions of the grace note of a note (undecided until issue #877). Not run yet: `DisplacedLayoutTest`, `LineHighlightsTest`, `LayoutHitTesterTest`, `BeamLayoutTest`, `GlyphRunTest` and the other changed layout tests; e2e `LyricEditorTest` (four methods) and `ChangeReportTest` (one). |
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
each turned out to be. Deleted from that file when claimed. An item that other passes also own stays there
under their tags.

- **Also tagged 19d to 19j.** Paint state has two scopes in `util`, by decision of pass 19a.
  `GraphicsState.save(g2)` (`util/GraphicsState.java:53`) restores the paint, font, stroke and transform. It
  takes no list of properties, and gets none. `ClipScope.narrow(g2, shape)` (`util/ClipScope.java:51`) narrows
  the clip for a block, never replaces it, and restores the clip and the transform. A scope that hands its
  block a `g2.create()` child was refused, because a call on the parent still compiles: add none. Neither
  scope restores rendering hints or the composite. A block that must hand those back paints on a copy of the
  graphics, as `LineOverlayComponent.paintComponent` does.
- **Also tagged 19e.** The preview element is drawn by running the real renderers under `DisplayList.record`
  (`ui/renderer/DisplayList.java:162`), by decision of pass 19b: `StaffElementRenderer` and
  `ArticulationRenderer`, with the renderers and helpers that they call for a note, a rest, a barline or a
  breath mark (`ui/component/score/PreviewElementOverlay.java:101`). Code on that path must not set a clip, so
  it cannot use `ClipScope.narrow`, and it must not use an image, `clearRect`, `copyArea` or attributed text:
  each throws `UnsupportedOperationException` while the pointer moves over the score
  (`ui/renderer/RecordingGraphics2D.java:470-488` for the clip). The replay paints all ink in the preview
  color, whatever color the renderer set. A SMuFL glyph is recorded as glyph ink only when it is drawn as a
  string of that one glyph in the music font, at any size. Any other string or glyph vector is replayed as a
  filled outline, and its bounds are those of the outline.
- `ElementRenderer` was an interface that no code used as a type. Step 2 deletes it.
- **Also tagged 18p, 19e, 19g, 19h, 20, 25q, 25s, 25v.** `hit/HitTarget` is the one name of a thing on a staff
  line, for a click and for the selection. `Selection.Target` stores its `Selectable` part, and
  `Selectable.isLiveOn` stays on the target. Do not add a second hierarchy in `ui/selection`: each kind would
  repeat the components of a `HitTarget` kind, with a conversion at each boundary. The five span kinds
  (`Hairpin`, `Ending`, `Beam`, `Trill`, `Tuplet`) and the four kinds that name a place on an element
  (`Lyric`, `Slide`, `Articulation`, `Attachment`) have no common supertype below `Selectable`, so that a new
  kind does not compile until each consumer decides what to do with it. The rest of the item, about slides,
  the registry and the consumers, is in `carry-forward.md` under the entry that starts with *Pass 18p*.

## Findings raised

Anything surfaced that was not this target's to fix, and anything a step turned
up that belongs to a later step's axis — the latter is picked up by that step's
findings document rather than argued where it was found. Harvested at step 9 to
`plans/design-pass-register/carry-forward.md`, before this file is deleted.

## Domain promises decided

Every domain promise step 4 wrote that no earlier decision settles, grouped by class, in the
five-line form of `reference/classification.md`. Step 7 asks the user about this
list before the review starts.
