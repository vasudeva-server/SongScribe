# Design pass 10 — findings for step 3

Target: the attachment types in `dom` — `Attachment`, `AttachmentKind`, `Attachments`,
`Annotation`, `AnnotationAttachment`, `BeatChangeAttachment`, `DynamicAttachment`,
`FermataAttachment`, `MetronomeAttachment`, `TempoChangeAttachment`.

**Guards retired: 2.** The null-glyph guard in `FormatMigrator.buildDynamicSymbolMap` (item 4),
and one of the two blank-text checks in the readers (item 10). No `@Nullable` is retired: the two
that stay, `DynamicType.fromSymbol` and `StaffElement.findAttachment`, are honestly partial.

**Types introduced: 0.**

## What it found

### Settled by step 2

- **"Annotation text is not blank."** `Annotation`'s compact constructor normalizes the lines and
  throws `IllegalArgumentException` when no line remains (`dom/Annotation.java:64`–`74`).
  `Annotation.hasText` states the same rule for the text form. Text is not a closed set, so
  constructor validation is the correct form. No item.
- **The hand-written lists of attachment classes.** `HitRegionBuilder.addAttachments`
  (`layout/HitRegionBuilder.java`) walks `element.getAttachments()`. `AttachmentRenderer.render`
  (`ui/renderer/AttachmentRenderer.java:58`–`77`) switches over the sealed hierarchy, so a new kind
  does not compile there. Nothing omits a kind silently now.
- **`AnnotationAttachment`** has no measurement methods and no unused import.

### The pairing of a kind and its class

`Attachment.kind()` (`dom/Attachment.java:33`) returns `AttachmentKind<?>`. Each of the five
subclasses overrides it with a covariant return of its own class, for example
`AttachmentKind<AnnotationAttachment>`, so a return of another kind's constant does not compile.
The one case the compiler does not catch is a new subclass that declares the wrong type argument,
or keeps `AttachmentKind<?>`. Then `AttachmentKind.cast` (`dom/AttachmentKind.java:57`) throws
`ClassCastException` at the first `findAttachment` of the kind it named.

### The map from a kind to its `ElementField`

Seven sites state which `ElementField` an edit of a kind writes:

| Site | Kind |
|---|---|
| `ScoreViewController.deleteAttachment` (`ui/component/ScoreViewController.java:953`) | all five, by a switch over the attachment |
| `AnnotationController.elementField` (`ui/dialog/AnnotationController.java:43`) | annotation |
| `BeatChangeController.elementField` (`ui/dialog/BeatChangeController.java:43`) | beat change |
| `TempoChangeController.elementField` (`ui/dialog/TempoChangeController.java:47`) | tempo change |
| `FermataAction.MODIFIED_FIELDS` (`ui/action/FermataAction.java:36`) | fermata |
| `DynamicMarkingAction.MODIFIED_FIELDS` (`ui/action/DynamicMarkingAction.java:36`) | dynamic |
| `MusicEditOperations.stripInteriorPointDynamics` (`ui/MusicEditOperations.java:328`) | dynamic |

Each site also names the kind on its own line, so the pair is written twice at each site. A site
can pair a kind with the wrong field and compile. `dom` already depends on `ElementField`:
`Tuplet.outcomeForModification` reads `ElementField.FERMATA` (`dom/Tuplet.java`).

The three dialog controllers also each override `removeAttachment()` with the same body,
`element().removeAttachment(AttachmentKind.X)` (`AnnotationController.java:74`,
`BeatChangeController.java:71`, `TempoChangeController.java:75`).

`ElementField.DYNAMIC_ATTACHMENT` (`message/mutation/ElementField.java:34`) is the one attachment
field whose name carries a suffix. The others are `FERMATA`, `ANNOTATION`, `TEMPO_CHANGE` and
`BEAT_CHANGE`.

### `FormatMigrator`

