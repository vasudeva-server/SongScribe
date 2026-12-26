# Findings — pass 26f2, step 2: class design

This document covers step 2 only. Confirmation 1 creates a type, so step 3 runs on its own, on
the tree that this step leaves.

## Decisions

### D1. Who holds the listener of `SystemShadeDetector`

**Decision:** Structure B. `SystemShadeDetector` has the constructor `SystemShadeDetector(Runnable onChange)` and the instance methods `shade()`, `startWatching()` and `stopWatching()`, the last two idempotent and `synchronized` as `addListener` and `dropListener` are today. `INSTANCE`, the static facade, the `Set<Runnable>` and `notifyListeners` are deleted. `AppearanceManager` holds `private static final SystemShadeDetector SYSTEM_SHADE = new SystemShadeDetector(() -> SwingUtilities.invokeLater(AppearanceManager::followPreference))`; `trackPreferredShade` calls `SYSTEM_SHADE.startWatching()` where it calls `registerListener` (`:80`), `SYSTEM_SHADE.stopWatching()` where it calls `removeListener` (`:82`), and `SYSTEM_SHADE.shade()` at `:88`. The watch still starts before the read (`:77-78`). The poll loop calls `onChange.run()` with no `try`/`catch` around it: the one callback is `SwingUtilities.invokeLater`, which no caller can make throw.

`util/SystemShadeDetector` is a process singleton (`INSTANCE`, `:48`) with a static facade
(`shade`, `registerListener`, `removeListener`, `:62-76`) over a `Set<Runnable>` of listeners
(`:50`). `ide_find_references` on the class answers three production uses, all in
`ui/AppearanceManager.java`: `registerListener` at `:80`, `removeListener` at `:82` and `shade` at
`:88`. Both listener calls pass the one constant `SYSTEM_SHADE_LISTENER` (`:54`). The number of
listeners does not vary: it is zero or one.

- **Structure A — keep the listener set and the singleton.** `registerListener(Runnable)` and
  `removeListener(Runnable)` stay, over `CopyOnWriteArraySet`.
  - Pro: a second reader of the system's shade needs no change to the detector.
  - Con: the paths for more than one listener are code that no caller reaches. After
    `dropListener` removes the one listener, `listeners.isEmpty()` (`:89`) is always true, so its
    false branch is dead, and `notifyListeners` (`:131-139`) isolates each listener from a failure
    of another one that cannot exist. Its catch also keeps the poll thread alive when the one
    listener throws, but that listener (`AppearanceManager.java:54-55`) cannot throw, so the catch
    is a guard that no producer reaches.
- **Structure B — the detector is an object that its one user owns.** `SystemShadeDetector` has a
  constructor `SystemShadeDetector(Runnable onChange)`, and the instance methods `shade()`,
  `startWatching()` and `stopWatching()`, both idempotent. `INSTANCE`, the static facade and the
  listener set are deleted. `AppearanceManager` holds
  `private static final SystemShadeDetector SYSTEM_SHADE = new SystemShadeDetector(<the present
  SYSTEM_SHADE_LISTENER body>)`, and `trackPreferredShade` calls `startWatching()` where it calls
  `registerListener` today, and `stopWatching()` where it calls `removeListener`.
  - Pro: the type states what exists: one watcher, with a lifetime that its owner starts and
    ends. No process-global state is left in the detector.
  - Pro: `notifyListeners`, the set, and the dead branch at `:89` go.
  - Con: none found in the code. A second reader of the system's shade would construct its own
    detector, with its own poll thread; no such reader exists.

I lean to B, because `design.md` shapes an abstraction around what varies, and nothing varies
here. I am not certain that a per-owner poll thread is right for a value that is one fact of the
machine, which is why this is a decision.

## Confirmations

**Decision:** confirmed as written, except the entries that carry their own line.

### C1. The macOS read of the system's shade gets its own type in `ui/platform/mac`

**Decision:** the structure below. The first con of *Leave the read* alone rules that structure out.

