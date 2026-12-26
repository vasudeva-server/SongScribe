# Design pass 19h — findings of step 2

Paths with no directory are in `src/main/java/songscribe/ui/renderer/`.

## Class design

### Decisions

#### D1. The fermata and the dynamic are one concept with two renderers: an attachment that is drawn as one glyph in its `Plain` box

**Decision:** A's ownership, as a sealed abstract class and not an interface. New in `dom`: `public abstract sealed class GlyphAttachment extends Attachment implements IntrinsicHeight permits FermataAttachment, DynamicAttachment`, the shape of `MetronomeAttachment`, with `public abstract SMuFLGlyph glyph()` and `public final double intrinsicHeightSs()` = `SMuFLMetadata.bboxSs(glyph()).heightSs()`. `Attachment` permits `GlyphAttachment, AnnotationAttachment, MetronomeAttachment`. `FermataAttachment` and `DynamicAttachment` extend `GlyphAttachment`, drop `implements IntrinsicHeight` and their own `intrinsicHeightSs`, and each keeps its own `kind()`; `FermataAttachment.glyph()` returns `SMuFLGlyph.FERMATA_ABOVE` and `FERMATA_HEIGHT_SS` is deleted; `DynamicAttachment.glyph()` returns `type.getGlyph()`, and `DynamicType.getGlyph()` stays. The Javadoc of `AttachmentCase.concreteAttachmentClasses` (test tree) names the sealed abstract types that it walks through as the hierarchy then has them. `FermataRenderer` and `DynamicMarkingRenderer` are deleted; `GlyphAttachmentRenderer` (final, private constructor) has `static void render(LineInvariants invariants, ElementFrame.InLine frame, PlacedAttachment<? extends GlyphAttachment, DecorationLayout.Plain> placed, Graphics2D g2)`, draws `placed.attachment().glyph()`, and sets the color by C3. `AttachmentRenderer` has one case: `case GlyphAttachment mark -> GlyphAttachmentRenderer.render(invariants, frame, new PlacedAttachment<>(element, mark, decorationLayouts.requirePlain(mark)), g2)`. In `NoteAttachedStacker`, `FERMATA_WIDTH_SS` is deleted and `stackFermata` takes the width from `SMuFLMetadata.bboxSs(fermata.glyph()).widthSs()`; its comment that names `FermataRenderer` names what is true after the change, or goes. `DynamicGeometry.glyph()` returns `dynamic.glyph()`. Step 3 settles only the remaining form, such as whether the box width is also a member of `GlyphAttachment`.

`FermataRenderer.render` (`FermataRenderer.java:42-59`) and `DynamicMarkingRenderer.render`
(`DynamicMarkingRenderer.java:41-61`) are the same statements. Both take a
`PlacedAttachment<…, DecorationLayout.Plain>`, convert the top of the box with
`invariants.layoutYToComponentYSs`, make `ScaledGlyph.atDesignSize(glyph)`, take `originXSs` and
`originYSs`, set the color of the attachment and draw. The one difference is the glyph:
`SMuFLGlyph.FERMATA_ABOVE` (`FermataRenderer.java:50`) and `placed.attachment().getType().getGlyph()`
(`DynamicMarkingRenderer.java:47`).

The glyph of a fermata is named in three files: `dom/FermataAttachment.java:32` takes the reserved
height from its box, `layout/stacking/NoteAttachedStacker.java:71` takes the reserved width from it, and
`FermataRenderer.java:50` draws it. No type states that the glyph that reserved the box is the glyph
that is drawn. `DynamicAttachment.intrinsicHeightSs` (`dom/DynamicAttachment.java`) reads
`type.getGlyph()`, as its renderer does.

