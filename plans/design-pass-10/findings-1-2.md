# Design pass 10 — findings for steps 1 and 2

Target: the attachment types in `dom` — `Attachment`, `AttachmentRemoval`, `Annotation`,
`AnnotationAttachment`, `BeatChangeAttachment`, `DynamicAttachment`, `FermataAttachment`,
`MetronomeAttachment`, `TempoChangeAttachment`.

## What it found

### The hierarchy

- `Attachment` (`Attachment.java:30`) is `abstract sealed` under `LineElement`, implements
  `LineContent`, and permits `FermataAttachment`, `DynamicAttachment`, `AnnotationAttachment`
  and `MetronomeAttachment`. `MetronomeAttachment` (`MetronomeAttachment.java:30`) is
  `abstract sealed` and permits `TempoChangeAttachment` and `BeatChangeAttachment`. So an element
  can carry five concrete kinds.
- `Attachment` holds one field, `owner` (`@Nullable StaffElement`). `LineElement` holds the
  hand-placed offsets `userXOffsetSs` and `userYOffsetSs`. `Attachment.copy` is final, copies the
  offsets through `LineElement.copyBaseStateFrom`, and leaves `owner` null.
- What each kind carries:

  | Kind | Payload | Mutable payload | Measures itself |
  |---|---|---|---|
  | `FermataAttachment` | none | — | glyph box of `FERMATA_ABOVE`, cached in static fields |
  | `DynamicAttachment` | `DynamicType` (final) | no | glyph box, advance width, side bearing, bottom of its `DynamicType`'s glyph |
  | `AnnotationAttachment` | `Annotation` | yes, `setAnnotation` | text width and height for a `Font` it is given |
  | `TempoChangeAttachment` | `Tempo` (record) | yes, `setTempo` | no |
  | `BeatChangeAttachment` | `BeatChange` (record) | yes, `setBeatChange` | no |

- `Annotation` (`Annotation.java:38`) is a record of `String text`, `LeftCenterRight alignment`
  and `AboveBelow placement`. The two enums are `org.audiveris.proxymusic` types, the generated
  MusicXML binding. `Annotation` is the only file in `dom` that imports proxymusic.
- `MetronomeAttachment` has no instance members. It holds two public constants, `NOTE_SCALE` and
  `QUARTER_NOTE_HEIGHT_SS`. No `dom` code reads either. `layout/MetronomeContent` and
  `ui/renderer/MetronomeRenderer` read them.
- `AttachmentRemoval` (`AttachmentRemoval.java:28`) is a final class with a private constructor
  and three static methods: `removeTempoChange`, `removeBeatChange`, `removeAnnotation`. Each
  body is the same: find the attachment of one class on the element, and remove it if found.
  `FermataAttachment.removeFermata` (`FermataAttachment.java:56`) is a fourth copy of that body.
  `FermataAttachment.addFermata` (`:50`) is a static factory on the kind that adds a fermata to an
  element when it carries none.

### The invariant no type carries: at most one attachment of each kind

`StaffElement` holds `List<Attachment> attachments` (`StaffElement.java:52`).
`StaffElement.addAttachment` (`:229`) states as a precondition that the element does not already
carry an attachment of that class, and that "no interior caller checks it". Every add site
checks or works around the precondition by hand:

| Add site | What it does first |
|---|---|
| `DocumentValidation.attachUnique` (`io/DocumentValidation.java:45`) | finds; throws for corrupt input. All five reader sites go through it. |
| `FermataAttachment.addFermata` (`FermataAttachment.java:51`) | finds; adds only when absent |
| `FormatMigrator.migrateAnnotationDynamic` (`io/FormatMigrator.java:79`) | finds; adds only when absent |
| `AnnotationController.commit` (`ui/dialog/AnnotationController.java:70`) | finds; sets the payload on the existing one, else adds |
| `TempoChangeController.commit` (`ui/dialog/TempoChangeController.java:72`) | same shape |
| `BeatChangeController.commit` (`ui/dialog/BeatChangeController.java:68`) | same shape |
| `DynamicMarkingAction.applyToElement` (`ui/action/DynamicMarkingAction.java:101`) | finds; removes the existing one, then adds a new one |
| `StaffElement.copyStateFrom` and `applyConversionFrom` (`StaffElement.java:141`, `:104`) | copies from a source that already holds the invariant |

