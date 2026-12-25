# Check Findings

- **Status**: Fixed
- **Scope**: no `/check` arguments; the commits of branch `design-pass-26b`, `git diff develop...HEAD`, at `d7fd52083`
- **Diagnosis agent**: ae37bbb3c9b68eefa
- **Confirming agent**: a7e46a6644fe2c9d2

These rules bind each fix:

- Paths are relative to `src/main/java/songscribe/` or, for a test, to `src/test/java/songscribe/`.
- Make the fixes in the order of the sections. Compile and run tests only in the final check.
- No zoom gesture changes what it does. A pinch step rounds to the nearest whole percent, so a small step
  can change nothing. A wheel step moves the zoom by at least one percent. Neither carries a remainder to
  the next step.
- `ScoreView.zoomByMagnification` and `ZoomController.zoomByMagnification` keep their parameters, because
  `scripts/compare-rendering.sh` compiles `rendering/SongRenderer.java`, which calls the second, against
  older code too. A magnification of 0.73 from 100% gives 173%.

## ✅ Fix 1: Keep the check mark of the zoom that is already chosen

**Agent:** sonnet, medium

In `ui/component/ZoomStatusBarPanel.java`, a click on the checked stop of the percent menu removes its check
mark. Swing reverses the mark at each click, and `updateState` does not run when the zoom does not change.

- In `buildPercentMenu`, add each item to one `ButtonGroup`, a field of the panel. A group does not let a
  click clear its selected item.
- In `updateState`, clear the group's selection when the percent is not one of the items, and otherwise
  select the one item. A group ignores `setSelected(false)` on its selected item.
- In `e2e/ZoomTest.testEachZoomControlChangesTheScoreAndTheOthersFollow`, after the step that chooses the lowest
  zoom from the menu, open the menu again, choose the checked stop, open the menu once more, and expect
  that stop alone to be checked and the zoom to be the same.

Read `guides/conventions/bindings.md`, `guides/conventions/testing-common.md` and
`guides/conventions/testing-e2e.md`.

**Result:** Before, choosing the already checked zoom in the status-bar menu removed its check mark, so the menu
showed no zoom as chosen until the zoom changed. Now the stops form one group, in which a click cannot clear the
chosen one, and a zoom between stops still leaves every stop unchecked. The e2e method
`ZoomTest.testEachZoomControlChangesTheScoreAndTheOthersFollow` now chooses the checked lowest zoom again and
expects it to stay the only checked stop, with the zoom unchanged. It then closes the menu by choosing that
stop once more, a step the section did not state. The method has not been compiled or run.

## ✅ Fix 3: Ask only for the width of the page, so that one layout is enough

**Agent:** opus, medium

`ScorePanel.getPreferredSize` (`ui/component/score/ScorePanel.java`) includes the present width of the viewport.
When the page becomes taller than the viewport, a vertical scroll bar narrows it, and the first layout
also shows a horizontal scroll bar that a second layout removes. The zoom path does two layouts.
`ScoreView.showDocument` does one.

- `getPreferredSize` returns the content's preferred width plus the horizontal padding on both sides. It
  does not read the parent. The height stays as it is, with the comment about it corrected: the width is
  stretched by `getScrollableTracksViewportWidth`.
- `getScrollableTracksViewportWidth` returns true when the parent is at least as wide as that preferred
  width. Take both from one private method.
- `getPreferredScrollableViewportSize` keeps its result. Its comment gives feedback from the viewport width
  as the reason, which is no longer true. State a reason that is true of the new code, or delete the
  comment.
- In `ScoreView.applyZoomPercentAndRelayout` (`ui/component/ScoreView.java`), delete `scorePanel.invalidate()`
  and the comment above it. In `applyZoomPercentAndReanchor`, delete `scoreScrollPane.validate()`.
  `relayoutPage` already lays out the scroll pane before it returns. The two deletions are correct only
  together with the change to `ScorePanel`.
- Add an e2e class `e2e/ScoreScrollBarTest`. Its one method loads `SongFixture.THREE_NOTES`, asserts that no
  vertical scroll bar shows, loads `SongFixture.MANY_LINES`, asserts that the vertical scroll bar shows and
  that the page is narrower than the viewport, and expects that no horizontal scroll bar shows. Read the
  scroll bars on the event thread.

Read `guides/subsystems/score-view.md`, `guides/subsystems/zoom.md`,
`guides/conventions/testing-common.md` and `guides/conventions/testing-e2e.md`.

**Result:** Before, the gray area around the page asked for at least the width that the view had at that
moment. When a tall song made the vertical scroll bar appear, the view became narrower than that request, so a
horizontal scroll bar appeared too, although the page had room. Only a second layout removed it, and opening a
song did only one. Now the area asks only for the page and the padding on both sides, and it stretches to the
view when the view is wider. One layout then shows the correct scroll bars, and a zoom does one layout instead
of two. The new method `ScoreScrollBarTest.testASongTallerThanTheViewShowsOnlyTheVerticalScrollBar` opens a
short song and then a tall one, and expects the vertical scroll bar only for the tall one and no horizontal
scroll bar. Where the section asks that the page is narrower than the view, the method asks for more: the page
with its padding must fit in the view. A page that is narrower by less than the padding correctly shows a
horizontal scroll bar. If that step fails, the start window is too narrow for the test, and the scroll bars
are not at fault. The method has not been compiled or run.