- **A. One renderer, and the attachment owns its glyph.** A new interface in `dom`,
  `GlyphMark extends IntrinsicHeight`, declares `SMuFLGlyph glyph()` and gives
  `intrinsicHeightSs()` as the height of that glyph's box. `FermataAttachment` and `DynamicAttachment`
  implement it, and each drops its own `intrinsicHeightSs`. `FermataRenderer` and
  `DynamicMarkingRenderer` dissolve into `GlyphAttachmentRenderer`, with
  `static void render(LineInvariants invariants, ElementFrame.InLine frame, PlacedAttachment<? extends GlyphMark, DecorationLayout.Plain> placed, Graphics2D g2)`,
  which draws `placed.attachment().glyph()`. `AttachmentRenderer` keeps its two cases, and both call it.
  `NoteAttachedStacker.java:71` reads the glyph from the attachment. Step 3 settles the form of the
  interface.
  - Pro: each kind names its glyph once, and the reserved height and the drawn glyph cannot differ.
  - Con: `PlacedAttachment<A extends Attachment, …>` (`PlacedAttachment.java:33`) needs the bound
    `? extends GlyphMark` to be also an `Attachment`, so the parameter type is an intersection that a
    wildcard cannot state. The entry then needs a type variable, `<A extends Attachment & GlyphMark>`.
    No call site breaks.
- **B. One renderer, and `AttachmentRenderer` names the glyph.** `GlyphAttachmentRenderer.render` takes
  the glyph beside the placed attachment. `AttachmentRenderer` passes `SMuFLGlyph.FERMATA_ABOVE` in the
  fermata case and `dynamic.getType().getGlyph()` in the dynamic case. No type changes in `dom`.
  - Pro: the two renderers are one, with no new type.
  - Con: `FERMATA_ABOVE` stays named in three files (`dom/FermataAttachment.java:32`,
    `layout/stacking/NoteAttachedStacker.java:71`, `AttachmentRenderer`), so a change of the drawn glyph
    in one of them leaves a box of another glyph's size. The entry has five parameters, which
    `.claude/rules/java.md` forbids, so the glyph must enter the subject: a second record, or a third
    component of `PlacedAttachment` that the annotation and the metronome marks do not have.
- **C. Two renderers stay**, each in the static form of C5.
  - Pro: no type changes.
  - Con: two types whose bodies are the same statements (`FermataRenderer.java:48-58`,
    `DynamicMarkingRenderer.java:48-60`), and the three names of `FERMATA_ABOVE` as in B.

I lean to A, because it is the only one that gives the invariant an owner. I did not read the method
around `NoteAttachedStacker.java:71`, so I do not know whether it has the attachment in hand.

### Confirmations

**Decision:** confirmed as written, except the entries that carry their own line.

#### C1. `TempoChangeRenderer` and `BeatChangeRenderer` dissolve into `MetronomeRenderer`

`TempoChangeRenderer.render` (`TempoChangeRenderer.java:40-47`) and `BeatChangeRenderer.render`
(`BeatChangeRenderer.java:40-47`) each hold one statement, `renderAttachment(invariants, frame, placed, g2)`,
and `MetronomeRenderer.renderAttachment` (`MetronomeRenderer.java:31-44`) reads nothing that tells the two
apart: it takes `PlacedAttachment<? extends MetronomeAttachment, Typeset<MetronomeContent>>`. The layout
table has one map for both, `DecorationLayouts.requireMetronome(MetronomeAttachment)`
(`layout/DecorationLayouts.java`). So the three types are one concept.

Structure: `MetronomeRenderer` becomes `public final`, with a private constructor and
`public static void render(LineInvariants invariants, ElementFrame.InLine frame, PlacedAttachment<? extends MetronomeAttachment, Typeset<MetronomeContent>> placed, Graphics2D g2)`.
`TempoChangeRenderer.java` and `BeatChangeRenderer.java` are deleted. Their only references are in
`AttachmentRenderer.java:81,88`: `ide_search_text` for the renderer names as code under `src/**`,
outside the target files, answered only `LineRenderer.java` and `SongSettingsAttributionTab.java`,
and neither names these two.

