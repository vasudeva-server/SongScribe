# Findings — pass 25v, step 2

Paths are relative to `src/main/java/songscribe/` unless they start with `src/` or `plans/`.
Each reference query is `ide_find_references` on the named symbol, over `src/**`.

## Class design

### Decisions

#### D1. `ScoreViewController` holds two concepts

**Decision:** A, with one change. A package-private `ScoreViewRefresh` in `ui/component` takes the view and the `SelectionCoordinator`. It holds `entryStateDidChange`, `textEditingDidChange`, `songDidChange` with its two private helpers, `editWasRefused`, `playbackStateDidChange`, `repaintDebounce` (private) and `SELECTION_REVALIDATION_PRIORITY`, and it subscribes itself with `MessageSubscription.addProcessListener`. `ScoreView` builds it where it builds the controller and does not store it, as it does `LintCalloutController` (`ui/component/ScoreView.java:206-207`). The `PAGE_SIZE` observation does not go to the new type, because it is a binding and not a bus reaction: `ScoreView` declares `bindings.onNotify(Prefs.property(PrefsKey.PAGE_SIZE), this::relayoutPage)` on its own `Bindings`, `processBindings` is deleted, and `relayoutPage` becomes private. `setKeyBindingsEnabled` stays package-private for the new type. `ScoreViewController` keeps its name and holds the commands only; `setMode` and the preview call go where C2 puts them.

Its Javadoc names both (`ui/component/ScoreViewController.java:101-104`): it "coordinates message
handling" and "carries out the edits that the score's actions request". The two member sets share
only the fields `score` and `selectionCoordinator`.

- **The reactions**: what the view shows again after a change. `entryStateDidChange` (`:144`),
  `textEditingDidChange` (`:253`), `songDidChange` (`:258`) with `invalidateMetadataViews` and
  `invalidateLyricTextViews`, `editWasRefused` (`:360`), `playbackStateDidChange` (`:388`), the
  observation of `PAGE_SIZE` (`:139`), `repaintDebounce`, `processBindings` and
  `SELECTION_REVALIDATION_PRIORITY`. No class calls one of them: the bus and the binding do.
- **The commands**: `insertLine`, `shiftSelectionPitch`, the four edits of the last insertion,
  `toggleGlissando`, `toggleFall`, `makeTuplet`, `makeFirstSecondEnding`, `setMode`, `cut`, `copy`,
  `delete`, `paste`, `preparePaste` with `PastePreparation` and `PasteStopReason`, and
  `selectAllElements`. They alone use the fields `operations` and `clipboardManager`. Each of the
  37 references to the class outside its file is for a command (query on
  `songscribe.ui.component.ScoreViewController`: the actions, `ScoreInputHandler`,
  `ui/edit/PastePlacement.java:71-83`, the toolbars, `MainFrame`).

`step-2-class-design.md` says that a type that is two concepts splits. The fork is where the
reactions go.

- **A. A new package-private type holds the reactions**, `ScoreViewRefresh` in `ui/component`.
  `ScoreView` builds it in its constructor where it builds the controller today, with the view and
  the selection coordinator, and it subscribes itself. `ScoreViewController` keeps its name and holds
  only the commands, so no reference outside the file changes. The call that both halves make,
  `score.getPreviewManager().setPreviewElement(NoteEntrySelection.newElement())` (`:149`, used by
  `entryStateDidChange` and by `setMode`), goes where confirmation C2 puts it.
  - Pro: each type has one reason to change. A class that asks for a command no longer holds a
    public bus listener, and `MockEnvHelper` (`src/test/java/songscribe/ui/action/MockEnvHelper.java:75`)
    mocks commands only.
  - Con: no real downside found.
- **B. The reactions move into `ScoreView`**, which is a bus listener already
  (`ui/component/ScoreView.java:231`, `:811`) and holds a `Bindings` (`:136`).
  `setKeyBindingsEnabled` and `relayoutPage` become private.
  - Pro: one listener for the view, and no new type.
  - Con: a handler method is public, so five more public methods that no class may call appear on
    the type that every score component and every action holds. `ScoreView` also takes the handler
    priority that orders the selection before the other handlers, which is a rule about
    `SelectionCoordinator.revalidate`, not about a component.
- **C. The class stays as it is.**
  - Con: it contradicts the rule of the step. No call site breaks.

The agent leans to A, because it is the only one with no con. It is a decision and not a
confirmation because the name and the boundary of the new type are a judgment: whether
`setMode` and `entryStateDidChange` belong on the same side was not obvious.

#### D2. Who owns the edit mode state: the process, or the score view

