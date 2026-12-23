# Design pass 18g, step 2: class design of *Typeset content*

Paths are relative to `src/main/java/songscribe/` unless they start with `src/`. "References" means
`ide_find_references` on the named symbol, over the whole project.

## Decisions

### 1. Who holds the size of a glyph item

**Decision:** A. `GlyphItem` gains the share of the music font it is drawn at, and the one draw loop sets
`RenderingUtils.musicFontAt(glyphItem.scale())`. `MetronomeRenderer.TEMPO_NOTE_FONT` goes and `NOTE_SCALE`
becomes private. Under B the music font would be a second producer of a staff-space font, which breaks
item 8. The `@param` of `musicFontAt` (`ui/renderer/RenderingUtils.java:73-75`), which limits it to the
shares of `NotePartScales`, is corrected with it.

`GlyphItem(glyph, xSs, baselineOffsetSs)` (`layout/GlyphItem.java:29`) holds no size.
`MetronomeContent` measures every note and dot at `NOTE_SCALE` (`layout/MetronomeContent.java:69`,
used at `:86`, `:208`, `:226`, `:228`, `:233`, `:238`), and `ui/renderer/MetronomeRenderer.java:39`
reads the same constant to build `TEMPO_NOTE_FONT`, which `:60` sets for every `GlyphItem`. The size
that layout measured reaches the renderer through no item: a `GlyphItem` is drawn at the measured size
only by a renderer that knows which content it came from. `TextItem` holds its font
(`layout/TextItem.java:31`). The current structure is ruled out by that: a second glyph size in any
content cannot be stated, and `DecorationContentRenderer` cannot draw a `GlyphItem` at all
(`ui/renderer/DecorationContentRenderer.java:98` takes the string and leaves the font to the caller).

Two structures carry the size on the item.

**A. `GlyphItem` gains the share of the music font it is drawn at.**

```
TypesetItem (sealed)            xSs, baselineOffsetSs, translateYSs
 ├─ TextItem   text, scaledFont
 └─ GlyphItem  glyph, scale     ← new component
```

`MetronomeContent.Builder.appendNote` passes `NOTE_SCALE` to both `GlyphItem`s (`:209`, `:218`).
`NOTE_SCALE` becomes private. `MetronomeRenderer.TEMPO_NOTE_FONT` is deleted (references: `:60`
only), and the glyph arm sets `RenderingUtils.musicFontAt(glyphItem.scale())`
(`ui/renderer/RenderingUtils.java:76`), which keeps one font for each distinct share and is what
`StaffElementRenderer.java:132`, `:271` and `:314` already use for note parts. The form of the
component is step 3's.

- Pro: the glyph stays a `SMuFLGlyph` up to the `drawString` call.
- Pro: the renderer resolves the font the way every other scaled glyph in the score is resolved.
- Con: the item states a share, not a font, so one renderer line (`musicFontAt(scale)`) still stands
  between the measured size and the drawn size. A renderer that sets another font for a `GlyphItem`
  compiles.

**B. `GlyphItem` and `TextItem` dissolve into one record.**

```
TypesetItem (record)   text, scaledFont, xSs, baselineOffsetSs, translateYSs
```

A glyph is `glyph.asString()` in a music font that `MetronomeContent` holds as a constant, derived
from `BravuraFont.font()` at `BravuraFont.SIZE_SS * NOTE_SCALE` (`smufl/BravuraFont.java`; `layout`
already imports `smufl`). The sealed interface, `GlyphItem`, `TextItem`, the item switch of
`MetronomeRenderer.java:58-66`, `TEMPO_NOTE_FONT` and the public `NOTE_SCALE` go.

- Pro: an item holds everything that draws it, so no renderer can draw it at another size.
- Pro: the renderer has no switch over item kinds.
- Con: a `SMuFLGlyph` becomes a private-use `String` inside `layout`, one layer before the toolkit
  call that needs it. Nothing downstream can ask which glyph an item is.
  `src/test/java/songscribe/layout/MetronomeContentTest.java:93` asks today, to compare a note's
  region with its `BBox`.

I lean to A: the con of B removes a domain type from a value that crosses from `layout` to
`ui/renderer`, and the con of A is one line that the existing `musicFontAt` convention already covers.

## Confirmations

**Decision:** confirmed as written, except items 5 and 8, which carry their own line.

### 2. `DecorationContent` declares `items()` and `regions()`, and one loop draws every content

