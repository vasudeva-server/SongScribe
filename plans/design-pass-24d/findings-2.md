# Design pass 24d, step 2 — class design

Paths with no directory are in `src/main/java/songscribe/ui/action/`. This document covers step 2 only: items 1
and 5 create a type, so step 3 runs on the tree that this step leaves.

## Decisions

None. No item below has two sound structures that each have a real con.

## Confirmations

**Decision:** Confirmed as written, except the entries that carry their own **Decision:** line.

### 1. A type for a check mark that follows the song over the selection

**Structure.** A new abstract class `SelectionMirroredUIAction extends MirroredUIAction`, in `ui/action`. It holds
the two handlers, `musicSelectionDidChange(MusicSelectionDidChangeNotification)` and
`songDidChange(SongDidChangeNotification)`, both `public final`, and each sets the checked state to
`mirroredState()`, an abstract `protected boolean` that a subclass states. The reason that the song handler exists,
now the Javadoc of `TrillAction.songDidChange`, becomes the type 3 clause of that handler in the new class.

**Evidence.** The concept has no type, and two classes each hold the whole of it: `TrillAction.java:70-89` and
`TupletAction.java:97-113` are the same two handlers over a private `refreshSelectedState()`.
`MirroredUIAction.java:25-29` states the wider concept, a checked state that mirrors state that lives elsewhere, and
its three subclasses (`ModeAction`, `FocusScoreAction`, `ToggleMessagesAction`; `ide_find_references` on
`MirroredUIAction`, production scope) mirror other state on other notifications. A `final` handler in an abstract
base is subscribed for each subclass: `UndoRedoAction.java:56-64` does that today.

**Ruled out.** `TrillAction` and `TupletAction` each extend `MirroredUIAction` and keep their own handlers. The rule
"the check mark is read again on a selection change and on a song change" then stays in two places, and
`TupletAction.java:104-107` already lacks the reason that `TrillAction.java:77-81` gives.

### 2. `TrillAction` is a `SelectionMirroredUIAction`, not a `ToggleUIAction`

**Structure.** `TrillAction extends SelectionMirroredUIAction`. `mirroredState()` answers
`getMusicEditOperations().selectionHasTrill()`. `performAction` calls `getMusicEditOperations().toggleTrill()`.
`applySelectedState`, both handlers and `refreshSelectedState` go. If item 1 is refused, it extends
`MirroredUIAction` and keeps its handlers.

**Evidence.** `ToggleUIAction.java:27-30` is "an action whose checked state belongs to it". The state of
`TrillAction` belongs to the song: `TrillAction.java:87-89` sets it from `selectionHasTrill()`, and
`applySelectedState` (`:91-94`) does not read it, because `MusicEditOperations.toggleTrill` decides from the song
whether it adds or removes. The one thing that `ToggleUIAction.performAction` adds, a flip of the state on a keyboard
shortcut (`ToggleUIAction.java:39-41`), cannot run: the presentation at `TrillAction.java:49-51` has no accelerator.
Nothing names the supertype of `TrillAction`: `ide_find_references` on `TrillAction`, production scope, answers only
`Actions.java:119` and `:257`.

**Ruled out.** It stays a `ToggleUIAction`. The type then states that a shortcut flips a state that the song owns,
and a shortcut added later flips the check mark before `toggleTrill` runs and again when the song changes.

### 3. `TupletAction` is a `SelectionMirroredUIAction`

**Structure.** `TupletAction extends SelectionMirroredUIAction`. `mirroredState()` answers
`getScoreViewController().tupletMenuState().checkedGrade() == grade`. `putValue(SELECTED_KEY, …)`, both handlers and
`refreshSelectedState` go. The comment at `TupletAction.java:110-111` goes with them: `TupletMenuItems.java:36-42`
states that promise where the menu is built. This item needs item 4. If item 1 is refused, it extends
`MirroredUIAction` and keeps its handlers.

