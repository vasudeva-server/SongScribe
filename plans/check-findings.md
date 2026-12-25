# Check findings

- **Status**: Fixed
- **Scope**: `/check` with no arguments. The commits of the branch `design-pass-19a`,
  `1027bb1bb..b10eef999` (`git diff develop...HEAD`).
- **Diagnosis agent**: accfbf95094f67a8c
- **Confirming agent**: a4a8764f00f747656

Short paths: `score/` is `src/main/java/songscribe/ui/component/score/`, `renderer/` is
`src/main/java/songscribe/ui/renderer/`, and `rendering/` is
`src/test/java/songscribe/rendering/`.

Each fix follows `.claude/rules/ide.md`, `.claude/rules/java.md` and `.claude/rules/contracts.md`.
Make the fixes in the order of the sections. Compile only in the final check.

## ✅ Fix 1: Measure the text under the score with `TextMeasurement`

**Agent:** opus, medium

This fix joins findings 1 and 2. Read `guides/conventions/spatial-units.md`,
`guides/subsystems/score-view.md`, `guides/conventions/testing-common.md` and
`guides/conventions/testing-unit.md`.

The lyrics and the translation under the score are off center. `TextPanel.paintComponent` measures
them with the `FontRenderContext` of its own graphics, on which nothing turns on fractional letter
widths, and each section draws with them on. `ScoreComponent.textBlockWidthViewPx` is a second text
measurement beside `TextMeasurement`.

- In `src/main/java/songscribe/font/TextMeasurement.java`, add
  `public static double widestLineAdvance(Font font, String text)`: the greatest `textAdvance` of the
  `\n`-separated lines of `text` that are not empty. Its contract:
  - The advance, not the ink: to center an ink width against a pen origin displaces the text by the
    left side bearing of its first glyph.
  - `@param text` lines separated by `\n`, any of which may be empty.
  - `@return` 0 when no line holds a character.
- Delete `ScoreComponent.textBlockWidthViewPx`. Its five callers call the new query:
  `ScoreComponent.resolveContentXViewPx`, `FootnotesComponent.render`,
  `LyricsComponent.getTextWidthViewPx` and `TranslationComponent.getTextWidthViewPx` (twice).
- Remove the `FontRenderContext` parameter, and its `@param context` sentence, from
  `resolveContentXViewPx`, from both `getTextWidthViewPx` methods and from
  `TextPanel.calculateUnionWidthViewPx`.
- Do not turn the rendering hints on for the panel's own graphics. That keeps the second measurement.
- Keep the sentence in the class Javadoc of `TextMeasurement` about a measurement taken off a live
  `Graphics2D`. `EndingRenderer` and `TupletRenderer` still take one.
- In `TextMeasurementTest`, add one parameterized test of the new contract. The rows: the widest line
  is not the first; an empty line stands between two others; the text is empty; the text holds only
  line breaks. Compare a result with `textAdvance` of the widest line, not with a number. Correct the
  class Javadoc of the test, which says that nothing in it needs a font or the graphics environment.

**Result:** The panel that holds the lyrics and the translation under the score measured their widest
line with letter widths rounded to whole pixels, but the text was drawn with exact letter widths. The
measured width was therefore not the drawn width, and the block stood to one side of the center. The
panel now measures with the same exact widths that the text is drawn with, so the block is centered
on the line. The lyrics, the translation and the footnotes all take their width from one shared
measurement, and the separate one that the score components had is gone. A new test checks that this
measurement finds the widest line wherever it stands, ignores empty lines, and answers 0 when there
is no text. It is not compiled or run yet; the IDE inspections show no errors in the changed files.

## ✅ Fix 3: Let `TextPanel` answer the left edge of its block

**Agent:** opus, medium

This fix uses the measurement without a graphics object that fix 1 makes. Read
`guides/subsystems/score-view.md` and `guides/conventions/spatial-units.md`.

`TextPanel.paintComponent` writes one left edge into a nullable field on each of its three sections,
and each section reads it when it paints. The value is correct only because of the paint order.

- Give `TextPanel` one private method that answers the left edge of the block in view pixels: half of
  the zoomed line width less the greatest width of the three sections. Keep the comment that says why
  this value is not rounded.
- Pass that method to `UnderLyricsComponent`, `BanglaLyricsComponent` and `TranslationComponent`
  through their constructors, as a query, and through the constructor of `LyricsComponent`. Each
  section calls it in `render`. `TextPanel` is the only place that constructs the sections.
