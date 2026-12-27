# Design pass 23d, step 3: unrepresentable states and placement

Paths are relative to `src/main/java/songscribe/` unless they start with `src/` or `guides/`.

**Guards retired: 2**, no `@Nullable` among them: `current != null` (decision 1) and the null return
of `openOnSelection` (confirmation 1). **Types introduced: 0.**

## Decisions

### 1. An annotation's hand-placed offset does not survive a change of side

**Decision:** Structure A. `Attachment` gains a non-final query,
`boolean takesOffsetOf(Attachment replaced)`, that returns true; `replaced` is the attachment of the
same kind that the element holds. `AnnotationAttachment` overrides it: true only when `replaced` is
an `AnnotationAttachment` whose `getAnnotation().placement()` equals its own
`getAnnotation().placement()`. `StaffElement.putAttachment` reads the held attachment of
`attachment.kind()`, and when one is held and `attachment.takesOffsetOf(held)` is false, removes it
before `attachments.put(attachment)`. `KeyedMarks.put` stays, because it is generic over marks. The
second `@effects` clause of `putAttachment` states the exception: the new attachment takes the offset
unless it answers false, and an annotation put on the other side of the staff starts with no
hand-placed offset. `AnnotationController.commit` becomes
`return modifyElement(commitOp(), new ElementWrite.PutAttachment(new AnnotationAttachment(change)));`,
its read of `current` goes, and the promise in its Javadoc moves to `AnnotationAttachment` and
`putAttachment`. `AttachmentDialogController.modifyElement` takes one `ElementWrite<StaffElement>`,
with no varargs and no `@SafeVarargs`; `removal()` and `MetronomeDialogController.commit` pass one
write. The builder confirms with the existing undo test of the placement change that the one
`PutAttachment` undoes to the old annotation with its old offset.

`StaffElement.putAttachment` (`dom/StaffElement.java:267-276`) gives a new attachment the offset of
the one it replaces. An annotation's offset is measured from where layout puts it on its side of the
staff, so `AnnotationController.commit` (`ui/dialog/AnnotationController.java:68-84`) reads the
current annotation, compares the placements behind `current != null`, and writes a
`RemoveAttachment` ahead of the `PutAttachment` when they differ. No type carries the rule.

**Structure A: the attachment carries it.** `Attachment` gains a method that answers whether the new
attachment takes the offset of the one it replaces, true by default. `AnnotationAttachment` answers
true only when both have the same `placement()`. `StaffElement.putAttachment` removes the held
attachment before the put when the answer is false, and its `@effects` states the exception.
`AnnotationController.commit` becomes one
`modifyElement(commitOp(), new ElementWrite.PutAttachment(new AnnotationAttachment(change)))`, its
read of `current` goes, and `AttachmentDialogController.modifyElement` takes one
`ElementWrite<StaffElement>` in place of `first` and `rest`, with no `@SafeVarargs`.

- Pro: every `PutAttachment` obeys the rule, and no caller can keep an offset from the other side.
- Con: `Attachment` gets a method that only `AnnotationAttachment` overrides; the beat change,
  tempo change, fermata and dynamic attachments inherit an answer they never vary.

**Structure B: the controller keeps it.**

- Pro: `dom` is unchanged, and the one production writer that changes a placement already obeys.
- Con: `line.write(element, new PutAttachment(annotationOnTheOtherSide))` compiles and keeps the
  offset, so the annotation is drawn displaced by a distance measured from the other side.

I lean to A, because the rule is a fact about the annotation's own offset.

## Confirmations

**Decision:** confirmed as written, except the entries that carry their own **Decision:** line.

### 1. The null return of `openOnSelection` is dead, and a `require` query replaces it

`SelectionCoordinator` gains `requireSingleSelectedElement()`, which answers
`getSingleSelectedElement()` and throws `RuntimeError.exit` on null, as `requireRange`
(`ui/selection/SelectionCoordinator.java:108-118`) does. `AttachmentDialogController.openOnSelection`
(`ui/dialog/AttachmentDialogController.java:131-146`) reads it through
`mainFrame.getScoreView().getSelectionCoordinator()`, and its `if` and its Javadoc go.

Evidence: `ide_find_references` on the three `edit…OnSelection` methods and step 2's confirmation 1
give one caller each, `AnnotationAction`, `BeatChangeAction` and `TempoChangeAction`, each with
`Flag.REQUIRES_SINGLE_SELECTION`. That flag enables the action only when `getRangeSize() == 1`
(`ui/action/UIAction.java`, `enableFromSelectionSize`), and `getRangeSize`
(`ui/selection/SelectionCoordinator.java:327-330`) and `getSingleSelectedElement` (`:356-360`) both
read `getRange()`, whose range of size 1 has `anchor == focus` (`ui/selection/Selection.java:650-652`).
None of the three sets `ENABLE_WHEN_LINE_SELECTED`, and `ide_find_references` on `UIAction#perform`
shows no caller that performs one of them.

The other structure keeps the silent return. Its con: a selection that breaks the flag's promise
makes the command do nothing, with no report.

### 2. `AnnotationDialog.draft` starts as the draft of the empty text area