**Evidence.** `TupletAction.java:112` writes `SELECTED_KEY` by hand, which is what `SelectableUIAction.setSelected`
(`SelectableUIAction.java:50-52`) is. The users of the selectable types do not change what the tuplet controls do:
`PopupMenuButton.makeItem` (`PopupMenuButton.java:73-83`) returns a radio item for `ItemStyle.RADIO` before it asks
whether the action is `Selectable`, and `TupletPopupButton.java:44` passes `RADIO`; `TupletMenuItems.java:60` makes
a `JRadioButtonMenuItem` whatever the type. `ide_find_references` on `UIAction.Selectable`, production scope,
answers `Reflectable`, `SelectableUIAction` and the two places in `PopupMenuButton`, and on `SelectableUIAction` it
answers `ActionGroup`, `StickyToggleButton` and `PopupToolbarButton`, none of which is given a tuplet action
(`ide_find_references` on `TupletAction`: `Actions.java:114` and `:246-251` only). The tuplet actions have no
accelerator (`TupletAction.java:66-69`), so nothing depends on what a shortcut does to the state.

**Ruled out.** It stays a plain `UIAction` with `putValue`. It is then the one action with a checked state that the
type `Selectable` does not show, and it keeps a copy of item 1's handlers.

### 4. `PopupMenuButton`: the check of the current action, `getCurrentAction` and `currentAction` are dead

**Structure.** In `ui/component/PopupMenuButton.java`, delete the branch `if (action instanceof UIAction.Selectable
selectable) { selectable.setSelected(true); }` (`:106-108`), the method `getCurrentAction` (`:93-95`) and the field
`currentAction` (`:46`, written at `:98`). The comment at `:110-112` describes a call that no code makes; the
contracts step states what the last line is for.

**Evidence.** `ide_find_references` on `PopupMenuButton.setCurrentAction`, production scope: the constructor
(`:70`) and `TupletPopupButton.java:86`. The constructor gets `null` from `StaffAnnotationPopupButton.java:33` and
a `TupletAction` from `TupletPopupButton.java:43`; `ide_find_references` on `PopupMenuButton` answers those two
subclasses only. `TupletAction` is not `Selectable` today, so the branch never runs. `ide_find_references` on
`PopupMenuButton.getCurrentAction`: no usage, and with it gone nothing reads the field.

With item 3 built and this branch kept, `TupletPopupButton.updateDefaultAction` (`:81-90`) would check the first
valid grade on every selection change, on a selection that is no tuplet. The branch goes first.

### 5. A type for an action that runs only while the score holds keyboard focus

**Structure.** A new abstract class `ScoreFocusedAction extends UIAction`, in `ui/action`. It holds the `final
performAction` with the focus guard, and the abstract `performOn(ScoreViewController)`, both moved from
`ScoreFocusedEditAction.java:61-73`. `ScoreFocusedEditAction extends ScoreFocusedAction` and keeps what an edit
adds: the terminal rule and `hasOperand`. `DeselectAction extends ScoreFocusedAction`, with a `performOn` that
calls `getScoreView().clearSelection()` as today, and its own guard (`DeselectAction.java:54-58`)
goes.

**Evidence.** `DeselectAction.java:54-58` and `ScoreFocusedEditAction.java:66-70` are the same guard with the same
comment. `ide_find_references` on `ScoreFocusedEditAction`, production scope: `CutAction`, `CopyAction`,
`PasteAction` and `DeleteAction` extend it, and `guides/subsystems/clipboard.md:13` names it.

**Ruled out.** `DeselectAction extends ScoreFocusedEditAction`. Its `enableFromOwnRule` is `final` and answers false
while the terminal is selected (`ScoreFocusedEditAction.java:46-49`), and Deselect is enabled for every selection
today (`DeselectAction.java:47-50`), so the menu item would turn off for a selected terminal. Leaving the guard in
both classes keeps one rule in two places.

### 6. The clipboard handler belongs to `PasteAction`

**Structure.** Move `clipboardDidChange(ClipboardDidChangeNotification)` from `ScoreFocusedEditAction.java:41-44` to
`PasteAction`.

**Evidence.** Only `PasteAction.hasOperand` (`PasteAction.java:54-57`) reads the clipboard. The operand of
`CutAction` (`:59-62`), `CopyAction` (`:53-56`) and `DeleteAction` (`:68-71`) is the selection, which a change of the
clipboard does not alter. `ide_find_references` on `ClipboardDidChangeNotification`, production scope: this handler
and the post at `ClipboardManager.java:53`.

