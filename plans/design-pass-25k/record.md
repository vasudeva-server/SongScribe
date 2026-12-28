# Design Pass — score component and overlay bases

Run by `/design-pass 25k` — register row `25k + 25l`, *Score component and overlay bases*.

**Status:** 🔄 in progress

**Target.** Production:

- `src/main/java/songscribe/ui/component/score/ScoreComponent.java`
- `src/main/java/songscribe/ui/component/score/EntryGesture.java`
- `src/main/java/songscribe/ui/component/score/PressOwner.java`
- `src/main/java/songscribe/ui/component/score/LineOverlayComponent.java`
- `src/main/java/songscribe/ui/component/score/InsertionMarkerOverlay.java`
- `src/main/java/songscribe/ui/component/InsertionPointBanner.java`
- `src/main/java/songscribe/ui/component/score/TextLines.java`
- `src/main/java/songscribe/ui/renderer/MiddleLine.java`

Tests:

- `src/test/java/songscribe/e2e/ClickGestureTest.java`
- `src/test/java/songscribe/e2e/LineOverlayTest.java`
- `src/test/java/songscribe/e2e/ThemeChangeTest.java`, only
  `testTheInsertionPointMessageLooksTheSameAfterAThemeChange`

No unit test names a type of the target.

| Step | Status | Gate | Plan | Notes |
|---|---|---|---|---|
| 1 Map | ✅ | ✅ | — | |
| 2 Class design | ✅ | ✅ | — | `findings-2.md` covers step 2 only: its items dissolve, create and rename types. |
| 3 Unrepresentable states and placement | ✅ | ✅ | — | |
| 4 Contracts | ✅ | n/a | — | |
| 5 Tests and test-only surface | ✅ | n/a | — | Every test of the *Target* is kept; the dialog and alert cases of `ClickGestureTest` are now one parameterized method, `testTheSecondClickOfADoubleClickThatClosesADialogOrAnAlertEntersANote`, which is compiled and has not run (8a). No test-only surface. |
| 6 Coverage and mutation | ✅ | n/a | — | No coverage run: no unit test names a type of the target, and `coverage.sh unit` has nothing to run. No mutation run. |
| 7 Review | ✅ | n/a | — | 24 findings fixed, no production bug. Design: `LineOverlayComponent` reports only a real change between hidden and shown (`visibilityDidChange`), and works out a placement before it changes state; `ScoreView.addOverlay` always puts the last component on top. Contracts: the promise of a press on the selection is on `LineSelectionHandler.handlePress`, and `InsertionPointBanner` promises one look in both themes. New: `PreviewTest.testAPreviewThatGoesAwayUnderAPointerAtRestShowsThePointer` and the class `MouseSelectionTest`. The advisor declined two: a record for the two points of `GraphicUtils.capInset`, because a swapped pair would still compile, and a second text drawing setting to keep equal, because there is none. No finding is open. |
| 8a Suite gate | ✅ | n/a | — | |
| 8b Visual gate | ✅ | n/a | — | The comparison shows no difference in 634 images, and each new, changed and affected e2e method passed. New: the two `…PasteMessage…` methods of `PasteTest` and the fixture `text-blocks.musicxml`. Revisions: `testThePasteMessageStaysCenteredOverTheScoreWhenTheWindowIsResized` 1 (the banner did not lay out its pill after a resize, at the base too; the method now widens the window). |
| 9 Close out | ⏳ | n/a | — | |

## Findings claimed

- `MouseSelectionTest.testAClickOnANoteOfASelectedRangeSelectsOnlyThatNote`, added by pass 23h, is untriaged. Pass 25s
  holds the same finding for its part.