## ✅ Fix 4: Put the arithmetic of a percent on `ZoomPercent`

**Agent:** opus, medium

Code that compares, divides or scales a `ZoomPercent` (`ui/ViewScale.java`) takes the `int` out of it. The value
100 as natural size is written in four places.

Give `ZoomPercent`:

- `public static final ZoomPercent NATURAL`, 100 percent. `ViewScale.NATURAL`, the stop of 100 in
  `ZoomController`, the shortcut of 100 in `ZoomLevelAction` and `ZoomController.DEFAULT_ZOOM_PERCENT` use it.
  `DEFAULT_ZOOM_PERCENT` stays a constant of its own. Delete `ViewScale.NATURAL_ZOOM_PERCENT`.
- `implements Comparable<ZoomPercent>`. Use it in `ZoomController.nextLevelAbove` and `nextLevelBelow`, in the two
  factories of `ZoomAction`, and in the assertion of
  `ZoomTest.testAWheelZoomKeepsTheNoteUnderThePointer` that the zoom increased.
- `double ratioTo(ZoomPercent other)`. Use it in `ViewScale.viewPxPerDocPx`, with `NATURAL`, and for
  `zoomRatio` in `ScoreView.applyZoomPercentAndReanchor`.
- `ZoomPercent scaledBy(double factor)`, with this full contract: "The whole percent nearest to this percent
  times `factor`, or the limit that it passes: `MIN` or `MAX`. A factor near 1 can give this same percent."
- `ZoomPercent scaledByAtLeastOnePercent(double factor)`, built on `scaledBy`, with this full contract: "As
  `scaledBy`, but a factor above 1 gives at least one percent more than this, and a factor below 1 at least
  one percent less, unless this is already the limit in that direction. A factor of 1 gives this percent."

Then:

- `ZoomController.zoomByMagnification` uses `scaledBy(1 + magnification)`. `ZoomController.zoomByWheel` uses
  `scaledByAtLeastOnePercent` with the factor that it calculates now. Delete the correction and its comment
  from `zoomByWheel`. If the reason about half-up rounding is still not visible in the code, state it in the
  new operation.
- Make `nearest` private, or fold it into `scaledBy`.
- Add the unit test class `ui/ZoomPercentTest`. Derive its cases from the two contracts, as parameterized
  tests of the property: several percents with both limits among them, factors in both directions, factors
  so near 1 that `scaledBy` gives the same percent, a factor of 1, and factors that pass each limit.
- Delete `ZoomTest.testAWheelZoomStopsAtTheHighestAndTheLowestZoom` and what only it uses. The two limits are
  cases of the unit test.

Read `guides/subsystems/zoom.md`, `guides/concepts/spatial-units.md`, `.claude/rules/contracts.md`,
`guides/conventions/testing-common.md` and `guides/conventions/testing-unit.md`.

**Result:** Before, each place that compared, divided or scaled a zoom percent took the bare number out of it, and
the pinch and the wheel each did their own rounding. Now the percent itself does this arithmetic, and natural
size is written once. Each gesture zooms as it did before: a small pinch step can change nothing, and a wheel step
moves the zoom by at least one percent. The comment about half-up rounding is gone, because the promise of
`scaledByAtLeastOnePercent` now states that a step in either direction changes the percent. The new unit test
class `ZoomPercentTest` checks both ways to scale, at and between the limits. It replaces the e2e method that
turned the wheel past each limit, so no e2e test now turns the wheel to a limit. Nothing has been compiled or run;
the IDE inspections show no error.

## ✅ Fix 9: Make a `ViewScale` from a percent with a static factory

**Agent:** sonnet, low

`ViewScale.withZoomPercent` (`ui/ViewScale.java`) ignores the scale that it is called on. Replace it with
`public static ViewScale at(ZoomPercent zoomPercent)`. Use it for `ViewScale.NATURAL`, with
`ZoomPercent.NATURAL` from fix 4, and at the two calls in `ui/component/ScoreView.java`: the initial value of the
field `viewScale`, and `applyZoomPercentAndRelayout`. The constructor stays private.

Read `guides/subsystems/zoom.md`.

**Result:** Before, a new view scale for a zoom was asked from an existing scale, which the request ignored. Now it
comes from the zoom percent alone, by `ViewScale.at`. The app behaves as before. Nothing has been compiled or run;
the IDE inspections show no error.

## ✅ Fix 5: Make the zoom stops an enum

**Agent:** opus, medium

The stops are a list, `ZoomController.ZOOM_LEVEL_PERCENTS`. `ZoomLevelAction` repeats five of them and checks them
when the class loads. This fix uses `Comparable` and `NATURAL` of fix 4.

- Add the enum `ui/ZoomStop` with the nine stops in ascending order: 50, 100, 150, 200, 250, 300, 350, 400
  and 800 percent. Each holds its `ZoomPercent`. The first is `ZoomPercent.MIN`, the second
  `ZoomPercent.NATURAL`, and the last `ZoomPercent.MAX`.
- Give it the static lookups `@Nullable ZoomStop above(ZoomPercent percent)` and
  `@Nullable ZoomStop below(ZoomPercent percent)`. Their Javadocs state: "The nearest stop strictly above
  `percent`, which need not be a stop, or null when there is none", and the same for below. Delete
  `nextLevelAbove`, `nextLevelBelow` and `ZOOM_LEVEL_PERCENTS`.
