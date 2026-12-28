# Design pass 24b — step 2 findings: class design

This document covers step 2 alone. Decision 1 offers a structure that splits a type, and
confirmations 1 and 2 change and rename one, so step 3 runs on the tree that this step leaves.

Paths are under `src/main/java/songscribe/` unless they start with `src/`.

## Decisions

### D1. `ElementTypeAction` is one class that tests its kind at run time

**Decision:** Structure A, as stated below: an `abstract sealed ElementTypeAction` that is only an entry chooser, `DurationTypeAction` and `BarTypeAction` that are also `ElementReplaceable`, and `BreathMarkAction` that is not.

`ui/action/ElementTypeAction.java` builds fourteen entries of three kinds, and
`FinalDoubleBarlineAction` (confirmation 1) is a fifteenth:

- seven durations (`:61`–`:150`): the grace quaver and the six plain notes;
- five bars (`:152`–`:213`): three repeats, the double barline and the single barline;
- one breath mark (`:215`).

The kind is held twice: as `Role` (`:40`, `:58`) and in `type` (`:57`). In all fourteen
constructions `role == Role.NON_DURATION` exactly when `type.isNonDuration()`
(`dom/ElementType.java`, `isNonDuration`), so `Role` states nothing that `type` does not, and
`Entry` (`:230`) can pair a role with a type that contradicts it. `ide_find_references` on
`ElementTypeAction.Role` outside its file answers one use, `FinalDoubleBarlineAction.java:43`.

Three members branch on the kind:

- `admit` (`:245`–`:265`): `role == DURATION`, then `type == BREATH_MARK`, then the bar rule
  with its terminal case;
- `getUndoOpName` (`:297`–`:319`): `isBarLineOrRepeatReplace()` selects the name that is read
  from the selection, and every other entry answers the name it was built with;
- `replaceTerminalIfSelected` (`:325`–`:335`): `type.terminalType() != null`, which holds only
  for the right repeat among the fourteen (`dom/TerminalType.java`).

**Both structures delete `Role` and `Entry`.**

**Structure A — one type for each kind, and the breath mark entry is not an
`ElementReplaceable`.**

- `ElementTypeAction` is `abstract sealed`, extends `StickyUIAction`, implements
  `UIAction.EntryChooser<StaffElement>` only, and permits the three classes below. It holds `type`
  and keeps `matchesElement`, `isChosenIn` and `chosenIn`. `admit` is abstract. It has no
  `createReplacement`, no undo step name and no `applySelectedState`.
- `DurationTypeAction`, final, with the seven duration factories and the two duration rule sets. It
  also implements `UIAction.ElementReplaceable<StaffElement>`. `admit` admits an element of a
  duration type. `createReplacement` is that of `:287`–`:290`, because the choice between a rest
  and a note belongs to durations alone. It holds the name of its undo step, which each entry keeps
  as it is today: `ACTION_EDIT_OP_CHANGE_DURATION` for the six plain notes and none for the grace
  quaver. `applySelectedState` applies to the selection, or else chooses.
- `BarTypeAction`, final, with the five bar factories. It also implements
  `UIAction.ElementReplaceable<StaffElement>`. `admit` is the bar rule of `:254`–`:264`.
  `createReplacement` is `StaffElement.convertedFrom(type, element)`, because `ElementType.toNote()`
  answers `this` for a bar and `admit` passes no rest. It alone has the undo name that depends on
  the selection (with the fix of confirmation 8), and the terminal replacement ahead of applying to
  the selection or choosing (`:325`–`:346`).
- `BreathMarkAction`, final, with the one factory. `admit` admits a breath mark only. It names no
  undo step (confirmation 6). `applySelectedState` only calls `choose()`, as
  `ui/action/RestModeAction.java:81`–`:83` does.
- `NON_DURATION_RULES` moves to where `BarTypeAction`, `BreathMarkAction` and
  `FinalDoubleBarlineAction` all reach it; package-private on the sealed base is sound.