- `e2e/LineOverlayTest` was added by pass 19b. It checks that the component of an overlay covers every pixel that the
  overlay paints, which is the contract of `LineOverlayComponent.PlacedInk.boundsSs`, for the insertion marker (this
  pass) and for the preview element and the preview glissando (25r). The pass also changed `e2e/PixelCapture` (it paints
  a component into an image with a margin) and `e2e/ScoreDriver`: `awaitHostCanBePlaced` waits until a grace note can
  take its host, and `e2e/ClickGestureTest` calls it, which is untriaged: its subject is `EntryGesture`. The failure of
  `testTheGlissandoRunsFromTheGraceNoteToTheHost` stays with pass 25r in `carry-forward.md`.
- `layout/LayoutElementMemo` is the one holder of a measured place, for one layout and one element.
  `PreviewElementOverlay` and `InsertionMarkerOverlay` each hold one of `layout/PreviewPlacement`, and
  `ui/edit/GraceEntry` holds one of `layout/InsertionPlacement`. Add no other cache of a place, in `LayoutHitTester` or
  in `LayoutResult`. A change of the preview element in place must reach the overlays as a change that calls
  `RecordedInkOverlay.markInkStale()`, never as a move alone, or the held place is stale. An override of
  `markInkStale()` calls super. `PreviewElementOverlay` places its element in the layout that its preview holds, not in
  the current layout of the line. `InsertionMarkerOverlay` never invalidates, because nothing changes its crotchet.
- `e2e/ThemeChangeTest.testTheInsertionPointMessageLooksTheSameAfterAThemeChange`, added by pass 26a, is untriaged.
- The press decides who gets the click. `PressOwner` (`ui/component/score/PressOwner.java`) is `GRACE_NOTE`, `HOST`,
  `PLACEMENT` or `ORDINARY`. `LineComponent` holds the owner of its last press, and `LineComponent.clicked`
  (`ui/component/score/LineComponent.java`) gives the click to that owner only. When the interaction of the owner is
  over, the click does nothing. Both `pressed` and `clicked` ask whether the score plays before the event
  reaches an entry or a placement. Add no flag for this to `GraceEntry` or `InsertionPointMode`.
- `InsertionPointMode.enter` builds an `InsertionPointBanner` before it finds the component under the mouse, and shows
  it afterwards. The constructor of `InsertionPointBanner` must put nothing on the screen.
- `e2e/LineOverlayTest.testThePreviewOfAnEighthNoteCarriesItsFlag`, added by pass 18q, is untriaged. Pass 25r holds the
  same finding for its part. The fixture `beams-stems-and-slides.musicxml` serves `scripts/compare-rendering.sh` too.
- `PreviewElementOverlay.HIDDEN_CURSOR` (`ui/component/score/PreviewElementOverlay.java`) stays `@Nullable`: a
  headless toolkit makes no cursor, and `setCursor` takes `null` for none.
- `LineOverlayTest.testAPasteStartedWithThePointerAtRestShowsItsMarkerThere`, added by pass 26f4, is untriaged.
- `EntryGesture.install` (`ui/component/score/EntryGesture.java`) adds one application-wide listener that forgets the
  last entry at each left press with click count 1 in any window, and at each window that stops being active.
  `SongScribe.buildMainWindow` calls it one time (`SongScribe.java:248`). `EntryGesture` owns the rule, so that no window
  or owner resets it. Refused: a reset when a dialog closes, because an alert and a file dialog post no
  `DialogVisibilityDidChangeNotification`; and a comparison of press times, because on macOS Java stamps a press when it
  handles it, so a slow double-click could enter two notes. Nothing checks a double-click on a button of a native file dialog, by a decision of the user. The e2e tests set the click count through the Java robot, so they do not show that the system
  carries the count from one window to another.
- `e2e/ClickGestureTest.testTheClickThatBringsTheApplicationBackEntersNoNoteAndTheNextClickEntersOne`
  (`src/test/java/songscribe/e2e/ClickGestureTest.java:143`) failed one time during pass 19b (seed
  -3666209204793921821). The click brought the application to the front, and then for 10 seconds no component had the
  focus or the glass pane still blocked clicks. The cause is not known. It passed in pass 25g, which rewrote the gate.
  The timeout message of `AppDriver.awaitReturn` (`src/test/java/songscribe/e2e/AppDriver.java:865`) names the focus
  owner, the focused window, the active window and the state of the glass pane, so read it at the next failure.
