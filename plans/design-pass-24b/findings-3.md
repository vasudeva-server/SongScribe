# Design pass 24b — step 3 findings: unrepresentable states and placement

Paths are under `src/main/java/songscribe/` unless they start with `src/`.

**Guards and `@Nullable` retired: 6.** Two guards: confirmation 1 (the terminal test in `BarTypeAction`) and
confirmation 8 (the null test in `AccidentalAction`). Four `@Nullable`: two in confirmation 2
(`DurationTypeAction.undoOpName` and the return of its `getUndoOpName`), and two in confirmation 6 (the
parameter and the return of `replacedBarOpName`).

**Types introduced to carry an invariant: 2.** `GraceNoteAction` (confirmation 2) and `DottableElement`
(confirmation 3).

## Confirmations

**Decision:** confirmed as written, except the entries that carry their own **Decision:** line.

### 1. A right repeat that replaces the final barline is not judged for room

**Decision:** delete `replaceTerminalIfSelected`, make `ProjectedEdit.substituting` project the terminal's
stand-in, and have the click's terminal branch judge one stand-in and land that same one with `Line.setElement`,
as *Structure* states.

**Structure.**

- Delete `BarTypeAction.replaceTerminalIfSelected` with its Javadoc. `applySelectedState` only applies to the
  selection (confirmation 5), so a selected terminal goes through the applier.
- `ProjectedEdit.substituting` projects every stand-in, the terminal's included: it passes `newElements` to
  `replaceInBeams`, not the `headMap`, and the Javadoc clause "one for the song's terminal is not projected,
  because the song itself maintains the terminal" is deleted. This is what makes the applier judge the terminal,
  alone or in a range.
- `PreviewElementInserter.handleClick` keeps its terminal branch and its condition
  (`terminalType != null && song.canReplaceTerminal(terminalType)`,
  `ui/component/score/PreviewElementInserter.java:121`–`:127`). Inside it:
  - build `replacement = StaffElement.convertedFrom(previewElement.getType(), line.getElement(insertionIndex))`;
  - judge `ProjectedEdit.substituting(line, <insertionIndex → replacement>)` through `fits` with
    `FitRefusals.elementDoesNotFitAlert(replacement.getType().kind())`, and return on false;
  - land that same stand-in: `editClearingSelection(lc, OpNames.addName(previewElement.getType()),
    () -> line.setElement(insertionIndex, replacement))`.

  The branch uses no `ElementSubstitution` and no `StartingMarkPrompt`, and does not call `elementWasPlaced`.
  The undo name is the one the same handler gives every other replacement by a click.
- `Song.replaceTerminal` stays for `FinalDoubleBarlineAction` (confirmation 11).
- One behavior follows: a right repeat applied to a selected terminal that is already a right repeat is
  replaced by the applier like any other bar of its own type (`BarTypeAction.createReplacement` has no
  same-type test), where `replaceTerminal` recorded nothing.

**Evidence.**

- `Line.replace` accepts the terminal slot for a type that a song may end with:
  `TerminalMaintainer.checkTerminalPolicyForReplacement` refuses only a type whose `terminalType()` is null, and
  a final double barline off the last place. So the Javadoc at `ui/action/BarTypeAction.java:154`–`:157` is
  false, and a range of several elements that holds the terminal already replaces it through the applier
  (`:137`–`:138`).
- A right repeat (dots, thin, thick) is wider than the final double barline (thin, thick),
  `dom/ElementType.java:81` and `:91`. The terminal is pinned flush right
  (`layout/HorizontalSpacingCalculator.java:274`–`:277`), so the added width comes out of the line.
- `TerminalMaintainer.replaceTerminal` judges no room. Its two widening callers are `BarTypeAction.java:166`
  and `PreviewElementInserter.java:125`, while every other replacement of a selection
  (`SelectionActionApplier.apply`) and of a clicked element (`PreviewElementInserter.java:160`) is judged.