So the precondition's Javadoc is false: two interior callers check it. The three controllers and
the dynamic action each work around it in a different way.

Two edits of an existing attachment behave differently:

- The three dialogs replace the payload in place, so the hand-placed offset stays.
- `DynamicMarkingAction` replaces the whole attachment, so changing `p` to `f` drops the offset.

### Tempo change and beat change on one element

One element can carry both a `TempoChangeAttachment` and a `BeatChangeAttachment`.
`TempoResolver.beatDefinedAt` (`dom/TempoResolver.java:64`) states the precedence when both are
present: the beat change wins. `SystemStacker` stacks each one separately
(`layout/stacking/SystemStacker.java:138`, `:152`).

### Every `@Nullable`

| Site | Producers of null | Answer |
|---|---|---|
| `Attachment.owner` field and `owner()` (`Attachment.java:33`, `:38`) | a copy between `Attachment.copy` and `addAttachment` (only `StaffElement.copyStateFrom` and `applyConversionFrom` call `copy`, and both add at once); an attachment after `removeAttachment` or `clearAttachments`; an attachment a selection holds after an edit removed it | see item 3 |
| `Attachment.setOwner(@Nullable)` (`:46`) | `StaffElement.removeAttachment` and `clearAttachments` pass null | follows `owner` |
| `Attachment.getParentLine()` (`:53`) | null owner, or an owner in no line | follows `owner` |
| `DynamicType.fromSymbol` (`DynamicAttachment.java:63`) | a MusicXML dynamic this application does not support, such as `<sfz/>` | honestly partial |
| `StaffElement.findAttachment` (`StaffElement.java:252`) | an element that carries none of that class | honestly partial |

The four readers of `owner()`:

- `DecorationLayouts` constructor (`layout/DecorationLayouts.java:73`) checks `owner() != null`.
  Every attachment in a layout comes from a live element's own list, so this check rejects
  nothing.
- `ScoreViewController.deleteAttachment` (`ui/component/ScoreViewController.java:969`),
  `AttachmentDialogController.edit` (`ui/dialog/AttachmentDialogController.java:132`) and
  `LineSelectionHandler.markableElementOf` (`ui/component/score/LineSelectionHandler.java:277`)
  each take the attachment from a `HitTarget.Attachment` in the selection.
  `SelectionCoordinator` (`ui/selection/SelectionCoordinator.java:334`) drops a target that
  `isLiveOn` says is no longer on the line. `HitTarget.Attachment.isLiveOn`
  (`hit/HitTarget.java:160`) is the one production reader of `getParentLine`.

`Articulation` has the same `owner` back-pointer and the same `isLiveOn` route
(`hit/HitTarget.java:146`).

### Every guard