- Holders: the seven duration fields and `DURATION_ACTION_GROUP` (`ui/action/Actions.java:72`–`:80`)
  take `DurationTypeAction`, as does the list at `ui/component/toolbar/DurationToolbar.java:32`.
  `Actions.REPEAT_ACTIONS` is `BarTypeAction[]`, and `Actions.BREATH_MARK_ACTION` is a
  `BreathMarkAction`. `Actions.BARLINE_ACTIONS` is `StickyUIAction[]`, because it holds two
  `BarTypeAction` and the `FinalDoubleBarlineAction` (confirmation 1; `Actions.java:229`–`:233`),
  and its production readers need only a `SelectableUIAction` (`ui/menu/BarlineMenu.java:39`–`:44`,
  `ui/component/BarlinePopupButton.java:40`, `ui/component/PopupToolbarButton.java:54`). In
  `src/test/java/songscribe/e2e/ScoreDriver.java`, `selectDuration` and `buildNotes` take
  `DurationTypeAction`, `actionFor` (`:345`–`:352`) takes the array as it is typed and keeps only
  the elements that are an `ElementTypeAction` before `isChosenIn`, and `selectWith` takes
  `ElementTypeAction`.

The *apply to the selection, or choose* that the two replacing classes both hold is the step 3
item in the record's *Findings raised*; step 2 does not place it.

Pros: no entry holds a kind as data, so none can contradict its type. The three members that branch
are exactly what varies by kind, and no class carries a capability that nothing reaches: a breath
mark entry that were an `ElementReplaceable` would have a `createReplacement` and a `plan` with no
caller, because the entry is checked on every range that enables it (confirmation 6), so
`applySelectedState` runs only with no element selected, and `SelectionApplicable.plan` has one
caller, `ui/action/SelectionActionApplier.java:169`.

Cons: No real downside.

**Structure B — one final class, with the kind read from `type`.**

- `ElementTypeAction` becomes final after confirmation 1. `admit`, `getUndoOpName` and
  `replaceTerminalIfSelected` keep their branches, which read `type.isNonDuration()`,
  `type.isBar()` and `type.terminalType()` in place of `role`.
- The constructor takes the type and the undo name directly.

Pros: the fourteen entries stay one type, as `EntryChoices.type` (`ui/edit/EntryChoices.java:40`)
is one field that all of them write.

Cons: the constructor still takes an undo name for every entry, so a bar entry, whose name
`getUndoOpName` reads from the selection, and the breath mark entry, whose name nothing can
reach (confirmation 6), can each be built with a name that is never used. This is the state of
`:218` today. The one class also gives the breath mark entry a `createReplacement` and a `plan`
that nothing reaches.

## Confirmations

**Decision:** confirmed as written, except the entries that carry their own line.

### 1. `FinalDoubleBarlineAction` is not an entry of an element type

**Decision:** the structure below, with `getUndoOpName` answering the name of today from the rule `BarTypeAction` uses, and `Actions.BARLINE_ACTIONS` typed `StickyUIAction[]`.

**Structure.** `FinalDoubleBarlineAction` extends `StickyUIAction` and implements
`UIAction.Reflectable<StaffElement>`, and no longer extends `ElementTypeAction`. `admit` stays
as it is (`ui/action/FinalDoubleBarlineAction.java:55`–`:57`). `matchesElement` answers whether
the element's type is `ElementType.FINAL_DOUBLE_BARLINE`. `applySelectedState` calls
`getSong().replaceTerminal(TerminalType.FINAL_DOUBLE_BARLINE)`. Its presentation and its
availability rules stay as they are.

`getUndoOpName` answers the name of today. Whenever `applySelectedState` runs, the terminal is
selected and is not a final double barline, so it is a `REPEAT_RIGHT`
(`dom/TerminalType.java:25`–`:27`) and the step is named `ACTION_EDIT_OP_CHANGE_REPEAT`
(`ElementTypeAction.java:310`–`:311`). The name comes from the same rule by which `BarTypeAction`
names the replacement of a bar by the type that it replaces, not from a second copy of it. Step 3
places that rule.