**Decision:** A. `ScoreView` builds one `EntryState`, then `new ActionReflector(selectionCoordinator, entryState)`, and at the place of today's `init` call (`ui/component/ScoreView.java:221`) `new EditModeManager(this, entryState)`, which it gives out with `editMode()`. The `EntryState` constructor becomes public (`ui/edit/EntryState.java:34`). `INSTANCE`, `init` and `instance()` are deleted, every static member becomes an instance member, and the manager keeps `getEntryState()` as the one answer for readers. `GraceEntry` takes the `EntryState` in its constructor, for `ui/edit/GraceEntry.java:436`. `UIAction.EntryChooser.choose` reads the entry state of the action's view, so the interface gets an abstract accessor that `UIAction` satisfies. `NoteEntrySelection.newElement` takes an `EntryChoices`; its production callers are `ScoreViewController.java:149` and `ui/component/score/PreviewElementManager.java:163`, and the `PreviewElementManager` method of C2 passes the choices of its view's entry state. `AcceptedInsertion` and `PreviewElementInserter` call the manager of their view. `LastInsertion` becomes an instance that the manager builds and gives out: its `INSTANCE` and static initializer (`ui/edit/LastInsertion.java:35-39`) are deleted, it subscribes in its constructor, `get`, `keep` and `arm` become instance members, and `ScoreViewController.editLastInsertion` (`:187`, `:195`) reads it through `score.editMode()`. Every `UIAction` holds a final `mainFrame` and reads the view through it (`ui/action/UIAction.java:294`, `:305`, `:340-341`), and `MainFrame` builds the `ScoreView` (`:231`) before `Actions` (`:235`), so every reader holds a view.

`ui/edit/EditModeManager.java:36-49` is a `@Nullable` static `INSTANCE`, set by `init(ScoreView)`,
with a private `instance()` that exits the app when `init` did not run. `ScoreView` calls `init` in
its constructor (`ui/component/ScoreView.java:221`). `init` says *Call once*, and nothing enforces
it: a second `ScoreView` replaces the grace entry, the insertion-point mode and the paste placement
of the first, which were built from the first view (`EditModeManager.java:59-64`).
`src/test/java/songscribe/ui/action/MockEnvHelper.java:103` calls `init` again for each test, with a
mock view. Production builds one `ScoreView` (`ui/component/MainFrame.java:231`; query on the
constructor `songscribe.ui.component.ScoreView#ScoreView(SongDocument)` answers that line and
`src/test/java/songscribe/rendering/SongRenderer.java:157`).

- **A. Each `ScoreView` owns one `EditModeManager`.** The view builds it in its constructor at the
  place of today's `init` call and gives it out with `editMode()`. `INSTANCE`, `init` and
  `instance()` are deleted, and each static member becomes an instance member. The 59 production references
  (query on `songscribe.ui.edit.EditModeManager`) reach it through the view that each already
  holds, except these, which take what they need as a parameter or through a constructor:
  - `ActionReflector` (`ui/action/ActionReflector.java:125`, `:153`) takes the `EntryState`. The
    view builds the `EntryState` first and hands it to the reflector and to the manager, because
    `GraceEntry` takes the reflector (`EditModeManager.java:61`).
  - `UIAction.EntryChooser.choose` (`ui/action/UIAction.java:190-193`), a default method of an
    interface, reads the entry state of the action's score view.
  - `NoteEntrySelection.newElement()` (`ui/action/NoteEntrySelection.java:43`) takes the
    `EntryChoices`.
  - `AcceptedInsertion.land` and `landProvisionally`
    (`ui/component/score/AcceptedInsertion.java:57`, `:67`) and
    `PreviewElementInserter` (`:120`, `:210`) tell the manager of their view.
  - `LastInsertion` (`ui/edit/LastInsertion.java`) is a process static that the manager writes
    (`EditModeManager.java:105`) and `ScoreViewController` reads (`:187`, `:195`). It becomes state
    of the manager, or the manager of a view still writes state of the process.
  - Pro: retires the `@Nullable` static and the guard in `instance()`, and the order *init before
    any other member* becomes the order of a constructor. A view built for a test or a second window
    disturbs no other view.
  - Con: no real downside.
- **B. The state stays one for the process**, as a static.
  - Pro: a reader needs no view.
  - Con: `design.md` calls a field that is null until an `init()` a lifecycle defect, and
    `instance()` is a guard that throws. `MockEnvHelper.java:103` replaces the global for a test,
    which `design.md` (*Scope a global before you swap it*) names a finding against the global.

The agent leans to A, by `design.md`: the value belongs to an object that its callers already reach.

#### D3. Which type answers the renderers' question about the selection