- `ZoomController.zoomIn` and `zoomOut` go to the next stop, and change nothing when it is null.
- `ZoomAction` enables Zoom In when there is a stop above the zoom, and Zoom Out when there is a stop below.
- Rename `ZoomLevelAction` to `ZoomStopAction`, and `Actions.ZOOM_LEVEL_ACTIONS` to `ZOOM_STOP_ACTIONS`. The action
  holds a `ZoomStop` and answers it in place of its percent. The shortcut table is keyed by `ZoomStop`.
  Delete the static check and the Javadoc of the table. Keep the command names and the string key.
- `ZoomStatusBarPanel` builds its menu from `ZoomStop.values()`. Rename `levelItems` and the other "level" names
  to "stop". Keep the `ButtonGroup` of fix 1.
- `ScoreDriver.zoomTo` takes a `ZoomStop` that has a shortcut. Change its callers in `ZoomTest`,
  `LintToolTipPositionTest` and `MessagesPanelTest`. In `ZoomTest`, `STOP_BELOW_THE_HIGHEST` is the last but one of
  `ZoomStop.values()`, not a number.
- In the member list of `guides/subsystems/zoom.md`, replace `ZoomLevelAction` with `ZoomStopAction`, and add
  `ZoomStop`. In row 24h of `plans/design-pass-register.md`, name `ZoomStopAction`, and add `ZoomStop` to row
  26f8.

Rename with the IDE, and restore any Markdown under `plans/design-pass-26b/` that the rename changes.

Read `guides/subsystems/zoom.md`, `guides/conventions/null-handling.md`, `guides/conventions/guides.md` and
`.claude/rules/contracts.md`.

**Result:** Before, the zooms that the menu offers and that Zoom In and Zoom Out step between were a list of
numbers. The keyboard shortcuts repeated five of those numbers, and a check when the app started made sure that
each was in the list. Now each zoom stop is a named constant of `ZoomStop`, and a shortcut names a stop. A shortcut
for a zoom that is not a stop cannot be written, so the check is gone. The stops, the shortcuts, the menu and the
steps are the same as before. Zoom In and Zoom Out are enabled exactly when there is a stop to go to, which is the
same question that the step itself asks. The first and last stops are named `LOWEST` and `HIGHEST`, and the stop of
100 percent is `NATURAL`. In the register, the note of row 26f8 now names the two types that read `ScoreView`,
because the row holds more than two types. Nothing has been compiled or run; the IDE inspections show no error.

## ✅ Fix 7: Store the zoom of the score view once

**Agent:** sonnet, medium

`ScoreView` (`ui/component/ScoreView.java`) holds the percent in `viewScale` and again in the `ValueProperty` field
`zoomPercent`, which `applyZoomPercent` copies.

- Make the field an `ObservableView` (`binding/ObservableView.java`) that reads `viewScale.getZoomPercent()`.
- In `applyZoomPercent`, replace `zoomPercent.set(...)` with `zoomPercent.notifyObservers()`, at the same place,
  after the new layout.
- Reduce the Javadoc of `zoomPercent()` to: "Notifies after the zoom is applied and the view is laid out
  again."

Read `guides/conventions/bindings.md` and `guides/subsystems/zoom.md`.

**Result:** Before, the score view kept its zoom percent twice: once in its view scale, and again in a second
field that was copied from the first after each zoom. Now the percent is kept only in the view scale, and
`zoomPercent()` reads it from there. Listeners are still told after the new layout, as before. One difference: they
are now told after every zoom request, also one that leaves the percent as it was (a very small pinch step, for
example), where before they heard only of a changed percent. The listeners only redraw from the current percent, so
nothing visible changes, and fix 6 makes such a request do nothing. Nothing has been compiled or run; the IDE
inspections show no error.

## ✅ Fix 6: Zoom the score view with a call, and announce only what a listener needs

**Agent:** opus, medium

`ZoomDidChangeNotification` asks the score view to zoom and also reports the zoom, so three priorities order its
listeners. This fix uses the property of fix 7.

- `ScoreView` gets `public void zoomTo(ZoomPercent percent, @Nullable Point anchorPoint)` in place of
  `applyZoomPercent` and the handler `zoomDidChangeApplyZoom`. It does nothing when the view already has that
  percent. Otherwise it posts a new `ZoomWillChangeNotification`, which has no content, then applies the
  zoom, then notifies the observers of `zoomPercent()`.
- `ZoomController` calculates the target percent and calls `zoomTo`. Delete its private `applyZoom`, and
  `getZoomPercent`. It reads `scoreView.zoomPercent().get()`.
- `LintCalloutController` handles `ZoomWillChangeNotification` in `zoomWillChange`, with no priority. Its Javadoc
  states only that both tooltips must hide before the zoom moves the items that they point at.
- `PreviewElementManager` takes the `ScoreView` as a constructor parameter, and observes `zoomPercent()` with
  `Bindings.onNotify` in place of its handler `zoomDidChange`. Keep the first sentence of the handler's
  Javadoc, the reason, at that line. `SongScribe.buildMainWindow` gets the main window first, and then
  constructs the manager with the window's score view. Keep the observation out of `ScoreView`, because a
  view without a main window must subscribe no preview handler.
