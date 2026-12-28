# Design Pass 25t, Step 2 — Class Design

Paths with no directory are in `src/main/java/songscribe/ui/component/score/`. Several items create
or dissolve a type, so this document covers step 2 alone.

## Decisions

### D1. The type between `ScoreComponent` and the text blocks

**Decision:** Structure A, as follows. (1) `interface TextBlockContent`, package-private, has `widthViewPx()`, `heightViewPx()` and `draw(Point2D.Float topLeftViewPx, Graphics2D)`. (2) `TextLines.draw` takes the top left corner of the block, not the first baseline as it does today, and adds the ascent of its own font; the three computations of top margin plus ascent in the components are deleted. (3) The type of `heightViewPx()` carries the fractional header gap (`lyricsFont.getSize2D() / 4`), and `TextBlockComponent.getPreferredSize` rounds once, with `new ViewPx(marginTop + height).sizePx()`. (4) `record HeadedTextLines(TextLines header, TextLines body) implements TextBlockContent`, where the header is a `TextLines` of the header string in the bold font, and the body draws at the top plus the header height plus the gap. (5) `abstract class TextBlockComponent extends ScoreComponent` has three abstract members: the content, `@Nullable`; the top margin; and the left edge. `render`, `getPreferredSize` and `getTextWidthViewPx` are final there. (6) The left-edge member receives the content or its width, so that `FootnotesComponent.calculateRenderXViewPx` does not build the content a second time; `LyricsComponent` and `TranslationComponent` return what the `TextPanel` supplier gives.

`LyricsComponent`, `TranslationComponent` and `FootnotesComponent` each state the same rule: a
block with no text has no size and draws nothing; a block with text is as wide as the line width
and as high as its top margin plus its text; and the text starts at the top margin, in
`ScoreColors.ELEMENT_COLOR`. The rule is at `LyricsComponent.java:66-96`,
`FootnotesComponent.java:49-68` and `:85-97`, and `TranslationComponent.java:76-125`. The three
differ in four things: the text of the song, the top margin, where the left edge is, and whether a
header stands above the text.

**Structure A — a base class, and the content as a value.**

- `abstract class TextBlockComponent extends ScoreComponent` owns the rule above: `render` and
  `getPreferredSize` are written once, there. A subclass states only its content (absent when the
  song has no text for it), its top margin, and the left edge of that content.
- `interface TextBlockContent` has the three operations that `TextLines` has today: its width, its
  height, and drawing itself from its top left corner. `TextLines` implements it. The name
  `TextBlock` is taken by `songscribe.layout.TextBlock`.
- `record HeadedTextLines(TextLines header, TextLines body) implements TextBlockContent` is the
  translation: its width is the wider of the two, its height is the height of the header, the gap
  and the height of the body, and it draws the body that far below the header. The gap rule
  (`TranslationComponent.java:137-139`) moves onto it.
- `LyricsComponent` (as C2 leaves it), `TranslationComponent` and `FootnotesComponent` extend the
  base class. `LyricsComponent` and `TranslationComponent` take the left edge from `TextPanel`, as
  today. `FootnotesComponent` keeps `calculateRenderXViewPx`.
- `getTextWidthViewPx`, which `TextPanel.calculateUnionWidthViewPx` reads (`TextPanel.java:92-94`),
  is written once on the base class: the width of the content, or 0 with none.

Pros: the rule has one place. The height that the translation reserves and the place where it
draws its lines come from one value, so they cannot differ, which is the defect of C5. The width
of the translation includes its header by the same value.
Cons: no real downside.

**Structure B — a base class with header hooks.** `TextBlockComponent` owns the rule and holds one
`TextLines`. It has two members that a subclass can override, the height of a header and the
drawing of a header, and only `TranslationComponent` overrides them. No `TextBlockContent` and no
`HeadedTextLines`.

Pros: the rule has one place.
Cons: the height that the header reserves and the place where the lines are drawn below it stay
two overrides that must agree, which is how `TranslationComponent.java:96-100` and `:117-120`
differ today. `TranslationComponent.getTextWidthViewPx` must override the width as well, to
include the header (`TranslationComponent.java:67-69`).

**Structure C — no type, as pass 25k left it.** The three classes share `TextLines` only.

Cons: the rule stays written three times, at the lines above.

The agent leans to A, because it is the only one in which the measured block and the drawn block
are one value for the translation too. It is a decision and not a confirmation because the agent
is not certain that an interface with two implementations is the right form for the content.

## Confirmations

**Decision:** Confirmed as written, except the entries that carry their own line.

### C1. `LinePanel` dissolves into `LineComponent`

