# Design pass 23d, step 2: class design

Paths are relative to `src/main/java/songscribe/` unless they start with `src/` or `guides/`.

This document covers step 2 only. Decision 1 offers a structure that dissolves a type, so step 3
runs on its own, on the tree that this step leaves.

## Decisions

### 1. `AttachmentTarget` is the element alone

**Decision:** Structure A, dissolve the type. Delete `AttachmentTarget.java` and the test helper
`AttachmentTargets.java`, and each test passes the element. `AttachmentDialogController` holds
`private final StaffElement element`, and its constructor and those of `MetronomeDialogController`,
`AnnotationController`, `BeatChangeController` and `TempoChangeController` take a `StaffElement`,
whose `@param` states the precondition "is on a line" as `KeyChangeSite.ExistingKeyChange` words it,
with no check at construction. `target()` is deleted and `element()` answers the field.
`modifyTarget` is renamed `modifyElement`, reads `element.requireParentLine()` once into a local,
and uses that local for both `getSong().edit` and `line.write(element, …)`; its call sites in
`removal`, `MetronomeDialogController.commit` and `AnnotationController.commit` follow.
`MetronomeDialogController.validate` reads `element().location()` for the location and
`element().requireParentLine().getSong()` for the song. `edit` passes `target.element()` to the
factories, and its `@param target` keeps "live on its element's line". `openOnSelection` reads
`mainFrame.getScoreView().getSingleSelectedElement()` and returns when it is null, `selectionTarget`
is deleted, and the three private factories and the `BiFunction` take a `StaffElement`. Whether that
remaining null return is a dead guard is the step 3 item of the record's *Findings raised*.

`AttachmentTarget` (`ui/dialog/AttachmentTarget.java:33`) is a record of a `Line` and a
`StaffElement`, with the invariant that the element is in the line. The line is derivable from the
element: `StaffElement.requireParentLine()` answers it, and `StaffElement.location()`
(`dom/StaffElement.java:198-202`) answers the `ElementLocation` that
`MetronomeDialogController.validate` builds by hand at `ui/dialog/MetronomeDialogController.java:65`
from `target.line().index()` and `target.elementIndex()`. `elementIndex()` has no other caller
(`ide_find_references` on `AttachmentTarget`: every production use is in the six controller files of
this target).

The two production producers of a target both hold an element that is on a line:

- `AttachmentDialogController.edit` (`ui/dialog/AttachmentDialogController.java:101`) passes
  `element.requireParentLine()` and the element itself.
- `selectionTarget` (`:153-162`) passes the active line and
  `ScoreView.getSingleSelectedElement()`, which is `Selection.Range.singleElement()`, that is
  `line.getElement(anchor)` of the range's own line (`jet_brains_find_symbol` on
  `SelectionCoordinator/getSingleSelectedElement`, `SelectionCoordinator/getRange` and
  `Selection/Range/singleElement`).

