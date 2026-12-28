# Design Pass 25t, Step 3 — Unrepresentable States and Placement

Paths with no directory are in `src/main/java/songscribe/ui/component/score/`.

**Guards retired: 8** (checks and `@Nullable`s): in C1, the `@Nullable` of `computeSpacing` and its two
null tests; in C2, the index guard, two `@Nullable`s (three lookups by index become one by line), and
the `contains` guard of `repaintLine`; in C3, the null test of `findMouseLine`.
**Types introduced to carry an invariant: 0.**

## Confirmations

**Decision:** confirmed as written, except the entries that carry their own line.

### C1. A `StaffPanel` holds its lines from its construction

`StaffPanel` is `final`, and its constructor builds the line components of the score view's song.
`rebuildLayout` stays for later songs and line changes. `StaffLinesLayout.computeSpacing` returns
`StaffSpacing` and is no longer `@Nullable`; the tests at `StaffLinesLayout.java:60-62` and `:93-95`
and the empty test at `:52` are deleted. `StaffSpacing.of` keeps its precondition of one line at least.

Evidence: the panel is empty only from `ScoreView.java:203` to the `showDocument` call at `:234`
(`ide_find_references` on `StaffPanel#rebuildLayout`: `MainPanel.java:122` and
`ScoreViewController.java:291`). The document is set at `ScoreView.java:180`, before the panel is
built. A song open for editing has a line at least (`dom/Song.java:52-53`). The constructors of
`LineComponent`, `LinePointer`, `LineSelectionHandler` and `LineRenderer` call nothing on the score view
that is set after line 203. `showDocument` builds the lines a second time, which no user sees.

Ruled out:

- `StaffSpacing` accepts an empty list. Con: `totalHeight` and `midlineYSs` (`StaffSpacing.java:68`,
  `:80-81`) need a test for a state that no song open for editing has.
- Delete the guards and leave the panel empty until `showDocument`. Con: a size query on the score in
  the rest of the constructor throws from `getFirst`.

### C2. A line component is found by its line, not by an index

`StaffPanel` gets `@Nullable LineComponent findLineComponent(Line line)`, which compares `getLine()` by
identity. `ScoreView.requireLineComponent(Line)` throws as today when it answers null, and
`ScoreView.repaintLine` repaints what it answers, with no `contains` test.
`StaffPanel.getLineComponent(int)` with its index guard, `MainPanel.getLineComponent(int)` and
`ScoreView.getLineComponent(int)` are deleted. `ScoreDriver.java:214` and `SoleLineDeletionTest.java:77`
use `requireLineComponent`.

Evidence: `ide_find_references` on the three lookups gives these production callers:
`requireLineComponent` and `repaintLine` (`ScoreView.java:269`, `:464`), each of which starts from a
`Line`, and `PreviewElementManager.java:285` (C3). The null is reachable for `repaintLine`:
`SelectionCoordinator.setSelection` calls it, and the controller revalidates the selection before it
rebuilds the lines (`ScoreViewController.java:264`, `:291`).

Ruled out: a lookup by index that requires a valid index. Con: `repaintLine` is given a line that was
just inserted and has no component yet, so the requirement is broken in normal editing.

### C3. `PreviewElementManager.findMouseLine` walks the line components

It loops over `StaffPanel.getLineComponents()` instead of over `song.lineCount()` with a lookup by
index, so its null test (`PreviewElementManager.java:287`) goes.

Ruled out: loop over the song's lines and call `findLineComponent`. Con: it keeps the null test, to
search for components that the panel can list.

### C4. Invalidating every line moves to `StaffPanel`

`StaffPanel.invalidateLines()` replaces `ScoreViewController.invalidateEveryLine` (`:340-344`, called at
`:294` and `:397`) and the loop of `ScoreView.setActiveScript` (`ScoreView.java:614-616`). The panel
owns the list.

### C5. Invalidating the lines of a set moves to `StaffPanel`

`StaffPanel.invalidateLines(Set<Line> lines)` takes the loop at `ScoreViewController.java:309-322`. The
controller keeps the computation of the set, which is about the mutation batch.

### C6. Invalidating the first line moves to `StaffPanel`

`StaffPanel.invalidateFirstLine()` replaces `ScoreViewController.java:371`. The panel holds a line at
least (C1).

### C7. Marking the playing note moves to `StaffPanel`

`StaffPanel.setPlayingNote(LineHighlights.@Nullable Playing)` takes the loop of
`ScoreView.java:592-599`, and `ScoreView.setPlayingNote` calls it. The panel owns the list.

After C3 to C7, `getLineComponents` is package-private and returns an unmodifiable view: its only callers
are `StaffLinesLayout.java:67`, `:99` and `PreviewElementManager`.

### C8. `MainPanel` owns what a metadata or footnote change invalidates