`Actions.BARLINE_ACTIONS` (`Actions.java:229`–`:233`) is `StickyUIAction[]`, and
`ScoreDriver.actionFor` changes with it, as D1 states.

**Evidence.**

- It admits the terminal alone (`:56`), and its rules require a single selected element (`:50`).
  So whenever it is enabled, `SelectionCoordinator.isTerminalSelected()`
  (`ui/selection/SelectionCoordinator.java`) is true, `replaceTerminalIfSelected`
  (`ElementTypeAction.java:325`–`:334`) replaces the terminal, and `applySelectedState` returns at
  `:339`–`:341`. It never reaches `createReplacement` or `choose()`.
- `UIAction.enableFromSelection` (`ui/action/UIAction.java:597`–`:600`) asks a `Reflectable`, so
  the enabled state keeps its rule.
- `ide_find_references` on `FinalDoubleBarlineAction` outside its file answers two uses, both in
  `ui/action/Actions.java` (`:101`, `:228`), which hold it as its own type, and it is also an
  element of `ElementTypeAction[] BARLINE_ACTIONS` (`:232`), read by
  `ui/menu/BarlineMenu.java:39`, `ui/component/BarlinePopupButton.java:40` and
  `src/test/java/songscribe/e2e/ScoreDriver.java:321`.

**The con that rules out a subclass of the bar entry.** As a subclass it carries the
`UIAction.EntryChooser` and `UIAction.ElementReplaceable` members (`choose`, `chosenIn`,
`createReplacement`, `plan`) that nothing can reach for it, by the first item of the evidence.

### 2. `PreviewElementAction` is named for something that two of its five subclasses never touch

**Structure.** Rename `PreviewElementAction` to `ElementModifierAction`.

**Evidence.** Its Javadoc (`ui/action/PreviewElementAction.java:29`) states the concept: *An
action that changes the selected elements*. `DynamicMarkingAction` and `FermataAction` require a
single selected element (`DynamicMarkingAction.java:102`, `FermataAction.java:45`) and are no
`UIAction.EntryChooser`, so they never change the preview element.
`jet_brains_type_hierarchy` (sub) answers `DotAction`, `NoteOnlyAction` with its four subclasses,
and the test class `ActionReflectorTest.RestDescribingAction`.

**The con that rules out the present name.** A reader takes the class for the owner of the
preview element, which is `PreviewElementManager` (`ui/component/score/`), and for a base that
every entry chooser has, which `RestModeAction` and `ElementTypeAction` do not.

### 3. Every subclass in production is a `UIAction.ElementModifiable`, and the base does not say so

**Decision:** the structure below; `RestDescribingAction` calls `choose()` only while no element is selected.

**Structure.** The base that confirmation 2 renames declares
`implements UIAction.ElementModifiable<E>` in place of `UIAction.SelectionApplicable<E>`.
`NoteOnlyAction` (`ui/action/NoteOnlyAction.java:33`) and `DotAction`
(`ui/action/DotAction.java:40`) drop their own declaration of it.
`ActionReflectorTest.RestDescribingAction`, which changes no selected element
(`src/test/java/songscribe/ui/action/ActionReflectorTest.java`, its Javadoc and its `plan` that
answers null), extends `ToggleUIAction`, implements `UIAction.EntryChooser<StaffElement>` and drops
`plan`. Its `applySelectedState` calls `choose()` only when `getSelectedElementRange()` is null,
which is what `ui/action/PreviewElementAction.java:41`–`:45` does today with a null plan.
`choose()` may be called only while no element is selected (`ui/action/UIAction.java:189`), and
`testAnActionPerformedWithNoChangeToTheSongDescribesTheSelectionAgain` clicks the action with a
note selected, which its `AvailabilityRules.DEFAULT` allows.

**Evidence.** The hierarchy query of confirmation 2. `NoteOnlyAction.java:33` and
`DotAction.java:40` are the two declarations.

**The con that rules out leaving it.** With `SelectionApplicable` as the bound, a subclass can
answer a `Plan.Replacing`, which puts new elements in place of old ones, under a base whose name
and Javadoc say that the elements stay and are changed.

