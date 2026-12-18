# Pass 14c — Findings, step 3: unrepresentable states and placement

**Counts.**

- **Guards retired: 13**, in seven items. C1: the `@Nullable PrefsKey` (1). C2: the
  `InsertionPointMode.isActive()` guard (1). C3: the four controller copies of the focus guard,
  which move into one place (4). C5: the `range == null` returns of `cut` and `copy` (2). C6: the
  three `getRange() == null` returns in `toggleBeam`, `toggleGlissando` and `toggleFall` (3). C7:
  the `getActiveLine() != null` check of `selectAllElements` (1). C8: the `file == null` return of
  `revertToSaved` (1). C5 and C8 become a throwing `require…` accessor, as
  `guides/conventions/null-handling.md` requires of a precondition; the other five go with nothing
  in their place.
- **Types introduced to carry a runtime-checked invariant: 1.** C1's `PreferenceToggleAction`
  carries "this toggle has a preference key", which the constructor now checks with
  `if (prefsKey != null)` in two places.

## Decisions

None. Every fork below has one structure with no real downside, and each item says which
alternative its con rules out.

## Confirmations

**Decision:** Confirmed as written, except C3, C5, C7, C9 and C10, which carry their own line, and
C12, which the advisor check added.

### C1. A preference-bound toggle is a type, `PreferenceToggleAction`, with a non-null key

- **Structure.** New `abstract class PreferenceToggleAction extends SelectableUIAction` in
  `ui/action`, with one constructor that takes a non-null `PrefsKey`. It reads the preference
  into the selected state in its constructor, and it overrides `performAction` as `final` to
  write `Prefs.put(prefsKey, isSelected())`. `LoopPlaybackAction` and `PlayWithRepeatsAction`
  extend it. `SelectableUIAction` loses the `prefsKey` field, the eight-parameter constructor
  with `@Nullable PrefsKey`, its `if (prefsKey != null)` read, and the `performAction` override
  whose Javadoc says a subclass must call `super.performAction(e)` or its preference is never
  written (`ui/action/SelectableUIAction.java:38`, `:69-85`, `:101-110`). The seven-parameter
  constructor (`:57-67`) calls the `UIAction` constructor directly.
- **Evidence.** The null is passed from one place: `ide_find_references` on the
  eight-parameter constructor → `SelectableUIAction.java:66` (`null`), `LoopPlaybackAction.java:34`
  and `PlayWithRepeatsAction.java:34` (the only two that pass a key). `ide_find_references` on
  `SelectableUIAction.performAction(ActionEvent)` → no override calls it. So the key is `null`
  for every other `SelectableUIAction` and the write path exists for two.
- **Ruled out.** Keeping the nullable field: `@Nullable` is the flag for "which invariant should
  have made this total", the invariant is "an action either has a key or is a different type", and
  the `super.performAction` obligation is a convention that nothing enforces. Binding the
  selected state to `Prefs.booleanProperty(key)` (as `PreferencesDialog.java:357` does for its
  checkboxes): its pro is that a write to the preference from elsewhere reaches the menu check
  mark, but `ide_find_references` on `PrefsKey.LOOP_PLAYBACK` and `PrefsKey.PLAY_WITH_REPEATS`
  finds no production writer except the action (`PrefsUpgrade` runs before any action exists;
  `PlayBlockedByLintTest.java:72` is a test), so it needs an adapter over an `Action`'s
  `SELECTED_KEY` that has no other use.

### C2. The `InsertionPointMode.isActive()` guard in the pasteboard path is dead — delete it

