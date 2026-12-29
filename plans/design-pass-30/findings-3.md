# Design Pass 30 — Findings of Step 3

Paths are relative to `src/main/java/songscribe/` unless they start with `src/`, `scripts/` or `guides/`.

**Guards retired: 5** (D1, C1, C2, C3, C6). No `@Nullable` is retired.
**Types introduced to carry an invariant: 1** (C4). The code checks that invariant nowhere today.

## Unrepresentable states and placement

### Decisions

#### D1. What the method of the reaction returns

**Decision:** A, with the terminating reaction written once. `FatalErrorReaction.react` returns
`Error`, and `RuntimeError.logAndExit` ends with `throw reaction.react(userMessage)`; the
`AssertionError` at `:90` and the "never returns normally" clause go. `FatalErrorReaction` holds
one named reaction that terminates the process with the exit status and shows nothing; it is the
only place with the statement after `System.exit` that never runs. That reaction is the initial
value of `RuntimeError.reaction` (`:48`). `FatalErrorAlert.react` returns its
`ExitInProgressError` instead of throwing it (`ui/FatalErrorAlert.java:49`); after the alert it
returns what the terminating reaction returns, so `:53` goes. The reaction at
`src/test/java/songscribe/UnitTest.java:105` returns its `AssertionError`. `RuntimeError` gets no
public terminate member: a caller could then exit without the log entry that every raise makes
first.

`FatalErrorReaction.react` returns `void`, its Javadoc says that it never returns normally
(`error/FatalErrorReaction.java:28`), and `RuntimeError` throws `AssertionError("unreachable")`
behind it (`error/RuntimeError.java:89-90`).

- **A. `react` returns `Error`, and `RuntimeError` does `throw reaction.react(userMessage)`.** A
  reaction that throws can return its error instead: `FatalErrorAlert` returns the
  `ExitInProgressError`, and the reaction of `src/test/java/songscribe/UnitTest.java:105` returns
  its `AssertionError`.
  - Pro: no reaction can return to the caller of the raise. The clause and the guard at `:90` go.
  - Con: the two reactions that end the process (`error/RuntimeError.java:48`,
    `ui/FatalErrorAlert.java:53`) each need a `return` or a `throw` after `System.exit` that never
    runs, because Java does not know that `System.exit` does not return.
- **B. `react` stays `void`.**
  - Pro: no statement is written that never runs in a production reaction.
  - Con: a reaction that returns compiles, and the process then reports `AssertionError:
    unreachable` in place of what the reaction failed to do.

The agent leans to A: it is one of the types that carry an invariant.

#### D2. On which thread the fatal alert is shown

**Decision:** A. `react` first does the `alertShown` compare-and-set on the calling thread; a loser
returns the `ExitInProgressError` without dispatching. The winner shows the alert on the event
thread: directly when already on it, otherwise with `SwingUtilities.invokeAndWait`. It then returns
the terminating reaction's result on the calling thread; an interrupt of the wait goes on to the
exit. `handleUncaught` calls `RuntimeError.exit` on the thread it is given, so the dispatch at
`:71-75` goes; its `ExitInProgressError` early return (`:58`) and catch (`:65`) stay.

`FatalErrorAlert.react` opens a Swing dialog on the thread that raised
(`ui/FatalErrorAlert.java:52`). Only the uncaught-exception path moves to the event thread
(`:71-75`). A direct raise can be off it: the thread of `SongScribe.warmMusicXml`
(`SongScribe.java:127-132`) runs the reader and writer warm-up.

- **A. `react` shows the alert on the event thread** (`SwingUtilities.invokeAndWait` when it is
  called from another one), and exits. `handleUncaught` then needs no dispatch of its own.
  - Pro: Swing is used on its own thread for every raise.
  - Con: a raise on a thread that holds a class-initialization lock or a monitor that the event
    thread is waiting for deadlocks: no alert, and the process does not exit. The warm-up thread
    initializes the same classes that an open on the event thread needs (`SongScribe.java:128-129`).
- **B. `react` shows the alert on the calling thread, as now.**
  - Pro: a fatal error always reaches the alert and the exit.
  - Con: a raise off the event thread builds and shows a dialog off it, which Swing does not
    support.

#### D3. That the window is built only after the theme

**Decision:** A. `initMinimalTheme` returns `Startup.Theme`, a final nested class with a private
constructor that only `initMinimalTheme` calls. `buildMainWindow(Theme, MessageCenter)` takes it;
`run` passes it to `launch`, and `AppDriver` passes it through. The parameter carries a suppression
of the unused-parameter inspection, with the reason that it is the proof the theme ran. The
"Requires `initMinimalTheme`" clause goes.

