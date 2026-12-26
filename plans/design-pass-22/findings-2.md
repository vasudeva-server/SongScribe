# Design Pass 22 — Step 2: Class design

This document covers step 2 only. Confirmation C1 dissolves a type, and D1 and D2 each offer a
structure that creates one, so step 3 runs on its own.

Paths are under `src/main/java/songscribe/` unless they start with `src/` or `guides/`.

## Decisions

### D1. `EditModeManager` holds two concepts: the preview element and the last insertion

**Decision:** Structure A. The new final class `ui/edit/LastInsertion` has the form of `guides/conventions/singletons.md`: a private static instance, built when the class loads and registered with `MessageSubscription.addProcessListener`; static `get()`, `keep(Insertion)` (for `ui/component/ScoreViewController.java:227`) and package-private `arm(StaffElement)`; the three `@Handler` instance methods. `Insertion` becomes the top-level type `ui/edit/Insertion`. `EditModeManager` keeps the preview element and the three modes, makes no bus subscription, and loses the comment at `:328-329`. `elementWasPlaced` calls `LastInsertion.arm(placedElement)` inside its `whenAccepted` callback, before `renewPreviewElement`. `LastInsertion` needs no `ScoreView` and has no `init`.

`ui/edit/EditModeManager.java` holds the preview element (`previewElement` and
`previewElementIsVisible`, `:90-93`, with their accessors and the status-bar notification) and the
last insertion (`pendingInsertion` and `lastInsertion`, `:95-103`, the record `Insertion` at `:58`,
`getLastInsertion`, `setLastInsertion`, `armInsertion`, `resetInsertions`, and the three handlers at
`:331-348`). No member reads a field of both groups. The one method that serves both is
`elementWasPlaced` (`:282`), which arms the insertion and then renews the preview.

Evidence that they are two concepts: on a change of mode, `EditModeManager.modeDidChange` (`:341`)
resets only the insertions, and the preview element is cleared by another class, through
`EditModeManager.setPreviewElement(null)` in `ui/component/score/PreviewElementManager.java:116-119`.
The three handlers are the only reason that `EditModeManager` is on the bus (`:110`), and each one
touches only the insertions.

- **Structure A — split.** A new final class `ui/edit/LastInsertion` holds the pending and the last
  insertion and the three handlers, and is the process listener. It has the form of
  `guides/conventions/singletons.md`: a private static instance that needs no `ScoreView`, built
  when the class loads, and static methods (`get()`, `keep(Insertion)` for
  `ui/component/ScoreViewController.java:227`, and a package-private `arm(StaffElement)`). The record
  `Insertion` becomes the top-level type `ui/edit/Insertion`, which the four statics of
  `ui/MusicEditOperations.java` (`:111`, `:151`, `:193`, `:226`) and
  `ScoreViewController.editLastInsertion` (`:207`) take. `EditModeManager` keeps the preview element
  and the three modes, makes no bus subscription, and `elementWasPlaced` calls `LastInsertion.arm`
  inside its `whenAccepted` callback, before it renews the preview.
  - Pro: each class has one reason to change, and the comment at `EditModeManager.java:327-328`
    (a handler must never call `instance()`, because a message can arrive before `init()`) has no
    case left, because the listener no longer waits for a `ScoreView`.
  - Con: No real downside found. Not certain: `resetInsertions` on `ModeDidChangeNotification` and
    `DocumentDidLoadNotification` then runs in a listener that exists before the first `ScoreView`.
    Each handler only sets two fields to null, so an early message changes nothing.
- **Structure B — keep one class.**
  - Pro: `elementWasPlaced` stays the one place that a placement is reported to.
  - Con: the class keeps reacting to a change of mode for one half of its state while
    `PreviewElementManager.java:116-119` does so for the other half, so a reader of
    `EditModeManager.modeDidChange` gets a wrong account of what a change of mode clears.

Leaning to A, because the two field groups share no reader and the handlers serve only one.

### D2. Nothing carries "a placement is pending" in `InsertionPointMode`: three nullable fields move together

**Decision:** Structure A. A private record `PendingPlacement(Client client, InsertionPointOverlay overlay, ComponentListener overlayBoundsListener)` and one field `@Nullable PendingPlacement pending`; `isInProgress()` is `pending != null`. `enter` builds the overlay and its listener unattached, sets `pending`, posts the notification, calls `syncTargetToMouse()`, then adds the listener and the overlay to the layered pane. `exit` takes the record, sets `pending` to null, then runs the existing sequence with no null tests. `updateTarget` and `place` read the client from `pending`. `target` stays a field in this step. The constructor of `InsertionPointOverlay` puts nothing on the screen before `layeredPane.add`, so the structure has no real downside.