`buildDynamicSymbolMap` (`io/FormatMigrator.java:49`) builds a map from symbol to `DynamicType`,
and `migrateAnnotationDynamic` reads it (`:72`). `DynamicType.fromSymbol`
(`dom/DynamicAttachment.java`) answers the same question. The map skips a type whose glyph is
null (`:53`). `DynamicType.glyph` is a final field that every constant sets to a non-null
`SMuFLGlyph`, so the guard has no producer.

After the map goes, `DynamicType.getSymbol` (`dom/DynamicAttachment.java:56`) has two callers:
`DynamicAttachment.getSymbol` and `buildDynamicSymbolMap`. `DynamicAttachment.getSymbol`
(`:103`) has no caller.

### `MetronomeAttachment`

`MetronomeAttachment` (`dom/MetronomeAttachment.java`) holds no instance member. It holds two
public constants:

- `NOTE_SCALE` (`:35`), read by `MetronomeContent.dotAdvanceWidthSs` (`layout/MetronomeContent.java:72`),
  `MetronomeContent.Builder.appendNote` (`:157`, `:160`) and `MetronomeRenderer.TEMPO_NOTE_FONT`
  (`ui/renderer/MetronomeRenderer.java:38`);
- `QUARTER_NOTE_HEIGHT_SS` (`:40`), read by `MetronomeContent.Builder` (`:145`, `:180`).

No `dom` code reads either. Both state how a metronome mark is measured, and
`MetronomeContent` is the measurement. `guides/subsystems/line-layout.md` states that a renderer
draws only geometry that layout measured; the renderer derives its font from the same scale that
layout measures with. `MetronomeRenderer` already imports `layout.MetronomeContent`.

Two defects are in the same file:

- The comment on `NOTE_SCALE` (`:34`) says it mirrors `SongScribe.score.tempo.note.scale` in
  `FlatLaf.properties`. No such key exists.
- The file imports `org.jspecify.annotations.Nullable` (`:23`) and does not use it.

### Measurements of a dynamic's glyph

`DynamicAttachment` has five measurements. Each is a function of `type.getGlyph()` alone:

| Member | Line | Readers |
|---|---|---|
| `intrinsicWidthSs()` | `:114` | `HairpinEndpoints.dynamicWidthSs` (`layout/HairpinEndpoints.java:238`) |
| `intrinsicHeightSs()` | `:119` | `StackingLayer`, through `IntrinsicHeight` |
| `getAdvanceWidthSs()` | `:127` | `HairpinEndpoints.dynamicLeftTipOffsetSs` (`:258`) |
| `getLeftSideBearingSs()` | `:131` | `HairpinEndpoints.advanceLeftEdgeOffsetSs` (`:253`) |
| `getContentBottomSs()` | `:139` | `StructuralStacker.resolveDynamicPlacement` (`layout/stacking/StructuralStacker.java:497`) |

Every reader is in `layout`. `intrinsicHeightSs` must stay on the attachment, because
`StackingLayer` takes an element that is `LineElement & IntrinsicHeight`. `IntrinsicHeight`
states that width is not in it on purpose. `FermataAttachment.intrinsicWidthSs` (`:53`) is the
same shape, read by `NoteAttachedStacker.stackFermata` (`:519`), but a fermata has one glyph and
no payload. `dom` already measures glyphs in other places: `ArticulationInk` (row 5) measures an
articulation's ink.

### `FermataAttachment.heldDuration`

`heldDuration(int ticks)` (`dom/FermataAttachment.java:67`) reads no state of the fermata. Its one
caller is `StaffElement.playedDuration`, which calls it on the fermata that `findAttachment`
returns. Because it is an instance method, a caller can reach it only through a fermata that an
element holds.

### The blank-text drop in the two readers