- `ZoomAction` reads the zoom from `getScoreView().zoomPercent()` in its constructor and in
  `enableFromOwnRule`. It calls `updateEnabledState` from `Bindings.onNotify` on that property, in place of its
  handler.
- In `ui/action/MockEnvHelper.java`, the mock's `zoomPercent()` returns a `ValueProperty` that holds
  `ZoomPercent.NATURAL`. Delete the `getViewScale()` stub and its comment. First confirm that nothing in
  `AccidentalActionTest`, `PreferenceToggleActionTest`, `ReportPanelStatusTest` and
  `SongSettingsControllerTest`, the four classes that use the helper, reaches `getViewScale()` on the mock.
- Delete `ZoomDidChangeNotification` with its priorities. Delete a level of `HandlerPriority` only if nothing uses
  it. In `guides/subsystems/zoom.md` and in rows 26f8 and 25n of `plans/design-pass-register.md`, name
  `ZoomWillChangeNotification` in its place.
- Add to `e2e/PreviewTest` a method for the preview after a zoom: load `SongFixture.THREE_NOTES`, put the
  pointer on the staff with a quarter note chosen, run Zoom In by its shortcut with the pointer still, and
  expect the staff position of the preview to be the one that `ScoreDriver.staffPositionAt` gives for the
  pointer. Assert first that the point has another staff position after the zoom than before it. Restore
  the window with `AppDriver.restoreWindow`.

Read `guides/subsystems/zoom.md`, `guides/subsystems/messages.md`, `guides/conventions/messages.md`,
`guides/conventions/bindings.md`, `guides/conventions/lifecycle.md`, `guides/conventions/testing-common.md` and
`guides/conventions/testing-e2e.md`.

**Result:** Before, a zoom was one message to the whole program. The score view zoomed when it received that message,
and the other listeners received the same message, so each needed the right priority to run before or after the
score view. A listener with the wrong priority saw the wrong zoom. Now the zoom controls call the score view
directly, and a request for the zoom that the score already has does nothing. The score view first sends a message
that the zoom will change, which hides the two lint tooltips. It then zooms and lays out the page again. Last, it
tells the listeners of its zoom, which are the Zoom In and Zoom Out commands, the status bar and the note preview.
No listener needs a priority. The user sees no difference.

The preview's listener is now made after the main window, because it needs the window's score view. All five levels
of `HandlerPriority` stay, because other code or the test of the message order uses each one. No code that the four
unit test classes run reads the view scale of the mock score view: only score components, the lyric editor and mouse
handlers read it.

The new test, `PreviewTest.testAZoomPlacesThePreviewWhereThePointerIsOnTheZoomedStaff`, zooms from 300% to 350%, not
from 100%, with the line scrolled to the top of the view. Zoom In keeps the top edge of the view in place, so from
100% the staff could move so far that the pointer is no longer on it. Row 26f8 of the register now names `ScoreView`
as the poster of the notification. Nothing has been compiled or run; the IDE inspections show no error.

## ✅ Fix 8: Give the zoom anchor a type of its own

**Agent:** opus, medium

`ScoreView.computeAnchoredViewPosition` (`ui/component/ScoreView.java`) decides where the view scrolls after a zoom.
It takes three points and two sizes, has no contract and has no test. This fix uses `ratioTo` of fix 4 and
`zoomTo` of fix 6.

- Add the package-private type `ui/component/ZoomAnchor`. It holds a point of the score, in the score view's
  coordinates at the old zoom, and the place of that point in the viewport.
- It has two factories: one for a pointer position, and one for no pointer. The Javadoc of the second
  states: "The point of the score at the viewport's horizontal center and top edge." This is the one place
  that states the rule.
- One operation gives the scroll position after a zoom. It takes the ratio of the new zoom to the old, the
  origin of the score view in the scrolled panel after the zoom, and the largest scroll position. Its full
  contract: "The scroll position at which the anchored point of the score has the same place in the
  viewport as before the zoom. Where that is outside the scrollable area, in either direction, the
  position is the nearest edge of that area." State that the result is rounded to whole pixels.
- `ScoreView.applyZoomPercentAndReanchor` makes the anchor before the new layout, and asks it for the position
  after. Delete the if/else that builds the two points, and `computeAnchoredViewPosition`.
- Null means "no pointer" for the anchor of `ScoreView.zoomTo`, `ZoomController.zoomByMagnification` and
  `InputHandlerCallback.zoomByMagnification`. State only that at each, and delete the words about the center
  and the edge. `InputHandlerCallback` says "the viewport center", which is wrong.
- Add the unit test class `ui/component/ZoomAnchorTest`. Derive its cases from the contract, as parameterized
  tests of the property: several anchors and ratios above and below 1, the factory for no pointer, an
  origin that is not zero, a position past each edge, and a page smaller than the viewport.

Read `guides/subsystems/zoom.md`, `guides/subsystems/score-view.md`, `.claude/rules/contracts.md`,
`guides/conventions/testing-common.md` and `guides/conventions/testing-unit.md`.

