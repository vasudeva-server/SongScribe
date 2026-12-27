# Findings — Step 2, Class Design — Pass 26f8

Paths are relative to `src/main/java/songscribe/` unless they start with another directory.

## Decisions

### D1. The type that owns the wheel rule

**Decision:** (a). `ViewScale.ZoomPercent` gets the instance method `scaledByWheel(double
preciseWheelRotation)`, and `WHEEL_ZOOM_FACTOR_PER_NOTCH` moves into `ZoomPercent`.
`scaledByAtLeastOnePercent` becomes private. `ScoreView.zoomByWheel` becomes
`zoomTo(viewScale.getZoomPercent().scaledByWheel(preciseWheelRotation), viewPoint)`. The three calls
in `src/test/java/songscribe/ui/ZoomPercentTest.java` (`:105`, `:115`, `:121`) derive from
`scaledByWheel`.

The rule is: one notch of the wheel changes the zoom by 5 percent of the present zoom, a negative
rotation zooms in, and each rotation other than zero changes the zoom by at least one percent,
except at the limit. It is at `ui/ZoomController.java:39` (`WHEEL_ZOOM_FACTOR_PER_NOTCH`) and
`:66-67`. It is a function of a `ZoomPercent` and a rotation, and it reads nothing else of the
`ScoreView`. C1 deletes `ZoomController`, so the rule needs an owner. In each structure,
`ScoreView.zoomByWheel` (`ui/component/ScoreView.java:483`) becomes
`zoomTo(<the rule>(viewScale.getZoomPercent(), preciseWheelRotation), viewPoint)`, which is the form
that `ScoreView.zoomByMagnification` (`:492-494`) has for the pinch.

- **(a) An instance method of `ViewScale.ZoomPercent`**, `scaledByWheel(double
  preciseWheelRotation)`, with the constant in `ZoomPercent`. `scaledByAtLeastOnePercent`
  (`ui/ViewScale.java:89`) becomes private, because `ide_find_references` on
  `songscribe.ui.ViewScale.ZoomPercent#scaledByAtLeastOnePercent` answers one production caller,
  `ZoomController.java:67`, and three calls in `src/test/java/songscribe/ui/ZoomPercentTest.java`
  (`:105`, `:115`, `:121`), which then derive from the wheel method.
  - Pro: *Placement* in `~/.claude/guides/design.md` puts an operation whose contract is a function
    of one type's value on that type.
  - No real downside.
- **(b) A new type `ui/WheelZoom`**, final, with a private constructor and one static method
  `step(ZoomPercent present, double preciseWheelRotation)`, beside `PinchZoom`.
  `scaledByAtLeastOnePercent` stays public.
  - Pro: the name and the signature match `PinchZoom.step(ZoomPercent present, double
    magnification)`.
  - Con: the type holds no state. `PinchZoom` is a type because it keeps the unrounded percent
    between steps (`ui/PinchZoom.java:31`), and the wheel rule has nothing to keep. The type is then
    a class of one static function over a `ZoomPercent`, which *Placement* names as the form to
    avoid.
- **(c) Inline in `ScoreView.zoomByWheel`**, with the constant private to `ScoreView`.
  - Con: the rule is statable with no caller named, so *Extraction* in `design.md` requires a named
    operation for it.

### D2. What `PinchZoomGesture` installs on

**Decision:** (b). The type is renamed `PinchGesture`, with `installOn(JComponent component,
Listener listener)` and the nested functional interface `Listener`, whose one method is
`magnified(double magnification, @Nullable Point componentPoint)`. `ScoreView` calls
`PinchGesture.installOn(this, this::zoomByMagnification)` inside the `SystemInfo.isMacOS` check. The
pointer lookup (`cursorAnchor`), which takes the `JComponent`, and `event.consume()` stay in the
gesture type. `guides/subsystems/zoom.md:12` takes the new name.

