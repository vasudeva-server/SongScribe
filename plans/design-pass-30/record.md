# Design Pass — `songscribe`: `SongScribe`; `error`

Run by `/design-pass 30` — register row `30`, *Application entry point*.

**Status:** 🔄 in progress

**Target.** Production: `src/main/java/songscribe/SongScribe.java`, `src/main/java/songscribe/error/`
(`RuntimeError.java`, `FatalErrorReaction.java`, `UserMessage.java`, `package-info.java`), `src/main/java/songscribe/ui/FatalErrorAlert.java`,
`src/main/java/songscribe/util/AppDirectories.java`.
No test class covers these types. `src/test/java/songscribe/UnitTest.java`
and `src/test/java/songscribe/e2e/AppDriver.java` are the test bases that call them.

| Step | Status | Gate | Plan | Notes |
|---|---|---|---|---|
| 1 Map | ✅ | ✅ | — | |
| 2 Class design | ✅ | ✅ | — | `findings-2.md` covers step 2 alone: C1 and C2 create a type, so step 3 has its own document |
| 3 Unrepresentable states and placement | ✅ | ✅ | — | |
| 4 Contracts | ✅ | n/a | — | |
| 5 Tests and test-only surface | ✅ | n/a | — | no test class, and no promise that needs one |
| 6 Coverage and mutation | ✅ | n/a | — | no test class, and no promise that needs one |
| 7 Review | ⏳ | n/a | — | 16 fixes, none a workaround: a failed launch raises its fatal error directly with its cause; the raising methods return `Error`; `EXIT_STATUS` moved to `FatalErrorReaction`; `SongScribe` owns the log file name; `SongScribeDocument` replaces `SoftwareLines`; the rest are contract and comment corrections. Advisor: the item about dialogs in `UnitTest` stays, reworded. Declined by the advisor: no fatal entry in `StartupErrorQueue` (the main window would open behind the alert); the e2e start without the sound file (it already fails); log detail in the text of a failed unit test (only tests would read it) |
| 8a Suite gate | ⏳ | n/a | — | |
| 8b Visual gate | ⏳ | n/a | — | |
| 9 Close out | ⏳ | n/a | — | |

## Findings claimed

- The message bus: `MessageCenter.exitOnPublicationError`,
  the application's policy for a handler that throws, calls `RuntimeError.exit`. The public
  constructor of `MessageCenter` fixes that policy, and the package-private constructor takes
  another `IPublicationErrorHandler`, for `MessageCenterTestHelper`. No instance is global: an
  object posts or subscribes only when its constructor was handed the bus, and `MainFrame` and
  `ScoreView` have no accessor for it. Do not add one. `VisibleDialogs` holds no bus: `MainFrame`
  observes its count and posts, so an alert that shows before the window exists posts nothing.
- `SongScribe.main` calls `Startup.run` (`ui/component/Startup.java:81`) with the one `MessageCenter` of the app, which `main` builds.
  `Startup.run` owns the launch: the splash, the wait for MIDI, the startup errors and the first action. It exits the app at
  `:91`, when the theme does not initialize, and through `RuntimeError.exit` at `:194`, for a fatal startup error. No test reaches `Startup.run`, because
  the e2e process builds its own window in `AppDriver`. A change to it needs a real launch of the app to verify it.
- The theme, the fonts, the main window and the warm-up of the first dialog are in `ui.component.Startup`. Pass 26f4
  refused `AppearanceManager` for the theme and the fonts, because neither the fonts nor the debug inspectors are appearance.
- Only `Startup.buildMainWindow` builds a `PreviewFollower`, and `ScoreView` does not. Pass 26b put it there on
  purpose: a `ScoreView` with no main window, as a headless conversion makes it, must subscribe no preview handler.

## Findings raised

- **→ Step 8.** Not run: a launch of the app, with and without `CONSOLE_LOG`. It must show that Logback
  resolves `logback.configurationFile=logback-console.xml` as a classpath resource; `findings-3.md`, C3,
  states what to do if it does not.

## Domain promises decided