**Result:** Before, the score view itself calculated where to scroll after a zoom, from three points and two sizes
that a caller could mix up, and no test checked the calculation. Now a small type, `ZoomAnchor`, remembers which
point of the score must stay in place, and gives the scroll position after the zoom. It alone states what happens
when there is no pointer: the middle of the top edge stays in place. The new class `ZoomAnchorTest` checks that the
point keeps its place at several zooms, and that the view stops at each edge of the page.

This also corrects the defect in the **Found:** paragraph of fix 3. The largest scroll position now comes from the
sizes after the new layout. When a zoom makes a scroll bar appear or disappear, the view can now scroll fully to
the bottom and right edges, where before it could be wrong by the thickness of the bar. No test covers this part,
because the unit test gives the largest scroll position to the type directly.

The largest scroll position is passed as a width and a height, not as a point, so that it cannot be exchanged with
the origin of the score view. `ZoomAnchor` is also added to the list of types in the zoom guide. Nothing has been
compiled or run; the IDE inspections show no error.

## ✅ Fix 11: State what each zoom gesture promises

**Agent:** sonnet, low

The Javadocs of `ZoomController.zoomByWheel` and `zoomByMagnification` (`ui/ZoomController.java`) state only the
anchor's coordinates. Make them state:

- `zoomByWheel`: "A negative `preciseWheelRotation` zooms in, and a positive one zooms out. Each rotation other
  than zero changes the zoom, except at the limit in its direction. The point of the score at
  `viewAnchorPoint`, which is in `scoreView`'s coordinates, stays in place, as far as the edges of the page
  permit."
- `zoomByMagnification`: "A positive `magnification` zooms in, and a negative one zooms out. A magnification that
  rounds to the present whole percent changes nothing. The point of the score at `viewAnchorPoint`, which
  is in `scoreView`'s coordinates, stays in place, as far as the edges of the page permit; null means that
  there is no pointer."

Do not repeat the place that a zoom without a pointer holds. `ZoomAnchor` of fix 8 states it.

Read `.claude/rules/contracts.md` and `guides/subsystems/zoom.md`.

**Result:** The descriptions of the two zoom gestures in the code said only which coordinates the pointer
position is in. They now also say which direction zooms in, when a small movement does or does not change the
zoom, and that the point of the score under the pointer stays in place as far as the edges of the page permit.
What the app does is unchanged. The IDE inspections show no problem; nothing was compiled or run.

## ✅ Fix 10: Convert the positions of a lyric with `ViewScale`

**Agent:** sonnet, low

`LyricTextRenderer` (`ui/renderer/LyricTextRenderer.java`) multiplies two staff-space positions by
`viewPxPerSs()` and rounds them. Use `viewScale.toViewPx(new Ss(...)).positionPx()` for the baseline and, in
`drawBox`, for the x position. `drawBox` takes the `ViewScale` in place of the number. The number stays only
for the `g2.scale` call.

Read `guides/conventions/spatial-units.md` and `guides/subsystems/zoom.md`.

**Result:** Before, the code that draws lyrics did its own arithmetic to turn the position of a syllable on the
staff into a screen position. Now it asks the view scale, the one place that knows the zoom, to convert it. The
positions are rounded in the same way as before, so lyrics are drawn where they were. Nothing has been compiled or
run; the IDE inspections show no warning or error.

## ✅ Fix 12: State what `DocumentScale` leaves out

**Agent:** sonnet, low

In the class Javadoc of `dom/DocumentScale.java`, delete the clause about `ViewScale`, from "that
`ViewScale` folds" to "on top of". Add: "Its values include neither the zoom nor the resolution of a
display, so nothing drawn on the screen is sized from it alone." Keep the rest.

Read `.claude/rules/contracts.md`.

**Result:** The description of the document scale said that the screen's scale adds the zoom and the
display resolution on top of it. It now says that its values include neither, so nothing drawn on the
screen is sized from it alone. A programmer is now warned not to size something on screen from these
values only. The app does not change.

## ✅ Fix 13: Delete the rounding from the Javadoc of the preview row width

**Agent:** sonnet, low

In the Javadoc of `SongSettingsTitleTab.lineWidthViewPx` (`ui/dialog/SongSettingsTitleTab.java`), delete "Rounded
up because it is a size." Keep the other sentence.

**Result:** The description of the width of a preview row in the Song Settings dialog said that the width is
rounded up. A caller does not need that fact, so the sentence is gone. The description still says that the
row is as wide as the line at which the preview wraps. The app does not change.

## ✅ Fix 14: State only the threading rule of `ZoomController`

**Agent:** sonnet, low

In the class Javadoc of `ui/ZoomController.java`, replace "All mutators are EDT-only by contract; no locking."
with "All mutators are EDT-only."

**Result:** The description of the class said that its methods that change the zoom may be called only on the
user-interface thread, "by contract", and that it uses no locking. It now says only that they are for that
thread. The rule for a caller is the same, and the app does not change.

## ✅ Fix 15: Reduce the Javadoc of the zoom panel to its purpose

**Agent:** sonnet, low

In the class Javadoc of `ui/component/ZoomStatusBarPanel.java`, keep "Status-bar cluster of zoom controls." and
delete the second sentence.

**Result:** The description of the status-bar zoom panel also told how the slider differs from the buttons and
the menu. A caller does not need that to use the panel. It now says only that the panel is the group of zoom
controls in the status bar. The app does not change.