**Decision:** A. `SelectionCoordinator implements SelectionProvider` (`ui/selection/SelectionCoordinator.java:237`, `:252`), and `ui/component/score/LineRenderer.java:100` passes `score.getSelectionCoordinator()`. `ScoreView` drops the interface and both forwards (`:406-414`), and any remaining caller of `ScoreView.isElementSelected` asks the coordinator. `SelectionProvider` stays in `ui/renderer`: the import is one-way, and a renderer that took `SelectionCoordinator` directly would close a cycle from `ui/renderer` through `ui/selection` and `ui/component` (`SelectionCoordinator.java:42`).

`ScoreView` implements `ui/renderer/SelectionProvider` with two methods that only forward to the
coordinator (`ui/component/ScoreView.java:406-414`). The one producer of a `SelectionProvider` for
production is `ui/component/score/LineRenderer.java:100`, which passes `score` (query on
`LineHighlights#builder`). The query on `ScoreView#isSelected(HitTarget, Line)` over `src/main/**`
answers no reference.

- **A. `SelectionCoordinator implements SelectionProvider`.** It has both methods with these
  signatures already. `LineRenderer.java:100` passes `score.getSelectionCoordinator()`, and
  `ScoreView` loses the interface and both forwards.
  - Pro: the type that owns the selection answers for it, and the view loses two public members.
  - Con: no real downside. `ui/selection` then imports `ui/renderer`, and no file of `ui/renderer`
    references `ui/selection` or `ui/component`, so there is no cycle.
- **B. `ScoreView` keeps the interface.**
  - Con: no call site breaks. The view states an answer that is not its own.

### Confirmations

**Decision:** confirmed as written, except the entries that carry their own line.

#### C1. `ScoreViewState` dissolves into `ScoreView`

`ScoreView` gets the field `private Mode mode = Mode.EDIT`, and
`ui/component/ScoreViewState.java` is deleted, with its line in `guides/subsystems/score-view.md`.
The type holds one field. Its Javadoc says that `ScoreView` and `ScoreViewController` both read it,
and that other packages read it through its getters; the query on
`songscribe.ui.component.ScoreViewState` answers two references in code, the field and the `new` in
`ScoreView` (`:138`, `:181`).

#### C2. `ScoreView` owns the change of mode

`ScoreView.setMode(Mode)` becomes public and is the whole change: it records the mode, in edit mode
clears the selection and sets a new preview element, repaints, and posts
`ModeDidChangeNotification`. `ScoreViewController.setMode` (`:374`) is deleted, and its three
callers call the view: `ui/action/ModeAction.java:69`, `ui/component/score/LineComponent.java:583`
and `ui/component/ScoreView.java:661` (query on `ScoreViewController#setMode(Mode)`).
`PreviewElementManager` gets one method for
`setPreviewElement(NoteEntrySelection.newElement())`, which `setMode` and the handler of
`EntryStateDidChangeNotification` both call; it calls `NoteEntrySelection.newElement()` already
(`ui/component/score/PreviewElementManager.java:163`).

Evidence: the mode is state of the view, all eight readers ask the view (query on
`ScoreView#getMode()` over `src/main/**`), and today's `ScoreView.setMode` (`:709`) says in its own
Javadoc that a call of it alone leaves the preview and the mode controls wrong. Its only caller is
the controller (query on `ScoreView#setMode(Mode)`).

Ruled out: the controller holds the mode and `ScoreView.getMode()` asks it. The field `controller`
is assigned at `ScoreView.java:224`, after `PreviewElementManager` (`:218`) and `EditModeManager`
(`:221`) got the view, so a read of the mode from one of those constructors would meet null, and
the state of the view would be in a type that the view builds last.

#### C3. `InputHandlerCallback` dissolves

`ScoreInputHandler` and its `KeyAction` hold the `ScoreView`. `ui/component/InputHandlerCallback.java`
is deleted, with its line in `guides/subsystems/score-view.md`, and the Javadoc of each member moves
to the member of `ScoreView`. `ScoreInputHandler` and its constructor become package-private. The
members of `ScoreView` that only the handler calls become package-private: `takeFocus`,
`cancelPlacementAndDeselect`, `extendSelectionTo`, `editLyricOnSelection` and `forwardWheelScroll`.

Evidence: nothing varies. The interface has one implementer and one user (query on
`songscribe.ui.component.InputHandlerCallback`: `ScoreView.java:116`, and four references in
`ScoreInputHandler.java`), and `ScoreView` is the only class that builds the handler (query on
`songscribe.ui.component.ScoreInputHandler`: `ScoreView.java:187`).

Ruled out: the interface stays. It narrows nothing, because three of its members give out whole
collaborators (`getController`, `getSelectionCoordinator`, `getPreviewManager`), and it makes the
five members above public on `ScoreView`, where any class can call them.

#### C4. `ScoreViewController.tupletMenuState` is deleted

