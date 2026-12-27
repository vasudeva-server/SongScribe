# Findings — Step 3, Unrepresentable States and Placement — Pass 26f8

**Guards retired: 0** (`@Nullable` retired: 0). C1 turns one silent guard into a check that throws,
and C3 takes a `@Nullable` parameter off the public surface of `ScoreView`.
**Types introduced to carry an invariant: 0.**

Paths are relative to `src/main/java/songscribe/` unless they start with another directory.

## Decisions

None.

## Confirmations

**Decision:** confirmed as written, except the entries that carry their own line.

### C1. Defect: `ZoomAction.performAction` returns silently on a state that no caller can produce

`ui/action/ZoomAction.java:93` (`if (stop != null)`) becomes: when `stop` is null,
`throw RuntimeError.exit(...)` with a message that names the action and the percent; otherwise
`zoomTo(stop.getPercent())`.

The action is disabled at each percent that gives no stop, and nothing performs it while it is
disabled:

- `ide_find_references` on `UIAction#perform` answers no caller that can hold a `ZoomAction`
  (`CycleModeAction`, `ActionGroup.select`, `MainFrame.performFromApplicationMenu`, the mode,
  select-mode and quarter-note actions, and two tests of other actions).
- `ZOOM_IN_ACTION` and `ZOOM_OUT_ACTION` are reached only by two `ToolbarButton`s, which are
  `JButton`s (`ui/component/ZoomStatusBarPanel.java:75`, `:84`), and by keystrokes on the root pane
  (`ui/action/Actions.java:330`, `UIAction.bindKeystroke`). Swing performs neither on a disabled
  action.
- `ide_find_references` on `setEnabled` answers no site that enables a `ZoomAction` other than its
  constructor and `UIAction.updateEnabledState`, which both ask the stop function.
- The percent changes only in `ScoreView.zoomTo`, which notifies `zoomPercent` before it returns.

A null there is an impossible state, and `guides/conventions/null-handling.md` (*Reacting to null*)
requires `RuntimeError.exit` for one.

- **Ruled out: the early return stays.** Con: an action that is enabled at a limit by a fault does
  nothing on Cmd+= or Cmd+−, with nothing in the log.
- **Ruled out: no check.** Con: `stop.getPercent()` on a `@Nullable ZoomStop` fails NullAway.

### C2. Duplication: the stop of the present percent is asked in three places

`ui/action/ZoomAction.java:84`, `:91` and `:100` each apply `nextStop` to the present percent.
`ZoomAction` gets one private method, `@Nullable ZoomStop stopFromPresentPercent()`.
`performAction` and `enableFromOwnRule` call it, and the constructor becomes
`setEnabled(enableFromOwnRule())`.

### C3. `ScoreView.zoomTo` with a point becomes private, and the public method takes the percent only

`ScoreView` gets `public void zoomTo(ZoomPercent percent)`, which calls
`private void zoomTo(ZoomPercent percent, @Nullable Point pointer)`
(`ui/component/ScoreView.java:761`). `zoomByWheel` and `zoomByMagnification` call the private one.
`ZoomAction`, `ZoomStopAction`, `ZoomStatusBarPanel` (twice) and `ScoreView.showDocument` call the
public one.

`ide_find_references` on `ScoreView#zoomTo` answers that each caller outside `ScoreView` passes a
literal `null` (`ZoomAction.java:94`, `ZoomStopAction.java:74`, `ZoomStatusBarPanel.java:80`,
`:100`), as does `showDocument` (`ScoreView.java:646`). The callers that have a point are the two
methods of `ScoreView`. No test calls it.

- **Ruled out: one public method with `@Nullable Point`.** Con: the five sites pass a `null` that
  selects the anchor, and a caller outside the view can pass a point in the wrong coordinates, which
  no such caller needs to pass at all.

### C4. `ZoomAction.ZOOM_ICON_SIZE` becomes private

`ui/action/ZoomAction.java:39`. A text search over the project finds the name only at `:39`, `:51`
and `:62` of that file.

### C5. Duplication: the label of a percent is built twice in `ZoomStatusBarPanel`

`ui/component/ZoomStatusBarPanel.java:99` and `:116` both state
`Strings.get(Strings.STATUS_ZOOM_PERCENT, percent.value())`. The panel gets one private static
method, `percentLabel(ZoomPercent)`. `:116` appends the arrow to its result.

### C6. Duplication: the toolbar look of a button is stated three times

**Decision:** `Toolbar` gets `public static void showAsToolbarButton(AbstractButton)` beside
`initButton`, and the three sites call it. The fact of the comment at
`ui/component/ReportPanel.java:165-166`, why the property is needed outside a `JToolBar`, moves to
the helper.

`putClientProperty(FlatClientProperties.BUTTON_TYPE, FlatClientProperties.BUTTON_TYPE_TOOLBAR_BUTTON)`
is at `ui/component/ZoomStatusBarPanel.java:89` and `:132`, and at
`ui/component/ReportPanel.java:167`. A text search for `BUTTON_TYPE` finds no other site.
`ui/component/toolbar/Toolbar` gets `public static void showAsToolbarButton(AbstractButton)`,
beside `initButton`, and the three sites call it.

