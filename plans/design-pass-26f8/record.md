# Design Pass — `ZoomController`, `PinchZoomGesture`

Run by `/design-pass 26f8` — register row `26f8`, *Zoom*.

**Status:** 🔄 in progress

**Target.** Production: `src/main/java/songscribe/ui/platform/mac/PinchGesture.java`, and the
members that hold the zoom operations: `ScoreView.zoomTo`, `zoomByWheel` and `zoomByMagnification`
(`ui/component/ScoreView.java`), `ViewScale.ZoomPercent.scaledByWheel` (`ui/ViewScale.java`), and
`ui/action/ZoomAction.java`. Tests: `src/test/java/songscribe/ui/ZoomPercentTest.java`.
`src/test/java/songscribe/e2e/ZoomTest.java` drives the zoom controls of the app.

| Step | Status | Gate | Plan | Notes |
|---|---|---|---|---|
| 1 Map | ✅ | ✅ | — | |
| 2 Class design | ✅ | ✅ | — | `findings-2.md` covers step 2 only: C1 dissolves a type, so step 3 has its own document |
| 3 Unrepresentable states and placement | ✅ | ✅ | — | `findings-3.md` |
| 4 Contracts | ✅ | n/a | — | no domain promise is unsettled |
| 5 Tests and test-only surface | ✅ | n/a | — | `ZoomPercentTest`: the factor lists merged, every case kept |
| 6 Coverage and mutation | ✅ | n/a | — | Every line of `scaledByWheel` runs under `ZoomPercentTest`; the other members of the target are UI wiring that no unit test reaches. No mutation run |
| 7 Review | ✅ | n/a | — | The Zoom In and Zoom Out buttons and all zoom shortcuts now work while a lyric is edited and while a placement waits, by the user's decision (`UIAction.Flag.ENABLED_DURING_PLACEMENT`). `Toolbar.showAsToolbarButton` also takes the focus off; `Actions.zoomStopAction` is the one lookup; the wheel keeps its direction for a tiny turn. The tests of the wheel and the pinch check the contract and not the production formula. Declined: a sideways Cmd+scroll also zooms (user: "Don't change this code", so `ScoreInputHandler` keeps its own copy of the test that `UIUtils.isMenuShortcutKeyDown` holds for `LyricEditor`); `SongRenderer` with `zoomTo`, the second layout in `showDocument`, and the three comments on the fixed point (advisor). Changed e2e: `ZoomTest` (two new methods, all clicks), `MessagesPanelTest.toggleWith`, `AppDriver`, `LyricEditorDriver`, `ScoreDriver.zoomTo`; none has run |
| 8a Suite gate | ✅ | n/a | — | |
| 8b Visual gate | ✅ | n/a | — | no drawing package reached, no comparison. E2e to run first: `ZoomTest.testANewDocumentStartsAtTheNaturalZoom`, `testAZoomWhileALyricIsEditedKeepsTheEditorOpenOnItsNote`, `testAZoomWhileAPlacementWaitsKeepsItWaiting`; then `ZoomTest.testEachZoomControlChangesTheScoreAndTheOthersFollow`, `testAWheelZoomKeepsTheNoteUnderThePointer`, `MessagesPanelTest.testEachControlTogglesThePanelAndTheOtherTwoFollow`, `PreviewTest.testAZoomPlacesThePreviewWhereThePointerIsOnTheZoomedStaff` |
| 9 Close out | ⏳ | n/a | — | |

## Findings claimed

- Every message to an AppKit object goes through `ObjC.onMainThread`
  (`ui/platform/mac/ObjC.java:496`), because the event thread is not the main thread of macOS.
  `onMainThread` waits for its work, through a list of run loop modes that holds `AWTRunLoopMode`:
  without that mode, the call and `LWCToolkit.invokeAndWait` block each other. Pass 26f2 refused a
  form that queues work and does not wait. The rule that a type of the package is for macOS only is
  stated once, in `package-info.java`. The same finding stays in the register for pass 26f9, which
  owns `MacNativeMenuController`.

## Findings raised

- **→ Step 3.** `UIAction.actionPerformed` (`ui/action/UIAction.java`) does not check
  `isEnabled()`, so the zoom action can meet a direction with no stop only when something calls it
  while it is disabled. Name the callers that can, for the null of the stop function of
  `ZoomAction`.
- **→ Step 3.** `ScoreView.zoomTo(ZoomPercent, @Nullable Point)` (`ui/component/ScoreView.java:761`)
  gets a literal `null` from every caller but the wheel and the pinch. The null selects the anchor
  (`ZoomAnchor.withoutPointer` or `atPointer`, in `applyZoomPercentAndReanchor`).
- **→ Step 3.** `PinchGesture.cursorAnchor` (`ui/platform/mac/PinchGesture.java:62-81`)
  is `@Nullable`, with a guard on `MouseInfo.getPointerInfo()` and one on `contains`.
- **→ Step 4.** The comment at `ui/platform/mac/PinchGesture.java:64-66` compares the pinch to
  the wheel path. `InputHandlerCallback.zoomByWheel` states the direction of the rotation, which
  `ViewScale.ZoomPercent.scaledByWheel` states too, and `ScoreView.zoomByWheel` states that the
  point stays in place.
- **→ Step 9.** `plans/design-pass-register.md` names `ZoomController` in the *Notes* of the rows
  24f to 24i and 25j to 25y as a type that they read. The zoom actions and
  `ZoomStatusBarPanel` now call `ScoreView.zoomTo`.

## Domain promises decided