- Delete `contentXViewPx`, `setContentX`, `getContentX` and `resolveContentXViewPx` from
  `ScoreComponent`, and the override of `paintComponent` from `TextPanel`.
- `FootnotesComponent` keeps its own calculation, because it limits the width before it centers.
- In `plans/design-pass-19a/record.md`, under *Findings raised*, delete the item about
  `ScoreComponent.contentXViewPx`.

**Result:** The lyrics, the Bangla lyrics and the translation under the score share one left edge.
Before, the panel that holds them calculated that edge when it painted, and stored a copy in each
section. A section that painted before the panel did would have used an old edge or none. Now each
section asks the panel for the edge at the moment it draws, so the edge always fits the present text,
fonts and zoom, and the paint order does not matter. The text is drawn where it was before this fix.
The other components of the score no longer carry a stored edge that they never used. In `record.md`,
the item about rendering hints named a line number that this fix moved, so it now names the method
`ScoreComponent.initGraphics`. Nothing is compiled or run yet; the IDE inspections show no errors in
the changed files.

## ✅ Fix 7: Delete the Javadoc of `FootnotesComponent.calculateRenderXViewPx`

**Agent:** sonnet, low

The Javadoc describes the steps of a private method. Delete it. Keep the comments in the body.

**Result:** The private method that finds the left edge of the footnotes had a description of its own
steps. That description is gone, and the comments inside the method stay. The app behaves as before.

## ✅ Fix 9: State only what a caller needs in the Javadoc of `ScoreComponent.drawTextLines`

**Agent:** sonnet, medium

Replace the Javadoc with these facts, and nothing about how the lines are stepped:

- The block fills exactly `textLinesHeightViewPx` for the same text and font.
- `@param firstBaseline` the start of the first line's baseline.
- `@param g2` the paint-time graphics, with the font to draw in already set.

**Result:** The description of the shared method that draws a block of text lines explained how it
placed each line. It now says only that the block fills exactly the height that its companion method
reports for the same text and font, that the given point is the start of the first baseline, and that
the font must already be set. The app behaves as before.

## ✅ Fix 10: Delete the `@effects` clause of `TextPanel.songDidChange`

**Agent:** sonnet, low

`@effects` belongs only in a full contract, and this method has none. Keep the sentence "Call after
the score view installs a new song."

**Result:** The method's doc comment also carried a formal promise about what each section under the
score does after a new song is loaded, a kind of clause reserved for fully specified methods. It now
says only when to call the method. The app behaves the same.

## ✅ Fix 4: Give the text widths and positions a unit in their names

**Agent:** sonnet, medium

Read `guides/conventions/spatial-units.md`. Each value below is in view pixels, and its name does not
say so. Rename each one with the IDE rename, so that it ends in `ViewPx`. Fixes 1 and 3 delete some
names of this kind, so rename what is there now.

- `FootnotesComponent`: in `render`, `textWidth`, `x` and `y`. In `calculateRenderXViewPx`, the
  parameter `textWidth`, and `maxWidth`. There, `actualWidth` becomes `cappedWidthViewPx`. In
  `getPreferredSize`, `height`.
- `ScoreComponent.drawTextLines`: `lineHeight` and `y`.
- `TextPanel`: the locals that hold a width or an x in the method that answers the left edge and in
  any method that it calls. In `getPreferredSize`, `width` and `height`.
- `LyricsComponent`: in `render`, `x` and `y`. In `getPreferredSize`, `height`.
- `TranslationComponent`: in `render`, `x` and `y`. In `getPreferredSize`, `height`. The method
  `headerGap`.

In `plans/design-pass-19a/record.md`, under *Findings raised*, the first item names `textWidth`,
`maxWidth` and `unionWidth` as examples. Remove the examples, and say that the item covers the rest of
the package, such as the margin accessors of `ScoreComponent`.

**Result:** The named widths, heights and positions of the text under the score are measured in
pixels of the zoomed view, but their names did not say so, so a reader could mistake them for the
score's own unit, the staff space. Each listed name, the header gap method included, now ends in
`ViewPx`. The item in `record.md` no longer gives examples and says that the rest of the package
still lacks the suffix. The app behaves as before. Nothing is compiled or run yet; the IDE
inspections show no errors in the changed files.

## ✅ Fix 6: Draw the repeat dots with the shared glyph method

**Agent:** sonnet, low

