# Design pass 10 — step 2 execution plan

Rules for every phase:

- Work in `/Users/aparajita/Developer/projects/SongScribe-worktrees/design-pass-10`.
- Read `.claude/rules/ide.md` and follow it for all Java exploration and refactoring.
- Read `.claude/rules/java.md` before you write Java.
- Do not commit, stage for a commit, or run `/commit`.
- Do not compile or run tests before phase 5.
- End the phase with one snapshot, in one Bash call, with `N` set to the phase number:

  ```bash
  git add -A && git stash store -m "design pass 10: step 2 phase N" "$(git stash create)"
  ```

## Status Dashboard

| Phase | Description | Status | Sub-plan |
|-------|-------------|--------|----------|
| 1 | [The new shapes in dom and hit](#-phase-1-the-new-shapes-in-dom-and-hit) | ✅ Complete | — |
| 2 | [A below-staff annotation goes below the lyrics](#-phase-2-a-below-staff-annotation-goes-below-the-lyrics) | ✅ Complete | — |
| 3 | [Apply the new shapes at every call site](#-phase-3-apply-the-new-shapes-at-every-call-site) | ✅ Complete | — |
| 4 | [Tests for the new contracts](#-phase-4-tests-for-the-new-contracts) | ✅ Complete | — |
| 5 | [Gate](#-phase-5-gate) | ✅ Complete | — |
| 6 | [E2E verification](#-phase-6-e2e-verification) | ✅ Complete | — |
| 7 | [Spacing of below-staff annotations](#-phase-7-spacing-of-below-staff-annotations) | ✅ Complete | — |

## ✅ Phase 1: The new shapes in dom and hit

**Status:** Complete  <br>
**Recommended model/effort:** Opus, medium — new types and the contracts that callers rely on

This phase writes the new types, their contracts and the storage of `StaffElement` and
`NoteElement`, and deletes the `owner` back-pointer of `Attachment` and `Articulation`. After this
phase, an element holds at most one attachment of each kind and a note at most one articulation of
each `ArticulationType`, and the types carry both bounds: no method has either bound as a
precondition. No attachment and no articulation records the element that holds it. Phase 3
updates every caller outside `dom` and `hit`. The tree does not compile at the end of this phase.

Read first: `guides/conventions/contracts.md`, `guides/conventions/null-handling.md`,
`guides/subsystems/selection.md`, `guides/concepts/selection.md`, `guides/subsystems/undo.md`.

### Tasks

1. Write `songscribe.dom.AttachmentKind<T extends Attachment>`, a final class:
   - a private constructor that takes the `Class<T>` of one concrete attachment class;
   - five public constants: `FERMATA` (`AttachmentKind<FermataAttachment>`), `DYNAMIC`,
     `ANNOTATION`, `TEMPO_CHANGE` and `BEAT_CHANGE`, each typed by its class;
   - a package-private `T cast(Attachment attachment)`.

   It has no list of its constants: no production code reads one.

   Its Javadoc states the purpose: the one name of a kind of attachment, of which an element
   holds at most one. It also states why it is a class with constants and not an enum: a Java
   enum cannot be generic, and `StaffElement.findAttachment` returns the attachment typed by its
   kind.
2. In `songscribe.dom.Attachment`, declare `public abstract AttachmentKind<?> kind()`. In each of
   the five concrete subclasses, implement it with a covariant return of its own constant
   (`FermataAttachment.kind()` returns `AttachmentKind<FermataAttachment>`).
3. Write `songscribe.dom.Attachments`, a package-private final class that holds one element's
   attachments in a `LinkedHashMap<AttachmentKind<?>, Attachment>` keyed by `kind()`, in
   insertion order. Its members, all package-private:
   - `void put(Attachment attachment)` — stores `attachment` in its kind's place. When the place
     held an attachment, it first copies that attachment's offsets onto `attachment` with
     `LineElement.copyBaseStateFrom`.
   - `void remove(AttachmentKind<?> kind)` — no effect when the place is empty.
   - `<T extends Attachment> @Nullable T find(AttachmentKind<T> kind)`.
   - `List<Attachment> view()` — read-only, in insertion order.
   - `void replaceWithCopiesOf(Attachments source)` — empties this store, then stores
     `Attachment.copy()` of each of `source`'s attachments. Each copy keeps its own offsets,
     because every place is empty when the copy goes in.
4. Write `songscribe.dom.Articulations`, a package-private final class with the same five members
   for articulations, keyed by `Articulation.getType()` in a `LinkedHashMap<ArticulationType,
   Articulation>`. Keep insertion order: `io/musicxml/NoteBuilder.buildNotations` writes the
   articulations in the order of `getArticulations()`. Its `put` copies the replaced articulation's offsets with
   `LineElement.copyBaseStateFrom`, as `Attachments.put` does.
5. In `songscribe.dom.StaffElement`:
   - Replace the field `List<Attachment> attachments` with a final `Attachments attachments`.
   - Add `public void putAttachment(Attachment attachment)` with a full contract:
     - afterwards, `findAttachment(attachment.kind())` returns `attachment`;
     - when the element held an attachment of that kind, `attachment` takes its two hand-placed
       offsets (`LineElement.getUserXOffsetSs`, `getUserYOffsetSs`), and the element no longer
       holds the replaced one;
     - the mutation contract of `putLyric`: production callers call it inside a
       `Line.modifyElement` bracket.

     The dialog controllers, `DynamicMarkingAction` and `FermataAction` rely on the offset
     clause to keep a dragged position when the user changes a value.
   - Add `public void removeAttachment(AttachmentKind<?> kind)`: no effect when the element holds
     none of that kind. Same mutation contract.
   - Change `findAttachment` to `<T extends Attachment> @Nullable T findAttachment(AttachmentKind<T>
     kind)`, delegating to `Attachments.find`.
   - Keep `getAttachments()`, returning `Attachments.view()`.
   - Make `copyStateFrom` and `applyConversionFrom` call `replaceWithCopiesOf`.
   - Delete `addAttachment`, `removeAttachment(Attachment)`, `clearAttachments` and
     `parentLineOf`.
   - Rewrite the class Javadoc: the bound of one attachment of each kind is an invariant that
     `Attachments` keeps, and no method has it as a precondition.
6. In `songscribe.dom.NoteElement`:
   - Replace the field `List<Articulation> articulations` with a final `Articulations
     articulations`.
   - Add `public void putArticulation(Articulation articulation)`, with the contract of
     `putAttachment` stated for an `ArticulationType`.
   - Replace `removeArticulation(Articulation)` with `public void removeArticulation(
     ArticulationType type)`: no effect when the note holds none of that type.
   - Keep `findArticulation`, `hasArticulation`, `getArticulations` and `clearArticulations`,
     each delegating to `Articulations`.
   - Make `copyArticulationsFrom` call `replaceWithCopiesOf`.
   - Delete `addArticulation`.
7. In `songscribe.hit.HitTarget`, change `record Attachment` to
   `record Attachment(StaffElement element, AttachmentKind<?> kind)`:
   - `isLiveOn(line)` answers whether `element.getParentLine() == line` and
     `element.findAttachment(kind) != null`.
   - Add the static factory `of(StaffElement element, songscribe.dom.Attachment attachment)`,
     which takes the kind from `attachment.kind()`.
   - Add `songscribe.dom.Attachment requireAttachment()`, named in the project's `requireXxx`
     form (`guides/conventions/null-handling.md`). Write its contract before its body. Its
     precondition: the target is live. It fails with `RuntimeError.exit` when the element holds
     none of that kind. Every reader holds a live target: a double-click reads the line's current
     hit registry, which `LineComponent.requireLayoutResult` rebuilds after each change, and
     after each change `SelectionCoordinator.revalidate` (phase 3) clears a selected target that
     `isLiveOn` rejects.
   - Equality is by element identity and kind, so a selection stays on an attachment that a put
     replaced: after a dialog edit, and after an undo or a redo, which copy through
     `copyStateFrom`. The generated `equals` gives this, because no class from `LineElement` down
     overrides `equals`.
8. In `songscribe.hit.HitTarget`, change `record Articulation` to
   `record Articulation(NoteElement note, ArticulationType type)`, with the same three parts:
   `isLiveOn(line)` (the note is on `line` and holds an articulation of `type`),
   `requireArticulation()` with the precondition and failure of `requireAttachment()`, and
   equality by note identity and type.
9. Delete the back-pointers:
   - `Attachment.owner` (field and method), `Attachment.setOwner` and `Attachment.getParentLine`.
     Rewrite the class Javadoc of `Attachment`, which says that only `StaffElement` writes the
     owner, and the Javadoc of `Attachment.copy`, which names the owner and `addAttachment`.
   - `Articulation.owner` (field and method), `Articulation.setOwner` and
     `Articulation.getParentLine`, and every `setOwner` call in `NoteElement`. Rewrite the class
     Javadoc of `Articulation`, which says that only `NoteElement` writes the owner.
10. In `songscribe.dom.Annotation`:
    - Add the nested enum `Annotation.Alignment` with `LEFT`, `CENTER` and `RIGHT`.
    - Change the components to `String text, Alignment alignment, Direction placement`.
    - Change `DEFAULT_ALIGNMENT` to `Alignment.LEFT` and `DEFAULT_PLACEMENT` to `Direction.UP`.
    - Remove the two `org.audiveris.proxymusic` imports. Leave the blank-text warning as it is.
11. Widen the Javadoc of `songscribe.dom.Direction` so that it also states the side of the staff
    that a mark is on, with `UP` as above the staff and `DOWN` as below it.
12. Run `ide_optimize_imports` on each Java file that this phase changed.
13. Snapshot.

## ✅ Phase 2: A below-staff annotation goes below the lyrics

**Status:** Complete  <br>
**Recommended model/effort:** Opus, medium — vertical stacking against the lyric band, and the line
height that follows from it

An annotation whose `placement()` is `Direction.DOWN` sits below the line's lyric band, clear of
the other below-staff annotations of its line. The line's height includes it, so the next line
clears it. Every line reserves the lyric band, also with no lyrics, so the annotation's position
does not depend on whether the line has lyrics. Phase 1 made
`AnnotationAttachment.getAnnotation().placement()` a `songscribe.dom.Direction`.

Read first: `guides/subsystems/line-layout.md`, `guides/concepts/line-layout.md`,
`guides/concepts/layout-geometry.md`, `guides/conventions/spatial-units.md`,
`guides/concepts/spatial-units.md`, `guides/subsystems/lyrics.md`.

### Tasks

1. Read `songscribe.layout.LayoutResult` (`lyricAnchorBelowStaffSs`, `lyricsBandHeightSs`,
   `belowMidlineSs`, `lyricBaselineYSsInLine`), `songscribe.layout.LineSpacing`,
   `LyricRowGeometry` and `songscribe.layout.stacking.VerticalStackingCalculator.calculate`.
2. Give the distance from the staff's bottom line to the bottom of the lyric band one owner, which
   computes it from `contentBelowStaffSs` and the line's `LyricRowGeometry`. The
   `LayoutResultBuilder` holds the `LyricRowGeometry` from `LayoutResult.builder`, which
   `LayoutEngine.layoutHoldingBeamDirections` calls before vertical stacking. Make `LayoutResult`
   read it for `belowMidlineSs`, and make `VerticalStackingCalculator` read it for task 4. There
   is one copy of this arithmetic.
3. In `VerticalStackingCalculator.calculate`, compute `contentBelowStaffSs` before
   `SystemStacker` runs. Its only source is `StackingContext.getBotContentExtentSs`, which the
   note-attached layer writes, so its value is final before the system layer runs.
4. In `songscribe.layout.stacking.SystemStacker.stackAnnotations`, build the `StaffAnchor` with the
   annotation's `placement()` in place of the fixed `Direction.UP`. Stack a `Direction.DOWN`
   annotation downward from the bottom of the lyric band (task 2), clear of the other below-staff
   annotations of the line and of nothing else: the band is already clear of every mark below the
   staff. Its decoration layout is in the same midline-relative staff spaces as every other
   decoration layout, so `HitRegionBuilder` and the renderers take it unchanged. A gap between the
   band and the annotation is a named constant in `LineSpacing`.
5. Record in `LayoutResult` the depth of the below-staff annotations under the lyric band, and add
   it to `belowMidlineSs`. `paintBelowMidlineSs` and `lineHeightSs` follow from it. Take the depth
   from the annotations' edges at stack time, before `applyManualOffsets` runs, so that a
   hand-placed Y offset does not change the line's height. Above the staff every mark is treated so
   today: `calculateContentAboveStaffSs` reads the extents that the stackers wrote before the
   offsets.
6. Correct the comment above `contentBelowStaffSs` in `calculate`. It says that the system layer
   always stacks above the staff, which is false after this phase.
7. Read every comment and Javadoc in `SystemStacker`, `StackingLayer`, `VerticalStackingCalculator`
   and `LayoutResult` that says the system layer stacks above the staff, or that the lyric band is
   the bottom of a line. Correct each one that is now false.
8. Read the line-layout and lyrics guides above for any sentence that says annotations or the system
   layer are always above the staff, or that the lyric band is the lowest content of a line.
   Correct each one.
9. Run `ide_optimize_imports` on each Java file that this phase changed.
10. Snapshot.

## ✅ Phase 3: Apply the new shapes at every call site

**Status:** Complete  <br>
**Recommended model/effort:** Sonnet, medium — call-site updates and deletions whose shape phase 1
decided

Phase 1 left these shapes:

- `songscribe.dom.AttachmentKind<T>` with the constants `FERMATA`, `DYNAMIC`, `ANNOTATION`,
  `TEMPO_CHANGE` and `BEAT_CHANGE`; `Attachment.kind()`.
- On `StaffElement`: `putAttachment(Attachment)`, `removeAttachment(AttachmentKind<?>)`,
  `findAttachment(AttachmentKind<T>)` and `getAttachments()`. `addAttachment`,
  `removeAttachment(Attachment)` and `clearAttachments` no longer exist.
- On `NoteElement`: `putArticulation(Articulation)`, `removeArticulation(ArticulationType)`,
  `findArticulation`, `hasArticulation`, `getArticulations` and `clearArticulations`.
  `addArticulation` no longer exists.
- `HitTarget.Attachment(StaffElement element, AttachmentKind<?> kind)`, with the factory
  `HitTarget.Attachment.of(element, attachment)` and `requireAttachment()`.
- `HitTarget.Articulation(NoteElement note, ArticulationType type)`, with
  `requireArticulation()`.
- `owner`, `setOwner` and `getParentLine` of `Attachment` and of `Articulation` no longer exist.
- `Annotation(String text, Annotation.Alignment alignment, Direction placement)`.

Read first: `guides/subsystems/musicxml.md`, `guides/conventions/dialogs.md`,
`guides/subsystems/score-view.md`, `guides/subsystems/selection.md`, `guides/subsystems/undo.md`.

### Tasks

1. Delete from `dom`:
   - `songscribe.dom.AttachmentRemoval`, the whole file.
   - `FermataAttachment.addFermata` and `FermataAttachment.removeFermata`.
   - `AnnotationAttachment.setAnnotation`, `TempoChangeAttachment.setTempo` and
     `BeatChangeAttachment.setBeatChange`. Make each payload field `final`.
2. Replace each `findAttachment(XAttachment.class)` with `findAttachment(AttachmentKind.X)` in
   `src/main/java` and `src/test/java`. Use `replace_in_files` with `dry_run: true` first, one
   pattern for each of the five classes.
3. Writes of an attachment:
   - `io/DocumentValidation.attachUnique`: keep the find, now `findAttachment(attachment.kind())`,
     and the throw, then put. Replace its Javadoc with: "A document that gives an element two
     attachments of one kind is corrupt: the reader refuses it, rather than let the second replace
     the first."
   - `io/FormatMigrator.migrateAnnotationDynamic`: keep the find, and put the dynamic only when the
     note holds no dynamic, so that the migrated dynamic does not replace the one the note holds.
     Replace `note.removeAttachment(annotationAttachment)` with
     `note.removeAttachment(AttachmentKind.ANNOTATION)`.
   - `ui/dialog/AnnotationController.commit`, `TempoChangeController.commit` and
     `BeatChangeController.commit`: delete the find and the `if`, and make one `putAttachment` of a
     new attachment inside `modifyTarget`. Replace each call of `AttachmentRemoval.removeAnnotation`,
     `removeTempoChange` and `removeBeatChange` with `removeAttachment` of its kind.
   - `ui/action/DynamicMarkingAction.applyToElement`: when `toggle == Toggle.REMOVE`, call
     `removeAttachment(AttachmentKind.DYNAMIC)`. Otherwise put a new
     `DynamicAttachment(dynamicType)`. `ActionReflector.triggerReflection` selects the action only
     when every note of the selection holds this dynamic, so `REMOVE` reaches only notes that hold
     it, and `APPLY` to a note that holds it keeps its dragged position.
   - `ui/action/FermataAction.applyToElement`: `APPLY` puts a new `FermataAttachment`, and `REMOVE`
     calls `removeAttachment(AttachmentKind.FERMATA)`.
   - `ui/MusicEditOperations.stripInteriorPointDynamics`: `removeAttachment(AttachmentKind.DYNAMIC)`.
4. Writes of an articulation:
   - `ui/action/ArticulationAction.applyToElement`: `REMOVE` calls
     `removeArticulation(articulationType)`, and `APPLY` puts a new `Articulation(articulationType)`.
   - Replace `addArticulation` with `putArticulation` in `io/StaffElementIO.StaffElementReader.applyNoteTag`,
     `io/musicxml/NoteMapper.applyNotationAttachments` and `ui/edit/EditModeManager.decorateElement`.
     A legacy note with both `XML_VOLUME`="LOUDER" and `XML_FORCE_ARTICULATION` then holds one
     accent.
5. `ui/component/ScoreViewController`:
   - `deleteSelectedTarget`: state in its Javadoc the precondition that `target` is live on `line`.
   - its `HitTarget.Articulation` arm: take the note and the type from the target, the index from
     `line.getElementIndex(note)`, and remove with `note.removeArticulation(type)`. Name the undo
     step from `target.requireArticulation()`.
   - its `HitTarget.Attachment` arm: pass the target to `deleteAttachment`.
   - `deleteAttachment(Line line, HitTarget.Attachment target)`: take the element from the target
     and the index from `line.getElementIndex(element)`. Switch over `target.requireAttachment()` to
     map it to its `ElementField`, so that the switch stays exhaustive. The mutator for every kind is
     `element.removeAttachment(target.kind())`. Pass the attachment to
     `OpNames.removeAttachmentLabel`.
   - Delete `resolveOwnerIndex`.
6. The selection clears a dead target after every change, from one place. The preconditions of
   `deleteSelectedTarget`, `AttachmentDialogController.edit`, `requireAttachment` and
   `requireArticulation` rely on it.
   - In `ui/selection/SelectionCoordinator`, replace `revalidateElementSelection` and
     `revalidateDecorationSelection` with one `revalidate(SongDidChangeNotification
     notification)`. It splices the element range as `revalidateElementSelection` does today. It
     then clears a selected target that `isLiveOn` rejects for the active line, on every change,
     with no test of which line the change touched. When it clears a target, it calls
     `scoreView.selectionChanged()`, so the toolbar is told as for any change of the selection.
     Write its contract: after it returns, a selected target is live on the active line. Move the
     ordering rule of `revalidateElementSelection`'s Javadoc (it runs ahead of every other reader
     of the range) to it.
   - `ScoreViewController.songDidChange` calls `revalidate` where it calls
     `revalidateElementSelection` today.
   - In `ui/selection/ActionReflector.songDidChangeReflectSelection`, delete the block that
     revalidates the decoration selection. The handler only reflects.
   - Update each reference to the two deleted names in Javadoc and in
     `guides/subsystems/undo.md`, `guides/subsystems/selection.md` and
     `Selection.Range.splicedFor`.
7. `ui/dialog/AttachmentDialogController.edit(MainFrame, HitTarget.Attachment target, Line line)`:
   build the target with `new AttachmentTarget(line, target.element())`, and switch over
   `target.requireAttachment()`. Replace its Javadoc with: "Answers false for a fermata and a
   dynamic, which have no editable properties. The caller then leaves the attachment selected and
   does nothing else. @param target live on {@code line}". Update its caller
   `ui/component/score/LineComponent.editDoubleClickedAttachment`, and any other that
   `jet_brains_find_referencing_symbols` shows.
8. `ui/component/score/LineSelectionHandler`:
   - `markableElementOf`: match a `HitTarget.Attachment` whose `kind()` is
     `AttachmentKind.ANNOTATION`, and return its `element()`.
   - `isHoveredAt`: the `LintMark.FlaggedAnnotation` arm matches the same way.
   - `markBoundsSs`: get the annotation with `findAttachment(AttachmentKind.ANNOTATION)`, then its
     layout with `DecorationLayouts.getDecorationLayout`.
9. `layout/DecorationLayouts`: delete `findAttachmentDecorationLayout`, the field
   `layoutsByOwnerAndAttachmentType`, and the part of the constructor loop that fills it.
10. Rendering of attachments:
   - Write the record `ui/renderer/PlacedAttachment<A extends Attachment>(StaffElement element,
     A attachment, DecorationLayout layout)`, with `HitTarget.Attachment hitTarget()`, which returns
     `HitTarget.Attachment.of(element, attachment)`. Its Javadoc states its purpose: an attachment
     with the element that holds it and the layout it is drawn at.
   - Write `ui/renderer/AttachmentRenderer`, a singleton in the form of the other renderers
     (`guides/conventions/singletons.md`), with one method
     `render(LineInvariants invariants, ElementFrame frame, StaffElement element, Graphics2D g2)`.
     For each of `element.getAttachments()`, it takes the layout with
     `frame.decorationLayoutsFor(element, invariants).getDecorationLayout(attachment)`, skips the
     attachment when there is none, and otherwise calls the renderer of its kind through an
     exhaustive switch over the attachment. Its Javadoc states its purpose: the one place that maps
     an attachment to its renderer, so that a new kind fails to compile here, and the one place
     that skips an attachment with no layout, as the preview layout holds a layout only for a
     fermata.
   - Change `FermataRenderer`, `DynamicMarkingRenderer`, `AnnotationRenderer`,
     `TempoChangeRenderer` and `BeatChangeRenderer` so that each takes
     `(LineInvariants, ElementFrame, PlacedAttachment<X>, Graphics2D)` with its own attachment
     class `X`, in place of finding the attachment and its layout on the element. Delete their
     null returns and the `IllegalStateException` in `AnnotationRenderer.render`.
     `MetronomeRenderer.renderAttachment` takes `(LineInvariants, ElementFrame,
     PlacedAttachment<? extends MetronomeAttachment>, Graphics2D)` and keeps
     `requireTypeset(attachment)` for its `Typeset`. Each of these renderers, and
     `MetronomeRenderer`, stops implementing `ElementRenderer`. No code holds them through that
     interface.
   - `ui/component/score/LineRenderer.renderAttachments`: replace the five `if` blocks and their
     tier comments with one call of `AttachmentRenderer.render`.
   - `ui/component/score/PreviewElementOverlay.recordPreviewElement`: replace the fermata `if`
     with one call of `AttachmentRenderer.render`.
   - Build each `HitTarget.Attachment` in these renderers with `placed.hitTarget()`. In
     `ui/renderer/ArticulationRenderer.render`, build
     `new HitTarget.Articulation(note, articulation.getType())`.
11. `layout/HitRegionBuilder`:
    - `addAttachments(Line line, LayoutResult layoutResult, HitRegistry.Builder builder)`: walk the
      line's elements and each element's `getAttachments()`. For each attachment that has a
      decoration layout, add a region with the layout's `inkRectSs()` and
      `HitTarget.Attachment.of(element, attachment)`. Delete `addAttachmentsOfType` and the list of
      five classes. Replace the method's Javadoc with: "Attachments take the bare box, with no
      margin: widening the largest targets in the score would steal clicks from the notes under
      them. See {@link #decorationHitRectSs}."
    - `addArticulations(Line line, …)`: walk the line's notes and each note's `getArticulations()`
      in the same way, and build `new HitTarget.Articulation(note, articulation.getType())`.
    - Pass the `Line` to both from `build`.
12. Annotation alignment and placement at the boundaries:
    - `io/musicxml/DirectionBuilder.buildElementAnnotationDirection`: convert
      `Annotation.Alignment` to `LeftCenterRight` and `Direction` to `AboveBelow`.
    - `io/musicxml/MeasureMapper.annotationOf` and the method that takes
      `@Nullable AboveBelow placement`: convert from proxymusic to `Annotation.Alignment` and
      `Direction`.
    - `io/AnnotationIO`: `alignmentFor` returns `Annotation.Alignment`; the reader's `placement`
      field holds a `Direction`, converted from the legacy strings `ABOVE` and `BELOW`.
    - `ui/dialog/AnnotationDialog`: the `alignment` property and its button map use
      `Annotation.Alignment`; the `placement` property and its button map use `Direction`.
    - `layout/stacking/SystemStacker.stackAnnotations`: the alignment switch uses
      `Annotation.Alignment`.
    - Confirm with a text search that no file in `src/main/java/songscribe/dom` imports
      `org.audiveris.proxymusic`.
13. Test tree:
    - Replace each `addAttachment(x)` with `putAttachment(x)`: `HairpinEndpointsTest`,
      `ElementCopyIsDeepTest`, `LintSongs`, `UnitTest`, `LineTest`, `AttachmentCopyTest`,
      `PasteSpanReconciliationTest`, `AttachmentDialogControllerTest`, `TupletValidatorTest`,
      `MusicXmlAnnotationTest`, and any other that the compiler names in phase 5.
    - Replace `addArticulation` with `putArticulation` in `ElementCopyIsDeepTest`.
    - Replace `FermataAttachment.addFermata(e)` in `FermataDurationTest`, `TupletTest` and
      `TupletValidatorTest` with `e.putAttachment(new FermataAttachment())`.
    - Delete `AttachmentCopyTest.testACopyIsOnNoElementUntilOneAddsIt`.
    - In `LineTest`, delete the assertions on `Attachment.getParentLine` in
      `testAnElementLeavingTheLineIsOnNoLineAndNeitherIsWhatHangsOnIt` and
      `testAnElementEnteringTheLineIsOnItAndSoIsWhatHangsOnIt`, and any assertion on
      `Articulation.getParentLine`. Rename each test if its name then promises more than it asserts.
    - `MusicXmlAnnotationTest`: the two round-trip tests take `Annotation.Alignment` and `Direction`
      from `@EnumSource`.
    - `AnnotationIOTest`: `LegacyAlignmentCase.expected` is an `Annotation.Alignment`.
    - Read `src/test/java/songscribe/e2e/AttachmentDialogE2ETest.java`,
      `AttachmentDialogCommitTest.java`, `AnnotationOffsetSurvivesUndoTest.java` and
      `MessagesPanelSelectionTest.java`, and update each use of a member that changed.
14. Run `ide_optimize_imports` on each Java file that this phase changed.
15. Snapshot.

## ✅ Phase 4: Tests for the new contracts

**Status:** Complete  <br>
**Recommended model/effort:** Sonnet, medium — tests derived from contracts that phases 1 and 2
wrote

Read first: `guides/conventions/testing-common.md`, `guides/conventions/testing-unit.md`, and the
section *The testing floor* in `~/.claude/guides/design.md`.

Before you write each test method, check whether it sits beside a same-shape sibling. If it does,
make both rows of one parameterized table.

### Tasks

1. Write `src/test/java/songscribe/dom/StaffElementAttachmentsTest.java` from the Javadoc
   contracts of `StaffElement.putAttachment` and `copyStateFrom`. Each table has one row per
   concrete attachment class, which builds an attachment of that class. Assert that the rows
   cover every concrete leaf of the sealed `Attachment` hierarchy, as `AttachmentCopyTest`'s
   table-coverage test does. Cases:
   - a put over an attachment of the same kind gives the new attachment the replaced one's two
     offsets, and the element then holds the new attachment;
   - `copyStateFrom` onto an element that holds an attachment of a kind, from a source whose
     attachment of that kind has other offsets, leaves the element's attachment with the source's
     offsets. This is the route of an undo of a drag.
2. Write `src/test/java/songscribe/dom/NoteElementArticulationsTest.java` with the same two cases
   for `putArticulation` and `copyArticulationsFrom`, driven from `ArticulationType.values()`.
3. Write `src/test/java/songscribe/hit/HitTargetLivenessTest.java` from the contracts of
   `HitTarget.Attachment` and `HitTarget.Articulation`, with one table over the two records:
   - a target built before a put of the same kind equals the target built after it, and it is live
     on the element's line;
   - after the element's `copyStateFrom` from a copy of itself, the target is still live;
   - after a removal of its kind, the target is not live.
4. Write `src/test/java/songscribe/layout/AnnotationPlacementTest.java` for the layout of phase 2.
   Read `LayoutEngineTest` for how a test lays out a line. Cases:
   - an annotation with `Direction.DOWN` placement lies below the bottom of the line's lyric band;
   - the line's `belowMidlineSs` includes it;
   - two below-staff annotations that overlap horizontally do not overlap vertically.

   Do not write a case for an above-staff annotation: today's layout already covers it.
5. Write `src/test/java/songscribe/e2e/DecorationSelectionRevalidationTest.java` from the contract
   of `SelectionCoordinator.revalidate`. Read `guides/conventions/testing-e2e.md` and
   `MessagesPanelSelectionTest` for how an e2e test selects a decoration. Cases, in one table:
   - select a fermata, then undo the edit that added it: no target is selected;
   - select an annotation, then make an edit that spans several lines and removes its note: no
     target is selected;
   - select an annotation, then undo a drag of it: the annotation is still selected.
6. In `AnnotationIOTest`, add a table of the legacy placement strings, `ABOVE` and `BELOW`, with
   the `Direction` each one reads as, and assert that its rows cover `Direction.values()`.
7. Snapshot.

## ✅ Phase 5: Gate

**Status:** Complete  <br>
**Recommended model/effort:** Sonnet, medium — runs the project's build and named tests, and fixes
the errors of three phases that did not compile

### Tasks

1. Run `./scripts/compile.sh --test`. It must report SUCCESS. Fix each error at its cause.
2. Run `ide_optimize_imports` on each Java file that the compile fixes changed.
3. Run the unit classes that cover this step, and no others:

   ```bash
   ./scripts/test.sh StaffElementAttachmentsTest NoteElementArticulationsTest HitTargetLivenessTest AnnotationPlacementTest AttachmentCopyTest FermataDurationTest LineTest ElementCopyIsDeepTest AttachmentDialogControllerTest MusicXmlAnnotationTest AnnotationIOTest TupletTest TupletValidatorTest HairpinEndpointsTest PasteSpanReconciliationTest LayoutEngineTest MusicEditOperationsTest
   ```

   It must be green. Fix each failure at its cause.
4. Ask the user before you run the e2e classes that cover this step. On a yes, run:

   ```bash
   ./scripts/test.sh e2e DecorationSelectionRevalidationTest AttachmentDialogE2ETest AttachmentDialogCommitTest AnnotationOffsetSurvivesUndoTest MessagesPanelSelectionTest
   ```

5. Snapshot.

## ✅ Phase 6: E2E verification

**Status:** Complete  <br>
**Recommended model/effort:** Sonnet, medium — e2e tests of user-visible behavior that phases 1–3
changed

The score has no gesture that drags a decoration. Of the decorations, only an annotation is
adjustable by the user: a fermata, a dynamic, an articulation, a tempo change and a beat change
keep the offsets that `LineElement` gives them, but no code path makes an offset on them non-zero.
An annotation gets a hand-placed offset from a file, as the fixture `hand-placed-annotation` does.

Read first: `guides/conventions/testing-common.md`, `guides/conventions/testing-e2e.md`,
`AttachmentDialogE2ETest`, `AnnotationOffsetSurvivesUndoTest` and
`DecorationSelectionRevalidationTest`. `DecorationSelectionRevalidationTest.screenPointOf` shows how
a test reads the bounds of a target's region from the line's `LayoutResult.getHitRegistry()`.

Before you write each test method, check whether it sits beside a same-shape sibling. If it does,
make both rows of one parameterized table.

### Tasks

1. Correct each comment that says a decoration is dragged:
   - In the Javadoc of `StaffElement.putAttachment`, the annotation dialog's controller is the code
     that relies on the offset clause, to keep a hand-placed annotation's position when the user
     changes its text. `DynamicMarkingAction` and `FermataAction` do not rely on it.
   - In the Javadoc of `LineElement`, the offsets are where the notator placed the element relative
     to the position that layout gave it. They are not where it was dragged.
   - In the class comments of `StaffElementAttachmentsTest` and `NoteElementArticulationsTest`,
     restoring state from a snapshot is how an undo puts back the attachment or the articulation
     that an edit replaced. It is not the undo of a drag.
2. Write `src/test/java/songscribe/e2e/BelowStaffAnnotationTest.java`. Add a fixture in
   `src/test/resources/fixtures/` with at least two lines, where the first line has lyrics on two
   adjacent notes. Cases:
   - put an annotation on a note of the first line through the annotation dialog, set to below the
     staff: the top of its `HitTarget.Attachment` region is lower than the bottom of every
     `HitTarget.Lyric` region of the line;
   - the same edit moves the top of the second line's `LineComponent` down by at least the
     annotation region's height;
   - put a below-staff annotation on each of the two adjacent notes, with text wide enough that the
     two overlap horizontally: the bounds of their two regions do not intersect.
3. Write `src/test/java/songscribe/e2e/DynamicMarkingSelectionTest.java`: select one note that
   holds an `mf` dynamic, and apply `p` through `DynamicMarkingAction`. The note then holds one
   dynamic, `p`. `DynamicMarkingAction` is enabled only for a selection of one note
   (`Flag.REQUIRES_SINGLE_SELECTION`).
4. Add to `AnnotationOffsetSurvivesUndoTest` a case on the fixture `hand-placed-annotation`: select
   the annotation, change its text in the annotation dialog and commit. The annotation keeps its Y
   offset, holds the new text, and is still the selected target.
5. Write `src/test/java/songscribe/e2e/DecorationDeleteUndoTest.java`, with one table and one row
   for each of: a fermata, a dynamic, an annotation, a tempo change, a beat change and an
   articulation. Each row selects the decoration through its hit region and presses Delete. The
   element then holds no decoration of that kind. After Undo it holds it again, equal to the one
   it held before. Assert that the rows cover every `AttachmentKind`, plus the articulation row.
6. Add an articulation row to `DecorationSelectionRevalidationTest`: select an articulation, make
   an edit to its note, and undo it. The articulation is still the selected target.
7. The insertion preview holds no attachment: every preview comes from
   `EditModeManager.makePreviewElement`, whose `decorateElement` adds only articulations. Delete the
   code that handles an attachment on the preview:
   - the `stackFermataAt` call in `NoteAttachedStacker.computePreviewDecorationLayouts`;
   - the `AttachmentRenderer` call in `PreviewElementOverlay.recordPreviewElement`;
   - the clause of the `AttachmentRenderer` class Javadoc that names the preview layout.
8. Run `ide_optimize_imports` on each Java file that this phase changed.
9. Run `./scripts/compile.sh --test`. It must report SUCCESS. Fix each error at its cause.
10. Run the unit classes whose comments task 1 changed:

    ```bash
    ./scripts/test.sh StaffElementAttachmentsTest NoteElementArticulationsTest
    ```

11. Ask the user before you run the e2e classes. On a yes, run:

    ```bash
    ./scripts/test.sh e2e BelowStaffAnnotationTest DynamicMarkingSelectionTest AnnotationOffsetSurvivesUndoTest DecorationDeleteUndoTest DecorationSelectionRevalidationTest
    ```

    It must be green. Fix each failure at its cause.
12. Snapshot.

## ✅ Phase 7: Spacing of below-staff annotations

**Status:** Complete  <br>
**Recommended model/effort:** Sonnet, low — the user judges the spacing, and the constants change
to match

Read first: `guides/subsystems/line-layout.md` and `guides/conventions/spatial-units.md`.

### Tasks

1. Read `SystemStacker.stackAnnotations` and `StackingLayer.placeAtInnerEdge`. Find which constant
   sets each of these distances:
   - from the bottom of the lyric band to the first below-staff annotation:
     `LineSpacing.BELOW_LYRICS_ANNOTATION_MARGIN_SS`;
   - between two below-staff annotations of one line that overlap horizontally;
   - from the lowest below-staff annotation to the next line: `LineSpacing.MIN_INTER_LINE_GAP_SS`
     and `LineSpacing.DEFAULT_INTER_LINE_GAP_SS`.
2. Ask the user to run the application with the fixture of phase 6 task 2, and to say which of
   these distances to change.
3. Change each constant that the user names. A distance that has no constant of its own gets one in
   `LineSpacing`.
4. Run `./scripts/compile.sh --test`. It must report SUCCESS.
5. Ask the user before you run `BelowStaffAnnotationTest`. On a yes, run it. It must be green.
6. Repeat tasks 2–5 until the user accepts the spacing.
7. Snapshot.