**Structure.** A new type `songscribe.ui.platform.mac.MacSystemShade`, `public final`, with a
private constructor and one member, `public static Shade read()`. It holds
`readMacInterfaceStyle` (`util/SystemShadeDetector.java:156-164`) with the constants
`APPLE_INTERFACE_STYLE_KEY` and `DARK_PATTERN` (`:43-44`). Its class Javadoc carries the same
*macOS only* obligation as `MacCursor`. `SystemShadeDetector.readShade` (`:141-154`) keeps the
platform branch, the catch and the last known shade, and calls `MacSystemShade.read()` in place of
`readMacInterfaceStyle()`.

**Evidence.** `ide_find_references` on `songscribe.ui.platform.mac.ObjC`, without its own file,
answers 57 uses: `MacCursor`, `MacWindowControls` and `MacNativeMenuController`, all in
`ui/platform/mac`, and `util/SystemShadeDetector.java:157-161`, the one reader outside the
package. `MacCursor` and `MacWindowControls` are the pattern: one AppKit fact each, behind a
Java-typed member, with the *macOS only* obligation in the class Javadoc. The concept "the shade
that macOS shows" has no such type, so raw message sends sit in a class whose other half is a
poll thread and a platform branch.

**What rules out the other structures.**

- *Leave the read in `SystemShadeDetector`.* `ObjC` must then stay public, so any class of the
  app can send raw messages, and C3 is impossible.
- *Move `SystemShadeDetector` whole into `ui/platform/mac`.* Every type of that package is macOS
  only, and its callers check the platform. `AppearanceManager.trackPreferredShade` (`:74-90`)
  would need that check at each of its three calls, and the answer for another platform
  (`Shade.LIGHT`, `SystemShadeDetector.java:142-144`) would move into `AppearanceManager`.

### C2. `SystemShadeDetector` moves to `songscribe.ui`, and is package-private

**Decision:** the structure below. The members that lose `public` are the constructor, `shade()`, `startWatching()` and `stopWatching()` of D1.

**Structure.** `jet_brains_move` of `util/SystemShadeDetector.java` to
`src/main/java/songscribe/ui`. The class and its members lose `public`.

**Evidence.** Its only reader is `ui/AppearanceManager` (the query of D1). In `util` it imports
`songscribe.ui.platform.mac` (`:33`), so `util` depends on `ui` for it. In `ui`, beside its one
reader, nothing else can register code that runs on the poll thread (`:66-69`).

**What rules out the other structures.**

- *`util`.* The import of a `ui` package stays, after C1 as `MacSystemShade`.
- *`ui/platform`.* The class must stay public there, because `AppearanceManager` is in `ui`. The
  package holds no class today (`ls src/main/java/songscribe/ui/platform` answers `mac` only).

### C3. `ObjC` and `ObjC.NsRect` become package-private

**Structure.** After C1, `ObjC` (`ui/platform/mac/ObjC.java:49`), each of its public members, and
`NsRect` (`:151`) lose `public`.

**Evidence.** The query of C1: with `SystemShadeDetector.java:157-161` moved into the package,
every reader of `ObjC` is in `ui/platform/mac`. `ide_find_references` on `ObjC.NsRect` answers two
uses, both in `ObjC.java` (`:248`, `:254`); `MacWindowControls.java:115` reads the value through
`maxX()` without naming the type. This is refused together with C1.

### C4. Dead member: `ObjC.msgSendVoid(MemorySegment, MemorySegment)`

**Structure.** Delete the method (`ObjC.java:218-224`), and the handle `MSG_SEND_VOID` (`:71`,
`:124-125`) that only it reads.

**Evidence.** `ide_find_references` on
`songscribe.ui.platform.mac.ObjC#msgSendVoid(MemorySegment, MemorySegment)` answers 0 uses. The
three calls of `msgSendVoid` in the query of C1 (`MacCursor.java:44`,
`MacNativeMenuController.java:65`, `:92`) all pass a `boolean`, which is the other overload.

### C5. Stays: `NsRect` keeps `y` and `height`

**Structure.** `NsRect(double x, double y, double width, double height)` stays as it is.

**Evidence.** `ide_find_references` on `NsRect#height` answers 0 uses, and on `NsRect#y` one, the
`@param` of its own Javadoc (`ObjC.java:149`). Only `maxX()` (`:152-154`) is read, at
`MacWindowControls.java:115`.