| Guard | Callers that produce the rejected value |
|---|---|
| `Annotation` compact constructor logs a warning for blank text (`Annotation.java:46`) | none. `MeasureMapper.annotationOf` (`io/musicxml/MeasureMapper.java:715`) and `AnnotationIO.AnnotationReader.build` (`io/AnnotationIO.java:141`) drop blank text before they construct. `AnnotationDialog.gather` reads an `OtherValueComboBox` with `EmptyChoice.WITHHELD`, whose values are never `""`; the "Other…" prompt accepts only non-blank text (`OtherValueController.validate`, `commit`); and the resource file it loads skips blank lines (`OtherValueComboBox.addValuesFromFile`). |
| `FermataAttachment.addFermata` skips when a fermata is present (`FermataAttachment.java:51`) | `FermataAction.applyToElement` with `Toggle.APPLY` on a note that already has one; the toggle can apply to a selection where some notes have one |
| `AttachmentRemoval.remove*` and `removeFermata` skip when absent | `ScoreViewController.deleteAttachment` always has one (it holds the attachment); the dialog Remove buttons act on an element that the controller read the attachment from; `FermataAction` with `Toggle.REMOVE` over a mixed selection can reach an absent fermata |
| `StaffElement.removeAttachment` ignores an attachment it does not hold (`StaffElement.java:235`) | none. Every caller passes an attachment that it found on the same element by kind: `AttachmentRemoval`, `FermataAttachment.removeFermata`, `FormatMigrator.migrateAnnotationDynamic`, `MusicEditOperations.stripInteriorPointDynamics`, `DynamicMarkingAction.applyToElement`, `ScoreViewController.deleteAttachment` |
| `FormatMigrator.buildDynamicSymbolMap` skips a type whose `getGlyph()` is null (`io/FormatMigrator.java:52`) | none: `DynamicType.glyph` is a final non-null field set from every constant |

### Methods whose callers rely on a promise the design does not enforce

- `StaffElement.playedDuration` with `FermataAttachment.heldDuration`: a fermata holds the note
  for half again its written length, truncated. `midi/LineTrackBuilder.getElementDurationWithTuplet`
  (`:58`, `:68`) relies on it. `TupletValidator.SpanMeasure.add` (`dom/TupletValidator.java:392`)
  reads only whether a fermata is present.
- `Attachment.copy`: the copy keeps the offsets. `StaffElement.copyStateFrom` relies on it for
  undo and redo, which restore a note in place.
- `TempoResolver.beatDefinedAt`: the precedence of a beat change over a tempo change on one
  element. That is row 11's member.

### Dead and false

- `DynamicAttachment.getSymbol()` (`DynamicAttachment.java:97`) has no caller in either tree.
- The comment on `MetronomeAttachment.NOTE_SCALE` (`MetronomeAttachment.java:34`) says it mirrors
  `SongScribe.score.tempo.note.scale` in `FlatLaf.properties`. No such key exists in
  `src/main/resources/songscribe/FlatLaf.properties`.
- `AnnotationAttachment` and `MetronomeAttachment` import `org.jspecify.annotations.Nullable` and
  do not use it.
- `AnnotationAttachment.computeContentHeightSs(Font)` does not read the annotation: the height is
  the font's line height.

### Annotation placement is stored and never drawn

`Annotation.placement` has two production readers: `AnnotationDialog.populateControls`
(`ui/dialog/AnnotationDialog.java:146`), and `DirectionBuilder.buildElementAnnotationDirection`
(`io/musicxml/DirectionBuilder.java:262`), which writes it to the file. No layout or rendering
code reads it. `SystemStacker.stackAnnotations` stacks every annotation with
`new StaffAnchor(Direction.UP, …)` (`layout/stacking/SystemStacker.java:198`). So the user can
choose "below staff" in the annotation dialog, the file keeps it, and the score draws the
annotation above the staff.

### Kinds listed by hand outside the target

A sixth kind would be caught by the compiler at each exhaustive `switch` over `Attachment`:
`ScoreViewController.deleteAttachment` (`:976`), `AttachmentDialogController.edit` (`:140`),
`OpNames.removeAttachmentLabel` (`undo/OpNames.java:176`), and the two-arm switch over
`MetronomeAttachment` in `SystemStacker.stackMetronomeAttachment` (`:210`).
It would be omitted silently at the two hand-written lists:

- `HitRegionBuilder.addAttachments` (`layout/HitRegionBuilder.java:177`–`181`) names each class;
- `LineRenderer.renderAttachments` (`ui/component/score/LineRenderer.java:390`–`417`) asks for
  each class in turn.

The map from kind to `ElementField` exists only inside `ScoreViewController.deleteAttachment`
(`:976`–`991`), and again in each action's `modifiedFields` and each controller's commit.

### Guides

- `guides/subsystems/song-tempo.md` lists `TempoChangeAttachment` as a member of the song tempo
  subsystem.
