# Design pass 18g, step 3: states and placement of *Typeset content*

**Guards and `@Nullable`s retired: 0.** The target has no explicit guard and no `@Nullable`
(`ide_search_text` over the eight files for `@Nullable|throw |requireNonNull|orElseThrow|getLast|getFirst|Math\.max`
finds four lines: a running maximum at `layout/TextBlock.java:82`, and the three that items 7 and 10
hold).

**Types introduced to carry an invariant the code checks at runtime: 0.** Items 1 and 3 add or close
a type for an invariant that nothing checks today.

Paths are relative to `src/main/java/songscribe/` unless they start with `src/`.

## Decisions

### 1. Who carries the shape of an attribution's lines

**Decision:** only `Attribution` can build the lines, as in A, but the type is a sealed interface
`Attribution.Lines` with `credits()` and `details()`, whose only implementation is a private nested record of
`Attribution`. The record gives the value equality that `PreviewState` needs, so the con of A does not apply.
`dom/AttributionLines.java` is deleted. `TextBlockAttributionTest` builds its lines through
`Attribution.lines`. A constructor that validates is not sounder: one producer words the lines, they are not
raw text at a boundary, and no production caller can reach the throw. (`requireVisualBounds` exits the
application only for `""`, not for a blank line.)

`AttributionLines` (`dom/AttributionLines.java`) puts three clauses on whoever calls its
constructor: `credits` is not empty, no line is blank, no line holds a line break. Nothing checks
them. `TextBlock.forAttributionLines` rests on the first (`orElseThrow`, `layout/TextBlock.java:108`;
`getLast`, `:133`) and on the second (`TextMeasurement.requireVisualBounds`, `:155`, exits the
application on empty text). The one production constructor call is `Attribution.lines`
(`dom/Attribution.java:123-124`), which promises all three. Both production readers of the value get
it from there (`layout/TextBlock.java:90`, `ui/dialog/SongSettingsAttributionTab.java:464`), so no
production caller can break a clause, and a throwing check in the constructor would be a dead guard.

**A. Only `Attribution` can build the lines.** `AttributionLines` becomes a nested final class
`Attribution.Lines` with a private constructor, accessors `credits()` and `details()`, and `equals`
and `hashCode` over both.

- Pro: all three clauses are carried by the type, so no caller owes them.
- Con: a record cannot have a private canonical constructor, so value equality is written by hand.
  `AttributionPreviewWidget.PreviewState` (`ui/dialog/SongSettingsAttributionTab.java:584`) is
  compared to decide whether the preview changed, and a component added later and left out of
  `equals` would leave the preview stale.

**B. The record states the first credit apart.** `AttributionLines(String firstCredit,
List<String> otherCredits, List<String> details)`, with `credits()` derived.

- Pro: the type stays a record, and a block with no credit cannot be written.
- Con: the other two clauses stay unchecked, so a blank line passed by any caller still reaches
  `requireVisualBounds` (`layout/TextBlock.java:155`).

I lean to A, because B carries one clause of three.

## Confirmations

**Decision:** confirmed as written, except item 2, which carries its own line.

### 2. `TextBlock` and `MetronomeContent` become final classes with private constructors

**Decision:** confirmed, but "the width is never 0" holds only for text that has a visible character. Item 13
makes that so.

A content whose box disagrees with its items cannot then be built from outside. Each keeps its
accessors (`items()`, `regions()`; also `widthSs()`, `heightSs()`, `lastBaselineOffsetSs()` on
`TextBlock`) and copies `items`. Its only producers are its own factories:
`layout/TextBlock.java:85`, `:121`, and `MetronomeContent.Builder.build`
(`layout/MetronomeContent.java:274`), which is nested and so reaches the private constructor.
`DecorationContent`'s `permits` is unchanged. Neither needs `equals`: `ide_search_text` over
`src/test/java` for `isEqualTo` on a content finds none.

Ruled out: a check in the compact constructor. A `TextItem` holds no advance, ink or line depth, so
the box cannot be checked against the lines. A check that each item starts inside the box would
reject correct content: an attribution line's origin is shifted by its left bearing
(`layout/TextBlock.java:117`) and can be left of 0.