- The applier's gate does not see the terminal now: `SelectionActionApplier.apply` judges
  `ProjectedEdit.substituting(line, plan.standIns())`, which projects only
  `newElements.headMap(line.effectiveElementCount())` (`dom/ProjectedEdit.java:133`), and `EditFitGate.judge`
  measures the projected song. A right repeat over the terminal passes unjudged, alone or in a range.
- A `ProjectedLine` holds a slot for every element of its line, the terminal included
  (`dom/ProjectedLine.java`, the two-argument constructor), so `replaceInBeams` takes the terminal's index.

**The con that rules out a gate inside `replaceTerminalIfSelected`:** it is a second copy of what
`SelectionActionApplier.apply` does for the same selection.

**The con that rules out sending the click down the general replacement path:** the constructor of
`ElementSubstitution` requires a place other than that of the line's terminal, and
`EditModeManager.elementWasPlaced` (`PreviewElementInserter.java:170`–`:171`) would arm `LastInsertion` with the
song's terminal, which the terminal branch never does.

**The con that rules out a gate on one stand-in before `song.replaceTerminal`:** `replaceTerminal` builds another,
so the gate judges a different element from the one the click then makes, against the rule of the same method
(`PreviewElementInserter.java:146`–`:147`).

### 2. The grace note entry never acts on a selection, and gets its own class

**Structure.** A final `GraceNoteAction extends ElementTypeAction`, which the sealed base permits. It is not an
`ElementReplaceable` and names no undo step. `applySelectedState` only calls `choose()`, as
`BreathMarkAction` does. Its `admit` follows the answer to question 1.

`DurationTypeAction` holds the six plain durations alone. It drops the `undoOpName` field, and `getUndoOpName`
returns a non-null `OpName.of(Strings.ACTION_EDIT_OP_CHANGE_DURATION)`. `createPlainAction` merges into the
constructor. `Actions.GRACE_EIGHTH_NOTE_ACTION` is a `GraceNoteAction`, `DURATION_ACTION_GROUP` and the list in
`ui/component/toolbar/DurationToolbar.java:32` take `ElementTypeAction`, and `ScoreDriver.selectDuration` takes
`ElementTypeAction`. This amends D1 of step 2, which put seven factories on `DurationTypeAction`.

**Evidence.**

- The grace entry is the one caller that passes a null name (`ui/action/DurationTypeAction.java:56`), and it
  alone has `Flag.DISABLE_IN_SELECT_MODE` (`:62`).
- An element range exists only in select mode. A press reaches `LineSelectionHandler.handlePress` only when
  `isSelectionActive` (`ui/component/score/LineComponent.java:688`), Alt switches to select mode first
  (`:667`–`:670`), and `NoteDragHandler.handlePress` returns at once outside select mode. Edit mode selects a
  lyric only (`LineSelectionHandler.handleEditModePress`). A switch to edit mode clears the selection
  (`ui/component/ScoreViewController.java:409`–`:412`). Select All needs an element or line selection already
  (`SelectAllElementsAction`), as `extendSelectionTo` does.
- So the grace entry's `createReplacement` and `plan` are never reached.

**The con that rules out leaving it in `DurationTypeAction`:** the class keeps a `@Nullable` name that no edit
reads, and the entry keeps a replacement that nothing reaches, which is what D1 ruled out for the breath mark.

### 3. A sealed class of dottable elements replaces the `Dottable` interface

This is the form of confirmation 5 of step 2.

**Structure.**

- `abstract sealed class DottableElement extends StaffElement permits NoteElement, RestElement` in `dom`. It
  holds the `dots` field, `dots()`, the package-private `setDots`, `noteValue()`, the copy of the dots on a
  conversion, and the static `dotsOf(StaffElement)`. `NoteElement.dots()` keeps its override for a grace note.
- `Dottable` is deleted. `StructuralElement` is deleted: `BreathMarkElement`, `BarElement` and
  `KeyChangeElement` extend `StaffElement`, which permits them and `DottableElement`.
- `StaffElement` gains `@Nullable DottableElement asDurationElement()`, which answers the element when its type
  is a duration. A grace note is a `NoteElement` and answers null.
- `ElementWrite.SetDots` is not generic: it extends `ElementWrite<DottableElement>` and calls `setDots` with no
  `switch`.