### 7. `ScoreFocusedEditAction.isTerminalSelected` is private

**Structure.** `private boolean isTerminalSelected()`; its Javadoc becomes the type 3 clause of the class.

**Evidence.** `ide_find_references` on it answers the one call at `ScoreFocusedEditAction.java:48`, and none of the
four subclasses, each read whole, overrides it.

### 8. Cut and Copy state their rules and their operand once

**Decision:** A new abstract class `RangeEditAction extends ScoreFocusedEditAction`, in `ui/action`, is "an edit whose
operand is the selected range". Its constructor takes `(MainFrame, ActionPresentation)` and passes the rules of
`CutAction.java:45-50`, with their comment, to `super`. It declares
`@Override protected final boolean hasOperand(ScoreView scoreView) { return scoreView.getRangeSize() > 0; }`.
`CutAction` and `CopyAction` extend it, pass only their presentation, and lose their rules and their `hasOperand`.
`ScoreFocusedEditAction` gets no constant and no static helper. The membership list of
`guides/subsystems/clipboard.md`, which names `ScoreFocusedEditAction`, names `RangeEditAction` too.

**Evidence.** `CutAction.java:45-50` and `CopyAction.java:44-49` are the same rules with the same comment, and
`CutAction.java:59-62` and `CopyAction.java:53-56` are the same body. The comment says why
`ENABLED_DURING_GRACE_ENTRY` is correct: the operand is a range selection, and none can exist during a grace note
entry. *What stays* names the selection as a range as one of three operands.

**Ruled out.** A constant `RANGE_EDIT_RULES` and a `protected static boolean hasSelectedRange(ScoreView)` on
`ScoreFocusedEditAction`. A subclass could then take the rules with another `hasOperand`, which makes the flag wrong,
because a lyric can be selected during a grace note entry (`DeleteAction.java:44-46`): convention alone would tie the
rules to the operand that justifies them. The method would be a function of the value of a `ScoreView` placed on an
action base, against *Placement* in `~/.claude/guides/design.md`, and `ScoreFocusedEditAction` would hold members for
two of its four subclasses.

### 9. An action's own rule has one place, `enableFromOwnRule`, and `UIAction.enableFromSelection` is private

**Decision:** `TrillAction` overrides `enableFromOwnRule` to answer `getMusicEditOperations().canToggleTrill()`.
`EditLyricAction` overrides `enableFromOwnRule` to answer `getSelectedSyllableHolder() != null`, and
`Flag.DISABLE_WHEN_BAR_SELECTED` is deleted from `EditLyricAction.RULES` (`EditLyricAction.java:43`). Both overrides of
`enableFromSelection` go, and `UIAction.enableFromSelection` (`UIAction.java:597`) becomes `private`.

**Evidence.** `ide_find_references` on `UIAction.enableFromSelection`: the call at `UIAction.java:524` and the
`super` call at `TrillAction.java:66`; `EditLyricAction.java:64` is the only other override.

- *Trill.* `super.enableFromSelection` answers true for it: it is not `Reflectable`, and its rules
  (`TrillAction.java:52-55`) lack `DISABLE_WHEN_BAR_SELECTED`. `enableFromOwnRule` also runs with no selected range,
  and `canToggleTrill` then answers false (`MusicEditOperations.selectedRangeSatisfies`), where
  `SelectionRequirement.AT_LEAST_ONE` has already turned the action off.
- *Edit Lyric.* The flag decides nothing today, so its deletion changes nothing. `ide_find_references` on
  `UIAction.Flag#DISABLE_WHEN_BAR_SELECTED` shows that it is read at `UIAction.java:592` and `:602` only. `:592` decides
  only with no selection, where `SelectionRequirement.SINGLE` (`accepts(0)` is false) has already turned the action
  off, and `LineRule.DISABLES` turns it off for a selected line (`AvailabilityRules.acceptsSelection`). `:602` is never
  reached, because the override at `EditLyricAction.java:64` does not call `super`.