## ✅ Fix 16: Keep only instructions in the zoom guide

**Agent:** sonnet, low

In the rules of `guides/subsystems/zoom.md`, replace the three rules that speak of "the factor" of `ViewScale` with:

- Put a size on a Swing component only through a `ViewScale`, because a document pixel is never a screen
  pixel.
- Size anything drawn on the screen outside a live view from `ViewScale.NATURAL`, never by a division of a
  zoomed measurement, because that loses information at the layout clamp.
- Use `DocumentScale`, and no `ViewScale`, for output that is not on the screen, because a `ViewScale` depends
  on the main display.

Read `guides/conventions/guides.md`.

**Result:** Three rules in the zoom guide explained how the view scale is built (the zoom and the display
resolution in one number) as well as saying what to do. They now only say what to do, each with one reason. The
explanation is already in the description of the view scale in the code, so no fact is lost. The app does not
change.

## ✅ Fix 17: Name the scroll calculation in the pagination spec

**Agent:** sonnet, low

In `specs/184-pagination.md`, the table of the sites that are replaced cites `ScoreView.applyZoomPercent` with
line numbers. Name `ZoomAnchor` and `ScoreView.applyZoomPercentAndReanchor`, as fix 8 leaves them, and delete
the line numbers of that row.

**Result:** Before, the pagination spec named an old method, with line numbers, as the code that keeps the view in
place during a zoom, and that pagination must replace. It now names `ZoomAnchor` and
`ScoreView.applyZoomPercentAndReanchor`, with no line numbers, so a person who plans pagination finds the right
code. The app does not change.

## ✅ Fix 18: Log why the display could not be measured

**Agent:** sonnet, low

`GraphicUtils.macPhysicalWidthMm` (`util/GraphicUtils.java`) catches each error and returns 0. Log the caught error
as a warning, with its stack trace, before the return. The result stays 0.

Read `guides/conventions/logging.md`.

**Result:** When the app could not read the physical width of the main display on a Mac, it used the system's
screen resolution instead and left no sign of why. It still does, and it now also writes a warning with the
error and its stack trace to the log.

## ✅ Fix 25: Take the place of the note from the fixture

**Agent:** sonnet, low

`e2e/ZoomTest.java` holds the place of a note in the constant `NOTE`. In `e2e/SongFixture.java`, declare
`Place.SECOND_NOTE_OF_THIRD_LINE`, the element of index 1 on the third line, on `MANY_LINES`. Make `ZoomTest` read
it with `SongFixture.MANY_LINES.at(...)`.

Read `guides/conventions/testing-e2e.md`.

**Result:** The zoom test that keeps a note under the pointer wrote down for itself where that note is in the test
song. The list of test songs now states that place, under the name "second note of the third line", and the test
asks the list for it. The test acts on the same note as before. If the test song changes, its places are now
corrected in one file.

## ✅ Fix 27: Find the percent button by its name

**Agent:** sonnet, low

Add a constant for the percent button to `ui/component/ComponentNames.java`, and set it as the name of
`percentButton` in `ui/component/ZoomStatusBarPanel.java`. In `e2e/ZoomTest.java`, `percentButton()` finds the button
by that name. Delete the matcher that looks for a button with no action.

Read `guides/conventions/testing-e2e.md`.

**Result:** The zoom test found the percent button in the status bar as the only button there that runs no
command, so another such button would have broken the test. The button now has a name of its own, and the test
finds it by that name. The user of the app sees no change. The changed test was not run: the final check already
lists it.

## ✅ Fix 21: Drag the slider with the robot

**Agent:** sonnet, medium

`ZoomTest.testEachZoomControlChangesTheScoreAndTheOthersFollow` (`e2e/ZoomTest.java`) calls `setValue` on the slider.
Drag it with the robot, for example with AssertJ Swing's `JSliderFixture.slideTo`, toward `BETWEEN_STOPS`. A
drag does not reach an exact value, so read the value that the slider then has. Assert that it is not the
percent of a `ZoomStop`, and that it is above the lowest zoom. Then expect every control to show it.

Read `guides/conventions/testing-common.md` and `guides/conventions/testing-e2e.md`.

**Result:** Before, the test set the slider's value from code, so a slider that did not answer the mouse would
still pass. Now the robot presses on the thumb, drags it toward 137% and releases. The test then reads where the
slider stopped, checks that this is above the lowest zoom and is not a zoom stop, and expects every control to
show it. It does not use `JSliderFixture.slideTo`: that method moves the pointer without a button pressed and
then sets the value from code, which is the same fault. The test is compiled by no run yet; only the IDE
inspections checked it.

## ✅ Fix 20: Run Zoom In, and click a button of the status bar

**Agent:** sonnet, medium

`ZoomTest.testEachZoomControlChangesTheScoreAndTheOthersFollow` never runs Zoom In and never clicks a zoom button.
After the slider step of fix 21, click the Zoom In button of the status bar. Expect every control to show
the lowest percent of `ZoomStop.values()` that is above the slider's value. Zoom Out stays on its shortcut.
Find the button in the panel by its action, `Actions.ZOOM_IN_ACTION`.

Read `guides/conventions/testing-common.md` and `guides/conventions/testing-e2e.md`.