- **Ruled out: the property moves into `Toolbar.initButton`.** Con: `percentButton` and the hide
  button of `ReportPanel` do not call `initButton`, which gives a button a fixed size, so two of the
  three statements stay.

### C7. What stays: the range check of `ZoomPercent`

`ui/ViewScale.java:74-78`. It is the invariant of the type, in its constructor. A closed type is
not possible, because each whole percent from the minimum to the maximum is a zoom.

### C8. What stays: `zoomTo` returns when the percent does not change

`ui/component/ScoreView.java:762`. Callers produce the value: the slider when `updateState` writes
the present percent to it, the wheel and the pinch at a limit, and `showDocument` at natural size.
It goes into the private method of C3.

### C9. What stays: the private `zoomTo` takes `@Nullable Point`, and the view selects the anchor

Honestly partial: a pinch with no pointer (`ui/platform/mac/PinchGesture.java:61-81`) and a zoom
from a control have none. `applyZoomPercentAndReanchor` keeps its choice between
`ZoomAnchor.atPointer` and `ZoomAnchor.withoutPointer` (`ui/component/ScoreView.java:833`).

- **Ruled out: one factory `ZoomAnchor.of(@Nullable Point, Rectangle)`.** Con: the two factories
  take no null, and the one factory puts the null into `ZoomAnchor` to remove one expression at its
  one caller.

### C10. What stays: the `@Nullable` point of the pinch

`PinchGesture.Listener.magnified`, `PinchGesture.cursorAnchor`
(`ui/platform/mac/PinchGesture.java:45`, `:62`) and `ScoreView.zoomByMagnification`. Honestly
partial: the pointer can be unavailable or outside the view.

### C11. What stays: the guard on `MouseInfo.getPointerInfo()`

`ui/platform/mac/PinchGesture.java:69`. It is a JDK call that gives no promise of a result
(`jet_brains_find_symbol` with `search_deps` answers `@UnknownNullability`), and the pinch has a
fallback, the anchor with no pointer.

### C12. What stays: the guard on `component.contains`

`ui/platform/mac/PinchGesture.java:76`. The event carries no location, so the pointer is read when
the event is handled, and it can have left the view by then.

### C13. What stays: the check for an open lyric editor on a zoom

`ui/component/ScoreView.java:786`. Honestly partial: most of the time no lyric editor is open.

### C14. What stays: no menu item for a percent that is not a stop

`ui/component/ZoomStatusBarPanel.java:120`. The wheel, the pinch and the slider give such
percents.

### C15. What stays: a stop with no shortcut gets no accelerator

`ui/component/ZoomStatusBarPanel.java:107` (`ifPresent`). `ZoomStopAction.ZOOM_STOP_SHORTCUTS`
does not list each stop.

### C16. What stays: `ZoomStop.above`, `ZoomStop.below` and the stop function give null

`ui/ZoomStop.java`, `ui/action/ZoomAction.java:42`. Honestly partial: no stop is past the highest
or the lowest.

### C17. What stays: the wheel rule in `ZoomPercent`

The branch at `ui/ViewScale.java:98` is part of the rule (at least one percent), not a guard.
`WHEEL_ZOOM_FACTOR_PER_NOTCH` stays public, because the Javadoc of the public `scaledByWheel` names
it with `{@value}`.

### C18. What stays: `ScoreView.scrollRange`

`ui/component/ScoreView.java:848-856`. `Math.max` is arithmetic for a panel that fits in the
viewport, not a guard on a caller. The method is a function of a Swing `JViewport`, which cannot
take a method, and it has one caller.

### C19. What stays: the order of the `ZoomStop` constants

`above` and `below` depend on the declaration order (`ui/ZoomStop.java`, `ASCENDING`), and no type
carries it. The percent menu shows `ZoomStop.values()` in the same order
(`ui/component/ZoomStatusBarPanel.java:97`), where a wrong order is visible.

- **Ruled out: `ASCENDING` sorts by percent.** Con: the menu still reads the declaration order, so
  the order stays a requirement, and `above` and the menu can then disagree.

### C20. What stays: the wheel rotation and the pinch magnification are `double`s

`InputHandlerCallback.zoomByWheel`, `ScoreView.zoomByMagnification`, `PinchGesture.Listener`.

- **Ruled out: a wrapper type for each.** Con: no signature takes both, so no call site can
  transpose them, and each value goes from the AWT event to the one rule that reads it.

### C21. What stays: a `ZoomAnchor` is made before the zoom is applied, by order alone

The class Javadoc of `ui/component/ZoomAnchor` states that the pointer and the viewport are in the
coordinates of the old zoom. The one production caller,
`ScoreView.applyZoomPercentAndReanchor`, makes the anchor and then applies the zoom.

- **Ruled out: a type for a point at the old zoom.** Con: the wheel and the pinch give a `Point` of
  the present view, so the type is made and unwrapped inside `zoomTo`, and it prevents nothing.

### C22. What stays: the check for macOS before `PinchGesture.installOn`

Settled by C8 of `findings-2.md`.