**Ruled out.** Keep the two overrides: `UIAction` keeps two extension points for one thing, and `EditLyricAction`
states a flag that nothing checks. Move the rule and keep the flag: the check of `UIAction.java:602-603` then runs. It
either never decides, because a syllable holder or a note host has a duration (`SelectionContent.from`), or it changes
what the app does for a host that is no note or rest.

### 10. Defect: `HairpinAction` turns itself on and off again in one evaluation

**Structure.** `HairpinAction` overrides `enableFromOwnRule` to answer
`getMusicEditOperations().resolveHairpinAction(kind) instanceof HairpinResolution.Applicable`. Its
`updateEnabledState` becomes: take the answer of `super.updateEnabledState()`, apply the label of the resolution
when it is true and of `new HairpinResolution.Ineligible(kind)` when it is false, and return the answer. It no
longer calls `setEnabled`. The constructor comment (`HairpinAction.java:44-49`) is corrected to the new order.

**Evidence.** `HairpinAction.java:71-81`: when every general rule passes and the resolution is not `Applicable`,
`super.updateEnabledState()` has already called `setEnabled(true)` (`UIAction.java:528`), and `:80` then calls
`setEnabled(false)`. A disabled hairpin action therefore fires two `enabled` property changes on each evaluation,
and every button and menu item of it shows enabled between them. `enableFromOwnRule` is the last term of
`UIAction.java:514-527`, so the resolution is asked under the same conditions as today.

**Ruled out.** Keep the override and resolve before `super`. `UIAction.updateEnabledState` offers no way to add a
term but `enableFromOwnRule`, so the override would have to repeat the whole conjunction.

### 11. `UndoRedoAction`: the `setName` of the constructor is dead

**Structure.** Delete `setName(currentLabel())` at `UndoRedoAction.java:44`.

**Evidence.** The presentation already carries that name: `UndoAction.java:37` names it with
`getUndoHistory().undoLabel()`, which is `currentLabel()` (`:48-50`), and `RedoAction.java:38` and `:49-51` do the
same with `redoLabel()`. No edit can come between the two reads. The line also calls an abstract method from a
constructor.

### 12. `TupletAction` has one factory

**Structure.** `public static TupletAction createAction(MainFrame, TupletGrade)` replaces the six factories
(`TupletAction.java:39-61`). `Actions.java:245-252` builds `TUPLET_ACTIONS` with one call for each grade, in the
order it has. `TupletPopupButton.java:43` finds its default by `TupletGrade.TRIPLET` instead of `get(1)`.

**Evidence.** The six bodies differ only in the grade. `ide_find_references` on `TupletAction`, production scope:
each factory is called once, at `Actions.java:246-251`. `HairpinAction`, `InsertLineAction` and
`StemDirectionAction` keep one factory for each value, because each is assigned to its own constant of `Actions`.

### What stays

- **`UndoAction` and `RedoAction` stay two subclasses of `UndoRedoAction`.** What varies is the direction, and each
  subclass holds exactly its three calls on `UndoHistory`. One class with a direction enum would hold the same three
  pairs in three switches, and would retire no member.
- **`ToggleNotationAction` and `StemDirectionAction` stay one class each with a factory for each command.** The
  commands of each share their rules whole (`ToggleNotationAction.java:136-143`, `StemDirectionAction.java:70-77`)
  and differ in a question, an edit and a name, which the constructor takes.
- **`HairpinAction` stays a plain `UIAction` with no check mark and no undo name.** Its label is the state it
  shows, and `MusicEditOperations.addHairpinToSelection` names the step from the same resolution
  (`MusicEditOperations.java:367`).
- **No type for "a command on the selection".** `FirstSecondEndingAction`, `StemDirectionAction`,
  `ToggleNotationAction`, `SelectAllElementsAction`, `InsertLineAction` and `EditLyricAction` share
  `enableFromOwnRule` and `performAction` of `UIAction` and nothing else: each asks a different question of a
  different holder.
- **Decision:** `ScoreFocusedEditAction.hasOperand` stays abstract, with three implementers: `RangeEditAction`,
  `DeleteAction` and `PasteAction`. The selection as a range (Cut, Copy), any selection (Delete) and the clipboard
  (Paste) are three different operands.