It only returns `operations.tupletMenuState()` (`:248-250`). Its three callers ask
`MusicEditOperations`: `ui/action/TupletAction.java:74` and `:79` through
`getMusicEditOperations()`, as 14 other calls of the actions do (query on
`UIAction#getMusicEditOperations()`), and `ui/component/TupletPopupButton.java:88`.
`TupletPopupButton` (`:45`) takes a `MusicEditOperations` in place of the controller, and so does
each constructor that takes the controller only to hand it on
(`ui/component/toolbar/ModifyNoteToolbar.java:30`, `ui/component/toolbar/MainToolbarPanel.java:47`,
built at `ui/component/MainFrame.java:631`).

#### C5. `ScoreViewController.repaintDebounce` becomes private

**Decision:** `repaintDebounce` moves to `ScoreViewRefresh` (D1) as a private field.

It is package-private (`:120`). The query on `ScoreViewController#repaintDebounce` answers two
references, both in the class (`:136`, `:319`). Where D1 moves the reactions, the field moves with
them.

#### C6. What stays

- **The other forwards of the controller** (`toggleGlissando`, `toggleFall`, `makeTuplet`,
  `makeFirstSecondEnding`, `shiftSelectionPitch`) stay, because each adds what `MusicEditOperations`
  cannot give: the lyric measurement of the view, the announcement of the selection, or the refusal
  during playback (`:202-246`).
- **`ScoreInputHandler` stays a type of its own**: it is the input that lands on the view itself,
  and `ScoreView` only registers it (`ScoreView.java:187-216`).
- **`ScoreView.setActiveScript`** (`:585`) has no caller and stays, by the item of *Findings
  claimed* that names the planned control.
- **`ScoreView.openFile`** keeps its one switch over `SongLoadResult` (`:276-342`), by the decision
  of pass 16e in *Findings claimed*.
- **Decision:** `MainFrame` holds the `ScoreView`, and the bus holds `ScoreViewRefresh`, which
  `ScoreView` does not store (D1).
- **Both process listeners have an owner.** `MainFrame` holds the `ScoreView`
  (`ui/component/MainFrame.java:231`), and `ScoreView` holds the controller (`:160`).
- **`PreviewFollower` stays outside `ScoreView`**, by the decision of pass 26b in *Findings claimed*.
- **No interface over `ScoreView` or `ScoreViewController` for the actions.** Each has one
  implementation, and `MockEnvHelper` mocks the classes.
- **`MusicSelectionDidChangeNotification`** stays a type with no state. `ScoreView.selectionChanged`
  (`:471`) is its only poster (`plans/design-pass-register.md:241`).

### Questions for the user

#### Q1. Page Up and Page Down on the score

**Decision:** The user: the keys scroll the score by one screen. The two key codes leave `KEY_CODES`, so that the scroll pane's own binding for the keys takes effect. The building agent confirms that the look and feel gives the scroll pane that binding, and that the keys reach it while the score has the focus.

While the score has the keyboard focus, Page Up and Page Down do nothing. The score binds both keys
to an action that has no branch for them, so the keys are taken and nothing happens, with or
without a selection (`ui/component/ScoreInputHandler.java:151-152`, `:247-305`). The binding is from
the code before the rewrite, and no decision about it was found in the settled promises, the guides
or the commit history.

- **The keys scroll the score by one screen.** The user presses Page Down and the score moves down
  by the height of the window, as in a text editor. Structure: the two key codes leave `KEY_CODES`,
  and the scroll pane's own binding for the keys takes effect. The building agent confirms that the
  look and feel gives the scroll pane that binding.
- **The keys keep doing nothing.** The user sees no change. Structure: the binding stays, and its
  action gets a named branch that says so, because a binding with no effect reads as a defect.

#### Q2. A score window on a second display

**Decision:** The user: the score keeps the measure of the main display at the start. The code stays. The settled promise is narrowed already. The building agent corrects each Javadoc and guide that promises life size on every display.

The settled promise says that the score at 100% is life-size on every display. The app measures the
physical size of a screen point once, on the main display when the app starts
(`util/GraphicUtils.java`, `physicalDpi()`; `ui/ViewScale.java`, `DISPLAY_FACTOR`). When the user
drags the window to a second display with a different pixel density, or changes the main display
while the app runs, a staff at 100% is larger or smaller than on paper.

- **The score follows the display that holds its window.** When the window moves to a display with
  another density, the score changes its size on the screen at once, so that 100% is life-size
  there too. The zoom percent that the user sees does not change. Structure: a `ViewScale` holds the
  factor of one display, `ScoreView` makes its scale from the display of its window and makes it
  again when that display changes, and the previews of the Song Settings dialog
  (`ViewScale.NATURAL`, five uses) take the display of their dialog.
- **The score keeps the measure of the main display at the start.** Nothing changes on the screen
  when the window moves, and 100% is life-size only on that display. Structure: the code stays, and
  the settled promise is narrowed to the main display.