`DecorationContent` declares nothing (`layout/DecorationContent.java:30-31`), so its one polymorphic
consumer tells the kinds apart and then runs the same statements for each:
`DecorationContentRenderer.draw` (`ui/renderer/DecorationContentRenderer.java:54-58`) sends a
`MetronomeContent` to `MetronomeRenderer.drawContent` (`ui/renderer/MetronomeRenderer.java:54-68`) and
a `TextBlock` to `drawLines` (`DecorationContentRenderer.java:74-80`). Both save the color and font,
set the color, and draw each item at `xSs + item.xSs()`, `ySs + item.baselineOffsetSs()`. What varies
between the two kinds is how the content is typeset and the shape of its reservation. How it is drawn
does not vary.

Structure:

- `DecorationContent` declares `List<? extends TypesetItem> items()` and `MarkRegions regions()`.
  `MetronomeContent` has both today (`layout/MetronomeContent.java:55-56`). `TextBlock` has
  `regions()` (`layout/TextBlock.java:124`), and its component `lines` is renamed `items`, still a
  `List<TextItem>`, top to bottom.
- `DecorationContentRenderer.draw` is the one loop over `content.items()`. Under decision 1A it holds
  the one switch over item kinds; under 1B it holds none. `MetronomeRenderer.drawContent` and
  `DecorationContentRenderer.drawLines` are deleted. Their callers
  (`MetronomeRenderer.java:86`, `AttributionRenderer.java:62`; references of `drawContent`: `:86`,
  `DecorationContentRenderer.java:56`; of `drawLines`: `DecorationContentRenderer.java:57`,
  `AttributionRenderer.java:62`) call `draw`.

Ruled out: the empty interface with the switch. Its con is the duplicated loop above, which a third
content kind would copy again. Ruled out: `TextBlock` keeping `lines` beside an `items()` that returns
it. Its con is two accessor names for one list.

The renderers are row 19's types. The change to them is the consumer's half of this structure.

### 3. `TextBlock` and `MetronomeContent` stay two types

One record `(items, regions)` for both was possible once item 2 holds. Its con: the squiggle needs
the baseline of an annotation's last line (`ui/renderer/AnnotationRenderer.java:74`,
`TextBlock.lastBaselineOffsetSs`, `layout/TextBlock.java:131`), and a metronome mark has no last
line: its equals sign can stand on a baseline of its own (`layout/MetronomeContent.java:167-168`).
The one record would answer that question for content where it has no meaning.
`Typeset<TextBlock>` at `AnnotationRenderer.java:55` is what keeps the question to text blocks.

### 4. `TextBlock` stays one type for the annotation and the attribution

The two differ only in the rule that typesets them, which is the factory (`forAnnotation`,
`layout/TextBlock.java:67`; `forAttributionLines`, `:98`). Every consumer reads the same three
components: `DecorationContentRenderer.java:57`, `AttributionRenderer.java:62`,
`layout/stacking/SystemStacker.java:119`, `:159`, `:180`,
`ui/dialog/SongSettingsAttributionTab.java:606-607`. A split gives two records with identical
components that the renderer draws identically.

`TextBlock` keeps `widthSs` and `heightSs` as its stored form and derives `regions()` from them:
a text block's reservation is one box by definition.

### 5. `DecorationContent` owns the invariant that a typeset's box is its content's box

**Decision:** built in this pass, not in 18m, because no con exists now. `Typeset` holds `xSs`, `ySs`,
`marginSs` and `content`, and `widthSs()` and `heightSs()` answer from `content.regions()`. Only
`Typeset.of` and `shiftedBy` (`layout/LayoutResult.java:564`, `:571`) construct one, and each of the four
callers of `of` passes the content's own width and height (`layout/stacking/SystemStacker.java:113`,
`:128`, `:184`, `:210`).

`LayoutResult.DecorationLayout.Typeset` stores `widthSs` and `heightSs` beside `content`
(`layout/LayoutResult.java:556-562`), and its Javadoc (`:548-549`) promises that they are the
content's own. No type carries that: the canonical constructor takes any pair. Every producer copies
them from the content: `StackingLayer.reserveAbove` returns `regions.widthSs()` and
`regions.heightSs()`, and `SystemStacker.java:180` passes `content.heightSs()` and
`Footprint(xSs, widthSs)` with `widthSs = content.widthSs()` (`:159`). A reader can take either copy:
`AnnotationRenderer.java:75` draws the squiggle as wide as `typeset.widthSs()`.

The owner is `DecorationContent`, through the `regions()` of item 2. `Typeset` then holds
`xSs`, `ySs`, `marginSs` and `content`, and answers its width and height from
`content.regions()`. `Typeset` is row 18m's type and 18m is later in the order, so this pass declares
`regions()` and the change to `Typeset` is 18m's.

### 6. `TextBlock.MeasuredLine` is renamed `StackedLine`

The private nested record (`layout/TextBlock.java:135-140`) has the name of the top-level
`songscribe.layout.MeasuredLine` (`layout/MeasuredLine.java`, row 18o) in the same package, and hides
it inside `TextBlock`. They are different concepts: the nested one is an attribution line after it was
placed in the `LineStack`, with its ink measured and before its X is known. `find_symbol("StackedLine")`
answers nothing, so the name is free.

