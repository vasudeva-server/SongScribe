# Design Pass 14b — Step 3 findings: unrepresentable states and placement

**Yield.** Guards retired: **1** (C5, which also retires no `@Nullable`). Types introduced to
carry an invariant the code checks at runtime: **0**. C1 adds two `sealed` modifiers that close
a set no code checked at runtime, and C2 removes a duplicated field; neither retires a guard.

Paths with no directory are under `src/main/java/songscribe/message/notification/`. Other paths
are under `src/main/java/songscribe/` unless they start with `src/test/`. Each query is
`ide_find_references` on the named symbol, over project files.

## Decisions

None. Every item below has one sound structure.

## Confirmations

**Decision:** confirmed as written, except C4, C5 and C7, which carry their own lines. The yield is
two guards retired, both from C5.

### C1. `LintInputsDidChangeNotification` and `SongDidChangeNotification` become `sealed`

- **Structure.** `LintInputsDidChangeNotification` is `sealed`, `permits SongDidChangeNotification,
  DocumentDidLoadNotification, ActiveScriptDidChangeNotification`. `SongDidChangeNotification` is
  `sealed`, `permits SongWasEditedNotification, EditWasReplayedNotification`. Every permitted
  subtype is final or sealed already, and all sit in one package.
- **Evidence.** `jet_brains_type_hierarchy` on `LintInputsDidChangeNotification` (subtypes) →
  exactly those five, none in `src/test`. `ide_find_references` on `SongDidChangeNotification`
  over test files → `src/test/java/songscribe/dom/BatchReplay.java:58` and
  `src/test/java/songscribe/dom/EditRefusalTest.java:82`, both handler parameters, no `extends`.
  Over `LintInputsDidChangeNotification` in test files → no reference.
- **Rules out.** Left open, a third subtype of `SongDidChangeNotification` reaches its eight
  production handlers and the three handlers of the root, and
  `SongWasEditedNotification.java:28-31` states "this or `EditWasReplayedNotification`" in prose only.

### C2. `SongWasEditedNotification` takes its song from its edit

