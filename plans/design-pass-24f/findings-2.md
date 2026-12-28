# Findings — pass 24f, step 2

Paths are relative to `src/main/java/songscribe/ui/`.

## Class design

### Decisions

None.

### Confirmations

**Decision:** Confirmed as written, except the entries that carry their own **Decision:** line.

#### 1. `CloseWindowAction` dissolves into `QuitAction`

**Structure.** `CloseWindowAction` is deleted. `QuitAction` gets a second factory, as `ZoomAction` has two:
`createQuitAction(MainFrame)`, with the presentation that `QuitAction.presentation()` builds today, and
`createCloseWindowAction(MainFrame)`, with `ActionPresentation.named(Strings.get(Strings.ACTION_FILE_CLOSE))` and
no command and no accelerator, as today. The private constructor takes the `ActionPresentation`. The rules, the
comment on them and `performAction` exist once. `Actions.initialize` (`action/Actions.java:290`) calls
`createQuitAction`, and `MenuController.initFileMenu` (`menu/MenuController.java:128`) calls
`createCloseWindowAction`.

**Evidence.** The two classes are one concept, a request to quit, and only the presentation varies:

- `performAction` is `Shutdown.requestQuit()` in both (`action/QuitAction.java:61`,
  `action/CloseWindowAction.java:46`);
- the rules are `AvailabilityRules.DEFAULT` in both, under the same comment on `ENABLED_DURING_GRACE_ENTRY`
  (`action/QuitAction.java:42`, `action/CloseWindowAction.java:34`);
- `plans/design-pass-register/settled-promises.md:431` treats the close of the window as a quit.

`ide_find_references` on `songscribe.ui.action.CloseWindowAction` answers one use outside the class, the call in
`MenuController.initFileMenu`.

**Ruled out: two classes.** The rule that a quit is off during a grace note entry, and its reason, are then stated
at two places. A change of when a quit is allowed that reaches `QuitAction` only leaves File > Close with the old
rule.

#### 2. `QuitAction` is final, and its name constant is private

**Structure.** `QuitAction` is `final`, and its constructor is `private`. The constant `NAME` is deleted, and the
method that builds the presentation of the Quit command holds the string in a local.

**Evidence.**

- `ide_find_references` on `songscribe.ui.action.QuitAction` answers no `extends`: the uses are the class itself and
  `action/Actions.java:147` and `:290`. The class is not `final` (`action/QuitAction.java:34`) and its constructor is
  `protected` (`:44`).
- `ide_find_references` on `songscribe.ui.action.QuitAction#NAME` answers one use, `action/QuitAction.java:49`. The
  constant is `public` (`:36`), and it hides `javax.swing.Action.NAME`, which every `UIAction` inherits and
  `action/ZoomAction.java:97` reads as `getValue(NAME)`.

#### 3. `PreferencesOpenAction` takes the form of the other single actions

**Structure.** `PreferencesOpenAction` is `final`, its constructor is `private`, and it has
`public static PreferencesOpenAction createAction(MainFrame)`. `Actions.initialize` (`action/Actions.java:286`)
calls the factory.

**Evidence.** `ide_find_references` on `songscribe.ui.action.PreferencesOpenAction` answers no `extends` and one
`new`, at `action/Actions.java:286`. The class is not `final` (`action/PreferencesOpenAction.java:27`) and its
constructor is `public` (`:33`). Every other action of the target that `Actions` or `MenuController` builds once is
`final`, with a private constructor and `createAction`.

#### 4. `OpenRecentAction` is final, and loses a suppression that suppresses nothing

**Structure.** `OpenRecentAction` is `final`. The `@SuppressWarnings("ParameterNameDiffersFromOverriddenParameter")`
on its constructor is deleted. The constructor stays `public`, because `MenuController.rebuildOpenRecentMenu`
(`menu/MenuController.java:169`) builds one action for each recent file.