`MeasureMapper.annotationOf` (`io/musicxml/MeasureMapper.java:715`) and
`AnnotationIO.AnnotationReader.build` (`io/AnnotationIO.java:148`) each run the same sequence:
check `Annotation.hasText`, log `"Corrupt document: annotation with no text, dropping it"` and
return null, else build a `ReadAnnotation` from `Annotation.of`. Corrupt input is a real producer,
so the check is not dead. The sequence is written twice, and each reader then calls a
constructor that checks the same rule again. `ReadAnnotation` (`io/ReadAnnotation.java`) is the
type both readers produce. `AnnotationDialog` also calls `hasText`, to refuse OK at the point of
input; that is the UI boundary, and it stays.

### Spatial and tick values

The `…Ss()` returns are `double` with the `Ss` suffix, which `guides/conventions/spatial-units.md`
requires for the document model and the paint path. `heldDuration`'s `ticks` is an `int`, as
every duration in `dom` is. No two adjacent parameters of one type exist in the target. Neither
is a finding.

## What needs deciding

### 1. A kind always names its own class

**Decision: B. No change.** A self type does not close the gap: `FermataAttachment extends
Attachment<DynamicAttachment>` satisfies the bound as well as a wrong covariant return does.

**Finding.** See *The pairing of a kind and its class*.

**The question this turns on.** Does the type system carry the pairing?

- **A — `Attachment` takes a self type.** `Attachment<A extends Attachment<A>>`, and
  `public abstract AttachmentKind<A> kind()`. A new subclass that declares the wrong type argument
  still compiles.
- **B — the covariant returns stay as they are.** No change.

### 2. `AttachmentKind` carries its `ElementField`

**Decision: accepted, with one change.** The removal that `AttachmentDialogController.removal()`
returns calls `element().removeAttachment(kind())` directly, so the base class needs no separate
`removeAttachment()` method. Each controller overrides `kind()` with its own covariant type, and
its `read()` calls `findAttachment(kind())`.

**Finding.** See *The map from a kind to its `ElementField`*.

**Proposed structure.** `AttachmentKind` takes its `ElementField` as a constructor argument, and
exposes it as `field()`. Then:

- `ScoreViewController.deleteAttachment` writes `target.kind().field()`, and its switch over the
  attachment is deleted. The attachment is still read for `OpNames.removeAttachmentLabel`, which
  stays a switch over the sealed hierarchy because `AttachmentKind` is not an enum.
- `AttachmentDialogController` declares `protected abstract AttachmentKind<?> kind()`.
  `elementField()` is deleted; `modifyTarget` reads `kind().field()`. `removeAttachment()` becomes
  a private method of the base class that calls `element().removeAttachment(kind())`, and the
  three overrides are deleted. Each controller's `read()` stays, because each reads a different
  payload.
- `FermataAction.MODIFIED_FIELDS` is `EnumSet.of(AttachmentKind.FERMATA.field())`, and
  `DynamicMarkingAction.MODIFIED_FIELDS` is `EnumSet.of(AttachmentKind.DYNAMIC.field())`.
- `MusicEditOperations.stripInteriorPointDynamics` passes `AttachmentKind.DYNAMIC.field()`.

### 3. Rename `ElementField.DYNAMIC_ATTACHMENT` to `DYNAMIC`

**Decision: accepted as proposed.**

**Finding.** See the last paragraph of *The map from a kind to its `ElementField`*.

**Proposed structure.** `ElementField.DYNAMIC`, to match `AttachmentKind.DYNAMIC` and the four
other attachment fields.

### 4. Delete the null-glyph guard in `FormatMigrator`

**Decision: accepted. The guard goes with the map (item 5).**

**Finding.** See *`FormatMigrator`*. The guard at `io/FormatMigrator.java:53` has no producer.

**Proposed structure.** The guard is deleted. If item 5 is accepted, it goes with the map.

### 5. `FormatMigrator` asks `DynamicType.fromSymbol`

**Decision: accepted as proposed.**

**Finding.** See *`FormatMigrator`*. `buildDynamicSymbolMap` is a second copy of
`DynamicType.fromSymbol`.