`ui/edit/InsertionPointMode.java` holds `client` (`:121`), `overlay` (`:130`) and
`overlayBoundsListener` (`:133`) as three `@Nullable` fields. `enter` (`:170`) sets all three, and
`exit` (`:248`) clears all three. `target` is a fourth, which is null also while a placement is pending.
`dropOverlay` tests `boundsListener != null` and `currentOverlay != null`, and `exit` tests
`endingClient != null`; both callers of `exit` (`cancel` at `:242` and `place`) have already found
a client, so none of the three tests can fail.

- **Structure A — one type for the pending placement.** A private record
  `InsertionPointMode.PendingPlacement(Client client, InsertionPointOverlay overlay,
  ComponentListener overlayBoundsListener)`, and one field `@Nullable PendingPlacement pending` in
  place of the three. `isInProgress()` is `pending != null`. `target` stays a separate nullable
  field, because it is absent during a pending placement too. `enter` builds the overlay and its
  listener, sets `pending`, posts the notification, syncs the target to the mouse, and only then
  adds the overlay to the layered pane, which keeps the order that the comment in `enter` requires
  (a banner on the pane would hide the score from `UIUtils.getComponentUnderMouse`).
  - Pro: the three tests above have no state to test, and step 3 retires three `@Nullable`.
  - Con: not verified: `new InsertionPointOverlay(scoreView, text)` must have no effect on the
    screen before it is added to the pane. `raiseOverlay` builds it and adds it in one method
    today, so nothing in the target shows this. If the constructor does have such an effect, the
    target sync at `enter` reads the wrong component under the mouse.
- **Structure B — keep the three fields.** This is what the claimed finding states: the mode is
  active when it has a client, and no flag stands beside the client.
  - Pro: `enter` keeps its order with no change.
  - Con: `dropOverlay` and `exit` keep three tests for states that `enter` and `exit` never
    produce, and a reader cannot tell from the fields that an overlay exists exactly while a client
    does.

Leaning to A. It adds no flag beside the client, so it does not go against the claimed finding.

### D3. `GraceModeManager` and `InsertionPointMode` are each reached in two ways

**Decision:** Structure A, with these additions. Delete the sentence of the `InsertionPointMode` Javadoc (`:59-60`, "so `isActive()` can answer for callers that hold no reference"). `LineRenderer.java:204` goes through a `LineComponent` accessor, as its siblings at `:187` and `:211` do, not through `EditModeManager` directly. `LineComponent.java:838` and `:842` become `getGraceModeManager().isPendingCancel(element)` and `.isPendingConnect(element)`, with the accessor at `:812`. No `UIAction` can have `updateEnabledState` run before `EditModeManager.init`, so the structure has no real downside.

Each of the two classes is built once by `EditModeManager` (`EditModeManager.java:107-108`, in its constructor) and
handed out by `EditModeManager.getGraceModeManager()` and `getInsertionPointMode()`. Each also
stores itself in a static field in its own public constructor (`GraceModeManager.java:72` and
`:201`; `InsertionPointMode.java:114` and its constructor) and answers static queries from it:
`GraceModeManager.isActive` (`:205`), `isPendingCancel` (`:213`), `isPendingConnect` (`:218`),
`hasPendingConnect` (`:226`), and `InsertionPointMode.isActive` (`:153`). One question has two
spellings: `ui/component/score/LineComponent.java:829` asks
`EditModeManager.getGraceModeManager().isInProgress()` and `ui/action/UIAction.java:614` asks
`GraceModeManager.isActive()`; `ui/component/ScoreInputHandler.java:224` asks
`getInsertionPointMode().isInProgress()` and `UIAction.java:627` asks
`InsertionPointMode.isActive()`.

- **Structure A — one way, through `EditModeManager`.** Delete the two static `instance` fields
  and the assignments in the constructors. `isPendingCancel`, `isPendingConnect` and
  `hasPendingConnect` become instance methods; the two static `isActive` are deleted in favor of
  `isInProgress`. The callers go through the accessor of `EditModeManager`: `UIAction.java:614` and
  `:627`, `ui/component/ModeCycleButton.java:78`, `LineComponent.java:838` and `:842`,
  `ui/component/score/LineRenderer.java:204`, and `src/test/java/songscribe/e2e/ScoreDriver.java:584`
  and `:592`. The `{@link GraceModeManager#isActive()}` at `UIAction.java:96` names `isInProgress`.
  - Pro: a second `new GraceModeManager(...)` can no longer replace what every static query reads,
    and each query has one spelling.
  - Con: a static query made before `EditModeManager.init` answers false today, and would exit the
    application in `EditModeManager.instance()` (`:77-83`). No such caller was found:
    `ui/component/MainFrame.java:230` builds the `ScoreView`, which calls `init`
    (`ui/component/ScoreView.java:185`), before `Actions.initialize` at `:234`; the handler in
    `ModeCycleButton` runs only on a notification that `GraceModeManager` itself posts; and
    `LineComponent` and `LineRenderer` exist only inside a `ScoreView`. Not verified: that no
    `UIAction` is built, and has `updateEnabledState` run, before `MainFrame.java:230`.