- **Structure.** `DeliveredEdit` gets `public Song song()`, answering the song of its session.
  `SongWasEditedNotification`'s constructor becomes `(DeliveredEdit edit, ChangeReport report,
  @Nullable String opName)` and calls `super(edit.song(), edit.batch())`.
  `dom/EditSession.java:210` and `src/test/java/songscribe/ui/component/ReportPanelStatusTest.java:81`
  drop the argument. `EditWasReplayedNotification` keeps `(Song, MutationBatch)`: its batch is
  the inverse or re-applied changes, which no edit holds.
- **Evidence.** The constructor (`SongWasEditedNotification.java:41`) takes a `Song` and a
  `DeliveredEdit` whose session already holds that song (`dom/EditSession.java:209-210` passes
  `song` and `this` through `new DeliveredEdit(this, batch)`). `ide_find_references` on that
  constructor → two callers, `dom/EditSession.java:210` and `ReportPanelStatusTest.java:81`; the
  second passes the song that made the edit.
- **Rules out.** Keeping the parameter lets a public constructor take a song that is not the
  song of the edit, and no type shows which of the two a handler is meant to trust.

### C3. `MutationBatch` owns "does this batch delete this line"

- **Structure.** `MutationBatch.deletes(Line line)` answers whether a `LineDeletion` in the
  batch names `line` as `deletedLine()`. `ui/selection/SelectionCoordinator.java:603-606`
  (`deletes`) is deleted, and `revalidate` (`:345`) calls `notification.getBatch().deletes(line)`.
- **Evidence.** The private method reads only `getBatch().list()` and its argument. Statable
  without a caller: "the batch deletes this line". The batch owns the list, as `touchesLine`
  (`MutationBatch.java:54`) does for the line-scoped records.
- **Rules out.** Leaving it in `SelectionCoordinator` keeps a second place that reads the list
  by hand, beside `hasMutationOf` and `touchesLine`.

### C4. `MutationBatch` owns the set of lines a function reaches over its mutations

**Decision:** refused. The fold's contract comes entirely from the caller's function, so the batch
owns no invariant in it, and folds over `list()` stay outside the batch (C8, C9, C10). The domain
operations are the per-mutation reaches, already placed in `dom/TieReach.reach` and
`KeyInheritance.keyMoveReach`. `linesReached` stays private in `ScoreViewController` and takes the
`MutationBatch` in place of the notification.

- **Structure.** `ui/component/ScoreViewController.java:548-565` (`linesReached`) moves to
  `MutationBatch.linesReachedBy(Function<Mutation, List<Line>>)`, answering the lines, by
  identity, that the function names for the mutations of the batch (an empty set for none). The
  two callers in `ScoreViewController` (`:515` with `TieReach::reach`, `:583` with
  `keyInheritance()::keyMoveReach`) and `:508` call it on the batch.
- **Evidence.** The method reads only `message.getBatch().list()` and the function; three
  callers, all in one class, all passing a function of `Mutation`.
- **Rules out.** Leaving it makes `ScoreViewController` the one class that folds the batch,
  while C3, C5 and C6 leave the batch with every other fold.

### C5. `hasLineLayoutMutation` collapses onto `hasMutationOf`; its dead arms go

**Decision:** corrected. `hasLineLayoutMutation` is deleted, and so is the `touched.isEmpty()`
branch at `ui/component/ScoreViewController.java:510-511`: past `:497` every batch with a
line-layout mutation holds a `LineScopedMutation`, and each yields its line. The third arm becomes a
plain `else` that reads `batch.linesTouched()` once and acts only when the set is not empty.

- **Structure.** `ui/component/ScoreViewController.java:590-600` (`hasLineLayoutMutation`) is
  deleted. `songDidChange` `:506` tests `batch.hasMutationOf(LineScopedMutation.class)`.
- **Evidence.** The method's `LineInsertion` and `LineDeletion` arms (`:593-594`) cannot be
  true there: the chain at `:497` takes any batch holding one of them before `:506` is
  reached. `LineScopedMutation`, `LineInsertion` and `LineDeletion` are three separate permits of
  `Mutation` (record, *Findings claimed*), so the first arm stands alone. The reduced
  predicate is `hasMutationOf`'s own loop (`MutationBatch.java:64`).
- **Rules out.** Keeping the three arms keeps a branch no batch can reach, and a second copy of
  `hasMutationOf`'s loop.

### C6. `invalidatesEveryLine` collapses onto `hasMutationOf`

- **Structure.** `ui/component/ScoreViewController.java:602-610` (`invalidatesEveryLine`) is
  deleted. `:504` tests `batch.hasMutationOf(FontChange.class) ||
  batch.hasMutationOf(RowHeightAdjustmentChange.class)`, with the `batch` local that `:481`
  holds.
- **Evidence.** The method is two `instanceof` arms over the list, `hasMutationOf`'s own
  loop; one caller (`:504`).
- **Rules out.** Keeping it duplicates the loop of `hasMutationOf` in the controller.

### C7. `MutationBatch.linesTouched()` is the one reading of "which line a mutation touches"

**Decision:** confirmed in its form for a refused C4: `linesTouched()` loops over the list itself
and answers an identity set, and `touchesLine` answers `linesTouched().contains(line)`.

- **Structure.** `MutationBatch.linesTouched()` answers the lines of the line-scoped mutations
  as `linesReachedBy` does with `LineScopedMutation::line`. `touchesLine(line)` answers
  `linesTouched().contains(line)`. `ui/component/ScoreViewController.java:573-575`
  (`lineTouchedBy`) is deleted and `:508` calls `batch.linesTouched()`. If C4 is refused,
  `linesTouched()` loops over the list itself, as `touchesLine` does now.
- **Evidence.** `lineTouchedBy` and `MutationBatch.java:54-62` each read
  `instanceof LineScopedMutation` then `.line()`. `ide_find_references` on `touchesLine` →
  one caller, `ui/selection/ActionReflector.java:241`; `lineTouchedBy` → one caller, `:508`.
  *Findings claimed* requires one reading of that question.
- **Rules out.** Two readings of the same partition drift when a line-scoped record is added.

### C8. Stays: the fold of the selected range through a batch has its owner in pass 20

- **Structure.** `ui/selection/SelectionCoordinator.java:370-392` (`spliceElementRange`) keeps
  its loop over `getBatch().list()`.
- **Evidence.** The fold is a function of `Selection.Range` and the batch, and
  `Range.splicedFor(Mutation)` (`ui/selection/Selection.java`, row 20 in
  `plans/design-pass-register.md:140`) owns the per-mutation step and its contract. A
  `splicedFor(MutationBatch)` would sit on a type this pass does not own, so it belongs to pass
  20, which reads this tree. The register records `splicedFor` as a pass 20 item.
- **Rules out.** Moving the fold onto `MutationBatch` makes the batch depend on `Selection`.

### C9. Stays: `UndoHistory.dominantMutation` and `MutationBatch.first()`

- **Structure.** `undo/UndoHistory.java:319-329` keeps its loop and `LabelPrecedence`;
  `MutationBatch.first()` stays.
- **Evidence.** `first()` has one caller, `UndoHistory.java:320`, and answers without
  `Optional` or `null` because the batch is never empty. The ranking in `precedenceOf`
  (`:306-317`) is the label policy of `UndoHistory`, named by its own state (`pendingOpName`),
  and pass 15 owns it.
- **Rules out.** Moving the ranking onto the batch puts undo-label policy in the mutation
  package; a `dominant()` there has no domain meaning without the labels.

### C10. Stays: the exhaustive switch and the lyric filter in `ScoreViewController`

- **Structure.** `ui/component/ScoreViewController.java:617-642` (`invalidateMetadataViews`) and
  `:644-654` (`invalidateLyricTextViews`) keep their loops.
- **Evidence.** The first is an exhaustive switch over `Mutation` with no `default`, which makes
  the compiler classify a new record (`:612-616`). The second has one reader and filters
  one record type.
- **Rules out.** A fold taking a switch in a callback moves the exhaustiveness check out of
  the controller that must classify the record.

### C11. Stays: the `@Nullable` return of `MutationBatch.of` and the two tests on it

- **Structure.** `MutationBatch.of` (`MutationBatch.java:42`) stays `@Nullable`.
- **Evidence.** Honestly partial: the empty list is a legitimate input of the one caller,
  `dom/EditSession.java:191` (`ide_find_references` on `of` → one reference). That caller tests
  the result twice (`:194`, `:200`), around the follow-ups at `:198` that run for an empty
  batch too; both tests read the one conversion.
- **Rules out.** A sentinel empty batch carries the case the type exists to forbid, and
  throwing for an empty list adds a guard no caller reaches (`findings-2.md` D2).

### C12. Stays: `SongWasEditedNotification.opName`, and no other `@Nullable` or guard in the target

- **Structure.** `opName` (`SongWasEditedNotification.java:36`, `:41`, `:57`) stays `@Nullable`,
  as `findings-2.md` C6 settled. No other `@Nullable` and no guard is in the seven notification
  types or in `MutationBatch`.
- **Evidence.** `jet_brains_get_symbols_overview` of each of the eight files → constructors and
  getters only. `DocumentDidLoadNotification.getReport()` is total: the report is empty for
  File &gt; New (`DocumentDidLoadNotification.java:26-27`), not `null`. No `*Utils` or `*Helper`
  type is in the target.
- **Rules out.** Nothing further: each field is either total or settled.
