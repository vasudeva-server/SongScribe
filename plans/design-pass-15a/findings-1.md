# Findings 1 — Map the row

## Decisions

### 1. Are `Disposable` and `Shutdown` one system?

- **Structure A — one system, `lifecycle`.** `Disposable`, `Shutdown`. The package, the guide
  `guides/conventions/lifecycle.md` and the register row all treat them together; neither has a test.
  Pro: one pass holds the whole package and its guide, which names both. Con: none found; the two
  types share no field, and the cut between them is the rule that the guide states (see Structure B).
- **Structure B — two systems, `Disposable` then `Shutdown`.** Pro: each has its own invariant (release
  of one instance's registration; the process-quit sequence). Con: the rule that governs both types
  is one that two systems each keep half of. `Disposable.java:38-40` says a process-lifetime class does
  not implement it, and `Shutdown` serves those classes (`ui/component/MainFrame.java:929-930`,
  `MidiController.java:166`); `guides/conventions/lifecycle.md:6-7` states the boundary. Split, no pass
  sees the whole rule.
- **Decision:** Structure A. The guide states the boundary between the two types as one rule, so one
  pass holds that rule.

### 2. Where does the label of an undo step belong — `OpNames`, or `UndoHistory`'s fallback names?

`OpNames` (`undo/OpNames.java`) builds the label each UI call site passes to `Song.edit` (19 production
references, all in `ui/`, four of them imports; 5 in `undo/OpNamesTest`). `UndoHistory.opName`, `precedenceOf` and `dominantMutation`
(`undo/UndoHistory.java:306-365`) build the label of an edit that gave none. Both state what a step is
called.

- **Structure A — both stay in the undo system.** Pro: one system holds every rule for the text of the
  Undo command, and the fallback and the explicit label are reviewed together. Con: none found; both
  sit in `songscribe.undo` and no type outside `undo` and `ui` reads either.
- **Structure B — split a labeling system out of `undo`.** Con: `undoLabel`'s Javadoc (`undo/UndoHistory.java`,
  about `:273-279`) promises one precedence: explicit label, else pending name, else fallback. Splitting moves
  the private statics `opName`, `precedenceOf` and `dominantMutation` (`:306-365`) out of the class that owns
  that precedence.
- **Decision:** Structure A.

## Confirmations

### Systems and order

1. **`lifecycle`** — production: `lifecycle/Disposable`, `lifecycle/Shutdown`. Tests: none
   (`src/test/java/songscribe/lifecycle/` does not exist). Taken first because `UndoHistory` implements
   `Disposable` (`undo/UndoHistory.java:88`), and `MessageSubscription` does too
   (`message/MessageSubscription.java:39`).
2. **`undo`** — production: `undo/UndoHistory`, `undo/OpNames`,
   `message/notification/UndoStateDidChangeNotification`,
   `message/notification/DocumentWasSavedNotification`. Tests: `undo/UndoHistoryTest`,
   `undo/OpNamesTest`, and the helper `undo/SongUndo`. Taken second because it takes `Disposable` from
   system 1; nothing in `lifecycle` references `undo` (`Shutdown` references only slf4j and Swing).

Evidence: `ide_find_references` on `songscribe.lifecycle.Disposable` and `songscribe.lifecycle.Shutdown`
(production scope) answered no reference from `lifecycle` to `undo`, and none from `undo` to `Shutdown`.

### Ownership of state

- **"Is the song modified" — owned by `UndoHistory`** (`isModified`, `markSaved`, `cleanPosition`).
  Its readers are `MainFrame` (`ui/component/MainFrame.java:820` and `:854`) and
  `ui/action/RevertToSavedAction.java:55`; neither writes it. The only caller of `markSaved` is
  `SongDocument.markSavedTo` (`dom/SongDocument.java:114`). The one owner is clear, so the map raises
  no question.
- **`DocumentWasSavedNotification` — owned by `undo`**, posted only from `UndoHistory.markSaved`
  (`:261`); the other two references are subscribers.
- **`UndoStateDidChangeNotification` — owned by `undo`**, posted only from `UndoHistory` (`:161`, `:206`).
  Its readers are `ui/component/MainFrame.java:884`, `ui/action/RevertToSavedAction.java:66` and
  `ui/action/UndoRedoAction.java:58`.

## Questions for the user

None.