- `guides/conventions/dialogs.md` names `AttachmentDialogController<T>` and
  `AnnotationController` as the pattern for a generic controller family.
- No guide covers attachments as a subsystem.

### Tests

Target tests (35 passing at `b8e00fce`):

| Class | Cases | Covers |
|---|---|---|
| `dom/AttachmentCopyTest` | 16: three parameterized tests over the five kinds, and one table-coverage test | `Attachment.copy` keeps the offsets, keeps the kind, and leaves the copy on no element |
| `dom/FermataDurationTest` | 19: one row per `NoteValue` × `Dots`, and a size check on the table | `StaffElement.playedDuration` with a fermata |

Tests outside the target that call a target member:

| Class | Member it calls | Owning row |
|---|---|---|
| `dom/LineTest` (`:353`–`376`) | `Attachment.getParentLine` | 6 |
| `dom/ElementCopyIsDeepTest` | `AnnotationAttachment` as part of a deep copy | 5 |
| `ui/dialog/AttachmentDialogControllerTest` | the three dialog payload kinds | 23 |
| `io/musicxml/MusicXmlAnnotationTest` | `Annotation`, `AnnotationAttachment` | 16 |
| `io/AnnotationIOTest` | `Annotation.DEFAULT_ALIGNMENT` | 17 |
| `dom/TupletTest`, `dom/TupletValidatorTest`, `layout/HairpinEndpointsTest`, `ui/clipboard/PasteSpanReconciliationTest` | constructors and `addFermata`, as arrangement only | 7, 18, 21 |

## What needs deciding

### 1. One attachment of each kind, carried by `StaffElement`

**Decision: the hand-placed position stays, for every kind. This pass makes the change.**

- A kind is an `AttachmentKind<T>`: a final class with a private constructor and one constant for
  each of the five concrete classes. `Attachment.kind()` is abstract, so a new subclass does not
  compile until it names its kind.
- `StaffElement` is the one route: `putAttachment`, `removeAttachment(AttachmentKind)`,
  `findAttachment(AttachmentKind)` and `getAttachments`. The store, `Attachments`, is
  package-private. Neither write returns a value, because no caller reads one.
- `NoteElement` holds its articulations the same way, keyed by `ArticulationType`, with
  `putArticulation` and `removeArticulation(ArticulationType)`.
- The put operation copies the replaced attachment's offsets onto the new one.
- `setAnnotation`, `setTempo` and `setBeatChange` are deleted, so the payload of every kind is
  final. Each of the three dialog controllers makes one put.
- `DynamicMarkingAction` removes the dynamic when the toggle is `Toggle.REMOVE`, and otherwise
  puts the new dynamic, as `FermataAction` does. So a change from `p` to `f` keeps the dragged
  offset, and applying `p` to a mixed selection keeps the `p` that a note already holds.
  **That is a change of behavior from today.** `ArticulationAction` takes the same form.
- `FormatMigrator.migrateAnnotationDynamic` keeps its find, and puts only when the note holds no
  dynamic. A bare put there lets the migrated dynamic replace the one that the note holds.
- `DocumentValidation.attachUnique` keeps its find-and-throw, because corrupt input is a real
  producer.
- `StaffElement.copyStateFrom` clears the attachments before it puts the copies, and
  `applyConversionFrom` puts onto a new element that holds none. So on both routes the put
  replaces nothing, and each copy keeps its own offsets from `Attachment.copy`.

A put stores a new instance, so after a dialog edit the element holds a different instance of
that kind. Item 3 makes the selection follow the kind, not the instance, so the selection stays
on the edited attachment.

**Finding.** The invariant "at most one attachment of each concrete kind" is a precondition on
`StaffElement.addAttachment`. Nine add sites keep it by hand, in four different ways (see the
table above). `StaffElement` is row 5's, which is complete.

