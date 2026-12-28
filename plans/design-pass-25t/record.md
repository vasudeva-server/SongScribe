# Design Pass — `ui/component/score`: text blocks and score panels

Run by `/design-pass 25t` — register row `25t + 25u`, *Text blocks and score panels*.

**Status:** 🔄 in progress

**Target.** Production:

- `src/main/java/songscribe/ui/component/score/LyricsComponent.java`
- `src/main/java/songscribe/ui/component/score/LyricsKind.java`
- `src/main/java/songscribe/ui/component/score/TextBlockComponent.java`
- `src/main/java/songscribe/ui/component/score/TextBlockContent.java`
- `src/main/java/songscribe/ui/component/score/HeadedTextLines.java`
- `src/main/java/songscribe/ui/component/score/TextLines.java`
- `src/main/java/songscribe/ui/component/score/LineComponent.java`
- `src/main/java/songscribe/layout/StaffSpacing.java`
- `src/main/java/songscribe/ui/component/score/TranslationComponent.java`
- `src/main/java/songscribe/ui/component/score/FootnotesComponent.java`
- `src/main/java/songscribe/ui/component/score/TitleComponent.java`
- `src/main/java/songscribe/ui/component/score/ScorePanel.java`
- `src/main/java/songscribe/ui/component/score/MainPanel.java`
- `src/main/java/songscribe/ui/component/score/StaffPanel.java`
- `src/main/java/songscribe/ui/component/score/TextPanel.java`
- `src/main/java/songscribe/ui/component/score/StaffLinesLayout.java`

Tests: no test class is named for a type of the target. A unit test of the target goes in
`src/test/java/songscribe/ui/component/score/`, and a `StaffSpacing` test in
`src/test/java/songscribe/layout/`.

| Step | Status | Gate | Plan | Notes |
|---|---|---|---|---|
| 1 Map | ✅ | ✅ | — | |
| 2 Class design | ✅ | ✅ | — | |
| 3 Unrepresentable states and placement | ✅ | ✅ | — | |
| 4 Contracts | ✅ | n/a | — | |
| 5 Tests and test-only surface | ✅ | n/a | — | |
| 6 Coverage and mutation | ✅ | n/a | — | |
| 7 Review | ✅ | n/a | — | The review is complete. The three lyric blocks are one component, `LyricBlocksComponent`; each text block reads its font from the song; `MainPanel` has the operations on the lines, and `getStaffPanel` is gone. The preview is placed again after a load. Tests: the new title, the bounds of lines at each zoom stop, the preview after a load, and the limits of the spacing. Advisor: one lyric component, because nothing needs three; a line repaints when the lyric mark that enters it changes; the pixel cut of `StaffLinesLayout` is not a duplicate of `StaffSpacing` (declined); no accessor for the midline (declined). |
| 8a Suite gate | ✅ | n/a | — | |
| 8b Visual gate | ✅ | n/a | — | |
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

- `TitleKind` keeps `songText` and `editorSection`, which only `TitleComponent` reads, because each is a
  function of the kind alone. `TitleText` stays a collaborator that `TitleComponent` and `TitlePreview` each hold,
  because the two have no common base.
- `TranslationComponent.render` (`ui/component/score/TranslationComponent.java:92-99`) puts the first
  baseline of the translation at header ascent + header height + gap, and `getPreferredSize` (`:116-120`) reserves header
  height + gap + the lines. With a header font whose ascent is more than the ascent plus leading of the lyric font, the
  descent of the last line passes the reserved height.
- `TextLines` (`ui/component/score/TextLines.java`) is a text with its font, and gives its width and its
  height and draws itself. `LyricsComponent`, `FootnotesComponent` and `TranslationComponent` each build it in one method, so
  that the measured font is the drawn one. Pass 25k added no type between `ScoreComponent` and the text blocks, and left that
  question to this pass. The fixture `text-blocks.musicxml`, which pass 25k added, shows them in `scripts/compare-rendering.sh`.

## Findings raised

Anything surfaced that was not this target's to fix, and anything a step turned
up that belongs to a later step's axis — the latter is picked up by that step's
findings document rather than argued where it was found. Harvested at step 9 to
`plans/design-pass-register/carry-forward.md`, before this file is deleted.

- **→ Step 3.** `StaffLinesLayout.computeSpacing` is `@Nullable` for a panel with no line
  (`ui/component/score/StaffLinesLayout.java:46-53`). A song has at least one line outside a load
  (`dom/Song.java:52`), and `StaffPanel` holds no line from its construction (`StaffPanel.java:43-47`,
  built at `ui/component/ScoreView.java:203`) until `rebuildLayout` (`ScoreView.java:696-697`).
- **→ Step 3.** `StaffPanel.getLineComponent` guards its index and returns null
  (`StaffPanel.java:79-86`). The null passes through `MainPanel.getLineComponent` to
  `ScoreView.getLineComponent` (`ScoreView.java:259-261`), which `ScoreView.java:269`, `:464` and
  `score/PreviewElementManager.java:285` call.
- **→ Step 3.** The left edge and the width of a lyric block cross between `TextPanel` and its
  blocks as a bare `double` and a `DoubleSupplier` (`LyricsComponent.java:34`, `:36`,
  `TranslationComponent.java:40`, `:42`, `TextPanel.java:80-98`).
- **→ Step 3.** Operations on the list of lines are written in the callers of `StaffPanel`: every
  line's layout is invalidated at `ScoreViewController.java:340-344` and `ScoreView.java:614-616`,
  the first line's at `ScoreViewController.java:371`, and the lines of a set at `:311-322`.
  `StaffPanel.getLineComponents` returns its own mutable list (`StaffPanel.java:72-74`).
- **→ Step 3.** `ScoreViewController.invalidateMetadataViews` and `invalidateLyricTextViews`
  (`ScoreViewController.java:346-385`) take each child from `MainPanel` and `TextPanel` through a
  getter, only to revalidate and repaint it.
- **→ Step 3.** `MainPanel.getPreferredSize` (`MainPanel.java:170-191`) and
  `TextPanel.getPreferredSize` (`TextPanel.java:99-112`) state the widest child and the sum of the
  heights, which the `BoxLayout` of each panel also computes.
- **→ Step 3.** `StaffLinesLayout.layoutContainer` rounds each line to pixels and cuts a line that
  reaches into the next (`StaffLinesLayout.java:70-83`), which is part of the promise that the
  bounds of two lines never overlap.
- **→ Step 4.** The Javadoc of `MainPanel` calls it the top-level panel, and `ScoreView` holds it
  (`ScoreView.java:203-205`). `MainPanel.SCORE_MARGIN_TOP_SS` is public, and only `MainPanel.java:90`
  reads it. `StaffLinesLayout`, `LyricsComponent` and the constructors of `StaffPanel` and `TextPanel`
  are public, and only this package names them.
- **→ Step 5.** The spacing of the song's lines (`layout/StaffSpacing.java:50-82`) is a real
  algorithm, and no test class covers it.

- **→ Step 5.** `MainPanel.getTitleComponent` and `getSubtitleComponent` have only e2e callers
  (`ScoreDriver.java:204-205`, `SongSettingsDialogTest.java:1216`) once step 3 has moved the
  invalidation onto `MainPanel`.

## Domain promises decided

Every domain promise step 4 wrote that no earlier decision settles, grouped by class, in the
five-line form of `reference/classification.md`. Step 7 asks the user about this
list before the review starts.
