# Findings 2 — Class design

Paths are relative to `src/main/java/songscribe/`. "The query" is `ide_find_references` unless an
item names another.

## Decisions

### 1. Does a cleanup phase of the quit sequence get its own type?

`Shutdown` holds two lists of `CleanupTask` (`lifecycle/Shutdown.java:43-44`), and each travels with
a `String` that names it: `registerCleanup(INSTANCE.edtTasks, tag, task, "EDT")` (`:85`),
`registerCleanup(INSTANCE.jvmTasks, tag, task, "JVM")` (`:90`),
`runCleanupTasksLIFO(INSTANCE.edtTasks, "EDT")` (`:117`), `runCleanupTasksLIFO(INSTANCE.jvmTasks, "JVM")`
(`:118`) and `runCleanupTasksLIFO(INSTANCE.jvmTasks, "JVM (hook)")` (`:144`). The question: is "a
phase" (its name, its tasks, the unique-tag rule and the LIFO run) a concept, or two lists?

- **Structure A — as it is.** Two `CopyOnWriteArrayList<CleanupTask>` fields, and the private statics
  `registerCleanup(list, tag, task, phase)` and `runCleanupTasksLIFO(tasks, phase)`. Pro: the hook
  names its own run in the log (`"JVM (hook)"`, `:144`) with no extra member. Con: the list and its
  name are independent arguments at five call sites, so `registerCleanup(INSTANCE.edtTasks, tag, task, "JVM")`
  compiles, registers an EDT task, and logs and reports its duplicate tag as a JVM task.
- **Structure B — a private nested `CleanupPhase`.** It holds the name and the task list, and owns
  `register(tag, task)` (the unique-tag check of `:94` and the add of `:96`) and `runLIFO()` (`:126-140`).
  `Shutdown` holds `edtPhase` and `jvmPhase`; `registerEDTTask` and `registerJVMTask` each become one
  call on its phase. `Tagged`, `checkUniqueTag` and `ConfirmEntry` stay for the confirm list, which
  runs in registration order and can veto, so it is not a phase. Pro: a list cannot be paired with
  another phase's name. Con: none found. "Hook" is a fact about the run, not about the phase, so
  `runLIFO()` takes no label and returns the number of tasks it ran; `runJVMTasksFromHook`
  (`:142-149`) logs that count when it is above 0. A normal quit stays silent, because
  `CleanupTask.run` returns false for a task that ran (`:165-167`).
- **Decision:** Structure B.

## Confirmations

**Decision:** confirmed as written, except the entries that carry their own line.

### Dead: `Disposable.of`

**Structure.** Delete `Disposable.of(Disposable...)` (`lifecycle/Disposable.java:44-65`) and the
`java.util.List` import it alone uses.

**Evidence.** The query on `songscribe.lifecycle.Disposable#of(Disposable...)`, scope
`project_files`: 0 usages, exact. `git log -S'Disposable.of(' -- src` finds only the commit that
added the method (`48fde252`), so it never had a caller.

**Rejected: give it a caller.** `SelectionCoordinator.dispose` (`ui/selection/SelectionCoordinator.java:97`)
is the only `dispose` that releases two parts. Both parts are idempotent on their own
(`MessageSubscription.dispose`, `message/MessageSubscription.java:72`; `ActionReflector.dispose`,
`ui/selection/ActionReflector.java`), so a composite held in a field there adds an object that
guards against a second call nothing makes harmful.

### `Disposable` loses `@FunctionalInterface`

**Structure.** Remove the annotation (`lifecycle/Disposable.java:34`).

**Evidence.** The type's purpose is "a class whose constructor registers the instance" (`:25-26`),
which a lambda cannot be. The query on `songscribe.lifecycle.Disposable`, paths `src/**`: 21
usages — 8 `implements` clauses with their 8 imports, 1 Javadoc link, and 4 inside `of`. With `of`
gone, no variable, field, parameter or return of type `Disposable` exists, so there is no place
a lambda could be assigned.

### `Shutdown.CleanupTask` becomes private

**Structure.** `CleanupTask` (`lifecycle/Shutdown.java:153-154`) becomes a private nested type beside
`CleanupPhase`, and its `@SuppressWarnings("PackageVisibleInnerClass")` is dropped.

**Evidence.** The query on `songscribe.lifecycle.Shutdown#CleanupTask`: all 5 code references are
inside `Shutdown.java`, and none is in `src/test`. No type outside `Shutdown` names it.

**Rejected: keep it package-visible.** No caller in the package outside `Shutdown` exists to need the
wider visibility, so the suppression would hide nothing.

### Stays: `Disposable` is an interface that nothing is polymorphic over

**Structure.** `Disposable` keeps its one method and its 8 implementers: `undo/UndoHistory`,
`ui/action/UIAction`, `message/MessageSubscription`, `ui/dialog/BaseDialog`, `binding/Bindings`,
`ui/selection/ActionReflector`, `ui/component/SongDocument`, `ui/selection/SelectionCoordinator`
(`jet_brains_find_implementations` on `Disposable`, direct implementers).

**What varies: nothing.** The query on `songscribe.lifecycle.Disposable#dispose()`: 3 usages, two
Javadoc links and the call inside `of`. Every production call names a concrete type
(`ui/component/ScoreView.java:746`, `ui/menu/MenuController.java:149`,
`ui/dialog/BaseDialog.java:198`, `:623`, `:676`, `:698`). The interface exists to state one
contract once (`lifecycle/Disposable.java:38-40`), which `guides/conventions/messages.md:36` names
as the rule for a class that subscribes.

**Rejected: delete the interface.** `UndoHistory.dispose` and `SongDocument.dispose` carry no
Javadoc and take "idempotent, unusable afterwards" from the interface; without it the clause is
restated on each of the 8, and the two rules about who must not implement it (`:30-32`, `:39-40`)
have no member to sit on.