**Proposed structure.** `migrateAnnotationDynamic` calls
`DynamicType.fromSymbol(annotation.text())`, and `buildDynamicSymbolMap` and the map parameter are
deleted. With item 6, `DynamicType.getSymbol` then has no caller and is deleted; `fromSymbol`
reads the field.

### 6. Delete `DynamicAttachment.getSymbol`

**Decision: accepted as proposed.**

**Finding.** It has no caller (`dom/DynamicAttachment.java:103`).

**Proposed structure.** Deleted.

### 7. `NOTE_SCALE` and `QUARTER_NOTE_HEIGHT_SS` move to `MetronomeContent`

**Decision: accepted as proposed.**

**Finding.** See *`MetronomeAttachment`*.

**Proposed structure.** Both constants move to `layout/MetronomeContent`, which owns how a
metronome mark is measured. `NOTE_SCALE` stays public, because `MetronomeRenderer` derives its
font from it. `MetronomeAttachment` then holds no member, and stays as the sealed group that
step 2 kept (item 6 of `findings-1-2.md`).

### 8. The false comment and the unused import in `MetronomeAttachment`

**Decision: accepted. The comment goes with the constant (item 7).**

**Finding.** See the two defects under *`MetronomeAttachment`*.

**Proposed structure.** The comment is deleted, and the import is deleted. If item 7 is
accepted, the comment goes with the constant.

### 9. Who measures a dynamic's glyph

**Decision: B, layout owns them.** Item 7 moves the metronome constants because only `layout` reads them, and the same rule applies here. One `layout` accessor gives the dynamic's glyph box, and the Javadoc reasons (ink against advance, the shared baseline) move with the code.

**Finding.** See *Measurements of a dynamic's glyph*.

**The question this turns on.** Is a glyph measurement a fact about the dynamic's type, or a
fact that layout computes?

- **A — `DynamicType` owns them.** `DynamicType` gets `inkWidthSs()`, `heightSs()`,
  `advanceWidthSs()`, `leftSideBearingSs()` and `contentBottomSs()`, each a function of its glyph.
  `DynamicAttachment.intrinsicHeightSs()` returns `type.heightSs()`. The four other members of
  `DynamicAttachment` are deleted, and each layout reader writes `dynamic.getType().x()`.
  `FermataAttachment.intrinsicWidthSs` stays, because a fermata has no type.
- **B — layout owns them.** `DynamicAttachment` keeps `intrinsicHeightSs()` for `IntrinsicHeight`
  and loses the other four. `HairpinEndpoints` and `StructuralStacker` read the box from
  `SMuFLMetadata` for `dynamic.getType().getGlyph()`. `FermataAttachment.intrinsicWidthSs` moves to
  `NoteAttachedStacker` on the same terms. This differs from `ArticulationInk`, which measures in
  `dom`.

### 10. `ReadAnnotation` holds the blank-text drop once

**Decision: accepted, with a nullable text parameter**, because `words.getValue()` can be null in `MeasureMapper`. The factory is named as a partial conversion, not `of`.

**Finding.** See *The blank-text drop in the two readers*.

**Proposed structure.** `ReadAnnotation` gets
`static @Nullable ReadAnnotation of(String text, Annotation.Alignment alignment, Direction placement, double userYOffsetSs)`.
It logs the corrupt-document warning and returns null when `Annotation.hasText(text)` is false,
and otherwise returns the pair. `MeasureMapper.annotationOf` and `AnnotationReader.build` each
call it, and their own check and log are deleted. The null return keeps the readers' "drop and
continue" behavior.

### 11. `FermataAttachment.heldDuration` stays an instance method

**Decision: accepted. No change.**

**Finding.** See *`FermataAttachment.heldDuration`*.

**Proposed structure.** No change. The rule "a fermata holds the note for half again its written
length" is the fermata's, and an instance method makes the rule reachable only through a fermata
that an element holds. A static method would let a caller apply it to a note with no fermata.