Ruled out: a box derived from the items. The items would each have to carry a measured box, and a
note and its dot share one region (`layout/MetronomeContent.java:224-228`), so the regions are not a
function of items taken one at a time.

With this, "the width is never 0" and "every item starts inside a region"
(`layout/MetronomeContent.java:42-48`) hold by construction of the one producer.

### 3. A staff-space font is `DocumentScale.SsFont`

A nested type of `dom/DocumentScale.java`:
`public static final class SsFont`, one component `Font awtFont`, a private constructor, the accessor
`awtFont()`, and `equals` and `hashCode` that delegate to the `Font`. `fontSizedInSs` returns it, and
as a nestmate is the only code outside the class body that can construct it.

`TextItem.scaledFont` (`layout/TextItem.java:31`) and `TextBlock.StackedLine.scaledFont`
(`layout/TextBlock.java:138`) take the type, as do the field at `layout/MetronomeContent.java:179`
and the local at `layout/LyricFontMetrics.java:56`. Unwrap sites, both where the toolkit takes a
`Font`: `g2.setFont(textItem.scaledFont().awtFont())`
(`ui/renderer/DecorationContentRenderer.java:61`) and
`TextMeasurement.glyphVector("-", scaledLyricsFont.awtFont())` (`layout/LyricFontMetrics.java:57`).
References of `fontSizedInSs`: `TextBlock.java:70`, `:145`, `MetronomeContent.java:193`,
`LyricFontMetrics.java:56`, and `src/test/java/songscribe/layout/TextBlockAttributionTest.java:108`.

Ruled out: a record. Its canonical constructor cannot be private in a public record, so any caller
could wrap a pixel font. Ruled out: a top-level class with a package-private constructor. Every class
of `dom` could then build one.

### 4. `BeatUnit` owns its metronome glyph

`metronomeGlyphFor(BeatUnit)` (`layout/MetronomeContent.java:75-82`) moves to
`SMuFLGlyph BeatUnit.metronomeGlyph()` (`dom/BeatUnit.java`). It is a function of the `BeatUnit`
value alone, and `BeatUnit` owns which note a beat is. `dom` already names glyphs
(`dom/NoteValue.java:26` imports `SMuFLGlyph`). References of `MET_NOTE_QUARTER_UP`:
`MetronomeContent.java:79` only, so no second mapping exists.

### 5. `Song` owns its attribution lines, and `TextBlock.forAttribution(Song)` goes

New: `Song.attributionLines()`, which answers
`getMetadata().attribution().lines(hasTranslation())`. `Song` owns both the attribution and whether
there is a translation, and the lines are a function of the two. `TextBlock.forAttribution(Song)`
(`layout/TextBlock.java:88-92`) is deleted, and its one caller (`layout/stacking/SystemStacker.java:118`)
calls `TextBlock.forAttributionLines(song.attributionLines(), song.getFonts().attributionFonts())`.
`TextBlock` then imports no `Song`. The dialog preview keeps building its lines from the values being
edited (`ui/dialog/SongSettingsAttributionTab.java:464`). The type of the lines follows item 1.

Ruled out: the chain written in `SystemStacker`. A layout stacker would hold the rule that says which
translation state the song's credits are worded for.

### 6. `AnnotationSquiggle` owns the squiggle's frame under a block

`ui/renderer/AnnotationRenderer.java:74-75` composes the frame from two facts of the block: it
translates down by `lastBaselineOffsetSs()` and passes `typeset.widthSs()`. The structure:
`Path2D AnnotationSquiggle.centerline(TextBlock content)`, in staff spaces with the origin at the
block's top-left corner. The renderer translates to `(xSs, topYSs)` and draws it. The
`centerline(double)` form goes (references: `AnnotationRenderer.java:75` and
`src/test/java/songscribe/layout/AnnotationSquiggleTest.java:62`).

Ruled out: a method on `TextBlock`. The attribution block is a `TextBlock` too and has no squiggle.

What stays: `LayoutResult` reserves `depthBelowBaselineSs()` below the box bottom
(`layout/LayoutResult.java:94-95`), an upper bound that its Javadoc states. The exact depth from the
last baseline would be higher than this bound, and `paintBelowMidlineSs` sets the spacing between
staff lines (`ui/component/score/StaffLinesLayout.java:100`), so it would change how songs are laid
out.

