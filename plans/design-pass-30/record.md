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
| 4 Contracts | ⏳ | n/a | — | |
| 5 Tests and test-only surface | ⏳ | n/a | — | |
| 6 Coverage and mutation | ⏳ | n/a | — | mutation is opportunistic |
| 7 Review | ⏳ | n/a | — | |
| 8a Suite gate | ⏳ | n/a | — | |
| 8b Visual gate | ⏳ | n/a | — | |
| 9 Close out | ⏳ | n/a | — | |

## Findings claimed

- `SongScribe.logBanner` is `public` for `UnitTest` and `AppDriver` alone (see *Findings raised*).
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

- **→ Step 3.** The member that installs the reaction of the process (`findings-2.md`, C1): whether a second
  install in one process can be written at all, and whether the method of the reaction can return what
  `RuntimeError` throws, so that the compiler knows it does not return (`error/RuntimeError.java:90` throws
  an `AssertionError("unreachable")` for that today).
- **→ Step 3.** `RuntimeError.exit(String logMessage, String userMessage)` (`error/RuntimeError.java:64`) has two
  adjacent `String` parameters that a call site can transpose, and `exit(String)` beside it.
- **→ Step 3.** The command line crosses three layers as `String[]`: `SongScribe.main`, `Startup.run`,
  `Startup.launch`, and becomes files only in `Startup.startupAction` (`ui/component/Startup.java`).
- **→ Step 3.** `SongScribe.resolveLogDir` is `@Nullable` (`SongScribe.java:44`), and
  `truncateLogIfRequested` reads back the system property that `configureLogging` set (`:78`, `:100`). The
  literals `songscribe.log.dir` and `songscribe.log.level` are each written twice (`:78`, `:100`; `:88`, `:119`).
- **→ Step 5.** `SongScribe.logBanner` (`SongScribe.java:91`) is public and takes the name of the app only for
  `src/test/java/songscribe/UnitTest.java:126` and `src/test/java/songscribe/e2e/AppDriver.java:400`.
- **→ Step 5.** `AppDriver` installs no reaction, so a fatal error in the e2e process exits with no
  alert.
- **→ Step 5.** `src/test/java/songscribe/RequiresDisplay.java` has no user: `ide_find_references` on
  `songscribe.RequiresDisplay` in the test tree answers only its own `@ExtendWith`.

- **→ Step 5.** No production process reaches the suppressed branches
  (`ui/OptionDialogs.java:108-110`, `:144-146`), and six production sites supply `suppressedAnswer` only for a
  test process. `Output.confirm`'s Javadoc (`ui/Output.java:69-70`) promises a behavior "where dialogs are
  suppressed", and `OutputTest.testWithDialogsSuppressedAFindingAllowsASaveAndRefusesAPrint` tests it. Decide
  whether a choice asked with no person throws, so that `suppressedAnswer` and that promise are deleted.
- **→ Step 5.** `initMinimalTheme` and `buildMainWindow` of `ui.component.Startup` have one production caller, `Startup` itself,
  so their `public` serves `src/test/java/songscribe/e2e/AppDriver.java` alone.
- **→ Step 8.** Not run: a launch of the app, with and without `CONSOLE_LOG`. It must show that Logback
  resolves `logback.configurationFile=logback-console.xml` as a classpath resource; `findings-3.md`, C3,
  states what to do if it does not.

## Domain promises decided