- **Structure B — one way, through statics on each class.** Each class becomes a singleton in the
  form of `guides/conventions/singletons.md`: a private static instance and a static API for every
  public member. `EditModeManager.getGraceModeManager()` and `getInsertionPointMode()` are deleted,
  and `PasteModeManager` no longer takes the mode in its constructor.
  - Pro: the form the guide gives for a singleton.
  - Con: `InsertionPointMode` and `GraceModeManager` are built with a `ScoreView` and an
    `ActionReflector` (`EditModeManager.java:107-108`), so each needs an `init` and the
    not-initialized exit of `EditModeManager.instance()` a second and a third time.
- **Structure C — keep both ways.**
  - Con: the two spellings stay, and a public constructor keeps assigning a process-global.

Leaning to A, because the objects are parts of `EditModeManager`, which is already the singleton.

## Confirmations

**Decision:** Confirmed as written, except the entries that carry their own line.

### C1. `ScoreActions` dissolves

`ui/edit/ScoreActions.java` states that it is the callback interface that `EditModeManager` needs.
`EditModeManager` calls two of its four methods, `replacePreviewElement` and `repaint`, both in
`renewPreviewElement` (`EditModeManager.java:320-321`). The other two have one caller each, in
`ui/component/ScoreViewController.java`: `relayoutPage` at `:147` and `setKeyBindingsEnabled` at
`:279`, through a field `scoreActions` (`:121`) that the constructor sets to the same `ScoreView` it
already holds as `score` (`:138`). Query: `ide_find_references` on `songscribe.ui.edit.ScoreActions`
and on each of its four methods; the only implementer is `ui/component/ScoreView.java:120`.

Structure: delete the interface. `EditModeManager` keeps the `ScoreView` that `init` already takes
(`EditModeManager.java:73`; the one caller passes `init(this, this)` at `ScoreView.java:185`) and
calls `replacePreviewElement` and `repaint` on it. `ScoreViewController` deletes the field
`scoreActions` and calls `score.relayoutPage()` and `score.setKeyBindingsEnabled(...)`. The four
methods of `ScoreView` lose `@Override`. `guides/subsystems/score-view.md` loses the membership line
`ScoreActions`.

Ruled out — an interface narrowed to the two methods that `EditModeManager` calls: `EditModeManager`
takes the `ScoreView` itself in the same call and uses it at `:107-109`, and `InsertionPointMode`
and `PasteModeManager` hold a `ScoreView` too, so the interface hides nothing from the package it
is for.

### C2. `HostSource` dissolves into the phase types

**Decision:** Delete `HostSource`. `enterGraceNotePaired` becomes two operations and two shared private methods, none with a nullable parameter. The first operation joins a `ButtonHeld` to the note after it: it aborts unless the next element is a note, and `samePitch` is `insertion.soundsPitchOfNextNote()`. The second places the host of an `AwaitingHost`: it aborts unless the preview element is a `NoteElement`, `samePitch` is `insertion.soundsPitchOfHostToInsert(preview)`, and it then calls `PreviewElementManager.acceptHost` and aborts on null. The first shared method is the same-pitch refusal (abort, then the error alert). The second is the pairing: it takes the grace note and a `Supplier<StaffElement>` for the host, which it evaluates inside the modification bracket (`() -> line.getElement(hostIndex)` or `hostInsertion::land`); it sets `Pairing`, opens the bracket, commits the insertion, gets the host, writes the glissando, normalizes, reflects, and calls `commit()`.

`GraceModeManager.HostSource` (`GraceModeManager.java:182`) selects a branch of
`enterGraceNotePaired` (`:552`, `:565`). Its two values each have one producer:
`HostSource.ON_LINE` only from `releaseHeldButton`, with a `ButtonHeld` (`:377`), and
`HostSource.NEW` only from `clickToPlaceHost`, with an `AwaitingHost` (`:453`). The enum repeats the
type of the argument beside it.

Structure: delete `HostSource`. `enterGraceNotePaired` splits into the two operations that its
callers mean: one that joins a `ButtonHeld` to the note after it, and one that places the host of
an `AwaitingHost` from the preview element. The part after the two branches (the test for the same
pitch, the change to `Pairing`, the modification bracket, `commit`) stays one private method that
both call.

