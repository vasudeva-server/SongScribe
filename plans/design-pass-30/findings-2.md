# Design Pass 30 — Findings of Step 2

Paths are relative to `src/main/java/songscribe/` unless they start with `src/`.

## Class design

### Decisions

#### D1. Which type states that a person is there to answer a dialog

**Decision:** A. `OptionDialogs` shows no dialog until an entry point states that a person is at the display, through one public static member. `SongScribe.main` calls it before anything can alert, and `AppDriver.start` calls it in place of `AppDriver.java:396`. `setSuppressDialogs`, the field at `ui/OptionDialogs.java:70` and the `GraphicsEnvironment.isHeadless()` clause at `:230` are deleted, and `UnitTest` calls nothing.

`OptionDialogs.isSuppressed()` (`ui/OptionDialogs.java:229-231`) answers
`GraphicsEnvironment.isHeadless() || suppressDialogs`. `setSuppressDialogs` (`:74-76`) has two
callers, both in the test tree: `ide_find_references` on
`songscribe.ui.OptionDialogs#setSuppressDialogs` answers `src/test/java/songscribe/UnitTest.java:108`
(`true`) and `src/test/java/songscribe/e2e/AppDriver.java:396` (`false`, which restates the
initial value at `:70`). The unit test process has a display and nobody at it, which
`isHeadless()` cannot say. `SongScribe.main` is the only production entry point (a text search
for `void main(` in `src/main/java` answers `SongScribe.java:157` alone), and it shows a
splash, so no production process is headless.

- **A. The entry point states it.** `OptionDialogs` shows no dialog until the entry point of a
  process with a person at the display says so, through one public static member.
  `SongScribe.main` calls it before anything can alert, and `AppDriver.start` calls it in
  place of `AppDriver.java:396`. `setSuppressDialogs` and the `GraphicsEnvironment.isHeadless()`
  clause are deleted, and `UnitTest` calls nothing.
  - Pro: the member has a production caller, and the fact is stated by the one place that
    knows it instead of inferred from the JVM.
  - Con: the suppressed branches (`ui/OptionDialogs.java:108-110`, `:144-146`) and the
    component `suppressedAnswer` of `Choice` (`:258`) and of `ActionOrCancel` (`:294`) stay
    production code that only a test process runs. Six production sites supply that
    component: `ui/Output.java:36`, `ui/component/MainFrame.java:487` and `:646`,
    `ui/component/StartingMarkPrompt.java:60`, `ui/component/SplitWordPrompt.java:66`,
    `ui/component/ScoreViewController.java:384`.
- **B. The JVM states it.** `setSuppressDialogs` is deleted, the `isHeadless()` clause stays,
  and the unit test task runs with `-Djava.awt.headless=true`.
  - Pro: no member is added.
  - Con: four production sites take another branch when the JVM is headless
    (`ui/UIUtils.java:48`, `ui/platform/MainDisplay.java:50`,
    `ui/component/score/PreviewElementOverlay.java:47`, `font/TextMeasurement.java:77`), so
    every unit test would measure text and resolve the display on the branch that the app
    never runs. No unit test could build a window (`src/test/java/songscribe/RequiresDisplay.java:34-44`).
    The con of A holds here too.
- **C. Nothing states it.** `OptionDialogs` always shows. The suppressed branches and both
  `suppressedAnswer` components are deleted. A class that alerts or asks gets the prompt as a
  collaborator in its constructor, and a test hands it one that records.
  - Pro: no production code runs only in a test process.
  - Con: a unit test that reaches an alert through an object it built without a recording
    prompt blocks on a modal dialog that nobody dismisses. That is the hung suite which
    `src/test/java/songscribe/UnitTest.java:103-108` prevents today for every class at once.

The agent leans to A: what varies is real, a process with a person and a process without one,
and the entry point owns that fact.

### Confirmations

**Decision:** confirmed as written, except the entries that carry their own line.

#### C1. Raising a fatal error and reacting to one are two concepts, and the reaction gets a type