### 4. The base of the element modifiers owns *a modifier always names its undo step*

**Structure.** The owner of the name is the base that confirmation 2 renames. Step 3 decides the
form. What the owner retires: the field and the override in `DotAction` (`:45`, `:101`),
`AccidentalAction` (`:70`, `:159`), `ArticulationAction` (`:40`, `:91`) and
`DynamicMarkingAction` (`:37`, `:109`), and the override in `FermataAction` (`:50`).

**Evidence.** All five final subclasses answer a non-null `OpName` that is fixed at
construction, at the lines above. `UIAction.getUndoOpName` (`ui/action/UIAction.java:479`) is
`@Nullable`, so no type states that these five always answer one.

**The con that rules out each other owner.** `UIAction` is ruled out by the decision of pass 24a
that the record's *Findings claimed* states, and most actions name no step. `NoteOnlyAction`
leaves `DotAction` with a copy of the field and the override.

### 5. `dom` owns *every element of a duration type is dottable*

**Decision:** the structure below: `Dottable` with its two implementers owns it, and `DotAction` owns none of it.

**Structure.** The owner is `Dottable` with its two implementers in `dom`. Step 3 decides the
form. `DotAction` owns none of it.

**Evidence.** `DotAction.admit` (`ui/action/DotAction.java:106`–`:108`) casts unchecked, with the
comment *every element of a duration type is Dottable*. The type parameter `E` of `DotAction`
exists to name `StaffElement & Dottable`, and both factories answer `DotAction<?>` (`:47`, `:60`).
`jet_brains_type_hierarchy` (sub) on `dom/Dottable.java` answers `NoteElement` and `RestElement`
alone, and (super) on `NoteElement` answers `StaffElement` and `Dottable` alone, so the two share
no type that is both.

**The con that rules out `DotAction` as the owner.** The fact is about which element classes
exist for which `ElementType`, and `DotAction` can only assert it: a third element class of a
duration type that is not `Dottable` compiles. The unchecked cast to `E` does not fail, because of
erasure, and the element fails later, at `element.dots()` in `DotAction.matchesElement`
(`:112`–`:113`) or in the `switch` of `ElementWrite.SetDots.applyTo` (`dom/ElementWrite.java`).

### 6. The breath mark entry is built with an undo name that nothing can reach

**Structure.** The breath mark entry names no undo step. Delete the argument at
`ui/action/ElementTypeAction.java:218`. The key `Strings.ACTION_EDIT_OP_ADD_BREATH_MARK` stays.

**Evidence.**

- The entry admits a breath mark only (`:250`–`:252`), and `matchesElement` (`:272`) is true for
  every breath mark. So for each range that the entry is enabled on, `Reflectable.describes`
  (`ui/action/UIAction.java:142`) is true and `ActionReflector` checks the entry.
- `StickyUIAction.performAction` (`ui/action/StickyUIAction.java:39`–`:50`) returns before
  `applySelectedState` for a checked action, from a shortcut and from a click.
- With no selection, `choose()` writes `EntryState` and makes no edit.
- `ide_search_text` for `ACTION_EDIT_OP_ADD_BREATH_MARK` under `src` answers three places: this
  one, `undo/OpNames.java:126`, which names the insertion, and
  `src/test/java/songscribe/undo/OpNamesTest.java:145`.

### 7. `ModeAction.getMode()` is dead

**Structure.** Delete `ModeAction.getMode()` (`ui/action/ModeAction.java:67`–`:69`). The field
`mode` stays: `:64`, `:73` and `:78` read it.

**Evidence.** `ide_find_references` on `songscribe.ui.action.ModeAction#getMode`, scope
`project_files`, answers zero.

### 8. Defect: a bar entry names its undo step by the first selected element, not by one it changes

**Structure.** `getUndoOpName` takes the type from the first element of the selected range that
the action admits, by `Reflectable.admittedOf` (`ui/action/UIAction.java:154`), and answers no
name when it admits none. It lives where D1 puts the bar name.