**Evidence.** `ide_find_references` on `songscribe.ui.action.OpenRecentAction` answers no `extends`. The class is
not `final` (`action/OpenRecentAction.java:28`). The suppression (`:32`) is on a constructor, and a constructor
overrides nothing.

#### 5. What stays: `DialogOpenAction` has two subclasses, and eight actions name `Flag.OPENS_DIALOG` themselves

**Decision:** As the structure states: `DialogOpenAction` keeps its two subclasses, and the eight actions stay on
`UIAction`.

**Structure.** `DialogOpenAction` stays the supertype of `SongSettingsOpenAction` and `PreferencesOpenAction` only.
It varies by the dialog type and by the factory that builds the dialog from the `MainFrame`. `AnnotationAction`,
`BeatChangeAction`, `TempoChangeAction`, `KeyChangeAction`, `AboutOpenAction`, `OpenAction`, `SaveAsAction` and
`PrintAction` extend `UIAction` and put `Flag.OPENS_DIALOG` into their rules.

**Evidence.** `guides/conventions/dialogs.md:18` permits both forms. `ide_find_references` on
`songscribe.ui.action.DialogOpenAction` answers the two `extends` and no `new`. For each action that stays outside:

- `AboutOpenAction`: `AboutDialog` extends `JDialog`, and its Javadoc states why it is not a `BaseDialog`
  (`dialog/AboutDialog.java`), so it is outside the bound `T extends BaseDialog` (`action/DialogOpenAction.java:32`).
- `KeyChangeAction`: `performAction` enters the insertion point mode, and the dialog opens when that mode ends
  (`action/KeyChangeAction.java:59`, `:84`). `DialogOpenAction.performAction` opens the dialog at once.
- `OpenAction`, `SaveAsAction` and `PrintAction` show a file window or an alert of `MainFrame` and `OptionDialogs`,
  and no `BaseDialog`.

**Ruled out: `AnnotationAction`, `BeatChangeAction` and `TempoChangeAction` as subclasses of `DialogOpenAction`.**
The factory of a `DialogOpenAction` gets the `MainFrame` only. The dialog of each of the three is built for the one
selected element, which `AttachmentDialogController.openOnSelection` reads once for the three with
`requireSingleSelectedElement` (`dialog/AttachmentDialogController.java`, `openOnSelection`). As subclasses, each
action would read the selection in its own factory, and the private factories `annotationDialog`,
`beatChangeDialog` and `tempoChangeDialog` would become public, so a caller could build a mark dialog for an element
that is not the selection.

**Ruled out: three public openers on `AttachmentDialogController` that take only the `MainFrame` and return the
dialog unshown, as the factory of a `DialogOpenAction`.** The controller would hand out an unshown dialog beside
`edit` (`dialog/AttachmentDialogController.java:97`), which builds and shows in one call, so the showing of a mark
dialog would live in two classes.

#### 6. What stays: one class for each command

**Decision:** One class for each command. The two recurring sequences are removed by items 1 and 7.

**Structure.** No class of the target is replaced by a general action that takes its presentation, its rules and its
effect as arguments. `AnnotationAction`, `BeatChangeAction` and `TempoChangeAction` stay three classes, and so do
`NewAction`, `OpenAction`, `SaveAction`, `SaveAsAction`, `ClearRecentsAction`, `PrintAction`, `ZoomWindowAction`,
`MinimizeWindowAction` and `FocusScoreAction`.

**Evidence.** Between any two of these classes, each part differs: the presentation, the flags, the rule of
`enableFromOwnRule` where there is one, and the effect. Statement sequences recur in two pairs only: the pair of item
1, and the rules expression with its comment in `ZoomAction` (`action/ZoomAction.java:81`) and `ZoomStopAction`
(`action/ZoomStopAction.java:60`), which item 7 corrects.