`Startup.buildMainWindow` states "Requires `initMinimalTheme` to have run" as prose
(`ui/component/Startup.java:118-122`). Its callers are `Startup.launch` (`:152`) and
`src/test/java/songscribe/e2e/AppDriver.java:406-407`.

- **A. `initMinimalTheme` returns a `Startup.Theme`, a final class with a private constructor, and
  `buildMainWindow` takes it.** `run` passes it to `launch`.
  - Pro: a window without the theme cannot be written.
  - Con: `buildMainWindow` takes a parameter that it never reads, which the unused-parameter
    inspection reports.
- **B. The precondition stays in the Javadoc.**
  - Pro: no parameter without a use.
  - Con: a third caller can build a window before the theme, and its text is measured with a
    fallback font and without the antialiasing hint of `:102-104`.

### Confirmations

**Decision:** confirmed as written, except the entries that carry their own **Decision:** line.

#### C1. Defect: the logger starts before logging is configured

`SongScribe.main` calls `OptionDialogs.enableDialogs()` first (`SongScribe.java:147`). That
initializes `OptionDialogs`, whose static `LOG` (`ui/OptionDialogs.java:61`) starts Logback before
`configureLogging` sets `songscribe.log.dir` and `songscribe.log.level`. The log goes to a folder
named `songscribe.log.dir_IS_UNDEFINED`, and `LOG_LEVEL` and `CONSOLE_LOG` have no effect. Also,
`FatalErrorAlert.install` (`:149`) initializes `RuntimeError` and its logger before
`truncateLogIfRequested` (`:170`), which then deletes the file that the appender holds open.

The structure: `configureLogging` is the first statement of `main`, and it does the truncation
itself, before anything can start a logger. `truncateLogIfRequested(Path logDir)` takes the folder
from it, so it no longer reads the property back (`:100`), and its null guard (`:102-104`) goes.
`resolveLogDir` returns `@Nullable Path`, which stays: the folder can fail to be created. The two
property names are each one constant.

- **Ruled out: only reorder `main`.** `truncateLogIfRequested` keeps reading a global that the
  method before it wrote.

#### C2. Defect: with no log folder, nothing is logged

The comment at `SongScribe.java:81-82` says that the console appender then takes over.
`src/main/resources/logback.xml` has no console appender. The structure: `configureLogging`
selects `logback-console.xml` when `CONSOLE_LOG` is set or `resolveLogDir` answers null, and the
comment goes.

#### C3. A dead guard: the console configuration is always there

**Decision:** no lookup. `configureLogging` sets `logback.configurationFile` to the classpath
resource name `logback-console.xml`; the `getResource` call and the branch at
`SongScribe.java:69-73` go, and nothing nullable is left. Logback's manual says that the property
takes a URL, a classpath resource or a file path; this has not been run. If Logback does not
resolve the name, use a null guard that throws `IllegalStateException`.

`SongScribe.java:71` guards `getResource("/logback-console.xml")` against null. The file is
`src/main/resources/logback-console.xml`, shipped with the class.

- **Ruled out: `Objects.requireNonNull`.** `guides/conventions/null-handling.md:47` forbids it.
- **Ruled out: `RuntimeError.missingResource`.** It logs, which starts Logback before the
  configuration is chosen.

#### C4. The message for the user gets a type, `songscribe.error.UserMessage`

**Decision:** as written below, except that `OptionDialogs.showFatalErrorMessage`
(`ui/OptionDialogs.java:93`) also takes `UserMessage`, not `String`: the type carries its "takes
resolved text" clause, and the text is unwrapped once, where `AlertText` is built.
`StartupError.Fatal(UserMessage)` has two producers, `ui/component/Startup.java:174` and
`ui/playback/MidiController.java:135`;
`src/test/java/songscribe/ui/component/StartupErrorQueueTest.java:39` also builds a `Fatal`.

`RuntimeError.exit(String logMessage, String userMessage)` (`error/RuntimeError.java:64`) has two
adjacent strings of different meaning, beside `exit(String)`. `ide_find_references` answers three
callers: `font/InstalledFonts.java:201`, `ui/component/Startup.java:90` and `:193`.

The structure: a record `UserMessage(String text)` in `error`, holding resolved text. It is the
type of the second parameter of that factory, of the two fixed messages of `RuntimeError`, of the
parameter of `FatalErrorReaction.react`, and of `StartupError.Fatal`.