- These tests of `ClickGestureTest`, added by pass 25g, are untriaged:
  `testTheClickThatClosesTheAboutWindowEntersNoNoteAndTheSecondClickOfTheDoubleClickEntersOne` and
  `testTheSecondClickOfADoubleClickThatClosesADialogOrAnAlertEntersANote`.
- `SongSettingsOpenAction.openAt` (`ui/action/SongSettingsOpenAction.java`) is the only way in for a double-click on a
  part of the header. It asks the enabled state of the command, opens nothing when that is off, and answers whether it
  opened the dialog. So `ScoreComponent.clicked` states no condition. Add no condition beside a mouse handler.

## Findings raised

- **→ Step 3.** `LineOverlayComponent` (`ui/component/score/LineOverlayComponent.java:76-85`) keeps its last placement
  in four fields: `lastLineOriginViewPx` (`@Nullable`), `lastViewPxPerSs` (0 for none), `lastPlacedInk` (`@Nullable`)
  and `lineOriginInComponentViewPx`. `paintComponent` reads the scale from the line again and not the one that the
  bounds were computed with. Item C4 of `findings-2.md` names the owner.
- **→ Step 3.** `InsertionMarkerOverlay.targetIndex` is a `@Nullable Integer` that `setTarget` writes together with
  the line. `placedInk` tests it for null, and has one caller, `LineOverlayComponent.updateBounds`, which calls it only
  with a target line. `placedInk` also tests `line.getLayoutResult()` for null, where `InsertionPointMode.updateTarget`
  calls `requireLayoutResult()` on the same line before it sets the target.
- **→ Step 3.** `LineOverlayComponent.showOn(@Nullable LineComponent)` shows and hides. `InsertionMarkerOverlay.clearTarget`
  passes the literal `null`.
- **→ Step 3.** `LineOverlayComponent.setHidesCursor` has two callers, both in `PreviewCursorHider` (`:91`, `:118`), for
  the preview overlay only. `updateHostCursor` (`LineOverlayComponent.java:268`) computes the cursor of the host from
  all overlays of the host, with the same walk over the children as `ScoreView.forEachLineOverlay`. It is a function
  of the host.
- **→ Step 3.** `ScoreComponent.drawTextLines` and `textLinesHeightViewPx` (`ui/component/score/ScoreComponent.java:119`,
  `:132`) are static functions of a text and a font. `FootnotesComponent`, `TranslationComponent` and `LyricsComponent`
  call them, and `LyricsComponent.java:59` calls `TextMeasurement.widestLineAdvance` for the width of the same text.
- **→ Step 3.** `isLaterClickOfTakenGesture` in the adapter of `ScoreComponent` (`ScoreComponent.java:67-69`) is a
  function of the gesture and a mouse event, and it is the one caller of `EntryGesture.isTaken`.
- **→ Step 3.** `InsertionPointMode` puts the banner (`InsertionPointBanner`) on the layered pane and takes it off:
  `preparePlacement` makes the listener that keeps its bounds, `PendingPlacement` holds that listener, and
  `raiseBanner` and `dropBanner` add and remove both. The constructor of the banner must still put nothing on the
  screen, as *Findings claimed* states.
- **→ Step 3.** `GraceEntry.mousePressed` (`ui/edit/GraceEntry.java:269`) returns `@Nullable PressOwner`, and
  only `GRACE_NOTE`, `HOST` or null (`:272-300`).
- **→ Step 7.** `LineRenderer.drawStaffLines` (`ui/component/score/LineRenderer.java`) bounds its loop over the staff
  lines with the literals -2 and 2, which are magic numbers. `Staff.STAFF_HALF_SS` states the same half height.
- The user decided that a double-click on a button of a native file dialog needs no check: the review had added manual
  check 13 of `MainFrame.md` for it, and step 8 deleted it.

## Domain promises decided