`MainPanel.titlesDidChange()` revalidates and repaints the title and the subtitle, and
`MainPanel.footnotesDidChange()` the footnotes. `ScoreViewController.invalidateMetadataViews` keeps the
switch over the mutations and calls these and C6. `MainPanel.getFootnotesComponent` is deleted
(`ide_find_references`: its one use is `ScoreViewController.java:359`). The title and subtitle getters
stay for now, because e2e tests read them (step 5).

Ruled out: the controller keeps taking each child through a getter. Con: the controller depends on which
components show a field, and each getter exists only for that.

### C9. `TextPanel` owns what a lyrics change invalidates

`TextPanel.lyricsDidChange(LyricsField)` holds the switch of `ScoreViewController.java:375-384`, and
`MainPanel.lyricsDidChange(LyricsField)` forwards to it. `MainPanel.getTextPanel` is deleted.

Ruled out: as in C8.

### C10. `TextPanel` sets the fonts of its blocks

`TextPanel.applySongFonts(DocumentFonts)` takes `MainPanel.java:138-140`. With C9, the three getters of
`TextPanel` are deleted (`ide_find_references`: `MainPanel.java:138-140` and
`ScoreViewController.java:379-381` are their only uses).

### C11. `MainPanel.songDidChange` applies the song's fonts itself

`songDidChange` calls `applySongFonts` first, and `ScoreView.showDocument` calls only `songDidChange`
(`ScoreView.java:695-696`). `applySongFonts` stays public for a font change
(`ScoreViewController.java:273`). The required order of the two calls is no longer a caller's duty.

Ruled out: two calls in the caller. Con: a new caller of `songDidChange` alone shows the new song in the
old song's fonts.

### C12. The size overrides of `MainPanel` and `TextPanel` are deleted

`getPreferredSize` and `getMaximumSize` go from both (`MainPanel.java:170-196`,
`TextPanel.java:99-117`). `BoxLayout` gives the same values: the height is the sum of the children's
heights, and the width is the widest child, because the children of each panel share one alignment
(`floor` and `ceil` of half a width both grow with the width). Every child's maximum size is its
preferred size. `BoxLayout` places the children from the same cached requests that it then reports, so
the overrides protect no placement.

Ruled out: keep them. Con: each new child must be added to the sums by hand, and the reported size is
computed apart from the placement.

### C13. Centering a text block in the line has one home

**Decision:** the centering rule is in `TextBlockComponent.render`, and each subclass gives only the
width that it centers.

- `abstract double centeredWidthViewPx(double contentWidthViewPx)` replaces
  `abstract float leftViewPx(double contentWidthViewPx)`.
- `render` computes the left edge once: `(float) ((toViewPx(getSong().getLineWidthSs()).value() -
  centeredWidthViewPx(content.widthViewPx())) / 2)`. The two comments, on centering against the zoomed
  line width and on not rounding, go there.
- `FootnotesComponent` returns the content width capped at `MAX_WIDTH_PERCENTAGE` of the line width, and
  `calculateRenderXViewPx` is deleted.
- `LyricsComponent` and `TranslationComponent` return what their `DoubleSupplier` gives. The supplier is
  renamed for the shared width, and `TextPanel` passes `this::calculateUnionWidthViewPx`.
- `TextPanel.blockLeftViewPx` is deleted, and so is the `scoreView` field of `TextPanel` if nothing else
  reads it.
- There is no static helper and no `ScoreView` parameter.

Evidence: `TextPanel.java:80-87` and `FootnotesComponent.java:57-66` state the same centering.

Ruled out: a static helper on `TextBlockComponent` that the callers call. Con: the rule stays in three
places, and `TextPanel`, which is not a text block, calls it.

### C14. What stays

- **`TextBlockComponent.content()` is `@Nullable`**, with its three tests (`TextBlockComponent.java:54`,
  `:61`, `:77`) and the empty-text tests of its subclasses: a song can have no text for a block.
- **The left edge and widths of the lyric blocks stay `double`, `float` and `DoubleSupplier`.** They are
  in the paint path, where `guides/conventions/spatial-units.md` forbids the unit records, and no call
  takes two that could be transposed.
- **The pixel rounding and the one-pixel cut of `StaffLinesLayout.layoutContainer` (`:70-83`) stay
  there.** They depend on the zoom, and the converting caller chooses the rounding. `StaffSpacing` is in
  staff spaces.
- **`StaffPanel.rebuildLayout` does not retarget the overlays.** `ScoreView.retargetOverlays` is
  package-private and about the score view's overlays, which the panel does not own.
- **`LineComponent`'s `@Nullable`s stay**: `playing` (no note plays), `committedLayout` and
  `displacedLayout` (caches, read through total methods), `previewDisplacement`, `hitTest`,
  `editableLyricElement`, `elementIndexOf` and `isLyricOrMissingLyric` (a point can be on nothing), and
  the two tooltip methods (Swing's contract).
- **`LineComponent`'s guards stay**, each reachable by the user: playing (`:369`, `:553`), a gesture
  that began after the press (`:382`), a pending placement (`:347`, `:572`), and the null results of the
  queries above.