Ruled out: two static classes that each forward to a third. The static form of C5 has no instance to
inherit `renderAttachment`, so each would be a class of one forwarding statement, and a change to how a
metronome mark is drawn would still be made in `MetronomeRenderer` alone.

#### C2. `AttachmentRenderer` has one case for a metronome mark

The cases `TempoChangeAttachment` and `BeatChangeAttachment` (`AttachmentRenderer.java:81-93`) become
`case MetronomeAttachment metronome -> MetronomeRenderer.render(invariants, frame, new PlacedAttachment<>(element, metronome, decorationLayouts.requireMetronome(metronome)), g2)`.
`MetronomeAttachment` is the supertype of exactly those two (`jet_brains_type_hierarchy` on
`dom/Attachment`, subtypes to depth 2: `FermataAttachment`, `DynamicAttachment`,
`AnnotationAttachment`, and `MetronomeAttachment` with `TempoChangeAttachment` and
`BeatChangeAttachment`), so the switch stays exhaustive.

Ruled out: two cases with the same body. They repeat one expression, and they promise a difference
that the layout table does not have: a third kind of `MetronomeAttachment` already gets its layout from
`requireMetronome`, and would only fail to compile at a switch that has nothing different to do for it.

#### C3. The color of an attachment is set by `ElementFrame.setPartColor`, at every site

**Decision:** the structure below, at three sites: `AnnotationRenderer`, `MetronomeRenderer` and the `GlyphAttachmentRenderer` of D1. C4 is confirmed, so no site keeps `decorationColor`.

Four sites write `invariants.highlights().decorationColor(placed.hitTarget(), frame.elementIndex())`:
`AnnotationRenderer.java:58`, `MetronomeRenderer.java:40-41`, `DynamicMarkingRenderer.java:57-58` and
`FermataRenderer.java:55-56`. That expression is the body of `ElementFrame.InLine.setPartColor`
(`ElementFrame.java`, `g2.setColor(invariants.highlights().decorationColor(part, elementIndex))`), which
the record's *Findings claimed* names as the one way to set the color of a part of an element, and
which `ArticulationRenderer.java:56` already calls.

Structure: each site becomes `frame.setPartColor(invariants, placed.hitTarget(), g2)`, inside the
`GraphicsState.save` block that draws the mark. The three comments that say why the color is keyed on
the attachment (`AnnotationRenderer.java:56-57`, `MetronomeRenderer.java:37-39`,
`DynamicMarkingRenderer.java:55-56`) are deleted: the Javadoc of
`LineHighlights.decorationColor(HitTarget, int)` states the rule.

Ruled out: a method `PlacedAttachment.color(invariants, frame)`. It would be a second holder of the
expression that `InLine.setPartColor` holds. Ruled out: the frame as a component of
`PlacedAttachment`. The record would then hold an element and an index that its constructor lets
disagree.

For the annotation and the metronome mark this needs C4. If C4 is refused, those two sites keep
`decorationColor`, and only the glyph sites change.

#### C4. `DecorationContentRenderer` draws in the color that is set on the graphics

