# Findings 3 — Unrepresentable states and placement

**Guards retired: 3**, none of them a `@Nullable` — the unique-tag check on the confirm list
(*Dead guard: the unique-tag check on the confirm list*), the unique-tag check on a cleanup phase
(*Dead guard: the unique-tag check in `CleanupPhase.register`*), and the EDT check in `now()`
(*Dead guard: the EDT check in `Shutdown.now`*). The target holds no `@Nullable`: the three
target files, read in full, declare none and import no `Nullable`.

**Types introduced to carry a runtime-checked invariant: 0.** Every guard the proposal retires is
retired because no production caller reaches it, not because a type takes it over. Decision 1 is
the one place a type is weighed.

Paths are relative to `src/main/java/songscribe/`. "The query" is `ide_find_references` unless an
item names another.

## Decisions

### 1. Does a confirm task answer with a `boolean` or with an enum?

`Shutdown.ConfirmTask.confirm()` (`lifecycle/Shutdown.java:48-51`) returns `boolean`, read once at
`:104`; false vetoes the quit. Findings 2 named this "a veto is a mode, returned as a `boolean`"
and left the form to this step. The query on `Shutdown#registerConfirmTask(String, ConfirmTask)`:
1 usage, `ui/component/MainFrame.java:929`, which passes `this::showSaveDialog`.
`MainFrame.showSaveDialog` (`:815-845`) is also called directly at `:911` and `:934`, both as
`if (!showSaveDialog()) { return; }`, so it returns `boolean` with "true means go on" for all three
of its uses.

- **Structure A — `boolean confirm()` stays.** The `@return` clause (`:49`) states which answer
  vetoes. Pro: the one implementer is a method reference to a method whose own callers read the
  same sense (`MainFrame.java:911`, `:934`). Con: none found at a call site today. The sense of the
  answer is carried by the Javadoc alone, so a confirm task that returned true for "stop" would
  compile; no such task exists.
- **Structure B — `confirm()` returns a nested enum, `PROCEED` or `VETO`.** Pro: the loop at `:104`
  reads `== VETO`, and an implementer cannot invert the answer without writing the wrong constant.
  Con: `MainFrame.java:929` can no longer pass `this::showSaveDialog`. It becomes a lambda that
  maps `showSaveDialog()`'s `boolean` to the enum by hand, so the one producer still chooses which
  `boolean` means which answer, at the registration instead of in the task. Changing
  `showSaveDialog` itself to return the enum makes `:911` and `:934` compare against a quit-sequence
  type to decide whether to replace the document.
- **Leaning: A**, because the value is the answer to a yes-or-no question named by the method
  (`confirm`), not a selector among behaviors, and B moves the hand conversion without removing it.
- **Decision:** Structure A. `confirm()` stays `boolean`; its `@return` states the veto sense.

## Confirmations

**Decision:** confirmed as written, except the entries that carry their own line.

### Dead guard: the unique-tag check on the confirm list

**Structure.** Delete the `checkUniqueTag` call in `registerConfirmTask`
(`lifecycle/Shutdown.java:76`). The tag stays as the name the log prints (`:77`, `:105`).

**Evidence.** The query on `Shutdown#registerConfirmTask(String, ConfirmTask)`: 1 usage,
`ui/component/MainFrame.java:929`, in `installShutdownTasks`. The query on
`MainFrame#installShutdownTasks()`: 1 usage, the constructor (`:235`). `ide_search_text` for
`new MainFrame(`, context `code`, paths `src/**`: 1 match, the static initializer of
`MainFrame.instance` (`:445`). The registration runs once in a process, so no caller produces a
second `"save-dirty-doc"`.

**Rejected: keep it as a check on future registrations.** Nothing reads a tag as a key: the class
has no lookup and no unregister, and a tag reaches only the five `LOG` calls (`:77`, `:105`,
`:142`, `:157`, `:160`). Two tasks with one tag would both run. The check enforces no invariant
that any code depends on.

### Dead guard: the unique-tag check in `CleanupPhase.register`

**Structure.** Delete the `checkUniqueTag` call in `CleanupPhase.register`
(`lifecycle/Shutdown.java:141`). `register` then logs and adds. Amend the type's Javadoc
(`:131`), which states "its tags are unique".