`BarRenderer.drawRepeatDots` repeats the body of `RenderingUtils.drawBravuraGlyph`. Delete it. In
`BarRenderer.drawStrokes`, its one caller, call `drawBravuraGlyph` with `SMuFLGlyph.REPEAT_DOTS`, at
the x of the stroke and the y of the bottom staff line.

**Result:** The barline renderer had its own method to draw the repeat dots, a copy of the shared
method that draws a music-font glyph. The copy is deleted, and the barline renderer now calls the
shared method with the same position. The dots are drawn where they were before.

## ✅ Fix 12: Pass a point to the methods that draw glyphs and barlines

**Agent:** sonnet, medium

This fix comes after fix 6, which adds a call of `drawBravuraGlyph`. Read
`guides/conventions/spatial-units.md`.

These methods take an x and a y as adjacent `double` parameters, so a call can exchange them and still
compile. Replace the two with one `Point2D` whose name ends in `Ss`:

- `RenderingUtils.drawBravuraGlyph`. Find its call sites with `ide_find_references`.
- `BarRenderer.drawSingleBarLine`, called in `KeySignatureRenderer.renderCautionary`. The y is the
  middle line of the staff.
- `BarRenderer.drawStrokes`.

Delete `BarRenderer.drawBar`, which has five parameters and only fills a rectangle. Write that fill in
`drawStrokes`, its one caller. No drawn position changes.

**Result:** The methods that draw a music-font glyph, a single barline and the strokes of a barline
took the horizontal and the vertical position as two plain numbers, so a call that exchanged them
still compiled and drew in the wrong place. Each now takes one point, in staff spaces, and every call
passes it. The small method that only filled the rectangle of a thin or thick stroke is gone, and the
barline method does that fill itself. Everything is drawn where it was before. Nothing is compiled or
run yet; the IDE inspections show no errors in the changed files.

## ✅ Fix 11: Pass a line to `GraphicUtils.drawRoundedLine`

**Agent:** sonnet, medium

The method takes five adjacent `double` parameters, so a call can exchange them and still compile.
Change its signature to `drawRoundedLine(Graphics2D g2, Line2D line, double thicknessSs)`, and keep its
Javadoc. Correct the four call sites: `LineRenderer.drawStaffLines`,
`InsertionMarkerOverlay.renderOverlay`, `SlideRenderer.drawGlissando` and
`RenderingUtils.drawLedgerLine`.

No drawn position changes. The rendering comparison does not paint `InsertionMarkerOverlay`, so compare
that call with the old one by reading: the line is vertical, from the top y to the bottom y at one x.

**Result:** The method that draws a line with round ends took the two end points as four loose numbers,
next to the thickness. A call could exchange them and still compile. It now takes one line object and the
thickness, and the four places that call it (staff lines, ledger lines, the glissando and the insertion
marker) build that line from the same values in the same order. Nothing on the screen or on paper moves.
The insertion marker call, which the rendering comparison does not paint, was checked by reading: it is
still vertical, from the top y to the bottom y at one x.

## ✅ Fix 13: Pass the ends of a beam as one record

**Agent:** sonnet, medium

`BeamDrawing.drawBeam` in `renderer/BeamGroupRenderer.java` takes the first and the last note as two
adjacent `NoteElement` parameters, so a call can exchange them and still compile. Add a private record
that holds the first and the last note of a drawn beam, and pass it instead. There are three calls: one
in `drawRun` and two in `drawStub`.

**Result:** The private method that draws one beam took the notes at its two ends as two separate
values of the same kind, so a call that exchanged them still compiled. It now takes one small record
that holds the first and the last note, and all three calls build it. Beams are drawn as before.
Nothing is compiled or run yet; the IDE inspections show no warnings or errors in the file.

## ✅ Fix 14: Reduce four drawing methods to four parameters or fewer

**Agent:** sonnet, medium

- `EndingRenderer.drawEnding`, `TrillRenderer.renderTrill` and `TupletRenderer.renderTuplet` each take
  five parameters. Give each class a private record that holds what one drawing needs, with the
  drawing method on the record. `BeamDrawing` in `renderer/BeamGroupRenderer.java` is the pattern.
  Move the facts of the present `@param` clauses to the record where a component's name does not state
  them.
- Delete `RenderingUtils.applyDecorationColor`, which takes five parameters and only sets the color
  that `RenderingUtils.decorationColor` returns. In its three callers, the `render` methods of
  `DynamicMarkingRenderer`, `FermataRenderer` and `ArticulationRenderer`, call
  `g2.setColor(RenderingUtils.decorationColor(...))`.