What stays: the path is built on each paint, only for a flagged annotation
(`AnnotationRenderer.java:70`). The path is built only for an annotation with a lint finding, and
each layout pass builds new content.

### 7. `orElseThrow` and `getLast` on a text block stay

`layout/TextBlock.java:108` and `:133` are total for every block that can exist: `Annotation`'s
constructor rejects a text with no non-blank line (`dom/Annotation.java`, so `forAnnotation` gets at
least one line), `Attribution.lines` always has a credit, and item 2 leaves the two factories as the
only producers. No non-empty list type is added.

### 8. The text of a metronome mark stays unchecked in `appendText`

`appendText` "must not be empty" (`layout/MetronomeContent.java:250`). No caller can pass empty text:
`EQUALS_STR` is a constant; `bpmWithDescription` always holds the number (`:131-137`);
`TempoMarking.TextOnly`'s constructor throws on a description that is empty once normalized
(`dom/TempoMarking.java:61-66`). No check and no type is added. Ruled out: a non-empty text type
passed to `appendText`, which would wrap a bare `String` at its own three call sites.

### 9. `LineStack.addGap` stays unchecked

"not negative" (`layout/LineStack.java:49`) holds for all three callers: a ratio of an ink height
(`layout/TextBlock.java:69`, `:78`), and positive constants (`:104`, `:150`). No check. Ruled out: a
non-negative length type, which would wrap a bare `double` at each call.

### 10. The squiggle's `Math.max` stays

`layout/AnnotationSquiggle.java:86` is not a guard but the promised limit for text narrower than the
stroke (`:77-79`). An annotation is user text, and nothing bounds the advance of a non-blank line
from below.

### 11. `GlyphItem.scale` stays a `double`

Its two producers pass the one constant `NOTE_SCALE` (`layout/MetronomeContent.java:209`,
`:217-218`), and its consumer takes a `double` (`RenderingUtils.musicFontAt`,
`ui/renderer/DecorationContentRenderer.java:57`). Ruled out: a scale type, which would only wrap a
bare value at each construction site. Ruled out: an enum of glyph sizes, which would have one
constant here and a second list of the shares that `musicFontAt`'s other callers pass as `double`s.

### 12. The note's ink box is scaled once, by `BBox.scale`

`Builder.appendNote` and `noteOriginYSs` multiply the glyph's box by `NOTE_SCALE` member by member
(`layout/MetronomeContent.java:226`, `:228`, `:233`, `:238`). `appendNote` takes
`SMuFLMetadata.bboxSs(glyph).scale(NOTE_SCALE)` (`smufl/BBox.java`, `BBox.scale`) and uses that box
throughout.

## Questions for the user

### 13. Text of only invisible characters

**Decision:** the user decided that a text of only no-break spaces is no text. The predicate on `StringUtils`
is true when the text has a code point that is neither Unicode `White_Space` nor a format character (category
Cf). All four types use it, and so does each caller that tests the text before it builds one of them. The user then decided the same for a title and a syllable,
so `SongTitle`, `SongSubtitle`, `SyllableText`, `NonBlankGuard` and the lyric editor use the predicate too.

Four types each test whether raw text has content, and none of them rejects a character that draws
nothing: `Annotation.nonBlankLines` (`dom/Annotation.java`), `Attribution.addLinesOf`
(`dom/Attribution.java`), `CreditedName` (its compact constructor and `forWords`) and
`TempoMarking.TextOnly`. U+200B is neither whitespace nor unstorable, so an annotation of only U+200B draws
nothing and cannot be clicked, a name of only U+200B hides the Sri Chinmoy default, and a text-only tempo
breaks its own Javadoc.

Structure: one predicate on `StringUtils`, which is true when the text has a code point that is not
white space and not a format character, used by all four. The stored text keeps every character, because a
joiner inside a word is legitimate.

Question: whether a text of only no-break spaces is also no text. `processText` keeps a no-break space at
the ends of a text on purpose. If it is no text, the predicate takes the Unicode property `White_Space`. If it
is text, the predicate takes `Character.isWhitespace`, which leaves the no-break space out.