**Evidence.** The query on `Shutdown#registerEDTTask(String, Runnable)`: 1 code usage,
`ui/component/MainFrame.java:930`, in the same once-per-process `installShutdownTasks` as the item
above. The query on `Shutdown#registerJVMTask(String, Runnable)`: 1 code usage,
`ui/playback/MidiController.java:166`, in `openMidi`. `openMidi`'s one caller is `openMidiAsync`
(`:215`), and the query on `MidiController#openMidiAsync()` answers 1 production usage,
`MainFrame.java:278` in `main`, and 1 test usage, `src/test/java/songscribe/e2e/AppDriver.java:196`.
`main` runs once in a process, so `openMidiAsync` does not run twice in production and no caller
produces a second `"midi"`.

**Rejected: a closed enum of cleanup tasks in place of the `String` tag.** It would make a second
registration of one task unwriteable, but its constants would name `MainFrame`'s and
`MidiController`'s tasks inside `songscribe.lifecycle`, which today references only slf4j and
Swing (`:22-27`).

### Dead members: `checkUniqueTag` and `Tagged`

**Structure.** With both calls above gone, delete `Shutdown.checkUniqueTag`
(`lifecycle/Shutdown.java:91-95`), the private interface `Tagged` (`:53-56`), the
`implements Tagged` on `ConfirmEntry` (`:129`) and on `CleanupTask` (`:168`), the `@Override` on
`CleanupTask.tag()` (`:188`), and the `java.util.List` import (`:22`). If either item above is
refused, this one is void.

**Evidence.** `checkUniqueTag` is called only at `:76` and `:141`. `Tagged` appears only in its
declaration, the two `implements` clauses and the parameter type of `checkUniqueTag` (`:91`).
`CleanupTask.tag()` keeps its two callers in `runLIFO` (`:157`, `:160`).

### Dead guard: the EDT check in `Shutdown.now`

**Structure.** Delete the check (`lifecycle/Shutdown.java:64-66`) and the `SwingUtilities` import
(`:24`).

**Evidence.** The query on `Shutdown#now()`: 4 code usages, each inside a callback that AWT runs
on the EDT. `ui/action/QuitAction.java:61` and `ui/action/CloseWindowAction.java:42` are
`performAction(ActionEvent)`. `ui/component/MainFrame.java:230` is `windowClosing(WindowEvent)`.
`MainFrame.java:544` is the `Desktop` quit handler: `jet_brains_find_symbol` with `search_deps` on
`_AppEventHandler/_AppEventDispatcher/dispatch` shows the JDK passing every `Desktop` handler to
`SunToolkit.invokeLaterOnAppContext`, and the sibling handlers at `MainFrame.java:531-539` open
dialogs on that same footing. No caller produces an off-EDT call.

**Rejected: keep it as an assertion.** It is a throwing branch that no caller reaches
(*Guards* in `~/.claude/guides/design.md`). Its position is also wrong for the one caller that
has a second statement: at `MainFrame.java:544-545` a throw would skip `response.cancelQuit()`.

### Stays: the `inProgress` guard, as a plain `boolean`

**Structure.** `shutdown()` keeps `if (INSTANCE.inProgress) { return false; }`
(`lifecycle/Shutdown.java:98-100`). The field (`:45`) loses `volatile`.

**Evidence that the guard is reachable.** The confirm task `MainFrame.showSaveDialog`
(`ui/component/MainFrame.java:838`) blocks in a modal dialog, whose event loop keeps dispatching.
A `Desktop` quit request arrives through `invokeLaterOnAppContext` (the item above), so
`MainFrame.java:544` calls `now()` while the first `shutdown()` is at `:104`. The early return is
the correct answer for that caller, which then cancels the second quit (`:545`).

**Evidence for dropping `volatile`.** The field is read and written only in `shutdown()` (`:98`,
`:101`, `:113`). `shutdown()` has one caller, `now()` (`:68`), and all four callers of `now()` run
on the EDT (the item above). The hook thread does not read it (`:117-127`). This holds whether or
not the EDT check is deleted.