**What rules out the deletion.** `msgSendRect` (`:248-263`) returns the value of a message whose
result is an `NSRect`, and the struct layout (`:77-90`) must describe all four doubles whatever
Java reads. A record with `x` and `width` alone is not the value that the message returns, and
`msgSendRect` would then promise a rectangle and return an interval.

### C6. Defect: `ObjC.withAutoreleasePool` leaves the pool pushed when the body throws an `Error`

**Structure.** `ObjC.java:307-312` catches `RuntimeException` only. A body that throws an `Error`
leaves the method with the pool of `:300` still pushed on that thread. The fix: the catch takes
`Throwable`, calls `popQuietly(pool, …)` and rethrows the same throwable. `Supplier.get` declares
no checked exception, so the rethrow needs no `throws` clause.

**Evidence.** `ObjC.java:296-321`. The callers run it on the event thread
(`MacWindowControls.java:87`, `MacNativeMenuController.java:71`) and on the poll thread
(`SystemShadeDetector.java:157`).

### C7. Defect: off macOS, the System appearance starts a poll thread that can report nothing

**Decision:** the platform check is in `startWatching()`, which starts no thread where `SystemInfo.isMacOS` is false. `stopWatching()` then does nothing, and `shade()` answers `Shade.LIGHT`.

**Structure.** `SystemShadeDetector.addListener` (`:78-84`) starts the poll thread on every
platform. Off macOS `readShade` (`:142-144`) always answers `Shade.LIGHT`, so `pollLoop`
(`:112-129`) wakes at each `SHADE_POLL_INTERVAL` and can never find a change. The fix: the
detector starts no thread where `SystemInfo.isMacOS` is false. `shade()` there still answers
`Shade.LIGHT`, as the class Javadoc states (`:36-37`). Under D1 this is in `addListener` for
structure A, and in `startWatching` for structure B.

**Evidence.** `AppearanceManager.java:79-80` registers with no platform check, and
`PrefsKey.java:59` makes `Appearance.SYSTEM` the default on every platform.

### C8. Stays: `Appearance` and `Shade` are two types

**Structure.** `ui/Appearance` (`SYSTEM`, `LIGHT`, `DARK`) and `lookandfeel/Shade` (`LIGHT`,
`DARK`) both stay.

**Evidence.** `Appearance` is what the user chose, stored by `PrefsKey.APPEARANCE`
(`PrefsKey.java:59`) and offered by `PreferencesDialog.java:220`. `Shade` is what a look and feel
or the system shows, read by `AppLookAndFeel.forPlatform` (`AppearanceManager.java:105`).
`AppearanceManager.java:85-89` is the one conversion.

**What rules out one type.** A `Shade` with a third constant `SYSTEM` would let
`AppLookAndFeel.forPlatform(SYSTEM)` and a system that "shows `SYSTEM`" be written, and `Shade` is
in the `lookandfeel` module, which cannot see `PrefsValue`.

### C9. Deliberately not abstracted: no interface over the platforms for the system's shade

**Structure.** `SystemShadeDetector.readShade` keeps the `SystemInfo.isMacOS` branch. No
`SystemShadeSource` interface with one implementation for each platform is created.

**Evidence.** One platform is implemented (`SystemShadeDetector.java:36-37`, `:142-144`).

**What rules out the interface.** It would have one real implementation and one that returns a
constant, so nothing varies behind it. The same holds for `MacCursor` and `MacWindowControls`,
whose callers branch on the platform themselves (`PreviewCursorHider.java:126`,
`MainFrame.java:743`).

### C10. Owner of an invariant that no type carries: a selector is not an object

**Structure.** `ObjC` owns the difference between a selector and an object reference. Step 3
decides the form.

**Evidence.** `ObjC.selector` (`ObjC.java:178`) and `ObjC.objcClass` (`:170`) both return
`MemorySegment`, and each `msgSend*` method takes `(MemorySegment receiver, MemorySegment
selector)` as adjacent parameters (`:186`, `:194`, `:202`, `:210`, `:226`, `:234`, `:248`). A call
that transposes the two compiles, and fails only in the native call.
