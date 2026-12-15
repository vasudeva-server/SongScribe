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
- Start a method that reads the score with `ScoreDriver`'s new-song or fixture operation.
- Restore in `@AfterEach` every preference or current file that a method changes, because neither
  ends with the song.
- Extend `E2ETest` and place the test in `src/test/java/songscribe/e2e/`.
- Prefix every e2e target with `e2e` when running (`./scripts/test.sh e2e ...`), because a bare class
  name routes to the unit task, silently skips an e2e-only class, and still prints a passing count.
- Confirm that the action's component name appears in the relevant `Toolbar` subclass before
  clicking a toolbar button, and drive the action through its menu item when it does not.
- Call coordinate lookups, and any assertion that reads a Swing component's model, inside
  `GuiActionRunner.execute()`.
- Use synthetic `MouseEvent`s for shift-click, because the robot does not reliably carry keyboard
  modifiers.
- Force a layout for the affected line after any model mutation and before reading layout data or
  coordinates, because nothing else invalidates the cache and the read answers from the state before
  the mutation.
- Load a fixture for every edit that the test is not about, such as a note, a line, a mark, a
  lyric, a tie or a key.
- Make an edit through the UI only when the edit, its undo step or the modified state it leaves is
  part of the behavior.
- Never assemble a `Song` directly in an e2e test, because a hand-assembled model skips the reader.
- Hide the Messages panel after the fixture loads, never before, because a load shows the panel when
  the song has a finding or a change and hides it when it has none.
- Hold each driver that a test uses in a `private final` field.
- Add a helper that a second class needs to the driver of its area, never to `E2ETest` and never
  through a new abstract test class.
- Drive a modal dialog through `DialogDriver`, because the event thread does not
  return from a modal dialog until it closes, so the trigger must be queued rather than run.
- Find a dialog by its class with `awaitDialog` and an alert with `awaitAlert`, never by its title,
  because a title changes with its wording and its language.
- Find a dialog control by its component name, never by its label text or its position in the
  container.
- Assert a color or an icon by painting the component into an image with `PixelCapture` and comparing its pixels with the production color or with the production icon painted
  the same way, never with a stored image, because fonts and anti-aliasing differ between
  machines.
- Add no save/load round-trip helper to a driver; assert save and load fidelity in the unit tests
  in `songscribe.io.musicxml`.

## The native menu bar

- Drive a menu command with `AppDriver`'s `clickMenuItem`, and select it from the native menu bar
  only when the native selection itself is the promise.
- Select a native menu item with `osascript` through System Events.
- Run `osascript` off the event thread, because the menu click needs that thread.
- Find the application in System Events by the process id of the test JVM, because its process
  name is not unique.
- Read the menu title and the item title from the Swing menu when the item has one, never from a
  literal.
- Select an item of the application menu, such as About, with `AppDriver`'s
  `selectApplicationMenuItem`.
- Wait for the result of a native selection with a time limit, because the selection reaches the
  event thread asynchronously.
- Grant Accessibility access, and Automation access to System Events, to the app that started the
  Gradle daemon, because macOS holds that app responsible for the test JVM.