`RuntimeError` holds both. `ide_find_references` on `songscribe.error.RuntimeError` answers 122
usages: classes of `dom`, `layout`, `io`, `font`, `smufl`, `hit` and `ui` raise through `exit`
and `missingResource`, while the reaction is a Swing alert (`error/RuntimeError.java:95`) and
`System.exit` (`:48`, `:97`). So `error` imports `songscribe.ui.OptionDialogs` (`:30`), and `dom`
reaches `ui` through it, which `src/test/java/songscribe/PackageDependencyTest.java:69` forbids
for a direct import. The test process changes the reaction through
`setExitHandlerForTesting` and `resetAlertShownForTesting` (`:101-107`), whose only callers are
`src/test/java/songscribe/error/RuntimeErrorTestHelper.java:34`, `:35` and `:45`.

The structure:

- **`songscribe.error.FatalErrorReaction`**, a new interface with one method. It takes the
  message for the user and never returns normally.
- **`RuntimeError` keeps the raising**: the five factories, and the log entry. It holds the one
  reaction of the process, and a public static member installs it. `SongScribe.main` is the
  production caller. `RuntimeError` owns the invariant that every raise is logged before any
  reaction runs.
- **The reaction in force when no entry point installs one terminates the process with the
  exit status, and shows nothing.** That is how an entry point without a display reports and
  terminates: the log entry, then the status. A headless process does the same today, because
  `ui/OptionDialogs.java:230` suppresses the alert before `error/RuntimeError.java:97` exits.
- **Deleted from `RuntimeError`**: `ALERT_SHOWN`, `exitHandler`, `setExitHandlerForTesting`,
  `resetAlertShownForTesting`, `ExitInProgressError`, and the import of `OptionDialogs`. The
  unit test base installs, through the same public member, a reaction that throws.

What rules out each other structure:

- **Two methods, report and terminate, with the at-most-once guard left in `RuntimeError`.** A
  reaction that throws from terminate leaves the guard set, so the test process needs a reset
  member again: `RuntimeErrorTestHelper.java:35` and `:45` exist for that.
- **No installed reaction: `exit` returns an error to throw, and the handler at the top of
  each thread reacts.** A fatal error raised inside a `@Handler` never reaches the top:
  MBassador catches what the publication-error handler throws (`message/MessageCenter.java:86-89`),
  and the app would go on in the state that the error declared impossible.
  `SongScribe.java:152` and `lifecycle/Shutdown.java:151` catch `Throwable` too.
- **A default reaction that throws.** The same catch sites swallow it in a process that
  installed nothing.
- **A scope, as *Scope a global before you swap it* asks first.** The reaction lasts as long as
  the process, no bounded piece of work varies it, and no two are live at once:
  `RuntimeErrorTestHelper.install` has one caller, the static initializer at `UnitTest.java:109`.
- **A constructor parameter.** The raising sites are static and at any depth of `dom` and
  `layout`, such as `dom/StaffElement.java:181` and `layout/LayoutResult.java:156`.

#### C2. The reaction of the app is one type, `songscribe.ui.FatalErrorAlert`

Three pieces work only together, and two types hold them today: the at-most-once guard
(`error/RuntimeError.java:45`, `:91-93`), the error that a raise throws while the alert is up
(`:73-77`), and the default uncaught-exception handler, which ignores that error and sends
every other throwable to the alert (`SongScribe.java:160-181`).

`FatalErrorAlert` implements `FatalErrorReaction`: it shows the alert once, then exits with the
status. It owns the error type, which becomes private to it, and the uncaught-exception
handler. One public static member installs both the reaction and the handler, and
`SongScribe.main` calls it where `SongScribe.java:160` is now. `AppDriver` installs neither.

- **Ruled out: private members of `SongScribe`.** `OptionDialogs.showFatalErrorMessage`
  (`ui/OptionDialogs.java:90`) then stays public for one caller outside its package, and
  `SongScribe` holds a concept of Swing beside the setup of the process.

#### C3. `SongScribe` is two concepts, and the assembly of the UI joins `Startup`

`SongScribe` holds the setup of the process (`main`, the logging, the system properties, the
MusicXML warm-up) and three steps of the launch of the UI: `initMinimalTheme` (`SongScribe.java:212`),
`installEagerFonts` (`:234`) and `buildMainWindow` (`:243`). The launch calls back up for them:
`ui/component/Startup.java:75` and `:98`, with `SongScribe.java:209` calling `Startup.run`, a
cycle between the root package and `ui.component`. `src/test/java/songscribe/e2e/AppDriver.java:405-406`
calls them too. The register states that nothing consumes row 30.

The three members move to `Startup`, which keeps `preWarmDialogPeer` (`ui/component/Startup.java:175`).
`SongScribe` keeps the setup of the process, builds the `MessageCenter`, and calls `Startup.run`.