`ui/platform/mac/PinchZoomGesture.java:44` takes a `ScoreView`. It uses three things of it:
`JComponent` as the target of `GestureUtilities.addGestureListenerTo` (`:46`),
`ScoreView.zoomByMagnification` (`:50`), and `Component.contains` with
`SwingUtilities.convertPointFromScreen` (`:67-69`). `ide_find_references` on
`songscribe.ui.platform.mac.PinchZoomGesture` answers one caller, the constructor of `ScoreView`
(`ui/component/ScoreView.java:208`).

- **(a) It stays `installOn(ScoreView)`.**
  - Pro: nothing varies. There is one view type and one receiver of a pinch.
  - Con: `PinchZoomGesture` and `ScoreView` name each other (`PinchZoomGesture.java:32`,
    `ScoreView.java:98`). The gesture can call every public member of `ScoreView`, and it needs one.
    Of the other types of the package, only `MacNativeMenuController` imports a type of `ui`
    (`Actions` and `UIAction.AppMenuAction`), and none imports a component.
- **(b) `installOn(JComponent component, Listener listener)`**, with a nested functional interface
  `PinchZoomGesture.Listener` whose one method is `magnified(double magnification, @Nullable Point
  componentPoint)`. `ScoreView` passes `this` and `this::zoomByMagnification`. The type no longer
  knows what a pinch does, so its name becomes `PinchGesture`, and the membership list of
  `guides/subsystems/zoom.md:12` takes the new name.
  - Pro: the package no longer reads `ui.component`, and the gesture can do to the view only what
    the listener permits.
  - No real downside.
- **Ruled out: `InputHandlerCallback` as the parameter.** Commit `e9353d21b` deleted
  `InputHandlerCallback.zoomByMagnification` on purpose, and the gesture also needs the component.

## Confirmations

**Decision:** confirmed as written, except the entries that carry their own line.

### C1. `ZoomController` dissolves

`ui/ZoomController.java` is deleted. It is not a concept: its Javadoc calls it a *stateless
orchestrator* (`:31`), each of its five public methods takes a `ScoreView` first, and each ends in
one call of `ScoreView.zoomTo` (`:52`, `:56`, `:67`, `:72`). The zoom of a view already has its
owner, `ScoreView`, which holds the `ViewScale`, the observable percent and the `PinchZoom`
(`ui/component/ScoreView.java:128-133`) and applies every change in `zoomTo` (`:757`). C2 to C5 and
D1 place each member. The build also removes the name from `guides/subsystems/zoom.md:10` and
`CLAUDE.md:47`, and `specs/184-pagination.md:305` names `ScoreView.zoomTo` in place of
`ZoomController.setZoomPercent`.

- **Ruled out: `ZoomController` stays, as the owner of what each input asks of the zoom, with the
  pinch moved back into it.** Con: `ScoreView` implements `InputHandlerCallback.zoomByWheel`
  (`ScoreView.java:483`), whose one caller is `ScoreInputHandler.java:111`, so the view must
  forward to the controller, and the controller calls back into `ScoreView.zoomTo`
  (`ZoomController.java:67`). The two types then call each other for one operation. Commit
  `e9353d21b` moved the pinch out of `ZoomController` into `ScoreView.zoomByMagnification`, and this
  structure reverses it.

### C2. Zoom In and Zoom Out belong to `ZoomAction`, as one stop function

`ZoomController.zoomIn`, `zoomOut` and `zoomToStop` (`ui/ZoomController.java:43-49`, `:70-74`) are
deleted. `ZoomAction` (`ui/action/ZoomAction.java:41-42`) holds two lambdas for each direction
today: the operation (`ZoomController::zoomIn`, `:55`) and the rule for when it is enabled
(`percent -> ZoomStop.above(percent) != null`, `:56`). Both state one fact, the stop that the
direction leads to. The action holds that fact once, as a `Function<ZoomPercent, @Nullable
ZoomStop>`: `ZoomStop::above` for Zoom In and `ZoomStop::below` for Zoom Out. It is enabled when
the function gives a stop for the present percent, and it performs
`getScoreView().zoomTo(stop.getPercent(), null)`. `ide_find_references` on
`songscribe.ui.ZoomStop#above` and `#below` answers two callers each: `ZoomController.java:44` and
`:48`, and `ZoomAction.java:56` and `:68`.