**Result:** Before, the test never ran Zoom In and never clicked a zoom button, so a status-bar button that did
nothing would still pass. Now, after the drag of the slider, the robot clicks the Zoom In button of the status
bar, and the test expects every control to show the next zoom stop above the value of the drag. The test is
compiled by no run yet; only the IDE inspections checked it.

## ✅ Fix 19: Zoom with the pointer away from the center

**Agent:** sonnet, medium

`ZoomTest.testAWheelZoomKeepsTheNoteUnderThePointer` (`e2e/ZoomTest.java`) puts the note at the horizontal center of
the view, which is also the anchor when the pointer is ignored. Scroll the note to a quarter of the view's
width in place of the center, and rename `scrollToTheCenter` to match. Before the zoom, assert that the note
is wholly in view, and that the horizontal center of the view is outside its bounds by more than the zoom
could hide: after a zoom at the center, the pointer would not be on the note.

Read `guides/conventions/testing-common.md` and `guides/conventions/testing-e2e.md`.

**Result:** The test put the note in the middle of the window. A zoom that ignored the pointer also passed
there. The test now scrolls the note to a quarter of the window's width. Before the zoom, it checks that the
whole note shows, and that the note is so far from the middle that a zoom at the middle would move it off the
pointer. The wheel now turns far enough to reach 800% from 400%, where before it reached 500%, and the test
expects 800%. That makes the zoom known before it happens, so the test can work out how far is far enough.
The test was not run.

## ✅ Fix 22: Check that a tooltip shows before it must hide

**Agent:** sonnet, low

In `e2e/MessagesPanelTest.java`, these five methods click a row and then expect no selection and no tooltip. They
never check that the click showed one:

- `testAZoomClearsTheSelectionAndHidesTheToolTip`
- `testHidingAndShowingThePanelClearsTheSelectionAndHidesTheToolTip`
- `testThePointerLeavingTheListClearsTheSelectionAndHidesTheToolTip`
- `testAnUndoThatKeepsTheRowClearsTheSelectionAndHidesTheToolTip`
- `testAnUndoThatRemovesTheRowClearsTheSelectionAndHidesTheToolTip`

In each, call `assertSelectedWithItsToolTip` directly after the click, as
`testASwitchToAnotherApplicationClearsTheSelectionAndHidesTheToolTip` does.

Read `guides/conventions/testing-e2e.md`.

**Result:** Before, the five tests clicked a row in the Messages panel and then checked only that nothing was
selected and no tooltip showed. They would also pass if the click had done nothing. Now each one first checks
that the click selected the row and showed its tooltip, so a pass means that the zoom, the panel toggle, the
pointer leaving, or the Undo removed them. The tests are not yet compiled or run; the final check does that.

## ✅ Fix 23: Tie the kinds of the position test to `LintMark`

**Agent:** sonnet, low

The enum `Kind` in `e2e/LintToolTipPositionTest.java` lists the kinds of lint mark by hand. Give each constant the
class of its mark. Add the method `testTheKindsCoverEveryLintMark`, which expects those classes to be exactly
`LintMark.class.getPermittedSubclasses()`, in any order.

Read `guides/conventions/testing-unit.md`, under *Asserting that a table is exhaustive*, and
`guides/conventions/testing-e2e.md`.

**Result:** The test of tooltip positions kept its own hand-written list of the kinds of lint mark, so a new
kind could be added to the app and no tooltip test would notice. Each entry now names its mark, and
`testTheKindsCoverEveryLintMark` fails when the app has a kind that the list does not.

## ✅ Fix 24: Check the scroll to a mark in one test

**Agent:** sonnet, low

- Delete `MessagesPanelTest.testARowWhoseMarkIsRightOfTheViewScrollsTheMarkIntoView`, and the imports that only it
  uses.
- In `LintToolTipPositionTest.testAZoomedRowScrollsItsAnnotationClearOfTheViewsRightEdge`, also expect the left
  edge of the item to be in the view after the click.

Read `guides/conventions/testing-e2e.md`.

**Result:** Two e2e tests each checked that a click on a row in the Messages panel scrolls the score sideways to
show the row's mark: one with a repeat, one with an annotation. The repeat test is deleted. The annotation test
checked only the right edge of the annotation. It now also checks that the left edge is in the view, so it fails
if the score scrolls too far. One test now covers the sideways scroll.

## ✅ Fix 26: Show the positions when a check of a position fails

**Agent:** sonnet, low

These checks compare positions and assert only a boolean. Assert on the positions, or put both of them in
the description, so that a failure shows them:

- `ZoomTest.testAWheelZoomKeepsTheNoteUnderThePointer`: the note's bounds and the pointer.
- `MessagesPanelTest.testAClickOnARowWhoseLineIsNotWhollyInViewScrollsTheWholeLineIntoView`: the start state.
- `MessagesPanelTest.assertWholeLineInView`.

Read `guides/conventions/testing-common.md` and `guides/conventions/testing-e2e.md`.

**Result:** When one of these three checks failed, the report said only that a condition was false. It now also shows the positions that were compared: the note's bounds and the pointer in the zoom test, and the line's bounds and the visible area in both Messages panel checks. What the tests check is unchanged.

## ✅ Fix 31: Delete the image code that nothing uses

**Agent:** sonnet, low