**Proposed structure.** `StaffElement` holds its attachments in a type that has one place for
each kind, so a second attachment of one kind cannot be stored. The write operation on it puts
an attachment in its kind's place and returns the one it replaced, or null. `findAttachment`
stays as the lookup. `addAttachment` with its precondition goes. `DocumentValidation.attachUnique`
keeps its find-and-throw, because corrupt input is a real producer.

**The question this turns on.** When the user changes an existing attachment's value, does its
hand-placed position stay?

- **If it stays, for every kind:** the put operation copies the replaced attachment's offsets onto
  the new one. Then `setAnnotation`, `setTempo` and `setBeatChange` go, the three controllers
  each make one put, and changing a dynamic from `p` to `f` keeps its offset, which is a change
  from today.
- **If it stays for the three dialog kinds and not for a dynamic:** that is today's behavior. The
  put operation does not copy offsets, and the three setters stay as the edit-in-place route.
  The difference between the two routes then needs a stated reason on each.
- **If it never stays:** the setters go, and editing an annotation, a tempo or a beat change
  through its dialog drops a dragged position, which is a change from today.

### 2. Dissolve `AttachmentRemoval`

**Decision: accepted.** Removal by kind is `StaffElement.removeAttachment(AttachmentKind)`. It
has no effect when the element holds none of that kind, which `FermataAction` with
`Toggle.REMOVE` over a mixed selection reaches. Removal by instance,
`StaffElement.removeAttachment`, is deleted. Every caller of it passes an attachment that it
found on the same element by kind: `AttachmentRemoval`, `FermataAttachment.removeFermata`,
`FormatMigrator.migrateAnnotationDynamic`, `MusicEditOperations.stripInteriorPointDynamics`,
`DynamicMarkingAction.applyToElement`, and the dynamic arm of
`ScoreViewController.deleteAttachment`. Each removes by kind. So the guard in
`removeAttachment` that ignores an attachment the element does not hold has no producer, and it
goes with the method.

Because item 1 keeps the offsets, and item 3 makes the selection follow the kind,
`FermataAttachment.addFermata` becomes the put with no change of behavior.
`ScoreViewController.deleteAttachment` takes the owner element and the kind from the
`HitTarget.Attachment` and removes by kind, for every kind.

**Finding.** `AttachmentRemoval` is not a concept. It is three copies of one body, with a fourth
in `FermataAttachment.removeFermata`. `ScoreViewController.deleteAttachment` holds the attachment
itself, and still removes four kinds by class and the fifth by instance (`:978`–`991`).

**Proposed structure.** Removal by kind is one operation on the element's attachments. Item 1's
type is where it goes if item 1 is accepted; otherwise it goes on `StaffElement` beside
`findAttachment`. `AttachmentRemoval` and `FermataAttachment.removeFermata` are deleted, and
`FermataAttachment.addFermata` becomes item 1's put. `ScoreViewController.deleteAttachment`
removes the attachment it holds, for every kind.

### 3. The `owner` back-pointer

**Decision: B, and `Articulation` is included.** Neither `Attachment.getParentLine` nor
`Articulation.getParentLine` overrides a supertype method (`LineElement` and `LineContent`
declare none), so no generic code reaches them. Their only production readers are the two
`isLiveOn` methods in `HitTarget`. `owner` is a nullable two-way link that only the element
writes, and every reader can get the element from the place it got the decoration from.

- `HitTarget.Attachment` holds the owner element and the attachment's kind (its class). Item 1
  makes the pair name at most one attachment. `isLiveOn` asks whether the element is on the line
  and holds an attachment of that kind. A reader gets the attachment from the element's lookup,
  which a live target finds. So a selection stays on an attachment that a put replaced: after a
  dialog edit, and after an undo or a redo, which put copies through `copyStateFrom`.
- `HitTarget.Articulation` holds the owner note and the articulation's `ArticulationType`.
  `isLiveOn` asks whether the note is on the line and holds an articulation of that type. So an
  articulation selection, like an attachment selection, stays after an undo or a redo.