**Ruled out: one general class.** The type is how callers reach what one command alone has:
`Actions.SONG_SETTINGS_ACTION.openAt` (`component/score/TitleComponent.java:57`,
`component/score/LineComponent.java:559`), `Actions.TOGGLE_MESSAGES_ACTION.setPanelShown`
(`component/MainFrame.java:709`) and `ZoomStopAction.getZoomStop` (`action/Actions.java:346`). The rule of an action
is the override `enableFromOwnRule` (`action/UIAction.java`), which reads `getScoreView()` and
`getMusicEditOperations()` of the action. A general class would take that rule as a function of the action, which is
the same override in another form.

#### 7. What stays: `ZoomAction` is one class for two commands, and `ZoomStopAction` is its own class

**Decision:** The two classes stay. `ZoomAction` gets one package-private constant,
`static final AvailabilityRules ZOOM_RULES = AvailabilityRules.DEFAULT.and(Flag.ENABLED_DURING_GRACE_ENTRY,
Flag.ENABLED_DURING_PLACEMENT)`, with the comment "Changes the view only…" once, above it. The constructor of
`ZoomAction` passes `ZOOM_RULES`, and that of `ZoomStopAction` passes `ZoomAction.ZOOM_RULES`. The constant does not
go on `AvailabilityRules`: the rule is of zoom, not of every command that changes the view only
(`ToggleMessagesAction` allows grace entry and not placement, `action/ToggleMessagesAction.java:59`).

**Structure.** `ZoomAction` stays one class with the factories `createZoomInAction` and `createZoomOutAction`. What
varies between the two is the function that gives the next stop, `ZoomStop::above` or `ZoomStop::below`.
`ZoomStopAction` is not a third case of it.

**Evidence.** `ZoomAction` has a rule and follows the zoom of the score: it is off where its function answers null
(`action/ZoomAction.java:46`, `enableFromOwnRule`), and it binds to `ScoreView.zoomPercent()` in its constructor.
`ZoomStopAction` holds a fixed `ZoomStop`, has no rule of its own and binds to nothing, and `Actions.zoomStopAction`
(`action/Actions.java:346`) finds one by `getZoomStop()`.

#### 8. What stays: `MainFrame` owns the state that `ToggleMessagesAction` shows

**Structure.** `ToggleMessagesAction` keeps `setPanelShown` and `setStatus`, and `MainFrame` calls them. The
invariant that the selected state of the action agrees with the Messages panel belongs to `MainFrame`.

**Evidence.** `ide_find_references` on `ToggleMessagesAction#setPanelShown` answers one caller,
`MainFrame.applyMessagesPanelVisible` (`component/MainFrame.java:709`), which is private and sets the visibility of
the panel in the same method. `showMessagesPanel` and `hideMessagesPanel` both go through it. `setStatus` has one
caller, the binding at `component/MainFrame.java:662`.

#### 9. What stays: `KeyChangeAction` is the command and the client of the insertion point mode

**Structure.** `KeyChangeAction` keeps `implements InsertionPointMode.Client`. No second type holds the four client
methods.

**Evidence.** The client methods hold no state (`action/KeyChangeAction.java:62` to `:88`), and the only state they
read is the `MainFrame` of the action. The action is the only thing that enters the mode with this client
(`action/KeyChangeAction.java:59`), so a second type would have the same lifetime and one field, the action or its
`MainFrame`.

#### 10. No other dead member

**Evidence.** `ide_find_references` answers a production caller for each public member of the target that is not an
override: `SongSettingsOpenAction.openAt` (two, in item 6), `DialogOpenAction.open` (two:
`action/DialogOpenAction.java:48`, `action/SongSettingsOpenAction.java:66`), `ZoomStopAction.getZoomStop` (one,
`action/Actions.java:346`), `ToggleMessagesAction.setPanelShown` and `setStatus` (item 8), and
`AppMenuAction.getNativeMenuTitle` (`platform/mac/MacNativeMenuController.java:59`).