No drawn position or color changes.

**Result:** Four drawing methods took five parameters each, one more than the project's limit, so a
call could not be checked by reading it. The ending, trill and tuplet renderers now each hand what one
drawing needs to a small private record, which does the drawing. The fourth method only set a color
that another method already returns. It is deleted, and the dynamic, fermata and articulation
renderers set that color themselves. The drawing code itself is the same, so no drawn position or
color changes. Nothing was compiled or run; the IDE's inspections report no error in the changed files.

## ✅ Fix 5: State on `SongRenderer` when it runs

**Agent:** sonnet, medium

`SongRenderer` is a tool in the form of a JUnit test. Only `build.gradle.kts` says that the unit suite
must not run it, so the mutation-testing run selects it, and it throws.

- Annotate `rendering/SongRenderer.java` with `@EnabledIfEnvironmentVariable`, with `named` set to
  `TARGET_VARIABLE` and `matches` set to `.+`.
- In `build.gradle.kts`, delete the conditional `exclude("**/rendering/SongRenderer*")` in the `test`
  task, and its comment. Add no exclusion to the `pitest` block.
- Keep the check in `environment`, which `RENDER_SONGS_FROM` still needs.
- Correct the class Javadoc: a run without the variable skips the class.
- Keep `SongRenderer` a JUnit class. The script also runs it in the tree of an older commit, and that
  form gives it the test environment there.

**Result:** The song renderer is a tool written as a test, and only the build script kept the unit
suite from running it, so the mutation-testing run picked it up and it threw an error. The class now
says itself that it runs only when the variable that names the image folder is set and not empty, and
is skipped otherwise. The exclusion in the build script is gone. The comparison script sets the
variable, so it renders as before. One addition to what the section states: the constant that names
the variable is no longer private, because the annotation on the class cannot read a private one.
Nothing is compiled or run yet; the IDE inspections show no errors in the changed Java file.

## ✅ Fix 17: Give each song its own image name

**Agent:** sonnet, medium

In `SongRenderer.songs`, a name is the path of the song with each run of characters other than A–Z,
a–z and 0–9 replaced by a hyphen. Two songs can get one name, and all names in Bangla script do. One
song then replaces the images of the other.

Add the position of the song in the sorted list of its folder to the name, after the number of the
folder. Keep the readable part. The names must depend only on the folders, because the images of the
two commits are matched by name.

**Result:** The name of an image came only from the path of the song, with other characters replaced
by hyphens. Two songs could get the same name, and then one replaced the images of the other, so a
difference in the lost song was never seen. Each name now holds the number of the folder, the
position of the song in the sorted list of that folder, and then the readable part of the path. Each
song has its own images, and both commits give a song the same name. Nothing is compiled or run yet.

## ✅ Fix 8: Name the strip method for its result

**Agent:** sonnet, low

In `rendering/SongRenderer.java`, rename `paintStrips` to `recordStrayStrips`, and delete its Javadoc.

**Result:** The method that paints the page one strip at a time was named for the painting, although
what it gives is a record of each strip that drew outside its own area. Its name now says that, and the
comment above it is gone. The renderer behaves as before. Nothing is compiled or run yet; the IDE
inspections show no errors in the file.

## ✅ Fix 15: Pass the base and the current side as one record

**Agent:** sonnet, medium

In `rendering/RenderingComparison.java`, `difference` and `pixelDifference` each take the base and the
current item as two adjacent parameters of one type, so a call can exchange them and still compile. Add
one private generic record with the components `base` and `current`. Pass it to both methods, with paths
in the first and images in the second.

**Result:** The two comparison methods each took the base item and the current item as two separate
parameters of the same type. They now each take one record, `Sides`, which names the two. A method can
no longer receive them in the wrong order by a mistake inside its own parameter list. The record is
still built from two values of one type, so the order matters in that one expression. The comparison
gives the same output as before.

## ✅ Fix 16: Give a failed comparison the exit status 2

**Agent:** opus, medium

`scripts/compare-rendering.sh` promises status 1 for a difference and 2 when the comparison did not run.
Java also exits with 1 after an uncaught exception, and a failed `git worktree add` or `cp` ends the
script with the status of that command.

- In `RenderingComparison`, set `DIFFERENCE_FOUND_STATUS` to a value that the Java launcher does not
  use for a failure, so not 1. State that reason in its Javadoc.