- **Ruled out: `ScoreView.zoomIn()` and `ScoreView.zoomOut()`.** Con: `ZoomAction.java:56` and
  `:68` still state `ZoomStop.above(percent) != null` beside a method that asks
  `ZoomStop.above` again, so the rule that a direction has a stop stays in two places.

### C3. `ZoomController.setZoomPercent` is an alias, and its callers call `ScoreView.zoomTo`

`ui/ZoomController.java:55-57` is `scoreView.zoomTo(percent, null)` and nothing else.
`ide_find_references` on `songscribe.ui.ZoomController` answers three callers of it:
`ui/action/ZoomStopAction.java:75`, and `ui/component/ZoomStatusBarPanel.java:81` and `:101`. Each
calls `zoomTo(percent, null)` on its `ScoreView`.

### C4. `ZoomController.resetZoom` is inlined in its one caller

`ide_find_references` on `songscribe.ui.ZoomController` answers one caller of `resetZoom`,
`ScoreView.showDocument` (`ui/component/ScoreView.java:642`). That line becomes
`zoomTo(ZoomPercent.NATURAL, null)`, by C5.

### C5. `DEFAULT_ZOOM_PERCENT` dissolves into `ZoomPercent.NATURAL`

`ui/ZoomController.java:37` is a second name for `ZoomPercent.NATURAL`. `ide_find_references` on
`songscribe.ui.ZoomController` answers three readers: `ZoomController.java:52`,
`ui/component/ScoreView.java:128` and `ui/component/ZoomStatusBarPanel.java:65`. Each reads
`ZoomPercent.NATURAL`. `ScoreView.java:128` keeps the form `ViewScale.at(ZoomPercent.NATURAL)` and
does not read `ViewScale.NATURAL`, whose Javadoc gives it to what is drawn outside a view.

- **Ruled out: a constant `ScoreView.OPENING_ZOOM_PERCENT`.** Con: it gives one value two names,
  where `ZoomStop.NATURAL` (`ui/ZoomStop.java`) and the reset already mean natural size. The reader
  at `ZoomStatusBarPanel.java:65` would also name it for a start value that nothing shows:
  `bindings.bind(this::updateState, scoreView.zoomPercent())` in the same constructor writes the
  present percent to the slider before it returns, by the `@effects` clause of `Bindings.bind`.

### C6. What stays unabstracted: the wheel and the pinch have no common type

No interface joins the two inputs. The wheel reaches the view as an AWT event through
`ScoreInputHandler.java:111` and `InputHandlerCallback.zoomByWheel`, with its own point. The pinch
reaches it through `com.apple.eawt.event`, with no point. The view has one method for each
(`ui/component/ScoreView.java:483`, `:492`).

- **Ruled out: an interface over the inputs.** Con: no call site would hold either input through
  it. `ide_find_references` answers one caller for `InputHandlerCallback#zoomByWheel` and one
  production caller for `ScoreView#zoomByMagnification`, and each knows which input it is.

### C7. What stays: `PinchZoomGesture` is one type with no instance

**Decision:** confirmed, under the name `PinchGesture` that D2 gives the type.

It holds no state. The listener that `installOn` adds lives as long as the view, and the Javadoc of
`ScoreView` (`ui/component/ScoreView.java:108-109`) states that a view lives for the process, so
nothing has to remove the listener and no object has to hold it. It stays in `ui/platform/mac`,
because it is the one file that may import `com.apple.eawt.event`
(`ui/platform/mac/PinchZoomGesture.java:37`).

### C8. What stays: the caller checks for macOS

**Decision:** confirmed. The check is before the call of `PinchGesture`, the name that D2 gives the
type.

`ScoreView.java:207` checks `SystemInfo.isMacOS` before it names `PinchZoomGesture`. The rule is in
`ui/platform/mac/package-info.java`: a type of the package is referred to only where that check is
true, because loading one on another system can fail. The check cannot move into `installOn`.