`DecorationContentRenderer.draw` and `drawAtOrigin` (`DecorationContentRenderer.java:39-72`) take a
`Color` and set it. `ScaledGlyph.draw` (`ScaledGlyph.java`, "Draws in the color that is set on
{@code g2}") takes none, and `drawAtOrigin` calls it. So the package has two rules for who sets the
color of ink.

Structure: both methods lose the `Color` parameter and `g2.setColor(color)`, and take their parameters
in the order of the record: `draw(LineInvariants invariants, Typeset<? extends DecorationContent> typeset, Graphics2D g2)`
and `drawAtOrigin(DecorationContent content, Graphics2D g2)`. The five callers
(`ide_find_references` on `DecorationContentRenderer`: `AttributionRenderer.java:50,57`,
`MetronomeRenderer.java:43`, `SongTempoMarkRenderer.java:48`, `AnnotationRenderer.java:60`) set the
color inside a `GraphicsState.save` block: the two attachment renderers by C3, and
`SongTempoMarkRenderer` and `AttributionRenderer` with `g2.setColor(ScoreColors.ELEMENT_COLOR)`.

Ruled out: the `Color` parameter stays. `AnnotationRenderer` and `MetronomeRenderer` then cannot use
`setPartColor`, which returns no color, and C3 leaves two of its four sites.

#### C5. Each renderer that stays is a class of static methods with a private constructor

**Decision:** the structure below, where the renderer of D1 is the one `GlyphAttachmentRenderer`.

The record's *Findings claimed* settles the form. It applies to `AttachmentRenderer`,
`AnnotationRenderer`, `MetronomeRenderer` (C1), the renderer or renderers of D1, `SongTempoMarkRenderer`,
`LyricTextRenderer`, `LyricConnectorRenderer` and `AttributionRenderer`: the `INSTANCE` field and
`getInstance()` are deleted, and each entry becomes `static`. The call sites are
`ui/component/score/LineRenderer.java:158,162,263,274,277` and
`ui/dialog/SongSettingsAttributionTab.java:594` (`ide_search_text` as in C1; no test names a renderer of
the target).

#### C6. `LyricConnectorRenderer.render` takes the invariants first

`render(Graphics2D g2, LineInvariants invariants)` (`LyricConnectorRenderer.java:57`) becomes
`static void render(LineInvariants invariants, Graphics2D g2)`, the entry that the record's *Findings
claimed* gives a renderer of every mark of its kind on a line. Its one caller is
`ui/component/score/LineRenderer.java:263`.

#### C7. `SongTempoMarkRenderer` and `AttributionRenderer` stay two types

**Decision:** they stay two types. What rules out one renderer is that `LineRenderer` would pass the typeset in, which breaks the entry form that the record's *Findings claimed* settles for a renderer of every mark of its kind on a line: `static void render(LineInvariants, Graphics2D)`, one call for each kind.

Each draws one nullable `Typeset` of the line in `ScoreColors.ELEMENT_COLOR`
(`SongTempoMarkRenderer.java:41-49`, `AttributionRenderer.java:42-51`), and the drawing itself is
already one call of `DecorationContentRenderer.draw`. They are two marks: `LineRenderer.render` draws
the tempo mark with the line beginning and the attribution block last
(`ui/component/score/LineRenderer.java`, `renderLineBeginning` and `renderAttribution`), and only the
attribution block has a second entry, `renderAtOrigin`, for the preview in Song Settings
(`ui/dialog/SongSettingsAttributionTab.java:594`).

Ruled out: one renderer of "a mark of the line that no highlight reaches", with the typeset passed
in. `LineRenderer` would then read `decorationLayouts().songTempoMark()` and `attribution()` itself,
and the reason that each mark has no highlight, which each type's Javadoc states, would have no type
to stand on.

#### C8. `PlacedAttachment` stays one generic record, and `AttachmentRenderer` stays its one maker

`PlacedAttachment<A, L>` (`PlacedAttachment.java:33-42`) pairs an attachment with the layout class
that `DecorationLayouts` holds for its kind, and `AttachmentRenderer.render` is the only place that
constructs it (`ide_find_references` on `PlacedAttachment`: every other reference is a parameter
type). All three components are read: `element` at `AnnotationRenderer.java:53`, `attachment` at
`DynamicMarkingRenderer.java:47`, `layout` in each renderer.

Ruled out: three records, one for each layout class. Each would repeat `hitTarget()`
(`PlacedAttachment.java:39-41`).

#### C9. `LyricTextRenderer` and `LyricConnectorRenderer` stay two types

`LyricTextRenderer.render` draws the text of one element, in view pixels, for the reason its comment
gives (`LyricTextRenderer.java:87-95`). `LyricConnectorRenderer.render` draws every connector of the
line in staff spaces (`LyricConnectorRenderer.java:57-101`). They share no statement, and
`LineRenderer` calls the first for each element and the second once
(`ui/component/score/LineRenderer.java:263,277`).