- In the script, capture the status of the Java command. 0 stays 0, the status for a difference becomes
  1, and any other status becomes 2.
- Make each other command that fails end the script with 2, through one `ERR` trap set beside `die`. The
  `EXIT` trap that removes the base tree must still run and must not change the status.
- In the header, state that the status is also 1 when a strip of the current code paints outside its
  clip, although no image differs.

**Result:** Before, the script that compares the rendered images could end with status 1, "something
differs", when the comparison program had crashed. When it could not make the copy of the base code, it
ended with whatever status the failed command gave. Now the comparison program ends with 3 when it finds a
difference, and the script turns that into 1. Every other failure of the program, or of a command in the
script, ends the script with 2. A caller can thus trust that 1 means a real difference.

The script removes its temporary copy of the base code when it ends. A failure of that removal would have
replaced the status, so the script now ignores the failure. The header lists the three statuses, and says
that a strip that paints outside its clip also gives 1.

The statuses were checked on a copy of the script with stand-ins for git, Java and the render step: no
difference, a difference, a crash, a failed copy of the base code and a failed render each gave the
promised status. The real comparison was not run; the final check runs it.

## ✅ Fix 18: Name the songs that did not open

**Agent:** sonnet, medium

`RenderingComparison.main` prints only how many songs did not open on each side. A song that opens on
neither side is not compared, and the reader cannot see which one it is. Print the name of each such
song with its side, from `REFUSED_SONGS_FILE` of both folders, before the summary. Keep the counts. The
exit status does not change.

**Result:** Before, the comparison of rendered images said only how many songs did not open with the old
code and with the new code. Now it also lists each of them by name, one line for each side, marked
"in the base" or "now", above the two summary lines. A song that fails on both sides appears twice, so you
can see which songs were never compared. The counts and the exit status are as before. The description at
the top of `scripts/compare-rendering.sh` says that these songs are reported.

## ✅ Fix 19: Print the last pixel of a reported area

**Agent:** sonnet, low

Two messages print the first column or row after an area as its end.

- In `RenderingComparison.pixelDifference`, print the last column and the last row that differ.
- In `SongRenderer.recordStrayStrips`, which fix 8 renames, print the last column of the strip, and
  never one beyond the last column of the page.

**Result:** The two messages of the rendering comparison gave the column or row just after an area as
its end. Both now give the last one inside the area. For a strip at the right edge of a page, the
message stops at the last column of the page. Only the printed numbers change: the comparison finds the
same differences as before.

## ✅ Fix 21: Move the top margin from `ScoreComponent` to the components that have one

**Agent:** sonnet, medium

Read `guides/subsystems/score-view.md` and `guides/conventions/spatial-units.md`.

`ScoreComponent` stores four margins. Nothing sets one, and nothing reads the right, the bottom or the
left one. Only the text components read the top margin, each for its own drawing and height, and each
that has one overrides `getMarginTop`. For `TitleComponent` and `LineComponent` the margins do nothing.

- From `ScoreComponent`, delete the fields `marginTop`, `marginRight`, `marginBottom` and `marginLeft`,
  both `setMargin` methods, and the getter and the setter of each margin, `getMarginTop` included.
- In `LyricsComponent`, declare `protected abstract int marginTopViewPx()`, and read it in `render` and
  `getPreferredSize`. `BanglaLyricsComponent` implements it with the body of its present
  `getMarginTop`. `UnderLyricsComponent` answers 0.
- In `FootnotesComponent` and in `TranslationComponent`, make the present `getMarginTop` a private
  method `marginTopViewPx`, with the same body. Correct its two readers in each class.
- Keep the calculation in a method in each class, never in a field, because the zoom can change. The
  Javadoc "Recomputed per layout so it tracks the current zoom." stays.
- Make `FootnotesComponent.FOOTNOTES_MIN_MARGIN_TOP_SS` private. No other class reads it.
- In `plans/design-pass-19a/record.md`, under *Findings raised*, the first item gives the margin
  accessors of `ScoreComponent` as its example. Give `width` and `height` in
  `MainPanel.getPreferredSize` instead. The rest of the item stays.

No drawn position and no component size changes.

**Result:** Every part of the score window carried four margins that could be set, but nothing set
them, and only the top one was ever read. Now only the blocks of text under the score have a top
margin: the two kinds of lyrics, the footnotes and the translation. Each works out its own, at the
current zoom, and the main lyrics have none. The unused margins are gone, and the example in the design
pass record now names something that still exists. Nothing on screen moves or changes size.