- **Ruled out: a record of both messages.** Its constructor has the same two adjacent strings.
- **Ruled out: `ui.LocalizedMessage`.** `error` would import `ui` again.

#### C5. A raise with a message of its own takes the cause

`Startup.run` logs the cause by hand and then raises with no cause
(`ui/component/Startup.java:89-90`), because no factory takes both a cause and a message for the
user. The structure: a factory `exit(String logMessage, Throwable cause, UserMessage
userMessage)`, and `run` calls it alone.

- **Ruled out: `exit(String, Throwable)`.** The user would read the general message in place of
  "Application startup failed".

#### C6. A redundant branch on the cause

`RuntimeError.logAndExit` branches on a null cause (`error/RuntimeError.java:83-87`). SLF4J's
`error(String, Throwable)` logs the message alone for a null throwable, so one call does both.
The `@Nullable` on `cause` stays: a raise without an exception is real.

#### C7. The clamp in `Startup.remaining` is not needed

`ui/component/Startup.java:259` turns a negative duration into zero. Its two users are
`Thread.sleep(Duration)` (`:205`) and `CountDownLatch.await(long, TimeUnit)` (`:211`), and both
return at once for a negative time. `remaining` returns the difference.

#### C8. The command line becomes files in `main`

`String[] args` crosses `SongScribe.main`, `Startup.run`, `Startup.launch` and
`Startup.startupAction` (`ui/component/Startup.java:179-185`). `main` converts it to
`List<File>`, and `run`, `launch` and `startupAction` take the list. An empty list means that the
command line names no file.

- **Ruled out: a type for the list.** It has no rule to hold: `openNamedFiles` accepts any list,
  missing files included (`ui/component/MainFrame.java:576`).

#### C9. The per-user folders of the app get one owner, `songscribe.util.AppDirectories`

`SongScribe.resolveLogDir` (`SongScribe.java:44-64`) and `PrefsLocation.resolve`
(`prefs/PrefsLocation.java:56-66`) each choose a per-user folder by platform, and each write
`APPDATA` with `SongScribe` and `.songscribe`. Only the first handles an unset `APPDATA`; the
second throws.

The structure: `AppDirectories` answers the settings folder and the log folder as `Path`, with one
fallback to the home folder when `APPDATA` is unset. The folders are the same as now.
`resolveLogDir` keeps the creation and the warning, and `PrefsLocation` keeps its override and its
old file.

- **Ruled out: the two stay apart.** That leaves the same platform rule written twice.

#### C10. Dead comment text in `scripts/run.sh`

`scripts/run.sh:52-53` speaks of a "non-converter" argument. No converter entry point exists, and
`SongScribe.main` treats every argument as a file. The comment is corrected.

#### C11. What stays: `setReaction` has no guard against a second call

`ide_find_references` on `RuntimeError#setReaction` answers two callers:
`ui/FatalErrorAlert.java:41` and `src/test/java/songscribe/UnitTest.java:105`, each run once in
its process. No type can forbid a second static call, and a guard would have no caller that
reaches it.

#### C12. What stays: the fatal messages are literals in Java

`error/RuntimeError.java:40-43`, `ui/component/Startup.java:67` and
`font/InstalledFonts.java:203` are not in `strings.properties`.

- **Ruled out: move them there.** `Strings` loads its bundle in a static initializer
  (`scripts/templates/Strings.java.template:10`). A missing bundle is a missing resource, and the
  report of it would fail on the same lookup.

#### C13. What stays: the other guards and `@Nullable` of the system

- `SongScribe.java:52`, unset `APPDATA`: the environment can produce it (moves with C9).
- `SongScribe.java:59`, `:106-110`, the folder and the log file: file system failures.
- `SongScribe.java:68`, `:87`, `:93`: an environment variable that is not set.
- `SongScribe.java:141`, `catch (Throwable)` of a warm-up: documented at `:123-124`.
- `ui/FatalErrorAlert.java:48`, `:58`, `:65`: a second fatal error can be raised in the nested
  event loop of the alert. `:71` goes only with D2 A.
- `ui/component/Startup.java:88`, `:172`: the boundaries of the launch.
- `ui/component/Startup.java:154-156`: `Prefs.directoryNotCreated` is honestly partial.
- `ui/component/Startup.java:206`, `:212`, `:235`: checked or cosmetic failures that must not
  stop the launch.
- `ui/component/StartupErrorQueue.java:58`: a report can come before or after the window.
