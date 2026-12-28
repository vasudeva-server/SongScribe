# Findings — pass 24f, step 3

Paths are relative to `src/main/java/songscribe/ui/`.

**Guards retired: 0** (`@Nullable` among them: 0). **Types that carry an invariant the code checks at runtime: 1**
(decision 1: `requireSingleSelectedElement`, `selection/SelectionCoordinator.java:366`).

## Decisions

### 1. A supertype carries the availability rules of the three selection-mark commands

**Decision:** Structure A: a package-private `abstract class AttachmentOpenAction extends UIAction` in `action/`. Its
constructor takes `MainFrame`, `ActionPresentation`, the opener (`Consumer<? super MainFrame>`) and
`UIAction.Flag... extraFlags`, not an `AvailabilityRules` (`requiring` and `onSelectedLine` replace what they are
given, so a subclass's own `requiring` would be discarded without a sign). It passes to `UIAction`
`AvailabilityRules.DEFAULT.requiring(SINGLE).onSelectedLine(DISABLES).and(DISABLE_WHEN_PLAYING,
DISABLE_WHEN_EDITING_TEXT, OPENS_DIALOG).and(extraFlags)`. `BeatChangeAction` and `TempoChangeAction` pass
`Flag.DISABLE_WHEN_BAR_SELECTED`, and `AnnotationAction` passes none. The supertype redeclares `enableFromOwnRule` as
`abstract`, because each opener has a further precondition that only the override meets
(`dialog/AttachmentDialogController.java:119` to `:141`; overrides at `action/AnnotationAction.java:48`,
`action/BeatChangeAction.java:51`, `action/TempoChangeAction.java:53`). `performAction` is `final` and runs the opener.
The three classes stay `final` with their factories. `KeyChangeAction` stays outside, and the openers stay on
`AttachmentDialogController`.

**The invariant.** `AnnotationAction`, `BeatChangeAction` and `TempoChangeAction` each must require a single
selection and be off on a selected line, because the opener that each calls reads
`requireSingleSelectedElement` (`dialog/AttachmentDialogController.java:151`), which exits the app otherwise. Each of
the three writes `requiring(SelectionRequirement.SINGLE).onSelectedLine(LineRule.DISABLES)` and the flags
`DISABLE_WHEN_PLAYING`, `DISABLE_WHEN_EDITING_TEXT` and `OPENS_DIALOG` itself (`action/AnnotationAction.java:40`,
`action/BeatChangeAction.java:38`, `action/TempoChangeAction.java:40`).

**Structure A: a package-private supertype.** `abstract class AttachmentOpenAction extends UIAction` in `action/`.
The supertype sets the selection requirement, the line rule and the common flags, takes only the flags that a command
adds, and runs the opener.

- Pros: no subclass of the supertype can be built without the two rules that its opener requires. The rule expression
  exists once. It has the form of `DialogOpenAction`, which adds `OPENS_DIALOG` to the rules it is given
  (`action/DialogOpenAction.java:42`).
- Cons: the three openers are `public static` (`dialog/AttachmentDialogController.java:123`, `:133`, `:143`), so an
  action that extends `UIAction` can still call one with other rules. Their Javadoc precondition covers that caller.
  To close this, the action reads the selection and element-taking openers become public, which the **Decision:** of
  `findings-2.md` item 5 rules out.

**Structure B: one shared `AvailabilityRules` constant** that the three pass to `UIAction`.

- Pros: the expression exists once, with no new type.
- Cons: each command is free to omit the constant and pass other rules to `UIAction`. The command is then
  enabled with no selection, and `requireSingleSelectedElement` exits the app.

`KeyChangeAction` (`action/KeyChangeAction.java:51`) is under neither: it requires no selection and opens no dialog
from `performAction`. The openers stay on `AttachmentDialogController`.

## Confirmations

**Decision:** Confirmed as written, except the entries that carry their own line.

### 2. `SongDocument` answers whether it can go back to its saved state

**Structure.** `SongDocument` gets `public boolean canRevertToSaved()`: `file != null && undoHistory.isModified()`.
`RevertToSavedAction.enableFromOwnRule` returns it. `MainFrame.revertToSaved` keeps `requireFile()`.

**Evidence.** `action/RevertToSavedAction.java:45` to `:48` reads two values of one `SongDocument` and combines them.
Both are its state (`component/SongDocument.java`), and `markSavedTo` changes the two together.

**Ruled out: `Optional<File>` that answers the file to revert to, used by the action and by
`MainFrame.revertToSaved`.** `revertToSaved` needs only a file, and can reload an unmodified document. The query
would make it exit for a state that it handles, and it would still throw on the empty answer, so no guard goes.

### 3. `requireFile` stays

**Structure.** `SongDocument.requireFile` and its call in `MainFrame.revertToSaved` stay.

**Evidence.** `ide_find_references` on `SongDocument#requireFile()` answers one caller,
`component/MainFrame.java:1028`. The file is nullable because a new document has none, and the enabled state of the
command and its performance are separate calls, so no type carries the file from one to the other.

### 4. `MainFrame` minimizes its window

**Structure.** `MainFrame` gets `public void minimize()` beside `toggleZoom()`, which holds
`setExtendedState(getExtendedState() | Frame.ICONIFIED)`. `MinimizeWindowAction.performAction` calls it.

**Evidence.** `action/MinimizeWindowAction.java:51` and `:52` compute the new state of the frame from its present
state. The sibling command calls `MainFrame.toggleZoom` (`component/MainFrame.java:794`,
`action/ZoomWindowAction.java:56`).

**Ruled out: the action keeps the statement.** The bit operations on the state of the main window are then in two
classes, and a second way to minimize has to copy them out of an action.

### 5. `DialogOpenAction` is abstract

**Structure.** `DialogOpenAction` is `abstract`, and its constructor is `protected`.

**Evidence.** `ide_find_references` on `songscribe.ui.action.DialogOpenAction` answers two `extends` and no `new`.
The class and its constructor are `public` (`action/DialogOpenAction.java:32`, `:36`).

### 6. The two window commands share one rules constant

**Decision:** A package-private `ZoomWindowAction.WINDOW_RULES` that `ZoomWindowAction` and `MinimizeWindowAction`
pass, with the comment once. `FocusScoreAction`, `ToggleMessagesAction` and `PreferencesOpenAction` stay outside.

**Structure.** `ZoomWindowAction` gets `static final AvailabilityRules WINDOW_RULES =
AvailabilityRules.DEFAULT.and(Flag.ENABLED_DURING_GRACE_ENTRY)` with the comment "Changes the window only; the
document is untouched." Its constructor and that of `MinimizeWindowAction` pass it.

**Evidence.** The expression and its comment are the same at `action/ZoomWindowAction.java:49` and
`action/MinimizeWindowAction.java:44`. It is the form of `ZoomAction.ZOOM_RULES` (`action/ZoomAction.java:44`).

**Ruled out: one constant for every command that changes no document** (`FocusScoreAction`,
`ToggleMessagesAction` and `PreferencesOpenAction` also). `ENABLED_DURING_PLACEMENT` is deliberately absent from
`ToggleMessagesAction` (`action/ToggleMessagesAction.java:58`; `findings-2.md` item 7, **Decision:**). A shared
constant that gains that flag for the window commands would enable the Messages toggle during a placement.
`PreferencesOpenAction` has the same expression (`action/PreferencesOpenAction.java:44`) for a different reason
(`:38` to `:39`): a preference change keeps the grace entry going.

### 7. What stays: the `@Nullable` next stop of `ZoomAction`, and its guard

**Structure.** `nextStop` stays `Function<ZoomPercent, @Nullable ZoomStop>`, and `performAction` keeps
`RuntimeError.exit` for the null (`action/ZoomAction.java:93`). `stopFromPresentPercent` stays `@Nullable`.

**Evidence.** `ZoomStop.above` and `ZoomStop.below` are lookups that miss at a limit (`ZoomStop.java:60`, `:74`), and
`enableFromOwnRule` reads that miss to turn the command off. `UIAction.perform` performs a disabled action
(`action/UIAction.java:466`), so the type cannot show that the lookup answers there.

**Ruled out: a total query that answers the limit stop, or a `performAction` that does nothing.** The first hands
back a plausible stop for a request with none, and the second fails with no sign. Both hide a command that was
performed while off.

### 8. What stays: `openAt` returns when the command is off

**Structure.** `SongSettingsOpenAction.openAt` keeps `if (!updateEnabledState()) return false`.

**Evidence.** It is reached by a double-click on the header (`component/score/TitleComponent.java:57`,
`component/score/LineComponent.java:559`), which the user can make during playback or a grace note entry.

### 9. What stays: `FocusScoreAction` makes two calls on `MainFrame`

**Decision:** `performAction` keeps `focusScore()` and then `syncScoreAction()`.

**Structure.** `performAction` keeps `focusScore()` and then `syncScoreAction()`.

**Evidence.** The other callers of `focusScore` (`component/MainFrame.java:408`, `:766`) flip no check mark. The sync
is owed to the click on the menu item, as the Javadoc of `syncScoreAction` states
(`component/MainFrame.java:784`).

**Ruled out: `focusScore` calls the sync.** The sync would run for two callers that have no check mark to undo, and
the method would hold an obligation that belongs to the click (`component/MainFrame.java:784` to `:787`). The focus
move is asynchronous (`:774` to `:777`), so the call reads the old owner in either place, and the listener at `:781`
syncs when the focus moves.

### 10. No other type change

**Structure.** No enum or wrapper type is added for the arguments of `OpenRecentAction(MainFrame, String, Path)`,
`ToggleMessagesAction.setPanelShown(boolean)` or `ZoomStopShortcut(ZoomStop, int)`. The single flag
`DISABLE_WHEN_PLAYING` of the file commands stays at each command.

**Evidence.** No two arguments of one type are adjacent. The boolean of `setPanelShown` is the selected state and
selects no mode; its one caller is `component/MainFrame.java:709`. The target holds no `*Utils` or `*Helper` class,
and no `@Nullable` or guard other than those of items 3, 7 and 8.