- `DotAction` is not generic: it is an `ElementModifierAction<DottableElement>`, its `admit` returns
  `element.asDurationElement()`, and the unchecked cast goes. `DurationTypeAction.admit` and
  `RestModeAction.admit` return the same query, so *which elements have a duration* is written once.
- `StatusBar.getDurationText` takes a `DottableElement`, and `io/musicxml/NoteBuilder.java:84` casts to it.

**Evidence.** `NoteElement` extends `StaffElement` and `RestElement` extends `StructuralElement`, so no class
names both, which is why `DotAction.java:106`–`:108` casts unchecked. `ide_find_references` on
`StructuralElement` answers the four `extends` clauses and the `permits` of `StaffElement`, so no code reads
the grouping. `admit` is written as `isDuration() ? element : null` at `DurationTypeAction.java:165` and
`RestModeAction.java:62`, and again at `DotAction.java:108`.

**The con that rules out keeping the interface:** `DotAction` needs an element type that is both a
`StaffElement` and `Dottable`, and only an unchecked cast produces it, which confirmation 5 of step 2 took from
`DotAction`. A `SetDots` on plain `StaffElement` would let a write give dots to a barline.

### 4. `ElementModifierAction` takes the undo name in its constructor

This is the form of confirmation 4 of step 2.

**Structure.** The constructor takes an `OpName`, and `public final OpName getUndoOpName()` answers it.
`NoteOnlyAction` passes it through. The four fields and five overrides go.

**Evidence.** `DotAction.java:100`, `AccidentalAction.java:158`, `ArticulationAction.java:90`,
`DynamicMarkingAction.java:108` and `FermataAction.java:49` each answer a name fixed at construction.

**The con that rules out an abstract method on the base:** each of the five subclasses still writes the
override, and four still hold the field.

### 5. The applier chooses when nothing is selected

**Structure.** `SelectionActionApplier.applyToSelection` becomes `applyToSelectionOrChoose`. When no element is
selected and the action is a `UIAction.EntryChooser`, it calls `choose()`, and it still returns
`NO_ELEMENTS_SELECTED`. `ElementModifierAction`, `DurationTypeAction` and `BarTypeAction` call it and ignore the
result. `AccidentalAction` keeps its `switch`, and plays the note on `CHANGED`.

**Evidence.** `ide_find_references` on `applyToSelection` answers four calls, and each chooses on
`NO_ELEMENTS_SELECTED`: `ElementModifierAction.java:41`, `DurationTypeAction.java:181`,
`BarTypeAction.java:176` and `AccidentalAction.java:224`.

**The con that rules out a default method on an interface of both capabilities:** `DotAction` and
`ArticulationAction` must each override `applySelectedState` to call it, and a chooser that does not override
compiles and does nothing with no selection.

### 6. `OpNames` owns the name of the replacement of a bar

**Structure.** `undo/OpNames` gains a static method that takes the replaced `ElementType` and returns the
change-repeat name for a repeat and the change-barline name otherwise. `BarTypeAction.replacedBarOpName` is
deleted. `BarTypeAction.getUndoOpName` finds the first admitted element of the selected range, returns null
when there is none, and passes its type to the method. `FinalDoubleBarlineAction.getUndoOpName` passes the type
of the single selected element, and returns null when there is none.

**Evidence.** The name is a function of one `ElementType` (`ui/action/BarTypeAction.java:122`–`:126`).
`OpNames` already holds the names that follow from a type, such as `addName`. The one caller outside
`BarTypeAction` is `FinalDoubleBarlineAction.java:70`, which is not a subclass of it, and whose admitted element
is the single selected one (`:54`, `:59`).

**The con that rules out the present static:** a sibling class calls into `BarTypeAction` for a rule about an
element type, and passes itself and a range to get it.

### 7. A change of mode is a call to `ScoreViewController`

**Structure.** `ScoreViewController.setMode(Mode)` does what the handler at
`ui/component/ScoreViewController.java:403`–`:415` does (writes the mode, and in edit mode clears the selection
and rebuilds the preview element, then repaints), and then posts `ModeDidChangeNotification`. The handler is
deleted. `ModeAction.performAction` calls the method. The other four handlers of the notification stay.