### 7. `MetronomeContent` and `TextBlock` each own the agreement of their items with their box

- `MetronomeContent`: every item is in the frame of `regions` and starts inside a region
  (`layout/MetronomeContent.java:46-48`). References of the canonical constructor: `:274`
  (`Builder.build`) only.
- `TextBlock`: `widthSs` and `heightSs` hold its lines. References of the canonical constructor:
  `layout/TextBlock.java:85` and `:121` (its own factories) only.

Both constructors are public because a record's must be, so content whose box disagrees with its items
can be built from outside. Each record is the owner. Step 3 decides the form.

### 8. A font sized in staff spaces gets a type, owned by its one producer

**Decision:** confirmed, with two additions. The type has value equality
(`src/test/java/songscribe/layout/TextBlockAttributionTest.java:108` compares two fonts for equality). It is
unwrapped only where the toolkit takes a `Font`: at `g2.setFont`, and at the glyph vector that
`layout/LyricFontMetrics.java:56-57` makes.

Two `Font`s of different units are in scope where an item is built: the font in document pixels, which
`TextMeasurement` measures with, and the font `DocumentScale.fontSizedInSs` derived from it
(`dom/DocumentScale.java:88`), which the item holds. `layout/MetronomeContent.java:255-256` and
`layout/TextBlock.java:81-82` each use both in adjacent lines, and each compiles with the two
exchanged: the text is then drawn at the pixel size inside the staff-space transform, or measured at
the staff-space size.

The owner is the return type of `DocumentScale.fontSizedInSs`, which only that method can build, and
`TextItem.scaledFont` holds it. References of `fontSizedInSs`: `TextBlock.java:70`, `:144`,
`MetronomeContent.java:193`, `layout/LyricFontMetrics.java:56`. Step 3 decides the form. This is not
the role type that pass 18c1 refused for `Footprint`: that one would be wrapped at each construction
site, and this one has one producer.

Ruled out: the bare `Font` with the name `scaledFont`. Its con is the two call sites above.

### 9. `LineStack` stays a type of its own, used by `TextBlock` alone

It is the vertical accumulator of both text-block factories (references: `layout/TextBlock.java:73`,
`:99`, `:142`, and `LineStackTest`). `MetronomeContent.Builder` does not take it: a metronome mark is
one row built left to right, and its vertical frame comes from `MarkRegions.topAligned`
(`layout/MetronomeContent.java:271`).

### 10. `AnnotationSquiggle` stays a class of static members in `layout`

It holds no state: the squiggle is one shape family, fixed by constants and one width. An instance for
each width would hold that `double` and nothing else. It stays in `layout` because its stroke width and
wave height decide the depth that `LayoutResult` reserves (`layout/LayoutResult.java:94-95`), so the
renderer measures nothing (`ui/renderer/AnnotationRenderer.java:73-75`).

### 11. `MetronomeContent.Builder` and `EqualsSign` stay private nested types

Each has one user, the two factories of `MetronomeContent` (`layout/MetronomeContent.java:93-94`,
`:106`, `:111-113`), and neither is named outside the file.

### 12. No dead member

Each member of the eight target types has a production caller outside its own declaration:

- `TypesetItem.translateYSs`: `MetronomeContent.java:275`. `xSs`, `baselineOffsetSs`:
  `DecorationContentRenderer.java:99`.
- `GlyphItem.glyph`: `MetronomeRenderer.java:62`. `TextItem.text`, `scaledFont`:
  `DecorationContentRenderer.java:90-91`.
- `TextBlock.forAnnotation`: `SystemStacker.java:158`. `forAttribution`: `SystemStacker.java:118`.
  `forAttributionLines`: `TextBlock.java:89`, `SongSettingsAttributionTab.java:591`. `regions`:
  `SystemStacker.java:122`. `lastBaselineOffsetSs`: `AnnotationRenderer.java:74`.
- `MetronomeContent.forTempo`: `SystemStacker.java:104`, `:199`. `forBeatChange`: `:197`. `items`:
  `MetronomeRenderer.java:57`. `regions`: `SystemStacker.java:110`, `:207`.
- `LineStack.addLine`, `addGap`, `heightSs`: `TextBlock.java:78`, `:81`, `:85`, `:104`, `:121`,
  `:149`, `:161`.
- `AnnotationSquiggle.STROKE`, `centerline`: `AnnotationRenderer.java:73`, `:75`.
  `depthBelowBaselineSs`: `LayoutResult.java:95`.

`MetronomeRenderer.TEMPO_NOTE_FONT` and the public visibility of `NOTE_SCALE` go with decision 1.