**Rejected: `extends AutoCloseable`.** No call site ends a lifetime in the call that began it: the
document is disposed when the next one replaces it (`ScoreView.java:746`), the recent-file actions
when the menu is rebuilt (`MenuController.java:149`), a dialog when it is hidden
(`BaseDialog.java:623`). None of them can be a try-with-resources block.

**Deliberately not abstracted: a registry of disposables.** Each owner calls its parts by name.
No production code needs to dispose "everything", because the process exit does not unsubscribe
(`guides/conventions/lifecycle.md:6-7`).

### Stays: `Shutdown` and `Disposable` share no type

**Structure.** A shutdown task is a `Runnable` or a `ConfirmTask` registered by tag; it is not a
`Disposable`, and `Shutdown` does not dispose anything.

**Evidence.** `guides/conventions/lifecycle.md:6-7` states the cut: disposal ends one object, the
quit sequence ends the process. The three registrations (`ui/component/MainFrame.java:929`, `:930`,
`ui/playback/MidiController.java:166`) are made by process-lifetime classes, which
`lifecycle/Disposable.java:39-40` bars from the interface.

**Rejected: one "releasable" supertype.** `dispose()` is called by an owner while the process
continues and must leave the instance void; a JVM task runs once, on the hook thread too
(`lifecycle/Shutdown.java:88`, `:142-149`), with no owner. A shared type would hand the hook an
object whose contract says its owner calls it.

### Stays: `Shutdown` is one type for the registry and the sequence

**Structure.** The singleton with static methods, as `guides/conventions/singletons.md` requires;
the three registries and `now()` in one class.

**Evidence.** The registries have one reader, `shutdown()` and the hook
(`lifecycle/Shutdown.java:111`, `:117-118`, `:144`), and the sequence has no state of its own beyond
`inProgress`. `System.exit(` in production code (`ide_search_text`, context `code`, paths
`src/main/**`): 1 match, `Shutdown.java:72`, so no second sequence exists to share a registry with.

### Stays: `ConfirmTask` is its own interface

**Structure.** `Shutdown.ConfirmTask` (`lifecycle/Shutdown.java:49-53`), not `BooleanSupplier`.

**Evidence.** Its one implementation is `MainFrame.showSaveDialog` (`ui/component/MainFrame.java:929`).
`BooleanSupplier.getAsBoolean` has no place to say which answer vetoes the quit.

### Dead state: `Shutdown.completed`

**Structure.** Delete the field (`lifecycle/Shutdown.java:47`), its write (`:119`) and its read
(`:106`); `shutdown()` then guards on `inProgress` alone.

**Evidence.** `shutdown()` has one caller, `now()` (`:70`), which throws off the EDT (`:66-68`).
When `shutdown()` sets `completed` and returns true, `now()` calls `System.exit(0)` (`:72`), which
does not return, on the EDT. No later EDT event runs, so no call reads `completed` as true. The
hook does not read it (`:142-149`); a task that ran is skipped by `CleanupTask.ran` (`:165`).
`inProgress` stays: `MainFrame.showSaveDialog` (`ui/component/MainFrame.java:929`) is modal, and
a second quit request can arrive while it is open.

### Stays: `MessageSubscription` as the `Disposable` of one listener's registration

**Structure.** One instance is one endable registration: the constructor registers
(`message/MessageSubscription.java:48-51`), `dispose` ends it (`:72-74`), and the one field is
final, so no instance exists that is not registered or already disposed. `MessageCenter.subscribe`
and `unsubscribe` are package-private (`message/MessageCenter.java`), so this type is the only way
in.

**Stays with it: the static `addProcessListener`** (`:62-64`), the second concept in the class: a
registration that cannot be ended and is not a `Disposable`. `plans/design-pass-register.md:517`
(→ Pass 28) already moves the process listeners onto the `MessageCenter` instance, and that pass
owns the bus. A move to a static on `MessageCenter` in this pass would give the method a home
that pass 28 deletes.

### Owners of invariants that no type carries

Step 3 decides the form of each.

- **A veto is a mode, returned as a `boolean`** (`ConfirmTask.confirm`, `lifecycle/Shutdown.java:51-52`;
  read at `:112`). Owner: `Shutdown.ConfirmTask`.
- **`now()` runs on the EDT** (checked at run time, `:66-68`). Owner: `Shutdown.now`. Its callers
  are `ui/action/QuitAction.java:61`, `ui/action/CloseWindowAction.java:42`,
  `ui/component/MainFrame.java:230` and `:544`.
- **A tag is unique within its list** (checked at run time, `:99-103`). Owner: the phase of
  decision 1 for the cleanup lists, and `Shutdown` for the confirm list. The registrations are
  `MainFrame.java:929`, `:930` (from the constructor, through `installShutdownTasks`, one caller at
  `:235`) and `MidiController.java:166` (in `openMidi`, one caller at `:215`).
- **A cleanup task runs at most once across the quit path and the hook.** Carried today by
  `Shutdown.CleanupTask` (`:164-172`); it stays there.
- **A JVM task is thread-safe and independent of the EDT** (`:88`). Owner: `Shutdown.registerJVMTask`.
  No type can carry it for a `Runnable`.
- **`dispose` is idempotent, and the instance is void afterwards** (`lifecycle/Disposable.java:38-40`).
  Owner: each implementer. An interface cannot carry it; `of` carried it for a composite only.
- **No `Window` subclass and no process-lifetime class implements `Disposable`** (`:30-32`, `:39-40`).
  Owner: `Disposable`'s Javadoc. No implementer extends a `Window` today (`BaseDialog` extends
  nothing, `ui/dialog/BaseDialog.java:102`).