`AnnotationDialog.draft` (`ui/dialog/AnnotationDialog.java:90`) starts as
`new AnnotationDraft("", Annotation.DEFAULT_PLACEMENT)`. `DEFAULT_ANNOTATION` is then read by
`populate` alone (`:168-178`). `draft` is read by `placementChanged`, `applyPreset`, `showDraft`,
`applyPlacement` and the document filter, none of which runs before `populate` puts text or a
placement in the controls.

The other structure is a `@Nullable` field with a `requireDraft()` accessor. Its con: the dialog
gets a half-built state that the filter and `gather` must go through, where a true value exists.

### 3. `AnnotationDialog.gather` builds the annotation from the three controls

`gather` (`ui/dialog/AnnotationDialog.java:180-183`) returns
`Annotation.of(text.get(), alignment.get(), placement.get())`. The sentence of the
`AnnotationDraft` Javadoc that says OK saves `shownText()` (`ui/dialog/AnnotationDraft.java:31-32`)
says that OK saves the text in the text area, so a hidden line is never saved.

No line break reaches `gather` under a one-line placement: `SingleLineWhileUpFilter` (`:232-258`)
cuts every insert and replace, and `placementChanged` updates the draft before it writes the text
(`:192-196`). And the `Annotation` constructor keeps only the first visible line under such a
placement (`dom/Annotation.java:62-72`), so `draft.withEdit(...).shownText()` changes no result.

The other structure keeps the call. Its con: the one-line cut is applied a second time on a path
where `Annotation` already guarantees it, and it reads as if `gather` could receive hidden lines.

### 4. The undo names of a key edit stay in `KeyChangeDialogController`

**Decision:** the names stay in the controller, and the Add-or-Change fact goes on `KeyChangeSite`.
`KeyChangeSite` gains an abstract query, `boolean holdsOwnKey()`: true when a key is already
established at this site itself. `LineKey` answers `line.getKey() != null`, `ExistingKeyChange`
answers true, and `NewPosition` answers false. Its Javadoc states that a line that inherits its key
answers false, and that the answer changes when a `KeyEdit` at the site is applied.
`KeyChangeDialogController.label()` becomes
`OpName.of(site.holdsOwnKey() ? Strings.ACTION_EDIT_OP_CHANGE_KEY : Strings.ACTION_EDIT_OP_ADD_KEY)`,
and `lineKeyName` is deleted. The reason "read before the mutation" stays with `label()`, which
`commit` evaluates before `edit::apply` runs.

`label` and `lineKeyName` (`ui/dialog/KeyChangeDialogController.java:134-149`) stay. The other
structure is a method on `KeyChangeSite` that answers the `OpName`. Its con: every other dialog's
undo name is chosen by its controller (`opName` in the three attachment controllers,
`SongTempoController.commit`), so one dialog's names would sit on a `dom` type that the other
dialogs' names have no counterpart for.

### 5. `editedLineFull` stays in `KeyChangeDialogController`

`ui/dialog/KeyChangeDialogController.java:113-119` stays. It answers a `LocalizedMessage` and
calls `FitRefusals`, both in `songscribe.ui`, so it cannot move to `KeyChangeSite` in `dom`. Its
`switch` over the sealed site is exhaustive.

### 6. `lineKeyName` keeps `line.getKey() != null`

**Decision:** `lineKeyName` is deleted, and the null test moves into `dom`, to
`KeyChangeSite.LineKey.holdsOwnKey()` of confirmation 4. The `ui` package then has no reader of
`Line.getKey()`, which stays `@Nullable`. No `Line.hasOwnKey()` is added.

The `@Nullable` of `Line.getKey` (`dom/Line.java:107-113`) is honestly partial here: the question is
whether the line has a key of its own, and null is that answer. No sentinel or total query gives it;
`keyAt` and `getRunningKey` answer the inherited key too.

The other structure adds `Line.hasOwnKey()`. Its con: two members then answer the same fact, and
`getKey() != null` still compiles beside the new one (`dom/ChainEdit.java:194`,
`dom/KeyInheritance.java:316`).

### 7. The other guards and `@Nullable`s stay

- `MarkDialog`'s `@Nullable C`, `okButtonLabel` and the three `populate` methods: null is "no mark
  yet", and each dialog supplies its default.
- The three `read` methods of the attachment controllers: the element may carry no such mark.
  `removal` and `commitOp` (`ui/dialog/AttachmentDialogController.java:78-91`) branch on that
  answer to offer Remove and to name Add or Change.
- The two `validate` overrides: null is "no refusal".
- `AttachmentDialogController.edit`'s null `dialog` (`:103-113`): a fermata and a dynamic have no
  dialog, and `LineComponent` reads the `false`.
- `SingleLineWhileUpFilter.singleLine` (`ui/dialog/AnnotationDialog.java:251-257`):
  `DocumentFilter` may pass null text, and the `holdsLineBreak` test keeps `firstLine` from
  stripping or dropping an insert that has no break.
- `TempoSection` has no guard. Its rule between the two controls is the two bindings
  (`ui/dialog/TempoSection.java:126-131`), and `TempoMarking.TextOnly` refuses a blank description.