In `util/GraphicUtils.java`, nothing in the project calls `readImage(URL)`, `writeImage`, `getImage(File)` or
`setMediaTracker`. Other members serve only those four. Delete all of these:

- `readImage(URL)`, `writeImage` and `setMediaTracker`;
- `getImage(File)`, and `getImage(String)`, which only it calls;
- `readImage(String)`, `getScaledImagePath` and the field `mediaTracker`, which only `getImage(String)` uses, apart
  from `setMediaTracker`;
- `readImage(File)`, which only `readImage(String)` calls;
- `Utils.getResourcePath` (`util/Utils.java`), which only `readImage(String)` calls.

Keep `readImageResource`, which the splash window uses. Delete with `jet_brains_safe_delete`, callers before what
they call, and remove the unused imports from both files.

**Result:** The app had a set of methods for reading and writing picture files that nothing used. All the members
listed above are now deleted, together with the imports that only they needed. The splash window still loads its
picture as before, so a user sees no change. `writeImage`, `setMediaTracker`, `mediaTracker` and
`Utils.getResourcePath` were deleted by hand instead of with `jet_brains_safe_delete`, which refused them because
this file names them.

## ✅ Fix 32: Use the constants where they are defined in two e2e files

**Agent:** sonnet, low

- In `e2e/SongFixture.java`, `onSecondLine` and `onThirdLine` add 1 and 2 to `ScoreDriver.FIRST_LINE`. Use
  `ScoreDriver.SECOND_LINE` and `ScoreDriver.THIRD_LINE`.
- In `ZoomTest.zoomByWheelAt` (`e2e/ZoomTest.java`), replace `MouseWheelEvent.MOUSE_WHEEL` with
  `MouseEvent.MOUSE_WHEEL`, the class that declares the constant.

**Result:** Before, the test songs worked out the second and third line by adding 1 and 2 to the number of the first
line, and the wheel-zoom helper named the wheel event constant through a subclass of the class that declares it. Now
both use the constants where they are defined. The values are the same, so the tests do the same things as before.

## ✅ Fix 33: Correct the zoom names in the register of design passes

**Agent:** sonnet, low

In `plans/design-pass-register.md`, an item for pass 25v, near line 820, names `ViewScale.factor()`, which does not
exist. Name what it is now. Then find in the same file, in rows that still wait to start, each other name that
the commits of this branch or fixes 1 to 32 removed or renamed. Correct it, or delete the item when a fix already
did its work. Do not change what a finished row records.

Read `guides/conventions/guides.md` and `~/.claude/guides/documents.md`.

**Result:** The waiting item for pass 25v named a method, `ViewScale.factor()`, that no longer exists. It now says
that each conversion of `ViewScale` holds `DISPLAY_FACTOR`, which comes from the dpi of the main display when the
app started. The item stays, because no fix makes a window on another display life-size. The sentence that said
which earlier pass made that change is gone, because a waiting item holds no history. A search of the register for
the other names that the commits and the fixes removed or renamed found none.

## ✅ Final check

**Agent:** opus, medium

- Compile with `./scripts/compile.sh --test`.
- Run the unit tests:
  `./scripts/test.sh ZoomPercentTest ZoomAnchorTest AccidentalActionTest PreferenceToggleActionTest ReportPanelStatusTest SongSettingsControllerTest`.
  The last four use `MockEnvHelper`, which fix 6 changes.
- Run `./scripts/compare-rendering.sh d7fd52083`. It compares the page, and it includes uncommitted changes. No
  image may differ. Fixes 3, 4, 6, 8 and 9 change the zoom path, and fix 10 changes how a lyric is placed.
- Run the e2e tests in the main session, the new and changed ones first:
  - `ScoreScrollBarTest`, its one method: new in fix 3.
  - `ZoomTest.testEachZoomControlChangesTheScoreAndTheOthersFollow`: changed by fixes 1, 5, 20, 21 and 27. It
    covers the check mark, the stops and the enabled state of the zoom actions.
  - `ZoomTest.testAWheelZoomKeepsTheNoteUnderThePointer`: changed by fixes 4, 19, 25 and 26. It covers the
    pointer's way to `ZoomAnchor`.
  - `PreviewTest.testAZoomPlacesThePreviewWhereThePointerIsOnTheZoomedStaff`: new in fix 6.
  - The five methods of `MessagesPanelTest` that fix 22 names: changed. The first also covers
    `ZoomWillChangeNotification`.
  - `MessagesPanelTest.testAClickOnARowWhoseLineIsNotWhollyInViewScrollsTheWholeLineIntoView`: changed by fix 26.
  - `LintToolTipPositionTest.testTheKindsCoverEveryLintMark`: new in fix 23.
  - `LintToolTipPositionTest.testAZoomedRowScrollsItsAnnotationClearOfTheViewsRightEdge`: changed by fixes 5 and 24.
- Then run the affected one:
  - `MessagesPanelTest.testAZoomHidesTheHoverToolTip`: fix 6 changes the message that hides the hover tooltip
    at its Zoom In step.

**Result:** `./scripts/test.sh` built the application and all the tests, the e2e tests included, and ran the six unit
test classes named above. All 290 tests passed on the first run, so nothing was corrected. 

**E2e and rendering result:** every e2e method named above passed in its first run, with no revision. The
rendering comparison with `d7fd52083` compared 392 images, and none differs.