**Structure A: dissolve the type.** Delete `AttachmentTarget.java`.
`AttachmentDialogController` holds `private final StaffElement element`, and its constructor and
those of `MetronomeDialogController`, `AnnotationController`, `BeatChangeController` and
`TempoChangeController` take a `StaffElement` with the precondition that it is on a line, as
`KeyChangeSite.ExistingKeyChange(KeyChangeElement keyChange)` (`dom/KeyChangeSite.java`, "`@param
keyChange` is on a line") already does for the key change dialog. `target()` is deleted, `element()`
answers the field, and `modifyTarget` reads `element.requireParentLine()`.
`MetronomeDialogController.validate` reads `element().location()` and
`element().requireParentLine().getSong()`. `edit` passes `target.element()`. `openOnSelection`
reads `mainFrame.getScoreView().getSingleSelectedElement()` and returns when it is null;
`selectionTarget` is deleted, and the three dialog factories and the `BiFunction` of
`openOnSelection` take a `StaffElement`. The test helper
`src/test/java/songscribe/ui/dialog/AttachmentTargets.java` is deleted, and each test passes the
element.

- Pro: one value where two were kept in step. The guard at `AttachmentTarget.java:36`, the
  `@Nullable` factory `forElement` (`:45`) and its `contains` check (`:46`) are gone, and
  `elementIndex()` no longer restates `StaffElement.location()`.
- Con: an element that is on no line is refused later than today. `ops()` reads only
  `element().findAttachment` (`AttachmentDialogController.removal`, `:88-92`), so such an element
  fails with `RuntimeError.exit` in `requireParentLine` at the first `validate` or `commit`, and
  not with an `IllegalArgumentException` at construction. No production caller can pass one, by the
  two producers above.

**Structure B: keep the type, with one component.** `record AttachmentTarget(StaffElement
element)`, whose `line()` answers `element.requireParentLine()`. `forElement` and `elementIndex()`
are deleted as in A.

- Pro: the five constructors keep a parameter type that names the role of the element.
- Con: the record wraps one value and proves nothing about it. `new AttachmentTarget(element)`
  compiles for an element on no line, so the invariant is the same precondition as in A, on a type
  that no call site needs in order to state it.

**Structure C: leave it.**

- Con: the line is stored beside the element that determines it. The constructor guard
  (`AttachmentTarget.java:36`) rejects a pair that neither producer can make. `forElement`
  compares the selected element with the active line, though the element comes from the line of
  the selection's own range, so its `contains` check (`:46`) answers a question that the selection
  already answered.

I lean to A, because the key change dialog of this same target already carries "is on a line" as a
precondition on the element, and B and C keep a type that the compiler cannot use to check
anything.

## Confirmations

**Decision:** confirmed as written, except the entries that carry their own line.

### 1. The openers stay static methods of `AttachmentDialogController`

`edit` (`ui/dialog/AttachmentDialogController.java:99`), the three `edit…OnSelection` methods
(`:121-131`) and the three private dialog factories (`:164-174`) stay where they are. Each has one
production caller: `LineComponent.editDoubleClickedAttachment`
(`ui/component/score/LineComponent.java:585`), and `AnnotationAction`, `BeatChangeAction`
(`ui/action/BeatChangeAction.java:53`) and `TempoChangeAction` (`ide_find_references` on `edit` and
on `editBeatChangeOnSelection`).

The other structure is one static opener on each concrete controller, as
`SongTempoController.edit` (`ui/dialog/SongTempoController.java:40`) has. Its con: the `switch` of
`edit` over the sealed `Attachment` (`:105-111`) must name all three dialogs in one place, and the
selection lookup of `openOnSelection` is one rule for all three. With an opener on each leaf, the
base class still names every leaf from that `switch`, and the lookup becomes a protected static
that three classes call, so the base keeps the coupling and gains a second surface. A separate
class that only holds the openers would be a static bag named for its callers.

### 2. The hierarchy varies by the kind of mark, and `opName` stays a `switch` in each leaf

`AttachmentDialogController` permits `AnnotationController` and `MetronomeDialogController`, which
permits `TempoChangeController` and `BeatChangeController`. What varies between the two branches is
the attachment kind, the commit (`AnnotationController.commit`,
`ui/dialog/AnnotationController.java:70-80`, removes before it puts when the placement changes) and
the validation (`MetronomeDialogController.validate`, `ui/dialog/MetronomeDialogController.java:63-92`).
What varies between the two metronome leaves is the attachment class (`read`, `markOf`), the
redundancy message and the three undo names. All of that stays.

`opName(AttachmentOp)` has the same shape in the three leaves (`AnnotationController.java:49-55`,
`BeatChangeController.java:44-50`, `TempoChangeController.java:48-54`). The other structure is a
value of three string keys that each leaf passes to the base constructor. Its con: three adjacent
`String` parameters can be transposed at the call site with no compile error, and a fourth
`AttachmentOp` would compile with a key missing, where each `switch` now fails to compile.

### 3. `TempoSection` stays a type beside `TempoDialog`

`TempoSection` (`ui/dialog/TempoSection.java:58`) has one production user,
`TempoDialog` (`ide_find_references` on `TempoSection`: `TempoDialog.java:39-42`, `:65`, `:71`, and
`TempoSectionTest`). The other structure dissolves it into `TempoDialog`. Its con: the rule between
the description and "Show only description" (`TempoSection.java:126-131`) and the round trip of
`setTempo` and `getTempo` are stated on a panel that `TempoSectionTest` constructs with no window
(`src/test/java/songscribe/ui/dialog/TempoSectionTest.java:50`). Inside the dialog, that rule is
reachable only by an e2e test, because `guides/conventions/dialogs.md` puts no unit test on a
dialog.

The four control names stay declared on `TempoSection` and repeated on `TempoDialog`
(`TempoDialog.java:39-42`): `guides/conventions/dialogs.md` requires the public constant on the
dialog class, and the panel that names its own controls is package-private.

### 4. `TempoDialog.Subject` stays the argument that selects the title and the descriptions

`TempoDialog.Subject` (`ui/dialog/TempoDialog.java:48-63`) is paired with a controller at two
places only: `SONG` with `SongTempoController` (`SongTempoController.java:41`), and `CHANGE` with
`TempoChangeController` (`AttachmentDialogController.java:173`). No type forbids the other pairing.
The other structure has the controller supply the subject. Its con: a dialog holds no controller,
and `DialogOps` carries `read`, `submit` and `removal` and nothing else (`ui/dialog/DialogOps.java:43-45`),
which pass 23b settled, so the subject would need a fourth member of `DialogOps` that every other
dialog ignores.

### 5. Defect: `MetronomeDialogController.validate` builds a location that `StaffElement` already answers

**Decision:** part of decision 1. `validate` reads `element().location()`, and `elementIndex()` goes
with `AttachmentTarget`.

`ui/dialog/MetronomeDialogController.java:65` builds
`new ElementLocation(target.line().index(), target.elementIndex())`, which is the body of
`StaffElement.location()` (`dom/StaffElement.java:198-202`). The fix: `validate` reads the
location from the element's `location()`. Under structure A of decision 1 this is part of that
item; under B or C it is `target.element().location()`, and `AttachmentTarget.elementIndex()` is
deleted, because it then has no caller.

### 6. No dead member

`ide_find_references` on `AttachmentTarget`, `AttachmentDialogController.AttachmentOp`,
`AttachmentDialogController#edit`, `AttachmentDialogController#editBeatChangeOnSelection`,
`TempoSection` and `BeatChangeDialog#DEFAULT_BEAT_CHANGE` each answered at least one production
reference. Every other member of the fifteen classes is an override of `DialogController`,
`StandardDialog` or `MarkDialog`, a private member that its own class reads, or a control name that
`guides/conventions/dialogs.md` requires.