**Evidence.** `ui/action/ElementTypeAction.java:302`–`:308` reads
`getSelectedElements().getFirst()`. A bar entry is enabled on a range that holds a note and a
barline, because `Reflectable.appliesTo` (`UIAction.java:131`) needs one admitted element only.
With the range *single barline, note* the double barline entry names the step
`ACTION_EDIT_OP_CHANGE_BARLINE` (`:314`–`:315`). With *note, single barline* the first element is
the note, both tests fail, and `:318` answers null, so the same replacement of the same barline
gets the name of its main change instead.

### 9. What stays: `ModeAction` and `CycleModeAction` are two types

**Structure.** No change of type.

**Evidence.** `ModeAction` is a `MirroredUIAction` with a check mark that follows the mode
(`ui/action/ModeAction.java:76`–`:79`). `CycleModeAction` is a plain `UIAction` with no check
mark, a shortcut and one more availability flag (`ui/action/CycleModeAction.java:38`–`:41`), and
`ui/component/ModeCycleButton.java:52`–`:54` depends on that difference.

**The con that rules out one type.** A cycle entry in `ModeAction` would need a mode that it does
not have and a check mark that it must never show.

### 10. What stays: `RestModeAction` is outside the hierarchy of the element modifiers

**Structure.** No change of type.

**Evidence.** It implements `UIAction.EntryChooser` alone
(`ui/action/RestModeAction.java:34`), and its rules require an empty selection (`:49`), so it
never changes a selected element. `applySelectedState` (`:81`–`:83`) only chooses.

**The con that rules out a place under the modifier base.** It would have to answer a write for
elements that it never changes.

### 11. What stays: `NoteOnlyAction` is the base of the four note modifiers, and `DotAction` is beside it

**Structure.** No change of type.

**Evidence.** `NoteOnlyAction.admit` (`ui/action/NoteOnlyAction.java:49`–`:51`) and `RULES`
(`:35`–`:42`) are shared by `AccidentalAction`, `ArticulationAction`, `DynamicMarkingAction` and
`FermataAction`. `DotAction.admit` (`ui/action/DotAction.java:107`–`:108`) admits rests too.

**The con that rules out dissolving it into its base.** Each of the four would state the note
test and the rules again.

### 12. What stays: `FermataAction` and `DynamicMarkingAction` are not one attachment action

**Structure.** No change of type.

**Evidence.** Both write `ElementWrite.PutAttachment` and `ElementWrite.RemoveAttachment`
(`ui/action/FermataAction.java:60`–`:64`, `ui/action/DynamicMarkingAction.java:124`–`:128`). They
differ in what matches: any fermata (`FermataAction.java:56`), against a dynamic of one type
(`DynamicMarkingAction.java:119`–`:120`). `DynamicMarkingAction` alone has a rule of its own, for
a note inside a hairpin (`:131`–`:134`).

**The con that rules out one type.** It would take a nullable dynamic type and a rule that
applies to one of the two attachment kinds, which is the kind test that D1 is about.

### 13. What stays: one class for each kind of mark, with an instance for each value

**Structure.** `DotAction` (two instances by `Dots`), `AccidentalAction` (five by `Accidental`),
`ArticulationAction` (two by `ArticulationType`) and `DynamicMarkingAction` (six by
`DynamicType`) stay as they are: the value is data, and no class tests it to select behavior.

**Evidence.** Each class reads its value only to compare it or to build its write:
`DotAction.java:113`–`:132`, `AccidentalAction.java:172`–`:215`, `ArticulationAction.java:96`–`:117`,
`DynamicMarkingAction.java:118`–`:127`.

### 14. What stays: `ModeDidChangeNotification` is one type that carries the mode

**Structure.** No change of type.

**Evidence.** `ide_find_references` on the class answers five handlers that read or react to it:
`ScoreViewController.java:404`, `PreviewElementManager.java:135`, `LastInsertion.java:91`,
`ModeCycleButton.java:60`, `ModeAction.java:77`. It extends
`CommandAvailabilityDidChangeNotification`, which `UIAction.java:532`–`:535` handles once for
every action.