- After every change, `SelectionCoordinator.revalidate` clears a selected target that is not
  live, with no test of which line the change touched. It is the one place that keeps the
  selection consistent, and `ActionReflector` only sets the toolbar. So a reader of either target
  holds a live one, and `AttachmentDialogController.edit` and
  `ScoreViewController.deleteSelectedTarget` state that as a precondition and do not check it.
- `HitRegionBuilder.build` holds the line. `addAttachments` walks the line's elements and the
  attachments each one holds, gets each attachment's layout from
  `DecorationLayouts.getDecorationLayout`, and builds the target from the element and the kind.
  `addArticulations` walks the articulations the same way. This also deletes the hand-written
  list of classes in `addAttachments` (`layout/HitRegionBuilder.java:177`–`181`).
- `DynamicMarkingRenderer` and `FermataRenderer` get the attachment from the element they draw,
  and its layout from `getDecorationLayout`. So `DecorationLayouts.findAttachmentDecorationLayout`
  and `layoutsByOwnerAndAttachmentType` are deleted, and with them the only layout reader of
  `owner()`.
- The renderers that build a `HitTarget.Attachment` to choose a color build it from the element
  and the kind.
- `ScoreViewController.deleteAttachment` (`:969`) and `deleteSelectedTarget` (`:921`),
  `AttachmentDialogController.edit` (`:132`) and `LineSelectionHandler.markableElementOf`
  (`:277`) get the owner element from the hit target.
- `Attachment.owner`, `setOwner` and `getParentLine`, and the same three members of
  `Articulation`, are deleted. The tests that assert them go with them:
  `AttachmentCopyTest.testACopyIsOnNoElementUntilOneAddsIt` (`:126`) and the attachment
  assertions of `LineTest` (`:360`, `:375`).

**Finding.** `Attachment.owner` is null for a detached attachment. Only `StaffElement` writes it,
to keep it in step with its own list. Three of the four readers take the attachment from a
selection, and the fourth (`DecorationLayouts`) checks for a null that cannot occur.

**Option A — keep it, as honestly partial.** A detached attachment exists: a removed one that a
selection still holds. The `DecorationLayouts` check goes, as a dead guard (step 3).
No real downside.

**Option B — delete the back-pointer.** `HitTarget.Attachment` carries the owner element with the
attachment. `DecorationLayouts` keys an attachment's layout by the element that the stacker
already holds when it stacks it. `Attachment.owner`, `setOwner` and `getParentLine` go, and
`isLiveOn` asks whether the element is on the line and still carries this attachment. This needs
`HitRegionBuilder.addAttachmentsOfType` to get the owner from the layout result, which today
keys a decoration layout by the attachment alone (`layout/HitRegionBuilder.java:189`).

`Articulation` (row 5) has the same back-pointer and the same `isLiveOn` route.

### 4. Who owns "annotation text is not blank"

**Decision: `Annotation` owns it.** Step 3 decides its form.

**Finding.** No producer gives blank text (see *Every guard*), and `Annotation`'s constructor only
logs. The invariant belongs to `Annotation`. Step 3 decides its form: a non-blank text type, as
row 9 made `SyllableText`, or a constructor that throws.

### 5. Annotation placement and alignment are typed by the MusicXML binding

**Decision: `dom` owns both, and placement reuses `Direction`.** The layout code already uses
`Direction` for the side of the staff: `StaffAnchor` and `AlignedSide` hold one, and
`guides/concepts/line-layout.md` names `Direction` as the model of the direction away from the
staff. `Direction`'s Javadoc names only a stem, a tie's curve and a tuplet bracket, so its
Javadoc is widened to state the side of the staff that a mark is on. Alignment is a nested enum,
`Annotation.Alignment`, with `LEFT`, `CENTER` and `RIGHT`, because only an annotation has one.
`DirectionBuilder` and `MeasureMapper` convert to and from proxymusic. `AnnotationIO` converts
from its own strings. After this change, no file in `dom` imports proxymusic.