**Rejected: an enum of sequence states.** With `completed` deleted in step 2 there are two states,
idle and asking, and nothing selects behavior on them except this one return.

### Stays: the `ran` guard in `CleanupTask.run`, without `volatile`

**Structure.** `CleanupTask.run()` keeps `if (ran) { return false; }` and stays `synchronized`
(`lifecycle/Shutdown.java:178-186`). The field (`:171`) loses `volatile`.

**Evidence that the guard is reachable.** Every normal quit produces it: `shutdown()` runs the JVM
phase (`:110`), `now()` then calls `System.exit(0)` (`:70`), and the hook runs the same phase again
(`:119`). `synchronized` is what makes the hook wait for a task the EDT is still inside when a
fatal exit on another thread starts the hook.

**Evidence for dropping `volatile`.** `ran` is read at `:179` and written at `:183`, both inside
the `synchronized` method, and nowhere else.

**Rejected: tasks of the EDT phase without the flag.** An EDT task never sees `ran` true, because
`edtPhase.runLIFO()` has one call (`:109`) and the process exits after it. Giving that phase a
second task type makes `CleanupPhase` generic over its task for a flag that costs the EDT phase
nothing and states nothing false.

### Stays: `MessageSubscription.dispose` has no disposed flag

**Structure.** `dispose()` (`message/MessageSubscription.java:72-74`) keeps its one call, and its
idempotence rests on the bus.

**Evidence.** `jet_brains_find_symbol` with `search_deps` on `SubscriptionManager/unsubscribe`
(MBassador): it returns false, and throws nothing, for a listener that is null, unknown or already
removed. `MessageCenter.unsubscribe` (`message/MessageCenter.java`) passes straight to it. A second
`dispose()` is therefore a no-op.

**Rejected: a `disposed` field and an early return.** It would guard a call that is already
harmless, and add mutable state to a type whose one field is final.

### Stays: a listener is an `Object`

**Structure.** `MessageSubscription(Object listener)` and `addProcessListener(Object listener)`
(`message/MessageSubscription.java:48`, `:62`) keep the parameter type.

**Evidence.** The query on the constructor, production scope: 5 usages, each
`new MessageSubscription(this)` in the constructor of a class that declares `@Handler` methods
(`ui/action/UIAction.java:312`, `undo/UndoHistory.java:133`, `ui/selection/ActionReflector.java:69`,
`ui/selection/SelectionCoordinator.java:92`, `ui/dialog/AboutDialog.java:152`).

**Rejected: a marker interface for listeners.** The bus finds handlers by annotation, so a class
that implements the marker and declares no `@Handler` still compiles and still receives nothing.
The marker would carry no invariant.

### Stays: `Disposable`'s rules are Javadoc clauses

**Structure.** "Idempotent, and void afterwards", "not on a `Window` subclass" and "not on a
process-lifetime class" (`lifecycle/Disposable.java:28-30`, `:35-37`) stay as clauses on the
interface; step 4 owns their wording. `Disposable.java` holds no guard and no `@Nullable`.

**Rejected: an abstract base class whose final `dispose()` checks a flag and calls a hook.**
`ui/action/UIAction` extends `AbstractAction` (`jet_brains_type_hierarchy`, supertypes), so it
cannot extend the base, and the rule would hold for some implementers and not for others.

**Rejected: a type bound against `Window`.** Java has no negative bound; no implementer extends a
`Window` today (findings 2).

### Stays: "a JVM task is thread-safe and independent of the EDT" is a Javadoc clause

**Structure.** `registerJVMTask(String, Runnable)` (`lifecycle/Shutdown.java:86-89`) keeps
`Runnable`.

**Evidence.** The one task is the method reference `MidiController::closeMidi`
(`ui/playback/MidiController.java:166`). A parameter type of its own would be an interface with
one method and the same shape as `Runnable`, satisfied by the same method reference, so it would
name the obligation without checking it.

### Placement: nothing moves

**Structure.** No operation in the target sits off its owner. `CleanupPhase` owns `register` and
`runLIFO`; `CleanupTask` owns `run`; `Shutdown` owns the sequence. The target holds no `*Utils` or
`*Helper` type, and the one static helper that took its subject as an argument, `checkUniqueTag`,
is deleted above.