Ruled out — keeping the enum: it lets `enterGraceNotePaired` be called with an `AwaitingHost` and
`ON_LINE`, or a `ButtonHeld` and `NEW`, which no caller means and the method does not refuse.

### C3. `ButtonHeld` owns the state of the press, and `AwaitingHost` owns the press that follows

Five fields of `GraceModeManager` stand beside `activeGrace` and have a meaning only in one phase:

- `mouseDownPoint` and `mouseDownTime` (`:189`, `:191`) are written at `:515-516`, directly after
  `activeGrace` becomes a `ButtonHeld`, and read only in `releaseHeldButton` (`:356-362`) and
  `isHeldForDrag` (`:524`), whose two callers hold a `ButtonHeld`.
- `pendingCancel` and `pendingConnect` (`:195`, `:197`) are written only in `dragFromGraceNote`
  (`:413-414`), which takes a `ButtonHeld`, and `:414` makes them exclusive. They are one value
  with three states.
- `pressedWhileAwaitingHost` (`:193`) is written at `:297` in the `AwaitingHost` branch of
  `mousePressed` and at `:530` when the `AwaitingHost` is made, and read only in `clickToPlaceHost`
  (`:440`), which takes an `AwaitingHost`.

`resetState` (`:653-657`) clears all five by hand when the phase ends.

Structure: the owner of the press point, the press time and the pending outcome of the drag is
`ButtonHeld`. The owner of the press that follows is `AwaitingHost`. Step 3 decides the form.

### C4. Dead: the payload of `GraceModeStateDidChangeNotification`

`message/notification/GraceModeStateDidChangeNotification.java`: the field `active` (`:28`), the
constructor parameter and `isActive()` (`:34`). Query: `ide_find_references` on
`songscribe.message.notification.GraceModeStateDidChangeNotification#isActive` answered 0 usages.
The two handlers, `ui/action/UIAction.java:609` and `ui/component/ModeCycleButton.java:77`, read
the state from `GraceModeManager`.

Deletion: the field, the getter and the parameter; the two posts at `GraceModeManager.java:508` and
`:659` pass nothing.

### C5. Dead: the index of `PreviewElementDidChangeNotification`

`message/notification/PreviewElementDidChangeNotification.java`: the field `index` (`:37`) and
`getIndex()` (`:63`). Query: `ide_find_references` on
`songscribe.message.notification.PreviewElementDidChangeNotification#getIndex` answered 0 usages.
The one handler, `ui/component/StatusBar.java:112`, reads the element and the line.

Deletion: the field, the getter, and the parameter of the constructor at `:47`. The parameter
`index` of `EditModeManager.previewElementDidMove` (`EditModeManager.java:159`) then has no reader
and goes too, with the argument at `ui/component/score/PreviewElementManager.java:530`.

### C6. What stays: the phases of a grace entry are types

`ActiveGrace`, `Unpaired`, `ButtonHeld`, `AwaitingHost` and `Pairing` stay as they are, with
`HostPlace` and `HostPreview`. What varies in a grace entry is its phase, and each mouse handler of
`GraceModeManager` is one `switch` over the sealed type.

### C7. What stays: `GraceModeManager` is not a client of `InsertionPointMode`

Both wait for a click on a line, and they are not abstracted into one. A grace entry puts a note on
the line before the click and removes it on a cancel (`GraceModeManager.abort`), and reads a press,
a hold and a drag; `InsertionPointMode` changes nothing until `Client.insertionPointChosen`. They
also gate the actions differently: `ui/action/UIAction.java:614` keeps an action with
`ENABLED_IN_GRACE_MODE` on during a grace entry, and `:627` turns every action off during a
placement.

Ruled out — a grace entry as an `InsertionPointMode.Client`: the mode's contract makes a press on a
line inert while it is active (`InsertionPointMode` class Javadoc), and the host of a grace note is
placed by a press and a click that `GraceModeManager.mousePressed` and `mouseClicked` must see.

### C8. What stays: the two mode notifications are two types

`GraceModeStateDidChangeNotification` and `InsertionPointModeDidChangeNotification` are not merged
and get no common supertype in this pass.

Ruled out — one notification for both: `ui/component/ModeCycleButton.java:77` handles only the
first and `ui/component/score/PreviewElementManager.java:249` only the second, so each would have
to test which mode changed. `UIAction` handles both with the same reaction (`:609`, `:618`), as it
does for nine other notifications; a supertype for what changes the enabled state of an action is a
question about `UIAction`, which this target does not hold.

### C9. What stays: `InsertionPointMode.Client`, with two implementers

`Client` is what varies in a placement: `ui/edit/PasteModeManager.java` and
`ui/action/KeyChangeAction.java:42`. `PasteModeManager` stays a class of its own and holds no
fragment, as the claimed finding states.