**Evidence.** `ModeAction.java:69` posts while the mode is the old one, and one handler at
`HandlerPriority.HIGH` writes it so that the other handlers read the new one. `guides/conventions/messages.md`,
*Posting*, gives a request to one known receiver to a method call.

**The con that rules out a post from `ScoreView.setMode`:** the clearing of the selection and the rebuild of
the preview element belong to the controller, which then needs the handler and its priority again.

### 8. `AccidentalAction` requires the element that it plays

**Structure.** `playSelectedNote` uses `requireSingleSelectedElement()` of the selection coordinator, with no
null test.

**Evidence.** It runs only on `CHANGED` (`AccidentalAction.java:226`), so a range was selected, and
`ACCIDENTAL_RULES` requires at most one element (`:64`).

### 9. `Mode` answers the other mode

**Structure.** `Mode.other()`. `CycleModeAction.performAction` performs
`Actions.modeAction(getScoreView().getMode().other())`, and `otherAction` is deleted.

**Evidence.** `ui/action/CycleModeAction.java:54`–`:58` finds the other value of a two-value enum by comparing
two actions.

### 10. What stays: the element type of an entry is a plain `ElementType`

`DurationTypeAction` and `BarTypeAction` get no narrower enum for their types. Each constructor is private, and
the factories in the same file are its only callers, so no call site can pass a type of the wrong kind. The
same holds for `DotAction`, which no caller can build with `Dots.NONE`.

**The con that rules out a `BarType` or `DurationType` enum:** it restates constants of `ElementType`, and each
reader of the type converts back.

### 11. What stays: the final double barline is replaced with no fit gate

`FinalDoubleBarlineAction` calls `replaceTerminal` directly. It replaces a right repeat with a narrower bar
(`dom/ElementType.java:81`, `:91`).

### 12. What stays: the other guards and `@Nullable`

- The `@Nullable` return of each `admit`, and of each `asDurationElement`: the element is not one the action
  acts on.
- `BarTypeAction.admit`, `element.isSongTerminal()` and `type().terminalType() != null`: a left repeat over a
  selected terminal is reachable, and `Line.replace` throws for it.
- `FinalDoubleBarlineAction.admit`, `isSongTerminal()`, and `NoteOnlyAction.admit`, `instanceof NoteElement`:
  any element can be selected.
- The `@Nullable` return of `getUndoOpName` in `BarTypeAction` and `FinalDoubleBarlineAction`: with no selected
  element there is no bar to name.
- `DynamicMarkingAction.matchesElement`, `existing != null`: a note may hold no dynamic.
- `DynamicMarkingAction.enableFromOwnRule` keeps `requireRange()`: its rules require a single element.

## Questions for the user

### 1. Does the grace note button show pressed while a grace note is selected?

**Decision:** Not pressed, as now, by the answer of the user. No duration button shows pressed for a selected
grace note. `GraceNoteAction.admit` returns null for every element.

In select mode you can click a grace note, which selects it. The duration buttons in the toolbar are then all
greyed out, and none of them shows pressed, the grace note button included. With a quarter note selected, the
quarter note button shows pressed. Nothing states whether the grace note button is meant to stay unpressed. The
button stays greyed out with either answer, because a grace note cannot be applied to a selection.

- **Unpressed, as now.** You see no duration button pressed for a grace note.
  Pro: a greyed button never looks like a choice you can change. Con: the toolbar does not show what kind of
  note is selected.
  Structure: `GraceNoteAction.admit` returns null for every element.
- **Pressed.** The greyed grace note button shows pressed when only grace notes are selected, and not when
  other notes are selected with them.
  Pro: the toolbar shows the kind of the selected note, as it does for the other durations. Con: a button that
  you cannot use shows as pressed.
  Structure: `GraceNoteAction.admit` returns the element when it is a grace note or `asDurationElement()`
  answers it, and `matchesElement` answers whether it is a grace note.