**Decision:** As stated below, `LineComponent.getMinimumSize` deleted with the panel. `specs/184-pagination.md` is corrected wherever it names `LinePanel`, not only at line 47: among others the `StaffPanel` bullet (line 43), line 172 and the diagram (`LinePanel×N`, line 187).

`LinePanel` holds one `LineComponent` and nothing else. `StaffPanel` holds `List<LineComponent>`,
`StaffLinesLayout` sets the bounds of the line components, and `LinePanel.java` is deleted.
`StaffPanel.getLinePanels`, `StaffPanel.getLinePanel` and `MainPanel.getLinePanel` return line
components, and are renamed to say so.

Evidence:

- `ide_find_references` on `songscribe.ui.component.score.LinePanel`, in `src/`: `StaffPanel.java:64`
  is the one construction, and no reference adds a child to a line panel or a listener to it.
- `ide_find_references` on `LinePanel#getLineComponent`: 7 call sites, and each one only unwraps
  (`StaffPanel.java:113`, `ScoreViewController.java:313`, `:342`, `:371`, `ScoreView.java:261`,
  `:598`, `:616`).
- `LinePanel.getLine` and `getLineIndex` (`LinePanel.java:51-57`) forward to the component, with one
  caller each: `ScoreViewController.java:312` and `ScoreView.java:597`.
- The bounds stay what they are. The panel gets the width of the staff panel and the height that
  `StaffLinesLayout.java:124-134` computes. The component inside it has the same preferred width
  (`LineComponent.getPreferredSize` gives the line width, as every line panel does, and
  `StaffLinesLayout.java:150-152` takes the widest), and `LineComponent.getMinimumSize` exists so
  that it takes the height of the panel.
- `LinePanel.getPreferredSize` tests `isPreferredSizeSet()` (`LinePanel.java:61-63`).
  `ide_find_references` on `javax.swing.JComponent#setPreferredSize`, production scope, paths
  `src/main/java/songscribe/ui/component/**`: no usage. The branch goes with the class.
- `LineComponent.getMinimumSize` goes too: its Javadoc states that it exists for the panel.

The other structure is to keep `LinePanel`. Its con: a type with no state and no rule of its own,
which every one of its 9 callers passes through to reach the component.

### C2. `UnderLyricsComponent` and `BanglaLyricsComponent` dissolve into a final `LyricsComponent`

The two subclasses differ in two values, and in no behavior: the text of the song
(`UnderLyricsComponent.java:39`, `BanglaLyricsComponent.java:48`) and the top margin (`0`, and
`BANGLA_LYRICS_TOP_MARGIN_SS`). `LyricsComponent` becomes final and takes an
`enum LyricsKind { UNDER, BANGLA }` of this package, which gives the text of a song and the top
margin, as `TitleKind` gives `songText` to `TitleComponent`. `TextPanel` builds
`new LyricsComponent(scoreView, LyricsKind.UNDER, ...)` and the Bangla one, and its two getters
return `LyricsComponent`.

Evidence: `ide_find_references` on `UnderLyricsComponent` and on `BanglaLyricsComponent`, in `src/`:
each is named only in `TextPanel` (the field, the construction, the getter).

Other structures, and the con of each:

- Keep the subclasses. Three abstract methods that vary by a constant, with no behavior behind
  them.
- Pass the text and the margin as two constructor arguments. `TextPanel` could then pair the Bangla
  text with the margin of the other block, and nothing would refuse it.
- Take `songscribe.message.mutation.LyricsField`. It has `TRANSLATED`, which this component cannot
  show, and a margin of the view does not belong in the mutation package.

### C3. `LyricsComponent.getLyricsFont` is deleted

Both implementations return `getFont()` (`UnderLyricsComponent.java:43-45`,
`BanglaLyricsComponent.java:52-54`), so nothing varies. Its one caller, `LyricsComponent.java:63`,
reads `getFont()`, as `TranslationComponent.java:73` and `FootnotesComponent.java:71` do.

### C4. `MainPanel.getLinePanelAt` and `StaffPanel.getLinePanelAt` are deleted

`ide_find_references` on `MainPanel#getLinePanelAt`: one usage, in `specs/184-pagination.md:47`, and
none in code. `ide_find_references` on `StaffPanel#getLinePanelAt`: `MainPanel.java:175`, inside the
method above, and the same line of the spec. That line of the spec is corrected.

### C5. Defect: the last line of the translation can pass the height that the block reserves