- `ScoreViewController.pasteboardIsUnavailable` (`ui/component/ScoreViewController.java:633-638`)
  is commented as covering "any non-action dispatch path". `ide_find_references` on `cut()`,
  `copy()`, `delete()` and `paste()` → one caller each, `CutAction`, `CopyAction`, `DeleteAction`
  and `PasteAction.perform` (`PasteboardAction.performAction` is the only route to them). Those
  four actions are `UIAction`s whose `updateEnabledState` starts with
  `enableFromInsertionPointMode()` (`UIAction.java`, `updateEnabledState`; its Javadoc: "no
  per-action flag opts out"), and `PasteboardAction.updateEnabledState` is `final` and calls
  `super` first. A disabled `Action` is never performed by a menu item or an accelerator.
  `ide_find_references` on `UIAction.perform(Object)` → `ActionGroup.select`,
  `CycleModeAction`, `ModeCycleButton`, `MainFrame.installDesktopHandlers`,
  `LineComponent.pressed`, `DurationToolbar`: none of them reaches a pasteboard action.
- The guard goes, with its comment. This settles the `→ Step 3` item on this guard.

### C3. The score-focus guard lives once, in `PasteboardAction.performAction`; the four controller methods are unguarded

**Decision:** As written, with one correction. `PasteAction` does carry
`Flag.DISABLE_WHEN_EDITING_TEXT` (`PasteAction.java:45`); its focus guard is still live, because
focus can sit on a component that is not a text field. The comment in `ScoreViewController.paste`
(`:1074-1076`) names `handlePasteboardOp`, which does not exist: rewrite it.

- **Structure.** `PasteboardAction.performAction` (`ui/action/PasteboardAction.java:102-105`)
  returns when `!getScoreView().isFocusOwner()`, then calls `perform…`. `ScoreViewController.cut`,
  `copy`, `delete` and `paste` lose their leading
  `if (pasteboardIsUnavailable()) { return; }`, and `pasteboardIsUnavailable` is deleted.
- **Why the guard itself stays.** A producer exists: a menu click or an accelerator reaches
  these actions while a text field holds focus, because none of the four carries
  `Flag.DISABLE_WHEN_EDITING_TEXT` (`CutAction.java:44-47`, `CopyAction.java:44-47`).
- **Ruled out.** Leaving the focus check in the controller: after C2 each of four methods
  begins with the same `if (!score.isFocusOwner()) { return; }`, a repeated conditional. The only
  callers of those four methods are the four actions (C2's query), so nothing is lost by moving it
  to the one method they share.
- **Stays, not moved.** `ScoreViewController.deselect`'s own `score.isFocusOwner()` check
  (`:1096-1100`): it has three callers (`ScoreInputHandler.java:132`, `DeselectAction.java:52`,
  `makeFirstSecondEnding` `:339`) and `findings-2.md` C2 settled that the self-call keeps the
  focus check.

### C4. `PasteboardAction.perform(ScoreViewController)` collides with `UIAction.perform(Object)` — defect, rename

- `PasteboardAction.java:100` declares `protected abstract void perform(ScoreViewController)`
  beside the inherited public `UIAction.perform(@Nullable Object source)` (`UIAction.java:463`).
  The two are overloads, not an override: a call `CUT_ACTION.perform(someController)` from
  inside `songscribe.ui.action` compiles against the protected one and skips the undo-op-name
  bracket that `UIAction.perform` → `actionPerformed` opens. Fix: rename the hook to
  `performOn(ScoreViewController)`, and the four overrides with it (`CutAction.java:58`,
  `CopyAction.java:57`, `PasteAction.java:56`, `DeleteAction.java:68`).

### C5. `cut` and `copy` take the range through `SelectionCoordinator.requireRange()`

**Decision:** As written, and `requireSelectedLine` (`ScoreViewController.java:196-204`) moves onto
`SelectionCoordinator` beside `requireRange()`, because the coordinator owns the selection both
accessors read.

- **Evidence that the `range == null` returns are dead.** `ScoreViewController.cut`
  (`:640-653`) and `copy` (`:717-728`) return when `getRange()` is `null`. Their only callers are
  `CutAction` and `CopyAction`, whose `hasOperand` is `getSelectionSize() > 0`
  (`CutAction.java:52-55`), and `SelectionCoordinator.getSelectionSize` is `range.range().size()`
  or `0` when `getRange()` is `null` (`ui/selection/SelectionCoordinator.java`). So an enabled
  Cut or Copy implies a range.
- **Structure.** `SelectionCoordinator.requireRange()` returns `Selection.Range` and throws
  `RuntimeError.exit("no range selected")`, as `requireSelectedLine()` does for the line
  (`ScoreViewController.java:196-204`). `cut` and `copy` call it. `paste` and `delete` keep
  `getRange()`: for them no range is a real case (paste enters paste mode; delete also acts on
  a target and on a whole line).
- **Ruled out.** The early return: a mis-enabled action would do nothing and say nothing, which
  is the failure `design.md` names for a dead guard.

### C6. The three `getRange() == null` returns in `toggleBeam`, `toggleGlissando` and `toggleFall` are duplicates — delete

- `ScoreViewController.java:233-240`, `:292-298`, `:300-306` return when `getRange()` is
  `null`, then call `operations.toggleBeaming()`, `toggleGlissando` or `toggleFall`. Each of
  those begins with `selectedRange() == null → return` on the same coordinator
  (`MusicEditOperations.java:79-84`, `:220-226`, `:236-242`). So the controller's check never
  decides anything the operation does not decide again.
- Dead for the caller too: `ide_find_references` → `ToggleNotationAction.java:60`, `:105`, `:128`
  are the only references, and its `enableFromScoreRule` is `canToggle.test(controller)`, which
  is `operations.canToggleBeaming/Glissando/Fall`, each `range != null && …`.
- The guards go. `toggleTie` (`:325`) has none already, so the four now read alike. The
  matching guards inside `MusicEditOperations` are not this item's (see the report).

### C7. `selectAllElements` loses its `getActiveLine() != null` check

**Decision:** Both checks are dead, not only the controller's. `selectAll` has one caller chain,
`SelectAllElementsAction` (`:69`) → `ScoreViewController.selectAllElements` (`:1104`), and the
enabled action guarantees an active line and `effectiveElementCount() > 0`
(`SelectionCoordinator.java:443-446`). Delete the controller's check. In
`SelectionCoordinator.selectAll`, the `line == null` return becomes a throwing precondition, and
the count `< 0` return goes the same way.

- `ScoreViewController.java:1102-1108` checks `selectionCoordinator.getActiveLine() != null`,
  then calls `selectAll()`, whose first statement is `getActiveLine() == null → return`
  (`SelectionCoordinator.selectAll`). The same fact is checked twice; the coordinator's check
  stays because it protects the coordinator's own contract, and the controller's goes. The
  controller then calls `selectionChanged()` and `repaint()` after a `selectAll()` that did
  nothing, which changes no pixel.

### C8. `revertToSaved` takes the file through `SongDocument.requireFile()`

- `MainFrame.revertToSaved` (`ui/component/MainFrame.java:978-983`) returns when
  `scoreView.getDocument().getFile()` is `null`. `ide_find_references` → one caller,
  `RevertToSavedAction.performAction` (`:77`), whose `updateEnabledState` requires
  `document.getFile() != null` (`:57`).
- `SongDocument.getFile()` stays `@Nullable`: an unsaved document is the honest partial case
  (`SongDocument.java:94`). Add `requireFile()` that throws `RuntimeError.exit`, and call it
  here. The return is dead.

### C9. `Actions.resetToDefaults` takes the controller from the `ResetHandler`, not from `MainFrame.getInstance()`

**Decision:** As written, except that `ResetHandler` holds the `ScoreViewController`, not the
frame: `Actions.initialize` already requires the score view (`MainFrame.java:244`), so the
controller exists when the handler is built.

- `Actions.java:377` calls `MainFrame.getInstance().getScoreViewController().rebuildPreviewElement()`.
  `Actions.initialize(MainFrame)` already holds the frame and constructs `ResetHandler`
  (`new ResetHandler()` at its start), and `resetToDefaults` has the one caller
  `ResetHandler.documentDidLoad` (`ide_find_references`).
- **Structure.** `new ResetHandler(mainFrame)` keeps the frame; `documentDidLoad` calls
  `resetToDefaults(mainFrame.getScoreViewController())`, and `resetToDefaults` takes the
  controller as a parameter. The controller is read when the document loads, as every other
  action reads it (`UIAction.getScoreViewController`, `UIAction.java:383`), so the handler does
  not need it to exist when `initialize` runs.
- **Ruled out.** A `@Handler` in `ScoreViewController` for `DocumentDidLoadNotification` that
  rebuilds the preview: it must run after `ResetHandler` (HIGH) and the controller's other
  handler runs at `ABOVE_HIGH` (`TUPLET_INFO_CACHE_PRIORITY`), so the order would rest on a
  priority number in a second class. Leaving the singleton reach: `Actions` is handed the frame
  at its one entry point and then ignores it for this call.

### C10. `LinePlacement` stays in `ui/component`; the "needs a selected line" fact moves onto it

**Decision:** As written, and the enum's Javadoc sentence and the comment at
`ScoreViewController.java:217-218` that restate the fact are deleted.

- **Placement stays.** `LinePlacement` (`ui/component/LinePlacement.java`) is the argument of
  `ScoreViewController.insertLine`, whose switch needs the selected line; its only caller is
  `InsertLineAction` (`ide_find_references` on `insertLine`). It sits with the controller, as
  `InputHandlerCallback` does. The per-placement action command and accelerator
  (`InsertLineAction.getActionCommand`, `getAcceleratorModifiers`) are UI data and stay on the
  action.
- **Move.** The enum's Javadoc states that "the two relative variants need a selected line",
  and `InsertLineAction.updateEnabledState` re-derives it as `type == LinePlacement.ADD_AT_END`
  (`InsertLineAction.java:91`). `LinePlacement` gets `requiresLineSelection()`, and the action
  asks it. The enum owns the fact, the action no longer enumerates one constant.
- **Rename.** `InsertLineAction`'s field and parameters named `type` (`:33`, `:50`, `:64`, `:72`)
  become `placement`; the name is left over from `InsertLineCommand.Type`.
- **Stays.** `requireSelectedLine()` (`ScoreViewController.java:196-204`) and its use in
  `insertLine`: a throwing precondition, which is the form null-handling requires. Its
  producer is closed: `InsertLineAction.updateEnabledState` enables the two relative variants
  only when `hasLineSelection()`.

### C11. What stays

- `ScoreViewController.editLastInsertion`'s two guards (`:250-262`). The playing check has a
  producer: the key binding in `ScoreInputHandler.registerLastInsertionBinding` is not gated by
  any action's enabled state, as the comment there says. `insertion == null` is the honest
  partial case: no insertion has been made yet.
- `ScoreViewController.paste`'s `fragment == null || fragment.elements().isEmpty()` and
  `range == null` (`:1060-1075`). No selection is a real state of a paste (it enters paste
  mode), and `PasteAction`'s enabled state is not shown to exclude an empty clipboard, so the
  fragment check stays.
- `ScoreViewController.delete`'s branches on the selection (`:732-`): the lyric, range, target and
  whole-line cases are the cases of the selection, not guards.
- `SelectableUIAction`'s seven-parameter constructor and the rest of its subclass tree: C1 changes
  nothing there.
- `MainFrame.performStartupAction` (`:414`) calls `getInstance()` from a `static` method of the
  same class; the singleton's owner is row 25, and `findings-2.md` settled that call.
- `ToggleNotationAction`'s `Predicate`/`Consumer` pair, `StemDirectionAction`'s `Consumer`, and
  the `Hairpin.Kind` and `TupletGrade` arguments of `addHairpin` and `toggleTuplet`: each already
  carries its value in a type.

### C12. The range guards of the `MusicEditOperations` mutators

**Decision:** Added by the advisor check. `MusicEditOperations` is held only by the controller
(`ScoreView.java:255`), so each mutator has one caller chain.

- **Dead, seven.** `toggleBeaming`, `toggleTie`, `toggleGlissando`, `toggleFall`
  (`ToggleNotationAction:60`, `:81`, `:105`, `:128`), `toggleTuplet` (`TupletAction:143`),
  `addHairpinToSelection` (`HairpinAction:99`) and `modifyStemDirection` (`StemDirectionAction:48`,
  `:61`): each action carries `REQUIRES_SELECTION` or `REQUIRES_MULTIPLE_SELECTION`. Each
  `selectedRange() == null → return` becomes a private `requireSelectedRange()`, which returns
  `coordinator.requireRange().toElementSelection()`. The eligibility halves of those guards
  (`site == null`, `Applicable`) stay.
- **Live, one, made dead.** `makeFirstSecondEnding`: `FirstSecondEndingAction` has no selection
  flag, and its range test runs only in `validate()`, which `menu/NotationMenu.java:102` calls when
  the menu opens; every base handler enables it again. `FirstSecondEndingAction` overrides
  `enableFromScoreRule()` with `canMakeFirstSecondEnding()`, and `validate()` and the menu listener
  are deleted. The mutator then uses `requireSelectedRange()` and keeps its `Spanned` half.
- **Stays.** Every `range != null` in the `can…` predicates: they decide the enabled state, and
  `false` is their total answer for no range.