- **Ruled out: the members stay.** The cycle above stays with them.
- **Ruled out: a new type for the three members.** It would hold no state and no invariant,
  and `Startup` already owns the launch whose steps they are.
- **Ruled out: `AppearanceManager`.** Pass 26f4 refused it, because neither the fonts nor the
  debug inspectors are appearance.

#### C4. What stays: `buildMainWindow` builds the `PreviewFollower`

It moves with `buildMainWindow` (`SongScribe.java:249`), and `ScoreView` builds none. Pass 26b
decided it: a `ScoreView` with no main window must subscribe no preview handler.

#### C5. What stays: `MessageCenter` takes no reaction, and keeps its package-private constructor

`MessageCenter.exitOnPublicationError` (`message/MessageCenter.java:89`) calls `RuntimeError.exit`,
and so gets the reaction of the process with no change. No accessor for the bus is added.

- **Ruled out: the unit test bus uses the public constructor and the installed reaction.** A
  reaction that throws is swallowed there (`message/MessageCenter.java:86-89`), so a `@Handler`
  that throws would fail no test. The bus of a unit test needs its own
  `IPublicationErrorHandler`.

#### C6. What stays: the setup of logging is not a type

**Decision:** `configureLogging`, `resolveLogDir` and `truncateLogIfRequested` stay private
members of `SongScribe`.

- **Ruled out: a type for them.** After C3, `SongScribe` is the setup of the process, and these
  members are that setup. A type for them would hold no state and no invariant, with one caller.
- **Ruled out: `util/LogUtils`.** It holds the debug-tracing queries that any class calls,
  which is a different concept.

#### C7. No dead member in the target

Each of the five factories of `RuntimeError` has a production caller in the reference list of
C1: `exit(String)` at `dom/Line.java:977`, `exit(String, Throwable)` at `message/MessageCenter.java:89`,
`exit(String, String)` at `ui/component/Startup.java:79`, `missingResource(String)` at
`font/LocalFonts.java:59`, `missingResource(String, Throwable)` at `font/LocalFonts.java:72`.
`ide_find_references` on `songscribe.SongScribe` answers 15 usages, and each private member of
it is called in its file.

#### C8. Dead: the property lists of three applications that do not exist

`src/main/plist/book.Info.plist`, `converter.Info.plist` and `show.Info.plist` name
`songscribe.SongScribe` as the main class of applications whose code commit `aab09aac6`
deleted. A search for `Info.plist` and `main/plist` in `build.gradle.kts`, `settings.gradle.kts`,
`gradle/`, `scripts/`, `guides/` and `CLAUDE.md` answers nothing. The three files are deleted.

`writer.Info.plist` stays: it describes the application that exists, and commit `3d86f2964`
changed it last. The same search finds no user of it, and what packages the application is
not in the repository.

### Questions for the user

#### Q1. A fatal error while the song has unsaved changes

**Decision:** The app quits with no question, as now (the user's answer). `FatalErrorAlert` shows the alert and exits. The contract of `RuntimeError` states that a fatal error runs no question and no task of the quit sequence but the ones that run at every exit.

**The circumstance.** The app meets an error that it cannot go on from, such as an internal
state that must be impossible, while the open song has changes that are not saved.

**What the app does now.** It shows one alert, titled "Fatal Error": "Sorry, but a fatal error
has occurred and the application must quit." When the user closes the alert, the app quits.
It does not ask about the unsaved changes, and they are lost. A normal quit asks first.

**Why it is not obvious.** The pass of the quit sequence left it to this pass to say whether
that is intended. The song in memory may be the thing that is damaged, so a save can write a
damaged file over a good one, or fail in the same way again.

- **The app quits with no question, as now.** The user loses the changes since the last save.
  The file on disk stays as it was.
  - Structure: `FatalErrorAlert` shows the alert and exits. The contract of `RuntimeError`
    states that a fatal error runs no question and no task of the quit sequence but the ones
    that run at every exit.
- **After the alert, the app asks the usual question about unsaved changes**, with no way to
  cancel the quit. The user can keep the changes. A save can overwrite the file with a
  damaged song, or fail, and then the app quits without it.
  - Structure: `Shutdown` gets a quit that asks its confirm tasks and that no answer can
    veto, and `FatalErrorAlert` calls it instead of exiting.