**Finding.** `Annotation.alignment` is `org.audiveris.proxymusic.LeftCenterRight` and
`Annotation.placement` is `org.audiveris.proxymusic.AboveBelow`. The document model takes two of
its types from a file format's generated classes. Every reader of an annotation's alignment or
placement — `SystemStacker`, `AnnotationDialog`, `AnnotationIO` — then depends on proxymusic, and
a change to the binding changes the model.

**Proposed structure.** `dom` owns both concepts. The MusicXML builder and mapper convert at the
boundary. The legacy reader converts from its own strings.

**The question this turns on.** Does placement reuse `Direction` (`UP`, `DOWN`), which `dom`
already has for a stem, a tie's curve and a tuplet bracket?

- **If it reuses `Direction`:** no new type for placement. `SystemStacker` already stacks an
  annotation with a `Direction` in its `StaffAnchor`
  (`layout/stacking/SystemStacker.java:198`), which item 7 would read from the annotation.
- **If it does not:** `dom` gets a placement enum of its own, `ABOVE` and `BELOW`.

Alignment has no existing `dom` type, so it gets one with `LEFT`, `CENTER` and `RIGHT`.

### 6. What varies, and what is not abstracted

**Decision: the three absences are accepted, and the hierarchy does not change.**

**What varies** is the payload and the way each kind measures itself (table above). The sealed
hierarchy is shaped around that, and the exhaustive switches outside `dom` depend on it. I
propose no change to the hierarchy.

**Not abstracted, on purpose:**

- No common payload type over the five kinds. A fermata has none, and the other four have
  nothing in common to put in it.
- `MetronomeAttachment` stays as a sealed group. `SystemStacker.stackMetronomeAttachment` takes
  it as a parameter and switches over its two kinds, and `MetronomeRenderer.renderAttachment`
  takes it as a parameter. Its two constants are a placement question for step 3 (see the
  record).
- `DynamicType` stays nested in `DynamicAttachment`.

### 7. Defect: an annotation placed below the staff is drawn above it

**Decision: a below-staff annotation sits below the lyrics.** It stacks downward from the bottom
of the line's lyric band, clear of the other below-staff annotations of the line, and the line's
height includes it.

**Finding.** See *Annotation placement is stored and never drawn*. This is a defect, so it is
fixed in this pass. `SystemStacker` is row 18's.

**What is below the staff today.** Dynamics and hairpins are not below the staff:
`StructuralStacker.DYNAMIC_SIDE` (`layout/stacking/StructuralStacker.java:87`) holds
`Direction.UP`. Only the note-attached layer places marks below the staff: note heads, stems,
downward ties and below-staff articulations. Each one writes its outer edge to
`StackingContext.updateBotContentExtentSs`. `VerticalStackingCalculator.calculate` sets
`contentBelowStaffSs` from `getBotContentExtentSs`, and the lyrics clear that extent. Every line
reserves a lyric band one row deep below that extent, also with no lyrics
(`LayoutResult.lyricsBandHeightSs`), and the line's height ends at the bottom of the band
(`LayoutResult.belowMidlineSs`).

**The shape of the fix.**

- `SystemStacker.stackAnnotations` reads the placement from the annotation (item 5). It builds
  its `StaffAnchor` with that `Direction`, in place of the fixed `Direction.UP`
  (`layout/stacking/SystemStacker.java:198`).
- The distance from the staff to the bottom of the lyric band has one owner, which
  `LayoutResult` and `VerticalStackingCalculator` both read. `calculate` computes
  `contentBelowStaffSs` before the system layer runs; its only source is the note-attached layer.
- A below-staff annotation stacks downward from the bottom of the band, clear of the other
  below-staff annotations. The band is already clear of every mark below the staff.
- `LayoutResult` records the depth of the below-staff annotations, taken at stack time before the
  manual offsets, and `belowMidlineSs` adds it. So the next line clears the annotation.

A score that holds an annotation with a below-staff placement draws differently after this fix:
the annotation moves below the lyrics, and the next line moves down.