`TranslationComponent.render` puts the first baseline of the translation at the top margin, plus
the ascent of the header font, plus the height of the header font, plus the gap
(`TranslationComponent.java:96-100`). `getPreferredSize` reserves the top margin, the height of the
header font, the gap and the lines (`:117-120`). The two agree only when the header font has the
ascent of the lyric font.

Fix: the first baseline of the translation is the top margin, plus the height of the header font,
plus the gap, plus the ascent of the lyric font. Under structure A of D1, `HeadedTextLines` states
this once. Under B or C, `render` states it.

### C6. The spacing of the song's lines becomes `songscribe.layout.StaffSpacing`

`StaffLinesLayout` holds an engraving rule in a private record: the one distance between adjacent
midlines that keeps the content of every adjacent pair `INTER_LINE_GAP_SS` apart and keeps the
painted extents of no pair overlapping (`StaffLinesLayout.java:48`, `:56-80`, `:93-104`). The rule
is a function of the `LayoutResult` list alone.

`public final class StaffSpacing` in `songscribe.layout` takes it: a factory from a list of at
least one `LayoutResult`, and the top of a line, the height of a line and the height of the whole,
in staff spaces. `INTER_LINE_GAP_SS` goes with it. `StaffLinesLayout` keeps what belongs to Swing:
the tree lock, the insets, the conversion to pixels, and `setBounds`.

The other structure is to leave the record nested. Its con: a rule of spacing and its constant stay
in a `LayoutManager2` of `ui`, where `CLAUDE.md` gives spacing to `layout/`, and the rule can be
reached only through a `StaffPanel`, whose constructor takes a `ScoreView`
(`StaffPanel.java:44`).

### C7. What stays

- **`TitleComponent`.** It is the view of one `TitleKind`, and `TitleText` does the measuring and
  the drawing for it and for `TitlePreview`, as *Findings claimed* in the record states.
- **`TranslationComponent` is not folded into `LyricsComponent`.** Its content is built from two
  values of the song and a localized string (`TranslationComponent.java:131-135`), not from one
  text.
- **`FootnotesComponent` is not a `LyricsComponent`.** It centers itself, with a cap
  (`FootnotesComponent.java:74-83`), and has no part in the left edge that `TextPanel` computes.
- **`TextPanel`.** It owns the one left edge that its three blocks share
  (`TextPanel.java:80-97`), which no block can compute alone.
- **`StaffPanel` and `StaffLinesLayout` stay two types.** The panel owns the list of lines and the
  lyric mark that each line hands to the next (`StaffPanel.java:108-121`). The layout manager places
  them.
- **`ScorePanel`.** It is the surround of the page in the scroll pane, and holds only the padding
  and the scrolling rules.
- **The names `MainPanel` and `ScorePanel`.** `specs/184-pagination.md:174` and `:192` give both
  roles to new containers, so a name chosen now names a role that the spec ends.

## Questions for the user

### Q1. The space above the first staff of a song with no title and no subtitle

**Decision:** The case does not exist. A song always has a title: the UI prevents an empty one, and a file
with none opens as "Untitled" (*Settled promises*, "A song always has a title"). The space of 1.5 staff
spaces is therefore constant. Structure: the condition at `MainPanel.java:202-204` is deleted, and the
drawn space and the reported height read the one value. No code, contract or test speaks of a song
with no title.

A song can have an empty title and an empty subtitle. The score puts a space of 1.5 staff spaces
between the subtitle and the first staff. The app states two rules for that space when nothing
stands above it, and they disagree:

- the part that draws the space always takes 1.5 staff spaces (`MainPanel.java:98-103`);
- the height that the page content reports leaves the space out when the title and the subtitle
  are both empty (`MainPanel.java:200-204`).

What the app does now: in a song shorter than a page, the first staff sits 1.5 staff spaces below
the top of the page content, as if a title were there. In a song that fills the page, the content
is 1.5 staff spaces taller than the height it reported, so it does not fit the space that the page
gives it.

- **No space when there is no title and no subtitle.** The user sees the first staff start at the
  top of the page content. A song with no title moves up by 1.5 staff spaces from where it is
  today. Structure: `MainPanel.scoreMarginTopViewPx` gives 0 unless a title or a subtitle has
  height and the staff has height, and both the space and the reported height read it.
- **Always the space.** The user sees every song start its first staff 1.5 staff spaces down,
  titled or not, which is what a short song shows today. Structure: the condition at
  `MainPanel.java:202-204` is deleted.

No earlier decision settles it: `plans/design-pass-register/settled-promises.md` has no entry on
this space, no guide names it, and `git log -S'scoreSize.height > 0' -- src` shows the condition
only in the commit that first built the panel (`58f335617`).
