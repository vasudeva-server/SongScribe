# E2E Test Guide

Read [testing-common.md](./testing-common.md) first; its
[Choosing the level](./testing-common.md#choosing-the-level) decides whether a behavior belongs
here.

## Rules

- Write one e2e test method per behavior, and put a commit and the Undo of that commit in the same
  method.
- Keep a longer sequence in one method only when its order is the promise.
- Write no method per case of a computation, because e2e proves wiring and the cases along a
  connected path are unit-test concerns.
- Make every e2e method pass when it runs alone and in any order, because a run names single
  methods and the suite orders them at random.
- Start a method that reads the score with `ScoreDriver`'s new-song or fixture operation. It also
  returns the main window to its start size and place, because the window lives for the whole run
  and the geometry of the score's view depends on its size.
- Return the main window with `AppDriver.restoreWindow` at the end of a method that moves or
  resizes the window, or zooms it with the window's own zoom command, because a later method that
  starts no song still runs in that window.
- Restore in `@AfterEach` every preference or current file that a method changes, because neither
  ends with the song.
- Extend `E2ETest` and place the test in `src/test/java/songscribe/e2e/`.
- Prefix every e2e target with `e2e` when running (`./scripts/test.sh e2e ...`), because a bare class
  name routes to the unit task, silently skips an e2e-only class, and still prints a passing count.
- Click a toolbar button with `clickToolbarButton` only when the action has a button of its own in a
  toolbar, choose a barline with `ScoreDriver.selectBarline` and a repeat with
  `ScoreDriver.selectRepeat`, and drive every other action through `clickMenuItem`. An item of the menu of `StaffAnnotationPopupButton`, such as Key Change, is not a button of its own.
- Call coordinate lookups, and any assertion that reads a Swing component's model, inside
  `GuiActionRunner.execute()`.
- Shift-click through `AppDriver.shiftClickAt`.
- Click and drag through `AppDriver` where it has the operation, and not through `robot()`, because
  `AppDriver` first brings the application to the front: an alert of another application that takes
  the front makes the next press do nothing.
- Switch to another application and back through `AppDriver.switchToOtherApplicationAndBack`, never
  with a script in the test. When the click that brings the application back is the promise, use
  `AppDriver.returnFromOtherApplicationWithClickAt`. When the promise is what the application does
  with clicks after a return by the keyboard, use
  `AppDriver.returnFromOtherApplicationWithoutClick`. When the promise is what the application does
  while another one is in front, use `AppDriver.whileOtherApplicationIsInFront`.
- Load a fixture for every edit that the test is not about, such as a note, a line, a mark, a
  lyric, a tie or a key.
- Make an edit through the UI only when the edit, its undo step or the modified state it leaves is
  part of the behavior.
- Name a fixture by its value in `SongFixture`, and take the place of an element in it from that
  value, never from a constant of the test or the driver. A new fixture needs a new value there.
- Never assemble a `Song` directly in an e2e test, because a hand-assembled model skips the reader.
- Hide the Messages panel after the fixture loads, never before, because a load shows the panel when
  the song has a finding or a change and hides it when it has none.
- Hold each driver that a test uses in a `private final` field.
- Add a helper that a second class needs to the driver of its area, never to `E2ETest` and never
  through a new abstract test class.
- Open a modal dialog through `DialogDriver`.
- Find a dialog by its class with `awaitDialog` and an alert with `awaitAlert`, never by its title,
  because a title changes with its wording and its language.
- Run a menu command that opens a dialog or an alert with `awaitDialogFromMenu` or
  `awaitAlertFromMenu`, never with `clickMenuItem`.
- Open no dialog inside `pressKey`, `pressShortcut` or `GuiActionRunner.execute()`, because each returns
  only when the dialog closes. `OpenDialogGuard` closes such a dialog and fails the test.
- Close every modal dialog that a test opens before the test ends.
- Find a dialog control by its component name, never by its label text or its position in the
  container.
- Assert how something looks by painting the component into an image with `PixelCapture`: compare
  its pixels with the production color, with the production icon painted the same way, or with
  another capture of the same run, or compare the bounds of its ink with the expected place and
  size.
- Never compare a capture with a stored image, because fonts and anti-aliasing differ between
  machines.
- Add no save/load round-trip helper to a driver; assert save and load fidelity in the unit tests
  in `songscribe.io.musicxml`.

## The native menu bar

- Drive a menu command with `AppDriver`'s `clickMenuItem`, and select it from the native menu bar
  only when the native selection itself is the promise.
- Select an item of the application menu, such as About, with `AppDriver.selectApplicationMenuItem`.
- Grant Accessibility access, and Automation access to System Events, to the app that started the
  Gradle daemon, because macOS holds that app responsible for the test JVM.