## ✅ Fix 22: Delete the unused width in `FermataRenderer`

**Agent:** sonnet, low

Nothing reads the private constant `FermataRenderer.FERMATA_WIDTH_SS`. Delete it. Keep the constant of
the same name in `NoteAttachedStacker`, which places the fermata with it.

**Result:** `FermataRenderer` held a private width of the fermata glyph that nothing read. It is deleted.
The constant of the same name in `NoteAttachedStacker` stays, so the fermata is drawn where it was.

## ✅ Fix 23: Give the positions in the renderers a unit in their names

**Agent:** sonnet, medium

Read `guides/conventions/spatial-units.md`. Each value below is in staff spaces, and its name does not
say so. Rename each one with the IDE rename, so that it ends in `Ss`. All are in `renderer/`.

- `FermataRenderer.render` and `DynamicMarkingRenderer.render`: `x` and `y`.
- `ArticulationRenderer`: `x` and `y` in `drawArticulationGlyph` and in `drawOutline`.
- `TrillRenderer.TrillDrawing.draw`: `y`.
- `BarRenderer.render`: `noteX`, which becomes `barXSs`.
- `RestRenderer`: `restX` and `restY`.
- `KeySignatureRenderer`: `y` in the method that draws a run of accidentals.
- `StaffElementRenderer`:
  - in `renderNote`, `noteX` and `noteY`;
  - in `renderBreathMark`, `breathY`, and `noteX`, which becomes `breathXSs`;
  - in `renderNoteHead`, `stemTip`;
  - in `renderStem`, `stemTipY`, `anchorY`, `drawTop`, `drawBottom` and `arcDiameter`. `drawTop` and
    `drawBottom` become `drawTopYSs` and `drawBottomYSs`;
  - in `renderFlags`, the parameter `stemTip`, and `flagX` and `flagY`.

Correct each comment and Javadoc that names a renamed value. Do not rename the parameters in
`RecordingGraphics2D`, which are those of Java's `Graphics2D`. No drawn position changes.

**Result:** The names of the positions in the listed renderer methods did not say that the values are
in staff spaces. Each listed value now has a name that ends in `Ss`, and the `@param` and the comment
that name the stem tip follow. The values and the drawn positions are the same. Nothing was compiled.

## ✅ Final check

**Agent:** opus, medium

- Run `ide_optimize_imports` on each Java file that a fix changed, then `./scripts/compile.sh --test`.
- Run `./scripts/test.sh TextMeasurementTest`. No other unit test class covers a fix.
- Run `./scripts/test.sh SongRenderer`. The class must be skipped, and not fail.
- Run `./scripts/compare-rendering.sh b10eef999`, the commit before the fixes.
  - An image may differ only in the text under the score, which fix 1 moves to its center. The fixture
    `every-header-part.musicxml` holds a translation.
  - Any other difference, or a strip that paints outside its clip, is a defect. Correct it.
  - The exit status must be 1 when an image differs, and 0 when none does.
  - Report the paths of the base and the current image of a song that moved.
- Run `./scripts/mutation-test.sh 'songscribe.smufl.*,songscribe.prefs.*'`. More than one package makes
  it select every test class, as a run without a target does. `SongRenderer` must not be among the
  failures. Other tests can fail to start in that run: report them, and do not exclude them.
- No e2e method is necessary. Only fix 1 changes what the app does, and no e2e step reads the position
  of the text under the score.

**Result:** Nothing failed, and no code was corrected.

- The import cleanup changed no file, and both trees compile.
- `TextMeasurementTest`: 14 passed. `SongRenderer`: skipped, not failed.
- The comparison with `b10eef999` covered 392 images. Every song opened, and no strip paints outside
  its clip. Three images differ, all of `every-header-part` at 173% zoom, and only in the area of the
  translation, which moves about 1 pixel to the right. At 100% zoom the same song is identical, pixel
  for pixel. The images are
  `build/compare-rendering/base/0-9-every-header-part-173.png` and
  `build/compare-rendering/current/0-9-every-header-part-173.png`.
- The comparison returned 1 for that run. It returned 0 when nothing differed: a temporary clone
  of `b10eef999`, with only the comparison files of this tree, compared with `b10eef999`.
- The mutation run on the two packages completed, with 2209 tests examined. No test failed to start,
  `SongRenderer` included.
